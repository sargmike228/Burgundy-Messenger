package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.*;

public final class MessageCapabilitiesTest {
    @Test public void defaultsAreFalse() {
        MessageCapabilities c = new MessageCapabilities(false, false, false, false, false, false, false, false);
        assertFalse(c.canBeEdited);
        assertFalse(c.canBeDeleted);
        assertFalse(c.canBeForwarded);
        assertFalse(c.canBeReplied);
        assertFalse(c.canGetViewers);
        assertFalse(c.canGetStatistics);
        assertFalse(c.canReport);
        assertFalse(c.canPin);
    }

    @Test public void allTrue() {
        MessageCapabilities c = new MessageCapabilities(true, true, true, true, true, true, true, true);
        assertTrue(c.canBeEdited);
        assertTrue(c.canBeDeleted);
        assertTrue(c.canBeForwarded);
        assertTrue(c.canBeReplied);
        assertTrue(c.canGetViewers);
        assertTrue(c.canGetStatistics);
        assertTrue(c.canReport);
        assertTrue(c.canPin);
    }
}
