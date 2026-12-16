package com.littlesteps.core.data;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Creates the schema from db/schema.sql (a classpath resource shared by Android and desktop). */
public final class DatabaseInitializer {
    public static final int SCHEMA_VERSION = 2; // bump whenever the schema or the demo seed changes

    private DatabaseInitializer() {}

    public static List<String> schemaStatements() {
        String sql = readResource("/db/schema.sql");
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String line : sql.split("\n")) {
            String t = line.trim();
            if (t.startsWith("--") || t.isEmpty()) continue;
            int c = line.indexOf("--");
            cur.append(c >= 0 ? line.substring(0, c) : line).append('\n');
            if (cur.toString().trim().endsWith(";")) {
                String s = cur.toString().trim();
                out.add(s.substring(0, s.length() - 1));
                cur.setLength(0);
            }
        }
        return out;
    }

    /** Drops every table and recreates the schema. Used on first launch and by "Reset demo". */
    public static void recreate(Db db) {
        db.exec("PRAGMA foreign_keys = OFF");
        for (Row r : db.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'android_%'")) {
            db.exec("DROP TABLE IF EXISTS " + r.str("name"));
        }
        for (String s : schemaStatements()) {
            if (s.toUpperCase(java.util.Locale.ROOT).startsWith("PRAGMA")) continue;
            db.exec(s);
        }
        db.exec("PRAGMA foreign_keys = ON");
    }

    public static boolean isInitialized(Db db) {
        return db.count("SELECT count(*) FROM sqlite_master WHERE type='table' AND name='app_setting'") > 0
                && db.count("SELECT count(*) FROM app_setting WHERE setting_key='schema_version'") > 0;
    }

    static String readResource(String path) {
        try (InputStream in = DatabaseInitializer.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing resource " + path);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return bos.toString(StandardCharsets.UTF_8.name());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
