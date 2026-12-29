package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class ForumTopicItemTest {
    @Test
    public void forumTopicMetadataIsPreserved() {
        ForumTopicItem topic = new ForumTopicItem(7, "Обсуждение", false, 1700000000L);
        assertEquals(7, topic.id);
        assertEquals("Обсуждение", topic.name);
        assertTrue(!topic.isClosed);
        assertEquals(1700000000L, topic.lastMessageDate);
    }

    @Test
    public void nullNameIsNormalized() {
        ForumTopicItem topic = new ForumTopicItem(1, null, true, 0);
        assertEquals("", topic.name);
        assertTrue(topic.isClosed);
    }
}
