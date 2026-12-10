package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** MEDIA, MEDIA_TAG and SUPPLY_FLAG. */
public class CareRepository {
    private final Db db;
    public CareRepository(Db db) { this.db = db; }

    public long insertMedia(long staffId, String type, String url, String at, String caption) {
        return db.insert("INSERT INTO media (staff_id, media_type, file_url, captured_at, caption) VALUES (?,?,?,?,?)", staffId, type, url, at, caption);
    }
    public void tag(long mediaId, long childId) { db.exec("INSERT INTO media_tag (media_id, child_id) VALUES (?,?)", mediaId, childId); }
    public List<Row> mediaForChildOnDay(long childId, String date) {
        return db.query("SELECT m.* FROM media m JOIN media_tag t ON t.media_id = m.media_id WHERE t.child_id = ? AND substr(m.captured_at,1,10) = ? ORDER BY m.captured_at", childId, date);
    }

    public List<Row> openFlags(long childId) { return db.query("SELECT * FROM supply_flag WHERE child_id = ? AND resolved = 0 ORDER BY flag_id", childId); }
    public Row flag(long flagId) { return db.first("SELECT * FROM supply_flag WHERE flag_id = ?", flagId); }
    public long insertFlag(long childId, String item, String type, String date) {
        return db.insert("INSERT INTO supply_flag (child_id, item, flag_type, flag_date, resolved) VALUES (?,?,?,?,0)", childId, item, type, date);
    }
    public void setFlagResolved(long flagId, boolean resolved) { db.exec("UPDATE supply_flag SET resolved = ? WHERE flag_id = ?", resolved ? 1 : 0, flagId); }
}
