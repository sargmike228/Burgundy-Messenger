package com.burgundy.messenger.data.repository;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.burgundy.messenger.ui.conversation.ConversationViewModel;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class MessageRepositoryDispatchTest {
    @Rule public final InstantTaskExecutorRule instantExecutorRule = new InstantTaskExecutorRule();

    private static final class RecordingRepository implements MessageRepository {
        final List<String> calls = new ArrayList<>();
        @Override public void openChat(long chatId, int topicId, long fromMessageId) {
            calls.add("open:" + chatId + ":" + topicId + ":" + fromMessageId);
        }
        @Override public void closeChat(long chatId, int topicId) {
            calls.add("close:" + chatId + ":" + topicId);
        }
        @Override public void loadOlderMessages(long chatId, int topicId, long fromMessageId) {
            calls.add("older:" + chatId + ":" + topicId + ":" + fromMessageId);
        }
        @Override public void sendText(long chatId, int topicId, String text, long replyToMessageId) {
            calls.add("send:" + chatId + ":" + topicId + ":" + text + ":" + replyToMessageId);
        }
        @Override public void sendScheduledText(long chatId, int topicId, String text,
                                                long replyToMessageId, long sendDate) {
            calls.add("schedule:" + chatId + ":" + topicId + ":" + text + ":" + replyToMessageId + ":" + sendDate);
        }
        @Override public void updateDraft(long chatId, int topicId, String text, long replyToMessageId) {
            calls.add("draft:" + chatId + ":" + topicId + ":" + text + ":" + replyToMessageId);
        }
        @Override public void clearDraft(long chatId, int topicId) { calls.add("clearDraft:" + chatId + ":" + topicId); }
        @Override public void sendTyping(long chatId, int topicId) { calls.add("typing:" + chatId + ":" + topicId); }
        @Override public void cancelTyping(long chatId, int topicId) { calls.add("cancelTyping:" + chatId + ":" + topicId); }
    }

    @Test public void viewModelDelegatesConversationCommandsWithForumTopicContext() {
        ConversationViewModel viewModel = new ConversationViewModel();
        RecordingRepository repository = new RecordingRepository();
        viewModel.attachRepository(repository);

        viewModel.openChat(5, 42);
        viewModel.openRemoteChat(5, 42, 12);
        viewModel.requestOlderMessages(5, 8);
        viewModel.sendText(5, "hello", 12);
        viewModel.sendScheduledText(5, "later", 0, 1234);
        viewModel.updateDraft(5, "draft", 12);
        viewModel.clearDraft(5);
        viewModel.sendTyping(5);
        viewModel.cancelTyping(5);
        viewModel.closeRemoteChat(5);

        assertEquals(9, repository.calls.size());
        assertEquals("open:5:42:12", repository.calls.get(0));
        assertEquals("older:5:42:8", repository.calls.get(1));
        assertEquals("send:5:42:hello:12", repository.calls.get(2));
        assertEquals("schedule:5:42:later:0:1234", repository.calls.get(3));
        assertEquals("draft:5:42:draft:12", repository.calls.get(4));
        assertEquals("clearDraft:5:42", repository.calls.get(5));
        assertEquals("typing:5:42", repository.calls.get(6));
        assertEquals("cancelTyping:5:42", repository.calls.get(7));
        assertEquals("close:5:42", repository.calls.get(8));
    }

    @Test public void invalidCommandsAreIgnoredBeforeRepository() {
        ConversationViewModel viewModel = new ConversationViewModel();
        RecordingRepository repository = new RecordingRepository();
        viewModel.attachRepository(repository);

        viewModel.openRemoteChat(0, 0);
        viewModel.requestOlderMessages(1, 0);
        viewModel.sendText(1, "  ", 0);
        viewModel.sendScheduledText(1, "later", 0, 0);
        viewModel.sendTyping(0);
        viewModel.cancelTyping(-1);
        viewModel.closeRemoteChat(0);

        assertEquals(0, repository.calls.size());
    }
}
