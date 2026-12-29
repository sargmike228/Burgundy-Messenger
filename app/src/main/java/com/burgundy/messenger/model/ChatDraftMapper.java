package com.burgundy.messenger.model;

import org.json.JSONObject;

/** Maps TDLib chat.draft_message into the text-only composer model. */
public final class ChatDraftMapper {
    private ChatDraftMapper() {}

    public static ChatDraft fromChat(JSONObject chat) {
        if (chat == null) return ChatDraft.empty();
        JSONObject draft = chat.optJSONObject("draft_message");
        return fromDraft(draft);
    }

    public static ChatDraft fromDraft(JSONObject draft) {
        if (draft == null) return ChatDraft.empty();
        JSONObject inputContent = draft.optJSONObject("input_message_text");
        if (inputContent == null || !"inputMessageText".equals(inputContent.optString("@type"))) {
            return ChatDraft.empty();
        }
        JSONObject formatted = inputContent.optJSONObject("text");
        String text = formatted == null ? "" : formatted.optString("text", "");
        JSONObject replyTo = draft.optJSONObject("reply_to");
        long replyToId = replyTo != null
                && "inputMessageReplyToMessage".equals(replyTo.optString("@type"))
                ? replyTo.optLong("message_id") : 0L;
        return new ChatDraft(text, replyToId, draft.optLong("date"));
    }
}
