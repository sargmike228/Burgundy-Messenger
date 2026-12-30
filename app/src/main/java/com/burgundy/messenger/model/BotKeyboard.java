package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable, row-preserving representation of TDLib reply markup.
 *
 * Inline keyboards belong to one message. Reply keyboards are chat-level input UI and
 * are delivered separately through updateChatReplyMarkup.
 */
public final class BotKeyboard {
    public enum Kind { INLINE, REPLY, FORCE_REPLY, REMOVE, NONE }

    public static final class Button {
        public final String text;
        /** Raw TDLib constructor name, retained so newer button variants are not flattened. */
        public final String rawType;
        public final String payload;
        public final String url;
        public final String query;
        public final String style;
        public final boolean inCurrentChat;
        public final long customEmojiId;
        public final boolean forceRegularPoll;
        public final boolean forceQuizPoll;
        public final int row;
        public final int column;

        public Button(String text, String rawType, String payload, String url, String query,
                      String style, boolean inCurrentChat, long customEmojiId, int row, int column) {
            this(text, rawType, payload, url, query, style, inCurrentChat, customEmojiId,
                    false, false, row, column);
        }

        public Button(String text, String rawType, String payload, String url, String query,
                      String style, boolean inCurrentChat, long customEmojiId,
                      boolean forceRegularPoll, boolean forceQuizPoll, int row, int column) {
            this.text = text == null ? "" : text;
            this.rawType = rawType == null ? "" : rawType;
            this.payload = payload == null ? "" : payload;
            this.url = url == null ? "" : url;
            this.query = query == null ? "" : query;
            this.style = style == null ? "" : style;
            this.inCurrentChat = inCurrentChat;
            this.customEmojiId = customEmojiId;
            this.forceRegularPoll = forceRegularPoll;
            this.forceQuizPoll = forceQuizPoll;
            this.row = row;
            this.column = column;
        }

        public boolean isCallback() {
            return "inlineKeyboardButtonTypeCallback".equals(rawType);
        }
        public boolean isUrl() {
            return "inlineKeyboardButtonTypeUrl".equals(rawType);
        }
        public boolean isWebApp() {
            return "inlineKeyboardButtonTypeWebApp".equals(rawType)
                    || "keyboardButtonTypeWebApp".equals(rawType);
        }
        public boolean isSwitchInline() {
            return "inlineKeyboardButtonTypeSwitchInline".equals(rawType);
        }
        public boolean isSwitchInlineCurrentChat() {
            return isSwitchInline() && inCurrentChat;
        }
        public boolean isTextReply() {
            return "keyboardButtonTypeText".equals(rawType);
        }
    }

    public final Kind kind;
    public final String rawMarkupType;
    public final List<List<Button>> rows;
    public final String inputFieldPlaceholder;
    public final boolean persistent;
    public final boolean resize;
    public final boolean oneTime;
    public final boolean personal;
    public final boolean selective;
    public final boolean forceReply;
    public final long sourceMessageId;

    public BotKeyboard(Kind kind, String rawMarkupType, List<List<Button>> rows,
                       String inputFieldPlaceholder, boolean persistent, boolean resize,
                       boolean oneTime, boolean personal, boolean selective,
                       boolean forceReply, long sourceMessageId) {
        this.kind = kind == null ? Kind.NONE : kind;
        this.rawMarkupType = rawMarkupType == null ? "" : rawMarkupType;
        List<List<Button>> copy = new ArrayList<>();
        if (rows != null) {
            for (List<Button> row : rows) {
                if (row == null) continue;
                copy.add(Collections.unmodifiableList(new ArrayList<>(row)));
            }
        }
        this.rows = Collections.unmodifiableList(copy);
        this.inputFieldPlaceholder = inputFieldPlaceholder == null ? "" : inputFieldPlaceholder;
        this.persistent = persistent;
        this.resize = resize;
        this.oneTime = oneTime;
        this.personal = personal;
        this.selective = selective;
        this.forceReply = forceReply;
        this.sourceMessageId = sourceMessageId;
    }

    public static BotKeyboard empty() {
        return new BotKeyboard(Kind.NONE, "", Collections.emptyList(), "", false,
                false, false, false, false, false, 0);
    }

    public static BotKeyboard fromMessage(JSONObject message) {
        if (message == null) return empty();
        return fromMarkup(message.optJSONObject("reply_markup"), message.optLong("id"));
    }

    public static BotKeyboard fromMarkup(JSONObject markup, long messageId) {
        if (markup == null) return empty();
        String type = markup.optString("@type");
        Kind kind;
        if ("replyMarkupInlineKeyboard".equals(type)) kind = Kind.INLINE;
        else if ("replyMarkupShowKeyboard".equals(type)) kind = Kind.REPLY;
        else if ("replyMarkupForceReply".equals(type)) kind = Kind.FORCE_REPLY;
        else if ("replyMarkupRemoveKeyboard".equals(type)) kind = Kind.REMOVE;
        else return empty();

        List<List<Button>> rows = new ArrayList<>();
        JSONArray sourceRows = markup.optJSONArray("rows");
        if (sourceRows != null) {
            for (int rowIndex = 0; rowIndex < sourceRows.length(); rowIndex++) {
                JSONArray sourceRow = sourceRows.optJSONArray(rowIndex);
                if (sourceRow == null) continue;
                List<Button> row = new ArrayList<>();
                for (int columnIndex = 0; columnIndex < sourceRow.length(); columnIndex++) {
                    JSONObject button = sourceRow.optJSONObject(columnIndex);
                    if (button == null) continue;
                    JSONObject buttonType = button.optJSONObject("type");
                    if (buttonType == null) continue;
                    String rawType = buttonType.optString("@type");
                    JSONObject targetChat = buttonType.optJSONObject("target_chat");
                    boolean inCurrentChat = buttonType.optBoolean("in_current_chat")
                            || (targetChat != null
                            && "targetChatCurrent".equals(targetChat.optString("@type")));
                    String payload = firstNonEmpty(buttonType, "data", "payload");
                    String url = firstNonEmpty(buttonType, "url");
                    String query = firstNonEmpty(buttonType, "query");
                    JSONObject styleObject = button.optJSONObject("style");
                    String style = styleObject == null ? "" : styleObject.optString("@type",
                            styleObject.optString("name", ""));
                    row.add(new Button(button.optString("text"), rawType, payload, url, query,
                            style, inCurrentChat,
                            button.optLong("icon_custom_emoji_id"),
                            buttonType.optBoolean("force_regular"),
                            buttonType.optBoolean("force_quiz"), rowIndex, columnIndex));
                }
                if (!row.isEmpty()) rows.add(row);
            }
        }

        return new BotKeyboard(kind, type, rows,
                markup.optString("input_field_placeholder"),
                markup.optBoolean("is_persistent"),
                markup.optBoolean("resize_keyboard"),
                markup.optBoolean("one_time"),
                markup.optBoolean("is_personal"),
                markup.optBoolean("selective"),
                kind == Kind.FORCE_REPLY || markup.optBoolean("force_reply"),
                messageId);
    }

    private static String firstNonEmpty(JSONObject source, String... keys) {
        for (String key : keys) {
            String value = source.optString(key);
            if (value != null && !value.isEmpty() && !"null".equals(value)) return value;
        }
        return "";
    }

    public boolean hasButtons() {
        for (List<Button> row : rows) if (!row.isEmpty()) return true;
        return false;
    }
}
