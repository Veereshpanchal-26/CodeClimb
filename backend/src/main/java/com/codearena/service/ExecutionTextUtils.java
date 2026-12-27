package com.codearena.service;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared text normalization, runtime parsing, and UTF-8 safe truncation helpers
 * used across code-execution and submission evaluation services.
 */
final class ExecutionTextUtils {

    private static final Pattern RUNTIME_MILLIS_PATTERN = Pattern.compile("^(\\d+) ms$");

    private ExecutionTextUtils() {
    }

    /**
     * Normalizes program output for comparison:
     * - Converts CRLF and CR line endings to LF.
     * - Strips trailing spaces and tabs from every line.
     * - Removes trailing empty lines.
     * Returns an empty string for null or empty input.
     */
    static String normalizeOutput(String output) {
        if (output == null || output.isEmpty()) {
            return "";
        }

        String[] lines = output.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            int end = lines[i].length();
            while (end > 0 && (lines[i].charAt(end - 1) == ' ' || lines[i].charAt(end - 1) == '\t')) {
                end--;
            }
            lines[i] = lines[i].substring(0, end);
        }

        int end = lines.length;
        while (end > 0 && lines[end - 1].isEmpty()) {
            end--;
        }
        return String.join("\n", Arrays.copyOf(lines, end));
    }

    /**
     * Parses a runtime string strictly formatted as "{digits} ms" (after trimming).
     * Returns empty for null, malformed, or overflowing values.
     */
    static OptionalLong parseRuntimeMillis(String time) {
        if (time == null) {
            return OptionalLong.empty();
        }
        Matcher matcher = RUNTIME_MILLIS_PATTERN.matcher(time.trim());
        if (!matcher.matches()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Long.parseLong(matcher.group(1)));
        } catch (NumberFormatException ex) {
            return OptionalLong.empty();
        }
    }

    /**
     * Truncates a string to at most {@code maxBytes} UTF-8 bytes without splitting
     * multi-byte code points. Preserves empty string as "" when {@code preserveEmpty}
     * is true; otherwise maps null/empty to null.
     */
    static String truncateUtf8(String value, int maxBytes, boolean preserveEmpty) {
        if (value == null || value.isEmpty()) {
            return preserveEmpty ? "" : null;
        }
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= maxBytes) {
            return value;
        }
        int end = Math.max(0, maxBytes);
        while (end > 0 && (bytes[end] & 0xC0) == 0x80) {
            end--;
        }
        return new String(bytes, 0, end, StandardCharsets.UTF_8);
    }
}
