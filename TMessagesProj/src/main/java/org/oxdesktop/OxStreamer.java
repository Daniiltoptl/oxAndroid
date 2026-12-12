/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;

/**
 * Streamer mode (desktop streamer_*): hides names, avatars and message text in the chat list
 * per chat type, and can block screenshots / screen recording of the app.
 */
public final class OxStreamer {

    public static final String MASK = "••••••";

    public static final String[] KINDS = {"private", "bots", "groups", "channels"};
    public static final String[] PARTS = {"avatar", "name", "text"};

    private OxStreamer() {
    }

    public static boolean active() {
        return OxConfig.getBool("streamer_mode");
    }

    public static boolean blockCapture() {
        return active() && OxConfig.getInt("streamer_capture") != 0;
    }

    private static String kind(TLRPC.User user, TLRPC.Chat chat) {
        if (user != null) {
            if (UserObject.isUserSelf(user)) {
                return null;
            }
            return user.bot ? "bots" : "private";
        }
        if (chat != null) {
            return ChatObject.isChannelAndNotMegaGroup(chat) ? "channels" : "groups";
        }
        return null;
    }

    private static boolean listed(String key, long dialogId) {
        final String list = OxConfig.getString(key);
        if (list.isEmpty()) {
            return false;
        }
        final String id = String.valueOf(dialogId);
        for (String item : list.split(",")) {
            if (id.equals(item.trim())) {
                return true;
            }
        }
        return false;
    }

    private static void setListed(String key, long dialogId, boolean value) {
        final StringBuilder sb = new StringBuilder();
        final String id = String.valueOf(dialogId);
        for (String item : OxConfig.getString(key).split(",")) {
            final String t = item.trim();
            if (t.isEmpty() || t.equals(id)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(t);
        }
        if (value) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(id);
        }
        OxConfig.setString(key, sb.toString());
    }

    /** Per-chat exception (desktop streamer_shown / streamer_hidden): 0 by chat type, 1 always shown, 2 always hidden. */
    public static int exception(long dialogId) {
        return listed("streamer_shown", dialogId) ? 1 : listed("streamer_hidden", dialogId) ? 2 : 0;
    }

    public static void setException(long dialogId, int mode) {
        setListed("streamer_shown", dialogId, mode == 1);
        setListed("streamer_hidden", dialogId, mode == 2);
    }

    /** Desktop streamer_profile: your bio, birthday, business hours/location and personal channel are hidden. */
    public static boolean hideOwnProfile(TLRPC.User user) {
        return user != null && UserObject.isUserSelf(user) && active() && OxConfig.getBool("streamer_profile");
    }

    /** part: avatar / name / text */
    public static boolean hide(TLRPC.User user, TLRPC.Chat chat, String part) {
        if (!active()) {
            return false;
        }
        final long dialogId = user != null ? user.id : chat != null ? -chat.id : 0;
        if (dialogId != 0 && (user == null || !UserObject.isUserSelf(user))) {
            final int exception = exception(dialogId);
            if (exception != 0) {
                return exception == 2;
            }
        }
        final String kind = kind(user, chat);
        if (kind != null && OxConfig.getBool("streamer_full")) {
            return true; // desktop streamer_full: everything is hidden
        }
        return kind != null && OxConfig.getBool("streamer_" + kind + "_" + part);
    }
}
