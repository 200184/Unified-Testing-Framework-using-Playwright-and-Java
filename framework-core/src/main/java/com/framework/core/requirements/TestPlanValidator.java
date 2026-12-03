package com.framework.core.requirements;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks a test plan before any test code is written:
 * every acceptance criterion is covered, ids are unique, and each case is complete.
 * Returns human-readable issues. An empty list means the plan is valid.
 */
public final class TestPlanValidator {

    private TestPlanValidator() {
    }

    public static List<String> validate(TestPlan plan) {
        List<String> issues = new ArrayList<>();
        if (plan.storyKey() == null || plan.storyKey().isBlank()) {
            issues.add("storyKey is missing");
        }
        if (plan.acceptanceCriteria() == null || plan.acceptanceCriteria().isEmpty()) {
            issues.add("no acceptance criteria");
            return issues;
        }
        if (plan.testCases() == null || plan.testCases().isEmpty()) {
            issues.add("no test cases");
            return issues;
        }

        Set<String> ids = new HashSet<>();
        for (TestCase tc : plan.testCases()) {
            String label = tc.id() == null ? "<no id>" : tc.id();
            if (tc.id() == null || tc.id().isBlank()) {
                issues.add("a test case has no id");
            } else if (!ids.add(tc.id())) {
                issues.add("duplicate test case id " + tc.id());
            }
            if (tc.title() == null || tc.title().isBlank()) {
                issues.add(label + ": title is missing");
            }
            if (tc.layer() == null) {
                issues.add(label + ": layer is missing (UI, API, DB or PERF)");
            }
            if (tc.steps() == null || tc.steps().isEmpty()) {
                issues.add(label + ": steps are missing");
            }
            if (tc.expected() == null || tc.expected().isBlank()) {
                issues.add(label + ": expected result is missing");
            }
            if (tc.criterion() == null || !plan.acceptanceCriteria().contains(tc.criterion())) {
                issues.add(label + ": criterion does not match any acceptance criterion");
            }
        }

        for (String criterion : plan.acceptanceCriteria()) {
            boolean covered = plan.testCases().stream().anyMatch(tc -> criterion.equals(tc.criterion()));
            if (!covered) {
                issues.add("acceptance criterion not covered by any test case: \"" + criterion + "\"");
            }
        }
        return issues;
    }
}
