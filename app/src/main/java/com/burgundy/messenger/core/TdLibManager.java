package com.burgundy.messenger.core;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import org.drinkless.tdlib.JsonClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.MessageItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** One-process TDLib JSON client. TDLib owns networking, state and local message storage. */
public final class TdLibManager {
    private static final String TAG = "BurgundyTD";
    private static volatile TdLibManager instance;

    public enum AuthStep { CONNECTING, PHONE, CODE, PASSWORD, EMAIL, EMAIL_CODE, REGISTER, READY, OTHER_DEVICE }

    public interface Listener {
        void onAuthStep(AuthStep step, String detail);
        void onAuthError(String message);
        void onChats(List<ChatItem> chats);
        void onMessages(long chatId, List<MessageItem> messages);
        void onProfile(String name, String username);
    }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicLong ids = new AtomicLong(1);
    private final Map<String, RequestCallback> pending = new ConcurrentHashMap<>();
    private final LinkedHashMap<Long, JSONObject> chatObjects = new LinkedHashMap<>();
    private volatile Listener listener;
    private volatile boolean started;
    private volatile AuthStep lastAuthStep = AuthStep.CONNECTING;
    private volatile String lastAuthDetail = "";
    private volatile int clientId = -1;
    private volatile long selectedChatId;
    private Thread receiver;

    private interface RequestCallback { void onResult(JSONObject object); }

    private TdLibManager(Context context) { app = context.getApplicationContext(); }
    public static TdLibManager get(Context context) {
        if (instance == null) synchronized (TdLibManager.class) {
            if (instance == null) instance = new TdLibManager(context);
        }
        return instance;
    }
    public void setListener(Listener value) {
        listener = value;
        if (value != null && started) {
            AuthStep step = lastAuthStep;
            String detail = lastAuthDetail;
            main.post(() -> {
                if (listener != value) return;
                value.onAuthStep(step, detail);
                if (step == AuthStep.READY) {
                    loadChats();
                    loadProfile();
                }
            });
        }
    }

    public synchronized void start() {
        if (started) return;
        started = true;
        try {
            clientId = JsonClient.createClientId();
            receiver = new Thread(this::receiveLoop, "Burgundy-TDLib-Receiver");
            receiver.setDaemon(true);
            receiver.start();
            postAuth(AuthStep.CONNECTING, "");
            request("getOption", object("name", "version"), null);
        } catch (Throwable error) {
            postError("Не удалось запустить TDLib: " + safeMessage(error));
        }
    }

