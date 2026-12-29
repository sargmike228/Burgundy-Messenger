package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public final class MessageReactionMapperTest {
    @Test public void mapsEmojiReaction() throws Exception {
        JSONObject reaction = new JSONObject()
                .put("@type", "messageReaction")
                .put("type", new JSONObject().put("@type", "reactionTypeEmoji").put("emoji", "👍"))
                .put("total_count", 5)
                .put("is_chosen", true);
        List<?> list = MessageReactionMapper.fromJsonArray(new JSONArray().put(reaction));
        assertEquals(1, list.size());
    }

    @Test public void emptyArray() {
        assertTrue(MessageReactionMapper.fromJsonArray(new JSONArray()).isEmpty());
        assertTrue(MessageReactionMapper.fromJsonArray(null).isEmpty());
    }
}
