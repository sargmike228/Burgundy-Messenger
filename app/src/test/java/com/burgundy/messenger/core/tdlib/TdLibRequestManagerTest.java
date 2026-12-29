package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class TdLibRequestManagerTest {
    @Test public void correlatesResponseByExtraAndRemovesCallback() throws Exception {
        List<String> sent = Collections.synchronizedList(new ArrayList<>());
        TdLibRequestManager manager = new TdLibRequestManager((clientId, json) -> sent.add(json), null);
        try {
            AtomicReference<JSONObject> received = new AtomicReference<>();
            String extra = manager.send(7, "getMe", new JSONObject().put("test", true), received::set);

            assertNotNull(extra);
            assertEquals(1, manager.pendingCount());
            JSONObject request = new JSONObject(sent.get(0));
            assertEquals("getMe", request.optString("@type"));
            assertEquals(extra, request.optString("@extra"));
            assertTrue(request.optBoolean("test"));

            JSONObject response = new JSONObject()
                    .put("@type", "user")
                    .put("@extra", extra)
                    .put("id", 123);
            assertTrue(manager.onResponse(response));
            assertEquals(123, received.get().optLong("id"));
            assertEquals(0, manager.pendingCount());
            assertFalse(manager.onResponse(response));
        } finally {
            manager.close();
        }
    }

    @Test public void expiresCallbackAndReportsTimeout() throws Exception {
        CountDownLatch completed = new CountDownLatch(1);
        AtomicReference<JSONObject> callbackResult = new AtomicReference<>();
        AtomicReference<String> errorMessage = new AtomicReference<>();
        TdLibRequestManager manager = new TdLibRequestManager((clientId, json) -> { },
                (function, message, cause) -> errorMessage.set(message), 1);
        try {
            manager.send(3, "getChats", new JSONObject(), result -> {
                callbackResult.set(result);
                completed.countDown();
            });

            assertTrue(completed.await(2, TimeUnit.SECONDS));
            assertEquals("error", callbackResult.get().optString("@type"));
            assertEquals(408, callbackResult.get().optInt("code"));
            assertEquals("Request timed out", errorMessage.get());
            assertEquals(0, manager.pendingCount());
        } finally {
            manager.close();
        }
    }

    @Test public void rejectsUnavailableClientAndStillCompletesCallback() {
        AtomicReference<JSONObject> callbackResult = new AtomicReference<>();
        AtomicInteger errors = new AtomicInteger();
        TdLibRequestManager manager = new TdLibRequestManager((clientId, json) -> fail("must not send"),
                (function, message, cause) -> errors.incrementAndGet());
        try {
            String extra = manager.send(-1, "sendMessage", new JSONObject(), callbackResult::set);
            assertNull(extra);
            assertEquals("error", callbackResult.get().optString("@type"));
            assertEquals(503, callbackResult.get().optInt("code"));
            assertEquals(1, errors.get());
            assertEquals(0, manager.pendingCount());
        } finally {
            manager.close();
        }
    }
}
