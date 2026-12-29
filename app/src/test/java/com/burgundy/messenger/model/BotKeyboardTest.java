package com.burgundy.messenger.model;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class BotKeyboardTest {
    @Test public void rowsRemainTwoDimensionalAndKeepPositions() {
        List<List<BotKeyboard.Button>> rows = new ArrayList<>();
        rows.add(Arrays.asList(
                new BotKeyboard.Button("One", "inlineKeyboardButtonTypeCallback", "a", "", "",
                        "buttonStylePrimary", false, 0, 0, 0),
                new BotKeyboard.Button("Two", "inlineKeyboardButtonTypeUrl", "", "https://example.com", "",
                        "", false, 0, 0, 1)));
        rows.add(Arrays.asList(
                new BotKeyboard.Button("Three", "inlineKeyboardButtonTypeCallback", "c", "", "",
                        "", false, 0, 1, 0)));

        BotKeyboard keyboard = new BotKeyboard(BotKeyboard.Kind.INLINE, "replyMarkupInlineKeyboard",
                rows, "", false, false, false, false, false, false, 42);

        assertEquals(2, keyboard.rows.size());
        assertEquals(2, keyboard.rows.get(0).size());
        assertEquals(1, keyboard.rows.get(1).size());
        assertEquals(1, keyboard.rows.get(1).get(0).row);
        assertEquals(0, keyboard.rows.get(1).get(0).column);
        assertEquals("a", keyboard.rows.get(0).get(0).payload);
        assertTrue(keyboard.hasButtons());
    }

    @Test public void keyboardRowsAreImmutableSnapshots() {
        List<BotKeyboard.Button> sourceRow = new ArrayList<>();
        sourceRow.add(new BotKeyboard.Button("A", "keyboardButtonTypeText", "", "", "",
                "", false, 0, 0, 0));
        List<List<BotKeyboard.Button>> source = new ArrayList<>();
        source.add(sourceRow);
        BotKeyboard keyboard = new BotKeyboard(BotKeyboard.Kind.REPLY, "replyMarkupShowKeyboard",
                source, "Choose", true, true, false, true, false, false, 9);
        sourceRow.clear();
        source.clear();

        assertEquals(1, keyboard.rows.size());
        assertEquals(1, keyboard.rows.get(0).size());
        assertEquals("Choose", keyboard.inputFieldPlaceholder);
        assertTrue(keyboard.persistent);
        assertTrue(keyboard.resize);
        assertTrue(keyboard.personal);
    }

    @Test public void inlineJsonKeepsRowsCallbackPayloadAndSwitchTarget() throws Exception {
        org.json.JSONObject markup = new org.json.JSONObject(
                "{\"@type\":\"replyMarkupInlineKeyboard\",\"rows\":[" +
                "[{\"text\":\"Confirm\",\"type\":{\"@type\":\"inlineKeyboardButtonTypeCallback\",\"data\":\"Y2FsbGJhY2s=\"}}]," +
                "[{\"text\":\"Search here\",\"type\":{\"@type\":\"inlineKeyboardButtonTypeSwitchInline\",\"query\":\"cats\",\"in_current_chat\":true}}]]}");
        BotKeyboard keyboard = BotKeyboard.fromMarkup(markup, 101);

        assertEquals(BotKeyboard.Kind.INLINE, keyboard.kind);
        assertEquals(2, keyboard.rows.size());
        assertEquals("Y2FsbGJhY2s=", keyboard.rows.get(0).get(0).payload);
        BotKeyboard.Button switchButton = keyboard.rows.get(1).get(0);
        assertTrue(switchButton.isSwitchInline());
        assertTrue(switchButton.isSwitchInlineCurrentChat());
        assertEquals("cats", switchButton.query);
        assertEquals(101, keyboard.sourceMessageId);
    }

    @Test public void replyKeyboardJsonPreservesBehaviorFlags() throws Exception {
        org.json.JSONObject markup = new org.json.JSONObject(
                "{\"@type\":\"replyMarkupShowKeyboard\",\"is_persistent\":true," +
                "\"resize_keyboard\":true,\"one_time\":false,\"is_personal\":true," +
                "\"input_field_placeholder\":\"Choose an action\",\"rows\":[" +
                "[{\"text\":\"Open\",\"type\":{\"@type\":\"keyboardButtonTypeText\"}}]]}");
        BotKeyboard keyboard = BotKeyboard.fromMarkup(markup, 55);

        assertEquals(BotKeyboard.Kind.REPLY, keyboard.kind);
        assertEquals(1, keyboard.rows.size());
        assertTrue(keyboard.persistent);
        assertTrue(keyboard.resize);
        assertTrue(keyboard.personal);
        assertEquals("Choose an action", keyboard.inputFieldPlaceholder);
        assertTrue(keyboard.rows.get(0).get(0).isTextReply());
    }

    @Test public void forceReplyAndRemoveMarkupAreDistinct() throws Exception {
        BotKeyboard force = BotKeyboard.fromMarkup(new org.json.JSONObject(
                "{\"@type\":\"replyMarkupForceReply\",\"input_field_placeholder\":\"Reply\"}"), 8);
        BotKeyboard remove = BotKeyboard.fromMarkup(new org.json.JSONObject(
                "{\"@type\":\"replyMarkupRemoveKeyboard\"}"), 9);

        assertEquals(BotKeyboard.Kind.FORCE_REPLY, force.kind);
        assertTrue(force.forceReply);
        assertEquals(BotKeyboard.Kind.REMOVE, remove.kind);
    }

    @Test public void emptyKeyboardIsSafeFallback() {
        BotKeyboard keyboard = BotKeyboard.empty();
        assertEquals(BotKeyboard.Kind.NONE, keyboard.kind);
        assertFalse(keyboard.hasButtons());
        assertTrue(keyboard.rows.isEmpty());
    }
    @Test public void requestPollRestrictionFlagsArePreserved() throws Exception {
        org.json.JSONObject markup = new org.json.JSONObject(
                "{\"@type\":\"replyMarkupShowKeyboard\",\"rows\":[[" +
                "{\"text\":\"Create quiz\",\"type\":{\"@type\":\"keyboardButtonTypeRequestPoll\",\"force_quiz\":true}}]]}");
        BotKeyboard keyboard = BotKeyboard.fromMarkup(markup, 77);
        BotKeyboard.Button button = keyboard.rows.get(0).get(0);
        assertTrue(button.forceQuizPoll);
        assertFalse(button.forceRegularPoll);
    }

}
