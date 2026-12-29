package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Maps TDLib formattedText entities without changing their UTF-16 offsets or option IDs. */
public final class TextEntityMapper {
    private TextEntityMapper() {}

    public static List<TextEntity> fromMessageContent(JSONObject content) {
        JSONObject formatted = content == null ? null : content.optJSONObject("text");
        if (formatted == null && content != null) formatted = content.optJSONObject("caption");
        return fromFormattedText(formatted);
    }

    public static List<TextEntity> fromFormattedText(JSONObject formatted) {
        JSONArray values = formatted == null ? null : formatted.optJSONArray("entities");
        if (values == null || values.length() == 0) return Collections.emptyList();
        List<TextEntity> entities = new ArrayList<>(values.length());
        for (int i = 0; i < values.length(); i++) {
            JSONObject entity = values.optJSONObject(i);
            JSONObject type = entity == null ? null : entity.optJSONObject("type");
            if (entity == null || type == null) continue;
            int offset = entity.optInt("offset", -1);
            int length = entity.optInt("length", 0);
            if (offset < 0 || length <= 0) continue;
            String typeName = type.optString("@type", "");
            if (typeName.isEmpty()) continue;
            entities.add(new TextEntity(offset, length, typeName, argumentFor(type, typeName)));
        }
        return entities.isEmpty() ? Collections.emptyList()
                : Collections.unmodifiableList(entities);
    }


    /** TDLib entity offsets are UTF-16 code-unit offsets. Do not clamp or shift them. */
    public static boolean isValidRange(String text, TextEntity entity) {
        if (text == null || entity == null || entity.offset < 0 || entity.length <= 0
                || entity.offset > text.length() - entity.length) return false;
        int start = entity.offset;
        int end = start + entity.length;
        return !splitsSurrogatePair(text, start) && !splitsSurrogatePair(text, end);
    }

    private static boolean splitsSurrogatePair(String text, int boundary) {
        return boundary > 0 && boundary < text.length()
                && Character.isHighSurrogate(text.charAt(boundary - 1))
                && Character.isLowSurrogate(text.charAt(boundary));
    }

    private static String argumentFor(JSONObject type, String typeName) {
        switch (typeName) {
            case "textEntityTypeTextUrl":
                return type.optString("url", "");
            case "textEntityTypeMentionName":
                return stringValue(type, "user_id");
            case "textEntityTypeCustomEmoji":
                return stringValue(type, "custom_emoji_id");
            case "textEntityTypePreCode":
                return type.optString("language", "");
            case "textEntityTypeMediaTimestamp":
                return stringValue(type, "media_timestamp");
            case "textEntityTypeDateTime":
                return stringValue(type, "unix_time");
            default:
                return "";
        }
    }

    private static String stringValue(JSONObject object, String key) {
        Object value = object == null ? null : object.opt(key);
        return value == null || value == JSONObject.NULL ? "" : String.valueOf(value);
    }
}
