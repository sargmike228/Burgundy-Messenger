package com.burgundy.messenger.model;

public final class MessageItem {
    public final long id;
    public final String text;
    public final String time;
    public final boolean outgoing;
    public MessageItem(long id, String text, String time, boolean outgoing) {
        this.id = id; this.text = text; this.time = time; this.outgoing = outgoing;
    }
}
