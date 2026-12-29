package com.burgundy.messenger.ui.conversation;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import com.burgundy.messenger.model.MessageItem;

import org.junit.Rule;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class ConversationViewModelTest {
    @Rule public final InstantTaskExecutorRule instantExecutorRule = new InstantTaskExecutorRule();

    private static MessageItem message(long id, long date, String text) {
        return new MessageItem(id, date, text, "", false, "messageText", 0, "", 0);
    }

    @Test public void mergesMessagesByStableIdAndChronologicalOrder() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7);
        ConversationViewModel.State state = viewModel.mergeLatest(7, Arrays.asList(
                message(3, 300, "third"), message(1, 100, "first"), message(2, 200, "second")));
        assertEquals(3, state.messages.size());
        assertEquals(1L, state.messages.get(0).id);
        assertEquals(2L, state.messages.get(1).id);
        assertEquals(3L, state.messages.get(2).id);
    }

    @Test public void mergeReplacesDuplicateWithoutGrowingList() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7);
        viewModel.mergeLatest(7, Collections.singletonList(message(1, 100, "old")));
        ConversationViewModel.State state = viewModel.mergeLatest(7, Collections.singletonList(message(1, 100, "new")));
        assertEquals(1, state.messages.size());
        assertEquals("new", state.messages.get(0).text);
    }

    @Test public void staleChatEventsAreIgnored() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(9);
        ConversationViewModel.State state = viewModel.mergeLatest(7, Collections.singletonList(message(1, 1, "stale")));
        assertEquals(9L, state.chatId);
        assertTrue(state.messages.isEmpty());
    }

    @Test public void updateExistingDoesNotInsertOutsideLoadedWindow() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7);
        ConversationViewModel.State state = viewModel.updateExisting(7, message(1, 1, "not loaded"));
        assertTrue(state.messages.isEmpty());
    }

    @Test public void preservesMessagesWhenReopeningSameChat() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7);
        viewModel.mergeLatest(7, Collections.singletonList(message(1, 1, "loaded")));
        ConversationViewModel.State state = viewModel.openChat(7);
        assertEquals(1, state.messages.size());
    }

    @Test public void storesScrollAnchorAndLoadingStateWithoutChangingMessages() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7);
        viewModel.mergeLatest(7, Collections.singletonList(message(1, 1, "loaded")));
        viewModel.setLoadingOlder(7, true);
        ConversationViewModel.State state = viewModel.saveScrollAnchor(7, 4, -18);
        assertTrue(state.loadingOlder);
        assertEquals(4, state.scrollPosition);
        assertEquals(-18, state.scrollOffset);
        assertEquals(1, state.messages.size());
    }
    @Test public void openingAnotherForumTopicResetsOnlyItsMessageWindow() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7, 11);
        MessageItem topicMessage = message(101, 100, "topic 11");
        topicMessage.forumTopicId = 11;
        viewModel.mergeLatest(7, Collections.singletonList(topicMessage));
        assertEquals(1, viewModel.snapshot().messages.size());

        ConversationViewModel.State changed = viewModel.openChat(7, 22);
        assertEquals(22, changed.forumTopicId);
        assertTrue(changed.messages.isEmpty());
    }

    @Test public void messagesFromOtherTopicsAreNeverMergedIntoCurrentTopic() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7, 22);
        MessageItem matching = message(1, 100, "current");
        matching.forumTopicId = 22;
        MessageItem foreign = message(2, 200, "other topic");
        foreign.forumTopicId = 11;

        ConversationViewModel.State state = viewModel.mergeLatest(7,
                Arrays.asList(foreign, matching));
        assertEquals(1, state.messages.size());
        assertEquals(1L, state.messages.get(0).id);
    }

    @Test public void aggregateChatHistoryAcceptsMessagesFromAnyForumTopic() {
        ConversationViewModel viewModel = new ConversationViewModel();
        viewModel.openChat(7, 0);
        MessageItem topicA = message(1, 100, "topic A");
        topicA.forumTopicId = 11;
        MessageItem topicB = message(2, 200, "topic B");
        topicB.forumTopicId = 22;
        ConversationViewModel.State state = viewModel.mergeLatest(7,
                Arrays.asList(topicA, topicB));
        assertEquals(2, state.messages.size());
    }

}
