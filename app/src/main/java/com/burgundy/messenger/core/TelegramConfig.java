package com.burgundy.messenger.core;

import com.burgundy.messenger.BuildConfig;

/**
 * Telegram API credentials and application metadata.
 * Credentials are injected into BuildConfig by the Gradle build.
 */
public final class TelegramConfig {
    private TelegramConfig() {}

    public static final int API_ID = BuildConfig.TELEGRAM_API_ID;
    public static final String API_HASH = BuildConfig.TELEGRAM_API_HASH;
    public static final String APP_VERSION = BuildConfig.VERSION_NAME;
}
