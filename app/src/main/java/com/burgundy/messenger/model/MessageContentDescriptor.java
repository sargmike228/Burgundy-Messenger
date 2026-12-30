package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A normalized, UI-friendly description of a TDLib messageContent object.
 * It deliberately keeps the original TDLib content type and only copies fields
 * needed to render a safe preview or launch a supported Android action.
 */
public final class MessageContentDescriptor {
    public final String kind;
    public final String tdlibType;
    public final String title;
    public final String subtitle;
    public final String fileName;
    public final String mimeType;
    public final String localPath;
    /** Base64-encoded TDLib minithumbnail data; intentionally small and safe for list previews. */
    public final String miniThumbnailBase64;
    public final String waveformBase64;
    public final int fileId;
    public final long fileSize;
    public final int durationSeconds;
    public final int width;
    public final int height;
    public final double latitude;
    public final double longitude;
    public final double horizontalAccuracy;
    public final boolean coordinatesAvailable;
    public final String contactName;
    public final String phoneNumber;
    public final long contactUserId;
    public final boolean liveLocation;
    /** Whether Telegram marked this media message as spoiler-protected. */
    public final boolean hasSpoiler;
    /** TDLib marks media that must only be displayed while the user is actively tapping it. */
    public final boolean isSecret;
    public final boolean expired;
    public final String checklistTitle;
    public final List<ChecklistTask> checklistTasks;
    public final boolean othersCanMarkChecklistTasks;
    public final boolean canMarkChecklistTasks;
    /** For service events such as messagePinMessage; zero when no related message exists. */
    public final long referencedMessageId;
    public final int affectedUserCount;

    public static final class ChecklistTask {
        public final int id;
        public final String text;
        public final boolean completed;
        public final long completedAt;

        public ChecklistTask(int id, String text, boolean completed, long completedAt) {
            this.id = id;
            this.text = clean(text);
            this.completed = completed;
            this.completedAt = Math.max(0L, completedAt);
        }
    }

    private MessageContentDescriptor(String kind, String tdlibType, String title, String subtitle,
                                     String fileName, String mimeType, String localPath,
                                     String miniThumbnailBase64, String waveformBase64, int fileId,
                                     long fileSize, int durationSeconds, int width, int height,
                                     double latitude, double longitude, double horizontalAccuracy,
                                     boolean coordinatesAvailable, String contactName, String phoneNumber, long contactUserId,
                                     boolean liveLocation, boolean hasSpoiler, boolean isSecret,
                                     boolean expired, String checklistTitle,
                                     List<ChecklistTask> checklistTasks, boolean othersCanMarkChecklistTasks,
                                     boolean canMarkChecklistTasks, long referencedMessageId,
                                     int affectedUserCount) {
        this.kind = clean(kind);
        this.tdlibType = clean(tdlibType);
        this.title = clean(title);
        this.subtitle = clean(subtitle);
        this.fileName = clean(fileName);
        this.mimeType = clean(mimeType);
        this.localPath = clean(localPath);
        this.miniThumbnailBase64 = clean(miniThumbnailBase64);
        this.waveformBase64 = clean(waveformBase64);
        this.fileId = Math.max(0, fileId);
        this.fileSize = Math.max(0L, fileSize);
        this.durationSeconds = Math.max(0, durationSeconds);
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
        this.latitude = latitude;
        this.longitude = longitude;
        this.horizontalAccuracy = Math.max(0d, horizontalAccuracy);
        this.coordinatesAvailable = coordinatesAvailable;
        this.contactName = clean(contactName);
        this.phoneNumber = clean(phoneNumber);
        this.contactUserId = contactUserId;
        this.liveLocation = liveLocation;
        this.hasSpoiler = hasSpoiler;
        this.isSecret = isSecret;
        this.expired = expired;
        this.checklistTitle = clean(checklistTitle);
        this.checklistTasks = Collections.unmodifiableList(new ArrayList<>(
                checklistTasks == null ? Collections.emptyList() : checklistTasks));
        this.othersCanMarkChecklistTasks = othersCanMarkChecklistTasks;
        this.canMarkChecklistTasks = canMarkChecklistTasks;
        this.referencedMessageId = Math.max(0L, referencedMessageId);
        this.affectedUserCount = Math.max(0, affectedUserCount);
    }

