package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public final class TdLibErrorMapperTest {
    @Test public void floodWaitIncludesRetryDelay() throws Exception {
        TdLibErrorMapper.Result result = TdLibErrorMapper.map(new JSONObject()
                .put("code", 420).put("message", "FLOOD_WAIT_37"));
        assertEquals(TdLibErrorMapper.Kind.FLOOD_WAIT, result.kind);
        assertEquals(37, result.retryAfterSeconds);
        assertTrue(result.userMessage.contains("37"));
    }

    @Test public void expectedListEndIsNotShownAsError() throws Exception {
        TdLibErrorMapper.Result result = TdLibErrorMapper.map(new JSONObject()
                .put("code", 404).put("message", "Not Found"));
        assertTrue(result.expected);
        assertEquals(TdLibErrorMapper.Kind.NONE, result.kind);
    }

    @Test public void mapsPermissionAndAuthenticationErrors() throws Exception {
        assertEquals(TdLibErrorMapper.Kind.PERMISSION, TdLibErrorMapper.map(new JSONObject()
                .put("code", 403).put("message", "CHAT_WRITE_FORBIDDEN")).kind);
        assertEquals(TdLibErrorMapper.Kind.AUTHENTICATION, TdLibErrorMapper.map(new JSONObject()
                .put("code", 401).put("message", "AUTH_KEY_UNREGISTERED")).kind);
    }
}
