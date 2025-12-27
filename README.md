Java Date Utils
一个标准化的、线程安全的 Java 日期转换工具库，旨在解决 java.util.Date 与 java.time API 之间的互操作问题。

特性
线程安全：完全摒弃 SimpleDateFormat，底层使用不可变的 java.time API。

空指针安全：所有方法对输入 null 值进行防御性处理，返回 null 或 Optional。

全场景覆盖：支持 Legacy Date、SQL Date/Timestamp、LocalDateTime 互转。

时区感知：显式处理时区转换，避免隐式系统时区带来的 Bug。

快速开始
环境要求
JDK 21+

Maven 3.6+

安装与编译bash
git clone https://github.com/username/java-date-utils.git cd java-date-utils mvn clean install


### API 使用示例

#### 1. Date 与 LocalDateTime 互转

```java
// Date -> LocalDateTime (使用系统默认时区)
Date date = new Date();
LocalDateTime ldt = DateUtils.toLocalDateTime(date);

// LocalDateTime -> Date
Date backToDate = DateUtils.toDate(ldt);
2. 字符串安全解析
Java
// 自动处理解析异常，返回 Optional
String input = "2023-10-01 12:00:00";
Optional<LocalDateTime> result = DateUtils.parseSafe(input, "yyyy-MM-dd HH:mm:ss");

result.ifPresent(time -> System.out.println("Parsed: " + time));
3. 时区转换
Java
// 将 UTC 时间转换为北京时间
LocalDateTime utcTime = LocalDateTime.now(ZoneId.of("UTC"));
LocalDateTime bjTime = DateUtils.convertZone(
    utcTime, 
    ZoneId.of("UTC"), 
    ZoneId.of("Asia/Shanghai")
);
许可证
本项目基于 MIT 许可证开源 - 详见(LICENSE) 文件。


### 3.3 CI/CD 流水线：GitHub Actions 实战

自动化构建是保证代码质量的最后一道防线。通过 GitHub Actions，我们可以在每次代码提交（Push）或合并请求（Pull Request）时自动运行 Maven 构建和测试。

**关键配置逻辑 [10, 11]：**
*   **环境矩阵**：虽然项目针对 Java 21 编译，但优秀的 CI 策略可能会在 Java 17 和 Java 21 上同时运行测试，以验证运行时兼容性。
*   **依赖缓存**：Maven 下载依赖通常占据构建时间的 50% 以上。配置 `actions/setup-java` 的 `cache: maven` 选项，可以复用 `~/.m2/repository`，显著提升构建速度。

**`.github/workflows/maven.yml` 完整配置建议：**

```yaml
name: Java CI with Maven

on:
  push:
    branches: [ "main" ]
  pull_request:
    branches: [ "main" ]

jobs:
  build:
    runs-on: ubuntu-latest
    strategy:
      matrix:
        java-version: [ '21' ]

    steps:
    - uses: actions/checkout@v4
    
    - name: Set up JDK ${{ matrix.java-version }}
      uses: actions/setup-java@v4
      with:
        java-version: ${{ matrix.java-version }}
        distribution: 'temurin'
        cache: 'maven'
        
    - name: Build with Maven
      run: mvn -B package --file pom.xml
      
    - name: Publish Test Report
      if: always()
      uses: actions/upload-artifact@v4
      with:
        name: surefire-reports
        path: target/surefire-reports/
4. Java 日期时间工程学：混乱与救赎
在进入代码实现之前，必须深刻理解 Java 日期处理的历史包袱。DateUtils 的存在意义，正是为了填补 java.util.Date（旧世界）与 java.time（新世界）之间的鸿沟。

4.1 历史遗留问题：java.util.Date 与 SimpleDateFormat
Java 早期的时间 API 存在著名的设计缺陷 ：   

可变性（Mutability）：Date 对象是可变的。这意味着如果一个 Date 对象被传递给多个方法，任何一个方法都可以修改其时间值，导致难以追踪的 Bug。

线程不安全：SimpleDateFormat 是非线程安全的。如果在多线程环境下将其作为静态变量共享，会导致解析错误甚至程序崩溃。这是 Java Web 开发中最常见的并发 Bug 之一 。   

