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
import android.text.Editable;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.QuoteSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.style.UnderlineSpan;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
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

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.burgundy.messenger.BurgundyApp;
import com.burgundy.messenger.R;
import com.burgundy.messenger.core.TdLibManager;
import com.burgundy.messenger.model.ChatItem;
import com.burgundy.messenger.model.ChatMemberItem;
import com.burgundy.messenger.model.MessageItem;
import com.burgundy.messenger.model.SessionItem;
import com.burgundy.messenger.model.StickerItem;
import com.burgundy.messenger.model.StoryItem;
import com.burgundy.messenger.model.ForumTopicItem;
import com.burgundy.messenger.model.TextEntity;
import com.burgundy.messenger.model.UserItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MainActivity extends AppCompatActivity implements TdLibManager.Listener,
        TdLibManager.InviteLinkListener {
    private static final int BG = Color.rgb(19, 9, 14);
    private static final int SURFACE = Color.rgb(33, 17, 25);
    private static final int SURFACE_2 = Color.rgb(43, 23, 34);
    private static final int ACCENT = Color.rgb(157, 49, 87);
    private static final int ACCENT_LIGHT = Color.rgb(205, 91, 128);
    private static final int TEXT = Color.rgb(247, 237, 241);
    private static final int MUTED = Color.rgb(184, 159, 170);
    private static final int DIVIDER = Color.rgb(57, 34, 45);

    private TdLibManager td;
    private FrameLayout root;
    private String profileName = "";
    private String profileUsername = "";
    private List<ChatItem> allChats = new ArrayList<>();
    private List<MessageItem> currentMessages = new ArrayList<>();
    private ChatItem currentChat;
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
    private ActivityResultLauncher<String> attachmentPicker;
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
    private long replyToMessageId;
    private TextView replyBanner;
    private TextView activeChatStatus;
    private ImageView profileAvatarImage;
    private TextView profileAvatarInitials;
    private TextView viewedUserBio;
    private long viewedUserId;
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
    private final Set<Integer> pendingVideoViewerFiles = new HashSet<>();
    private final Set<Integer> pendingAudioViewerFiles = new HashSet<>();
    private final LinkedHashMap<String, Set<Long>> customFolders = new LinkedHashMap<>();
    private String activeCustomFolderName = "";
    private String pendingSharedText;
    private Uri pendingSharedUri;
    private Uri pendingStoryUri;
    private TdLibManager.AuthStep authStep = TdLibManager.AuthStep.CONNECTING;
    private String currentScreen = "loading";

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        loadCustomFolders();
        attachmentPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::sendAttachment);
        profilePhotoPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::setProfilePhoto);
        saveFilePicker = registerForActivityResult(new ActivityResultContracts.CreateDocument("*/*"),
                this::saveDownloadedFile);
        storyPicker = registerForActivityResult(new ActivityResultContracts.GetContent(),
                this::prepareStoryPublish);
        locationPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) sendCurrentLocation();
            else Toast.makeText(this, "Для отправки геопозиции разрешите доступ к местоположению",
                    Toast.LENGTH_LONG).show();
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
        getWindow().getDecorView().setSystemUiVisibility(0);
        td = TdLibManager.get(this);
        td.setListener(this);
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);
        showLoading();
        td.start();
    }

    @Override protected void onResume() {
        super.onResume();
        td.setListener(this);
    }

    @Override protected void onPause() {
        if (voiceRecorder != null) stopVoiceRecording(false);
        if (currentChat != null) td.cancelChatTyping(currentChat.id);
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

    @Override public void onBackPressed() {
        if (currentChat != null) {
            long chatId = currentChat.id;
            currentChat = null;
            loadingOlderMessages = false;
            td.closeChat(chatId);
            showHome();
            return;
        }
        if ("user_profile".equals(currentScreen)) {
            showContacts();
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
            handleOpenChatIntent();
            handleSharedIntent();
            handleDeepLinkIntent();
            requestNotificationPermissionIfNeeded();
        }
        else if (step == TdLibManager.AuthStep.CONNECTING) showLoading();
        else showAuth(step, detail);
    }

    @Override public void onAuthError(String message) {
        choosingContactToSend = false;
        if (message != null && !message.trim().isEmpty()) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override public void onChats(List<ChatItem> chats) {
        allChats = new ArrayList<>(chats);
        if (chatAdapter != null) {
            chatAdapter.setItems(allChats);
            if (chatCount != null) chatCount.setText(String.valueOf(chatAdapter.getItemCount()));
            if (emptyChats != null) {
                emptyChats.setText(chatAdapter.getItemCount() == 0 && !allChats.isEmpty()
                        ? "Ничего не найдено" : "Здесь пока тихо\nНайдите собеседника по имени пользователя");
                emptyChats.setVisibility(chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            }
        }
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
            LinkedHashMap<Long, MessageItem> merged = new LinkedHashMap<>();
            for (MessageItem message : currentMessages) merged.put(message.id, message);
            for (MessageItem message : messages) merged.put(message.id, message);
            currentMessages = new ArrayList<>(merged.values());
            Collections.sort(currentMessages, (left, right) -> {
                int byDate = Long.compare(left.date, right.date);
                return byDate != 0 ? byDate : Long.compare(left.id, right.id);
            });
            messageAdapter.setItems(currentMessages);
            if (nearBottom) {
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
        if (currentChat == null || currentChat.id != chatId || messages.isEmpty()) return;
        int firstVisible = messageLayoutManager.findFirstVisibleItemPosition();
        View firstView = messageLayoutManager.findViewByPosition(firstVisible);
        int firstOffset = firstView == null ? 0 : firstView.getTop();
        Set<Long> knownIds = new HashSet<>();
        for (MessageItem message : currentMessages) knownIds.add(message.id);
        List<MessageItem> older = new ArrayList<>();
        for (MessageItem message : messages) {
            if (knownIds.add(message.id)) older.add(message);
        }
        if (older.isEmpty()) return;
        currentMessages.addAll(0, older);
        messageAdapter.setItems(currentMessages);
        messageLayoutManager.scrollToPositionWithOffset(firstVisible + older.size(), firstOffset);
    }

    @Override public void onMessagesDeleted(long chatId, List<Long> messageIds) {
        if (currentChat == null || currentChat.id != chatId || messageAdapter == null) return;
        Set<Long> deleted = new HashSet<>(messageIds);
        currentMessages.removeIf(message -> deleted.contains(message.id));
        messageAdapter.setItems(currentMessages);
    }

    @Override public void onProfile(String name, String username) {
        profileName = name == null ? "" : name;
        profileUsername = username == null ? "" : username;
    }

    @Override public void onBotKeyboard(long chatId, long messageId, List<String> labels,
                                        List<String> payloads, List<String> types) {
        if (chatId != 0 && currentChat != null && chatId == currentChat.id) {
            new AlertDialog.Builder(this).setTitle("Кнопки бота")
                    .setItems(labels.toArray(new String[0]), (dialog, index) -> {
                        String type = types.get(index);
                        String payload = payloads.get(index);
                        if ("callback".equals(type)) {
                            td.getCallbackQueryAnswer(chatId, messageId, payload);
                        } else if ("url".equals(type)) {
                            try {
                                android.content.Intent intent =
                                        new android.content.Intent(android.content.Intent.ACTION_VIEW,
                                                Uri.parse(payload));
                                startActivity(intent);
                            } catch (Exception error) {
                                Toast.makeText(this, "Не удалось открыть ссылку",
                                        Toast.LENGTH_LONG).show();
                            }
                        } else if ("switchInline".equals(type)) {
                            messageInput.setText(payload);
                            messageInput.setSelection(messageInput.length());
                            messageInput.requestFocus();
                        } else if ("reply".equals(type)) {
                            messageInput.setText(payload);
                            sendCurrentMessage();
                        }
                    }).setNegativeButton("Закрыть", null).show();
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
        if (pendingStoryUri != null) {
            Uri storyUri = pendingStoryUri;
            pendingStoryUri = null;
            String mimeType = getContentResolver().getType(storyUri);
            boolean isVideo = mimeType != null && mimeType.startsWith("video/");
            new Thread(() -> {
                try {
                    String extension = mimeType == null ? null
                            : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
                    File outgoingDir = new File(getCacheDir(), "stories");
                    if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                        throw new IOException("Could not create story cache");
                    }
                    File copy = File.createTempFile("story-", extension == null ? ".bin" : "." + extension,
                            outgoingDir);
                    try (InputStream input = getContentResolver().openInputStream(storyUri);
                         FileOutputStream output = new FileOutputStream(copy)) {
                        if (input == null) throw new IOException("Could not open selected story");
                        byte[] buffer = new byte[16 * 1024];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                    }
                    td.postStory(chat.id, copy.getAbsolutePath(), isVideo, "");
                    runOnUiThread(() -> Toast.makeText(this,
                            "История отправляется", Toast.LENGTH_SHORT).show());
                } catch (IOException | SecurityException error) {
                    android.util.Log.e("Burgundy", "Could not prepare story", error);
                    runOnUiThread(() -> Toast.makeText(this,
                            "Не удалось подготовить историю", Toast.LENGTH_LONG).show());
                }
            }, "burgundy-story-post").start();
            openConversation(chat);
            return;
        }
        openConversation(chat);
    }

    @Override public void onChatAction(long chatId, String action) {
        if (currentChat == null || currentChat.id != chatId || activeChatStatus == null) return;
        if (clearChatAction != null) chatActionHandler.removeCallbacks(clearChatAction);
        if (action == null || action.isEmpty()) {
            activeChatStatus.setText("Telegram");
            return;
        }
        activeChatStatus.setText(action);
        clearChatAction = () -> {
            if (currentChat != null && currentChat.id == chatId && activeChatStatus != null) {
                activeChatStatus.setText("Telegram");
            }
        };
        chatActionHandler.postDelayed(clearChatAction, 5000);
    }

    @Override public void onMessageScheduled(long chatId, String text, long scheduledReplyToId) {
        if (currentChat != null && currentChat.id == chatId && messageInput != null &&
                messageInput.getText().toString().trim().equals(text) && replyToMessageId == scheduledReplyToId) {
            messageInput.setText("");
            getSharedPreferences("chat_drafts", MODE_PRIVATE).edit().remove("chat_" + chatId).apply();
            replyToMessageId = 0;
            if (replyBanner != null) replyBanner.setVisibility(View.GONE);
        }
        Toast.makeText(this, "Сообщение запланировано", Toast.LENGTH_SHORT).show();
    }

    @Override public void onProfilePhotoUpdated(String path) {
        getSharedPreferences("profile", MODE_PRIVATE).edit().putString("photo_path", path).apply();
        displayProfilePhoto(path);
        Toast.makeText(this, "Фото профиля обновлено", Toast.LENGTH_SHORT).show();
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

    @Override public void onForumTopics(long chatId, List<ForumTopicItem> topics) {
        if (topics.isEmpty()) {
            Toast.makeText(this, "Темы форума не найдены", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[topics.size()];
        for (int i = 0; i < topics.size(); i++) {
            ForumTopicItem topic = topics.get(i);
            labels[i] = topic.name + (topic.isClosed ? " · закрыта" : "");
        }
        new AlertDialog.Builder(this).setTitle("Темы")
                .setItems(labels, null)
                .setNeutralButton("Создать тему", (dialog, which) -> showCreateForumTopic(chatId))
                .setNegativeButton("Закрыть", null).show();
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
                    Toast.makeText(this, "Создаём тему", Toast.LENGTH_SHORT).show();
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
        if (users.isEmpty()) {
            Toast.makeText(this, "Контакты не найдены", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[users.size()];
        for (int i = 0; i < users.size(); i++) {
            UserItem user = users.get(i);
            labels[i] = user.username.isEmpty() ? user.name : user.name + "  @" + user.username;
        }
        new AlertDialog.Builder(this).setTitle("Контакты")
                .setItems(labels, (dialog, index) -> {
                    UserItem user = users.get(index);
                    new AlertDialog.Builder(this).setTitle(user.name)
                            .setItems(new String[]{"Посмотреть профиль", "Написать", "Удалить контакт"}, (actionDialog, action) -> {
                                if (action == 0) showUserProfile(user);
                                else if (action == 1) td.createPrivateChat(user.id);
                                else new AlertDialog.Builder(this)
                                        .setMessage("Удалить " + user.name + " из контактов?")
                                        .setNegativeButton("Отмена", null)
                                        .setPositiveButton("Удалить", (confirm, which) -> td.removeContact(user.id))
                                        .show();
                            }).show();
                })
                .setNegativeButton("Закрыть", null).show();
    }

    @Override public void onUserBio(long userId, String bio) {
        if (!"user_profile".equals(currentScreen) || viewedUserId != userId || viewedUserBio == null) return;
        viewedUserBio.setText(bio == null || bio.trim().isEmpty() ? "Нет описания" : bio);
    }

    @Override public void onFileDownloaded(int fileId, String path) {
        File file = new File(path);
        if (!file.isFile()) {
            Toast.makeText(this, "Файл загружен, но недоступен для открытия", Toast.LENGTH_LONG).show();
            return;
        }
        if (pendingImageViewerFiles.remove(fileId)) {
            showImageViewer(file);
            return;
        }
        if (pendingVideoViewerFiles.remove(fileId)) {
            showVideoViewer(file);
            return;
        }
        if (pendingAudioViewerFiles.remove(fileId)) {
            showAudioPlayer(file);
            return;
        }
        new AlertDialog.Builder(this).setTitle(file.getName())
                .setItems(new String[]{"Открыть файл", "Сохранить копию на устройстве"}, (dialog, action) -> {
                    if (action == 0) openDownloadedFile(file);
                    else requestSaveFile(file);
                }).show();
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
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            VideoView video = new VideoView(this);
            MediaController controls = new MediaController(this);
            video.setMediaController(controls);
            controls.setAnchorView(video);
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
            video.start();
        } catch (IllegalArgumentException error) {
            android.util.Log.e("Burgundy", "Downloaded video path is outside the configured provider paths", error);
            Toast.makeText(this, "Не удалось безопасно открыть видео", Toast.LENGTH_LONG).show();
        }
    }

    private void showAudioPlayer(File file) {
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
                durationLabel.setText(formatAudioTime(0) + " / " + formatAudioTime(duration));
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
        new Thread(() -> {
            try {
                String mimeType = getContentResolver().getType(uri);
                String extension = mimeType == null ? null
                        : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
                File outgoingDir = new File(getCacheDir(), "outgoing");
                if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                    throw new IOException("Could not create outgoing attachment directory");
                }
                File copy = File.createTempFile("share-", extension == null ? ".bin" : "." + extension,
                        outgoingDir);
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(copy)) {
                    if (input == null) throw new IOException("Could not open shared file");
                    byte[] buffer = new byte[16 * 1024];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                if ("image/gif".equals(mimeType)) td.sendAnimation(target.id, copy.getAbsolutePath(), "");
                else if (mimeType != null && mimeType.startsWith("image/")) td.sendPhoto(target.id, copy.getAbsolutePath());
                else if (mimeType != null && mimeType.startsWith("video/")) td.sendVideo(target.id, copy.getAbsolutePath());
                else if (mimeType != null && mimeType.startsWith("audio/")) td.sendAudio(target.id, copy.getAbsolutePath());
                else td.sendDocument(target.id, copy.getAbsolutePath());
                runOnUiThread(() -> Toast.makeText(this,
                        "Отправлено в «" + target.title + "»", Toast.LENGTH_SHORT).show());
            } catch (IOException | SecurityException error) {
                android.util.Log.e("Burgundy", "Could not send shared attachment", error);
                runOnUiThread(() -> Toast.makeText(this,
                        "Не удалось отправить общий файл", Toast.LENGTH_LONG).show());
            }
        }, "burgundy-share-send").start();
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

    private void showPoll(MessageItem item) {
        if (item.pollOptions.isEmpty()) {
            Toast.makeText(this, "Варианты опроса недоступны", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[item.pollOptions.size()];
        boolean[] selected = new boolean[item.pollOptions.size()];
        for (int i = 0; i < labels.length; i++) {
            int votes = i < item.pollOptionVoteCounts.size() ? item.pollOptionVoteCounts.get(i) : 0;
            boolean chosen = i < item.pollChosenOptions.size() && item.pollChosenOptions.get(i);
            boolean correct = item.pollIsQuiz && item.pollClosed && item.pollCorrectOptionId == i;
            labels[i] = (chosen ? "✓ " : "") + item.pollOptions.get(i) + "  ·  " + votes
                    + (correct ? " · правильно" : "");
            selected[i] = chosen;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this).setTitle(item.pollQuestion);
        if (item.pollClosed) {
            builder.setItems(labels, null).setPositiveButton("Закрыть", null).show();
        } else if (item.pollAllowsMultiple) {
            AlertDialog.Builder multipleBuilder = builder.setMultiChoiceItems(labels, selected,
                    (dialog, index, checked) -> selected[index] = checked)
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Голосовать", (dialog, which) -> {
                        if (currentChat == null) return;
                        List<Integer> optionIds = new ArrayList<>();
                        for (int i = 0; i < selected.length; i++) if (selected[i]) optionIds.add(i);
                        td.setPollAnswer(currentChat.id, item.id, optionIds);
                    });
            if (item.outgoing) multipleBuilder.setNeutralButton("Закрыть опрос",
                    (dialog, which) -> td.stopPoll(currentChat.id, item.id));
            multipleBuilder.show();
        } else {
            AlertDialog.Builder regularBuilder = builder.setItems(labels, (dialog, index) -> {
                if (currentChat != null) td.setPollAnswer(currentChat.id, item.id, Collections.singletonList(index));
            }).setNegativeButton("Отмена", null);
            if (item.outgoing) regularBuilder.setNeutralButton("Закрыть опрос",
                    (dialog, which) -> td.stopPoll(currentChat.id, item.id));
            regularBuilder.show();
        }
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
        currentScreen = "home";
        currentChat = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF241018, BG, BG}));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(22), dp(22), dp(22), dp(14));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label("Чаты", 28, TEXT, true);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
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
                if (chatAdapter != null) chatAdapter.setFilter(filter);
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
        for (String folderName : new ArrayList<>(customFolders.keySet())) {
            final int folderFilter = 100 + folderIndex++;
            final String name = folderName;
            TextView chip = label(folderName, 12,
                    folderFilter == selectedChatFilter ? TEXT : MUTED,
                    folderFilter == selectedChatFilter);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(14), 0, dp(14), 0);
            chip.setBackground(round(folderFilter == selectedChatFilter ? ACCENT : SURFACE_2, 20));
            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2, dp(34));
            chipParams.rightMargin = dp(8);
            filters.addView(chip, chipParams);
            filterChips.add(chip);
            chip.setOnLongClickListener(v -> {
                showEditChatFolder(name);
                return true;
            });
            chip.setOnClickListener(v -> {
                selectedChatFilter = folderFilter;
                activeCustomFolderName = name;
                if (chatAdapter != null) chatAdapter.setFilter(folderFilter);
                chatCount.setText(String.valueOf(chatAdapter == null ? 0 : chatAdapter.getItemCount()));
                for (TextView baseChip : filterChips) {
                    baseChip.setTextColor(MUTED);
                    baseChip.setTypeface(Typeface.DEFAULT, Typeface.NORMAL);
                    baseChip.setBackground(round(SURFACE_2, 20));
                }
                for (int k = 0; k < filters.getChildCount(); k++) {
                    View child = filters.getChildAt(k);
                    if (child instanceof TextView) {
                        TextView childText = (TextView) child;
                        boolean chipSelected = childText == chip;
                        childText.setTextColor(chipSelected ? TEXT : MUTED);
                        childText.setTypeface(Typeface.DEFAULT, chipSelected ? Typeface.BOLD : Typeface.NORMAL);
                        childText.setBackground(round(chipSelected ? ACCENT : SURFACE_2, 20));
                    }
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

        LinearLayout section = new LinearLayout(this);
        section.setGravity(Gravity.CENTER_VERTICAL);
        section.setPadding(dp(22), 0, dp(22), dp(8));
        TextView sectionTitle = label("ВСЕ СООБЩЕНИЯ", 10, MUTED, true);
        sectionTitle.setLetterSpacing(.12f);
        section.addView(sectionTitle, new LinearLayout.LayoutParams(0, -2, 1));
        chatCount = label(String.valueOf(allChats.size()), 11, MUTED, false);
        section.addView(chatCount);
        page.addView(section);

        chatList = new RecyclerView(this);
        chatList.setLayoutManager(new LinearLayoutManager(this));
        chatList.setClipToPadding(false);
        chatList.setPadding(0, dp(2), 0, dp(14));
        chatAdapter = new ChatAdapter(allChats, item -> openConversation(item));
        chatList.setAdapter(chatAdapter);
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
                if (chatAdapter != null) {
                    chatAdapter.setQuery(s.toString());
                    chatCount.setText(String.valueOf(chatAdapter.getItemCount()));
                    emptyChats.setText(chatAdapter.getItemCount() == 0 && !allChats.isEmpty()
                            ? "Ничего не найдено" : "Здесь пока тихо\nНайдите собеседника по имени пользователя");
                    emptyChats.setVisibility(chatAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setBackground(round(SURFACE, 22));
        bottom.setPadding(dp(8), dp(5), dp(8), dp(5));
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(-1, dp(62));
        bottomParams.setMargins(dp(14), 0, dp(14), dp(12));
        bottom.addView(navButton("●\nЧаты", true, this::showHome), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("♙\nКонтакты", false, this::showContacts), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("⌕\nПоиск", false, this::showSearch), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("☆\nСохранённое", false, td::openSavedMessages), new LinearLayout.LayoutParams(0, -1, 1));
        bottom.addView(navButton("◉\nПрофиль", false, this::showProfile), new LinearLayout.LayoutParams(0, -1, 1));
        page.addView(bottom, bottomParams);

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

    private void showContacts() {
        currentScreen = "contacts";
        LinearLayout page = basePage();
        addHeader(page, "Контакты", this::showHome);
        TextView hint = label("Контакты синхронизированы с Telegram", 13, MUTED, false);
        hint.setPadding(dp(22), dp(14), dp(22), dp(8));
        page.addView(hint);
        EditText query = field("Поиск по имени контакта", android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams queryParams = new LinearLayout.LayoutParams(-1, dp(52));
        queryParams.setMargins(dp(20), dp(8), dp(20), dp(8));
        page.addView(query, queryParams);
        MaterialButton search = actionButton("Найти контакт");
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(52));
        searchParams.setMargins(dp(20), 0, dp(20), dp(8));
        page.addView(search, searchParams);
        search.setOnClickListener(v -> td.searchContacts(query.getText().toString()));
        MaterialButton all = actionButton("Показать все контакты");
        LinearLayout.LayoutParams allParams = new LinearLayout.LayoutParams(-1, dp(52));
        allParams.setMargins(dp(20), 0, dp(20), 0);
        page.addView(all, allParams);
        all.setOnClickListener(v -> td.getContacts());
        MaterialButton add = actionButton("Добавить по @username");
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-1, dp(52));
        addParams.setMargins(dp(20), dp(8), dp(20), 0);
        page.addView(add, addParams);
        add.setOnClickListener(v -> showAddContactDialog());
        setContent(page);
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
        currentScreen = "user_profile";
        viewedUserId = user.id;
        LinearLayout page = basePage();
        addHeader(page, "Профиль", this::showContacts);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        card.setBackground(round(SURFACE, 20));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.setMargins(dp(18), dp(18), dp(18), 0);
        page.addView(card, cardParams);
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

    private void loadCustomFolders() {
        SharedPreferences prefs = getSharedPreferences("burgundy_folders", MODE_PRIVATE);
        customFolders.clear();
        for (String entry : prefs.getStringSet("folders", Collections.emptySet())) {
            if (entry == null) continue;
            int separator = entry.indexOf('|');
            if (separator <= 0) continue;
            String name = entry.substring(0, separator);
            Set<Long> chatIds = new HashSet<>();
            String value = entry.substring(separator + 1);
            if (!value.isEmpty()) for (String id : value.split(",")) {
                try { chatIds.add(Long.parseLong(id)); }
                catch (NumberFormatException ignored) {}
            }
            customFolders.put(name, chatIds);
        }
    }

    private void saveCustomFolders() {
        Set<String> entries = new HashSet<>();
        for (Map.Entry<String, Set<Long>> folder : customFolders.entrySet()) {
            StringBuilder ids = new StringBuilder();
            for (Long id : folder.getValue()) {
                if (ids.length() > 0) ids.append(',');
                ids.append(id);
            }
            entries.add(folder.getKey() + "|" + ids);
        }
        getSharedPreferences("burgundy_folders", MODE_PRIVATE).edit()
                .putStringSet("folders", entries).apply();
    }

    private void showCreateChatFolder() {
        EditText name = field("Название папки", android.text.InputType.TYPE_CLASS_TEXT);
        new AlertDialog.Builder(this).setTitle("Новая папка").setView(name)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Далее", (dialog, which) -> {
                    String folderName = name.getText().toString().trim();
                    if (folderName.isEmpty()) {
                        Toast.makeText(this, "Введите название папки", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (customFolders.containsKey(folderName)) {
                        Toast.makeText(this, "Папка с таким названием уже есть", Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (allChats.isEmpty()) {
                        Toast.makeText(this, "Нет чатов для добавления", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String[] titles = new String[allChats.size()];
                    boolean[] selected = new boolean[allChats.size()];
                    for (int i = 0; i < allChats.size(); i++) titles[i] = allChats.get(i).title;
                    new AlertDialog.Builder(this).setTitle("Выберите чаты")
                            .setMultiChoiceItems(titles, selected, (selection, index, checked) ->
                                    selected[index] = checked)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Создать", (selection, action) -> {
                                Set<Long> ids = new HashSet<>();
                                for (int i = 0; i < selected.length; i++) {
                                    if (selected[i]) ids.add(allChats.get(i).id);
                                }
                                customFolders.put(folderName, ids);
                                saveCustomFolders();
                                Toast.makeText(this, "Папка сохранена", Toast.LENGTH_SHORT).show();
                                showHome();
                            }).show();
                }).show();
    }

    private void showEditChatFolder(String folderName) {
        Set<Long> folderIds = customFolders.get(folderName);
        if (folderIds == null) return;
        new AlertDialog.Builder(this).setTitle(folderName)
                .setItems(new String[]{"Редактировать чаты", "Удалить папку"}, (dialog, action) -> {
                    if (action == 1) {
                        customFolders.remove(folderName);
                        activeCustomFolderName = "";
                        saveCustomFolders();
                        selectedChatFilter = 0;
                        showHome();
                        return;
                    }
                    String[] titles = new String[allChats.size()];
                    boolean[] selected = new boolean[allChats.size()];
                    for (int i = 0; i < allChats.size(); i++) {
                        titles[i] = allChats.get(i).title;
                        selected[i] = folderIds.contains(allChats.get(i).id);
                    }
                    new AlertDialog.Builder(this).setTitle("Чаты в папке")
                            .setMultiChoiceItems(titles, selected, (selection, index, checked) ->
                                    selected[index] = checked)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Сохранить", (selection, actionIndex) -> {
                                Set<Long> ids = new HashSet<>();
                                for (int i = 0; i < selected.length; i++) {
                                    if (selected[i]) ids.add(allChats.get(i).id);
                                }
                                customFolders.put(folderName, ids);
                                saveCustomFolders();
                                showHome();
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
                    List<ChatItem> privateChats = new ArrayList<>();
                    for (ChatItem chat : allChats) if (!chat.group && !chat.channel && chat.userId != 0) privateChats.add(chat);
                    if (privateChats.isEmpty()) {
                        Toast.makeText(this, "Сначала откройте личный чат с участником группы", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String[] names = new String[privateChats.size()];
                    boolean[] selected = new boolean[privateChats.size()];
                    for (int i = 0; i < privateChats.size(); i++) names[i] = privateChats.get(i).title;
                    new AlertDialog.Builder(this).setTitle("Участники").setMultiChoiceItems(names, selected,
                            (selection, index, checked) -> selected[index] = checked)
                            .setNegativeButton("Отмена", null)
                            .setPositiveButton("Создать", (selection, action) -> {
                                List<Long> userIds = new ArrayList<>();
                                for (int i = 0; i < selected.length; i++) {
                                    if (selected[i]) userIds.add(privateChats.get(i).userId);
                                }
                                if (userIds.isEmpty()) {
                                    Toast.makeText(this, "Выберите хотя бы одного участника", Toast.LENGTH_SHORT).show();
                                    return;
                                }
                                td.createBasicGroup(userIds, name);
                                Toast.makeText(this, "Группа создаётся", Toast.LENGTH_SHORT).show();
                            }).show();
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
        List<ChatItem> privateChats = new ArrayList<>();
        for (ChatItem candidate : allChats) {
            if (!candidate.group && !candidate.channel && candidate.userId != 0) privateChats.add(candidate);
        }
        if (privateChats.isEmpty()) {
            Toast.makeText(this, "Нет доступных пользователей для приглашения", Toast.LENGTH_LONG).show();
            return;
        }
        String[] names = new String[privateChats.size()];
        boolean[] selected = new boolean[privateChats.size()];
        for (int i = 0; i < privateChats.size(); i++) names[i] = privateChats.get(i).title;
        new AlertDialog.Builder(this).setTitle("Добавить участников")
                .setMultiChoiceItems(names, selected, (dialog, index, checked) -> selected[index] = checked)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Добавить", (dialog, which) -> {
                    List<Long> ids = new ArrayList<>();
                    for (int i = 0; i < selected.length; i++) {
                        if (selected[i]) ids.add(privateChats.get(i).userId);
                    }
                    if (ids.isEmpty()) return;
                    td.addChatMembers(chat.id, ids);
                    Toast.makeText(this, "Участники отправлены в чат", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private void showSearch() {
        currentScreen = "search";
        LinearLayout page = basePage();
        addHeader(page, "Новый диалог", this::showHome);
        TextView caption = label("Поиск по @username", 13, MUTED, false);
        caption.setPadding(dp(22), dp(20), dp(22), dp(8));
        page.addView(caption);
        EditText input = field("@username", android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(56));
        ip.setMargins(dp(20), 0, dp(20), 0);
        page.addView(input, ip);
        MaterialButton go = actionButton("Найти");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(52));
        gp.setMargins(dp(20), dp(14), dp(20), 0);
        page.addView(go, gp);
        go.setOnClickListener(v -> { td.searchPublicChat(input.getText().toString()); showHome(); });
        MaterialButton publicSearch = actionButton("Искать группы и каналы");
        LinearLayout.LayoutParams publicSearchParams = new LinearLayout.LayoutParams(-1, dp(52));
        publicSearchParams.setMargins(dp(20), dp(8), dp(20), 0);
        page.addView(publicSearch, publicSearchParams);
        publicSearch.setOnClickListener(v -> td.searchPublicChats(input.getText().toString()));
        setContent(page);
    }

    private void showProfile() {
        currentScreen = "profile";
        LinearLayout page = basePage();
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF241018, BG, BG}));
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
        avatarFrame.setOnClickListener(v -> profilePhotoPicker.launch("image/*"));
        String savedPhotoPath = getSharedPreferences("profile", MODE_PRIVATE).getString("photo_path", "");
        if (!savedPhotoPath.isEmpty()) displayProfilePhoto(savedPhotoPath);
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
        String[] labels = {"Опубликовать историю", "Изменить фото", "Изменить имя", "Изменить описание", "Изменить @username",
                "Поделиться профилем", "Приватность", "Активные сеансы", "Память и кэш",
                "Push-уведомления", "Удалить аккаунт"};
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
                else if (label.startsWith("Приватность")) showPrivacySettings();
                else if (label.startsWith("Активные")) showActiveSessions();
                else if (label.startsWith("Память")) showMemoryAndCache();
                else if (label.startsWith("Push")) showPushSetup();
                else showDeleteAccount();
            });
        }
        card.addView(profileActions, new LinearLayout.LayoutParams(-1, -2));
        MaterialButton logout = actionButton("Выйти");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(52)); lp.setMargins(dp(18), dp(24), dp(18), 0);
        page.addView(logout, lp);
        logout.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Выйти из аккаунта Telegram?")
                .setNegativeButton("Отмена", null).setPositiveButton("Выйти", (d,w) -> { td.logout(); showLoading(); }).show());
        setContent(page);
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

    private void openConversation(ChatItem item) {
        currentScreen = "chat";
        currentChat = item;
        lastTypingActionAt = 0;
        loadingOlderMessages = false;
        currentMessages = new ArrayList<>();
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
            loadingOlderMessages = false;
            activeChatStatus = null;
            td.closeChat(item.id);
            showHome();
        });
        TextView avatar = label(initials(item.title), 15, TEXT, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(avatarBackground(item.title));
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        avatarParams.rightMargin = dp(12);
        header.addView(avatar, avatarParams);
        LinearLayout titleBox = new LinearLayout(this); titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView chatTitle = label(item.title, 16, TEXT, true);
        chatTitle.setMaxLines(1);
        chatTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleBox.addView(chatTitle);
        TextView chatType = label("Telegram", 11, MUTED, false);
        activeChatStatus = chatType;
        LinearLayout.LayoutParams chatTypeParams = new LinearLayout.LayoutParams(-1, -2);
        chatTypeParams.topMargin = dp(2);
        titleBox.addView(chatType, chatTypeParams);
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
                            else td.getForumTopics(item.id);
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
                    td.loadOlderMessages(currentChat.id, currentMessages.get(0).id);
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
        replyBanner.setVisibility(View.GONE);
        replyBanner.setOnLongClickListener(v -> { replyToMessageId = 0; replyBanner.setVisibility(View.GONE); return true; });
        composer.addView(replyBanner, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout inputRow = new LinearLayout(this);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        messageInput = field("Сообщение", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        messageInput.setMinLines(1); messageInput.setMaxLines(4);
        messageInput.setBackground(round(SURFACE_2, 24));
        TextView attach = label("+", 24, ACCENT_LIGHT, true);
        attach.setGravity(Gravity.CENTER);
        attach.setBackground(round(SURFACE_2, 24));
        LinearLayout.LayoutParams attachParams = new LinearLayout.LayoutParams(dp(42), dp(48));
        attachParams.rightMargin = dp(8);
        inputRow.addView(attach, attachParams);
        attach.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("Вложение")
                .setItems(new String[]{"Фото/видео", "Аудио или файл", "Записать голосовое",
                    "Создать опрос", "Отправить контакт", "Стикеры", "Короткое видео",
                    "Геопозиция"}, (dialog, which) -> {
                    if (which == 0) attachmentPicker.launch("*/*");
                    else if (which == 1) attachmentPicker.launch("*/*");
                    else if (which == 2) toggleVoiceRecording();
                    else if (which == 3) showCreatePoll();
                    else if (which == 4) showShareContactDialog();
                    else if (which == 5) td.searchStickers("😀");
                    else if (which == 6) requestVideoCapture();
                    else requestCurrentLocation();
                }).show());
        SharedPreferences drafts = getSharedPreferences("chat_drafts", MODE_PRIVATE);
        String draftKey = "chat_" + item.id;
        String draft = drafts.getString(draftKey, "");
        messageInput.setText(draft);
        messageInput.setSelection(messageInput.length());
        messageInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                drafts.edit().putString(draftKey, s.toString()).apply();
                if (s.toString().trim().isEmpty()) {
                    if (lastTypingActionAt != 0) td.cancelChatTyping(item.id);
                    lastTypingActionAt = 0;
                } else if (SystemClock.elapsedRealtime() - lastTypingActionAt >= 4000) {
                    td.sendChatTyping(item.id);
                    lastTypingActionAt = SystemClock.elapsedRealtime();
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        inputRow.addView(messageInput, new LinearLayout.LayoutParams(0, dp(48), 1));
        MaterialButton send = actionButton("➤");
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
        td.openChat(item.id);
        replyToMessageId = 0;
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
        if (currentChat == null) return;
        try {
            android.location.LocationManager locationManager =
                    (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
            if (locationManager == null) throw new SecurityException("Location service unavailable");
            android.location.Location best = null;
            for (String provider : locationManager.getProviders(true)) {
                android.location.Location location;
                if (provider.equals(android.location.LocationManager.GPS_PROVIDER)
                        || provider.equals(android.location.LocationManager.NETWORK_PROVIDER)
                        || provider.equals(android.location.LocationManager.PASSIVE_PROVIDER)) {
                    location = locationManager.getLastKnownLocation(provider);
                } else {
                    continue;
                }
                if (location != null && (best == null || location.getTime() > best.getTime())) best = location;
            }
            if (best == null) {
                Toast.makeText(this, "Местоположение ещё не определено", Toast.LENGTH_LONG).show();
                return;
            }
            td.sendLocation(currentChat.id, best.getLatitude(), best.getLongitude(),
                    best.hasAccuracy() ? best.getAccuracy() : 0);
            Toast.makeText(this, "Геопозиция отправляется", Toast.LENGTH_SHORT).show();
        } catch (SecurityException error) {
            Toast.makeText(this, "Нет доступа к местоположению", Toast.LENGTH_LONG).show();
        } catch (IllegalArgumentException error) {
            Toast.makeText(this, "Служба геолокации недоступна", Toast.LENGTH_LONG).show();
        }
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
        try {
            String mimeType = getContentResolver().getType(uri);
            String extension = mimeType == null ? null : MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType);
            File outgoingDir = new File(getCacheDir(), "outgoing");
            if (!outgoingDir.isDirectory() && !outgoingDir.mkdirs()) {
                throw new IOException("Could not create outgoing attachment directory");
            }
            File copy = File.createTempFile("upload-", extension == null ? ".bin" : "." + extension, outgoingDir);
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(copy)) {
                if (input == null) throw new IOException("The selected file could not be opened");
                byte[] buffer = new byte[16 * 1024];
                int count;
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }
            long chatId = currentChat.id;
            if ("image/gif".equals(mimeType)) {
                showMediaCaptionDialog(chatId, copy, false, true);
            } else if (mimeType != null && mimeType.startsWith("image/")) {
                showMediaCaptionDialog(chatId, copy, false);
            } else if (mimeType != null && mimeType.startsWith("video/")) {
                showMediaCaptionDialog(chatId, copy, true);
            } else if (mimeType != null && mimeType.startsWith("audio/")) {
                td.sendAudio(chatId, copy.getAbsolutePath());
            } else {
                td.sendDocument(chatId, copy.getAbsolutePath());
            }
        } catch (IOException | SecurityException error) {
            android.util.Log.e("Burgundy", "Could not prepare attachment", error);
            Toast.makeText(this, "Не удалось открыть выбранный файл", Toast.LENGTH_LONG).show();
        }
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
                            td.setProfilePhoto(copy.getAbsolutePath(), selected == 0))
                    .setNegativeButton("Отмена", null)
                    .show();
        } catch (IOException | SecurityException error) {
            android.util.Log.e("Burgundy", "Could not prepare profile photo", error);
            Toast.makeText(this, "Не удалось подготовить фото профиля", Toast.LENGTH_LONG).show();
        }
    }

    private void displayProfilePhoto(String path) {
        if (profileAvatarImage == null || profileAvatarInitials == null) return;
        File file = new File(path);
        if (!file.isFile()) return;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return;
        int target = Math.max(1, dp(164));
        int sample = 1;
        while (bounds.outWidth / (sample * 2) > target ||
                bounds.outHeight / (sample * 2) > target) sample *= 2;
        BitmapFactory.Options decode = new BitmapFactory.Options();
        decode.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath(), decode);
        if (bitmap == null) return;
        profileAvatarImage.setImageBitmap(bitmap);
        profileAvatarImage.setVisibility(View.VISIBLE);
        profileAvatarInitials.setVisibility(View.GONE);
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

    private void showCreatePoll() {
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
        anonymous.setChecked(true);
        CheckBox multiple = new CheckBox(this);
        multiple.setText("Несколько вариантов");
        CheckBox quiz = new CheckBox(this);
        quiz.setText("Викторина");
        EditText correctOption = field("Номер правильного ответа (начиная с 1)",
                android.text.InputType.TYPE_CLASS_NUMBER);
        correctOption.setVisibility(View.GONE);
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
                    if (pollQuestion.isEmpty() || pollOptions.size() < 2) {
                        Toast.makeText(this, "Нужно два варианта и вопрос", Toast.LENGTH_SHORT).show();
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
                        td.sendQuiz(currentChat.id, pollQuestion, pollOptions, correctOptionId, "");
                    } else {
                        td.sendPoll(currentChat.id, pollQuestion, pollOptions,
                                anonymous.isChecked(), multiple.isChecked());
                    }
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
            td.sendVoice(currentChat.id, voiceFile.getAbsolutePath(), duration);
            Toast.makeText(this, "Голосовое отправляется", Toast.LENGTH_SHORT).show();
        } else if (voiceFile != null) {
            if (!voiceFile.delete()) android.util.Log.w("Burgundy", "Could not delete cancelled voice");
        }
        voiceFile = null;
    }

    private void sendCurrentMessage() {
        if (currentChat == null || messageInput == null) return;
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty()) return;
        td.cancelChatTyping(currentChat.id);
        lastTypingActionAt = 0;
        messageInput.setText("");
        getSharedPreferences("chat_drafts", MODE_PRIVATE).edit().remove("chat_" + currentChat.id).apply();
        td.sendTextReply(currentChat.id, text, replyToMessageId);
        replyToMessageId = 0;
        replyBanner.setVisibility(View.GONE);
    }

    private void showScheduleMessageDialog() {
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
                td.sendTextScheduled(chatId, text, replyToMessageId, sendDate);
            }, initial.get(Calendar.HOUR_OF_DAY), initial.get(Calendar.MINUTE), true).show();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH));
        dateDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dateDialog.show();
    }

    private void showMessageActions(MessageItem item) {
        List<String> actionList = new ArrayList<>();
        if (item.outgoing && "failed_retryable".equals(item.deliveryState)) actionList.add("Повторить отправку");
        actionList.add("Ответить");
        actionList.add("Копировать");
        if (item.editable) actionList.add("Изменить");
        actionList.add("Переслать");
        actionList.add("Закрепить");
        actionList.add("Реакция");
        if (item.fileId > 0) actionList.add("Скачать медиа");
        actionList.add("Удалить");
        String[] actions = actionList.toArray(new String[0]);
        new AlertDialog.Builder(this).setItems(actions, (dialog, index) -> {
            String action = actions[index];
            if ("Повторить отправку".equals(action)) {
                if (currentChat != null) {
                    td.resendMessage(currentChat.id, item.id);
                    Toast.makeText(this, "Повторяем отправку", Toast.LENGTH_SHORT).show();
                }
            } else if ("Ответить".equals(action)) {
                replyToMessageId = item.id;
                replyBanner.setText("Ответ на: " + (item.text.isEmpty() ? "сообщение" : item.text));
                replyBanner.setVisibility(View.VISIBLE);
                messageInput.requestFocus();
            } else if ("Копировать".equals(action)) {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("message", item.text));
                Toast.makeText(this, "Скопировано", Toast.LENGTH_SHORT).show();
            } else if ("Изменить".equals(action)) {
                showEditMessage(item);
            } else if ("Переслать".equals(action)) {
                showForwardDialog(item);
            } else if ("Закрепить".equals(action)) {
                if (currentChat != null) {
                    td.pinMessage(currentChat.id, item.id);
                    Toast.makeText(this, "Сообщение закреплено", Toast.LENGTH_SHORT).show();
                }
            } else if ("Реакция".equals(action)) {
                showReactionDialog(item);
            } else if ("Скачать медиа".equals(action)) {
                td.downloadFile(item.fileId);
                Toast.makeText(this, "Загрузка медиа начата", Toast.LENGTH_SHORT).show();
            } else {
                new AlertDialog.Builder(this)
                        .setMessage("Удалить это сообщение?")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Удалить", (confirm, which) -> {
                            if (currentChat != null) td.deleteMessage(currentChat.id, item.id);
                        }).show();
            }
        }).show();
    }

    private void showReactionDialog(MessageItem item) {
        String[] reactions = {"\u2764", "\ud83d\udc4d", "\ud83d\ude02", "\ud83d\ude2e", "\ud83d\ude22", "\ud83d\udcaf"};
        new AlertDialog.Builder(this).setTitle("Реакция").setItems(reactions, (dialog, index) -> {
            if (currentChat != null) td.addReaction(currentChat.id, item.id, reactions[index]);
        }).show();
    }

    private void showForwardDialog(MessageItem item) {
        if (allChats.isEmpty()) {
            Toast.makeText(this, "Нет доступных чатов", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[allChats.size()];
        for (int i = 0; i < allChats.size(); i++) titles[i] = allChats.get(i).title;
        new AlertDialog.Builder(this).setTitle("Переслать в").setItems(titles, (dialog, index) -> {
            ChatItem target = allChats.get(index);
            if (currentChat == null) return;
            List<Long> ids = new ArrayList<>();
            ids.add(item.id);
            td.forwardMessages(target.id, currentChat.id, ids);
            Toast.makeText(this, "Переслано в «" + target.title + "»", Toast.LENGTH_SHORT).show();
        }).show();
    }

    private void showEditMessage(MessageItem item) {
        if (currentChat == null || !item.editable) return;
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
                    } else if (currentChat != null) {
                        td.editMessageText(currentChat.id, item.id, updated);
                    }
                }).show();
    }

    private void showChatActions(ChatItem item) {
        new AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(new String[]{"Архивировать", "Вернуть из архива", "Закрепить чат",
                       "Отключить уведомления", "Пожаловаться", "Удалить чат и историю"}, (dialog, which) -> {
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
    private View navButton(String title, boolean selected, Runnable action) {
        TextView view = label(title, 11, selected ? 0xFFFFB5CD : MUTED, selected);
        view.setGravity(Gravity.CENTER);
        view.setLineSpacing(dp(2), 1f);
        view.setOnClickListener(v -> action.run());
        return view;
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

    private final class ChatAdapter extends RecyclerView.Adapter<ChatHolder> {
        private List<ChatItem> allItems;
        private List<ChatItem> items;
        private String query = "";
        private int filter;
        private final ChatClick click;
        ChatAdapter(List<ChatItem> items, ChatClick click) {
            allItems = new ArrayList<>(items);
            this.items = new ArrayList<>(items);
            this.click = click;
        }
        void setItems(List<ChatItem> list) { allItems = new ArrayList<>(list); applyQuery(); }
        void setQuery(String value) { query = value == null ? "" : value.trim().toLowerCase(Locale.getDefault()); applyQuery(); }
        void setFilter(int value) { filter = value; applyQuery(); }
        private void applyQuery() {
            items = new ArrayList<>();
            for (ChatItem item : allItems) {
                boolean matchesQuery = query.isEmpty() || item.title.toLowerCase(Locale.getDefault()).contains(query)
                        || item.preview.toLowerCase(Locale.getDefault()).contains(query);
                boolean matchesFilter = (filter == 0 && !item.archived)
                        || (filter == 1 && !item.archived && !item.group && !item.channel)
                        || (filter == 2 && !item.archived && item.group && !item.channel)
                        || (filter == 3 && !item.archived && item.channel)
                        || (filter == 4 && !item.archived && item.unread > 0)
                        || (filter == 5 && item.archived);
                if (filter >= 100) {
                    Set<Long> folderIds = customFolders.get(activeCustomFolderName);
                    matchesFilter = !item.archived && folderIds != null && folderIds.contains(item.id);
                }
                if (matchesQuery && matchesFilter) items.add(item);
            }
            notifyDataSetChanged();
        }
        @Override public ChatHolder onCreateViewHolder(android.view.ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(MainActivity.this); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(dp(18), dp(10), dp(18), dp(10));
            TextView avatar = label("B", 16, TEXT, true); avatar.setGravity(Gravity.CENTER);
            row.addView(avatar, new LinearLayout.LayoutParams(dp(54), dp(54)));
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
            return new ChatHolder(container, title, preview, time, unread, avatar);
        }
        @Override public void onBindViewHolder(ChatHolder h, int position) {
            ChatItem item = items.get(position); h.title.setText((item.pinned ? "⌖ " : "") + item.title); h.preview.setText(item.preview); h.time.setText(item.time); h.avatar.setText(initials(item.title));
            h.avatar.setBackground(avatarBackground(item.title));
            h.unread.setText(item.unread > 0 ? String.valueOf(item.unread) : ""); h.unread.setVisibility(item.unread > 0 ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> click.open(item));
            h.itemView.setOnLongClickListener(v -> { showChatActions(item); return true; });
        }
        @Override public int getItemCount() { return items.size(); }
    }
    private static final class ChatHolder extends RecyclerView.ViewHolder {
        final TextView title, preview, time, unread, avatar;
        ChatHolder(View v, TextView t, TextView p, TextView tm, TextView u, TextView a) { super(v); title=t; preview=p; time=tm; unread=u; avatar=a; }
    }
    private interface ChatClick { void open(ChatItem item); }

    private final class MessageAdapter extends RecyclerView.Adapter<MessageHolder> {
        private List<MessageItem> items;
        MessageAdapter(List<MessageItem> items) { this.items = new ArrayList<>(items); }
        void setItems(List<MessageItem> list) { items = new ArrayList<>(list); notifyDataSetChanged(); }
        @Override public MessageHolder onCreateViewHolder(android.view.ViewGroup parent, int type) {
            LinearLayout outer = new LinearLayout(MainActivity.this); outer.setOrientation(LinearLayout.VERTICAL); outer.setPadding(dp(6), dp(4), dp(6), dp(4));
            MaterialCardView bubble = new MaterialCardView(MainActivity.this); bubble.setCardElevation(0); bubble.setRadius(dp(17));
            LinearLayout content = new LinearLayout(MainActivity.this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(13), dp(9), dp(13), dp(7));
            TextView body = label("", 14, TEXT, false); content.addView(body);
            TextView reactions = label("", 12, ACCENT_LIGHT, true);
            reactions.setPadding(0, dp(5), 0, 0);
            reactions.setVisibility(View.GONE);
            content.addView(reactions);
            TextView time = label("", 10, 0xFFCBB3BE, false); time.setGravity(Gravity.RIGHT);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2); tp.topMargin = dp(3); content.addView(time, tp);
            bubble.addView(content); outer.addView(bubble, new LinearLayout.LayoutParams(-2, -2));
            return new MessageHolder(outer, bubble, body, reactions, time);
        }
        @Override public void onBindViewHolder(MessageHolder h, int position) {
            MessageItem item = items.get(position);
            if (!item.pollQuestion.isEmpty()) {
                StringBuilder pollText = new StringBuilder(item.pollQuestion);
                for (int i = 0; i < item.pollOptions.size(); i++) {
                    pollText.append("\n")
                            .append(i < item.pollChosenOptions.size() && item.pollChosenOptions.get(i) ? "✓ " : "○ ")
                            .append(item.pollOptions.get(i));
                    if (i < item.pollOptionVoteCounts.size() && item.pollOptionVoteCounts.get(i) > 0) {
                        pollText.append("  ·  ").append(item.pollOptionVoteCounts.get(i));
                    }
                }
                h.body.setText(pollText);
                h.body.setMovementMethod(null);
                h.body.setOnClickListener(v -> showPoll(item));
            } else {
                h.body.setText(styledMessageText(item));
                boolean hasLinks = item.textEntities.stream().anyMatch(entity ->
                        "textEntityTypeTextUrl".equals(entity.type) || "textEntityTypeUrl".equals(entity.type) ||
                                "textEntityTypeEmailAddress".equals(entity.type));
                h.body.setMovementMethod(hasLinks ? LinkMovementMethod.getInstance() : null);
                h.body.setLinkTextColor(ACCENT_LIGHT);
                if (item.fileId > 0 && item.contentType.contains("Photo")) {
                    h.body.setOnClickListener(v -> {
                        pendingImageViewerFiles.add(item.fileId);
                        td.downloadFile(item.fileId);
                    });
                } else if (item.fileId > 0 && item.contentType.contains("Video")) {
                    h.body.setOnClickListener(v -> {
                        pendingVideoViewerFiles.add(item.fileId);
                        td.downloadFile(item.fileId);
                    });
                } else if (item.fileId > 0 && (item.contentType.contains("Voice")
                        || item.contentType.contains("Audio"))) {
                    h.body.setOnClickListener(v -> {
                        pendingAudioViewerFiles.add(item.fileId);
                        td.downloadFile(item.fileId);
                    });
                } else {
                    h.body.setOnClickListener(null);
                }
            }
            String deliveryMark = "sending".equals(item.deliveryState) ? "  \u25f7"
                    : item.deliveryState.startsWith("failed") ? "  !"
                    : "read".equals(item.deliveryState) ? "  \u2713\u2713"
                    : item.outgoing ? "  \u2713" : "";
            h.time.setText(item.time + deliveryMark);
            h.reactions.setText(item.reactionSummary);
            h.reactions.setVisibility(item.reactionSummary.isEmpty() ? View.GONE : View.VISIBLE);
            h.reactions.setOnClickListener(v -> {
                if (currentChat == null) return;
                if (!item.chosenReaction.isEmpty()) td.removeReaction(currentChat.id, item.id, item.chosenReaction);
                else showReactionDialog(item);
            });
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) h.bubble.getLayoutParams();
            params.gravity = item.outgoing ? Gravity.RIGHT : Gravity.LEFT;
            params.width = Math.min(dp(300), (int)(getResources().getDisplayMetrics().widthPixels * .78f));
            h.bubble.setLayoutParams(params);
            h.bubble.setCardBackgroundColor(item.outgoing ? 0xFF673145 : SURFACE_2);
            h.itemView.setOnLongClickListener(v -> { showMessageActions(item); return true; });
        }
        @Override public int getItemCount() { return items.size(); }
    }

    private SpannableString styledMessageText(MessageItem item) {
        SpannableString styled = new SpannableString(item.text);
        for (TextEntity entity : item.textEntities) {
            if (entity.offset < 0 || entity.length <= 0 ||
                    entity.offset > item.text.length() - entity.length) continue;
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
                    styled.setSpan(new BackgroundColorSpan(0x553A2330), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeUrl":
                    styled.setSpan(new URLSpan(item.text.substring(start, end)),
                            start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeTextUrl":
                    if (!entity.argument.isEmpty()) {
                        styled.setSpan(new URLSpan(entity.argument), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    break;
                case "textEntityTypeEmailAddress":
                    styled.setSpan(new URLSpan("mailto:" + item.text.substring(start, end)),
                            start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeMention":
                case "textEntityTypeHashtag":
                    styled.setSpan(new ForegroundColorSpan(ACCENT_LIGHT),
                            start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                case "textEntityTypeBlockQuote":
                case "textEntityTypeExpandableBlockQuote":
                    styled.setSpan(new QuoteSpan(), start, end, SpannableString.SPAN_EXCLUSIVE_EXCLUSIVE);
                    break;
                default:
                    break;
            }
        }
        return styled;
    }

    private static final class MessageHolder extends RecyclerView.ViewHolder {
        final MaterialCardView bubble; final TextView body, reactions, time;
        MessageHolder(View v, MaterialCardView b, TextView body, TextView reactions, TextView time) {
            super(v); bubble=b; this.body=body; this.reactions=reactions; this.time=time;
        }
    }

    private static final class ZoomableImageView extends ImageView {
        private final Matrix transform = new Matrix();
        private final ScaleGestureDetector scaleDetector;
        private final float touchSlop;
        private float userScale = 1f;
        private float lastX;
        private float lastY;
        private boolean gestureChanged;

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

        @Override protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            if (width > 0 && height > 0) resetToFit();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            scaleDetector.onTouchEvent(event);
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    lastX = event.getX();
                    lastY = event.getY();
                    gestureChanged = false;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!scaleDetector.isInProgress() && event.getPointerCount() == 1 && userScale > 1f) {
                        float x = event.getX();
                        float y = event.getY();
                        if (Math.abs(x - lastX) > touchSlop || Math.abs(y - lastY) > touchSlop) {
                            gestureChanged = true;
                        }
                        transform.postTranslate(x - lastX, y - lastY);
                        lastX = x;
                        lastY = y;
                        applyTransform();
                    }
                    return true;
                case MotionEvent.ACTION_POINTER_UP:
                    if (event.getPointerCount() > 1) {
                        int remaining = event.getActionIndex() == 0 ? 1 : 0;
                        lastX = event.getX(remaining);
                        lastY = event.getY(remaining);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!gestureChanged) performClick();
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
