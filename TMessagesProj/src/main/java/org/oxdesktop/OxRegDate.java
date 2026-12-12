/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Iterator;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Approximate registration date by user ID, ported from the desktop (extera_regdate.cpp):
 * the same table (assets/ox/registration_dates.bin) with linear interpolation, and the
 * same epoch fallback when the table cannot be read.
 */
public final class OxRegDate {

    private static final long[][] EPOCHS = {
        {0L, 2013, 8}, {4000000L, 2014, 1}, {45000000L, 2015, 1}, {160000000L, 2016, 1},
        {330000000L, 2017, 1}, {530000000L, 2018, 1}, {770000000L, 2019, 1}, {1050000000L, 2020, 1},
        {1500000000L, 2021, 1}, {2100000000L, 2022, 1}, {5800000000L, 2023, 1}, {6900000000L, 2024, 1},
        {7800000000L, 2025, 1}, {8500000000L, 2026, 1},
    };
    private static final char[] ALPHABET = {
        0x200A, 0x200B, 0x200C, 0x200F, 0x202F, 0x206A, 0x206B, 0x206C, 0x206D, 0x206E, 0x206F,
    };

    private static long[] ids;
    private static long[] stamps;
    private static boolean loaded;

    private OxRegDate() {
    }

    private static int alphabetIndex(char ch) {
        for (int i = 0; i < ALPHABET.length; i++) {
            if (ALPHABET[i] == ch) {
                return i;
            }
        }
        return -1;
    }

    private static String decodeInvisible(String text) {
        final String prefix = "  ";
        if (text.startsWith(prefix)) {
            text = text.substring(prefix.length());
        }
        final String[] parts = text.split(" ", -1);
        final byte[] out = new byte[parts.length];
        for (int p = 0; p < parts.length; p++) {
            int value = 0;
            for (int i = 0; i < parts[p].length(); i++) {
                final int idx = alphabetIndex(parts[p].charAt(i));
                if (idx < 0) {
                    return null;
                }
                value = value * 11 + idx;
            }
            out[p] = (byte) (value & 0xFF);
        }
        return new String(out, StandardCharsets.UTF_8);
    }

    private static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("ox/registration_dates.bin")) {
            final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            final byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                bytes.write(buffer, 0, n);
            }
            final String json = decodeInvisible(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            if (json == null) {
                return;
            }
            final JSONObject obj = new JSONObject(json);
            final long[][] points = new long[obj.length()][];
            int count = 0;
            final Iterator<String> keys = obj.keys();
            while (keys.hasNext()) {
                final String key = keys.next();
                try {
                    final long id = Long.parseLong(key);
                    final long ts = obj.getLong(key);
                    if (ts > 0) {
                        points[count++] = new long[]{id, ts};
                    }
                } catch (NumberFormatException ignore) {
                }
            }
            final long[][] sorted = Arrays.copyOf(points, count);
            Arrays.sort(sorted, (a, b) -> Long.compare(a[0], b[0]));
            ids = new long[count];
            stamps = new long[count];
            for (int i = 0; i < count; i++) {
                ids[i] = sorted[i][0];
                stamps[i] = sorted[i][1];
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    /** {year, month (1-12), approximate ? 1 : 0}, or null. */
    private static int[] estimate(long userId) {
        if (userId <= 0 || userId > 20000000000L) {
            return null;
        }
        load();
        if (ids == null || ids.length == 0) {
            return fallback(userId);
        }
        final int pos = Arrays.binarySearch(ids, userId);
        long ts;
        boolean approximate = true;
        if (pos >= 0) {
            ts = stamps[pos];
            approximate = false;
        } else {
            final int insert = -pos - 1;
            if (insert == 0) {
                ts = stamps[0];
            } else if (insert >= ids.length) {
                ts = stamps[ids.length - 1];
            } else {
                final double span = ids[insert] - ids[insert - 1];
                final double ratio = span > 0 ? (userId - ids[insert - 1]) / span : 0;
                ts = stamps[insert - 1] + (long) ((stamps[insert] - stamps[insert - 1]) * ratio);
            }
        }
        final Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(ts * 1000L);
        return new int[]{c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, approximate ? 1 : 0};
    }

    private static int[] fallback(long userId) {
        if (userId < 1000L) {
            return new int[]{2013, 8, 0};
        }
        for (int i = 0; i + 1 < EPOCHS.length; i++) {
            final long[] low = EPOCHS[i];
            final long[] high = EPOCHS[i + 1];
            if (userId >= low[0] && userId < high[0]) {
                final double ratio = (double) (userId - low[0]) / (high[0] - low[0]);
                final int totalMonths = (int) ((high[1] - low[1]) * 12 + (high[2] - low[2]));
                int m = (int) low[2] + (int) (ratio * totalMonths);
                final int y = (int) low[1] + (m - 1) / 12;
                m = ((m - 1) % 12) + 1;
                return new int[]{y, m, 1};
            }
        }
        return new int[]{2026, 1, 1};
    }

    /** "~March 2018" / "март 2018", or null. */
    public static String format(long userId) {
        final int[] est = estimate(userId);
        if (est == null) {
            return null;
        }
        final Calendar c = Calendar.getInstance();
        c.set(est[0], est[1] - 1, 1);
        final String month = new SimpleDateFormat("LLLL", Locale.getDefault()).format(c.getTime()); // standalone month name
        return (est[2] != 0 ? "~" : "") + month + " " + est[0];
    }
}
