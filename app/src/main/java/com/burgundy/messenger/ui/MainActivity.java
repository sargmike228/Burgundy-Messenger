package com.burgundy.messenger.ui;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.media.MediaRecorder;
import android.media.MediaPlayer;
import android.os.SystemClock;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.QuoteSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.AlphaAnimation;
import android.webkit.MimeTypeMap;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.CheckBox;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import android.widget.SeekBar;
import android.widget.ScrollView;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;

import com.burgundy.messenger.R;
import com.burgundy.messenger.BurgundyApp;
import com.burgundy.messenger.core.TdLibManager;
import com.burgundy.messenger.data.repository.TdLibMessageRepository;
import com.burgundy.messenger.data.repository.TdLibChatListRepository;
import com.burgundy.messenger.ui.chats.ChatListViewModel;
import com.burgundy.messenger.ui.conversation.ConversationViewModel;
import com.burgundy.messenger.ui.conversation.FailedMessageTextRecoveryPolicy;
import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.ChatDraft;
import com.burgundy.messenger.model.ChatDraftResolver;
import com.burgundy.messenger.model.ChatFolderItem;
import com.burgundy.messenger.model.BotKeyboard;
import com.burgundy.messenger.model.BotCommandsData;
import com.burgundy.messenger.model.BotCommandFilter;
import com.burgundy.messenger.model.ChatMemberItem;
import com.burgundy.messenger.model.MessageItem;
import com.burgundy.messenger.model.MessageContentDescriptor;
import com.burgundy.messenger.ui.conversation.MessageContentRenderer;
import com.burgundy.messenger.ui.conversation.PollPresentation;
import com.burgundy.messenger.ui.conversation.SpoilerStateStore;
import com.burgundy.messenger.ui.conversation.MessageLinkPolicy;
import com.burgundy.messenger.ui.conversation.MediaTimestampPolicy;
import com.burgundy.messenger.model.MessageCapabilities;
import com.burgundy.messenger.model.SessionItem;
import com.burgundy.messenger.model.StickerItem;
import com.burgundy.messenger.model.StoryItem;
import com.burgundy.messenger.model.ForumTopicItem;
import com.burgundy.messenger.model.TextEntity;
import com.burgundy.messenger.model.TextEntityMapper;
import com.burgundy.messenger.model.UserItem;
import com.burgundy.messenger.model.CallHistoryItem;
import com.burgundy.messenger.model.MessageSearchResult;
import com.burgundy.messenger.model.PollVoterItem;
import com.burgundy.messenger.ui.theme.AppearancePreferences;
import com.burgundy.messenger.model.ProfilePhotoItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends AppCompatActivity implements TdLibManager.Listener,
        TdLibManager.InviteLinkListener {
    private static int BG = Color.rgb(17, 16, 18);
    private static int SURFACE = Color.rgb(28, 25, 27);
    private static int SURFACE_2 = Color.rgb(36, 31, 34);
    private static int SURFACE_ELEVATED = Color.rgb(48, 40, 44);
    private static int ACCENT = Color.rgb(135, 48, 77);
    private static int ACCENT_LIGHT = Color.rgb(217, 141, 164);
    private static int OUTGOING = Color.rgb(74, 38, 51);
    private static int INCOMING = Color.rgb(36, 31, 34);
    private static int TEXT = Color.rgb(249, 245, 246);
    private static int MUTED = Color.rgb(169, 158, 163);
    private static int DIVIDER = Color.rgb(58, 50, 54);
    private static int DESTRUCTIVE = Color.rgb(255, 107, 99);
    private static int SUCCESS = Color.rgb(120, 214, 155);
    private static int WARNING = Color.rgb(255, 192, 107);
    private static int BRAND_BURGUNDY = Color.rgb(135, 48, 77);

    private TdLibManager td;
    private ConversationViewModel conversationViewModel;
    private ChatListViewModel chatListViewModel;
    private FrameLayout root;
    private String profileName = "";
    private String profileUsername = "";
    private List<ChatItem> allChats = new ArrayList<>();
    private List<MessageItem> currentMessages = new ArrayList<>();
    private ChatItem currentChat;
    private int currentForumTopicId;
    private String currentForumTopicName = "";
    private RecyclerView chatList;
    private ChatAdapter chatAdapter;
    private TextView emptyChats;
    private TextView chatCount;
    private int selectedChatFilter;
    private RecyclerView messageList;
    private LinearLayoutManager messageLayoutManager;
    private MessageAdapter messageAdapter;
    private EditText messageInput;
    private EditText loginInput;
    private ActivityResultLauncher<String[]> attachmentPicker;
    private ActivityResultLauncher<String> profilePhotoPicker;
    private ActivityResultLauncher<String> saveFilePicker;
    private ActivityResultLauncher<String> storyPicker;
    private ActivityResultLauncher<String> locationPermission;
    private ActivityResultLauncher<String> cameraPermission;
    private ActivityResultLauncher<Uri> videoCapture;
    private Uri pendingVideoNoteUri;
    private File pendingSaveFile;
    private ActivityResultLauncher<String> microphonePermission;
    private ActivityResultLauncher<String> notificationPermission;
    private boolean loadingOlderMessages;
    private boolean choosingContactToSend;
    private long contactTargetChatId;
    private boolean choosingGroupMembers;
    private String pendingGroupTitle = "";
    private boolean choosingChatMembers;
    private long pendingMembersChatId;
    private long replyToMessageId;
    private TextView replyBanner;
    private LinearLayout replyKeyboardPanel;
    private BotKeyboard activeReplyKeyboard = BotKeyboard.empty();
    private List<BotCommandsData.Command> activeBotCommands = new ArrayList<>();
    private final Map<Long, BotCommandsData> activeBotCommandsByUser = new LinkedHashMap<>();
    private long activeBotCommandsChatId;
    private long activeBotCommandsUserId;
    private String activeBotMenuButtonType = "";
    private String activeBotMenuButtonText = "";
    private String activeBotMenuButtonUrl = "";
    private ImageView botCommandMenuButton;
    private LinearLayout botCommandSuggestionsPanel;
    private TextView activeChatStatus;
    private TextView activeChatTitle;
    private MaterialButton activeChatSendButton;
    private boolean activeForumTopicClosed;
    private Runnable profileReturnAction;
    private FrameLayout activeChatAvatarFrame;
    private ImageView activeChatAvatarPhoto;
    private TextView activeChatAvatarInitials;
    private long activeChatAvatarChatId;
    private int activeChatAvatarFileId;
    private String currentChatPresence = "";
    private ImageView profileAvatarImage;
    private TextView profileAvatarInitials;
    private TextView viewedUserBio;
    private static final class ProfilePhotoHistoryState {
        final ArrayList<ProfilePhotoItem> photos = new ArrayList<>();
        int totalCount;
        boolean hasMore;
        boolean loading;
    }
    private final Map<Long, ProfilePhotoHistoryState> profilePhotoHistories = new HashMap<>();
    private final Map<Integer, String> profilePhotoDownloadedPaths = new HashMap<>();
    private final Set<Integer> pendingProfilePhotoDownloads = new HashSet<>();
    private final Map<Long, Integer> profilePhotoLastViewed = new HashMap<>();
    private ProfilePhotoGalleryDialog profilePhotoGallery;
    private long profilePhotoGalleryUserId;
    private long viewedUserId;
    private long pendingUserProfileId;
    private long pendingUserProfileChatId;
    private int pendingUserProfileForumTopicId;
    private String pendingUserProfileForumTopicName = "";
    private boolean pendingUserProfileForumTopicClosed;
    private RecyclerView contactsList;
    private ContactsAdapter contactsAdapter;
    private TextView contactsEmpty;
    private String contactsSearchQuery = "";
    private RecyclerView callsList;
    private CallsAdapter callsAdapter;
    private TextView callsEmpty;
    private boolean callsMissedOnly;
    private RecyclerView messageSearchList;
    private MessageSearchAdapter messageSearchAdapter;
    private TextView messageSearchEmpty;
    private String activeMessageSearchQuery = "";
    private final Handler messageSearchHandler = new Handler(Looper.getMainLooper());
    private Runnable messageSearchRunnable;
    private final Handler draftUpdateHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingDraftUpdate;
    private long pendingDraftChatId;
    private int pendingDraftForumTopicId;
    private long pendingDraftReplyToMessageId;
    private String pendingDraftText = "";
    private long pendingSearchJumpMessageId;
    private long pendingSearchJumpChatId;
    private long pendingLocationChatId;
    private long pendingLocationReplyToMessageId;
    private android.location.LocationManager pendingLocationManager;
    private android.location.LocationListener pendingLocationListener;
    private final Handler locationHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingLocationTimeout;
    private long locationRequestGeneration;
    private final Handler contactsSearchHandler = new Handler();
    private Runnable contactsSearchRunnable;
    private final ExecutorService avatarExecutor = Executors.newFixedThreadPool(2);
    private final ExecutorService attachmentIoExecutor = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> avatarBitmapCache = new LruCache<String, Bitmap>(12 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final LruCache<String, Bitmap> mediaThumbnailCache = new LruCache<String, Bitmap>(3 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };
    private final Map<Integer, String> chatAvatarPaths = new HashMap<>();
    private final Set<String> serviceMessageLookupsInFlight = new HashSet<>();
    private Runnable clearChatAction;
    private long lastTypingActionAt;
    private MediaRecorder voiceRecorder;
    private MediaPlayer activeMediaPlayer;
    private android.app.Dialog activeMediaDialog;
    private Runnable audioProgressUpdate;
    private File voiceFile;
    private long voiceStartedAt;
    private final Handler resendHandler = new Handler();
    private final Handler chatActionHandler = new Handler();
    private final Handler audioProgressHandler = new Handler();
    private final Set<Integer> pendingImageViewerFiles = new HashSet<>();
    private final Map<Integer, String> mediaDownloadProgress = new HashMap<>();
    private final Map<String, Boolean> checklistPermissionCache = new HashMap<>();
    private final Set<String> checklistPermissionRequests = new HashSet<>();
    private final Set<String> checklistMutationsInFlight = new HashSet<>();
    private final Map<String, Set<Integer>> pendingPollSelections = new HashMap<>();
    private final Set<String> pollSubmissionsInFlight = new HashSet<>();
    private final Set<String> pollSelectionsAwaitingServerUpdate = new HashSet<>();
    private final Map<String, Boolean> pollStopPermissionCache = new HashMap<>();
    private final SpoilerStateStore spoilerStateStore = new SpoilerStateStore();
    private final Set<String> pollStopPermissionRequests = new HashSet<>();
    private final Set<String> pollStopsInFlight = new HashSet<>();
    private final Set<Integer> pendingVideoViewerFiles = new HashSet<>();
    private final Set<Integer> pendingAudioViewerFiles = new HashSet<>();
    private final Map<Integer, Integer> pendingVideoSeekMillis = new HashMap<>();
    private final Map<Integer, Integer> pendingAudioSeekMillis = new HashMap<>();
    private final Map<String, WeakReference<View>> pendingBotCallbackViews = new LinkedHashMap<>();
    private final Set<String> inFlightBotCallbacks = new HashSet<>();
    private List<ChatFolderItem> chatFolders = new ArrayList<>();
    private int activeServerFolderId = -1;
    private int serverMainChatListPosition;
    private boolean serverChatFolderTagsEnabled;
    private boolean legacyFolderMigrationStarted;
    private String pendingSharedText;
    private Uri pendingSharedUri;
    private Uri pendingStoryUri;
    private TdLibManager.AuthStep authStep = TdLibManager.AuthStep.CONNECTING;
    private String currentScreen = "loading";
    private long restoredChatId;
    private int restoredForumTopicId;
    private String restoredForumTopicName = "";
    private String restoredForumTopicDraftText = "";
    private long restoredForumTopicDraftReplyToMessageId;
    private long restoredForumTopicDraftDate;
    private boolean suppressDraftTextWatcher;
    private long restoredReplyToId;
    private int restoredMessagePosition = -1;
    private int restoredMessageOffset;
    private boolean restoreScrollPending;

    private void resolvePalette() {
        BG = ContextCompat.getColor(this, R.color.burgundy_bg);
        SURFACE = ContextCompat.getColor(this, R.color.burgundy_surface);
        SURFACE_2 = ContextCompat.getColor(this, R.color.burgundy_surface_2);
        SURFACE_ELEVATED = ContextCompat.getColor(this, R.color.burgundy_surface_elevated);
        ACCENT = ContextCompat.getColor(this, R.color.burgundy_primary);
        ACCENT_LIGHT = ContextCompat.getColor(this, R.color.burgundy_primary_light);
        OUTGOING = ContextCompat.getColor(this, R.color.burgundy_outgoing);
        INCOMING = ContextCompat.getColor(this, R.color.burgundy_incoming);
        TEXT = ContextCompat.getColor(this, R.color.burgundy_text);
        MUTED = ContextCompat.getColor(this, R.color.burgundy_muted);
        DIVIDER = ContextCompat.getColor(this, R.color.burgundy_divider);
        DESTRUCTIVE = ContextCompat.getColor(this, R.color.burgundy_destructive);
        SUCCESS = ContextCompat.getColor(this, R.color.burgundy_success);
        WARNING = ContextCompat.getColor(this, R.color.burgundy_warning);
        BRAND_BURGUNDY = ContextCompat.getColor(this, R.color.burgundy_brand);
    }

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        resolvePalette();
        if (state != null) {
            restoredChatId = state.getLong("burgundy.chat_id", 0);
            restoredForumTopicId = state.getInt("burgundy.forum_topic_id", 0);
            restoredForumTopicName = state.getString("burgundy.forum_topic_name", "");
            restoredForumTopicDraftText = state.getString("burgundy.forum_topic_draft_text", "");
            restoredForumTopicDraftReplyToMessageId = state.getLong("burgundy.forum_topic_draft_reply", 0);
            restoredForumTopicDraftDate = state.getLong("burgundy.forum_topic_draft_date", 0);
            restoredReplyToId = state.getLong("burgundy.reply_to_id", 0);
            restoredMessagePosition = state.getInt("burgundy.message_position", -1);
            restoredMessageOffset = state.getInt("burgundy.message_offset", 0);
            restoreScrollPending = restoredChatId != 0 && restoredMessagePosition >= 0;
        }
        attachmentPicker = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::sendAttachment);
        profilePhotoPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::setProfilePhoto);
        saveFilePicker = registerForActivityResult(new ActivityResultContracts.CreateDocument("*/*"),
                this::saveDownloadedFile);
        storyPicker = registerForActivityResult(new ActivityResultContracts.GetContent(),
                this::prepareStoryPublish);
        locationPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            boolean coarseGranted = ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            if (granted || coarseGranted) {
                sendCurrentLocation();
            } else {
                pendingLocationChatId = 0;
                pendingLocationReplyToMessageId = 0;
                Toast.makeText(this, "Для отправки геопозиции разрешите доступ к местоположению",
                        Toast.LENGTH_LONG).show();
            }
        });
        cameraPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) startVideoCapture();
            else Toast.makeText(this, "Для записи короткого видео разрешите доступ к камере",
                    Toast.LENGTH_LONG).show();
        });
        videoCapture = registerForActivityResult(new ActivityResultContracts.CaptureVideo(), captured -> {
            Uri uri = pendingVideoNoteUri;
            pendingVideoNoteUri = null;
            if (!Boolean.TRUE.equals(captured) || uri == null || currentChat == null) return;
            try {
                File dir = new File(getCacheDir(), "video-notes");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create video cache");
                File copy = File.createTempFile("video-", ".mp4", dir);
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(copy)) {
                    if (input == null) throw new IOException("Could not open captured video");
                    byte[] buffer = new byte[16 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                showMediaCaptionDialog(currentChat.id, copy, true);
            } catch (Exception error) {
                android.util.Log.e("Burgundy", "Could not prepare captured video", error);
                Toast.makeText(this, "Не удалось подготовить видео", Toast.LENGTH_LONG).show();
            }
        });
        microphonePermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) startVoiceRecording();
            else Toast.makeText(this, "Для записи голоса разрешите доступ к микрофону", Toast.LENGTH_LONG).show();
        });
        notificationPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (!granted) Toast.makeText(this, "Уведомления отключены системной настройкой", Toast.LENGTH_SHORT).show();
        });
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        boolean darkTheme = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int systemBarFlags = darkTheme ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(systemBarFlags);
        conversationViewModel = new ViewModelProvider(this).get(ConversationViewModel.class);
        conversationViewModel.state().observe(this, stateSnapshot -> {
            if (stateSnapshot == null || currentChat == null || currentChat.id != stateSnapshot.chatId
                    || currentForumTopicId != stateSnapshot.forumTopicId) return;
            boolean contentChanged = currentMessages.size() != stateSnapshot.messages.size();
            if (!contentChanged) {
                for (int i = 0; i < currentMessages.size(); i++) {
                    if (currentMessages.get(i) != stateSnapshot.messages.get(i)) {
                        contentChanged = true;
                        break;
                    }
                }
            }
            if (contentChanged) {
                currentMessages = new ArrayList<>(stateSnapshot.messages);
                if (messageAdapter != null) messageAdapter.setItems(currentMessages);
            }
        });
        td = TdLibManager.get(this);
        conversationViewModel.attachRepository(new TdLibMessageRepository(td));
        chatListViewModel = new ViewModelProvider(this).get(ChatListViewModel.class);
        chatListViewModel.attachRepository(new TdLibChatListRepository(td));
        chatListViewModel.state().observe(this, listState -> {
            if (listState == null) return;
            allChats = new ArrayList<>(listState.allChats);
            selectedChatFilter = listState.selectedFilter;
            activeServerFolderId = listState.activeFolderId;
            if (chatAdapter != null) {
                chatAdapter.setItems(listState.visibleChats);
                if (chatCount != null) chatCount.setText(String.valueOf(chatAdapter.getItemCount()));
                if (emptyChats != null) {
                    emptyChats.setText(chatAdapter.getItemCount() == 0 && !allChats.isEmpty()
                            ? "Ничего не найдено" : "Здесь пока тихо\nНайдите собеседника по имени пользователя");
                    emptyChats.setVisibility(chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                }
            }
        });
        td.setListener(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);
        showLoading();
        td.start();
    }

    @Override protected void onSaveInstanceState(Bundle outState) {
        if (currentChat != null) {
            outState.putLong("burgundy.chat_id", currentChat.id);
            outState.putInt("burgundy.forum_topic_id", currentForumTopicId);
            outState.putString("burgundy.forum_topic_name", currentForumTopicName);
            if (messageInput != null) {
                String composerDraft = messageInput.getText().toString();
                outState.putString("burgundy.forum_topic_draft_text", composerDraft);
                persistLocalChatDraft(currentChat.id, currentForumTopicId, composerDraft, replyToMessageId);
            }
            outState.putLong("burgundy.forum_topic_draft_reply", replyToMessageId);
            outState.putLong("burgundy.forum_topic_draft_date", System.currentTimeMillis() / 1000L);
            outState.putLong("burgundy.reply_to_id", replyToMessageId);
            if (messageLayoutManager != null) {
                outState.putInt("burgundy.message_position",
                        messageLayoutManager.findFirstVisibleItemPosition());
                View anchor = messageLayoutManager.findViewByPosition(
                        messageLayoutManager.findFirstVisibleItemPosition());
                outState.putInt("burgundy.message_offset", anchor == null ? 0 : anchor.getTop());
                if (conversationViewModel != null) {
                    conversationViewModel.saveScrollAnchor(currentChat.id,
                            messageLayoutManager.findFirstVisibleItemPosition(), anchor == null ? 0 : anchor.getTop());
                }
            }
        }
        if (currentChat == null && restoredForumTopicId > 0) {
            outState.putInt("burgundy.forum_topic_id", restoredForumTopicId);
            outState.putString("burgundy.forum_topic_name", restoredForumTopicName);
            outState.putString("burgundy.forum_topic_draft_text", restoredForumTopicDraftText);
            outState.putLong("burgundy.forum_topic_draft_reply", restoredForumTopicDraftReplyToMessageId);
            outState.putLong("burgundy.forum_topic_draft_date", restoredForumTopicDraftDate);
        }
        super.onSaveInstanceState(outState);
    }

    @Override protected void onResume() {
        super.onResume();
        td.setListener(this);
        if ("calls".equals(currentScreen)) td.loadCallHistory(callsMissedOnly);
        if ("global_search".equals(currentScreen) && !activeMessageSearchQuery.isEmpty()) {
            td.searchMessages(activeMessageSearchQuery);
        }
    }

    @Override protected void onPause() {
        flushPendingDraftUpdate();
        td.closeCallHistory();
        td.closeMessageSearch();
        if (messageSearchRunnable != null) messageSearchHandler.removeCallbacks(messageSearchRunnable);
        cancelPendingLocationRequest(pendingLocationListener != null);
        if (voiceRecorder != null) stopVoiceRecording(false);
        if (currentChat != null) conversationViewModel.cancelTyping(currentChat.id);
        if (activeMediaDialog != null) activeMediaDialog.dismiss();
        super.onPause();
    }

    @Override protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (authStep == TdLibManager.AuthStep.READY) {
            handleOpenChatIntent();
            handleSharedIntent();
            handleDeepLinkIntent();
        }
    }

    @Override protected void onDestroy() {
        topicDialogDismiss();
        flushPendingDraftUpdate();
        draftUpdateHandler.removeCallbacksAndMessages(null);
        if (td != null) {
            td.clearListener(this);
            if (isFinishing() && currentChat != null) {
                conversationViewModel.closeRemoteChat(currentChat.id, currentForumTopicId);
            }
        }
        resendHandler.removeCallbacksAndMessages(null);
        contactsSearchHandler.removeCallbacksAndMessages(null);
        serviceMessageLookupsInFlight.clear();
        avatarExecutor.shutdownNow();
        attachmentIoExecutor.shutdownNow();
        chatActionHandler.removeCallbacksAndMessages(null);
        audioProgressHandler.removeCallbacksAndMessages(null);
        if (activeMediaDialog != null) {
            activeMediaDialog.dismiss();
            activeMediaDialog = null;
        }
        if (activeMediaPlayer != null) {
            try { activeMediaPlayer.stop(); } catch (IllegalStateException ignored) {}
            activeMediaPlayer.release();
            activeMediaPlayer = null;
        }
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if ("global_search".equals(currentScreen)) {
            td.closeMessageSearch();
            showHome();
            return;
        }
        if ("user_profile".equals(currentScreen)) {
            Runnable back = profileReturnAction;
            profileReturnAction = null;
            if (back != null) back.run();
            else showContacts();
            return;
        }
        if (currentChat != null) {
            flushPendingDraftUpdate();
            long chatId = currentChat.id;
            int topicId = currentForumTopicId;
            currentChat = null;
            currentForumTopicId = 0;
            currentForumTopicName = "";
            activeChatAvatarFrame = null;
            activeChatAvatarPhoto = null;
            activeChatAvatarInitials = null;
            activeChatAvatarChatId = 0;
            activeChatAvatarFileId = 0;
            loadingOlderMessages = false;
            conversationViewModel.closeRemoteChat(chatId, topicId);
            showHome();
            return;
        }
        if ("search".equals(currentScreen) || "profile".equals(currentScreen) ||
                "contacts".equals(currentScreen)) {
            showHome();
            return;
        }
        super.onBackPressed();
    }

    @Override public void onAuthStep(TdLibManager.AuthStep step, String detail) {
        authStep = step;
        if (step == TdLibManager.AuthStep.READY) {
            if ("loading".equals(currentScreen) || "auth".equals(currentScreen)) showHome();
            boolean hasIncomingTarget = getIntent() != null &&
                    (getIntent().hasExtra(BurgundyApp.EXTRA_OPEN_CHAT_ID) ||
                            getIntent().getAction() != null &&
                                    (android.content.Intent.ACTION_SEND.equals(getIntent().getAction()) ||
                                            android.content.Intent.ACTION_VIEW.equals(getIntent().getAction())));
            handleOpenChatIntent();
            handleSharedIntent();
            handleDeepLinkIntent();
            if (!hasIncomingTarget && restoredChatId != 0) {
                long chatId = restoredChatId;
                restoredChatId = 0;
                td.openChatById(chatId);
            }
            requestNotificationPermissionIfNeeded();
        }
        else if (step == TdLibManager.AuthStep.CONNECTING) showLoading();
        else showAuth(step, detail);
    }

    @Override public void onAuthError(String message) {
        choosingContactToSend = false;
        choosingGroupMembers = false;
        pendingGroupTitle = "";
        choosingChatMembers = false;
        pendingMembersChatId = 0;
        if (message != null && !message.trim().isEmpty()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override public void onChats(List<ChatItem> chats) {
        allChats = new ArrayList<>(chats);
        if (currentChat != null) {
            for (ChatItem updated : allChats) {
                if (updated.id == currentChat.id) {
                    int previousAvatarFileId = currentChat.avatarFileId;
                    currentChat = updated;
                    if (activeChatStatus != null && clearChatAction == null) {
                        activeChatStatus.setText(chatSubtitle(updated));
                    }
                    if (previousAvatarFileId != updated.avatarFileId) {
                        bindActiveChatAvatar(updated);
                    }
                    break;
                }
            }
        }
        if (chatListViewModel != null) chatListViewModel.updateChats(allChats);
    }

    @Override public void onChatFolders(List<ChatFolderItem> folders) {
        onChatFolders(folders, serverMainChatListPosition, serverChatFolderTagsEnabled);
    }

    @Override public void onChatFolders(List<ChatFolderItem> folders, int mainChatListPosition,
                                        boolean tagsEnabled) {
        int normalizedMainPosition = Math.max(0, mainChatListPosition);
        boolean listLayoutChanged = serverMainChatListPosition != normalizedMainPosition
                || serverChatFolderTagsEnabled != tagsEnabled;
        serverMainChatListPosition = normalizedMainPosition;
        serverChatFolderTagsEnabled = tagsEnabled;
        List<ChatFolderItem> next = folders == null ? new ArrayList<>() : new ArrayList<>(folders);
        boolean visibleStructureChanged = listLayoutChanged || chatFolders.size() != next.size();
        if (!visibleStructureChanged) {
            for (int i = 0; i < next.size(); i++) {
                ChatFolderItem old = chatFolders.get(i);
                ChatFolderItem value = next.get(i);
                if (old.id != value.id || !old.name.equals(value.name)) {
                    visibleStructureChanged = true;
                    break;
                }
            }
        }
        chatFolders = next;
        if (activeServerFolderId > 0) {
            boolean activeFolderExists = false;
            for (ChatFolderItem folder : chatFolders) {
                if (folder.id == activeServerFolderId) { activeFolderExists = true; break; }
            }
            if (!activeFolderExists) {
                activeServerFolderId = -1;
                selectedChatFilter = 0;
                visibleStructureChanged = true;
            }
        }
        if (visibleStructureChanged && "home".equals(currentScreen)) showHome();
        migrateLegacyFoldersToServer();
    }

    @Override public void onMessages(long chatId, List<MessageItem> messages) {
        if (currentChat != null && currentChat.id == chatId && messageAdapter != null) {
            boolean nearBottom = currentMessages.isEmpty() ||
                    messageLayoutManager.findLastVisibleItemPosition() >= currentMessages.size() - 3;
            int firstVisible = messageLayoutManager.findFirstVisibleItemPosition();
            long anchorId = firstVisible >= 0 && firstVisible < currentMessages.size()
                    ? currentMessages.get(firstVisible).id : 0;
            View anchorView = messageLayoutManager.findViewByPosition(firstVisible);
            int anchorOffset = anchorView == null ? 0 : anchorView.getTop();
            ConversationViewModel.State mergedState = conversationViewModel.mergeLatest(chatId, messages);
            currentMessages = new ArrayList<>(mergedState.messages);
            BotKeyboard restoredReplyKeyboard = BotKeyboard.empty();
            for (int i = currentMessages.size() - 1; i >= 0; i--) {
                BotKeyboard candidate = currentMessages.get(i).botKeyboard;
                if (candidate != null && (candidate.kind == BotKeyboard.Kind.REPLY ||
                        candidate.kind == BotKeyboard.Kind.FORCE_REPLY ||
                        candidate.kind == BotKeyboard.Kind.REMOVE)) {
                    restoredReplyKeyboard = candidate;
                    break;
                }
            }
            if (restoredReplyKeyboard.kind != activeReplyKeyboard.kind ||
                    restoredReplyKeyboard.sourceMessageId != activeReplyKeyboard.sourceMessageId) {
                activeReplyKeyboard = restoredReplyKeyboard;
                renderReplyKeyboard();
            }
            if (pendingSearchJumpMessageId != 0 && currentChat != null
                    && currentChat.id == pendingSearchJumpChatId) {
                boolean foundTarget = false;
                for (int i = 0; i < currentMessages.size(); i++) {
                    if (currentMessages.get(i).id == pendingSearchJumpMessageId) {
                        messageLayoutManager.scrollToPositionWithOffset(i, dp(12));
                        foundTarget = true;
                        break;
                    }
                }
                if (foundTarget) {
                    pendingSearchJumpMessageId = 0;
                    pendingSearchJumpChatId = 0;
                }
            } else if (restoreScrollPending && restoredMessagePosition >= 0 && !currentMessages.isEmpty()) {
                messageLayoutManager.scrollToPositionWithOffset(
                        Math.min(restoredMessagePosition, currentMessages.size() - 1), restoredMessageOffset);
                restoreScrollPending = false;
                restoredMessagePosition = -1;
            } else if (nearBottom) {
                messageList.scrollToPosition(Math.max(0, messageAdapter.getItemCount() - 1));
            } else if (anchorId != 0) {
                for (int i = 0; i < currentMessages.size(); i++) {
                    if (currentMessages.get(i).id == anchorId) {
                        messageLayoutManager.scrollToPositionWithOffset(i, anchorOffset);
                        break;
                    }
                }
            }
        }
    }

    @Override public void onOlderMessages(long chatId, List<MessageItem> messages) {
        loadingOlderMessages = false;
        if (conversationViewModel != null) conversationViewModel.setLoadingOlder(chatId, false);
        if (currentChat == null || currentChat.id != chatId || messages.isEmpty()) return;
        int firstVisible = messageLayoutManager.findFirstVisibleItemPosition();
        View firstView = messageLayoutManager.findViewByPosition(firstVisible);
        int firstOffset = firstView == null ? 0 : firstView.getTop();
        int oldCount = currentMessages.size();
        ConversationViewModel.State mergedState = conversationViewModel.prependOlder(chatId, messages);
        currentMessages = new ArrayList<>(mergedState.messages);
        int addedCount = Math.max(0, currentMessages.size() - oldCount);
        if (addedCount == 0) return;
        messageLayoutManager.scrollToPositionWithOffset(firstVisible + addedCount, firstOffset);
    }

    @Override public void onMessagesDeleted(long chatId, List<Long> messageIds) {
        if (messageIds != null) for (Long messageId : messageIds) {
            if (messageId != null) spoilerStateStore.removeMessage(chatId, messageId);
        }
        if (currentChat == null || currentChat.id != chatId || messageAdapter == null) return;
        ConversationViewModel.State next = conversationViewModel.remove(chatId, messageIds);
        currentMessages = new ArrayList<>(next.messages);
    }

    @Override public void onProfile(String name, String username) {
        profileName = name == null ? "" : name;
        profileUsername = username == null ? "" : username;
    }

    @Override public void onBotReplyKeyboard(long chatId, BotKeyboard keyboard) {
        if (currentChat == null || currentChat.id != chatId) return;
        activeReplyKeyboard = keyboard == null ? BotKeyboard.empty() : keyboard;
        renderReplyKeyboard();
        if (activeReplyKeyboard.kind == BotKeyboard.Kind.FORCE_REPLY) {
            replyToMessageId = activeReplyKeyboard.sourceMessageId;
            if (messageInput != null && currentChat != null) {
                persistLocalChatDraft(currentChat.id, currentForumTopicId,
                        messageInput.getText().toString(), replyToMessageId);
            }
            if (replyBanner != null) {
                replyBanner.setText("Ответ на сообщение бота");
                replyBanner.setVisibility(View.VISIBLE);
            }
            if (messageInput != null) {
                if (!activeReplyKeyboard.inputFieldPlaceholder.isEmpty()) {
                    messageInput.setHint(activeReplyKeyboard.inputFieldPlaceholder);
                }
                messageInput.requestFocus();
            }
        } else if (messageInput != null) {
            messageInput.setHint(activeReplyKeyboard.inputFieldPlaceholder.isEmpty()
                    ? "Сообщение" : activeReplyKeyboard.inputFieldPlaceholder);
        }
    }

    @Override public void onNewMessage(long chatId, MessageItem message) {
        if (currentChat == null || currentChat.id != chatId || message == null || messageAdapter == null
                || (currentForumTopicId > 0 && message.forumTopicId != currentForumTopicId)) return;
        boolean wasAtBottom = currentMessages.isEmpty() ||
                messageLayoutManager.findLastVisibleItemPosition() >= currentMessages.size() - 3;
        ConversationViewModel.State next = conversationViewModel.upsert(chatId, message);
        currentMessages = new ArrayList<>(next.messages);
        if (wasAtBottom) messageList.scrollToPosition(currentMessages.size() - 1);
    }

    @Override public void onChatReadOutbox(long chatId, long lastReadOutboxMessageId) {
        if (currentChat == null || currentChat.id != chatId || messageAdapter == null) return;
        boolean changed = false;
        for (int i = 0; i < currentMessages.size(); i++) {
            MessageItem message = currentMessages.get(i);
            if (message.outgoing && message.id > 0 && message.id <= lastReadOutboxMessageId
                    && ("sent".equals(message.deliveryState) || "read".equals(message.deliveryState))) {
                if (!"read".equals(message.deliveryState)) {
                    currentMessages.set(i, message.withDeliveryState("read"));
                    changed = true;
                }
            }
        }
        if (changed) {
            ConversationViewModel.State next = conversationViewModel.replaceMessages(chatId, currentMessages);
            currentMessages = new ArrayList<>(next.messages);
        }
    }

    @Override public void onMessageUpdated(long chatId, MessageItem message) {
        if (message == null) return;
        String pollKey = checklistKey(chatId, message.id);
        if (pollSelectionsAwaitingServerUpdate.contains(pollKey)) {
            Set<Integer> pending = pendingPollSelections.get(pollKey);
            Set<Integer> confirmed = PollPresentation.initialSelection(message);
            if (pending == null || pending.equals(confirmed)) {
                pendingPollSelections.remove(pollKey);
                pollSelectionsAwaitingServerUpdate.remove(pollKey);
            }
        }
        if (currentChat == null || currentChat.id != chatId || messageAdapter == null
                || (currentForumTopicId > 0 && message.forumTopicId != currentForumTopicId)) return;
        MessageItem previous = findCurrentMessage(message.id);
        boolean restoreFailedText = messageInput != null &&
                FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(message.outgoing,
                        previous == null ? "" : previous.deliveryState, message.deliveryState,
                        messageInput.length() == 0, message.text);
        if (previous != null && !sameSpoilerContent(previous, message)) {
            // An edited message must not inherit reveal state from its former text/media.
            spoilerStateStore.removeMessage(chatId, message.id);
        }
        if (message.contentDescriptor != null && "checklist".equals(message.contentDescriptor.kind)) {
            checklistPermissionCache.remove(checklistKey(chatId, message.id));
        }
        ConversationViewModel.State next = conversationViewModel.updateExisting(chatId, message);
        if (next != null) currentMessages = new ArrayList<>(next.messages);
        if (restoreFailedText) {
            messageInput.setText(message.text);
            messageInput.setSelection(messageInput.length());
        }
    }

    private MessageItem findCurrentMessage(long messageId) {
        for (MessageItem current : currentMessages) {
            if (current.id == messageId) return current;
        }
        return null;
    }

    private boolean sameSpoilerContent(MessageItem first, MessageItem second) {
        if (first == null || second == null) return false;
        if (!java.util.Objects.equals(first.text, second.text)
                || !java.util.Objects.equals(first.contentType, second.contentType)
                || first.textEntities.size() != second.textEntities.size()) return false;
        for (int i = 0; i < first.textEntities.size(); i++) {
            TextEntity a = first.textEntities.get(i);
            TextEntity b = second.textEntities.get(i);
            if (a.offset != b.offset || a.length != b.length
                    || !java.util.Objects.equals(a.type, b.type)
                    || !java.util.Objects.equals(a.argument, b.argument)) return false;
        }
        String firstDescriptor = first.contentDescriptor == null ? ""
                : first.contentDescriptor.signature();
        String secondDescriptor = second.contentDescriptor == null ? ""
                : second.contentDescriptor.signature();
        return java.util.Objects.equals(firstDescriptor, secondDescriptor);
    }

    @Override public void onBotCommands(long chatId, long botUserId, BotCommandsData commands) {
        if (currentChat == null || currentChat.id != chatId || commands == null
                || commands.botUserId != botUserId) return;
        if (currentChat.userId > 0 && currentChat.userId != botUserId) return;
        activeBotCommandsChatId = chatId;
        if (currentChat.userId > 0) {
            activeBotCommandsUserId = botUserId;
            activeBotCommandsByUser.clear();
            activeBotCommandsByUser.put(botUserId, commands);
            activeBotCommands = new ArrayList<>(commands.commands);
            activeBotMenuButtonType = commands.menuButtonType;
            activeBotMenuButtonText = commands.menuButtonText;
            activeBotMenuButtonUrl = commands.menuButtonUrl;
        } else {
            if (botUserId == 0) activeBotCommandsByUser.clear();
            else activeBotCommandsByUser.put(botUserId, commands);
            activeBotCommands = new ArrayList<>();
            List<Long> botIds = new ArrayList<>(activeBotCommandsByUser.keySet());
            Collections.sort(botIds);
            for (Long id : botIds) activeBotCommands.addAll(activeBotCommandsByUser.get(id).commands);
            activeBotMenuButtonType = "";
            activeBotMenuButtonText = "";
            activeBotMenuButtonUrl = "";
        }
        updateBotCommandMenuButton();
        if (messageInput != null) updateBotCommandSuggestions(messageInput.getText().toString());
    }

    @Override public void onBotCallbackFinished(String token) {
        WeakReference<View> reference = pendingBotCallbackViews.remove(token);
        View button = reference == null ? null : reference.get();
        if (button != null && token.equals(button.getTag())) {
            button.setEnabled(true);
            button.setTag(null);
        }
        inFlightBotCallbacks.remove(token);
    }

    @Override public void onBotCallbackAnswer(String text, boolean showAlert) {
        if (text == null || text.trim().isEmpty()) return;
        if (showAlert) {
            new AlertDialog.Builder(this).setMessage(text)
                    .setPositiveButton("ОК", null).show();
        } else {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
        }
    }

    private void updateBotCommandMenuButton() {
        if (botCommandMenuButton == null) return;
        boolean current = currentChat != null && currentChat.id == activeBotCommandsChatId
                && currentChat.userId == activeBotCommandsUserId;
        boolean personalBot = currentChat != null && currentChat.userId > 0;
        // A custom menu button launches a Mini App. Until openWebApp/WebView are
        // integrated, do not expose a misleading tappable menu shortcut.
        boolean visible = current && personalBot && !activeBotCommands.isEmpty()
                && !"botMenuButton".equals(activeBotMenuButtonType);
        botCommandMenuButton.setVisibility(visible ? View.VISIBLE : View.GONE);
        botCommandMenuButton.setContentDescription(!activeBotMenuButtonUrl.isEmpty()
                ? (activeBotMenuButtonText.isEmpty() ? "Приложение бота" : activeBotMenuButtonText)
                : "Команды бота");
    }

    private void updateBotCommandSuggestions(String input) {
        if (botCommandSuggestionsPanel == null) return;
        botCommandSuggestionsPanel.removeAllViews();
        if (currentChat == null || currentChat.id != activeBotCommandsChatId
                || currentChat.userId != activeBotCommandsUserId || activeBotCommands.isEmpty()) {
            botCommandSuggestionsPanel.setVisibility(View.GONE);
            return;
        }
        String value = input == null ? "" : input;
        List<BotCommandsData.Command> matches = BotCommandFilter.filter(activeBotCommands, value, 5);
        if (matches.isEmpty()) {
            botCommandSuggestionsPanel.setVisibility(View.GONE);
            return;
        }
        botCommandSuggestionsPanel.setVisibility(View.VISIBLE);
        botCommandSuggestionsPanel.setPadding(dp(4), dp(6), dp(4), dp(5));
        for (BotCommandsData.Command command : matches) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.setBackground(round(SURFACE_2, 12));
            TextView title = label(command.inputText(), 14, ACCENT_LIGHT, true);
            row.addView(title, new LinearLayout.LayoutParams(-1, -2));
            if (!command.description.isEmpty()) {
                TextView description = label(command.description, 12, MUTED, false);
                row.addView(description, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(4);
            botCommandSuggestionsPanel.addView(row, rowParams);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> insertBotCommand(command));
        }
    }

    private void insertBotCommand(BotCommandsData.Command command) {
        if (command == null || messageInput == null || currentChat == null
                || currentChat.id != activeBotCommandsChatId) return;
        messageInput.setText(command.inputText() + " ");
        messageInput.setSelection(messageInput.length());
        messageInput.requestFocus();
        botCommandSuggestionsPanel.setVisibility(View.GONE);
        android.view.inputmethod.InputMethodManager keyboard =
                (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.showSoftInput(messageInput,
                android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }

    private void showBotCommandsSheet() {
        if (currentChat == null || currentChat.id != activeBotCommandsChatId
                || currentChat.userId <= 0 || "botMenuButton".equals(activeBotMenuButtonType)
                || activeBotCommands.isEmpty()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(28));
        TextView heading = label("Команды бота", 18, TEXT, true);
        content.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        if (activeBotCommands.isEmpty()) {
            TextView empty = label("Бот не опубликовал список команд.", 14, MUTED, false);
            empty.setPadding(0, dp(14), 0, dp(6));
            content.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        } else {
            for (BotCommandsData.Command command : activeBotCommands) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setBackground(round(SURFACE_2, 12));
                TextView name = label(command.inputText(), 15, ACCENT_LIGHT, true);
                row.addView(name, new LinearLayout.LayoutParams(-1, -2));
                if (!command.description.isEmpty()) {
                    TextView description = label(command.description, 12, MUTED, false);
                    row.addView(description, new LinearLayout.LayoutParams(-1, -2));
                }
                LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                rowParams.topMargin = dp(6);
                content.addView(row, rowParams);
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    insertBotCommand(command);
                });
            }
        }
        dialog.setContentView(content);
        dialog.show();
    }

    private void renderReplyKeyboard() {
        if (replyKeyboardPanel == null) return;
        replyKeyboardPanel.removeAllViews();
        BotKeyboard keyboard = activeReplyKeyboard;
        boolean visible = keyboard != null && keyboard.kind == BotKeyboard.Kind.REPLY && keyboard.hasButtons();
        replyKeyboardPanel.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) return;

        replyKeyboardPanel.setPadding(dp(2), dp(6), dp(2), dp(6));
        for (List<BotKeyboard.Button> buttonRow : keyboard.rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(4);
            replyKeyboardPanel.addView(row, rowParams);
            for (BotKeyboard.Button button : buttonRow) {
                MaterialButton view = botButton(button);
                LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
                buttonParams.setMargins(dp(2), 0, dp(2), 0);
                row.addView(view, buttonParams);
                view.setOnClickListener(v -> handleBotButton(currentChat == null ? 0 : currentChat.id,
                        keyboard.sourceMessageId, button, view));
            }
        }
    }

    private MaterialButton botButton(BotKeyboard.Button button) {
        MaterialButton view = new MaterialButton(this);
        view.setText(button.text);
        view.setTextSize(13);
        view.setMaxLines(2);
        view.setAllCaps(false);
        view.setInsetTop(0);
        view.setInsetBottom(0);
        view.setMinHeight(dp(40));
        view.setMinimumHeight(dp(40));
        view.setCornerRadius(dp(10));
        int background = SURFACE_2;
        int textColor = TEXT;
        if (button.style.contains("Primary")) { background = ACCENT; textColor = contrastingTextColor(background); }
        else if (button.style.contains("Success")) { background = SUCCESS; textColor = contrastingTextColor(background); }
        else if (button.style.contains("Danger")) { background = DESTRUCTIVE; textColor = contrastingTextColor(background); }
        view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(background));
        view.setTextColor(textColor);
        view.setContentDescription(button.text);
        view.setTag(null);
        return view;
    }

    private void handleBotButton(long chatId, long messageId, BotKeyboard.Button button, View sourceView) {
        if (currentChat == null || chatId == 0 || button == null) return;
        String type = button.rawType;
        if (button.isCallback()) {
            if (messageId == 0) return;
            String token = chatId + ":" + messageId + ":" + button.row + ":" + button.column;
            if (!inFlightBotCallbacks.add(token)) return;
            if (sourceView != null) {
                sourceView.setEnabled(false);
                sourceView.setTag(token);
                pendingBotCallbackViews.put(token, new WeakReference<>(sourceView));
            }
            td.getCallbackQueryAnswer(chatId, messageId, button.payload, token);
            return;
        }
        if (button.isUrl()) {
            openBotUrl(button.url);
            return;
        }
        if (button.isWebApp()) {
            Toast.makeText(this,
                    "Mini App не запускается: в этой сборке ещё не подключён защищённый TDLib Web App lifecycle.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (button.isSwitchInline() || button.isSwitchInlineCurrentChat()) {
            Toast.makeText(this,
                    "Inline-режим этого бота пока не подключён: результат не будет отправлен как обычный текст.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if ("keyboardButtonTypeText".equals(type)) {
            if (!button.text.isEmpty()) conversationViewModel.sendText(chatId, button.text, messageId);
            hideOneTimeReplyKeyboard();
            return;
        }
        if ("keyboardButtonTypeRequestPhoneNumber".equals(type)) {
            if (currentChat.group || currentChat.channel) {
                Toast.makeText(this, "Запрос номера разрешён только в личном чате с ботом",
                        Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this).setTitle("Поделиться номером телефона?")
                    .setMessage("Ваш номер телефона будет отправлен этому боту как контакт."
                            + " Перед отправкой проверьте, что доверяете боту.")
                    .setNegativeButton("Не сейчас", null)
                    .setPositiveButton("Передать номер", (dialog, which) -> {
                        td.sendOwnContactToChat(chatId, messageId);
                        hideOneTimeReplyKeyboard();
                    }).show();
            return;
        }
        if ("keyboardButtonTypeRequestLocation".equals(type)) {
            if (currentChat.group || currentChat.channel) {
                Toast.makeText(this, "Запрос геопозиции доступен только в личном чате с ботом",
                        Toast.LENGTH_LONG).show();
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle("Передать геопозицию?")
                    .setMessage("Текущая геопозиция будет отправлена этому чату.")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Передать", (dialog, which) -> requestCurrentLocation(chatId, messageId))
                    .show();
            return;
        }
        if ("keyboardButtonTypeRequestPoll".equals(type)) {
            if (currentChat.group || currentChat.channel) {
                Toast.makeText(this, "Создание опроса по кнопке бота доступно только в личном чате",
                        Toast.LENGTH_LONG).show();
                return;
            }
            showCreatePoll(messageId, button.forceRegularPoll, button.forceQuizPoll);
            return;
        }
        Toast.makeText(this, "Этот тип кнопки ботa пока не поддерживается", Toast.LENGTH_SHORT).show();
    }

    private void hideOneTimeReplyKeyboard() {
        if (activeReplyKeyboard != null && activeReplyKeyboard.oneTime
                && !activeReplyKeyboard.persistent) {
            activeReplyKeyboard = BotKeyboard.empty();
            renderReplyKeyboard();
        }
    }

    private void openBotUrl(String rawUrl) {
        try {
            Uri uri = Uri.parse(rawUrl == null ? "" : rawUrl);
            String scheme = uri.getScheme();
            if (uri.getHost() == null ||
                    !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)
                            || "tg".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("Unsupported bot URL");
            }
            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, uri));
        } catch (Exception error) {
            Toast.makeText(this, "Не удалось безопасно открыть ссылку бота", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBlockedUsers(List<UserItem> users) {
        if (users.isEmpty()) {
            Toast.makeText(this, "Чёрный список пуст", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[users.size()];
        for (int i = 0; i < users.size(); i++) {
            UserItem user = users.get(i);
            labels[i] = user.username.isEmpty() ? user.name : user.name + " @" + user.username;
        }
        new AlertDialog.Builder(this).setTitle("Чёрный список")
                .setItems(labels, (dialog, index) -> {
                    UserItem user = users.get(index);
                    new AlertDialog.Builder(this).setTitle(user.name)
                            .setMessage("Разблокировать этого пользователя?")
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Разблокировать", (confirm, which) ->
                                    td.setMessageSenderBlocked(user.id, false))
                            .show();
                }).setNegativeButton("Закрыть", null).show();
    }

    @Override public void onChatOpened(ChatItem chat) {
        if (chat == null) return;
        if (pendingSearchJumpMessageId != 0 && pendingSearchJumpChatId != chat.id) {
            pendingSearchJumpMessageId = 0;
            pendingSearchJumpChatId = 0;
        }
        if (pendingStoryUri != null) {
            Uri storyUri = pendingStoryUri;
            pendingStoryUri = null;
            String mimeType = getContentResolver().getType(storyUri);
            boolean isVideo = mimeType != null && mimeType.startsWith("video/");
            new Thread(() -> {
                File copy = null;
                try {
                    String extension = mimeType == null ? null
                            : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
                    File outgoingDir = new File(getCacheDir(), "stories");
                    if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                        throw new IOException("Could not create story cache");
                    }
                    copy = File.createTempFile("story-", extension == null ? ".bin" : "." + extension,
                            outgoingDir);
                    try (InputStream input = getContentResolver().openInputStream(storyUri);
                         FileOutputStream output = new FileOutputStream(copy)) {
                        if (input == null) throw new IOException("Could not open selected story");
                        byte[] buffer = new byte[16 * 1024];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    td.trackOutgoingUploadFile(copy.getAbsolutePath());
                    td.postStory(chat.id, copy.getAbsolutePath(), isVideo, "");
                    runOnUiThread(() -> Toast.makeText(this,
                            "История отправляется", Toast.LENGTH_SHORT).show());
                } catch (IOException | SecurityException error) {
                    android.util.Log.e("Burgundy", "Could not prepare story", error);
                    if (copy != null && copy.exists() && !copy.delete()) {
                        android.util.Log.w("Burgundy", "Could not delete incomplete story copy");
                    }
                    runOnUiThread(() -> Toast.makeText(this,
                            "Не удалось подготовить историю", Toast.LENGTH_LONG).show());
                }
            }, "burgundy-story-post").start();
            openConversation(chat);
            return;
        }
        if (restoredForumTopicId > 0) {
            ForumTopicItem restoredTopic = new ForumTopicItem(restoredForumTopicId,
                    restoredForumTopicName, false, false, false, 0, 0, 0,
                    0, false, restoredForumTopicDraftText,
                    restoredForumTopicDraftReplyToMessageId, restoredForumTopicDraftDate);
            restoredForumTopicId = 0;
            restoredForumTopicName = "";
            restoredForumTopicDraftText = "";
            restoredForumTopicDraftReplyToMessageId = 0;
            restoredForumTopicDraftDate = 0;
            openConversation(chat, restoredTopic);
            return;
        }
        openConversation(chat);
    }

    @Override public void onChatTopicAction(long chatId, int forumTopicId, String action) {
        if (currentChat == null || currentChat.id != chatId
                || currentForumTopicId != forumTopicId) return;
        onChatAction(chatId, action);
    }

    @Override public void onChatAction(long chatId, String action) {
        if (currentChat == null || currentChat.id != chatId || activeChatStatus == null) return;
        if (clearChatAction != null) chatActionHandler.removeCallbacks(clearChatAction);
        if (action == null || action.isEmpty()) {
            if (clearChatAction != null) chatActionHandler.removeCallbacks(clearChatAction);
            clearChatAction = null;
            activeChatStatus.setText(chatSubtitle(currentChat));
            return;
        }
        activeChatStatus.setText(action);
        clearChatAction = () -> {
            if (currentChat != null && currentChat.id == chatId && activeChatStatus != null) {
                activeChatStatus.setText(chatSubtitle(currentChat));
            }
            clearChatAction = null;
        };
        chatActionHandler.postDelayed(clearChatAction, 5000);
    }

    @Override public void onChatPresence(long chatId, String presence) {
        if (currentChat == null || currentChat.id != chatId || activeChatStatus == null) return;
        currentChatPresence = presence == null ? "" : presence;
        if (clearChatAction == null) activeChatStatus.setText(chatSubtitle(currentChat));
    }

    @Override public void onMessageScheduled(long chatId, String text, long scheduledReplyToId) {
        if (currentChat != null && currentChat.id == chatId && messageInput != null &&
                messageInput.getText().toString().trim().equals(text) && replyToMessageId == scheduledReplyToId) {
            messageInput.setText("");
            clearLocalChatDraft(chatId, currentForumTopicId);
            cancelPendingDraftUpdate();
            conversationViewModel.clearDraft(chatId, currentForumTopicId);
            replyToMessageId = 0;
            if (replyBanner != null) replyBanner.setVisibility(View.GONE);
        }
        Toast.makeText(this, "Сообщение запланировано", Toast.LENGTH_SHORT).show();
    }

    @Override public void onProfilePhotoUpdated(String path) {
        displayProfilePhoto(path);
    }

    @Override public void onActiveSessions(List<SessionItem> sessions) {
        if (sessions.isEmpty()) {
            new AlertDialog.Builder(this).setTitle("Активные сеансы")
                    .setMessage("Активных сеансов не найдено")
                    .setPositiveButton("Закрыть", null).show();
            return;
        }
        String[] labels = new String[sessions.size()];
        for (int i = 0; i < sessions.size(); i++) {
            SessionItem session = sessions.get(i);
            labels[i] = session.description + (session.current ? " · это устройство" : "");
        }
        new AlertDialog.Builder(this).setTitle("Активные сеансы").setItems(labels, (dialog, index) -> {
            SessionItem selected = sessions.get(index);
            if (selected.current || !selected.canTerminate) {
                Toast.makeText(this, "Этот сеанс нельзя завершить отсюда", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(this).setMessage("Завершить сеанс на этом устройстве?")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Завершить", (confirm, which) -> td.terminateSession(selected.id))
                    .show();
        }).setPositiveButton("Закрыть", null).show();
    }

    @Override public void onInviteLink(String inviteLink) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Приглашение", inviteLink));
        android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, inviteLink);
        startActivity(android.content.Intent.createChooser(share, "Пригласить в чат"));
    }

    @Override public void onInviteLinkInfo(String inviteLink, String title, int memberCount,
                                           boolean createsJoinRequest) {
        String action = createsJoinRequest ? "Отправить запрос" : "Вступить";
        new AlertDialog.Builder(this).setTitle(title)
                .setMessage(memberCount > 0 ? "Участников: " + memberCount : "Приглашение в чат")
                .setNegativeButton("Отмена", null)
                .setPositiveButton(action, (dialog, which) -> td.joinChatByInviteLink(inviteLink))
                .show();
    }

    @Override public void onStickers(List<StickerItem> stickers) {
        if (currentChat == null) return;
        if (stickers.isEmpty()) {
            Toast.makeText(this, "Стикеры не найдены", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[stickers.size()];
        for (int i = 0; i < stickers.size(); i++) {
            StickerItem sticker = stickers.get(i);
            labels[i] = sticker.emoji.isEmpty() ? "Стикер #" + (i + 1) : sticker.emoji;
        }
        new AlertDialog.Builder(this).setTitle("Стикеры")
                .setItems(labels, (dialog, index) ->
                        td.sendSticker(currentChat.id, stickers.get(index)))
                .setNegativeButton("Закрыть", null).show();
    }

    @Override public void onForumTopicInfo(long chatId, ForumTopicItem topic) {
        if (!"chat".equals(currentScreen) || topic == null || currentChat == null
                || currentChat.id != chatId || currentForumTopicId != topic.id) return;
        if (activeChatTitle != null && !topic.name.isEmpty()) activeChatTitle.setText(topic.name);
        activeForumTopicClosed = topic.isClosed;
        if (activeChatSendButton != null) {
            activeChatSendButton.setEnabled(!topic.isClosed);
            activeChatSendButton.setAlpha(topic.isClosed ? 0.45f : 1f);
        }
        applyServerForumTopicDraft(chatId, topic);
    }

    @Override public void onForumTopics(long chatId, List<ForumTopicItem> topics) {
        renderForumTopics(chatId, topics, false, false);
    }

    @Override public void onForumTopicsPage(long chatId, List<ForumTopicItem> topics,
                                            boolean appendedPage, boolean hasMore) {
        renderForumTopics(chatId, topics, appendedPage, hasMore);
    }

    @Override public void onForumTopicsLoadError(long chatId, String message, boolean appendedPage) {
        if (activeForumTopicsChatId == chatId) activeForumTopicsLoadingMore = false;
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private void renderForumTopics(long chatId, List<ForumTopicItem> topics,
                                   boolean appendedPage, boolean hasMore) {
        int restoreScrollY = appendedPage && activeForumTopicsChatId == chatId
                ? activeForumTopicsScrollY : 0;
        // Replace the visible snapshot without cancelling the active TDLib observation.
        AlertDialog previousTopicsDialog = activeForumTopicsDialog;
        activeForumTopicsDialog = null;
        if (previousTopicsDialog != null && previousTopicsDialog.isShowing()) {
            previousTopicsDialog.dismiss();
        }
        if (topics == null || topics.isEmpty()) {
            activeForumTopicsHasMore = false;
            activeForumTopicsLoadingMore = false;
            if (previousTopicsDialog == null) {
                td.stopObservingForumTopics(chatId);
                Toast.makeText(this, "Темы форума не найдены", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        ChatItem parentChat = currentChat != null && currentChat.id == chatId
                ? currentChat : findChat(chatId);

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(8), dp(4), dp(8), dp(4));
        for (ForumTopicItem topic : topics) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(11), dp(14), dp(11));
            row.setBackground(round(SURFACE_2, 14));
            TextView title = label(topic.name.isEmpty() ? "Без названия" : topic.name,
                    15, TEXT, true);
            row.addView(title, new LinearLayout.LayoutParams(-1, -2));
            StringBuilder details = new StringBuilder();
            if (topic.isGeneral) details.append("Общая тема");
            if (topic.unreadCount > 0) {
                if (details.length() > 0) details.append(" · ");
                details.append(topic.unreadCount).append(" непрочит.");
            }
            if (topic.isPinned) {
                if (details.length() > 0) details.append(" · ");
                details.append("закреплена");
            }
            if (topic.isClosed) {
                if (details.length() > 0) details.append(" · ");
                details.append("закрыта");
            } else if (topic.isHidden) {
                if (details.length() > 0) details.append(" · ");
                details.append("скрыта");
            }
            if (!topic.draftText.isEmpty()) {
                if (details.length() > 0) details.append(" · ");
                details.append("Черновик: ").append(topic.draftText);
            }
            if (details.length() > 0) {
                TextView subtitle = label(details.toString(), 11, MUTED, false);
                subtitle.setMaxLines(2);
                LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
                subtitleParams.topMargin = dp(3);
                row.addView(subtitle, subtitleParams);
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(6);
            rows.addView(row, rowParams);
            row.setOnClickListener(v -> {
                topicDialogDismiss();
                if (parentChat == null) {
                    restoredForumTopicId = (int) Math.min(Integer.MAX_VALUE, topic.id);
                    restoredForumTopicName = topic.name;
                    restoredForumTopicDraftText = topic.draftText;
                    restoredForumTopicDraftReplyToMessageId = topic.draftReplyToMessageId;
                    restoredForumTopicDraftDate = topic.draftDate;
                    td.openChatById(chatId);
                } else {
                    openConversation(parentChat, topic);
                }
            });
            row.setOnLongClickListener(v -> {
                topicDialogDismiss();
                showForumTopicActions(chatId, topic);
                return true;
            });
            row.setContentDescription(topic.name + (topic.isClosed ? ", закрыта" : ""));
            row.setClickable(true);
            row.setFocusable(true);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(rows);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(420)));
        scroll.setOnScrollChangeListener((View view, int scrollX, int scrollY, int oldScrollX, int oldScrollY) -> {
            activeForumTopicsScrollY = scrollY;
            View child = scroll.getChildAt(0);
            if (child == null || activeForumTopicsChatId != chatId
                    || !activeForumTopicsHasMore || activeForumTopicsLoadingMore) return;
            if (scrollY + scroll.getHeight() >= child.getHeight() - dp(96)) {
                activeForumTopicsLoadingMore = true;
                td.loadMoreForumTopics(chatId);
            }
        });
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Темы форума")
                .setView(scroll)
                .setNeutralButton("Создать тему", (d, which) -> showCreateForumTopic(chatId))
                .setNegativeButton("Закрыть", null)
                .create();
        activeForumTopicsDialog = dialog;
        activeForumTopicsChatId = chatId;
        activeForumTopicsScrollView = scroll;
        activeForumTopicsHasMore = hasMore;
        activeForumTopicsLoadingMore = false;
        dialog.setOnDismissListener(d -> {
            if (activeForumTopicsDialog == dialog) {
                activeForumTopicsDialog = null;
                activeForumTopicsChatId = 0;
                activeForumTopicsScrollView = null;
                activeForumTopicsScrollY = 0;
                activeForumTopicsHasMore = false;
                activeForumTopicsLoadingMore = false;
                td.stopObservingForumTopics(chatId);
            }
        });
        dialog.show();
        if (restoreScrollY > 0) scroll.post(() -> scroll.scrollTo(0, restoreScrollY));
    }

    private AlertDialog activeForumTopicsDialog;
    private long activeForumTopicsChatId;
    private ScrollView activeForumTopicsScrollView;
    private int activeForumTopicsScrollY;
    private boolean activeForumTopicsHasMore;
    private boolean activeForumTopicsLoadingMore;

    private void topicDialogDismiss() {
        AlertDialog dialog = activeForumTopicsDialog;
        long chatId = activeForumTopicsChatId;
        activeForumTopicsDialog = null;
        activeForumTopicsChatId = 0;
        activeForumTopicsScrollView = null;
        activeForumTopicsScrollY = 0;
        activeForumTopicsHasMore = false;
        activeForumTopicsLoadingMore = false;
        if (dialog != null && dialog.isShowing()) dialog.dismiss();
        if (chatId > 0 && td != null) td.stopObservingForumTopics(chatId);
    }

    private ChatItem findChat(long chatId) {
        for (ChatItem item : allChats) if (item != null && item.id == chatId) return item;
        return null;
    }

    private void showForumTopicActions(long chatId, ForumTopicItem topic) {
        List<String> actions = new ArrayList<>();
        if (!topic.isGeneral) actions.add("Переименовать");
        actions.add(topic.isClosed ? "Открыть тему" : "Закрыть тему");
        actions.add(topic.isPinned ? "Открепить тему" : "Закрепить тему");
        if (!topic.isGeneral) actions.add("Удалить тему");
        String[] labels = actions.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle(topic.name).setItems(labels, (dialog, index) -> {
            String action = labels[index];
            if ("Переименовать".equals(action)) showRenameForumTopic(chatId, topic);
            else if ("Открыть тему".equals(action) || "Закрыть тему".equals(action)) {
                td.toggleForumTopicIsClosed(chatId, (int) topic.id, !topic.isClosed);
            } else if ("Закрепить тему".equals(action) || "Открепить тему".equals(action)) {
                td.toggleForumTopicIsPinned(chatId, (int) topic.id, !topic.isPinned);
            } else if ("Удалить тему".equals(action)) {
                new AlertDialog.Builder(this).setTitle("Удалить тему?")
                        .setMessage("TDLib удалит сообщения этой темы. Действие необратимо.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить", (confirm, which) ->
                                td.deleteForumTopic(chatId, (int) topic.id))
                        .show();
            }
        }).setNegativeButton("Отмена", null).show();
    }

    private void showRenameForumTopic(long chatId, ForumTopicItem topic) {
        EditText name = field("Название темы", android.text.InputType.TYPE_CLASS_TEXT);
        name.setText(topic.name);
        new AlertDialog.Builder(this).setTitle("Переименовать тему").setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) ->
                        td.editForumTopic(chatId, (int) topic.id, name.getText().toString()))
                .show();
    }

    private void showCreateForumTopic(long chatId) {
        EditText name = field("Название темы", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Новая тема").setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (dialog, which) -> {
                    if (name.getText().toString().trim().isEmpty()) {
                        Toast.makeText(this, "Введите название темы", Toast.LENGTH_LONG).show();
                        return;
                    }
                    td.createForumTopic(chatId, name.getText().toString());
                }).show();
    }

    @Override public void onStories(long chatId, List<StoryItem> stories) {
        if (stories.isEmpty()) {
            Toast.makeText(this, "Активных историй нет", Toast.LENGTH_SHORT).show();
            return;
        }
        if (stories.size() == 1 && stories.get(0).fileId > 0) {
            StoryItem story = stories.get(0);
            String caption = story.caption.isEmpty() ? "История" : story.caption;
            new AlertDialog.Builder(this).setTitle(caption)
                    .setMessage("История " + story.id)
                    .setPositiveButton("Открыть", (dialog, which) -> {
                        if (story.contentType.contains("Video")) pendingVideoViewerFiles.add(story.fileId);
                        else pendingImageViewerFiles.add(story.fileId);
                        td.downloadFile(story.fileId);
                    }).setNegativeButton("Закрыть", null).show();
            return;
        }
        String[] labels = new String[stories.size()];
        for (int i = 0; i < stories.size(); i++) {
            StoryItem story = stories.get(i);
            labels[i] = (story.caption.isEmpty() ? "История " : story.caption + " · ") + story.id;
        }
        new AlertDialog.Builder(this).setTitle("Активные истории")
                .setItems(labels, (dialog, index) -> {
                    StoryItem selected = stories.get(index);
                    if (selected.fileId > 0) {
                        if (selected.contentType.contains("Video")) pendingVideoViewerFiles.add(selected.fileId);
                        else pendingImageViewerFiles.add(selected.fileId);
                        td.downloadFile(selected.fileId);
                    } else td.getStory(chatId, selected.id);
                }).setNegativeButton("Закрыть", null).show();
    }

    @Override public void onChatMembers(List<ChatMemberItem> members) {
        if (members.isEmpty()) {
            Toast.makeText(this, "Участники недоступны", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[members.size()];
        for (int i = 0; i < members.size(); i++) {
            ChatMemberItem member = members.get(i);
            String username = member.username.isEmpty() ? "" : " @" + member.username;
            labels[i] = member.name + username + " · " + member.status;
        }
        new AlertDialog.Builder(this).setTitle("Участники")
                .setItems(labels, (dialog, index) -> showChatMemberActions(members.get(index)))
                .setNegativeButton("Закрыть", null).show();
    }

    private void showChatMemberActions(ChatMemberItem member) {
        if (currentChat == null) return;
        new AlertDialog.Builder(this).setTitle(member.name)
                .setItems(new String[]{"Посмотреть профиль", "Назначить администратором",
                        "Снять в участники", "Ограничить отправку", "Удалить из чата"}, (dialog, action) -> {
                    if (action == 0) showUserProfile(new UserItem(member.userId, member.name,
                            member.username, "", "", ""));
                    else if (action == 1) td.setChatMemberStatus(currentChat.id, member.userId, "administrator");
                    else if (action == 2) td.setChatMemberStatus(currentChat.id, member.userId, "member");
                    else if (action == 3) td.setChatMemberStatus(currentChat.id, member.userId, "restricted");
                    else td.setChatMemberStatus(currentChat.id, member.userId, "left");
                }).setNegativeButton("Отмена", null).show();
    }

    @Override public void onPublicChatsFound(List<ChatItem> chats) {
        if (chats.isEmpty()) {
            Toast.makeText(this, "Группы и каналы не найдены", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[chats.size()];
        for (int i = 0; i < chats.size(); i++) {
            ChatItem chat = chats.get(i);
            labels[i] = (chat.channel ? "Канал · " : "Группа · ") + chat.title;
        }
        new AlertDialog.Builder(this).setTitle("Результаты поиска").setItems(labels, (dialog, index) ->
                td.openChatById(chats.get(index).id)).setNegativeButton("Закрыть", null).show();
    }

    @Override public void onContactsFound(List<UserItem> users) {
        if (choosingContactToSend) {
            choosingContactToSend = false;
            if (users.isEmpty()) {
                Toast.makeText(this, "Нет контактов для отправки", Toast.LENGTH_SHORT).show();
                return;
            }
            String[] contactLabels = new String[users.size()];
            for (int i = 0; i < users.size(); i++) {
                UserItem user = users.get(i);
                contactLabels[i] = user.username.isEmpty() ? user.name : user.name + "  @" + user.username;
            }
            long chatId = contactTargetChatId;
            new AlertDialog.Builder(this).setTitle("Отправить контакт")
                    .setItems(contactLabels, (dialog, index) ->
                            td.sendContactMessage(chatId, users.get(index)))
                    .setNegativeButton("Отмена", null).show();
            return;
        }
        if (choosingGroupMembers) {
            choosingGroupMembers = false;
            String groupTitle = pendingGroupTitle;
            pendingGroupTitle = "";
            showGroupMemberPicker(users, groupTitle);
            return;
        }
        if (choosingChatMembers) {
            choosingChatMembers = false;
            long targetChatId = pendingMembersChatId;
            pendingMembersChatId = 0;
            showChatMemberPicker(users, targetChatId);
            return;
        }
        if (!("contacts".equals(currentScreen) || "search".equals(currentScreen))
                || contactsAdapter == null) return;
        contactsAdapter.setItems(users);
        if (contactsEmpty != null) {
            contactsEmpty.setText(users.isEmpty()
                    ? (contactsSearchQuery.isEmpty() ? "Контактов пока нет" : "По этому запросу ничего не найдено")
                    : "");
            contactsEmpty.setVisibility(users.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    @Override public void onMessageSearchResults(List<MessageSearchResult> results, String query,
                                                  boolean append, boolean hasMore) {
        if (!"global_search".equals(currentScreen) || messageSearchAdapter == null
                || !query.equals(activeMessageSearchQuery)) return;
        if (append) messageSearchAdapter.appendItems(results);
        else messageSearchAdapter.setItems(results);
        if (messageSearchEmpty != null) {
            clearMessageSearchErrorAction();
            boolean empty = messageSearchAdapter.getItemCount() == 0;
            messageSearchEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            messageSearchEmpty.setText(empty ? "Совпадений не найдено" : "");
        }
    }

    @Override public void onMessageSearchError(String query, boolean append, String message) {
        if (!"global_search".equals(currentScreen) || messageSearchAdapter == null
                || query == null || !query.equals(activeMessageSearchQuery)) return;
        String safeMessage = message == null || message.trim().isEmpty()
                ? "Не удалось выполнить поиск. Попробуйте ещё раз." : message;
        if (append && messageSearchAdapter.getItemCount() > 0 && messageSearchList != null) {
            Snackbar.make(messageSearchList, safeMessage, Snackbar.LENGTH_LONG)
                    .setAction("Повторить", v -> {
                        if ("global_search".equals(currentScreen)
                                && query.equals(activeMessageSearchQuery)) {
                            td.loadMoreMessageSearchResults();
                        }
                    }).show();
            return;
        }
        if (messageSearchEmpty == null) return;
        messageSearchEmpty.setText(safeMessage + "\nНажмите, чтобы повторить");
        messageSearchEmpty.setVisibility(View.VISIBLE);
        messageSearchEmpty.setClickable(true);
        messageSearchEmpty.setFocusable(true);
        messageSearchEmpty.setContentDescription(safeMessage + " Повторить поиск.");
        messageSearchEmpty.setOnClickListener(v -> {
            if (!"global_search".equals(currentScreen)
                    || !query.equals(activeMessageSearchQuery)) return;
            clearMessageSearchErrorAction();
            messageSearchEmpty.setText("Ищем сообщения…");
            td.searchMessages(query);
        });
    }

    private void clearMessageSearchErrorAction() {
        if (messageSearchEmpty == null) return;
        messageSearchEmpty.setOnClickListener(null);
        messageSearchEmpty.setClickable(false);
        messageSearchEmpty.setFocusable(false);
        messageSearchEmpty.setContentDescription(null);
    }

    @Override public void onCallHistory(List<CallHistoryItem> calls, boolean missedOnly) {
        onCallHistoryPage(calls, missedOnly, false, false);
    }

    @Override public void onCallHistoryPage(List<CallHistoryItem> calls, boolean missedOnly,
                                            boolean append, boolean hasMore) {
        if (!"calls".equals(currentScreen) || callsAdapter == null || callsMissedOnly != missedOnly) return;
        if (append) callsAdapter.appendItems(calls);
        else callsAdapter.setItems(calls);
        if (callsEmpty != null) {
            boolean empty = callsAdapter.getItemCount() == 0;
            callsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
            callsEmpty.setText(missedOnly ? "Пропущенных звонков нет" : "История звонков пуста");
        }
    }

    @Override public void onUserBio(long userId, String bio) {
        if (!"user_profile".equals(currentScreen) || viewedUserId != userId || viewedUserBio == null) return;
        viewedUserBio.setText(bio == null || bio.trim().isEmpty() ? "Нет описания" : bio);
    }

    @Override public void onUserProfilePhotosPage(long userId, int offset,
                                                   List<ProfilePhotoItem> photos, int totalCount,
                                                   boolean appendedPage, boolean hasMore) {
        ProfilePhotoHistoryState state = profilePhotoHistories.computeIfAbsent(userId,
                ignored -> new ProfilePhotoHistoryState());
        if (!appendedPage) state.photos.clear();
        if (photos != null) for (ProfilePhotoItem photo : photos) {
            boolean duplicate = false;
            for (ProfilePhotoItem existing : state.photos) {
                if (existing.photoId == photo.photoId) { duplicate = true; break; }
            }
            if (!duplicate) state.photos.add(photo);
        }
        state.totalCount = Math.max(0, totalCount);
        state.hasMore = hasMore;
        state.loading = false;
        if (profilePhotoGallery != null && profilePhotoGalleryUserId == userId) {
            profilePhotoGallery.setPage(state.photos, state.totalCount, appendedPage, state.hasMore);
        }
    }

    @Override public void onUserProfilePhotosError(long userId, String message,
                                                    boolean appendedPage) {
        ProfilePhotoHistoryState state = profilePhotoHistories.computeIfAbsent(userId,
                ignored -> new ProfilePhotoHistoryState());
        state.loading = false;
        if (profilePhotoGallery == null || profilePhotoGalleryUserId != userId) return;
        profilePhotoGallery.showError(message);
        Toast.makeText(this, message == null || message.isEmpty()
                ? "Не удалось загрузить фотографии профиля" : message, Toast.LENGTH_LONG).show();
    }

    @Override public void onUserProfile(UserItem user) {
        if (user == null || pendingUserProfileId != user.id
                || !"chat".equals(currentScreen) || currentChat == null
                || currentChat.id != pendingUserProfileChatId) return;
        ChatItem returnChat = currentChat;
        ForumTopicItem returnTopic = pendingUserProfileForumTopicId > 0
                ? new ForumTopicItem(pendingUserProfileForumTopicId,
                        pendingUserProfileForumTopicName, pendingUserProfileForumTopicClosed, 0L) : null;
        clearPendingUserProfileRequest();
        showUserProfile(user, () -> openConversation(returnChat, returnTopic));
    }

    private void requestUserProfile(long userId) {
        if (userId <= 0 || currentChat == null || !"chat".equals(currentScreen)) return;
        pendingUserProfileId = userId;
        pendingUserProfileChatId = currentChat.id;
        pendingUserProfileForumTopicId = currentForumTopicId;
        pendingUserProfileForumTopicName = currentForumTopicName == null ? "" : currentForumTopicName;
        pendingUserProfileForumTopicClosed = activeForumTopicClosed;
        td.getUserProfile(userId);
    }

    private void clearPendingUserProfileRequest() {
        pendingUserProfileId = 0;
        pendingUserProfileChatId = 0;
        pendingUserProfileForumTopicId = 0;
        pendingUserProfileForumTopicName = "";
        pendingUserProfileForumTopicClosed = false;
    }

    @Override public void onFileDownloadProgress(int fileId, long downloadedBytes, long totalBytes,
                                                  boolean downloading, boolean completed) {
        String previous = mediaDownloadProgress.get(fileId);
        if (completed || !downloading) {
            if (previous == null) return;
            mediaDownloadProgress.remove(fileId);
        } else {
            String label = totalBytes > 0
                    ? "Загрузка " + Math.min(100, Math.round(downloadedBytes * 100f / totalBytes)) + "%"
                    : "Загрузка…";
            if (label.equals(previous)) return;
            mediaDownloadProgress.put(fileId, label);
        }
        if (messageAdapter != null) messageAdapter.notifyFileChanged(fileId);
    }

    @Override public void onFileDownloaded(int fileId, String path) {
        mediaDownloadProgress.remove(fileId);
        if (messageAdapter != null) messageAdapter.notifyFileChanged(fileId);
        File file = new File(path);
        boolean profilePhotoFile = pendingProfilePhotoDownloads.remove(fileId);
        if (profilePhotoFile && file.isFile()) {
            profilePhotoDownloadedPaths.put(fileId, file.getAbsolutePath());
            if (profilePhotoGallery != null) {
                profilePhotoGallery.setDownloadedFile(fileId, file.getAbsolutePath());
            }
        }
        if (!file.isFile()) {
            boolean hadViewer = clearPendingViewerState(fileId);
            if (hadViewer) Toast.makeText(this,
                    "Файл загружен, но недоступен для открытия", Toast.LENGTH_LONG).show();
            return;
        }
        if (pendingImageViewerFiles.remove(fileId)) {
            showImageViewer(file);
            return;
        }
        if (pendingVideoViewerFiles.remove(fileId)) {
            Integer startAt = pendingVideoSeekMillis.remove(fileId);
            showVideoViewer(file, startAt == null ? 0 : startAt);
            return;
        }
        if (pendingAudioViewerFiles.remove(fileId)) {
            Integer startAt = pendingAudioSeekMillis.remove(fileId);
            showAudioPlayer(file, startAt == null ? 0 : startAt);
            return;
        }
        if (profilePhotoFile) return;
        new AlertDialog.Builder(this).setTitle(file.getName())
                .setItems(new String[]{"Открыть файл", "Сохранить копию на устройстве"}, (dialog, action) -> {
                    if (action == 0) openDownloadedFile(file);
                    else requestSaveFile(file);
                }).show();
    }

    @Override public void onFileDownloadFailed(int fileId) {
        mediaDownloadProgress.remove(fileId);
        if (pendingProfilePhotoDownloads.remove(fileId) && profilePhotoGallery != null) {
            profilePhotoGallery.setDownloadFailed(fileId);
        }
        boolean hadViewer = clearPendingViewerState(fileId);
        if (messageAdapter != null) messageAdapter.notifyFileChanged(fileId);
        if (hadViewer) Toast.makeText(this,
                "Не удалось загрузить медиа. Повторите попытку.", Toast.LENGTH_LONG).show();
    }

    private boolean clearPendingViewerState(int fileId) {
        boolean pending = pendingImageViewerFiles.remove(fileId)
                | pendingVideoViewerFiles.remove(fileId)
                | pendingAudioViewerFiles.remove(fileId);
        pendingVideoSeekMillis.remove(fileId);
        pendingAudioSeekMillis.remove(fileId);
        return pending;
    }

    @Override public void onChatAvatarDownloaded(long chatId, int fileId, String path) {
        if (fileId <= 0 || path == null || path.isEmpty() || !new File(path).isFile()) return;
        chatAvatarPaths.put(fileId, path);
        if (chatAdapter != null) chatAdapter.onAvatarPathAvailable(fileId);
        if ("chat".equals(currentScreen) && activeChatAvatarChatId == chatId
                && activeChatAvatarFileId == fileId && currentChat != null && currentChat.id == chatId) {
            bindActiveChatAvatar(currentChat);
        }
    }

    /** Binds the active conversation's small TDLib avatar without retaining an Activity callback. */
    private void bindActiveChatAvatar(ChatItem item) {
        if (!"chat".equals(currentScreen) || item == null || activeChatAvatarFrame == null
                || activeChatAvatarPhoto == null || activeChatAvatarInitials == null) return;
        activeChatAvatarChatId = item.id;
        activeChatAvatarFileId = item.avatarFileId;
        activeChatAvatarFrame.setBackground(avatarBackground(item.title));
        activeChatAvatarPhoto.setImageDrawable(null);
        activeChatAvatarPhoto.setVisibility(View.INVISIBLE);
        activeChatAvatarInitials.setText(initials(item.title));
        activeChatAvatarInitials.setVisibility(View.VISIBLE);
        if (item.avatarFileId <= 0) return;

        String avatarPath = chatAvatarPaths.get(item.avatarFileId);
        if (avatarPath == null || avatarPath.isEmpty()) {
            td.requestChatAvatar(item.id);
            return;
        }
        Bitmap cached = avatarBitmapCache.get(avatarPath);
        if (cached != null && !cached.isRecycled()) {
            activeChatAvatarPhoto.setImageBitmap(cached);
            activeChatAvatarPhoto.setVisibility(View.VISIBLE);
            activeChatAvatarInitials.setVisibility(View.GONE);
            return;
        }
        final long expectedChatId = item.id;
        final int expectedFileId = item.avatarFileId;
        try {
            avatarExecutor.execute(() -> {
                Bitmap decoded = null;
                try {
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = 2;
                    decoded = BitmapFactory.decodeFile(avatarPath, options);
                } catch (RuntimeException ignored) {}
                if (decoded == null) return;
                avatarBitmapCache.put(avatarPath, decoded);
                Bitmap result = decoded;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || activeChatAvatarFrame == null
                            || activeChatAvatarChatId != expectedChatId
                            || activeChatAvatarFileId != expectedFileId
                            || currentChat == null || currentChat.id != expectedChatId
                            || !avatarPath.equals(chatAvatarPaths.get(expectedFileId))) return;
                    activeChatAvatarPhoto.setImageBitmap(result);
                    activeChatAvatarPhoto.setVisibility(View.VISIBLE);
                    activeChatAvatarInitials.setVisibility(View.GONE);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {}
    }

    private void openDownloadedFile(File file) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            String extension = MimeTypeMap.getFileExtensionFromUrl(file.getName());
            String mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    extension == null ? "" : extension.toLowerCase(Locale.ROOT));
            android.content.Intent open = new android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(uri, mimeType == null ? "*/*" : mimeType)
                    .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(open, "Открыть файл"));
        } catch (android.content.ActivityNotFoundException error) {
            Toast.makeText(this, "Нет приложения для открытия этого файла", Toast.LENGTH_LONG).show();
        } catch (IllegalArgumentException error) {
            android.util.Log.e("Burgundy", "Downloaded file path is outside the configured provider paths", error);
            Toast.makeText(this, "Не удалось безопасно открыть файл", Toast.LENGTH_LONG).show();
        }
    }

    private void openProfilePhotoGallery(long userId) {
        if (userId <= 0) {
            Toast.makeText(this, "Не удалось определить пользователя Telegram", Toast.LENGTH_LONG).show();
            return;
        }
        if (profilePhotoGallery != null && profilePhotoGallery.isShowing()) {
            profilePhotoGallery.dismiss();
        }
        ProfilePhotoHistoryState state = profilePhotoHistories.computeIfAbsent(userId,
                ignored -> new ProfilePhotoHistoryState());
        boolean ownProfile = userId == td.getSelfUserId();
        state.loading = true;
        ProfilePhotoGalleryDialog gallery = new ProfilePhotoGalleryDialog(this, userId,
                ownProfile, profilePhotoLastViewed.getOrDefault(userId, 0),
                new ProfilePhotoGalleryDialog.Listener() {
                    @Override public void onDownloadFile(int fileId) {
                        if (fileId <= 0 || !pendingProfilePhotoDownloads.add(fileId)) return;
                        td.downloadFile(fileId);
                    }

                    @Override public void onLoadMore() {
                        if (state.loading) return;
                        state.loading = true;
                        if (state.photos.isEmpty()) td.loadUserProfilePhotos(userId);
                        else td.loadMoreUserProfilePhotos(userId);
                    }

                    @Override public void onAddPhoto() {
                        profilePhotoPicker.launch("image/*");
                    }

                    @Override public void onDeletePhoto(ProfilePhotoItem photo) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Удалить фотографию?")
                                .setMessage("Фотография будет удалена из истории профиля Telegram.")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (dialog, which) ->
                                        td.deleteUserProfilePhoto(photo.photoId, (success, error) -> {
                                            String result = success ? "Фотография удалена"
                                                    : (error == null || error.isEmpty()
                                                    ? "Не удалось удалить фотографию" : error);
                                            Toast.makeText(MainActivity.this, result,
                                                    success ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                                        }))
                                .show();
                    }

                    @Override public void onRestorePhoto(ProfilePhotoItem photo) {
                        final boolean[] isPublic = {false};
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Восстановить фотографию")
                                .setMessage("Выберите, будет ли восстановленная фотография публичной.")
                                .setSingleChoiceItems(new String[]{"Личная", "Публичная"}, 0,
                                        (dialog, which) -> isPublic[0] = which == 1)
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Восстановить", (dialog, which) ->
                                        td.restoreProfilePhoto(photo.photoId, isPublic[0], (success, error) -> {
                                            String result = success ? "Фотография восстановлена"
                                                    : (error == null || error.isEmpty()
                                                    ? "Не удалось восстановить фотографию" : error);
                                            Toast.makeText(MainActivity.this, result,
                                                    success ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                                        }))
                                .show();
                    }

                    @Override public void onDismiss(long dismissedUserId, int position) {
                        profilePhotoLastViewed.put(dismissedUserId, Math.max(0, position));
                        if (profilePhotoGalleryUserId == dismissedUserId) {
                            profilePhotoGallery = null;
                            profilePhotoGalleryUserId = 0;
                        }
                    }
                });
        profilePhotoGallery = gallery;
        profilePhotoGalleryUserId = userId;
        gallery.setPage(state.photos, state.totalCount, false, state.hasMore || state.photos.isEmpty());
        for (Map.Entry<Integer, String> entry : profilePhotoDownloadedPaths.entrySet()) {
            gallery.setDownloadedFile(entry.getKey(), entry.getValue());
        }
        gallery.show();
        if (ownProfile) td.loadOwnProfilePhotos();
        else td.loadUserProfilePhotos(userId);
    }

    private void showImageViewer(File file) {
        new Thread(() -> {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                runOnUiThread(() -> Toast.makeText(this, "Не удалось открыть изображение", Toast.LENGTH_LONG).show());
                return;
            }
            int maxWidth = Math.max(1, getResources().getDisplayMetrics().widthPixels);
            int maxHeight = Math.max(1, getResources().getDisplayMetrics().heightPixels);
            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= maxWidth ||
                    bounds.outHeight / (sample * 2) >= maxHeight) sample *= 2;
            BitmapFactory.Options decode = new BitmapFactory.Options();
            decode.inSampleSize = sample;
            Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), decode);
            runOnUiThread(() -> {
                if (bitmap == null || isFinishing()) {
                    Toast.makeText(this, "Не удалось открыть изображение", Toast.LENGTH_LONG).show();
                    return;
                }
                ZoomableImageView image = new ZoomableImageView(this);
                image.setImageBitmap(bitmap);
                image.setBackgroundColor(Color.BLACK);
                image.setContentDescription("Фотография");
                FrameLayout viewerContent = new FrameLayout(this);
                viewerContent.addView(image, new FrameLayout.LayoutParams(-1, -1));
                android.app.Dialog viewer = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
                image.setOnClickListener(v -> viewer.dismiss());
                MaterialButton save = actionButton("Сохранить");
                FrameLayout.LayoutParams saveParams = new FrameLayout.LayoutParams(-2, dp(48), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                saveParams.bottomMargin = dp(24);
                viewerContent.addView(save, saveParams);
                save.setOnClickListener(v -> requestSaveFile(file));
                viewer.setContentView(viewerContent);
                viewer.show();
            });
        }, "burgundy-image-decode").start();
    }

    private void requestSaveFile(File file) {
        pendingSaveFile = file;
        String name = file.getName();
        if (name == null || name.trim().isEmpty()) name = "burgundy-media";
        saveFilePicker.launch(name);
    }

    private void saveDownloadedFile(Uri destination) {
        File source = pendingSaveFile;
        pendingSaveFile = null;
        if (destination == null || source == null) return;
        new Thread(() -> {
            try (InputStream input = new FileInputStream(source);
                 OutputStream output = getContentResolver().openOutputStream(destination, "w")) {
                if (output == null) throw new IOException("Could not open selected destination");
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                runOnUiThread(() -> Toast.makeText(this, "Файл сохранён", Toast.LENGTH_SHORT).show());
            } catch (IOException | SecurityException error) {
                android.util.Log.e("Burgundy", "Could not save downloaded file", error);
                runOnUiThread(() -> Toast.makeText(this, "Не удалось сохранить файл", Toast.LENGTH_LONG).show());
            }
        }, "burgundy-save-image").start();
    }

    private void showVideoViewer(File file) {
        showVideoViewer(file, 0);
    }

    private void showVideoViewer(File file, int startPositionMillis) {
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            VideoView video = new VideoView(this);
            MediaController controls = new MediaController(this);
            video.setMediaController(controls);
            controls.setAnchorView(video);
            video.setOnPreparedListener(player -> {
                int duration = player.getDuration();
                int safeStart = Math.max(0, startPositionMillis);
                if (duration > 0) safeStart = Math.min(safeStart, Math.max(0, duration - 250));
                if (safeStart > 0) video.seekTo(safeStart);
                video.start();
            });
            video.setVideoURI(uri);
            FrameLayout viewerContent = new FrameLayout(this);
            viewerContent.addView(video, new FrameLayout.LayoutParams(-1, -1));
            MaterialButton save = actionButton("Сохранить");
            FrameLayout.LayoutParams saveParams = new FrameLayout.LayoutParams(-2, dp(44), Gravity.TOP | Gravity.END);
            saveParams.setMargins(0, dp(20), dp(20), 0);
            viewerContent.addView(save, saveParams);
            save.setOnClickListener(v -> requestSaveFile(file));
            android.app.Dialog viewer = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            viewer.setContentView(viewerContent);
            video.setOnErrorListener((player, what, extra) -> {
                Toast.makeText(this, "Не удалось воспроизвести это видео", Toast.LENGTH_LONG).show();
                viewer.dismiss();
                return true;
            });
            viewer.setOnDismissListener(dialog -> video.stopPlayback());
            viewer.show();
        } catch (IllegalArgumentException error) {
            android.util.Log.e("Burgundy", "Downloaded video path is outside the configured provider paths", error);
            Toast.makeText(this, "Не удалось безопасно открыть видео", Toast.LENGTH_LONG).show();
        }
    }

    private void showAudioPlayer(File file) {
        showAudioPlayer(file, 0);
    }

    private void showAudioPlayer(File file, int startPositionMillis) {
        if (activeMediaDialog != null) activeMediaDialog.dismiss();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(12), dp(20), 0);
        TextView status = label(file.getName(), 13, MUTED, false);
        panel.addView(status);
        TextView durationLabel = label("0:00 / 0:00", 12, MUTED, false);
        durationLabel.setPadding(0, dp(8), 0, 0);
        panel.addView(durationLabel);
        SeekBar seekBar = new SeekBar(this);
        panel.addView(seekBar, new LinearLayout.LayoutParams(-1, dp(42)));
        MaterialButton toggle = actionButton("Подготовка…");
        panel.addView(toggle, fieldParams());
        MaterialButton save = actionButton("Сохранить файл");
        panel.addView(save, fieldParams());
        save.setOnClickListener(v -> requestSaveFile(file));
        android.app.Dialog dialog = new AlertDialog.Builder(this)
                .setTitle("Аудиосообщение")
                .setView(panel)
                .setNegativeButton("Закрыть", null)
                .create();
        MediaPlayer player = new MediaPlayer();
        boolean[] prepared = {false};
        boolean[] completed = {false};
        activeMediaPlayer = player;
        activeMediaDialog = dialog;
        try {
            player.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            player.setDataSource(file.getAbsolutePath());
            player.setOnPreparedListener(media -> {
                if (activeMediaPlayer != player) return;
                prepared[0] = true;
                int duration = media.getDuration();
                seekBar.setMax(Math.max(1, duration));
                int safeStart = Math.max(0, startPositionMillis);
                if (duration > 0) safeStart = Math.min(safeStart, Math.max(0, duration - 250));
                if (safeStart > 0) media.seekTo(safeStart);
                seekBar.setProgress(safeStart);
                durationLabel.setText(formatAudioTime(safeStart) + " / " + formatAudioTime(duration));
                toggle.setText("Пауза");
                media.start();
                audioProgressUpdate = new Runnable() {
                    @Override public void run() {
                        if (activeMediaPlayer != player) return;
                        if (media.isPlaying()) {
                            int position = media.getCurrentPosition();
                            seekBar.setProgress(position);
                            durationLabel.setText(formatAudioTime(position) + " / " + formatAudioTime(duration));
                            audioProgressHandler.postDelayed(this, 250);
                        }
                    }
                };
                audioProgressHandler.post(audioProgressUpdate);
            });
            player.setOnCompletionListener(media -> {
                if (activeMediaPlayer != player) return;
                completed[0] = true;
                toggle.setText("Повторить");
                seekBar.setProgress(seekBar.getMax());
                durationLabel.setText(formatAudioTime(media.getDuration()) + " / "
                        + formatAudioTime(media.getDuration()));
            });
            player.setOnErrorListener((media, what, extra) -> {
                if (activeMediaPlayer != player) return true;
                status.setText("Не удалось воспроизвести это аудио");
                toggle.setEnabled(false);
                return true;
            });
            toggle.setOnClickListener(v -> {
                if (!prepared[0]) return;
                if (player.isPlaying()) {
                    player.pause();
                    if (audioProgressUpdate != null) audioProgressHandler.removeCallbacks(audioProgressUpdate);
                    toggle.setText("Продолжить");
                } else {
                    if (completed[0]) {
                        player.seekTo(0);
                        seekBar.setProgress(0);
                        completed[0] = false;
                    }
                    player.start();
                    toggle.setText("Пауза");
                    if (audioProgressUpdate != null) {
                        audioProgressHandler.removeCallbacks(audioProgressUpdate);
                        audioProgressHandler.post(audioProgressUpdate);
                    }
                }
            });
            seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {}
                @Override public void onStartTrackingTouch(SeekBar bar) {}
                @Override public void onStopTrackingTouch(SeekBar bar) {
                    if (prepared[0]) player.seekTo(bar.getProgress());
                }
            });
            dialog.setOnDismissListener(ignored -> {
                if (audioProgressUpdate != null) audioProgressHandler.removeCallbacks(audioProgressUpdate);
                audioProgressUpdate = null;
                if (player == activeMediaPlayer) activeMediaPlayer = null;
                if (dialog == activeMediaDialog) activeMediaDialog = null;
                player.release();
            });
            dialog.show();
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            android.util.Log.e("Burgundy", "Could not prepare audio playback", error);
            if (dialog.isShowing()) {
                dialog.dismiss();
            } else {
                if (audioProgressUpdate != null) audioProgressHandler.removeCallbacks(audioProgressUpdate);
                audioProgressUpdate = null;
                activeMediaPlayer = null;
                activeMediaDialog = null;
                player.release();
            }
            Toast.makeText(this, "Не удалось открыть аудиофайл", Toast.LENGTH_LONG).show();
        }
    }

    private static String formatAudioTime(int milliseconds) {
        int seconds = Math.max(0, milliseconds / 1000);
        return String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60);
    }

    private void handleOpenChatIntent() {
        long chatId = getIntent() == null ? 0 : getIntent().getLongExtra(BurgundyApp.EXTRA_OPEN_CHAT_ID, 0);
        if (chatId == 0) return;
        getIntent().removeExtra(BurgundyApp.EXTRA_OPEN_CHAT_ID);
        td.openChatById(chatId);
    }

    private void handleDeepLinkIntent() {
        android.content.Intent intent = getIntent();
        if (intent == null || !"android.intent.action.VIEW".equals(intent.getAction())) return;
        Uri uri = intent.getData();
        if (uri == null) return;
        intent.setAction(null);
        intent.setData(null);
        String username = null;
        if ("tg".equals(uri.getScheme()) && "join".equals(uri.getHost())) {
            String invite = uri.getQueryParameter("invite");
            if (invite != null && !invite.trim().isEmpty()) {
                td.checkAndJoinInviteLink("https://t.me/+" + invite.trim());
                return;
            }
        } else if ("tg".equals(uri.getScheme()) && "resolve".equals(uri.getHost())) {
            username = uri.getQueryParameter("domain");
        } else if ("https".equals(uri.getScheme()) && "t.me".equals(uri.getHost())) {
            String path = uri.getPath();
            if (path != null) {
                String[] segments = path.split("/");
                if (segments.length > 1 && !segments[1].trim().isEmpty()) {
                    String segment = segments[1].trim();
                    if (segment.startsWith("+") || segment.startsWith("joinchat")) {
                        td.checkAndJoinInviteLink(uri.toString());
                        return;
                    }
                    username = segment;
                }
            }
        }
        if (username == null || username.trim().isEmpty()) {
            Toast.makeText(this, "Ссылка Telegram не содержит username", Toast.LENGTH_LONG).show();
            return;
        }
        td.searchPublicChat(username.replaceFirst("^@", "").trim());
    }

    private void handleSharedIntent() {
        android.content.Intent intent = getIntent();
        if (intent == null || !"android.intent.action.SEND".equals(intent.getAction())) return;
        pendingSharedText = intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT) == null
                ? null : intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT).toString();
        pendingSharedUri = intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM);
        if ((pendingSharedText == null || pendingSharedText.trim().isEmpty()) && pendingSharedUri == null) return;
        intent.setAction(null);
        intent.removeExtra(android.content.Intent.EXTRA_TEXT);
        intent.removeExtra(android.content.Intent.EXTRA_STREAM);
        if (allChats.isEmpty()) {
            Toast.makeText(this, "Нет чатов для отправки", Toast.LENGTH_LONG).show();
            pendingSharedText = null;
            pendingSharedUri = null;
            return;
        }
        String[] titles = new String[allChats.size()];
        for (int i = 0; i < allChats.size(); i++) titles[i] = allChats.get(i).title;
        new AlertDialog.Builder(this).setTitle("Отправить в")
                .setItems(titles, (dialog, index) -> {
                    ChatItem target = allChats.get(index);
                    if (pendingSharedText != null && !pendingSharedText.trim().isEmpty()) {
                        td.sendText(target.id, pendingSharedText.trim());
                        Toast.makeText(this, "Отправлено в «" + target.title + "»", Toast.LENGTH_SHORT).show();
                        pendingSharedText = null;
                    } else if (pendingSharedUri != null) {
                        sendSharedAttachment(target, pendingSharedUri);
                        pendingSharedUri = null;
                    }
                }).setNegativeButton("Отмена", (dialog, which) -> {
                    pendingSharedText = null;
                    pendingSharedUri = null;
                }).show();
    }

    private void sendSharedAttachment(ChatItem target, Uri uri) {
        attachmentIoExecutor.execute(() -> {
            File copy = null;
            try {
                String mimeType = getContentResolver().getType(uri);
                String extension = mimeType == null ? null
                        : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
                File outgoingDir = new File(getCacheDir(), "outgoing");
                if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                    throw new IOException("Could not create outgoing attachment directory");
                }
                copy = File.createTempFile("share-", extension == null ? ".bin" : "." + extension,
                        outgoingDir);
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(copy)) {
                    if (input == null) throw new IOException("Could not open shared file");
                    byte[] buffer = new byte[16 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                String uploadPath = copy.getAbsolutePath();
                td.trackOutgoingUploadFile(uploadPath);
                if ("image/gif".equals(mimeType)) td.sendAnimation(target.id, uploadPath, "");
                else if (mimeType != null && mimeType.startsWith("image/")) td.sendPhoto(target.id, uploadPath);
                else if (mimeType != null && mimeType.startsWith("video/")) td.sendVideo(target.id, uploadPath);
                else if (mimeType != null && mimeType.startsWith("audio/")) td.sendAudio(target.id, uploadPath);
                else td.sendDocument(target.id, uploadPath);
                runOnUiThread(() -> Toast.makeText(this,
                        "Отправлено в «" + target.title + "»", Toast.LENGTH_SHORT).show());
            } catch (IOException | SecurityException error) {
                android.util.Log.e("Burgundy", "Could not send shared attachment", error);
                if (copy != null && copy.exists() && !copy.delete()) {
                    android.util.Log.w("Burgundy", "Could not delete incomplete shared attachment copy");
                }
                runOnUiThread(() -> Toast.makeText(this,
                        "Не удалось отправить общий файл", Toast.LENGTH_LONG).show());
            }
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                        == PackageManager.PERMISSION_GRANTED) return;
        SharedPreferences state = getSharedPreferences("permission_state", MODE_PRIVATE);
        if (state.getBoolean("notifications_prompted", false)) return;
        new AlertDialog.Builder(this)
                .setTitle("Уведомления о сообщениях")
                .setMessage("Разрешите уведомления, чтобы видеть новые сообщения, когда Burgundy не открыто.")
                .setNegativeButton("Не сейчас", (dialog, which) ->
                        state.edit().putBoolean("notifications_prompted", true).apply())
                .setPositiveButton("Продолжить", (dialog, which) -> {
                    state.edit().putBoolean("notifications_prompted", true).apply();
                    notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
                }).show();
    }


    private void showLoading() {
        currentScreen = "loading";
        LinearLayout panel = new LinearLayout(this);
        panel.setGravity(Gravity.CENTER);
        panel.setOrientation(LinearLayout.VERTICAL);
        TextView logo = label("BURGUNDY", 25, TEXT, true);
        logo.setLetterSpacing(.18f);
        panel.addView(logo);
        TextView progress = label("Подключение…", 13, MUTED, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.topMargin = dp(18);
        panel.addView(progress, p);
        setContent(panel);
    }

    private void showAuth(TdLibManager.AuthStep step, String detail) {
        currentScreen = "auth";
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(28), dp(48), dp(28), dp(34));
        page.setBackgroundColor(BG);

        TextView mark = label("B", 30, TEXT, true);
        mark.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB34B70, 0xFF5B1832});
        circle.setShape(GradientDrawable.OVAL);
        mark.setBackground(circle);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(78), dp(78));
        mp.bottomMargin = dp(22);
        page.addView(mark, mp);

        TextView title = label("BURGUNDY", 23, TEXT, true);
        title.setLetterSpacing(.14f);
        page.addView(title);
        TextView tagline = label("Быстро. Безопасно. Стильно.", 13, MUTED, false);
        LinearLayout.LayoutParams taglineParams = new LinearLayout.LayoutParams(-2, -2);
        taglineParams.topMargin = dp(6);
        page.addView(tagline, taglineParams);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(22), dp(20), dp(20));
        form.setBackground(round(SURFACE, 24));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = dp(42);
        page.addView(form, fp);

        // Значения по умолчанию нужны компилятору: ветка OTHER_DEVICE
        // не использует поле ввода и кнопку, но switch не гарантирует их присваивание.
        String hint = "";
        String action = "";
        int inputType = android.text.InputType.TYPE_CLASS_TEXT;
        switch (step) {
            case PHONE: hint = "Номер телефона"; action = "Продолжить"; inputType = android.text.InputType.TYPE_CLASS_PHONE; break;
            case CODE: hint = "Код подтверждения"; action = "Подтвердить"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; break;
            case PASSWORD: hint = "Пароль Telegram"; action = "Войти"; inputType = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; break;
            case EMAIL: hint = "Электронная почта"; action = "Продолжить"; inputType = android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; break;
            case EMAIL_CODE: hint = "Код из письма"; action = "Подтвердить"; inputType = android.text.InputType.TYPE_CLASS_TEXT; break;
            case REGISTER: hint = "Имя"; action = "Продолжить"; break;
            case OTHER_DEVICE:
                TextView wait = label("Подтверди вход на другом устройстве", 14, MUTED, false);
                form.addView(wait);
                break;
            default: hint = ""; action = "";
        }

        if (step == TdLibManager.AuthStep.REGISTER) {
            EditText first = field("Имя", android.text.InputType.TYPE_CLASS_TEXT);
            EditText last = field("Фамилия", android.text.InputType.TYPE_CLASS_TEXT);
            form.addView(first, fieldParams());
            form.addView(last, fieldParams());
            MaterialButton button = actionButton(action);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(52));
            bp.topMargin = dp(18);
            form.addView(button, bp);
            button.setOnClickListener(v -> { td.submitRegistration(first.getText().toString(), last.getText().toString()); showLoading(); });
        } else if (step != TdLibManager.AuthStep.OTHER_DEVICE) {
            loginInput = field(hint, inputType);
            form.addView(loginInput, fieldParams());
            if ((step == TdLibManager.AuthStep.PASSWORD) && detail != null && !detail.isEmpty()) {
                TextView hintView = label(detail, 12, MUTED, false);
                LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
                hp.topMargin = dp(8);
                form.addView(hintView, hp);
            }
            MaterialButton button = actionButton(action);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(52));
            bp.topMargin = dp(18);
            form.addView(button, bp);
            button.setOnClickListener(v -> submitAuth(step));
            loginInput.setOnEditorActionListener((v, id, event) -> { submitAuth(step); return true; });
            if (step == TdLibManager.AuthStep.CODE) {
                TextView resend = label("Отправить код повторно", 13, MUTED, false);
                resend.setGravity(Gravity.CENTER);
                resend.setPadding(0, dp(16), 0, dp(2));
                resend.setOnClickListener(v -> startCodeResendTimer(resend));
                form.addView(resend);
            }
        }
        setContent(page);
    }

    private void showPrivacySettings() {
        String[] settings = {"Статус посещения", "Приглашения в группы", "Звонки",
                "Поиск по номеру", "Чёрный список"};
        String[] settingTypes = {
                "userPrivacySettingShowStatus",
                "userPrivacySettingAllowChatInvites",
                "userPrivacySettingAllowCalls",
                "userPrivacySettingAllowFindingByPhoneNumber"
        };
        new AlertDialog.Builder(this).setTitle("Приватность").setItems(settings, (settingDialog, settingIndex) -> {
            if (settingIndex == 4) {
                td.getBlockedUsers();
                return;
            }
            new AlertDialog.Builder(this).setTitle(settings[settingIndex])
                    .setItems(new String[]{"Все", "Только контакты"}, (audienceDialog, audienceIndex) -> {
                        td.setPrivacy(settingTypes[settingIndex], audienceIndex == 1);
                        Toast.makeText(this, "Настройка отправлена в Telegram", Toast.LENGTH_SHORT).show();
                    }).show();
        }).show();
    }

    private void showActiveSessions() {
        new AlertDialog.Builder(this).setTitle("Активные сеансы")
                .setItems(new String[]{"Показать устройства", "Завершить все остальные сеансы"}, (dialog, which) -> {
                    if (which == 0) td.getActiveSessions();
                    else new AlertDialog.Builder(this)
                            .setMessage("Завершить все другие сеансы?")
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Завершить", (confirm, selected) -> td.terminateAllOtherSessions())
                            .show();
                }).show();
    }

    private void showPushSetup() {
        SharedPreferences prefs = getSharedPreferences("burgundy_push", MODE_PRIVATE);
        String savedToken = prefs.getString("push_token", "");
        String status = savedToken.isEmpty()
                ? "Токен FCM не зарегистрирован."
                : "Токен FCM зарегистрирован в TDLib.";
        new AlertDialog.Builder(this).setTitle("Push-уведомления")
                .setMessage(status + "\n\nДля автоматической доставки нужен Firebase-проект и google-services.json.")
                .setNegativeButton("Закрыть", null)
                .setNeutralButton("Убрать регистрацию", (dialog, which) -> td.unregisterPushToken())
                .setPositiveButton("Ввести токен", (dialog, which) -> {
                    EditText token = field("FCM registration token",
                            android.text.InputType.TYPE_CLASS_TEXT);
                    new AlertDialog.Builder(this).setTitle("FCM-токен").setView(token)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Зарегистрировать", (tokenDialog, action) -> {
                                if (token.getText().toString().trim().isEmpty()) {
                                    Toast.makeText(this, "Введите FCM-токен",
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }
                                td.registerPushToken(token.getText().toString());
                                Toast.makeText(this, "Регистрируем устройство в TDLib",
                                        Toast.LENGTH_SHORT).show();
                            }).show();
                }).show();
    }

    private void showDeleteAccount() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), 0);
        EditText password = field("Пароль двухэтапной проверки",
                android.text.InputType.TYPE_CLASS_TEXT |
                        android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText reason = field("Причина (необязательно)", android.text.InputType.TYPE_CLASS_TEXT);
        form.addView(password, fieldParams());
        form.addView(reason, fieldParams());
        new AlertDialog.Builder(this).setTitle("Удалить аккаунт")
                .setMessage("Это необратимо удалит аккаунт и данные Telegram на серверах.")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, which) ->
                        td.deleteAccount(password.getText().toString(), reason.getText().toString()))
                .show();
    }

    private void showMemoryAndCache() {
        long cacheBytes = directorySize(getCacheDir());
        String cacheSize = android.text.format.Formatter.formatShortFileSize(this, cacheBytes);
        new AlertDialog.Builder(this).setTitle("Память и кэш")
                .setMessage("Временный кэш приложения: " + cacheSize
                        + "\n\nОчистка удалит временные медиа и записи, не удаляя сообщения Telegram.")
                .setNegativeButton("Закрыть", null)
                .setPositiveButton("Очистить кэш", (dialog, which) -> clearAppCache())
                .show();
    }

    private static long directorySize(File directory) {
        if (directory == null || !directory.exists()) return 0;
        long size = 0;
        File[] files = directory.listFiles();
        if (files == null) return 0;
        for (File file : files) {
            if (file.isDirectory()) size += directorySize(file);
            else size += file.length();
        }
        return size;
    }

    private void clearAppCache() {
        new Thread(() -> {
            int deleted = deleteCacheDirectory(getCacheDir());
            runOnUiThread(() -> Toast.makeText(this,
                    deleted > 0 ? "Кэш очищен" : "Кэш уже пуст", Toast.LENGTH_SHORT).show());
        }, "burgundy-cache-cleaner").start();
    }

    private static int deleteCacheDirectory(File directory) {
        if (directory == null || !directory.exists()) return 0;
        int deleted = 0;
        File[] files = directory.listFiles();
        if (files == null) return 0;
        for (File file : files) {
            if (file.isDirectory()) deleted += deleteCacheDirectory(file);
            if (file.delete()) deleted++;
        }
        return deleted;
    }

    private void submitAuth(TdLibManager.AuthStep step) {
        String value = loginInput == null ? "" : loginInput.getText().toString().trim();
        if (value.isEmpty()) { loginInput.setError("Введите значение"); return; }
        switch (step) {
            case PHONE: td.submitPhone(value); break;
            case CODE: td.submitCode(value); break;
            case PASSWORD: td.submitPassword(value); break;
            case EMAIL: td.submitEmail(value); break;
            case EMAIL_CODE: td.submitEmailCode(value); break;
            default: return;
        }
        showLoading();
    }

    private void startCodeResendTimer(TextView resend) {
        if (Boolean.TRUE.equals(resend.getTag())) return;
        resend.setTag(true);
        td.resendCode();
        resend.setEnabled(false);
        resend.setTextColor(MUTED);
        resendHandler.postDelayed(new Runnable() {
            int seconds = 30;
            @Override public void run() {
                if (seconds > 0) {
                    resend.setText("Повторно через " + seconds + " сек.");
                    seconds--;
                    resendHandler.postDelayed(this, 1000);
                } else {
                    resend.setTag(false);
                    resend.setEnabled(true);
                    resend.setText("Отправить код повторно");
                    resend.setTextColor(MUTED);
                }
            }
        }, 0);
    }

    private void showHome() {
        topicDialogDismiss();
        td.closeMessageSearch();
        currentScreen = "home";
        currentChat = null;
        currentForumTopicId = 0;
        currentForumTopicName = "";
        activeChatStatus = null;
        activeChatAvatarFrame = null;
        activeChatAvatarPhoto = null;
        activeChatAvatarInitials = null;
        activeChatAvatarChatId = 0;
        activeChatAvatarFileId = 0;
        profileReturnAction = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF08090B, BG, BG}));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(22), dp(22), dp(22), dp(14));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("Чаты", 28, TEXT, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView globalSearch = new ImageView(this);
        globalSearch.setImageResource(R.drawable.ic_search);
        globalSearch.setContentDescription("Поиск сообщений");
        globalSearch.setPadding(dp(10), dp(10), dp(10), dp(10));
        globalSearch.setBackground(round(SURFACE_2, 18));
        LinearLayout.LayoutParams globalSearchParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        globalSearchParams.rightMargin = dp(12);
        titleRow.addView(globalSearch, globalSearchParams);
        globalSearch.setOnClickListener(v -> showGlobalMessageSearch());
        TextView brand = label("BURGUNDY", 10, ACCENT_LIGHT, true);
        brand.setLetterSpacing(.16f);
        titleRow.addView(brand);
        header.addView(titleRow);
        TextView subtitle = label("Ваши разговоры — в одном месте", 13, MUTED, false);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
        subParams.topMargin = dp(4);
        header.addView(subtitle, subParams);
        page.addView(header);

        EditText search = field("Поиск по чатам", android.text.InputType.TYPE_CLASS_TEXT);
        if (chatListViewModel != null && !chatListViewModel.snapshot().query.isEmpty()) {
            search.setText(chatListViewModel.snapshot().query);
            search.setSelection(search.length());
        }
        search.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0);
        search.setCompoundDrawablePadding(dp(10));
        search.setPadding(dp(16), dp(4), dp(16), dp(4));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(48));
        searchParams.setMargins(dp(20), 0, dp(20), dp(16));
        page.addView(search, searchParams);

        HorizontalScrollView filterScroll = new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters = new LinearLayout(this);
        filters.setPadding(dp(20), 0, dp(20), 0);
        String[] filterTitles = {"Все", "Личные", "Группы", "Каналы", "Непрочитанные", "Архив"};
        List<TextView> filterChips = new ArrayList<>();
        for (int i = 0; i < filterTitles.length; i++) {
            final int filter = i;
            TextView chip = label(filterTitles[i], 12, i == selectedChatFilter ? TEXT : MUTED, i == selectedChatFilter);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setBackground(round(i == selectedChatFilter ? ACCENT : SURFACE_2, 20));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(34));
            chipParams.rightMargin = dp(8);
            filters.addView(chip, chipParams);
            filterChips.add(chip);
            chip.setOnClickListener(v -> {
                selectedChatFilter = filter;
                if (filter < 100) activeServerFolderId = -1;
                if (chatListViewModel != null) {
                    chatListViewModel.setFilter(filter, activeServerFolderId);
                } else if (chatAdapter != null) {
                    chatAdapter.setItems(allChats);
                }
                chatCount.setText(String.valueOf(chatAdapter == null ? 0 : chatAdapter.getItemCount()));
                for (int j = 0; j < filterChips.size(); j++) {
                    boolean selected = j == filter;
                    filterChips.get(j).setTextColor(selected ? TEXT : MUTED);
                    filterChips.get(j).setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
                    filterChips.get(j).setBackground(round(selected ? ACCENT : SURFACE_2, 20));
                }
                for (int k = 0; k < filters.getChildCount(); k++) {
                    View child = filters.getChildAt(k);
                    if (child instanceof TextView && !filterChips.contains(child)) {
                        TextView childText = (TextView) child;
                        childText.setTextColor(MUTED);
                        childText.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
                        childText.setBackground(round(SURFACE_2, 20));
                    }
                }
                emptyChats.setVisibility(chatAdapter != null && chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                if (chatAdapter != null && chatAdapter.getItemCount() == 0) emptyChats.setText("Ничего не найдено");
            });
        }
        int folderIndex = 0;
        for (ChatFolderItem folder : new ArrayList<>(chatFolders)) {
            final int folderFilter = 100 + folderIndex++;
            final int folderId = folder.id;
            TextView chip = label(folder.name, 12,
                    folderId == activeServerFolderId ? TEXT : MUTED,
                    folderId == activeServerFolderId);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setBackground(round(folderId == activeServerFolderId ? ACCENT : SURFACE_2, 20));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(34));
            chipParams.rightMargin = dp(8);
            filters.addView(chip, chipParams);
            filterChips.add(chip);
            chip.setOnLongClickListener(v -> {
                showEditChatFolder(folder);
                return true;
            });
            chip.setOnClickListener(v -> {
                selectedChatFilter = folderFilter;
                activeServerFolderId = folderId;
                if (chatListViewModel != null) {
                    chatListViewModel.setFilter(folderFilter, folderId);
                    chatListViewModel.loadFolder(folderId);
                } else {
                    td.loadChatFolderChats(folderId);
                    if (chatAdapter != null) chatAdapter.setItems(allChats);
                }
                chatCount.setText(String.valueOf(chatAdapter == null ? 0 : chatAdapter.getItemCount()));
                for (TextView baseChip : filterChips) {
                    boolean selected = baseChip == chip;
                    baseChip.setTextColor(selected ? TEXT : MUTED);
                    baseChip.setTypeface(Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
                    baseChip.setBackground(round(selected ? ACCENT : SURFACE_2, 20));
                }
                emptyChats.setVisibility(chatAdapter != null && chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                if (chatAdapter != null && chatAdapter.getItemCount() == 0) emptyChats.setText("В папке пока нет чатов");
            });
        }
        TextView addFolder = label("+ Папка", 12, ACCENT_LIGHT, true);
        addFolder.setGravity(Gravity.CENTER);
        addFolder.setPadding(dp(14), 0, dp(14), 0);
        addFolder.setBackground(round(SURFACE_2, 20));
        LinearLayout.LayoutParams addFolderParams = new LinearLayout.LayoutParams(-2, dp(34));
        filters.addView(addFolder, addFolderParams);
        addFolder.setOnClickListener(v -> showCreateChatFolder());
        filterScroll.addView(filters);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, dp(38));
        filterParams.bottomMargin = dp(12);
        page.addView(filterScroll, filterParams);

        List<ChatItem> initialVisibleChats = chatListViewModel == null
                ? allChats : chatListViewModel.snapshot().visibleChats;
        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        section.setPadding(dp(22), 0, dp(22), dp(8));
        TextView sectionTitle = label("ВСЕ СООБЩЕНИЯ", 10, MUTED, true);
        sectionTitle.setLetterSpacing(.12f);
        section.addView(sectionTitle, new LinearLayout.LayoutParams(0, -2, 1));
        chatCount = label(String.valueOf(initialVisibleChats.size()), 11, MUTED, false);
        section.addView(chatCount);
        page.addView(section);

        chatList = new RecyclerView(this);
        chatList.setLayoutManager(new LinearLayoutManager(this));
        chatList.setClipToPadding(false);
        chatList.setPadding(0, dp(2), 0, dp(14));
        chatAdapter = new ChatAdapter(initialVisibleChats, item -> openConversation(item));
        chatList.setAdapter(chatAdapter);
        chatList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@androidx.annotation.NonNull RecyclerView recyclerView,
                                             int dx, int dy) {
                if (dy <= 0 || chatAdapter == null) return;
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (!(manager instanceof LinearLayoutManager)) return;
                int lastVisible = ((LinearLayoutManager) manager).findLastVisibleItemPosition();
                int count = chatAdapter.getItemCount();
                if (count > 0 && lastVisible >= count - 8) {
                    // The ViewModel routes paging to the corresponding official TDLib list.
                    // Do not require 30 visible rows: filtered folders may have fewer items per page.
                    if (chatListViewModel != null) chatListViewModel.requestNextPage();
                }
            }
        });
        FrameLayout listFrame = new FrameLayout(this);
        listFrame.addView(chatList, new FrameLayout.LayoutParams(-1, -1));
        emptyChats = label("Здесь пока тихо\nНайдите собеседника по имени пользователя", 14, MUTED, false);
        emptyChats.setGravity(Gravity.CENTER);
        emptyChats.setLineSpacing(dp(5), 1f);
        emptyChats.setVisibility(allChats.isEmpty() ? View.VISIBLE : View.GONE);
        listFrame.addView(emptyChats, new FrameLayout.LayoutParams(-1, -1));
        page.addView(listFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (chatListViewModel != null) chatListViewModel.setQuery(s.toString());
                if (chatAdapter != null) {
                    if (chatListViewModel == null) chatAdapter.setItems(allChats);
                    chatCount.setText(String.valueOf(chatAdapter.getItemCount()));
                    emptyChats.setText(chatAdapter.getItemCount() == 0 && !allChats.isEmpty()
                            ? "Ничего не найдено" : "Здесь пока тихо\nНайдите собеседника по имени пользователя");
                    emptyChats.setVisibility(chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        addBottomNavigation(page, 2);

        FrameLayout holder = new FrameLayout(this);
        holder.addView(page);
        MaterialButton fab = new MaterialButton(this);
        fab.setText("+"); fab.setTextSize(25); fab.setTextColor(Color.WHITE);
        fab.setInsetTop(0); fab.setInsetBottom(0); fab.setMinWidth(0); fab.setMinimumWidth(0);
        fab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        fab.setCornerRadius(dp(30));
        FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.END | Gravity.BOTTOM);
        f.setMargins(0, 0, dp(22), dp(88));
        holder.addView(fab, f);
        fab.setOnClickListener(v -> showCreateDialog());
        setContent(holder);
    }

    private void showGlobalMessageSearch() {
        td.closeMessageSearch();
        currentScreen = "global_search";
        currentChat = null;
        activeMessageSearchQuery = "";
        if (messageSearchRunnable != null) messageSearchHandler.removeCallbacks(messageSearchRunnable);

        LinearLayout page = basePage();
        addHeader(page, "Поиск сообщений", () -> {
            td.closeMessageSearch();
            showHome();
        });

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(dp(18), dp(6), dp(18), dp(10));
        EditText query = field("Поиск по всем облачным чатам", android.text.InputType.TYPE_CLASS_TEXT);
        query.setSingleLine(true);
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        LinearLayout.LayoutParams queryParams = new LinearLayout.LayoutParams(0, dp(50), 1f);
        queryParams.rightMargin = dp(8);
        searchRow.addView(query, queryParams);
        MaterialButton submit = new MaterialButton(this);
        submit.setText("Найти");
        submit.setAllCaps(false);
        submit.setTextColor(Color.WHITE);
        submit.setCornerRadius(dp(15));
        submit.setMinWidth(dp(68));
        submit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        searchRow.addView(submit, new LinearLayout.LayoutParams(-2, dp(48)));
        page.addView(searchRow);

        TextView note = label("Поиск выполняется на серверах Telegram. Секретные чаты в глобальные результаты не входят.",
                11, MUTED, false);
        note.setPadding(dp(20), 0, dp(20), dp(10));
        page.addView(note);

        FrameLayout resultsFrame = new FrameLayout(this);
        messageSearchList = new RecyclerView(this);
        messageSearchList.setLayoutManager(new LinearLayoutManager(this));
        messageSearchList.setClipToPadding(false);
        messageSearchList.setPadding(0, dp(2), 0, dp(18));
        messageSearchAdapter = new MessageSearchAdapter();
        messageSearchList.setAdapter(messageSearchAdapter);
        messageSearchList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@androidx.annotation.NonNull RecyclerView recyclerView,
                                             int dx, int dy) {
                if (dy <= 0 || messageSearchAdapter == null || messageSearchAdapter.getItemCount() == 0) return;
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (manager instanceof LinearLayoutManager) {
                    int last = ((LinearLayoutManager) manager).findLastVisibleItemPosition();
                    if (last >= messageSearchAdapter.getItemCount() - 6) {
                        td.loadMoreMessageSearchResults();
                    }
                }
            }
        });
        resultsFrame.addView(messageSearchList, new FrameLayout.LayoutParams(-1, -1));
        messageSearchEmpty = label("Введите запрос для поиска", 14, MUTED, false);
        messageSearchEmpty.setGravity(Gravity.CENTER);
        messageSearchEmpty.setPadding(dp(28), dp(18), dp(28), dp(18));
        resultsFrame.addView(messageSearchEmpty, new FrameLayout.LayoutParams(-1, -1));
        page.addView(resultsFrame, new LinearLayout.LayoutParams(-1, 0, 1f));

        Runnable submitSearch = () -> {
            String value = query.getText().toString().trim();
            if (value.isEmpty()) {
                activeMessageSearchQuery = "";
                td.closeMessageSearch();
                if (messageSearchAdapter != null) messageSearchAdapter.setItems(Collections.emptyList());
                clearMessageSearchErrorAction();
                messageSearchEmpty.setText("Введите запрос для поиска");
                messageSearchEmpty.setVisibility(View.VISIBLE);
                return;
            }
            activeMessageSearchQuery = value;
            messageSearchAdapter.setItems(Collections.emptyList());
            clearMessageSearchErrorAction();
            messageSearchEmpty.setText("Ищем сообщения…");
            messageSearchEmpty.setVisibility(View.VISIBLE);
            td.searchMessages(value);
        };
        submit.setOnClickListener(v -> {
            if (messageSearchRunnable != null) messageSearchHandler.removeCallbacks(messageSearchRunnable);
            submitSearch.run();
        });
        query.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                if (messageSearchRunnable != null) messageSearchHandler.removeCallbacks(messageSearchRunnable);
                submitSearch.run();
                return true;
            }
            return false;
        });
        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable value) {
                if (messageSearchRunnable != null) messageSearchHandler.removeCallbacks(messageSearchRunnable);
                String clean = value.toString().trim();
                if (clean.isEmpty()) {
                    activeMessageSearchQuery = "";
                    td.closeMessageSearch();
                    if (messageSearchAdapter != null) messageSearchAdapter.setItems(Collections.emptyList());
                    clearMessageSearchErrorAction();
                    messageSearchEmpty.setText("Введите запрос для поиска");
                    messageSearchEmpty.setVisibility(View.VISIBLE);
                    return;
                }
                activeMessageSearchQuery = "";
                messageSearchRunnable = submitSearch::run;
                messageSearchHandler.postDelayed(messageSearchRunnable, 420L);
            }
        });
        setContent(page);
        query.requestFocus();
    }

    private void showCalls() {
        currentScreen = "calls";
        currentChat = null;
        callsMissedOnly = false;
        LinearLayout page = basePage();
        addHeader(page, "Звонки", this::showHome);

        LinearLayout filters = new LinearLayout(this);
        filters.setGravity(Gravity.CENTER_VERTICAL);
        filters.setPadding(dp(18), dp(4), dp(18), dp(12));
        TextView all = label("Все", 13, TEXT, true);
        TextView missed = label("Пропущенные", 13, MUTED, false);
        all.setGravity(Gravity.CENTER);
        missed.setGravity(Gravity.CENTER);
        all.setBackground(round(SURFACE_2, 18));
        missed.setBackground(round(BG, 18));
        all.setPadding(dp(18), 0, dp(18), 0);
        missed.setPadding(dp(18), 0, dp(18), 0);
        filters.addView(all, new LinearLayout.LayoutParams(-2, dp(38)));
        LinearLayout.LayoutParams missedParams = new LinearLayout.LayoutParams(-2, dp(38));
        missedParams.leftMargin = dp(8);
        filters.addView(missed, missedParams);
        all.setOnClickListener(v -> {
            callsMissedOnly = false;
            all.setBackground(round(SURFACE_2, 18));
            missed.setBackground(round(BG, 18));
            all.setTextColor(TEXT); missed.setTextColor(MUTED);
            if (callsEmpty != null) { callsEmpty.setText("Загружаем историю…"); callsEmpty.setVisibility(View.VISIBLE); }
            td.loadCallHistory(false);
        });
        missed.setOnClickListener(v -> {
            callsMissedOnly = true;
            missed.setBackground(round(SURFACE_2, 18));
            all.setBackground(round(BG, 18));
            missed.setTextColor(TEXT); all.setTextColor(MUTED);
            if (callsEmpty != null) { callsEmpty.setText("Загружаем пропущенные…"); callsEmpty.setVisibility(View.VISIBLE); }
            td.loadCallHistory(true);
        });
        page.addView(filters);
        TextView section = label("НЕДАВНИЕ ЗВОНКИ", 10, MUTED, true);
        section.setLetterSpacing(.12f);
        section.setPadding(dp(22), dp(4), dp(22), dp(8));
        page.addView(section);

        FrameLayout frame = new FrameLayout(this);
        callsList = new RecyclerView(this);
        callsList.setLayoutManager(new LinearLayoutManager(this));
        callsList.setClipToPadding(false);
        callsList.setPadding(0, dp(2), 0, dp(16));
        callsAdapter = new CallsAdapter();
        callsList.setAdapter(callsAdapter);
        callsList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@androidx.annotation.NonNull RecyclerView recyclerView,
                                             int dx, int dy) {
                if (dy <= 0 || callsAdapter == null || callsAdapter.getItemCount() == 0) return;
                RecyclerView.LayoutManager manager = recyclerView.getLayoutManager();
                if (manager instanceof LinearLayoutManager) {
                    int last = ((LinearLayoutManager) manager).findLastVisibleItemPosition();
                    if (last >= callsAdapter.getItemCount() - 6) td.loadMoreCallHistory();
                }
            }
        });
        frame.addView(callsList, new FrameLayout.LayoutParams(-1, -1));
        callsEmpty = label("Загружаем историю звонков…", 14, MUTED, false);
        callsEmpty.setGravity(Gravity.CENTER);
        frame.addView(callsEmpty, new FrameLayout.LayoutParams(-1, -1));
        page.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView note = label("Показана история звонков, сохранённая в Telegram. Голосовые и видеосоединения в этой сборке ещё не подключены.",
                11, MUTED, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(dp(28), dp(8), dp(28), dp(14));
        page.addView(note);
        addBottomNavigation(page, 1);
        setContent(page);
        td.loadCallHistory(false);
    }

    private void showContacts() {
        clearPendingUserProfileRequest();
        currentScreen = "contacts";
        currentChat = null;
        contactsSearchQuery = "";
        if (contactsSearchRunnable != null) contactsSearchHandler.removeCallbacks(contactsSearchRunnable);

        LinearLayout page = basePage();
        addHeader(page, "Контакты", this::showHome);
        EditText query = field("Поиск по имени или username", android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams queryParams = new LinearLayout.LayoutParams(-1, dp(52));
        queryParams.setMargins(dp(18), dp(8), dp(18), dp(10));
        page.addView(query, queryParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(dp(20), 0, dp(20), dp(10));
        TextView invite = label("Пригласить", 14, ACCENT_LIGHT, true);
        invite.setGravity(Gravity.CENTER_VERTICAL);
        invite.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_person_add, 0, 0, 0);
        invite.setCompoundDrawablePadding(dp(10));
        actions.addView(invite, new LinearLayout.LayoutParams(0, dp(42), 1));
        invite.setOnClickListener(v -> {
            android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT,
                            "Давай общаться в Burgundy Messenger.");
            startActivity(android.content.Intent.createChooser(share, "Пригласить через"));
        });
        TextView add = label("Добавить", 14, ACCENT_LIGHT, true);
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(12), 0, dp(12), 0);
        add.setBackground(round(SURFACE_2, 16));
        actions.addView(add, new LinearLayout.LayoutParams(-2, dp(38)));
        add.setOnClickListener(v -> showAddContactDialog());
        page.addView(actions);

        FrameLayout listFrame = new FrameLayout(this);
        contactsList = new RecyclerView(this);
        contactsList.setLayoutManager(new LinearLayoutManager(this));
        contactsList.setClipToPadding(false);
        contactsList.setPadding(0, dp(2), 0, dp(20));
        contactsList.setItemAnimator(new androidx.recyclerview.widget.DefaultItemAnimator());
        contactsAdapter = new ContactsAdapter();
        contactsList.setAdapter(contactsAdapter);
        listFrame.addView(contactsList, new FrameLayout.LayoutParams(-1, -1));
        contactsEmpty = label("Загружаем контакты…", 14, MUTED, false);
        contactsEmpty.setGravity(Gravity.CENTER);
        contactsEmpty.setVisibility(View.VISIBLE);
        listFrame.addView(contactsEmpty, new FrameLayout.LayoutParams(-1, -1));
        page.addView(listFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                contactsSearchQuery = value == null ? "" : value.toString().trim();
                if (contactsSearchRunnable != null) contactsSearchHandler.removeCallbacks(contactsSearchRunnable);
                contactsSearchRunnable = () -> {
                    if (!"contacts".equals(currentScreen)) return;
                    if (contactsSearchQuery.isEmpty()) td.getContacts();
                    else td.searchContacts(contactsSearchQuery);
                };
                contactsSearchHandler.postDelayed(contactsSearchRunnable, 320L);
            }
            @Override public void afterTextChanged(Editable value) {}
        });
        setContent(page);
        td.getContacts();
    }

    private void showReportUser(UserItem user) {
        new AlertDialog.Builder(this).setTitle("Пожаловаться")
                .setItems(new String[]{"Спам", "Насилие", "Порнография",
                        "Персональные данные", "Другое"}, (dialog, index) -> {
                    String reason = index == 0 ? "spam"
                            : index == 1 ? "violence"
                            : index == 2 ? "pornography"
                            : index == 3 ? "personal" : "custom";
                    EditText details = field("Комментарий (необязательно)",
                            android.text.InputType.TYPE_CLASS_TEXT |
                                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    new AlertDialog.Builder(this).setTitle("Описание жалобы").setView(details)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Отправить", (detailsDialog, which) -> {
                                td.reportUser(user.id, reason, details.getText().toString());
                                Toast.makeText(this, "Отправляем жалобу", Toast.LENGTH_SHORT).show();
                            }).show();
                }).show();
    }

    private void showUserProfile(UserItem user) {
        showUserProfile(user, this::showContacts);
    }

    private void showUserProfile(UserItem user, Runnable backAction) {
        if (user == null) return;
        boolean openedFromChat = "chat".equals(currentScreen);
        currentScreen = "user_profile";
        if (openedFromChat) {
            activeChatStatus = null;
            activeChatTitle = null;
            activeChatSendButton = null;
            activeForumTopicClosed = false;
            activeChatAvatarFrame = null;
            activeChatAvatarPhoto = null;
            activeChatAvatarInitials = null;
            activeChatAvatarChatId = 0;
            activeChatAvatarFileId = 0;
        }
        viewedUserId = user.id;
        profileReturnAction = backAction == null ? this::showContacts : backAction;
        LinearLayout page = basePage();
        addHeader(page, "Профиль", () -> {
            Runnable back = profileReturnAction;
            profileReturnAction = null;
            if (back != null) back.run();
            else showContacts();
        });
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setBackground(round(SURFACE, 20));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.setMargins(dp(18), dp(18), dp(18), 0);
        page.addView(card, cardParams);
        FrameLayout avatarFrame = new FrameLayout(this);
        avatarFrame.setBackground(avatarBackground(user.name));
        TextView avatarInitials = label(initials(user.name), 26, TEXT, true);
        avatarInitials.setGravity(Gravity.CENTER);
        avatarFrame.addView(avatarInitials, new FrameLayout.LayoutParams(-1, -1));
        ImageView avatarImage = new ImageView(this);
        avatarImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatarImage.setClipToOutline(true);
        avatarFrame.addView(avatarImage, new FrameLayout.LayoutParams(-1, -1));
        String avatarPath = user.avatarPath;
        if ((avatarPath == null || avatarPath.isEmpty()) && user.avatarFileId > 0) {
            avatarPath = chatAvatarPaths.get(user.avatarFileId);
        }
        if (avatarPath != null && !avatarPath.isEmpty() && new File(avatarPath).isFile()) {
            Bitmap avatarBitmap = BitmapFactory.decodeFile(avatarPath);
            if (avatarBitmap != null) {
                avatarImage.setImageBitmap(avatarBitmap);
                avatarInitials.setVisibility(View.GONE);
            } else avatarImage.setVisibility(View.GONE);
        } else avatarImage.setVisibility(View.GONE);
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(92), dp(92));
        avatarParams.gravity = Gravity.CENTER_HORIZONTAL;
        avatarParams.bottomMargin = dp(16);
        card.addView(avatarFrame, 0, avatarParams);
        avatarFrame.setContentDescription("Открыть историю фотографий профиля");
        avatarFrame.setOnClickListener(v -> openProfilePhotoGallery(user.id));
        TextView name = label(user.name, 22, TEXT, true);
        card.addView(name);
        if (!user.username.isEmpty()) {
            TextView username = label("@" + user.username, 14, ACCENT_LIGHT, false);
            LinearLayout.LayoutParams usernameParams = new LinearLayout.LayoutParams(-1, -2);
            usernameParams.topMargin = dp(6);
            card.addView(username, usernameParams);
        }
        if (!user.phoneNumber.isEmpty()) {
            TextView phone = label(user.phoneNumber, 14, MUTED, false);
            LinearLayout.LayoutParams phoneParams = new LinearLayout.LayoutParams(-1, -2);
            phoneParams.topMargin = dp(8);
            card.addView(phone, phoneParams);
        }
        viewedUserBio = label("Загружаем описание…", 14, MUTED, false);
        viewedUserBio.setPadding(0, dp(14), 0, dp(14));
        card.addView(viewedUserBio);
        MaterialButton message = actionButton("Написать");
        card.addView(message, fieldParams());
        message.setOnClickListener(v -> td.createPrivateChat(user.id));
        MaterialButton secret = actionButton("Секретный чат");
        card.addView(secret, fieldParams());
        secret.setOnClickListener(v -> td.createSecretChat(user.id));
        MaterialButton block = actionButton("Заблокировать");
        card.addView(block, fieldParams());
        block.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Блокировка")
                .setMessage("Заблокировать " + user.name + "?")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Заблокировать", (dialog, which) ->
                        td.setMessageSenderBlocked(user.id, true))
                .show());
        MaterialButton report = actionButton("Пожаловаться");
        card.addView(report, fieldParams());
        report.setOnClickListener(v -> showReportUser(user));
        if (!user.username.isEmpty()) {
            MaterialButton share = actionButton("Поделиться профилем");
            card.addView(share, fieldParams());
            share.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(android.content.Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, "https://t.me/" + user.username);
                startActivity(android.content.Intent.createChooser(intent, "Поделиться профилем"));
            });
        }
        setContent(page);
        td.getUserBio(user.id);
    }

    private void showAddContactDialog() {
        EditText username = field("@username", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Добавить контакт").setView(username)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Найти и добавить", (dialog, which) ->
                        td.addContactByUsername(username.getText().toString()))
                .show();
    }

    /** One-time migration keeps folders created by older Burgundy versions. */
    private void migrateLegacyFoldersToServer() {
        if (legacyFolderMigrationStarted) return;
        legacyFolderMigrationStarted = true;
        SharedPreferences prefs = getSharedPreferences("burgundy_folders", MODE_PRIVATE);
        Set<String> entries = prefs.getStringSet("folders", Collections.emptySet());
        if (entries.isEmpty()) return;
        Set<String> migrated = new HashSet<>(prefs.getStringSet("server_migrated_folders", Collections.emptySet()));
        List<Map.Entry<String, List<Long>>> pending = new ArrayList<>();
        for (String entry : entries) {
            if (entry == null) continue;
            int separator = entry.indexOf('|');
            if (separator <= 0) continue;
            String name = entry.substring(0, separator).trim();
            if (name.isEmpty() || migrated.contains(name)) continue;
            boolean alreadyOnServer = false;
            for (ChatFolderItem folder : chatFolders) {
                if (folder.name.equalsIgnoreCase(name)) {
                    alreadyOnServer = true;
                    break;
                }
            }
            if (alreadyOnServer) {
                migrated.add(name);
                continue;
            }
            List<Long> ids = new ArrayList<>();
            String encodedIds = entry.substring(separator + 1);
            if (!encodedIds.isEmpty()) for (String encoded : encodedIds.split(",")) {
                try { ids.add(Long.parseLong(encoded)); }
                catch (NumberFormatException ignored) { }
            }
            if (name.length() <= 12 && !name.contains("\n")) {
                pending.add(new java.util.AbstractMap.SimpleImmutableEntry<>(name, ids));
            }
        }
        prefs.edit().putStringSet("server_migrated_folders", migrated).apply();
        migrateLegacyFolderAt(pending, 0, migrated, prefs);
    }

    private void migrateLegacyFolderAt(List<Map.Entry<String, List<Long>>> pending, int index,
                                       Set<String> migrated, SharedPreferences prefs) {
        if (index >= pending.size()) {
            prefs.edit().putStringSet("server_migrated_folders", new HashSet<>(migrated)).apply();
            return;
        }
        Map.Entry<String, List<Long>> folder = pending.get(index);
        WeakReference<MainActivity> activityReference = new WeakReference<>(this);
        td.createChatFolder(folder.getKey(), folder.getValue(), (success, error) -> {
            MainActivity activity = activityReference.get();
            if (activity == null || activity.isFinishing()) return;
            if (!success) {
                Toast.makeText(activity, "Не удалось перенести папку «" + folder.getKey() + "»: " + error,
                        Toast.LENGTH_LONG).show();
                return;
            }
            migrated.add(folder.getKey());
            prefs.edit().putStringSet("server_migrated_folders", new HashSet<>(migrated)).apply();
            activity.migrateLegacyFolderAt(pending, index + 1, migrated, prefs);
        });
    }

    private void showCreateChatFolder() {
        EditText name = field("Название (до 12 символов)", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Новая папка Telegram").setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Далее", (dialog, which) -> {
                    String folderName = name.getText().toString().trim();
                    if (folderName.isEmpty() || folderName.codePointCount(0, folderName.length()) > 12
                            || folderName.contains("\n") || folderName.contains("\r")) {
                        Toast.makeText(this, "Название должно содержать от 1 до 12 символов", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (allChats.isEmpty()) {
                        Toast.makeText(this, "Список чатов ещё загружается", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String[] titles = new String[allChats.size()];
                    boolean[] selected = new boolean[allChats.size()];
                    for (int i = 0; i < allChats.size(); i++) titles[i] = allChats.get(i).title;
                    new AlertDialog.Builder(this).setTitle("Всегда включать эти чаты")
                            .setMultiChoiceItems(titles, selected, (selection, index, checked) -> selected[index] = checked)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Создать", (selection, action) -> {
                                List<Long> ids = new ArrayList<>();
                                for (int i = 0; i < selected.length; i++) if (selected[i]) ids.add(allChats.get(i).id);
                                WeakReference<MainActivity> activityReference = new WeakReference<>(this);
                                td.createChatFolder(folderName, ids, (success, error) -> {
                                    MainActivity activity = activityReference.get();
                                    if (activity == null || activity.isFinishing()) return;
                                    Toast.makeText(activity, success ? "Папка создана в Telegram" : error,
                                            Toast.LENGTH_LONG).show();
                                });
                            }).show();
                }).show();
    }

    private void moveServerFolder(int folderId, int direction) {
        List<Integer> ids = new ArrayList<>();
        for (ChatFolderItem item : chatFolders) ids.add(item.id);
        int index = ids.indexOf(folderId);
        int target = index + direction;
        if (index < 0 || target < 0 || target >= ids.size()) {
            Toast.makeText(this, "Папка уже находится на границе списка", Toast.LENGTH_SHORT).show();
            return;
        }
        Collections.swap(ids, index, target);
        td.reorderChatFolders(ids, serverMainChatListPosition);
    }

    private void showEditChatFolder(ChatFolderItem folder) {
        if (folder == null || folder.id <= 0) return;
        if (!folder.fullDetailsLoaded) {
            Toast.makeText(this, "Загружаются параметры папки. Повторите действие через секунду.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this).setTitle(folder.name)
                .setItems(new String[]{"Изменить имя и чаты", "Переместить выше", "Переместить ниже", "Удалить папку"},
                        (dialog, action) -> {
                    if (action == 1) { moveServerFolder(folder.id, -1); return; }
                    if (action == 2) { moveServerFolder(folder.id, 1); return; }
                    if (action == 3) {
                        new AlertDialog.Builder(this).setMessage("Удалить серверную папку Telegram?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (confirm, which) -> {
                                    if (activeServerFolderId == folder.id) {
                                        activeServerFolderId = -1;
                                        selectedChatFilter = 0;
                                    }
                                    td.deleteChatFolder(folder.id);
                                }).show();
                        return;
                    }
                    EditText name = field("Название папки", android.text.InputType.TYPE_CLASS_TEXT);
                    name.setText(folder.name);
                    Set<Long> selectedIds = new HashSet<>(folder.includedChatIds);
                    Set<Long> visibleIds = new HashSet<>();
                    LinearLayout editor = new LinearLayout(this);
                    editor.setOrientation(LinearLayout.VERTICAL);
                    editor.setPadding(dp(20), dp(8), dp(20), 0);
                    editor.addView(name, new LinearLayout.LayoutParams(-1, -2));
                    TextView pickerLabel = label("Включённые чаты", 12, MUTED, true);
                    LinearLayout.LayoutParams pickerLabelParams = new LinearLayout.LayoutParams(-1, -2);
                    pickerLabelParams.topMargin = dp(12);
                    pickerLabelParams.bottomMargin = dp(4);
                    editor.addView(pickerLabel, pickerLabelParams);
                    ScrollView pickerScroll = new ScrollView(this);
                    LinearLayout pickerRows = new LinearLayout(this);
                    pickerRows.setOrientation(LinearLayout.VERTICAL);
                    for (ChatItem chat : allChats) {
                        visibleIds.add(chat.id);
                        CheckBox check = new CheckBox(this);
                        check.setText(chat.title);
                        check.setTextColor(TEXT);
                        check.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
                        check.setChecked(selectedIds.contains(chat.id));
                        check.setOnCheckedChangeListener((button, checked) -> {
                            if (checked) selectedIds.add(chat.id);
                            else selectedIds.remove(chat.id);
                        });
                        pickerRows.addView(check, new LinearLayout.LayoutParams(-1, dp(44)));
                    }
                    pickerScroll.addView(pickerRows);
                    LinearLayout.LayoutParams pickerParams = new LinearLayout.LayoutParams(-1, dp(300));
                    pickerParams.topMargin = dp(4);
                    editor.addView(pickerScroll, pickerParams);
                    new AlertDialog.Builder(this).setTitle("Изменить папку Telegram")
                            .setView(editor)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Сохранить", (selection, actionIndex) -> {
                                // Keep included IDs that are outside the currently loaded chat cache.
                                for (Long oldId : folder.includedChatIds) {
                                    if (!visibleIds.contains(oldId)) selectedIds.add(oldId);
                                }
                                String updatedName = name.getText().toString().trim();
                                if (updatedName.isEmpty() || updatedName.codePointCount(0, updatedName.length()) > 12
                                        || updatedName.contains("\n") || updatedName.contains("\r")) {
                                    Toast.makeText(this, "Название должно содержать от 1 до 12 символов",
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }
                                WeakReference<MainActivity> activityReference = new WeakReference<>(this);
                                td.editChatFolder(folder.id, updatedName, new ArrayList<>(selectedIds),
                                        (success, error) -> {
                                    MainActivity activity = activityReference.get();
                                    if (activity == null || activity.isFinishing()) return;
                                    Toast.makeText(activity, success ? "Папка обновлена" : error,
                                            Toast.LENGTH_LONG).show();
                                });
                            }).show();
                }).show();
    }

    private void showCreateDialog() {
        new AlertDialog.Builder(this).setTitle("Создать")
                .setItems(new String[]{"Личный чат", "Группа", "Канал"}, (dialog, which) -> {
                    if (which == 0) showSearch();
                    else if (which == 1) showCreateGroup();
                    else showCreateChannel();
                }).show();
    }

    private void showCreateGroup() {
        EditText title = field("Название группы", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Новая группа").setView(title)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Далее", (dialog, which) -> {
                    String name = title.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Введите название", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    pendingGroupTitle = name;
                    choosingGroupMembers = true;
                    Toast.makeText(this, "Загружаем контакты", Toast.LENGTH_SHORT).show();
                    td.getContacts();
                }).show();
    }

    private void showGroupMemberPicker(List<UserItem> users, String groupTitle) {
        if (users == null || users.isEmpty()) {
            Toast.makeText(this, "В контактах нет участников для новой группы", Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[users.size()];
        boolean[] selected = new boolean[users.size()];
        for (int i = 0; i < users.size(); i++) {
            UserItem user = users.get(i);
            names[i] = user.username.isEmpty() ? user.name : user.name + "  @" + user.username;
        }
        new AlertDialog.Builder(this).setTitle("Участники группы")
                .setMultiChoiceItems(names, selected, (selection, index, checked) -> selected[index] = checked)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (selection, action) -> {
                    List<Long> userIds = new ArrayList<>();
                    for (int i = 0; i < selected.length; i++) {
                        if (selected[i]) userIds.add(users.get(i).id);
                    }
                    if (userIds.isEmpty()) {
                        Toast.makeText(this, "Выберите хотя бы одного участника", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    td.createBasicGroup(userIds, groupTitle);
                    Toast.makeText(this, "Группа создаётся", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showCreateChannel() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), 0);
        EditText title = field("Название канала", android.text.InputType.TYPE_CLASS_TEXT);
        EditText description = field("Описание канала", android.text.InputType.TYPE_CLASS_TEXT);
        form.addView(title, fieldParams());
        form.addView(description, fieldParams());
        new AlertDialog.Builder(this).setTitle("Новый канал").setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Создать", (dialog, which) -> {
                    String name = title.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Введите название", Toast.LENGTH_SHORT).show();
                    } else {
                        td.createSupergroup(name, description.getText().toString(), true);
                        Toast.makeText(this, "Канал создаётся", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void showAddChatMember(ChatItem chat) {
        if (chat == null) return;
        pendingMembersChatId = chat.id;
        choosingChatMembers = true;
        Toast.makeText(this, "Загружаем контакты", Toast.LENGTH_SHORT).show();
        td.getContacts();
    }

    private void showChatMemberPicker(List<UserItem> users, long chatId) {
        if (users == null || users.isEmpty()) {
            Toast.makeText(this, "Нет контактов для приглашения", Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[users.size()];
        boolean[] selected = new boolean[users.size()];
        for (int i = 0; i < users.size(); i++) {
            UserItem user = users.get(i);
            names[i] = user.username.isEmpty() ? user.name : user.name + "  @" + user.username;
        }
        new AlertDialog.Builder(this).setTitle("Добавить участников")
                .setMultiChoiceItems(names, selected, (dialog, index, checked) -> selected[index] = checked)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    List<Long> ids = new ArrayList<>();
                    for (int i = 0; i < selected.length; i++) if (selected[i]) ids.add(users.get(i).id);
                    if (ids.isEmpty()) {
                        Toast.makeText(this, "Выберите хотя бы одного участника", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    td.addChatMembers(chatId, ids);
                    Toast.makeText(this, "Запрос на добавление участников отправлен", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showSearch() {
        currentScreen = "search";
        contactsSearchQuery = "";
        if (contactsSearchRunnable != null) contactsSearchHandler.removeCallbacks(contactsSearchRunnable);

        LinearLayout page = basePage();
        addHeader(page, "Написать сообщение", this::showHome);

        EditText query = field("Поиск по имени или username", android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams queryParams = new LinearLayout.LayoutParams(-1, dp(54));
        queryParams.setMargins(dp(18), dp(6), dp(18), dp(12));
        page.addView(query, queryParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(dp(14), 0, dp(14), dp(14));
        addNewMessageAction(actions, "Группа", R.drawable.ic_tab_people, this::showCreateGroup);
        addNewMessageAction(actions, "Канал", R.drawable.ic_tab_chat, this::showCreateChannel);
        addNewMessageAction(actions, "Контакт", R.drawable.ic_person_add, this::showAddContactDialog);
        page.addView(actions, new LinearLayout.LayoutParams(-1, dp(72)));

        TextView section = label("КОНТАКТЫ", 10, MUTED, true);
        section.setLetterSpacing(.12f);
        section.setPadding(dp(22), dp(2), dp(22), dp(8));
        page.addView(section);

        FrameLayout listFrame = new FrameLayout(this);
        contactsList = new RecyclerView(this);
        contactsList.setLayoutManager(new LinearLayoutManager(this));
        contactsList.setClipToPadding(false);
        contactsList.setPadding(0, dp(2), 0, dp(20));
        contactsList.setItemAnimator(new androidx.recyclerview.widget.DefaultItemAnimator());
        contactsAdapter = new ContactsAdapter();
        contactsList.setAdapter(contactsAdapter);
        listFrame.addView(contactsList, new FrameLayout.LayoutParams(-1, -1));
        contactsEmpty = label("Загружаем контакты…", 14, MUTED, false);
        contactsEmpty.setGravity(Gravity.CENTER);
        contactsEmpty.setVisibility(View.VISIBLE);
        listFrame.addView(contactsEmpty, new FrameLayout.LayoutParams(-1, -1));
        page.addView(listFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        query.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) {
                contactsSearchQuery = value == null ? "" : value.toString().trim();
                if (contactsSearchRunnable != null) contactsSearchHandler.removeCallbacks(contactsSearchRunnable);
                contactsSearchRunnable = () -> {
                    if (!"search".equals(currentScreen)) return;
                    if (contactsSearchQuery.isEmpty()) td.getContacts();
                    else td.searchContacts(contactsSearchQuery);
                };
                contactsSearchHandler.postDelayed(contactsSearchRunnable, 280L);
            }
            @Override public void afterTextChanged(Editable value) {}
        });
        addBottomNavigation(page, 0);
        setContent(page);
        td.getContacts();
    }

    private void addNewMessageAction(LinearLayout parent, String title, int iconResource, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setBackground(round(SURFACE_2, 16));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(ACCENT_LIGHT);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        item.addView(icon, iconParams);
        TextView caption = label(title, 11, TEXT, false);
        caption.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, -2);
        captionParams.topMargin = dp(4);
        item.addView(caption, captionParams);
        LinearLayout.LayoutParams itemParams = new LinearLayout.LayoutParams(0, dp(68), 1f);
        itemParams.setMargins(dp(4), 0, dp(4), 0);
        parent.addView(item, itemParams);
        item.setContentDescription(title);
        item.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
        });
    }

    private void showSettings() {
        currentScreen = "settings";
        LinearLayout page = basePage();
        addHeader(page, "Настройки", this::showHome);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(10), dp(18), dp(28));
        scroll.addView(content);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout account = new LinearLayout(this);
        account.setGravity(Gravity.CENTER_VERTICAL);
        account.setPadding(dp(16), dp(14), dp(16), dp(14));
        account.setBackground(round(SURFACE_2, 20));
        TextView accountAvatar = label(initials(profileName), 17, TEXT, true);
        accountAvatar.setGravity(Gravity.CENTER);
        accountAvatar.setBackground(avatarBackground(profileName));
        account.addView(accountAvatar, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout accountTexts = new LinearLayout(this);
        accountTexts.setOrientation(LinearLayout.VERTICAL);
        accountTexts.setPadding(dp(14), 0, 0, 0);
        TextView accountName = label(profileName.isEmpty() ? "Мой профиль" : profileName, 16, TEXT, true);
        TextView accountHandle = label(profileUsername.isEmpty() ? "Профиль Telegram" : "@" + profileUsername,
                12, MUTED, false);
        accountTexts.addView(accountName);
        accountTexts.addView(accountHandle);
        account.addView(accountTexts, new LinearLayout.LayoutParams(0, -2, 1f));
        ImageView openProfile = new ImageView(this);
        openProfile.setImageResource(R.drawable.ic_chevron_right);
        account.addView(openProfile, new LinearLayout.LayoutParams(dp(18), dp(18)));
        account.setContentDescription("Открыть профиль");
        account.setOnClickListener(v -> showProfile());
        content.addView(account, new LinearLayout.LayoutParams(-1, dp(82)));

        addSettingsSection(content, "ВНЕШНИЙ ВИД");
        addSettingsRow(content, R.drawable.ic_settings_info, BRAND_BURGUNDY,
                "Оформление", "Системная, светлая или тёмная тема", this::showAppearanceDialog);

        addSettingsSection(content, "АККАУНТ");
        addSettingsRow(content, R.drawable.ic_settings_profile, BRAND_BURGUNDY,
                "Мой профиль", "Имя, фотография и username", this::showProfile);
        addSettingsRow(content, R.drawable.ic_settings_devices, BRAND_BURGUNDY,
                "Активные сеансы", "Устройства и входы в аккаунт", this::showActiveSessions);

        addSettingsSection(content, "УВЕДОМЛЕНИЯ");
        addSettingsRow(content, R.drawable.ic_settings_notifications, BRAND_BURGUNDY,
                "Push-уведомления", "Регистрация устройства и состояние FCM", this::showPushSetup);

        addSettingsSection(content, "КОНФИДЕНЦИАЛЬНОСТЬ");
        addSettingsRow(content, R.drawable.ic_settings_privacy, BRAND_BURGUNDY,
                "Приватность", "Статус, звонки, приглашения и блокировки", this::showPrivacySettings);

        addSettingsSection(content, "ДАННЫЕ И ПАМЯТЬ");
        addSettingsRow(content, R.drawable.ic_settings_storage, BRAND_BURGUNDY,
                "Память и кэш", "Размер временных файлов и очистка", this::showMemoryAndCache);

        addSettingsSection(content, "БЕЗОПАСНОСТЬ");
        addSettingsRow(content, R.drawable.ic_settings_delete, DESTRUCTIVE,
                "Удалить аккаунт", "Необратимое действие", this::showDeleteAccount);

        addSettingsSection(content, "О ПРИЛОЖЕНИИ");
        String version;
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException error) {
            version = "неизвестно";
        }
        addSettingsRow(content, R.drawable.ic_settings_info, BRAND_BURGUNDY,
                "Burgundy Messenger", "Версия " + version + " · Клиент Telegram API", () ->
                        new AlertDialog.Builder(this).setTitle("Burgundy Messenger")
                                .setMessage("Независимый клиент на базе официальной TDLib. Это не официальное приложение Telegram.")
                                .setPositiveButton("Закрыть", null).show());

        addBottomNavigation(page, 3);
        setContent(page);
    }

    private void showAppearanceDialog() {
        AppearancePreferences.Mode[] modes = AppearancePreferences.Mode.values();
        String[] labels = new String[modes.length];
        for (int i = 0; i < modes.length; i++) labels[i] = modes[i].label;
        int selected = AppearancePreferences.getMode(this).ordinal();
        new AlertDialog.Builder(this)
                .setTitle("Оформление")
                .setSingleChoiceItems(labels, selected, (dialog, which) -> {
                    if (which < 0 || which >= modes.length) return;
                    dialog.dismiss();
                    AppearancePreferences.setMode(this, modes[which]);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void addSettingsSection(LinearLayout parent, String title) {
        TextView heading = label(title, 10, MUTED, true);
        heading.setLetterSpacing(.12f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(4), dp(22), dp(4), dp(8));
        parent.addView(heading, params);
    }

    private void addSettingsRow(LinearLayout parent, int iconResource, int iconBackground,
                                String title, String subtitle, Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(14), dp(10));
        row.setBackground(round(SURFACE, 16));

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(contrastingTextColor(iconBackground));
        icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icon.setPadding(dp(9), dp(9), dp(9), dp(9));
        icon.setBackground(round(iconBackground, 12));
        row.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout textBox = new LinearLayout(this);
        textBox.setOrientation(LinearLayout.VERTICAL);
        textBox.setPadding(dp(12), 0, dp(8), 0);
        TextView titleView = label(title, 14, TEXT, true);
        TextView subtitleView = label(subtitle, 11, MUTED, false);
        subtitleView.setMaxLines(2);
        subtitleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(3);
        textBox.addView(titleView);
        textBox.addView(subtitleView, subtitleParams);
        row.addView(textBox, new LinearLayout.LayoutParams(0, -2, 1f));

        ImageView chevron = new ImageView(this);
        chevron.setImageResource(R.drawable.ic_chevron_right);
        row.addView(chevron, new LinearLayout.LayoutParams(dp(16), dp(16)));
        row.setContentDescription(title + ". " + subtitle);
        row.setClickable(true);
        row.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
        });
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = dp(6);
        parent.addView(row, rowParams);
    }

    private void showProfile() {
        currentScreen = "profile";
        LinearLayout page = basePage();
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{withAlpha(ACCENT, 24), BG, BG}));
        addHeader(page, "Профиль", this::showHome);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20), dp(28), dp(20), dp(26));
        card.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{SURFACE_2, SURFACE}));
        card.getBackground().setAlpha(245);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(dp(18), dp(28), dp(18), 0);
        page.addView(card, cp);
        FrameLayout avatarFrame = new FrameLayout(this);
        avatarFrame.setBackground(avatarBackground(profileName));
        profileAvatarInitials = label(initials(profileName), 28, TEXT, true);
        profileAvatarInitials.setGravity(Gravity.CENTER);
        avatarFrame.addView(profileAvatarInitials, new FrameLayout.LayoutParams(-1, -1));
        profileAvatarImage = new ImageView(this);
        profileAvatarImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        profileAvatarImage.setBackground(avatarBackground(profileName));
        profileAvatarImage.setClipToOutline(true);
        avatarFrame.addView(profileAvatarImage, new FrameLayout.LayoutParams(-1, -1));
        card.addView(avatarFrame, new LinearLayout.LayoutParams(dp(82), dp(82)));
        avatarFrame.setContentDescription("Открыть историю фотографий профиля");
        avatarFrame.setOnClickListener(v -> openProfilePhotoGallery(td.getSelfUserId()));
        TextView name = label(profileName.isEmpty() ? "Telegram" : profileName, 20, TEXT, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2); np.topMargin = dp(18);
        card.addView(name, np);
        TextView username = label(profileUsername.isEmpty() ? "" : "@" + profileUsername, 13, MUTED, false);
        username.setGravity(Gravity.CENTER);
        card.addView(username);
        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
        dividerParams.setMargins(0, dp(22), 0, dp(16));
        card.addView(divider, dividerParams);
        TextView accountLabel = label("АККАУНТ TELEGRAM", 10, ACCENT_LIGHT, true);
        accountLabel.setLetterSpacing(.12f);
        card.addView(accountLabel);
        LinearLayout profileActions = new LinearLayout(this);
        profileActions.setOrientation(LinearLayout.VERTICAL);
        profileActions.setPadding(0, dp(12), 0, 0);
        String[] labels = {"Опубликовать историю", "Изменить фото", "Изменить имя", "Изменить описание",
                "Изменить @username", "Поделиться профилем"};
        for (String label : labels) {
            TextView action = label(label, 14, TEXT, false);
            action.setGravity(Gravity.CENTER_VERTICAL);
            action.setPadding(dp(10), dp(10), dp(10), dp(10));
            action.setBackground(round(SURFACE_2, 14));
            LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, dp(44));
            actionParams.bottomMargin = dp(8);
            profileActions.addView(action, actionParams);
            action.setOnClickListener(v -> {
                if (label.startsWith("Опубликовать историю")) {
                    storyPicker.launch("*/*");
                } else if (label.startsWith("Изменить фото")) profilePhotoPicker.launch("image/*");
                else if (label.startsWith("Изменить имя")) showEditProfileName();
                else if (label.startsWith("Изменить описание")) showEditProfileBio();
                else if (label.startsWith("Изменить")) showEditProfileUsername();
                else if (label.startsWith("Поделиться")) shareProfile();
            });
        }
        card.addView(profileActions, new LinearLayout.LayoutParams(-1, -2));
        MaterialButton logout = actionButton("Выйти");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52)); lp.setMargins(dp(18), dp(24), dp(18), 0);
        page.addView(logout, lp);
        logout.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Выйти из аккаунта Telegram?")
                .setNegativeButton("Отмена", null).setPositiveButton("Выйти", (d,w) -> { td.logout(); showLoading(); }).show());
        setContent(page);
        td.refreshProfile();
        td.loadOwnProfilePhotos();
    }

    private void shareProfile() {
        String username = profileUsername == null ? "" : profileUsername.trim().replaceFirst("^@", "");
        if (username.isEmpty()) {
            Toast.makeText(this, "Сначала задайте имя пользователя", Toast.LENGTH_LONG).show();
            return;
        }
        android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, "https://t.me/" + username);
        startActivity(android.content.Intent.createChooser(share, "Поделиться профилем"));
    }

    private void showEditProfileName() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), 0);
        String[] parts = profileName.trim().split("\\s+", 2);
        EditText first = field("Имя", android.text.InputType.TYPE_CLASS_TEXT);
        first.setText(parts.length > 0 ? parts[0] : "");
        EditText last = field("Фамилия", android.text.InputType.TYPE_CLASS_TEXT);
        last.setText(parts.length > 1 ? parts[1] : "");
        form.addView(first, fieldParams());
        form.addView(last, fieldParams());
        new AlertDialog.Builder(this).setTitle("Имя профиля").setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) ->
                        td.setProfileName(first.getText().toString(), last.getText().toString()))
                .show();
    }

    private void showEditProfileBio() {
        EditText bio = field("Описание профиля", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Описание").setView(bio)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> td.setProfileBio(bio.getText().toString()))
                .show();
    }

    private void showEditProfileUsername() {
        EditText username = field("@username", android.text.InputType.TYPE_CLASS_TEXT);
        username.setText(profileUsername);
        new AlertDialog.Builder(this).setTitle("Имя пользователя").setView(username)
                .setNeutralButton("Проверить", (dialog, which) -> td.checkUsername(username.getText().toString()))
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> td.setUsername(username.getText().toString()))
                .show();
    }

    private String chatSubtitle(ChatItem item) {
        if (item == null) return "";
        if (item.channel) return "Канал";
        if (item.group) {
            return item.onlineMemberCount > 0
                    ? item.onlineMemberCount + " в сети" : "Группа";
        }
        if (item.userId > 0) return currentChatPresence.isEmpty() ? "Чат" : currentChatPresence;
        return "Чат";
    }

    private void openConversation(ChatItem item) {
        openConversation(item, null);
    }

    private void openConversation(ChatItem item, ForumTopicItem forumTopic) {
        if (currentChat == null || item == null || currentChat.id != item.id) {
            clearPendingUserProfileRequest();
        }
        flushPendingDraftUpdate();
        if (clearChatAction != null) chatActionHandler.removeCallbacks(clearChatAction);
        clearChatAction = null;
        currentScreen = "chat";
        currentForumTopicId = forumTopic == null ? 0 : (int) Math.min(Integer.MAX_VALUE, forumTopic.id);
        currentForumTopicName = forumTopic == null ? "" : forumTopic.name;
        String checklistPrefix = item.id + ":";
        checklistPermissionCache.keySet().removeIf(key -> key.startsWith(checklistPrefix));
        pollStopPermissionCache.keySet().removeIf(key -> key.startsWith(checklistPrefix));
        currentChat = item;
        activeBotCommands = new ArrayList<>();
        activeBotCommandsByUser.clear();
        activeBotCommandsChatId = item.id;
        activeBotCommandsUserId = item.userId;
        activeBotMenuButtonType = "";
        activeBotMenuButtonText = "";
        activeBotMenuButtonUrl = "";
        updateBotCommandMenuButton();
        if (item.userId <= 0 && (item.group || item.channel)) td.getChatBotCommands(item.id);
        ConversationViewModel.State conversationState = conversationViewModel == null
                ? null : conversationViewModel.openChat(item.id, currentForumTopicId);
        currentMessages = conversationState == null
                ? new ArrayList<>() : new ArrayList<>(conversationState.messages);
        currentChatPresence = "";
        if (item.userId > 0) td.getPrivateChatStatus(item.id, item.userId);
        SharedPreferences drafts = getSharedPreferences("chat_drafts", MODE_PRIVATE);
        String draftKey = chatDraftKey(item.id, currentForumTopicId);
        boolean hasLocalDraft = drafts.contains(draftKey);
        String localDraft = drafts.getString(draftKey, "");
        long localDraftReplyTo = drafts.getLong(draftKey + "_reply_to", 0L);
        long localDraftUpdatedAt = drafts.getLong(draftKey + "_updated_at", 0L);
        ChatDraft serverDraft = forumTopic == null
                ? new ChatDraft(item.draftText, item.draftReplyToMessageId, item.draftDate)
                : new ChatDraft(forumTopic.draftText, forumTopic.draftReplyToMessageId, forumTopic.draftDate);
        ChatDraft resolvedDraft = ChatDraftResolver.resolve(serverDraft, hasLocalDraft, localDraft,
                localDraftReplyTo, localDraftUpdatedAt);
        String initialDraftText = resolvedDraft.text;
        if (restoredReplyToId != 0) {
            replyToMessageId = restoredReplyToId;
            restoredReplyToId = 0;
        } else {
            replyToMessageId = resolvedDraft.replyToMessageId;
        }
        lastTypingActionAt = 0;
        loadingOlderMessages = false;
        if (conversationViewModel != null) conversationViewModel.setLoadingOlder(item.id, false);
        activeReplyKeyboard = BotKeyboard.empty();
        replyKeyboardPanel = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(SURFACE);
        header.setPadding(dp(8), dp(10), dp(18), dp(10));
        TextView back = label("‹", 32, ACCENT_LIGHT, false);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(46)));
        back.setOnClickListener(v -> {
            flushPendingDraftUpdate();
            loadingOlderMessages = false;
            if (clearChatAction != null) chatActionHandler.removeCallbacks(clearChatAction);
            clearChatAction = null;
            activeChatStatus = null;
            activeChatTitle = null;
            activeChatSendButton = null;
            activeForumTopicClosed = false;
            activeChatAvatarFrame = null;
            activeChatAvatarPhoto = null;
            activeChatAvatarInitials = null;
            activeChatAvatarChatId = 0;
            activeChatAvatarFileId = 0;
            currentChatPresence = "";
            pendingSearchJumpMessageId = 0;
            pendingSearchJumpChatId = 0;
            conversationViewModel.closeRemoteChat(item.id, currentForumTopicId);
            showHome();
        });
        activeChatAvatarFrame = new FrameLayout(this);
        activeChatAvatarFrame.setBackground(avatarBackground(item.title));
        activeChatAvatarFrame.setClipToOutline(true);
        activeChatAvatarInitials = label(initials(item.title), 15, TEXT, true);
        activeChatAvatarInitials.setGravity(Gravity.CENTER);
        activeChatAvatarFrame.addView(activeChatAvatarInitials,
                new FrameLayout.LayoutParams(-1, -1));
        activeChatAvatarPhoto = new ImageView(this);
        activeChatAvatarPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        activeChatAvatarPhoto.setVisibility(View.INVISIBLE);
        activeChatAvatarPhoto.setClipToOutline(true);
        activeChatAvatarPhoto.setBackground(avatarBackground(item.title));
        activeChatAvatarFrame.addView(activeChatAvatarPhoto,
                new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        avatarParams.rightMargin = dp(12);
        header.addView(activeChatAvatarFrame, avatarParams);
        bindActiveChatAvatar(item);
        if (item.userId > 0) {
            View.OnClickListener openProfile = v -> requestUserProfile(item.userId);
            activeChatAvatarFrame.setOnClickListener(openProfile);
            activeChatAvatarFrame.setContentDescription("Открыть профиль " + item.title);
            activeChatAvatarFrame.setClickable(true);
        }
        LinearLayout titleBox = new LinearLayout(this); titleBox.setOrientation(LinearLayout.VERTICAL);
        String visibleChatTitle = forumTopic == null || forumTopic.name.isEmpty()
                ? item.title : forumTopic.name;
        TextView chatTitle = label(visibleChatTitle, 16, TEXT, true);
        activeChatTitle = chatTitle;
        activeForumTopicClosed = forumTopic != null && forumTopic.isClosed;
        chatTitle.setMaxLines(1);
        chatTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleBox.addView(chatTitle);
        String visibleChatSubtitle = forumTopic == null
                ? chatSubtitle(item) : item.title + " · Тема форума";
        TextView chatType = label(visibleChatSubtitle, 11, MUTED, false);
        activeChatStatus = chatType;
        LinearLayout.LayoutParams chatTypeParams = new LinearLayout.LayoutParams(-1, -2);
        chatTypeParams.topMargin = dp(2);
        titleBox.addView(chatType, chatTypeParams);
        if (item.userId > 0) {
            titleBox.setOnClickListener(v -> requestUserProfile(item.userId));
            titleBox.setClickable(true);
            titleBox.setContentDescription("Открыть профиль " + item.title);
        }
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        if (item.group || item.channel) {
            TextView more = label("⋮", 22, ACCENT_LIGHT, true);
            more.setGravity(Gravity.CENTER);
            more.setOnClickListener(v -> {
                new AlertDialog.Builder(this).setTitle(item.title)
                        .setItems(new String[]{"Пригласить участника", "Участники и администрирование",
                                "Ссылка-приглашение", "Активные истории", "Темы форума"}, (dialog, action) -> {
                            if (action == 0) showAddChatMember(item);
                            else if (action == 1) td.getChatMembers(item.id);
                            else if (action == 2) {
                                td.createChatInviteLink(item.id);
                                Toast.makeText(this, "Запрашиваем ссылку-приглашение", Toast.LENGTH_SHORT).show();
                            } else if (action == 3) td.getChatActiveStories(item.id);
                            else td.observeForumTopics(item.id);
                        }).setNegativeButton("Закрыть", null).show();
            });
            header.addView(more, new LinearLayout.LayoutParams(dp(38), dp(46)));
        }
        TextView chatSearch = label("⌕", 22, ACCENT_LIGHT, false);
        chatSearch.setGravity(Gravity.CENTER);
        chatSearch.setOnClickListener(v -> showChatSearch(item));
        header.addView(chatSearch, new LinearLayout.LayoutParams(dp(42), dp(46)));
        page.addView(header);

        messageList = new RecyclerView(this);
        messageLayoutManager = new LinearLayoutManager(this);
        messageLayoutManager.setStackFromEnd(true);
        messageList.setLayoutManager(messageLayoutManager);
        messageAdapter = new MessageAdapter(currentMessages);
        messageList.setAdapter(messageAdapter);
        messageList.setClipToPadding(false);
        messageList.setPadding(dp(10), dp(12), dp(10), dp(12));
        messageList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
                if (dy < 0 && !loadingOlderMessages && currentChat != null &&
                        messageLayoutManager.findFirstVisibleItemPosition() <= 3 && !currentMessages.isEmpty()) {
                    loadingOlderMessages = true;
                    if (conversationViewModel != null) conversationViewModel.setLoadingOlder(currentChat.id, true);
                    conversationViewModel.requestOlderMessages(currentChat.id, currentMessages.get(0).id);
                }
            }
        });
        page.addView(messageList, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setOrientation(LinearLayout.VERTICAL);
        composer.setPadding(dp(12), dp(9), dp(12), dp(10));
        composer.setBackgroundColor(SURFACE);
        replyBanner = label("", 12, MUTED, false);
        replyBanner.setPadding(dp(12), dp(6), dp(12), dp(6));
        replyBanner.setVisibility(replyToMessageId > 0 ? View.VISIBLE : View.GONE);
        if (replyToMessageId > 0) replyBanner.setText("Ответ на сообщение");
        replyBanner.setOnLongClickListener(v -> {
            replyToMessageId = 0;
            replyBanner.setVisibility(View.GONE);
            if (messageInput != null && currentChat != null) {
                String currentDraftText = messageInput.getText().toString();
                persistLocalChatDraft(currentChat.id, currentForumTopicId, currentDraftText, 0);
                scheduleDraftUpdate(currentChat.id, currentDraftText, 0);
            }
            return true;
        });
        composer.addView(replyBanner, new LinearLayout.LayoutParams(-1, -2));
        replyKeyboardPanel = new LinearLayout(this);
        replyKeyboardPanel.setOrientation(LinearLayout.VERTICAL);
        replyKeyboardPanel.setVisibility(View.GONE);
        composer.addView(replyKeyboardPanel, new LinearLayout.LayoutParams(-1, -2));
        botCommandSuggestionsPanel = new LinearLayout(this);
        botCommandSuggestionsPanel.setOrientation(LinearLayout.VERTICAL);
        botCommandSuggestionsPanel.setVisibility(View.GONE);
        composer.addView(botCommandSuggestionsPanel, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        messageInput = field("Сообщение", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        messageInput.setMinLines(1); messageInput.setMaxLines(4);
        messageInput.setBackground(round(SURFACE_2, 24));
        botCommandMenuButton = new ImageView(this);
        botCommandMenuButton.setImageResource(R.drawable.ic_bot_commands);
        botCommandMenuButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        botCommandMenuButton.setPadding(dp(11), dp(11), dp(11), dp(11));
        botCommandMenuButton.setBackground(round(SURFACE_2, 24));
        botCommandMenuButton.setContentDescription("Команды бота");
        botCommandMenuButton.setVisibility(View.GONE);
        botCommandMenuButton.setClickable(true);
        botCommandMenuButton.setFocusable(true);
        LinearLayout.LayoutParams botMenuParams = new LinearLayout.LayoutParams(dp(42), dp(48));
        botMenuParams.rightMargin = dp(6);
        inputRow.addView(botCommandMenuButton, botMenuParams);
        botCommandMenuButton.setOnClickListener(v -> showBotCommandsSheet());
        TextView attach = label("+", 24, ACCENT_LIGHT, true);
        attach.setGravity(Gravity.CENTER);
        attach.setBackground(round(SURFACE_2, 24));
        LinearLayout.LayoutParams attachParams = new LinearLayout.LayoutParams(dp(42), dp(48));
        attachParams.rightMargin = dp(8);
        inputRow.addView(attach, attachParams);
        attach.setOnClickListener(v -> {
            if (activeForumTopicClosed) {
                Toast.makeText(this, "Эта тема форума закрыта", Toast.LENGTH_SHORT).show();
                return;
            }
            new AlertDialog.Builder(this).setTitle("Вложение")
                .setItems(new String[]{"Фото и видео", "Аудио и документы", "Записать голосовое",
                    "Создать опрос", "Отправить контакт", "Стикеры", "Короткое видео",
                    "Геопозиция"}, (dialog, which) -> {
                    if (which == 0) attachmentPicker.launch(new String[]{"image/*", "video/*"});
                    else if (which == 1) attachmentPicker.launch(new String[]{
                            "audio/*", "application/*", "text/*"});
                    else if (which == 2) toggleVoiceRecording();
                    else if (which == 3) showCreatePoll();
                    else if (which == 4) showShareContactDialog();
                    else if (which == 5) td.searchStickers("😀");
                    else if (which == 6) requestVideoCapture();
                    else requestCurrentLocation();
                }).show();
        });
        messageInput.setText(initialDraftText);
        messageInput.setSelection(messageInput.length());
        messageInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (suppressDraftTextWatcher) return;
                updateBotCommandSuggestions(s.toString());
                persistLocalChatDraft(item.id, currentForumTopicId, s.toString(), replyToMessageId);
                scheduleDraftUpdate(item.id, s.toString(), replyToMessageId);
                if (s.toString().trim().isEmpty()) {
                    if (lastTypingActionAt != 0) conversationViewModel.cancelTyping(item.id);
                    lastTypingActionAt = 0;
                } else if (SystemClock.elapsedRealtime() - lastTypingActionAt >= 4000) {
                    conversationViewModel.sendTyping(item.id);
                    lastTypingActionAt = SystemClock.elapsedRealtime();
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        inputRow.addView(messageInput, new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton send = actionButton("➤");
        activeChatSendButton = send;
        send.setEnabled(!activeForumTopicClosed);
        send.setAlpha(activeForumTopicClosed ? 0.45f : 1f);
        send.setTextSize(20); send.setCornerRadius(dp(24));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(48), dp(48)); sp.leftMargin = dp(8);
        inputRow.addView(send, sp);
        send.setOnClickListener(v -> sendCurrentMessage());
        send.setOnLongClickListener(v -> {
            showScheduleMessageDialog();
            return true;
        });
        messageInput.setOnEditorActionListener((v, actionId, event) -> { sendCurrentMessage(); return true; });
        composer.addView(inputRow, new LinearLayout.LayoutParams(-1, -2));
        page.addView(composer);

        setContent(page);
        long initialMessageId = pendingSearchJumpChatId == item.id ? pendingSearchJumpMessageId : 0;
        conversationViewModel.openRemoteChat(item.id, currentForumTopicId, initialMessageId);
    }

    private void requestVideoCapture() {
        if (currentChat == null) return;
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            cameraPermission.launch(android.Manifest.permission.CAMERA);
        } else {
            startVideoCapture();
        }
    }

    private void startVideoCapture() {
        try {
            File dir = new File(getCacheDir(), "video-notes");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create video cache");
            File output = File.createTempFile("capture-", ".mp4", dir);
            Uri uri = FileProvider.getUriForFile(this,
                    getPackageName() + ".fileprovider", output);
            pendingVideoNoteUri = uri;
            videoCapture.launch(uri);
        } catch (IOException | IllegalArgumentException error) {
            android.util.Log.e("Burgundy", "Could not create video capture target", error);
            Toast.makeText(this, "Не удалось подготовить камеру", Toast.LENGTH_LONG).show();
        }
    }

    private void requestCurrentLocation() {
        if (currentChat == null) return;
        requestCurrentLocation(currentChat.id, 0);
    }

    private void requestCurrentLocation(long chatId, long replyToMessageId) {
        if (chatId == 0) return;
        pendingLocationChatId = chatId;
        pendingLocationReplyToMessageId = replyToMessageId;
        boolean fineGranted = ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarseGranted = ContextCompat.checkSelfPermission(this,
                android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fineGranted && !coarseGranted) {
            locationPermission.launch(android.Manifest.permission.ACCESS_FINE_LOCATION);
        } else {
            sendCurrentLocation();
        }
    }

    private void sendCurrentLocation() {
        final long targetChatId = pendingLocationChatId != 0 ? pendingLocationChatId
                : currentChat == null ? 0 : currentChat.id;
        if (targetChatId == 0) return;
        try {
            android.location.LocationManager locationManager =
                    (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (locationManager == null) throw new SecurityException("Location service unavailable");
            boolean fineGranted = ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            boolean coarseGranted = ContextCompat.checkSelfPermission(this,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            if (!fineGranted && !coarseGranted) {
                clearPendingLocationTarget();
                Toast.makeText(this, "Нет доступа к местоположению", Toast.LENGTH_LONG).show();
                return;
            }

            android.location.Location best = null;
            List<String> providers = new ArrayList<>();
            for (String provider : locationManager.getProviders(true)) {
                boolean gpsProvider = android.location.LocationManager.GPS_PROVIDER.equals(provider);
                boolean networkProvider = android.location.LocationManager.NETWORK_PROVIDER.equals(provider);
                boolean passiveProvider = android.location.LocationManager.PASSIVE_PROVIDER.equals(provider);
                if ((gpsProvider && fineGranted)
                        || ((networkProvider || passiveProvider) && coarseGranted)) {
                    providers.add(provider);
                    android.location.Location candidate = locationManager.getLastKnownLocation(provider);
                    if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                        best = candidate;
                    }
                }
            }
            long ageMs = best == null ? Long.MAX_VALUE : Math.max(0, System.currentTimeMillis() - best.getTime());
            if (best != null && ageMs <= 120_000L) {
                deliverPendingLocation(best);
                return;
            }
            if (providers.isEmpty()) {
                clearPendingLocationTarget();
                Toast.makeText(this, "Включите геолокацию и повторите попытку", Toast.LENGTH_LONG).show();
                return;
            }
            requestFreshLocation(locationManager, providers);
        } catch (SecurityException error) {
            cancelPendingLocationRequest(false);
            clearPendingLocationTarget();
            Toast.makeText(this, "Нет доступа к местоположению", Toast.LENGTH_LONG).show();
        } catch (IllegalArgumentException error) {
            cancelPendingLocationRequest(false);
            clearPendingLocationTarget();
            Toast.makeText(this, "Служба геолокации недоступна", Toast.LENGTH_LONG).show();
        }
    }

    private void requestFreshLocation(android.location.LocationManager locationManager,
                                      List<String> providers) {
        cancelPendingLocationRequest(false);
        final long generation = ++locationRequestGeneration;
        pendingLocationManager = locationManager;
        Toast.makeText(this, "Определяем геопозицию…", Toast.LENGTH_SHORT).show();
        pendingLocationListener = new android.location.LocationListener() {
            @Override public void onLocationChanged(android.location.Location location) {
                if (generation != locationRequestGeneration || location == null) return;
                cancelPendingLocationRequest(false);
                deliverPendingLocation(location);
            }
            @Override public void onProviderEnabled(String provider) { }
            @Override public void onProviderDisabled(String provider) { }
            @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
        };
        try {
            String provider = providers.contains(android.location.LocationManager.NETWORK_PROVIDER)
                    ? android.location.LocationManager.NETWORK_PROVIDER
                    : providers.contains(android.location.LocationManager.GPS_PROVIDER)
                    ? android.location.LocationManager.GPS_PROVIDER : providers.get(0);
            boolean requested = false;
            try {
                locationManager.requestSingleUpdate(provider, pendingLocationListener, Looper.getMainLooper());
                requested = true;
            } catch (IllegalArgumentException ignored) {
                // The provider may have become unavailable between discovery and the request.
            }
            if (!requested) {
                cancelPendingLocationRequest(false);
                clearPendingLocationTarget();
                Toast.makeText(this, "Не удалось запустить определение геопозиции", Toast.LENGTH_LONG).show();
                return;
            }
            pendingLocationTimeout = () -> {
                if (generation != locationRequestGeneration) return;
                cancelPendingLocationRequest(false);
                clearPendingLocationTarget();
                Toast.makeText(this, "Не удалось определить геопозицию. Повторите попытку.",
                        Toast.LENGTH_LONG).show();
            };
            locationHandler.postDelayed(pendingLocationTimeout, 20_000L);
        } catch (SecurityException error) {
            cancelPendingLocationRequest(false);
            clearPendingLocationTarget();
            Toast.makeText(this, "Нет доступа к местоположению", Toast.LENGTH_LONG).show();
        }
    }

    private void deliverPendingLocation(android.location.Location location) {
        if (location == null || pendingLocationChatId == 0) return;
        long chatId = pendingLocationChatId;
        long replyId = pendingLocationReplyToMessageId;
        clearPendingLocationTarget();
        td.sendLocation(chatId, location.getLatitude(), location.getLongitude(),
                location.hasAccuracy() ? location.getAccuracy() : 0, replyId);
        if (replyId != 0) hideOneTimeReplyKeyboard();
        Toast.makeText(this, "Геопозиция отправляется", Toast.LENGTH_SHORT).show();
    }

    private void cancelPendingLocationRequest(boolean clearTarget) {
        locationRequestGeneration++;
        if (pendingLocationTimeout != null) {
            locationHandler.removeCallbacks(pendingLocationTimeout);
            pendingLocationTimeout = null;
        }
        if (pendingLocationManager != null && pendingLocationListener != null) {
            try { pendingLocationManager.removeUpdates(pendingLocationListener); }
            catch (SecurityException ignored) { }
        }
        pendingLocationManager = null;
        pendingLocationListener = null;
        if (clearTarget) clearPendingLocationTarget();
    }

    private void clearPendingLocationTarget() {
        pendingLocationChatId = 0;
        pendingLocationReplyToMessageId = 0;
    }

    private void prepareStoryPublish(Uri uri) {
        if (uri == null) return;
        String mimeType = getContentResolver().getType(uri);
        if (mimeType != null && !mimeType.startsWith("image/")
                && !mimeType.startsWith("video/")) {
            Toast.makeText(this, "Для истории выберите фото или видео", Toast.LENGTH_LONG).show();
            return;
        }
        pendingStoryUri = uri;
        td.openSavedMessages();
    }

    private void showChatSearch(ChatItem chat) {
        EditText query = field("Поиск в переписке", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Поиск").setView(query)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Найти", (dialog, which) -> {
                    String text = query.getText().toString().trim();
                    if (text.isEmpty()) return;
                    td.searchChatMessages(chat.id, text);
                    Toast.makeText(this, "Ищем в «" + chat.title + "»", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void sendAttachment(Uri uri) {
        if (uri == null || currentChat == null) return;
        long chatId = currentChat.id;
        attachmentIoExecutor.execute(() -> {
            File copy = null;
            try {
                String mimeType = getContentResolver().getType(uri);
                String extension = mimeType == null ? null
                        : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
                File outgoingDir = new File(getCacheDir(), "outgoing");
                if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                    throw new IOException("Could not create outgoing attachment directory");
                }
                copy = File.createTempFile("upload-", extension == null ? ".bin" : "." + extension,
                        outgoingDir);
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(copy)) {
                    if (input == null) throw new IOException("The selected file could not be opened");
                    byte[] buffer = new byte[16 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                File prepared = copy;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        if (prepared.exists() && !prepared.delete()) {
                            android.util.Log.w("Burgundy", "Could not delete unused attachment copy");
                        }
                        return;
                    }
                    String path = prepared.getAbsolutePath();
                    if ("image/gif".equals(mimeType)) {
                        showMediaCaptionDialog(chatId, prepared, false, true);
                    } else if (mimeType != null && mimeType.startsWith("image/")) {
                        showMediaCaptionDialog(chatId, prepared, false);
                    } else if (mimeType != null && mimeType.startsWith("video/")) {
                        showMediaCaptionDialog(chatId, prepared, true);
                    } else {
                        td.trackOutgoingUploadFile(path);
                        if (mimeType != null && mimeType.startsWith("audio/")) {
                            td.sendAudio(chatId, path);
                        } else {
                            td.sendDocument(chatId, path);
                        }
                    }
                });
            } catch (IOException | SecurityException error) {
                android.util.Log.e("Burgundy", "Could not prepare attachment", error);
                if (copy != null && copy.exists() && !copy.delete()) {
                    android.util.Log.w("Burgundy", "Could not delete incomplete attachment copy");
                }
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, "Не удалось открыть выбранный файл", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });
    }

    private void showMediaCaptionDialog(long chatId, File media, boolean video) {
        showMediaCaptionDialog(chatId, media, video, false);
    }

    private void showMediaCaptionDialog(long chatId, File media, boolean video, boolean animation) {
        EditText caption = field("Подпись (необязательно)", android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        caption.setMinLines(2);
        String title = animation ? "Подпись к GIF" : video ? "Подпись к видео" : "Подпись к фото";
        new AlertDialog.Builder(this).setTitle(title)
                .setView(caption)
                .setOnCancelListener(dialog -> {
                    if (media.exists() && !media.delete()) android.util.Log.w("Burgundy", "Could not delete cancelled media upload");
                })
                .setNegativeButton("Отмена", (dialog, which) -> {
                    if (media.exists() && !media.delete()) android.util.Log.w("Burgundy", "Could not delete cancelled media upload");
                })
                .setPositiveButton("Отправить", (dialog, which) -> {
                    String text = caption.getText().toString().trim();
                    td.trackOutgoingUploadFile(media.getAbsolutePath());
                    if (animation) td.sendAnimation(chatId, media.getAbsolutePath(), text);
                    else if (video) td.sendVideo(chatId, media.getAbsolutePath(), text);
                    else td.sendPhoto(chatId, media.getAbsolutePath(), text);
                }).show();
    }

    private void setProfilePhoto(Uri uri) {
        if (uri == null) return;
        try {
            String mimeType = getContentResolver().getType(uri);
            if (mimeType == null || !mimeType.startsWith("image/")) {
                Toast.makeText(this, "Выберите файл изображения", Toast.LENGTH_LONG).show();
                return;
            }
            String extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            File uploadDir = new File(getFilesDir(), "profile-photo-uploads");
            if (!uploadDir.isDirectory() && !uploadDir.mkdirs()) {
                throw new IOException("Could not create profile photo directory");
            }
            File copy = File.createTempFile("profile-photo-",
                    extension == null ? ".img" : "." + extension, uploadDir);
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(copy)) {
                if (input == null) throw new IOException("The selected image could not be opened");
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }
            new AlertDialog.Builder(this).setTitle("Кто может видеть фото?")
                    .setItems(new String[]{"Все пользователи", "Только контакты"}, (dialog, selected) ->
                            td.setProfilePhoto(copy.getAbsolutePath(), selected == 0,
                                    (success, errorMessage) -> {
                                        String message = success ? "Фото профиля обновлено"
                                                : (errorMessage == null || errorMessage.isEmpty()
                                                ? "Не удалось обновить фото профиля" : errorMessage);
                                        Toast.makeText(this, message,
                                                success ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG).show();
                                        if (copy.exists() && !copy.delete()) {
                                            android.util.Log.w("Burgundy", "Could not remove temporary profile photo");
                                        }
                                    }))
                    .setNegativeButton("Отмена", (dialog, which) -> {
                        if (copy.exists() && !copy.delete()) {
                            android.util.Log.w("Burgundy", "Could not remove cancelled profile photo");
                        }
                    })
                    .show();
        } catch (IOException | SecurityException error) {
            android.util.Log.e("Burgundy", "Could not prepare profile photo", error);
            Toast.makeText(this, "Не удалось подготовить фото профиля", Toast.LENGTH_LONG).show();
        }
    }

    private void displayProfilePhoto(String path) {
        if (profileAvatarImage == null || profileAvatarInitials == null) return;
        if (path == null || path.trim().isEmpty()) {
            clearProfilePhotoDisplay();
            return;
        }
        File file = new File(path);
        if (!file.isFile()) {
            clearProfilePhotoDisplay();
            return;
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            clearProfilePhotoDisplay();
            return;
        }
        int target = Math.max(1, dp(164));
        int sample = 1;
        while (bounds.outWidth / (sample * 2) > target ||
                bounds.outHeight / (sample * 2) > target) sample *= 2;
        BitmapFactory.Options decode = new BitmapFactory.Options();
        decode.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), decode);
        if (bitmap == null) {
            clearProfilePhotoDisplay();
            return;
        }
        profileAvatarImage.setImageBitmap(bitmap);
        profileAvatarImage.setVisibility(View.VISIBLE);
        profileAvatarInitials.setVisibility(View.GONE);
    }

    private void clearProfilePhotoDisplay() {
        if (profileAvatarImage == null || profileAvatarInitials == null) return;
        profileAvatarImage.setImageDrawable(null);
        profileAvatarImage.setVisibility(View.GONE);
        profileAvatarInitials.setVisibility(View.VISIBLE);
    }

    private void toggleVoiceRecording() {
        if (voiceRecorder != null) {
            stopVoiceRecording(true);
        } else {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO)
                    != PackageManager.PERMISSION_GRANTED) {
                microphonePermission.launch(android.Manifest.permission.RECORD_AUDIO);
            } else {
                startVoiceRecording();
            }
        }
    }

    private void showCreatePoll() { showCreatePoll(0, false, false); }

    private void showCreatePoll(long replyToMessageId) {
        showCreatePoll(replyToMessageId, false, false);
    }

    private void showCreatePoll(long replyToMessageId, boolean forceRegular, boolean forceQuiz) {
        if (currentChat == null) return;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), 0);
        EditText question = field("Вопрос", android.text.InputType.TYPE_CLASS_TEXT);
        EditText options = field("Варианты — по одному на строке", android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        options.setMinLines(3);
        CheckBox anonymous = new CheckBox(this);
        anonymous.setText("Анонимный опрос");
        anonymous.setChecked(!forceQuiz);
        anonymous.setEnabled(!forceQuiz);
        CheckBox multiple = new CheckBox(this);
        multiple.setText("Несколько вариантов");
        CheckBox quiz = new CheckBox(this);
        quiz.setText("Викторина");
        if (forceRegular || forceQuiz) {
            quiz.setChecked(forceQuiz);
            quiz.setEnabled(false);
            quiz.setVisibility(View.GONE);
        }
        EditText correctOption = field("Номер правильного ответа (начиная с 1)",
                android.text.InputType.TYPE_CLASS_NUMBER);
        correctOption.setVisibility(View.GONE);
        correctOption.setVisibility(forceQuiz ? View.VISIBLE : View.GONE);
        if (forceQuiz) {
            multiple.setChecked(false);
            multiple.setEnabled(false);
        }
        quiz.setOnCheckedChangeListener((button, checked) -> {
            correctOption.setVisibility(checked ? View.VISIBLE : View.GONE);
            if (checked) multiple.setChecked(false);
        });
        form.addView(question, fieldParams());
        form.addView(options, fieldParams());
        form.addView(anonymous);
        form.addView(multiple);
        form.addView(quiz);
        form.addView(correctOption, fieldParams());
        new AlertDialog.Builder(this).setTitle("Новый опрос").setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Отправить", (dialog, which) -> {
                    String pollQuestion = question.getText().toString().trim();
                    List<String> pollOptions = new ArrayList<>();
                    for (String option : options.getText().toString().split("\\n")) {
                        String clean = option.trim();
                        if (!clean.isEmpty()) pollOptions.add(clean);
                    }
                    if (pollQuestion.isEmpty() || pollOptions.size() < 2 || pollOptions.size() > 10) {
                        Toast.makeText(this, "Укажите вопрос и от 2 до 10 вариантов ответа",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (quiz.isChecked()) {
                        int correctOptionId;
                        try {
                            correctOptionId = Integer.parseInt(correctOption.getText().toString().trim()) - 1;
                        } catch (NumberFormatException error) {
                            Toast.makeText(this, "Укажите номер правильного ответа", Toast.LENGTH_LONG).show();
                            return;
                        }
                        if (correctOptionId < 0 || correctOptionId >= pollOptions.size()) {
                            Toast.makeText(this, "Номер правильного ответа должен соответствовать варианту",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        td.sendQuiz(currentChat.id, pollQuestion, pollOptions, correctOptionId, "",
                                replyToMessageId);
                    } else {
                        td.sendPoll(currentChat.id, pollQuestion, pollOptions,
                                anonymous.isChecked(), multiple.isChecked(), replyToMessageId);
                    }
                    if (replyToMessageId != 0) hideOneTimeReplyKeyboard();
                }).show();
    }

    private void showShareContactDialog() {
        if (currentChat == null) return;
        choosingContactToSend = true;
        contactTargetChatId = currentChat.id;
        td.getContacts();
        Toast.makeText(this, "Загружаем контакты Telegram", Toast.LENGTH_SHORT).show();
    }

    private void startVoiceRecording() {
        if (currentChat == null) return;
        try {
            File dir = new File(getCacheDir(), "voice");
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Could not create voice cache");
            voiceFile = File.createTempFile("voice-", ".m4a", dir);
            voiceRecorder = new MediaRecorder();
            voiceRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            voiceRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            voiceRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            voiceRecorder.setAudioEncodingBitRate(128000);
            voiceRecorder.setAudioSamplingRate(48000);
            voiceRecorder.setOutputFile(voiceFile.getAbsolutePath());
            voiceRecorder.prepare();
            voiceRecorder.start();
            voiceStartedAt = SystemClock.elapsedRealtime();
            replyBanner.setText("Идёт запись… Нажмите «Записать голосовое» ещё раз для отправки");
            replyBanner.setVisibility(View.VISIBLE);
        } catch (IOException | RuntimeException error) {
            if (voiceRecorder != null) voiceRecorder.release();
            voiceRecorder = null;
            voiceFile = null;
            android.util.Log.e("Burgundy", "Could not start voice recording", error);
            Toast.makeText(this, "Не удалось начать запись голоса", Toast.LENGTH_LONG).show();
        }
    }

    private void stopVoiceRecording(boolean send) {
        if (voiceRecorder == null) return;
        try {
            voiceRecorder.stop();
        } catch (RuntimeException error) {
            send = false;
            android.util.Log.w("Burgundy", "Voice recording produced no data", error);
        } finally {
            voiceRecorder.release();
            voiceRecorder = null;
        }
        int duration = (int) Math.max(1, (SystemClock.elapsedRealtime() - voiceStartedAt) / 1000);
        replyBanner.setVisibility(View.GONE);
        if (send && voiceFile != null && currentChat != null) {
            td.trackOutgoingUploadFile(voiceFile.getAbsolutePath());
            td.sendVoice(currentChat.id, voiceFile.getAbsolutePath(), duration);
            Toast.makeText(this, "Голосовое отправляется", Toast.LENGTH_SHORT).show();
        } else if (voiceFile != null) {
            if (!voiceFile.delete()) android.util.Log.w("Burgundy", "Could not delete cancelled voice");
        }
        voiceFile = null;
    }

    private static String chatDraftKey(long chatId, int forumTopicId) {
        return "chat_" + chatId + "_topic_" + Math.max(0, forumTopicId);
    }

    private void persistLocalChatDraft(long chatId, int forumTopicId, String text, long replyToId) {
        if (chatId <= 0) return;
        String key = chatDraftKey(chatId, forumTopicId);
        getSharedPreferences("chat_drafts", MODE_PRIVATE).edit()
                .putString(key, text == null ? "" : text)
                .putLong(key + "_reply_to", Math.max(0L, replyToId))
                .putLong(key + "_updated_at", System.currentTimeMillis())
                .apply();
    }

    private void clearLocalChatDraft(long chatId, int forumTopicId) {
        String key = chatDraftKey(chatId, forumTopicId);
        getSharedPreferences("chat_drafts", MODE_PRIVATE).edit()
                .remove(key).remove(key + "_reply_to").remove(key + "_updated_at").apply();
    }

    private void applyServerForumTopicDraft(long chatId, ForumTopicItem topic) {
        if (currentChat == null || currentChat.id != chatId || topic == null
                || currentForumTopicId <= 0 || currentForumTopicId != topic.id
                || messageInput == null) return;
        String key = chatDraftKey(chatId, currentForumTopicId);
        SharedPreferences prefs = getSharedPreferences("chat_drafts", MODE_PRIVATE);
        ChatDraft resolved = ChatDraftResolver.resolve(
                new ChatDraft(topic.draftText, topic.draftReplyToMessageId, topic.draftDate),
                prefs.contains(key), prefs.getString(key, ""),
                prefs.getLong(key + "_reply_to", 0L), prefs.getLong(key + "_updated_at", 0L));
        if (!messageInput.getText().toString().equals(resolved.text)) {
            suppressDraftTextWatcher = true;
            messageInput.setText(resolved.text);
            messageInput.setSelection(messageInput.length());
            suppressDraftTextWatcher = false;
        }
        replyToMessageId = resolved.replyToMessageId;
        if (replyBanner != null) {
            replyBanner.setVisibility(replyToMessageId > 0 ? View.VISIBLE : View.GONE);
            if (replyToMessageId > 0) replyBanner.setText("Ответ на сообщение");
        }
    }

    private void scheduleDraftUpdate(long chatId, String text, long replyToId) {
        pendingDraftChatId = chatId;
        pendingDraftForumTopicId = currentForumTopicId;
        pendingDraftText = text == null ? "" : text;
        pendingDraftReplyToMessageId = Math.max(0, replyToId);
        if (pendingDraftUpdate != null) draftUpdateHandler.removeCallbacks(pendingDraftUpdate);
        pendingDraftUpdate = () -> {
            long targetChatId = pendingDraftChatId;
            int targetTopicId = pendingDraftForumTopicId;
            String targetText = pendingDraftText;
            long targetReplyId = pendingDraftReplyToMessageId;
            pendingDraftUpdate = null;
            if (targetChatId <= 0 || conversationViewModel == null) return;
            if (targetText.trim().isEmpty()) {
                conversationViewModel.clearDraft(targetChatId, targetTopicId);
            } else {
                conversationViewModel.updateDraft(targetChatId, targetTopicId, targetText, targetReplyId);
            }
        };
        draftUpdateHandler.postDelayed(pendingDraftUpdate, 650L);
    }

    private void flushPendingDraftUpdate() {
        if (pendingDraftUpdate == null) return;
        draftUpdateHandler.removeCallbacks(pendingDraftUpdate);
        long targetChatId = pendingDraftChatId;
        int targetTopicId = pendingDraftForumTopicId;
        String targetText = pendingDraftText;
        long targetReplyId = pendingDraftReplyToMessageId;
        pendingDraftUpdate = null;
        if (targetChatId <= 0 || conversationViewModel == null) return;
        if (targetText.trim().isEmpty()) {
            conversationViewModel.clearDraft(targetChatId, targetTopicId);
        } else {
            conversationViewModel.updateDraft(targetChatId, targetTopicId, targetText, targetReplyId);
        }
    }

    private void cancelPendingDraftUpdate() {
        if (pendingDraftUpdate != null) draftUpdateHandler.removeCallbacks(pendingDraftUpdate);
        pendingDraftUpdate = null;
        pendingDraftChatId = 0;
        pendingDraftForumTopicId = 0;
        pendingDraftText = "";
        pendingDraftReplyToMessageId = 0;
    }

    private void sendCurrentMessage() {
        if (currentChat == null || messageInput == null) return;
        if (activeForumTopicClosed) {
            Toast.makeText(this, "Эта тема форума закрыта", Toast.LENGTH_SHORT).show();
            return;
        }
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty()) return;
        conversationViewModel.cancelTyping(currentChat.id);
        lastTypingActionAt = 0;
        long chatId = currentChat.id;
        long replyId = replyToMessageId;
        messageInput.setText("");
        cancelPendingDraftUpdate();
        clearLocalChatDraft(chatId, currentForumTopicId);
        conversationViewModel.sendText(chatId, text, replyId);
        conversationViewModel.clearDraft(chatId, currentForumTopicId);
        replyToMessageId = 0;
        replyBanner.setVisibility(View.GONE);
    }

    private void showScheduleMessageDialog() {
        if (activeForumTopicClosed) {
            Toast.makeText(this, "В закрытую тему нельзя запланировать отправку", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentChat == null || messageInput == null ||
                messageInput.getText().toString().trim().isEmpty()) {
            Toast.makeText(this, "Сначала введите сообщение", Toast.LENGTH_SHORT).show();
            return;
        }
        Calendar initial = Calendar.getInstance();
        initial.add(Calendar.MINUTE, 5);
        DatePickerDialog dateDialog = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(Calendar.YEAR, year);
            selected.set(Calendar.MONTH, month);
            selected.set(Calendar.DAY_OF_MONTH, day);
            new TimePickerDialog(this, (timeView, hour, minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);
                long sendDate = selected.getTimeInMillis() / 1000L;
                if (sendDate <= System.currentTimeMillis() / 1000L) {
                    Toast.makeText(this, "Выберите время в будущем", Toast.LENGTH_LONG).show();
                    return;
                }
                long chatId = currentChat.id;
                String text = messageInput.getText().toString().trim();
                cancelPendingDraftUpdate();
                conversationViewModel.sendScheduledText(chatId, text, replyToMessageId, sendDate);
                conversationViewModel.clearDraft(chatId, currentForumTopicId);
            }, initial.get(Calendar.HOUR_OF_DAY), initial.get(Calendar.MINUTE), true).show();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
        dateDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dateDialog.show();
    }

    private void showMessageActions(MessageItem item) {
        if (item == null || currentChat == null) return;
        final long targetChatId = currentChat.id;
        td.getMessageProperties(targetChatId, item.id, capabilities ->
                td.getMessageAvailableReactions(targetChatId, item.id, reactions ->
                        showMessageActions(item, targetChatId, capabilities, reactions)));
    }

    private void showMessageActions(MessageItem item, long targetChatId,
                                    MessageCapabilities capabilities, List<String> availableReactions) {
        if (item == null || targetChatId == 0 || isFinishing() || isDestroyed()) return;
        MessageCapabilities actions = capabilities == null
                ? MessageCapabilities.none() : capabilities;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(10), dp(18), dp(22));
        GradientDrawable panelBackground = new GradientDrawable();
        panelBackground.setColor(SURFACE);
        panelBackground.setCornerRadii(new float[]{dp(26), dp(26), dp(26), dp(26), 0, 0, 0, 0});
        panel.setBackground(panelBackground);

        View handle = new View(this);
        handle.setBackground(round(MUTED, 8));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(38), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp(14);
        panel.addView(handle, handleParams);

        TextView heading = label("Сообщение · " + item.time, 13, MUTED, true);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        String preview = item.text == null || item.text.trim().isEmpty()
                ? messageContentLabel(item.contentType) : item.text.trim();
        if (preview.length() > 112) preview = preview.substring(0, 109) + "…";
        final String replyPreview = preview;
        TextView snippet = label(preview, 14, TEXT, false);
        snippet.setMaxLines(2);
        snippet.setEllipsize(android.text.TextUtils.TruncateAt.END);
        snippet.setPadding(0, dp(5), 0, dp(12));
        panel.addView(snippet, new LinearLayout.LayoutParams(-1, -2));

        if (availableReactions != null && !availableReactions.isEmpty()) {
            HorizontalScrollView reactionsScroll = new HorizontalScrollView(this);
            reactionsScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout reactions = new LinearLayout(this);
            reactions.setOrientation(LinearLayout.HORIZONTAL);
            int quickCount = Math.min(7, availableReactions.size());
            for (int reactionIndex = 0; reactionIndex < quickCount; reactionIndex++) {
                String emoji = availableReactions.get(reactionIndex);
                TextView reaction = label(emoji, 23, TEXT, false);
                reaction.setGravity(Gravity.CENTER);
                reaction.setBackground(round(SURFACE_2, 24));
                LinearLayout.LayoutParams reactionParams = new LinearLayout.LayoutParams(dp(44), dp(44));
                reactionParams.setMargins(0, 0, dp(7), 0);
                reactions.addView(reaction, reactionParams);
                reaction.setOnClickListener(v -> {
                    dialog.dismiss();
                    td.addReaction(targetChatId, item.id, emoji);
                });
            }
            if (availableReactions.size() > quickCount) {
                TextView more = label("Ещё", 12, ACCENT_LIGHT, true);
                more.setGravity(Gravity.CENTER);
                more.setBackground(round(SURFACE_2, 18));
                reactions.addView(more, new LinearLayout.LayoutParams(dp(52), dp(44)));
                more.setOnClickListener(v -> {
                    dialog.dismiss();
                    showReactionDialog(item, targetChatId, availableReactions);
                });
            }
            reactionsScroll.addView(reactions);
            LinearLayout.LayoutParams reactionsParams = new LinearLayout.LayoutParams(-1, dp(46));
            reactionsParams.bottomMargin = dp(12);
            panel.addView(reactionsScroll, reactionsParams);
        }

        View divider = new View(this);
        divider.setBackgroundColor(DIVIDER);
        panel.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        List<MessageActionOption> options = new ArrayList<>();
        if (item.outgoing && "failed_retryable".equals(item.deliveryState)) {
            options.add(new MessageActionOption("Повторить отправку", false, () -> {
                td.resendMessage(targetChatId, item.id);
            }));
        }
        if (actions.canBeReplied) {
            options.add(new MessageActionOption("Ответить", false, () -> {
                replyToMessageId = item.id;
                replyBanner.setText("Ответ на: " + replyPreview);
                replyBanner.setVisibility(View.VISIBLE);
                String currentDraftText = messageInput.getText().toString();
                persistLocalChatDraft(targetChatId, currentForumTopicId, currentDraftText, replyToMessageId);
                scheduleDraftUpdate(targetChatId, currentDraftText, replyToMessageId);
                messageInput.requestFocus();
            }));
        }
        if (actions.canBeCopied && item.text != null && !item.text.isEmpty()) {
            options.add(new MessageActionOption("Копировать", false, () -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("message", item.text));
                Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show();
            }));
        }
        if (item.editable && item.canBeEditedByServer) {
            options.add(new MessageActionOption("Изменить", false,
                    () -> showEditMessage(item, targetChatId)));
        }
        if (item.canBeForwarded) {
            options.add(new MessageActionOption("Переслать", false,
                    () -> showForwardDialog(item, targetChatId)));
        }
        if (actions.canBePinned) {
            options.add(new MessageActionOption(item.isPinned ? "Открепить" : "Закрепить", false,
                    () -> {
                        if (item.isPinned) td.unpinMessage(targetChatId, item.id);
                        else td.pinMessage(targetChatId, item.id);
                    }));
        }
        if (availableReactions != null && !availableReactions.isEmpty()) {
            options.add(new MessageActionOption("Реакция", false,
                    () -> showReactionDialog(item, targetChatId, availableReactions)));
        }
        MessageContentDescriptor selectedContent = item.contentDescriptor == null
                ? MessageContentDescriptor.empty() : item.contentDescriptor;
        if (actions.canBeSaved && item.fileId > 0 && !selectedContent.isSecret) {
            options.add(new MessageActionOption("Скачать медиа", false, () -> {
                td.downloadFile(item.fileId);
                Toast.makeText(this, "Загрузка медиа начата", Toast.LENGTH_SHORT).show();
            }));
        }
        if (item.canBeDeletedOnlyForSelf) {
            options.add(new MessageActionOption("Удалить у себя", true,
                    () -> confirmDeleteMessage(item, targetChatId, false)));
        }
        if (item.canBeDeletedForAllUsers) {
            options.add(new MessageActionOption("Удалить у всех", true,
                    () -> confirmDeleteMessage(item, targetChatId, true)));
        }

        for (int i = 0; i < options.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(5), 0, dp(5));
            MessageActionOption first = options.get(i);
            row.addView(messageActionButton(first, dialog), actionButtonLayoutParams());
            if (i + 1 < options.size()) {
                row.addView(messageActionButton(options.get(i + 1), dialog), actionButtonLayoutParams());
            } else {
                View spacer = new View(this);
                row.addView(spacer, actionButtonLayoutParams());
            }
            panel.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        dialog.setContentView(panel);
        dialog.setOnShowListener(ignored -> {
            android.view.View bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                bottomSheet.setBackgroundColor(Color.TRANSPARENT);
                com.google.android.material.bottomsheet.BottomSheetBehavior<?> behavior =
                        com.google.android.material.bottomsheet.BottomSheetBehavior.from(bottomSheet);
                behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });
        dialog.show();
    }

    private void confirmDeleteMessage(MessageItem item, long targetChatId, boolean revokeForEveryone) {
        if (item == null || targetChatId == 0) return;
        String prompt = revokeForEveryone
                ? "Удалить это сообщение у всех участников?"
                : "Удалить это сообщение только у себя?";
        new AlertDialog.Builder(this).setMessage(prompt)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (confirm, which) -> {
                    td.deleteMessage(targetChatId, item.id, revokeForEveryone);
                }).show();
    }

    private LinearLayout.LayoutParams actionButtonLayoutParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(46), 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        return params;
    }

    private MaterialButton messageActionButton(MessageActionOption option, BottomSheetDialog dialog) {
        MaterialButton button = new MaterialButton(this);
        button.setText(option.title);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(13));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                option.destructive ? withAlpha(DESTRUCTIVE, 40) : SURFACE_2));
        button.setTextColor(option.destructive ? DESTRUCTIVE : TEXT);
        button.setOnClickListener(v -> {
            dialog.dismiss();
            option.action.run();
        });
        return button;
    }

    private String messageContentLabel(String type) {
        if (type == null) return "Сообщение";
        if ("messageExpiredPhoto".equals(type)) return "Фото недоступно";
        if ("messageExpiredVideo".equals(type)) return "Видео недоступно";
        if ("messageExpiredVideoNote".equals(type)) return "Видеосообщение недоступно";
        if ("messageExpiredVoiceNote".equals(type)) return "Голосовое сообщение недоступно";
        if (type.contains("Photo")) return "Фото";
        if (type.contains("Video")) return "Видео";
        if (type.contains("Voice")) return "Голосовое сообщение";
        if (type.contains("Audio")) return "Аудиофайл";
        if (type.contains("Document")) return "Документ";
        if (type.contains("Sticker")) return "Стикер";
        if (type.contains("Poll")) return "Опрос";
        if (type.contains("Location")) return "Геопозиция";
        if (type.contains("Contact")) return "Контакт";
        return "Сообщение";
    }

    private static final class MessageActionOption {
        final String title;
        final boolean destructive;
        final Runnable action;
        MessageActionOption(String title, boolean destructive, Runnable action) {
            this.title = title;
            this.destructive = destructive;
            this.action = action;
        }
    }

    private void showReactionDialog(MessageItem item) {
        if (currentChat == null || item == null) return;
        showReactionDialog(item, currentChat.id);
    }

    private void showReactionDialog(MessageItem item, long targetChatId) {
        if (item == null || targetChatId == 0) return;
        td.getMessageAvailableReactions(targetChatId, item.id,
                reactions -> showReactionDialog(item, targetChatId, reactions));
    }

    private void showReactionDialog(MessageItem item, long targetChatId, List<String> reactions) {
        if (item == null || targetChatId == 0) return;
        if (reactions == null || reactions.isEmpty()) {
            Toast.makeText(this, "Для этого сообщения реакции недоступны", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] choices = reactions.toArray(new String[0]);
        new AlertDialog.Builder(this).setTitle("Реакция").setItems(choices, (dialog, index) -> {
            if (index >= 0 && index < choices.length) td.addReaction(targetChatId, item.id, choices[index]);
        }).show();
    }

    private void showForwardDialog(MessageItem item, long sourceChatId) {
        if (allChats.isEmpty()) {
            Toast.makeText(this, "Нет доступных чатов", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[allChats.size()];
        for (int i = 0; i < allChats.size(); i++) titles[i] = allChats.get(i).title;
        new AlertDialog.Builder(this).setTitle("Переслать в").setItems(titles, (dialog, index) -> {
            ChatItem target = allChats.get(index);
            List<Long> ids = new ArrayList<>();
            ids.add(item.id);
            td.forwardMessages(target.id, sourceChatId, ids, success ->
                    Toast.makeText(this, success ? "Переслано в «" + target.title + "»"
                            : "Не удалось переслать сообщение", success ? Toast.LENGTH_SHORT
                            : Toast.LENGTH_LONG).show());
        }).show();
    }

    private void showEditMessage(MessageItem item, long targetChatId) {
        if (targetChatId == 0 || !item.editable || !item.canBeEditedByServer) return;
        EditText input = field("Текст сообщения", android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        input.setText(item.text);
        input.setSelection(input.length());
        new AlertDialog.Builder(this)
                .setTitle("Изменить сообщение")
                .setView(input)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String updated = input.getText().toString().trim();
                    if (updated.isEmpty()) {
                        Toast.makeText(this, "Сообщение не может быть пустым", Toast.LENGTH_SHORT).show();
                    } else {
                        td.editMessageText(targetChatId, item.id, updated);
                    }
                }).show();
    }

    private void showChatActions(ChatItem item) {
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(new String[]{"Архивировать", "Вернуть из архива", "Закрепить чат",
                       "Отключить уведомления", item.markedAsUnread ? "Снять отметку непрочитанного" : "Отметить непрочитанным",
                       "Пожаловаться", "Удалить чат и историю"}, (dialog, which) -> {
                    if (which == 0) td.archiveChat(item.id, true);
                    else if (which == 1) td.archiveChat(item.id, false);
                    else if (which == 2) td.pinChat(item.id, true);
                    else if (which == 3) {
                        String[] muteChoices = {"На 1 час", "На 8 часов", "На 2 дня", "Пока не включу", "Включить уведомления"};
                        int[] muteDurations = {3600, 28800, 172800, Integer.MAX_VALUE, 0};
                        new AlertDialog.Builder(this).setTitle("Уведомления чата")
                                .setItems(muteChoices, (muteDialog, muteIndex) -> {
                                    td.muteChat(item.id, muteDurations[muteIndex]);
                                    Toast.makeText(this, muteDurations[muteIndex] == 0
                                            ? "Уведомления включаются" : "Настройка отключения отправляется",
                                            Toast.LENGTH_SHORT).show();
                                }).show();
                    } else if (which == 4) {
                        td.markChatUnread(item.id, !item.markedAsUnread);
                    } else if (which == 5) {
                        EditText details = field("Причина жалобы",
                                android.text.InputType.TYPE_CLASS_TEXT |
                                        android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                        new AlertDialog.Builder(this).setTitle("Жалоба на чат")
                                .setView(details)
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Отправить", (reportDialog, selected) ->
                                        td.reportChat(item.id, "spam", details.getText().toString()))
                                .show();
                    } else {
                        new AlertDialog.Builder(this)
                                .setMessage("Удалить чат и историю переписки?")
                                .setNegativeButton("Отмена", null)
                                .setPositiveButton("Удалить", (confirm, selected) -> td.deleteChat(item.id))
                                .show();
                    }
                })
                .show();
    }

    private LinearLayout basePage() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);
        return page;
    }
    private void addHeader(LinearLayout page, String title, Runnable back) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(12), dp(10), dp(18), dp(10));
        TextView arrow = label("‹", 32, TEXT, false); arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(42), dp(46))); arrow.setOnClickListener(v -> back.run());
        row.addView(label(title, 18, TEXT, true)); page.addView(row);
    }
    private void addBottomNavigation(LinearLayout page, int selectedTab) {
        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable glassNav = new GradientDrawable();
        glassNav.setColor(withAlpha(SURFACE_ELEVATED, 230));
        glassNav.setCornerRadius(dp(28));
        glassNav.setStroke(dp(1), withAlpha(DIVIDER, 85));
        bottom.setBackground(glassNav);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) bottom.setElevation(dp(8));
        bottom.setPadding(dp(8), dp(5), dp(8), dp(5));
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(-1, dp(66));
        bottomParams.setMargins(dp(14), dp(4), dp(14), dp(12));
        bottom.addView(navButton(R.drawable.ic_tab_people, "Контакты", selectedTab == 0, this::showContacts),
                new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton(R.drawable.ic_tab_call, "Звонки", selectedTab == 1, this::showCalls),
                new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton(R.drawable.ic_tab_chat, "Чаты", selectedTab == 2, this::showHome),
                new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton(R.drawable.ic_tab_settings, "Настройки", selectedTab == 3, this::showSettings),
                new LinearLayout.LayoutParams(0, -1, 1));
        page.addView(bottom, bottomParams);
    }

    private View navButton(int iconResource, String title, boolean selected, Runnable action) {
        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(4), dp(3), dp(4), dp(3));
        if (selected) item.setBackground(round(SURFACE_2, 18));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(selected ? ACCENT : MUTED);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        item.addView(icon, iconParams);
        TextView caption = label(title, 10, selected ? ACCENT : MUTED, selected);
        caption.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, -2);
        captionParams.topMargin = dp(2);
        item.addView(caption, captionParams);
        item.setContentDescription(title);
        item.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
            action.run();
        });
        return item;
    }
    private void setContent(View view) {
        if (!"profile".equals(currentScreen)) {
            profileAvatarImage = null;
            profileAvatarInitials = null;
        }
        root.removeAllViews();
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        animateIn(view);
    }
    private void animateIn(View view) {
        AlphaAnimation anim = new AlphaAnimation(0f, 1f);
        anim.setDuration(220); anim.setFillAfter(true); view.startAnimation(anim);
    }
    private TextView label(String text, float size, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size); view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }
    private EditText field(String hint, int type) {
        EditText edit = new EditText(this); edit.setSingleLine(type != (android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        edit.setTextColor(TEXT); edit.setHintTextColor(MUTED); edit.setHint(hint); edit.setTextSize(15); edit.setInputType(type);
        edit.setPadding(dp(16), dp(8), dp(16), dp(8)); edit.setBackground(round(SURFACE_2, 14));
        return edit;
    }
    private LinearLayout.LayoutParams fieldParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54)); p.bottomMargin = dp(10); return p;
    }
    private MaterialButton actionButton(String text) {
        MaterialButton b = new MaterialButton(this);
        b.setText(text); b.setTextColor(Color.WHITE); b.setTextSize(14); b.setCornerRadius(dp(15));
        b.setInsetTop(0); b.setInsetBottom(0); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        return b;
    }
    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((Math.max(0, Math.min(255, alpha)) & 0xFF) << 24);
    }
    private static int contrastingTextColor(int backgroundColor) {
        return Color.luminance(backgroundColor) > 0.179f ? Color.BLACK : Color.WHITE;
    }
    private GradientDrawable avatarBackground(String value) {
        int hue = Math.floorMod(value == null ? 0 : value.hashCode(), 360);
        int base = Color.HSVToColor(new float[]{hue, .48f, .72f});
        int dark = Color.HSVToColor(new float[]{hue, .68f, .40f});
        GradientDrawable avatar = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{base, dark});
        avatar.setShape(GradientDrawable.OVAL);
        return avatar;
    }
    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private String initials(String value) {
        if (value == null || value.trim().isEmpty()) return "B";
        String[] parts = value.trim().split("\\s+");
        return (parts[0].substring(0,1) + (parts.length > 1 ? parts[1].substring(0,1) : "")).toUpperCase(Locale.getDefault());
    }

    private void openMessageSearchResult(MessageSearchResult result) {
        if (result == null || result.chatId == 0 || result.messageId == 0) return;
        pendingSearchJumpChatId = result.chatId;
        pendingSearchJumpMessageId = result.messageId;
        td.closeMessageSearch();
        td.openChatById(result.chatId, result.messageId);
    }

    private final class MessageSearchAdapter extends RecyclerView.Adapter<MessageSearchHolder> {
        private List<MessageSearchResult> items = new ArrayList<>();
        MessageSearchAdapter() { setHasStableIds(true); }

        void setItems(List<MessageSearchResult> values) {
            List<MessageSearchResult> next = new ArrayList<>(values == null
                    ? Collections.emptyList() : values);
            androidx.recyclerview.widget.DiffUtil.DiffResult diff =
                    androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return items.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    MessageSearchResult a = items.get(oldPosition), b = next.get(newPosition);
                    return a.chatId == b.chatId && a.messageId == b.messageId;
                }
                @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    MessageSearchResult a = items.get(oldPosition), b = next.get(newPosition);
                    return a.chatTitle.equals(b.chatTitle) && a.preview.equals(b.preview)
                            && a.dateText.equals(b.dateText);
                }
            });
            items = next;
            diff.dispatchUpdatesTo(this);
        }

        void appendItems(List<MessageSearchResult> page) {
            if (page == null || page.isEmpty()) return;
            LinkedHashMap<String, MessageSearchResult> merged = new LinkedHashMap<>();
            for (MessageSearchResult item : items) merged.put(item.chatId + ":" + item.messageId, item);
            for (MessageSearchResult item : page) merged.putIfAbsent(item.chatId + ":" + item.messageId, item);
            setItems(new ArrayList<>(merged.values()));
        }

        @Override public long getItemId(int position) { return items.get(position).stableId(); }

        @Override public MessageSearchHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(20), dp(12), dp(20), dp(12));
            TextView chat = label("", 14, TEXT, true);
            row.addView(chat);
            TextView preview = label("", 13, MUTED, false);
            preview.setMaxLines(2);
            preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, -2);
            previewParams.topMargin = dp(5);
            row.addView(preview, previewParams);
            TextView date = label("", 10, MUTED, false);
            date.setGravity(Gravity.END);
            LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(-1, -2);
            dateParams.topMargin = dp(4);
            row.addView(date, dateParams);
            View divider = new View(MainActivity.this);
            divider.setBackgroundColor(DIVIDER);
            divider.setAlpha(.5f);
            LinearLayout container = new LinearLayout(MainActivity.this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.addView(row);
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
            dividerParams.setMargins(dp(20), 0, dp(20), 0);
            container.addView(divider, dividerParams);
            return new MessageSearchHolder(container, chat, preview, date);
        }

        @Override public void onBindViewHolder(MessageSearchHolder holder, int position) {
            MessageSearchResult item = items.get(position);
            holder.chat.setText(item.chatTitle);
            holder.preview.setText(item.preview);
            holder.date.setText(item.dateText);
            holder.itemView.setOnClickListener(v -> openMessageSearchResult(item));
        }

        @Override public int getItemCount() { return items.size(); }
    }

    private static final class MessageSearchHolder extends RecyclerView.ViewHolder {
        final TextView chat, preview, date;
        MessageSearchHolder(View itemView, TextView chat, TextView preview, TextView date) {
            super(itemView); this.chat = chat; this.preview = preview; this.date = date;
        }
    }

    private final class CallsAdapter extends RecyclerView.Adapter<CallHolder> {
        private List<CallHistoryItem> items = new ArrayList<>();
        CallsAdapter() { setHasStableIds(true); }

        void setItems(List<CallHistoryItem> nextItems) {
            List<CallHistoryItem> next = new ArrayList<>(nextItems == null ? Collections.emptyList() : nextItems);
            androidx.recyclerview.widget.DiffUtil.DiffResult diff =
                    androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return items.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return items.get(oldPosition).stableId() == next.get(newPosition).stableId();
                }
                @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    CallHistoryItem a = items.get(oldPosition), b = next.get(newPosition);
                    return a.title.equals(b.title) && a.dateText.equals(b.dateText)
                            && a.directionText.equals(b.directionText) && a.durationText.equals(b.durationText)
                            && a.video == b.video && a.missed == b.missed;
                }
            });
            items = next;
            diff.dispatchUpdatesTo(this);
        }

        void appendItems(List<CallHistoryItem> page) {
            if (page == null || page.isEmpty()) return;
            java.util.LinkedHashMap<Long, CallHistoryItem> merged = new java.util.LinkedHashMap<>();
            for (CallHistoryItem item : items) merged.put(item.stableId(), item);
            for (CallHistoryItem item : page) merged.putIfAbsent(item.stableId(), item);
            setItems(new ArrayList<>(merged.values()));
        }

        @Override public long getItemId(int position) { return items.get(position).stableId(); }

        @Override public CallHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout container = new LinearLayout(MainActivity.this);
            container.setOrientation(LinearLayout.VERTICAL);
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18), dp(10), dp(18), dp(10));
            TextView avatar = label("", 15, TEXT, true);
            avatar.setGravity(Gravity.CENTER);
            row.addView(avatar, new LinearLayout.LayoutParams(dp(52), dp(52)));
            LinearLayout text = new LinearLayout(MainActivity.this);
            text.setOrientation(LinearLayout.VERTICAL);
            text.setPadding(dp(14), 0, dp(8), 0);
            row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            TextView title = label("", 15, TEXT, true);
            text.addView(title);
            TextView subtitle = label("", 12, MUTED, false);
            LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1, -2);
            subParams.topMargin = dp(4);
            text.addView(subtitle, subParams);
            LinearLayout right = new LinearLayout(MainActivity.this);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.END);
            TextView date = label("", 10, MUTED, false);
            right.addView(date);
            TextView duration = label("", 11, MUTED, false);
            LinearLayout.LayoutParams durationParams = new LinearLayout.LayoutParams(-2, -2);
            durationParams.topMargin = dp(5);
            right.addView(duration, durationParams);
            row.addView(right);
            container.addView(row);
            View divider = new View(MainActivity.this);
            divider.setBackgroundColor(DIVIDER);
            divider.setAlpha(.55f);
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
            dividerParams.setMargins(dp(84), 0, dp(18), 0);
            container.addView(divider, dividerParams);
            return new CallHolder(container, avatar, title, subtitle, date, duration);
        }

        @Override public void onBindViewHolder(CallHolder holder, int position) {
            CallHistoryItem item = items.get(position);
            holder.avatar.setText(initials(item.title));
            holder.avatar.setBackground(avatarBackground(item.title));
            holder.title.setText(item.title);
            holder.subtitle.setText((item.video ? "Видеозвонок" : "Аудиозвонок") + " · " + item.directionText);
            holder.subtitle.setTextColor(item.missed ? DESTRUCTIVE : MUTED);
            holder.date.setText(item.dateText);
            holder.duration.setText(item.durationText.isEmpty() ? item.reasonText : item.durationText);
            holder.duration.setTextColor(item.missed ? DESTRUCTIVE : MUTED);
            holder.itemView.setOnClickListener(v -> showCallDetails(item));
            holder.itemView.setOnLongClickListener(v -> { showCallDetails(item); return true; });
        }

        @Override public int getItemCount() { return items.size(); }
    }

    private static final class CallHolder extends RecyclerView.ViewHolder {
        final TextView avatar, title, subtitle, date, duration;
        CallHolder(View itemView, TextView avatar, TextView title, TextView subtitle,
                   TextView date, TextView duration) {
            super(itemView); this.avatar = avatar; this.title = title; this.subtitle = subtitle;
            this.date = date; this.duration = duration;
        }
    }

    private void showCallDetails(CallHistoryItem call) {
        String details = call.directionText + "\n" + call.dateText
                + (call.durationText.isEmpty() ? "" : "\nПродолжительность: " + call.durationText)
                + (call.reasonText.isEmpty() ? "" : "\nСтатус: " + call.reasonText);
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(call.title).setMessage(details)
                .setNegativeButton("Закрыть", null);
        if (call.chatId != 0) builder.setPositiveButton("Открыть чат", (dialog, which) -> td.openChatById(call.chatId));
        builder.show();
    }

    private final class ContactsAdapter extends RecyclerView.Adapter<ContactHolder> {
        private List<UserItem> items = new ArrayList<>();

        ContactsAdapter() { setHasStableIds(true); }

        void setItems(List<UserItem> nextItems) {
            List<UserItem> next = new ArrayList<>(nextItems == null ? Collections.emptyList() : nextItems);
            androidx.recyclerview.widget.DiffUtil.DiffResult diff =
                    androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return items.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return items.get(oldPosition).id == next.get(newPosition).id;
                }
                @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    UserItem a = items.get(oldPosition);
                    UserItem b = next.get(newPosition);
                    return a.name.equals(b.name) && a.username.equals(b.username)
                            && a.statusText.equals(b.statusText) && a.online == b.online
                            && a.avatarPath.equals(b.avatarPath);
                }
            });
            items = next;
            diff.dispatchUpdatesTo(this);
        }

        @Override public long getItemId(int position) { return items.get(position).id; }

        @Override public ContactHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout container = new LinearLayout(MainActivity.this);
            container.setOrientation(LinearLayout.VERTICAL);
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18), dp(9), dp(18), dp(9));

            FrameLayout avatarFrame = new FrameLayout(MainActivity.this);
            avatarFrame.setBackground(avatarBackground("contact"));
            avatarFrame.setClipToOutline(true);
            ImageView photo = new ImageView(MainActivity.this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avatarFrame.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            TextView initials = label("", 15, TEXT, true);
            initials.setGravity(Gravity.CENTER);
            avatarFrame.addView(initials, new FrameLayout.LayoutParams(-1, -1));
            row.addView(avatarFrame, new LinearLayout.LayoutParams(dp(52), dp(52)));

            LinearLayout textColumn = new LinearLayout(MainActivity.this);
            textColumn.setOrientation(LinearLayout.VERTICAL);
            textColumn.setPadding(dp(14), 0, dp(8), 0);
            row.addView(textColumn, new LinearLayout.LayoutParams(0, -2, 1));
            TextView name = label("", 15, TEXT, true);
            textColumn.addView(name);
            TextView subtitle = label("", 12, MUTED, false);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
            subtitleParams.topMargin = dp(4);
            textColumn.addView(subtitle, subtitleParams);
            TextView chevron = label("›", 25, MUTED, false);
            row.addView(chevron, new LinearLayout.LayoutParams(dp(22), -2));
            container.addView(row);
            View divider = new View(MainActivity.this);
            divider.setBackgroundColor(DIVIDER);
            divider.setAlpha(.55f);
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
            dividerParams.setMargins(dp(84), 0, dp(18), 0);
            container.addView(divider, dividerParams);
            return new ContactHolder(container, photo, initials, name, subtitle);
        }

        @Override public void onBindViewHolder(ContactHolder holder, int position) {
            UserItem user = items.get(position);
            holder.boundUserId = user.id;
            holder.title.setText(user.name);
            holder.subtitle.setText(user.statusText + (user.username.isEmpty() ? "" : "  ·  @" + user.username));
            holder.subtitle.setTextColor(user.online ? SUCCESS : MUTED);
            holder.photo.setImageDrawable(null);
            holder.photo.setBackground(avatarBackground(user.name));
            holder.photoPath = user.avatarPath;
            if (user.avatarPath.isEmpty()) {
                holder.photo.setVisibility(View.INVISIBLE);
                holder.initials.setVisibility(View.VISIBLE);
                holder.initials.setText(initials(user.name));
            } else {
                holder.initials.setVisibility(View.GONE);
                holder.photo.setVisibility(View.VISIBLE);
                Bitmap cached = avatarBitmapCache.get(user.avatarPath);
                if (cached != null && !cached.isRecycled()) {
                    holder.photo.setImageBitmap(cached);
                } else {
                    String path = user.avatarPath;
                    try {
                        avatarExecutor.execute(() -> {
                            Bitmap decoded = null;
                            try {
                                BitmapFactory.Options options = new BitmapFactory.Options();
                                options.inSampleSize = 2;
                                decoded = BitmapFactory.decodeFile(path, options);
                            } catch (RuntimeException ignored) {}
                            if (decoded == null) return;
                            avatarBitmapCache.put(path, decoded);
                            Bitmap result = decoded;
                            runOnUiThread(() -> {
                                if (!isFinishing() && path.equals(holder.photoPath)
                                        && holder.boundUserId == user.id && holder.photo.getWindowToken() != null) {
                                    holder.photo.setImageBitmap(result);
                                }
                            });
                        });
                    } catch (java.util.concurrent.RejectedExecutionException ignored) {}
                }
            }
            holder.itemView.setOnClickListener(v -> {
                if ("search".equals(currentScreen)) td.createPrivateChat(user.id);
                else showUserProfile(user);
            });
            holder.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(MainActivity.this).setTitle(user.name)
                        .setItems(new String[]{"Открыть профиль", "Написать", "Удалить контакт"}, (dialog, action) -> {
                            if (action == 0) showUserProfile(user);
                            else if (action == 1) td.createPrivateChat(user.id);
                            else new AlertDialog.Builder(MainActivity.this)
                                    .setMessage("Удалить " + user.name + " из контактов?")
                                    .setNegativeButton("Отмена", null)
                                    .setPositiveButton("Удалить", (confirm, which) -> td.removeContact(user.id))
                                    .show();
                        }).setNegativeButton("Отмена", null).show();
                return true;
            });
        }

        @Override public int getItemCount() { return items.size(); }
    }

    private static final class ContactHolder extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView initials;
        final TextView title;
        final TextView subtitle;
        long boundUserId;
        String photoPath = "";
        ContactHolder(View itemView, ImageView photo, TextView initials, TextView title, TextView subtitle) {
            super(itemView);
            this.photo = photo;
            this.initials = initials;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    private final class ChatAdapter extends RecyclerView.Adapter<ChatHolder> {
        private List<ChatItem> items;
        private final ChatClick click;
        ChatAdapter(List<ChatItem> items, ChatClick click) {
            this.items = new ArrayList<>(items == null ? Collections.emptyList() : items);
            this.click = click;
            setHasStableIds(true);
        }
        void setItems(List<ChatItem> list) {
            List<ChatItem> next = new ArrayList<>(list == null ? Collections.emptyList() : list);
            androidx.recyclerview.widget.DiffUtil.DiffResult diff =
                    androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return items.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldPosition, int newPosition) {
                    return items.get(oldPosition).id == next.get(newPosition).id;
                }
                @Override public boolean areContentsTheSame(int oldPosition, int newPosition) {
                    ChatItem a = items.get(oldPosition);
                    ChatItem b = next.get(newPosition);
                    return a.title.equals(b.title) && a.preview.equals(b.preview)
                            && a.time.equals(b.time) && a.unread == b.unread
                            && a.archived == b.archived && a.pinned == b.pinned
                            && a.positionOrder == b.positionOrder && a.folderIds.equals(b.folderIds)
                            && a.folderPositionOrders.equals(b.folderPositionOrders)
                            && a.onlineMemberCount == b.onlineMemberCount
                            && a.hasScheduledMessages == b.hasScheduledMessages
                            && a.markedAsUnread == b.markedAsUnread
                            && a.avatarFileId == b.avatarFileId;
                }
            });
            items = next;
            diff.dispatchUpdatesTo(this);
        }
        @Override public long getItemId(int position) { return items.get(position).id; }
        @Override public ChatHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(MainActivity.this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(18), dp(10), dp(18), dp(10));
            FrameLayout avatarFrame = new FrameLayout(MainActivity.this);
            avatarFrame.setBackground(avatarBackground("chat"));
            avatarFrame.setClipToOutline(true);
            ImageView avatarPhoto = new ImageView(MainActivity.this);
            avatarPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avatarPhoto.setVisibility(View.INVISIBLE);
            avatarFrame.addView(avatarPhoto, new FrameLayout.LayoutParams(-1, -1));
            TextView avatarInitials = label("B", 16, TEXT, true);
            avatarInitials.setGravity(Gravity.CENTER);
            avatarFrame.addView(avatarInitials, new FrameLayout.LayoutParams(-1, -1));
            row.addView(avatarFrame, new LinearLayout.LayoutParams(dp(54), dp(54)));
            LinearLayout texts = new LinearLayout(MainActivity.this); texts.setOrientation(LinearLayout.VERTICAL); texts.setPadding(dp(14), 0, 0, 0);
            row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            TextView title = label("", 15, TEXT, true); texts.addView(title);
            TextView preview = label("", 12, MUTED, false);
            preview.setMaxLines(1);
            preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.topMargin = dp(5); texts.addView(preview, pp);
            LinearLayout right = new LinearLayout(MainActivity.this); right.setOrientation(LinearLayout.VERTICAL); right.setGravity(Gravity.END);
            TextView time = label("", 10, ACCENT_LIGHT, false); right.addView(time);
            TextView unread = label("", 10, Color.WHITE, true); unread.setGravity(Gravity.CENTER); unread.setBackground(round(ACCENT, 20));
            unread.setPadding(dp(6), 0, dp(6), 0);
            LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-2, dp(20)); up.topMargin = dp(8); right.addView(unread, up);
            row.addView(right);
            View divider = new View(MainActivity.this); divider.setBackgroundColor(DIVIDER);
            LinearLayout container = new LinearLayout(MainActivity.this); container.setOrientation(LinearLayout.VERTICAL);
            container.addView(row); divider.setAlpha(.55f);
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(1));
            dividerParams.setMargins(dp(86), 0, dp(18), 0);
            container.addView(divider, dividerParams);
            return new ChatHolder(container, title, preview, time, unread,
                    avatarFrame, avatarPhoto, avatarInitials);
        }
        void onAvatarPathAvailable(int fileId) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).avatarFileId == fileId) notifyItemChanged(i);
            }
        }
        @Override public void onBindViewHolder(ChatHolder h, int position) {
            ChatItem item = items.get(position);
            h.boundChatId = item.id;
            h.boundAvatarFileId = item.avatarFileId;
            h.title.setText((item.pinned ? "⌖ " : "") + item.title);
            h.preview.setText(item.preview);
            h.time.setText(item.time);
            h.avatarFrame.setBackground(avatarBackground(item.title));
            h.avatarPhoto.setImageDrawable(null);
            h.avatarPhoto.setVisibility(View.INVISIBLE);
            h.avatarInitials.setVisibility(View.VISIBLE);
            h.avatarInitials.setText(initials(item.title));
            String avatarPath = chatAvatarPaths.get(item.avatarFileId);
            if (avatarPath != null && !avatarPath.isEmpty()) {
                Bitmap cachedAvatar = avatarBitmapCache.get(avatarPath);
                if (cachedAvatar != null && !cachedAvatar.isRecycled()) {
                    h.avatarPhoto.setImageBitmap(cachedAvatar);
                    h.avatarPhoto.setVisibility(View.VISIBLE);
                    h.avatarInitials.setVisibility(View.GONE);
                } else {
                    try {
                        avatarExecutor.execute(() -> {
                            Bitmap decoded = null;
                            try {
                                BitmapFactory.Options options = new BitmapFactory.Options();
                                options.inSampleSize = 2;
                                decoded = BitmapFactory.decodeFile(avatarPath, options);
                            } catch (RuntimeException ignored) {}
                            if (decoded == null) return;
                            avatarBitmapCache.put(avatarPath, decoded);
                            Bitmap result = decoded;
                            runOnUiThread(() -> {
                                if (!isFinishing() && h.boundChatId == item.id
                                        && h.boundAvatarFileId == item.avatarFileId
                                        && avatarPath.equals(chatAvatarPaths.get(item.avatarFileId))
                                        && h.avatarPhoto.getWindowToken() != null) {
                                    h.avatarPhoto.setImageBitmap(result);
                                    h.avatarPhoto.setVisibility(View.VISIBLE);
                                    h.avatarInitials.setVisibility(View.GONE);
                                }
                            });
                        });
                    } catch (java.util.concurrent.RejectedExecutionException ignored) {}
                }
            } else if (item.avatarFileId > 0) {
                td.requestChatAvatar(item.id);
            }
            boolean showUnread = item.unread > 0 || item.markedAsUnread;
            h.unread.setText(item.unread > 0 ? String.valueOf(item.unread) : (item.markedAsUnread ? "•" : ""));
            h.unread.setBackground(round(item.markedAsUnread && item.unread == 0
                    ? SURFACE_ELEVATED : ACCENT, 20));
            h.unread.setVisibility(showUnread ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> click.open(item));
            h.itemView.setOnLongClickListener(v -> { showChatActions(item); return true; });
        }
        @Override public int getItemCount() { return items.size(); }
    }
    private static final class ChatHolder extends RecyclerView.ViewHolder {
        final TextView title, preview, time, unread, avatarInitials;
        final FrameLayout avatarFrame;
        final ImageView avatarPhoto;
        long boundChatId;
        int boundAvatarFileId;
        ChatHolder(View v, TextView t, TextView p, TextView tm, TextView u,
                   FrameLayout frame, ImageView photo, TextView initials) {
            super(v);
            title = t;
            preview = p;
            time = tm;
            unread = u;
            avatarFrame = frame;
            avatarPhoto = photo;
            avatarInitials = initials;
        }
    }
    private interface ChatClick { void open(ChatItem item); }

    private final class MessageAdapter extends RecyclerView.Adapter<MessageHolder> {
        private List<MessageItem> items;

        MessageAdapter(List<MessageItem> items) {
            this.items = new ArrayList<>(items);
            setHasStableIds(true);
        }

        void setItems(List<MessageItem> list) {
            List<MessageItem> next = new ArrayList<>(list);
            androidx.recyclerview.widget.DiffUtil.DiffResult diff =
                    androidx.recyclerview.widget.DiffUtil.calculateDiff(new androidx.recyclerview.widget.DiffUtil.Callback() {
                @Override public int getOldListSize() { return items.size(); }
                @Override public int getNewListSize() { return next.size(); }
                @Override public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return items.get(oldItemPosition).id == next.get(newItemPosition).id;
                }
                @Override public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    MessageItem a = items.get(oldItemPosition);
                    MessageItem b = next.get(newItemPosition);
                    return a.text.equals(b.text) && a.time.equals(b.time)
                            && a.date == b.date && a.outgoing == b.outgoing
                            && a.editable == b.editable
                            && a.canBeEditedByServer == b.canBeEditedByServer
                            && a.canBeForwarded == b.canBeForwarded
                            && a.canBeDeletedOnlyForSelf == b.canBeDeletedOnlyForSelf
                            && a.canBeDeletedForAllUsers == b.canBeDeletedForAllUsers
                            && a.isPinned == b.isPinned
                            && a.deliveryState.equals(b.deliveryState)
                            && a.reactionSummary.equals(b.reactionSummary)
                            && a.chosenReaction.equals(b.chosenReaction)
                            && a.contentType.equals(b.contentType)
                            && a.fileId == b.fileId && a.fileSize == b.fileSize
                            && a.fileName.equals(b.fileName)
                            && a.pollQuestion.equals(b.pollQuestion)
                            && a.pollOptions.equals(b.pollOptions)
                            && a.pollOptionVoteCounts.equals(b.pollOptionVoteCounts)
                            && a.pollChosenOptions.equals(b.pollChosenOptions)
                            && a.pollClosed == b.pollClosed
                            && a.pollAllowsMultiple == b.pollAllowsMultiple
                            && a.pollIsQuiz == b.pollIsQuiz
                            && a.pollCorrectOptionId == b.pollCorrectOptionId
                            && a.pollCorrectOptionIds.equals(b.pollCorrectOptionIds)
                            && a.pollTotalVoterCount == b.pollTotalVoterCount
                            && a.pollIsAnonymous == b.pollIsAnonymous
                            && a.pollVotePercentages.equals(b.pollVotePercentages)
                            && a.pollBeingChosenOptions.equals(b.pollBeingChosenOptions)
                            && a.contentDescriptor.signature().equals(b.contentDescriptor.signature())
                            && textEntitySignature(a.textEntities).equals(textEntitySignature(b.textEntities))
                            && keyboardSignature(a.botKeyboard).equals(keyboardSignature(b.botKeyboard));
                }
            });
            items = next;
            diff.dispatchUpdatesTo(this);
        }

        @Override public long getItemId(int position) { return items.get(position).id; }

        void notifyFileChanged(int fileId) {
            if (fileId <= 0) return;
            for (int i = 0; i < items.size(); i++) {
                MessageContentDescriptor descriptor = items.get(i).contentDescriptor;
                if (descriptor != null && descriptor.fileId == fileId) notifyItemChanged(i, "file_progress");
            }
        }

        @Override public MessageHolder onCreateViewHolder(android.view.ViewGroup parent, int type) {
            LinearLayout outer = new LinearLayout(MainActivity.this);
            outer.setOrientation(LinearLayout.VERTICAL);
            outer.setPadding(dp(6), dp(4), dp(6), dp(4));
            TextView dateDivider = label("", 11, MUTED, true);
            dateDivider.setGravity(Gravity.CENTER);
            dateDivider.setPadding(dp(12), dp(5), dp(12), dp(5));
            dateDivider.setBackground(round(SURFACE_ELEVATED, 24));
            dateDivider.setVisibility(View.GONE);
            LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(-2, -2);
            dateParams.gravity = Gravity.CENTER_HORIZONTAL;
            dateParams.topMargin = dp(7);
            dateParams.bottomMargin = dp(7);
            outer.addView(dateDivider, dateParams);
            MaterialCardView bubble = new MaterialCardView(MainActivity.this);
            bubble.setCardElevation(0);
            bubble.setRadius(dp(17));
            LinearLayout content = new LinearLayout(MainActivity.this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(13), dp(9), dp(13), dp(7));
            TextView body = label("", 14, TEXT, false);
            content.addView(body);
            LinearLayout pollContainer = new LinearLayout(MainActivity.this);
            pollContainer.setOrientation(LinearLayout.VERTICAL);
            pollContainer.setPadding(dp(9), dp(8), dp(9), dp(8));
            pollContainer.setBackground(round(SURFACE_2, 12));
            pollContainer.setVisibility(View.GONE);
            LinearLayout.LayoutParams pollParams = new LinearLayout.LayoutParams(-1, -2);
            pollParams.topMargin = dp(5);
            pollParams.bottomMargin = dp(3);
            content.addView(pollContainer, pollParams);
            LinearLayout checklistContainer = new LinearLayout(MainActivity.this);
            checklistContainer.setOrientation(LinearLayout.VERTICAL);
            checklistContainer.setPadding(dp(10), dp(8), dp(10), dp(8));
            checklistContainer.setBackground(round(SURFACE_2, 12));
            checklistContainer.setVisibility(View.GONE);
            LinearLayout.LayoutParams checklistParams = new LinearLayout.LayoutParams(-1, -2);
            checklistParams.topMargin = dp(5);
            checklistParams.bottomMargin = dp(3);
            content.addView(checklistContainer, checklistParams);
            MaterialCardView mediaPanel = new MaterialCardView(MainActivity.this);
            mediaPanel.setCardElevation(0);
            mediaPanel.setRadius(dp(12));
            mediaPanel.setCardBackgroundColor(SURFACE_ELEVATED);
            LinearLayout mediaRow = new LinearLayout(MainActivity.this);
            mediaRow.setGravity(Gravity.CENTER_VERTICAL);
            mediaRow.setOrientation(LinearLayout.HORIZONTAL);
            mediaRow.setPadding(dp(10), dp(8), dp(8), dp(8));
            ImageView mediaIcon = new ImageView(MainActivity.this);
            mediaIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            mediaIcon.setColorFilter(TEXT);
            mediaRow.addView(mediaIcon, new LinearLayout.LayoutParams(dp(56), dp(56)));
            LinearLayout mediaTextColumn = new LinearLayout(MainActivity.this);
            mediaTextColumn.setOrientation(LinearLayout.VERTICAL);
            mediaTextColumn.setPadding(dp(9), 0, dp(7), 0);
            TextView mediaTitle = label("", 13, TEXT, true);
            TextView mediaSubtitle = label("", 11, MUTED, false);
            mediaTextColumn.addView(mediaTitle);
            mediaTextColumn.addView(mediaSubtitle);
            WaveformView waveformView = new WaveformView(MainActivity.this);
            waveformView.setVisibility(View.GONE);
            LinearLayout.LayoutParams waveformParams = new LinearLayout.LayoutParams(-1, dp(22));
            waveformParams.topMargin = dp(4);
            mediaTextColumn.addView(waveformView, waveformParams);
            mediaRow.addView(mediaTextColumn, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView mediaAction = label("Открыть", 11, ACCENT_LIGHT, true);
            mediaAction.setGravity(Gravity.CENTER);
            mediaAction.setPadding(dp(8), dp(7), dp(8), dp(7));
            mediaAction.setBackground(round(withAlpha(ACCENT, 52), 10));
            mediaRow.addView(mediaAction, new LinearLayout.LayoutParams(-2, -2));
            mediaPanel.addView(mediaRow);
            mediaPanel.setVisibility(View.GONE);
            LinearLayout.LayoutParams mediaParams = new LinearLayout.LayoutParams(-1, -2);
            mediaParams.topMargin = dp(5);
            mediaParams.bottomMargin = dp(3);
            content.addView(mediaPanel, mediaParams);
            TextView reactions = label("", 12, ACCENT_LIGHT, true);
            reactions.setPadding(0, dp(5), 0, 0);
            reactions.setVisibility(View.GONE);
            content.addView(reactions);
            TextView time = label("", 10, MUTED, false);
            time.setGravity(Gravity.RIGHT);
            LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(-1, -2);
            timeParams.topMargin = dp(3);
            content.addView(time, timeParams);
            bubble.addView(content);
            outer.addView(bubble, new LinearLayout.LayoutParams(-2, -2));

            LinearLayout inlineKeyboard = new LinearLayout(MainActivity.this);
            inlineKeyboard.setOrientation(LinearLayout.VERTICAL);
            inlineKeyboard.setVisibility(View.GONE);
            LinearLayout.LayoutParams keyboardParams = new LinearLayout.LayoutParams(-1, -2);
            keyboardParams.topMargin = dp(4);
            outer.addView(inlineKeyboard, keyboardParams);
            return new MessageHolder(outer, bubble, body, pollContainer, checklistContainer, mediaPanel, mediaIcon, mediaTitle,
                    mediaSubtitle, waveformView, mediaAction, reactions, time, inlineKeyboard, dateDivider);
        }

        @Override public void onBindViewHolder(MessageHolder h, int position) {
            MessageItem item = items.get(position);
            boolean showDateDivider = position == 0 || !sameCalendarDay(items.get(position - 1).date, item.date);
            h.dateDivider.setVisibility(showDateDivider ? View.VISIBLE : View.GONE);
            if (showDateDivider) h.dateDivider.setText(messageDateHeader(item.date));
            MessageContentDescriptor descriptor = item.contentDescriptor == null
                    ? MessageContentDescriptor.empty() : item.contentDescriptor;
            String downloadState = descriptor.fileId > 0 ? mediaDownloadProgress.get(descriptor.fileId) : null;
            String formattedSize = descriptor.fileSize > 0
                    ? android.text.format.Formatter.formatShortFileSize(MainActivity.this, descriptor.fileSize) : "";
            MessageContentRenderer.Presentation contentPresentation = MessageContentRenderer.present(
                    descriptor, item.text, downloadState, formattedSize);
            boolean hasPoll = "poll".equals(descriptor.kind) || !item.pollQuestion.isEmpty();
            boolean serviceMessage = "service".equals(descriptor.kind);
            if (hasPoll) {
                h.body.setVisibility(View.GONE);
                h.body.setOnClickListener(null);
                h.body.setMovementMethod(null);
                bindPoll(h, item);
            } else {
                h.pollContainer.setVisibility(View.GONE);
                h.pollContainer.removeAllViews();
                if (serviceMessage) {
                    String notice = descriptor.title == null ? "Системное событие" : descriptor.title;
                    if (descriptor.subtitle != null && !descriptor.subtitle.isEmpty()) {
                        notice += "\n" + descriptor.subtitle;
                    }
                    if (descriptor.hasRelatedMessageAction()) {
                        notice += "\nОткрыть связанное сообщение  ›";
                    }
                    h.body.setText(notice);
                    h.body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
                    h.body.setTextColor(descriptor.hasRelatedMessageAction() ? ACCENT_LIGHT : MUTED);
                    h.body.setGravity(Gravity.CENTER);
                    h.body.setPadding(dp(11), dp(7), dp(11), dp(7));
                    h.body.setBackground(round(withAlpha(descriptor.hasRelatedMessageAction()
                            ? ACCENT : DIVIDER, descriptor.hasRelatedMessageAction() ? 102 : 85), 13));
                    h.body.setMaxWidth(Math.min(dp(300),
                            Math.max(dp(160), getResources().getDisplayMetrics().widthPixels - dp(52))));
                    h.body.setMaxLines(5);
                    h.body.setContentDescription(descriptor.hasRelatedMessageAction()
                            ? notice + ". Нажмите, чтобы открыть связанное сообщение" : notice);
                } else {
                    h.body.setText(styledMessageText(item));
                    boolean animatedEmoji = "messageAnimatedEmoji".equals(item.contentType);
                    h.body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, animatedEmoji ? 34 : 15);
                    h.body.setTextColor(TEXT);
                    h.body.setGravity(Gravity.START);
                    h.body.setPadding(0, 0, 0, 0);
                    h.body.setBackground(null);
                    h.body.setMaxWidth(Integer.MAX_VALUE);
                    h.body.setMaxLines(Integer.MAX_VALUE);
                }
                h.body.setVisibility(serviceMessage || contentPresentation.showBody ? View.VISIBLE : View.GONE);
                boolean hasInteractiveEntities = item.textEntities.stream().anyMatch(entity ->
                        "textEntityTypeTextUrl".equals(entity.type) || "textEntityTypeUrl".equals(entity.type) ||
                                "textEntityTypeEmailAddress".equals(entity.type) ||
                                "textEntityTypePhoneNumber".equals(entity.type) ||
                                "textEntityTypeMentionName".equals(entity.type) ||
                                "textEntityTypeSpoiler".equals(entity.type));
                h.body.setMovementMethod(!serviceMessage && hasInteractiveEntities
                        ? LinkMovementMethod.getInstance() : null);
                h.body.setHighlightColor(Color.TRANSPARENT);
                h.body.setLinkTextColor(ACCENT_LIGHT);
                h.body.setOnClickListener(null);
                boolean hasRelatedServiceMessage = serviceMessage && descriptor.hasRelatedMessageAction();
                h.body.setClickable(hasRelatedServiceMessage);
                h.body.setContentDescription(hasRelatedServiceMessage
                        ? "Открыть связанное сообщение в истории чата" : null);
                h.body.setOnClickListener(hasRelatedServiceMessage
                        ? v -> MainActivity.this.openRelatedServiceMessage(item) : null);
            }
            bindChecklist(h, item, descriptor, contentPresentation);
            h.mediaPanel.setVisibility(contentPresentation.showCard ? View.VISIBLE : View.GONE);
            if (contentPresentation.showCard) {
                long mediaChatId = currentChat == null ? 0 : currentChat.id;
                boolean mediaSpoilerHidden = descriptor.hasSpoiler
                        && !spoilerStateStore.isRevealed(mediaChatId, item.id, -1, 0, 1);
                // TDLib secret media is only meant to be exposed during an explicit press-and-hold
                // viewing session. Until that ephemeral viewer and expiry lifecycle exist, never
                // show its minithumbnail or route the tap to a normal persistent viewer/downloader.
                boolean secretMediaBlocked = descriptor.isSecret;
                boolean protectedMedia = mediaSpoilerHidden || secretMediaBlocked;
                h.mediaTitle.setText(secretMediaBlocked ? "Секретное медиа"
                        : mediaSpoilerHidden ? "Медиа со спойлером" : contentPresentation.title);
                String mediaSubtitle = secretMediaBlocked ? "Временный просмотр пока не поддерживается"
                        : mediaSpoilerHidden ? "Нажмите, чтобы показать" : contentPresentation.subtitle;
                h.mediaSubtitle.setText(mediaSubtitle);
                h.mediaSubtitle.setVisibility(mediaSubtitle.isEmpty() ? View.GONE : View.VISIBLE);
                if (contentPresentation.showWaveform) {
                    h.waveform.setWaveform(decodeWaveform(descriptor.waveformBase64));
                    h.waveform.setVisibility(View.VISIBLE);
                } else {
                    h.waveform.setWaveform(null);
                    h.waveform.setVisibility(View.GONE);
                }
                int icon = "location".equals(contentPresentation.iconKind)
                        ? R.drawable.ic_media_location
                        : "contact".equals(contentPresentation.iconKind) ? R.drawable.ic_media_contact
                        : "play".equals(contentPresentation.iconKind) ? R.drawable.ic_media_play
                        : R.drawable.ic_media_attachment;
                h.mediaIcon.setImageResource(icon);
                h.mediaIcon.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                h.mediaIcon.setBackground(round(SURFACE_2, 9));
                h.mediaIcon.setClipToOutline(true);
                if (!protectedMedia && contentPresentation.showThumbnail
                        && descriptor.miniThumbnailBase64.length() <= 65536) {
                    Bitmap thumbnail = mediaThumbnailCache.get(descriptor.miniThumbnailBase64);
                    if (thumbnail == null) {
                        try {
                            byte[] bytes = android.util.Base64.decode(descriptor.miniThumbnailBase64,
                                    android.util.Base64.DEFAULT);
                            BitmapFactory.Options bounds = new BitmapFactory.Options();
                            bounds.inJustDecodeBounds = true;
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
                            if (bounds.outWidth > 0 && bounds.outHeight > 0
                                    && bounds.outWidth <= 256 && bounds.outHeight <= 256) {
                                thumbnail = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                                if (thumbnail != null) mediaThumbnailCache.put(descriptor.miniThumbnailBase64, thumbnail);
                            }
                        } catch (IllegalArgumentException ignored) { }
                    }
                    if (thumbnail != null) {
                        h.mediaIcon.setImageBitmap(thumbnail);
                        h.mediaIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    }
                }
                h.mediaAction.setText(secretMediaBlocked ? "Недоступно"
                        : mediaSpoilerHidden ? "Показать" : contentPresentation.actionLabel);
                boolean mediaActionEnabled = !secretMediaBlocked
                        && (mediaSpoilerHidden || contentPresentation.actionEnabled);
                h.mediaAction.setEnabled(mediaActionEnabled);
                h.mediaAction.setAlpha(mediaActionEnabled ? 1f : .65f);
                View.OnClickListener mediaClick = mediaActionEnabled ? v -> {
                    if (mediaSpoilerHidden) {
                        spoilerStateStore.toggle(mediaChatId, item.id, -1, 0, 1);
                        if (messageAdapter != null) messageAdapter.notifyMessageItem(item.id);
                    } else {
                        handleMessageContentAction(item);
                    }
                } : null;
                h.mediaAction.setOnClickListener(mediaClick);
                h.mediaPanel.setOnClickListener(mediaClick);
                h.mediaPanel.setClickable(mediaActionEnabled);
            } else {
                h.mediaPanel.setOnClickListener(null);
                h.mediaAction.setOnClickListener(null);
            }
            String deliveryMark = "sending".equals(item.deliveryState) ? "  ◌"
                    : item.deliveryState.startsWith("failed") ? "  !"
                    : "read".equals(item.deliveryState) ? "  ✓✓"
                    : item.outgoing ? "  ✓" : "";
            h.time.setText(item.time + deliveryMark);
            h.time.setVisibility(serviceMessage ? View.GONE : View.VISIBLE);
            h.reactions.setText(item.reactionSummary);
            h.reactions.setVisibility(serviceMessage || item.reactionSummary.isEmpty() ? View.GONE : View.VISIBLE);
            h.reactions.setOnClickListener(v -> {
                if (currentChat == null) return;
                if (!item.chosenReaction.isEmpty()) td.removeReaction(currentChat.id, item.id, item.chosenReaction);
                else showReactionDialog(item);
            });
            LinearLayout.LayoutParams bubbleParams = (LinearLayout.LayoutParams) h.bubble.getLayoutParams();
            bubbleParams.gravity = serviceMessage ? Gravity.CENTER_HORIZONTAL
                    : item.outgoing ? Gravity.RIGHT : Gravity.LEFT;
            int maximumBubbleWidth = Math.min(dp(340),
                    (int) (getResources().getDisplayMetrics().widthPixels * .78f));
            boolean mediaLike = contentPresentation.wide || !item.pollQuestion.isEmpty();
            int naturalTextWidth = measuredMessageContentWidth(h, item, deliveryMark);
            bubbleParams.width = serviceMessage ? -2 : mediaLike ? maximumBubbleWidth
                    : Math.max(dp(76), Math.min(maximumBubbleWidth, naturalTextWidth + dp(26)));
            h.bubble.setLayoutParams(bubbleParams);
            h.bubble.setRadius(dp(serviceMessage ? 0 : 17));
            h.bubble.setCardBackgroundColor(serviceMessage ? Color.TRANSPARENT
                    : item.outgoing ? OUTGOING : SURFACE_2);

            h.inlineKeyboard.removeAllViews();
            BotKeyboard keyboard = item.botKeyboard;
            boolean hasInline = !serviceMessage && keyboard != null
                    && keyboard.kind == BotKeyboard.Kind.INLINE && keyboard.hasButtons();
            h.inlineKeyboard.setVisibility(hasInline ? View.VISIBLE : View.GONE);
            if (hasInline) {
                for (List<BotKeyboard.Button> buttonRow : keyboard.rows) {
                    LinearLayout row = new LinearLayout(MainActivity.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                    rowParams.bottomMargin = dp(4);
                    h.inlineKeyboard.addView(row, rowParams);
                    for (BotKeyboard.Button button : buttonRow) {
                        MaterialButton view = botButton(button);
                        LinearLayout.LayoutParams buttonParams =
                                new LinearLayout.LayoutParams(0, dp(42), 1f);
                        buttonParams.setMargins(dp(2), 0, dp(2), 0);
                        row.addView(view, buttonParams);
                        view.setOnClickListener(v -> handleBotButton(
                                currentChat == null ? 0 : currentChat.id, item.id, button, view));
                    }
                }
            }
            h.itemView.setOnLongClickListener(serviceMessage ? null
                    : v -> { showMessageActions(item); return true; });
        }

        private void bindPoll(MessageHolder holder, MessageItem item) {
            LinearLayout container = holder.pollContainer;
            container.removeAllViews();
            container.setVisibility(View.VISIBLE);
            long chatId = currentChat == null ? 0 : currentChat.id;
            String key = checklistKey(chatId, item.id);
            if (item.pollClosed) {
                // A server-side close wins over any unsent local draft selection.
                pendingPollSelections.remove(key);
                pollSelectionsAwaitingServerUpdate.remove(key);
            }
            Set<Integer> pending = pendingPollSelections.computeIfAbsent(key,
                    ignored -> PollPresentation.initialSelection(item));
            PollPresentation presentation = PollPresentation.from(item, pending);
            boolean submissionPending = pollSubmissionsInFlight.contains(key);

            TextView question = label(item.pollQuestion.isEmpty() ? "Опрос" : item.pollQuestion,
                    15, TEXT, true);
            question.setGravity(Gravity.START);
            question.setLineSpacing(dp(2), 1f);
            container.addView(question, new LinearLayout.LayoutParams(-1, -2));
            TextView meta = label(presentation.metadata, 10, MUTED, false);
            LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(-1, -2);
            metaParams.topMargin = dp(3);
            metaParams.bottomMargin = dp(7);
            container.addView(meta, metaParams);

            for (PollPresentation.Option optionModel : presentation.options) {
                final int optionIndex = optionModel.index;
                boolean selected = presentation.hasPendingChanges
                        ? optionModel.pending : optionModel.chosen;
                LinearLayout option = new LinearLayout(MainActivity.this);
                option.setOrientation(LinearLayout.VERTICAL);
                option.setPadding(dp(9), dp(7), dp(9), dp(7));
                option.setBackground(round(selected ? withAlpha(ACCENT, 52) : SURFACE_ELEVATED, 9));
                LinearLayout.LayoutParams optionParams = new LinearLayout.LayoutParams(-1, -2);
                optionParams.bottomMargin = dp(5);
                container.addView(option, optionParams);

                LinearLayout line = new LinearLayout(MainActivity.this);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setOrientation(LinearLayout.HORIZONTAL);
                TextView marker = label(optionModel.correct ? "✓" : optionModel.beingChosen ? "…"
                                : selected ? "●" : "○", 13,
                        optionModel.correct ? SUCCESS : selected || optionModel.beingChosen ? ACCENT_LIGHT : MUTED, true);
                marker.setGravity(Gravity.CENTER);
                line.addView(marker, new LinearLayout.LayoutParams(dp(22), -2));
                TextView optionText = label(optionModel.text, 13, TEXT, selected);
                optionText.setMaxLines(3);
                line.addView(optionText, new LinearLayout.LayoutParams(0, -2, 1f));
                if (presentation.showResults) {
                    TextView result = label(optionModel.percentage + "%", 11,
                            optionModel.correct ? SUCCESS : MUTED, true);
                    result.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                    line.addView(result, new LinearLayout.LayoutParams(dp(42), -2));
                }
                option.addView(line, new LinearLayout.LayoutParams(-1, -2));
                if (presentation.showResults) {
                    PollProgressView progress = new PollProgressView(MainActivity.this);
                    progress.setProgress(optionModel.percentage, selected, optionModel.correct);
                    LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(4));
                    progressParams.topMargin = dp(6);
                    option.addView(progress, progressParams);
                    String voters = optionModel.voteCount == 1 ? "1 голос"
                            : optionModel.voteCount >= 2 && optionModel.voteCount <= 4
                            ? optionModel.voteCount + " голоса" : optionModel.voteCount + " голосов";
                    TextView voteCountLabel = label(voters, 9,
                            !item.pollIsAnonymous && optionModel.voteCount > 0 ? ACCENT_LIGHT : MUTED, false);
                    LinearLayout.LayoutParams votersParams = new LinearLayout.LayoutParams(-1, -2);
                    votersParams.topMargin = dp(3);
                    option.addView(voteCountLabel, votersParams);
                    if (!item.pollIsAnonymous && optionModel.voteCount > 0) {
                        voteCountLabel.setPaintFlags(voteCountLabel.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
                        voteCountLabel.setContentDescription("Показать участников, выбравших " + optionModel.text);
                        voteCountLabel.setOnClickListener(v -> showPollVoters(chatId, item.id, optionIndex,
                                optionModel.text));
                    }
                }
                boolean canChoose = presentation.canVote && !submissionPending && !optionModel.beingChosen;
                option.setEnabled(canChoose);
                option.setAlpha(canChoose ? 1f : .94f);
                option.setContentDescription(optionModel.text
                        + (presentation.showResults ? ", " + optionModel.percentage + "%" : "")
                        + (selected ? ", выбран" : "")
                        + (optionModel.beingChosen ? ", отправляется" : ""));
                option.setOnClickListener(v -> {
                    if (!canChoose || currentChat == null || currentChat.id != chatId) return;
                    if (presentation.multipleChoice) {
                        Set<Integer> current = pendingPollSelections.computeIfAbsent(key,
                                ignored -> PollPresentation.initialSelection(item));
                        if (!current.add(optionIndex)) current.remove(optionIndex);
                        messageAdapter.notifyMessageItem(item.id);
                    } else {
                        if (presentation.quiz) {
                            submitPollAnswer(item, key, Collections.singleton(optionIndex));
                        } else if (optionModel.chosen) {
                            // Re-tapping the selected answer withdraws a regular single-choice vote.
                            submitPollAnswer(item, key, Collections.emptySet());
                        } else {
                            submitPollAnswer(item, key, Collections.singleton(optionIndex));
                        }
                    }
                });
            }

            if (presentation.multipleChoice && !presentation.closed) {
                MaterialButton vote = new MaterialButton(MainActivity.this);
                vote.setText("Проголосовать");
                vote.setTextColor(Color.WHITE);
                vote.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
                vote.setCornerRadius(dp(10));
                vote.setEnabled(!submissionPending && presentation.hasPendingChanges);
                LinearLayout.LayoutParams voteParams = new LinearLayout.LayoutParams(-1, dp(42));
                voteParams.topMargin = dp(2);
                container.addView(vote, voteParams);
                vote.setOnClickListener(v -> {
                    Set<Integer> current = pendingPollSelections.get(key);
                    if (current != null) {
                        // TDLib accepts an empty option_ids array to retract the current vote.
                        submitPollAnswer(item, key, new HashSet<>(current));
                    }
                });
            }
            Boolean canStopFromServer = pollStopPermissionCache.get(key);
            if (presentation.canStop && canStopFromServer == null && chatId != 0
                    && pollStopPermissionRequests.add(key)) {
                td.getMessageProperties(chatId, item.id, capabilities -> {
                    pollStopPermissionRequests.remove(key);
                    pollStopPermissionCache.put(key, capabilities != null && capabilities.canBeEdited);
                    if (currentChat != null && currentChat.id == chatId && messageAdapter != null
                            && !isFinishing() && !isDestroyed()) {
                        messageAdapter.notifyMessageItem(item.id);
                    }
                });
            }
            boolean canStop = presentation.canStop && Boolean.TRUE.equals(canStopFromServer);
            boolean stopping = pollStopsInFlight.contains(key);
            if (canStop || stopping) {
                TextView close = label(stopping ? "Завершаем опрос…" : "Завершить опрос",
                        11, DESTRUCTIVE, true);
                close.setGravity(Gravity.CENTER);
                close.setPadding(0, dp(8), 0, dp(2));
                close.setEnabled(canStop && !stopping);
                close.setAlpha(stopping ? .7f : 1f);
                close.setOnClickListener(v -> {
                    if (!canStop || !pollStopsInFlight.add(key)) return;
                    messageAdapter.notifyMessageItem(item.id);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Завершить опрос?")
                            .setMessage("После завершения голосовать будет нельзя.")
                            .setNegativeButton("Отмена", (dialog, which) -> {
                                pollStopsInFlight.remove(key);
                                if (messageAdapter != null) messageAdapter.notifyMessageItem(item.id);
                            })
                            .setPositiveButton("Завершить", (dialog, which) -> td.stopPoll(chatId, item.id,
                                    success -> {
                                        pollStopsInFlight.remove(key);
                                        if (!success) Toast.makeText(MainActivity.this,
                                                "Не удалось завершить опрос.", Toast.LENGTH_SHORT).show();
                                        if (currentChat != null && currentChat.id == chatId
                                                && messageAdapter != null) {
                                            messageAdapter.notifyMessageItem(item.id);
                                        }
                                    }))
                            .setOnCancelListener(dialog -> {
                                pollStopsInFlight.remove(key);
                                if (messageAdapter != null) messageAdapter.notifyMessageItem(item.id);
                            })
                            .show();
                });
                container.addView(close, new LinearLayout.LayoutParams(-1, -2));
            }
        }

        private void submitPollAnswer(MessageItem item, String key, Set<Integer> selected) {
            if (item == null || currentChat == null || selected == null) return;
            long chatId = currentChat.id;
            if (!pollSubmissionsInFlight.add(key)) return;
            pendingPollSelections.put(key, new HashSet<>(selected));
            pollSelectionsAwaitingServerUpdate.add(key);
            List<Integer> values = new ArrayList<>(selected);
            td.setPollAnswer(chatId, item.id, values, success -> {
                pollSubmissionsInFlight.remove(key);
                if (!success) {
                    pollSelectionsAwaitingServerUpdate.remove(key);
                    Toast.makeText(MainActivity.this,
                            "Не удалось отправить голос. Выбор сохранён, попробуйте ещё раз.",
                            Toast.LENGTH_SHORT).show();
                }
                if (currentChat != null && currentChat.id == chatId && messageAdapter != null) {
                    messageAdapter.notifyMessageItem(item.id);
                }
            });
            if (messageAdapter != null) messageAdapter.notifyMessageItem(item.id);
        }

        private void showPollVoters(long chatId, long messageId, int optionId, String optionText) {
            if (chatId == 0 || messageId == 0 || isFinishing() || isDestroyed()) return;
            BottomSheetDialog dialog = new BottomSheetDialog(MainActivity.this);
            LinearLayout panel = new LinearLayout(MainActivity.this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(18), dp(14), dp(18), dp(20));
            panel.setBackground(round(SURFACE, 24));

            TextView title = label("Кто выбрал этот вариант", 17, TEXT, true);
            panel.addView(title, new LinearLayout.LayoutParams(-1, -2));
            TextView subtitle = label(optionText == null ? "" : optionText, 13, MUTED, false);
            subtitle.setMaxLines(2);
            LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(-1, -2);
            subtitleParams.topMargin = dp(3);
            panel.addView(subtitle, subtitleParams);

            TextView status = label("Загружаем участников…", 13, MUTED, false);
            LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
            statusParams.topMargin = dp(16);
            panel.addView(status, statusParams);

            ScrollView scroll = new ScrollView(MainActivity.this);
            LinearLayout rows = new LinearLayout(MainActivity.this);
            rows.setOrientation(LinearLayout.VERTICAL);
            scroll.addView(rows);
            LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(360));
            scrollParams.topMargin = dp(8);
            panel.addView(scroll, scrollParams);

            MaterialButton more = new MaterialButton(MainActivity.this);
            more.setText("Загрузить ещё");
            more.setTextColor(Color.WHITE);
            more.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
            more.setCornerRadius(dp(12));
            more.setVisibility(View.GONE);
            LinearLayout.LayoutParams moreParams = new LinearLayout.LayoutParams(-1, dp(42));
            moreParams.topMargin = dp(8);
            panel.addView(more, moreParams);
            dialog.setContentView(panel);
            dialog.show();

            final int[] offset = {0};
            final int[] total = {0};
            final boolean[] loading = {false};
            Runnable[] loadPage = new Runnable[1];
            loadPage[0] = () -> {
                if (loading[0] || isFinishing() || isDestroyed()) return;
                loading[0] = true;
                more.setEnabled(false);
                more.setVisibility(View.GONE);
                status.setVisibility(View.VISIBLE);
                status.setText(offset[0] == 0 ? "Загружаем участников…" : "Загружаем ещё…");
                td.getPollVoters(chatId, messageId, optionId, offset[0], 50,
                        (totalCount, voters, error) -> {
                    loading[0] = false;
                    if (!dialog.isShowing() || isFinishing() || isDestroyed()) return;
                    total[0] = Math.max(total[0], totalCount);
                    if (error != null && !error.isEmpty() && voters.isEmpty()) {
                        status.setText(error);
                        more.setText("Повторить");
                        more.setVisibility(View.VISIBLE);
                        more.setEnabled(true);
                        return;
                    }
                    if (voters.isEmpty() && offset[0] == 0) {
                        status.setText("Список участников недоступен.");
                        more.setVisibility(View.GONE);
                        return;
                    }
                    for (PollVoterItem voter : voters) {
                        LinearLayout row = new LinearLayout(MainActivity.this);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, dp(9), 0, dp(9));
                        row.setOrientation(LinearLayout.VERTICAL);
                        TextView name = label(voter.displayName, 14, TEXT, true);
                        row.addView(name, new LinearLayout.LayoutParams(-1, -2));
                        if (voter.votedAtSeconds > 0) {
                            String date = android.text.format.DateFormat.getDateFormat(MainActivity.this)
                                    .format(new java.util.Date(voter.votedAtSeconds * 1000L));
                            String time = android.text.format.DateFormat.getTimeFormat(MainActivity.this)
                                    .format(new java.util.Date(voter.votedAtSeconds * 1000L));
                            TextView when = label(date + " · " + time, 11, MUTED, false);
                            LinearLayout.LayoutParams whenParams = new LinearLayout.LayoutParams(-1, -2);
                            whenParams.topMargin = dp(2);
                            row.addView(when, whenParams);
                        }
                        View divider = new View(MainActivity.this);
                        divider.setBackgroundColor(DIVIDER);
                        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
                        rows.addView(row, rowParams);
                        rows.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
                    }
                    offset[0] += voters.size();
                    status.setText(offset[0] + (total[0] > 0 ? " из примерно " + total[0] : " участников"));
                    boolean hasMore = total[0] > offset[0] && !voters.isEmpty();
                    more.setText("Загрузить ещё");
                    more.setVisibility(hasMore ? View.VISIBLE : View.GONE);
                    more.setEnabled(hasMore);
                });
            };
            more.setOnClickListener(v -> loadPage[0].run());
            loadPage[0].run();
        }

        private void bindChecklist(MessageHolder holder, MessageItem item,
                                   MessageContentDescriptor descriptor,
                                   MessageContentRenderer.Presentation presentation) {
            holder.checklistContainer.removeAllViews();
            holder.checklistContainer.setVisibility(presentation.showChecklist ? View.VISIBLE : View.GONE);
            if (!presentation.showChecklist) return;

            long chatId = currentChat == null ? 0 : currentChat.id;
            String key = checklistKey(chatId, item.id);
            Boolean permitted = checklistPermissionCache.get(key);
            if (chatId != 0 && permitted == null && checklistPermissionRequests.add(key)) {
                td.getMessageProperties(chatId, item.id, capabilities -> {
                    checklistPermissionRequests.remove(key);
                    if (currentChat == null || currentChat.id != chatId || isFinishing() || isDestroyed()) return;
                    checklistPermissionCache.put(key, capabilities != null
                            && capabilities.canMarkChecklistTasksAsDone);
                    notifyMessageItem(item.id);
                });
            }
            TextView title = label(descriptor.checklistTitle.isEmpty()
                    ? "Список задач" : descriptor.checklistTitle, 14, TEXT, true);
            holder.checklistContainer.addView(title, new LinearLayout.LayoutParams(-1, -2));
            TextView progress = label(descriptor.subtitle, 11, MUTED, false);
            LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, -2);
            progressParams.topMargin = dp(2);
            progressParams.bottomMargin = dp(4);
            holder.checklistContainer.addView(progress, progressParams);

            boolean canMark = Boolean.TRUE.equals(permitted);
            for (MessageContentDescriptor.ChecklistTask task : descriptor.checklistTasks) {
                CheckBox checkBox = new CheckBox(MainActivity.this);
                checkBox.setText(task.text.isEmpty() ? "Задача" : task.text);
                checkBox.setTextColor(TEXT);
                checkBox.setTextSize(13);
                checkBox.setMinHeight(dp(40));
                checkBox.setPadding(0, dp(2), 0, dp(2));
                checkBox.setButtonTintList(android.content.res.ColorStateList.valueOf(
                        task.completed ? ACCENT : MUTED));
                checkBox.setChecked(task.completed);
                String mutationKey = key + ":" + task.id;
                boolean pending = checklistMutationsInFlight.contains(mutationKey);
                checkBox.setEnabled(canMark && !pending);
                checkBox.setAlpha(canMark ? 1f : .76f);
                checkBox.setOnCheckedChangeListener((button, checked) -> {
                    if (!canMark || currentChat == null || currentChat.id != chatId) {
                        button.setChecked(task.completed);
                        return;
                    }
                    if (!checklistMutationsInFlight.add(mutationKey)) {
                        button.setChecked(task.completed);
                        return;
                    }
                    button.setEnabled(false);
                    td.markChecklistTask(chatId, item.id, task.id, checked, success -> {
                        checklistMutationsInFlight.remove(mutationKey);
                        if (!success) {
                            Toast.makeText(MainActivity.this,
                                    "Не удалось обновить задачу. Состояние восстановлено.",
                                    Toast.LENGTH_SHORT).show();
                        }
                        if (currentChat != null && currentChat.id == chatId && messageAdapter != null) {
                            messageAdapter.notifyMessageItem(item.id);
                        }
                    });
                });
                holder.checklistContainer.addView(checkBox,
                        new LinearLayout.LayoutParams(-1, -2));
            }
            if (!canMark) {
                TextView locked = label(permitted == null
                        ? "Проверяем разрешения…" : "Отмечать задачи здесь нельзя", 10, MUTED, false);
                LinearLayout.LayoutParams lockedParams = new LinearLayout.LayoutParams(-1, -2);
                lockedParams.topMargin = dp(2);
                holder.checklistContainer.addView(locked, lockedParams);
            }
        }

        void notifyMessageItem(long messageId) {
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).id == messageId) {
                    notifyItemChanged(i, "checklist_state");
                    return;
                }
            }
        }

        @Override public int getItemCount() { return items.size(); }
    }

    /** Opens the original message described by a service event, without retaining Activity
     * through the asynchronous TDLib callback if Android recreates this screen. */
    private void openRelatedServiceMessage(MessageItem item) {
        if (item == null || currentChat == null || item.contentDescriptor == null) return;
        final long chatId = currentChat.id;
        final int forumTopicId = currentForumTopicId;
        MessageContentDescriptor descriptor = item.contentDescriptor;
        if (descriptor.referencedMessageId > 0) {
            jumpToMessageInCurrentConversation(chatId, forumTopicId, descriptor.referencedMessageId);
            return;
        }
        if (!descriptor.requiresRepliedMessageLookup()) return;
        final String lookupKey = chatId + ":" + item.id;
        if (!serviceMessageLookupsInFlight.add(lookupKey)) return;
        final WeakReference<MainActivity> activityReference = new WeakReference<>(this);
        td.getRepliedMessageId(chatId, item.id, targetMessageId -> {
            MainActivity activity = activityReference.get();
            if (activity == null) return;
            activity.serviceMessageLookupsInFlight.remove(lookupKey);
            if (activity.isFinishing() || activity.isDestroyed()
                    || activity.currentChat == null || activity.currentChat.id != chatId
                    || activity.currentForumTopicId != forumTopicId) return;
            if (targetMessageId > 0) {
                activity.jumpToMessageInCurrentConversation(chatId, forumTopicId, targetMessageId);
            } else {
                Toast.makeText(activity, "Связанное сообщение больше недоступно",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void jumpToMessageInCurrentConversation(long chatId, int forumTopicId,
                                                    long targetMessageId) {
        if (chatId <= 0 || targetMessageId <= 0 || currentChat == null
                || currentChat.id != chatId || currentForumTopicId != forumTopicId
                || conversationViewModel == null) return;
        pendingSearchJumpChatId = chatId;
        pendingSearchJumpMessageId = targetMessageId;
        conversationViewModel.openRemoteChat(chatId, forumTopicId, targetMessageId);
    }

    private static String checklistKey(long chatId, long messageId) {
        return chatId + ":" + messageId;
    }

    private byte[] decodeWaveform(String base64) {
        if (base64 == null || base64.isEmpty() || base64.length() > 8192) return null;
        try {
            byte[] data = android.util.Base64.decode(base64, android.util.Base64.DEFAULT);
            return data.length > 0 && data.length <= 2048 ? data : null;
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private void handleMessageContentAction(MessageItem item) {
        if (item == null) return;
        MessageContentDescriptor descriptor = item.contentDescriptor == null
                ? MessageContentDescriptor.empty() : item.contentDescriptor;
        if (descriptor.isSecret) {
            Toast.makeText(this, "Для секретного медиа нужен временный просмотр. Сохранение отключено.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (descriptor.hasLocation()) {
            String query = descriptor.title.isEmpty()
                    ? descriptor.latitude + "," + descriptor.longitude
                    : descriptor.title + "@" + descriptor.latitude + "," + descriptor.longitude;
            Uri mapUri = Uri.parse("geo:" + descriptor.latitude + "," + descriptor.longitude
                    + "?q=" + Uri.encode(query));
            try {
                startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, mapUri));
            } catch (android.content.ActivityNotFoundException error) {
                Toast.makeText(this, "На устройстве нет приложения для просмотра карт", Toast.LENGTH_LONG).show();
            }
            return;
        }
        if ("contact".equals(descriptor.kind)) {
            String name = descriptor.contactName.isEmpty() ? "Контакт" : descriptor.contactName;
            String phone = descriptor.phoneNumber;
            AlertDialog.Builder dialog = new AlertDialog.Builder(this)
                    .setTitle(name)
                    .setMessage(phone.isEmpty() ? "Номер телефона не указан" : phone)
                    .setNegativeButton("Закрыть", null);
            if (!phone.isEmpty()) {
                dialog.setNeutralButton("Копировать", (d, which) -> {
                    android.content.ClipboardManager clipboard =
                            (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (clipboard != null) clipboard.setPrimaryClip(ClipData.newPlainText("Телефон", phone));
                    Toast.makeText(this, "Номер скопирован", Toast.LENGTH_SHORT).show();
                });
                dialog.setPositiveButton("Позвонить", (d, which) -> {
                    try {
                        startActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL,
                                Uri.parse("tel:" + Uri.encode(phone))));
                    } catch (Exception error) {
                        Toast.makeText(this, "Не удалось открыть приложение телефона", Toast.LENGTH_LONG).show();
                    }
                });
            }
            dialog.show();
            return;
        }
        if (!descriptor.hasFile()) {
            String details = descriptor.subtitle.isEmpty() ? descriptor.tdlibType : descriptor.subtitle;
            new AlertDialog.Builder(this).setTitle(descriptor.title)
                    .setMessage(details == null || details.isEmpty()
                            ? "Для этого типа содержимого пока нет отдельного просмотрщика." : details)
                    .setPositiveButton("Закрыть", null).show();
            return;
        }
        switch (descriptor.kind) {
            case "photo": pendingImageViewerFiles.add(descriptor.fileId); break;
            case "video":
            case "video_note": pendingVideoViewerFiles.add(descriptor.fileId); break;
            case "audio":
            case "voice_note": pendingAudioViewerFiles.add(descriptor.fileId); break;
            default: break;
        }
        td.downloadFile(descriptor.fileId);
    }

    private boolean sameCalendarDay(long firstEpochSeconds, long secondEpochSeconds) {
        Calendar first = Calendar.getInstance();
        Calendar second = Calendar.getInstance();
        first.setTimeInMillis(firstEpochSeconds * 1000L);
        second.setTimeInMillis(secondEpochSeconds * 1000L);
        return first.get(Calendar.ERA) == second.get(Calendar.ERA)
                && first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    private String messageDateHeader(long epochSeconds) {
        Calendar messageDate = Calendar.getInstance();
        messageDate.setTimeInMillis(epochSeconds * 1000L);
        Calendar today = Calendar.getInstance();
        if (sameCalendarDay(epochSeconds, today.getTimeInMillis() / 1000L)) return "Сегодня";
        Calendar yesterday = (Calendar) today.clone();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameCalendarDay(epochSeconds, yesterday.getTimeInMillis() / 1000L)) return "Вчера";
        java.text.SimpleDateFormat formatter = new java.text.SimpleDateFormat(
                messageDate.get(Calendar.YEAR) == today.get(Calendar.YEAR) ? "d MMMM" : "d MMMM yyyy",
                Locale.getDefault());
        return formatter.format(messageDate.getTime());
    }

    private int measuredMessageContentWidth(MessageHolder holder, MessageItem item, String deliveryMark) {
        float maximumLine = 0f;
        String content = !item.pollQuestion.isEmpty() ? item.pollQuestion : item.text;
        if (content == null) content = "";
        String[] lines = content.split("\\n", -1);
        for (String line : lines) maximumLine = Math.max(maximumLine, holder.body.getPaint().measureText(line));
        maximumLine = Math.max(maximumLine,
                holder.time.getPaint().measureText(item.time + (deliveryMark == null ? "" : deliveryMark)));
        return (int) Math.ceil(maximumLine);
    }

    private String textEntitySignature(List<TextEntity> entities) {
        StringBuilder value = new StringBuilder();
        if (entities != null) for (TextEntity entity : entities) {
            value.append(entity.offset).append(':').append(entity.length).append(':')
                    .append(entity.type).append(':').append(entity.argument).append(';');
        }
        return value.toString();
    }

    private String keyboardSignature(BotKeyboard keyboard) {
        if (keyboard == null) return "";
        StringBuilder value = new StringBuilder(keyboard.kind.name());
        for (List<BotKeyboard.Button> row : keyboard.rows) {
            value.append('|');
            for (BotKeyboard.Button button : row) {
                value.append(button.text).append(':').append(button.rawType).append(':')
                        .append(button.payload).append(':').append(button.url).append(':')
                        .append(button.query).append(':').append(button.style).append(':')
                        .append(button.inCurrentChat).append(':').append(button.customEmojiId).append(';');
            }
        }
        return value.toString();
    }

    private SpannableString styledMessageText(MessageItem item) {
        String source = item == null || item.text == null ? "" : item.text;
        SpannableString styled = new SpannableString(source);
        long chatId = currentChat == null ? 0 : currentChat.id;
        spoilerStateStore.switchChat(chatId);
        if (item == null || source.isEmpty()) return styled;
        for (int index = 0; index < item.textEntities.size(); index++) {
            TextEntity entity = item.textEntities.get(index);
            if (!TextEntityMapper.isValidRange(source, entity)) continue;
            int start = entity.offset;
            int end = start + entity.length;
            switch (entity.type) {
                case "textEntityTypeBold":
                    styled.setSpan(new StyleSpan(Typeface.BOLD), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeItalic":
                    styled.setSpan(new StyleSpan(Typeface.ITALIC), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeUnderline":
                    styled.setSpan(new UnderlineSpan(), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeStrikethrough":
                    styled.setSpan(new StrikethroughSpan(), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeCode":
                case "textEntityTypePre":
                case "textEntityTypePreCode":
                    styled.setSpan(new TypefaceSpan("monospace"), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    styled.setSpan(new BackgroundColorSpan(withAlpha(ACCENT, 55)), start, end,
                            SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeUrl": {
                    String target = source.substring(start, end);
                    if (isAllowedMessageLink(target)) {
                        styled.setSpan(new SafeMessageLinkSpan(target), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                }
                case "textEntityTypeTextUrl":
                    if (isAllowedMessageLink(entity.argument)) {
                        styled.setSpan(new SafeMessageLinkSpan(entity.argument), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                case "textEntityTypeEmailAddress": {
                    String address = MessageLinkPolicy.normalizeEmailAddress(source.substring(start, end));
                    if (address != null && isAllowedMessageLink("mailto:" + address)) {
                        styled.setSpan(new SafeMessageLinkSpan("mailto:" + address), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                }
                case "textEntityTypePhoneNumber": {
                    String phone = MessageLinkPolicy.normalizePhoneNumber(source.substring(start, end));
                    if (phone != null) {
                        styled.setSpan(new SafeMessageLinkSpan("tel:" + phone), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                }
                case "textEntityTypeMediaTimestamp": {
                    int timestampSeconds = parseNonNegativeInt(entity.argument);
                    MessageContentDescriptor descriptor = item.contentDescriptor == null
                            ? MessageContentDescriptor.empty() : item.contentDescriptor;
                    boolean canSeek = MediaTimestampPolicy.supports(descriptor.kind, descriptor.fileId,
                            item.hasTimestampedMedia, descriptor.isSecret, descriptor.expired)
                            && MediaTimestampPolicy.startPositionMillis(timestampSeconds,
                            descriptor.durationSeconds) >= 0;
                    if (canSeek) {
                        styled.setSpan(new ClickableSpan() {
                            @Override public void onClick(View widget) {
                                if (currentChat == null || currentChat.id != chatId
                                        || isFinishing() || isDestroyed()) return;
                                openMediaAtTimestamp(item, timestampSeconds);
                            }
                            @Override public void updateDrawState(android.text.TextPaint paint) {
                                paint.setColor(ACCENT_LIGHT);
                                paint.setUnderlineText(true);
                            }
                        }, start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    } else {
                        styled.setSpan(new ForegroundColorSpan(ACCENT_LIGHT), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                }
                case "textEntityTypeMentionName": {
                    long userId = parsePositiveLong(entity.argument);
                    if (userId > 0) {
                        styled.setSpan(new ClickableSpan() {
                            @Override public void onClick(View widget) {
                                if (currentChat == null || isFinishing() || isDestroyed()) return;
                                requestUserProfile(userId);
                            }
                            @Override public void updateDrawState(android.text.TextPaint paint) {
                                paint.setColor(ACCENT_LIGHT);
                                paint.setUnderlineText(false);
                            }
                        }, start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    } else {
                        styled.setSpan(new ForegroundColorSpan(ACCENT_LIGHT), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                }
                case "textEntityTypeMention":
                case "textEntityTypeHashtag":
                case "textEntityTypeCashtag":
                case "textEntityTypeBotCommand":
                    styled.setSpan(new ForegroundColorSpan(ACCENT_LIGHT), start, end,
                            SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeBlockQuote":
                case "textEntityTypeExpandableBlockQuote":
                    styled.setSpan(new QuoteSpan(), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeSpoiler": {
                    final int entityIndex = index;
                    boolean revealed = spoilerStateStore.isRevealed(chatId, item.id,
                            entityIndex, start, entity.length);
                    styled.setSpan(new ClickableSpan() {
                        @Override public void onClick(View widget) {
                            if (currentChat == null || currentChat.id != chatId || isFinishing() || isDestroyed()) return;
                            spoilerStateStore.toggle(chatId, item.id, entityIndex, start, entity.length);
                            if (messageAdapter != null) messageAdapter.notifyMessageItem(item.id);
                        }
                        @Override public void updateDrawState(android.text.TextPaint paint) {
                            paint.setUnderlineText(false);
                            if (revealed) {
                                paint.setColor(TEXT);
                                paint.bgColor = withAlpha(ACCENT, item.outgoing ? 34 : 52);
                            } else {
                                paint.setColor(MUTED);
                                paint.bgColor = MUTED;
                            }
                        }
                    }, start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                }
                case "textEntityTypeCustomEmoji":
                    // Preserve the custom-emoji entity range and ID; until animated sticker decoding
                    // is available, show the original Unicode fallback without inventing artwork.
                    if (!entity.argument.isEmpty()) {
                        styled.setSpan(new ForegroundColorSpan(ACCENT_LIGHT), start, end,
                                SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                default:
                    break;
            }
        }
        return styled;
    }

    private boolean isAllowedMessageLink(String raw) {
        return MessageLinkPolicy.isAllowed(raw);
    }

    private void openMediaAtTimestamp(MessageItem item, int timestampSeconds) {
        if (item == null || item.contentDescriptor == null || currentChat == null) return;
        MessageContentDescriptor descriptor = item.contentDescriptor;
        int startMillis = MediaTimestampPolicy.startPositionMillis(timestampSeconds,
                descriptor.durationSeconds);
        if (startMillis < 0 || !MediaTimestampPolicy.supports(descriptor.kind, descriptor.fileId,
                item.hasTimestampedMedia, descriptor.isSecret, descriptor.expired)) return;
        int fileId = descriptor.fileId;
        if ("video".equals(descriptor.kind) || "video_note".equals(descriptor.kind)) {
            pendingAudioViewerFiles.remove(fileId);
            pendingAudioSeekMillis.remove(fileId);
            pendingVideoViewerFiles.add(fileId);
            pendingVideoSeekMillis.put(fileId, startMillis);
        } else {
            pendingVideoViewerFiles.remove(fileId);
            pendingVideoSeekMillis.remove(fileId);
            pendingAudioViewerFiles.add(fileId);
            pendingAudioSeekMillis.put(fileId, startMillis);
        }
        td.downloadFile(fileId);
    }

    private static int parseNonNegativeInt(String value) {
        try {
            int parsed = Integer.parseInt(value == null ? "" : value);
            return parsed >= 0 ? parsed : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private void openMessageLink(String raw) {
        if (!isAllowedMessageLink(raw)) {
            Toast.makeText(this, "Эта ссылка заблокирована по соображениям безопасности", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String safeTarget = raw.trim();
            Uri uri = Uri.parse(safeTarget);
            android.content.Intent intent;
            if ("tel".equalsIgnoreCase(uri.getScheme())) {
                String normalizedPhone = MessageLinkPolicy.normalizePhoneNumber(uri.getSchemeSpecificPart());
                if (normalizedPhone == null) throw new IllegalArgumentException("Invalid phone number");
                intent = new android.content.Intent(android.content.Intent.ACTION_DIAL,
                        Uri.fromParts("tel", normalizedPhone, null));
            } else if ("mailto".equalsIgnoreCase(uri.getScheme())) {
                String address = MessageLinkPolicy.normalizeEmailAddress(uri.getSchemeSpecificPart());
                if (address == null) throw new IllegalArgumentException("Invalid email address");
                intent = new android.content.Intent(android.content.Intent.ACTION_SENDTO,
                        Uri.fromParts("mailto", address, null));
            } else {
                intent = new android.content.Intent(android.content.Intent.ACTION_VIEW, uri);
            }
            startActivity(intent);
        } catch (Exception error) {
            Toast.makeText(this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
        }
    }

    private static long parsePositiveLong(String value) {
        try {
            long parsed = Long.parseLong(value == null ? "" : value);
            return parsed > 0 ? parsed : 0;
        } catch (NumberFormatException ignored) { return 0; }
    }

    private final class SafeMessageLinkSpan extends ClickableSpan {
        private final String target;
        SafeMessageLinkSpan(String target) { this.target = target; }
        @Override public void onClick(View widget) { openMessageLink(target); }
        @Override public void updateDrawState(android.text.TextPaint paint) {
            paint.setColor(ACCENT_LIGHT);
            paint.setUnderlineText(true);
        }
    }

    private static final class MessageHolder extends RecyclerView.ViewHolder {
        final MaterialCardView bubble, mediaPanel;
        final LinearLayout pollContainer, checklistContainer;
        final TextView body, mediaTitle, mediaSubtitle, mediaAction, reactions, time, dateDivider;
        final ImageView mediaIcon;
        final WaveformView waveform;
        final LinearLayout inlineKeyboard;
        MessageHolder(View v, MaterialCardView b, TextView body, LinearLayout pollContainer,
                      LinearLayout checklistContainer, MaterialCardView mediaPanel, ImageView mediaIcon,
                      TextView mediaTitle, TextView mediaSubtitle,
                      WaveformView waveform, TextView mediaAction, TextView reactions, TextView time,
                      LinearLayout inlineKeyboard, TextView dateDivider) {
            super(v);
            bubble = b;
            this.body = body;
            this.pollContainer = pollContainer;
            this.checklistContainer = checklistContainer;
            this.mediaPanel = mediaPanel;
            this.mediaIcon = mediaIcon;
            this.mediaTitle = mediaTitle;
            this.mediaSubtitle = mediaSubtitle;
            this.waveform = waveform;
            this.mediaAction = mediaAction;
            this.reactions = reactions;
            this.time = time;
            this.inlineKeyboard = inlineKeyboard;
            this.dateDivider = dateDivider;
        }
    }

    private static final class PollProgressView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int progress;
        private int fillColor = ACCENT_LIGHT;
        PollProgressView(Context context) { super(context); }
        void setProgress(int value, boolean selected, boolean correct) {
            progress = Math.max(0, Math.min(100, value));
            fillColor = correct ? SUCCESS : selected ? ACCENT : ACCENT_LIGHT;
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float radius = getHeight() / 2f;
            paint.setColor(DIVIDER);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, paint);
            if (progress > 0) {
                paint.setColor(fillColor);
                float width = getWidth() * (progress / 100f);
                canvas.drawRoundRect(0, 0, width, getHeight(), radius, radius, paint);
            }
        }
    }

    private static final class WaveformView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private byte[] samples;

        WaveformView(Context context) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            paint.setColor(ContextCompat.getColor(context, R.color.burgundy_primary_light));
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void setWaveform(byte[] value) {
            samples = value == null ? null : value.clone();
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (samples == null || samples.length == 0) return;
            int count = Math.min(48, samples.length);
            float gap = 2f * density;
            float barWidth = Math.max(1.5f * density,
                    (getWidth() - gap * (count - 1)) / (float) count);
            float totalWidth = count * barWidth + (count - 1) * gap;
            float left = Math.max(0, (getWidth() - totalWidth) / 2f);
            float centerY = getHeight() / 2f;
            float maxHeight = Math.max(4f * density, getHeight() - 2f * density);
            for (int i = 0; i < count; i++) {
                int sampleIndex = count == 1 ? 0 : Math.round(i * (samples.length - 1f) / (count - 1f));
                float amplitude = (samples[sampleIndex] & 0x1F) / 31f;
                float height = Math.max(3f * density, maxHeight * (.16f + .84f * amplitude));
                float x = left + i * (barWidth + gap);
                canvas.drawRoundRect(x, centerY - height / 2f, x + barWidth,
                        centerY + height / 2f, barWidth / 2f, barWidth / 2f, paint);
            }
        }
    }

    static final class ZoomableImageView extends ImageView {
        private final Matrix transform = new Matrix();
        private final ScaleGestureDetector scaleDetector;
        private final float touchSlop;
        private float userScale = 1f;
        private float lastX;
        private float lastY;
        private float downX;
        private float downY;
        private boolean gestureChanged;
        private boolean hadMultiTouch;
        private boolean doubleTapInProgress;
        private ViewerGestureListener viewerGestureListener;
        private GestureDetector doubleTapDetector;

        interface ViewerGestureListener { void onSwipe(float dx, float dy); }

        ZoomableImageView(Context context) {
            super(context);
            setScaleType(ScaleType.MATRIX);
            touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
            scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override public boolean onScale(ScaleGestureDetector detector) {
                    float nextScale = Math.max(1f, Math.min(5f, userScale * detector.getScaleFactor()));
                    gestureChanged = true;
                    if (nextScale <= 1f) {
                        resetToFit();
                        return true;
                    }
                    transform.postScale(nextScale / userScale, nextScale / userScale,
                            detector.getFocusX(), detector.getFocusY());
                    userScale = nextScale;
                    applyTransform();
                    return true;
                }
            });
        }

        void setOnViewerGestureListener(ViewerGestureListener listener) {
            viewerGestureListener = listener;
            if (listener == null) {
                doubleTapDetector = null;
                return;
            }
            doubleTapDetector = new GestureDetector(getContext(),
                    new GestureDetector.SimpleOnGestureListener() {
                        @Override public boolean onDoubleTap(MotionEvent event) {
                            doubleTapInProgress = true;
                            gestureChanged = true;
                            if (userScale > 1f) resetToFit();
                            else {
                                float nextScale = 2.5f;
                                transform.postScale(nextScale / userScale, nextScale / userScale,
                                        event.getX(), event.getY());
                                userScale = nextScale;
                                applyTransform();
                            }
                            return true;
                        }
                    });
        }

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            if (width > 0 && height > 0) resetToFit();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            scaleDetector.onTouchEvent(event);
            if (doubleTapDetector != null) doubleTapDetector.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    downX = event.getX();
                    downY = event.getY();
                    hadMultiTouch = false;
                    gestureChanged = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!scaleDetector.isInProgress() && event.getPointerCount() == 1) {
                        float x = event.getX();
                        float y = event.getY();
                        if (Math.abs(x - downX) > touchSlop || Math.abs(y - downY) > touchSlop) {
                            gestureChanged = true;
                        }
                        if (userScale > 1f) transform.postTranslate(x - lastX, y - lastY);
                        lastX = x;
                        lastY = y;
                        if (userScale > 1f) applyTransform();
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_DOWN:
                    hadMultiTouch = true;
                    gestureChanged = true;
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    hadMultiTouch = true;
                    if (event.getPointerCount() > 1) {
                        int remaining = event.getActionIndex() == 0 ? 1 : 0;
                        lastX = event.getX(remaining);
                        lastY = event.getY(remaining);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (doubleTapInProgress) {
                        doubleTapInProgress = false;
                    } else if (viewerGestureListener != null && gestureChanged
                            && !hadMultiTouch && userScale <= 1f) {
                        viewerGestureListener.onSwipe(event.getX() - downX,
                                event.getY() - downY);
                    } else if (!gestureChanged && viewerGestureListener == null) {
                        performClick();
                    }
                    return true;
                default:
                    return true;
            }
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        private void resetToFit() {
            if (getDrawable() == null || getWidth() <= 0 || getHeight() <= 0) return;
            float scale = Math.min(getWidth() / (float) getDrawable().getIntrinsicWidth(),
                    getHeight() / (float) getDrawable().getIntrinsicHeight());
            float left = (getWidth() - getDrawable().getIntrinsicWidth() * scale) / 2f;
            float top = (getHeight() - getDrawable().getIntrinsicHeight() * scale) / 2f;
            transform.setScale(scale, scale);
            transform.postTranslate(left, top);
            userScale = 1f;
            applyTransform();
        }

        private void applyTransform() {
            if (getDrawable() == null) return;
            RectF bounds = new RectF(0, 0, getDrawable().getIntrinsicWidth(), getDrawable().getIntrinsicHeight());
            transform.mapRect(bounds);
            float dx = bounds.width() <= getWidth()
                    ? (getWidth() - bounds.width()) / 2f
                    : bounds.left > 0 ? -bounds.left : bounds.right < getWidth() ? getWidth() - bounds.right : 0;
            float dy = bounds.height() <= getHeight()
                    ? (getHeight() - bounds.height()) / 2f
                    : bounds.top > 0 ? -bounds.top : bounds.bottom < getHeight() ? getHeight() - bounds.bottom : 0;
            if (dx != 0 || dy != 0) transform.postTranslate(dx, dy);
            setImageMatrix(transform);
            invalidate();
        }
    }
}
