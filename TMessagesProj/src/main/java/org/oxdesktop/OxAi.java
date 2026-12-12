/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * AI chat backend (desktop extera_ai_chat): Google Gemini or an OpenAI-compatible service,
 * with the user's own API key entered in the app. Nothing is sent unless the user writes a message.
 */
public final class OxAi {

    public static final String KEY_PROVIDER = "ai_chat_provider";
    public static final String KEY_API_KEY = "ai_chat_key";
    public static final String KEY_MODEL = "ai_chat_model";
    public static final String KEY_CUSTOM_MODEL = "ai_chat_custom_model";
    public static final String KEY_CUSTOM_URL = "ai_chat_custom_url";
    public static final String KEY_ROLE = "ai_chat_role";
    public static final String KEY_HISTORY = "ai_chat_history";
    public static final String KEY_TEMPERATURE = "ai_chat_temperature";

    public static final String[] PROVIDERS = {"Google Gemini", "OpenAI", "DeepSeek", "Groq", "OpenRouter", "Custom"};
    public static final String[] GEMINI_MODELS = {
        "gemini-4-argon", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite", "gemini-3.1-pro-preview", "gemini-3-flash-preview",
    };
    public static final String[] KEY_PAGES = {
        "https://aistudio.google.com/apikey", "https://platform.openai.com/api-keys", "https://platform.deepseek.com/api_keys",
        "https://console.groq.com/keys", "https://openrouter.ai/settings/keys", null,
    };

    public static final class Message {
        public final boolean user;
        public final String text;
        public final boolean error;
        /** Attached image as base64 JPEG (user messages only), or null. */
        public String image;

        Message(boolean user, String text, boolean error) {
            this.user = user;
            this.text = text;
            this.error = error;
        }
    }

    public interface Callback {
        void onDone();

        /** Streaming (ai_chat_streaming): {@link #partial} has grown. */
        default void onProgress() {
        }
    }

    public static final ArrayList<Message> history = new ArrayList<>();
    public static boolean waiting;
    /** The answer received so far while a streamed reply is coming in; UI thread only. */
    public static String partial = "";

    private OxAi() {
    }

    public static int provider() {
        return Math.max(0, Math.min(PROVIDERS.length - 1, OxConfig.getInt(KEY_PROVIDER)));
    }

    public static boolean hasKey() {
        return !OxConfig.getString(KEY_API_KEY).trim().isEmpty();
    }

    public static String modelName() {
        final int provider = provider();
        final String custom = OxConfig.getString(KEY_CUSTOM_MODEL).trim();
        if (provider != 0 && !custom.isEmpty()) {
            return custom;
        }
        switch (provider) {
            case 1: return "gpt-4o-mini";
            case 2: return "deepseek-chat";
            case 3: return "llama-3.3-70b-versatile";
            case 4: return "google/gemini-2.0-flash-exp:free";
            case 5: return "custom-model";
        }
        return GEMINI_MODELS[Math.max(0, Math.min(GEMINI_MODELS.length - 1, OxConfig.getInt(KEY_MODEL)))];
    }

    private static String endpoint(int provider) {
        final String custom = OxConfig.getString(KEY_CUSTOM_URL).trim();
        if (!custom.isEmpty()) {
            return custom;
        }
        switch (provider) {
            case 2: return "https://api.deepseek.com/chat/completions";
            case 3: return "https://api.groq.com/openai/v1/chat/completions";
            case 4: return "https://openrouter.ai/api/v1/chat/completions";
        }
        return "https://api.openai.com/v1/chat/completions";
    }

    private static String rolePrompt() {
        switch (OxConfig.getInt(KEY_ROLE)) {
            case 1: return "You are a translator. Translate the user's text into Russian if it is in another language, otherwise into English. Reply with the translation only.";
            case 2: return "You are an editor. Fix spelling, grammar and style of the user's text and reply with the corrected text only.";
            case 3: return "You summarize the user's text in a few short sentences.";
        }
        return "You are a helpful assistant.";
    }

    private static int historyLimit() {
        switch (OxConfig.getInt(KEY_HISTORY)) {
            case 0: return 1;
            case 1: return 10;
            case 2: return 30;
        }
        return 1000;
    }

