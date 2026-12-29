package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.*;

public final class MessageSearchResultTest {
    @Test public void holdsValues() {
        MessageSearchResult r = new MessageSearchResult(10L, 20L, 30, "hello");
        assertEquals(10L, r.chatId);
        assertEquals(20L, r.messageId);
        assertEquals(30, r.date);
        assertEquals("hello", r.preview);
    }

    @Test public void nullPreviewBecomesEmpty() {
        MessageSearchResult r = new MessageSearchResult(1L, 2L, 3, null);
        assertEquals("", r.preview);
    }
}
