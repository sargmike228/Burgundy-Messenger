package com.burgundy.messenger.model;

/** A Telegram call entry obtained from TDLib searchCallMessages. */
public final class CallHistoryItem {
    public final long chatId;
    public final long messageId;
    public final long userId;
    public final String title;
    public final String dateText;
    public final String directionText;
    public final String durationText;
    public final String reasonText;
    public final boolean outgoing;
    public final boolean missed;
    public final boolean video;
    public final boolean groupCall;
    public final int participantCount;

    public CallHistoryItem(long chatId, long messageId, long userId, String title,
                           String dateText, String directionText, String durationText,
                           String reasonText, boolean outgoing, boolean missed, boolean video,
                           boolean groupCall, int participantCount) {
        this.chatId = chatId;
        this.messageId = messageId;
        this.userId = userId;
        this.title = safe(title, "Звонок");
        this.dateText = safe(dateText, "");
        this.directionText = safe(directionText, "Звонок");
        this.durationText = safe(durationText, "");
        this.reasonText = safe(reasonText, "");
        this.outgoing = outgoing;
        this.missed = missed;
        this.video = video;
        this.groupCall = groupCall;
        this.participantCount = Math.max(0, participantCount);
    }

    /** Backward-compatible constructor for private one-to-one call entries. */
    public CallHistoryItem(long chatId, long messageId, long userId, String title,
                           String dateText, String directionText, String durationText,
                           String reasonText, boolean outgoing, boolean missed, boolean video) {
        this(chatId, messageId, userId, title, dateText, directionText, durationText,
                reasonText, outgoing, missed, video, false, 0);
    }

    public long stableId() { return (chatId * 31L) ^ messageId; }

    private static String safe(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }
}
