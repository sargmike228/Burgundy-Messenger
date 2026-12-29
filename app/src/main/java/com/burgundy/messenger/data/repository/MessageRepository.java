package com.burgundy.messenger.data.repository;

/**
 * Conversation data contract. UI and ViewModels depend on this interface rather than
 * calling TDLib directly. A forum topic is identified by its server topic id; zero means
 * the ordinary chat history.
 */
public interface MessageRepository {
    void openChat(long chatId, int forumTopicId, long fromMessageId);
    void closeChat(long chatId, int forumTopicId);
    void loadOlderMessages(long chatId, int forumTopicId, long fromMessageId);
    void sendText(long chatId, int forumTopicId, String text, long replyToMessageId);
    void sendScheduledText(long chatId, int forumTopicId, String text,
                           long replyToMessageId, long sendDate);
    void updateDraft(long chatId, int forumTopicId, String text, long replyToMessageId);
    void clearDraft(long chatId, int forumTopicId);
    void sendTyping(long chatId, int forumTopicId);
    void cancelTyping(long chatId, int forumTopicId);

    default void openChat(long chatId, long fromMessageId) {
        openChat(chatId, 0, fromMessageId);
    }
    default void closeChat(long chatId) { closeChat(chatId, 0); }
    default void loadOlderMessages(long chatId, long fromMessageId) {
        loadOlderMessages(chatId, 0, fromMessageId);
    }
    default void sendText(long chatId, String text, long replyToMessageId) {
        sendText(chatId, 0, text, replyToMessageId);
    }
    default void sendScheduledText(long chatId, String text, long replyToMessageId, long sendDate) {
        sendScheduledText(chatId, 0, text, replyToMessageId, sendDate);
    }
    default void updateDraft(long chatId, String text, long replyToMessageId) {
        updateDraft(chatId, 0, text, replyToMessageId);
    }
    default void clearDraft(long chatId) { clearDraft(chatId, 0); }
    default void sendTyping(long chatId) { sendTyping(chatId, 0); }
    default void cancelTyping(long chatId) { cancelTyping(chatId, 0); }
}