时区模糊：Date 本质上是一个时间戳（毫秒数），但在 toString() 时会应用系统默认时区，这给开发者造成了它包含时区信息的错觉。

4.2 现代救星：JSR-310 (java.time)
Java 8 引入的 java.time 包基于 Joda-Time 库设计，彻底解决了上述问题：

不可变性（Immutability）：所有核心类（LocalDate, LocalDateTime, ZonedDateTime）都是不可变的，天生线程安全。

清晰的语义：明确区分了“带时区的时间”（ZonedDateTime）和“本地时间”（LocalDateTime）。

精确度：支持纳秒级精度，而旧 API 仅支持毫秒。

4.3 DateUtils 的设计哲学
尽管 java.time 极其强大，但现有的大量遗留系统、数据库驱动（JDBC）以及第三方库仍然使用 java.util.Date。因此，我们的 DateUtils 不应仅仅是对 java.time 的封装，而应定位为互操作层的适配器。

设计原则：

静态工具类模式：类必须是 final 的，构造函数必须是 private 的，防止实例化。

线程安全：严禁使用 SimpleDateFormat，全面拥抱 DateTimeFormatter。

空指针安全（Null-Safety）：所有输入参数进行非空检查，或者返回 Optional，避免 NullPointerException。

显式时区：在涉及 Date 和 LocalDateTime 转换时，必须显式处理 ZoneId，默认使用系统时区但允许重载。

5. 核心实现：全场景覆盖的 DateUtils
本章节将提供 DateUtils 的完整实现代码。该实现不仅包含基础转换，还覆盖了 SQL 日期、字符串解析容错处理以及时区转换等复杂场景。

5.1 代码结构与依赖导入
Java
package com.standard.utils.date;

import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 线程安全、全面覆盖的日期时间转换工具类。
 * 旨在桥接 legacy java.util.Date API 与 modern java.time API。
 */
public final class DateUtils {

    // 预定义常用格式，DateTimeFormatter 是线程安全的
    public static final String PATTEN_DATE = "yyyy-MM-dd";
    public static final String PATTEN_DATETIME = "yyyy-MM-dd HH:mm:ss";
    public static final String PATTEN_DATETIME_MS = "yyyy-MM-dd HH:mm:ss.SSS";
    
    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern(PATTEN_DATE);
    private static final DateTimeFormatter FMT_DATETIME = DateTimeFormatter.ofPattern(PATTEN_DATETIME);
    
    // 默认时区：系统默认。在容器化环境中需注意设置 -Duser.timezone
    private static final ZoneId DEFAULT_ZONE = ZoneId.systemDefault();

    private DateUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }
    
    //... 后续方法实现
}
5.2 核心场景一：Legacy Date 与 Modern DateTime 的互转
这是最常见的需求。转换的核心介质是 Instant（时间戳）。必须注意的是，java.util.Date 转换为 LocalDateTime 时必须附带时区信息，因为 LocalDateTime 本身不包含时区，它只是墙上的挂钟时间 。   

Java
    /**
     * 将 java.util.Date 转换为 java.time.LocalDateTime。
     * 使用系统默认时区。
     *
     * @param date 旧版日期对象
     * @return LocalDateTime 对象，如果 date 为 null 则返回 null
     */
    public static LocalDateTime toLocalDateTime(Date date) {
        return toLocalDateTime(date, DEFAULT_ZONE);
    }

    /**
     * 将 java.util.Date 转换为 java.time.LocalDateTime。
     * 指定时区。
     */
    public static LocalDateTime toLocalDateTime(Date date, ZoneId zoneId) {
        if (date == null) return null;
        Objects.requireNonNull(zoneId, "ZoneId must not be null");
        return date.toInstant()
                 .atZone(zoneId)
                 .toLocalDateTime();
    }

    /**
     * 将 java.time.LocalDateTime 转换为 java.util.Date。
     * 假设 LocalDateTime 位于系统默认时区。
     */
    public static Date toDate(LocalDateTime localDateTime) {
        return toDate(localDateTime, DEFAULT_ZONE);
    }

    public static Date toDate(LocalDateTime localDateTime, ZoneId zoneId) {
        if (localDateTime == null) return null;
        Objects.requireNonNull(zoneId, "ZoneId must not be null");
        return Date.from(localDateTime.atZone(zoneId).toInstant());
    }
