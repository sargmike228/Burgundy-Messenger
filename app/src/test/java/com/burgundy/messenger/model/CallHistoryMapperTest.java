package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class CallHistoryMapperTest {
    @Test public void mapsMissedGroupVideoCall() throws Exception {
        JSONObject message = new JSONObject("{"
                + "\"id\":50,\"chat_id\":9,\"is_outgoing\":false,"
                + "\"content\":{" + "\"@type\":\"messageGroupCall\","
                + "\"is_active\":false,\"was_missed\":true,"
                + "\"is_video\":true,\"duration\":0,"
                + "\"other_participant_ids\":["
                + "{\"@type\":\"messageSenderUser\",\"user_id\":1},"
                + "{\"@type\":\"messageSenderUser\",\"user_id\":2}]}} ");
        CallHistoryItem item = CallHistoryMapper.fromTdMessage(message, "Team", 0, "date");
        assertNotNull(item);
        assertTrue(item.groupCall);
        assertTrue(item.video);
        assertTrue(item.missed);
        assertEquals(2, item.otherParticipantCount);
        assertEquals("Пропущенный групповой вызов", item.directionText);
        assertEquals("Team", item.title);
    }

    @Test public void activeGroupCallIsNotPresentedAsCompleted() throws Exception {
        JSONObject message = new JSONObject("{"
                + "\"id\":51,\"chat_id\":9,\"is_outgoing\":false,"
                + "\"content\":{" + "\"@type\":\"messageGroupCall\","
                + "\"is_active\":true,\"was_missed\":false,"
                + "\"is_video\":false,\"duration\":0,"
                + "\"other_participant_ids\":[]}} ");
        CallHistoryItem item = CallHistoryMapper.fromTdMessage(message, "", 0, "date");
        assertNotNull(item);
        assertEquals("Групповой вызов", item.title);
        assertEquals("Групповой вызов начался", item.directionText);
        assertEquals("Активный вызов", item.reasonText);
        assertFalse(item.missed);
    }

    @Test public void incomingUnansweredInvitationIsKeptNeutral() throws Exception {
        JSONObject message = new JSONObject("{"
                + "\"id\":52,\"chat_id\":9,\"content\":{" 
                + "\"@type\":\"messageGroupCall\","
                + "\"is_active\":false,\"was_missed\":false,"
                + "\"is_video\":false,\"duration\":0,"
                + "\"other_participant_ids\":[]}} ");
        CallHistoryItem item = CallHistoryMapper.fromTdMessage(message, null, 0, "date");
        assertEquals("Приглашение в групповой вызов", item.directionText);
        assertEquals("Ожидает ответа", item.reasonText);
        assertEquals("", item.durationText);
    }

    @Test public void leftGroupCallShowsOnlyReportedParticipantDuration() throws Exception {
        JSONObject message = new JSONObject("{"
                + "\"id\":53,\"chat_id\":9,\"content\":{" 
                + "\"@type\":\"messageGroupCall\","
                + "\"is_active\":false,\"was_missed\":false,"
                + "\"is_video\":true,\"duration\":125,"
                + "\"other_participant_ids\":[]}} ");
        CallHistoryItem item = CallHistoryMapper.fromTdMessage(message, "Team", 0, "date");
        assertEquals("Участие в групповом вызове", item.directionText);
        assertEquals("02:05", item.durationText);
        assertEquals("Участие завершено", item.reasonText);
    }

    @Test public void mapsOneToOneMissedCallAndSkipsUnknownMessages() throws Exception {
        JSONObject message = new JSONObject("{"
                + "\"id\":54,\"chat_id\":2,\"is_outgoing\":false,"
                + "\"content\":{" + "\"@type\":\"messageCall\","
                + "\"is_video\":false,\"duration\":0,"
                + "\"discard_reason\":{\"@type\":\"callDiscardReasonMissed\"}}}");
        CallHistoryItem item = CallHistoryMapper.fromTdMessage(message, "Alex", 17, "date");
        assertFalse(item.groupCall);
        assertTrue(item.missed);
        assertEquals("Пропущенный звонок", item.directionText);
        assertEquals(17, item.userId);

        JSONObject unknown = new JSONObject("{\"content\":{\"@type\":\"messageText\"}}");
        assertNull(CallHistoryMapper.fromTdMessage(unknown, "", 0, ""));
    }
}
