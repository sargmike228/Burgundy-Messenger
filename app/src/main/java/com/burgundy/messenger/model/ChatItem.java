package com.burgundy.messenger.model;

public final class ChatItem {
    public final long id;
    public final String title;
    public final String preview;
    public final String time;
    public final int unread;
    public final long lastMessageDate;
    public final boolean group;
    public final boolean channel;
    public final long userId;
    public final boolean archived;
    public final boolean pinned;
    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned) {
        this.id = id;
        this.title = title;
        this.preview = preview;
        this.time = time;
        this.unread = unread;
        this.lastMessageDate = lastMessageDate;
        this.group = group;
        this.channel = channel;
        this.userId = userId;
        this.archived = archived;
        this.pinned = pinned;
    }
}
