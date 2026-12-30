package com.burgundy.messenger.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Merges TDLib history pages with the separately fetched current profile_photo. */
public final class ProfilePhotoPageMerger {
    private ProfilePhotoPageMerger() {}

    public static Result merge(int offset, List<ProfilePhotoItem> historyPage,
                               ProfilePhotoItem currentPhoto, int serverTotalCount,
                               boolean currentPhotoWasPrepended) {
        int safeOffset = Math.max(0, offset);
        List<ProfilePhotoItem> merged = new ArrayList<>(historyPage == null
                ? Collections.emptyList() : historyPage);
        boolean prepended = currentPhotoWasPrepended;
        if (safeOffset == 0) {
            boolean alreadyInHistory = false;
            if (currentPhoto != null) {
                for (ProfilePhotoItem photo : merged) {
                    if (photo != null && photo.photoId == currentPhoto.photoId) {
                        alreadyInHistory = true;
                        break;
                    }
                }
            }
            prepended = currentPhoto != null && !alreadyInHistory;
            if (prepended) {
                merged.add(0, currentPhoto.withPosition(0));
                for (int i = 1; i < merged.size(); i++) {
                    merged.set(i, merged.get(i).withPosition(merged.get(i).position + 1));
                }
            }
        } else if (prepended) {
            for (int i = 0; i < merged.size(); i++) {
                ProfilePhotoItem photo = merged.get(i);
                if (photo != null) merged.set(i, photo.withPosition(photo.position + 1));
            }
        }
        int count = Math.max(0, serverTotalCount) + (prepended ? 1 : 0);
        return new Result(merged, prepended, count);
    }

    public static final class Result {
        public final List<ProfilePhotoItem> photos;
        public final boolean currentPhotoPrepended;
        public final int displayCount;

        private Result(List<ProfilePhotoItem> photos, boolean currentPhotoPrepended,
                       int displayCount) {
            this.photos = Collections.unmodifiableList(new ArrayList<>(photos));
            this.currentPhotoPrepended = currentPhotoPrepended;
            this.displayCount = displayCount;
        }
    }
}
