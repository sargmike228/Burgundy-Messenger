package com.burgundy.messenger.model;

public final class StoryItem {
    public final int id;
    public final long date;
    public final String caption;
    public final String contentType;
    public final int fileId;

    public StoryItem(int id, long date, String caption, String contentType, int fileId) {
        this.id = id;
        this.date = date;
        this.caption = caption == null ? "" : caption;
        this.contentType = contentType == null ? "" : contentType;
        this.fileId = fileId;
    }
}
