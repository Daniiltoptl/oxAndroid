/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.plugins;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.oxdesktop.OxBadges;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.LaunchActivity;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Installing a plugin: from a file picked in the manager or a .plugin/.elyx document tapped in a
 * chat. Before anything runs the user sees the review screen (desktop extera_plugin_install_review
 * and extera_plugin_trust): metadata, SHA-256, whether oxDesktop's trusted_hashes.json lists the
 * file or it comes from a trusted channel, and what the code can do. Installing trusts the file.
 */
public final class OxPluginInstall {

    public static final long MAX_SIZE = 8 * 1024 * 1024;

    private OxPluginInstall() {
    }

    public static boolean isPluginFile(String name) {
        if (name == null) {
            return false;
        }
        final String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".plugin") || lower.endsWith(".elyx");
    }

    private static File incomingDir() {
        final File dir = new File(ApplicationLoader.applicationContext.getCacheDir(), "ox_plugin_incoming");
        dir.mkdirs();
        return dir;
    }

    private static String safeName(String name) {
        String clean = name == null ? "plugin.plugin" : name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!isPluginFile(clean)) {
            clean += ".plugin";
        }
        return clean;
    }

    /** A .plugin/.elyx document opened in a chat (AndroidUtilities.openForView). */
    public static boolean openFromChat(File file, String fileName, long dialogId, Activity activity) {
        if (file == null || !file.exists() || !isPluginFile(fileName)) {
            return false;
        }
        final BaseFragment fragment = LaunchActivity.getLastFragment();
        if (fragment == null || activity == null) {
            return false;
        }
        boolean trustedChannel = false;
        for (OxBadges.TrustedSource source : OxBadges.getTrustedSources()) {
            if (dialogId < 0 && source.id == -dialogId) {
                trustedChannel = true;
                break;
            }
        }
        final boolean fromTrusted = trustedChannel;
        Utilities.globalQueue.postRunnable(() -> {
            final File copy = new File(incomingDir(), safeName(fileName));
            final boolean ok = copy(file, copy);
            AndroidUtilities.runOnUIThread(() -> {
                if (ok) {
                    review(fragment, copy, fromTrusted);
                } else {
                    BulletinFactory.of(fragment).createErrorBulletin(getString(R.string.OxPluginsReadError)).show();
                }
            });
        });
        return true;
    }

    /** A file picked with ACTION_OPEN_DOCUMENT. */
    public static void installFromUri(BaseFragment fragment, Uri uri) {
        final Context context = ApplicationLoader.applicationContext;
        Utilities.globalQueue.postRunnable(() -> {
            String name = null;
            try (Cursor cursor = context.getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    name = cursor.getString(0);
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
            if (name == null) {
                name = uri.getLastPathSegment();
            }
            final File copy = new File(incomingDir(), safeName(name));
            boolean ok = false;
            try (InputStream in = context.getContentResolver().openInputStream(uri)) {
                ok = in != null && copy(in, copy);
            } catch (Exception e) {
                FileLog.e(e);
            }
            final boolean result = ok;
            AndroidUtilities.runOnUIThread(() -> {
                if (result) {
                    review(fragment, copy, false);
                } else {
                    BulletinFactory.of(fragment).createErrorBulletin(getString(R.string.OxPluginsReadError)).show();
                }
            });
        });
    }

    private static boolean copy(File from, File to) {
        if (from.length() > MAX_SIZE) {
            return false;
        }
        try (InputStream in = new FileInputStream(from)) {
            return copy(in, to);
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static boolean copy(InputStream in, File to) {
        long total = 0;
        try (OutputStream out = new FileOutputStream(to)) {
            final byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                total += read;
                if (total > MAX_SIZE) {
                    out.close();
                    to.delete();
                    return false;
                }
                out.write(buffer, 0, read);
            }
            return total > 0;
        } catch (Exception e) {
            FileLog.e(e);
            to.delete();
            return false;
        }
    }

    /** The review/trust screen; "Install" copies the file into the plugins folder and trusts it. */
    public static void review(BaseFragment fragment, File file, boolean fromTrustedChannel) {
        if (fragment == null || fragment.getParentActivity() == null) {
            return;
        }
        final AlertDialog progress = new AlertDialog(fragment.getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.show();
        OxPlugins.inspect(file, info -> {
            progress.dismiss();
            if (fragment.getParentActivity() == null) {
                return;
            }
            if (!info.optBoolean("ok")) {
                new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
                    .setTitle(getString(R.string.OxPluginsInvalid))
                    .setMessage(info.optString("error"))
                    .setPositiveButton(getString(R.string.OK), null)
                    .show();
                return;
            }
            showReview(fragment, file, info, fromTrustedChannel);
        });
    }

    private static void showReview(BaseFragment fragment, File file, JSONObject info, boolean fromTrustedChannel) {
        final boolean verified = info.optBoolean("verified");
        final SpannableStringBuilder text = new SpannableStringBuilder();
        text.append(AndroidUtilities.replaceTags("**" + info.optString("name") + "**"));
        final String version = info.optString("version");
        if (!TextUtils.isEmpty(version)) {
            text.append(" ").append(version);
        }
        text.append("\n");
        final String author = info.optString("author");
        if (!TextUtils.isEmpty(author)) {
            text.append(formatString(R.string.OxPluginsAuthor, author)).append("\n");
        }
        text.append("ID: ").append(info.optString("id")).append("\n");
        final String description = info.optString("description");
        if (!TextUtils.isEmpty(description)) {
            text.append("\n").append(description).append("\n");
        }
        if (!info.isNull("update_from")) {
            text.append("\n").append(formatString(R.string.OxPluginsUpdateFrom, info.optString("update_from"))).append("\n");
        }
        text.append("\n");
        if (verified) {
            text.append(getString(R.string.OxPluginsVerified));
        } else if (fromTrustedChannel) {
            text.append(getString(R.string.OxPluginsTrustedChannel));
        } else if (info.optBoolean("trusted")) {
            text.append(getString(R.string.OxPluginsTrustedBefore));
        } else {
            text.append(getString(R.string.OxPluginsNotVerified));
        }
        text.append("\n");
        final JSONArray caps = info.optJSONArray("capabilities");
        if (caps != null && caps.length() > 0) {
            text.append("\n").append(getString(R.string.OxPluginsCapabilities)).append("\n");
            for (int i = 0; i < caps.length(); i++) {
                text.append("• ").append(capabilityName(caps.optString(i))).append("\n");
            }
        }
        final String sha = info.optString("sha256");
        text.append("\nSHA-256: ").append(sha.length() > 16 ? sha.substring(0, 16) + "…" : sha).append("\n\n");
        text.append(getString(R.string.OxPluginsSecurityNote));
        if (!OxPlugins.engineEnabled()) {
            text.append("\n\n").append(getString(R.string.OxPluginsEngineOffNote));
        } else if (OxPlugins.safeMode()) {
            text.append("\n\n").append(getString(R.string.OxPluginsSafeModeNote));
        }
        final AlertDialog dialog = new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider())
            .setTitle(getString(info.isNull("update_from") ? R.string.OxPluginsInstallTitle : R.string.OxPluginsUpdateTitle))
            .setMessage(text)
            .setPositiveButton(getString(R.string.OxPluginsInstall), (d, w) -> install(fragment, file))
            .setNegativeButton(getString(R.string.Cancel), (d, w) -> file.delete())
            .create();
        fragment.showDialog(dialog);
        if (!verified && !fromTrustedChannel && !info.optBoolean("trusted")) {
            final android.view.View button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (button instanceof android.widget.TextView) {
                ((android.widget.TextView) button).setTextColor(org.telegram.ui.ActionBar.Theme.getColor(org.telegram.ui.ActionBar.Theme.key_text_RedBold, fragment.getResourceProvider()));
            }
        }
    }

    private static void install(BaseFragment fragment, File file) {
        OxPlugins.install(file, true, result -> {
            file.delete();
            if (result.has("ok") && !result.optBoolean("ok")) {
                BulletinFactory.of(fragment).createErrorBulletin(formatString(R.string.OxPluginsInstallFailed, result.optString("error"))).show();
                return;
            }
            final String error = result.optString("error");
            if (!TextUtils.isEmpty(error)) {
                BulletinFactory.of(fragment).createErrorBulletin(formatString(R.string.OxPluginsLoadFailed, result.optString("name"))).show();
            } else {
                BulletinFactory.of(fragment).createSuccessBulletin(formatString(R.string.OxPluginsInstalled, result.optString("name"))).show();
            }
            OxPlugins.notifyChanged();
        });
    }

    public static String capabilityName(String key) {
        switch (key) {
            case "network": return getString(R.string.OxPluginsCapNetwork);
            case "files": return getString(R.string.OxPluginsCapFiles);
            case "process": return getString(R.string.OxPluginsCapProcess);
            case "dynamic_code": return getString(R.string.OxPluginsCapDynamic);
            case "obfuscation": return getString(R.string.OxPluginsCapObfuscation);
            case "send_messages": return getString(R.string.OxPluginsCapSend);
            case "requests": return getString(R.string.OxPluginsCapRequests);
            case "method_hooks": return getString(R.string.OxPluginsCapMethodHooks);
            case "java": return getString(R.string.OxPluginsCapJava);
            default: return key;
        }
    }
}
