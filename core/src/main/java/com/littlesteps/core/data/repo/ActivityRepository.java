package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** ACTIVITY_LOG: naps, diapers, meals and moods. */
public class ActivityRepository {
    private final Db db;
    public ActivityRepository(Db db) { this.db = db; }

    public long insert(long childId, long staffId, String type, String start, String end, String details) {
        return db.insert("INSERT INTO activity_log (child_id, staff_id, activity_type, start_time, end_time, details) VALUES (?,?,?,?,?,?)", childId, staffId, type, start, end, details);
    }
    public Row runningNap(long childId) { return db.first("SELECT * FROM activity_log WHERE child_id = ? AND activity_type = 'Nap' AND end_time IS NULL", childId); }
    public List<Row> runningNaps() { return db.query("SELECT * FROM activity_log WHERE activity_type = 'Nap' AND end_time IS NULL ORDER BY start_time"); }
    public void endNap(long activityId, String end, String details) { db.exec("UPDATE activity_log SET end_time = ?, details = ? WHERE activity_id = ?", end, details, activityId); }
    public void delete(long activityId) { db.exec("DELETE FROM activity_log WHERE activity_id = ?", activityId); }
    public Row get(long activityId) { return db.first("SELECT * FROM activity_log WHERE activity_id = ?", activityId); }

    public List<Row> forDay(String date) {
        return db.query("SELECT l.*, s.initials, s.first_name AS staff_first, s.last_name AS staff_last FROM activity_log l JOIN staff s ON s.staff_id = l.staff_id "
                + "WHERE substr(l.start_time, 1, 10) = ? ORDER BY l.start_time", date);
    }
    public List<Row> forChildOnDay(long childId, String date) {
        return db.query("SELECT * FROM activity_log WHERE child_id = ? AND substr(start_time, 1, 10) = ? ORDER BY start_time", childId, date);
    }
}
