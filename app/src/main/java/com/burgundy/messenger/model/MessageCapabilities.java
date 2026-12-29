package com.burgundy.messenger.model;

import org.json.JSONObject;

/** Server-authoritative actions available for a particular TDLib message at this moment. */
public final class MessageCapabilities {
    public final boolean canBeReplied;
    public final boolean canBeCopied;
    public final boolean canBePinned;
    public final boolean canBeSaved;
    public final boolean canMarkChecklistTasksAsDone;
    public final boolean canBeEdited;

    public MessageCapabilities(boolean canBeReplied, boolean canBeCopied,
                               boolean canBePinned, boolean canBeSaved,
                               boolean canMarkChecklistTasksAsDone, boolean canBeEdited) {
        this.canBeReplied = canBeReplied;
        this.canBeCopied = canBeCopied;
        this.canBePinned = canBePinned;
        this.canBeSaved = canBeSaved;
        this.canMarkChecklistTasksAsDone = canMarkChecklistTasksAsDone;
        this.canBeEdited = canBeEdited;
    }

    public static MessageCapabilities fromTdlib(JSONObject object) {
        if (object == null) return none();
        return new MessageCapabilities(
                object.optBoolean("can_be_replied"),
                object.optBoolean("can_be_copied"),
                object.optBoolean("can_be_pinned"),
                object.optBoolean("can_be_saved"),
                object.optBoolean("can_mark_tasks_as_done"),
                object.optBoolean("can_be_edited"));
    }

    public static MessageCapabilities none() {
        return new MessageCapabilities(false, false, false, false, false, false);
    }
}
