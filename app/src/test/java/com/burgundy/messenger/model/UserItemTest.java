package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.*;

public final class UserItemTest {
    @Test public void holdsBasicFields() {
        UserItem u = new UserItem(42L, "Alice", "Smith", "alice", true, false, false, false, 0, "online");
        assertEquals(42L, u.id);
        assertEquals("Alice", u.firstName);
        assertEquals("Smith", u.lastName);
        assertEquals("alice", u.username);
        assertTrue(u.isContact);
        assertFalse(u.isBot);
        assertFalse(u.isVerified);
        assertFalse(u.isPremium);
        assertEquals(0, u.statusExpires);
        assertEquals("online", u.status);
    }

    @Test public void displayNameCombines() {
        UserItem u = new UserItem(1L, "Bob", "Jones", "bob", false, false, false, false, 0, "");
        assertTrue(u.getDisplayName().contains("Bob"));
    }
}
