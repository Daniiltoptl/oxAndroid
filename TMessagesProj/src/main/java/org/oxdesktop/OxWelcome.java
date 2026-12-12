/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.app.Activity;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.AlertDialog;

/** One-time welcome window (desktop extera_welcome / welcome_shown). */
public final class OxWelcome {

    private static boolean shownThisRun;

    private OxWelcome() {
    }

    public static void showIfNeeded(Activity activity) {
        if (shownThisRun || activity == null || activity.isFinishing() || OxConfig.getBool("welcome_shown")) {
            return;
        }
        if (!UserConfig.getInstance(UserConfig.selectedAccount).isClientActivated()) {
            return;
        }
        shownThisRun = true;
        OxConfig.setBoolean("welcome_shown", true);
        final String text = LocaleController.getString(R.string.OxWelcomeSupported) + "\n\n"
            + LocaleController.getString(R.string.OxWelcomeFeatures) + "\n\n"
            + LocaleController.getString(R.string.OxWelcomeHelp);
        try {
            new AlertDialog.Builder(activity)
                .setTitle("oxDesktop")
                .setMessage(text)
                .setPositiveButton(LocaleController.getString(R.string.OxWelcomeContinue), null)
                .setNeutralButton(LocaleController.getString(R.string.OxChannel), (d, w) -> Browser.openUrl(activity, "https://t.me/oxDesktop"))
                .setNegativeButton("GitHub", (d, w) -> Browser.openUrl(activity, "https://github.com/Daniiltoptl/oxAndroid"))
                .show();
        } catch (Throwable ignore) {
        }
    }
}
