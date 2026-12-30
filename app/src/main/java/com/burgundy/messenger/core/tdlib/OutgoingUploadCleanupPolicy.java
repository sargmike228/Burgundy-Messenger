package com.burgundy.messenger.core.tdlib;

/** Guards temporary upload cleanup against premature or unrelated TDLib file updates. */
public final class OutgoingUploadCleanupPolicy {
    private OutgoingUploadCleanupPolicy() { }

    public static boolean shouldDeleteAfterUpload(String trackedPath, String updatePath,
                                                  boolean remoteUploadCompleted) {
        return remoteUploadCompleted
                && trackedPath != null && !trackedPath.trim().isEmpty()
                && updatePath != null && !updatePath.trim().isEmpty()
                && trackedPath.equals(updatePath);
    }
}
