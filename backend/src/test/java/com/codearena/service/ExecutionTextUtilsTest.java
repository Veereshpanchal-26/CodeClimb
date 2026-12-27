package com.codearena.service;

import java.nio.charset.StandardCharsets;
import java.util.OptionalLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutionTextUtilsTest {

    @Test
    @DisplayName("normalizeOutput handles null, empty, and whitespace-only strings")
    void normalizeOutputNullEmptyAndWhitespace() {
        assertEquals("", ExecutionTextUtils.normalizeOutput(null));
        assertEquals("", ExecutionTextUtils.normalizeOutput(""));
        assertEquals("", ExecutionTextUtils.normalizeOutput("   \t  \n\n  \t"));
    }

    @Test
    @DisplayName("normalizeOutput converts CRLF/CR, strips trailing line spaces/tabs, and trims trailing empty lines")
    void normalizeOutputLineEndingsAndTrailingWhitespace() {
        assertEquals("hello\nworld", ExecutionTextUtils.normalizeOutput("hello   \r\nworld\t \r\n\r\n"));
        assertEquals("a\n\nb", ExecutionTextUtils.normalizeOutput("a\t\r\n\nb  \n"));
        assertEquals("  indented\nline", ExecutionTextUtils.normalizeOutput("  indented  \nline\t\n\n"));
    }

    @Test
    @DisplayName("parseRuntimeMillis accepts valid trimmed millisecond strings and rejects invalid or overflow values")
    void parseRuntimeMillisCases() {
        assertEquals(OptionalLong.of(0L), ExecutionTextUtils.parseRuntimeMillis("0 ms"));
        assertEquals(OptionalLong.of(125L), ExecutionTextUtils.parseRuntimeMillis("  125 ms  "));
        assertEquals(OptionalLong.of(Long.MAX_VALUE), ExecutionTextUtils.parseRuntimeMillis(Long.MAX_VALUE + " ms"));

        assertTrue(ExecutionTextUtils.parseRuntimeMillis(null).isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("").isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("-5 ms").isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("12ms").isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("12.5 ms").isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("12 s").isEmpty());
        assertTrue(ExecutionTextUtils.parseRuntimeMillis("99999999999999999999999999 ms").isEmpty());
    }

    @Test
    @DisplayName("truncateUtf8 honors preserveEmpty for null and empty inputs")
    void truncateUtf8NullAndEmpty() {
        assertNull(ExecutionTextUtils.truncateUtf8(null, 16, false));
        assertNull(ExecutionTextUtils.truncateUtf8("", 16, false));
        assertEquals("", ExecutionTextUtils.truncateUtf8(null, 16, true));
        assertEquals("", ExecutionTextUtils.truncateUtf8("", 16, true));
    }

    @Test
    @DisplayName("truncateUtf8 preserves strings at or below the exact byte boundary")
    void truncateUtf8ExactBoundary() {
        String ascii = "abcd";
        assertEquals("abcd", ExecutionTextUtils.truncateUtf8(ascii, 4, false));
        assertEquals("abc", ExecutionTextUtils.truncateUtf8(ascii, 3, false));

        String accented = "é"; // 2 UTF-8 bytes
        assertEquals("é", ExecutionTextUtils.truncateUtf8(accented, 2, false));
        assertEquals("", ExecutionTextUtils.truncateUtf8(accented, 1, false));
    }

    @Test
    @DisplayName("truncateUtf8 never splits multi-byte UTF-8 sequences (CJK, accented, emoji)")
    void truncateUtf8MultibyteSafety() {
        String emoji = "a\uD83D\uDE00b"; // 1 + 4 + 1 = 6 bytes
        assertEquals("a", ExecutionTextUtils.truncateUtf8(emoji, 1, false));
        assertEquals("a", ExecutionTextUtils.truncateUtf8(emoji, 2, false));
        assertEquals("a", ExecutionTextUtils.truncateUtf8(emoji, 4, false));
        assertEquals("a\uD83D\uDE00", ExecutionTextUtils.truncateUtf8(emoji, 5, false));
        assertEquals(emoji, ExecutionTextUtils.truncateUtf8(emoji, 6, false));

        String cjk = "你好世界"; // 3 bytes each = 12 bytes
        String truncated = ExecutionTextUtils.truncateUtf8(cjk, 7, false);
        assertEquals("你好", truncated);
        assertTrue(truncated.getBytes(StandardCharsets.UTF_8).length <= 7);
        assertFalse(truncated.contains("\uFFFD"));
    }

    @Test
    @DisplayName("truncateUtf8 handles zero maxBytes safely")
    void truncateUtf8ZeroMaxBytes() {
        assertEquals("", ExecutionTextUtils.truncateUtf8("hello", 0, false));
        assertEquals("", ExecutionTextUtils.truncateUtf8("hello", 0, true));
    }
}
