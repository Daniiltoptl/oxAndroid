/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

/**
 * Profile extras from the desktop (info_profile_actions.cpp): the "ID · DC" row.
 * show_id_dc: 0 hidden, 1 Telegram API ids (as is), 2 Bot API ids (-id for groups,
 * -100id for channels and supergroups).
 */
public final class OxProfile {

    public static final String KEY_SHOW_ID_DC = "show_id_dc";
    public static final int ID_HIDDEN = 0;
    public static final int ID_TELEGRAM = 1;
    public static final int ID_BOT = 2;

    private OxProfile() {
    }

    public static int idMode() {
        return OxConfig.getInt(KEY_SHOW_ID_DC);
    }

    public static boolean showIdRow() {
        return idMode() != ID_HIDDEN;
    }

    public static String idText(TLRPC.User user, TLRPC.Chat chat) {
        if (user != null) {
            return String.valueOf(user.id);
        }
        if (chat == null) {
            return "";
        }
        if (idMode() != ID_BOT) {
            return String.valueOf(chat.id);
        }
        return (ChatObject.isChannel(chat) ? "-100" : "-") + chat.id;
    }

    /** idText for display: in streamer mode your own ID is masked (streamer_id: 0 middle, 1 full, 2 shown). */
    public static String displayIdText(TLRPC.User user, TLRPC.Chat chat) {
        final String id = idText(user, chat);
        if (user == null || !UserObject.isUserSelf(user) || !OxStreamer.active()) {
            return id;
        }
        final int mode = OxConfig.getInt("streamer_id");
        if (mode == 2 || id.length() < 3) {
            return id;
        }
        final StringBuilder sb = new StringBuilder(id.length());
        for (int i = 0; i < id.length(); i++) {
            final boolean keep = mode == 0 && (i < 2 || i >= id.length() - 2);
            sb.append(keep ? id.charAt(i) : '\u2022');
        }
        return sb.toString();
    }

    /** DC of the peer: the profile photo location, or the current DC for yourself. 0 if unknown. */
    public static int dcId(int account, TLRPC.User user, TLRPC.Chat chat) {
        if (user != null) {
            if (user.photo != null && user.photo.dc_id != 0) {
                return user.photo.dc_id;
            }
            if (UserObject.isUserSelf(user)) {
                return ConnectionsManager.getInstance(account).getCurrentDatacenterId();
            }
            return 0;
        }
        if (chat != null && chat.photo != null) {
            return chat.photo.dc_id;
        }
        return 0;
    }

    /** "ID · DC 2" style caption under the id. */
    public static String caption(int account, TLRPC.User user, TLRPC.Chat chat) {
        final int dc = dcId(account, user, chat);
        String caption = dc != 0 ? "ID · DC " + dc : "ID";
        if (user != null && !user.bot) {
            final String reg = OxRegDate.format(user.id); // desktop: approximate registration date
            if (reg != null) {
                caption += " · " + reg;
            }
        }
        return caption;
    }

    public static final String KEY_HIDE_PHONE = "hide_phone";

    /**
     * hide_phone: your own number is masked ("+7 ••• ••• •• ••") wherever the app shows it.
     * The desktop wraps it in a spoiler; plain text views on Android get a mask instead.
     */
    public static String ownPhone(String formatted) {
        if (formatted != null && OxStreamer.active()) {
            final int mode = OxConfig.getInt("streamer_phone"); // 0 unknown, 1 masked, 2 shown
            if (mode == 0) {
                return org.telegram.messenger.LocaleController.getString(org.telegram.messenger.R.string.OxStreamerUnknownNumber);
            } else if (mode == 1) {
                return mask(formatted);
            }
        }
        if (formatted == null || !OxConfig.getBool(KEY_HIDE_PHONE)) {
            return formatted;
        }
        return mask(formatted);
    }

    /** streamer_username: 0 spoiler (mask on Android), 1 hidden, 2 shown. */
    public static boolean hideOwnUsername() {
        return OxStreamer.active() && OxConfig.getInt("streamer_username") != 2;
    }

    private static String mask(String formatted) {
        final int space = formatted.indexOf(' ');
        final int keep = space > 0 ? space : Math.min(2, formatted.length());
        final StringBuilder sb = new StringBuilder(formatted.length());
        for (int i = 0; i < formatted.length(); i++) {
            final char c = formatted.charAt(i);
            sb.append(i >= keep && Character.isDigit(c) ? '\u2022' : c);
        }
        return sb.toString();
    }

    public static void cycleIdMode() {
        OxConfig.setInt(KEY_SHOW_ID_DC, (idMode() + 1) % 3);
    }
}
