package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Maps the bot_info object returned inside TDLib userFullInfo. */
public final class BotCommandsMapper {
    private BotCommandsMapper() {}

    public static BotCommandsData fromUserFullInfo(long botUserId, JSONObject userFullInfo) {
        JSONObject botInfo = userFullInfo == null ? null : userFullInfo.optJSONObject("bot_info");
        if (botInfo == null) {
            return new BotCommandsData(botUserId, Collections.emptyList(), "", "", "");
        }
        List<BotCommandsData.Command> commands = parseCommands(
                botInfo.optJSONArray("commands"), "");
        JSONObject menu = botInfo.optJSONObject("menu_button");
        String menuType = menu == null ? "" : menu.optString("@type", "");
        // TDLib botMenuButton is the Mini App variant; Commands/Default must
        // not be treated as an arbitrary URL even if malformed JSON has url.
        boolean webAppButton = "botMenuButton".equals(menuType);
        String menuText = webAppButton ? menu.optString("text", "").trim() : "";
        String menuUrl = webAppButton ? menu.optString("url", "").trim() : "";
        return new BotCommandsData(botUserId, commands, menuType, menuText, menuUrl);
    }

    /** Maps TDLib botCommands from basicGroupFullInfo/supergroupFullInfo. */
    public static BotCommandsData fromGroupBotCommands(JSONObject source, String botUsername) {
        if (source == null) return new BotCommandsData(0, Collections.emptyList(), "", "", "");
        long botUserId = source.optLong("bot_user_id");
        return new BotCommandsData(botUserId,
                parseCommands(source.optJSONArray("commands"), botUsername), "", "", "");
    }

    private static List<BotCommandsData.Command> parseCommands(JSONArray source, String botUsername) {
        List<BotCommandsData.Command> commands = new ArrayList<>();
        if (source == null) return commands;
        for (int i = 0; i < source.length(); i++) {
            JSONObject row = source.optJSONObject(i);
            if (row == null) continue;
            String command = row.optString("command", "").trim();
            if (!isValidCommand(command)) continue;
            String description = row.optString("description", "").trim();
            commands.add(new BotCommandsData.Command(command, description, botUsername));
        }
        return commands;
    }

    public static boolean isValidCommand(String command) {
        if (command == null || command.isEmpty() || command.length() > 32) return false;
        return command.matches("[a-z0-9_]+");
    }
}
