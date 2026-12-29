package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

/** Maps the active primary username from TDLib's modern usernames object. */
public final class TdLibUsernamesMapper {
    private TdLibUsernamesMapper() {}

    /**
     * Returns only an active username suitable for displaying or addressing a user.
     * TDLib stores active usernames in order; the first is the primary one.
     * The legacy string field is read only for compatibility with older cached payloads.
     */
    public static String primaryUsername(JSONObject user) {
        if (user == null) return "";
        JSONObject usernames = user.optJSONObject("usernames");
        if (usernames != null) {
            JSONArray active = usernames.optJSONArray("active_usernames");
            if (active != null) {
                for (int i = 0; i < active.length(); i++) {
                    String value = normalize(active.optString(i, ""));
                    if (!value.isEmpty()) return value;
                }
            }
            // Do not fall back to editable_username: TDLib allows it to be disabled.
            return "";
        }
        return normalize(user.optString("username", ""));
    }

    private static String normalize(String value) {
        String candidate = value == null ? "" : value.trim().replaceFirst("^@", "");
        return candidate.matches("[A-Za-z0-9_]{1,32}") ? candidate : "";
    }
}
