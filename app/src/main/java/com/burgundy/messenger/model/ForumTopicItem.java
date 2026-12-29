package com.burgundy.messenger.model;

/** Server-authoritative summary of one TDLib forum topic. */
public final class ForumTopicItem {
    public final long id;
    public final String name;
    public final boolean isClosed;
    public final boolean isGeneral;
    public final boolean isHidden;
    public final long creationDate;
    public final long order;
    public final long lastMessageDate;
    public final int unreadCount;
    public final boolean isPinned;
    public final String draftText;
    public final long draftReplyToMessageId;
    public final long draftDate;

    public ForumTopicItem(long id, String name, boolean isClosed, long lastMessageDate) {
        this(id, name, isClosed, false, false, 0, 0, lastMessageDate,
                0, false, "", 0);
    }

    public ForumTopicItem(long id, String name, boolean isClosed, long lastMessageDate,
                          int unreadCount, boolean isPinned, String draftText,
                          long draftReplyToMessageId) {
        this(id, name, isClosed, false, false, 0, 0, lastMessageDate,
                unreadCount, isPinned, draftText, draftReplyToMessageId);
    }

    public ForumTopicItem(long id, String name, boolean isClosed, boolean isGeneral,
                          boolean isHidden, long creationDate, long order, long lastMessageDate,
                          int unreadCount, boolean isPinned, String draftText,
                          long draftReplyToMessageId) {
        this(id, name, isClosed, isGeneral, isHidden, creationDate, order, lastMessageDate,
                unreadCount, isPinned, draftText, draftReplyToMessageId, 0L);
    }

    public ForumTopicItem(long id, String name, boolean isClosed, boolean isGeneral,
                          boolean isHidden, long creationDate, long order, long lastMessageDate,
                          int unreadCount, boolean isPinned, String draftText,
                          long draftReplyToMessageId, long draftDate) {
        this.id = Math.max(0L, id);
        this.name = name == null ? "" : name;
        this.isClosed = isClosed;
        this.isGeneral = isGeneral;
        this.isHidden = isHidden;
        this.creationDate = Math.max(0L, creationDate);
        this.order = Math.max(0L, order);
        this.lastMessageDate = Math.max(0L, lastMessageDate);
        this.unreadCount = Math.max(0, unreadCount);
        this.isPinned = isPinned;
        this.draftText = draftText == null ? "" : draftText;
        this.draftReplyToMessageId = Math.max(0L, draftReplyToMessageId);
        this.draftDate = Math.max(0L, draftDate);
    }
}
