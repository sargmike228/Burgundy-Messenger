package com.burgundy.messenger.model;

/** A sender who voted in a non-anonymous Telegram poll. */
public final class PollVoterItem {
    public final long senderId;
    public final String displayName;
    public final boolean chatSender;
    public final long votedAtSeconds;

    public PollVoterItem(long senderId, String displayName, boolean chatSender, long votedAtSeconds) {
        this.senderId = senderId;
        this.displayName = displayName == null || displayName.trim().isEmpty()
                ? (chatSender ? "Чат" : "Пользователь") : displayName.trim();
        this.chatSender = chatSender;
        this.votedAtSeconds = Math.max(0, votedAtSeconds);
    }
}
