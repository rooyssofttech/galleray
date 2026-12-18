package com.amitbharat.gallery.utils;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class DateUtils {
    private static final long DAY_MS = 24L * 60L * 60L * 1000L;

    private static final ThreadLocal<SimpleDateFormat> DATE_FORMAT = ThreadLocal.withInitial(
            () -> new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> DATE_TIME_FORMAT = ThreadLocal.withInitial(
            () -> new SimpleDateFormat("MMM dd, yyyy, hh:mm a", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> TIME_FORMAT = ThreadLocal.withInitial(
            () -> new SimpleDateFormat("hh:mm a", Locale.getDefault()));
    private static final ThreadLocal<Date> REUSABLE_DATE = ThreadLocal.withInitial(Date::new);

    private static final int MAX_CACHE_ENTRIES = 512;
    private static final Map<Long, String> DAY_STRING_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<Long, String>(MAX_CACHE_ENTRIES, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, String> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            });
    private static volatile long cachedTodayStartMs = -1L;
    private static volatile long cachedYesterdayStartMs = -1L;
    private static volatile long cachedTomorrowStartMs = -1L;
    private static volatile int cachedTzOffset = Integer.MIN_VALUE;

    private static void ensureDayBounds() {
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        int offset = tz.getOffset(now);
        if (now >= cachedTomorrowStartMs || offset != cachedTzOffset) {
            synchronized (DateUtils.class) {
                now = System.currentTimeMillis();
                tz = TimeZone.getDefault();
                offset = tz.getOffset(now);
                if (now >= cachedTomorrowStartMs || offset != cachedTzOffset) {
                    Calendar cal = Calendar.getInstance();
                    cal.setTimeInMillis(now);
                    cal.set(Calendar.HOUR_OF_DAY, 0);
                    cal.set(Calendar.MINUTE, 0);
                    cal.set(Calendar.SECOND, 0);
                    cal.set(Calendar.MILLISECOND, 0);
                    long todayStart = cal.getTimeInMillis();
                    cal.add(Calendar.DAY_OF_YEAR, 1);
                    cachedTomorrowStartMs = cal.getTimeInMillis();
                    cal.add(Calendar.DAY_OF_YEAR, -2);
                    cachedYesterdayStartMs = cal.getTimeInMillis();
                    cachedTodayStartMs = todayStart;
                    cachedTzOffset = offset;
                    DAY_STRING_CACHE.clear();
                }
            }
        }
    }

    public static String formatDate(long millis) {
        if (millis <= 0) return "";
        ensureDayBounds();
        if (millis >= cachedTodayStartMs && millis < cachedTomorrowStartMs) {
            return "Today";
        }
        if (millis >= cachedYesterdayStartMs && millis < cachedTodayStartMs) {
            return "Yesterday";
        }

        long dayKey = (millis + cachedTzOffset) / DAY_MS;
        String cached = DAY_STRING_CACHE.get(dayKey);
        if (cached != null) {
            return cached;
        }

        Date date = REUSABLE_DATE.get();
        date.setTime(millis);
        String formatted = DATE_FORMAT.get().format(date);
        DAY_STRING_CACHE.put(dayKey, formatted);
        return formatted;
    }

    public static String formatDateTime(long millis) {
        if (millis <= 0) return "";
        Date date = REUSABLE_DATE.get();
        date.setTime(millis);
        return DATE_TIME_FORMAT.get().format(date);
    }

    public static String formatTime(long millis) {
        if (millis <= 0) return "";
        Date date = REUSABLE_DATE.get();
        date.setTime(millis);
        return TIME_FORMAT.get().format(date);
    }
}
