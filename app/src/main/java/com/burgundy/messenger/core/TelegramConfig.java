package com.burgundy.messenger.core;

/**
 * Telegram API credentials.
 * Values are injected at build time from local.properties / CI secrets.
 */
public final class TelegramConfig {
    private TelegramConfig() {}

    public static final int API_ID = Integer.parseInt(
            System.getProperty("burgundy.telegram.apiId", "0"));
    public static final String API_HASH =
            System.getProperty("burgundy.telegram.apiHash", "");
}
