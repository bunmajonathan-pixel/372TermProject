package com.littlesteps.app;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.ArrayList;
import java.util.List;

/**
 * Data layer on the device: the core Db interface backed by Android's built-in SQLite.
 * The schema itself comes from core's db/schema.sql (created by ApiRouter on first launch).
 */
public class AndroidDb extends SQLiteOpenHelper implements Db {
    private final SQLiteDatabase db;

    public AndroidDb(Context context) {
        super(context, "littlesteps.db", null, 1);
        db = getWritableDatabase();
    }

    @Override public void onConfigure(SQLiteDatabase d) { d.setForeignKeyConstraintsEnabled(true); }
    @Override public void onCreate(SQLiteDatabase d) { /* schema is created by DatabaseInitializer */ }
    @Override public void onUpgrade(SQLiteDatabase d, int oldV, int newV) { /* demo: re-seeded on schema change */ }

    private static Object[] normalize(Object[] args) {
        Object[] out = new Object[args.length];
        for (int i = 0; i < args.length; i++) out[i] = args[i] instanceof Boolean ? (((Boolean) args[i]) ? 1L : 0L) : args[i];
        return out;
    }

    @Override public void exec(String sql, Object... args) {
        String t = sql.trim().toUpperCase(java.util.Locale.ROOT);
        if (t.startsWith("PRAGMA")) {
            if (t.contains("FOREIGN_KEYS")) db.setForeignKeyConstraintsEnabled(t.contains("ON"));
            else db.execSQL(sql);
            return;
        }
        if (args.length == 0) db.execSQL(sql); else db.execSQL(sql, normalize(args));
    }

    @Override public long insert(String sql, Object... args) {
        exec(sql, args);
        return count("SELECT last_insert_rowid()");
    }

    @Override public List<Row> query(String sql, Object... args) {
        String[] sargs = new String[args.length];
        Object[] n = normalize(args);
        for (int i = 0; i < n.length; i++) {
            if (n[i] == null) throw new IllegalArgumentException("null query argument " + i + " in " + sql);
            sargs[i] = String.valueOf(n[i]);
        }
        List<Row> out = new ArrayList<>();
        try (Cursor c = db.rawQuery(sql, sargs)) {
            String[] cols = c.getColumnNames();
            while (c.moveToNext()) {
                Row r = new Row();
                for (int i = 0; i < cols.length; i++) {
                    switch (c.getType(i)) {
                        case Cursor.FIELD_TYPE_INTEGER: r.put(cols[i], c.getLong(i)); break;
                        case Cursor.FIELD_TYPE_FLOAT: r.put(cols[i], c.getDouble(i)); break;
                        case Cursor.FIELD_TYPE_NULL: r.put(cols[i], null); break;
                        default: r.put(cols[i], c.getString(i));
                    }
                }
                out.add(r);
            }
        }
        return out;
    }

    @Override public void inTransaction(Runnable work) {
        db.beginTransaction();
        try {
            work.run();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
