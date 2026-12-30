package com.burgundy.messenger.ui.conversation;

/** Deterministic width selection for conversation message bubbles. */
public final class MessageBubbleWidthPolicy {
    private MessageBubbleWidthPolicy() { }

    public static int width(boolean serviceMessage, boolean mediaLike, int maximumWidth,
                            int naturalTextWidth, int minimumWidth, int horizontalPadding) {
        if (serviceMessage) return -2;
        if (mediaLike) return maximumWidth;
        return Math.max(minimumWidth, Math.min(maximumWidth, naturalTextWidth + horizontalPadding));
    }
}
