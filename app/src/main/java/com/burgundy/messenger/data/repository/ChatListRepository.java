package com.burgundy.messenger.data.repository;

import com.burgundy.messenger.model.ChatItem;

import java.util.Collections;
import java.util.List;

/** Operations used by the chat-list ViewModel to page official TDLib chat lists. */
public interface ChatListRepository {
    /** Optional synchronous snapshot; the listener remains the source of truth. */
    default List<ChatItem> getChats() { return Collections.emptyList(); }

    default void loadMoreMainChats() {}
    default void loadMoreArchivedChats() {}
    default void loadFolderChats(int folderId) {}
    default void loadMoreFolderChats(int folderId) {}
}
