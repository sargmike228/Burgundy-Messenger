package com.burgundy.messenger.core.tdlib;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MessageSearchRequestPolicyTest {
    @Test public void allowsOnlyVisibleRequestWithMatchingGenerationAndQuery() {
        assertTrue(MessageSearchRequestPolicy.isCurrentRequest(true, 7, 7,
                "design", "design"));
        assertFalse(MessageSearchRequestPolicy.isCurrentRequest(false, 7, 7,
                "design", "design"));
        assertFalse(MessageSearchRequestPolicy.isCurrentRequest(true, 8, 7,
                "design", "design"));
        assertFalse(MessageSearchRequestPolicy.isCurrentRequest(true, 7, 7,
                "design", "design systems"));
        assertFalse(MessageSearchRequestPolicy.isCurrentRequest(true, 7, 7,
                null, "design"));
    }
}