    public static MessageContentDescriptor empty() {
        return new MessageContentDescriptor("unknown", "", "Вложение", "", "", "", "", "", "",
                0, 0, 0, 0, 0, 0, 0, 0, false, "", "", 0, false, false, false, false,
                "", Collections.emptyList(), false, false, 0L, 0);
    }

    public static MessageContentDescriptor fromJson(JSONObject content) {
        if (content == null) return empty();
        String type = content.optString("@type", "");
        ServiceMessageDescriptor service = ServiceMessageDescriptor.fromJson(content);
        if (service.recognized) {
            return new MessageContentDescriptor("service", type, service.title, service.detail,
                    "", "", "", "", "", 0, 0, 0, 0, 0,
                    0, 0, 0, false, "", "", 0, false,
                    false, false, false, "", Collections.emptyList(), false, false,
                    service.referencedMessageId, service.affectedUserCount);
        }
        JSONObject payload = null;
        String miniThumbnail = "";
        String waveform = "";
        boolean coordinatesAvailable = false;
        String kind = "service";
        String title = "Сообщение";
        String subtitle = "";
        String fileName = "";
        String mime = "";
        JSONObject file = null;
        int duration = 0, width = 0, height = 0;
        double latitude = 0, longitude = 0, accuracy = 0;
        String contactName = "", phone = "";
        long contactUserId = 0;
        boolean live = false, hasSpoiler = false, isSecret = false, expired = false;
        String checklistTitle = "";
        List<ChecklistTask> checklistTasks = new ArrayList<>();
        boolean othersCanMarkChecklistTasks = false, canMarkChecklistTasks = false;

        switch (type) {
            case "messageText":
                kind = "text"; title = "Текст"; break;
            case "messageAnimatedEmoji":
                kind = "animated_emoji";
                title = clean(content.optString("emoji"));
                if (title.isEmpty()) title = "Эмодзи";
                subtitle = "Анимированное эмодзи";
                break;
            case "messageRichMessage":
                kind = "rich_message";
                title = "Расширенное сообщение";
                subtitle = "Этот формат пока поддерживается частично";
                break;
            case "messagePhoto":
                kind = "photo"; title = "Фото";
                payload = content.optJSONObject("photo");
                hasSpoiler = content.optBoolean("has_spoiler");
                isSecret = content.optBoolean("is_secret");
                JSONObject mini = payload == null ? null : payload.optJSONObject("minithumbnail");
                miniThumbnail = mini == null ? "" : mini.optString("data");
                JSONObject photoSize = largestPhotoSize(payload);
                file = photoSize == null ? null : photoSize.optJSONObject("photo");
                if (photoSize != null) {
                    width = photoSize.optInt("width"); height = photoSize.optInt("height");
                    subtitle = dimensions(width, height);
                }
                break;
            case "messageVideo":
                kind = "video"; title = "Видео"; payload = content.optJSONObject("video");
                file = payload == null ? null : payload.optJSONObject("video");
                hasSpoiler = content.optBoolean("has_spoiler");
                isSecret = content.optBoolean("is_secret");
                if (payload != null) {
                    duration = payload.optInt("duration"); width = payload.optInt("width");
                    height = payload.optInt("height"); mime = payload.optString("mime_type");
                    fileName = payload.optString("file_name");
                }
                subtitle = mediaDetails(duration, width, height);
                break;
            case "messageAnimation":
                kind = "animation"; title = "GIF"; payload = content.optJSONObject("animation");
                file = payload == null ? null : payload.optJSONObject("animation");
                hasSpoiler = content.optBoolean("has_spoiler");
                isSecret = content.optBoolean("is_secret");
                if (payload != null) {
                    duration = payload.optInt("duration"); width = payload.optInt("width");
                    height = payload.optInt("height"); mime = payload.optString("mime_type");
                }
                subtitle = mediaDetails(duration, width, height);
                break;
            case "messageAudio":
                kind = "audio"; payload = content.optJSONObject("audio");
                file = payload == null ? null : payload.optJSONObject("audio");
                title = payload == null ? "Аудио" : firstNonEmpty(payload.optString("title"), "Аудио");
                if (payload != null) {
                    duration = payload.optInt("duration"); mime = payload.optString("mime_type");
                    fileName = payload.optString("file_name");
                    String performer = payload.optString("performer");
                    subtitle = performer.isEmpty() ? formatDuration(duration) : performer + " · " + formatDuration(duration);
                }
                break;
            case "messageVoiceNote":
                kind = "voice_note"; title = "Голосовое сообщение"; payload = content.optJSONObject("voice_note");
                file = payload == null ? null : payload.optJSONObject("voice");
                if (payload != null) {
                    duration = payload.optInt("duration"); mime = payload.optString("mime_type");
                    waveform = payload.optString("waveform");
                }
                subtitle = formatDuration(duration);
                break;
            case "messageVideoNote":
                kind = "video_note"; title = "Видеосообщение"; payload = content.optJSONObject("video_note");
                file = payload == null ? null : payload.optJSONObject("video");
                if (payload != null) { duration = payload.optInt("duration"); width = payload.optInt("length"); height = width; }
                subtitle = mediaDetails(duration, width, height);
                break;
            case "messageDocument":
                kind = "document"; title = "Документ"; payload = content.optJSONObject("document");
                file = payload == null ? null : payload.optJSONObject("document");
                if (payload != null) {
                    fileName = payload.optString("file_name"); mime = payload.optString("mime_type");
                    title = firstNonEmpty(fileName, title);
                }
                break;
            case "messageSticker":
                kind = "sticker"; title = "Стикер"; payload = content.optJSONObject("sticker");
                file = payload == null ? null : payload.optJSONObject("sticker");
                if (payload != null) {
                    String emoji = payload.optString("emoji");
                    if (!emoji.isEmpty()) title = emoji + "  Стикер";
                    width = payload.optInt("width"); height = payload.optInt("height");
                    JSONObject format = payload.optJSONObject("format");
                    subtitle = format == null ? dimensions(width, height) : format.optString("@type", "");
                }
                break;
            case "messageLocation":
            case "messageLiveLocation": {
                kind = "location";
                live = "messageLiveLocation".equals(type) || content.optInt("live_period") > 0;
                title = live ? "Трансляция геопозиции" : "Геопозиция";
                JSONObject location = content.optJSONObject("location");
                if (location != null) {
                    coordinatesAvailable = location.has("latitude") && location.has("longitude");
                    latitude = location.optDouble("latitude"); longitude = location.optDouble("longitude");
                    accuracy = location.optDouble("horizontal_accuracy");
                }
                subtitle = coordinatesAvailable ? coordinates(latitude, longitude) : "";
                break;
            }
            case "messageVenue": {
                kind = "venue"; title = "Место";
                JSONObject venue = content.optJSONObject("venue");
                if (venue != null) {
                    title = firstNonEmpty(venue.optString("title"), title);
                    subtitle = venue.optString("address");
                    JSONObject location = venue.optJSONObject("location");
                    if (location != null) {
                        coordinatesAvailable = location.has("latitude") && location.has("longitude");
                        latitude = location.optDouble("latitude"); longitude = location.optDouble("longitude");
                    }
                }
                break;
            }
            case "messageContact": {
                kind = "contact"; title = "Контакт";
                JSONObject contact = content.optJSONObject("contact");
                if (contact != null) {
                    contactName = (contact.optString("first_name") + " " + contact.optString("last_name")).trim();
                    phone = contact.optString("phone_number");
                    contactUserId = contact.optLong("user_id");
                    title = firstNonEmpty(contactName, title);
                    subtitle = phone;
                }
                break;
            }
            case "messagePoll": {
                kind = "poll"; title = "Опрос";
                JSONObject description = content.optJSONObject("description");
                subtitle = description == null ? "" : description.optString("text");
                break;
            }
            case "messageChecklist": {
                kind = "checklist";
                JSONObject list = content.optJSONObject("list");
                JSONObject formattedTitle = list == null ? null : list.optJSONObject("title");
                checklistTitle = formattedTitle == null ? "" : formattedTitle.optString("text");
                title = firstNonEmpty(checklistTitle, "Список задач");
                JSONArray tasks = list == null ? null : list.optJSONArray("tasks");
                if (tasks != null) {
                    for (int i = 0; i < tasks.length(); i++) {
                        JSONObject task = tasks.optJSONObject(i);
                        if (task == null) continue;
                        JSONObject formattedTask = task.optJSONObject("text");
                        String taskText = formattedTask == null ? "" : formattedTask.optString("text");
                        long completionDate = task.optLong("completion_date");
                        checklistTasks.add(new ChecklistTask(task.optInt("id"), taskText,
                                completionDate > 0, completionDate));
                    }
                }
                othersCanMarkChecklistTasks = list != null
                        && list.optBoolean("others_can_mark_tasks_as_done");
                canMarkChecklistTasks = list != null && list.optBoolean("can_mark_tasks_as_done");
                int completed = 0;
                for (ChecklistTask task : checklistTasks) if (task.completed) completed++;
                subtitle = checklistTasks.isEmpty() ? "Нет задач"
                        : completed + " из " + checklistTasks.size() + " выполнено";
                break;
            }
            case "messageDice": kind = "dice"; title = "Кубик"; break;
            case "messageGame": {
                kind = "game";
                JSONObject game = content.optJSONObject("game");
                title = game == null ? "Игра" : firstNonEmpty(game.optString("title"), "Игра");
                break;
            }
            case "messageInvoice": {
                kind = "invoice";
                JSONObject invoice = content.optJSONObject("invoice");
                title = invoice == null ? "Счёт" : firstNonEmpty(invoice.optString("title"), "Счёт");
                break;
            }
            case "messageStory": kind = "story"; title = "История"; break;
            case "messagePaidMedia": kind = "paid_media"; title = "Платный медиаконтент"; break;
            case "messageExpiredPhoto":
                kind = "expired"; title = "Фото недоступно"; subtitle = "Медиафайл был удалён после просмотра"; expired = true; break;
            case "messageExpiredVideo":
                kind = "expired"; title = "Видео недоступно"; subtitle = "Медиафайл был удалён после просмотра"; expired = true; break;
            case "messageExpiredVideoNote":
                kind = "expired"; title = "Видеосообщение недоступно"; subtitle = "Видео больше нельзя открыть"; expired = true; break;
            case "messageExpiredVoiceNote":
                kind = "expired"; title = "Голосовое сообщение недоступно"; subtitle = "Аудио больше нельзя прослушать"; expired = true; break;
            case "messageCall": kind = "call"; title = "Звонок"; break;
            case "messageUnsupported": kind = "unsupported"; title = "Неподдерживаемое сообщение"; break;
            default:
                if (type.startsWith("messageChat")) {
                    kind = "service";
                    title = "Событие чата";
                    subtitle = "Системное событие, подробности которого пока не распознаны";
                } else {
                    kind = "unknown";
                    title = type.isEmpty() ? "Вложение" : "Неизвестный тип сообщения";
                    subtitle = type;
                }
                break;
        }
        int fileId = file == null ? 0 : file.optInt("id");
        long size = file == null ? 0 : file.optLong("size");
        String localPath = "";
        if (file != null) {
            JSONObject local = file.optJSONObject("local");
            if (local != null && local.optBoolean("is_downloading_completed")) localPath = local.optString("path");
        }
        return new MessageContentDescriptor(kind, type, title, subtitle, fileName, mime, localPath,
                miniThumbnail, waveform, fileId, size, duration, width, height, latitude, longitude, accuracy,
                coordinatesAvailable, contactName, phone, contactUserId, live, hasSpoiler, isSecret, expired,
                checklistTitle, checklistTasks, othersCanMarkChecklistTasks, canMarkChecklistTasks,
                0L, 0);
    }

