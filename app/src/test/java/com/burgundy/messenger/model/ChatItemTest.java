package com.burgundy.messenger.model;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class ChatItemTest {
    @Test
    public void privateChatIsNotGroupOrChannel() {
        ChatItem chat = new ChatItem(1, "Alice", "Hi", "12:00", 2, 100, false, false, 42, false, false);
        assertFalse(chat.group);
        assertFalse(chat.channel);
    }

    @Test
    public void groupAndChannelFlagsAreIndependent() {
        ChatItem group = new ChatItem(2, "Team", "Update", "12:01", 0, 101, true, false, 0, false, false);
        ChatItem channel = new ChatItem(3, "News", "Post", "12:02", 1, 102, true, true, 0, false, true);
        assertTrue(group.group);
        assertFalse(group.channel);
        assertTrue(channel.group);
        assertTrue(channel.channel);
    }
}
