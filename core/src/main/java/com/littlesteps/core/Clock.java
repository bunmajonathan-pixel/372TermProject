package com.littlesteps.core;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Time source for every rule. The demo can shift it forward by whole days
 * (for example to show the tuition grace period ending) without touching the device clock.
 */
public class Clock {
    private long offsetDays;

    public void setOffsetDays(long days) { this.offsetDays = days; }
    public long getOffsetDays() { return offsetDays; }

    public LocalDateTime now() { return LocalDateTime.now().plusDays(offsetDays).withNano(0); }
    public LocalDate today() { return now().toLocalDate(); }

    public String nowIso() { return now().toString(); }
    public String todayIso() { return today().toString(); }

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MMM d", Locale.US);
    private static final DateTimeFormatter CHIP = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US);

    public static String timeLabel(String iso) {
        if (iso == null || iso.isEmpty()) return null;
        if (iso.length() <= 8 && iso.contains(":") && !iso.contains("T")) return LocalTime.parse(iso).format(TIME);
        return LocalDateTime.parse(iso).format(TIME);
    }
    public static String timeLabel(LocalTime t) { return t.format(TIME); }
    public static String dayLabel(LocalDate d) { return d.format(DAY); }
    public static String shortDate(String isoDate) { return isoDate == null ? null : LocalDate.parse(isoDate.substring(0, 10)).format(SHORT); }
    public static String chipDate(LocalDate d) { return d.format(CHIP); }
    public static String monthLabel(String isoDate) { return LocalDate.parse(isoDate).format(MONTH); }

    /** Parses "9:00 AM" style labels. */
    public static LocalTime parseLabel(String label) {
        return LocalTime.parse(label.trim().toUpperCase(Locale.US), DateTimeFormatter.ofPattern("h:mm a", Locale.US));
    }

    /** "Yesterday 10:20 AM" for yesterday, "10:20 AM" for today, else "Dec 3 10:20 AM". */
    public String relativeLabel(String iso) {
        if (iso == null) return null;
        LocalDateTime t = LocalDateTime.parse(iso);
        LocalDate d = t.toLocalDate();
        if (d.equals(today())) return t.format(TIME);
        if (d.equals(today().minusDays(1))) return "Yesterday " + t.format(TIME);
        return t.format(SHORT) + " " + t.format(TIME);
    }
}
