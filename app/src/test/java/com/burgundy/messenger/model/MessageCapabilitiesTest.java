package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class MessageCapabilitiesTest {
    @Test public void readsChecklistPermissionFromServerProperties() throws Exception {
        MessageCapabilities capabilities = MessageCapabilities.fromTdlib(new JSONObject(
                "{\"@type\":\"messageProperties\","
                        + "\"can_be_replied\":true,\"can_be_copied\":true,"
                        + "\"can_be_pinned\":false,\"can_be_saved\":true,"
                        + "\"can_mark_tasks_as_done\":true,\"can_be_edited\":true}"));
        assertTrue(capabilities.canBeReplied);
        assertTrue(capabilities.canBeCopied);
        assertFalse(capabilities.canBePinned);
        assertTrue(capabilities.canBeSaved);
        assertTrue(capabilities.canMarkChecklistTasksAsDone);
        assertTrue(capabilities.canBeEdited);
    }

    @Test public void emptyCapabilitiesDoNotGrantActions() {
        MessageCapabilities capabilities = MessageCapabilities.none();
        assertFalse(capabilities.canMarkChecklistTasksAsDone);
        assertFalse(capabilities.canBeEdited);
        assertFalse(capabilities.canBePinned);
    }
}
