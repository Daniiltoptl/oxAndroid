/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import java.util.Locale;

/** Tracking-parameter removal for links (desktop CleanUrl, menu_clean_link). */
public final class OxLinks {

    private OxLinks() {
    }

    private static boolean isTracking(String key) {
        final String lower = key.toLowerCase(Locale.ROOT);
        return lower.startsWith("utm_") || lower.equals("si") || lower.equals("igshid") || lower.equals("fbclid")
            || lower.equals("gclid") || lower.equals("ref") || lower.equals("mc_cid") || lower.equals("mc_eid");
    }

    /** Returns the url without tracking query parameters (same list as the desktop). */
    public static String clean(String url) {
        if (url == null) {
            return null;
        }
        final String lower = url.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return url;
        }
        final int q = url.indexOf('?');
        if (q < 0) {
            return url;
        }
        int hash = url.indexOf('#', q);
        final String fragment = hash >= 0 ? url.substring(hash) : "";
        final String query = hash >= 0 ? url.substring(q + 1, hash) : url.substring(q + 1);
        final StringBuilder kept = new StringBuilder();
        for (String part : query.split("&")) {
            if (part.isEmpty()) {
                continue;
            }
            final int eq = part.indexOf('=');
            final String key = eq >= 0 ? part.substring(0, eq) : part;
            if (isTracking(key)) {
                continue;
            }
            if (kept.length() > 0) {
                kept.append('&');
            }
            kept.append(part);
        }
        return url.substring(0, q) + (kept.length() > 0 ? "?" + kept : "") + fragment;
    }
}
