package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.*;

public final class SpoilerStateStoreTest {
    @Test public void togglesSpecificSpoilerByUtf16Range() {
        SpoilerStateStore store = new SpoilerStateStore();
        assertFalse(store.isRevealed(10, 20, 0, 4, 6));
        assertTrue(store.toggle(10, 20, 0, 4, 6));
        assertTrue(store.isRevealed(10, 20, 0, 4, 6));
        assertFalse(store.toggle(10, 20, 0, 4, 6));
        assertFalse(store.isRevealed(10, 20, 0, 4, 6));
    }

    @Test public void switchingChatClearsPreviousReveals() {
        SpoilerStateStore store = new SpoilerStateStore();
        store.toggle(10, 20, 0, 4, 6);
        store.switchChat(11);
        assertFalse(store.isRevealed(11, 20, 0, 4, 6));
        assertEquals(0, store.size());
    }

    @Test public void differentEntitiesInSameMessageAreIndependent() {
        SpoilerStateStore store = new SpoilerStateStore();
        store.toggle(10, 20, 0, 4, 6);
        assertTrue(store.isRevealed(10, 20, 0, 4, 6));
        assertFalse(store.isRevealed(10, 20, 1, 15, 5));
    }

    @Test public void removeMessageClearsItsSpoilersOnly() {
        SpoilerStateStore store = new SpoilerStateStore();
        store.toggle(10, 20, 0, 4, 6);
        store.toggle(10, 21, 0, 4, 6);
        store.removeMessage(10, 20);
        assertFalse(store.isRevealed(10, 20, 0, 4, 6));
        assertTrue(store.isRevealed(10, 21, 0, 4, 6));
    }

    @Test public void revealedStateIsBounded() {
        SpoilerStateStore store = new SpoilerStateStore();
        for (int i = 0; i < 600; i++) store.toggle(10, i + 1, 0, 0, 1);
        assertEquals(512, store.size());
        assertFalse(store.isRevealed(10, 1, 0, 0, 1));
        assertTrue(store.isRevealed(10, 600, 0, 0, 1));
    }
}
