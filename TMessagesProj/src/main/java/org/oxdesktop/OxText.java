/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text filters from the desktop (extera_utils.cpp). filter_zalgo removes runs of 3+ combining
 * marks and bidi control characters from names and messages, keeping entity offsets right.
 */
public final class OxText {

    public static final String KEY_FILTER_ZALGO = "filter_zalgo";

    private static final Pattern ZALGO = Pattern.compile(
            "\\p{Mn}{3,}|[\\u202A-\\u202E\\u2066-\\u2069\\u200E\\u200F\\u061C]");

    private OxText() {
    }

    public static boolean hasZalgo(CharSequence text) {
        return text != null && text.length() > 0 && OxConfig.getBool(KEY_FILTER_ZALGO) && ZALGO.matcher(text).find();
    }

    public static String filterZalgo(String text) {
        return hasZalgo(text) ? ZALGO.matcher(text).replaceAll("") : text;
    }

    /** Filters a message text in place, shifting its entities like the desktop does. */
    public static void filterMessage(TLRPC.Message message) {
        if (message == null || !hasZalgo(message.message)) {
            return;
        }
        final ArrayList<TLRPC.MessageEntity> entities = message.entities;
        final StringBuilder sb = new StringBuilder(message.message);
        final Matcher m = ZALGO.matcher(message.message);
        int removed = 0;
        while (m.find()) {
            final int start = m.start() - removed;
            final int len = m.end() - m.start();
            sb.delete(start, start + len);
            removed += len;
            if (entities == null) {
                continue;
            }
            for (TLRPC.MessageEntity e : entities) {
                final int end = e.offset + e.length;
                if (e.offset >= start + len) {
                    e.offset -= len;
                } else if (e.offset >= start) {
                    e.length = Math.max(0, e.length - (start + len - e.offset));
                    e.offset = start;
                } else if (end > start) {
                    e.length -= Math.min(len, end - start);
                }
            }
        }
        message.message = sb.toString();
    }

    public static void filterUser(TLRPC.User user) {
        if (user != null) {
            user.first_name = filterZalgo(user.first_name);
            user.last_name = filterZalgo(user.last_name);
        }
    }

    public static void filterChat(TLRPC.Chat chat) {
        if (chat != null) {
            chat.title = filterZalgo(chat.title);
        }
    }
}
