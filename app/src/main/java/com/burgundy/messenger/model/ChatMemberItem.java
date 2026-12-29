package com.burgundy.messenger.model;

public final class ChatMemberItem {
    public final long userId;
    public final String name;
    public final String username;
    public final String status;

    public ChatMemberItem(long userId, String name, String username, String status) {
        this.userId = userId;
        this.name = name == null ? "" : name;
        this.username = username == null ? "" : username;
        this.status = status == null ? "" : status;
    }
}
