package com.framework.core.jira;

import java.util.Optional;

/** Operations the test framework needs from Jira. Implementations: InMemoryJiraClient (stub) and REST (future). */
public interface JiraClient {

    Optional<JiraStory> fetchStory(String key);

    /** Moves the story to a status such as "In Progress" or "Done". */
    void transition(String key, String status);

    void addComment(String key, String comment);
}
