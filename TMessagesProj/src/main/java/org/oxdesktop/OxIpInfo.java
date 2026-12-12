/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** IP info (desktop extera_ip_info): GeoIP details of an IPv4 address found in a message, via ipwho.is. */
public final class OxIpInfo {

    private static final Pattern IPV4 = Pattern.compile(
        "\\b(?:(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(?:25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\b");

    private OxIpInfo() {
    }

    /** The first IPv4 address in the text, or null. */
    public static String extract(CharSequence text) {
        if (text == null || text.length() == 0) {
            return null;
        }
        final Matcher m = IPV4.matcher(text);
        return m.find() ? m.group() : null;
    }

    private static String flag(String code) {
        if (code == null || code.length() != 2) {
            return "";
        }
        final char c1 = Character.toUpperCase(code.charAt(0));
        final char c2 = Character.toUpperCase(code.charAt(1));
        if (c1 < 'A' || c1 > 'Z' || c2 < 'A' || c2 > 'Z') {
            return "";
        }
        return new String(Character.toChars(0x1F1E6 + (c1 - 'A'))) + new String(Character.toChars(0x1F1E6 + (c2 - 'A')));
    }

    public static void inspect(BaseFragment fragment, String ip) {
        if (fragment == null || ip == null) {
            return;
        }
        Utilities.globalQueue.postRunnable(() -> {
            String title = "IP: " + ip;
            String details;
            try {
                final HttpURLConnection conn = (HttpURLConnection) new URL("https://ipwho.is/" + ip).openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);
                final ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    final byte[] buf = new byte[4096];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                    }
                } finally {
                    conn.disconnect();
                }
                final JSONObject obj = new JSONObject(out.toString("UTF-8"));
                if (!obj.optBoolean("success", true)) {
                    throw new IllegalStateException(obj.optString("message", ""));
                }
                final String country = obj.optString("country", "");
                final String code = obj.optString("country_code", "");
                final String city = obj.optString("city", "");
                final String region = obj.optString("region", "");
                final JSONObject conn2 = obj.optJSONObject("connection");
                final String isp = conn2 != null ? conn2.optString("isp", "") : "";
                final String org = conn2 != null ? conn2.optString("org", "") : "";
                final String asn = conn2 != null ? conn2.optString("asn", "") : "";
                final JSONObject tz = obj.optJSONObject("timezone");
                final String tzId = tz != null ? tz.optString("id", "") : "";
                final String f = flag(code);
                if (!country.isEmpty()) {
                    title = (f.isEmpty() ? "" : f + " ") + country + (code.isEmpty() ? "" : " (" + code + ")");
                }
                final StringBuilder sb = new StringBuilder("IP: ").append(ip);
                if (!city.isEmpty() || !region.isEmpty()) {
                    sb.append('\n').append(LocaleController.getString(R.string.OxIpLocation)).append(": ").append(city).append(city.isEmpty() || region.isEmpty() ? "" : ", ").append(region);
                }
                if (!isp.isEmpty()) {
                    sb.append("\nISP: ").append(isp);
                }
                if (!org.isEmpty() && !org.equals(isp)) {
                    sb.append('\n').append(LocaleController.getString(R.string.OxIpOrganization)).append(": ").append(org);
                }
                if (!asn.isEmpty()) {
                    sb.append("\nAS").append(asn);
                }
                if (!tzId.isEmpty()) {
                    sb.append('\n').append(LocaleController.getString(R.string.OxIpTimeZone)).append(": ").append(tzId);
                }
                details = sb.toString();
            } catch (Exception e) {
                details = LocaleController.getString(R.string.OxIpFailed);
            }
            final String finalTitle = title;
            final String finalDetails = details;
            AndroidUtilities.runOnUIThread(() -> {
                if (fragment.getParentActivity() == null) {
                    return;
                }
                fragment.showDialog(new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                    .setTitle(finalTitle)
                    .setMessage(finalDetails)
                    .setPositiveButton(LocaleController.getString(R.string.Close), null)
                    .setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> AndroidUtilities.addToClipboard(finalDetails))
                    .create());
            });
        });
    }
}
