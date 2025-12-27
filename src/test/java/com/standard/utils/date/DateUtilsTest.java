package com.standard.utils.date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DateUtilsTest {

    @Test
    @DisplayName("测试 Date 与 LocalDateTime 互转一致性")
    void testConversionConsistency() {
        Date original = new Date();
        // Date -> LocalDateTime
        LocalDateTime ldt = DateUtils.toLocalDateTime(original);
        assertNotNull(ldt);
        
        // LocalDateTime -> Date
        Date result = DateUtils.toDate(ldt);
        
        // 比较毫秒级时间戳 (忽略纳秒差异)
        assertEquals(original.getTime(), result.getTime());
    }

    @Test
    @DisplayName("测试 SQL Timestamp 转换")
    void testSqlTimestamp() {
        LocalDateTime now = LocalDateTime.now();
        Timestamp timestamp = DateUtils.toTimestamp(now);
        assertNotNull(timestamp);
        
        LocalDateTime back = DateUtils.toLocalDateTime(timestamp);
        assertEquals(now, back);
    }

    @ParameterizedTest
    @DisplayName("测试字符串安全解析")
    @CsvSource({
        "2023-10-01 12:30:00, yyyy-MM-dd HH:mm:ss, 2023, 10, 1, 12",
        "2023-12-31, yyyy-MM-dd, 2023, 12, 31, 0" // 测试只有日期时自动补全0点
    })
    void testParseSafe(String input, String pattern, int year, int month, int day, int hour) {
        Optional<LocalDateTime> result = DateUtils.parseSafe(input, pattern);
        assertTrue(result.isPresent());
        LocalDateTime ldt = result.get();
        assertEquals(year, ldt.getYear());
        assertEquals(month, ldt.getMonthValue());
        assertEquals(day, ldt.getDayOfMonth());
        assertEquals(hour, ldt.getHour());
    }

    @Test
    @DisplayName("测试无效字符串解析返回 Empty")
    void testParseInvalid() {
        Optional<LocalDateTime> result = DateUtils.parseSafe("not-a-date", "yyyy-MM-dd");
        assertFalse(result.isPresent());
    }

    @Test
    @DisplayName("测试时区转换")
    void testZoneConversion() {
        // UTC 时间 10点
        LocalDateTime utcTime = LocalDateTime.of(2023, 1, 1, 10, 0);
        
        // 转换到 UTC+8 (北京) 应该是 18点
        LocalDateTime bjTime = DateUtils.convertZone(
            utcTime, 
            ZoneId.of("UTC"), 
            ZoneId.of("Asia/Shanghai")
        );
        
        assertEquals(18, bjTime.getHour());
    }
}

