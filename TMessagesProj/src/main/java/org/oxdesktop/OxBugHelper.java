/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.os.Build;
import android.text.Editable;
import android.widget.EditText;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;

import java.util.Locale;

/**
 * Bug report helper (desktop smart_bug_report_helper): while a message mentions a bug or a crash,
 * offers once to append the client version and the Android version to it.
 */
public final class OxBugHelper {

    private static final String[] MARKERS = {"баг", "bug", "ошибка", "вылетает", "краш", "crash", "не работает"};

    private static boolean shownForCurrentText;

    private OxBugHelper() {
    }

    public static void onTextChanged(BaseFragment fragment, EditText field, Editable text) {
        if (text == null || text.length() == 0) {
            shownForCurrentText = false;
            return;
        }
        if (shownForCurrentText || fragment == null || field == null || !OxConfig.getBool("smart_bug_report_helper")) {
            return;
        }
        final String lower = text.toString().toLowerCase(Locale.ROOT);
        if (lower.contains("техн") || lower.contains("oxdesktop")) {
            return;
        }
        boolean matches = false;
        for (String marker : MARKERS) {
            if (lower.contains(marker)) {
                matches = true;
                break;
            }
        }
        if (!matches) {
            return;
        }
        shownForCurrentText = true;
        BulletinFactory.of(fragment).createSimpleBulletin(R.raw.info,
            LocaleController.getString(R.string.OxBugHelper),
            LocaleController.getString(R.string.OxBugHelperInsert),
            () -> insert(field)).show();
    }

    private static void insert(EditText field) {
        final String info = "\n\n" + LocaleController.getString(R.string.OxBugHelperClient) + ": oxDesktop for Android " + BuildVars.BUILD_VERSION_STRING
            + "\n" + LocaleController.getString(R.string.OxBugHelperOs) + ": Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ", "
            + (Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "?") + "), " + Build.MANUFACTURER + " " + Build.MODEL;
        final Editable editable = field.getText();
        if (editable == null) {
            return;
        }
        editable.append(info);
        field.setSelection(editable.length());
    }
}
