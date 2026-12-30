package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.TextEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

public final class MessageTextEntitySignaturePolicyTest {
    @Test public void preservesExistingFieldOrderAndDelimiters() {
        assertEquals("2:4:textEntityTypeUrl:example.com;1:3:textEntityTypeBold:;",
                MessageTextEntitySignaturePolicy.signature(Arrays.asList(
                        entity(2, 4, "textEntityTypeUrl", "example.com"),
                        entity(1, 3, "textEntityTypeBold", ""))));
    }

    @Test public void signatureChangesWhenAnyEntityFieldOrOrderingChanges() {
        String original = MessageTextEntitySignaturePolicy.signature(Collections.singletonList(
                entity(0, 4, "textEntityTypeTextUrl", "https://example.com")));

        assertNotEquals(original, MessageTextEntitySignaturePolicy.signature(Collections.singletonList(
                entity(1, 4, "textEntityTypeTextUrl", "https://example.com"))));
        assertNotEquals(original, MessageTextEntitySignaturePolicy.signature(Collections.singletonList(
                entity(0, 5, "textEntityTypeTextUrl", "https://example.com"))));
        assertNotEquals(original, MessageTextEntitySignaturePolicy.signature(Collections.singletonList(
                entity(0, 4, "textEntityTypeUrl", "https://example.com"))));
        assertNotEquals(original, MessageTextEntitySignaturePolicy.signature(Collections.singletonList(
                entity(0, 4, "textEntityTypeTextUrl", "https://other.example"))));
    }

    @Test public void nullAndEmptyCollectionsKeepEmptySignature() {
        assertEquals("", MessageTextEntitySignaturePolicy.signature(null));
        assertEquals("", MessageTextEntitySignaturePolicy.signature(Collections.emptyList()));
    }

    private static TextEntity entity(int offset, int length, String type, String argument) {
        return new TextEntity(offset, length, type, argument);
    }
}
