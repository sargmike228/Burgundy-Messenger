package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/** Maps TDLib call message objects into display-ready history entries. */
public final class CallHistoryMapper {
    private CallHistoryMapper() {}

    /**
     * @param message TDLib Message JSON object
     * @param resolvedTitle title obtained from the chat cache, if available
     * @param resolvedUserId user ID for private chats, otherwise zero
     * @param dateText already localized timestamp, or an empty string
     */
    public static CallHistoryItem fromTdMessage(JSONObject message, String resolvedTitle,
                                                long resolvedUserId, String dateText) {
        if (message == null) return null;
        JSONObject content = message.optJSONObject("content");
        if (content == null) return null;

        String type = content.optString("@type", "");
        boolean groupCall = "messageGroupCall".equals(type);
        if (!groupCall && !"messageCall".equals(type)) return null;

        boolean outgoing = message.optBoolean("is_outgoing");
        boolean video = content.optBoolean("is_video");
        boolean missed;
        String direction;
        String reasonText;
        int duration;
        int participantCount = 0;

        if (groupCall) {
            boolean active = content.optBoolean("is_active");
            missed = content.optBoolean("was_missed");
            duration = Math.max(0, content.optInt("duration"));
            JSONArray participants = content.optJSONArray("other_participant_ids");
            if (participants != null) participantCount = participants.length();

            if (missed) {
                direction = outgoing ? "Групповой вызов не состоялся" : "Пропущенный групповой вызов";
                reasonText = "Пропущенный";
            } else if (active) {
                direction = "Групповой вызов начался";
                reasonText = "Активный вызов";
            } else if (duration > 0) {
                // TDLib reports duration for a participant who left the call.
                // It doesn't imply that the group call itself has ended.
                direction = "Участие в групповом вызове";
                reasonText = "Участие завершено";
            } else {
                // TDLib documents this combination as a possible incoming invitation.
                direction = "Приглашение в групповой вызов";
                reasonText = "Ожидает ответа";
            }
        } else {
            JSONObject reason = content.optJSONObject("discard_reason");
            String reasonType = reason == null ? "" : reason.optString("@type", "");
            missed = "callDiscardReasonMissed".equals(reasonType)
                    || "callDiscardReasonDeclined".equals(reasonType);
            switch (reasonType) {
                case "callDiscardReasonMissed": reasonText = "Пропущенный"; break;
                case "callDiscardReasonDeclined": reasonText = "Отклонённый"; break;
                case "callDiscardReasonDisconnected": reasonText = "Соединение прервано"; break;
                case "callDiscardReasonHungUp": reasonText = "Завершён"; break;
                case "callDiscardReasonUpgradeToGroupCall": reasonText = "Переведён в групповой вызов"; break;
                default: reasonText = "";
            }
            duration = Math.max(0, content.optInt("duration"));
            direction = outgoing ? "Исходящий звонок" : "Входящий звонок";
            if (missed && !outgoing) direction = "Пропущенный звонок";
            else if (missed) direction = "Не состоялся";
        }

        String durationText = duration == 0 ? "" : String.format(Locale.getDefault(), "%02d:%02d",
                duration / 60, duration % 60);
        String fallbackTitle = groupCall ? "Групповой вызов" : "Звонок";
        String title = resolvedTitle == null || resolvedTitle.trim().isEmpty()
                ? fallbackTitle : resolvedTitle;
        return new CallHistoryItem(message.optLong("chat_id"), message.optLong("id"),
                resolvedUserId, title, dateText, direction, durationText, reasonText,
                outgoing, missed, video, groupCall, participantCount);
    }
}
