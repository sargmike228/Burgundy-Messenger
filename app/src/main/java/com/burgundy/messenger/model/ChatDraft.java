package com.burgundy.messenger.model;

/** A text draft restored from the authoritative TDLib chat object. */
public final class ChatDraft {
    public final String text;
    public final long replyToMessageId;
    public final long date;

    public ChatDraft(String text, long replyToMessageId, long date) {
        this.text = text == null ? "" : text;
        this.replyToMessageId = Math.max(0L, replyToMessageId);
        this.date = Math.max(0L, date);
    }

    public static ChatDraft empty() { return new ChatDraft("", 0, 0); }
}
