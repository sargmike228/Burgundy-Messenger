package com.burgundy.messenger.model;

import org.junit.Test;
import static org.junit.Assert.*;

public class CallHistoryItemTest {
    @Test public void stableIdIncludesChatAndMessage() {
        CallHistoryItem first = new CallHistoryItem(10, 7, 3, "Alex", "01.01 12:00",
                "Входящий", "02:15", "", false, false, false);
        CallHistoryItem otherChat = new CallHistoryItem(11, 7, 3, "Alex", "01.01 12:00",
                "Входящий", "02:15", "", false, false, false);
        assertNotEquals(first.stableId(), otherChat.stableId());
    }

    @Test public void missingPresentationValuesUseSafeFallbacks() {
        CallHistoryItem item = new CallHistoryItem(1, 2, 0, "", null,
                null, null, null, false, true, false);
        assertEquals("Звонок", item.title);
        assertEquals("", item.dateText);
        assertEquals("Звонок", item.directionText);
        assertEquals("", item.durationText);
        assertTrue(item.missed);
    }
    @Test public void groupCallHistoryRetainsTypeAndParticipantCount() {
        CallHistoryItem item = new CallHistoryItem(4, 20, 0, "Team", "today",
                "Групповой вызов начался", "01:05", "Активный вызов",
                false, false, true, true, 3);
        assertTrue(item.groupCall);
        assertTrue(item.video);
        assertEquals(3, item.otherParticipantCount);
        assertEquals("Групповой вызов начался", item.directionText);
    }

    @Test public void participantCountCannotBeNegative() {
        CallHistoryItem item = new CallHistoryItem(4, 20, 0, "Team", "today",
                "Приглашение", "", "Ожидает ответа", false, false, false, true, -2);
        assertEquals(0, item.otherParticipantCount);
    }

}
