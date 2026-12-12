/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.ui;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;

import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;
import org.oxdesktop.plugins.OxPlugins;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/** One plugin: on/off, errors, its create_settings() items, export and delete. */
public class OxPluginSettingsActivity extends UniversalFragment {

    private static final int ID_ENABLED = 1;
    private static final int ID_ERROR = 2;
    private static final int ID_TRUST = 3;
    private static final int ID_EXPORT = 4;
    private static final int ID_DELETE = 5;
    private static final int ID_SETTING = 1000;

    private final String pluginId;
    private JSONObject info;
    private JSONArray settings = new JSONArray();

    public OxPluginSettingsActivity(String pluginId) {
        this.pluginId = pluginId;
    }

    @Override
    public boolean onFragmentCreate() {
        refresh();
        return super.onFragmentCreate();
    }

    private void refresh() {
        OxPlugins.list(list -> {
            info = null;
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    final JSONObject p = list.optJSONObject(i);
                    if (p != null && pluginId.equals(p.optString("id"))) {
                        info = p;
                    }
                }
            }
            if (info != null && info.optBoolean("loaded") && info.optBoolean("has_settings")) {
                OxPlugins.settingsItems(pluginId, items -> {
                    settings = items;
                    update();
                });
            } else {
                settings = new JSONArray();
                update();
            }
        });
    }

    private void update() {
        if (actionBar != null && info != null) {
            actionBar.setTitle(info.optString("name"));
        }
        if (listView != null && listView.adapter != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected CharSequence getTitle() {
        return info != null ? info.optString("name") : getString(R.string.OxPlugins);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        if (info == null) {
            items.add(UItem.asShadow(getString(R.string.Loading)));
            return;
        }
        final StringBuilder about = new StringBuilder();
        if (!TextUtils.isEmpty(info.optString("version"))) {
            about.append(formatString(R.string.OxPluginsVersion, info.optString("version"))).append("\n");
        }
        if (!TextUtils.isEmpty(info.optString("author"))) {
            about.append(formatString(R.string.OxPluginsAuthor, info.optString("author"))).append("\n");
        }
        if (!TextUtils.isEmpty(info.optString("description"))) {
            about.append(info.optString("description")).append("\n");
        }
        about.append(getString(info.optBoolean("verified") ? R.string.OxPluginsVerified : R.string.OxPluginsTrustedBefore));

        items.add(UItem.asCheck(ID_ENABLED, getString(R.string.OxPluginsEnabled)).setChecked(info.optBoolean("enabled")));
        items.add(UItem.asShadow(about.toString()));

        final String blocked = info.optString("blocked");
        final String error = info.optString("error");
        if (!TextUtils.isEmpty(blocked)) {
            items.add(UItem.asShadow(getString(blocked.startsWith("UNKNOWN_SOURCE") ? R.string.OxPluginsBlockedUnknownInfo : R.string.OxPluginsBlocked) + "\n" + blocked));
            if (blocked.startsWith("UNKNOWN_SOURCE")) {
                items.add(UItem.asButton(ID_TRUST, getString(R.string.OxPluginsTrustFile)).red());
                items.add(UItem.asShadow(null));
            }
        } else if (!TextUtils.isEmpty(error)) {
            items.add(UItem.asButton(ID_ERROR, getString(R.string.OxPluginsShowError)).red());
            items.add(UItem.asShadow(getString(R.string.OxPluginsCrashedInfo)));
        }

        final JSONArray unsupported = info.optJSONArray("unsupported");
        if (unsupported != null && unsupported.length() > 0) {
            final StringBuilder list = new StringBuilder();
            for (int i = 0; i < unsupported.length(); i++) {
                list.append(i == 0 ? "" : ", ").append(unsupported.optString(i));
            }
            items.add(UItem.asShadow(formatString(R.string.OxPluginsUnsupported, list.toString())));
        }

        if (settings.length() > 0) {
            boolean open = false;
            for (int i = 0; i < settings.length(); i++) {
                final JSONObject s = settings.optJSONObject(i);
                if (s == null) {
                    continue;
                }
                final int id = ID_SETTING + s.optInt("index");
                final String text = s.optString("text");
                switch (s.optString("type")) {
                    case "header":
                        items.add(UItem.asHeader(text));
                        open = true;
                        break;
                    case "divider":
                        items.add(UItem.asShadow(TextUtils.isEmpty(text) ? null : text));
                        open = false;
                        break;
                    case "switch":
                        items.add(UItem.asCheck(id, text).setChecked(s.optBoolean("value")));
                        open = true;
                        break;
                    case "selector": {
                        final JSONArray choices = s.optJSONArray("items");
                        final int value = s.optInt("value");
                        final String label = choices != null && value >= 0 && value < choices.length() ? choices.optString(value) : String.valueOf(value);
                        items.add(UItem.asButton(id, text, label));
                        open = true;
                        break;
                    }
                    case "input":
                    case "edittext":
                        items.add(UItem.asButton(id, text, s.optString("value")));
                        open = true;
                        break;
                    case "text": {
                        final UItem item = UItem.asButton(id, text);
                        if (s.optBoolean("red")) {
                            item.red();
                        } else if (s.optBoolean("accent")) {
                            item.accent();
                        }
                        items.add(item);
                        open = true;
                        break;
                    }
                    default:
                        break;
                }
            }
            if (open) {
                items.add(UItem.asShadow(null));
            }
        }

        items.add(UItem.asButton(ID_EXPORT, R.drawable.msg_shareout, getString(R.string.OxPluginsExport)));
        items.add(UItem.asButton(ID_DELETE, R.drawable.msg_delete, getString(R.string.OxPluginsDelete)).red());
        items.add(UItem.asShadow(info.optString("file") + "\nSHA-256: " + info.optString("sha256")));
    }

    private JSONObject setting(int index) {
        for (int i = 0; i < settings.length(); i++) {
            final JSONObject s = settings.optJSONObject(i);
            if (s != null && s.optInt("index") == index) {
                return s;
            }
        }
        return null;
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (info == null) {
            return;
        }
        if (item.id >= ID_SETTING) {
            onSettingClick(item.id - ID_SETTING);
            return;
        }
        switch (item.id) {
            case ID_ENABLED:
                OxPlugins.setEnabled(pluginId, !info.optBoolean("enabled"), result -> {
                    if (!TextUtils.isEmpty(result.optString("error")) || !TextUtils.isEmpty(result.optString("blocked"))) {
                        BulletinFactory.of(this).createErrorBulletin(formatString(R.string.OxPluginsLoadFailed, info.optString("name"))).show();
                    }
                    refresh();
                    OxPlugins.notifyChanged();
                });
                break;
            case ID_ERROR: {
                final String error = info.optString("error");
                new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.OxPluginsCrashed))
                    .setMessage(error)
                    .setPositiveButton(getString(R.string.Copy), (d, w) -> AndroidUtilities.addToClipboard(error))
                    .setNegativeButton(getString(R.string.Close), null)
                    .show();
                break;
            }
            case ID_TRUST:
                new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.OxPluginsTrustFile))
                    .setMessage(getString(R.string.OxPluginsSecurityNote))
                    .setPositiveButton(getString(R.string.OxPluginsTrustFile), (d, w) -> OxPlugins.trustAndEnable(pluginId, result -> {
                        refresh();
                        OxPlugins.notifyChanged();
                    }))
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .show();
                break;
            case ID_EXPORT:
                export();
                break;
            case ID_DELETE:
                new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(getString(R.string.OxPluginsDelete))
                    .setMessage(formatString(R.string.OxPluginsDeleteConfirm, info.optString("name")))
                    .setPositiveButton(getString(R.string.Delete), (d, w) -> OxPlugins.delete(pluginId, () -> {
                        OxPlugins.notifyChanged();
                        finishFragment();
                    }))
                    .setNegativeButton(getString(R.string.Cancel), null)
                    .makeRed(AlertDialog.BUTTON_POSITIVE)
                    .show();
                break;
        }
    }

    private void onSettingClick(int index) {
        final JSONObject s = setting(index);
        if (s == null) {
            return;
        }
        switch (s.optString("type")) {
            case "switch":
                OxPlugins.settingChanged(pluginId, index, !s.optBoolean("value"), this::refresh);
                break;
            case "selector": {
                final JSONArray choices = s.optJSONArray("items");
                if (choices == null || choices.length() == 0) {
                    return;
                }
                final CharSequence[] labels = new CharSequence[choices.length()];
                for (int i = 0; i < labels.length; i++) {
                    labels[i] = choices.optString(i);
                }
                new AlertDialog.Builder(getContext(), getResourceProvider())
                    .setTitle(s.optString("text"))
                    .setItems(labels, (d, which) -> OxPlugins.settingChanged(pluginId, index, which, this::refresh))
                    .show();
                break;
            }
            case "input":
            case "edittext":
                showInput(index, s);
                break;
            case "text":
                OxPlugins.settingClick(pluginId, index);
                AndroidUtilities.runOnUIThread(this::refresh, 300);
                break;
        }
    }

    private void showInput(int index, JSONObject s) {
        final Context context = getContext();
        if (context == null) {
            return;
        }
        final org.telegram.ui.Components.EditTextBoldCursor editText = new org.telegram.ui.Components.EditTextBoldCursor(context);
        editText.setText(s.optString("value"));
        editText.setHint(s.optString("hint"));
        editText.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 16);
        editText.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setHintTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteHintText, getResourceProvider()));
        editText.setCursorColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider()));
        editText.setLineColors(Theme.getColor(Theme.key_windowBackgroundWhiteInputField, getResourceProvider()), Theme.getColor(Theme.key_windowBackgroundWhiteInputFieldActivated, getResourceProvider()), Theme.getColor(Theme.key_text_RedRegular, getResourceProvider()));
        editText.setSingleLine(!s.optBoolean("multiline"));
        editText.setPadding(0, AndroidUtilities.dp(8), 0, AndroidUtilities.dp(8));
        final android.widget.FrameLayout container = new android.widget.FrameLayout(context);
        container.addView(editText, org.telegram.ui.Components.LayoutHelper.createFrame(org.telegram.ui.Components.LayoutHelper.MATCH_PARENT, org.telegram.ui.Components.LayoutHelper.WRAP_CONTENT, android.view.Gravity.TOP, 24, 8, 24, 8));
        new AlertDialog.Builder(context, getResourceProvider())
            .setTitle(s.optString("text"))
            .setView(container)
            .setPositiveButton(getString(R.string.Save), (d, w) -> {
                final String value = editText.getText() == null ? "" : editText.getText().toString();
                OxPlugins.settingChanged(pluginId, index, value, this::refresh);
            })
            .setNegativeButton(getString(R.string.Cancel), null)
            .show();
    }

    /** Shares the plugin file (desktop: export), e.g. to send it to a chat. */
    private void export() {
        OxPlugins.pluginPath(pluginId, path -> {
            if (path == null || getParentActivity() == null) {
                return;
            }
            try {
                final File source = new File(path);
                final File dir = new File(ApplicationLoader.applicationContext.getExternalCacheDir(), "ox_plugins_export");
                dir.mkdirs();
                final File copy = new File(dir, source.getName());
                try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(copy)) {
                    final byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) > 0) {
                        out.write(buffer, 0, read);
                    }
                }
                final Uri uri = FileProvider.getUriForFile(getParentActivity(), ApplicationLoader.getApplicationId() + ".provider", copy);
                final Intent intent = new Intent(Intent.ACTION_SEND);
                intent.setType("application/octet-stream");
                intent.putExtra(Intent.EXTRA_STREAM, uri);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                getParentActivity().startActivity(Intent.createChooser(intent, getString(R.string.OxPluginsExport)));
            } catch (Exception e) {
                FileLog.e(e);
                BulletinFactory.of(this).createErrorBulletin(getString(R.string.OxPluginsReadError)).show();
            }
        });
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
