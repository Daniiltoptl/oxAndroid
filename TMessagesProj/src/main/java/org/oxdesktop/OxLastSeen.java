/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Local online history from the desktop (extera_lastseen.cpp, lastseen_local): the client
 * remembers when it saw a user online and shows that time when the server hides the status.
 */
public final class OxLastSeen {

    public static final String KEY_ENABLED = "lastseen_local";
    private static final String PREFS = "oxlastseen";
    private static final int MAX_ENTRIES = 5000;

    private static final Object lock = new Object();
    private static HashMap<String, Integer> values;
    private static boolean saveScheduled;

    private OxLastSeen() {
    }

    public static boolean enabled() {
        return OxConfig.getBool(KEY_ENABLED);
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static HashMap<String, Integer> values() {
        if (values == null) {
            values = new HashMap<>();
            try {
                final JSONObject json = new JSONObject(prefs().getString("values", "{}"));
                final Iterator<String> keys = json.keys();
                while (keys.hasNext()) {
                    final String key = keys.next();
                    final int time = json.optInt(key);
                    if (time > 0) {
                        values.put(key, time);
                    }
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        return values;
    }

    private static boolean tracked(TLRPC.User user) {
        return user != null && !user.bot && !user.self && !UserObject.isService(user.id) && !UserObject.isDeleted(user);
    }

    /** Remembers that the user is online now (status from the server). */
    public static void observe(int account, TLRPC.User user, int now) {
        if (!enabled() || !tracked(user) || now <= 0) {
            return;
        }
        final String key = account + ":" + user.id;
        synchronized (lock) {
            final HashMap<String, Integer> map = values();
            final Integer old = map.get(key);
            if (old != null && old >= now - 30) {
                return;
            }
            map.put(key, now);
            if (map.size() > MAX_ENTRIES) {
                final ArrayList<Map.Entry<String, Integer>> entries = new ArrayList<>(map.entrySet());
                Collections.sort(entries, (a, b) -> Integer.compare(b.getValue(), a.getValue()));
                map.clear();
                for (int i = 0; i < MAX_ENTRIES; i++) {
                    map.put(entries.get(i).getKey(), entries.get(i).getValue());
                }
            }
            if (!saveScheduled) {
                saveScheduled = true;
                Utilities.globalQueue.postRunnable(OxLastSeen::save, 3000);
            }
        }
    }

    /** The last time this client saw the user online, or 0. */
    public static int observed(int account, TLRPC.User user) {
        if (!enabled() || !tracked(user)) {
            return 0;
        }
        synchronized (lock) {
            final Integer time = values().get(account + ":" + user.id);
            return time != null ? time : 0;
        }
    }

    private static void save() {
        final String json;
        synchronized (lock) {
            saveScheduled = false;
            json = new JSONObject(new HashMap<String, Object>(values())).toString();
        }
        prefs().edit().putString("values", json).apply();
    }
}
