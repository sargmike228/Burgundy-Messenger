package com.burgundy.messenger.model;

public final class SessionItem {
    public final long id;
    public final String description;
    public final boolean current;
    public final boolean canTerminate;

    public SessionItem(long id, String description, boolean current, boolean canTerminate) {
        this.id = id;
        this.description = description;
        this.current = current;
        this.canTerminate = canTerminate;
    }
}
