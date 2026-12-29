package com.burgundy.messenger.data.repository;

import com.burgundy.messenger.core.TdLibManager;

/** TDLib-backed implementation of the conversation repository contract. */
public final class TdLibMessageRepository implements MessageRepository {
    private final TdLibManager tdLib;

    public TdLibMessageRepository(TdLibManager tdLib) {
        if (tdLib == null) throw new IllegalArgumentException("TdLibManager must not be null");
        this.tdLib = tdLib;
    }

    @Override public void openChat(long chatId, int forumTopicId, long fromMessageId) {
        if (chatId > 0) tdLib.openChat(chatId, Math.max(0, forumTopicId), Math.max(0, fromMessageId));
    }

    @Override public void closeChat(long chatId, int forumTopicId) {
        if (chatId > 0) tdLib.closeChat(chatId, Math.max(0, forumTopicId));
    }

    @Override public void loadOlderMessages(long chatId, int forumTopicId, long fromMessageId) {
        if (chatId > 0 && fromMessageId > 0) {
            tdLib.loadOlderMessages(chatId, Math.max(0, forumTopicId), fromMessageId);
        }
    }

    @Override public void sendText(long chatId, int forumTopicId, String text, long replyToMessageId) {
        if (chatId <= 0 || text == null || text.trim().isEmpty()) return;
        tdLib.sendTextReply(chatId, Math.max(0, forumTopicId), text, Math.max(0, replyToMessageId));
    }

    @Override public void sendScheduledText(long chatId, int forumTopicId, String text,
                                            long replyToMessageId, long sendDate) {
        if (chatId <= 0 || text == null || text.trim().isEmpty() || sendDate <= 0) return;
        tdLib.sendTextScheduled(chatId, Math.max(0, forumTopicId), text,
                Math.max(0, replyToMessageId), sendDate);
    }

    @Override public void updateDraft(long chatId, int forumTopicId, String text, long replyToMessageId) {
        if (chatId > 0) tdLib.setChatDraftMessage(chatId, Math.max(0, forumTopicId), text,
                Math.max(0, replyToMessageId));
    }

    @Override public void clearDraft(long chatId, int forumTopicId) {
        if (chatId > 0) tdLib.clearChatDraftMessage(chatId, Math.max(0, forumTopicId));
    }

    @Override public void sendTyping(long chatId, int forumTopicId) {
        if (chatId > 0) tdLib.sendChatTyping(chatId, Math.max(0, forumTopicId));
    }

    @Override public void cancelTyping(long chatId, int forumTopicId) {
        if (chatId > 0) tdLib.cancelChatTyping(chatId, Math.max(0, forumTopicId));
    }
}
