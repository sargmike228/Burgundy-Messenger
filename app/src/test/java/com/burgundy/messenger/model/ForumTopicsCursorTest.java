package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.*;

public final class ForumTopicsCursorTest {
    @Test public void initialCursorStartsAtFirstPage() {
        ForumTopicsCursor cursor = new ForumTopicsCursor();
        assertEquals(0, cursor.getOffsetDate());
        assertEquals(0L, cursor.getOffsetMessageId());
        assertEquals(0, cursor.getOffsetForumTopicId());
        assertTrue(cursor.hasMore());
    }

    @Test public void advancesUsingAllServerOffsetFields() {
        ForumTopicsCursor cursor = new ForumTopicsCursor();
        assertTrue(cursor.advance(1700000100, 900L, 12, true));
        assertEquals(1700000100, cursor.getOffsetDate());
        assertEquals(900L, cursor.getOffsetMessageId());
        assertEquals(12, cursor.getOffsetForumTopicId());
    }

    @Test public void stopsWhenServerReturnsEmptyNextCursor() {
        ForumTopicsCursor cursor = new ForumTopicsCursor();
        assertTrue(cursor.advance(1700000100, 900L, 12, true));
        assertFalse(cursor.advance(0, 0L, 0, true));
        assertFalse(cursor.hasMore());
    }

    @Test public void stopsWhenCursorDoesNotAdvance() {
        ForumTopicsCursor cursor = new ForumTopicsCursor();
        assertTrue(cursor.advance(1700000100, 900L, 12, true));
        assertFalse(cursor.advance(1700000100, 900L, 12, true));
    }

    @Test public void stopsOnEmptyPageEvenIfServerCursorChanges() {
        ForumTopicsCursor cursor = new ForumTopicsCursor();
        assertFalse(cursor.advance(1700000100, 900L, 12, false));
    }
}
