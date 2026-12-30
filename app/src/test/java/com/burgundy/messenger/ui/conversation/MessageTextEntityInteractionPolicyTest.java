package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.TextEntity;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MessageTextEntityInteractionPolicyTest {
    @Test public void recognizesExistingInteractiveEntityTypes() {
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypeTextUrl"))));
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypeUrl"))));
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypeEmailAddress"))));
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypePhoneNumber"))));
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypeMentionName"))));
        assertTrue(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.singletonList(
                entity("textEntityTypeSpoiler"))));
    }

    @Test public void ignoresFormattingUnknownAndNullEntities() {
        assertFalse(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Arrays.asList(
                entity("textEntityTypeBold"), null, entity("unknown"))));
        assertFalse(MessageTextEntityInteractionPolicy.hasInteractiveEntities(null));
        assertFalse(MessageTextEntityInteractionPolicy.hasInteractiveEntities(Collections.emptyList()));
    }

    private static TextEntity entity(String type) {
        return new TextEntity(0, 1, type, "");
    }
}
