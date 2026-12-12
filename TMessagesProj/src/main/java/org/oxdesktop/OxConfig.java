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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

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
        DEFAULTS.put("double_click_incoming", 0);
        DEFAULTS.put("online_indicator", true);
        DEFAULTS.put("remove_message_tail", false);
        DEFAULTS.put("polls_in_pm", true);
        DEFAULTS.put("always_send_hd", true);
        DEFAULTS.put("hide_all_chats", false);
        DEFAULTS.put("folder_counter", 0);
        DEFAULTS.put("bottom_button", 0);
        DEFAULTS.put("default_forward_mode", 0);
        DEFAULTS.put("quote_reply", false);
        DEFAULTS.put("hide_send_as", false);
        DEFAULTS.put("chars_counter", true);
        DEFAULTS.put("name_accent", false);
        DEFAULTS.put("unlimited_recent_stickers", true);
        DEFAULTS.put("auto_update", 0);
        DEFAULTS.put("pause_on_minimize_video", false);
        DEFAULTS.put("pause_on_minimize_voice", false);
        DEFAULTS.put("pause_on_minimize_round", false);
        DEFAULTS.put("ocr_enabled", true);
        DEFAULTS.put("ocr_show_button", true);
        DEFAULTS.put("video_seek_step", 5);
        DEFAULTS.put("amoled_pure_black", false);
        DEFAULTS.put("hide_reactions_private", false);
        DEFAULTS.put("hide_reactions_groups", false);
        DEFAULTS.put("hide_reactions_channels", false);
        DEFAULTS.put("double_click_outgoing", 0);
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
        DEFAULTS.put("avatar_corners", 28);
        DEFAULTS.put("welcome_shown", false);
        DEFAULTS.put("monet_colors", false);
        DEFAULTS.put("menu_repeat", false);
        DEFAULTS.put("menu_details", true);
        DEFAULTS.put("menu_copy_photo", true);
        DEFAULTS.put("menu_clean_link", true);
        DEFAULTS.put("pitch_preserved_speed", true);
        DEFAULTS.put("streamer_mode", false);
        DEFAULTS.put("streamer_capture", 0);
        DEFAULTS.put("streamer_phone", 0);
        DEFAULTS.put("streamer_username", 0);
        DEFAULTS.put("streamer_name", true);
        DEFAULTS.put("streamer_id", 0);
        DEFAULTS.put("streamer_avatar", true);
        DEFAULTS.put("streamer_shown", "");
        DEFAULTS.put("streamer_hidden", "");
        DEFAULTS.put("feed_include_archived", true);
        DEFAULTS.put("feed_hidden", "");
        DEFAULTS.put("feed_in_menu", true);
        DEFAULTS.put("feed_unread_counter", true);
        DEFAULTS.put("single_corner_radius", true);
        DEFAULTS.put("audio_looper_enabled", true);
        DEFAULTS.put("shadow_drafts_enabled", true);
        DEFAULTS.put("full_members", true);
        DEFAULTS.put("lyrics_quote_card", true);
        DEFAULTS.put("changelog_seen_version", "");
        DEFAULTS.put("ai_chat_streaming", true);
        DEFAULTS.put("poll_results_before_voting", false);
        DEFAULTS.put("sender_mini_avatars", false);
        DEFAULTS.put("inline_math", true);
        DEFAULTS.put("feed_categories", "");
        DEFAULTS.put("feed_category", 0);
        DEFAULTS.put("menu_history", true);
        DEFAULTS.put("menu_ip_info", true);
        DEFAULTS.put("queue_reply", true);
        DEFAULTS.put("wide_posts", false);
        DEFAULTS.put("ws_proxy", false);
        DEFAULTS.put("md3_switches", true);
        DEFAULTS.put("md3_sliders", true);
        DEFAULTS.put("ws_proxy_secret", "");
        DEFAULTS.put("ws_proxy_port", 0);
        DEFAULTS.put("ws_proxy_auto", true);
        DEFAULTS.put("ws_proxy_auto_timeout_ms", 7500);
        DEFAULTS.put("menu_quick_row", false);
        DEFAULTS.put("menu_quick_items", "reply,delete,copy,forward,pin");
        DEFAULTS.put("smart_bug_report_helper", true);
        DEFAULTS.put("static_reactions_enabled", false);
        DEFAULTS.put("gif_bot", "");
        DEFAULTS.put("hide_status", false);
        DEFAULTS.put("prefer_original_quality", true);
        DEFAULTS.put("translate_provider", 0);
        DEFAULTS.put("quote_deleted_text", true);
        DEFAULTS.put("streamer_full", false);
        DEFAULTS.put("streamer_profile", true);
        DEFAULTS.put("quote_deleted_author", true);
        DEFAULTS.put("static_reactions_list", "\u2764\ufe0f,\ud83d\udc4d,\ud83d\udd25,\ud83c\udf89,\ud83d\udc4f,\u26a1,\ud83e\udd70,\ud83d\ude02,\ud83e\udd29,\ud83d\ude4f");
        DEFAULTS.put("ai_chat_provider", 0);
        DEFAULTS.put("ai_chat_key", "");
        DEFAULTS.put("ai_chat_model", 0);
        DEFAULTS.put("ai_chat_custom_model", "");
        DEFAULTS.put("ai_chat_custom_url", "");
        DEFAULTS.put("ai_chat_role", 0);
        DEFAULTS.put("ai_chat_history", 3);
        DEFAULTS.put("ai_chat_temperature", 10);
        DEFAULTS.put("streamer_private_avatar", true);
        DEFAULTS.put("streamer_private_name", true);
        DEFAULTS.put("streamer_private_text", true);
        DEFAULTS.put("streamer_bots_avatar", true);
        DEFAULTS.put("streamer_bots_name", true);
        DEFAULTS.put("streamer_bots_text", true);
        DEFAULTS.put("streamer_groups_avatar", true);
        DEFAULTS.put("streamer_groups_name", true);
        DEFAULTS.put("streamer_groups_text", true);
        DEFAULTS.put("streamer_channels_avatar", false);
        DEFAULTS.put("streamer_channels_name", false);
        DEFAULTS.put("streamer_channels_text", true);
        // Updates
        DEFAULTS.put("auto_update", 1);
        // Plugins (desktop keys and defaults)
        DEFAULTS.put("plugins_enabled", true);
        DEFAULTS.put("plugins_safe_mode", false);
        DEFAULTS.put("plugins_unknown_sources", false);
        DEFAULTS.put("plugins_no_auto_safe", false);
    }

    private OxConfig() {
    }

    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** oxDesktop avatar_corners: 0 (square) .. 28 (circle), scaled to an avatar of sizeDp. */
    /** gif_bot: the inline bot for GIF search; empty means the server default (@gif). */
    public static String gifBot(String fallback) {
        String bot = getString("gif_bot").trim();
        while (bot.startsWith("@")) {
            bot = bot.substring(1);
        }
        return bot.isEmpty() ? fallback : bot;
    }

    public static int avatarRadius(int sizeDp) {
        final int corners = Math.max(0, Math.min(28, getInt("avatar_corners")));
        return org.telegram.messenger.AndroidUtilities.dp(sizeDp / 2f * corners / 28f);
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

    public static void setString(String key, String value) {
        prefs().edit().putString(key, value).apply();
    }

    public static void toggle(String key) {
        setBoolean(key, !getBool(key));
    }

    /** Settings as JSON with the desktop's key names (Config::exportJson). */
    public static String exportJson() {
        final JSONObject json = new JSONObject();
        try {
            for (Map.Entry<String, Object> e : new TreeMap<>(DEFAULTS).entrySet()) {
                final Object def = e.getValue();
                final String key = e.getKey();
                if ("ai_chat_key".equals(key)) {
                    continue; // never put the user's API key into an export
                }
                if (def instanceof Boolean) {
                    json.put(key, getBool(key));
                } else if (def instanceof Integer) {
                    json.put(key, getInt(key));
                } else {
                    json.put(key, getString(key));
                }
            }
            return json.toString(2);
        } catch (Exception e) {
            FileLog.e(e);
            return "{}";
        }
    }

    /**
     * Imports keys this client knows, like the desktop's Config::importJson; others (desktop-only
     * features) are ignored. Returns the number of applied keys, or -1 if it is not a JSON object.
     */
    public static int importJson(String text) {
        final JSONObject json;
        try {
            json = new JSONObject(text == null ? "" : text.trim());
        } catch (Exception e) {
            return -1;
        }
        final SharedPreferences.Editor editor = prefs().edit();
        int applied = 0;
        final Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            final String key = keys.next();
            final Object def = DEFAULTS.get(key);
            final Object value = json.opt(key);
            if (def instanceof Boolean && value instanceof Boolean) {
                editor.putBoolean(key, (Boolean) value);
            } else if (def instanceof Integer && value instanceof Number) {
                editor.putInt(key, ((Number) value).intValue());
            } else if (def instanceof String && value instanceof String) {
                editor.putString(key, (String) value);
            } else {
                continue;
            }
            applied++;
        }
        editor.apply();
        return applied;
    }

    /** Back to defaults. */
    public static void reset() {
        prefs().edit().clear().apply();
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
