package com.framework.core.jira;

import java.util.List;

/** A user story as the agent needs it: key, summary, acceptance criteria and current status. */
public record JiraStory(String key, String summary, String description, List<String> acceptanceCriteria,
                        String status) {

    public JiraStory withStatus(String newStatus) {
        return new JiraStory(key, summary, description, acceptanceCriteria, newStatus);
    }
}
