package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ChatDraftMapperTest {
    @Test public void mapsTextAndSameChatReplyTarget() throws Exception {
        JSONObject reply = new JSONObject()
                .put("@type", "inputMessageReplyToMessage")
                .put("message_id", 42);
        JSONObject inputText = new JSONObject()
                .put("@type", "inputMessageText")
                .put("text", new JSONObject().put("@type", "formattedText").put("text", "Draft text"));
        JSONObject draft = new JSONObject()
                .put("reply_to", reply)
                .put("date", 1234)
                .put("input_message_text", inputText);
        ChatDraft mapped = ChatDraftMapper.fromChat(new JSONObject().put("draft_message", draft));

        assertEquals("Draft text", mapped.text);
        assertEquals(42L, mapped.replyToMessageId);
        assertEquals(1234L, mapped.date);
    }

    @Test public void returnsEmptyDraftWhenServerClearedIt() throws Exception {
        ChatDraft mapped = ChatDraftMapper.fromChat(new JSONObject().put("draft_message", JSONObject.NULL));
        assertEquals("", mapped.text);
        assertEquals(0L, mapped.replyToMessageId);
    }

    @Test public void ignoresNonTextDraftContentSafely() throws Exception {
        JSONObject draft = new JSONObject().put("input_message_text",
                new JSONObject().put("@type", "inputMessageVoiceNote"));
        ChatDraft mapped = ChatDraftMapper.fromChat(new JSONObject().put("draft_message", draft));
        assertEquals("", mapped.text);
    }

    @Test public void ignoresUnsupportedReplyTargetButKeepsText() throws Exception {
        JSONObject draft = new JSONObject()
                .put("reply_to", new JSONObject().put("@type", "inputMessageReplyToStory"))
                .put("input_message_text", new JSONObject().put("@type", "inputMessageText")
                        .put("text", new JSONObject().put("text", "Text")));
        ChatDraft mapped = ChatDraftMapper.fromChat(new JSONObject().put("draft_message", draft));
        assertEquals("Text", mapped.text);
        assertEquals(0L, mapped.replyToMessageId);
    }
}