    private void receiveLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                String raw = JsonClient.receive(1.0);
                if (raw == null || raw.isEmpty()) continue;
                JSONObject data = new JSONObject(raw);
                if (data.has("@extra")) {
                    String extra = String.valueOf(data.opt("@extra"));
                    RequestCallback callback = pending.remove(extra);
                    if (callback != null) callback.onResult(data);
                    if ("error".equals(data.optString("@type"))) handleError(data);
                } else {
                    handleUpdate(data);
                }
            } catch (Throwable error) {
                Log.w(TAG, "receive loop", error);
                postError("Проблема соединения с TDLib");
            }
        }
    }

    private void handleUpdate(JSONObject update) throws Exception {
        String type = update.optString("@type");
        if ("updateAuthorizationState".equals(type)) {
            handleAuthState(update.optJSONObject("authorization_state"));
        } else if ("updateNewChat".equals(type)) {
            upsertChat(update.optJSONObject("chat"));
        } else if ("updateChatLastMessage".equals(type)) {
            long id = update.optLong("chat_id");
            JSONObject chat = chatObjects.get(id);
            if (chat != null) {
                chat.put("last_message", update.optJSONObject("last_message"));
                upsertChat(chat);
            } else refreshChat(id);
        } else if ("updateChatTitle".equals(type)) {
            long id = update.optLong("chat_id");
            JSONObject chat = chatObjects.get(id);
            if (chat != null) { chat.put("title", update.optString("title")); publishChats(); }
            else refreshChat(id);
        } else if ("updateNewMessage".equals(type)) {
            JSONObject message = update.optJSONObject("message");
            if (message != null) {
                long chatId = message.optLong("chat_id");
                if (chatId == selectedChatId) loadHistory(chatId, false);
                refreshChat(chatId);
            }
        } else if ("updateMessageSendSucceeded".equals(type) || "updateMessageContent".equals(type) ||
                "updateMessageSendFailed".equals(type) || "updateDeleteMessages".equals(type)) {
            long chatId = update.optLong("chat_id", selectedChatId);
            if (chatId == selectedChatId && chatId != 0) loadHistory(chatId, false);
        }
    }

    private void handleAuthState(JSONObject state) throws Exception {
        if (state == null) return;
        String type = state.optString("@type");
        switch (type) {
            case "authorizationStateWaitTdlibParameters":
                String db = new java.io.File(app.getFilesDir(), "tdlib").getAbsolutePath();
                String files = new java.io.File(app.getFilesDir(), "tdlib-files").getAbsolutePath();
                new java.io.File(db).mkdirs();
                new java.io.File(files).mkdirs();
                JSONObject params = object(
                        "use_test_dc", false,
                        "database_directory", db,
                        "files_directory", files,
                        "database_encryption_key", DatabaseKeyStore.getOrCreate(app),
                        "use_file_database", true,
                        "use_chat_info_database", true,
                        "use_message_database", true,
                        "use_secret_chats", false,
                        "api_id", TelegramConfig.API_ID,
                        "api_hash", TelegramConfig.API_HASH,
                        "system_language_code", Locale.getDefault().toLanguageTag(),
                        "device_model", Build.MANUFACTURER + " " + Build.MODEL,
                        "system_version", "Android " + Build.VERSION.RELEASE,
                        "application_version", TelegramConfig.APP_VERSION
                );
                request("setTdlibParameters", params, null);
                postAuth(AuthStep.CONNECTING, "");
                break;
            case "authorizationStateWaitPhoneNumber": postAuth(AuthStep.PHONE, ""); break;
            case "authorizationStateWaitCode":
                JSONObject codeInfo = state.optJSONObject("code_info");
                String codeType = codeInfo == null ? "" : codeInfo.optJSONObject("type") == null ? "" : codeInfo.optJSONObject("type").optString("@type");
                postAuth(AuthStep.CODE, codeType);
                break;
            case "authorizationStateWaitPassword": postAuth(AuthStep.PASSWORD, state.optString("password_hint")); break;
            case "authorizationStateWaitEmailAddress": postAuth(AuthStep.EMAIL, ""); break;
            case "authorizationStateWaitEmailCode": postAuth(AuthStep.EMAIL_CODE, state.optJSONObject("code_info") == null ? "" : state.optJSONObject("code_info").optString("email_address_pattern")); break;
            case "authorizationStateWaitRegistration": postAuth(AuthStep.REGISTER, ""); break;
            case "authorizationStateWaitOtherDeviceConfirmation": postAuth(AuthStep.OTHER_DEVICE, state.optString("link")); break;
            case "authorizationStateReady":
                postAuth(AuthStep.READY, "");
                loadChats();
                loadProfile();
                break;
            case "authorizationStateWaitPremiumPurchase": postError("Для входа требуется Telegram Premium."); break;
            case "authorizationStateClosing": case "authorizationStateClosed": break;
            default: Log.i(TAG, "Auth state: " + type);
        }
    }

    public void submitPhone(String phone) { request("setAuthenticationPhoneNumber", object("phone_number", phone.trim(), "settings", JSONObject.NULL), null); }
    public void submitCode(String code) { request("checkAuthenticationCode", object("code", code.trim()), null); }
    public void submitPassword(String password) { request("checkAuthenticationPassword", object("password", password), null); }
    public void submitEmail(String email) { request("setAuthenticationEmailAddress", object("email_address", email.trim()), null); }
    public void submitEmailCode(String code) {
        JSONObject auth = object("@type", "emailAddressAuthenticationCode", "code", code.trim());
        request("checkAuthenticationEmailCode", object("code", auth), null);
    }
    public void submitRegistration(String first, String last) {
        request("registerUser", object("first_name", first.trim(), "last_name", last.trim(), "disable_notification", false), null);
    }
    public void resendCode() { request("resendAuthenticationCode", object("reason", JSONObject.NULL), null); }

    private void loadChats() {
        request("loadChats", object("chat_list", object("@type", "chatListMain"), "limit", 100), result -> {
            request("getChats", object("chat_list", object("@type", "chatListMain"), "limit", 100), response -> {
                if ("chats".equals(response.optString("@type"))) {
                    JSONArray chats = response.optJSONArray("chat_ids");
                    if (chats == null) chats = response.optJSONArray("chats");
                    if (chats != null) for (int i = 0; i < chats.length(); i++) {
                        Object value = chats.opt(i);
                        if (value instanceof JSONObject) upsertChat((JSONObject) value);
                        else if (value instanceof Number) refreshChat(((Number) value).longValue());
                    }
                    publishChats();
                }
            });
        });
    }

    private synchronized void upsertChat(JSONObject chat) {
        if (chat == null) return;
        chatObjects.put(chat.optLong("id"), chat);
        publishChats();
    }

    private void refreshChat(long chatId) {
        if (chatId == 0) return;
        request("getChat", object("chat_id", chatId), response -> {
            if ("chat".equals(response.optString("@type"))) upsertChat(response);
        });
    }

    private void publishChats() {
        List<ChatItem> items = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) {
                JSONObject last = chat.optJSONObject("last_message");
                String preview = last == null ? "" : messageText(last.optJSONObject("content"));
                String time = last == null ? "" : formatTime(last.optLong("date"));
                items.add(new ChatItem(chat.optLong("id"), chat.optString("title", "Чат"), preview, time, chat.optInt("unread_count")));
            }
        }
        Collections.sort(items, (a,b) -> {
            // TDLib's getChats result is ordered; keep insertion order when the remote order is unavailable.
            return 0;
        });
        main.post(() -> { Listener l = listener; if (l != null) l.onChats(items); });
    }

    public void openChat(long chatId) {
        selectedChatId = chatId;
        request("openChat", object("chat_id", chatId), null);
        loadHistory(chatId, true);
    }
    public void closeChat(long chatId) {
        if (selectedChatId == chatId) selectedChatId = 0;
        request("closeChat", object("chat_id", chatId), null);
    }
    private void loadHistory(long chatId, boolean showLoading) {
        request("getChatHistory", object("chat_id", chatId, "from_message_id", 0,
                "offset", 0, "limit", 60, "only_local", false), response -> {
            if (!"messages".equals(response.optString("@type"))) return;
            JSONArray array = response.optJSONArray("messages");
            List<MessageItem> items = new ArrayList<>();
            if (array != null) for (int i = array.length() - 1; i >= 0; i--) {
                JSONObject message = array.optJSONObject(i);
                if (message == null) continue;
                JSONObject content = message.optJSONObject("content");
                items.add(new MessageItem(message.optLong("id"), messageText(content),
                        formatTime(message.optLong("date")), message.optBoolean("is_outgoing")));
            }
            main.post(() -> { Listener l = listener; if (l != null) l.onMessages(chatId, items); });
        });
    }

    public void sendText(long chatId, String text) {
        JSONObject formatted = object("@type", "formattedText", "text", text, "entities", new JSONArray());
        JSONObject content = object("@type", "inputMessageText", "text", formatted,
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        request("sendMessage", object("chat_id", chatId, "topic_id", JSONObject.NULL,
                "reply_to", JSONObject.NULL, "options", JSONObject.NULL,
                "reply_markup", JSONObject.NULL, "input_message_content", content), null);
    }

    public void searchPublicChat(String username) {
        String clean = username.trim().replace("@", "");
        if (clean.isEmpty()) { postError("Введи @username"); return; }
        request("searchPublicChat", object("username", clean), response -> {
            if ("chat".equals(response.optString("@type"))) {
                upsertChat(response);
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onChats(snapshotChats());
                    openChat(response.optLong("id"));
                });
            } else if ("error".equals(response.optString("@type")) && response.optInt("code") == 404) {
                postError("Публичный чат не найден.");
            }
        });
    }

    private List<ChatItem> snapshotChats() {
        List<ChatItem> items = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) {
                JSONObject last = chat.optJSONObject("last_message");
                items.add(new ChatItem(chat.optLong("id"), chat.optString("title"),
                        last == null ? "" : messageText(last.optJSONObject("content")),
                        last == null ? "" : formatTime(last.optLong("date")), chat.optInt("unread_count")));
            }
        }
        return items;
    }

    private void loadProfile() {
        request("getMe", new JSONObject(), response -> {
            if ("user".equals(response.optString("@type"))) {
                String name = (response.optString("first_name") + " " + response.optString("last_name")).trim();
                String username = response.optString("username");
                main.post(() -> { Listener l = listener; if (l != null) l.onProfile(name, username); });
            }
        });
    }

    public void logout() { request("logOut", new JSONObject(), null); }

    private void request(String type, JSONObject params, RequestCallback callback) {
        try {
            if (clientId < 0) return;
            JSONObject request = new JSONObject();
            request.put("@type", type);
            if (params != null) {
                JSONArray names = params.names();
                if (names != null) for (int i = 0; i < names.length(); i++) {
                    String name = names.getString(i);
                    request.put(name, params.get(name));
                }
            }
            String extra = Long.toString(ids.getAndIncrement());
            request.put("@extra", extra);
            if (callback != null) pending.put(extra, callback);
            JsonClient.send(clientId, request.toString());
        } catch (Exception error) {
            Log.e(TAG, "request " + type, error);
            postError("Не удалось выполнить запрос");
        }
    }

    private void handleError(JSONObject error) {
        int code = error.optInt("code");
        // 404 is expected when loadChats reaches the end; 406 must not be processed or displayed.
        if (code == 404 || code == 406) return;
        postError(error.optString("message", "Ошибка Telegram"));
    }
    private void postAuth(AuthStep step, String detail) {
        lastAuthStep = step;
        lastAuthDetail = detail == null ? "" : detail;
        main.post(() -> { Listener l = listener; if (l != null) l.onAuthStep(step, lastAuthDetail); });
    }
    private void postError(String message) { main.post(() -> { Listener l = listener; if (l != null) l.onAuthError(message); }); }

    private static JSONObject object(Object... pairs) {
        JSONObject value = new JSONObject();
        try { for (int i = 0; i + 1 < pairs.length; i += 2) value.put(String.valueOf(pairs[i]), pairs[i + 1]); }
        catch (JSONException ignored) {}
        return value;
    }
    private static String messageText(JSONObject content) {
        if (content == null) return "";
        String type = content.optString("@type");
        if ("messageText".equals(type)) {
            JSONObject formatted = content.optJSONObject("text");
            return formatted == null ? "" : formatted.optString("text");
        }
        if (type.contains("Photo")) return "Фото";
        if (type.contains("Video")) return "Видео";
        if (type.contains("Document")) return "Файл";
        if (type.contains("Voice")) return "Голосовое сообщение";
        if (type.contains("Sticker")) return "Стикер";
        if (type.contains("Animation")) return "GIF";
        if (type.contains("Location")) return "Геопозиция";
        if (type.contains("Poll")) return "Опрос";
        return type.isEmpty() ? "" : "Вложение";
    }
    private static String formatTime(long epoch) {
        if (epoch <= 0) return "";
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(epoch * 1000));
    }
    private static String safeMessage(Throwable t) { return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
}
