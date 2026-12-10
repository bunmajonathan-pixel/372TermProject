package com.littlesteps.desktop;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Desktop implementation of the data-layer Db interface on SQLite JDBC (same engine as Android). */
public class JdbcDb implements Db {
    private final Connection conn;
    private int depth = 0;

    public JdbcDb(String url) {
        try {
            conn = DriverManager.getConnection(url);
            try (Statement st = conn.createStatement()) { st.execute("PRAGMA foreign_keys = ON"); }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public static JdbcDb inMemory() { return new JdbcDb("jdbc:sqlite::memory:"); }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            Object v = args[i];
            if (v instanceof Boolean) v = ((Boolean) v) ? 1 : 0;
            ps.setObject(i + 1, v);
        }
        return ps;
    }

    @Override public void exec(String sql, Object... args) {
        try (PreparedStatement ps = prepare(sql, args)) { ps.execute(); } catch (SQLException e) { throw new IllegalStateException(sql + ": " + e.getMessage(), e); }
    }

    @Override public long insert(String sql, Object... args) {
        exec(sql, args);
        return count("SELECT last_insert_rowid()");
    }

    @Override public List<Row> query(String sql, Object... args) {
        try (PreparedStatement ps = prepare(sql, args); ResultSet rs = ps.executeQuery()) {
            List<Row> out = new ArrayList<>();
            ResultSetMetaData md = rs.getMetaData();
            while (rs.next()) {
                Row r = new Row();
                for (int i = 1; i <= md.getColumnCount(); i++) {
                    Object v = rs.getObject(i);
                    if (v instanceof Integer) v = ((Integer) v).longValue();
                    r.put(md.getColumnLabel(i), v);
                }
                out.add(r);
            }
            return out;
        } catch (SQLException e) { throw new IllegalStateException(sql + ": " + e.getMessage(), e); }
    }

    @Override public synchronized void inTransaction(Runnable work) {
        try {
            if (depth++ == 0) conn.setAutoCommit(false);
            work.run();
            if (depth == 1) conn.commit();
        } catch (RuntimeException e) {
            if (depth == 1) { try { conn.rollback(); } catch (SQLException ignored) { } }
            throw e;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        } finally {
            if (--depth == 0) { try { conn.setAutoCommit(true); } catch (SQLException ignored) { } }
        }
    }
}
