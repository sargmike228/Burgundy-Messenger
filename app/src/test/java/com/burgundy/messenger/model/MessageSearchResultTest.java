package com.burgundy.messenger.model;

import org.junit.Test;
import static org.junit.Assert.*;

public class MessageSearchResultTest {
    @Test public void searchResultKeepsChatAndMessageContext() {
        MessageSearchResult result = new MessageSearchResult(42, 17, "Project team",
                "Check the release notes", "29 дек. · 12:45", "messageText");
        assertEquals(42, result.chatId);
        assertEquals(17, result.messageId);
        assertEquals("Project team", result.chatTitle);
        assertEquals("Check the release notes", result.preview);
        assertNotEquals(-1L, result.stableId());
    }

    @Test public void missingPresentationFieldsUseFallbacks() {
        MessageSearchResult result = new MessageSearchResult(1, 2, "", "  ", null, null);
        assertEquals("Чат", result.chatTitle);
        assertEquals("Сообщение", result.preview);
        assertEquals("", result.dateText);
        assertEquals("", result.contentType);
    }

    @Test public void differentChatMessagePairsProduceDifferentStableIdsForTypicalIds() {
        MessageSearchResult first = new MessageSearchResult(10, 5, "A", "x", "", "messageText");
        MessageSearchResult second = new MessageSearchResult(11, 5, "B", "y", "", "messageText");
        assertNotEquals(first.stableId(), second.stableId());
    }
}
