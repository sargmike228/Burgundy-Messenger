package com.burgundy.messenger.model;

/** Immutable snapshot of a Telegram user used by contacts and profile surfaces. */
public final class UserItem {
    public final long id;
    public final String name;
    public final String username;
    public final String firstName;
    public final String lastName;
    public final String phoneNumber;
    public final String statusText;
    public final boolean online;
    public final int avatarFileId;
    public final String avatarPath;

    public UserItem(long id, String name, String username, String firstName,
                    String lastName, String phoneNumber) {
        this(id, name, username, firstName, lastName, phoneNumber,
                "Статус недоступен", false, 0, "");
    }

    public UserItem(long id, String name, String username, String firstName,
                    String lastName, String phoneNumber, String statusText,
                    boolean online, int avatarFileId, String avatarPath) {
        this.id = id;
        this.name = safe(name);
        this.username = safe(username);
        this.firstName = safe(firstName);
        this.lastName = safe(lastName);
        this.phoneNumber = safe(phoneNumber);
        this.statusText = safe(statusText).isEmpty() ? "Статус недоступен" : safe(statusText);
        this.online = online;
        this.avatarFileId = Math.max(0, avatarFileId);
        this.avatarPath = safe(avatarPath);
    }

    public UserItem withAvatarPath(String path) {
        return new UserItem(id, name, username, firstName, lastName, phoneNumber,
                statusText, online, avatarFileId, path);
    }

    /** Applies a downloaded path only when it still belongs to this user's current Telegram photo. */
    public UserItem withAvatarPath(int sourceFileId, String path) {
        if (sourceFileId != avatarFileId) return this;
        return withAvatarPath(path);
    }

    public UserItem withStatus(String status, boolean isOnline) {
        return new UserItem(id, name, username, firstName, lastName, phoneNumber,
                status, isOnline, avatarFileId, avatarPath);
    }

    private static String safe(String value) { return value == null ? "" : value; }
}
