package com.framework.core.jira;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Stub Jira for offline runs and tests. It holds stories in memory, seeded with
 * one sample story in the project key from jira.projectKey (default test-project1).
 */
public final class InMemoryJiraClient implements JiraClient {

    private final Map<String, JiraStory> stories = new LinkedHashMap<>();
    private final Map<String, List<String>> comments = new LinkedHashMap<>();

    public InMemoryJiraClient(String projectKey) {
        String key = projectKey + "-1";
        stories.put(key, new JiraStory(key,
                "User can log in with valid credentials",
                "As a registered user I want to log in so that I can see my dashboard.",
                List.of("Valid username and password open the dashboard",
                        "Invalid password shows an error and stays on the login page"),
                "To Do"));
    }

    @Override
    public synchronized Optional<JiraStory> fetchStory(String key) {
        return Optional.ofNullable(stories.get(key));
    }

    @Override
    public synchronized void transition(String key, String status) {
        JiraStory story = stories.get(key);
        if (story == null) {
            throw new IllegalArgumentException("Unknown story: " + key);
        }
        stories.put(key, story.withStatus(status));
    }

    @Override
    public synchronized void addComment(String key, String comment) {
        comments.computeIfAbsent(key, k -> new ArrayList<>()).add(comment);
    }

    /** Comments recorded for a story, for assertions in tests. */
    public synchronized List<String> commentsFor(String key) {
        return List.copyOf(comments.getOrDefault(key, List.of()));
    }
}
