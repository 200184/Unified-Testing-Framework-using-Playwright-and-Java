package com.framework.core.jira;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InMemoryJiraClientTest {

    @Test
    void seededStoryUsesProjectKey() {
        InMemoryJiraClient jira = new InMemoryJiraClient("test-project1");
        Optional<JiraStory> story = jira.fetchStory("test-project1-1");
        assertTrue(story.isPresent());
        assertEquals("To Do", story.get().status());
        assertEquals(2, story.get().acceptanceCriteria().size());
    }

    @Test
    void transitionChangesStatusAndCommentsAreRecorded() {
        InMemoryJiraClient jira = new InMemoryJiraClient("test-project1");
        jira.transition("test-project1-1", "Done");
        jira.addComment("test-project1-1", "All tests passed");
        assertEquals("Done", jira.fetchStory("test-project1-1").orElseThrow().status());
        assertEquals(1, jira.commentsFor("test-project1-1").size());
    }

    @Test
    void unknownStoryIsAbsent() {
        assertFalse(new InMemoryJiraClient("test-project1").fetchStory("NOPE-9").isPresent());
    }
}
