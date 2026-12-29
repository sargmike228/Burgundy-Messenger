package com.burgundy.messenger.core;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.drinkless.tdlib.JsonClient;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import com.burgundy.messenger.BurgundyApp;
import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.ChatMemberItem;
import com.burgundy.messenger.model.MessageItem;
import com.burgundy.messenger.model.SessionItem;
import com.burgundy.messenger.model.StickerItem;
import com.burgundy.messenger.model.StoryItem;
import com.burgundy.messenger.model.ForumTopicItem;
import com.burgundy.messenger.model.TextEntity;
import com.burgundy.messenger.model.UserItem;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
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
        void onOlderMessages(long chatId, List<MessageItem> messages);
        void onMessagesDeleted(long chatId, List<Long> messageIds);
        void onProfile(String name, String username);
        void onProfilePhotoUpdated(String path);
        void onChatOpened(ChatItem chat);
        void onFileDownloaded(int fileId, String path);
        void onChatAction(long chatId, String action);
        void onMessageScheduled(long chatId, String text, long replyToMessageId);
        void onActiveSessions(List<SessionItem> sessions);
        void onInviteLink(String inviteLink);
        void onPublicChatsFound(List<ChatItem> chats);
        void onContactsFound(List<UserItem> users);
        void onUserBio(long userId, String bio);
        void onChatMembers(List<ChatMemberItem> members);
        void onStickers(List<StickerItem> stickers);
        void onStories(long chatId, List<StoryItem> stories);
        void onForumTopics(long chatId, List<ForumTopicItem> topics);
        void onBlockedUsers(List<UserItem> users);
        void onBotKeyboard(long chatId, long messageId, List<String> labels,
                           List<String> payloads, List<String> types);
    }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicLong ids = new AtomicLong(1);
    private final Map<String, RequestCallback> pending = new ConcurrentHashMap<>();
    private final Map<Integer, Boolean> pendingFileDownloads = new ConcurrentHashMap<>();
    private final Map<Integer, Long> notificationChatIds = new ConcurrentHashMap<>();
    private final LinkedHashMap<Long, JSONObject> chatObjects = new LinkedHashMap<>();
    private volatile Listener listener;
    private volatile boolean started;
    private volatile AuthStep lastAuthStep = AuthStep.CONNECTING;
    private volatile String lastAuthDetail = "";
    private volatile int clientId = -1;
    private volatile long selectedChatId;
    private volatile long selfUserId;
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
        } catch (Exception | LinkageError error) {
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
            } catch (Exception | LinkageError error) {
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
            JSONObject chat;
            synchronized (this) {
                chat = chatObjects.get(id);
                if (chat != null) {
                    chat.put("last_message", update.optJSONObject("last_message"));
                    chat.put("positions", update.optJSONArray("positions"));
                }
            }
            if (chat != null) {
                upsertChat(chat);
            } else refreshChat(id);
        } else if ("updateChatTitle".equals(type)) {
            long id = update.optLong("chat_id");
            JSONObject chat;
            synchronized (this) {
                chat = chatObjects.get(id);
                if (chat != null) chat.put("title", update.optString("title"));
            }
            if (chat != null) publishChats();
            else refreshChat(id);
        } else if ("updateChatPosition".equals(type)) {
            long chatId = update.optLong("chat_id");
            refreshChat(chatId);
        } else if ("updateChatReadInbox".equals(type)) {
            long chatId = update.optLong("chat_id");
            JSONObject chat;
            synchronized (this) {
                chat = chatObjects.get(chatId);
                if (chat != null) {
                    chat.put("unread_count", update.optInt("unread_count"));
                    chat.put("last_read_inbox_message_id", update.optLong("last_read_inbox_message_id"));
                }
            }
            if (chat != null) publishChats();
            else refreshChat(chatId);
        } else if ("updateChatReadOutbox".equals(type)) {
            long chatId = update.optLong("chat_id");
            JSONObject chat;
            synchronized (this) {
                chat = chatObjects.get(chatId);
                if (chat != null) {
                    chat.put("last_read_outbox_message_id", update.optLong("last_read_outbox_message_id"));
                }
            }
            if (chat != null) publishChats();
            else refreshChat(chatId);
            if (chatId == selectedChatId) loadHistory(chatId);
        } else if ("updateChatUnreadMentionCount".equals(type) ||
                "updateChatUnreadReactionCount".equals(type)) {
            long chatId = update.optLong("chat_id");
            JSONObject chat;
            synchronized (this) {
                chat = chatObjects.get(chatId);
                if (chat != null) {
                    if ("updateChatUnreadMentionCount".equals(type)) {
                        chat.put("unread_mention_count", update.optInt("unread_mention_count"));
                    } else {
                        chat.put("unread_reaction_count", update.optInt("unread_reaction_count"));
                    }
                }
            }
            if (chat != null) publishChats();
            else refreshChat(chatId);
        } else if ("updateNewMessage".equals(type)) {
            JSONObject message = update.optJSONObject("message");
            if (message != null) {
                long chatId = message.optLong("chat_id");
                if (chatId == selectedChatId) loadHistory(chatId);
                refreshChat(chatId);
            }
        } else if ("updateUserChatAction".equals(type)) {
            long chatId = update.optLong("chat_id");
            JSONObject sender = update.optJSONObject("sender_id");
            if (sender != null && "messageSenderUser".equals(sender.optString("@type")) &&
                    sender.optLong("user_id") == selfUserId) return;
            JSONObject action = update.optJSONObject("action");
            String actionType = action == null ? "" : action.optString("@type");
            String label = chatActionLabel(actionType);
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatAction(chatId, label);
            });
        } else if ("updateNotificationGroup".equals(type)) {
            int groupId = update.optInt("notification_group_id");
            long chatId = update.optLong("chat_id");
            if (chatId != 0) notificationChatIds.put(groupId, chatId);
        } else if ("updateNotification".equals(type)) {
            JSONObject notification = update.optJSONObject("notification");
            JSONObject notificationType = notification == null ? null : notification.optJSONObject("type");
            if (notificationType != null && "notificationTypeNewMessage".equals(notificationType.optString("@type"))) {
                JSONObject message = notificationType.optJSONObject("message");
                if (message != null) {
                    long chatId = message.optLong("chat_id",
                            notificationChatIds.getOrDefault(update.optInt("notification_group_id"), 0L));
                    JSONObject content = message.optJSONObject("content");
                    String body = messageText(content);
                    JSONObject chat = getChatSnapshot(chatId);
                    String title = chat == null ? "Новое сообщение" : chat.optString("title", "Новое сообщение");
                    if (chatId != selectedChatId) {
                        BurgundyApp.showMessageNotification(app, chatId, title,
                                body.isEmpty() ? "Вложение" : body,
                                notification.optBoolean("is_silent"));
                    }
                }
            }
        } else if ("updateFile".equals(type)) {
            JSONObject file = update.optJSONObject("file");
            if (file != null) reportDownloadedFile(file);
        } else if ("updateDeleteMessages".equals(type)) {
            long chatId = update.optLong("chat_id");
            JSONArray deletedIds = update.optJSONArray("message_ids");
            List<Long> ids = new ArrayList<>();
            if (deletedIds != null) {
                for (int i = 0; i < deletedIds.length(); i++) ids.add(deletedIds.optLong(i));
            }
            main.post(() -> { Listener l = listener; if (l != null) l.onMessagesDeleted(chatId, ids); });
            if (chatId == selectedChatId && chatId != 0) loadHistory(chatId);
        } else if ("updateMessageSendSucceeded".equals(type) || "updateMessageContent".equals(type) ||
                "updateMessageSendFailed".equals(type) || "updateMessageInteractionInfo".equals(type)) {
            long chatId = update.optLong("chat_id", selectedChatId);
            if (chatId == selectedChatId && chatId != 0) loadHistory(chatId);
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
    public void resendCode() {
        request("resendAuthenticationCode",
                object("reason", object("@type", "resendCodeReasonUserRequest")), null);
    }

    private void loadChats() {
        loadChatsFromList("chatListMain");
        loadChatsFromList("chatListArchive");
    }

    private void loadChatsFromList(String listType) {
        JSONObject chatList = object("@type", listType);
        request("loadChats", object("chat_list", chatList, "limit", 100), result -> {
            request("getChats", object("chat_list", chatList, "limit", 100), response -> {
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

    private synchronized JSONObject getChatSnapshot(long chatId) {
        return chatObjects.get(chatId);
    }

    private void reportDownloadedFile(JSONObject file) {
        int fileId = file.optInt("id");
        if (!pendingFileDownloads.containsKey(fileId)) return;
        JSONObject local = file.optJSONObject("local");
        if (local == null || !local.optBoolean("is_downloading_completed")) return;
        String path = local.optString("path");
        if (path.isEmpty()) return;
        pendingFileDownloads.remove(fileId);
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onFileDownloaded(fileId, path);
        });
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
                items.add(toChatItem(chat));
            }
        }
        Collections.sort(items, Comparator.comparing((ChatItem item) -> item.pinned).reversed()
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.lastMessageDate).reversed()));
        main.post(() -> { Listener l = listener; if (l != null) l.onChats(items); });
    }

    public void openChat(long chatId) {
        selectedChatId = chatId;
        request("openChat", object("chat_id", chatId), null);
        loadHistory(chatId);
    }
    public void closeChat(long chatId) {
        if (selectedChatId == chatId) selectedChatId = 0;
        cancelChatTyping(chatId);
        request("closeChat", object("chat_id", chatId), null);
    }

    public void sendChatTyping(long chatId) {
        if (chatId == 0) return;
        request("sendChatAction", object("chat_id", chatId, "message_thread_id", JSONObject.NULL,
                "action", object("@type", "chatActionTyping")), null);
    }

    public void cancelChatTyping(long chatId) {
        if (chatId == 0) return;
        request("sendChatAction", object("chat_id", chatId, "message_thread_id", JSONObject.NULL,
                "action", object("@type", "chatActionCancel")), null);
    }

    private static String chatActionLabel(String actionType) {
        switch (actionType) {
            case "chatActionTyping": return "печатает…";
            case "chatActionRecordingVoiceNote": return "записывает голосовое…";
            case "chatActionRecordingVideo": return "записывает видео…";
            case "chatActionUploadingPhoto": return "отправляет фото…";
            case "chatActionUploadingVideo": return "отправляет видео…";
            case "chatActionUploadingDocument": return "отправляет файл…";
            case "chatActionUploadingVoiceNote": return "отправляет голосовое…";
            case "chatActionCancel": return "";
            default: return "";
        }
    }
    private void loadHistory(long chatId) {
        request("getChatHistory", object("chat_id", chatId, "from_message_id", 0,
                "offset", 0, "limit", 60, "only_local", false), response -> {
            if (!"messages".equals(response.optString("@type"))) return;
            JSONArray messageIds = new JSONArray();
            JSONArray receivedMessages = response.optJSONArray("messages");
            if (receivedMessages != null) {
                for (int i = 0; i < receivedMessages.length(); i++) {
                    JSONObject message = receivedMessages.optJSONObject(i);
                    if (message != null) messageIds.put(message.optLong("id"));
                }
            }
            if (messageIds.length() > 0) {
                request("viewMessages", object("chat_id", chatId, "message_ids", messageIds,
                        "force_read", false, "source", JSONObject.NULL), null);
            }
            List<MessageItem> items = parseMessages(response);
            main.post(() -> { Listener l = listener; if (l != null) l.onMessages(chatId, items); });
        });
    }

    public void loadOlderMessages(long chatId, long fromMessageId) {
        if (chatId == 0 || fromMessageId == 0) return;
        request("getChatHistory", object("chat_id", chatId, "from_message_id", fromMessageId,
                "offset", 0, "limit", 60, "only_local", false), response -> {
            List<MessageItem> items = "messages".equals(response.optString("@type"))
                    ? parseMessages(response) : new ArrayList<>();
            main.post(() -> { Listener l = listener; if (l != null) l.onOlderMessages(chatId, items); });
        });
    }

    private List<MessageItem> parseMessages(JSONObject response) {
        JSONArray array = response.optJSONArray("messages");
        List<MessageItem> items = new ArrayList<>();
        if (array != null) for (int i = array.length() - 1; i >= 0; i--) {
            JSONObject message = array.optJSONObject(i);
            if (message == null) continue;
            items.add(parseMessage(message));
        }
        return items;
    }

    public void sendText(long chatId, String text) {
        sendTextReply(chatId, text, 0);
    }

    public void sendTextReply(long chatId, String text, long replyToMessageId) {
        JSONObject formatted = buildFormattedText(text);
        JSONObject content = object("@type", "inputMessageText", "text", formatted,
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        sendContent(chatId, content, replyToMessageId);
    }

    public void sendTextScheduled(long chatId, String text, long replyToMessageId, long sendDate) {
        if (sendDate <= System.currentTimeMillis() / 1000L) {
            postError("Время отправки должно быть в будущем");
            return;
        }
        JSONObject content = object("@type", "inputMessageText", "text", buildFormattedText(text),
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        sendContent(chatId, content, replyToMessageId, sendDate, text);
    }

    public void forwardMessages(long toChatId, long fromChatId, List<Long> messageIds) {
        JSONArray ids = new JSONArray();
        for (Long id : messageIds) ids.put(id);
        JSONObject options = object("@type", "messageSendOptions",
                "suggested_post_info", JSONObject.NULL,
                "disable_notification", false, "from_background", true,
                "protect_content", false, "allow_paid_broadcast", false,
                "paid_message_star_count", 0,
                "update_order_of_installed_sticker_sets", true,
                "scheduling_state", JSONObject.NULL, "effect_id", 0,
                "sending_id", 0, "only_preview", false);
        request("forwardMessages", object("chat_id", toChatId, "topic_id", JSONObject.NULL,
                "from_chat_id", fromChatId, "message_ids", ids, "options", options,
                "send_copy", true, "remove_caption", false), null);
    }

    public void resendMessage(long chatId, long messageId) {
        if (chatId == 0 || messageId == 0) return;
        JSONArray ids = new JSONArray();
        ids.put(messageId);
        request("resendMessages", object("chat_id", chatId, "message_ids", ids,
                "quote", JSONObject.NULL, "paid_message_star_count", 0), null);
    }

    public void sendPhoto(long chatId, String path) {
        sendPhoto(chatId, path, "");
    }

    public void sendPhoto(long chatId, String path, String caption) {
        JSONObject inputPhoto = object("@type", "inputPhoto",
                "photo", localFile(path), "thumbnail", JSONObject.NULL, "video", JSONObject.NULL,
                "added_sticker_file_ids", new JSONArray(), "width", 0, "height", 0);
        JSONObject content = object("@type", "inputMessagePhoto", "photo", inputPhoto,
                "caption", formattedCaption(caption), "show_caption_above_media", false,
                "self_destruct_type", JSONObject.NULL,
                "has_spoiler", false);
        sendContent(chatId, content, 0);
    }

    public void sendVideo(long chatId, String path) {
        sendVideo(chatId, path, "");
    }

    public void sendVideo(long chatId, String path, String caption) {
        JSONObject inputVideo = object("@type", "inputVideo",
                "video", localFile(path), "thumbnail", JSONObject.NULL, "cover", JSONObject.NULL,
                "start_timestamp", 0, "added_sticker_file_ids", new JSONArray(),
                "duration", 0, "width", 0, "height", 0, "supports_streaming", true);
        JSONObject content = object("@type", "inputMessageVideo",
                "video", inputVideo, "caption", formattedCaption(caption),
                "show_caption_above_media", false, "self_destruct_type", JSONObject.NULL,
                "has_spoiler", false);
        sendContent(chatId, content, 0);
    }

    public void sendAudio(long chatId, String path) {
        JSONObject inputAudio = object("@type", "inputAudio",
                "audio", localFile(path), "album_cover_thumbnail", JSONObject.NULL,
                "duration", 0, "title", "", "performer", "");
        JSONObject content = object("@type", "inputMessageAudio",
                "audio", inputAudio, "caption", emptyFormattedText());
        sendContent(chatId, content, 0);
    }

    public void sendDocument(long chatId, String path) {
        JSONObject inputDocument = object("@type", "inputDocument",
                "document", localFile(path), "thumbnail", JSONObject.NULL,
                "disable_content_type_detection", false);
        JSONObject content = object("@type", "inputMessageDocument",
                "document", inputDocument, "caption", emptyFormattedText());
        sendContent(chatId, content, 0);
    }

    public void sendAnimation(long chatId, String path, String caption) {
        JSONObject inputAnimation = object("@type", "inputAnimation",
                "animation", localFile(path), "thumbnail", JSONObject.NULL,
                "duration", 0, "width", 0, "height", 0);
        JSONObject content = object("@type", "inputMessageAnimation",
                "animation", inputAnimation, "caption", formattedCaption(caption),
                "show_caption_above_media", false, "has_spoiler", false);
        sendContent(chatId, content, 0);
    }

    public void sendVoice(long chatId, String path, int durationSeconds) {
        JSONObject inputVoice = object("@type", "inputVoiceNote",
                "voice_note", localFile(path), "duration",
                Math.max(1, durationSeconds), "waveform", "");
        JSONObject content = object("@type", "inputMessageVoiceNote",
                "voice_note", inputVoice, "caption", emptyFormattedText(),
                "self_destruct_type", JSONObject.NULL);
        sendContent(chatId, content, 0);
    }

    public void sendLocation(long chatId, double latitude, double longitude, float accuracy) {
        if (chatId == 0) return;
        JSONObject location = object("@type", "location",
                "latitude", latitude, "longitude", longitude,
                "horizontal_accuracy", accuracy,
                "live_period", 0, "heading", 0,
                "proximity_alert_radius", 0);
        JSONObject content = object("@type", "inputMessageLocation",
                "location", location,
                "live_period", 0,
                "heading", 0,
                "proximity_alert_radius", 0,
                "self_destruct_type", JSONObject.NULL);
        sendContent(chatId, content, 0);
    }

    public void searchStickers(String emoji) {
        String query = emoji == null ? "" : emoji.trim();
        if (query.isEmpty()) query = "😀";
        request("searchStickers", object("sticker_type", object("@type", "stickerTypeRegular"),
                "emoji", query, "limit", 40), response -> {
            JSONArray stickers = response.optJSONArray("stickers");
            publishStickers(stickers);
        });
    }

    public void sendSticker(long chatId, StickerItem sticker) {
        if (chatId == 0 || sticker == null || sticker.fileId <= 0) return;
        JSONObject stickerFile = object("@type", "inputFileId", "id", sticker.fileId);
        JSONObject content = object("@type", "inputMessageSticker",
                "sticker", stickerFile,
                "width", Math.max(1, sticker.width),
                "height", Math.max(1, sticker.height),
                "emoji", sticker.emoji);
        sendContent(chatId, content, 0);
    }

    public void getForumTopics(long chatId) {
        if (chatId == 0) return;
        request("getForumTopics", object("chat_id", chatId,
                "query", "", "offset_date", 0, "offset_message_id", 0,
                "offset_forum_topic_id", 0, "limit", 100,
                "exclude_closed", false, "exclude_open", false,
                "icon_custom_emoji_id", 0), response -> {
            JSONArray values = response.optJSONArray("topics");
            List<ForumTopicItem> topics = new ArrayList<>();
            if (values != null) for (int i = 0; i < values.length(); i++) {
                JSONObject topic = values.optJSONObject(i);
                if (topic == null) continue;
                JSONObject info = topic.optJSONObject("info");
                if (info == null) info = topic;
                topics.add(new ForumTopicItem(info.optLong("forum_topic_id",
                                info.optLong("topic_id")),
                        info.optString("name"),
                        info.optBoolean("is_closed"),
                        topic.optJSONObject("last_message") == null ? 0
                                : topic.optJSONObject("last_message").optLong("date")));
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onForumTopics(chatId, topics);
            });
        });
    }

    public void createForumTopic(long chatId, String name) {
        if (chatId == 0 || name == null || name.trim().isEmpty()) return;
        request("createForumTopic", object("chat_id", chatId,
                "name", name.trim(),
                "icon", object("@type", "forumTopicIcon",
                        "color", 0x6FB9F0, "custom_emoji_id", 0),
                "is_name_implicit", false), null);
    }

    public void getChatActiveStories(long chatId) {
        if (chatId == 0) return;
        request("getChatActiveStories", object("chat_id", chatId), response -> {
            JSONArray storyArray = response.optJSONArray("stories");
            List<StoryItem> items = new ArrayList<>();
            if (storyArray != null) for (int i = 0; i < storyArray.length(); i++) {
                JSONObject info = storyArray.optJSONObject(i);
                if (info != null) items.add(new StoryItem(info.optInt("story_id"),
                        info.optLong("date"), "", "storyInfo", 0));
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onStories(chatId, items);
            });
        });
    }

    public void getStory(long chatId, int storyId) {
        if (chatId == 0 || storyId <= 0) return;
        request("getStory", object("story_poster_chat_id", chatId,
                "story_id", storyId, "only_local", false), response -> {
            JSONObject formattedCaption = response.optJSONObject("caption");
            String caption = formattedCaption == null ? "" : formattedCaption.optString("text");
            JSONObject content = response.optJSONObject("content");
            String contentType = content == null ? "" : content.optString("@type");
            int fileId = 0;
            if (content != null) {
                if ("storyContentPhoto".equals(contentType)) {
                    JSONObject photo = content.optJSONObject("photo");
                    JSONArray sizes = photo == null ? null : photo.optJSONArray("sizes");
                    if (sizes != null) for (int i = sizes.length() - 1; i >= 0; i--) {
                        JSONObject size = sizes.optJSONObject(i);
                        JSONObject file = size == null ? null : size.optJSONObject("photo");
                        if (file != null) {
                            fileId = file.optInt("id");
                            break;
                        }
                    }
                } else if ("storyContentVideo".equals(contentType)) {
                    JSONObject video = content.optJSONObject("video");
                    JSONObject file = video == null ? null : video.optJSONObject("video");
                    if (file == null) file = video == null ? null : video.optJSONObject("file");
                    if (file != null) fileId = file.optInt("id");
                }
            }
            StoryItem item = new StoryItem(response.optInt("id"), response.optLong("date"),
                    caption, contentType, fileId);
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onStories(chatId, Collections.singletonList(item));
            });
        });
    }

    public void postStory(long chatId, String path, boolean isVideo, String caption) {
        if (chatId == 0 || path == null || path.trim().isEmpty()) return;
        JSONObject content;
        if (isVideo) {
            content = object("@type", "inputStoryContentVideo",
                    "video", localFile(path),
                    "duration", 0.0, "cover_frame_timestamp", 0.0,
                    "is_animation", false, "added_sticker_file_ids", new JSONArray());
        } else {
            content = object("@type", "inputStoryContentPhoto",
                    "photo", localFile(path),
                    "added_sticker_file_ids", new JSONArray());
        }
        JSONObject privacy = object("@type", "storyPrivacySettingsEveryone",
                "except_user_ids", new JSONArray());
        request("postStory", object("chat_id", chatId,
                "content", content,
                "caption", buildFormattedText(caption == null ? "" : caption),
                "privacy_settings", privacy,
                "active_period", 86400,
                "is_posted_to_chat_page", true,
                "protect_content", false,
                "areas", JSONObject.NULL,
                "music", JSONObject.NULL,
                "album_ids", new JSONArray(),
                "from_story_full_id", JSONObject.NULL), null);
    }

    private void publishStickers(JSONArray stickers) {
        List<StickerItem> items = new ArrayList<>();
        if (stickers != null) for (int i = 0; i < stickers.length(); i++) {
            JSONObject sticker = stickers.optJSONObject(i);
            if (sticker == null) continue;
            JSONObject file = sticker.optJSONObject("sticker");
            if (file == null) file = sticker.optJSONObject("file");
            if (file == null) continue;
            items.add(new StickerItem(file.optInt("id"), sticker.optString("emoji"),
                    sticker.optInt("width"), sticker.optInt("height")));
        }
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onStickers(items);
        });
    }

    public void sendPoll(long chatId, String question, List<String> options, boolean anonymous,
                         boolean multipleAnswers) {
        JSONArray pollOptions = new JSONArray();
        for (String option : options) {
            pollOptions.put(object("@type", "inputPollOption",
                    "text", buildFormattedText(option),
                    "media", JSONObject.NULL));
        }
        JSONObject content = object("@type", "inputMessagePoll",
                "question", buildFormattedText(question),
                "options", pollOptions,
                "description", emptyFormattedText(),
                "media", JSONObject.NULL,
                "is_anonymous", anonymous,
                "allows_multiple_answers", multipleAnswers,
                "allows_revoting", true,
                "members_only", false,
                "country_codes", new JSONArray(),
                "shuffle_options", false,
                "hide_results_until_closes", false,
                "type", object("@type", "pollTypeRegular"),
                "open_period", 0,
                "close_date", 0,
                "is_closed", false);
        sendContent(chatId, content, 0);
    }

    public void sendQuiz(long chatId, String question, List<String> options,
                         int correctOptionId, String explanation) {
        if (chatId == 0 || question == null || question.trim().isEmpty()
                || options == null || options.size() < 2
                || correctOptionId < 0 || correctOptionId >= options.size()) {
            postError("Для викторины нужны вопрос и хотя бы два варианта");
            return;
        }
        JSONArray pollOptions = new JSONArray();
        for (String option : options) {
            pollOptions.put(object("@type", "inputPollOption",
                    "text", buildFormattedText(option),
                    "media", JSONObject.NULL));
        }
        JSONObject content = object("@type", "inputMessagePoll",
                "question", buildFormattedText(question),
                "options", pollOptions,
                "description", buildFormattedText(explanation == null ? "" : explanation),
                "media", JSONObject.NULL,
                "is_anonymous", false,
                "allows_multiple_answers", false,
                "allows_revoting", false,
                "members_only", false,
                "country_codes", new JSONArray(),
                "shuffle_options", false,
                "hide_results_until_closes", false,
                "type", object("@type", "pollTypeQuiz",
                        "correct_option_id", correctOptionId,
                        "explanation", buildFormattedText(explanation == null ? "" : explanation)),
                "open_period", 0,
                "close_date", 0,
                "is_closed", false);
        sendContent(chatId, content, 0);
    }

    private void sendContent(long chatId, JSONObject content) {
        sendContent(chatId, content, 0);
    }

    private void sendContent(long chatId, JSONObject content, long replyToMessageId) {
        sendContent(chatId, content, replyToMessageId, 0, "");
    }

    private void sendContent(long chatId, JSONObject content, long replyToMessageId,
                             long sendDate, String scheduledText) {
        Object reply = JSONObject.NULL;
        if (replyToMessageId > 0) {
            reply = object("@type", "inputMessageReplyToMessage", "message_id", replyToMessageId,
                    "quote", JSONObject.NULL, "checklist_task_id", 0, "poll_option_id", "");
        }
        Object options = JSONObject.NULL;
        if (sendDate > 0) {
            options = object("@type", "messageSendOptions",
                    "suggested_post_info", JSONObject.NULL,
                    "disable_notification", false, "from_background", false,
                    "protect_content", false, "allow_paid_broadcast", false,
                    "paid_message_star_count", 0,
                    "update_order_of_installed_sticker_sets", false,
                    "scheduling_state", object("@type", "messageSchedulingStateSendAtDate",
                            "send_date", sendDate),
                    "effect_id", 0, "sending_id", 0, "only_preview", false);
        }
        request("sendMessage", object("chat_id", chatId, "topic_id", JSONObject.NULL,
                "reply_to", reply, "options", options,
                "reply_markup", JSONObject.NULL, "input_message_content", content), sendDate > 0
                ? response -> {
                    if ("message".equals(response.optString("@type"))) {
                        main.post(() -> {
                            Listener l = listener;
                            if (l != null) l.onMessageScheduled(chatId, scheduledText, replyToMessageId);
                        });
                    }
                } : null);
    }

    public void pinMessage(long chatId, long messageId) {
        request("pinChatMessage", object("chat_id", chatId, "message_id", messageId,
                "disable_notification", false, "only_for_self", false), null);
    }

    public void unpinMessage(long chatId, long messageId) {
        request("unpinChatMessage", object("chat_id", chatId, "message_id", messageId), null);
    }

    public void addReaction(long chatId, long messageId, String emoji) {
        JSONObject reaction = object("@type", "reactionTypeEmoji", "emoji", emoji);
        request("addMessageReaction", object("chat_id", chatId, "message_id", messageId,
                "reaction_type", reaction, "is_big", true, "update_recent_reactions", true), null);
    }

    public void removeReaction(long chatId, long messageId, String emoji) {
        JSONObject reaction = object("@type", "reactionTypeEmoji", "emoji", emoji);
        request("removeMessageReaction", object("chat_id", chatId, "message_id", messageId,
                "reaction_type", reaction), null);
    }

    public void setPollAnswer(long chatId, long messageId, List<Integer> optionIds) {
        JSONArray selected = new JSONArray();
        for (Integer optionId : optionIds) {
            if (optionId != null && optionId >= 0) selected.put(optionId);
        }
        if (selected.length() == 0) {
            postError("Выберите хотя бы один вариант ответа");
            return;
        }
        request("setPollAnswer", object("chat_id", chatId, "message_id", messageId,
                "option_ids", selected), null);
    }

    public void stopPoll(long chatId, long messageId) {
        if (chatId == 0 || messageId == 0) return;
        request("stopPoll", object("chat_id", chatId, "message_id", messageId,
                "reply_markup", JSONObject.NULL), null);
    }

    public void getCallbackQueryAnswer(long chatId, long messageId, String data) {
        if (chatId == 0 || messageId == 0 || data == null) return;
        request("getCallbackQueryAnswer", object("chat_id", chatId, "message_id", messageId,
                        "payload", object("@type", "callbackQueryPayloadData",
                                "data", data)),
                response -> {
                    if (!"callbackQueryAnswer".equals(response.optString("@type"))) return;
                    String text = response.optString("text");
                    String url = response.optString("url");
                    if (!url.isEmpty()) {
                        main.post(() -> {
                            try {
                                android.content.Intent intent =
                                        new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(url));
                                app.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                            } catch (Exception error) {
                                postError("Не удалось открыть ответ бота");
                            }
                        });
                    } else if (!text.isEmpty()) {
                        postError(text);
                    }
                });
    }

    public void searchChatMessages(long chatId, String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) return;
        request("searchChatMessages", object("chat_id", chatId, "topic_id", JSONObject.NULL,
                "query", clean, "sender_id", JSONObject.NULL, "from_message_id", 0,
                "offset", 0, "limit", 100, "filter", object("@type", "searchMessagesFilterEmpty")), response -> {
            if (!"foundChatMessages".equals(response.optString("@type"))) return;
            List<MessageItem> items = parseFoundMessages(response.optJSONArray("messages"));
            main.post(() -> { Listener l = listener; if (l != null) l.onMessages(chatId, items); });
        });
    }

    private List<MessageItem> parseFoundMessages(JSONArray array) {
        List<MessageItem> items = new ArrayList<>();
        if (array == null) return items;
        for (int i = array.length() - 1; i >= 0; i--) {
            JSONObject message = array.optJSONObject(i);
            if (message == null) continue;
            items.add(parseMessage(message));
        }
        return items;
    }

    private MessageItem parseMessage(JSONObject message) {
        JSONObject content = message.optJSONObject("content");
        JSONObject poll = content == null ? null : content.optJSONObject("poll");
        List<String> options = new ArrayList<>();
        List<Integer> voteCounts = new ArrayList<>();
        List<Boolean> chosenOptions = new ArrayList<>();
        String question = "";
        boolean pollClosed = false;
        boolean allowMultiple = false;
        boolean pollIsQuiz = false;
        int pollCorrectOptionId = -1;
        if (poll != null) {
            JSONObject formattedQuestion = poll.optJSONObject("question");
            question = formattedQuestion == null ? "" : formattedQuestion.optString("text");
            JSONArray pollOptionArray = poll.optJSONArray("options");
            if (pollOptionArray != null) {
                for (int i = 0; i < pollOptionArray.length(); i++) {
                    JSONObject option = pollOptionArray.optJSONObject(i);
                    JSONObject formattedOption = option == null ? null : option.optJSONObject("text");
                    options.add(formattedOption == null ? "" : formattedOption.optString("text"));
                    voteCounts.add(option == null ? 0 : option.optInt("voter_count"));
                    chosenOptions.add(option != null && option.optBoolean("is_chosen"));
                }
            }
            JSONObject pollType = poll.optJSONObject("type");
            allowMultiple = pollType != null && pollType.optBoolean("allow_multiple_answers");
            if (pollType != null && "pollTypeQuiz".equals(pollType.optString("@type"))) {
                pollIsQuiz = true;
                pollCorrectOptionId = pollType.optInt("correct_option_id", -1);
            }
            pollClosed = poll.optBoolean("is_closed");
        }
        publishBotKeyboard(message);
        return new MessageItem(message.optLong("id"), message.optLong("date"), messageText(content),
                formatTime(message.optLong("date")), message.optBoolean("is_outgoing"),
                content == null ? "" : content.optString("@type"),
                mediaFileId(content), mediaFileName(content), mediaFileSize(content),
                reactionSummary(message), chosenReaction(message), question, options,
                voteCounts, chosenOptions, pollClosed, allowMultiple, pollIsQuiz,
                pollCorrectOptionId, deliveryState(message), parseTextEntities(content));
    }

    private void publishBotKeyboard(JSONObject message) {
        JSONObject markup = message.optJSONObject("reply_markup");
        if (markup == null) return;
        String markupType = markup.optString("@type");
        if ("replyMarkupInlineKeyboard".equals(markupType)) {
            JSONArray rows = markup.optJSONArray("rows");
            if (rows == null) return;
            List<String> labels = new ArrayList<>();
            List<String> payloads = new ArrayList<>();
            List<String> types = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.optJSONArray(i);
                if (row == null) continue;
                for (int j = 0; j < row.length(); j++) {
                    JSONObject button = row.optJSONObject(j);
                    if (button == null) continue;
                    JSONObject type = button.optJSONObject("type");
                    if (type == null) continue;
                    String typeName = type.optString("@type");
                    if ("inlineKeyboardButtonTypeCallback".equals(typeName)) {
                        labels.add(button.optString("text"));
                        payloads.add(type.optString("data"));
                        types.add("callback");
                    } else if ("inlineKeyboardButtonTypeUrl".equals(typeName)
                            || "inlineKeyboardButtonTypeWebApp".equals(typeName)) {
                        labels.add(button.optString("text"));
                        payloads.add(type.optString("url"));
                        types.add("url");
                    } else if ("inlineKeyboardButtonTypeSwitchInlineQuery"
                            .equals(typeName)) {
                        labels.add(button.optString("text"));
                        payloads.add(type.optString("query"));
                        types.add("switchInline");
                    }
                }
            }
            if (labels.isEmpty()) return;
            long chatId = message.optLong("chat_id");
            long messageId = message.optLong("id");
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onBotKeyboard(chatId, messageId, labels, payloads, types);
            });
        } else if ("replyMarkupShowKeyboard".equals(markupType)) {
            JSONArray rows = markup.optJSONArray("rows");
            if (rows == null) return;
            List<String> labels = new ArrayList<>();
            List<String> payloads = new ArrayList<>();
            List<String> types = new ArrayList<>();
            for (int i = 0; i < rows.length(); i++) {
                JSONArray row = rows.optJSONArray(i);
                if (row == null) continue;
                for (int j = 0; j < row.length(); j++) {
                    JSONObject button = row.optJSONObject(j);
                    if (button == null) continue;
                    JSONObject type = button.optJSONObject("type");
                    if (type == null) continue;
                    String typeName = type.optString("@type");
                    labels.add(button.optString("text"));
                    payloads.add(button.optString("text"));
                    types.add("reply");
                }
            }
            if (labels.isEmpty()) return;
            long chatId = message.optLong("chat_id");
            long messageId = message.optLong("id");
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onBotKeyboard(chatId, messageId, labels, payloads, types);
            });
        }
    }

    private static List<TextEntity> parseTextEntities(JSONObject content) {
        List<TextEntity> entities = new ArrayList<>();
        JSONObject formatted = content == null ? null : content.optJSONObject("text");
        JSONArray values = formatted == null ? null : formatted.optJSONArray("entities");
        if (values == null) return entities;
        for (int i = 0; i < values.length(); i++) {
            JSONObject entity = values.optJSONObject(i);
            JSONObject type = entity == null ? null : entity.optJSONObject("type");
            if (entity == null || type == null) continue;
            entities.add(new TextEntity(entity.optInt("offset"), entity.optInt("length"),
                    type.optString("@type"), type.optString("url")));
        }
        return entities;
    }

    private String deliveryState(JSONObject message) {
        if (!message.optBoolean("is_outgoing")) return "";
        JSONObject sendingState = message.optJSONObject("sending_state");
        String sendingType = sendingState == null ? "" : sendingState.optString("@type");
        if ("messageSendingStatePending".equals(sendingType)) return "sending";
        if ("messageSendingStateFailed".equals(sendingType)) {
            boolean retryable = sendingState.optBoolean("can_retry")
                    && sendingState.optLong("required_paid_message_star_count") == 0;
            return retryable ? "failed_retryable" : "failed";
        }
        JSONObject chat = getChatSnapshot(message.optLong("chat_id"));
        return chat != null && message.optLong("id") <= chat.optLong("last_read_outbox_message_id")
                ? "read" : "sent";
    }

    public void archiveChat(long chatId, boolean archive) {
        if (archive) {
            request("addChatToList", object("chat_id", chatId,
                    "chat_list", object("@type", "chatListArchive")), null);
        } else {
            request("addChatToList", object("chat_id", chatId,
                    "chat_list", object("@type", "chatListMain")), null);
        }
        loadChats();
    }

    public void pinChat(long chatId, boolean pin) {
        request("toggleChatIsPinned", object("chat_list", object("@type", "chatListMain"),
                "chat_id", chatId, "is_pinned", pin), null);
        loadChats();
    }

    public void muteChat(long chatId, boolean mute) {
        muteChat(chatId, mute ? Integer.MAX_VALUE : 0);
    }

    public void muteChat(long chatId, int durationSeconds) {
        int muteFor = Math.max(0, durationSeconds);
        JSONObject settings = object("@type", "chatNotificationSettings",
                "use_default_mute_for", false,
                "mute_for", muteFor,
                "use_default_sound", true, "sound_id", JSONObject.NULL,
                "use_default_show_preview", true, "show_preview", true,
                "use_default_mute_stories", true, "mute_stories", false,
                "use_default_story_sound", true, "story_sound_id", 0,
                "use_default_show_story_poster", true, "show_story_poster", true,
                "use_default_disable_pinned_message_notifications", true,
                "disable_pinned_message_notifications", false,
                "use_default_disable_mention_notifications", true,
                "disable_mention_notifications", false);
        request("setChatNotificationSettings", object("chat_id", chatId, "notification_settings", settings), null);
    }

    public void editMessageText(long chatId, long messageId, String text) {
        JSONObject formatted = buildFormattedText(text);
        JSONObject content = object("@type", "inputMessageText", "text", formatted,
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        request("editMessageText", object("chat_id", chatId, "message_id", messageId,
                "input_message_content", content), null);
    }

    private static JSONObject localFile(String path) {
        return object("@type", "inputFileLocal", "path", path);
    }

    private static JSONObject emptyFormattedText() {
        return object("@type", "formattedText", "text", "", "entities", new JSONArray());
    }

    private static JSONObject formattedCaption(String caption) {
        return caption == null || caption.trim().isEmpty()
                ? emptyFormattedText() : buildFormattedText(caption.trim());
    }

    public void deleteMessage(long chatId, long messageId) {
        JSONArray ids = new JSONArray();
        ids.put(messageId);
        request("deleteMessages", object("chat_id", chatId, "message_ids", ids, "revoke", true), null);
    }

    public void deleteChat(long chatId) {
        request("deleteChatHistory", object("chat_id", chatId, "remove_from_chat_list", true, "revoke", true), result -> {
            if ("ok".equals(result.optString("@type"))) {
                synchronized (this) { chatObjects.remove(chatId); }
                publishChats();
            }
        });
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
                    if (l != null) l.onChatOpened(toChatItem(response));
                });
            } else if ("error".equals(response.optString("@type")) && response.optInt("code") == 404) {
                postError("Публичный чат не найден.");
            }
        });
    }

    public void searchPublicChats(String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) {
            postError("Введите название группы или канала");
            return;
        }
        request("searchPublicChats", object("query", clean), response -> {
            if (!"chats".equals(response.optString("@type"))) return;
            JSONArray chatIds = response.optJSONArray("chat_ids");
            List<ChatItem> results = Collections.synchronizedList(new ArrayList<>());
            if (chatIds == null || chatIds.length() == 0) {
                publishPublicChats(results);
                return;
            }
            AtomicLong remaining = new AtomicLong(chatIds.length());
            for (int i = 0; i < chatIds.length(); i++) {
                long chatId = chatIds.optLong(i);
                request("getChat", object("chat_id", chatId), chat -> {
                    if ("chat".equals(chat.optString("@type"))) results.add(toChatItem(chat));
                    if (remaining.decrementAndGet() == 0) publishPublicChats(results);
                });
            }
        });
    }

    private void publishPublicChats(List<ChatItem> chats) {
        List<ChatItem> snapshot;
        synchronized (chats) {
            snapshot = new ArrayList<>(chats);
        }
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onPublicChatsFound(snapshot);
        });
    }

    private List<ChatItem> snapshotChats() {
        List<ChatItem> items = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) items.add(toChatItem(chat));
        }
        Collections.sort(items, Comparator.comparing((ChatItem item) -> item.pinned).reversed()
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.lastMessageDate).reversed()));
        return items;
    }

    private static ChatItem toChatItem(JSONObject chat) {
        JSONObject last = chat.optJSONObject("last_message");
        JSONObject type = chat.optJSONObject("type");
        String typeName = type == null ? "" : type.optString("@type");
        boolean group = "chatTypeBasicGroup".equals(typeName) || "chatTypeSupergroup".equals(typeName);
        boolean channel = "chatTypeSupergroup".equals(typeName) && type.optBoolean("is_channel");
        long userId = "chatTypePrivate".equals(typeName) ? type.optLong("user_id") : 0;
        boolean archived = false;
        boolean pinned = false;
        JSONArray positions = chat.optJSONArray("positions");
        if (positions != null) for (int i = 0; i < positions.length(); i++) {
            JSONObject position = positions.optJSONObject(i);
            JSONObject list = position == null ? null : position.optJSONObject("list");
            String listType = list == null ? "" : list.optString("@type");
            if ("chatListArchive".equals(listType)) archived = position.optLong("order") != 0;
            if ("chatListMain".equals(listType)) pinned = position.optBoolean("is_pinned");
        }
        return new ChatItem(chat.optLong("id"), chat.optString("title", "Чат"),
                last == null ? "" : messageText(last.optJSONObject("content")),
                last == null ? "" : formatTime(last.optLong("date")), chat.optInt("unread_count"),
                last == null ? 0 : last.optLong("date"), group, channel, userId, archived, pinned);
    }

    private void loadProfile() {
        request("getMe", new JSONObject(), response -> {
            if ("user".equals(response.optString("@type"))) {
                selfUserId = response.optLong("id");
                String name = (response.optString("first_name") + " " + response.optString("last_name")).trim();
                String username = response.optString("username");
                main.post(() -> { Listener l = listener; if (l != null) l.onProfile(name, username); });
            }
        });
    }

    public void openSavedMessages() {
        if (selfUserId <= 0) {
            request("getMe", new JSONObject(), response -> {
                if ("user".equals(response.optString("@type"))) {
                    selfUserId = response.optLong("id");
                    request("createPrivateChat", object("user_id", selfUserId, "force", true), chatResponse -> {
                        if ("chat".equals(chatResponse.optString("@type"))) {
                            upsertChat(chatResponse);
                            main.post(() -> {
                                openChat(chatResponse.optLong("id"));
                                Listener l = listener;
                                if (l != null) l.onChatOpened(toChatItem(chatResponse));
                            });
                        }

                    });
                }
            });
            return;
        }
        request("createPrivateChat", object("user_id", selfUserId, "force", true), chatResponse -> {
            if ("chat".equals(chatResponse.optString("@type"))) {
                upsertChat(chatResponse);
                main.post(() -> {
                    openChat(chatResponse.optLong("id"));
                    Listener l = listener;
                    if (l != null) l.onChatOpened(toChatItem(chatResponse));
                });
            }
        });
    }

    public void openChatById(long chatId) {
        if (chatId == 0) return;
        request("getChat", object("chat_id", chatId), response -> {
            if (!"chat".equals(response.optString("@type"))) return;
            upsertChat(response);
            main.post(() -> {
                openChat(chatId);
                Listener l = listener;
                if (l != null) l.onChatOpened(toChatItem(response));
            });
        });
    }

    public void logout() { request("logOut", new JSONObject(), null); }

    public void registerPushToken(String token) {
        String cleanToken = token == null ? "" : token.trim();
        request("registerDevice", object("device_token",
                        object("@type", "deviceTokenFirebaseCloudMessaging",
                                "token", cleanToken, "encrypt", true),
                        "other_user_ids", new JSONArray()),
                response -> {
                    if ("pushReceiverId".equals(response.optString("@type"))) {
                        main.post(() -> {
                            SharedPreferences prefs = app.getSharedPreferences("burgundy_push",
                                    Context.MODE_PRIVATE);
                            prefs.edit().putString("push_token", cleanToken)
                                    .putLong("push_receiver_id", response.optLong("id")).apply();
                        });
                    }
                });
    }

    public void unregisterPushToken() {
        SharedPreferences prefs = app.getSharedPreferences("burgundy_push", Context.MODE_PRIVATE);
        prefs.edit().remove("push_receiver_id").remove("push_token").apply();
        request("registerDevice", object("device_token",
                        object("@type", "deviceTokenFirebaseCloudMessaging",
                                "token", "", "encrypt", true),
                        "other_user_ids", new JSONArray()), null);
    }

    public void setProfileName(String firstName, String lastName) {
        request("setName", object("first_name", firstName.trim(), "last_name", lastName.trim()), null);
        loadProfile();
    }

    public void setProfileBio(String bio) {
        request("setBio", object("bio", bio.trim()), null);
    }

    public void setProfilePhoto(String path, boolean isPublic) {
        JSONObject photo = object("@type", "inputChatPhotoStatic",
                "photo", localFile(path), "added_sticker_file_ids", new JSONArray());
        request("setProfilePhoto", object("photo", photo, "is_public", isPublic), response -> {
            if ("ok".equals(response.optString("@type"))) {
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onProfilePhotoUpdated(path);
                });
            }
        });
    }

    public void checkUsername(String username) {
        String clean = username.trim().replace("@", "").replaceAll("[^A-Za-z0-9_]", "");
        if (clean.isEmpty()) {
            postError("Введите имя пользователя");
            return;
        }
        request("checkChatUsername", object("chat_id", 0, "username", clean), response -> {
            String type = response.optString("@type");
            main.post(() -> {
                Listener l = listener;
                if (l == null) return;
                if ("ok".equals(type)) l.onAuthError("Имя @" + clean + " свободно");
                else if ("checkChatUsernameResultOk".equals(type)) l.onAuthError("Имя @" + clean + " свободно");
                else l.onAuthError("Имя @" + clean + " недоступно");
            });
        });
    }

    public void setUsername(String username) {
        request("setUsername", object("username", username.trim().replace("@", "")), null);
        loadProfile();
    }

    public void setPrivacy(String settingType, boolean contactsOnly) {
        JSONArray rules = new JSONArray();
        rules.put(object("@type", contactsOnly
                ? "userPrivacySettingRuleAllowContacts"
                : "userPrivacySettingRuleAllowAll"));
        request("setUserPrivacySettingRules",
                object("setting", object("@type", settingType),
                        "rules", object("@type", "userPrivacySettingRules", "rules", rules)),
                null);
    }

    public void getBlockedUsers() {
        request("getBlockedMessageSenders", object("offset", 0, "limit", 100),
                response -> {
                    JSONArray senders = response.optJSONArray("senders");
                    if (senders == null) senders = response.optJSONArray("blocked_senders");
                    if (senders == null) {
                        main.post(() -> {
                            Listener l = listener;
                            if (l != null) l.onBlockedUsers(Collections.emptyList());
                        });
                        return;
                    }
                    List<UserItem> users = Collections.synchronizedList(new ArrayList<>());
                    AtomicLong remaining = new AtomicLong(senders.length());
                    if (senders.length() == 0) {
                        main.post(() -> {
                            Listener l = listener;
                            if (l != null) l.onBlockedUsers(Collections.emptyList());
                        });
                        return;
                    }
                    for (int i = 0; i < senders.length(); i++) {
                        JSONObject sender = senders.optJSONObject(i);
                        JSONObject senderId = sender == null ? null : sender.optJSONObject("sender_id");
                        long userId = senderId == null ? 0 : senderId.optLong("user_id");
                        if (userId <= 0) {
                            if (remaining.decrementAndGet() == 0) publishBlockedUsers(users);
                            continue;
                        }
                        request("getUser", object("user_id", userId), user -> {
                            if ("user".equals(user.optString("@type"))) {
                                String name = (user.optString("first_name") + " " +
                                        user.optString("last_name")).trim();
                                users.add(new UserItem(userId,
                                        name.isEmpty() ? "Пользователь" : name,
                                        user.optString("username"),
                                        user.optString("first_name"),
                                        user.optString("last_name"),
                                        user.optString("phone_number")));
                            }
                            if (remaining.decrementAndGet() == 0) publishBlockedUsers(users);
                        });
                    }
                });
    }

    private void publishBlockedUsers(List<UserItem> users) {
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onBlockedUsers(new ArrayList<>(users));
        });
    }

    public void getActiveSessions() {
        request("getActiveSessions", new JSONObject(), response -> {
            if ("sessions".equals(response.optString("@type"))) {
                JSONArray values = response.optJSONArray("sessions");
                List<SessionItem> sessions = new ArrayList<>();
                if (values != null) {
                    for (int i = 0; i < values.length(); i++) {
                        JSONObject session = values.optJSONObject(i);
                        if (session == null) continue;
                        String description = session.optString("application_name", "Приложение") + " · " +
                                session.optString("device_model", "Устройство") + " · " +
                                session.optString("location", "Местоположение неизвестно");
                        sessions.add(new SessionItem(session.optLong("id"), description,
                                session.optBoolean("is_current"), session.optBoolean("can_terminate")));
                    }
                }
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onActiveSessions(sessions);
                });
            }
        });
    }

    public void terminateAllOtherSessions() {
        request("terminateAllOtherSessions", new JSONObject(), response -> {
            if ("ok".equals(response.optString("@type"))) getActiveSessions();
        });
    }

    public void terminateSession(long sessionId) {
        if (sessionId <= 0) return;
        request("terminateSession", object("session_id", sessionId), response -> {
            if ("ok".equals(response.optString("@type"))) getActiveSessions();
        });
    }

    public void createPrivateChat(long userId) {
        request("createPrivateChat", object("user_id", userId, "force", true), response -> {
            if ("chat".equals(response.optString("@type"))) {
                upsertChat(response);
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onChatOpened(toChatItem(response));
                });
            }
        });
    }

    public void createSecretChat(long userId) {
        if (userId <= 0) return;
        request("createNewSecretChat", object("user_id", userId), response -> {
            if ("chat".equals(response.optString("@type"))) {
                upsertChat(response);
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onChatOpened(toChatItem(response));
                });
            } else {
                postError("Не удалось создать секретный чат");
            }
        });
    }

    public void getContacts() {
        request("getContacts", new JSONObject(), this::loadContactUsers);
    }

    public void removeContact(long userId) {
        if (userId <= 0) return;
        JSONArray userIds = new JSONArray();
        userIds.put(userId);
        request("removeContacts", object("user_ids", userIds), response -> {
            if ("ok".equals(response.optString("@type"))) getContacts();
        });
    }

    public void setMessageSenderBlocked(long userId, boolean blocked) {
        if (userId <= 0) return;
        request("toggleMessageSenderIsBlocked",
                object("sender_id", object("@type", "messageSenderUser", "user_id", userId),
                        "is_blocked", blocked), null);
    }

    public void reportChat(long chatId, String reason, String text) {
        if (chatId == 0) return;
        JSONArray messageIds = new JSONArray();
        JSONObject reportReason;
        if ("spam".equals(reason)) reportReason = object("@type", "chatReportReasonSpam");
        else if ("violence".equals(reason)) reportReason = object("@type", "chatReportReasonViolence");
        else if ("pornography".equals(reason)) reportReason = object("@type", "chatReportReasonPornography");
        else if ("personal".equals(reason)) reportReason = object("@type", "chatReportReasonPersonalDetails");
        else reportReason = object("@type", "chatReportReasonCustom");
        request("reportChat", object("chat_id", chatId, "message_ids", messageIds,
                "reason", reportReason, "text", text == null ? "" : text.trim()), null);
    }

    public void reportUser(long userId, String reason, String text) {
        if (userId <= 0) return;
        request("createPrivateChat", object("user_id", userId, "force", true), response -> {
            if ("chat".equals(response.optString("@type"))) {
                reportChat(response.optLong("id"), reason, text);
            }
        });
    }

    public void deleteAccount(String password, String reason) {
        if (password == null || password.isEmpty()) {
            postError("Для удаления аккаунта нужен пароль двухэтапной проверки");
            return;
        }
        request("deleteAccount", object("password", password,
                "reason", reason == null ? "" : reason.trim()), null);
    }

    public void addContactByUsername(String username) {
        String clean = username == null ? "" : username.trim().replaceFirst("^@", "");
        if (clean.isEmpty()) {
            postError("Введите имя пользователя");
            return;
        }
        request("searchPublicChat", object("username", clean), chat -> {
            if ("error".equals(chat.optString("@type"))) {
                if (chat.optInt("code") == 404) postError("Пользователь не найден");
                return;
            }
            JSONObject type = chat.optJSONObject("type");
            if (!"chat".equals(chat.optString("@type")) || type == null ||
                    !"chatTypePrivate".equals(type.optString("@type"))) {
                postError("Пользователь не найден или это не личный аккаунт");
                return;
            }
            long userId = type.optLong("user_id");
            if (userId <= 0) {
                postError("Не удалось определить пользователя");
                return;
            }
            request("getUser", object("user_id", userId), user -> {
                if (!"user".equals(user.optString("@type"))) {
                    if ("error".equals(user.optString("@type")) && user.optInt("code") == 404) {
                        postError("Пользователь больше недоступен");
                    }
                    return;
                }
                JSONObject contact = object("@type", "contact",
                        "phone_number", "", "first_name", user.optString("first_name"),
                        "last_name", user.optString("last_name"), "vcard", "", "user_id", userId);
                request("addContact", object("contact", contact, "share_phone_number", false), result -> {
                    if ("ok".equals(result.optString("@type"))) getContacts();
                });
            });
        });
    }

    public void searchContacts(String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) {
            getContacts();
            return;
        }
        request("searchContacts", object("query", clean, "limit", 50), this::loadContactUsers);
    }

    private void loadContactUsers(JSONObject response) {
        if (!"users".equals(response.optString("@type"))) return;
        JSONArray ids = response.optJSONArray("user_ids");
        if (ids == null) ids = response.optJSONArray("users");
        if (ids == null || ids.length() == 0) {
            publishContacts(new ArrayList<>());
            return;
        }
        List<UserItem> users = Collections.synchronizedList(new ArrayList<>());
        AtomicLong remaining = new AtomicLong(ids.length());
        for (int i = 0; i < ids.length(); i++) {
            long userId = ids.optLong(i);
            request("getUser", object("user_id", userId), user -> {
                if ("user".equals(user.optString("@type"))) {
                    String name = (user.optString("first_name") + " " + user.optString("last_name")).trim();
                    users.add(new UserItem(userId, name.isEmpty() ? "Пользователь" : name,
                            user.optString("username"), user.optString("first_name"),
                            user.optString("last_name"), user.optString("phone_number")));
                }
                if (remaining.decrementAndGet() == 0) publishContacts(users);
            });
        }
    }

    private void publishContacts(List<UserItem> users) {
        List<UserItem> snapshot;
        synchronized (users) {
            snapshot = new ArrayList<>(users);
        }
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onContactsFound(snapshot);
        });
    }

    public void sendContactMessage(long chatId, UserItem user) {
        if (chatId == 0 || user == null || user.id <= 0) return;
        JSONObject contact = object("@type", "contact", "phone_number", user.phoneNumber,
                "first_name", user.firstName, "last_name", user.lastName,
                "vcard", "", "user_id", user.id);
        sendContent(chatId, object("@type", "inputMessageContact", "contact", contact), 0);
    }

    public void getUserBio(long userId) {
        if (userId <= 0) return;
        request("getUserFullInfo", object("user_id", userId), response -> {
            if (!"userFullInfo".equals(response.optString("@type"))) return;
            JSONObject bio = response.optJSONObject("bio");
            String text = bio == null ? "" : bio.optString("text");
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onUserBio(userId, text);
            });
        });
    }

    public void createBasicGroup(List<Long> userIds, String title) {
        JSONArray ids = new JSONArray();
        for (Long id : userIds) ids.put(id);
        request("createNewBasicGroupChat", object("user_ids", ids, "title", title.trim(),
                "message_auto_delete_time", 0), response -> {
            if ("createdBasicGroupChat".equals(response.optString("@type"))) {
                refreshChat(response.optLong("chat_id"));
                loadChats();
            }
        });
    }

    public void createSupergroup(String title, String description, boolean isChannel) {
        request("createNewSupergroupChat",
                object("title", title.trim(), "is_forum", false, "is_channel", isChannel,
                        "description", description == null ? "" : description.trim(),
                        "location", JSONObject.NULL, "message_auto_delete_time", 0, "for_import", false),
                response -> {
                    if ("chat".equals(response.optString("@type"))) upsertChat(response);
                });
    }

    public void checkAndJoinInviteLink(String inviteLink) {
        String link = inviteLink == null ? "" : inviteLink.trim();
        if (link.isEmpty()) return;
        request("checkChatInviteLink", object("invite_link", link), response -> {
            if (!"chatInviteLinkInfo".equals(response.optString("@type"))) {
                postError("Приглашение недействительно или недоступно");
                return;
            }
            String title = response.optString("title", "чат");
            int members = response.optInt("member_count");
            boolean joinRequest = response.optBoolean("creates_join_request");
            main.post(() -> {
                Listener l = listener;
                if (l instanceof InviteLinkListener) {
                    ((InviteLinkListener) l).onInviteLinkInfo(link, title, members, joinRequest);
                } else {
                    postError("Информация о приглашении получена");
                }
            });
        });
    }

    public void joinChatByInviteLink(String inviteLink) {
        String link = inviteLink == null ? "" : inviteLink.trim();
        if (link.isEmpty()) return;
        request("joinChatByInviteLink", object("invite_link", link), response -> {
            if ("chat".equals(response.optString("@type"))) {
                upsertChat(response);
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onChatOpened(toChatItem(response));
                });
            } else {
                postError("Не удалось вступить в чат");
            }
        });
    }

    public interface InviteLinkListener {
        void onInviteLinkInfo(String inviteLink, String title, int memberCount,
                              boolean createsJoinRequest);
    }

    public void createChatInviteLink(long chatId) {
        JSONObject chat = getChatSnapshot(chatId);
        JSONObject chatType = chat == null ? null : chat.optJSONObject("type");
        if (chatType != null && "chatTypeBasicGroup".equals(chatType.optString("@type"))) {
            request("exportChatInviteLink", object("chat_id", chatId), response -> {
                if ("text".equals(response.optString("@type"))) {
                    publishInviteLink(response.optString("text"));
                }
            });
            return;
        }
        request("createChatInviteLink", object("chat_id", chatId, "name", "",
                "expiration_date", 0, "member_limit", 0, "creates_join_request", false,
                "subscription_pricing", JSONObject.NULL), response -> {
            if ("chatInviteLink".equals(response.optString("@type"))) {
                publishInviteLink(response.optString("invite_link"));
            }
        });
    }

    public void getChatMembers(long chatId) {
        JSONObject chat = getChatSnapshot(chatId);
        JSONObject type = chat == null ? null : chat.optJSONObject("type");
        if (type == null) {
            postError("Тип чата недоступен");
            return;
        }
        String typeName = type.optString("@type");
        if ("chatTypeSupergroup".equals(typeName) || "chatTypeChannel".equals(typeName)
                || "chatTypeSupergroup".equals(type.optString("supergroup"))) {
            long supergroupId = type.optLong("supergroup_id");
            if (supergroupId <= 0) {
                postError("Участники этого сообщества недоступны");
                return;
            }
            request("getSupergroupMembers",
                    object("supergroup_id", supergroupId,
                            "filter", object("@type", "supergroupMembersFilterRecent"),
                            "offset", 0, "limit", 200),
                    response -> publishChatMembers(response.optJSONArray("members"), null));
            return;
        }
        if ("chatTypeBasicGroup".equals(typeName)) {
            long basicGroupId = type.optLong("basic_group_id");
            if (basicGroupId <= 0) {
                postError("Участники этого сообщества недоступны");
                return;
            }
            request("getBasicGroupFullInfo", object("basic_group_id", basicGroupId), response -> {
                publishChatMembers(response.optJSONArray("members"), "basic");
            });
            return;
        }
        postError("В личном чате нет списка участников сообщества");
    }

    public void addChatMembers(long chatId, List<Long> userIds) {
        if (chatId == 0 || userIds == null || userIds.isEmpty()) return;
        JSONArray ids = new JSONArray();
        for (Long id : userIds) ids.put(id);
        request("addChatMembers", object("chat_id", chatId, "user_ids", ids), null);
    }

    public void setChatMemberStatus(long chatId, long userId, String action) {
        if (chatId == 0 || userId <= 0) return;
        JSONObject status;
        if ("administrator".equals(action)) {
            JSONObject rights = object("@type", "chatAdministratorRights",
                    "can_manage_chat", true, "can_change_info", true,
                    "can_post_messages", true, "can_edit_messages", true,
                    "can_delete_messages", true, "can_invite_users", true,
                    "can_restrict_members", true, "can_pin_messages", true,
                    "can_manage_topics", true, "can_promote_members", false,
                    "can_manage_video_chats", true, "can_post_stories", true,
                    "can_edit_stories", true, "can_delete_stories", true);
            status = object("@type", "chatMemberStatusAdministrator",
                    "rights", rights, "custom_title", "");
        } else if ("restricted".equals(action)) {
            JSONObject permissions = object("@type", "chatPermissions",
                    "can_send_basic_messages", false, "can_send_audios", false,
                    "can_send_documents", false, "can_send_photos", false,
                    "can_send_videos", false, "can_send_video_notes", false,
                    "can_send_voice_notes", false, "can_send_polls", false,
                    "can_send_other_messages", false, "can_add_web_page_previews", false,
                    "can_change_info", false, "can_invite_users", false,
                    "can_pin_messages", false, "can_create_topics", false);
            status = object("@type", "chatMemberStatusRestricted",
                    "is_member", true, "restricted_until_date", 0,
                    "permissions", permissions);
        } else if ("left".equals(action)) {
            status = object("@type", "chatMemberStatusLeft");
        } else if ("banned".equals(action)) {
            status = object("@type", "chatMemberStatusBanned", "banned_until_date", 0);
        } else {
            status = object("@type", "chatMemberStatusMember");
        }
        JSONObject memberId = object("@type", "messageSenderUser", "user_id", userId);
        request("setChatMemberStatus", object("chat_id", chatId,
                "member_id", memberId, "status", status), null);
    }

    private void publishChatMembers(JSONArray members, String source) {
        if (members == null) {
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatMembers(Collections.emptyList());
            });
            return;
        }
        List<Long> userIds = new ArrayList<>();
        List<String> statuses = new ArrayList<>();
        for (int i = 0; i < members.length(); i++) {
            JSONObject member = members.optJSONObject(i);
            if (member == null) continue;
            long userId;
            JSONObject memberId = member.optJSONObject("member_id");
            if (memberId != null && "messageSenderUser".equals(memberId.optString("@type"))) {
                userId = memberId.optLong("user_id");
            } else {
                userId = member.optLong("user_id");
            }
            if (userId <= 0) continue;
            userIds.add(userId);
            JSONObject status = member.optJSONObject("status");
            statuses.add(chatMemberStatusLabel(status));
        }
        if (userIds.isEmpty()) {
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatMembers(Collections.emptyList());
            });
            return;
        }
        List<ChatMemberItem> resolved = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remaining = new AtomicInteger(userIds.size());
        for (int i = 0; i < userIds.size(); i++) {
            final int index = i;
            final long userId = userIds.get(i);
            final String status = statuses.get(i);
            request("getUser", object("user_id", userId), user -> {
                String name = "Пользователь";
                String username = "";
                if ("user".equals(user.optString("@type"))) {
                    name = (user.optString("first_name") + " " + user.optString("last_name")).trim();
                    if (name.isEmpty()) name = "Пользователь";
                    username = user.optString("username");
                }
                resolved.add(new ChatMemberItem(userId, name, username, status));
                if (remaining.decrementAndGet() == 0) {
                    main.post(() -> {
                        Listener l = listener;
                        if (l != null) l.onChatMembers(new ArrayList<>(resolved));
                    });
                }
            });
        }
    }

    private static String chatMemberStatusLabel(JSONObject status) {
        if (status == null) return "Участник";
        String type = status.optString("@type");
        if ("chatMemberStatusCreator".equals(type)) return "Владелец";
        if ("chatMemberStatusAdministrator".equals(type)) return "Администратор";
        if ("chatMemberStatusRestricted".equals(type)) return "Ограничен";
        if ("chatMemberStatusBanned".equals(type)) return "Заблокирован";
        if ("chatMemberStatusLeft".equals(type)) return "Покинул";
        return "Участник";
    }

    private void publishInviteLink(String link) {
        if (link == null || link.isEmpty()) return;
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onInviteLink(link);
        });
    }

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

    private static JSONObject buildFormattedText(String source) {
        String input = source == null ? "" : source;
        String[] markers = {"```", "**", "__", "~~", "*", "_", "`"};
        String[] types = {"textEntityTypePreCode", "textEntityTypeBold", "textEntityTypeUnderline",
                "textEntityTypeStrikethrough", "textEntityTypeItalic", "textEntityTypeItalic", "textEntityTypeCode"};
        StringBuilder plain = new StringBuilder(input.length());
        JSONArray entities = new JSONArray();
        List<MarkdownOpening> stack = new ArrayList<>();
        for (int cursor = 0; cursor < input.length();) {
            int markerIndex = -1;
            for (int i = 0; i < markers.length; i++) {
                if (input.startsWith(markers[i], cursor)) {
                    markerIndex = i;
                    break;
                }
            }
            if (markerIndex < 0) {
                plain.append(input.charAt(cursor++));
                continue;
            }
            String marker = markers[markerIndex];
            if (!stack.isEmpty()) {
                MarkdownOpening open = stack.get(stack.size() - 1);
                boolean insideCode = "```".equals(open.marker) || "`".equals(open.marker);
                if (open.marker.equals(marker)) {
                    stack.remove(stack.size() - 1);
                    JSONObject entity = object("@type", "textEntity", "offset", open.offset,
                            "length", plain.length() - open.offset, "type", entityTypeObject(open.type));
                    try { entities.put(entity); } catch (Exception ignored) {}
                    cursor += marker.length();
                    continue;
                }
                if (insideCode) {
                    plain.append(marker);
                    cursor += marker.length();
                    continue;
                }
            }
            if (input.indexOf(marker, cursor + marker.length()) >= 0) {
                stack.add(new MarkdownOpening(marker, types[markerIndex], plain.length()));
                cursor += marker.length();
            } else {
                plain.append(marker);
                cursor += marker.length();
            }
        }

        String text = plain.toString();
        addRegexEntities(text, entities,
                "(https?://[^\\s]+)", "textEntityTypeTextUrl");
        addRegexEntities(text, entities,
                "@[A-Za-z0-9_]{3,}", "textEntityTypeMention");
        addRegexEntities(text, entities,
                "#[A-Za-zА-Яа-я0-9_]+", "textEntityTypeHashtag");
        return object("@type", "formattedText", "text", text, "entities", entities);
    }

    private static final class MarkdownOpening {
        final String marker;
        final String type;
        final int offset;

        MarkdownOpening(String marker, String type, int offset) {
            this.marker = marker;
            this.type = type;
            this.offset = offset;
        }
    }

    private static JSONObject entityTypeObject(String type) {
        if ("textEntityTypeTextUrl".equals(type)) {
            return object("@type", type, "url", "");
        }
        if ("textEntityTypePreCode".equals(type)) {
            return object("@type", type, "language", "");
        }
        return object("@type", type);
    }

    private static void addRegexEntities(String text, JSONArray entities, String regex, String entityType) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        while (matcher.find()) {
            JSONObject type = entityTypeObject(entityType);
            if ("textEntityTypeTextUrl".equals(entityType)) {
                type = object("@type", entityType, "url", matcher.group());
            }
            try {
                entities.put(object("@type", "textEntity", "offset", matcher.start(),
                        "length", matcher.end() - matcher.start(), "type", type));
            } catch (Exception ignored) {}
        }
    }

    public void downloadFile(int fileId) {
        if (fileId <= 0) {
            postError("Для этого сообщения нет доступного файла");
            return;
        }
        pendingFileDownloads.put(fileId, true);
        request("downloadFile", object("file_id", fileId, "priority", 16,
                "offset", 0, "limit", 0, "synchronous", false), response -> {
            if ("file".equals(response.optString("@type"))) {
                reportDownloadedFile(response);
            }
        });
    }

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
        if (type.contains("Audio")) return "Аудио";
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
    private static int mediaFileId(JSONObject content) {
        if (content == null) return 0;
        String type = content.optString("@type");
        JSONObject media = null;
        if (type.contains("Photo")) {
            JSONArray sizes = content.optJSONObject("photo") == null
                    ? null : content.optJSONObject("photo").optJSONArray("sizes");
            if (sizes != null) {
                JSONObject largest = sizes.optJSONObject(sizes.length() - 1);
                media = largest == null ? null : largest.optJSONObject("photo");
            }

        } else if (type.contains("Document") || type.contains("Audio") || type.contains("Voice") || type.contains("Video")) {
            for (String key : new String[]{"document", "audio", "voice_note", "video"}) {
                if (content.optJSONObject(key) != null) {
                    media = content.optJSONObject(key).optJSONObject("file");
                    if (media != null) break;
                }
            }
        } else if (type.contains("Animation")) {
            media = content.optJSONObject("animation") == null
                    ? null : content.optJSONObject("animation").optJSONObject("animation");
        }
        return media == null ? 0 : media.optInt("id");
    }

    private static String reactionSummary(JSONObject message) {
        JSONObject interactions = message.optJSONObject("interaction_info");
        JSONObject reactions = interactions == null ? null : interactions.optJSONObject("reactions");
        JSONArray values = reactions == null ? null : reactions.optJSONArray("reactions");
        if (values == null) return "";
        List<String> summaries = new ArrayList<>();
        for (int i = 0; i < values.length(); i++) {
            JSONObject reaction = values.optJSONObject(i);
            JSONObject type = reaction == null ? null : reaction.optJSONObject("type");
            String emoji = type == null ? "" : type.optString("emoji");
            int count = reaction == null ? 0 : reaction.optInt("total_count");
            if (!emoji.isEmpty() && count > 0) summaries.add(emoji + " " + count);
        }
        return android.text.TextUtils.join("  ", summaries);
    }

    private static String chosenReaction(JSONObject message) {
        JSONObject interactions = message.optJSONObject("interaction_info");
        JSONObject reactions = interactions == null ? null : interactions.optJSONObject("reactions");
        JSONArray values = reactions == null ? null : reactions.optJSONArray("reactions");
        if (values == null) return "";
        for (int i = 0; i < values.length(); i++) {
            JSONObject reaction = values.optJSONObject(i);
            JSONObject type = reaction == null ? null : reaction.optJSONObject("type");
            if (reaction != null && reaction.optBoolean("is_chosen") && type != null) {
                return type.optString("emoji");
            }
        }
        return "";
    }

    private static String mediaFileName(JSONObject content) {
        if (content == null) return "";
        JSONObject document = content.optJSONObject("document");
        if (document != null) return document.optString("file_name");
        JSONObject audio = content.optJSONObject("audio");
        if (audio != null) return audio.optString("title");
        JSONObject video = content.optJSONObject("video");
        if (video != null) return video.optString("file_name");
        return "";
    }
    private static long mediaFileSize(JSONObject content) {
        if (content == null) return 0;
        JSONObject file = null;
        for (String key : new String[]{"document", "audio", "voice_note", "video", "animation"}) {
            JSONObject item = content.optJSONObject(key);
            if (item != null) file = item.optJSONObject("file");
            if (file != null) break;
        }
        if (file == null && content.optJSONObject("photo") != null) {
            JSONArray sizes = content.optJSONObject("photo").optJSONArray("sizes");
            if (sizes != null) for (int i = sizes.length() - 1; i >= 0; i--) {
                JSONObject size = sizes.optJSONObject(i);
                if (size != null) file = size.optJSONObject("photo");
                if (file != null) break;
            }
        }
        return file == null ? 0 : file.optLong("size");
    }
    private static String safeMessage(Throwable t) { return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
}
