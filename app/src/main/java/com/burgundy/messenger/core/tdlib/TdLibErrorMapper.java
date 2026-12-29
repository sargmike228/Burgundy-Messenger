package com.burgundy.messenger.core.tdlib;

import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts TDLib's machine-oriented errors into stable UI classifications and messages. */
public final class TdLibErrorMapper {
    private static final Pattern WAIT_SECONDS = Pattern.compile(
            "(?:FLOOD_WAIT|SLOWMODE_WAIT)_([0-9]+)", Pattern.CASE_INSENSITIVE);

    public enum Kind {
        NONE,
        FLOOD_WAIT,
        NOT_FOUND,
        AUTHENTICATION,
        PERMISSION,
        NETWORK,
        GENERAL
    }

    public static final class Result {
        public final Kind kind;
        public final int code;
        public final long retryAfterSeconds;
        public final String userMessage;
        public final boolean expected;

        private Result(Kind kind, int code, long retryAfterSeconds,
                       String userMessage, boolean expected) {
            this.kind = kind;
            this.code = code;
            this.retryAfterSeconds = retryAfterSeconds;
            this.userMessage = userMessage;
            this.expected = expected;
        }
    }

    private TdLibErrorMapper() { }

    public static Result map(JSONObject error) {
        int code = error == null ? 0 : error.optInt("code");
        String message = error == null ? "" : error.optString("message", "");
        String upper = message.toUpperCase(java.util.Locale.ROOT);

        if (code == 404 || code == 406) {
            return new Result(Kind.NONE, code, 0, "", true);
        }

        Matcher wait = WAIT_SECONDS.matcher(message);
        if (wait.find()) {
            long seconds;
            try { seconds = Long.parseLong(wait.group(1)); }
            catch (NumberFormatException ignored) { seconds = 0; }
            String suffix = seconds > 0 ? " Повторите через " + seconds + " сек." : " Повторите позже.";
            return new Result(Kind.FLOOD_WAIT, code, seconds,
                    "Telegram временно ограничил частоту запросов." + suffix, false);
        }
        if (code == 429 || upper.contains("TOO MANY REQUESTS")) {
            return new Result(Kind.FLOOD_WAIT, code, 0,
                    "Telegram временно ограничил частоту запросов. Повторите позже.", false);
        }
        if (code == 401 || upper.contains("AUTH_KEY_UNREGISTERED")
                || upper.contains("SESSION_REVOKED") || upper.contains("AUTH_KEY_INVALID")) {
            return new Result(Kind.AUTHENTICATION, code, 0,
                    "Сессия Telegram больше не действительна. Пройдите авторизацию заново.", false);
        }
        if (code == 403 || upper.contains("WRITE_FORBIDDEN")
                || upper.contains("USER_BANNED") || upper.contains("CHAT_ADMIN_REQUIRED")) {
            return new Result(Kind.PERMISSION, code, 0,
                    "У вас нет разрешения выполнить это действие в данном чате.", false);
        }
        if (upper.contains("NETWORK") || upper.contains("CONNECTION")
                || upper.contains("TIMEOUT") || upper.contains("SERVER_ERROR")) {
            return new Result(Kind.NETWORK, code, 0,
                    "Не удалось связаться с Telegram. Проверьте подключение и повторите попытку.", false);
        }
        if (upper.contains("NOT FOUND") || upper.contains("MESSAGE_ID_INVALID")
                || upper.contains("CHAT_ID_INVALID") || upper.contains("USER_ID_INVALID")) {
            return new Result(Kind.NOT_FOUND, code, 0,
                    "Запрошенный объект больше недоступен.", false);
        }
        String safe = message == null || message.trim().isEmpty()
                ? "Telegram не смог выполнить запрос." : message;
        return new Result(Kind.GENERAL, code, 0, safe, false);
    }
}
