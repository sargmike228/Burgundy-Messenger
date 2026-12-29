package com.burgundy.messenger.model;

public final class TextEntity {
    public final int offset;
    public final int length;
    public final String type;
    public final String argument;

    public TextEntity(int offset, int length, String type, String argument) {
        this.offset = offset;
        this.length = length;
        this.type = type;
        this.argument = argument;
    }
}
