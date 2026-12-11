/*
 * This file is part of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DispatchQueue;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * oxDesktop / exteraGram profile badges. Port of the desktop client's extera_badges.cpp:
 * the oxDesktop registry (badges.json) is authoritative for oxDesktop roles, exteraGram
 * profiles fill in the rest. Results are cached in files/ox_profiles.json.
 */
public final class OxBadges {

    private static final String REGISTRY_URL = "https://raw.githubusercontent.com/nanodevmc/oxDesktop/main/badges.json";
    private static final String TRUSTED_HASHES_URL = "https://raw.githubusercontent.com/nanodevmc/oxDesktop/main/trusted_hashes.json";
    private static final String EXTERA_PROFILES_URL = "https://api.exteragram.app/api/v1/profiles";
    private static final String EXTERA_PROFILE_URL = "https://api.exteragram.app/api/v1/profiles/";

    // Default custom emoji for each role, same as on desktop.
    public static final long EMOJI_DEVELOPER = 5303396278179210513L;
    public static final long EMOJI_OFFICIAL = 5197557379083804570L;
    public static final long EMOJI_EXTERA = 5391059537102927631L;
    public static final long EMOJI_BUGHELPER = 5258023599419171861L;
    public static final long EMOJI_DONOR = 5258079378159453410L;
    public static final long EMOJI_TRUSTED = 5364174510708764528L;
    public static final long EMOJI_CUSTOM = 5181822667610655083L;

    private static final long REFRESH_INTERVAL_MS = 60 * 60 * 1000L;
    private static final int MAX_RESPONSE_BYTES = 4 * 1024 * 1024;

    private enum Source { UNKNOWN, OXDESKTOP, EXTERAGRAM, CACHE }

    private static final class Profile {
        long id;
        String type = "";
        String status = "";
        long documentId;
        String text = "";
        int number;
        Source source = Source.UNKNOWN;
    }

    public static final class TrustedSource {
        public final long id;
        public final String username;

        TrustedSource(long id, String username) {
            this.id = id;
            this.username = username;
        }
    }

    private static final Map<Long, Profile> profiles = new ConcurrentHashMap<>();
    private static final Set<Long> requested = ConcurrentHashMap.newKeySet();
    private static final Map<Long, Long> nextAttempt = new ConcurrentHashMap<>();
    private static final Set<String> trustedHashes = ConcurrentHashMap.newKeySet();
    private static volatile TrustedSource[] trustedSources = new TrustedSource[0];
    private static volatile String registryEtag;
    private static volatile String hashesEtag;
    private static volatile boolean started;

    private static DispatchQueue queue;

    private OxBadges() {
    }

    private static synchronized DispatchQueue queue() {
        if (queue == null) {
            queue = new DispatchQueue("oxBadgesQueue");
        }
        return queue;
    }

    /** Loads the cache and starts the hourly refresh. Safe to call many times. */
    public static void start() {
        if (started) {
            return;
        }
        started = true;
        queue().postRunnable(() -> {
            final byte[] cached = readFile(cacheFile());
            if (cached != null) {
                applyProfiles(new String(cached, StandardCharsets.UTF_8), Source.CACHE);
                notifyChanged();
            }
            refresh();
        });
    }

    private static void refresh() {
        final String[] etag = { registryEtag };
        final String registry = fetch(REGISTRY_URL, etag);
        if (registry != null && applyProfiles(registry, Source.OXDESKTOP)) {
            registryEtag = etag[0];
            saveCache();
            notifyChanged();
        }
        final String[] hashEtag = { hashesEtag };
        final String hashes = fetch(TRUSTED_HASHES_URL, hashEtag);
        if (hashes != null) {
            hashesEtag = hashEtag[0];
            applyTrustedHashes(hashes);
        }
        if (OxConfig.exteraBadgesEnabled()) {
            final String extera = fetch(EXTERA_PROFILES_URL, null);
            if (extera != null && applyProfiles(extera, Source.EXTERAGRAM)) {
                saveCache();
                notifyChanged();
            }
        }
        queue().postRunnable(OxBadges::refresh, REFRESH_INTERVAL_MS);
    }

