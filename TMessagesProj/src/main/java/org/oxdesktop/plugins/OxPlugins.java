/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop.plugins;

import androidx.annotation.Keep;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

import org.json.JSONArray;
import org.json.JSONObject;
import org.oxdesktop.OxBadges;
import org.oxdesktop.OxConfig;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.SendMessagesHelper;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.RequestDelegateTimestamp;
import org.telegram.tgnet.TLObject;
import org.telegram.ui.Components.BulletinFactory;

import java.io.File;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

/**
 * Python plugin engine (desktop: extera_plugins.cpp + python/extera_host.py), on Chaquopy.
 *
 * Plugins are exteraGram-style .plugin files (and .elyx packages) in files/ox_plugins; the host
 * is src/main/python/ox_plugin_host.py. Management calls run on one engine thread; the send and
 * request hooks run synchronously on the caller's thread, like on exteraGram.
 *
 * Not a sandbox: plugins run in the app process. The protection is the review/trust screen
 * before installing (OxPluginInstall) and the safe mode.
 */
public final class OxPlugins {

    public static final String KEY_ENABLED = "plugins_enabled";
    public static final String KEY_SAFE_MODE = "plugins_safe_mode";
    public static final String KEY_UNKNOWN_SOURCES = "plugins_unknown_sources";
    public static final String KEY_NO_AUTO_SAFE = "plugins_no_auto_safe";

    private static final int MAX_LOG_LINES = 300;
    private static final long LOAD_GRACE_MS = 15000;

    private static final DispatchQueue engineQueue = new DispatchQueue("oxPluginsEngine");
    private static final DispatchQueue pluginsQueue = new DispatchQueue("pluginsQueue");
    private static final ArrayDeque<String> logLines = new ArrayDeque<>();

    private static volatile PyObject host;
    private static volatile String unavailableReason;
    private static volatile int sendHookCount;
    private static volatile HashSet<String> exactRequestHooks = new HashSet<>();
    private static volatile String[] substringRequestHooks = new String[0];
    private static volatile boolean requestHooksActive;
    private static boolean started;

    private OxPlugins() {
    }

