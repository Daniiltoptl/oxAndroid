package org.oxdesktop;

import android.content.SharedPreferences;

import com.neovisionaries.ws.client.WebSocket;
import com.neovisionaries.ws.client.WebSocketAdapter;
import com.neovisionaries.ws.client.WebSocketFactory;
import com.neovisionaries.ws.client.WebSocketFrame;

import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.FileLog;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.utils.proxy.ProxySettings;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * oxDesktop ws_proxy: a local MTProto proxy (127.0.0.1) that carries each
 * connection to Telegram over WebSocket (wss://kwsN.web.telegram.org/apiws),
 * as the desktop's ox_ws_proxy_v2 does. Used when no proxy of the user's own
 * is on; the secret is generated locally and never leaves the device.
 */
public final class OxWsProxy {

    private static final int DEFAULT_PORT = 1443;
    private static final int PORT_ATTEMPTS = 20;
    private static final int HANDSHAKE_LEN = 64;
    private static final int MAX_PACKET_LEN = 16 * 1024 * 1024;

    private static final Object lock = new Object();
    private static ServerSocket server;
    private static int port;
    private static byte[] secret;

    private OxWsProxy() {
    }

    // ---- lifecycle -----------------------------------------------------------------------------

    // ---- auto mode (ws_proxy_auto): use the relay only while the direct connection stalls ------

    private static volatile boolean autoActive;
    private static boolean autoStarted;
    private static long stalledSince;

    /** Starts the once-a-second watcher of the connection state (idempotent). */
    public static void startAuto() {
        synchronized (lock) {
            if (autoStarted) {
                return;
            }
            autoStarted = true;
        }
        AndroidUtilities.runOnUIThread(OxWsProxy::autoTick, 1000);
    }

    private static void autoTick() {
        try {
            SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", 0);
            boolean ownProxy = preferences.getBoolean("proxy_enabled", false) && ProxySettings.fromSharedPreferences(preferences).isValid();
            if (OxConfig.getBool("ws_proxy") || !OxConfig.getBool("ws_proxy_auto") || ownProxy) {
                stalledSince = 0;
                if (autoActive) {
                    autoActive = false;
                    if (!OxConfig.getBool("ws_proxy") && !ownProxy) {
                        reapply();
                    }
                }
            } else {
                int state = ConnectionsManager.getInstance(UserConfig.selectedAccount).getConnectionState();
                boolean stalled = state == ConnectionsManager.ConnectionStateConnecting || state == ConnectionsManager.ConnectionStateConnectingToProxy;
                long now = SystemClock.elapsedRealtime();
                if (!stalled) {
                    stalledSince = 0;
                } else if (stalledSince == 0) {
                    stalledSince = now;
                } else {
                    long timeout = Math.max(1000, Math.min(60000, OxConfig.getInt("ws_proxy_auto_timeout_ms")));
                    // direct stalls past the timeout -> relay; the relay stalls twice as long -> back to direct
                    if (now - stalledSince >= (autoActive ? timeout * 2 : timeout)) {
                        autoActive = !autoActive;
                        stalledSince = 0;
                        reapply();
                    }
                }
            }
        } catch (Throwable e) {
            FileLog.e(e);
        }
        AndroidUtilities.runOnUIThread(OxWsProxy::autoTick, 1000);
    }

    /** Starts the proxy when ws_proxy is on or auto mode switched it on (stops it otherwise); true if it is running. */
    public static boolean ensure() {
        if (!OxConfig.getBool("ws_proxy") && !autoActive) {
            stop();
            return false;
        }
        synchronized (lock) {
            if (server != null && !server.isClosed()) {
                return true;
            }
            try {
                secret = hex(secretHex());
                server = bind();
                port = server.getLocalPort();
                OxConfig.setInt("ws_proxy_port", port);
                final ServerSocket s = server;
                Thread t = new Thread(() -> acceptLoop(s), "oxWsProxy");
                t.setDaemon(true);
                t.start();
                return true;
            } catch (Throwable e) {
                FileLog.e(e);
                server = null;
                return false;
            }
        }
    }

    public static void stop() {
        synchronized (lock) {
            if (server != null) {
                try {
                    server.close();
                } catch (Throwable ignore) {
                }
                server = null;
            }
        }
    }

    public static int port() {
        return port;
    }

    public static String secret() {
        return secretHex();
    }

    /** Re-applies the proxy settings after ws_proxy was toggled. */
    public static void reapply() {
        SharedPreferences preferences = ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", 0);
        ProxySettings settings = ProxySettings.fromSharedPreferences(preferences);
        ConnectionsManager.setProxySettings(preferences.getBoolean("proxy_enabled", false) && settings.isValid(), settings);
    }

    private static String secretHex() {
        String value = OxConfig.getString("ws_proxy_secret");
        if (value == null || !value.matches("[0-9a-f]{32}")) {
            byte[] bytes = new byte[16];
            new SecureRandom().nextBytes(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b & 0xff));
            }
            value = sb.toString();
            OxConfig.setString("ws_proxy_secret", value);
        }
        return value;
    }

    private static ServerSocket bind() throws Exception {
        InetAddress local = InetAddress.getByName("127.0.0.1");
        List<Integer> ports = new ArrayList<>();
        int saved = OxConfig.getInt("ws_proxy_port");
        if (saved > 0) {
            ports.add(saved);
        }
        for (int i = 0; i < PORT_ATTEMPTS; i++) {
            ports.add(DEFAULT_PORT + i);
        }
        for (int p : ports) {
            try {
                ServerSocket s = new ServerSocket();
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(local, p));
                return s;
            } catch (Exception ignore) {
            }
        }
        ServerSocket s = new ServerSocket();
        s.bind(new InetSocketAddress(local, 0));
        return s;
    }

    private static void acceptLoop(ServerSocket s) {
        while (!s.isClosed()) {
            try {
                Socket client = s.accept();
                Thread t = new Thread(() -> handle(client), "oxWsProxy-conn");
                t.setDaemon(true);
                t.start();
            } catch (Throwable e) {
                if (!s.isClosed()) {
                    FileLog.e(e);
                }
            }
        }
    }

    // ---- one connection ------------------------------------------------------------------------

    private static void handle(Socket client) {
        WebSocket ws = null;
        try {
            client.setTcpNoDelay(true);
            InputStream in = client.getInputStream();
            final OutputStream out = client.getOutputStream();
            byte[] raw = readFully(in, HANDSHAKE_LEN);
            if (raw == null) {
                return;
            }
            // client side: keys come from the handshake and the shared secret
            byte[] decKey = sha256(Arrays.copyOfRange(raw, 8, 40), secret);
            final Cipher fromClient = ctr(decKey, Arrays.copyOfRange(raw, 40, 56));
            byte[] clear = fromClient.update(raw);
            int tag = (clear[56] & 0xff) | (clear[57] & 0xff) << 8 | (clear[58] & 0xff) << 16 | (clear[59] & 0xff) << 24;
            final boolean abridged;
            if (tag == 0xefefefef) {
                abridged = true;
            } else if (tag == 0xeeeeeeee || tag == 0xdddddddd) {
                abridged = false;
            } else {
                return; // wrong secret or transport
            }
            short dcIndex = (short) ((clear[60] & 0xff) | (clear[61] & 0xff) << 8);
            byte[] rev = reverse(Arrays.copyOfRange(raw, 8, 56));
            final Cipher toClient = ctr(sha256(Arrays.copyOfRange(rev, 0, 32), secret), Arrays.copyOfRange(rev, 32, 48));

            // server side: a fresh obfuscated handshake without a secret
            byte[] random = relayRandom();
            final Cipher toServer = ctr(Arrays.copyOfRange(random, 8, 40), Arrays.copyOfRange(random, 40, 56));
            byte[] rrev = reverse(Arrays.copyOfRange(random, 8, 56));
            final Cipher fromServer = ctr(Arrays.copyOfRange(rrev, 0, 32), Arrays.copyOfRange(rrev, 32, 48));
            byte[] encHeader = toServer.update(random);
            byte[] init = random.clone();
            byte[] tail = new byte[]{clear[56], clear[57], clear[58], clear[59], (byte) dcIndex, (byte) (dcIndex >> 8), random[62], random[63]};
            for (int i = 0; i < 8; i++) {
                init[56 + i] = (byte) (tail[i] ^ encHeader[56 + i] ^ random[56 + i]);
            }

            ws = connect(Math.abs(dcIndex), dcIndex < 0, (websocket, payload) -> {
                byte[] data = toClient.update(fromServer.update(payload));
                if (data != null) {
                    synchronized (out) {
                        out.write(data);
                        out.flush();
                    }
                }
            }, client);
            if (ws == null) {
                return;
            }
            ws.sendBinary(init);

            Splitter splitter = new Splitter(abridged);
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                byte[] plain = fromClient.update(buf, 0, n);
                byte[] enc = toServer.update(plain);
                for (byte[] frame : splitter.split(enc, plain)) {
                    ws.sendBinary(frame);
                }
            }
            for (byte[] frame : splitter.flush()) {
                ws.sendBinary(frame);
            }
        } catch (Throwable e) {
            // the connection ends; tgnet reconnects on its own
        } finally {
            if (ws != null) {
                try {
                    ws.disconnect();
                } catch (Throwable ignore) {
                }
            }
            try {
                client.close();
            } catch (Throwable ignore) {
            }
        }
    }

    private interface BinaryHandler {
        void onBinary(WebSocket ws, byte[] payload) throws Exception;
    }

    private static WebSocket connect(int dc, boolean media, BinaryHandler handler, Socket client) {
        for (String host : candidateHosts(dc, media)) {
            try {
                WebSocket ws = new WebSocketFactory()
                    .setConnectionTimeout(5000)
                    .createSocket("wss://" + host + "/apiws")
                    .addProtocol("binary")
                    .setPingInterval(25000)
                    .addListener(new WebSocketAdapter() {
                        @Override
                        public void onBinaryMessage(WebSocket websocket, byte[] binary) throws Exception {
                            handler.onBinary(websocket, binary);
                        }

                        @Override
                        public void onDisconnected(WebSocket websocket, WebSocketFrame serverCloseFrame, WebSocketFrame clientCloseFrame, boolean closedByServer) {
                            try {
                                client.close();
                            } catch (Throwable ignore) {
                            }
                        }
                    });
                ws.connect();
                return ws;
            } catch (Throwable ignore) {
            }
        }
        return null;
    }

    private static String[] candidateHosts(int dc, boolean media) {
        final String[] names = {null, "pluto", "venus", "aurora", "vesta", "flora"};
        if (dc < 1 || dc > 5) {
            return new String[]{"kws2.web.telegram.org"};
        }
        String main = "kws" + dc + ".web.telegram.org";
        String alt = names[dc] + "-1.web.telegram.org";
        String alt2 = "kws" + dc + "-1.web.telegram.org";
        return media ? new String[]{alt, alt2, main} : new String[]{main, alt, alt2};
    }

    // ---- MTProto framing: one WebSocket message per frame --------------------------------------

    private static final class Splitter {
        private final boolean abridged;
        private byte[] enc = new byte[0];
        private byte[] dec = new byte[0];
        private boolean disabled;

        Splitter(boolean abridged) {
            this.abridged = abridged;
        }

        List<byte[]> split(byte[] encrypted, byte[] decrypted) {
            List<byte[]> frames = new ArrayList<>();
            if (encrypted == null || encrypted.length == 0) {
                return frames;
            }
            if (disabled) {
                frames.add(encrypted);
                return frames;
            }
            enc = concat(enc, encrypted);
            dec = concat(dec, decrypted);
            if (enc.length > MAX_PACKET_LEN + 4) {
                disabled = true;
                frames.add(enc);
                enc = dec = new byte[0];
                return frames;
            }
            int offset = 0;
            while (offset < enc.length) {
                int available = enc.length - offset;
                int length = frameLength(offset, available);
                if (length == 0) {
                    break;
                } else if (length < 0) {
                    frames.add(Arrays.copyOfRange(enc, offset, enc.length));
                    disabled = true;
                    offset = enc.length;
                    break;
                }
                frames.add(Arrays.copyOfRange(enc, offset, offset + length));
                offset += length;
            }
            if (offset != 0) {
                enc = Arrays.copyOfRange(enc, offset, enc.length);
                dec = Arrays.copyOfRange(dec, offset, dec.length);
            }
            return frames;
        }

        List<byte[]> flush() {
            List<byte[]> frames = new ArrayList<>();
            if (enc.length > 0) {
                frames.add(enc);
            }
            enc = dec = new byte[0];
            return frames;
        }

        /** >0 complete length, 0 incomplete, <0 stop splitting. */
        private int frameLength(int offset, int available) {
            int header;
            long payload;
            if (abridged) {
                int first = dec[offset] & 0xff;
                if (first == 0x7f || first == 0xff) {
                    if (available < 4) {
                        return 0;
                    }
                    payload = ((dec[offset + 1] & 0xffL) | (dec[offset + 2] & 0xffL) << 8 | (dec[offset + 3] & 0xffL) << 16) * 4;
                    header = 4;
                } else {
                    payload = (first & 0x7f) * 4L;
                    header = 1;
                }
            } else {
                if (available < 4) {
                    return 0;
                }
                payload = ((dec[offset] & 0xffL) | (dec[offset + 1] & 0xffL) << 8 | (dec[offset + 2] & 0xffL) << 16 | (dec[offset + 3] & 0x7fL) << 24);
                header = 4;
            }
            if (payload == 0 || payload > MAX_PACKET_LEN) {
                return -1;
            }
            long total = header + payload;
            if (total > MAX_PACKET_LEN + 4) {
                return -1;
            }
            return available < total ? 0 : (int) total;
        }
    }

    // ---- helpers -------------------------------------------------------------------------------

    private static byte[] relayRandom() {
        SecureRandom rng = new SecureRandom();
        byte[] r = new byte[HANDSHAKE_LEN];
        while (true) {
            rng.nextBytes(r);
            int first = r[0] & 0xff;
            String head = new String(r, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            boolean bad = first == 0xef
                || head.equals("HEAD") || head.equals("POST") || head.equals("GET ") || head.equals("OPTI")
                || (r[0] == (byte) 0xee && r[1] == (byte) 0xee && r[2] == (byte) 0xee && r[3] == (byte) 0xee)
                || (r[0] == (byte) 0xdd && r[1] == (byte) 0xdd && r[2] == (byte) 0xdd && r[3] == (byte) 0xdd)
                || (r[0] == 0x16 && r[1] == 0x03 && r[2] == 0x01 && r[3] == 0x02)
                || (r[4] == 0 && r[5] == 0 && r[6] == 0 && r[7] == 0);
            if (!bad) {
                return r;
            }
        }
    }

    private static Cipher ctr(byte[] key, byte[] iv) throws Exception {
        Cipher c = Cipher.getInstance("AES/CTR/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        return c;
    }

    private static byte[] sha256(byte[] a, byte[] b) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        md.update(a);
        md.update(b);
        return md.digest();
    }

    private static byte[] reverse(byte[] a) {
        byte[] r = new byte[a.length];
        for (int i = 0; i < a.length; i++) {
            r[i] = a[a.length - 1 - i];
        }
        return r;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        if (a.length == 0) {
            return b;
        }
        byte[] r = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    private static byte[] hex(String s) {
        byte[] r = new byte[s.length() / 2];
        for (int i = 0; i < r.length; i++) {
            r[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
        }
        return r;
    }

    private static byte[] readFully(InputStream in, int len) throws Exception {
        byte[] r = new byte[len];
        int off = 0;
        while (off < len) {
            int n = in.read(r, off, len - off);
            if (n < 0) {
                return null;
            }
            off += n;
        }
        return r;
    }
}
