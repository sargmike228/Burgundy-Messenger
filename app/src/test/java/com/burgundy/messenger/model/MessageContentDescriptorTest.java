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
}
