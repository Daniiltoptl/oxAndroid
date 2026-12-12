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
        if (shownThisRun || activity == null || activity.isFinishing()) {
            return;
        }
        if (!UserConfig.getInstance(UserConfig.selectedAccount).isClientActivated()) {
            return;
        }
        if (OxConfig.getBool("welcome_shown")) {
            showChangelogIfNeeded(activity);
            return;
        }
        shownThisRun = true;
        OxConfig.setBoolean("welcome_shown", true);
        OxConfig.setString("changelog_seen_version", org.telegram.messenger.BuildVars.BUILD_VERSION_STRING);
        final String text = LocaleController.getString(R.string.OxWelcomeSupported) + "\n\n"
            + LocaleController.getString(R.string.OxWelcomeFeatures) + "\n\n"
            + LocaleController.getString(R.string.OxWelcomeHelp);
        try {
            new AlertDialog.Builder(activity)
                .setTitle("oxDesktop")
                .setMessage(text)
                .setPositiveButton(LocaleController.getString(R.string.OxWelcomeContinue), null)
                .setNeutralButton(LocaleController.getString(R.string.OxChannel), (d, w) -> Browser.openUrl(activity, "https://t.me/oxDesktop"))
                .setNegativeButton(LocaleController.getString(R.string.OxWizardSetup), (d, w) -> showWizard(activity))
                .show();
        } catch (Throwable ignore) {
        }
    }

    /** Basic settings step of the desktop's first-run wizard. */
    private static void showWizard(Activity activity) {
        final String[] keys = {OxProfile.KEY_HIDE_PHONE, "time_with_seconds", "chars_counter"};
        final int[] titles = {R.string.OxHidePhone, R.string.OxTimeSeconds, R.string.OxCharsCounter};
        final android.widget.LinearLayout layout = new android.widget.LinearLayout(activity);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            final org.telegram.ui.Cells.CheckBoxCell cell = new org.telegram.ui.Cells.CheckBoxCell(activity, org.telegram.ui.Cells.CheckBoxCell.TYPE_CHECK_BOX_DEFAULT, null);
            cell.setBackground(org.telegram.ui.ActionBar.Theme.getSelectorDrawable(false));
            cell.setText(LocaleController.getString(titles[i]), "", OxConfig.getBool(key), false);
            cell.setOnClickListener(v -> {
                OxConfig.toggle(key);
                cell.setChecked(OxConfig.getBool(key), true);
            });
            layout.addView(cell, org.telegram.ui.Components.LayoutHelper.createLinear(org.telegram.ui.Components.LayoutHelper.MATCH_PARENT, 48));
        }
        try {
            new AlertDialog.Builder(activity)
                .setTitle(LocaleController.getString(R.string.OxWizardSettings))
                .setMessage(LocaleController.getString(R.string.OxWizardSettingsAbout))
                .setView(layout)
                .setPositiveButton(LocaleController.getString(R.string.OxWizardFinish), null)
                .show();
        } catch (Throwable ignore) {
        }
    }

    /** "What's new" once after an update (desktop extera_changelog / changelog_seen). */
    private static void showChangelogIfNeeded(Activity activity) {
        final String current = org.telegram.messenger.BuildVars.BUILD_VERSION_STRING;
        final String seen = OxConfig.getString("changelog_seen_version");
        OxConfig.setString("changelog_seen_version", current);
        if (seen.isEmpty() || seen.equals(current)) {
            return;
        }
        shownThisRun = true;
        try {
            new AlertDialog.Builder(activity)
                .setTitle("oxDesktop")
                .setMessage(LocaleController.formatString(R.string.OxUpdatedTo, org.telegram.messenger.BuildVars.BUILD_VERSION_STRING))
                .setPositiveButton(LocaleController.getString(R.string.OxWhatsNew), (d, w) -> Browser.openUrl(activity, "https://t.me/oxDesktop_Cl"))
                .setNegativeButton(LocaleController.getString(R.string.Close), null)
                .show();
        } catch (Throwable ignore) {
        }
    }
}