    public static File dir() {
        final File dir = new File(ApplicationLoader.getFilesDirFixed(), "ox_plugins");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static boolean engineEnabled() {
        return OxConfig.getBool(KEY_ENABLED);
    }

    public static boolean safeMode() {
        return OxConfig.getBool(KEY_SAFE_MODE);
    }

    /** Why Python could not start (null while it works or was not tried yet). */
    public static String unavailableReason() {
        return unavailableReason;
    }

    /** No plugin code runs: engine off or safe mode. */
    private static boolean blockedByOptions() {
        return !engineEnabled() || safeMode();
    }

    private static boolean hasPluginFiles() {
        final File[] files = dir().listFiles();
        if (files != null) {
            for (File f : files) {
                if (OxPluginInstall.isPluginFile(f.getName())) {
                    return true;
                }
            }
        }
        return false;
    }

    // Engine thread

    private static PyObject ensureHost() {
        if (host != null) {
            return host;
        }
        if (unavailableReason != null) {
            return null;
        }
        try {
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(ApplicationLoader.applicationContext));
            }
            final PyObject module = Python.getInstance().getModule("ox_plugin_host");
            module.callAttr("init", dir().getAbsolutePath(), blockedByOptions(), OxConfig.getBool(KEY_UNKNOWN_SOURCES));
            host = module;
        } catch (Throwable t) {
            unavailableReason = t.getClass().getSimpleName() + ": " + t.getMessage();
            FileLog.e(t);
            log("Python is unavailable: " + unavailableReason);
        }
        return host;
    }

    /** Runs callback on the engine thread with the started host (null if Python is unavailable). */
    public static void withHost(Utilities.Callback<PyObject> callback) {
        engineQueue.postRunnable(() -> {
            final PyObject h = ensureHost();
            try {
                callback.run(h);
            } catch (Throwable t) {
                FileLog.e(t);
                log("engine call failed: " + t);
            }
        });
    }

    /** First resume of LaunchActivity: loads enabled plugins; later resumes are app events. */
    public static void onAppResume() {
        if (!started) {
            started = true;
            startup();
        } else {
            appEvent("RESUME");
        }
    }

    public static void onAppPause() {
        appEvent("PAUSE");
    }

    private static void startup() {
        if (!engineEnabled() || !hasPluginFiles()) {
            return;
        }
        engineQueue.postRunnable(() -> {
            final File marker = new File(dir(), ".loading");
            if (marker.exists() && !safeMode() && !OxConfig.getBool(KEY_NO_AUTO_SAFE)) {
                // The previous start died while loading plugins: start in safe mode (desktop: auto safe mode).
                OxConfig.setBoolean(KEY_SAFE_MODE, true);
                log("previous start crashed while loading plugins: safe mode enabled");
                AndroidUtilities.runOnUIThread(() -> bulletin(2, LocaleController.getString(R.string.OxPluginsAutoSafe)), 2000);
            }
            final PyObject h = ensureHost();
            if (h == null || blockedByOptions()) {
                marker.delete();
                return;
            }
            try {
                marker.createNewFile();
                h.callAttr("load_all");
            } catch (Throwable t) {
                FileLog.e(t);
                log("load failed: " + t);
            }
            engineQueue.postRunnable(marker::delete, LOAD_GRACE_MS);
        });
    }

    /** After the engine/safe mode/unknown sources options changed. */
    public static void reload(Runnable done) {
        withHost(h -> {
            if (h != null) {
                h.callAttr("set_options", blockedByOptions(), OxConfig.getBool(KEY_UNKNOWN_SOURCES));
                if (blockedByOptions()) {
                    h.callAttr("unload_all");
                } else {
                    h.callAttr("load_all");
                }
            }
            if (done != null) {
                AndroidUtilities.runOnUIThread(done);
            }
        });
    }

    private static void appEvent(String event) {
        if (host == null) {
            return;
        }
        engineQueue.postRunnable(() -> {
            try {
                host.callAttr("app_event", event);
            } catch (Throwable t) {
                FileLog.e(t);
            }
        });
    }

    // Management API for the UI: callbacks run on the UI thread.

    public static void list(Utilities.Callback<JSONArray> callback) {
        withHost(h -> {
            JSONArray result = null;
            if (h != null) {
                try {
                    result = new JSONArray(h.callAttr("list_plugins").toString());
                } catch (Throwable t) {
                    FileLog.e(t);
                }
            }
            final JSONArray r = result;
            AndroidUtilities.runOnUIThread(() -> callback.run(r));
        });
    }

    public static void inspect(File file, Utilities.Callback<JSONObject> callback) {
        callJson(callback, "inspect", file.getAbsolutePath());
    }

    public static void install(File file, boolean trust, Utilities.Callback<JSONObject> callback) {
        callJson(callback, "install", file.getAbsolutePath(), trust);
    }

    public static void setEnabled(String id, boolean enabled, Utilities.Callback<JSONObject> callback) {
        callJson(callback, "set_enabled", id, enabled);
    }

    public static void trustAndEnable(String id, Utilities.Callback<JSONObject> callback) {
        withHost(h -> {
            if (h != null) {
                h.callAttr("trust", id);
            }
        });
        setEnabled(id, true, callback);
    }

    public static void delete(String id, Runnable done) {
        withHost(h -> {
            if (h != null) {
                h.callAttr("delete", id);
            }
            AndroidUtilities.runOnUIThread(done);
        });
    }

    public static void settingsItems(String id, Utilities.Callback<JSONArray> callback) {
        withHost(h -> {
            JSONArray result = new JSONArray();
            if (h != null) {
                try {
                    result = new JSONArray(h.callAttr("settings_items", id).toString());
                } catch (Throwable t) {
                    FileLog.e(t);
                }
            }
            final JSONArray r = result;
            AndroidUtilities.runOnUIThread(() -> callback.run(r));
        });
    }

    public static void settingChanged(String id, int index, Object value, Runnable done) {
        withHost(h -> {
            if (h != null) {
                // Values are String, Boolean or Integer; the host takes them as JSON.
                final String json = value instanceof String ? JSONObject.quote((String) value) : String.valueOf(value);
                h.callAttr("setting_changed", id, index, json);
            }
            if (done != null) {
                AndroidUtilities.runOnUIThread(done);
            }
        });
    }

    public static void settingClick(String id, int index) {
        withHost(h -> {
            if (h != null) {
                h.callAttr("setting_click", id, index);
            }
        });
    }

    public static void pluginPath(String id, Utilities.Callback<String> callback) {
        withHost(h -> {
            String path = null;
            if (h != null) {
                final PyObject r = h.callAttr("plugin_path", id);
                path = r == null ? null : r.toString();
            }
            final String p = path;
            AndroidUtilities.runOnUIThread(() -> callback.run(p));
        });
    }

    private static void callJson(Utilities.Callback<JSONObject> callback, String method, Object... args) {
        withHost(h -> {
            JSONObject result;
            if (h == null) {
                result = errorJson(unavailableReason);
            } else {
                try {
                    result = new JSONObject(h.callAttr(method, args).toString());
                } catch (Throwable t) {
                    FileLog.e(t);
                    result = errorJson(t.getMessage());
                }
            }
            final JSONObject r = result;
            if (callback != null) {
                AndroidUtilities.runOnUIThread(() -> callback.run(r));
            }
        });
    }

    private static JSONObject errorJson(String error) {
        final JSONObject o = new JSONObject();
        try {
            o.put("ok", false);
            o.put("error", error == null ? "?" : error);
        } catch (Exception ignore) {
        }
        return o;
    }

    // Hooks (caller's thread)

    /** SendMessagesHelper.sendMessage: on_send_message_hook of the plugins. false = cancelled. */
    public static boolean onSendMessage(int account, SendMessagesHelper.SendMessageParams params) {
        final PyObject h = host;
        if (h == null || sendHookCount == 0 || params == null || params.oxPluginsHandled || params.retryMessageObject != null) {
            return true;
        }
        params.oxPluginsHandled = true;
        try {
            return !"cancel".equals(h.callAttr("send_hook", account, params).toString());
        } catch (Throwable t) {
            FileLog.e(t);
            log("send hook failed: " + t);
            return true;
        }
    }

    public static boolean requestHooksActive() {
        return requestHooksActive && host != null;
    }

    private static String hookedName(TLObject object) {
        if (object == null) {
            return null;
        }
        final String name = object.getClass().getSimpleName();
        if (exactRequestHooks.contains(name)) {
            return name;
        }
        for (String part : substringRequestHooks) {
            if (name.contains(part)) {
                return name;
            }
        }
        return null;
    }

    /** A request after the plugins' pre_request_hook, with delegates that run post_request_hook. */
    public static final class Request {
        public TLObject object;
        public RequestDelegate onComplete;
        public RequestDelegateTimestamp onCompleteTimestamp;
    }

    /** ConnectionsManager.sendRequestInternal; null = a plugin cancelled the request. */
    public static Request prepareRequest(int account, TLObject object, RequestDelegate onComplete, RequestDelegateTimestamp onCompleteTimestamp) {
        final Request request = new Request();
        request.object = object;
        request.onComplete = onComplete;
        request.onCompleteTimestamp = onCompleteTimestamp;
        final PyObject h = host;
        final String name = hookedName(object);
        if (h == null || name == null) {
            return request;
        }
        try {
            final List<PyObject> result = h.callAttr("pre_request", account, name, object).asList();
            final String strategy = result.get(0).toString();
            if ("cancel".equals(strategy)) {
                log("request " + name + " cancelled by a plugin");
                return null;
            }
            if ("modify".equals(strategy) && result.get(1) != null) {
                final TLObject replaced = result.get(1).toJava(TLObject.class);
                if (replaced != null) {
                    request.object = replaced;
                }
            }
        } catch (Throwable t) {
            FileLog.e(t);
            log("pre_request_hook failed: " + t);
        }
        if (onComplete != null) {
            request.onComplete = (response, error) -> onComplete.run(postRequest(account, name, response, error), error);
        } else if (onCompleteTimestamp != null) {
            request.onCompleteTimestamp = (response, error, timestamp) -> onCompleteTimestamp.run(postRequest(account, name, response, error), error, timestamp);
        }
        return request;
    }

    private static TLObject postRequest(int account, String name, TLObject response, org.telegram.tgnet.TLRPC.TL_error error) {
        final PyObject h = host;
        if (h == null) {
            return response;
        }
        try {
            final PyObject result = h.callAttr("post_request", account, name, response, error);
            if (result != null) {
                final TLObject replaced = result.toJava(TLObject.class);
                if (replaced != null) {
                    return replaced;
                }
            }
        } catch (Throwable t) {
            FileLog.e(t);
            log("post_request_hook failed: " + t);
        }
        return response;
    }

    // Screens showing the plugin list refresh on these (UI thread).

    private static final java.util.ArrayList<Runnable> listeners = new java.util.ArrayList<>();

    public static void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public static void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    public static void notifyChanged() {
        for (Runnable listener : new java.util.ArrayList<>(listeners)) {
            listener.run();
        }
    }

    // Called from Python

    @Keep
    public static void log(String message) {
        FileLog.d("oxPlugins: " + message);
        synchronized (logLines) {
            logLines.addLast(message);
            while (logLines.size() > MAX_LOG_LINES) {
                logLines.removeFirst();
            }
        }
    }

    public static String logText() {
        synchronized (logLines) {
            return String.join("\n", logLines);
        }
    }

    @Keep
    public static void onHooksChanged(int sendHooks, String requestHooksJson) {
        final HashSet<String> exact = new HashSet<>();
        final HashSet<String> substrings = new HashSet<>();
        try {
            final JSONArray names = new JSONArray(requestHooksJson);
            for (int i = 0; i < names.length(); i++) {
                final String entry = names.getString(i);
                if (entry.length() < 2) {
                    continue;
                }
                (entry.charAt(0) == '~' ? substrings : exact).add(entry.substring(1));
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
        exactRequestHooks = exact;
        substringRequestHooks = substrings.toArray(new String[0]);
        requestHooksActive = !exact.isEmpty() || !substrings.isEmpty();
        sendHookCount = sendHooks;
    }

    @Keep
    public static boolean isVerifiedHash(String sha256) {
        return OxBadges.isTrustedHash(sha256);
    }

    /** type: 0 info, 1 success, 2 error. */
    @Keep
    public static void bulletin(int type, String text) {
        AndroidUtilities.runOnUIThread(() -> {
            try {
                final BulletinFactory factory = BulletinFactory.global();
                if (factory == null) {
                    return;
                }
                if (type == 2) {
                    factory.createErrorBulletin(text).show();
                } else if (type == 1) {
                    factory.createSuccessBulletin(text).show();
                } else {
                    factory.createSimpleBulletin(R.raw.chats_infotip, text).show();
                }
            } catch (Exception e) {
                FileLog.e(e);
            }
        });
    }

    @Keep
    public static Object queueByName(String name) {
        switch (name == null ? "" : name) {
            case "stageQueue": return Utilities.stageQueue;
            case "globalQueue": return Utilities.globalQueue;
            case "cacheClearQueue": return Utilities.cacheClearQueue;
            case "searchQueue": return Utilities.searchQueue;
            case "phoneBookQueue": return Utilities.phoneBookQueue;
            case "themeQueue": return Utilities.themeQueue;
            case "externalNetworkQueue": return Utilities.externalNetworkQueue;
            default: return pluginsQueue;
        }
    }

    @Keep
    public static void postToQueue(String name, Runnable runnable, long delay) {
        final Object queue = queueByName(name);
        if (queue instanceof DispatchQueue) {
            ((DispatchQueue) queue).postRunnable(runnable, delay);
        } else if (queue instanceof org.telegram.messenger.DispatchQueue2) {
            ((org.telegram.messenger.DispatchQueue2) queue).postRunnable(runnable, delay);
        } else {
            pluginsQueue.postRunnable(runnable, delay);
        }
    }
}
