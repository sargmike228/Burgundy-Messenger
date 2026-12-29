package com.burgundy.messenger.ui.conversation;

/** Pure rules for whether a TDLib media timestamp can seek a currently attached local media file. */
public final class MediaTimestampPolicy {
    private MediaTimestampPolicy() {}

    public static boolean supports(String contentKind, int fileId, boolean timestampTargetsThisMessage,
                                   boolean secret, boolean expired) {
        if (fileId <= 0 || !timestampTargetsThisMessage || secret || expired || contentKind == null) {
            return false;
        }
        switch (contentKind) {
            case "video":
            case "video_note":
            case "audio":
            case "voice_note":
                return true;
            default:
                return false;
        }
    }

    /** Returns milliseconds suitable for Android MediaPlayer/VideoView or -1 for an invalid timestamp. */
    public static int startPositionMillis(int timestampSeconds, int durationSeconds) {
        if (timestampSeconds < 0 || (durationSeconds > 0 && timestampSeconds >= durationSeconds)) return -1;
        long millis = timestampSeconds * 1000L;
        return millis > Integer.MAX_VALUE ? -1 : (int) millis;
    }
}