    /**
     * Custom emoji document id of the badge for a user (positive id) or chat/channel
     * (bare id), or 0 when there is none or badges are turned off.
     */
    public static long getBadgeDocumentId(long bareId, boolean isUser) {
        return getBadgeDocumentId(bareId, isUser, true);
    }

    /**
     * Same, but with fetch == false only known badges are used (lists, messages):
     * no per-user request to the exteraGram profile API for every visible peer.
     */
    public static long getBadgeDocumentId(long bareId, boolean isUser, boolean fetch) {
        if (bareId == 0 || !OxConfig.badgesEnabled()) {
            return 0;
        }
        start();
        if (isUser && fetch) {
            maybeFetchProfile(bareId);
        }
        final Profile p = profiles.get(bareId);
        if (p == null) {
            return 0;
        }
        if (p.documentId != 0) {
            return p.documentId;
        }
        switch (p.status) {
            case "OWNER": return EMOJI_CUSTOM;
            case "DEVELOPER": return EMOJI_DEVELOPER;
            case "OFFICIAL": return EMOJI_OFFICIAL;
            case "SUPPORTER": return EMOJI_EXTERA;
            case "BUGHELPER": return EMOJI_BUGHELPER;
            case "DONOR": return EMOJI_DONOR;
            case "TRUSTED": return EMOJI_TRUSTED;
        }
        if ("extera".equalsIgnoreCase(p.type)) {
            return EMOJI_EXTERA;
        }
        return 0;
    }

    /** Caption of the badge (the "text" field), may be empty. */
    public static String getBadgeText(long bareId) {
        final Profile p = profiles.get(bareId);
        return p != null && p.text != null ? p.text : "";
    }

    public static boolean isTrustedHash(String sha256) {
        return sha256 != null && trustedHashes.contains(sha256.toLowerCase(Locale.ROOT));
    }

    public static TrustedSource[] getTrustedSources() {
        return trustedSources;
    }

    private static void maybeFetchProfile(long userId) {
        if (!OxConfig.exteraBadgesEnabled()) {
            return;
        }
        final Profile existing = profiles.get(userId);
        if (existing != null && !"NONE".equals(existing.status)) {
            return;
        }
        final long now = System.currentTimeMillis();
        final Long retry = nextAttempt.get(userId);
        if ((retry != null && retry > now) || !requested.add(userId)) {
            return;
        }
        queue().postRunnable(() -> {
            try {
                final int[] code = new int[1];
                final String body = fetch(EXTERA_PROFILE_URL + userId, null, code);
                if (body != null && !body.isEmpty() && applyProfiles(body, Source.EXTERAGRAM)) {
                    saveCache();
                    notifyChanged();
                } else if (code[0] == 404) {
                    if (!profiles.containsKey(userId)) {
                        final Profile none = new Profile();
                        none.id = userId;
                        none.status = "NONE";
                        profiles.put(userId, none);
                    }
                    nextAttempt.put(userId, System.currentTimeMillis() + 60 * 60 * 1000L);
                } else {
                    nextAttempt.put(userId, System.currentTimeMillis() + 60 * 1000L);
                }
            } finally {
                requested.remove(userId);
            }
        });
    }

    // region parsing

