/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Intent;
import android.text.TextUtils;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.oxdesktop.OxConfig;
import org.oxdesktop.plugins.OxPluginInstall;
import org.oxdesktop.plugins.OxPlugins;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

/** Plugin manager (desktop extera_plugins_ui): engine options, install from a file, plugin list. */
public class OxPluginsActivity extends UniversalFragment {

    private static final int REQUEST_PICK_PLUGIN = 0x0A1E;

    private static final int ID_ENGINE = 1;
    private static final int ID_SAFE_MODE = 2;
    private static final int ID_UNKNOWN_SOURCES = 3;
    private static final int ID_INSTALL = 4;
    private static final int ID_LOG = 5;
    private static final int ID_PLUGIN = 100;

    private JSONArray plugins;
    private boolean loading = true;
    private final Runnable changed = this::refresh;

    @Override
    public boolean onFragmentCreate() {
        OxPlugins.addListener(changed);
        refresh();
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        OxPlugins.removeListener(changed);
        super.onFragmentDestroy();
    }

    private void refresh() {
        OxPlugins.list(result -> {
            plugins = result;
            loading = false;
            if (listView != null && listView.adapter != null) {
                listView.adapter.update(true);
            }
        });
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.OxPlugins);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.OxPluginsEngineHeader)));
        items.add(UItem.asCheck(ID_ENGINE, getString(R.string.OxPluginsEngine)).setChecked(OxPlugins.engineEnabled()));
        items.add(UItem.asCheck(ID_SAFE_MODE, getString(R.string.OxPluginsSafeMode)).setChecked(OxPlugins.safeMode()));
        items.add(UItem.asCheck(ID_UNKNOWN_SOURCES, getString(R.string.OxPluginsUnknownSources)).setChecked(OxConfig.getBool(OxPlugins.KEY_UNKNOWN_SOURCES)));
        items.add(UItem.asShadow(getString(R.string.OxPluginsSafeModeInfo)));

        items.add(UItem.asButton(ID_INSTALL, R.drawable.msg_add, getString(R.string.OxPluginsInstallFile)));
        items.add(UItem.asButton(ID_LOG, R.drawable.msg_log, getString(R.string.OxPluginsLog)));
        items.add(UItem.asShadow(getString(R.string.OxPluginsInstallInfo)));

        items.add(UItem.asHeader(getString(R.string.OxPluginsInstalledHeader)));
        if (OxPlugins.unavailableReason() != null) {
            items.add(UItem.asShadow(formatString(R.string.OxPluginsUnavailable, OxPlugins.unavailableReason())));
        } else if (loading) {
            items.add(UItem.asShadow(getString(R.string.Loading)));
        } else if (plugins == null || plugins.length() == 0) {
            items.add(UItem.asShadow(getString(R.string.OxPluginsEmpty)));
        } else {
            for (int i = 0; i < plugins.length(); i++) {
                final JSONObject p = plugins.optJSONObject(i);
                if (p == null) {
                    continue;
                }
                String title = p.optString("name");
                if (!TextUtils.isEmpty(p.optString("version"))) {
                    title += " " + p.optString("version");
                }
                items.add(UItem.asButtonCheck(ID_PLUGIN + i, title, subtitle(p)).setChecked(p.optBoolean("enabled")));
            }
            items.add(UItem.asShadow(getString(R.string.OxPluginsSecurityNote)));
        }
    }

    static CharSequence subtitle(JSONObject p) {
        if (!TextUtils.isEmpty(p.optString("blocked"))) {
            return getString(p.optString("blocked").startsWith("UNKNOWN_SOURCE") ? R.string.OxPluginsBlockedUnknown : R.string.OxPluginsBlocked);
        }
        if (!TextUtils.isEmpty(p.optString("error"))) {
            return getString(R.string.OxPluginsCrashed);
        }
        final StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(p.optString("author"))) {
            sb.append(p.optString("author"));
        }
        final String description = p.optString("description");
        if (!TextUtils.isEmpty(description)) {
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(description.replace('\n', ' '));
        }
        if (sb.length() == 0) {
            sb.append(p.optString("id"));
        }
        return sb.length() > 120 ? sb.substring(0, 120) + "…" : sb.toString();
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        switch (item.id) {
            case ID_ENGINE:
                OxConfig.toggle(OxPlugins.KEY_ENABLED);
                applyOptions();
                return;
            case ID_SAFE_MODE:
                OxConfig.toggle(OxPlugins.KEY_SAFE_MODE);
                applyOptions();
                return;
            case ID_UNKNOWN_SOURCES:
                if (!OxConfig.getBool(OxPlugins.KEY_UNKNOWN_SOURCES)) {
                    new AlertDialog.Builder(getContext(), getResourceProvider())
                        .setTitle(getString(R.string.OxPluginsUnknownSources))
                        .setMessage(getString(R.string.OxPluginsUnknownSourcesWarning))
                        .setPositiveButton(getString(R.string.OxPluginsEnableAnyway), (d, w) -> {
                            OxConfig.setBoolean(OxPlugins.KEY_UNKNOWN_SOURCES, true);
                            applyOptions();
                        })
                        .setNegativeButton(getString(R.string.Cancel), null)
                        .show();
                } else {
                    OxConfig.setBoolean(OxPlugins.KEY_UNKNOWN_SOURCES, false);
                    applyOptions();
                }
                return;
            case ID_INSTALL:
                pickFile();
                return;
            case ID_LOG:
                showLog();
                return;
        }
        if (item.id >= ID_PLUGIN && plugins != null) {
            final JSONObject p = plugins.optJSONObject(item.id - ID_PLUGIN);
            if (p == null) {
                return;
            }
            final boolean switchClick = LocaleController.isRTL ? x <= dp(76) : x >= view.getMeasuredWidth() - dp(76);
            if (switchClick) {
                OxPlugins.setEnabled(p.optString("id"), !p.optBoolean("enabled"), result -> {
                    if (!TextUtils.isEmpty(result.optString("error")) || !TextUtils.isEmpty(result.optString("blocked"))) {
                        BulletinFactory.of(this).createErrorBulletin(formatString(R.string.OxPluginsLoadFailed, p.optString("name"))).show();
                    }
                    refresh();
                });
            } else {
                presentFragment(new OxPluginSettingsActivity(p.optString("id")));
            }
        }
    }

    private void applyOptions() {
        listView.adapter.update(true);
        OxPlugins.reload(this::refresh);
    }

    private void pickFile() {
        try {
            final Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, REQUEST_PICK_PLUGIN);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_PICK_PLUGIN && resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
            OxPluginInstall.installFromUri(this, data.getData());
        }
    }

    private void showLog() {
        final String log = OxPlugins.logText();
        final String text = TextUtils.isEmpty(log) ? getString(R.string.OxPluginsLogEmpty) : log;
        new AlertDialog.Builder(getContext(), getResourceProvider())
            .setTitle(getString(R.string.OxPluginsLog))
            .setMessage(text.length() > 6000 ? "…" + text.substring(text.length() - 6000) : text)
            .setPositiveButton(getString(R.string.Copy), (d, w) -> {
                AndroidUtilities.addToClipboard(log);
                BulletinFactory.of(this).createCopyBulletin(getString(R.string.TextCopied)).show();
            })
            .setNegativeButton(getString(R.string.Close), null)
            .show();
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
