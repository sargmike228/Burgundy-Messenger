package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

/** Maps the public JSON representation of TDLib story and storyInfo objects. */
public final class StoryMapper {
    private StoryMapper() {}

    public static StoryItem fromStoryInfo(long posterChatId, JSONObject info, int maxReadStoryId) {
        if (info == null) return null;
        int storyId = info.optInt("story_id", info.optInt("id"));
        if (storyId <= 0) return null;
        return new StoryItem(posterChatId, storyId, info.optLong("date"), "", "storyInfo", 0,
                false, false, false, false, false, false, false,
                false, false, info.optBoolean("is_for_close_friends"), false,
                storyId <= maxReadStoryId, 0, 0, 0, "", "", "");
    }

    public static StoryItem fromStory(JSONObject story) {
        if (story == null || !"story".equals(story.optString("@type"))) return null;
        JSONObject captionObject = story.optJSONObject("caption");
        String caption = captionObject == null ? "" : captionObject.optString("text", "");
        JSONObject content = story.optJSONObject("content");
        String contentType = content == null ? "" : content.optString("@type", "");
        int fileId = extractFileId(content, contentType);
        String localPath = extractLocalPath(content, contentType);
        JSONObject interactions = story.optJSONObject("interaction_info");
        int views = interactions == null ? 0 : interactions.optInt("view_count");
        int reactions = interactions == null ? 0 : interactions.optInt("reaction_count");
        int forwards = interactions == null ? 0 : interactions.optInt("forward_count");
        JSONObject privacy = story.optJSONObject("privacy_settings");
        String privacyType = privacy == null ? "" : privacy.optString("@type", "");
        JSONObject chosen = story.optJSONObject("chosen_reaction_type");
        String reaction = chosen == null ? "" : chosen.optString("emoji", "");
        long posterChatId = story.optLong("poster_chat_id");
        return new StoryItem(posterChatId, story.optInt("id"), story.optLong("date"),
                caption, contentType, fileId,
                story.optBoolean("can_be_deleted"), story.optBoolean("can_be_edited"),
                story.optBoolean("can_be_forwarded"), story.optBoolean("can_be_replied"),
                story.optBoolean("can_set_privacy_settings"), story.optBoolean("can_get_interactions"),
                story.optBoolean("can_toggle_is_posted_to_chat_page"),
                story.optBoolean("is_posted_to_chat_page"),
                story.optBoolean("is_visible_only_for_self"),
                isCloseFriends(privacy), story.optBoolean("has_expired_viewers"),
                false, views, reactions, forwards, privacyType, reaction, localPath);
    }

    public static int extractFileId(JSONObject content, String contentType) {
        if (content == null) return 0;
        if ("storyContentPhoto".equals(contentType)) {
            JSONObject photo = content.optJSONObject("photo");
            JSONArray sizes = photo == null ? null : photo.optJSONArray("sizes");
            if (sizes == null) return 0;
            int selected = 0;
            long selectedSize = -1;
            for (int i = 0; i < sizes.length(); i++) {
                JSONObject size = sizes.optJSONObject(i);
                JSONObject file = size == null ? null : size.optJSONObject("photo");
                if (file == null) continue;
                int id = file.optInt("id");
                if (id <= 0) continue;
                long score = (long) size.optInt("width") * size.optInt("height");
                if (score >= selectedSize) {
                    selected = id;
                    selectedSize = score;
                }
            }
            return selected;
        }
        if ("storyContentVideo".equals(contentType)) {
            JSONObject videoContent = content.optJSONObject("video");
            JSONObject file = videoContent == null ? null : videoContent.optJSONObject("video");
            if (file == null && videoContent != null) file = videoContent.optJSONObject("file");
            if (file == null) file = content.optJSONObject("video");
            return file == null ? 0 : file.optInt("id");
        }
        return 0;
    }


    public static String extractLocalPath(JSONObject content, String contentType) {
        if (content == null) return "";
        JSONObject file = null;
        if ("storyContentPhoto".equals(contentType)) {
            JSONObject photo = content.optJSONObject("photo");
            JSONArray sizes = photo == null ? null : photo.optJSONArray("sizes");
            long best = -1;
            if (sizes != null) for (int i = 0; i < sizes.length(); i++) {
                JSONObject size = sizes.optJSONObject(i);
                JSONObject candidate = size == null ? null : size.optJSONObject("photo");
                if (candidate == null) continue;
                long score = (long) size.optInt("width") * size.optInt("height");
                if (score >= best) {
                    best = score;
                    file = candidate;
                }
            }
        } else if ("storyContentVideo".equals(contentType)) {
            JSONObject videoContent = content.optJSONObject("video");
            file = videoContent == null ? null : videoContent.optJSONObject("video");
            if (file == null && videoContent != null) file = videoContent.optJSONObject("file");
            if (file == null) file = content.optJSONObject("video");
        }
        if (file == null) return "";
        JSONObject local = file.optJSONObject("local");
        return local == null ? "" : local.optString("path", "");
    }

    private static boolean isCloseFriends(JSONObject privacy) {
        if (privacy == null) return false;
        String type = privacy.optString("@type", "");
        return "storyPrivacySettingsCloseFriends".equals(type)
                || "userPrivacySettingRuleAllowCloseFriends".equals(type);
    }
}
