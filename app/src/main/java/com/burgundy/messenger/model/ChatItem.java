package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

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
    /** TDLib position.order for the active chat list; larger values are earlier. */
    public final long positionOrder;
    /** Folder identifiers for which TDLib reports a chat-list position. */
    public final List<Integer> folderIds;
    public final Map<Integer, Long> folderPositionOrders;
    /** Current online member count from TDLib; zero means unknown or unavailable. */
    public final int onlineMemberCount;
    public final boolean hasScheduledMessages;
    /** True when the chat was explicitly marked unread in TDLib. */
    public final boolean markedAsUnread;
    /** TDLib small chat-photo file identifier, or 0 when no photo is available. */
    public final int avatarFileId;
    /** Text of the server-synchronized TDLib draft, if present. */
    public final String draftText;
    /** Message identifier replied to by the server-synchronized draft, or 0. */
    public final long draftReplyToMessageId;
    /** Unix timestamp of the server-synchronized draft, in seconds. */
    public final long draftDate;

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, 0L, Collections.emptyList());
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, Collections.emptyList(), Collections.emptyMap());
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, Collections.emptyMap(), 0, false);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, folderPositionOrders, 0, false);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders, int onlineMemberCount,
                    boolean hasScheduledMessages) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, folderPositionOrders,
                onlineMemberCount, hasScheduledMessages, false);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders, int onlineMemberCount,
                    boolean hasScheduledMessages, boolean markedAsUnread) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, folderPositionOrders,
                onlineMemberCount, hasScheduledMessages, markedAsUnread, 0);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders, int onlineMemberCount,
                    boolean hasScheduledMessages, boolean markedAsUnread, int avatarFileId) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, folderPositionOrders,
                onlineMemberCount, hasScheduledMessages, markedAsUnread, avatarFileId, "", 0);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders, int onlineMemberCount,
                    boolean hasScheduledMessages, boolean markedAsUnread, int avatarFileId,
                    String draftText, long draftReplyToMessageId) {
        this(id, title, preview, time, unread, lastMessageDate, group, channel, userId,
                archived, pinned, positionOrder, folderIds, folderPositionOrders, onlineMemberCount,
                hasScheduledMessages, markedAsUnread, avatarFileId, draftText, draftReplyToMessageId, 0);
    }

    public ChatItem(long id, String title, String preview, String time, int unread,
                    long lastMessageDate, boolean group, boolean channel, long userId,
                    boolean archived, boolean pinned, long positionOrder, List<Integer> folderIds,
                    Map<Integer, Long> folderPositionOrders, int onlineMemberCount,
                    boolean hasScheduledMessages, boolean markedAsUnread, int avatarFileId,
                    String draftText, long draftReplyToMessageId, long draftDate) {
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
        this.positionOrder = positionOrder;
        this.folderIds = Collections.unmodifiableList(new ArrayList<>(folderIds == null
                ? Collections.emptyList() : folderIds));
        this.folderPositionOrders = Collections.unmodifiableMap(new LinkedHashMap<>(folderPositionOrders == null
                ? Collections.emptyMap() : folderPositionOrders));
        this.onlineMemberCount = Math.max(0, onlineMemberCount);
        this.hasScheduledMessages = hasScheduledMessages;
        this.markedAsUnread = markedAsUnread;
        this.avatarFileId = Math.max(0, avatarFileId);
        this.draftText = draftText == null ? "" : draftText;
        this.draftReplyToMessageId = Math.max(0L, draftReplyToMessageId);
        this.draftDate = Math.max(0L, draftDate);
    }

    public long positionOrderForFolder(int folderId) {
        return folderPositionOrders.getOrDefault(folderId, 0L);
    }
}
