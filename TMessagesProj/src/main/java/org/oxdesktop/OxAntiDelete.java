/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;

/**
 * Anti-delete, as on the desktop (anti_delete, deleted_mark_text): when someone deletes
 * messages, the client keeps them and marks them "Deleted" instead of removing them.
 * Only server delete updates are affected; deleting on this device still deletes.
 */
public final class OxAntiDelete {

    public static final String KEY_ENABLED = "anti_delete";
    public static final String KEY_MARK_TEXT = "deleted_mark_text";

    private static final String PREFS = "oxdeleted";
    private static final int MAX_ENTRIES = 20000;

    private static final Object lock = new Object();
    private static LinkedHashSet<String> deleted;

    private OxAntiDelete() {
    }

    public static boolean enabled() {
        return OxConfig.getBool(KEY_ENABLED);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String key(int account, long channelId, int messageId) {
        return account + ":" + channelId + ":" + messageId;
    }

    private static LinkedHashSet<String> set() {
        if (deleted == null) {
            deleted = new LinkedHashSet<>();
            final String saved = prefs().getString("ids", "");
            if (!TextUtils.isEmpty(saved)) {
                for (String s : saved.split(",")) {
                    if (!s.isEmpty()) {
                        deleted.add(s);
                    }
                }
            }
        }
        return deleted;
    }

    /**
     * Called for a server delete update. Returns true when the messages must be kept
     * (anti-delete is on), false to let Telegram delete them as usual.
     */
    public static boolean keep(int account, long channelId, ArrayList<Integer> messageIds) {
        if (!enabled() || messageIds == null || messageIds.isEmpty()) {
            return false;
        }
        synchronized (lock) {
            final LinkedHashSet<String> set = set();
            for (Integer id : messageIds) {
                if (id != null) {
                    set.add(key(account, channelId, id));
                }
            }
            final Iterator<String> it = set.iterator();
            while (set.size() > MAX_ENTRIES && it.hasNext()) {
                it.next();
                it.remove();
            }
            prefs().edit().putString("ids", TextUtils.join(",", set)).apply();
        }
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.oxMessagesDeleted));
        return true;
    }

    /**
     * Quote of a deleted message for a reply (desktop quote_deleted_text / quote_deleted_author): the server
     * no longer has the original, so the reply carries up to 128 characters of the kept text instead.
     * Returns null when nothing should be quoted.
     */
    public static String replyQuote(MessageObject message) {
        if (!OxConfig.getBool("quote_deleted_text") || message == null || message.messageOwner == null) {
            return null;
        }
        String text = message.messageOwner.message;
        if (TextUtils.isEmpty(text)) {
            return null;
        }
        text = text.trim();
        if (text.length() > 128) {
            text = text.substring(0, 127) + "\u2026";
        }
        if (OxConfig.getBool("quote_deleted_author")) {
            final org.telegram.messenger.MessagesController controller = org.telegram.messenger.MessagesController.getInstance(message.currentAccount);
            final long fromId = message.getFromChatId();
            String author = null;
            if (fromId > 0) {
                author = org.telegram.messenger.UserObject.getUserName(controller.getUser(fromId));
            } else if (fromId < 0) {
                final org.telegram.tgnet.TLRPC.Chat chat = controller.getChat(-fromId);
                author = chat != null ? chat.title : null;
            }
            if (!TextUtils.isEmpty(author)) {
                text = author + ": " + text;
            }
        }
        return text;
    }

    public static boolean isDeleted(MessageObject message) {
        if (message == null || message.messageOwner == null || message.getId() <= 0) {
            return false;
        }
        final long channelId = message.messageOwner.peer_id != null ? message.messageOwner.peer_id.channel_id : 0;
        synchronized (lock) {
            return set().contains(key(message.currentAccount, channelId, message.getId()));
        }
    }

    /** deleted_mark_color: paints the mark in a time string; empty = the time color. */
    public static CharSequence colorMark(CharSequence time) {
        final String mark = markText();
        final String color = OxConfig.getString("deleted_mark_color").trim();
        if (mark.isEmpty() || color.isEmpty() || time == null) {
            return time;
        }
        final int start = time.toString().indexOf(mark);
        if (start < 0) {
            return time;
        }
        try {
            final android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(time);
            sb.setSpan(new android.text.style.ForegroundColorSpan(android.graphics.Color.parseColor(color)), start, start + mark.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return sb;
        } catch (IllegalArgumentException e) {
            return time;
        }
    }

    public static String markText() {
        return OxConfig.getString(KEY_MARK_TEXT);
    }
}
