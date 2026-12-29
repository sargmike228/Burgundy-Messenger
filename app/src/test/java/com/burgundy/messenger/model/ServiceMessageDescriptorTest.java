package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class ServiceMessageDescriptorTest {
    private JSONObject json(String value) throws Exception { return new JSONObject(value); }

    @Test public void groupMemberChangesKeepTheServerReportedCount() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatAddMembers\",\"member_user_ids\":[10,11,12]}"));
        assertTrue(descriptor.recognized);
        assertEquals("Добавлены участники", descriptor.title);
        assertEquals("3 участника", descriptor.detail);
        assertEquals(3, descriptor.affectedUserCount);
    }

    @Test public void userCountUsesCorrectRussianPluralForms() throws Exception {
        assertEquals("1 участник", ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatAddMembers\",\"member_user_ids\":[1]}")).detail);
        assertEquals("4 участника", ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatAddMembers\",\"member_user_ids\":[1,2,3,4]}")).detail);
        assertEquals("12 участников", ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatAddMembers\",\"member_user_ids\":[1,2,3,4,5,6,7,8,9,10,11,12]}")).detail);
    }

    @Test public void oldAndNewGroupContentProtectionUsesNewServerState() throws Exception {
        ServiceMessageDescriptor enabled = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatHasProtectedContentToggled\","
                        + "\"old_has_protected_content\":false,\"new_has_protected_content\":true,"
                        + "\"request_message_id\":123}"));
        ServiceMessageDescriptor disabled = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatHasProtectedContentToggled\","
                        + "\"old_has_protected_content\":true,\"new_has_protected_content\":false}"));
        assertEquals("Защита контента включена", enabled.title);
        assertEquals("Защита контента отключена", disabled.title);
        assertEquals(123L, enabled.referencedMessageId);
    }

    @Test public void titleAndForumTopicEventsPreserveMeaningfulDetails() throws Exception {
        ServiceMessageDescriptor title = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatChangeTitle\",\"title\":\"Release room\"}"));
        ServiceMessageDescriptor topic = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageForumTopicCreated\",\"name\":\"Build reports\","
                        + "\"is_name_implicit\":false}"));
        assertEquals("Изменено название чата", title.title);
        assertEquals("Release room", title.detail);
        assertEquals("Создана тема форума", topic.title);
        assertEquals("Build reports", topic.detail);
    }

    @Test public void pinnedMessageIdIsRetainedWithoutInventingItsPreview() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messagePinMessage\",\"message_id\":9876}"));
        assertEquals("Сообщение закреплено", descriptor.title);
        assertEquals(9876L, descriptor.referencedMessageId);
        assertTrue(descriptor.detail.contains("истории"));
    }

    @Test public void endedCallUsesActualMediaKindAndDuration() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageCall\",\"is_video\":true,\"duration\":125}"));
        assertEquals("Видеозвонок", descriptor.title);
        assertEquals("Длительность: 2:05", descriptor.detail);
    }

    @Test public void futureChatServiceTypeGetsSafeGenericLabel() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChatFutureServiceEvent\"}"));
        assertTrue(descriptor.recognized);
        assertEquals("Событие чата", descriptor.title);
        assertFalse(descriptor.detail.contains("messageChatFutureServiceEvent"));
    }

    @Test public void nonServiceContentDoesNotBecomeAServiceNotice() throws Exception {
        assertFalse(ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\"}")).recognized);
    }

    @Test public void descriptorUsesServiceSummaryAndIncludesItInDiffSignature() throws Exception {
        MessageContentDescriptor title = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageChatChangeTitle\",\"title\":\"New title\"}"));
        MessageContentDescriptor other = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageChatChangeTitle\",\"title\":\"Other title\"}"));
        assertEquals("service", title.kind);
        assertEquals("Изменено название чата", title.title);
        assertEquals("New title", title.subtitle);
        assertNotEquals(title.signature(), other.signature());
    }

    @Test public void checklistTaskEventsLinkBackToTheChecklistMessage() throws Exception {
        ServiceMessageDescriptor done = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChecklistTasksDone\","
                        + "\"checklist_message_id\":501,"
                        + "\"marked_as_done_task_ids\":[1,2],"
                        + "\"marked_as_not_done_task_ids\":[3]}"));
        assertEquals(501L, done.referencedMessageId);
        assertTrue(done.hasRelatedMessageAction());
        assertFalse(done.requiresRepliedMessageLookup());
        assertEquals("2 выполнено · 1 снято", done.detail);

        ServiceMessageDescriptor added = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageChecklistTasksAdded\","
                        + "\"checklist_message_id\":502,"
                        + "\"tasks\":[{},{}]}"));
        assertEquals(502L, added.referencedMessageId);
        assertEquals("2 новые задачи", added.detail);
    }

    @Test public void suggestedPostServiceEventsUseTdlibsRelatedMessageLookup() throws Exception {
        String[] types = {"messageSuggestedPostApprovalFailed", "messageSuggestedPostApproved",
                "messageSuggestedPostDeclined", "messageSuggestedPostPaid",
                "messageSuggestedPostRefunded"};
        for (String type : types) {
            ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                    "{\"@type\":\"" + type + "\"}"));
            assertTrue(type, descriptor.recognized);
            assertTrue(type, descriptor.requiresRepliedMessageLookup());
            assertTrue(type, descriptor.hasRelatedMessageAction());
        }
    }

    @Test public void missedAndDeclinedCallMessagesKeepTheDiscardReason() throws Exception {
        ServiceMessageDescriptor missed = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageCall\",\"is_video\":false,"
                        + "\"duration\":0,\"discard_reason\":{\"@type\":\"callDiscardReasonMissed\"}}"));
        ServiceMessageDescriptor declined = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageCall\",\"is_video\":true,"
                        + "\"duration\":0,\"discard_reason\":{\"@type\":\"callDiscardReasonDeclined\"}}"));
        assertEquals("Пропущенный аудиозвонок", missed.title);
        assertEquals("Отклонён видеозвонок", declined.title);
    }

    @Test public void groupCallUsesOnlyServerReportedCallStateAndDuration() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageGroupCall\",\"is_active\":false,"
                        + "\"was_missed\":true,\"is_video\":true,\"duration\":61,"
                        + "\"other_participant_ids\":[{\"@type\":\"messageSenderUser\",\"user_id\":1},"
                        + "{\"@type\":\"messageSenderUser\",\"user_id\":2}]}"));
        assertEquals("Пропущенный групповой видеозвонок", descriptor.title);
        assertEquals("Длительность: 1:01 · 2 других участника", descriptor.detail);
    }

    @Test public void groupCallWithoutActiveOrMissedFlagDoesNotClaimThatItEnded() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageGroupCall\",\"is_active\":false,"
                        + "\"was_missed\":false,\"is_video\":false,\"duration\":0}"));
        assertEquals("Групповой аудиозвонок", descriptor.title);
        assertEquals("", descriptor.detail);
    }

    @Test public void upgradedGiftLinksOnlyToItsUpgradeOriginMessage() throws Exception {
        ServiceMessageDescriptor upgraded = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageUpgradedGift\",\"origin\":{"
                        + "\"@type\":\"upgradedGiftOriginUpgrade\",\"gift_message_id\":765}}"));
        ServiceMessageDescriptor transferred = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageUpgradedGift\",\"origin\":{"
                        + "\"@type\":\"upgradedGiftOriginTransfer\"}}"));
        assertEquals(765L, upgraded.referencedMessageId);
        assertTrue(upgraded.hasRelatedMessageAction());
        assertFalse(upgraded.requiresRepliedMessageLookup());
        assertFalse(transferred.hasRelatedMessageAction());
    }

    @Test public void serviceEventsWithoutRelatedMessageDoNotLookClickable() throws Exception {
        ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                "{\"@type\":\"messageScreenshotTaken\"}"));
        assertFalse(descriptor.hasRelatedMessageAction());
        assertFalse(descriptor.requiresRepliedMessageLookup());
    }

    @Test public void russianTaskPluralFormsAreCorrectForOneFewAndMany() throws Exception {
        String[] counts = {"1", "2", "5", "11", "21"};
        String[] expected = {"1 новая задача", "2 новые задачи", "5 новых задач",
                "11 новых задач", "21 новая задача"};
        for (int i = 0; i < counts.length; i++) {
            StringBuilder tasks = new StringBuilder("[{}");
            for (int j = 1; j < Integer.parseInt(counts[i]); j++) tasks.append(",{}");
            tasks.append(']');
            ServiceMessageDescriptor descriptor = ServiceMessageDescriptor.fromJson(json(
                    "{\"@type\":\"messageChecklistTasksAdded\","
                            + "\"checklist_message_id\":10,\"tasks\":"
                            + tasks + "}"));
            assertEquals(expected[i], descriptor.detail);
        }
    }

}
