package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public final class StickerItemTest {
    @Test
    public void stickerMetadataIsPreserved() {
        StickerItem sticker = new StickerItem(91, "\uD83D\uDE00", 512, 512);
        assertEquals(91, sticker.fileId);
        assertEquals("\uD83D\uDE00", sticker.emoji);
        assertEquals(512, sticker.width);
        assertEquals(512, sticker.height);
    }

    @Test
    public void nullEmojiIsNormalized() {
        StickerItem sticker = new StickerItem(1, null, 0, 0);
        assertEquals("", sticker.emoji);
        assertFalse(sticker.fileId <= 0);
    }
}
