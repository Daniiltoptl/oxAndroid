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

    /** part: avatar / name / text */
    public static boolean hide(TLRPC.User user, TLRPC.Chat chat, String part) {
        if (!active()) {
            return false;
        }
        final String kind = kind(user, chat);
        return kind != null && OxConfig.getBool("streamer_" + kind + "_" + part);
    }
}
