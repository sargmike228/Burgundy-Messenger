package com.burgundy.messenger.model;

import org.junit.Test;
import static org.junit.Assert.*;

public class UserItemTest {
    @Test public void legacyConstructorProvidesSafeDefaults() {
        UserItem user = new UserItem(42L, "Alex", "alex", "Alex", "", "");
        assertEquals(42L, user.id);
        assertEquals("Статус недоступен", user.statusText);
        assertFalse(user.online);
        assertEquals(0, user.avatarFileId);
        assertEquals("", user.avatarPath);
    }

    @Test public void statusAndAvatarUpdatesReturnImmutableSnapshots() {
        UserItem original = new UserItem(42L, "Alex", "alex", "Alex", "", "",
                "был(а) недавно", false, 17, "");
        UserItem online = original.withStatus("в сети", true);
        UserItem photo = online.withAvatarPath("/cache/avatar.jpg");

        assertFalse(original.online);
        assertEquals("", original.avatarPath);
        assertTrue(online.online);
        assertEquals("в сети", online.statusText);
        assertEquals("/cache/avatar.jpg", photo.avatarPath);
        assertEquals(17, photo.avatarFileId);
        assertEquals(42L, photo.id);
    }

    @Test public void staleAvatarDownloadDoesNotReplaceCurrentPhoto() {
        UserItem current = new UserItem(42L, "Alex", "alex", "Alex", "", "",
                "в сети", true, 23, "");

        UserItem staleResult = current.withAvatarPath(17, "/cache/old-avatar.jpg");
        UserItem currentResult = current.withAvatarPath(23, "/cache/current-avatar.jpg");

        assertSame(current, staleResult);
        assertEquals("", staleResult.avatarPath);
        assertEquals("/cache/current-avatar.jpg", currentResult.avatarPath);
        assertEquals(23, currentResult.avatarFileId);
    }

    @Test public void nullStringValuesAreNormalized() {
        UserItem user = new UserItem(1L, null, null, null, null, null,
                null, false, -4, null);
        assertEquals("", user.name);
        assertEquals("", user.username);
        assertEquals("", user.phoneNumber);
        assertEquals("Статус недоступен", user.statusText);
        assertEquals(0, user.avatarFileId);
    }
}
