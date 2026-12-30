package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public final class ForumTopicMapperTest {
    private JSONObject fixture(String name) throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "tdlib/forum-topics/" + name)) {
            assertNotNull("fixture not found: " + name, input);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    @Test public void mapsServerMetadataAndSortsByServerOrder() throws Exception {
        List<ForumTopicItem> topics = ForumTopicMapper.fromResponse(
                fixture("server_order_and_draft.json"));
        assertEquals(2, topics.size());
        assertEquals(9L, topics.get(0).id);
        assertEquals("Обсуждение", topics.get(0).name);
        assertEquals(300L, topics.get(0).order);
        assertEquals(4, topics.get(0).unreadCount);
        assertTrue(topics.get(0).isPinned);
        assertEquals("Черновик темы", topics.get(0).draftText);
        assertEquals(55L, topics.get(0).draftReplyToMessageId);
        assertEquals(1700000200L, topics.get(0).draftDate);

        ForumTopicItem general = topics.get(1);
        assertEquals(1L, general.id);
        assertTrue(general.isGeneral);
        assertTrue(general.isHidden);
        assertTrue(general.isClosed);
        assertEquals(0L, general.lastMessageDate);
    }

    @Test public void mapsLegacyMessageThreadIdWhenForumTopicIdIsAbsent() throws Exception {
        List<ForumTopicItem> topics = ForumTopicMapper.fromResponse(fixture("mixed_topics.json"));
        assertEquals(3, topics.size());
        assertEquals(3L, topics.get(0).id);
        assertEquals(2L, topics.get(1).id);
        assertEquals(1L, topics.get(2).id);
    }

    @Test public void invalidResponseReturnsEmptyList() throws Exception {
        assertTrue(ForumTopicMapper.fromResponse(null).isEmpty());
        assertTrue(ForumTopicMapper.fromResponse(new JSONObject().put("@type", "ok")).isEmpty());
    }

    @Test public void invalidTopicRowsAreSkipped() throws Exception {
        JSONObject response = new JSONObject().put("@type", "forumTopics")
                .put("topics", new org.json.JSONArray().put(JSONObject.NULL)
                        .put(new JSONObject().put("info", new JSONObject().put("forum_topic_id", 0))));
        assertTrue(ForumTopicMapper.fromResponse(response).isEmpty());
    }
}
