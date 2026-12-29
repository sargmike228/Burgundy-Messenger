package com.burgundy.messenger.ui.conversation;

import org.junit.Test;
import static org.junit.Assert.*;

public final class MediaTimestampPolicyTest {
    @Test public void onlySupportsAttachedPlayableMediaOnCurrentMessage() {
        assertTrue(MediaTimestampPolicy.supports("video", 4, true, false, false));
        assertTrue(MediaTimestampPolicy.supports("audio", 4, true, false, false));
        assertTrue(MediaTimestampPolicy.supports("voice_note", 4, true, false, false));
        assertTrue(MediaTimestampPolicy.supports("video_note", 4, true, false, false));
        assertFalse(MediaTimestampPolicy.supports("photo", 4, true, false, false));
        assertFalse(MediaTimestampPolicy.supports("video", 0, true, false, false));
        assertFalse(MediaTimestampPolicy.supports("video", 4, false, false, false));
        assertFalse(MediaTimestampPolicy.supports("video", 4, true, true, false));
        assertFalse(MediaTimestampPolicy.supports("video", 4, true, false, true));
    }

    @Test public void validatesAndConvertsTimestamps() {
        assertEquals(0, MediaTimestampPolicy.startPositionMillis(0, 60));
        assertEquals(125000, MediaTimestampPolicy.startPositionMillis(125, 180));
        assertEquals(-1, MediaTimestampPolicy.startPositionMillis(-1, 180));
        assertEquals(-1, MediaTimestampPolicy.startPositionMillis(180, 180));
        assertEquals(180000, MediaTimestampPolicy.startPositionMillis(180, 0));
        assertEquals(-1, MediaTimestampPolicy.startPositionMillis(Integer.MAX_VALUE, 0));
    }
}
