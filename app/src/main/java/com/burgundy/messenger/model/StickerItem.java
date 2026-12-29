package com.burgundy.messenger.model;

public final class StickerItem {
    public final int fileId;
    public final String emoji;
    public final int width;
    public final int height;

    public StickerItem(int fileId, String emoji, int width, int height) {
        this.fileId = fileId;
        this.emoji = emoji == null ? "" : emoji;
        this.width = width;
        this.height = height;
    }
}
