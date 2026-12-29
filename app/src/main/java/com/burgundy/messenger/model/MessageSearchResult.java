package com.burgundy.messenger.model;

/** A message hit returned by TDLib's global search, with the owning chat context. */
public final class MessageSearchResult {
    public final long chatId;
    public final long messageId;
    public final String chatTitle;
    public final String preview;
    public final String dateText;
    public final String contentType;

    public MessageSearchResult(long chatId, long messageId, String chatTitle,
                               String preview, String dateText, String contentType) {
        this.chatId = chatId;
        this.messageId = messageId;
        this.chatTitle = safe(chatTitle, "Чат");
        this.preview = safe(preview, "Сообщение");
        this.dateText = safe(dateText, "");
        this.contentType = safe(contentType, "");
    }

    public long stableId() {
        long mixed = chatId ^ (messageId + 0x9E3779B97F4A7C15L + (chatId << 6) + (chatId >>> 2));
        return mixed == -1L ? Long.MIN_VALUE : mixed;
    }

    private static String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

}
