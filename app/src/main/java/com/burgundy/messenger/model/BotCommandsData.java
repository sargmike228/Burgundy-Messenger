package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Server-provided commands from TDLib user/group full info and optional user menu button. */
public final class BotCommandsData {
    public final long botUserId;
    public final List<Command> commands;
    public final String menuButtonType;
    public final String menuButtonText;
    public final String menuButtonUrl;

    public BotCommandsData(long botUserId, List<Command> commands,
                           String menuButtonText, String menuButtonUrl) {
        this(botUserId, commands, "", menuButtonText, menuButtonUrl);
    }

    public BotCommandsData(long botUserId, List<Command> commands, String menuButtonType,
                           String menuButtonText, String menuButtonUrl) {
        this.botUserId = Math.max(0L, botUserId);
        this.commands = Collections.unmodifiableList(new ArrayList<>(
                commands == null ? Collections.emptyList() : commands));
        this.menuButtonType = safe(menuButtonType);
        this.menuButtonText = safe(menuButtonText);
        this.menuButtonUrl = safe(menuButtonUrl);
    }

    public boolean hasCustomMenuButton() {
        // The constructor itself determines the action. An empty/malformed URL
        // must not silently turn a Mini App button into the commands menu.
        return "botMenuButton".equals(menuButtonType);
    }

    public static final class Command {
        public final String command;
        public final String description;
        public final String botUsername;

        public Command(String command, String description) {
            this(command, description, "");
        }

        public Command(String command, String description, String botUsername) {
            this.command = safe(command);
            this.description = safe(description);
            String normalizedUsername = safe(botUsername).replaceFirst("^@", "");
            this.botUsername = normalizedUsername.matches("[A-Za-z0-9_]{5,32}")
                    ? normalizedUsername : "";
        }

        public String inputText() {
            return "/" + command + (botUsername.isEmpty() ? "" : "@" + botUsername);
        }
    }

    private static String safe(String value) { return value == null ? "" : value.trim(); }
}
