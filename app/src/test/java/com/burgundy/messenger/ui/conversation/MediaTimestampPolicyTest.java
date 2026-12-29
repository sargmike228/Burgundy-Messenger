package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.*;

public final class MediaTimestampPolicyTest {
    @Test public void formatsSeconds() {
        assertEquals("0:05", MediaTimestampPolicy.format(5));
        assertEquals("1:00", MediaTimestampPolicy.format(60));
        assertEquals("1:05", MediaTimestampPolicy.format(65));
        assertEquals("10:00", MediaTimestampPolicy.format(600));
    }

    @Test public void zeroAndNegative() {
        assertEquals("0:00", MediaTimestampPolicy.format(0));
        assertEquals("0:00", MediaTimestampPolicy.format(-1));
    }
}
