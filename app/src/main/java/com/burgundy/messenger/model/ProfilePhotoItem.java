package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One server-owned profile photo and its independently addressable TDLib file variants. */
public final class ProfilePhotoItem {
    public final long ownerUserId;
    /** TDLib chatPhoto.id; this is not a file ID and is used for history identity/deletion. */
    public final long photoId;
    public final long addedDate;
    public final int position;
    public final String minithumbnailBase64;
    public final List<Size> sizes;
    public final boolean available;

    public ProfilePhotoItem(long ownerUserId, long photoId, long addedDate, int position,
                            String minithumbnailBase64, List<Size> sizes) {
        this.ownerUserId = Math.max(0L, ownerUserId);
        this.photoId = Math.max(0L, photoId);
        this.addedDate = Math.max(0L, addedDate);
        this.position = Math.max(0, position);
        this.minithumbnailBase64 = safe(minithumbnailBase64);
        this.sizes = Collections.unmodifiableList(new ArrayList<>(
                sizes == null ? Collections.emptyList() : sizes));
        this.available = !this.sizes.isEmpty();
    }

    public ProfilePhotoItem withPosition(int newPosition) {
        return new ProfilePhotoItem(ownerUserId, photoId, addedDate, newPosition,
                minithumbnailBase64, sizes);
    }

    public static final class Size {
        public final String type;
        public final int width;
        public final int height;
        /** TDLib file.id, suitable for downloadFile; never interchangeable with photoId. */
        public final int fileId;
        public final long fileSize;
        public final long downloadedSize;
        public final String localPath;
        public final boolean downloading;
        public final boolean downloaded;

        public Size(String type, int width, int height, int fileId, long fileSize,
                    long downloadedSize, String localPath, boolean downloading,
                    boolean downloaded) {
            this.type = safe(type);
            this.width = Math.max(0, width);
            this.height = Math.max(0, height);
            this.fileId = Math.max(0, fileId);
            this.fileSize = Math.max(0L, fileSize);
            this.downloadedSize = Math.max(0L, downloadedSize);
            this.localPath = safe(localPath);
            this.downloading = downloading;
            this.downloaded = downloaded;
        }
    }

    private static String safe(String value) { return value == null ? "" : value; }
}
