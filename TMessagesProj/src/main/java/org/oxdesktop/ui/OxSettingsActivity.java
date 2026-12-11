/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.LocaleController.getString;

import android.view.View;

import org.oxdesktop.OxBadges;
import org.oxdesktop.OxConfig;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** "oxDesktop" section of the settings. Sections follow the desktop client. */
public class OxSettingsActivity extends UniversalFragment {

    private static final String SOURCE_URL = "https://github.com/Daniiltoptl/oxAndroid";
    private static final String DESKTOP_URL = "https://github.com/nanodevmc/oxDesktop";

    private static final int ID_BADGES = 1;
    private static final int ID_EXTERA_BADGES = 2;
    private static final int ID_SOURCE = 10;
    private static final int ID_DESKTOP = 11;

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.OxSettings);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.OxBadgesHeader)));
        final boolean badges = OxConfig.badgesEnabled();
        items.add(UItem.asCheck(ID_BADGES, getString(R.string.OxBadgesShow)).setChecked(badges));
        items.add(UItem.asCheck(ID_EXTERA_BADGES, getString(R.string.OxBadgesExtera)).setChecked(OxConfig.exteraBadgesEnabled()).setEnabled(badges));
        items.add(UItem.asShadow(getString(R.string.OxBadgesInfo)));

        items.add(UItem.asHeader(getString(R.string.OxAboutHeader)));
        items.add(UItem.asButton(ID_SOURCE, getString(R.string.OxSourceCode), "GitHub"));
        items.add(UItem.asButton(ID_DESKTOP, getString(R.string.OxDesktopClient), "GitHub"));
        items.add(UItem.asShadow("oxDesktop for Android " + BuildVars.BUILD_VERSION_STRING));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_BADGES:
                OxConfig.setBoolean(OxConfig.KEY_BADGES_ENABLED, !OxConfig.badgesEnabled());
                OxBadges.onSettingsChanged();
                listView.adapter.update(true);
                break;
            case ID_EXTERA_BADGES:
                if (!OxConfig.badgesEnabled()) {
                    return;
                }
                OxConfig.setBoolean(OxConfig.KEY_EXTERA_BADGES, !OxConfig.exteraBadgesEnabled());
                OxBadges.onSettingsChanged();
                listView.adapter.update(true);
                break;
            case ID_SOURCE:
                Browser.openUrl(getContext(), SOURCE_URL);
                break;
            case ID_DESKTOP:
                Browser.openUrl(getContext(), DESKTOP_URL);
                break;
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
