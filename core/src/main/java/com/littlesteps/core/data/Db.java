package com.littlesteps.core.data;

import java.util.List;

/**
 * The only thing the data layer needs from a database engine.
 * Android implements it with android.database.sqlite; the desktop harness with SQLite JDBC.
 * Both run the same schema.sql, so the same rules are tested on the same SQL.
 */
public interface Db {
    void exec(String sql, Object... args);

    /** Runs an INSERT and returns the new row id. */
    long insert(String sql, Object... args);

    List<Row> query(String sql, Object... args);

    /** Runs the work atomically: everything is rolled back if it throws. */
    void inTransaction(Runnable work);

    default Row first(String sql, Object... args) {
        List<Row> rows = query(sql, args);
        return rows.isEmpty() ? null : rows.get(0);
    }

    default long count(String sql, Object... args) {
        Row r = first(sql, args);
        if (r == null || r.isEmpty()) return 0;
        Object v = r.values().iterator().next();
        return v == null ? 0 : ((Number) v).longValue();
    }
}
