package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.MessageContentDescriptor;
import org.json.JSONObject;
import org.junit.Test;

import static org.junit.Assert.*;

public class MessageContentRendererTest {
    @Test public void serviceEventsUseLocalizedSummaryInsteadOfAttachmentPlaceholder() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageChatChangeTitle\",\"title\":\"Release room\"}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Изменено название чата · Release room", null, null);
        assertTrue(result.showBody);
        assertFalse(result.showCard);
        assertFalse(result.actionEnabled);
        assertEquals("Изменено название чата", result.title);
        assertEquals("Release room", result.subtitle);
    }

    @Test public void photoCaptionIsRetainedAndPreviewUsesThumbnail() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messagePhoto\",\"photo\":{\"minithumbnail\":{\"data\":\"AQ==\"},"
                        + "\"sizes\":[{\"width\":100,\"height\":100,\"photo\":{\"id\":9,\"size\":99}}]}}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Caption", null, "99 Б");
        assertTrue(result.showCard);
        assertTrue(result.showBody);
        assertTrue(result.showThumbnail);
        assertEquals("Открыть", result.actionLabel);
        assertEquals("100 × 100 · 99 Б", result.subtitle);
    }

    @Test public void genericPhotoLabelIsNotDuplicated() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messagePhoto\",\"photo\":{}}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Фото", null, null);
        assertFalse(result.showBody);
        assertTrue(result.showCard);
    }

    @Test public void voiceNoteGetsWaveformAndListeningAction() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageVoiceNote\",\"voice_note\":{\"duration\":5,"
                        + "\"waveform\":\"AQID\",\"voice\":{\"id\":4,\"size\":100}}}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Голосовое сообщение", null, null);
        assertTrue(result.showWaveform);
        assertEquals("Слушать", result.actionLabel);
        assertEquals("attachment", result.iconKind);
    }

    @Test public void downloadProgressDisablesAnotherTap() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageDocument\",\"document\":{\"file_name\":\"a.pdf\","
                        + "\"document\":{\"id\":2,\"size\":200}}}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Файл", "Загрузка 50%", "200 Б");
        assertFalse(result.actionEnabled);
        assertEquals("Загрузка 50%", result.actionLabel);
    }

    @Test public void zeroCoordinatesStillProduceMapAction() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageLocation\",\"location\":{\"latitude\":0,\"longitude\":0}}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Геопозиция", null, null);
        assertEquals("На карте", result.actionLabel);
        assertTrue(result.wide);
    }

    @Test public void unsupportedPaymentAndGameCardsDoNotExposeFakeActions() throws Exception {
        String[] types = {"messageInvoice", "messageGame", "messagePaidMedia", "messageRichMessage"};
        for (String type : types) {
            MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(
                    new JSONObject("{\"@type\":\"" + type + "\"}"));
            MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                    descriptor, "", null, null);
            assertTrue(result.showCard);
            assertFalse(result.actionEnabled);
            assertEquals("Пока недоступно", result.actionLabel);
        }
    }

    @Test public void animatedEmojiRemainsVisibleAsMessageBody() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageAnimatedEmoji\",\"emoji\":\"🎯\"}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "🎯", null, null);
        assertFalse(result.showCard);
        assertTrue(result.showBody);
    }

    @Test public void expiredSecretMediaIsVisibleButCannotBeOpenedOrDownloaded() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageExpiredVoiceNote\"}"));
        MessageContentRenderer.Presentation result = MessageContentRenderer.present(
                descriptor, "Голосовое сообщение недоступно", null, null);
        assertTrue(result.showCard);
        assertFalse(result.showBody);
        assertFalse(result.actionEnabled);
        assertEquals("Недоступно", result.actionLabel);
        assertEquals("Голосовое сообщение недоступно", result.title);
    }

    @Test public void checklistUsesItsOwnInteractivePresentation() throws Exception {
        MessageContentDescriptor descriptor = MessageContentDescriptor.fromJson(new JSONObject(
                "{\"@type\":\"messageChecklist\",\"list\":{"
                        + "\"title\":{\"text\":\"Tasks\"},\"tasks\":[]}}"));
        MessageContentRenderer.Presentation presentation = MessageContentRenderer.present(
                descriptor, "Список задач", "", "");
        assertTrue(presentation.showChecklist);
        assertFalse(presentation.showCard);
        assertFalse(presentation.showBody);
        assertTrue(presentation.wide);
    }

}
