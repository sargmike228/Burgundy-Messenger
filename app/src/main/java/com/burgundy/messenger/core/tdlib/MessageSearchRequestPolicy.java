package com.burgundy.messenger.core.tdlib;

/** Guards global-search callbacks against closed screens and superseded requests. */
public final class MessageSearchRequestPolicy {
    private MessageSearchRequestPolicy() { }

    public static boolean isCurrentRequest(boolean visible, long currentGeneration,
                                           long requestGeneration, String currentQuery,
                                           String requestQuery) {
        return visible && currentGeneration == requestGeneration
                && currentQuery != null && currentQuery.equals(requestQuery);
    }
}
