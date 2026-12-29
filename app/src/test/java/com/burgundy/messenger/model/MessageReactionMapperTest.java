package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.*;

public class MessageReactionMapperTest {
    @Test public void keepsOrderDeduplicatesAndExcludesPremiumAndCustomEmoji() throws Exception {
        JSONObject response = new JSONObject("{\"@type\":\"availableReactions\"," +
                "\"top_reactions\":[" +
                "{\"type\":{\"@type\":\"reactionTypeEmoji\",\"emoji\":\"👍\"}}," +
                "{\"type\":{\"@type\":\"reactionTypeEmoji\",\"emoji\":\"❤️\"}}," +
                "{\"needs_premium\":true,\"type\":{\"@type\":\"reactionTypeEmoji\",\"emoji\":\"🔥\"}}," +
                "{\"type\":{\"@type\":\"reactionTypeCustomEmoji\",\"custom_emoji_id\":\"42\"}}]," +
                "\"recent_reactions\":[{\"type\":{\"@type\":\"reactionTypeEmoji\",\"emoji\":\"👍\"}}]," +
                "\"popular_reactions\":[{\"type\":{\"@type\":\"reactionTypeEmoji\",\"emoji\":\"😂\"}}]}");
        assertEquals(Arrays.asList("👍", "❤️", "😂"), MessageReactionMapper.availableEmoji(response));
    }

    @Test public void rejectsUnknownOrUnavailableResponse() throws Exception {
        assertEquals(Collections.emptyList(), MessageReactionMapper.availableEmoji(
                new JSONObject("{\"@type\":\"error\",\"code\":400}")));
        assertEquals(Collections.emptyList(), MessageReactionMapper.availableEmoji(
                new JSONObject("{\"@type\":\"availableReactions\",\"unavailability_reason\":{\"@type\":\"reactionUnavailabilityReasonUserBlocked\"}}")));
    }
}
