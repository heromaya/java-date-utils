
package com.standard.utils.date;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Objects;
import java.util.Optional;

/**
 * 线程安全、全面覆盖的日期时间转换工具类。
 * 旨在桥接 legacy java.util.Date API 与 modern java.time API。
 */
public final class DateUtils {
    // 预定义常用格式（保持原常量名，避免破坏现有调用）
    public static final String PATTEN_DATE = "yyyy-MM-dd";
    public static final String PATTEN_DATETIME = "yyyy-MM-dd HH:mm:ss";

    // 使用系统默认时区
    private static final ZoneId DEFAULT_ZONE = ZoneId.systemDefault();

    // 私有构造函数，防止实例化
    private DateUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    // ==========================================
    // 1. Legacy Date <-> LocalDateTime 转换
    // ==========================================
    /** 将 java.util.Date 转为 LocalDateTime（系统默认时区） */
    public static LocalDateTime toLocalDateTime(Date date) {
        return toLocalDateTime(date, DEFAULT_ZONE);
    }

    /** 将 java.util.Date 转为 LocalDateTime（指定时区） */
    public static LocalDateTime toLocalDateTime(Date date, ZoneId zoneId) {
        if (date == null) return null;
        Objects.requireNonNull(zoneId, "ZoneId must not be null");
        return date.toInstant()
                   .atZone(zoneId)
                   .toLocalDateTime();
    }

    /** 将 LocalDateTime 转为 java.util.Date（系统默认时区） */
    public static Date toDate(LocalDateTime localDateTime) {
        return toDate(localDateTime, DEFAULT_ZONE);
    }

    /** 将 LocalDateTime 转为 java.util.Date（指定时区） */
    public static Date toDate(LocalDateTime localDateTime, ZoneId zoneId) {
        if (localDateTime == null) return null;
        Objects.requireNonNull(zoneId, "ZoneId must not be null");
        return Date.from(localDateTime.atZone(zoneId).toInstant());
    }

    // ==========================================
    // 2. SQL Timestamp 支持
    // ==========================================
    public static java.sql.Timestamp toTimestamp(LocalDateTime localDateTime) {
        if (localDateTime == null) return null;
        return java.sql.Timestamp.valueOf(localDateTime);
    }

    public static LocalDateTime toLocalDateTime(java.sql.Timestamp timestamp) {
        if (timestamp == null) return null;
        return timestamp.toLocalDateTime();
    }

    // ==========================================
    // 3. 字符串解析与格式化（安全版）
    // ==========================================
    /**
     * 安全解析：返回 Optional，避免抛异常。
     * 若仅提供日期（不含时间），则回退为当天 00:00。
     */
    public static Optional<LocalDateTime> parseSafe(String text, String pattern) {
        if (text == null || text.trim().isEmpty() || pattern == null || pattern.trim().isEmpty()) {
            return Optional.empty();
        }
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
            return Optional.of(LocalDateTime.parse(text, formatter));
        } catch (DateTimeParseException e) {
            // 回退：按 LocalDate 解析并补 00:00
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
                LocalDate date = LocalDate.parse(text, formatter);
                return Optional.of(date.atStartOfDay());
            } catch (DateTimeParseException ignored) {
                return Optional.empty();
            }
        }
    }

    /** 格式化 LocalDateTime */
    public static String format(LocalDateTime localDateTime, String pattern) {
        if (localDateTime == null || pattern == null || pattern.trim().isEmpty()) return null;
        return localDateTime.format(DateTimeFormatter.ofPattern(pattern));
    }

    /** 格式化 legacy Date */
    public static String format(Date date, String pattern) {
        if (date == null || pattern == null || pattern.trim().isEmpty()) return null;
        return format(toLocalDateTime(date), pattern);
    }

    // ==========================================
    // 4. 时区转换
    // ==========================================
    /** 将时间从 sourceZone 转换到 targetZone */
    public static LocalDateTime convertZone(LocalDateTime localDateTime, ZoneId sourceZone, ZoneId targetZone) {
        if (localDateTime == null) return null;
        Objects.requireNonNull(sourceZone, "sourceZone must not be null");
        Objects.requireNonNull(targetZone, "targetZone must not be null");
        ZonedDateTime sourceZoned = localDateTime.atZone(sourceZone);
        ZonedDateTime targetZoned = sourceZoned.withZoneSameInstant(targetZone);
        return targetZoned.toLocalDateTime();
    }

    // ==========================================
    // 5. 常用计算
    // ==========================================
    public static Date plusDays(Date date, int days) {
        if (date == null) return null;
        LocalDateTime ldt = toLocalDateTime(date).plusDays(days);
        return toDate(ldt);
    }
}
