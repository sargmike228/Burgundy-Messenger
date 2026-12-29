package com.burgundy.messenger.model;

public final class UserItem {
    public final long id;
    public final String name;
    public final String username;
    public final String firstName;
    public final String lastName;
    public final String phoneNumber;

    public UserItem(long id, String name, String username, String firstName, String lastName, String phoneNumber) {
        this.id = id;
        this.name = name;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phoneNumber = phoneNumber;
    }
}
