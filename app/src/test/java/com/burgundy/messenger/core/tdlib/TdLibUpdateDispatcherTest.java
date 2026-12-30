package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public final class TdLibUpdateDispatcherTest {
    @Test public void dispatchesOnlyRegisteredUpdateTypes() throws Exception {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        List<String> types = new ArrayList<>();
        dispatcher.register(update -> types.add(update.optString("@type")),
                "updateNewMessage", "updateChatTitle");

        assertTrue(dispatcher.dispatch(new JSONObject().put("@type", "updateNewMessage")));
        assertTrue(dispatcher.dispatch(new JSONObject().put("@type", "updateChatTitle")));
        assertFalse(dispatcher.dispatch(new JSONObject().put("@type", "updateFutureType")));

        assertEquals(2, types.size());
        assertEquals("updateNewMessage", types.get(0));
        assertEquals("updateChatTitle", types.get(1));
    }

    @Test public void registrationFreezesOnDispatchAndRejectsLaterChanges() throws Exception {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        AtomicInteger count = new AtomicInteger();
        dispatcher.register(update -> count.incrementAndGet(), "updateAuthorizationState");

        assertTrue(dispatcher.dispatch(new JSONObject().put("@type", "updateAuthorizationState")));
        try {
            dispatcher.register(update -> { }, "updateChatTitle");
            fail("registration after dispatch must be rejected");
        } catch (IllegalStateException expected) {
            assertEquals(1, count.get());
        }
    }

    @Test public void duplicateUpdateTypeIsRejected() {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        dispatcher.register(update -> { }, "updateNewMessage");
        try {
            dispatcher.register(update -> { }, "updateNewMessage");
            fail("duplicate update types must be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("updateNewMessage"));
        }
    }

    @Test public void nullUpdateIsIgnored() throws Exception {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        assertFalse(dispatcher.dispatch(null));
    }
}
