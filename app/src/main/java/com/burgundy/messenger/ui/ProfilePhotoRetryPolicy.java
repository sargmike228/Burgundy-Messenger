package com.burgundy.messenger.ui;

/** Ensures a retry targets the failed full-size file of the currently selected profile photo. */
final class ProfilePhotoRetryPolicy {
    private ProfilePhotoRetryPolicy() { }

    static boolean canRetry(int selectedLargeFileId, int failedFileId) {
        return selectedLargeFileId > 0 && selectedLargeFileId == failedFileId;
    }
}
