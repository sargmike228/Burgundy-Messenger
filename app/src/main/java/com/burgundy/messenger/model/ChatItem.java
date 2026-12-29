package com.burgundy.messenger.model;

public final class ChatItem {
    public final long id;
    public final String title;
    public final String preview;
    public final String time;
    public final int unread;
    public ChatItem(long id, String title, String preview, String time, int unread) {
        this.id = id; this.title = title; this.preview = preview; this.time = time; this.unread = unread;
    }
}
