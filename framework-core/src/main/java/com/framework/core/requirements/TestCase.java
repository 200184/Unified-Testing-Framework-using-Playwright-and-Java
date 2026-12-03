package com.framework.core.requirements;

import java.util.List;

/**
 * One planned test case. {@code criterion} must match one acceptance criterion of its plan exactly.
 * The matching test in the code carries {@code @Tag("<id>")} for traceability.
 */
public record TestCase(String id, String title, Layer layer, String criterion, List<String> steps,
                       String expected) {
}
