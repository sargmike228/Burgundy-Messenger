package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class MessageDeliveryMarkPolicyTest {
    @Test public void mapsSendingAndFailedStatesToExistingMarkers() {
        assertEquals("  ◌", MessageDeliveryMarkPolicy.marker(true, "sending"));
        assertEquals("  !", MessageDeliveryMarkPolicy.marker(true, "failed"));
        assertEquals("  !", MessageDeliveryMarkPolicy.marker(true, "failed_retryable"));
    }

    @Test public void distinguishesReadSentAndIncomingMessages() {
        assertEquals("  ✓✓", MessageDeliveryMarkPolicy.marker(true, "read"));
        assertEquals("  ✓", MessageDeliveryMarkPolicy.marker(true, "sent"));
        assertEquals("", MessageDeliveryMarkPolicy.marker(false, ""));
        assertEquals("", MessageDeliveryMarkPolicy.marker(false, null));
    }
}
