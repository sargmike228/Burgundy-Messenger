package com.burgundy.messenger.ui.conversation;

/** Presentation mapping from a message delivery state to its compact time-row mark. */
public final class MessageDeliveryMarkPolicy {
    private MessageDeliveryMarkPolicy() { }

    public static String marker(boolean outgoing, String deliveryState) {
        String state = deliveryState == null ? "" : deliveryState;
        if ("sending".equals(state)) return "  ◌";
        if (state.startsWith("failed")) return "  !";
        if ("read".equals(state)) return "  ✓✓";
        return outgoing ? "  ✓" : "";
    }
}
