/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

import java.util.HashMap;
import java.util.Map;

/**
 * oxDesktop settings, kept apart from Telegram's own preferences.
 * Keys and defaults follow the desktop client (extera/extera_config.cpp), so that settings
 * exported on one platform mean the same on the other. Android-only keys are prefixed "android_".
 */
public final class OxConfig {

    private static final String PREFS = "oxconfig";

    public static final String KEY_BADGES_ENABLED = "android_badges_enabled";
    public static final String KEY_EXTERA_BADGES = "android_extera_badges";

    private static final Map<String, Object> DEFAULTS = new HashMap<>();

    static {
        // Android-only
        DEFAULTS.put(KEY_BADGES_ENABLED, true);
        DEFAULTS.put(KEY_EXTERA_BADGES, true);
        // Ghost mode (desktop defaults)
        DEFAULTS.put("ghost_mode", true);
        DEFAULTS.put("ghost_hide_online", true);
        DEFAULTS.put("ghost_hide_read_channels", true);
        DEFAULTS.put("ghost_hide_read_groups", true);
        DEFAULTS.put("ghost_hide_read_pms", true);
        DEFAULTS.put("ghost_hide_typing", true);
        DEFAULTS.put("lastseen_local", true);
        // General
        DEFAULTS.put("disable_number_rounding", false);
        DEFAULTS.put("time_with_seconds", true);
        DEFAULTS.put("filter_zalgo", true);
        DEFAULTS.put("relative_last_seen", false);
        DEFAULTS.put("hide_phone", true);
        DEFAULTS.put("show_id_dc", 1);
        DEFAULTS.put("hide_archive", false);
        // Chats
        DEFAULTS.put("disable_greeting_sticker", false);
        DEFAULTS.put("hide_share_button", false);
        DEFAULTS.put("edited_icon", true);
        DEFAULTS.put("disable_telegram_ai", false);
        DEFAULTS.put("telegram_ai_editor", true);
        DEFAULTS.put("telegram_ai_summaries", true);
        DEFAULTS.put("sticker_size", 14);
        DEFAULTS.put("sticker_time", 0);
        DEFAULTS.put("forward_count", true);
        DEFAULTS.put("comma_after_mention", false);
        DEFAULTS.put("hide_copy_toast", false);
        DEFAULTS.put("disable_markdown", false);
        DEFAULTS.put("show_report_button", false);
        DEFAULTS.put("anti_delete", true);
        DEFAULTS.put("deleted_mark_text", "Удалено");
        DEFAULTS.put("deleted_mark_color", "#e53935");
        DEFAULTS.put("deleted_opacity", 30);
        // Updates
        DEFAULTS.put("auto_update", 1);
    }

    private OxConfig() {
    }

    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean getBool(String key) {
        final Object def = DEFAULTS.get(key);
        return prefs().getBoolean(key, def instanceof Boolean && (Boolean) def);
    }

    public static int getInt(String key) {
        final Object def = DEFAULTS.get(key);
        return prefs().getInt(key, def instanceof Integer ? (Integer) def : 0);
    }

    public static String getString(String key) {
        final Object def = DEFAULTS.get(key);
        return prefs().getString(key, def instanceof String ? (String) def : "");
    }

    public static void setBoolean(String key, boolean value) {
        prefs().edit().putBoolean(key, value).apply();
    }

    public static void setInt(String key, int value) {
        prefs().edit().putInt(key, value).apply();
    }

    public static void toggle(String key) {
        setBoolean(key, !getBool(key));
    }

    /** Show oxDesktop / exteraGram badges next to names. */
    public static boolean badgesEnabled() {
        return getBool(KEY_BADGES_ENABLED);
    }

    /** Also ask api.exteragram.app for badges of profiles that are not in the oxDesktop registry. */
    public static boolean exteraBadgesEnabled() {
        return getBool(KEY_EXTERA_BADGES);
    }
}
