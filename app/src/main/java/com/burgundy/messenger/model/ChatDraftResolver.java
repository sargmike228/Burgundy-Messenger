package com.burgundy.messenger.model;

/**
 * Resolves the text composer state when both TDLib and the local unsent-edit cache have a draft.
 * TDLib draft dates have second precision; the local edit timestamp uses milliseconds so a newer
 * in-progress edit is not overwritten by a delayed server snapshot.
 */
public final class ChatDraftResolver {
    private ChatDraftResolver() {}

    public static ChatDraft resolve(ChatDraft serverDraft, boolean hasLocalDraft, String localText,
                                    long localReplyToMessageId, long localUpdatedAtMillis) {
        ChatDraft server = serverDraft == null ? ChatDraft.empty() : serverDraft;
        if (!hasLocalDraft) return server;

        String local = localText == null ? "" : localText;
        long serverUpdatedAtMillis = server.date > Long.MAX_VALUE / 1000L
                ? Long.MAX_VALUE : server.date * 1000L;
        boolean serverHasText = !server.text.trim().isEmpty();
        boolean localIsNewer = localUpdatedAtMillis > 0
                && localUpdatedAtMillis > serverUpdatedAtMillis;

        // An explicitly stored empty local value is a pending clear and must beat stale server data.
        if (!serverHasText || localIsNewer) {
            return new ChatDraft(local, Math.max(0L, localReplyToMessageId),
                    Math.max(0L, localUpdatedAtMillis / 1000L));
        }
        return server;
    }
}
