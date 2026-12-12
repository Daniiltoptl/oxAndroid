/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.app.Activity;
import android.text.TextUtils;

import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.BulletinFactory;

/**
 * Update check against the GitHub releases of this Android port (desktop: extera_update).
 * Only reads the latest release; the APK is opened on GitHub and installed by the system.
 */
public final class OxUpdate {

    public static final String KEY_AUTO = "auto_update"; // 0 = check on start, 2 = off (desktop values)
    private static final String RELEASES_API = "https://api.github.com/repos/Daniiltoptl/oxAndroid/releases/latest";
    private static final String RELEASES_PAGE = "https://github.com/Daniiltoptl/oxAndroid/releases/latest";
    private static final String KEY_LAST_CHECK = "ox_update_last_check";
    private static final long AUTO_INTERVAL = 24 * 60 * 60 * 1000L;

    private static volatile boolean checking;

    private OxUpdate() {
    }

    public static boolean autoEnabled() {
        return OxConfig.getInt(KEY_AUTO) != 2;
    }

    /** Called from LaunchActivity.onResume: at most once a day, silent when up to date. */
    public static void checkAutomatically(Activity activity) {
        if (!autoEnabled()) {
            return;
        }
        final long now = System.currentTimeMillis();
        final long last = OxConfig.prefs().getLong(KEY_LAST_CHECK, 0);
        if (Math.abs(now - last) < AUTO_INTERVAL) {
            return;
        }
        OxConfig.prefs().edit().putLong(KEY_LAST_CHECK, now).apply();
        check(activity, false);
    }

    /** Manual check from settings: reports "latest" and failures too. */
    public static void check(Activity activity, boolean manual) {
        if (checking || activity == null) {
            return;
        }
        checking = true;
        Utilities.globalQueue.postRunnable(() -> {
            final int[] code = new int[1];
            final String body = OxBadges.fetch(RELEASES_API, null, code);
            String tag = null;
            String page = RELEASES_PAGE;
            String notes = null;
            if (body != null) {
                try {
                    final JSONObject json = new JSONObject(body);
                    tag = json.optString("tag_name", null);
                    page = json.optString("html_url", RELEASES_PAGE);
                    notes = json.optString("body", null);
                } catch (Exception ignore) {
                }
            }
            final String fTag = tag;
            final String fPage = page;
            final String fNotes = notes;
            final boolean noReleases = code[0] == 404;
            AndroidUtilities.runOnUIThread(() -> {
                checking = false;
                if (activity.isFinishing()) {
                    return;
                }
                if (fTag != null && isNewer(fTag, BuildVars.BUILD_VERSION_STRING)) {
                    showUpdate(activity, fTag, fPage, fNotes);
                } else if (manual) {
                    if (fTag != null || noReleases) {
                        BulletinFactory.global().createSimpleBulletin(R.raw.done, LocaleController.getString(R.string.OxUpdatesLatest)).show();
                    } else {
                        BulletinFactory.global().createErrorBulletin(LocaleController.getString(R.string.OxUpdatesFailed)).show();
                    }
                }
            });
        });
    }

    private static void showUpdate(Activity activity, String tag, String page, String notes) {
        final StringBuilder message = new StringBuilder(LocaleController.formatString(R.string.OxUpdateAvailable, tag));
        if (!TextUtils.isEmpty(notes)) {
            final String trimmed = notes.length() > 1500 ? notes.substring(0, 1500) + "…" : notes;
            message.append("\n\n").append(trimmed);
        }
        new AlertDialog.Builder(activity)
            .setTitle(LocaleController.getString(R.string.OxUpdate))
            .setMessage(message.toString())
            .setPositiveButton(LocaleController.getString(R.string.OxUpdateOpen), (d, w) -> Browser.openUrl(activity, page))
            .setNegativeButton(LocaleController.getString(R.string.Cancel), null)
            .show();
    }

    /** Compares dotted versions ("v1.2.10" > "1.2.9"); non-numeric parts are ignored. */
    static boolean isNewer(String remote, String local) {
        final int[] r = parse(remote);
        final int[] l = parse(local);
        for (int i = 0; i < Math.max(r.length, l.length); i++) {
            final int a = i < r.length ? r[i] : 0;
            final int b = i < l.length ? l[i] : 0;
            if (a != b) {
                return a > b;
            }
        }
        return false;
    }

    private static int[] parse(String version) {
        if (version == null) {
            return new int[0];
        }
        final String[] parts = version.replaceAll("[^0-9.]", " ").trim().split("[ .]+");
        int count = 0;
        final int[] out = new int[parts.length];
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            try {
                out[count++] = Integer.parseInt(part);
            } catch (NumberFormatException ignore) {
            }
        }
        final int[] result = new int[count];
        System.arraycopy(out, 0, result, 0, count);
        return result;
    }
}
