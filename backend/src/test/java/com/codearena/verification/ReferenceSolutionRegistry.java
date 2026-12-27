package com.codearena.verification;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry mapping all 25 CodeClimb problem IDs to their Java reference solution
 * classpath resources under {@code src/test/resources/problem-bank-solutions/}.
 *
 * Also provides {@link #normalizeOutput(String)} matching
 * {@code SubmissionService.normalizeOutput(String)} verbatim.
 */
final class ReferenceSolutionRegistry {

    private static final String BASE_PATH = "problem-bank-solutions/";
    private static final Map<Long, String> SOLUTION_PATHS;

    static {
        Map<Long, String> map = new LinkedHashMap<>();
        map.put(1L, BASE_PATH + "p01_hello_world.java");
        map.put(2L, BASE_PATH + "p02_add_two_numbers.java");
        map.put(3L, BASE_PATH + "p03_check_even_or_odd.java");
        map.put(4L, BASE_PATH + "p04_find_largest_of_three_numbers.java");
        map.put(5L, BASE_PATH + "p05_reverse_a_string.java");
        map.put(6L, BASE_PATH + "p06_palindrome_number.java");
        map.put(7L, BASE_PATH + "p07_valid_palindrome.java");
        map.put(8L, BASE_PATH + "p08_valid_anagram.java");
        map.put(9L, BASE_PATH + "p09_binary_search.java");
        map.put(10L, BASE_PATH + "p10_valid_parentheses.java");
        map.put(11L, BASE_PATH + "p11_two_sum.java");
        map.put(12L, BASE_PATH + "p12_move_zeroes_to_end.java");
        map.put(13L, BASE_PATH + "p13_maximum_subarray_sum.java");
        map.put(14L, BASE_PATH + "p14_find_first_and_last_position.java");
        map.put(15L, BASE_PATH + "p15_merge_intervals.java");
        map.put(16L, BASE_PATH + "p16_longest_substring_without_repeating_characters.java");
        map.put(17L, BASE_PATH + "p17_next_greater_element.java");
        map.put(18L, BASE_PATH + "p18_subset_sum_exists.java");
        map.put(19L, BASE_PATH + "p19_coin_change_minimum_coins.java");
        map.put(20L, BASE_PATH + "p20_spiral_matrix_traversal.java");
        map.put(21L, BASE_PATH + "p21_trapping_rain_water.java");
        map.put(22L, BASE_PATH + "p22_longest_increasing_subsequence.java");
        map.put(23L, BASE_PATH + "p23_edit_distance.java");
        map.put(24L, BASE_PATH + "p24_shortest_path_in_a_grid.java");
        map.put(25L, BASE_PATH + "p25_course_schedule.java");
        SOLUTION_PATHS = Collections.unmodifiableMap(map);
    }

    private ReferenceSolutionRegistry() {
    }

    static Map<Long, String> getRegisteredPaths() {
        return SOLUTION_PATHS;
    }

    static Optional<String> loadSolution(Long problemId) {
        if (problemId == null) {
            return Optional.empty();
        }
        String resourcePath = SOLUTION_PATHS.get(problemId);
        if (resourcePath == null) {
            return Optional.empty();
        }
        ClassLoader classLoader = ReferenceSolutionRegistry.class.getClassLoader();
        try (InputStream stream = classLoader.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                return Optional.empty();
            }
            return Optional.of(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Failed to read reference solution resource for problem ID " + problemId + ": " + resourcePath,
                    ex
            );
        }
    }

    /**
     * Exact copy of SubmissionService.normalizeOutput(String):
     * - Converts CRLF and CR line endings to LF.
     * - Trims trailing spaces and tabs from every line.
     * - Removes trailing empty lines.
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
}
