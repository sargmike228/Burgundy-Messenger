package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Maps the current TDLib forumTopics response without inventing fields absent from the server. */
public final class ForumTopicMapper {
    private static final Comparator<ForumTopicItem> SERVER_ORDER = (left, right) -> {
        int orderComparison = Long.compare(right.order, left.order);
        if (orderComparison != 0) return orderComparison;
        return Long.compare(right.id, left.id);
    };

    private ForumTopicMapper() {}

    public static List<ForumTopicItem> fromResponse(JSONObject response) {
        List<ForumTopicItem> result = new ArrayList<>();
        if (response == null || !"forumTopics".equals(response.optString("@type"))) {
            return result;
        }
        JSONArray topics = response.optJSONArray("topics");
        if (topics == null) return result;
        for (int i = 0; i < topics.length(); i++) {
            JSONObject topic = topics.optJSONObject(i);
            ForumTopicItem mapped = fromTopic(topic);
            if (mapped != null && mapped.id > 0) result.add(mapped);
        }
        sortServerOrder(result);
        return result;
    }

    public static void sortServerOrder(List<ForumTopicItem> topics) {
        if (topics != null) topics.sort(SERVER_ORDER);
    }

    public static ForumTopicItem fromTopic(JSONObject topic) {
        if (topic == null) return null;
        JSONObject info = topic.optJSONObject("info");
        if (info == null) return null;
        long id = info.optLong("forum_topic_id", info.optLong("message_thread_id"));
        if (id <= 0) return null;

        JSONObject lastMessage = topic.optJSONObject("last_message");
        ChatDraft draft = ChatDraftMapper.fromDraft(topic.optJSONObject("draft_message"));
        return new ForumTopicItem(id, info.optString("name"), info.optBoolean("is_closed"),
                info.optBoolean("is_general"), info.optBoolean("is_hidden"),
                info.optLong("creation_date"), topic.optLong("order"),
                lastMessage == null ? 0 : lastMessage.optLong("date"),
                topic.optInt("unread_count"), topic.optBoolean("is_pinned"),
                draft.text, draft.replyToMessageId, draft.date);
    }
}
