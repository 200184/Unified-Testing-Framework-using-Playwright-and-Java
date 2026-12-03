package com.framework.core.jira;

import com.framework.core.config.FrameworkConfig;

/** Jira settings. The token is read from the JIRA_APITOKEN environment variable first, then jira.apiToken. */
public final class JiraConfig {

    private JiraConfig() {
    }

    public static String projectKey() {
        return FrameworkConfig.get("jira.projectKey", "test-project1");
    }

    public static String baseUrl() {
        return FrameworkConfig.get("jira.baseUrl", "");
    }

    public static boolean stubMode() {
        return baseUrl().isEmpty();
    }

    public static String user() {
        return FrameworkConfig.get("jira.user", "");
    }

    public static String apiToken() {
        return FrameworkConfig.get("jira.apiToken", "");
    }

    /** Returns the stub client when no Jira base URL is configured. Real REST client is not implemented yet. */
    public static JiraClient client() {
        if (!stubMode()) {
            throw new UnsupportedOperationException(
                    "REST Jira client is not implemented yet; leave jira.baseUrl blank to use the stub");
        }
        return new InMemoryJiraClient(projectKey());
    }
}
