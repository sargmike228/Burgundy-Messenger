package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TdLibUsernamesMapperTest {
    @Test public void usesFirstActiveUsernameAsPrimary() throws Exception {
        JSONObject user = userWithNames(new JSONArray().put("primary_name").put("secondary_name"),
                new JSONArray().put("disabled_name"), "disabled_name");
        assertEquals("primary_name", TdLibUsernamesMapper.primaryUsername(user));
    }

    @Test public void neverUsesDisabledEditableUsername() throws Exception {
        JSONObject user = userWithNames(new JSONArray(), new JSONArray().put("disabled_name"),
                "disabled_name").put("username", "legacy_name");
        assertEquals("", TdLibUsernamesMapper.primaryUsername(user));
    }

    @Test public void supportsLegacyCachedUserPayloads() throws Exception {
        JSONObject user = new JSONObject().put("username", "legacy_name");
        assertEquals("legacy_name", TdLibUsernamesMapper.primaryUsername(user));
    }

    @Test public void stripsAtAndRejectsMalformedUsernames() throws Exception {
        assertEquals("valid_name", TdLibUsernamesMapper.primaryUsername(
                userWithNames(new JSONArray().put("@valid_name"), new JSONArray(), "")));
        assertEquals("", TdLibUsernamesMapper.primaryUsername(
                userWithNames(new JSONArray().put("not valid"), new JSONArray(), "")));
    }

    @Test public void nullUserProducesEmptyUsername() {
        assertEquals("", TdLibUsernamesMapper.primaryUsername(null));
    }

    @Test public void acceptsServerProvidedShortActiveUsername() throws Exception {
        assertEquals("abcd", TdLibUsernamesMapper.primaryUsername(
                userWithNames(new JSONArray().put("abcd"), new JSONArray(), "")));
    }

    private static JSONObject userWithNames(JSONArray active, JSONArray disabled, String editable)
            throws Exception {
        JSONObject names = new JSONObject().put("active_usernames", active)
                .put("disabled_usernames", disabled).put("editable_username", editable);
        return new JSONObject().put("usernames", names);
    }
}
