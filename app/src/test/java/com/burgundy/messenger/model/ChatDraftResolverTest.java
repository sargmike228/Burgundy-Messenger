package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.*;

public final class ChatDraftResolverTest {
    @Test public void prefersNewerDraft() {
        ChatDraft a = new ChatDraft("old", 100L);
        ChatDraft b = new ChatDraft("new", 200L);
        ChatDraft resolved = ChatDraftResolver.resolve(a, b);
        assertEquals("new", resolved.text);
        assertEquals(200L, resolved.date);
    }

    @Test public void keepsExistingWhenOtherNull() {
        ChatDraft a = new ChatDraft("keep", 50L);
        assertSame(a, ChatDraftResolver.resolve(a, null));
        assertSame(a, ChatDraftResolver.resolve(null, a));
    }

    @Test public void bothNull() {
        assertNull(ChatDraftResolver.resolve(null, null));
    }
}