    public boolean hasFile() { return fileId > 0; }
    public boolean isMedia() {
        return "photo".equals(kind) || "video".equals(kind) || "animation".equals(kind)
                || "audio".equals(kind) || "voice_note".equals(kind) || "video_note".equals(kind)
                || "document".equals(kind) || "sticker".equals(kind);
    }
    public boolean isWideContent() { return isMedia() || "poll".equals(kind) || "checklist".equals(kind) || "location".equals(kind)
            || "venue".equals(kind) || "contact".equals(kind) || "paid_media".equals(kind)
            || "rich_message".equals(kind); }
    public boolean hasLocation() { return ("location".equals(kind) || "venue".equals(kind))
            && coordinatesAvailable; }

    /** True when this service event provides or can resolve a related message. */
    public boolean hasRelatedMessageAction() {
        return referencedMessageId > 0 || requiresRepliedMessageLookup();
    }

    /** Whether TDLib must be asked for the message related to this service event. */
    public boolean requiresRepliedMessageLookup() {
        if (referencedMessageId > 0) return false;
        switch (tdlibType) {
            case "messageGameScore":
            case "messagePaymentSuccessful":
            case "messageChatSetBackground":
            case "messageGiveawayCompleted":
            case "messageChecklistTasksDone":
            case "messageChecklistTasksAdded":
            case "messageSuggestedPostApprovalFailed":
            case "messageSuggestedPostApproved":
            case "messageSuggestedPostDeclined":
            case "messageSuggestedPostPaid":
            case "messageSuggestedPostRefunded":
            case "messageUpgradedGiftPurchaseOfferRejected":
            case "messageChatHasProtectedContentToggled":
                return true;
            default:
                return false;
        }
    }

