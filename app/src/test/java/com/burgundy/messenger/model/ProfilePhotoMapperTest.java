package com.burgundy.messenger.model;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.Assert.*;

public final class ProfilePhotoMapperTest {
    private JSONObject fixture(String name) throws Exception {
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(
                "tdlib/profile-photos/" + name)) {
            assertNotNull("fixture not found: " + name, input);
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    @Test public void mapsServerPhotoIdSeparatelyFromFileIdsAndKeepsPaginationPosition()
            throws Exception {
        List<ProfilePhotoItem> photos = ProfilePhotoMapper.fromResponse(77L, 30,
                fixture("page_first.json"));

        assertEquals(2, photos.size());
        ProfilePhotoItem first = photos.get(0);
        assertEquals(77L, first.ownerUserId);
        assertEquals(9000000001L, first.photoId);
        assertEquals(1700000000L, first.addedDate);
        assertEquals(30, first.position);
        assertEquals("AQID", first.minithumbnailBase64);
        assertEquals(2, first.sizes.size());
        assertTrue(first.available);
        assertEquals(101, first.sizes.get(0).fileId);
        assertEquals(9000000001L, first.photoId);
        assertEquals(160, first.sizes.get(0).width);
        assertEquals(160, first.sizes.get(0).height);
        assertEquals("/cache/profile-small.jpg", first.sizes.get(0).localPath);
        assertTrue(first.sizes.get(0).downloaded);
        assertFalse(first.sizes.get(0).downloading);
        assertEquals(102, first.sizes.get(1).fileId);
        assertFalse(first.sizes.get(1).downloaded);

        ProfilePhotoItem second = photos.get(1);
        assertEquals(9000000002L, second.photoId);
        assertEquals(31, second.position);
        assertEquals(201, second.sizes.get(0).fileId);
        assertTrue(second.sizes.get(0).downloading);
        assertTrue(second.available);
        assertEquals(3, fixture("page_first.json").getInt("total_count"));
    }

    @Test public void skipsInvalidRowsWithoutCollapsingServerPositions() throws Exception {
        JSONObject response = new JSONObject().put("@type", "chatPhotos")
                .put("total_count", 2)
                .put("photos", new JSONArray().put(JSONObject.NULL)
                        .put(new JSONObject().put("@type", "chatPhoto")
                                .put("id", 42L).put("added_date", 7)
                                .put("sizes", new JSONArray())));
        List<ProfilePhotoItem> photos = ProfilePhotoMapper.fromResponse(5L, 8, response);
        assertEquals(1, photos.size());
        assertEquals(9, photos.get(0).position);
        assertEquals(42L, photos.get(0).photoId);
        assertFalse(photos.get(0).available);
    }

    @Test public void invalidResponseOrOwnerReturnsEmptyList() throws Exception {
        assertTrue(ProfilePhotoMapper.fromResponse(1L, 0, null).isEmpty());
        assertTrue(ProfilePhotoMapper.fromResponse(0L, 0, fixture("page_first.json")).isEmpty());
        assertTrue(ProfilePhotoMapper.fromResponse(1L, 0,
                new JSONObject().put("@type", "ok")).isEmpty());
    }

    @Test public void mapsCurrentProfilePhotoAndKeepsPhotoIdSeparateFromFileIds()
            throws Exception {
        ProfilePhotoItem current = ProfilePhotoMapper.fromProfilePhoto(77L,
                fixture("current_profile_photo.json"), 0);

        assertNotNull(current);
        assertEquals(7000000007L, current.photoId);
        assertEquals(77L, current.ownerUserId);
        assertEquals(0, current.position);
        assertEquals("BAUG", current.minithumbnailBase64);
        assertEquals(2, current.sizes.size());
        assertEquals(701, current.sizes.get(0).fileId);
        assertEquals("/cache/current-small.jpg", current.sizes.get(0).localPath);
        assertTrue(current.sizes.get(0).downloaded);
        assertEquals(702, current.sizes.get(1).fileId);
        assertFalse(current.sizes.get(1).downloaded);
        assertNotEquals(current.photoId, (long) current.sizes.get(0).fileId);
    }

    @Test public void prependsCurrentPhotoAndShiftsHistoryCountAndPositionsOnce()
            throws Exception {
        JSONObject response = fixture("page_first.json");
        List<ProfilePhotoItem> history = ProfilePhotoMapper.fromResponse(77L, 0, response);
        ProfilePhotoItem current = ProfilePhotoMapper.fromProfilePhoto(77L,
                fixture("current_profile_photo.json"), 0);

        ProfilePhotoPageMerger.Result first = ProfilePhotoPageMerger.merge(
                0, history, current, response.getInt("total_count"), false);
        assertTrue(first.currentPhotoPrepended);
        assertEquals(4, first.displayCount);
        assertEquals(3, first.photos.size());
        assertEquals(current.photoId, first.photos.get(0).photoId);
        assertEquals(0, first.photos.get(0).position);
        assertEquals(9000000001L, first.photos.get(1).photoId);
        assertEquals(1, first.photos.get(1).position);
        assertEquals(2, first.photos.get(2).position);

        ProfilePhotoPageMerger.Result next = ProfilePhotoPageMerger.merge(
                2, ProfilePhotoMapper.fromResponse(77L, 2, response), current,
                response.getInt("total_count"), first.currentPhotoPrepended);
        assertEquals(4, next.displayCount);
        assertEquals(3, next.photos.get(0).position);
    }

    @Test public void doesNotDoubleCountCurrentPhotoAlreadyInHistory() throws Exception {
        JSONObject response = fixture("page_first.json");
        List<ProfilePhotoItem> history = ProfilePhotoMapper.fromResponse(77L, 0, response);

        ProfilePhotoPageMerger.Result result = ProfilePhotoPageMerger.merge(
                0, history, history.get(0), response.getInt("total_count"), false);

        assertFalse(result.currentPhotoPrepended);
        assertEquals(3, result.displayCount);
        assertEquals(history.size(), result.photos.size());
        assertEquals(0, result.photos.get(0).position);
        assertEquals(1, result.photos.get(1).position);
    }
}
