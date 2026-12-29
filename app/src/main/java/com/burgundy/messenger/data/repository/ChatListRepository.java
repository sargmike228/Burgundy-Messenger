package com.burgundy.messenger.data.repository;

import com.burgundy.messenger.model.ChatItem;

import java.util.List;

public interface ChatListRepository {
    List<ChatItem> getChats();
}
