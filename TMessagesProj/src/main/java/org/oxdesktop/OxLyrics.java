/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Song lyrics from lrclib.net (desktop extera_lyrics), shown from the music player menu. Synced lyrics
 * follow playback: the current line is highlighted and scrolled to the middle.
 */
public final class OxLyrics {

    private static final Pattern TIME = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]");

    private static final class Result {
        String plain;
        final ArrayList<Long> times = new ArrayList<>();
        final ArrayList<String> lines = new ArrayList<>();
    }

    private OxLyrics() {
    }

    public static void show(Context context, String artist, String title, int durationSec, Theme.ResourcesProvider resourcesProvider) {
        if (context == null || (isEmpty(artist) && isEmpty(title))) {
            return;
        }
        final AlertDialog progress = new AlertDialog(context, AlertDialog.ALERT_TYPE_SPINNER, resourcesProvider);
        progress.setCanCancel(true);
        progress.show();
        final MessageObject playing = MediaController.getInstance().getPlayingMessageObject();
        Utilities.globalQueue.postRunnable(() -> {
            final Result result = fetch(artist, title, durationSec);
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    progress.dismiss();
                } catch (Throwable ignore) {
                }
                final String lyrics = result != null ? result.plain : null;
                final String header = !isEmpty(artist) ? artist + " — " + title : title;
                final AlertDialog.Builder builder = new AlertDialog.Builder(context, resourcesProvider)
                    .setTitle(header)
                    .setPositiveButton(LocaleController.getString(R.string.Close), null);
                Runnable[] ticker = null;
                if (result != null && !result.lines.isEmpty() && playing != null) {
                    ticker = new Runnable[1];
                    builder.setView(syncedView(context, result, playing, artist, title, ticker, resourcesProvider), 360);
                } else if (lyrics != null && OxConfig.getBool("lyrics_quote_card")) {
                    // desktop lyrics quote card: tapping a line copies « line » — artist • title
                    final String[] lines = lyrics.split("\n");
                    builder.setItems(lines, (d, which) -> copyQuote(context, lines[which], artist, title));
                } else {
                    builder.setMessage(lyrics != null ? lyrics : LocaleController.getString(R.string.OxLyricsNotFound));
                }
                if (lyrics != null) {
                    builder.setNeutralButton(LocaleController.getString(R.string.Copy), (d, w) -> AndroidUtilities.addToClipboard(lyrics));
                }
                try {
                    final AlertDialog dialog = builder.create();
                    if (ticker != null) {
                        final Runnable[] t = ticker;
                        dialog.setOnDismissListener(d -> {
                            if (t[0] != null) {
                                AndroidUtilities.cancelRunOnUIThread(t[0]);
                                t[0] = null;
                            }
                        });
                    }
                    dialog.show();
                } catch (Throwable ignore) {
                }
            });
        });
    }

    private static void copyQuote(Context context, String raw, String artist, String title) {
        final String line = raw == null ? "" : raw.trim();
        if (line.isEmpty() || !OxConfig.getBool("lyrics_quote_card")) {
            return;
        }
        AndroidUtilities.addToClipboard("« " + line + " »\n— " + (artist == null ? "" : artist.trim()) + " • " + (title == null ? "" : title.trim()));
        android.widget.Toast.makeText(context, LocaleController.getString(R.string.OxLyricsQuoteCopied), android.widget.Toast.LENGTH_SHORT).show();
    }

    private static ScrollView syncedView(Context context, Result result, MessageObject playing, String artist, String title,
                                         Runnable[] ticker, Theme.ResourcesProvider resourcesProvider) {
        final ScrollView scroll = new ScrollView(context);
        final LinearLayout list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(AndroidUtilities.dp(24), AndroidUtilities.dp(4), AndroidUtilities.dp(24), AndroidUtilities.dp(4));
        final int active = Theme.getColor(Theme.key_dialogTextBlack, resourcesProvider);
        final int inactive = Theme.getColor(Theme.key_dialogTextGray3, resourcesProvider);
        final TextView[] views = new TextView[result.lines.size()];
        for (int i = 0; i < views.length; i++) {
            final TextView tv = new TextView(context);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            tv.setTextColor(inactive);
            final String line = result.lines.get(i);
            tv.setText(line.isEmpty() ? "♪" : line);
            tv.setPadding(0, AndroidUtilities.dp(5), 0, AndroidUtilities.dp(5));
            tv.setOnClickListener(v -> copyQuote(context, line, artist, title));
            list.addView(tv, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));
            views[i] = tv;
        }
        scroll.addView(list);
        final int[] current = {-1};
        ticker[0] = new Runnable() {
            @Override
            public void run() {
                if (ticker[0] == null) {
                    return;
                }
                final MessageObject now = MediaController.getInstance().getPlayingMessageObject();
                if (now != null && now.getId() == playing.getId() && now.getDialogId() == playing.getDialogId()) {
                    final long posMs = (long) (now.audioProgress * now.getDuration() * 1000);
                    int index = -1;
                    for (int i = 0; i < result.times.size(); i++) {
                        if (result.times.get(i) <= posMs) {
                            index = i;
                        } else {
                            break;
                        }
                    }
                    if (index != current[0]) {
                        if (current[0] >= 0) {
                            views[current[0]].setTextColor(inactive);
                            views[current[0]].setTypeface(Typeface.DEFAULT);
                        }
                        current[0] = index;
                        if (index >= 0) {
                            final TextView tv = views[index];
                            tv.setTextColor(active);
                            tv.setTypeface(AndroidUtilities.bold());
                            scroll.smoothScrollTo(0, Math.max(0, tv.getTop() - scroll.getHeight() / 2 + tv.getHeight() / 2));
                        }
                    }
                }
                AndroidUtilities.runOnUIThread(this, 250);
            }
        };
        AndroidUtilities.runOnUIThread(ticker[0], 300);
        return scroll;
    }

    private static boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Plain lyrics text (timestamps stripped from synced lyrics) and, if present, the timed lines; or null. */
    private static Result fetch(String artist, String title, int durationSec) {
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
            final Result result = new Result();
            final String synced = obj.optString("syncedLyrics", "");
            if (!synced.isEmpty() && !"null".equals(synced)) {
                for (String raw : synced.split("\n")) {
                    final Matcher m = TIME.matcher(raw);
                    final ArrayList<Long> stamps = new ArrayList<>();
                    int end = 0;
                    while (m.find() && m.start() == end) {
                        stamps.add((long) ((Long.parseLong(m.group(1)) * 60 + Double.parseDouble(m.group(2))) * 1000));
                        end = m.end();
                    }
                    final String text = raw.substring(end).trim();
                    for (long t : stamps) {
                        int pos = result.times.size();
                        while (pos > 0 && result.times.get(pos - 1) > t) {
                            pos--;
                        }
                        result.times.add(pos, t);
                        result.lines.add(pos, text);
                    }
                }
            }
            final String plain = obj.optString("plainLyrics", "");
            if (!plain.isEmpty() && !"null".equals(plain)) {
                result.plain = plain.trim();
            } else if (!result.lines.isEmpty()) {
                final StringBuilder sb = new StringBuilder();
                for (String line : result.lines) {
                    sb.append(line).append('\n');
                }
                final String text = sb.toString().trim();
                result.plain = text.isEmpty() ? null : text;
            }
            return result.plain == null && result.lines.isEmpty() ? null : result;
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
