package com.burgundy.messenger.ui.conversation;

/** Builds the visible and accessible copy for a service message notice. */
public final class MessageServiceNoticePolicy {
    private static final String RELATED_ACTION = "Открыть связанное сообщение  ›";

    private MessageServiceNoticePolicy() { }

    public static Presentation present(String title, String subtitle, boolean hasRelatedMessageAction) {
        StringBuilder text = new StringBuilder(title == null ? "Системное событие" : title);
        if (subtitle != null && !subtitle.isEmpty()) text.append('\n').append(subtitle);
        if (hasRelatedMessageAction) text.append('\n').append(RELATED_ACTION);
        String visibleText = text.toString();
        String contentDescription = hasRelatedMessageAction
                ? visibleText + ". Нажмите, чтобы открыть связанное сообщение" : visibleText;
        return new Presentation(visibleText, contentDescription, hasRelatedMessageAction);
    }

    public static final class Presentation {
        public final String text;
        public final String contentDescription;
        public final boolean hasRelatedMessageAction;

        private Presentation(String text, String contentDescription, boolean hasRelatedMessageAction) {
            this.text = text;
            this.contentDescription = contentDescription;
            this.hasRelatedMessageAction = hasRelatedMessageAction;
        }
    }
}
