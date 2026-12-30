package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class FailedMessageTextRecoveryPolicyTest {
    @Test public void restoresTextOnlyOnNewFailureWhenComposerIsEmpty() {
        assertTrue(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "sending", "failed_retryable", true, "hello"));
        assertTrue(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "sending", "failed", true, "hello"));
        assertFalse(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "failed_retryable", "failed_retryable", true, "hello"));
        assertFalse(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "sending", "sent", true, "hello"));
        assertFalse(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                false, "sending", "failed", true, "hello"));
        assertFalse(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "sending", "failed", false, "hello"));
        assertFalse(FailedMessageTextRecoveryPolicy.shouldRestoreComposerText(
                true, "sending", "failed", true, "  "));
    }
}
