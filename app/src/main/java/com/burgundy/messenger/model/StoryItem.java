package com.burgundy.messenger.model;

/** Display model for a Telegram story or storyInfo entry. */
public final class StoryItem {
    public final long posterChatId;
    public final int id;
    public final long date;
    public final String caption;
    public final String contentType;
    public final int fileId;
    public final boolean canBeDeleted;
    public final boolean canBeEdited;
    public final boolean canBeForwarded;
    public final boolean canBeReplied;
    public final boolean canSetPrivacySettings;
    public final boolean canGetInteractions;
    public final boolean canToggleIsPostedToChatPage;
    public final boolean isPostedToChatPage;
    public final boolean isVisibleOnlyForSelf;
    public final boolean closeFriends;
    public final boolean hasExpiredViewers;
    public final boolean isRead;
    public final int viewCount;
    public final int reactionCount;
    public final int forwardCount;
    public final String privacyType;
    public final String chosenReactionEmoji;
    public final String localPath;

    public StoryItem(long posterChatId, int id, long date, String caption, String contentType,
                     int fileId, boolean canBeDeleted, boolean canBeEdited,
                     boolean canBeForwarded, boolean canBeReplied,
                     boolean canSetPrivacySettings, boolean canGetInteractions,
                     boolean canToggleIsPostedToChatPage, boolean isPostedToChatPage,
                     boolean isVisibleOnlyForSelf, boolean closeFriends,
                     boolean hasExpiredViewers, boolean isRead, int viewCount,
                     int reactionCount, int forwardCount, String privacyType,
                     String chosenReactionEmoji, String localPath) {
        this.posterChatId = posterChatId;
        this.id = id;
        this.date = date;
        this.caption = safe(caption);
        this.contentType = safe(contentType);
        this.fileId = Math.max(0, fileId);
        this.canBeDeleted = canBeDeleted;
        this.canBeEdited = canBeEdited;
        this.canBeForwarded = canBeForwarded;
        this.canBeReplied = canBeReplied;
        this.canSetPrivacySettings = canSetPrivacySettings;
        this.canGetInteractions = canGetInteractions;
        this.canToggleIsPostedToChatPage = canToggleIsPostedToChatPage;
        this.isPostedToChatPage = isPostedToChatPage;
        this.isVisibleOnlyForSelf = isVisibleOnlyForSelf;
        this.closeFriends = closeFriends;
        this.hasExpiredViewers = hasExpiredViewers;
        this.isRead = isRead;
        this.viewCount = Math.max(0, viewCount);
        this.reactionCount = Math.max(0, reactionCount);
        this.forwardCount = Math.max(0, forwardCount);
        this.privacyType = safe(privacyType);
        this.chosenReactionEmoji = safe(chosenReactionEmoji);
        this.localPath = safe(localPath);
    }

    /** Backward-compatible constructor for callers that only have basic story metadata. */
    public StoryItem(int id, long date, String caption, String contentType, int fileId) {
        this(0L, id, date, caption, contentType, fileId,
                false, false, false, false, false, false, false,
                false, false, false, false, false,
                0, 0, 0, "", "", "");
    }

    private static String safe(String value) { return value == null ? "" : value; }
}
