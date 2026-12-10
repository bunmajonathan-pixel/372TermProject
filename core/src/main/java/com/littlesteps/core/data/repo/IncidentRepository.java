package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** INCIDENT_REPORT ("Whoops Reports"). */
public class IncidentRepository {
    private final Db db;
    public IncidentRepository(Db db) { this.db = db; }

    private static final String SELECT = "SELECT i.*, s.title_name AS staff_title FROM incident_report i JOIN staff s ON s.staff_id = i.staff_id ";
    public long insert(long childId, long staffId, String time, String location, String desc, String treatment, String witnesses, String photo, String severity, String sentAt) {
        return db.insert("INSERT INTO incident_report (child_id, staff_id, incident_time, location, description, treatment, witnesses, photo_url, severity, sent_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
                childId, staffId, time, location, desc, treatment, witnesses, photo, severity, sentAt);
    }
    public Row get(long id) { return db.first(SELECT + "WHERE i.incident_id = ?", id); }
    public List<Row> forChild(long childId) { return db.query(SELECT + "WHERE i.child_id = ? ORDER BY i.incident_time DESC", childId); }
    public List<Row> unsigned(long childId) { return db.query(SELECT + "WHERE i.child_id = ? AND i.signed_at IS NULL ORDER BY i.incident_time", childId); }
    public List<Row> forRoomSince(long roomId, String sinceDate) {
        return db.query(SELECT + "JOIN child c ON c.child_id = i.child_id WHERE c.classroom_id = ? AND substr(i.incident_time,1,10) >= ? ORDER BY i.incident_time DESC", roomId, sinceDate);
    }
    public List<Row> between(String from, String to) { return db.query(SELECT + "WHERE substr(i.incident_time,1,10) BETWEEN ? AND ? ORDER BY i.incident_time DESC", from, to); }
    public void sign(long id, long guardianId, String at, String signature) {
        db.exec("UPDATE incident_report SET signed_by_guardian_id = ?, signed_at = ?, signature_name = ? WHERE incident_id = ?", guardianId, at, signature, id);
    }
}
