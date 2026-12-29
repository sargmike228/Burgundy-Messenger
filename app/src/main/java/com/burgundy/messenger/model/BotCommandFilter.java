package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure command suggestion filtering for private bot chats and multi-bot groups. */
public final class BotCommandFilter {
    private static final Pattern INPUT = Pattern.compile("^/([A-Za-z0-9_]*)(?:@([A-Za-z0-9_]*))?$");
    private BotCommandFilter() {}

    public static List<BotCommandsData.Command> filter(
            List<BotCommandsData.Command> commands, String input, int limit) {
        if (commands == null || commands.isEmpty() || limit <= 0 || input == null) {
            return Collections.emptyList();
        }
        Matcher matcher = INPUT.matcher(input.trim());
        if (!matcher.matches()) return Collections.emptyList();
        String commandPrefix = matcher.group(1).toLowerCase(Locale.ROOT);
        String usernamePrefix = matcher.group(2);
        boolean usernameWasTyped = input.trim().contains("@");
        if (usernamePrefix != null) usernamePrefix = usernamePrefix.toLowerCase(Locale.ROOT);
        List<BotCommandsData.Command> matches = new ArrayList<>();
        for (BotCommandsData.Command command : commands) {
            if (command == null || !command.command.toLowerCase(Locale.ROOT).startsWith(commandPrefix)) {
                continue;
            }
            if (usernameWasTyped) {
                if (command.botUsername.isEmpty()
                        || !command.botUsername.toLowerCase(Locale.ROOT).startsWith(usernamePrefix)) {
                    continue;
                }
            }
            matches.add(command);
            if (matches.size() >= limit) break;
        }
        return Collections.unmodifiableList(matches);
    }
}
