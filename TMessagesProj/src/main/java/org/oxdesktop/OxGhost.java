/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

/**
 * Ghost mode, as on the desktop (extera_ghost.h / settings "Ghost mode"):
 * do not send the online status, read receipts or typing to the server.
 * Keys and defaults match the desktop config.
 */
public final class OxGhost {

    public static final String KEY_ENABLED = "ghost_mode";
    public static final String KEY_HIDE_ONLINE = "ghost_hide_online";
    public static final String KEY_HIDE_READ_CHANNELS = "ghost_hide_read_channels";
    public static final String KEY_HIDE_READ_GROUPS = "ghost_hide_read_groups";
    public static final String KEY_HIDE_READ_PMS = "ghost_hide_read_pms";
    public static final String KEY_HIDE_TYPING = "ghost_hide_typing";

    private OxGhost() {
    }

    public static boolean enabled() {
        return OxConfig.getBool(KEY_ENABLED);
    }

    private static boolean option(String key) {
        return enabled() && OxConfig.getBool(key);
    }

    /** Send "offline" instead of "online". */
    public static boolean hideOnline() {
        return option(KEY_HIDE_ONLINE);
    }

    /** Do not send "typing…" and other chat actions. */
    public static boolean hideTyping() {
        return option(KEY_HIDE_TYPING);
    }

    /** Do not send read receipts for this dialog. */
    public static boolean hideReadFor(int account, long dialogId) {
        if (!enabled()) {
            return false;
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return OxConfig.getBool(KEY_HIDE_READ_PMS);
        }
        if (DialogObject.isChatDialog(dialogId)) {
            final TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
            return OxConfig.getBool(ChatObject.isChannelAndNotMegaGroup(chat) ? KEY_HIDE_READ_CHANNELS : KEY_HIDE_READ_GROUPS);
        }
        return false;
    }
}
