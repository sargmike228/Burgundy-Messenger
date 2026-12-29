package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.*;

public final class SpoilerStateStoreTest {
    @Test public void startsHidden() {
        SpoilerStateStore store = new SpoilerStateStore();
        assertFalse(store.isRevealed(1L, 2L));
    }

    @Test public void revealPersists() {
        SpoilerStateStore store = new SpoilerStateStore();
        store.reveal(10L, 20L);
        assertTrue(store.isRevealed(10L, 20L));
        assertFalse(store.isRevealed(10L, 21L));
    }

    @Test public void clearRemoves() {
        SpoilerStateStore store = new SpoilerStateStore();
        store.reveal(1L, 1L);
        store.clear(1L, 1L);
        assertFalse(store.isRevealed(1L, 1L));
    }
}
