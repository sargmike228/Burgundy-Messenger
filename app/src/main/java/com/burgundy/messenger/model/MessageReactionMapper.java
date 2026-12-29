package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/** Maps TDLib's AvailableReactions response to addable standard emoji reactions. */
public final class MessageReactionMapper {
    private MessageReactionMapper() {}

    public static List<String> availableEmoji(JSONObject response) {
        if (response == null || !"availableReactions".equals(response.optString("@type"))
                || response.opt("unavailability_reason") instanceof JSONObject) {
            return Collections.emptyList();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        String[] buckets = {"top_reactions", "recent_reactions", "popular_reactions"};
        for (String bucket : buckets) {
            JSONArray values = response.optJSONArray(bucket);
            if (values == null) continue;
            for (int i = 0; i < values.length(); i++) {
                JSONObject available = values.optJSONObject(i);
                if (available == null || available.optBoolean("needs_premium")) continue;
                JSONObject type = available.optJSONObject("type");
                if (type == null || !"reactionTypeEmoji".equals(type.optString("@type"))) continue;
                String emoji = type.optString("emoji", "");
                if (!emoji.isEmpty()) unique.add(emoji);
            }
        }
        return new ArrayList<>(unique);
    }
}