5.3 核心场景二：SQL 日期类型的处理
在 JDBC 操作中，经常遇到 java.sql.Date（仅日期）和 java.sql.Timestamp（高精度时间戳）。工具类需要提供专门的支持，利用 Java 8 为 java.sql 包添加的 toLocalDate 和 toLocalDateTime 方法 。   

Java
    /**
     * 将 java.util.Date 安全转换为 java.sql.Date (仅保留日期部分)。
     */
    public static java.sql.Date toSqlDate(Date date) {
        if (date == null) return null;
        return new java.sql.Date(date.getTime());
    }

    /**
     * 将 java.util.Date 安全转换为 java.sql.Timestamp (包含时间与纳秒)。
     */
    public static java.sql.Timestamp toTimestamp(Date date) {
        if (date == null) return null;
        return new java.sql.Timestamp(date.getTime());
    }

    /**
     * 从 LocalDateTime 转换到 SQL Timestamp
     */
    public static java.sql.Timestamp toTimestamp(LocalDateTime localDateTime) {
        if (localDateTime == null) return null;
        return java.sql.Timestamp.valueOf(localDateTime);
    }
5.4 核心场景三：字符串解析的鲁棒性设计
字符串转日期是异常高发的区域。用户输入的格式可能千奇百怪。我们不仅要支持标准格式，还要支持自定义格式，并利用 Optional 来优雅地处理解析失败，而不是抛出受检异常（Checked Exception）迫使调用者写 try-catch 。   

Java
    /**
     * 尝试将字符串解析为 LocalDateTime。
     * 包含了对 DateTimeParseException 的内部捕获，返回 Optional。
     * 
     * @param text 日期字符串
     * @param pattern 格式模式
     * @return 解析成功的 Optional 包装，失败则为 empty
     */
    public static Optional<LocalDateTime> parseSafe(String text, String pattern) {
        if (text == null |

| text.trim().isEmpty() |
| pattern == null) {
            return Optional.empty();
        }
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
            return Optional.of(LocalDateTime.parse(text, formatter));
        } catch (DateTimeParseException e) {
            // 尝试退化策略：如果用户提供的是日期（如 2023-01-01）但请求的是 DateTime
            // 我们可以尝试解析为 LocalDate 然后补全为当天的开始时间
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
                LocalDate date = LocalDate.parse(text, formatter);
                return Optional.of(date.atStartOfDay());
            } catch (DateTimeParseException ignored) {
                return Optional.empty();
            }
        }
    }
    
    /**
     * 格式化 LocalDateTime 为字符串
     */
    public static String format(LocalDateTime localDateTime, String pattern) {
        if (localDateTime == null |

| pattern == null) return null;
        return localDateTime.format(DateTimeFormatter.ofPattern(pattern));
    }
5.5 核心场景四：时区转换与偏移计算
全球化应用必须处理时区。直接修改 Date 的小时数是错误的（会忽略夏令时 DST 变化）。正确做法是利用 ZonedDateTime 进行时区跳跃 。   

Java
    /**
     * 将时间从一个时区转换到另一个时区。
     * 例如：北京时间 10:00 -> 东京时间 11:00
     *
     * @param localDateTime 源时间
     * @param sourceZone 源时区
     * @param targetZone 目标时区
     * @return 目标时区的本地时间表示
     */
    public static LocalDateTime convertZone(LocalDateTime localDateTime, ZoneId sourceZone, ZoneId targetZone) {
        if (localDateTime == null) return null;
        Objects.requireNonNull(sourceZone);
        Objects.requireNonNull(targetZone);
        
        ZonedDateTime sourceZoned = localDateTime.atZone(sourceZone);
        ZonedDateTime targetZoned = sourceZoned.withZoneSameInstant(targetZone);
        return targetZoned.toLocalDateTime();
    }
