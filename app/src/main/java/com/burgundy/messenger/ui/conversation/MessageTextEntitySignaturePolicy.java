package com.burgundy.messenger.ui.conversation;

import com.burgundy.messenger.model.TextEntity;

import java.util.List;

/** Builds the stable text-entity key used to decide whether message rows need rebinding. */
public final class MessageTextEntitySignaturePolicy {
    private MessageTextEntitySignaturePolicy() { }

    public static String signature(List<TextEntity> entities) {
        StringBuilder value = new StringBuilder();
        if (entities != null) for (TextEntity entity : entities) {
            value.append(entity.offset).append(':').append(entity.length).append(':')
                    .append(entity.type).append(':').append(entity.argument).append(';');
        }
        return value.toString();
    }
}
