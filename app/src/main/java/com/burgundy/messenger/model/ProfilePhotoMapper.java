package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Maps TDLib getUserProfilePhotos -> chatPhotos without conflating photo and file IDs. */
public final class ProfilePhotoMapper {
    private ProfilePhotoMapper() {}

    public static List<ProfilePhotoItem> fromResponse(long ownerUserId, int offset,
                                                       JSONObject response) {
        if (ownerUserId <= 0 || offset < 0 || response == null
                || !"chatPhotos".equals(response.optString("@type"))) {
            return Collections.emptyList();
        }
        JSONArray photos = response.optJSONArray("photos");
        if (photos == null) return Collections.emptyList();

        List<ProfilePhotoItem> result = new ArrayList<>();
        for (int i = 0; i < photos.length(); i++) {
            JSONObject photo = photos.optJSONObject(i);
            if (photo == null) continue;
            long photoId = photo.optLong("id");
            if (photoId <= 0) continue;

            List<ProfilePhotoItem.Size> sizes = new ArrayList<>();
            JSONArray sourceSizes = photo.optJSONArray("sizes");
            if (sourceSizes != null) {
                for (int j = 0; j < sourceSizes.length(); j++) {
                    JSONObject sourceSize = sourceSizes.optJSONObject(j);
                    if (sourceSize == null) continue;
                    JSONObject file = sourceSize.optJSONObject("photo");
                    if (file == null || file.optInt("id") <= 0) continue;
                    JSONObject local = file.optJSONObject("local");
                    sizes.add(new ProfilePhotoItem.Size(
                            sourceSize.optString("type"), sourceSize.optInt("width"),
                            sourceSize.optInt("height"), file.optInt("id"),
                            file.optLong("size"), local == null ? 0L
                                    : local.optLong("downloaded_prefix_size"),
                            local == null ? "" : local.optString("path"),
                            local != null && local.optBoolean("is_downloading_active"),
                            local != null && local.optBoolean("is_downloading_completed")));
                }
            }
            JSONObject minithumbnail = photo.optJSONObject("minithumbnail");
            String thumbnailData = minithumbnail == null ? "" : minithumbnail.optString("data");
            result.add(new ProfilePhotoItem(ownerUserId, photoId, photo.optLong("added_date"),
                    offset + i, thumbnailData, sizes));
        }
        return Collections.unmodifiableList(result);
    }

    /** Maps the separate user.profile_photo object, which getUserProfilePhotos omits. */
    public static ProfilePhotoItem fromProfilePhoto(long ownerUserId, JSONObject profilePhoto,
                                                      int position) {
        if (ownerUserId <= 0 || profilePhoto == null) return null;
        long photoId = profilePhoto.optLong("id");
        if (photoId <= 0) return null;
        List<ProfilePhotoItem.Size> sizes = new ArrayList<>();
        addProfileSize(sizes, "small", 160, profilePhoto.optJSONObject("small"));
        addProfileSize(sizes, "big", 640, profilePhoto.optJSONObject("big"));
        JSONObject minithumbnail = profilePhoto.optJSONObject("minithumbnail");
        String thumbnailData = minithumbnail == null ? "" : minithumbnail.optString("data");
        return new ProfilePhotoItem(ownerUserId, photoId, 0L, position, thumbnailData, sizes);
    }

    private static void addProfileSize(List<ProfilePhotoItem.Size> sizes, String type,
                                       int dimension, JSONObject file) {
        if (file == null || file.optInt("id") <= 0) return;
        JSONObject local = file.optJSONObject("local");
        sizes.add(new ProfilePhotoItem.Size(type, dimension, dimension, file.optInt("id"),
                file.optLong("size"), local == null ? 0L
                : local.optLong("downloaded_prefix_size"),
                local == null ? "" : local.optString("path"),
                local != null && local.optBoolean("is_downloading_active"),
                local != null && local.optBoolean("is_downloading_completed")));
    }
}
