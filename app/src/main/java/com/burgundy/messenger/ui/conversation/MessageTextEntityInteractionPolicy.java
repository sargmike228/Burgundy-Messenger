package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.TextEntity;

import java.util.List;

/** Determines whether a message body contains a tappable or revealable text entity. */
public final class MessageTextEntityInteractionPolicy {
    private MessageTextEntityInteractionPolicy() { }

    public static boolean hasInteractiveEntities(List<TextEntity> entities) {
        if (entities == null || entities.isEmpty()) return false;
        for (TextEntity entity : entities) {
            if (entity != null && isInteractiveType(entity.type)) return true;
        }
        return false;
    }

    public static boolean isInteractiveType(String type) {
        return "textEntityTypeTextUrl".equals(type)
                || "textEntityTypeUrl".equals(type)
                || "textEntityTypeEmailAddress".equals(type)
                || "textEntityTypePhoneNumber".equals(type)
                || "textEntityTypeMentionName".equals(type)
                || "textEntityTypeSpoiler".equals(type);
    }
}
