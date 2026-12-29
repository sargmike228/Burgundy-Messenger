package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class ChatDraftResolverTest {
    @Test public void serverDraftWinsWhenThereIsNoLocalSnapshot() {
        ChatDraft server = new ChatDraft("server", 12, 100);
        ChatDraft resolved = ChatDraftResolver.resolve(server, false, "", 0, 0);
        assertEquals("server", resolved.text);
        assertEquals(12L, resolved.replyToMessageId);
    }

    @Test public void newerLocalEditWinsOverDelayedServerSnapshot() {
        ChatDraft server = new ChatDraft("old server", 7, 100);
        ChatDraft resolved = ChatDraftResolver.resolve(server, true, "new local", 9, 100_501);
        assertEquals("new local", resolved.text);
        assertEquals(9L, resolved.replyToMessageId);
    }

    @Test public void newerServerDraftWinsOverStaleLocalSnapshot() {
        ChatDraft server = new ChatDraft("new server", 21, 200);
        ChatDraft resolved = ChatDraftResolver.resolve(server, true, "old local", 3, 199_999);
        assertEquals("new server", resolved.text);
        assertEquals(21L, resolved.replyToMessageId);
    }

    @Test public void newerLocalClearBeatsStaleNonEmptyServerDraft() {
        ChatDraft server = new ChatDraft("stale server text", 44, 500);
        ChatDraft resolved = ChatDraftResolver.resolve(server, true, "", 0, 500_001);
        assertEquals("", resolved.text);
        assertEquals(0L, resolved.replyToMessageId);
    }

    @Test public void localFallbackIsUsedWhenServerHasNoText() {
        ChatDraft resolved = ChatDraftResolver.resolve(ChatDraft.empty(), true, "offline draft", 15, 0);
        assertEquals("offline draft", resolved.text);
        assertEquals(15L, resolved.replyToMessageId);
    }
}