    /** Messages sent as context: the last N, starting with a user message, without errors. */
    private static ArrayList<Message> context() {
        final ArrayList<Message> clean = new ArrayList<>();
        for (Message m : history) {
            if (!m.error) {
                clean.add(m);
            }
        }
        int skip = Math.max(0, clean.size() - historyLimit());
        while (skip < clean.size() && !clean.get(skip).user) {
            skip++;
        }
        return new ArrayList<>(clean.subList(skip, clean.size()));
    }

    public static void clear() {
        if (!waiting) {
            history.clear();
        }
    }

    /** Image picked for the next message (base64 JPEG), or null. */
    public static String pendingImage;

    public static void send(String text, Callback callback) {
        if (text == null) {
            text = "";
        }
        if (waiting || text.trim().isEmpty() && pendingImage == null) {
            return;
        }
        final Message outgoing = new Message(true, text.trim(), false);
        outgoing.image = pendingImage;
        pendingImage = null;
        history.add(outgoing);
        waiting = true;
        partial = "";
        final boolean streaming = OxConfig.getBool("ai_chat_streaming");
        final ArrayList<Message> ctx = context();
        final int provider = provider();
        final String key = OxConfig.getString(KEY_API_KEY).trim();
        final double temperature = Math.max(0, Math.min(20, OxConfig.getInt(KEY_TEMPERATURE))) / 10.0;
        final String model = modelName();
        final String prompt = rolePrompt();
        Utilities.globalQueue.postRunnable(() -> {
            String answer;
            boolean ok;
            try {
                if (key.isEmpty()) {
                    throw new IllegalStateException("API key is not configured");
                }
                final String url;
                final JSONObject body = new JSONObject();
                final String headerName;
                final String headerValue;
                if (provider == 0) {
                    url = "https://generativelanguage.googleapis.com/v1beta/models/" + model
                        + (streaming ? ":streamGenerateContent?alt=sse" : ":generateContent");
                    final JSONArray contents = new JSONArray();
                    for (Message m : ctx) {
                        final JSONArray parts = new JSONArray();
                        if (!m.text.isEmpty()) {
                            parts.put(new JSONObject().put("text", m.text));
                        }
                        if (m.image != null) {
                            parts.put(new JSONObject().put("inline_data", new JSONObject().put("mime_type", "image/jpeg").put("data", m.image)));
                        }
                        contents.put(new JSONObject()
                            .put("role", m.user ? "user" : "model")
                            .put("parts", parts));
                    }
                    body.put("contents", contents);
                    body.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", prompt))));
                    body.put("generationConfig", new JSONObject().put("temperature", temperature));
                    headerName = "x-goog-api-key";
                    headerValue = key;
                } else {
                    url = endpoint(provider);
                    final JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "system").put("content", prompt));
                    for (Message m : ctx) {
                        if (m.image != null) {
                            final JSONArray content = new JSONArray();
                            if (!m.text.isEmpty()) {
                                content.put(new JSONObject().put("type", "text").put("text", m.text));
                            }
                            content.put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", "data:image/jpeg;base64," + m.image)));
                            messages.put(new JSONObject().put("role", "user").put("content", content));
                        } else {
                            messages.put(new JSONObject().put("role", m.user ? "user" : "assistant").put("content", m.text));
                        }
                    }
                    body.put("model", model);
                    body.put("messages", messages);
                    body.put("temperature", temperature);
                    if (streaming) {
                        body.put("stream", true);
                    }
                    headerName = "Authorization";
                    headerValue = "Bearer " + key;
                }
                if (streaming) {
                    final String[] error = new String[1];
                    answer = postStream(url, headerName, headerValue, body.toString(), provider == 0, error, callback);
                    ok = answer != null && !answer.isEmpty();
                    if (!ok) {
                        answer = error[0] != null ? error[0] : "Empty response";
                    }
                } else {
                    final JSONObject response = post(url, headerName, headerValue, body.toString());
                    answer = provider == 0 ? parseGemini(response) : parseOpenAi(response);
                    ok = answer != null && !answer.isEmpty();
                    if (!ok) {
                        final JSONObject error = response.optJSONObject("error");
                        answer = error != null ? error.optString("message", "Empty response") : "Empty response";
                    }
                }
            } catch (Throwable e) {
                FileLog.e(e);
                answer = e.getMessage() != null ? e.getMessage() : e.toString();
                ok = false;
            }
            final String finalAnswer = answer;
            final boolean finalOk = ok;
            AndroidUtilities.runOnUIThread(() -> {
                waiting = false;
                partial = "";
                history.add(new Message(false, finalAnswer, !finalOk));
                if (callback != null) {
                    callback.onDone();
                }
            });
        });
    }

    private static JSONObject post(String url, String headerName, String headerValue, String body) throws Exception {
        final HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(120000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty(headerName, headerValue);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            final int code = connection.getResponseCode();
            final InputStream in = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            if (in != null) {
                try (InputStream stream = in) {
                    final byte[] chunk = new byte[8192];
                    int n;
                    while ((n = stream.read(chunk)) > 0) {
                        buffer.write(chunk, 0, n);
                    }
                }
            }
            final String text = buffer.toString("UTF-8");
            try {
                return new JSONObject(text);
            } catch (Exception e) {
                return new JSONObject().put("error", new JSONObject().put("message", "HTTP " + code));
            }
        } finally {
            connection.disconnect();
        }
    }

    /** Server-sent events: returns the whole answer; posts the growing text to {@link #partial}. */
    private static String postStream(String url, String headerName, String headerValue, String body, boolean gemini, String[] error, Callback callback) throws Exception {
        final HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(120000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("Accept", "text/event-stream");
            connection.setRequestProperty(headerName, headerValue);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            final int code = connection.getResponseCode();
            if (code >= 400) {
                final InputStream err = connection.getErrorStream();
                final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                if (err != null) {
                    try (InputStream stream = err) {
                        final byte[] chunk = new byte[8192];
                        int n;
                        while ((n = stream.read(chunk)) > 0) {
                            buffer.write(chunk, 0, n);
                        }
                    }
                }
                String message = "HTTP " + code;
                try {
                    final Object parsed = new org.json.JSONTokener(buffer.toString("UTF-8")).nextValue();
                    final JSONObject obj = parsed instanceof JSONArray ? ((JSONArray) parsed).optJSONObject(0) : (JSONObject) parsed;
                    final JSONObject e = obj != null ? obj.optJSONObject("error") : null;
                    if (e != null) {
                        message = e.optString("message", message);
                    }
                } catch (Exception ignore) {
                }
                error[0] = message;
                return null;
            }
            final StringBuilder answer = new StringBuilder();
            long lastPost = 0;
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    final String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) {
                        continue;
                    }
                    try {
                        final JSONObject obj = new JSONObject(data);
                        if (gemini) {
                            final String piece = parseGemini(obj);
                            if (piece != null) {
                                answer.append(piece);
                            }
                        } else {
                            final JSONArray choices = obj.optJSONArray("choices");
                            final JSONObject delta = choices != null && choices.optJSONObject(0) != null ? choices.optJSONObject(0).optJSONObject("delta") : null;
                            if (delta != null && !delta.isNull("content")) {
                                answer.append(delta.optString("content", ""));
                            }
                        }
                        final JSONObject e = obj.optJSONObject("error");
                        if (e != null) {
                            error[0] = e.optString("message", "Error");
                        }
                    } catch (Exception ignore) {
                    }
                    final long now = android.os.SystemClock.elapsedRealtime();
                    if (now - lastPost >= 120 && answer.length() > 0) {
                        lastPost = now;
                        final String text = answer.toString();
                        AndroidUtilities.runOnUIThread(() -> {
                            if (waiting) {
                                partial = text;
                                if (callback != null) {
                                    callback.onProgress();
                                }
                            }
                        });
                    }
                }
            }
            return answer.toString().trim();
        } finally {
            connection.disconnect();
        }
    }

    private static String parseOpenAi(JSONObject obj) {
        final JSONArray choices = obj.optJSONArray("choices");
        if (choices == null || choices.length() == 0) {
            return null;
        }
        final JSONObject message = choices.optJSONObject(0) != null ? choices.optJSONObject(0).optJSONObject("message") : null;
        return message != null ? message.optString("content", "").trim() : null;
    }

    private static String parseGemini(JSONObject obj) {
        final JSONArray candidates = obj.optJSONArray("candidates");
        if (candidates == null || candidates.length() == 0) {
            return null;
        }
        final JSONObject content = candidates.optJSONObject(0) != null ? candidates.optJSONObject(0).optJSONObject("content") : null;
        final JSONArray parts = content != null ? content.optJSONArray("parts") : null;
        if (parts == null) {
            return null;
        }
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length(); i++) {
            final JSONObject part = parts.optJSONObject(i);
            if (part != null) {
                sb.append(part.optString("text", ""));
            }
        }
        return sb.toString().trim();
    }
}
