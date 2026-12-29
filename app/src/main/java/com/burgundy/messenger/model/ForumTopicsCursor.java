package com.burgundy.messenger.model;

/** Server-provided offset cursor for TDLib getForumTopics pagination. */
public final class ForumTopicsCursor {
    private int offsetDate;
    private long offsetMessageId;
    private int offsetForumTopicId;
    private boolean hasMore = true;

    public int getOffsetDate() { return offsetDate; }
    public long getOffsetMessageId() { return offsetMessageId; }
    public int getOffsetForumTopicId() { return offsetForumTopicId; }
    public boolean hasMore() { return hasMore; }

    /**
     * Advances to the exact next_offset_* values returned by TDLib.
     * Returns whether another page can safely be requested.
     */
    public boolean advance(int nextDate, long nextMessageId, int nextForumTopicId,
                           boolean pageContainsItems) {
        boolean advanced = nextDate != offsetDate || nextMessageId != offsetMessageId
                || nextForumTopicId != offsetForumTopicId;
        offsetDate = nextDate;
        offsetMessageId = nextMessageId;
        offsetForumTopicId = nextForumTopicId;
        hasMore = pageContainsItems && advanced
                && (nextDate != 0 || nextMessageId != 0 || nextForumTopicId != 0);
        return hasMore;
    }
}
