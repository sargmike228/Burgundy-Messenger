package com.burgundy.messenger.core;

import com.burgundy.messenger.BuildConfig;

/** Telegram API app credentials are injected at build time from Gradle properties or environment. */
public final class TelegramConfig {
    private TelegramConfig() {}

    public static final int API_ID = BuildConfig.TELEGRAM_API_ID;
    public static final String API_HASH = BuildConfig.TELEGRAM_API_HASH;
    public static final String APP_VERSION = BuildConfig.VERSION_NAME;
}
