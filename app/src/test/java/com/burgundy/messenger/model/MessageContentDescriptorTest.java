package com.burgundy.messenger.model;

import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class MessageContentDescriptorTest {
    private JSONObject json(String value) throws Exception { return new JSONObject(value); }

    @Test public void photoPreservesLargestFileAndDimensions() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"photo\":{\"sizes\":["
                        + "{\"width\":90,\"height\":90,\"photo\":{\"id\":1,\"size\":1200}},"
                        + "{\"width\":1280,\"height\":720,\"photo\":{\"id\":2,\"size\":24000}}]}}"));
        assertEquals("photo", descriptor.kind);
        assertEquals(2, descriptor.fileId);
        assertEquals(24000L, descriptor.fileSize);
        assertEquals("1280 × 720", descriptor.subtitle);
        assertTrue(descriptor.isWideContent());
    }

    @Test public void voiceNotePreservesDurationAndFile() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageVoiceNote\",\"voice_note\":{\"duration\":83,"
                        + "\"mime_type\":\"audio/ogg\",\"voice\":{\"id\":44,\"size\":4096}}}"));
        assertEquals("voice_note", descriptor.kind);
        assertEquals(44, descriptor.fileId);
        assertEquals("1:23", descriptor.subtitle);
        assertEquals("audio/ogg", descriptor.mimeType);
    }

    @Test public void documentIncludesNameMimeAndFileSize() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageDocument\",\"document\":{\"file_name\":\"report.pdf\","
                        + "\"mime_type\":\"application/pdf\",\"document\":{\"id\":7,\"size\":8192}}}"));
        assertEquals("document", descriptor.kind);
        assertEquals("report.pdf", descriptor.title);
        assertEquals("report.pdf", descriptor.fileName);
        assertEquals("application/pdf", descriptor.mimeType);
        assertEquals(7, descriptor.fileId);
        assertEquals(8192L, descriptor.fileSize);
    }

    @Test public void videoNoteUsesVideoFile() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageVideoNote\",\"video_note\":{\"duration\":12,"
                        + "\"length\":384,\"video\":{\"id\":90,\"size\":100000}}}"));
        assertEquals("video_note", descriptor.kind);
        assertEquals(90, descriptor.fileId);
        assertEquals("0:12 · 384 × 384", descriptor.subtitle);
    }

    @Test public void locationAndContactAreStructured() throws Exception {
        MessageContentDescriptor location = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageLiveLocation\",\"location\":{\"latitude\":51.5,"
                        + "\"longitude\":-0.12,\"horizontal_accuracy\":5}}"));
        assertEquals("location", location.kind);
        assertTrue(location.liveLocation);
        assertTrue(location.hasLocation());
        assertEquals(51.5, location.latitude, 0.00001);

        MessageContentDescriptor contact = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageContact\",\"contact\":{\"first_name\":\"Ada\","
                        + "\"last_name\":\"Lovelace\",\"phone_number\":\"+441234567\",\"user_id\":42}}"));
        assertEquals("Ada Lovelace", contact.contactName);
        assertEquals("+441234567", contact.phoneNumber);
        assertEquals(42, contact.contactUserId);
    }

    @Test public void serviceMessageDescriptorCarriesTargetLookupSemanticsIntoUiModel() throws Exception {
        MessageContentDescriptor needsLookup = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageSuggestedPostApproved\"}"));
        MessageContentDescriptor directTarget = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePinMessage\",\"message_id\":123}"));
        MessageContentDescriptor noTarget = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageScreenshotTaken\"}"));
        assertTrue(needsLookup.requiresRepliedMessageLookup());
        assertEquals(0L, needsLookup.referencedMessageId);
        assertFalse(directTarget.requiresRepliedMessageLookup());
        assertEquals(123L, directTarget.referencedMessageId);
        assertFalse(noTarget.requiresRepliedMessageLookup());
    }

    @Test public void unknownTypesAreSafeAndRetainOriginalType() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageFutureContentType\"}"));
        assertEquals("unknown", descriptor.kind);
        assertEquals("messageFutureContentType", descriptor.tdlibType);
        assertNotNull(descriptor.signature());
        assertFalse(descriptor.hasFile());
    }

    @Test public void photoKeepsTdlibMiniThumbnailData() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"photo\":{\"minithumbnail\":{"
                        + "\"data\":\"AQIDBA==\"},\"sizes\":[{\"width\":1,\"height\":1,"
                        + "\"photo\":{\"id\":3,\"size\":10}}]}}"));
        assertEquals("AQIDBA==", descriptor.miniThumbnailBase64);
    }

    @Test public void zeroZeroCoordinatesAreStillAValidLocation() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageLocation\",\"location\":{"
                        + "\"latitude\":0,\"longitude\":0}}"));
        assertTrue(descriptor.hasLocation());
        assertEquals(0d, descriptor.latitude, 0d);
        assertEquals(0d, descriptor.longitude, 0d);
    }

    @Test public void voiceNoteKeepsWaveformData() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageVoiceNote\",\"voice_note\":{"
                        + "\"duration\":4,\"waveform\":\"AQID\","
                        + "\"voice\":{\"id\":13,\"size\":300}}}"));
        assertEquals("AQID", descriptor.waveformBase64);
        assertEquals(13, descriptor.fileId);
    }

    @Test public void tdlibLocationWithLivePeriodIsLiveLocation() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageLocation\",\"live_period\":60,"
                        + "\"location\":{\"latitude\":52.1,\"longitude\":4.3}}"));
        assertTrue(descriptor.liveLocation);
        assertEquals("Трансляция геопозиции", descriptor.title);
    }

    @Test public void pollDescriptionIsRetained() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePoll\",\"description\":{\"text\":\"Choose a release channel\"}}"));
        assertEquals("poll", descriptor.kind);
        assertEquals("Choose a release channel", descriptor.subtitle);
    }

    @Test public void expiredMediaVariantsAreExplicitAndCarryNoDownloadableFile() throws Exception {
        String[][] cases = new String[][]{
                {"messageExpiredPhoto", "Фото недоступно"},
                {"messageExpiredVideo", "Видео недоступно"},
                {"messageExpiredVideoNote", "Видеосообщение недоступно"},
                {"messageExpiredVoiceNote", "Голосовое сообщение недоступно"}
        };
        for (String[] value : cases) {
            MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(
                    json("{\"@type\":\"" + value[0] + "\"}"));
            assertEquals("expired", descriptor.kind);
            assertTrue(descriptor.expired);
            assertEquals(value[1], descriptor.title);
            assertFalse(descriptor.hasFile());
            assertEquals(0, descriptor.fileId);
        }
    }

    @Test public void checklistRetainsTasksIdsTextAndCompletionState() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageChecklist\",\"list\":{" 
                        + "\"title\":{\"text\":\"Release checklist\"},"
                        + "\"tasks\":["
                        + "{\"id\":11,\"text\":{\"text\":\"Review code\"},\"completion_date\":0},"
                        + "{\"id\":12,\"text\":{\"text\":\"Run tests\"},\"completion_date\":1760000000}],"
                        + "\"others_can_mark_tasks_as_done\":true,"
                        + "\"can_mark_tasks_as_done\":true}}"));
        assertEquals("checklist", descriptor.kind);
        assertEquals("Release checklist", descriptor.checklistTitle);
        assertEquals(2, descriptor.checklistTasks.size());
        assertEquals(11, descriptor.checklistTasks.get(0).id);
        assertEquals("Review code", descriptor.checklistTasks.get(0).text);
        assertFalse(descriptor.checklistTasks.get(0).completed);
        assertEquals(12, descriptor.checklistTasks.get(1).id);
        assertTrue(descriptor.checklistTasks.get(1).completed);
        assertTrue(descriptor.othersCanMarkChecklistTasks);
        assertTrue(descriptor.canMarkChecklistTasks);
        assertEquals("1 из 2 выполнено", descriptor.subtitle);
        assertTrue(descriptor.isWideContent());
    }

    @Test public void checklistWithoutTasksDoesNotInventPermission() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageChecklist\",\"list\":{"
                        + "\"title\":{\"text\":\"Todo\"},\"tasks\":[]}}"));
        assertEquals(0, descriptor.checklistTasks.size());
        assertFalse(descriptor.canMarkChecklistTasks);
        assertFalse(descriptor.othersCanMarkChecklistTasks);
        assertEquals("Нет задач", descriptor.subtitle);
    }

    @Test public void secretMediaFlagIsPreservedSeparatelyFromSpoiler() throws Exception {
        MessageContentDescriptor photo = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"is_secret\":true,"
                        + "\"photo\":{\"sizes\":[]}}"));
        MessageContentDescriptor video = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageVideo\",\"is_secret\":true,"
                        + "\"video\":{}}"));
        MessageContentDescriptor animation = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageAnimation\",\"is_secret\":true,"
                        + "\"animation\":{}}"));

        assertTrue(photo.isSecret);
        assertTrue(video.isSecret);
        assertTrue(animation.isSecret);
        assertFalse(photo.hasSpoiler);
        assertNotEquals(photo.signature(), MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\","
                        + "\"photo\":{\"sizes\":[]}}" )).signature());
    }

    @Test public void photoVideoAndAnimationRetainSpoilerFlag() throws Exception {
        MessageContentDescriptor photo = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"has_spoiler\":true,"
                        + "\"photo\":{\"sizes\":[{\"photo\":{\"id\":5,\"size\":20}}]}}"));
        MessageContentDescriptor video = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageVideo\",\"has_spoiler\":true,"
                        + "\"video\":{\"video\":{\"id\":6,\"size\":30}}}"));
        MessageContentDescriptor animation = MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messageAnimation\",\"has_spoiler\":true,"
                        + "\"animation\":{\"animation\":{\"id\":7,\"size\":40}}}"));
        assertTrue(photo.hasSpoiler);
        assertTrue(video.hasSpoiler);
        assertTrue(animation.hasSpoiler);
        assertFalse(MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"photo\":{}}" )).hasSpoiler);
        assertNotEquals(photo.signature(), MessageContentDescriptor.fromJson(json(
                "{\"@type\":\"messagePhoto\",\"photo\":{\"sizes\":[{\"photo\":{\"id\":5,\"size\":20}}]}}" )).signature());
    }

}