    private static long readId(Object value) {
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignore) {
                return 0;
            }
        }
        return 0;
    }

    private static Source readSource(JSONObject obj, Source fallback) {
        if (fallback != Source.CACHE) {
            return fallback;
        }
        final String source = obj.optString("source");
        if ("oxdesktop".equals(source)) {
            return Source.OXDESKTOP;
        } else if ("exteragram".equals(source)) {
            return Source.EXTERAGRAM;
        }
        return Source.UNKNOWN;
    }

    private static boolean applySingleProfile(JSONObject obj, Source source) {
        final long id = readId(obj.opt("id"));
        if (id == 0) {
            return false;
        }
        final String incomingType = obj.optString("type").toUpperCase(Locale.ROOT);
        final Profile current = profiles.get(id);
        if (current != null && current.source == Source.OXDESKTOP && source == Source.EXTERAGRAM) {
            // Our registry is authoritative for our own roles.
            return true;
        }
        if (current != null && "OWNER".equals(current.status)) {
            if (source != Source.CACHE) {
                current.source = source;
            }
            if (obj.has("number")) {
                current.number = obj.optInt("number");
            }
            final JSONObject badge = obj.optJSONObject("badge");
            if (badge != null) {
                final long doc = readId(badge.opt("documentId"));
                if (doc != 0) {
                    current.documentId = doc;
                }
                final String text = badge.optString("text");
                if (!TextUtils.isEmpty(text)) {
                    current.text = text;
                }
            }
            return true;
        }
        final Profile p = new Profile();
        p.id = id;
        p.type = obj.optString("type");
        p.status = obj.optString("status").toUpperCase(Locale.ROOT);
        p.number = obj.optInt("number");
        p.source = readSource(obj, source);
        final JSONObject badge = obj.optJSONObject("badge");
        if (badge != null) {
            p.documentId = readId(badge.opt("documentId"));
            p.text = badge.optString("text");
        }
        if (p.documentId == 0 && !TextUtils.isEmpty(p.text) && ("USER".equals(incomingType) || "CHAT".equals(incomingType))) {
            // A custom caption does not require a custom emoji in exteraGram.
            p.documentId = EMOJI_EXTERA;
        }
        if (p.documentId == 0 && "extera".equalsIgnoreCase(p.type)) {
            p.documentId = EMOJI_EXTERA;
        }
        profiles.put(id, p);
        return true;
    }

    private static boolean applyProfiles(String json, Source source) {
        try {
            final String trimmed = json.trim();
            JSONArray array = null;
            if (trimmed.startsWith("{")) {
                final JSONObject root = new JSONObject(trimmed);
                if (root.has("id") && (root.has("status") || root.has("badge") || root.has("number"))) {
                    return applySingleProfile(root, source);
                }
                if (root.has("trusted")) {
                    final JSONArray list = root.optJSONArray("trusted");
                    final java.util.ArrayList<TrustedSource> result = new java.util.ArrayList<>();
                    if (list != null) {
                        for (int i = 0; i < list.length(); i++) {
                            final JSONObject o = list.optJSONObject(i);
                            if (o == null) continue;
                            final long id = readId(o.opt("id"));
                            final String username = o.optString("username");
                            if (id != 0 || !TextUtils.isEmpty(username)) {
                                result.add(new TrustedSource(id, username));
                            }
                        }
                    }
                    if (!result.isEmpty() || source == Source.OXDESKTOP) {
                        trustedSources = result.toArray(new TrustedSource[0]);
                    }
                }
                if (root.has("users") || root.has("channels")) {
                    final JSONArray users = root.optJSONArray("users");
                    final JSONArray channels = root.optJSONArray("channels");
                    if (source == Source.OXDESKTOP) {
                        final Set<Long> currentIds = new HashSet<>();
                        collectIds(users, currentIds);
                        collectIds(channels, currentIds);
                        for (Map.Entry<Long, Profile> e : profiles.entrySet()) {
                            if (e.getValue().source == Source.OXDESKTOP && !currentIds.contains(e.getKey())) {
                                profiles.remove(e.getKey());
                            }
                        }
                    }
                    final Map<String, Long> types = new HashMap<>();
                    final JSONObject typesObj = root.optJSONObject("types");
                    if (typesObj != null) {
                        final java.util.Iterator<String> keys = typesObj.keys();
                        while (keys.hasNext()) {
                            final String key = keys.next();
                            final JSONObject t = typesObj.optJSONObject(key);
                            if (t != null) {
                                types.put(key, readId(t.opt("emoji")));
                            }
                        }
                    }
                    parseList(users, types, source);
                    parseList(channels, types, source);
                    return true;
                } else if (root.has("profiles")) {
                    array = root.optJSONArray("profiles");
                } else if (root.has("id") || root.has("status") || root.has("type")) {
                    array = new JSONArray();
                    array.put(root);
                }
            } else if (trimmed.startsWith("[")) {
                array = new JSONArray(trimmed);
            }
            if (array == null) {
                return false;
            }
            for (int i = 0; i < array.length(); i++) {
                final JSONObject o = array.optJSONObject(i);
                if (o != null) {
                    applySingleProfile(o, source);
                }
            }
            return true;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private static void collectIds(JSONArray list, Set<Long> out) {
        if (list == null) return;
        for (int i = 0; i < list.length(); i++) {
            final JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            final long id = readId(o.opt("id"));
            if (id != 0) out.add(id);
        }
    }

    private static void parseList(JSONArray list, Map<String, Long> types, Source source) {
        if (list == null) return;
        for (int i = 0; i < list.length(); i++) {
            final JSONObject o = list.optJSONObject(i);
            if (o == null) continue;
            final long id = readId(o.opt("id"));
            if (id == 0) continue;
            final Profile current = profiles.get(id);
            if (current != null && current.source == Source.OXDESKTOP && source == Source.EXTERAGRAM) {
                continue;
            }
            final Profile p = new Profile();
            p.id = id;
            p.type = o.optString("type");
            p.status = p.type.toUpperCase(Locale.ROOT);
            p.text = o.optString("text");
            p.number = o.optInt("number");
            p.source = source;
            if (o.has("emoji")) {
                p.documentId = readId(o.opt("emoji"));
            } else {
                final Long typeEmoji = types.get(p.type);
                if (typeEmoji != null) {
                    p.documentId = typeEmoji;
                }
            }
            profiles.put(id, p);
        }
    }

    private static void applyTrustedHashes(String json) {
        try {
            final JSONArray array = new JSONObject(json).optJSONArray("hashes");
            if (array == null) return;
            for (int i = 0; i < array.length(); i++) {
                final JSONObject o = array.optJSONObject(i);
                if (o == null) continue;
                final String hash = o.optString("sha256").toLowerCase(Locale.ROOT);
                if (!hash.isEmpty()) {
                    trustedHashes.add(hash);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    // endregion

    // region storage & network

    private static File cacheFile() {
        return new File(ApplicationLoader.getFilesDirFixed(), "ox_profiles.json");
    }

    private static void saveCache() {
        try {
            final JSONArray array = new JSONArray();
            for (Profile p : profiles.values()) {
                if ("NONE".equals(p.status)) continue;
                final JSONObject o = new JSONObject();
                o.put("id", String.valueOf(p.id));
                o.put("type", p.type);
                o.put("status", p.status);
                o.put("number", p.number);
                o.put("source", p.source == Source.OXDESKTOP ? "oxdesktop" : p.source == Source.EXTERAGRAM ? "exteragram" : "unknown");
                if (p.documentId != 0 || !TextUtils.isEmpty(p.text)) {
                    final JSONObject badge = new JSONObject();
                    badge.put("documentId", String.valueOf(p.documentId));
                    badge.put("text", p.text);
                    o.put("badge", badge);
                }
                array.put(o);
            }
            final File file = cacheFile();
            final File tmp = new File(file.getPath() + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(array.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (!tmp.renameTo(file)) {
                tmp.delete();
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private static byte[] readFile(File file) {
        if (!file.exists() || file.length() > MAX_RESPONSE_BYTES) {
            return null;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            return readAll(in);
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        }
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        final byte[] buffer = new byte[16 * 1024];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
            if (out.size() > MAX_RESPONSE_BYTES) {
                throw new java.io.IOException("response too large");
            }
        }
        return out.toByteArray();
    }

    private static String fetch(String url, String[] etag) {
        return fetch(url, etag, null);
    }

    /** GET with optional ETag; returns null on error or 304. */
    private static String fetch(String url, String[] etag, int[] codeOut) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("User-Agent", "oxDesktop-Android/" + BuildVars.BUILD_VERSION_STRING);
            connection.setRequestProperty("Accept", "application/json");
            if (etag != null && !TextUtils.isEmpty(etag[0])) {
                connection.setRequestProperty("If-None-Match", etag[0]);
            }
            final int code = connection.getResponseCode();
            if (codeOut != null) {
                codeOut[0] = code;
            }
            if (code != HttpURLConnection.HTTP_OK) {
                return null;
            }
            if (etag != null) {
                etag[0] = connection.getHeaderField("ETag");
            }
            try (InputStream in = connection.getInputStream()) {
                return new String(readAll(in), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            if (BuildVars.LOGS_ENABLED) {
                FileLog.e(e);
            }
            return null;
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static void notifyChanged() {
        AndroidUtilities.runOnUIThread(() -> NotificationCenter.getGlobalInstance().postNotificationName(NotificationCenter.oxBadgesUpdated));
    }

    /** Re-reads settings: call after the badge toggles change. */
    public static void onSettingsChanged() {
        notifyChanged();
    }

    // endregion
}
