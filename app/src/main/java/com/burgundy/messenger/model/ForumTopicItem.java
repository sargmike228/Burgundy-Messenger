package com.burgundy.messenger.model;

public final class ForumTopicItem {
    public final long id;
    public final String name;
    public final boolean isClosed;
    public final long lastMessageDate;

    public ForumTopicItem(long id, String name, boolean isClosed, long lastMessageDate) {
        this.id = id;
        this.name = name == null ? "" : name;
        this.isClosed = isClosed;
        this.lastMessageDate = lastMessageDate;
    }
}
