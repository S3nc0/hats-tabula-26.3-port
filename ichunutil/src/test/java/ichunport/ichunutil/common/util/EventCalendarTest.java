/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Calendar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EventCalendarTest
{
    @AfterEach
    void restoreCurrentDate()
    {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        EventCalendar.checkDate(calendar);
    }

    @Test
    void testHolidayDates()
    {
        // New Year: Jan 1
        EventCalendar.checkDate(LocalDate.of(2026, 1, 1));
        assertEquals(1, EventCalendar.day);
        assertTrue(EventCalendar.isNewYear());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isValentinesDay());
        assertFalse(EventCalendar.isPgBirthday());
        assertFalse(EventCalendar.isAFDay());
        assertFalse(EventCalendar.isHalloween());
        assertFalse(EventCalendar.isChristmas());

        // Valentine's Day: Feb 14
        EventCalendar.checkDate(LocalDate.of(2026, 2, 14));
        assertEquals(14, EventCalendar.day);
        assertTrue(EventCalendar.isValentinesDay());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isNewYear());

        // PG Birthday: Mar 9
        EventCalendar.checkDate(LocalDate.of(2026, 3, 9));
        assertEquals(9, EventCalendar.day);
        assertTrue(EventCalendar.isPgBirthday());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isValentinesDay());

        // April Fools' Day: Apr 1
        EventCalendar.checkDate(LocalDate.of(2026, 4, 1));
        assertEquals(1, EventCalendar.day);
        assertTrue(EventCalendar.isAFDay());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isPgBirthday());

        // Halloween: Oct 31
        EventCalendar.checkDate(LocalDate.of(2026, 10, 31));
        assertEquals(31, EventCalendar.day);
        assertTrue(EventCalendar.isHalloween());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isAFDay());

        // Christmas: Dec 25
        EventCalendar.checkDate(LocalDate.of(2026, 12, 25));
        assertEquals(25, EventCalendar.day);
        assertTrue(EventCalendar.isChristmas());
        assertTrue(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isHalloween());
    }

    @Test
    void testNonEventDates()
    {
        EventCalendar.checkDate(LocalDate.of(2026, 7, 15));
        assertEquals(15, EventCalendar.day);
        assertFalse(EventCalendar.isEventDay());
        assertFalse(EventCalendar.isNewYear());
        assertFalse(EventCalendar.isValentinesDay());
        assertFalse(EventCalendar.isPgBirthday());
        assertFalse(EventCalendar.isAFDay());
        assertFalse(EventCalendar.isHalloween());
        assertFalse(EventCalendar.isChristmas());

        EventCalendar.checkDate(LocalDate.of(2026, 11, 20));
        assertEquals(20, EventCalendar.day);
        assertFalse(EventCalendar.isEventDay());
    }
}
