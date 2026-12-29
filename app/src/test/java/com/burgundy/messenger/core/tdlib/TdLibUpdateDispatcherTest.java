package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public final class TdLibUpdateDispatcherTest {
    @Test public void dispatchesToRegisteredListeners() throws Exception {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        List<String> types = new ArrayList<>();
        dispatcher.addListener(update -> types.add(update.optString("@type")));
        dispatcher.dispatch(new JSONObject().put("@type", "updateNewMessage"));
        dispatcher.dispatch(new JSONObject().put("@type", "updateChatTitle"));
        assertEquals(2, types.size());
        assertEquals("updateNewMessage", types.get(0));
        assertEquals("updateChatTitle", types.get(1));
    }

    @Test public void removeListenerStopsDelivery() throws Exception {
        TdLibUpdateDispatcher dispatcher = new TdLibUpdateDispatcher();
        AtomicInteger count = new AtomicInteger();
        TdLibUpdateDispatcher.Listener listener = update -> count.incrementAndGet();
        dispatcher.addListener(listener);
        dispatcher.dispatch(new JSONObject().put("@type", "updateAuthorizationState"));
        dispatcher.removeListener(listener);
        dispatcher.dispatch(new JSONObject().put("@type", "updateAuthorizationState"));
        assertEquals(1, count.get());
    }
}
