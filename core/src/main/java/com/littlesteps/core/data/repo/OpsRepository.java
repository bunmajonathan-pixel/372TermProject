package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** STAFF plus the operational tables: staff_shift, safety_alert, pickup_request, app_user, app_setting. */
public class OpsRepository {
    private final Db db;
    public OpsRepository(Db db) { this.db = db; }

    // staff and shifts
    public Row staff(long id) { return db.first("SELECT * FROM staff WHERE staff_id = ?", id); }
    public List<Row> openShifts(long roomId, String date) { return db.query("SELECT * FROM staff_shift WHERE classroom_id = ? AND shift_date = ? AND clock_out IS NULL ORDER BY shift_id", roomId, date); }
    public long clockIn(Long staffId, long roomId, String date, String at, String label) {
        return db.insert("INSERT INTO staff_shift (staff_id, classroom_id, shift_date, clock_in, label) VALUES (?,?,?,?,?)", staffId, roomId, date, at, label);
    }
    public void clockOut(long shiftId, String at) { db.exec("UPDATE staff_shift SET clock_out = ? WHERE shift_id = ?", at, shiftId); }
    public Row floatShift(long roomId, String date) { return db.first("SELECT * FROM staff_shift WHERE classroom_id = ? AND shift_date = ? AND label LIKE 'Float:%' AND clock_out IS NULL ORDER BY shift_id DESC", roomId, date); }

    // alerts
    public long insertAlert(String kind, String level, Long roomId, Long childId, Long incidentId, String title, String body, String report, String at) {
        return db.insert("INSERT INTO safety_alert (kind, level, classroom_id, child_id, incident_id, title, body, report_summary, raised_at) VALUES (?,?,?,?,?,?,?,?,?)",
                kind, level, roomId, childId, incidentId, title, body, report, at);
    }
    public boolean hasActiveAccount(long guardianId) { return db.first("SELECT user_id FROM app_user WHERE guardian_id = ? AND active = 1", guardianId) != null; }
    public boolean refusedToday(long childId, Long guardianId, Long contactId, String date) {
        if (guardianId == null && contactId == null) return false;
        return db.first("SELECT request_id FROM pickup_request WHERE child_id = ? AND stage = 'Refused' AND substr(requested_at,1,10) = ? AND "
                + (guardianId != null ? "guardian_id = ?" : "contact_id = ?"), childId, date, guardianId != null ? guardianId : contactId) != null;
    }
    public Row alert(long id) { return db.first("SELECT * FROM safety_alert WHERE alert_id = ?", id); }
    public List<Row> alerts() { return db.query("SELECT * FROM safety_alert ORDER BY raised_at DESC, alert_id DESC"); }
    public Row openAlert(String kind, long roomId) { return db.first("SELECT * FROM safety_alert WHERE kind = ? AND classroom_id = ? AND resolved_at IS NULL", kind, roomId); }
    public void updateAlert(long id, String column, Object value) {
        if (!column.matches("[a-z_]+")) throw new IllegalArgumentException(column);
        db.exec("UPDATE safety_alert SET " + column + " = ? WHERE alert_id = ?", value, id);
    }
    public void resolveAlert(long id, String at, String note) { db.exec("UPDATE safety_alert SET resolved_at = ?, resolution_note = ? WHERE alert_id = ?", at, note, id); }

    // pick-up requests
    public Row latestPickup(long childId, String date) {
        return db.first("SELECT * FROM pickup_request WHERE child_id = ? AND substr(requested_at,1,10) = ? AND stage <> 'Cancelled' ORDER BY request_id DESC", childId, date);
    }
    public List<Row> pickupsAwaitingStaff(String date) {
        return db.query("SELECT * FROM pickup_request WHERE stage IN ('Requested','VerifyId') AND substr(requested_at,1,10) = ? ORDER BY request_id", date);
    }
    public Row pickup(long id) { return db.first("SELECT * FROM pickup_request WHERE request_id = ?", id); }
    public long insertPickup(long childId, Long guardianId, Long contactId, String name, String rel, String stage, String reason, String method, String at) {
        return db.insert("INSERT INTO pickup_request (child_id, guardian_id, contact_id, person_name, person_relationship, stage, reason, verify_method, requested_at) VALUES (?,?,?,?,?,?,?,?,?)",
                childId, guardianId, contactId, name, rel, stage, reason, method, at);
    }
    public void setPickupStage(long id, String stage, String closedAt) { db.exec("UPDATE pickup_request SET stage = ?, closed_at = ? WHERE request_id = ?", stage, closedAt, id); }

    // users
    public List<Row> users() { return db.query("SELECT * FROM app_user ORDER BY user_id"); }
    public Row user(long id) { return db.first("SELECT * FROM app_user WHERE user_id = ?", id); }
    public void setUserActive(long id, boolean active) { db.exec("UPDATE app_user SET active = ? WHERE user_id = ?", active ? 1 : 0, id); }

    // settings
    public String setting(String key) { Row r = db.first("SELECT setting_value FROM app_setting WHERE setting_key = ?", key); return r == null ? null : r.str("setting_value"); }
    public void setSetting(String key, String value) { db.exec("INSERT OR REPLACE INTO app_setting (setting_key, setting_value) VALUES (?,?)", key, value); }
}
