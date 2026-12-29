package com.burgundy.messenger.data.repository;

import com.burgundy.messenger.core.TdLibManager;

/** Thin adapter which keeps TDLib list operations out of Activities and ViewModels. */
public final class TdLibChatListRepository implements ChatListRepository {
    private final TdLibManager tdLib;

    public TdLibChatListRepository(TdLibManager tdLib) {
        if (tdLib == null) throw new IllegalArgumentException("TdLibManager must not be null");
        this.tdLib = tdLib;
    }

    @Override public void loadMoreMainChats() { tdLib.loadMoreChats(false); }
    @Override public void loadMoreArchivedChats() { tdLib.loadMoreChats(true); }
    @Override public void loadFolderChats(int folderId) {
        if (folderId > 0) tdLib.loadChatFolderChats(folderId);
    }
    @Override public void loadMoreFolderChats(int folderId) {
        if (folderId > 0) tdLib.loadMoreChatsInFolder(folderId);
    }
}