5.6 核心场景五：便捷的日期运算
模仿 Apache Commons Lang 的 DateUtils，提供基于 legacy Date 的加减运算，但在内部使用 java.time 实现以确保准确性（如自动处理闰年、大月小月）。

Java
    /**
     * 对 Date 对象增加天数。
     * 内部转换为 LocalDate 进行计算，确保日历逻辑正确。
     */
    public static Date plusDays(Date date, int days) {
        if (date == null) return null;
        LocalDateTime ldt = toLocalDateTime(date);
        return toDate(ldt.plusDays(days));
    }
    
    /**
     * 计算两个日期相差的天数（绝对值）
     */
    public static long daysBetween(Date start, Date end) {
        if (start == null |

| end == null) throw new IllegalArgumentException("Dates must not be null");
        LocalDate startLocal = toLocalDateTime(start).toLocalDate();
        LocalDate endLocal = toLocalDateTime(end).toLocalDate();
        return Math.abs(java.time.temporal.ChronoUnit.DAYS.between(startLocal, endLocal));
    }
6. 验证与测试策略
构建工具库的关键在于信任。为了建立这种信任，必须提供高覆盖率的单元测试。JUnit 5 提供了强大的参数化测试（Parameterized Tests）功能，非常适合测试日期转换的各种边界情况。

6.1 测试类架构
测试类 DateUtilsTest.java 位于 src/test/java/...。

Java
package com.standard.utils.date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DateUtilsTest {

    @Test
    @DisplayName("测试 Date -> LocalDateTime 的往返转换一致性")
    void testRoundTripConversion() {
        Date original = new Date();
        LocalDateTime ldt = DateUtils.toLocalDateTime(original);
        assertNotNull(ldt);
        
        Date result = DateUtils.toDate(ldt);
        
        // 由于精度问题（Date是毫秒，LocalDateTime是纳秒），转换可能会有微小差异
        // 实际上 Date.toInstant 转换通常保留毫秒，所以这里直接比较毫秒值
        assertEquals(original.getTime(), result.getTime(), "往返转换后时间戳应一致");
    }

    @ParameterizedTest
    @DisplayName("测试字符串安全解析：覆盖多种格式")
    @CsvSource({
        "2023-10-01 12:00:00, yyyy-MM-dd HH:mm:ss, 2023, 10, 1, 12",
        "2023-12-31, yyyy-MM-dd, 2023, 12, 31, 0" // 测试退化为 LocalDate 并补全 0点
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
    @DisplayName("测试时区转换逻辑")
    void testZoneConversion() {
        // 2023-01-01 10:00:00 UTC
        LocalDateTime utcTime = LocalDateTime.of(2023, 1, 1, 10, 0);
        
        // 转换到 UTC+8 (北京) 应该是 18:00
        LocalDateTime bjTime = DateUtils.convertZone(utcTime, ZoneId.of("UTC"), ZoneId.of("Asia/Shanghai"));
        
        assertEquals(18, bjTime.getHour());
    }
}
7. 总结与展望
本报告详细阐述了创建一个标准化、现代化的 Maven Java 工具库的全过程。从底层的 Maven 目录架构到顶层的 GitHub Actions 自动化工作流，再到核心代码的工程实现，每一个环节都体现了“专业性”和“健壮性”的追求。

通过实现 DateUtils，我们不仅提供了一个实用的工具，更展示了如何在现代 Java (JDK 21) 环境下正确处理遗留债务。java.util.Date 虽已过时，但在未来很长一段时间内仍将存在。构建一个线程安全、API 友好的转换层，是保护核心业务逻辑不受遗留代码污染的最佳策略。

未来的演进方向包括：引入 JMH (Java Microbenchmark Harness) 进行性能基准测试，确保在高并发场景下 DateUtils 的转换开销最小化；以及考虑支持 Java 9 的模块化系统（JPMS），在 module-info.java 中明确导出包，使库成为真正的模块化组件。遵循本报告的规范，开发者将能够交付出经得起时间考验的高质量代码资产。

