package com.framework.core.requirements;

import com.framework.core.json.JsonUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A test plan for one user story. Written as JSON (by a person or the agent), validated
 * by {@link TestPlanValidator}, then implemented as tests in the matching modules.
 */
public record TestPlan(String storyKey, String summary, List<String> acceptanceCriteria,
                       List<TestCase> testCases) {

    public static TestPlan load(Path file) {
        try {
            return JsonUtils.read(Files.readString(file), TestPlan.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read test plan " + file, e);
        }
    }
}
