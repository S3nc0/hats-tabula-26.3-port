/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.util;

import java.time.LocalDate;
import java.util.Calendar;

import static java.util.Calendar.APRIL;
import static java.util.Calendar.DECEMBER;
import static java.util.Calendar.FEBRUARY;
import static java.util.Calendar.JANUARY;
import static java.util.Calendar.MARCH;
import static java.util.Calendar.OCTOBER;

public class EventCalendar
{
    private static boolean isNewYear; // 1/1
    private static boolean isValentinesDay; // 14/2
    private static boolean isPgBirthday; // 9/3
    private static boolean isAFDay; // 1/4
    private static boolean isHalloween; // 31/10
    private static boolean isChristmas; // 25/12

    public static int day;

    static
    {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(System.currentTimeMillis());
        checkDate(calendar);
    }

    public static void checkDate(Calendar calendar)
    {
        checkDate(calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
    }

    public static void checkDate(LocalDate date)
    {
        // LocalDate month is 1-indexed (1 = January), Calendar month is 0-indexed (0 = JANUARY)
        checkDate(date.getMonthValue() - 1, date.getDayOfMonth());
    }

    public static void checkDate(int calendarMonth, int dayOfMonth)
    {
        isNewYear = false;
        isValentinesDay = false;
        isPgBirthday = false;
        isAFDay = false;
        isHalloween = false;
        isChristmas = false;

        day = dayOfMonth;

        switch(calendarMonth)
        {
            case JANUARY:
            {
                if(day == 1)
                {
                    isNewYear = true;
                }
                break;
            }
            case FEBRUARY:
            {
                if(day == 14)
                {
                    isValentinesDay = true;
                }
                break;
            }
            case MARCH:
            {
                if(day == 9)
                {
                    isPgBirthday = true;
                }
                break;
            }
            case APRIL:
            {
                if(day == 1)
                {
                    isAFDay = true;
                }
                break;
            }
            case OCTOBER:
            {
                if(day == 31)
                {
                    isHalloween = true;
                }
                break;
            }
            case DECEMBER:
            {
                if(day == 25)
                {
                    isChristmas = true;
                }
                break;
            }
            default:
                break;
        }
    }

    public static boolean isEventDay()
    {
        return isNewYear() || isValentinesDay() || isPgBirthday() || isAFDay() || isHalloween() || isChristmas();
    }

    public static boolean isNewYear()
    {
        return isNewYear;
    }

    public static boolean isValentinesDay()
    {
        return isValentinesDay;
    }

    public static boolean isPgBirthday()
    {
        return isPgBirthday;
    }

    public static boolean isAFDay()
    {
        return isAFDay;
    }

    public static boolean isHalloween()
    {
        return isHalloween;
    }

    public static boolean isChristmas()
    {
        return isChristmas;
    }
}
