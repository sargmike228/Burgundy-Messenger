package com.burgundy.messenger.data.repository;

/** Server-backed paging operations for the official TDLib chat lists. */
public interface ChatListRepository {
    void loadMoreMainChats();
    void loadMoreArchivedChats();
    void loadFolderChats(int folderId);
    void loadMoreFolderChats(int folderId);
}