    public String signature() {
        return kind + '|' + tdlibType + '|' + title + '|' + subtitle + '|' + fileName + '|'
                + mimeType + '|' + fileId + '|' + fileSize + '|' + durationSeconds + '|'
                + miniThumbnailBase64.hashCode() + '|' + waveformBase64.hashCode() + '|'
                + width + '|' + height + '|' + latitude + '|' + longitude + '|'
                + coordinatesAvailable + '|' + contactName + '|' + phoneNumber + '|'
                + liveLocation + '|' + hasSpoiler + '|' + isSecret + '|' + expired + '|' + checklistTitle + '|'
                + othersCanMarkChecklistTasks + '|' + canMarkChecklistTasks + '|'
                + referencedMessageId + '|' + affectedUserCount + '|'
                + checklistTaskSignature();
    }

    private String checklistTaskSignature() {
        StringBuilder value = new StringBuilder();
        for (ChecklistTask task : checklistTasks) {
            value.append(task.id).append(':').append(task.text).append(':')
                    .append(task.completed).append(':').append(task.completedAt).append(';');
        }
        return value.toString();
    }

    private static JSONObject largestPhotoSize(JSONObject photo) {
        JSONArray sizes = photo == null ? null : photo.optJSONArray("sizes");
        if (sizes == null || sizes.length() == 0) return null;
        JSONObject best = null;
        long bestArea = -1;
        for (int i = 0; i < sizes.length(); i++) {
            JSONObject candidate = sizes.optJSONObject(i);
            if (candidate == null) continue;
            long area = (long) candidate.optInt("width") * candidate.optInt("height");
            if (area >= bestArea) { best = candidate; bestArea = area; }
        }
        return best;
    }
    private static String dimensions(int width, int height) {
        return width > 0 && height > 0 ? width + " × " + height : "";
    }
    private static String mediaDetails(int duration, int width, int height) {
        String length = formatDuration(duration);
        String size = dimensions(width, height);
        if (length.isEmpty()) return size;
        return size.isEmpty() ? length : length + " · " + size;
    }
    private static String formatDuration(int seconds) {
        if (seconds <= 0) return "";
        int minutes = seconds / 60;
        int remainder = seconds % 60;
        return minutes > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d", minutes, remainder)
                : "0:" + String.format(java.util.Locale.ROOT, "%02d", remainder);
    }
    private static String coordinates(double lat, double lon) {
        return String.format(java.util.Locale.ROOT, "%.5f, %.5f", lat, lon);
    }
    private static String firstNonEmpty(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
    private static String clean(String value) { return value == null ? "" : value; }
}
