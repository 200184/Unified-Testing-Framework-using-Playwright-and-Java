package com.framework.core.requirements;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Validates every test plan under the repo's requirements/ folder. Runs from the framework-core module. */
class RequirementsFilesTest {

    @TestFactory
    Stream<DynamicTest> everyPlanIsValid() throws IOException {
        Path dir = Paths.get(System.getProperty("requirements.dir", "../requirements"));
        assertTrue(Files.isDirectory(dir), "requirements folder not found: " + dir.toAbsolutePath());
        List<Path> files;
        try (Stream<Path> s = Files.list(dir)) {
            files = s.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        return files.stream().map(file -> dynamicTest(file.getFileName().toString(), () -> {
            List<String> issues = TestPlanValidator.validate(TestPlan.load(file));
            assertTrue(issues.isEmpty(), "Plan issues: " + issues);
        }));
    }
}
