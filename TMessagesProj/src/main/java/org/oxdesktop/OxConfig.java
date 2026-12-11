/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;

/**
 * oxDesktop settings, kept apart from Telegram's own preferences.
 * Key names follow the desktop client (extera_config) where a setting exists there too.
 */
public final class OxConfig {

    private static final String PREFS = "oxconfig";

    public static final String KEY_BADGES_ENABLED = "badges_enabled";
    public static final String KEY_EXTERA_BADGES = "extera_badges";

    private OxConfig() {
    }

    public static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Show oxDesktop / exteraGram badges next to names. */
    public static boolean badgesEnabled() {
        return prefs().getBoolean(KEY_BADGES_ENABLED, true);
    }

    /** Also ask api.exteragram.app for badges of profiles that are not in the oxDesktop registry. */
    public static boolean exteraBadgesEnabled() {
        return prefs().getBoolean(KEY_EXTERA_BADGES, true);
    }

    public static void setBoolean(String key, boolean value) {
        prefs().edit().putBoolean(key, value).apply();
    }
}
