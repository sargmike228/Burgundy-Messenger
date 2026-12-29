package com.burgundy.messenger.ui.conversation;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Small, bounded in-memory store for revealed text spoilers in the currently open chat.
 * Keys use TDLib UTF-16 entity offsets, matching Android String/Spannable indexing.
 */
public final class SpoilerStateStore {
    private static final int MAX_REVEALED = 512;

    private long activeChatId;
    private final Set<String> revealed = new LinkedHashSet<>();

    public synchronized void switchChat(long chatId) {
        if (activeChatId == chatId) return;
        activeChatId = chatId;
        revealed.clear();
    }

    public synchronized boolean isRevealed(long chatId, long messageId,
                                           int entityIndex, int offset, int length) {
        ensureChat(chatId);
        return revealed.contains(key(messageId, entityIndex, offset, length));
    }

    /** Toggles a spoiler and returns its new revealed state. */
    public synchronized boolean toggle(long chatId, long messageId,
                                        int entityIndex, int offset, int length) {
        ensureChat(chatId);
        String key = key(messageId, entityIndex, offset, length);
        if (!revealed.remove(key)) {
            revealed.add(key);
            while (revealed.size() > MAX_REVEALED) {
                String oldest = revealed.iterator().next();
                revealed.remove(oldest);
            }
            return true;
        }
        return false;
    }

    public synchronized void removeMessage(long chatId, long messageId) {
        ensureChat(chatId);
        String prefix = messageId + ":";
        revealed.removeIf(value -> value.startsWith(prefix));
    }

    public synchronized void clear() {
        revealed.clear();
        activeChatId = 0;
    }

    public synchronized int size() { return revealed.size(); }

    private void ensureChat(long chatId) {
        if (activeChatId != chatId) {
            activeChatId = chatId;
            revealed.clear();
        }
    }

    private static String key(long messageId, int entityIndex, int offset, int length) {
        return messageId + ":" + entityIndex + ":" + offset + ":" + length;
    }
}
