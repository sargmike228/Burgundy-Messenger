package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class StoryItemTest {
    @Test
    public void storyMetadataIsPreserved() {
        StoryItem story = new StoryItem(12, 1700000000L, "Подпись",
                "storyContentPhoto", 44);
        assertEquals(12, story.id);
        assertEquals(1700000000L, story.date);
        assertEquals("Подпись", story.caption);
        assertTrue(story.contentType.contains("Photo"));
        assertEquals(44, story.fileId);
    }

    @Test
    public void nullOptionalFieldsAreNormalized() {
        StoryItem story = new StoryItem(1, 0, null, null, 0);
        assertEquals("", story.caption);
        assertEquals("", story.contentType);
    }
}
