/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Draft history (desktop shadow_drafts_enabled): while you type, versions of the message field are kept
 * per chat for this session, so text that was erased or sent by mistake can be put back.
 */
public final class OxDrafts {

    private static final int MAX_REVISIONS = 15;
    private static final long SAVE_INTERVAL_MS = 3000;
    private static final int MIN_LENGTH = 4;

    private static final HashMap<Long, ArrayList<String>> history = new HashMap<>();
    private static final HashMap<Long, Long> lastSave = new HashMap<>();

    private OxDrafts() {
    }

    public static boolean enabled() {
        return OxConfig.getBool("shadow_drafts_enabled");
    }

    public static void onTextChanged(long dialogId, CharSequence text) {
        if (!enabled() || dialogId == 0 || text == null) {
            return;
        }
        final String value = text.toString().trim();
        if (value.length() < MIN_LENGTH) {
            return;
        }
        final long now = SystemClock.elapsedRealtime();
        final ArrayList<String> list = history.computeIfAbsent(dialogId, k -> new ArrayList<>());
        final Long last = lastSave.get(dialogId);
        if (!list.isEmpty()) {
            final String top = list.get(0);
            if (top.equals(value)) {
                return;
            }
            // Typing on: the newest revision grows instead of adding one per keystroke.
            if (last != null && now - last < SAVE_INTERVAL_MS && (value.startsWith(top) || top.startsWith(value))) {
                if (value.length() >= top.length()) {
                    list.set(0, value);
                }
                return;
            }
        }
        list.remove(value);
        list.add(0, value);
        while (list.size() > MAX_REVISIONS) {
            list.remove(list.size() - 1);
        }
        lastSave.put(dialogId, now);
    }

    /** Newest first. */
    public static ArrayList<String> revisions(long dialogId) {
        final ArrayList<String> list = history.get(dialogId);
        return list == null ? new ArrayList<>() : new ArrayList<>(list);
    }
}
