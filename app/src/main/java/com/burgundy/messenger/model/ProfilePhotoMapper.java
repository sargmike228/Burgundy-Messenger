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
}
