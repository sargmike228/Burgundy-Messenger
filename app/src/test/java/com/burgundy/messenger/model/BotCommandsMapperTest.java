package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public final class BotCommandsMapperTest {
    @Test public void readsCommandsAndCustomMenuButtonFromBotInfo() throws Exception {
        JSONObject botInfo = new JSONObject()
                .put("commands", new JSONArray()
                        .put(new JSONObject().put("command", "start").put("description", "Start the bot"))
                        .put(new JSONObject().put("command", "help").put("description", "Show help"))
                        .put(new JSONObject().put("command", "invalid command").put("description", "Ignore")))
                .put("menu_button", new JSONObject().put("@type", "botMenuButton")
                        .put("text", "Open app").put("url", "https://example.test/app"));
        BotCommandsData data = BotCommandsMapper.fromUserFullInfo(42,
                new JSONObject().put("bot_info", botInfo));
        assertEquals(42L, data.botUserId);
        assertEquals(2, data.commands.size());
        assertEquals("/start", data.commands.get(0).inputText());
        assertEquals("Start the bot", data.commands.get(0).description);
        assertTrue(data.hasCustomMenuButton());
        assertEquals("Open app", data.menuButtonText);
        assertEquals("https://example.test/app", data.menuButtonUrl);
    }

    @Test public void absentBotInfoProducesEmptyCommandsWithoutInventingDefaults() {
        BotCommandsData data = BotCommandsMapper.fromUserFullInfo(12, new JSONObject());
        assertEquals(12L, data.botUserId);
        assertTrue(data.commands.isEmpty());
        assertFalse(data.hasCustomMenuButton());
    }

    @Test public void groupCommandsAreQualifiedWithTheCorrectBotUsername() throws Exception {
        JSONObject botCommands = new JSONObject().put("@type", "botCommands")
                .put("bot_user_id", 77)
                .put("commands", new JSONArray()
                        .put(new JSONObject().put("command", "help").put("description", "Help"))
                        .put(new JSONObject().put("command", "status").put("description", "Status")));
        BotCommandsData data = BotCommandsMapper.fromGroupBotCommands(botCommands, "sample_bot");
        assertEquals(77L, data.botUserId);
        assertEquals("/help@sample_bot", data.commands.get(0).inputText());
        assertEquals("/status@sample_bot", data.commands.get(1).inputText());
    }

    @Test public void miniAppMenuButtonIsDetectedOnlyForTheMiniAppConstructor() throws Exception {
        JSONObject miniApp = new JSONObject().put("bot_info", new JSONObject()
                .put("menu_button", new JSONObject().put("@type", "botMenuButton")
                        .put("text", "Open").put("url", "https://example.test")));
        BotCommandsData webAppData = BotCommandsMapper.fromUserFullInfo(5, miniApp);
        assertTrue(webAppData.hasCustomMenuButton());

        JSONObject commands = new JSONObject().put("bot_info", new JSONObject()
                .put("menu_button", new JSONObject().put("@type", "botMenuButtonCommands")
                        .put("url", "https://should-not-be-used.test")));
        BotCommandsData commandData = BotCommandsMapper.fromUserFullInfo(5, commands);
        assertFalse(commandData.hasCustomMenuButton());
        assertEquals("", commandData.menuButtonUrl);

        JSONObject malformedWebApp = new JSONObject().put("bot_info", new JSONObject()
                .put("menu_button", new JSONObject().put("@type", "botMenuButton")
                        .put("text", "Open")));
        assertTrue(BotCommandsMapper.fromUserFullInfo(5, malformedWebApp).hasCustomMenuButton());
    }

    @Test public void groupCommandFilterSupportsPartialBotUsername() {
        java.util.List<BotCommandsData.Command> commands = java.util.Arrays.asList(
                new BotCommandsData.Command("help", "A", "sample_alpha"),
                new BotCommandsData.Command("help", "B", "sample_beta"),
                new BotCommandsData.Command("hello", "C", "other_bot"));
        assertEquals(2, BotCommandFilter.filter(commands, "/help", 5).size());
        assertEquals(1, BotCommandFilter.filter(commands, "/help@sample_b", 5).size());
        assertEquals("/help@sample_beta",
                BotCommandFilter.filter(commands, "/help@sample_b", 5).get(0).inputText());
        assertTrue(BotCommandFilter.filter(commands, "/help@unknown", 5).isEmpty());
        assertTrue(BotCommandFilter.filter(commands, "hello", 5).isEmpty());
    }

    @Test public void validatesCommandNamesAndLength() {
        assertTrue(BotCommandsMapper.isValidCommand("start"));
        assertTrue(BotCommandsMapper.isValidCommand("help_2"));
        assertFalse(BotCommandsMapper.isValidCommand("Start"));
        assertFalse(BotCommandsMapper.isValidCommand("/start"));
        assertFalse(BotCommandsMapper.isValidCommand("bad command"));
        assertFalse(BotCommandsMapper.isValidCommand("a".repeat(33)));
    }

    @Test public void acceptsServerSuppliedShortActiveUsernameForRouting() {
        BotCommandsData.Command command = new BotCommandsData.Command("start", "", "abcde");
        assertEquals("/start@abcde", command.inputText());
    }
}
