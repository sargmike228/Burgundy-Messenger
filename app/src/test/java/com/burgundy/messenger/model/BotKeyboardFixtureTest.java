package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

/** Regression tests backed by JSON-shaped TDLib fixtures. */
public final class BotKeyboardFixtureTest {
    private JSONObject fixture(String name) throws Exception {
        String resource = "tdlib/bot-keyboards/" + name;
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
            assertNotNull("Missing fixture: " + resource, input);
            return new JSONObject(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private BotKeyboard inline(String name) throws Exception {
        return BotKeyboard.fromMarkup(fixture(name), 700);
    }

    @Test public void inlineRowsSupportOneTwoAndThreeButtons() throws Exception {
        assertEquals(1, inline("inline_one_button.json").rows.get(0).size());
        assertEquals(2, inline("inline_two_buttons.json").rows.get(0).size());
        assertEquals(3, inline("inline_three_buttons.json").rows.get(0).size());
    }

    @Test public void inlineKeyboardPreservesEveryRowAndColumn() throws Exception {
        BotKeyboard keyboard = inline("inline_multiple_rows.json");
        assertEquals(3, keyboard.rows.size());
        assertEquals(2, keyboard.rows.get(0).size());
        assertEquals(1, keyboard.rows.get(1).size());
        assertEquals(2, keyboard.rows.get(2).size());
        assertEquals(1, keyboard.rows.get(2).get(1).column);
    }

    @Test public void callbackAndUrlButtonTypesKeepPayloads() throws Exception {
        BotKeyboard.Button callback = inline("callback_button.json").rows.get(0).get(0);
        assertTrue(callback.isCallback());
        assertEquals("Y2FsbGJhY2s=", callback.payload);

        BotKeyboard.Button url = inline("url_button.json").rows.get(0).get(0);
        assertTrue(url.isUrl());
        assertEquals("https://example.com/path", url.url);
    }

    @Test public void webAppAndSwitchInlineRemainDistinctTypes() throws Exception {
        BotKeyboard.Button webApp = inline("web_app_button.json").rows.get(0).get(0);
        assertTrue(webApp.isWebApp());
        assertFalse(webApp.isUrl());

        BotKeyboard.Button switchInline = inline("switch_inline_button.json").rows.get(0).get(0);
        assertTrue(switchInline.isSwitchInline());
        assertTrue(switchInline.isSwitchInlineCurrentChat());
        assertEquals("cats", switchInline.query);
    }

    @Test public void replyKeyboardFlagsAndTextButtonsAreRetained() throws Exception {
        BotKeyboard keyboard = BotKeyboard.fromMarkup(fixture("reply_keyboard.json"), 701);
        assertEquals(BotKeyboard.Kind.REPLY, keyboard.kind);
        assertEquals(2, keyboard.rows.size());
        assertTrue(keyboard.rows.get(1).get(0).isTextReply());
        assertEquals("Choose an action", keyboard.inputFieldPlaceholder);

        assertTrue(BotKeyboard.fromMarkup(fixture("persistent_keyboard.json"), 702).persistent);
        assertTrue(BotKeyboard.fromMarkup(fixture("one_time_keyboard.json"), 703).oneTime);
        assertTrue(BotKeyboard.fromMarkup(fixture("resize_keyboard.json"), 704).resize);
    }

    @Test public void forceReplyAndRemoveKeyboardAreNotInlineMarkup() throws Exception {
        BotKeyboard force = BotKeyboard.fromMarkup(fixture("force_reply.json"), 705);
        BotKeyboard remove = BotKeyboard.fromMarkup(fixture("remove_keyboard.json"), 706);
        assertEquals(BotKeyboard.Kind.FORCE_REPLY, force.kind);
        assertTrue(force.forceReply);
        assertTrue(force.selective);
        assertEquals("Write your answer", force.inputFieldPlaceholder);
        assertEquals(BotKeyboard.Kind.REMOVE, remove.kind);
    }

    @Test public void editedKeyboardRemainsAttachedToOriginalMessageId() throws Exception {
        JSONObject update = fixture("edit_keyboard_after_send.json");
        BotKeyboard keyboard = BotKeyboard.fromMarkup(update.optJSONObject("reply_markup"),
                update.optLong("message_id"));
        assertEquals(731, keyboard.sourceMessageId);
        assertEquals("Updated button", keyboard.rows.get(0).get(0).text);
    }

    @Test public void callbackAlertAndUrlAnswersHaveDifferentSemantics() throws Exception {
        JSONObject alert = fixture("callback_alert_answer.json");
        assertEquals("callbackQueryAnswer", alert.optString("@type"));
        assertTrue(alert.optBoolean("show_alert"));
        assertEquals("Action completed", alert.optString("text"));

        JSONObject url = fixture("callback_url_answer.json");
        assertFalse(url.optBoolean("show_alert"));
        assertTrue(url.optString("url").startsWith("https://"));
    }
}
