/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.net.Uri;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Song lyrics from lrclib.net (desktop extera_lyrics), shown from the music player menu. */
public final class OxLyrics {

    private OxLyrics() {
    }

    public static void show(Context context, String artist, String title, int durationSec, Theme.ResourcesProvider resourcesProvider) {
        if (context == null || (isEmpty(artist) && isEmpty(title))) {
            return;
        }
        final AlertDialog progress = new AlertDialog(context, AlertDialog.ALERT_TYPE_SPINNER, resourcesProvider);
        progress.setCanCancel(true);
        progress.show();
        Utilities.globalQueue.postRunnable(() -> {
            final String lyrics = fetch(artist, title, durationSec);
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    progress.dismiss();
                } catch (Throwable ignore) {
                }
                final String header = !isEmpty(artist) ? artist + " — " + title : title;
                final AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider)
                    .setTitle(header)
                    .setPositiveButton(LocaleController.getString(R.string.Close), null);
                if (lyrics != null && OxConfig.getBool("lyrics_quote_card")) {
                    // desktop lyrics quote card: tapping a line copies « line » — artist • title
                    final String[] lines = lyrics.split("\n");
                    builder.setItems(lines, (d, which) -> {
                        final String line = lines[which].trim();
                        if (line.isEmpty()) {
                            return;
                        }
                        AndroidUtilities.addToClipboard("\u00AB " + line + " \u00BB\n\u2014 " + (artist == null ? "" : artist.trim()) + " \u2022 " + (title == null ? "" : title.trim()));
                        android.widget.Toast.makeText(context, LocaleController.getString(R.string.OxLyricsQuoteCopied), android.widget.Toast.LENGTH_SHORT).show();
                    });
                } else {
                    builder.setMessage(lyrics != null ? lyrics : LocaleController.getString(R.string.OxLyricsNotFound));
                }
                if (lyrics != null) {
                    builder.setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> AndroidUtilities.addToClipboard(lyrics));
                }
                try {
                    builder.show();
                } catch (Throwable ignore) {
                }
            });
        });
    }

    private static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Plain lyrics text (timestamps stripped from synced lyrics), or null. */
    private static String fetch(String artist, String title, int durationSec) {
        HttpURLConnection connection = null;
        try {
            final Uri.Builder uri = Uri.parse("https://lrclib.net/api/get").buildUpon()
                .appendQueryParameter("artist_name", artist == null ? "" : artist.trim())
                .appendQueryParameter("track_name", title == null ? "" : title.trim());
            if (durationSec > 0) {
                uri.appendQueryParameter("duration", String.valueOf(durationSec));
            }
            connection = (HttpURLConnection) new URL(uri.build().toString()).openConnection();
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("User-Agent", "oxDesktop-Android/" + BuildVars.BUILD_VERSION_STRING);
            if (connection.getResponseCode() != 200) {
                return null;
            }
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream in = connection.getInputStream()) {
                final byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, n);
                }
            }
            final JSONObject obj = new JSONObject(buffer.toString("UTF-8"));
            final String plain = obj.optString("plainLyrics", "");
            if (!plain.isEmpty() && !"null".equals(plain)) {
                return plain.trim();
            }
            final String synced = obj.optString("syncedLyrics", "");
            if (!synced.isEmpty() && !"null".equals(synced)) {
                final StringBuilder sb = new StringBuilder();
                for (String line : synced.split("\n")) {
                    sb.append(line.replaceAll("^(\\[[0-9:.]+\\])+\\s*", "")).append('\n');
                }
                final String text = sb.toString().trim();
                return text.isEmpty() ? null : text;
            }
        } catch (Throwable e) {
            FileLog.e(e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
        return null;
    }
}
