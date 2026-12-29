package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable snapshot of a Telegram chat folder. */
public final class ChatFolderItem {
    public final int id;
    public final String name;
    public final String iconName;
    public final int colorId;
    public final boolean shareable;
    public final List<Long> pinnedChatIds;
    public final List<Long> includedChatIds;
    public final List<Long> excludedChatIds;
    public final boolean excludeMuted;
    public final boolean excludeRead;
    public final boolean excludeArchived;
    public final boolean includeContacts;
    public final boolean includeNonContacts;
    public final boolean includeBots;
    public final boolean includeGroups;
    public final boolean includeChannels;
    public final boolean fullDetailsLoaded;

    public ChatFolderItem(int id, String name, String iconName, int colorId, boolean shareable,
                          List<Long> pinnedChatIds, List<Long> includedChatIds,
                          List<Long> excludedChatIds, boolean excludeMuted, boolean excludeRead,
                          boolean excludeArchived, boolean includeContacts, boolean includeNonContacts,
                          boolean includeBots, boolean includeGroups, boolean includeChannels,
                          boolean fullDetailsLoaded) {
        this.id = id;
        this.name = name == null ? "Папка" : name;
        this.iconName = iconName == null ? "Custom" : iconName;
        this.colorId = colorId;
        this.shareable = shareable;
        this.pinnedChatIds = immutable(pinnedChatIds);
        this.includedChatIds = immutable(includedChatIds);
        this.excludedChatIds = immutable(excludedChatIds);
        this.excludeMuted = excludeMuted;
        this.excludeRead = excludeRead;
        this.excludeArchived = excludeArchived;
        this.includeContacts = includeContacts;
        this.includeNonContacts = includeNonContacts;
        this.includeBots = includeBots;
        this.includeGroups = includeGroups;
        this.includeChannels = includeChannels;
        this.fullDetailsLoaded = fullDetailsLoaded;
    }

    private static List<Long> immutable(List<Long> values) {
        return Collections.unmodifiableList(new ArrayList<>(values == null
                ? Collections.emptyList() : values));
    }

    public static ChatFolderItem fromTdlib(JSONObject object, boolean fullDetails) {
        return fromTdlib(object, fullDetails, 0);
    }

    public static ChatFolderItem fromTdlib(JSONObject object, boolean fullDetails, int fallbackId) {
        if (object == null) return null;
        JSONObject folderName = object.optJSONObject("name");
        JSONObject formatted = folderName == null ? null : folderName.optJSONObject("text");
        String name = formatted == null ? "" : formatted.optString("text");
        JSONObject icon = object.optJSONObject("icon");
        List<Long> pinned = readLongs(object.optJSONArray("pinned_chat_ids"));
        List<Long> included = readLongs(object.optJSONArray("included_chat_ids"));
        List<Long> excluded = readLongs(object.optJSONArray("excluded_chat_ids"));
        return new ChatFolderItem(object.optInt("id", fallbackId), name,
                icon == null ? "Custom" : icon.optString("name", "Custom"),
                object.optInt("color_id", -1), object.optBoolean("is_shareable"),
                pinned, included, excluded,
                object.optBoolean("exclude_muted"), object.optBoolean("exclude_read"),
                object.optBoolean("exclude_archived"), object.optBoolean("include_contacts"),
                object.optBoolean("include_non_contacts"), object.optBoolean("include_bots"),
                object.optBoolean("include_groups"), object.optBoolean("include_channels"),
                fullDetails);
    }

    public static JSONObject toTdlibFolder(String name, List<Long> includedChatIds,
                                           List<Long> excludedChatIds) throws Exception {
        return toTdlibFolder(name, includedChatIds, excludedChatIds, null);
    }

    /** Builds a new folder or edits one while preserving fields not explicitly changed by the UI. */
    public static JSONObject toTdlibFolder(String name, List<Long> includedChatIds,
                                           ChatFolderItem previous) throws Exception {
        return toTdlibFolder(name, includedChatIds,
                previous == null ? Collections.emptyList() : previous.excludedChatIds, previous);
    }

    private static JSONObject toTdlibFolder(String name, List<Long> includedChatIds,
                                             List<Long> excludedChatIds,
                                             ChatFolderItem previous) throws Exception {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > 12
                || normalized.contains("\n") || normalized.contains("\r")) {
            throw new IllegalArgumentException("Название папки должно содержать от 1 до 12 символов");
        }
        JSONObject entities = new JSONObject().put("@type", "formattedText")
                .put("text", normalized).put("entities", new JSONArray());
        JSONObject folderName = new JSONObject().put("@type", "chatFolderName")
                .put("text", entities).put("animate_custom_emoji", false);
        String iconName = previous == null ? "Custom" : previous.iconName;
        return new JSONObject().put("@type", "chatFolder")
                .put("name", folderName)
                .put("icon", new JSONObject().put("@type", "chatFolderIcon").put("name", iconName))
                .put("color_id", previous == null ? -1 : previous.colorId)
                .put("is_shareable", previous != null && previous.shareable)
                .put("pinned_chat_ids", toJsonArray(previous == null
                        ? Collections.emptyList() : previous.pinnedChatIds))
                .put("included_chat_ids", toJsonArray(includedChatIds))
                .put("excluded_chat_ids", toJsonArray(excludedChatIds))
                .put("exclude_muted", previous != null && previous.excludeMuted)
                .put("exclude_read", previous != null && previous.excludeRead)
                .put("exclude_archived", previous == null || previous.excludeArchived)
                .put("include_contacts", previous != null && previous.includeContacts)
                .put("include_non_contacts", previous != null && previous.includeNonContacts)
                .put("include_bots", previous != null && previous.includeBots)
                .put("include_groups", previous != null && previous.includeGroups)
                .put("include_channels", previous != null && previous.includeChannels);
    }

    private static JSONArray toJsonArray(List<Long> ids) {
        JSONArray values = new JSONArray();
        if (ids != null) for (Long id : ids) if (id != null && id > 0) values.put(id);
        return values;
    }

    private static List<Long> readLongs(JSONArray values) {
        List<Long> result = new ArrayList<>();
        if (values != null) for (int i = 0; i < values.length(); i++) {
            long value = values.optLong(i);
            if (value > 0) result.add(value);
        }
        return result;
    }
}
