package com.framework.core.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportGeneratorTest {

    private static final String XML = """
            <?xml version="1.0" encoding="UTF-8"?>
            <testsuite name="com.example.LoginTest" tests="4" failures="1" errors="1" skipped="1">
              <testcase name="passes" classname="com.example.LoginTest" time="0.5"/>
              <testcase name="fails" classname="com.example.LoginTest" time="0.2">
                <failure message="expected Welcome &lt;x&gt;">stack</failure>
              </testcase>
              <testcase name="errors" classname="com.example.LoginTest" time="0.1">
                <error message="boom">trace</error>
              </testcase>
              <testcase name="skipped" classname="com.example.LoginTest" time="0.0">
                <skipped/>
              </testcase>
            </testsuite>
            """;

    @Test
    void countsPassedFailedErrorAndSkipped(@TempDir Path root) throws Exception {
        Path dir = Files.createDirectories(root.resolve("ui-tests/target/surefire-reports"));
        Files.writeString(dir.resolve("TEST-com.example.LoginTest.xml"), XML);

        List<ReportGenerator.Result> results = ReportGenerator.collect(root);

        assertEquals(4, results.size());
        assertEquals(1, count(results, ReportGenerator.Status.PASSED));
        assertEquals(1, count(results, ReportGenerator.Status.FAILED));
        assertEquals(1, count(results, ReportGenerator.Status.ERROR));
        assertEquals(1, count(results, ReportGenerator.Status.SKIPPED));
        assertTrue(results.stream().allMatch(r -> r.module().equals("ui-tests")));
    }

    @Test
    void htmlShowsVerdictAndEscapesMessages(@TempDir Path root) throws Exception {
        Path dir = Files.createDirectories(root.resolve("api-tests/target/surefire-reports"));
        Files.writeString(dir.resolve("TEST-x.xml"), XML);
        String html = ReportGenerator.render(ReportGenerator.collect(root), null);

        assertTrue(html.contains("FAILED"), "verdict should be FAILED when anything failed");
        assertTrue(html.contains("expected Welcome &lt;x&gt;"), "failure message must be HTML-escaped");
        assertTrue(html.contains("<b class=\"bad\">2</b>"), "failed count (failure + error) shown on the card");
    }

    @Test
    void emptyRunReportsNoTests(@TempDir Path root) throws Exception {
        assertTrue(ReportGenerator.render(ReportGenerator.collect(root), null).contains("NO TESTS"));
    }

    private static long count(List<ReportGenerator.Result> results, ReportGenerator.Status status) {
        return results.stream().filter(r -> r.status() == status).count();
    }
}
