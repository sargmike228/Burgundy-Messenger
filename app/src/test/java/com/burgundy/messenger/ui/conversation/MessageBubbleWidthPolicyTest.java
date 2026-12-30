package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class MessageBubbleWidthPolicyTest {
    @Test public void serviceMessagesKeepWrapContentAndMediaUsesMaximumWidth() {
        assertEquals(-2, MessageBubbleWidthPolicy.width(true, false, 340, 120, 76, 26));
        assertEquals(340, MessageBubbleWidthPolicy.width(false, true, 340, 120, 76, 26));
    }

    @Test public void textBubblesUseContentWidthWithExistingMinimumAndMaximum() {
        assertEquals(76, MessageBubbleWidthPolicy.width(false, false, 340, 38, 76, 26));
        assertEquals(126, MessageBubbleWidthPolicy.width(false, false, 340, 100, 76, 26));
        assertEquals(340, MessageBubbleWidthPolicy.width(false, false, 340, 400, 76, 26));
    }
}
