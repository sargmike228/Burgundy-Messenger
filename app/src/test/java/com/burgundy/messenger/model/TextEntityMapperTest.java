package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public final class TextEntityMapperTest {
    @Test public void mapsUrlMentionCustomEmojiAndKeepsUtf16Ranges() throws Exception {
        JSONObject formatted = new JSONObject().put("text", "A😀 user link")
                .put("entities", new JSONArray()
                        .put(entity(4, 4, new JSONObject().put("@type", "textEntityTypeMentionName")
                                .put("user_id", 9001)))
                        .put(entity(9, 4, new JSONObject().put("@type", "textEntityTypeTextUrl")
                                .put("url", "https://example.test")))
                        .put(entity(0, 1, new JSONObject().put("@type", "textEntityTypeCustomEmoji")
                                .put("custom_emoji_id", 123456789L)))
                        .put(entity(0, 1, new JSONObject().put("@type", "textEntityTypeMediaTimestamp")
                                .put("media_timestamp", 42))));
        List<TextEntity> result = TextEntityMapper.fromFormattedText(formatted);
        assertEquals(4, result.size());
        assertEquals("9001", result.get(0).argument);
        assertEquals("https://example.test", result.get(1).argument);
        assertEquals("123456789", result.get(2).argument);
        assertEquals("42", result.get(3).argument);
        assertEquals(4, result.get(0).offset);
    }

    @Test public void readsCaptionWhenMessageHasNoTextObject() throws Exception {
        JSONObject content = new JSONObject().put("caption", new JSONObject()
                .put("text", "Call +31123456789")
                .put("entities", new JSONArray().put(entity(5, 12,
                        new JSONObject().put("@type", "textEntityTypePhoneNumber")))));
        List<TextEntity> result = TextEntityMapper.fromMessageContent(content);
        assertEquals(1, result.size());
        assertEquals("textEntityTypePhoneNumber", result.get(0).type);
    }

    @Test public void validatesUtf16RangesWithoutSplittingSurrogatePairs() {
        String text = "A😀B";
        TextEntity wholeEmoji = new TextEntity(1, 2, "textEntityTypeBold", "");
        TextEntity firstHalf = new TextEntity(1, 1, "textEntityTypeBold", "");
        TextEntity secondHalf = new TextEntity(2, 1, "textEntityTypeBold", "");
        TextEntity finalLetter = new TextEntity(3, 1, "textEntityTypeBold", "");
        assertTrue(TextEntityMapper.isValidRange(text, wholeEmoji));
        assertFalse(TextEntityMapper.isValidRange(text, firstHalf));
        assertFalse(TextEntityMapper.isValidRange(text, secondHalf));
        assertTrue(TextEntityMapper.isValidRange(text, finalLetter));
        assertFalse(TextEntityMapper.isValidRange(text, new TextEntity(3, 2, "bold", "")));
    }

    @Test public void readsDateTimeAndPreCodeArguments() throws Exception {
        JSONObject formatted = new JSONObject().put("text", "at 12:00\ncode")
                .put("entities", new JSONArray()
                        .put(entity(0, 5, new JSONObject().put("@type", "textEntityTypeDateTime")
                                .put("unix_time", 1790000000L)))
                        .put(entity(9, 4, new JSONObject().put("@type", "textEntityTypePreCode")
                                .put("language", "java"))));
        List<TextEntity> result = TextEntityMapper.fromFormattedText(formatted);
        assertEquals("1790000000", result.get(0).argument);
        assertEquals("java", result.get(1).argument);
    }

    @Test public void ignoresInvalidOrUnknownEntityRows() throws Exception {
        JSONObject formatted = new JSONObject().put("entities", new JSONArray()
                .put(entity(-1, 4, new JSONObject().put("@type", "textEntityTypeBold")))
                .put(entity(0, 0, new JSONObject().put("@type", "textEntityTypeBold")))
                .put(entity(0, 4, new JSONObject().put("@type", "")))
                .put(entity(1, 2, new JSONObject().put("@type", "textEntityTypeSpoiler"))));
        List<TextEntity> result = TextEntityMapper.fromFormattedText(formatted);
        assertEquals(1, result.size());
        assertEquals("textEntityTypeSpoiler", result.get(0).type);
    }

    private static JSONObject entity(int offset, int length, JSONObject type) throws Exception {
        return new JSONObject().put("offset", offset).put("length", length).put("type", type);
    }
}
