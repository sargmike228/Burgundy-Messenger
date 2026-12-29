package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public final class ChatMemberItemTest {
    @Test
    public void memberMetadataIsPreserved() {
        ChatMemberItem member = new ChatMemberItem(42, "Алексей Иванов",
                "alex", "Администратор");
        assertEquals(42, member.userId);
        assertEquals("Алексей Иванов", member.name);
        assertEquals("alex", member.username);
        assertEquals("Администратор", member.status);
    }

    @Test
    public void nullOptionalStringsAreNormalized() {
        ChatMemberItem member = new ChatMemberItem(7, null, null, null);
        assertEquals("", member.name);
        assertEquals("", member.username);
        assertEquals("", member.status);
    }
}
