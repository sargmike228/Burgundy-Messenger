package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class ChatFolderItemTest {
    @Test public void parsesServerFolderInfoAndFullFolderSeparately() throws Exception {
        JSONObject name = new JSONObject()
                .put("@type", "chatFolderName")
                .put("text", new JSONObject().put("@type", "formattedText")
                        .put("text", "Friends").put("entities", new JSONArray()));
        JSONObject info = new JSONObject().put("@type", "chatFolderInfo")
                .put("id", 17).put("name", name)
                .put("icon", new JSONObject().put("@type", "chatFolderIcon").put("name", "Favorite"))
                .put("color_id", 2).put("is_shareable", false);
        ChatFolderItem summary = ChatFolderItem.fromTdlib(info, false);
        assertEquals(17, summary.id);
        assertEquals("Friends", summary.name);
        assertEquals("Favorite", summary.iconName);
        assertFalse(summary.fullDetailsLoaded);

        JSONObject full = new JSONObject().put("@type", "chatFolder")
                .put("name", name).put("icon", info.optJSONObject("icon"))
                .put("color_id", 2).put("is_shareable", false)
                .put("pinned_chat_ids", new JSONArray().put(3))
                .put("included_chat_ids", new JSONArray().put(3).put(4))
                .put("excluded_chat_ids", new JSONArray().put(5))
                .put("exclude_muted", true).put("exclude_read", false)
                .put("exclude_archived", true).put("include_contacts", true)
                .put("include_non_contacts", false).put("include_bots", false)
                .put("include_groups", true).put("include_channels", false);
        ChatFolderItem details = ChatFolderItem.fromTdlib(full, true, 17);
        assertEquals(17, details.id);
        assertEquals(Arrays.asList(3L, 4L), details.includedChatIds);
        assertEquals(Arrays.asList(5L), details.excludedChatIds);
        assertTrue(details.excludeMuted);
        assertTrue(details.includeContacts);
        assertTrue(details.fullDetailsLoaded);
    }

    @Test public void editingFolderPreservesFlagsAndExcludedChats() throws Exception {
        ChatFolderItem previous = new ChatFolderItem(9, "Old", "Favorite", 3, true,
                Arrays.asList(10L), Arrays.asList(11L), Arrays.asList(12L),
                true, true, false, true, false, true, true, false, true);
        JSONObject edited = ChatFolderItem.toTdlibFolder("New", Arrays.asList(21L), previous);
        assertEquals("New", edited.getJSONObject("name").getJSONObject("text").optString("text"));
        assertEquals("Favorite", edited.getJSONObject("icon").optString("name"));
        assertEquals(3, edited.optInt("color_id"));
        assertTrue(edited.optBoolean("is_shareable"));
        assertEquals(10, edited.getJSONArray("pinned_chat_ids").optLong(0));
        assertEquals(12, edited.getJSONArray("excluded_chat_ids").optLong(0));
        assertTrue(edited.optBoolean("exclude_muted"));
        assertTrue(edited.optBoolean("exclude_read"));
        assertTrue(edited.optBoolean("include_contacts"));
        assertTrue(edited.optBoolean("include_bots"));
        assertTrue(edited.optBoolean("include_groups"));
        assertFalse(edited.optBoolean("include_channels"));
    }

    @Test public void createsValidTdlibFolderObjectAndValidatesName() throws Exception {
        JSONObject folder = ChatFolderItem.toTdlibFolder("Work", Arrays.asList(12L, 13L),
                Arrays.asList(14L));
        assertEquals("chatFolder", folder.optString("@type"));
        JSONObject formatted = folder.getJSONObject("name").getJSONObject("text");
        assertEquals("Work", formatted.optString("text"));
        assertEquals(2, folder.getJSONArray("included_chat_ids").length());
        assertEquals(14, folder.getJSONArray("excluded_chat_ids").optLong(0));
        assertTrue(folder.optBoolean("exclude_archived"));

        try {
            ChatFolderItem.toTdlibFolder("Folder name too long", null, (List<Long>) null);
            fail("Expected a validation exception");
        } catch (IllegalArgumentException expected) {
            assertTrue(expected.getMessage().contains("12"));
        }
    }
}
