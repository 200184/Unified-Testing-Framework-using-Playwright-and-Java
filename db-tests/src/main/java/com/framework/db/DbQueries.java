package com.framework.db;

import com.framework.core.config.FrameworkConfig;

/**
 * SQL used by tests, kept in config so each environment can use its own schema.
 * Defined as query.<name> in framework.properties and overridden in environments/<env>.properties.
 */
public final class DbQueries {

    private DbQueries() {
    }

    public static String sql(String name) {
        String sql = FrameworkConfig.get("query." + name, "");
        if (sql.isEmpty()) {
            throw new IllegalArgumentException("No SQL configured for query." + name
                    + " (add it to framework.properties or the environment file)");
        }
        return sql;
    }
}
