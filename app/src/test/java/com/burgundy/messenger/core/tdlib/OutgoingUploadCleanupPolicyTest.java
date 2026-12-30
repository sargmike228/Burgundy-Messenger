package com.burgundy.messenger.core.tdlib;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class OutgoingUploadCleanupPolicyTest {
    @Test public void deletesOnlyTheTrackedSourceAfterRemoteUploadCompletes() {
        assertTrue(OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                "/cache/outgoing/upload-1.jpg", "/cache/outgoing/upload-1.jpg", true));
        assertFalse(OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                "/cache/outgoing/upload-1.jpg", "/cache/outgoing/upload-1.jpg", false));
        assertFalse(OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                "/cache/outgoing/upload-1.jpg", "/cache/outgoing/upload-2.jpg", true));
        assertFalse(OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                "/cache/outgoing/upload-1.jpg", "", true));
        assertFalse(OutgoingUploadCleanupPolicy.shouldDeleteAfterUpload(
                null, "/cache/outgoing/upload-1.jpg", true));
    }
}
