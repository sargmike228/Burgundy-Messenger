package com.burgundy.messenger.ui.conversation;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** Pure, deterministic date-divider rules for conversation messages. */
public final class MessageDateHeaderPolicy {
    private MessageDateHeaderPolicy() { }

    public static boolean sameCalendarDay(long firstEpochSeconds, long secondEpochSeconds,
                                          TimeZone timeZone, Locale locale) {
        Calendar first = Calendar.getInstance(timeZone, locale);
        Calendar second = Calendar.getInstance(timeZone, locale);
        first.setTimeInMillis(firstEpochSeconds * 1000L);
        second.setTimeInMillis(secondEpochSeconds * 1000L);
        return first.get(Calendar.ERA) == second.get(Calendar.ERA)
                && first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    public static String format(long messageEpochSeconds, long nowEpochSeconds,
                                TimeZone timeZone, Locale locale) {
        Calendar messageDate = Calendar.getInstance(timeZone, locale);
        messageDate.setTimeInMillis(messageEpochSeconds * 1000L);
        Calendar today = Calendar.getInstance(timeZone, locale);
        today.setTimeInMillis(nowEpochSeconds * 1000L);

        if (sameCalendarDay(messageEpochSeconds, nowEpochSeconds, timeZone, locale)) return "Сегодня";
        Calendar yesterday = (Calendar) today.clone();
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameCalendarDay(messageEpochSeconds, yesterday.getTimeInMillis() / 1000L,
                timeZone, locale)) return "Вчера";

        String pattern = messageDate.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                ? "d MMMM" : "d MMMM yyyy";
        SimpleDateFormat formatter = new SimpleDateFormat(pattern, locale);
        formatter.setTimeZone(timeZone);
        return formatter.format(messageDate.getTime());
    }
}
