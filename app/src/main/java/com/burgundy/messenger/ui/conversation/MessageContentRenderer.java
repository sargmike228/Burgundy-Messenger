package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.MessageContentDescriptor;

/**
 * Pure presentation policy for message content. Android Views remain owned by the adapter,
 * while all type/label/action decisions are centralized and unit-testable here.
 */
public final class MessageContentRenderer {
    private MessageContentRenderer() {}

    public static final class Presentation {
        public final boolean showCard;
        public final boolean showBody;
        public final boolean wide;
        public final boolean actionEnabled;
        public final boolean showThumbnail;
        public final boolean showWaveform;
        public final boolean showChecklist;
        public final String title;
        public final String subtitle;
        public final String actionLabel;
        public final String iconKind;

        private Presentation(boolean showCard, boolean showBody, boolean wide, boolean actionEnabled,
                             boolean showThumbnail, boolean showWaveform, boolean showChecklist,
                             String title, String subtitle, String actionLabel, String iconKind) {
            this.showCard = showCard;
            this.showBody = showBody;
            this.wide = wide;
            this.actionEnabled = actionEnabled;
            this.showThumbnail = showThumbnail;
            this.showWaveform = showWaveform;
            this.showChecklist = showChecklist;
            this.title = title;
            this.subtitle = subtitle;
            this.actionLabel = actionLabel;
            this.iconKind = iconKind;
        }
    }

    public static Presentation present(MessageContentDescriptor descriptor, String text,
                                       String downloadProgress, String formattedFileSize) {
        MessageContentDescriptor value = descriptor == null
                ? MessageContentDescriptor.empty() : descriptor;
        boolean showCard = value.isMedia() || value.hasLocation()
                || "location".equals(value.kind) || "contact".equals(value.kind)
                || "venue".equals(value.kind) || "game".equals(value.kind)
                || "invoice".equals(value.kind) || "story".equals(value.kind)
                || "paid_media".equals(value.kind) || "unsupported".equals(value.kind)
                || "rich_message".equals(value.kind)
                || value.expired
                || ("unknown".equals(value.kind) && !value.tdlibType.isEmpty());
        boolean showBody = "service".equals(value.kind)
                || (text != null && !text.isEmpty() && !isGeneratedLabel(text, value));
        String subtitle = value.subtitle;
        if (formattedFileSize != null && !formattedFileSize.isEmpty()) {
            subtitle = subtitle == null || subtitle.isEmpty()
                    ? formattedFileSize : subtitle + " · " + formattedFileSize;
        }
        boolean nonActionable = value.expired || "game".equals(value.kind)
                || "invoice".equals(value.kind) || "story".equals(value.kind)
                || "paid_media".equals(value.kind) || "unsupported".equals(value.kind)
                || "rich_message".equals(value.kind) || "unknown".equals(value.kind)
                || "service".equals(value.kind);
        String action = value.expired ? "Недоступно"
                : nonActionable ? "Пока недоступно" : downloadProgress;
        if (!nonActionable && (action == null || action.isEmpty())) {
            if (value.hasLocation()) action = "На карте";
            else if ("contact".equals(value.kind)) action = "Контакт";
            else if ("voice_note".equals(value.kind) || "audio".equals(value.kind)) action = "Слушать";
            else if ("video".equals(value.kind) || "video_note".equals(value.kind)) action = "Смотреть";
            else if ("document".equals(value.kind)) action = "Скачать";
            else action = value.hasFile() ? "Открыть" : "Подробнее";
        }
        String iconKind;
        if ("location".equals(value.kind) || "venue".equals(value.kind)) iconKind = "location";
        else if ("contact".equals(value.kind)) iconKind = "contact";
        else if ("video".equals(value.kind) || "video_note".equals(value.kind)
                || "animation".equals(value.kind)) iconKind = "play";
        else iconKind = "attachment";
        return new Presentation(showCard, showBody, value.isWideContent(),
                !nonActionable && (downloadProgress == null || downloadProgress.isEmpty()),
                "photo".equals(value.kind) && !value.miniThumbnailBase64.isEmpty(),
                "voice_note".equals(value.kind) && !value.waveformBase64.isEmpty(),
                "checklist".equals(value.kind),
                value.title == null || value.title.isEmpty() ? "Вложение" : value.title,
                subtitle == null ? "" : subtitle, action, iconKind);
    }

    private static boolean isGeneratedLabel(String text, MessageContentDescriptor descriptor) {
        String value = text.trim();
        if (value.isEmpty()) return false;
        if ("animated_emoji".equals(descriptor.kind)) return false;
        if (value.equals(descriptor.title)) return true;
        switch (descriptor.kind) {
            case "photo": return "Фото".equals(value);
            case "video": return "Видео".equals(value);
            case "animation": return "GIF".equals(value);
            case "audio": return "Аудио".equals(value);
            case "voice_note": return "Голосовое сообщение".equals(value);
            case "video_note": return "Видеосообщение".equals(value);
            case "document": return "Файл".equals(value) || "Документ".equals(value);
            case "sticker": return "Стикер".equals(value);
            case "checklist": return "Список задач".equals(value) || value.equals(descriptor.checklistTitle);
            case "service": return value.equals(descriptor.title)
                    || (!descriptor.subtitle.isEmpty() && (value.equals(descriptor.title + "\n" + descriptor.subtitle)
                    || value.equals(descriptor.title + " · " + descriptor.subtitle)));
            case "location": return "Геопозиция".equals(value)
                    || "Трансляция геопозиции".equals(value);
            case "contact":
                return "Контакт".equals(value) || value.equals(descriptor.contactName)
                        || (!descriptor.phoneNumber.isEmpty()
                        && value.equals(descriptor.contactName + " · " + descriptor.phoneNumber));
            case "venue":
                return value.equals(descriptor.title)
                        || (!descriptor.subtitle.isEmpty()
                        && value.equals(descriptor.title + " · " + descriptor.subtitle));
            default: return false;
        }
    }
}
