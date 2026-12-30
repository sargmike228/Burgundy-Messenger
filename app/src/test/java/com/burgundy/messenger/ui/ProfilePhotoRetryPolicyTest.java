package com.burgundy.messenger.ui;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ProfilePhotoRetryPolicyTest {
    @Test public void retriesOnlyTheCurrentlySelectedFailedLargeFile() {
        assertTrue(ProfilePhotoRetryPolicy.canRetry(702, 702));
        assertFalse(ProfilePhotoRetryPolicy.canRetry(701, 702));
        assertFalse(ProfilePhotoRetryPolicy.canRetry(0, 0));
        assertFalse(ProfilePhotoRetryPolicy.canRetry(702, 0));
    }
}
