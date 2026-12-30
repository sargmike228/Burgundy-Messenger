package com.burgundy.messenger.core;

import com.burgundy.messenger.BurgundyApp;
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

import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.ChatDraft;
import com.burgundy.messenger.model.ChatDraftMapper;
import com.burgundy.messenger.model.ChatFolderItem;
import com.burgundy.messenger.model.ChatMemberItem;
import com.burgundy.messenger.model.BotKeyboard;
import com.burgundy.messenger.model.BotCommandsData;
import com.burgundy.messenger.model.BotCommandsMapper;
import com.burgundy.messenger.model.MessageItem;
import com.burgundy.messenger.model.PollData;
import com.burgundy.messenger.model.MessageContentDescriptor;
import com.burgundy.messenger.model.ServiceMessageDescriptor;
import com.burgundy.messenger.model.MessageCapabilities;
import com.burgundy.messenger.model.MessageReactionMapper;
import com.burgundy.messenger.model.SessionItem;
import com.burgundy.messenger.model.StickerItem;
import com.burgundy.messenger.model.StoryItem;
import com.burgundy.messenger.model.ForumTopicItem;
import com.burgundy.messenger.model.ForumTopicMapper;
import com.burgundy.messenger.model.ForumTopicsCursor;
import com.burgundy.messenger.model.TextEntity;
import com.burgundy.messenger.model.TextEntityMapper;
import com.burgundy.messenger.model.UserItem;
import com.burgundy.messenger.model.CallHistoryItem;
import com.burgundy.messenger.model.MessageSearchResult;
import com.burgundy.messenger.model.PollVoterItem;
import com.burgundy.messenger.model.ProfilePhotoItem;
import com.burgundy.messenger.model.ProfilePhotoMapper;
import com.burgundy.messenger.model.ProfilePhotoPageMerger;
import com.burgundy.messenger.core.tdlib.TdLibRequestManager;
import com.burgundy.messenger.core.tdlib.TdLibErrorMapper;
import com.burgundy.messenger.core.tdlib.TdLibUpdateDispatcher;
import com.burgundy.messenger.core.tdlib.MessageSearchRequestPolicy;
import com.burgundy.messenger.core.tdlib.OutgoingUploadCleanupPolicy;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
        default void onChatFolders(List<ChatFolderItem> folders) {}
        default void onChatFolders(List<ChatFolderItem> folders, int mainChatListPosition,
                                   boolean tagsEnabled) { onChatFolders(folders); }
        void onMessages(long chatId, List<MessageItem> messages);
        void onOlderMessages(long chatId, List<MessageItem> messages);
        void onMessagesDeleted(long chatId, List<Long> messageIds);
        void onProfile(String name, String username);
        void onProfilePhotoUpdated(String path);
        void onChatOpened(ChatItem chat);
        void onFileDownloaded(int fileId, String path);
        default void onFileDownloadProgress(int fileId, long downloadedBytes, long totalBytes,
                                            boolean downloading, boolean completed) {}
        default void onFileDownloadFailed(int fileId) {}
        default void onChatAvatarDownloaded(long chatId, int fileId, String path) {}
        void onChatAction(long chatId, String action);
        default void onChatTopicAction(long chatId, int forumTopicId, String action) {
            onChatAction(chatId, action);
        }
        default void onChatPresence(long chatId, String presence) {}
        void onMessageScheduled(long chatId, String text, long replyToMessageId);
        void onActiveSessions(List<SessionItem> sessions);
        void onInviteLink(String inviteLink);
        void onPublicChatsFound(List<ChatItem> chats);
        void onContactsFound(List<UserItem> users);
        default void onCallHistory(List<CallHistoryItem> calls, boolean missedOnly) {}
        default void onCallHistoryPage(List<CallHistoryItem> calls, boolean missedOnly,
                                       boolean append, boolean hasMore) {
            onCallHistory(calls, missedOnly);
        }
        default void onMessageSearchResults(List<MessageSearchResult> results, String query,
                                            boolean append, boolean hasMore) {}
        default void onMessageSearchError(String query, boolean append, String message) {}
        void onUserBio(long userId, String bio);
        default void onUserProfile(UserItem user) {}
        default void onUserProfilePhotosPage(long userId, int offset,
                                             List<ProfilePhotoItem> photos, int totalCount,
                                             boolean appendedPage, boolean hasMore) {}
        default void onUserProfilePhotosError(long userId, String message,
                                              boolean appendedPage) {}
        void onChatMembers(List<ChatMemberItem> members);
        void onStickers(List<StickerItem> stickers);
        void onStories(long chatId, List<StoryItem> stories);
        void onForumTopics(long chatId, List<ForumTopicItem> topics);
        default void onForumTopicsPage(long chatId, List<ForumTopicItem> topics,
                                       boolean appendedPage, boolean hasMore) {
            onForumTopics(chatId, topics);
        }
        default void onForumTopicsLoadError(long chatId, String message, boolean appendedPage) {}
        default void onForumTopicInfo(long chatId, ForumTopicItem topic) {}
        void onBlockedUsers(List<UserItem> users);
        /** Legacy callback retained for source compatibility; the renderer no longer uses it. */
        default void onBotKeyboard(long chatId, long messageId, List<String> labels,
                                   List<String> payloads, List<String> types) {}
        /** Called when the chat-level Reply Keyboard changes. */
        default void onBotReplyKeyboard(long chatId, BotKeyboard keyboard) {}
        default void onBotCommands(long chatId, long botUserId, BotCommandsData commands) {}
        /** Live message updates are merged by id instead of reloading the whole history. */
        default void onNewMessage(long chatId, MessageItem message) {}
        default void onMessageUpdated(long chatId, MessageItem message) {}
        default void onChatReadOutbox(long chatId, long lastReadOutboxMessageId) {}
        default void onBotCallbackAnswer(String text, boolean showAlert) {}
        default void onBotCallbackFinished(String requestToken) {}
    }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TdLibRequestManager requests;
    private final TdLibUpdateDispatcher updateDispatcher;
    private static final int CHAT_PAGE_SIZE = 100;
    private static final int PROFILE_PHOTO_PAGE_SIZE = 30;
    private final Map<Integer, Boolean> pendingFileDownloads = new ConcurrentHashMap<>();
    private final Set<Integer> activeFileDownloads = ConcurrentHashMap.newKeySet();
    private final Map<String, File> pendingOutgoingUploadFiles = new ConcurrentHashMap<>();
    private final Map<Integer, Long> pendingContactAvatarDownloads = new ConcurrentHashMap<>();
    private final Map<Integer, Set<Long>> pendingChatAvatarDownloads = new ConcurrentHashMap<>();
    private final Set<Integer> activeChatAvatarDownloads = ConcurrentHashMap.newKeySet();
    private final Set<Integer> activeSelfProfilePhotoDownloads = ConcurrentHashMap.newKeySet();
    private final Map<Long, UserItem> contactUserCache = new ConcurrentHashMap<>();
    private final Map<Long, Integer> botInfoVersions = new ConcurrentHashMap<>();
    private final Set<String> botCommandRequestsInProgress = ConcurrentHashMap.newKeySet();
    private final Set<Long> chatBotCommandLoadsInProgress = ConcurrentHashMap.newKeySet();
    private final Map<Long, AtomicLong> groupBotCommandGenerations = new ConcurrentHashMap<>();
    private volatile List<Long> visibleContactOrder = Collections.emptyList();
    private final AtomicLong contactQueryGeneration = new AtomicLong();
    private volatile boolean callHistoryVisible;
    private volatile boolean callHistoryMissedOnly;
    private final Object callHistoryLock = new Object();
    private volatile long callHistoryGeneration;
    private String callHistoryNextOffset = "";
    private boolean callHistoryLoading;
    private boolean callHistoryHasMore;
    private final Object messageSearchLock = new Object();
    private volatile boolean messageSearchVisible;
    private volatile long messageSearchGeneration;
    private volatile String messageSearchQuery = "";
    private String messageSearchNextOffset = "";
    private boolean messageSearchLoading;
    private boolean messageSearchHasMore;
    private final Map<Integer, Long> notificationChatIds = new ConcurrentHashMap<>();
    private final Map<String, Integer> loadedChatListLimits = new ConcurrentHashMap<>();
    private final java.util.Set<Long> chatRefreshesInProgress = ConcurrentHashMap.newKeySet();
    private final java.util.Set<String> messageRefreshesInProgress = ConcurrentHashMap.newKeySet();
    private final java.util.Set<String> forumTopicRefreshesInProgress = ConcurrentHashMap.newKeySet();
    private final Map<Long, ForumTopicPageState> forumTopicPages = new ConcurrentHashMap<>();
    private final Map<Long, ProfilePhotoPageState> profilePhotoPages = new ConcurrentHashMap<>();
    private final java.util.Set<String> initializedChatLists = ConcurrentHashMap.newKeySet();
    private final java.util.Set<String> exhaustedChatLists = ConcurrentHashMap.newKeySet();
    private final java.util.Set<String> chatListLoadsInProgress = ConcurrentHashMap.newKeySet();
    private final Map<Integer, Integer> loadedFolderChatLimits = new ConcurrentHashMap<>();
    private final java.util.Set<Integer> initializedFolderChatLists = ConcurrentHashMap.newKeySet();
    private final java.util.Set<Integer> exhaustedFolderChatLists = ConcurrentHashMap.newKeySet();
    private final java.util.Set<Integer> folderChatLoadsInProgress = ConcurrentHashMap.newKeySet();
    private final LinkedHashMap<Integer, ChatFolderItem> chatFolders = new LinkedHashMap<>();
    private final LinkedHashMap<Long, JSONObject> chatObjects = new LinkedHashMap<>();
    private volatile int mainChatListPosition;
    private volatile boolean chatFolderTagsEnabled;
    private volatile Listener listener;
    private volatile boolean started;
    private volatile AuthStep lastAuthStep = AuthStep.CONNECTING;
    private volatile String lastAuthDetail = "";
    private volatile int clientId = -1;
    private volatile long selectedChatId;
    private volatile int selectedForumTopicId;
    private volatile boolean selectedForumTopicClosed;
    private volatile long observedForumTopicsChatId;
    private volatile long selfUserId;
    private volatile int selfProfilePhotoFileId;
    private Thread receiver;

    private interface RequestCallback { void onResult(JSONObject object); }

    private static final class ForumTopicPageState {
        final ForumTopicsCursor cursor = new ForumTopicsCursor();
        boolean loading;
        final LinkedHashMap<Long, ForumTopicItem> topics = new LinkedHashMap<>();
    }

    private static final class ProfilePhotoPageState {
        long generation;
        int nextOffset;
        int totalCount;
        boolean loading;
        boolean hasMore = true;
        ProfilePhotoItem currentPhoto;
        boolean currentPhotoPrepended;
    }

    public interface FolderMutationCallback { void onComplete(boolean success, String error); }
    public interface MessagePropertiesCallback { void onResult(MessageCapabilities properties); }
    public interface MessageReactionsCallback { void onResult(List<String> emojiReactions); }
    public interface MessageIdCallback { void onResult(long messageId); }
    public interface ActionResultCallback { void onResult(boolean success); }
    public interface PollVotersCallback { void onResult(int totalCount, List<PollVoterItem> voters, String error); }
    public interface ProfilePhotoMutationCallback { void onResult(boolean success, String error); }

    private TdLibManager(Context context) {
        app = context.getApplicationContext();
        requests = new TdLibRequestManager(JsonClient::send, (function, message, cause) -> {
            if (cause != null) Log.w(TAG, "TDLib request failed: " + function, cause);
            String userMessage = "Request timed out".equals(message)
                    ? "Запрос к Telegram выполняется слишком долго. Проверьте соединение и повторите действие."
                    : "Не удалось выполнить запрос к Telegram (" + function + ")";
            postError(userMessage);
        });
        updateDispatcher = new TdLibUpdateDispatcher();
        registerUpdateHandlers();
    }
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
                    publishChatFolders();
                }
            });
        }
    }

    /** Detaches an Activity only if it is still the active listener after a configuration change. */
    public void clearListener(Listener expected) {
        if (listener == expected) listener = null;
    }

    /** Tracks an app-cache upload source; it is deleted only after TDLib confirms the remote copy. */
    public void trackOutgoingUploadFile(String path) {
        if (path == null || path.trim().isEmpty()) return;
        try {
            File cache = app.getCacheDir().getCanonicalFile();
            File upload = new File(path).getCanonicalFile();
            String cachePrefix = cache.getPath() + File.separator;
            if (!upload.isFile() || !upload.getPath().startsWith(cachePrefix)) return;
            pendingOutgoingUploadFiles.put(upload.getPath(), upload);
        } catch (IOException error) {
            Log.w(TAG, "Could not track outgoing upload source", error);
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
                    requests.onResponse(data);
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

    private void registerUpdateHandlers() {
        updateDispatcher.register(update -> handleAuthState(update.optJSONObject("authorization_state")),
                "updateAuthorizationState");
        updateDispatcher.register(update -> upsertChat(update.optJSONObject("chat")),
                "updateNewChat");
        updateDispatcher.register(this::handleChatLastMessageUpdate, "updateChatLastMessage");
        updateDispatcher.register(this::handleChatTitleUpdate, "updateChatTitle");
        updateDispatcher.register(update -> refreshChat(update.optLong("chat_id")),
                "updateChatPosition", "updateChatAddedToList", "updateChatRemovedFromList");
        updateDispatcher.register(this::handleChatReadInboxUpdate, "updateChatReadInbox");
        updateDispatcher.register(this::handleChatReadOutboxUpdate, "updateChatReadOutbox");
        updateDispatcher.register(this::handleUnreadCounterUpdate,
                "updateChatUnreadMentionCount", "updateChatUnreadReactionCount");
        updateDispatcher.register(this::handleNewMessageUpdate, "updateNewMessage");
        updateDispatcher.register(this::handleUserChatActionUpdate,
                "updateChatAction", "updateUserChatAction");
        updateDispatcher.register(this::handleForumTopicUpdate, "updateForumTopic");
        updateDispatcher.register(this::handleNotificationGroupUpdate, "updateNotificationGroup");
        updateDispatcher.register(this::handleNotificationUpdate, "updateNotification");
        updateDispatcher.register(this::handleFileUpdate, "updateFile");
        updateDispatcher.register(this::handleDeleteMessagesUpdate, "updateDeleteMessages");
        updateDispatcher.register(this::handleMessageSendStateUpdate,
                "updateMessageSendSucceeded", "updateMessageSendFailed");
        updateDispatcher.register(this::handleMessageRefreshUpdate,
                "updateMessageContent", "updateMessageEdited", "updateMessageInteractionInfo",
                "updateMessageReactions", "updateMessageReaction", "updateMessageSendAcknowledged",
                "updateMessageIsPinned");
        updateDispatcher.register(this::handleMessageMentionReadUpdate, "updateMessageMentionRead");
        updateDispatcher.register(this::handleChatReplyMarkupUpdate, "updateChatReplyMarkup");
        updateDispatcher.register(this::handleChatRefreshUpdate,
                "updateChatIsMarkedAsUnread", "updateChatDraftMessage",
                "updateChatNotificationSettings", "updateChatPhoto", "updateChatDescription",
                "updateChatPermissions", "updateChatMember", "updateChatHasProtectedContent",
                "updateChatIsTranslatable", "updateChatAvailableReactions", "updateChatActionBar",
                "updateChatActiveStories", "updateChatVideoChat", "updateChatViewAsTopics");
        updateDispatcher.register(this::handleChatScheduledMessagesUpdate,
                "updateChatHasScheduledMessages");
        updateDispatcher.register(this::handleChatOnlineMemberCountUpdate,
                "updateChatOnlineMemberCount");
        updateDispatcher.register(this::handleUserUpdate, "updateUser");
        updateDispatcher.register(this::handleUserStatusUpdate, "updateUserStatus");
        updateDispatcher.register(this::handleUserFullInfoUpdate, "updateUserFullInfo");
        updateDispatcher.register(this::handleGroupFullInfoUpdate,
                "updateBasicGroupFullInfo", "updateSupergroupFullInfo");
        updateDispatcher.register(this::handleChatFoldersUpdateAndPublish, "updateChatFolders");
        updateDispatcher.freeze();
    }

    private void handleUpdate(JSONObject update) throws Exception {
        if (!updateDispatcher.dispatch(update)) {
            String type = update == null ? "<null>" : update.optString("@type", "<unknown>");
            Log.d(TAG, "Ignoring unsupported TDLib update: " + type);
        }
    }

    private void handleChatLastMessageUpdate(JSONObject update) throws Exception {
        long id = update.optLong("chat_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(id);
            if (chat != null) {
                if (update.has("last_message")) {
                    JSONObject lastMessage = update.optJSONObject("last_message");
                    chat.put("last_message", lastMessage == null ? JSONObject.NULL : lastMessage);
                }
                JSONArray positions = update.optJSONArray("positions");
                if (positions != null) chat.put("positions", positions);
            }
        }
        if (chat != null) upsertChat(chat);
        else refreshChat(id);
    }

    private void handleChatTitleUpdate(JSONObject update) throws Exception {
        long id = update.optLong("chat_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(id);
            if (chat != null) chat.put("title", update.optString("title"));
        }
        if (chat != null) publishChats();
        else refreshChat(id);
    }

    private void handleChatReadInboxUpdate(JSONObject update) throws Exception {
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
    }

    private void handleChatReadOutboxUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        long lastRead = update.optLong("last_read_outbox_message_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(chatId);
            if (chat != null) chat.put("last_read_outbox_message_id", lastRead);
        }
        if (chat != null) publishChats();
        else refreshChat(chatId);
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onChatReadOutbox(chatId, lastRead);
        });
    }

    private void handleUnreadCounterUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(chatId);
            if (chat != null) {
                if ("updateChatUnreadMentionCount".equals(update.optString("@type"))) {
                    chat.put("unread_mention_count", update.optInt("unread_mention_count"));
                } else {
                    chat.put("unread_reaction_count", update.optInt("unread_reaction_count"));
                }
            }
        }
        if (chat != null) publishChats();
        else refreshChat(chatId);
    }

    private void handleNewMessageUpdate(JSONObject update) throws Exception {
        JSONObject message = update.optJSONObject("message");
        if (message == null) return;
        long chatId = message.optLong("chat_id");
        MessageItem item = parseMessage(message);
        if (chatId == selectedChatId
                && (selectedForumTopicId == 0 || item.forumTopicId == selectedForumTopicId)) {
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onNewMessage(chatId, item);
            });
        }
        JSONObject content = message.optJSONObject("content");
        if (callHistoryVisible && content != null && "messageCall".equals(content.optString("@type"))) {
            loadCallHistory(callHistoryMissedOnly);
        }
        refreshChat(chatId);
    }

    private void handleUserChatActionUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONObject sender = update.optJSONObject("sender_id");
        if (sender != null && "messageSenderUser".equals(sender.optString("@type"))
                && sender.optLong("user_id") == selfUserId) return;
        JSONObject action = update.optJSONObject("action");
        String actionType = action == null ? "" : action.optString("@type");
        String label = chatActionLabel(actionType);
        JSONObject topic = update.optJSONObject("topic_id");
        int topicId = topic == null || !"messageTopicForum".equals(topic.optString("@type"))
                ? 0 : Math.max(0, topic.optInt("forum_topic_id"));
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onChatTopicAction(chatId, topicId, label);
        });
    }

    private void handleForumTopicUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        int topicId = Math.max(0, update.optInt("forum_topic_id"));
        if (chatId <= 0 || topicId <= 0) return;
        if (chatId == observedForumTopicsChatId) getForumTopics(chatId);
        if (chatId == selectedChatId && topicId == selectedForumTopicId) {
            getForumTopic(chatId, topicId);
        }
    }

    private void handleNotificationGroupUpdate(JSONObject update) throws Exception {
        int groupId = update.optInt("notification_group_id");
        long chatId = update.optLong("chat_id");
        if (chatId != 0) notificationChatIds.put(groupId, chatId);
    }

    private void handleNotificationUpdate(JSONObject update) throws Exception {
        JSONObject notification = update.optJSONObject("notification");
        JSONObject notificationType = notification == null ? null : notification.optJSONObject("type");
        if (notificationType == null
                || !"notificationTypeNewMessage".equals(notificationType.optString("@type"))) return;
        JSONObject message = notificationType.optJSONObject("message");
        if (message == null) return;
        long chatId = message.optLong("chat_id",
                notificationChatIds.getOrDefault(update.optInt("notification_group_id"), 0L));
        JSONObject content = message.optJSONObject("content");
        String body = messageText(content);
        JSONObject chat = getChatSnapshot(chatId);
        String title = chat == null ? "Новое сообщение" : chat.optString("title", "Новое сообщение");
        if (chatId != selectedChatId) {
            BurgundyApp.showMessageNotification(app, chatId, title,
                    body.isEmpty() ? "Вложение" : body, notification.optBoolean("is_silent"));
        }
    }

    private void handleFileUpdate(JSONObject update) throws Exception {
        JSONObject file = update.optJSONObject("file");
        if (file != null) {
            reportFileProgress(file);
            reportOutgoingUploadCompleted(file);
            reportDownloadedFile(file);
            reportContactAvatarDownloaded(file);
            reportChatAvatarDownloaded(file);
            reportSelfProfilePhotoDownloaded(file);
        }
    }

    private void reportOutgoingUploadCompleted(JSONObject file) {
        JSONObject remote = file.optJSONObject("remote");
        JSONObject local = file.optJSONObject("local");
        if (remote == null || local == null || !remote.optBoolean("is_uploading_completed")) return;
        String localPath = local.optString("path", "");
        if (localPath.isEmpty()) return;
        try {
            String updatePath = new File(localPath).getCanonicalPath();
            File tracked = pendingOutgoingUploadFiles.get(updatePath);
            if (tracked == null || !OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                    tracked.getPath(), updatePath, remote.optBoolean("is_uploading_completed"))) return;
            if (!tracked.exists() || tracked.delete()) {
                pendingOutgoingUploadFiles.remove(updatePath, tracked);
            } else {
                Log.w(TAG, "Could not delete completed outgoing upload source: " + updatePath);
            }
        } catch (IOException error) {
            Log.w(TAG, "Could not resolve completed outgoing upload path", error);
        }
    }

    private void reportFileProgress(JSONObject file) {
        int fileId = file.optInt("id");
        if (!pendingFileDownloads.containsKey(fileId)) return;
        JSONObject local = file.optJSONObject("local");
        if (local == null) return;
        long downloaded = local.optLong("downloaded_prefix_size");
        long total = file.optLong("size");
        boolean active = local.optBoolean("is_downloading_active");
        boolean completed = local.optBoolean("is_downloading_completed");
        boolean failed = false;
        if (completed) {
            activeFileDownloads.remove(fileId);
        } else if (active) {
            activeFileDownloads.add(fileId);
        } else if (activeFileDownloads.remove(fileId)) {
            failed = pendingFileDownloads.remove(fileId) != null;
        }
        boolean notifyFailure = failed;
        main.post(() -> {
            Listener l = listener;
            if (l != null) {
                l.onFileDownloadProgress(fileId, downloaded, total, active, completed);
                if (notifyFailure) l.onFileDownloadFailed(fileId);
            }
        });
    }

    private void handleDeleteMessagesUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONArray deletedIds = update.optJSONArray("message_ids");
        List<Long> ids = new ArrayList<>();
        if (deletedIds != null) {
            for (int i = 0; i < deletedIds.length(); i++) ids.add(deletedIds.optLong(i));
        }
        main.post(() -> { Listener l = listener; if (l != null) l.onMessagesDeleted(chatId, ids); });
        if (chatId == selectedChatId && chatId != 0) {
            loadHistory(chatId, selectedForumTopicId, 0);
        }
    }

    private void handleMessageSendStateUpdate(JSONObject update) throws Exception {
        JSONObject message = update.optJSONObject("message");
        if (message != null) publishMessageUpdated(message);
        long chatId = message == null ? update.optLong("chat_id", selectedChatId)
                : message.optLong("chat_id", selectedChatId);
        if (chatId != 0) refreshChat(chatId);
    }

    private void handleMessageRefreshUpdate(JSONObject update) throws Exception {
        refreshMessage(update.optLong("chat_id"), update.optLong("message_id"));
    }

    private void handleMessageMentionReadUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        long messageId = update.optLong("message_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(chatId);
            if (chat != null) chat.put("unread_mention_count", update.optInt("unread_mention_count"));
        }
        if (chat != null) publishChats();
        else refreshChat(chatId);
        if (chatId != 0 && messageId != 0) refreshMessage(chatId, messageId);
    }

    private void handleChatReplyMarkupUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONObject markupMessage = update.optJSONObject("reply_markup_message");
        BotKeyboard keyboard = BotKeyboard.fromMessage(markupMessage);
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onBotReplyKeyboard(chatId, keyboard);
        });
    }

    private void handleChatRefreshUpdate(JSONObject update) throws Exception {
        refreshChat(update.optLong("chat_id"));
    }

    private void handleChatScheduledMessagesUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(chatId);
            if (chat != null) chat.put("has_scheduled_messages", update.optBoolean("has_scheduled_messages"));
        }
        if (chat != null) publishChats();
        else refreshChat(chatId);
    }

    private void handleChatOnlineMemberCountUpdate(JSONObject update) throws Exception {
        long chatId = update.optLong("chat_id");
        JSONObject chat;
        synchronized (this) {
            chat = chatObjects.get(chatId);
            if (chat != null) chat.put("online_member_count", Math.max(0, update.optInt("online_member_count")));
        }
        if (chat != null) publishChats();
        else refreshChat(chatId);
    }

    private void handleUserFullInfoUpdate(JSONObject update) throws Exception {
        long userId = update.optLong("user_id");
        JSONObject fullInfo = update.optJSONObject("user_full_info");
        if (userId <= 0 || fullInfo == null) return;
        JSONObject bio = fullInfo.optJSONObject("bio");
        String text = bio == null ? "" : bio.optString("text", "");
        JSONObject botInfo = fullInfo.optJSONObject("bot_info");
        BotCommandsData botCommands = botInfo == null ? null
                : BotCommandsMapper.fromUserFullInfo(userId, fullInfo);
        List<Long> privateChatIds = botCommands == null
                ? Collections.emptyList() : findPrivateChatIdsForUser(userId);
        main.post(() -> {
            Listener l = listener;
            if (l == null) return;
            l.onUserBio(userId, text);
            if (botCommands != null) {
                for (Long chatId : privateChatIds) l.onBotCommands(chatId, userId, botCommands);
            }
        });
    }

    private void handleUserUpdate(JSONObject update) throws Exception {
        JSONObject user = update.optJSONObject("user");
        if (user == null) return;
        long userId = user.optLong("id");
        if (userId == selfUserId) loadProfile();
        UserItem cached = contactUserCache.get(userId);
        if (cached != null) {
            UserItem updated = userItemFromTdlib(user);
            contactUserCache.put(userId, updated);
            requestContactAvatarIfNeeded(updated);
            publishVisibleContactSnapshot();
        }
        if (user.optBoolean("is_bot")) {
            int version = user.optInt("bot_info_version", 0);
            Integer previous = botInfoVersions.put(userId, version);
            if (previous != null && previous != version) {
                for (Long chatId : findPrivateChatIdsForUser(userId)) {
                    getBotCommands(chatId, userId);
                }
            }
        } else {
            Integer previousBotVersion = botInfoVersions.remove(userId);
            if (previousBotVersion != null) {
                BotCommandsData cleared = new BotCommandsData(userId,
                        Collections.emptyList(), "", "", "");
                for (Long chatId : findPrivateChatIdsForUser(userId)) {
                    main.post(() -> {
                        Listener l = listener;
                        if (l != null) l.onBotCommands(chatId, userId, cleared);
                    });
                }
            }
        }
    }

    private List<Long> findPrivateChatIdsForUser(long userId) {
        List<Long> result = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) {
                JSONObject type = chat.optJSONObject("type");
                if (type != null && "chatTypePrivate".equals(type.optString("@type"))
                        && type.optLong("user_id") == userId) result.add(chat.optLong("id"));
            }
        }
        return result;
    }

    private void handleGroupFullInfoUpdate(JSONObject update) throws Exception {
        String updateType = update.optString("@type");
        boolean basicGroup = "updateBasicGroupFullInfo".equals(updateType);
        long groupId = basicGroup ? update.optLong("basic_group_id") : update.optLong("supergroup_id");
        JSONObject fullInfo = update.optJSONObject(basicGroup
                ? "basic_group_full_info" : "supergroup_full_info");
        if (groupId <= 0) return;
        List<Long> affectedChats = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) {
                JSONObject type = chat.optJSONObject("type");
                if (type == null) continue;
                boolean matches = basicGroup
                        ? "chatTypeBasicGroup".equals(type.optString("@type"))
                            && type.optLong("basic_group_id") == groupId
                        : "chatTypeSupergroup".equals(type.optString("@type"))
                            && type.optLong("supergroup_id") == groupId;
                if (matches) affectedChats.add(chat.optLong("id"));
            }
        }
        for (Long chatId : affectedChats) {
            // Updates already contain the new full-info snapshot. Consume it
            // directly instead of requesting the entire object again.
            if (fullInfo != null) publishGroupBotCommands(chatId, fullInfo);
            else getChatBotCommands(chatId);
        }
    }

    private void handleUserStatusUpdate(JSONObject update) throws Exception {
        long userId = update.optLong("user_id");
        if (userId <= 0) return;
        JSONObject status = update.optJSONObject("status");
        String statusText = userStatusText(status);
        String type = status == null ? "" : status.optString("@type");
        UserItem cached = contactUserCache.get(userId);
        if (cached != null) {
            UserItem updated = cached.withStatus(statusText, "userStatusOnline".equals(type));
            contactUserCache.put(userId, updated);
            publishVisibleContactSnapshot();
        }
        List<Long> matchingChatIds = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) {
                JSONObject chatType = chat.optJSONObject("type");
                if (chatType != null && "chatTypePrivate".equals(chatType.optString("@type"))
                        && chatType.optLong("user_id") == userId) {
                    matchingChatIds.add(chat.optLong("id"));
                }
            }
        }
        for (Long chatId : matchingChatIds) {
            final long targetChatId = chatId;
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatPresence(targetChatId, statusText);
            });
        }
    }

    /** Requests the current server-visible presence for a private-chat header. */
    public void getPrivateChatStatus(long chatId, long userId) {
        if (chatId == 0 || userId <= 0) return;
        request("getUser", object("user_id", userId), user -> {
            if (!"user".equals(user.optString("@type"))) return;
            JSONObject status = user.optJSONObject("status");
            String statusText = userStatusText(status);
            if (user.optBoolean("is_bot")) {
                botInfoVersions.put(userId, user.optInt("bot_info_version", 0));
                getBotCommands(chatId, userId);
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatPresence(chatId, statusText);
            });
        });
    }

    private void handleChatFoldersUpdateAndPublish(JSONObject update) throws Exception {
        handleChatFoldersUpdate(update);
        publishChats();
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
                        "use_secret_chats", true,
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
        if (initializedChatLists.contains(listType)) {
            fetchLoadedChats(listType, loadedChatListLimits.getOrDefault(listType, CHAT_PAGE_SIZE));
            return;
        }
        loadChatsPage(listType, false);
    }

    /** Requests the next TDLib page for the selected official chat list. */
    public void loadMoreChats(boolean archive) {
        String listType = archive ? "chatListArchive" : "chatListMain";
        if (!initializedChatLists.contains(listType)) {
            loadChatsPage(listType, false);
            return;
        }
        loadChatsPage(listType, true);
    }

    private void loadChatsPage(String listType, boolean loadMore) {
        if (exhaustedChatLists.contains(listType) || !chatListLoadsInProgress.add(listType)) return;
        int currentLimit = loadedChatListLimits.getOrDefault(listType, CHAT_PAGE_SIZE);
        int requestedLimit = loadMore ? currentLimit + CHAT_PAGE_SIZE : Math.max(currentLimit, CHAT_PAGE_SIZE);
        JSONObject chatList = object("@type", listType);

        Runnable fetch = () -> {
            int limit = loadedChatListLimits.getOrDefault(listType, CHAT_PAGE_SIZE);
            fetchLoadedChats(listType, limit, () -> chatListLoadsInProgress.remove(listType));
        };

        if (!initializedChatLists.contains(listType) || loadMore) {
            request("loadChats", object("chat_list", chatList, "limit", CHAT_PAGE_SIZE), result -> {
                boolean noMore = "error".equals(result.optString("@type")) && result.optInt("code") == 404;
                if (noMore) {
                    exhaustedChatLists.add(listType);
                } else if ("error".equals(result.optString("@type"))) {
                    chatListLoadsInProgress.remove(listType);
                    return;
                } else {
                    loadedChatListLimits.put(listType, requestedLimit);
                }
                initializedChatLists.add(listType);
                fetch.run();
            });
        } else {
            fetch.run();
        }
    }

    private void fetchLoadedChats(String listType, int limit) {
        fetchLoadedChats(listType, limit, null);
    }

    private void fetchLoadedChats(String listType, int limit, Runnable completion) {
        JSONObject chatList = object("@type", listType);
        request("getChats", object("chat_list", chatList, "limit", Math.max(CHAT_PAGE_SIZE, limit)), response -> {
            if ("chats".equals(response.optString("@type"))) {
                JSONArray chatIds = response.optJSONArray("chat_ids");
                if (chatIds == null) chatIds = response.optJSONArray("chats");
                if (chatIds != null) {
                    for (int i = 0; i < chatIds.length(); i++) {
                        Object value = chatIds.opt(i);
                        if (value instanceof JSONObject) upsertChat((JSONObject) value);
                        else if (value instanceof Number) {
                            long chatId = ((Number) value).longValue();
                            if (getChatSnapshot(chatId) == null) refreshChat(chatId);
                        }
                    }
                }
                publishChats();
            }
            if (completion != null) completion.run();
        });
    }

    private synchronized void upsertChat(JSONObject chat) {
        if (chat == null) return;
        long chatId = chat.optLong("id");
        chatRefreshesInProgress.remove(chatId);
        chatObjects.put(chatId, chat);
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
        activeFileDownloads.remove(fileId);
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onFileDownloaded(fileId, path);
        });
    }

    private void refreshChat(long chatId) {
        if (chatId == 0 || !chatRefreshesInProgress.add(chatId)) return;
        request("getChat", object("chat_id", chatId), response -> {
            chatRefreshesInProgress.remove(chatId);
            if ("chat".equals(response.optString("@type"))) upsertChat(response);
        });
    }

    private void publishChats() {
        List<ChatItem> items = new ArrayList<>();
        synchronized (this) {
            for (JSONObject chat : chatObjects.values()) items.add(toChatItem(chat));
        }
        // TDLib orders chat positions by (position.order, chat.id), descending.
        // Keep archive as a separate list, then preserve the server's ordering within each list.
        Collections.sort(items, Comparator.comparing((ChatItem item) -> item.archived)
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.positionOrder).reversed())
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.id).reversed()));
        main.post(() -> { Listener l = listener; if (l != null) l.onChats(items); });
    }

    private void handleChatFoldersUpdate(JSONObject update) {
        JSONArray infos = update.optJSONArray("chat_folders");
        if (infos == null) return;
        List<Integer> ids = new ArrayList<>();
        synchronized (this) {
            mainChatListPosition = Math.max(0, update.optInt("main_chat_list_position"));
            chatFolderTagsEnabled = update.optBoolean("are_tags_enabled");
            chatFolders.clear();
            for (int i = 0; i < infos.length(); i++) {
                JSONObject info = infos.optJSONObject(i);
                ChatFolderItem item = ChatFolderItem.fromTdlib(info, false);
                if (item == null || item.id <= 0) continue;
                chatFolders.put(item.id, item);
                ids.add(item.id);
            }
        }
        publishChatFolders();
        for (Integer id : ids) loadChatFolder(id);
    }

    public void loadChatFolderChats(int folderId) {
        if (folderId <= 0) return;
        if (initializedFolderChatLists.contains(folderId)) {
            fetchFolderChats(folderId, loadedFolderChatLimits.getOrDefault(folderId, CHAT_PAGE_SIZE), null);
        } else {
            loadFolderChatPage(folderId, false);
        }
    }

    public void loadMoreChatsInFolder(int folderId) {
        if (folderId <= 0 || !initializedFolderChatLists.contains(folderId)) return;
        loadFolderChatPage(folderId, true);
    }

    private void loadFolderChatPage(int folderId, boolean loadMore) {
        if (exhaustedFolderChatLists.contains(folderId) || !folderChatLoadsInProgress.add(folderId)) return;
        int currentLimit = loadedFolderChatLimits.getOrDefault(folderId, CHAT_PAGE_SIZE);
        int targetLimit = loadMore ? currentLimit + CHAT_PAGE_SIZE : Math.max(currentLimit, CHAT_PAGE_SIZE);
        JSONObject chatList = object("@type", "chatListFolder", "chat_folder_id", folderId);
        request("loadChats", object("chat_list", chatList, "limit", CHAT_PAGE_SIZE), result -> {
            boolean noMore = "error".equals(result.optString("@type")) && result.optInt("code") == 404;
            if (noMore) exhaustedFolderChatLists.add(folderId);
            else if ("error".equals(result.optString("@type"))) {
                folderChatLoadsInProgress.remove(folderId);
                return;
            } else loadedFolderChatLimits.put(folderId, targetLimit);
            initializedFolderChatLists.add(folderId);
            fetchFolderChats(folderId, loadedFolderChatLimits.getOrDefault(folderId, CHAT_PAGE_SIZE),
                    () -> folderChatLoadsInProgress.remove(folderId));
        });
    }

    private void fetchFolderChats(int folderId, int limit, Runnable completion) {
        JSONObject chatList = object("@type", "chatListFolder", "chat_folder_id", folderId);
        request("getChats", object("chat_list", chatList, "limit", Math.max(CHAT_PAGE_SIZE, limit)), response -> {
            if ("chats".equals(response.optString("@type"))) {
                JSONArray chatIds = response.optJSONArray("chat_ids");
                if (chatIds == null) chatIds = response.optJSONArray("chats");
                if (chatIds != null) for (int i = 0; i < chatIds.length(); i++) {
                    Object value = chatIds.opt(i);
                    if (value instanceof JSONObject) upsertChat((JSONObject) value);
                    else if (value instanceof Number) {
                        long chatId = ((Number) value).longValue();
                        if (getChatSnapshot(chatId) == null) refreshChat(chatId);
                    }
                }
                publishChats();
            }
            if (completion != null) completion.run();
        });
    }

    private void loadChatFolder(int folderId) {
        if (folderId <= 0) return;
        request("getChatFolder", object("chat_folder_id", folderId), response -> {
            if (!"chatFolder".equals(response.optString("@type"))) return;
            ChatFolderItem item = ChatFolderItem.fromTdlib(response, true, folderId);
            if (item == null) return;
            synchronized (this) { chatFolders.put(folderId, item); }
            publishChatFolders();
        });
    }

    private void publishChatFolders() {
        List<ChatFolderItem> snapshot;
        int mainPosition;
        boolean tagsEnabled;
        synchronized (this) {
            snapshot = new ArrayList<>(chatFolders.values());
            mainPosition = mainChatListPosition;
            tagsEnabled = chatFolderTagsEnabled;
        }
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onChatFolders(snapshot, mainPosition, tagsEnabled);
        });
    }

    public void createChatFolder(String name, List<Long> includedChatIds) {
        createChatFolder(name, includedChatIds, null);
    }

    public void createChatFolder(String name, List<Long> includedChatIds,
                                 FolderMutationCallback callback) {
        try {
            JSONObject folder = ChatFolderItem.toTdlibFolder(name, includedChatIds,
                    Collections.emptyList());
            request("createChatFolder", object("folder", folder), response -> {
                boolean success = "chatFolderInfo".equals(response.optString("@type"));
                if (success) loadChatFolder(response.optInt("id"));
                String error = success ? "" : response.optString("message", "Telegram не создал папку");
                notifyFolderMutation(callback, success, error);
            });
        } catch (Exception error) {
            String message = error.getMessage() == null ? "Не удалось подготовить папку" : error.getMessage();
            postError(message);
            notifyFolderMutation(callback, false, message);
        }
    }

    private void notifyFolderMutation(FolderMutationCallback callback, boolean success, String error) {
        if (callback == null) return;
        main.post(() -> callback.onComplete(success, error == null ? "" : error));
    }

    public void editChatFolder(int folderId, String name, List<Long> includedChatIds) {
        editChatFolder(folderId, name, includedChatIds, null);
    }

    public void editChatFolder(int folderId, String name, List<Long> includedChatIds,
                               FolderMutationCallback callback) {
        if (folderId <= 0) {
            notifyFolderMutation(callback, false, "Неверный идентификатор папки");
            return;
        }
        try {
            ChatFolderItem previous;
            synchronized (this) { previous = chatFolders.get(folderId); }
            JSONObject folder = ChatFolderItem.toTdlibFolder(name, includedChatIds, previous);
            request("editChatFolder", object("chat_folder_id", folderId, "folder", folder), response -> {
                boolean success = "chatFolderInfo".equals(response.optString("@type"));
                if (success) loadChatFolder(folderId);
                notifyFolderMutation(callback, success,
                        success ? "" : response.optString("message", "Telegram не обновил папку"));
            });
        } catch (Exception error) {
            String message = error.getMessage() == null ? "Не удалось подготовить папку" : error.getMessage();
            postError(message);
            notifyFolderMutation(callback, false, message);
        }
    }

    public void deleteChatFolder(int folderId) {
        if (folderId <= 0) return;
        request("deleteChatFolder", object("chat_folder_id", folderId,
                "leave_chat_ids", new JSONArray()), response -> {
            if ("ok".equals(response.optString("@type"))) {
                synchronized (this) { chatFolders.remove(folderId); }
                publishChatFolders();
            }
        });
    }

    public void reorderChatFolders(List<Integer> folderIds, int mainChatListPosition) {
        JSONArray ids = new JSONArray();
        if (folderIds != null) for (Integer id : folderIds) if (id != null && id > 0) ids.put(id);
        request("reorderChatFolders", object("chat_folder_ids", ids,
                "main_chat_list_position", Math.max(0, mainChatListPosition)), null);
    }

    public void openChat(long chatId) {
        openChat(chatId, 0, 0);
    }

    public void openChat(long chatId, long fromMessageId) {
        openChat(chatId, 0, fromMessageId);
    }

    public void openChat(long chatId, int forumTopicId, long fromMessageId) {
        if (chatId == 0) return;
        selectedChatId = chatId;
        selectedForumTopicId = Math.max(0, forumTopicId);
        selectedForumTopicClosed = false;
        request("openChat", object("chat_id", chatId), null);
        loadHistory(chatId, selectedForumTopicId, Math.max(0, fromMessageId));
        if (selectedForumTopicId > 0) getForumTopic(chatId, selectedForumTopicId);
    }

    public void closeChat(long chatId) {
        closeChat(chatId, selectedForumTopicId);
    }

    public void closeChat(long chatId, int forumTopicId) {
        if (selectedChatId == chatId && selectedForumTopicId == Math.max(0, forumTopicId)) {
            selectedChatId = 0;
            selectedForumTopicId = 0;
            selectedForumTopicClosed = false;
        }
        cancelChatTyping(chatId, forumTopicId);
        request("closeChat", object("chat_id", chatId), null);
    }

    private int selectedTopicForChat(long chatId) {
        return selectedChatId == chatId ? selectedForumTopicId : 0;
    }

    public void sendChatTyping(long chatId) {
        sendChatTyping(chatId, selectedTopicForChat(chatId));
    }

    public void sendChatTyping(long chatId, int forumTopicId) {
        if (chatId == 0) return;
        request("sendChatAction", object("chat_id", chatId,
                "topic_id", forumTopicId > 0
                        ? object("@type", "messageTopicForum", "forum_topic_id", forumTopicId)
                        : JSONObject.NULL,
                "business_connection_id", "",
                "action", object("@type", "chatActionTyping")), null);
    }

    public void cancelChatTyping(long chatId) {
        cancelChatTyping(chatId, selectedTopicForChat(chatId));
    }

    public void cancelChatTyping(long chatId, int forumTopicId) {
        if (chatId == 0) return;
        request("sendChatAction", object("chat_id", chatId,
                "topic_id", forumTopicId > 0
                        ? object("@type", "messageTopicForum", "forum_topic_id", forumTopicId)
                        : JSONObject.NULL,
                "business_connection_id", "", "action", JSONObject.NULL), null);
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

    private void loadHistory(long chatId) { loadHistory(chatId, 0, 0); }

    private void loadHistory(long chatId, long fromMessageId) {
        loadHistory(chatId, 0, fromMessageId);
    }

    private void loadHistory(long chatId, int forumTopicId, long fromMessageId) {
        String function = forumTopicId > 0 ? "getForumTopicHistory" : "getChatHistory";
        JSONObject parameters = forumTopicId > 0
                ? object("chat_id", chatId, "forum_topic_id", forumTopicId,
                        "from_message_id", fromMessageId, "offset", 0, "limit", 60)
                : object("chat_id", chatId, "from_message_id", fromMessageId,
                        "offset", 0, "limit", 60, "only_local", false);
        request(function, parameters, response -> {
            if (!"messages".equals(response.optString("@type"))) return;
            // A response for a previously selected topic must never replace the current topic window.
            if (selectedChatId != chatId || selectedForumTopicId != forumTopicId) return;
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
            main.post(() -> {
                if (selectedChatId != chatId || selectedForumTopicId != forumTopicId) return;
                Listener l = listener;
                if (l != null) l.onMessages(chatId, items);
            });
        });
    }

    public void loadOlderMessages(long chatId, long fromMessageId) {
        loadOlderMessages(chatId, selectedTopicForChat(chatId), fromMessageId);
    }

    public void loadOlderMessages(long chatId, int forumTopicId, long fromMessageId) {
        if (chatId == 0 || fromMessageId == 0) return;
        String function = forumTopicId > 0 ? "getForumTopicHistory" : "getChatHistory";
        JSONObject parameters = forumTopicId > 0
                ? object("chat_id", chatId, "forum_topic_id", forumTopicId,
                        "from_message_id", fromMessageId, "offset", 0, "limit", 60)
                : object("chat_id", chatId, "from_message_id", fromMessageId,
                        "offset", 0, "limit", 60, "only_local", false);
        request(function, parameters, response -> {
            List<MessageItem> items = "messages".equals(response.optString("@type"))
                    ? parseMessages(response) : new ArrayList<>();
            main.post(() -> {
                if (selectedChatId != chatId || selectedForumTopicId != forumTopicId) return;
                Listener l = listener;
                if (l != null) l.onOlderMessages(chatId, items);
            });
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

    /**
     * Stores a server-synchronized text draft through TDLib. A null draft removes it.
     * The caller should debounce edits; this method deliberately sends one request per call.
     */
    public void setChatDraftMessage(long chatId, String text, long replyToMessageId) {
        setChatDraftMessage(chatId, selectedTopicForChat(chatId), text, replyToMessageId);
    }

    public void setChatDraftMessage(long chatId, int forumTopicId, String text, long replyToMessageId) {
        if (chatId == 0) return;
        String value = text == null ? "" : text;
        if (value.trim().isEmpty()) {
            clearChatDraftMessage(chatId, forumTopicId);
            return;
        }
        Object replyTo = replyToMessageId > 0
                ? object("@type", "inputMessageReplyToMessage", "message_id", replyToMessageId,
                        "quote", JSONObject.NULL, "checklist_task_id", 0)
                : JSONObject.NULL;
        JSONObject inputText = object("@type", "inputMessageText",
                "text", buildFormattedText(value),
                "link_preview_options", JSONObject.NULL,
                "clear_draft", false);
        JSONObject draft = object("@type", "draftMessage",
                "reply_to", replyTo,
                "date", (int) (System.currentTimeMillis() / 1000L),
                "input_message_text", inputText,
                "effect_id", 0,
                "suggested_post_info", JSONObject.NULL);
        request("setChatDraftMessage", object("chat_id", chatId,
                "topic_id", forumTopicId > 0
                        ? object("@type", "messageTopicForum", "forum_topic_id", forumTopicId)
                        : JSONObject.NULL,
                "draft_message", draft), null);
    }

    public void clearChatDraftMessage(long chatId) {
        clearChatDraftMessage(chatId, selectedTopicForChat(chatId));
    }

    public void clearChatDraftMessage(long chatId, int forumTopicId) {
        if (chatId <= 0) return;
        request("setChatDraftMessage", object("chat_id", chatId,
                "topic_id", forumTopicId > 0
                        ? object("@type", "messageTopicForum", "forum_topic_id", forumTopicId)
                        : JSONObject.NULL,
                "draft_message", JSONObject.NULL), null);
    }

    public void sendText(long chatId, String text) {
        sendTextReply(chatId, text, 0);
    }

    public void sendTextReply(long chatId, String text, long replyToMessageId) {
        sendTextReply(chatId, selectedTopicForChat(chatId), text, replyToMessageId);
    }

    public void sendTextReply(long chatId, int forumTopicId, String text, long replyToMessageId) {
        JSONObject formatted = buildFormattedText(text);
        JSONObject content = object("@type", "inputMessageText", "text", formatted,
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        sendContent(chatId, forumTopicId, content, replyToMessageId, 0, "");
    }

    public void sendTextScheduled(long chatId, String text, long replyToMessageId, long sendDate) {
        sendTextScheduled(chatId, selectedTopicForChat(chatId), text, replyToMessageId, sendDate);
    }

    public void sendTextScheduled(long chatId, int forumTopicId, String text,
                                  long replyToMessageId, long sendDate) {
        if (sendDate <= System.currentTimeMillis() / 1000L) {
            postError("Время отправки должно быть в будущем");
            return;
        }
        JSONObject content = object("@type", "inputMessageText", "text", buildFormattedText(text),
                "link_preview_options", JSONObject.NULL, "clear_draft", true);
        sendContent(chatId, forumTopicId, content, replyToMessageId, sendDate, text);
    }

    public void forwardMessages(long toChatId, long fromChatId, List<Long> messageIds) {
        forwardMessages(toChatId, fromChatId, messageIds, null);
    }

    public void forwardMessages(long toChatId, long fromChatId, List<Long> messageIds,
                                ActionResultCallback callback) {
        if (toChatId == 0 || fromChatId == 0 || messageIds == null || messageIds.isEmpty()) {
            if (callback != null) main.post(() -> callback.onResult(false));
            return;
        }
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
                "send_copy", true, "remove_caption", false), response -> {
                    String responseType = response == null ? "" : response.optString("@type");
                    boolean success = "messages".equals(responseType);
                    if (callback != null) main.post(() -> callback.onResult(success));
                });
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
        sendLocation(chatId, latitude, longitude, accuracy, 0);
    }

    public void sendLocation(long chatId, double latitude, double longitude, float accuracy,
                             long replyToMessageId) {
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
        sendContent(chatId, content, replyToMessageId);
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

    public void observeForumTopics(long chatId) {
        if (chatId <= 0) return;
        observedForumTopicsChatId = chatId;
        getForumTopics(chatId);
    }

    public void stopObservingForumTopics(long chatId) {
        if (observedForumTopicsChatId == chatId) {
            observedForumTopicsChatId = 0;
            forumTopicPages.remove(chatId);
        }
    }

    /** Loads one authoritative topic snapshot without opening the topic picker UI. */
    public void getForumTopic(long chatId, int forumTopicId) {
        if (chatId <= 0 || forumTopicId <= 0) return;
        String key = chatId + ":" + forumTopicId;
        if (!forumTopicRefreshesInProgress.add(key)) return;
        request("getForumTopic", object("chat_id", chatId,
                "forum_topic_id", forumTopicId), response -> {
            forumTopicRefreshesInProgress.remove(key);
            if (!"forumTopic".equals(response.optString("@type"))) return;
            ForumTopicItem topic = ForumTopicMapper.fromTopic(response);
            if (topic == null) return;
            if (selectedChatId == chatId && selectedForumTopicId == forumTopicId) {
                selectedForumTopicClosed = topic.isClosed;
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onForumTopicInfo(chatId, topic);
            });
        });
    }

    /** Starts a fresh TDLib topic-list snapshot from the server's first page. */
    public void getForumTopics(long chatId) {
        if (chatId <= 0) return;
        ForumTopicPageState state = new ForumTopicPageState();
        synchronized (state) { state.loading = true; }
        forumTopicPages.put(chatId, state);
        requestForumTopicsPage(chatId, state, false);
    }

    /** Loads the next page using TDLib's next_offset_* cursor; repeated requests are deduplicated. */
    public void loadMoreForumTopics(long chatId) {
        if (chatId <= 0 || observedForumTopicsChatId != chatId) return;
        ForumTopicPageState state = forumTopicPages.get(chatId);
        if (state == null) {
            getForumTopics(chatId);
            return;
        }
        synchronized (state) {
            if (state.loading || !state.cursor.hasMore()) return;
            state.loading = true;
        }
        requestForumTopicsPage(chatId, state, true);
    }

    private void requestForumTopicsPage(long chatId, ForumTopicPageState state, boolean append) {
        final int offsetDate;
        final long offsetMessageId;
        final int offsetTopicId;
        synchronized (state) {
            offsetDate = state.cursor.getOffsetDate();
            offsetMessageId = state.cursor.getOffsetMessageId();
            offsetTopicId = state.cursor.getOffsetForumTopicId();
        }
        request("getForumTopics", object("chat_id", chatId, "query", "",
                "offset_date", offsetDate, "offset_message_id", offsetMessageId,
                "offset_forum_topic_id", offsetTopicId, "limit", 100), response -> {
            if (forumTopicPages.get(chatId) != state) return;
            if (!"forumTopics".equals(response.optString("@type"))) {
                synchronized (state) { state.loading = false; }
                String errorText = response.optString("message");
                if (errorText.isEmpty()) errorText = "Не удалось загрузить темы форума";
                final String message = errorText;
                if (observedForumTopicsChatId == chatId) main.post(() -> {
                    if (observedForumTopicsChatId != chatId || forumTopicPages.get(chatId) != state) return;
                    Listener l = listener;
                    if (l != null) l.onForumTopicsLoadError(chatId, message, append);
                });
                return;
            }
            List<ForumTopicItem> page = ForumTopicMapper.fromResponse(response);
            int nextDate = response.optInt("next_offset_date");
            long nextMessageId = response.optLong("next_offset_message_id");
            int nextTopicId = response.optInt("next_offset_forum_topic_id");
            List<ForumTopicItem> snapshot;
            boolean hasMore;
            synchronized (state) {
                for (ForumTopicItem topic : page) state.topics.put(topic.id, topic);
                hasMore = state.cursor.advance(nextDate, nextMessageId, nextTopicId,
                        !page.isEmpty());
                state.loading = false;
                snapshot = new ArrayList<>(state.topics.values());
                ForumTopicMapper.sortServerOrder(snapshot);
            }
            if (observedForumTopicsChatId != chatId) return;
            main.post(() -> {
                if (observedForumTopicsChatId != chatId || forumTopicPages.get(chatId) != state) return;
                Listener l = listener;
                if (l != null) l.onForumTopicsPage(chatId, snapshot, append, hasMore);
            });
        });
    }

    public void createForumTopic(long chatId, String name) {
        if (chatId <= 0 || name == null || name.trim().isEmpty()) return;
        String normalized = name.trim();
        if (normalized.length() > 128) {
            postError("Название темы не должно превышать 128 символов");
            return;
        }
        request("createForumTopic", object("chat_id", chatId,
                "name", normalized, "is_name_implicit", false,
                "icon", object("@type", "forumTopicIcon",
                        "color", 0x6FB9F0, "custom_emoji_id", 0)), response -> {
            if ("forumTopicInfo".equals(response.optString("@type"))) {
                getForumTopics(chatId);
            }
        });
    }

    public void editForumTopic(long chatId, int forumTopicId, String name) {
        if (chatId <= 0 || forumTopicId <= 0 || name == null) return;
        String normalized = name.trim();
        if (normalized.isEmpty() || normalized.length() > 128) {
            postError("Название темы должно содержать от 1 до 128 символов");
            return;
        }
        request("editForumTopic", object("chat_id", chatId,
                "forum_topic_id", forumTopicId, "name", normalized,
                "edit_icon_custom_emoji", false, "icon_custom_emoji_id", 0), response -> {
            if ("ok".equals(response.optString("@type"))) getForumTopics(chatId);
        });
    }

    public void toggleForumTopicIsClosed(long chatId, int forumTopicId, boolean isClosed) {
        if (chatId <= 0 || forumTopicId <= 0) return;
        request("toggleForumTopicIsClosed", object("chat_id", chatId,
                "forum_topic_id", forumTopicId, "is_closed", isClosed), response -> {
            if ("ok".equals(response.optString("@type"))) getForumTopics(chatId);
        });
    }

    public void toggleForumTopicIsPinned(long chatId, int forumTopicId, boolean isPinned) {
        if (chatId <= 0 || forumTopicId <= 0) return;
        request("toggleForumTopicIsPinned", object("chat_id", chatId,
                "forum_topic_id", forumTopicId, "is_pinned", isPinned), response -> {
            if ("ok".equals(response.optString("@type"))) getForumTopics(chatId);
        });
    }

    public void deleteForumTopic(long chatId, int forumTopicId) {
        if (chatId <= 0 || forumTopicId <= 0) return;
        request("deleteForumTopic", object("chat_id", chatId,
                "forum_topic_id", forumTopicId), response -> {
            if ("ok".equals(response.optString("@type"))) getForumTopics(chatId);
        });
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

    private static String validatePollInput(long chatId, String question, List<String> options) {
        if (chatId == 0) return "Не выбран чат для отправки опроса";
        String cleanQuestion = question == null ? "" : question.trim();
        if (cleanQuestion.isEmpty() || cleanQuestion.codePointCount(0, cleanQuestion.length()) > 300) {
            return "Вопрос должен содержать от 1 до 300 символов";
        }
        if (options == null || options.size() < 2 || options.size() > 10) {
            return "Опрос должен содержать от 2 до 10 вариантов";
        }
        for (String option : options) {
            String clean = option == null ? "" : option.trim();
            if (clean.isEmpty() || clean.codePointCount(0, clean.length()) > 100) {
                return "Каждый вариант должен содержать от 1 до 100 символов";
            }
        }
        return null;
    }

    public void sendPoll(long chatId, String question, List<String> options, boolean anonymous,
                         boolean multipleAnswers) {
        sendPoll(chatId, question, options, anonymous, multipleAnswers, 0);
    }

    public void sendPoll(long chatId, String question, List<String> options, boolean anonymous,
                         boolean multipleAnswers, long replyToMessageId) {
        String validationError = validatePollInput(chatId, question, options);
        if (validationError != null) {
            postError(validationError);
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
        sendContent(chatId, content, replyToMessageId);
    }

    public void sendQuiz(long chatId, String question, List<String> options,
                         int correctOptionId, String explanation) {
        sendQuiz(chatId, question, options, correctOptionId, explanation, 0);
    }

    public void sendQuiz(long chatId, String question, List<String> options,
                         int correctOptionId, String explanation, long replyToMessageId) {
        String validationError = validatePollInput(chatId, question, options);
        if (validationError != null) {
            postError(validationError);
            return;
        }
        if (correctOptionId < 0 || correctOptionId >= options.size()) {
            postError("Номер правильного ответа не соответствует вариантам");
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
        sendContent(chatId, content, replyToMessageId);
    }

    private void sendContent(long chatId, JSONObject content) {
        sendContent(chatId, selectedTopicForChat(chatId), content, 0, 0, "");
    }

    private void sendContent(long chatId, JSONObject content, long replyToMessageId) {
        sendContent(chatId, selectedTopicForChat(chatId), content, replyToMessageId, 0, "");
    }

    private void sendContent(long chatId, JSONObject content, long replyToMessageId,
                             long sendDate, String scheduledText) {
        sendContent(chatId, selectedTopicForChat(chatId), content, replyToMessageId, sendDate, scheduledText);
    }

    private void sendContent(long chatId, int forumTopicId, JSONObject content,
                             long replyToMessageId, long sendDate, String scheduledText) {
        if (chatId == selectedChatId && forumTopicId == selectedForumTopicId
                && forumTopicId > 0 && selectedForumTopicClosed) {
            postError("Эта тема форума закрыта. Отправка сообщений недоступна.");
            return;
        }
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
        request("sendMessage", object("chat_id", chatId,
                "topic_id", forumTopicId > 0
                        ? object("@type", "messageTopicForum", "forum_topic_id", forumTopicId)
                        : JSONObject.NULL,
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

    /** Returns the current server-authoritative action capabilities for a message. TDLib implements
     * getMessageProperties as an offline query, so the result does not require a network round trip. */
    public void getMessageProperties(long chatId, long messageId, MessagePropertiesCallback callback) {
        if (callback == null) return;
        if (chatId == 0 || messageId == 0) {
            main.post(() -> callback.onResult(MessageCapabilities.none()));
            return;
        }
        request("getMessageProperties", object("chat_id", chatId, "message_id", messageId), response -> {
            MessageCapabilities properties = "messageProperties".equals(response.optString("@type"))
                    ? MessageCapabilities.fromTdlib(response) : MessageCapabilities.none();
            if ("error".equals(response.optString("@type"))) handleError(response);
            main.post(() -> callback.onResult(properties));
        });
    }

    /**
     * Changes the completion state of one task in a Telegram checklist. TDLib validates
     * permissions server-side; callers must first consult getMessageProperties.
     */
    public void markChecklistTask(long chatId, long messageId, int taskId,
                                  boolean completed, ActionResultCallback callback) {
        if (chatId == 0 || messageId == 0 || taskId <= 0) {
            if (callback != null) main.post(() -> callback.onResult(false));
            return;
        }
        JSONArray done = new JSONArray();
        JSONArray notDone = new JSONArray();
        (completed ? done : notDone).put(taskId);
        request("markChecklistTasksAsDone", object("chat_id", chatId,
                "message_id", messageId,
                "marked_as_done_task_ids", done,
                "marked_as_not_done_task_ids", notDone), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (!success) handleError(response);
            if (success) refreshMessage(chatId, messageId);
            if (callback != null) main.post(() -> callback.onResult(success));
        });
    }

    /**
     * Resolves the non-bundled message associated with a service message. TDLib supports
     * pinned messages, checklist updates, giveaway results, suggested-post events and
     * several other service constructors through this dedicated function.
     */
    public void getRepliedMessageId(long chatId, long serviceMessageId, MessageIdCallback callback) {
        if (callback == null) return;
        if (chatId == 0 || serviceMessageId == 0) {
            main.post(() -> callback.onResult(0));
            return;
        }
        request("getRepliedMessage", object("chat_id", chatId, "message_id", serviceMessageId), response -> {
            long targetId = "message".equals(response.optString("@type"))
                    ? Math.max(0L, response.optLong("id")) : 0L;
            main.post(() -> callback.onResult(targetId));
        });
    }

    /** Loads only emoji reactions which TDLib says are currently available for this message. */
    public void getMessageAvailableReactions(long chatId, long messageId,
                                             MessageReactionsCallback callback) {
        if (callback == null) return;
        if (chatId == 0 || messageId == 0) {
            main.post(() -> callback.onResult(Collections.emptyList()));
            return;
        }
        request("getMessageAvailableReactions", object("chat_id", chatId,
                "message_id", messageId, "row_size", 15), response -> {
            List<String> reactions = MessageReactionMapper.availableEmoji(response);
            if ("error".equals(response.optString("@type"))) handleError(response);
            main.post(() -> callback.onResult(reactions));
        });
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
        setPollAnswer(chatId, messageId, optionIds, null);
    }

    /** Submits the real zero-based TDLib poll option indexes and reports the server result. */
    public void setPollAnswer(long chatId, long messageId, List<Integer> optionIds,
                              ActionResultCallback callback) {
        JSONArray selected = new JSONArray();
        if (optionIds != null) {
            java.util.LinkedHashSet<Integer> uniqueOptionIds = new java.util.LinkedHashSet<>();
            for (Integer optionId : optionIds) {
                if (optionId != null && optionId >= 0) uniqueOptionIds.add(optionId);
            }
            for (Integer optionId : uniqueOptionIds) selected.put(optionId);
        }
        if (chatId == 0 || messageId == 0 || optionIds == null) {
            if (callback != null) main.post(() -> callback.onResult(false));
            else postError("Не удалось определить опрос");
            return;
        }
        request("setPollAnswer", object("chat_id", chatId, "message_id", messageId,
                "option_ids", selected), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (!success) handleError(response);
            if (success) refreshMessage(chatId, messageId);
            if (callback != null) main.post(() -> callback.onResult(success));
        });
    }

    /** Loads a page of voters for a non-anonymous poll and resolves real TDLib sender names. */
    public void getPollVoters(long chatId, long messageId, int optionId, int offset, int limit,
                              PollVotersCallback callback) {
        if (callback == null) return;
        if (chatId == 0 || messageId == 0 || optionId < 0 || offset < 0 || limit <= 0) {
            main.post(() -> callback.onResult(0, Collections.emptyList(), "Некорректный запрос списка участников"));
            return;
        }
        int safeLimit = Math.min(50, limit);
        request("getPollVoters", object("chat_id", chatId, "message_id", messageId,
                "option_id", optionId, "offset", offset, "limit", safeLimit), response -> {
            if (response == null || !"pollVoters".equals(response.optString("@type"))) {
                String error = response == null ? "Не удалось получить список участников"
                        : TdLibErrorMapper.map(response).userMessage;
                if (response != null && "error".equals(response.optString("@type"))) handleError(response);
                main.post(() -> callback.onResult(0, Collections.emptyList(), error));
                return;
            }
            int totalCount = Math.max(0, response.optInt("total_count"));
            JSONArray voters = response.optJSONArray("voters");
            if (voters == null || voters.length() == 0) {
                main.post(() -> callback.onResult(totalCount, Collections.emptyList(), ""));
                return;
            }
            PollVoterItem[] ordered = new PollVoterItem[voters.length()];
            AtomicInteger remaining = new AtomicInteger(voters.length());
            for (int i = 0; i < voters.length(); i++) {
                JSONObject voter = voters.optJSONObject(i);
                JSONObject sender = voter == null ? null : voter.optJSONObject("voter_id");
                long votedAt = voter == null ? 0 : voter.optLong("date");
                String senderType = sender == null ? "" : sender.optString("@type");
                boolean chatSender = "messageSenderChat".equals(senderType);
                long senderId = sender == null ? 0 : sender.optLong(chatSender ? "chat_id" : "user_id");
                final int index = i;
                if (senderId <= 0 || (!chatSender && !"messageSenderUser".equals(senderType))) {
                    ordered[index] = new PollVoterItem(senderId, "Участник", chatSender, votedAt);
                    if (remaining.decrementAndGet() == 0) publishPollVoters(callback, totalCount, ordered);
                    continue;
                }
                if (chatSender) {
                    request("getChat", object("chat_id", senderId), chat -> {
                        String title = chat != null && "chat".equals(chat.optString("@type"))
                                ? chat.optString("title", "Чат") : "Чат";
                        ordered[index] = new PollVoterItem(senderId, title, true, votedAt);
                        if (remaining.decrementAndGet() == 0) publishPollVoters(callback, totalCount, ordered);
                    });
                } else {
                    UserItem cached = contactUserCache.get(senderId);
                    if (cached != null) {
                        ordered[index] = new PollVoterItem(senderId, cached.name, false, votedAt);
                        if (remaining.decrementAndGet() == 0) publishPollVoters(callback, totalCount, ordered);
                    } else {
                        request("getUser", object("user_id", senderId), user -> {
                            String name = user != null && "user".equals(user.optString("@type"))
                                    ? (user.optString("first_name") + " " + user.optString("last_name")).trim()
                                    : "Пользователь";
                            if (name.isEmpty()) name = "Пользователь";
                            if (user != null && "user".equals(user.optString("@type"))) {
                                UserItem parsed = userItemFromTdlib(user);
                                contactUserCache.put(senderId, parsed);
                                requestContactAvatarIfNeeded(parsed);
                            }
                            ordered[index] = new PollVoterItem(senderId, name, false, votedAt);
                            if (remaining.decrementAndGet() == 0) publishPollVoters(callback, totalCount, ordered);
                        });
                    }
                }
            }
        });
    }

    private void publishPollVoters(PollVotersCallback callback, int totalCount, PollVoterItem[] ordered) {
        List<PollVoterItem> result = new ArrayList<>(ordered.length);
        for (PollVoterItem voter : ordered) if (voter != null) result.add(voter);
        main.post(() -> callback.onResult(totalCount, result, ""));
    }

    public void stopPoll(long chatId, long messageId) {
        stopPoll(chatId, messageId, null);
    }

    /** Stops a poll and reports the server result; callers must gate this by can_be_edited. */
    public void stopPoll(long chatId, long messageId, ActionResultCallback callback) {
        if (chatId == 0 || messageId == 0) {
            if (callback != null) main.post(() -> callback.onResult(false));
            return;
        }
        request("stopPoll", object("chat_id", chatId, "message_id", messageId,
                "reply_markup", JSONObject.NULL), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (!success) handleError(response);
            if (success) refreshMessage(chatId, messageId);
            if (callback != null) main.post(() -> callback.onResult(success));
        });
    }

    public void getCallbackQueryAnswer(long chatId, long messageId, String data, String requestToken) {
        if (chatId == 0 || messageId == 0 || data == null) return;
        request("getCallbackQueryAnswer", object("chat_id", chatId, "message_id", messageId,
                        "payload", object("@type", "callbackQueryPayloadData", "data", data)),
                response -> {
                    try {
                        if (!"callbackQueryAnswer".equals(response.optString("@type"))) return;
                        String text = response.optString("text");
                        String url = response.optString("url");
                        if (!url.isEmpty()) {
                            main.post(() -> {
                                try {
                                    android.net.Uri uri = android.net.Uri.parse(url);
                                    String scheme = uri.getScheme();
                                    if (!("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)
                                            || "tg".equalsIgnoreCase(scheme))) {
                                        postError("Ссылка от бота использует неподдерживаемый протокол");
                                        return;
                                    }
                                    android.content.Intent intent =
                                            new android.content.Intent(android.content.Intent.ACTION_VIEW, uri);
                                    app.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
                                } catch (Exception error) {
                                    postError("Не удалось открыть ответ бота");
                                }
                            });
                        } else if (!text.isEmpty()) {
                            boolean showAlert = response.optBoolean("show_alert");
                            main.post(() -> {
                                Listener l = listener;
                                if (l != null) l.onBotCallbackAnswer(text, showAlert);
                            });
                        }
                    } finally {
                        main.post(() -> {
                            Listener l = listener;
                            if (l != null) l.onBotCallbackFinished(requestToken);
                        });
                    }
                });
    }

    /** Starts a TDLib server-side search across main and archived cloud chats. */
    public void searchMessages(String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) return;
        final long generation;
        synchronized (messageSearchLock) {
            messageSearchVisible = true;
            messageSearchQuery = clean;
            generation = ++messageSearchGeneration;
            messageSearchNextOffset = "";
            messageSearchLoading = true;
            messageSearchHasMore = false;
        }
        loadMessageSearchPage(clean, "", generation, false);
    }

    public void loadMoreMessageSearchResults() {
        final long generation;
        final String query;
        final String offset;
        synchronized (messageSearchLock) {
            if (!messageSearchVisible || messageSearchLoading || !messageSearchHasMore
                    || messageSearchNextOffset.isEmpty()) return;
            generation = messageSearchGeneration;
            query = messageSearchQuery;
            offset = messageSearchNextOffset;
            messageSearchLoading = true;
        }
        loadMessageSearchPage(query, offset, generation, true);
    }

    public void closeMessageSearch() {
        synchronized (messageSearchLock) {
            messageSearchVisible = false;
            messageSearchGeneration++;
            messageSearchLoading = false;
            messageSearchNextOffset = "";
            messageSearchHasMore = false;
        }
    }

    private void loadMessageSearchPage(String query, String offset, long generation, boolean append) {
        request("searchMessages", object("chat_list", JSONObject.NULL,
                "query", query, "offset", offset, "limit", 50,
                "filter", JSONObject.NULL, "chat_type_filter", JSONObject.NULL,
                "min_date", 0, "max_date", 0), response -> {
            if (!"foundMessages".equals(response.optString("@type"))) {
                boolean current;
                synchronized (messageSearchLock) {
                    current = MessageSearchRequestPolicy.isCurrentRequest(messageSearchVisible,
                            messageSearchGeneration, generation, messageSearchQuery, query);
                    if (current) messageSearchLoading = false;
                }
                if (!current) return;
                String errorMessage = "Не удалось выполнить поиск. Попробуйте ещё раз.";
                if ("error".equals(response.optString("@type"))) {
                    TdLibErrorMapper.Result mapped = TdLibErrorMapper.map(response);
                    if (!mapped.expected && mapped.kind != TdLibErrorMapper.Kind.GENERAL
                            && mapped.kind != TdLibErrorMapper.Kind.NONE
                            && mapped.userMessage != null && !mapped.userMessage.trim().isEmpty()) {
                        errorMessage = mapped.userMessage;
                    }
                }
                final String message = errorMessage;
                main.post(() -> {
                    synchronized (messageSearchLock) {
                        if (!MessageSearchRequestPolicy.isCurrentRequest(messageSearchVisible,
                                messageSearchGeneration, generation, messageSearchQuery, query)) return;
                    }
                    Listener l = listener;
                    if (l != null) l.onMessageSearchError(query, append, message);
                });
                return;
            }
            JSONArray messages = response.optJSONArray("messages");
            List<MessageSearchResult> results = new ArrayList<>();
            if (messages != null) {
                for (int i = 0; i < messages.length(); i++) {
                    JSONObject message = messages.optJSONObject(i);
                    MessageSearchResult result = message == null ? null : toMessageSearchResult(message);
                    if (result != null) results.add(result);
                }
            }
            String nextOffset = response.optString("next_offset", "");
            boolean hasMore = !nextOffset.isEmpty() && !nextOffset.equals(offset) && !results.isEmpty();
            synchronized (messageSearchLock) {
                if (!MessageSearchRequestPolicy.isCurrentRequest(messageSearchVisible,
                        messageSearchGeneration, generation, messageSearchQuery, query)) return;
                messageSearchLoading = false;
                messageSearchNextOffset = hasMore ? nextOffset : "";
                messageSearchHasMore = hasMore;
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null && MessageSearchRequestPolicy.isCurrentRequest(messageSearchVisible,
                        messageSearchGeneration, generation, messageSearchQuery, query)) {
                    l.onMessageSearchResults(results, query, append, hasMore);
                }
            });
        });
    }

    private MessageSearchResult toMessageSearchResult(JSONObject message) {
        long chatId = message.optLong("chat_id");
        long messageId = message.optLong("id");
        if (chatId == 0 || messageId == 0) return null;
        JSONObject chatObject = getChatSnapshot(chatId);
        String chatTitle = "Чат";
        if (chatObject != null) {
            chatTitle = toChatItem(chatObject).title;
        } else {
            refreshChat(chatId);
        }
        MessageItem parsed = parseMessage(message);
        String preview = parsed.text == null ? "" : parsed.text.trim();
        if (preview.isEmpty()) preview = parsed.contentType.isEmpty()
                ? "Сообщение" : searchContentLabel(parsed.contentType);
        if (preview.length() > 180) preview = preview.substring(0, 177) + "…";
        String date = message.optLong("date") <= 0 ? ""
                : new SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())
                .format(new Date(message.optLong("date") * 1000));
        return new MessageSearchResult(chatId, messageId, chatTitle, preview, date, parsed.contentType);
    }

    private static String searchContentLabel(String type) {
        if (type.contains("Photo")) return "Фото";
        if (type.contains("Video")) return "Видео";
        if (type.contains("Document")) return "Файл";
        if (type.contains("Voice")) return "Голосовое сообщение";
        if (type.contains("Audio")) return "Аудио";
        if (type.contains("Sticker")) return "Стикер";
        if (type.contains("Animation")) return "GIF";
        if (type.contains("Poll")) return "Опрос";
        return "Вложение";
    }

    public void searchChatMessages(long chatId, String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) return;
        int topicId = selectedTopicForChat(chatId);
        Object topic = topicId > 0
                ? object("@type", "messageTopicForum", "forum_topic_id", topicId)
                : JSONObject.NULL;
        request("searchChatMessages", object("chat_id", chatId, "topic_id", topic,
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
        PollData poll = PollData.fromContent(content);
        List<String> options = poll.options;
        List<Integer> voteCounts = poll.voteCounts;
        List<Integer> votePercentages = poll.votePercentages;
        List<Boolean> chosenOptions = poll.chosenOptions;
        String question = poll.question;
        boolean pollClosed = poll.closed;
        boolean allowMultiple = poll.allowsMultiple;
        boolean pollIsQuiz = poll.quiz;
        int pollCorrectOptionId = poll.correctOptionIds.isEmpty() ? -1 : poll.correctOptionIds.get(0);
        List<Integer> pollCorrectOptionIds = poll.correctOptionIds;
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(content);
        MessageItem item = new MessageItem(message.optLong("id"), message.optLong("date"), messageText(content),
                formatTime(message.optLong("date")), message.optBoolean("is_outgoing"),
                content == null ? "" : content.optString("@type"),
                descriptor.fileId, descriptor.fileName, descriptor.fileSize,
                reactionSummary(message), chosenReaction(message), question, options,
                voteCounts, chosenOptions, pollClosed, allowMultiple, pollIsQuiz,
                pollCorrectOptionId, deliveryState(message), parseTextEntities(content));
        item.contentDescriptor = descriptor;
        item.hasTimestampedMedia = message.optBoolean("has_timestamped_media");
        JSONObject topic = message.optJSONObject("topic_id");
        if (topic != null && "messageTopicForum".equals(topic.optString("@type"))) {
            item.forumTopicId = Math.max(0, topic.optInt("forum_topic_id"));
        }
        item.pollCorrectOptionIds.addAll(pollCorrectOptionIds);
        item.pollVotePercentages = new ArrayList<>(votePercentages);
        item.pollTotalVoterCount = poll.totalVoterCount;
        item.pollIsAnonymous = poll.anonymous;
        item.pollBeingChosenOptions = new ArrayList<>(poll.beingChosenOptions);
        item.botKeyboard = BotKeyboard.fromMessage(message);
        item.canBeEditedByServer = message.optBoolean("can_be_edited");
        item.canBeForwarded = message.optBoolean("can_be_forwarded");
        item.canBeDeletedOnlyForSelf = message.optBoolean("can_be_deleted_only_for_self");
        item.canBeDeletedForAllUsers = message.optBoolean("can_be_deleted_for_all_users");
        item.isPinned = message.optBoolean("is_pinned");
        return item;
    }

    private void publishMessageUpdated(JSONObject message) {
        MessageItem item = parseMessage(message);
        long chatId = message.optLong("chat_id");
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onMessageUpdated(chatId, item);
        });
    }

    private void refreshMessage(long chatId, long messageId) {
        if (chatId == 0 || messageId == 0) return;
        String key = chatId + ":" + messageId;
        if (!messageRefreshesInProgress.add(key)) return;
        request("getMessage", object("chat_id", chatId, "message_id", messageId), response -> {
            messageRefreshesInProgress.remove(key);
            if ("message".equals(response.optString("@type"))) publishMessageUpdated(response);
        });
    }

    private static List<TextEntity> parseTextEntities(JSONObject content) {
        return TextEntityMapper.fromMessageContent(content);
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

    public void markChatUnread(long chatId, boolean markedAsUnread) {
        if (chatId == 0) return;
        request("toggleChatIsMarkedAsUnread", object("chat_id", chatId,
                "is_marked_as_unread", markedAsUnread), response -> {
            if ("ok".equals(response.optString("@type"))) refreshChat(chatId);
        });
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

    /** Defaults to deleting only for the current account; revocation must be an explicit UI choice. */
    public void deleteMessage(long chatId, long messageId) {
        deleteMessage(chatId, messageId, false);
    }

    public void deleteMessage(long chatId, long messageId, boolean revokeForEveryone) {
        if (chatId == 0 || messageId == 0) return;
        JSONArray ids = new JSONArray();
        ids.put(messageId);
        request("deleteMessages", object("chat_id", chatId, "message_ids", ids,
                "revoke", revokeForEveryone), null);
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
        // TDLib orders chat positions by (position.order, chat.id), descending.
        // Keep archive as a separate list, then preserve the server's ordering within each list.
        Collections.sort(items, Comparator.comparing((ChatItem item) -> item.archived)
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.positionOrder).reversed())
                .thenComparing(Comparator.comparingLong((ChatItem item) -> item.id).reversed()));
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
        long positionOrder = 0;
        List<Integer> folderIds = new ArrayList<>();
        Map<Integer, Long> folderPositionOrders = new LinkedHashMap<>();
        JSONArray positions = chat.optJSONArray("positions");
        if (positions != null) for (int i = 0; i < positions.length(); i++) {
            JSONObject position = positions.optJSONObject(i);
            JSONObject list = position == null ? null : position.optJSONObject("list");
            String listType = list == null ? "" : list.optString("@type");
            long order = position == null ? 0 : position.optLong("order");
            if ("chatListArchive".equals(listType)) {
                archived = order != 0;
                if (archived) positionOrder = order;
            } else if ("chatListMain".equals(listType) && order != 0) {
                positionOrder = order;
                pinned = position.optBoolean("is_pinned");
            } else if ("chatListFolder".equals(listType) && order != 0) {
                int folderId = list == null ? 0 : list.optInt("chat_folder_id");
                if (folderId > 0) {
                    if (!folderIds.contains(folderId)) folderIds.add(folderId);
                    folderPositionOrders.put(folderId, order);
                }
            }
        }
        JSONObject photo = chat.optJSONObject("photo");
        JSONObject smallPhoto = photo == null ? null : photo.optJSONObject("small");
        int avatarFileId = smallPhoto == null ? 0 : smallPhoto.optInt("id");
        ChatDraft draft = ChatDraftMapper.fromChat(chat);
        String draftText = draft.text;
        long draftReplyToMessageId = draft.replyToMessageId;
        String preview = !draftText.trim().isEmpty() ? "Черновик: " + draftText
                : last == null ? "" : messageText(last.optJSONObject("content"));
        return new ChatItem(chat.optLong("id"), chat.optString("title", "Чат"),
                preview,
                last == null ? "" : formatTime(last.optLong("date")), chat.optInt("unread_count"),
                last == null ? 0 : last.optLong("date"), group, channel, userId, archived, pinned,
                positionOrder, folderIds, folderPositionOrders,
                chat.optInt("online_member_count"), chat.optBoolean("has_scheduled_messages"),
                chat.optBoolean("is_marked_as_unread"), avatarFileId, draftText, draftReplyToMessageId,
                draft.date);
    }

    private void loadProfile() {
        request("getMe", new JSONObject(), response -> {
            if (!"user".equals(response.optString("@type"))) return;
            selfUserId = response.optLong("id");
            String name = (response.optString("first_name") + " "
                    + response.optString("last_name")).trim();
            String username = response.optString("username");
            reconcileSelfProfilePhoto(response);
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onProfile(name, username);
            });
        });
    }

    /** Refreshes the server-owned self profile; local preferences are not profile authority. */
    public void refreshProfile() { loadProfile(); }

    public long getSelfUserId() { return selfUserId; }

    /** Loads own history, resolving the authenticated TDLib user first when needed. */
    public void loadOwnProfilePhotos() {
        if (selfUserId > 0) {
            loadUserProfilePhotos(selfUserId);
            return;
        }
        request("getMe", new JSONObject(), response -> {
            if (!"user".equals(response.optString("@type"))) return;
            selfUserId = response.optLong("id");
            if (selfUserId > 0) loadUserProfilePhotos(selfUserId);
        });
    }

    private void reconcileSelfProfilePhoto(JSONObject user) {
        JSONObject profilePhoto = user.optJSONObject("profile_photo");
        JSONObject smallPhoto = profilePhoto == null ? null : profilePhoto.optJSONObject("small");
        int fileId = smallPhoto == null ? 0 : smallPhoto.optInt("id");
        int previousFileId = selfProfilePhotoFileId;
        selfProfilePhotoFileId = fileId;
        if (previousFileId != fileId) publishSelfProfilePhoto(fileId, "");
        if (fileId <= 0) {
            return;
        }

        JSONObject local = smallPhoto.optJSONObject("local");
        if (local != null && local.optBoolean("is_downloading_completed")) {
            String path = local.optString("path");
            if (!path.isEmpty()) {
                publishSelfProfilePhoto(fileId, path);
                return;
            }
        }
        if (!activeSelfProfilePhotoDownloads.add(fileId)) return;
        request("downloadFile", object("file_id", fileId, "priority", 32,
                "offset", 0, "limit", 0, "synchronous", false), response -> {
            if ("file".equals(response.optString("@type"))) {
                reportSelfProfilePhotoDownloaded(response);
            } else {
                activeSelfProfilePhotoDownloads.remove(fileId);
            }
        });
    }

    private void reportSelfProfilePhotoDownloaded(JSONObject file) {
        int fileId = file.optInt("id");
        if (fileId <= 0 || fileId != selfProfilePhotoFileId) {
            activeSelfProfilePhotoDownloads.remove(fileId);
            return;
        }
        JSONObject local = file.optJSONObject("local");
        if (local == null) return;
        if (local.optBoolean("is_downloading_completed")) {
            activeSelfProfilePhotoDownloads.remove(fileId);
            String path = local.optString("path");
            if (!path.isEmpty()) publishSelfProfilePhoto(fileId, path);
        } else if (!local.optBoolean("is_downloading_active")) {
            activeSelfProfilePhotoDownloads.remove(fileId);
        }
    }

    private void publishSelfProfilePhoto(int fileId, String path) {
        main.post(() -> {
            if (fileId > 0 && fileId != selfProfilePhotoFileId) return;
            Listener l = listener;
            if (l != null) l.onProfilePhotoUpdated(path == null ? "" : path);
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
        openChatById(chatId, 0);
    }

    public void openChatById(long chatId, long fromMessageId) {
        if (chatId == 0) return;
        request("getChat", object("chat_id", chatId), response -> {
            if (!"chat".equals(response.optString("@type"))) return;
            upsertChat(response);
            main.post(() -> {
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
        setProfilePhoto(path, isPublic, null);
    }

    public void setProfilePhoto(String path, boolean isPublic,
                                ProfilePhotoMutationCallback callback) {
        if (path == null || path.trim().isEmpty()) {
            postProfilePhotoMutation(callback, false, "Выберите фотографию");
            return;
        }
        JSONObject photo = object("@type", "inputChatPhotoStatic", "photo", localFile(path));
        request("setProfilePhoto", object("photo", photo, "is_public", isPublic), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (success) {
                loadProfile();
                long userId = selfUserId;
                if (userId > 0) loadUserProfilePhotos(userId);
                postProfilePhotoMutation(callback, true, "");
            } else {
                postProfilePhotoMutation(callback, false,
                        response.optString("message", "Не удалось обновить фото профиля"));
            }
        });
    }

    public void restoreProfilePhoto(long profilePhotoId, boolean isPublic,
                                    ProfilePhotoMutationCallback callback) {
        if (selfUserId <= 0 || profilePhotoId <= 0) {
            postProfilePhotoMutation(callback, false, "Недопустимый идентификатор фотографии");
            return;
        }
        JSONObject photo = object("@type", "inputChatPhotoPrevious",
                "chat_photo_id", profilePhotoId);
        request("setProfilePhoto", object("photo", photo, "is_public", isPublic), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (success) {
                loadProfile();
                long userId = selfUserId;
                if (userId > 0) loadUserProfilePhotos(userId);
            }
            postProfilePhotoMutation(callback, success, success ? ""
                    : response.optString("message", "Не удалось восстановить фотографию"));
        });
    }

    /** Starts a fresh, server-authoritative profile-photo history request. */
    public void loadUserProfilePhotos(long userId) {
        if (userId <= 0) return;
        ProfilePhotoPageState state = profilePhotoPages.computeIfAbsent(userId,
                ignored -> new ProfilePhotoPageState());
        long generation;
        synchronized (state) {
            generation = ++state.generation;
            state.nextOffset = 0;
            state.totalCount = 0;
            state.loading = true;
            state.hasMore = true;
            state.currentPhoto = null;
            state.currentPhotoPrepended = false;
        }
        requestCurrentProfilePhoto(userId, state, generation, () ->
                requestUserProfilePhotosPage(userId, state, generation, 0, false));
    }

    /** Requests the next page only when the prior page is complete and TDLib reports more. */
    public void loadMoreUserProfilePhotos(long userId) {
        if (userId <= 0) return;
        ProfilePhotoPageState state = profilePhotoPages.get(userId);
        if (state == null) {
            loadUserProfilePhotos(userId);
            return;
        }
        int offset;
        long generation;
        synchronized (state) {
            if (state.loading || !state.hasMore) return;
            offset = state.nextOffset;
            generation = state.generation;
            state.loading = true;
        }
        requestUserProfilePhotosPage(userId, state, generation, offset, true);
    }

    public void deleteUserProfilePhoto(long profilePhotoId,
                                       ProfilePhotoMutationCallback callback) {
        if (selfUserId <= 0 || profilePhotoId <= 0) {
            postProfilePhotoMutation(callback, false, "Недопустимый идентификатор фотографии");
            return;
        }
        request("deleteProfilePhoto", object("profile_photo_id", profilePhotoId), response -> {
            boolean success = "ok".equals(response.optString("@type"));
            if (success) {
                loadProfile();
                loadUserProfilePhotos(selfUserId);
            }
            postProfilePhotoMutation(callback, success, success ? ""
                    : response.optString("message", "Не удалось удалить фото профиля"));
        });
    }

    private void requestUserProfilePhotosPage(long userId, ProfilePhotoPageState state,
                                              long generation, int offset,
                                              boolean appendedPage) {
        request("getUserProfilePhotos", object("user_id", userId, "offset", offset,
                "limit", PROFILE_PHOTO_PAGE_SIZE), response -> {
            JSONArray sourcePhotos = response.optJSONArray("photos");
            if (!"chatPhotos".equals(response.optString("@type")) || sourcePhotos == null) {
                synchronized (state) {
                    if (generation != state.generation) return;
                    state.loading = false;
                }
                postUserProfilePhotosError(userId, state, generation,
                        response.optString("message", "Не удалось загрузить историю фотографий"),
                        appendedPage);
                return;
            }

            List<ProfilePhotoItem> historyPage =
                    ProfilePhotoMapper.fromResponse(userId, offset, response);
            int apiTotalCount = Math.max(0, response.optInt("total_count"));
            int nextOffset = offset + sourcePhotos.length();
            ProfilePhotoItem current;
            boolean previousPrepended;
            synchronized (state) {
                if (generation != state.generation) return;
                current = state.currentPhoto;
                previousPrepended = state.currentPhotoPrepended;
            }
            ProfilePhotoPageMerger.Result merged = ProfilePhotoPageMerger.merge(
                    offset, historyPage, current, apiTotalCount, previousPrepended);
            List<ProfilePhotoItem> photos = merged.photos;
            int displayCount = merged.displayCount;
            if (offset == 0) {
                synchronized (state) {
                    if (generation != state.generation) return;
                    state.currentPhotoPrepended = merged.currentPhotoPrepended;
                }
            }
            boolean hasMore = sourcePhotos.length() > 0 && nextOffset < apiTotalCount;
            synchronized (state) {
                if (generation != state.generation) return;
                state.loading = false;
                state.nextOffset = nextOffset;
                state.totalCount = displayCount;
                state.hasMore = hasMore;
            }
            final int resolvedDisplayCount = displayCount;
            main.post(() -> {
                synchronized (state) {
                    if (generation != state.generation) return;
                }
                Listener l = listener;
                if (l != null) l.onUserProfilePhotosPage(userId, offset, photos,
                        resolvedDisplayCount, appendedPage, hasMore);
            });
        });
    }

    private void requestCurrentProfilePhoto(long userId, ProfilePhotoPageState state,
                                            long generation, Runnable completion) {
        boolean ownProfile = userId == selfUserId;
        String function = ownProfile ? "getMe" : "getUser";
        JSONObject parameters = ownProfile ? new JSONObject() : object("user_id", userId);
        request(function, parameters, response -> {
            synchronized (state) {
                if (generation != state.generation) return;
            }
            if ("user".equals(response.optString("@type"))) {
                if (ownProfile) selfUserId = response.optLong("id", selfUserId);
                ProfilePhotoItem current = ProfilePhotoMapper.fromProfilePhoto(userId,
                        response.optJSONObject("profile_photo"), 0);
                synchronized (state) {
                    if (generation != state.generation) return;
                    state.currentPhoto = current;
                }
            }
            completion.run();
        });
    }

    private void postUserProfilePhotosError(long userId, ProfilePhotoPageState state,
                                            long generation, String message,
                                            boolean appendedPage) {
        main.post(() -> {
            synchronized (state) {
                if (generation != state.generation) return;
            }
            Listener l = listener;
            if (l != null) l.onUserProfilePhotosError(userId, message, appendedPage);
        });
    }

    private void postProfilePhotoMutation(ProfilePhotoMutationCallback callback,
                                          boolean success, String message) {
        if (callback == null) return;
        main.post(() -> callback.onResult(success, message == null ? "" : message));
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
                            if (user != null && "user".equals(user.optString("@type"))) {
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

    public void loadCallHistory(boolean missedOnly) {
        final long generation;
        synchronized (callHistoryLock) {
            callHistoryVisible = true;
            callHistoryMissedOnly = missedOnly;
            generation = ++callHistoryGeneration;
            callHistoryNextOffset = "";
            callHistoryLoading = true;
            callHistoryHasMore = false;
        }
        loadCallHistoryPage(missedOnly, generation, "", false);
    }

    /** Requests the next server page only while the same call-history query is active. */
    public void loadMoreCallHistory() {
        final long generation;
        final boolean missedOnly;
        final String offset;
        synchronized (callHistoryLock) {
            if (!callHistoryVisible || callHistoryLoading || !callHistoryHasMore
                    || callHistoryNextOffset.isEmpty()) return;
            generation = callHistoryGeneration;
            missedOnly = callHistoryMissedOnly;
            offset = callHistoryNextOffset;
            callHistoryLoading = true;
        }
        loadCallHistoryPage(missedOnly, generation, offset, true);
    }

    private void loadCallHistoryPage(boolean missedOnly, long generation, String offset, boolean append) {
        request("searchCallMessages", object("offset", offset, "limit", 50,
                "only_missed", missedOnly), response -> {
            if (!"foundMessages".equals(response.optString("@type"))) {
                synchronized (callHistoryLock) {
                    if (generation == callHistoryGeneration) callHistoryLoading = false;
                }
                if ("error".equals(response.optString("@type"))) {
                    handleError(response);
                }
                return;
            }
            JSONArray messages = response.optJSONArray("messages");
            List<CallHistoryItem> calls = new ArrayList<>();
            if (messages != null) {
                for (int i = 0; i < messages.length(); i++) {
                    JSONObject message = messages.optJSONObject(i);
                    CallHistoryItem call = message == null ? null : toCallHistoryItem(message);
                    if (call != null) calls.add(call);
                }
            }
            String nextOffset = response.optString("next_offset", "");
            boolean hasMore = !nextOffset.isEmpty() && !nextOffset.equals(offset) && !calls.isEmpty();
            synchronized (callHistoryLock) {
                if (generation != callHistoryGeneration) return;
                callHistoryLoading = false;
                callHistoryNextOffset = hasMore ? nextOffset : "";
                callHistoryHasMore = hasMore;
            }
            main.post(() -> {
                Listener l = listener;
                if (l != null && callHistoryVisible && callHistoryGeneration == generation
                        && callHistoryMissedOnly == missedOnly) {
                    l.onCallHistoryPage(calls, missedOnly, append, hasMore);
                }
            });
        });
    }

    public void closeCallHistory() {
        synchronized (callHistoryLock) {
            callHistoryVisible = false;
            callHistoryGeneration++;
            callHistoryLoading = false;
            callHistoryNextOffset = "";
            callHistoryHasMore = false;
        }
    }

    private CallHistoryItem toCallHistoryItem(JSONObject message) {
        JSONObject content = message.optJSONObject("content");
        if (content == null || !"messageCall".equals(content.optString("@type"))) return null;
        JSONObject reason = content.optJSONObject("discard_reason");
        String reasonType = reason == null ? "" : reason.optString("@type");
        boolean outgoing = message.optBoolean("is_outgoing");
        boolean missed = "callDiscardReasonMissed".equals(reasonType)
                || "callDiscardReasonDeclined".equals(reasonType);
        String reasonText;
        switch (reasonType) {
            case "callDiscardReasonMissed": reasonText = "Пропущенный"; break;
            case "callDiscardReasonDeclined": reasonText = "Отклонённый"; break;
            case "callDiscardReasonDisconnected": reasonText = "Соединение прервано"; break;
            case "callDiscardReasonHungUp": reasonText = "Завершён"; break;
            default: reasonText = "";
        }
        long chatId = message.optLong("chat_id");
        long userId = 0;
        String title = "Звонок";
        synchronized (this) {
            JSONObject chat = chatObjects.get(chatId);
            if (chat != null) {
                title = chat.optString("title", title);
                JSONObject type = chat.optJSONObject("type");
                if (type != null && "chatTypePrivate".equals(type.optString("@type"))) {
                    userId = type.optLong("user_id");
                }
            }
        }
        int duration = Math.max(0, content.optInt("duration"));
        String durationText = duration == 0 ? "" : String.format(Locale.getDefault(), "%02d:%02d",
                duration / 60, duration % 60);
        long date = message.optLong("date");
        String dateText = date <= 0 ? "" : new SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.getDefault())
                .format(new Date(date * 1000L));
        String direction = outgoing ? "Исходящий звонок" : "Входящий звонок";
        if (missed && !outgoing) direction = "Пропущенный звонок";
        else if (missed) direction = "Не состоялся";
        return new CallHistoryItem(chatId, message.optLong("id"), userId, title, dateText,
                direction, durationText, reasonText, outgoing, missed,
                content.optBoolean("is_video"));
    }

    public void getContacts() {
        long generation = contactQueryGeneration.incrementAndGet();
        request("getContacts", new JSONObject(), response -> loadContactUsers(response, generation));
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
        long generation = contactQueryGeneration.incrementAndGet();
        request("searchContacts", object("query", clean, "limit", 50),
                response -> loadContactUsers(response, generation));
    }

    private void loadContactUsers(JSONObject response, long generation) {
        if (generation != contactQueryGeneration.get()) return;
        if (!"users".equals(response.optString("@type"))) return;
        JSONArray ids = response.optJSONArray("user_ids");
        if (ids == null) ids = response.optJSONArray("users");
        if (ids == null || ids.length() == 0) {
            visibleContactOrder = Collections.emptyList();
            if (generation == contactQueryGeneration.get()) publishContacts(new ArrayList<>());
            return;
        }
        List<Long> order = new ArrayList<>();
        for (int i = 0; i < ids.length(); i++) {
            long userId = ids.optLong(i);
            if (userId > 0) order.add(userId);
        }
        visibleContactOrder = Collections.unmodifiableList(order);
        AtomicLong remaining = new AtomicLong(order.size());
        for (long userId : order) {
            request("getUser", object("user_id", userId), user -> {
                if ("user".equals(user.optString("@type"))) {
                    UserItem item = userItemFromTdlib(user);
                    contactUserCache.put(userId, item);
                    requestContactAvatarIfNeeded(item);
                }
                if (remaining.decrementAndGet() == 0 && generation == contactQueryGeneration.get()) {
                    publishVisibleContactSnapshot();
                }
            });
        }
    }

    private UserItem userItemFromTdlib(JSONObject user) {
        long userId = user.optLong("id");
        String firstName = user.optString("first_name");
        String lastName = user.optString("last_name");
        String name = (firstName + " " + lastName).trim();
        JSONObject status = user.optJSONObject("status");
        JSONObject profilePhoto = user.optJSONObject("profile_photo");
        JSONObject smallPhoto = profilePhoto == null ? null : profilePhoto.optJSONObject("small");
        JSONObject local = smallPhoto == null ? null : smallPhoto.optJSONObject("local");
        int photoFileId = smallPhoto == null ? 0 : smallPhoto.optInt("id");
        String photoPath = local == null ? "" : local.optString("path");
        return new UserItem(userId, name.isEmpty() ? "Пользователь" : name,
                user.optString("username"), firstName, lastName, user.optString("phone_number"),
                userStatusText(status), status != null && "userStatusOnline".equals(status.optString("@type")),
                photoFileId, photoPath);
    }

    private static String userStatusText(JSONObject status) {
        if (status == null) return "Статус недоступен";
        switch (status.optString("@type")) {
            case "userStatusOnline": return "в сети";
            case "userStatusRecently": return "был(а) недавно";
            case "userStatusLastWeek": return "был(а) на этой неделе";
            case "userStatusLastMonth": return "был(а) в этом месяце";
            case "userStatusOffline":
                long lastSeen = status.optLong("was_online");
                if (lastSeen <= 0) return "был(а) давно";
                return "был(а) " + new SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
                        .format(new Date(lastSeen * 1000L));
            default: return "Статус недоступен";
        }
    }

    private void requestContactAvatarIfNeeded(UserItem user) {
        if (user == null || user.avatarFileId <= 0 || !user.avatarPath.isEmpty()) return;
        if (pendingContactAvatarDownloads.putIfAbsent(user.avatarFileId, user.id) != null) return;
        request("downloadFile", object("file_id", user.avatarFileId, "priority", 16,
                "offset", 0, "limit", 0, "synchronous", false), response -> {
            if ("file".equals(response.optString("@type"))) reportContactAvatarDownloaded(response);
            else if ("error".equals(response.optString("@type"))) {
                pendingContactAvatarDownloads.remove(user.avatarFileId);
            }
        });
    }

    private void reportChatAvatarDownloaded(JSONObject file) {
        int fileId = file.optInt("id");
        Set<Long> chatIds = pendingChatAvatarDownloads.get(fileId);
        if (chatIds == null || chatIds.isEmpty()) return;
        JSONObject local = file.optJSONObject("local");
        if (local == null || !local.optBoolean("is_downloading_completed")) return;
        String path = local.optString("path");
        if (path.isEmpty()) return;
        pendingChatAvatarDownloads.remove(fileId);
        activeChatAvatarDownloads.remove(fileId);
        for (Long chatId : chatIds) {
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onChatAvatarDownloaded(chatId, fileId, path);
            });
        }
    }

    public void requestChatAvatar(long chatId) {
        if (chatId == 0) return;
        JSONObject chat = getChatSnapshot(chatId);
        JSONObject photo = chat == null ? null : chat.optJSONObject("photo");
        JSONObject small = photo == null ? null : photo.optJSONObject("small");
        if (small == null) return;
        int fileId = small.optInt("id");
        if (fileId <= 0) return;
        JSONObject local = small.optJSONObject("local");
        if (local != null && local.optBoolean("is_downloading_completed")) {
            String path = local.optString("path");
            if (!path.isEmpty()) {
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onChatAvatarDownloaded(chatId, fileId, path);
                });
                return;
            }
        }
        Set<Long> waitingChats = pendingChatAvatarDownloads.computeIfAbsent(fileId,
                ignored -> ConcurrentHashMap.newKeySet());
        waitingChats.add(chatId);
        if (!activeChatAvatarDownloads.add(fileId)) return;
        request("downloadFile", object("file_id", fileId, "priority", 8,
                "offset", 0, "limit", 0, "synchronous", false), response -> {
            if ("file".equals(response.optString("@type"))) {
                reportChatAvatarDownloaded(response);
            } else {
                pendingChatAvatarDownloads.remove(fileId);
                activeChatAvatarDownloads.remove(fileId);
            }
        });
    }

    private void reportContactAvatarDownloaded(JSONObject file) {
        int fileId = file.optInt("id");
        Long userId = pendingContactAvatarDownloads.get(fileId);
        if (userId == null) return;
        JSONObject local = file.optJSONObject("local");
        if (local == null || !local.optBoolean("is_downloading_completed")) return;
        String path = local.optString("path");
        if (path.isEmpty()) return;
        pendingContactAvatarDownloads.remove(fileId);
        UserItem user = contactUserCache.get(userId);
        if (user == null || user.avatarFileId != fileId) return;
        UserItem updated = user.withAvatarPath(fileId, path);
        if (updated != user && contactUserCache.replace(userId, user, updated)) {
            publishVisibleContactSnapshot();
        }
    }

    private void publishVisibleContactSnapshot() {
        List<UserItem> snapshot = new ArrayList<>();
        for (Long userId : visibleContactOrder) {
            UserItem item = contactUserCache.get(userId);
            if (item != null) snapshot.add(item);
        }
        publishContacts(snapshot);
    }

    private void publishContacts(List<UserItem> users) {
        List<UserItem> snapshot = new ArrayList<>(users == null ? Collections.emptyList() : users);
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onContactsFound(snapshot);
        });
    }

    public void sendOwnContactToChat(long chatId, long replyToMessageId) {
        if (chatId == 0) return;
        request("getMe", new JSONObject(), user -> {
            if (!"user".equals(user.optString("@type"))) {
                postError("Не удалось получить данные собственного контакта");
                return;
            }
            String phone = user.optString("phone_number");
            if (phone.isEmpty()) {
                postError("Telegram не предоставил номер телефона для отправки");
                return;
            }
            JSONObject contact = object("@type", "contact", "phone_number", phone,
                    "first_name", user.optString("first_name"),
                    "last_name", user.optString("last_name"), "vcard", "",
                    "user_id", user.optLong("id"));
            JSONObject content = object("@type", "inputMessageContact", "contact", contact);
            sendContent(chatId, content, replyToMessageId);
        });
    }

    public void sendContactMessage(long chatId, UserItem user) {
        if (chatId == 0 || user == null || user.id <= 0) return;
        JSONObject contact = object("@type", "contact", "phone_number", user.phoneNumber,
                "first_name", user.firstName, "last_name", user.lastName,
                "vcard", "", "user_id", user.id);
        sendContent(chatId, object("@type", "inputMessageContact", "contact", contact), 0);
    }

    /** Loads profile data for a user from TDLib and returns a safe display model. */
    public void getUserProfile(long userId) {
        if (userId <= 0) return;
        request("getUser", object("user_id", userId), response -> {
            if (!"user".equals(response.optString("@type"))) return;
            UserItem user = userItemFromTdlib(response);
            contactUserCache.put(userId, user);
            requestContactAvatarIfNeeded(user);
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onUserProfile(user);
            });
        });
    }

    /** Loads the commands and optional menu button published by a bot in userFullInfo. */
    public void getBotCommands(long chatId, long botUserId) {
        if (chatId <= 0 || botUserId <= 0) return;
        String requestKey = chatId + ":" + botUserId;
        if (!botCommandRequestsInProgress.add(requestKey)) return;
        request("getUserFullInfo", object("user_id", botUserId), response -> {
            botCommandRequestsInProgress.remove(requestKey);
            if (!"userFullInfo".equals(response.optString("@type"))) return;
            BotCommandsData data = BotCommandsMapper.fromUserFullInfo(botUserId, response);
            main.post(() -> {
                Listener l = listener;
                if (l != null) l.onBotCommands(chatId, botUserId, data);
            });
        });
    }

    /** Loads commands for every bot reported by group/channel full info. */
    public void getChatBotCommands(long chatId) {
        if (chatId <= 0 || !chatBotCommandLoadsInProgress.add(chatId)) return;
        AtomicLong generationCounter = groupBotCommandGenerations.computeIfAbsent(
                chatId, ignored -> new AtomicLong());
        long requestGeneration = generationCounter.incrementAndGet();
        JSONObject chat = getChatSnapshot(chatId);
        JSONObject type = chat == null ? null : chat.optJSONObject("type");
        if (type == null) { chatBotCommandLoadsInProgress.remove(chatId); return; }
        String typeName = type.optString("@type");
        if ("chatTypeBasicGroup".equals(typeName)) {
            long groupId = type.optLong("basic_group_id");
            if (groupId <= 0) { chatBotCommandLoadsInProgress.remove(chatId); return; }
            request("getBasicGroupFullInfo", object("basic_group_id", groupId), response -> {
                chatBotCommandLoadsInProgress.remove(chatId);
                if (generationCounter.get() == requestGeneration) {
                    publishGroupBotCommands(chatId, response, requestGeneration);
                }
            });
        } else if ("chatTypeSupergroup".equals(typeName)) {
            long supergroupId = type.optLong("supergroup_id");
            if (supergroupId <= 0) { chatBotCommandLoadsInProgress.remove(chatId); return; }
            request("getSupergroupFullInfo", object("supergroup_id", supergroupId), response -> {
                chatBotCommandLoadsInProgress.remove(chatId);
                if (generationCounter.get() == requestGeneration) {
                    publishGroupBotCommands(chatId, response, requestGeneration);
                }
            });
        } else {
            chatBotCommandLoadsInProgress.remove(chatId);
        }
    }

    private void publishGroupBotCommands(long chatId, JSONObject fullInfo) {
        AtomicLong generationCounter = groupBotCommandGenerations.computeIfAbsent(
                chatId, ignored -> new AtomicLong());
        long generation = generationCounter.incrementAndGet();
        publishGroupBotCommands(chatId, fullInfo, generation);
    }

    private void publishGroupBotCommands(long chatId, JSONObject fullInfo, long generation) {
        String type = fullInfo == null ? "" : fullInfo.optString("@type");
        if (!"basicGroupFullInfo".equals(type) && !"supergroupFullInfo".equals(type)) return;
        AtomicLong generationCounter = groupBotCommandGenerations.computeIfAbsent(
                chatId, ignored -> new AtomicLong());
        if (generationCounter.get() != generation) return;
        JSONArray botCommands = fullInfo.optJSONArray("bot_commands");
        main.post(() -> {
            Listener l = listener;
            if (l != null) l.onBotCommands(chatId, 0,
                    new BotCommandsData(0, Collections.emptyList(), "", "", ""));
        });
        if (botCommands == null || botCommands.length() == 0) return;
        for (int i = 0; i < botCommands.length(); i++) {
            JSONObject entry = botCommands.optJSONObject(i);
            if (entry == null) continue;
            long botUserId = entry.optLong("bot_user_id");
            if (botUserId <= 0) continue;
            request("getUser", object("user_id", botUserId), user -> {
                String username = "user".equals(user.optString("@type"))
                        ? user.optString("username", "") : "";
                BotCommandsData data = BotCommandsMapper.fromGroupBotCommands(entry, username);
                // In groups, an unqualified /command may be routed to a different bot.
                // Do not expose a suggestion that cannot be addressed unambiguously.
                if (data.commands.isEmpty() || data.commands.get(0).botUsername.isEmpty()) return;
                if (generationCounter.get() != generation) return;
                main.post(() -> {
                    if (generationCounter.get() != generation) return;
                    Listener l = listener;
                    if (l != null) l.onBotCommands(chatId, botUserId, data);
                });
            });
        }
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
        requests.send(clientId, type, params, callback == null ? null : callback::onResult);
    }

    private void handleError(JSONObject error) {
        TdLibErrorMapper.Result mapped = TdLibErrorMapper.map(error);
        if (!mapped.expected && mapped.kind != TdLibErrorMapper.Kind.NONE) {
            postError(mapped.userMessage);
        }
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
        if (pendingFileDownloads.putIfAbsent(fileId, true) != null) return;
        request("downloadFile", object("file_id", fileId, "priority", 16,
                "offset", 0, "limit", 0, "synchronous", false), response -> {
            if ("file".equals(response.optString("@type"))) {
                reportDownloadedFile(response);
            } else if ("error".equals(response.optString("@type"))) {
                pendingFileDownloads.remove(fileId);
                activeFileDownloads.remove(fileId);
                main.post(() -> {
                    Listener l = listener;
                    if (l != null) l.onFileDownloadFailed(fileId);
                });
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
        String type = content.optString("@type", "");
        ServiceMessageDescriptor service = ServiceMessageDescriptor.fromJson(content);
        if (service.recognized) {
            return service.detail.isEmpty() ? service.title : service.title + " · " + service.detail;
        }
        JSONObject formatted = content.optJSONObject("text");
        if (formatted == null) formatted = content.optJSONObject("caption");
        String actualText = formatted == null ? "" : formatted.optString("text", "").trim();
        if (!actualText.isEmpty()) return actualText;

        switch (type) {
            case "messageAnimatedEmoji": {
                String emoji = content.optString("emoji");
                return emoji.isEmpty() ? "Эмодзи" : emoji;
            }
            case "messageRichMessage": return "Расширенное сообщение";
            case "messageContact": {
                JSONObject contact = content.optJSONObject("contact");
                if (contact == null) return "Контакт";
                String name = (contact.optString("first_name") + " "
                        + contact.optString("last_name")).trim();
                String phone = contact.optString("phone_number");
                return name.isEmpty() ? (phone.isEmpty() ? "Контакт" : phone)
                        : (phone.isEmpty() ? name : name + " · " + phone);
            }
            case "messageVenue": {
                JSONObject venue = content.optJSONObject("venue");
                if (venue == null) return "Место";
                String title = venue.optString("title", "Место");
                String address = venue.optString("address");
                return address.isEmpty() ? title : title + " · " + address;
            }
            case "messageLocation": return content.optInt("live_period") > 0
                    ? "Трансляция геопозиции" : "Геопозиция";
            case "messageLiveLocation": return "Трансляция геопозиции";
            case "messagePoll": {
                JSONObject poll = content.optJSONObject("poll");
                JSONObject question = poll == null ? null : poll.optJSONObject("question");
                String value = question == null ? "" : question.optString("text");
                return value.isEmpty() ? "Опрос" : value;
            }
            case "messageDice": {
                JSONObject dice = content.optJSONObject("dice");
                if (dice == null) return "Кубик";
                String emoji = dice.optString("emoji", "🎲");
                int value = dice.optInt("value");
                return value > 0 ? emoji + " " + value : emoji;
            }
            case "messageGame": {
                JSONObject game = content.optJSONObject("game");
                return game == null ? "Игра" : game.optString("title", "Игра");
            }
            case "messageInvoice": {
                JSONObject invoice = content.optJSONObject("invoice");
                return invoice == null ? "Счёт" : invoice.optString("title", "Счёт");
            }
            case "messageStory": return "История";
            case "messagePaidMedia": return "Платный медиаконтент";
            case "messageChecklist": return "Список задач";
            case "messageExpiredPhoto": return "Фото недоступно";
            case "messageExpiredVideo": return "Видео недоступно";
            case "messageExpiredVideoNote": return "Видеосообщение недоступно";
            case "messageExpiredVoiceNote": return "Голосовое сообщение недоступно";
            case "messageChatAddMembers": return "Добавлены участники";
            case "messageChatJoinByLink": return "Вступил(а) по ссылке-приглашению";
            case "messageChatJoinByRequest": return "Заявка на вступление одобрена";
            case "messageChatDeleteMember": return "Участник удалён";
            case "messageChatChangeTitle": return "Название группы изменено";
            case "messageChatChangePhoto": return "Фото группы изменено";
            case "messageChatDeletePhoto": return "Фото группы удалено";
            case "messagePinMessage": return "Сообщение закреплено";
            case "messageScreenshotTaken": return "Сделан снимок экрана";
            case "messageCall": return "Звонок";
            default:
                if (type.contains("Photo")) return "Фото";
                if (type.contains("VideoNote")) return "Видеосообщение";
                if (type.contains("Video")) return "Видео";
                if (type.contains("Document")) return "Файл";
                if (type.contains("VoiceNote") || type.contains("Voice")) return "Голосовое сообщение";
                if (type.contains("Audio")) return "Аудио";
                if (type.contains("Sticker")) return "Стикер";
                if (type.contains("Animation")) return "GIF";
                if (type.contains("Poll")) return "Опрос";
                if (type.contains("Location")) return "Геопозиция";
                if (type.contains("Contact")) return "Контакт";
                if (type.contains("Story")) return "История";
                if (type.startsWith("messageChat")) return "Событие чата";
                return type.isEmpty() ? "" : "Вложение";
        }
    }
    private static String formatTime(long epoch) {
        if (epoch <= 0) return "";
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(epoch * 1000));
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

    private static String safeMessage(Throwable t) { return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage(); }
}
