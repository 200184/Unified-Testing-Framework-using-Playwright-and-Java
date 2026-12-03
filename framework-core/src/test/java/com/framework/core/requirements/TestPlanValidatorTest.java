package com.framework.core.requirements;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestPlanValidatorTest {

    private static final String AC1 = "Valid login opens dashboard";
    private static final String AC2 = "Bad password shows error";

    private static TestCase tc(String id, String criterion) {
        return new TestCase(id, "title " + id, Layer.UI, criterion, List.of("step"), "expected");
    }

    private static TestPlan plan(List<String> criteria, List<TestCase> cases) {
        return new TestPlan("PROJ-1", "summary", criteria, cases);
    }

    @Test
    void completePlanHasNoIssues() {
        TestPlan plan = plan(List.of(AC1, AC2), List.of(tc("TC-1", AC1), tc("TC-2", AC2)));
        assertTrue(TestPlanValidator.validate(plan).isEmpty());
    }

    @Test
    void uncoveredCriterionIsReported() {
        TestPlan plan = plan(List.of(AC1, AC2), List.of(tc("TC-1", AC1)));
        List<String> issues = TestPlanValidator.validate(plan);
        assertEquals(1, issues.size());
        assertTrue(issues.get(0).contains(AC2));
    }

    @Test
    void duplicateIdsAndUnknownCriteriaAreReported() {
        TestPlan plan = plan(List.of(AC1), List.of(tc("TC-1", AC1), tc("TC-1", "Made up criterion")));
        List<String> issues = TestPlanValidator.validate(plan);
        assertTrue(issues.stream().anyMatch(i -> i.contains("duplicate test case id TC-1")));
        assertTrue(issues.stream().anyMatch(i -> i.contains("does not match any acceptance criterion")));
    }

    @Test
    void missingStepsAndExpectedAreReported() {
        TestCase incomplete = new TestCase("TC-9", "t", Layer.API, AC1, List.of(), " ");
        List<String> issues = TestPlanValidator.validate(plan(List.of(AC1), List.of(incomplete)));
        assertTrue(issues.stream().anyMatch(i -> i.contains("steps are missing")));
        assertTrue(issues.stream().anyMatch(i -> i.contains("expected result is missing")));
    }

    @Test
    void planFileLoadsFromJson(@org.junit.jupiter.api.io.TempDir Path dir) throws Exception {
        Path file = dir.resolve("plan.json");
        Files.writeString(file, """
                {"storyKey":"X-1","summary":"s","acceptanceCriteria":["A"],
                 "testCases":[{"id":"TC-1","title":"t","layer":"DB","criterion":"A",
                               "steps":["s"],"expected":"e"}]}
                """);
        TestPlan plan = TestPlan.load(file);
        assertEquals(Layer.DB, plan.testCases().get(0).layer());
        assertTrue(TestPlanValidator.validate(plan).isEmpty());
    }
}
