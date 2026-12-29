package com.burgundy.messenger.ui.conversation;

import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Allow-list for links that can be launched directly from untrusted message text. */
public final class MessageLinkPolicy {
    private MessageLinkPolicy() {}

    public static boolean isAllowed(String raw) {
        if (raw == null || raw.trim().isEmpty()) return false;
        String normalized = raw.trim();
        if (normalized.regionMatches(true, 0, "tel:", 0, 4)) {
            return normalizePhoneNumber(normalized.substring(4)) != null;
        }
        try {
            URI uri = new URI(normalized);
            String scheme = uri.getScheme();
            if (scheme == null || scheme.isEmpty()) return false;
            switch (scheme.toLowerCase(Locale.ROOT)) {
                case "http":
                case "https":
                    return uri.getHost() != null && !uri.getHost().isEmpty()
                            && uri.getUserInfo() == null;
                case "tg":
                    return uri.getHost() != null && !uri.getHost().isEmpty()
                            && uri.getUserInfo() == null;
                case "mailto":
                    // Message entities are plain addresses. Reject headers/parameters and
                    // encoded CR/LF rather than handing arbitrary mailto payloads to apps.
                    String email = uri.getSchemeSpecificPart();
                    return email != null && normalizeEmailAddress(email) != null
                            && uri.getRawFragment() == null;
                default:
                    return false;
            }
        } catch (URISyntaxException | IllegalArgumentException ignored) {
            return false;
        }
    }

    /** Returns an ACTION_DIAL-safe number, or null when the entity is malformed. */
    public static String normalizePhoneNumber(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.regionMatches(true, 0, "tel:", 0, 4)) value = value.substring(4);
        if (value.isEmpty() || value.length() > 32) return null;

        StringBuilder digits = new StringBuilder(16);
        boolean plus = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            } else if (c == '+' && digits.length() == 0 && !plus) {
                plus = true;
            } else if (c == ' ' || c == '-' || c == '.' || c == '(' || c == ')' || c == '\t') {
                // Formatting characters are intentionally discarded.
            } else {
                return null;
            }
        }
        if (digits.length() < 5 || digits.length() > 15) return null;
        return plus ? "+" + digits : digits.toString();
    }

    /** Returns a normalized plain email address, or null when unsafe/invalid. */
    public static String normalizeEmailAddress(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.isEmpty() || value.length() > 254
                || value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0
                || value.indexOf('%') >= 0 || value.indexOf('?') >= 0
                || value.indexOf('#') >= 0 || value.indexOf('/') >= 0) return null;
        int at = value.indexOf('@');
        if (at <= 0 || at != value.lastIndexOf('@') || at > 64 || at == value.length() - 1) return null;
        String local = value.substring(0, at);
        if (local.startsWith(".") || local.endsWith(".") || local.contains("..")) return null;
        if (!local.matches("[A-Za-z0-9.!#$&'*+/=?^_`{|}~-]+")) return null;

        String domain;
        try {
            domain = IDN.toASCII(value.substring(at + 1), IDN.USE_STD3_ASCII_RULES)
                    .toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException invalidDomain) {
            return null;
        }
        if (domain.length() > 253 || !domain.contains(".")) return null;
        String[] labels = domain.split("\\.", -1);
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63 || label.startsWith("-")
                    || label.endsWith("-") || !label.matches("[a-z0-9-]+")) return null;
        }
        String topLevel = labels[labels.length - 1];
        if (topLevel.length() < 2) return null;
        return local + "@" + domain;
    }
}
