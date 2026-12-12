/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.MessageObject;

import java.util.ArrayList;

/**
 * Edit history (desktop menu_history): earlier texts of messages that were edited while the chat was
 * open are kept on the device, oldest first, and shown from the message menu.
 */
public final class OxEditHistory {

    private static final int MAX_VERSIONS = 20;
    private static final int MAX_MESSAGES = 1000;

    private OxEditHistory() {
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("ox_edit_history", Context.MODE_PRIVATE);
    }

    private static String key(MessageObject message) {
        return message.currentAccount + "_" + message.getDialogId() + "_" + message.getId();
    }

    /** Called when a loaded message is replaced by its edited version. */
    public static void record(MessageObject old, MessageObject edited) {
        if (old == null || edited == null || old.messageOwner == null || edited.messageOwner == null || edited.getId() <= 0) {
            return;
        }
        final String before = old.messageOwner.message;
        final String after = edited.messageOwner.message;
        if (TextUtils.isEmpty(before) || TextUtils.equals(before, after) || edited.messageOwner.edit_date == 0) {
            return;
        }
        final ArrayList<String> list = versions(edited);
        if (!list.isEmpty() && list.get(list.size() - 1).equals(before)) {
            return;
        }
        list.add(before);
        while (list.size() > MAX_VERSIONS) {
            list.remove(0);
        }
        final JSONArray array = new JSONArray();
        for (String v : list) {
            array.put(v);
        }
        final SharedPreferences prefs = prefs();
        final SharedPreferences.Editor editor = prefs.edit();
        if (prefs.getAll().size() >= MAX_MESSAGES) {
            editor.clear();
        }
        editor.putString(key(edited), array.toString()).apply();
    }

    /** Earlier texts, oldest first. */
    public static ArrayList<String> versions(MessageObject message) {
        final ArrayList<String> result = new ArrayList<>();
        if (message == null || message.messageOwner == null) {
            return result;
        }
        final String raw = prefs().getString(key(message), null);
        if (raw == null) {
            return result;
        }
        try {
            final JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                result.add(array.optString(i, ""));
            }
        } catch (Exception ignore) {
        }
        return result;
    }

    public static boolean has(MessageObject message) {
        return OxConfig.getBool("menu_history") && message != null && message.messageOwner != null
            && message.messageOwner.edit_date != 0 && !versions(message).isEmpty();
    }
}
