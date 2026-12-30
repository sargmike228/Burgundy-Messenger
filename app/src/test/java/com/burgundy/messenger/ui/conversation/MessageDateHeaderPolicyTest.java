package com.burgundy.messenger.ui.conversation;

import org.junit.Test;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class MessageDateHeaderPolicyTest {
    private static final Locale ENGLISH = Locale.US;
    private static final Locale RUSSIAN = new Locale("ru", "RU");
    private static final TimeZone UTC = TimeZone.getTimeZone("UTC");

    @Test public void comparesLocalCalendarDaysAndMidnightBoundary() {
        long justBeforeMidnight = epochSeconds(UTC, ENGLISH, 2026, Calendar.JUNE, 14, 23, 59);
        long nextDay = epochSeconds(UTC, ENGLISH, 2026, Calendar.JUNE, 15, 0, 1);
        long sameDayMorning = epochSeconds(UTC, ENGLISH, 2026, Calendar.JUNE, 14, 8, 0);

        assertTrue(MessageDateHeaderPolicy.sameCalendarDay(justBeforeMidnight, sameDayMorning,
                UTC, ENGLISH));
        assertFalse(MessageDateHeaderPolicy.sameCalendarDay(justBeforeMidnight, nextDay,
                UTC, ENGLISH));
    }

    @Test public void usesInjectedTimeZoneWhenComparingDays() {
        long shortlyAfterUtcMidnight = epochSeconds(UTC, ENGLISH, 2026, Calendar.JANUARY, 2, 0, 30);
        long shortlyAfterNewYorkMidnight = epochSeconds(UTC, ENGLISH, 2026, Calendar.JANUARY, 2, 5, 0);
        TimeZone newYork = TimeZone.getTimeZone("America/New_York");

        assertTrue(MessageDateHeaderPolicy.sameCalendarDay(shortlyAfterUtcMidnight,
                shortlyAfterNewYorkMidnight, UTC, ENGLISH));
        assertFalse(MessageDateHeaderPolicy.sameCalendarDay(shortlyAfterUtcMidnight,
                shortlyAfterNewYorkMidnight, newYork, ENGLISH));
    }

    @Test public void formatsTodayAndYesterdayAcrossDaylightSavingBoundary() {
        TimeZone newYork = TimeZone.getTimeZone("America/New_York");
        long now = epochSeconds(newYork, RUSSIAN, 2026, Calendar.MARCH, 9, 0, 30);
        long today = epochSeconds(newYork, RUSSIAN, 2026, Calendar.MARCH, 9, 0, 15);
        long yesterday = epochSeconds(newYork, RUSSIAN, 2026, Calendar.MARCH, 8, 12, 0);

        assertEquals("Сегодня", MessageDateHeaderPolicy.format(today, now, newYork, RUSSIAN));
        assertEquals("Вчера", MessageDateHeaderPolicy.format(yesterday, now, newYork, RUSSIAN));
    }

    @Test public void formatsMonthAndYearWithExplicitLocaleAcrossYearBoundary() {
        long now = epochSeconds(UTC, RUSSIAN, 2026, Calendar.JANUARY, 1, 12, 0);
        long sameYear = epochSeconds(UTC, RUSSIAN, 2026, Calendar.JANUARY, 2, 12, 0);
        long previousYear = epochSeconds(UTC, RUSSIAN, 2025, Calendar.DECEMBER, 30, 12, 0);

        assertEquals("2 января", MessageDateHeaderPolicy.format(sameYear, now, UTC, RUSSIAN));
        assertEquals("30 декабря 2025",
                MessageDateHeaderPolicy.format(previousYear, now, UTC, RUSSIAN));
        assertEquals("2 January", MessageDateHeaderPolicy.format(sameYear, now, UTC, ENGLISH));
    }

    private static long epochSeconds(TimeZone timeZone, Locale locale, int year, int month,
                                    int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance(timeZone, locale);
        calendar.clear();
        calendar.set(year, month, day, hour, minute, 0);
        return calendar.getTimeInMillis() / 1000L;
    }
}
