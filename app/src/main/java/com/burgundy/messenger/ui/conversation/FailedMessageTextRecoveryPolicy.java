package com.burgundy.messenger.ui.conversation;

/** Prevents a failed outgoing text from being hidden when the composer was cleared optimistically. */
public final class FailedMessageTextRecoveryPolicy {
    private FailedMessageTextRecoveryPolicy() { }

    public static boolean shouldRestoreComposerText(boolean outgoing, String previousState,
                                                    String currentState, boolean composerEmpty,
                                                    String messageText) {
        boolean failed = "failed".equals(currentState) || "failed_retryable".equals(currentState);
        return outgoing && "sending".equals(previousState) && failed && composerEmpty
                && messageText != null && !messageText.trim().isEmpty();
    }
}
