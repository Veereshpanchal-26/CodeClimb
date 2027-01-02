package com.codearena.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MigrationSafetyTest {

    @Test
    @DisplayName("V13 migration is title-based, idempotent, avoids SET GLOBAL, and guards every insert against duplicates")
    void v13MigrationIsSafeAndIdempotent() throws IOException {
        String rawSql = loadResource("db/migration/V13__ensure_initial_problems_and_test_cases.sql");
        // Strip SQL single-line comments so assertions inspect executable statements only
        String sql = rawSql.replaceAll("(?m)^\\s*--.*$", "");

        // Must never rely on hardcoded generated problem IDs
        assertFalse(Pattern.compile("(?i)\\b(p\\.)?id\\s*=\\s*\\d+").matcher(sql).find(),
                "V13 must not hardcode problem IDs");
        assertFalse(Pattern.compile("(?i)\\b(p\\.)?id\\s+IN\\s*\\(").matcher(sql).find(),
                "V13 must not hardcode problem ID lists");

        // Must never run cluster-level SET GLOBAL statements inside Flyway migrations
        assertFalse(Pattern.compile("(?i)\\bSET\\s+GLOBAL\\b").matcher(sql).find(),
                "V13 must not execute SET GLOBAL");

        // Every INSERT INTO test_cases block must guard via NOT EXISTS by problem_id
        int insertCount = countMatches(sql, "(?i)INSERT\\s+INTO\\s+test_cases");
        int guardCount = countMatches(sql,
                "(?i)NOT\\s+EXISTS\\s*\\(\\s*SELECT\\s+1\\s+FROM\\s+test_cases\\s+tc\\s+WHERE\\s+tc\\.problem_id\\s*=\\s*p\\.id\\s*\\)");
        assertEquals(5, insertCount, "V13 must cover all 5 initial problems (#1-#5)");
        assertEquals(insertCount, guardCount,
                "Every test_cases INSERT in V13 must check NOT EXISTS by problem_id to prevent duplicates");

        // Confirm all 5 initial problem titles are referenced dynamically
        for (String title : new String[]{
                "Hello World",
                "Add Two Numbers",
                "Check Even or Odd",
                "Find the Largest of Three Numbers",
                "Reverse a String"
        }) {
            assertTrue(sql.contains("'" + title + "'"), "V13 must reference problem title: " + title);
        }

        // Confirm Add Two Numbers seeds 3 cases (1 sample + 2 hidden) matching V4 example '3 5' -> '8'
        assertTrue(sql.contains("'3 5' AS input_data, '8' AS expected_output, FALSE AS is_hidden, 1 AS sort_order"));
        assertTrue(sql.contains("'-10 25'"));
        assertTrue(sql.contains("'-1000000000 -1000000000'"));
    }

    @Test
    @DisplayName("Local application.properties retains standard MySQL settings untouched")
    void localMySqlConfigUnchanged() throws IOException {
        String devProps = loadResource("application.properties");
        assertTrue(devProps.contains("DB_PORT:3360"));
        assertTrue(devProps.contains("DB_USE_SSL:false"));
        assertTrue(devProps.contains("spring.datasource.password=${DB_PASSWORD}"));
        assertFalse(devProps.contains("sslMode=VERIFY_IDENTITY"),
                "Strict cloud TLS override belongs in application-prod.properties, not local dev");
        assertFalse(devProps.contains("spring.datasource.hikari."),
                "Serverless HikariCP overrides belong in application-prod.properties, not local dev");
    }

    private String loadResource(String path) throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing classpath resource: " + path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private int countMatches(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
