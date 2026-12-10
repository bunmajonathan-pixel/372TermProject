package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** ANNOUNCEMENT, EVENT, SNACK_DUTY, REMINDER, plus the NOTIFICATION outbox and preferences. */
public class CommsRepository {
    private final Db db;
    public CommsRepository(Db db) { this.db = db; }

    // announcements
    public long insertAnnouncement(long staffId, Long roomId, String category, String title, String body, String effective, String effectiveEnd, String publishAt) {
        return db.insert("INSERT INTO announcement (staff_id, classroom_id, category, title, body, effective_date, effective_end_date, publish_at) VALUES (?,?,?,?,?,?,?,?)",
                staffId, roomId, category, title, body, effective, effectiveEnd, publishAt);
    }
    public void deleteAnnouncement(long id) { db.exec("DELETE FROM announcement WHERE announcement_id = ?", id); }
    public List<Row> newsFor(long roomId) {
        return db.query("SELECT * FROM announcement WHERE category IN ('News','Closure') AND (classroom_id IS NULL OR classroom_id = ?) ORDER BY publish_at DESC", roomId);
    }
    public List<Row> menu() { return db.query("SELECT * FROM announcement WHERE category = 'Menu' ORDER BY announcement_id"); }
    /** A closure covering the date for everyone or for this room. */
    public Row closureOn(String date, long roomId) {
        return db.first("SELECT * FROM announcement WHERE category = 'Closure' AND (classroom_id IS NULL OR classroom_id = ?) AND effective_date <= ? AND coalesce(effective_end_date, effective_date) >= ? ORDER BY publish_at DESC",
                roomId, date, date);
    }

    // snack duty
    public List<Row> snackDuties(long roomId, String from, String to) { return db.query("SELECT * FROM snack_duty WHERE classroom_id = ? AND duty_date BETWEEN ? AND ? ORDER BY duty_date", roomId, from, to); }
    public Row snackDutyOn(long roomId, String date) { return db.first("SELECT * FROM snack_duty WHERE classroom_id = ? AND duty_date = ?", roomId, date); }
    public Row nextSnackDutyForFamily(long familyId, String from) { return db.first("SELECT * FROM snack_duty WHERE family_id = ? AND duty_date >= ? ORDER BY duty_date", familyId, from); }
    public long insertSnackDuty(long familyId, long roomId, String date, String item) {
        return db.insert("INSERT INTO snack_duty (family_id, classroom_id, duty_date, snack_item) VALUES (?,?,?,?)", familyId, roomId, date, item);
    }

    // reminders
    public long insertReminder(long guardianId, Long eventId, String type, String message, String when) {
        return db.insert("INSERT INTO reminder (guardian_id, event_id, reminder_type, message, scheduled_for, channel, status) VALUES (?,?,?,?,?, 'Push', 'Scheduled')", guardianId, eventId, type, message, when);
    }
    public List<Row> dueReminders(String now) { return db.query("SELECT * FROM reminder WHERE status = 'Scheduled' AND scheduled_for <= ? ORDER BY scheduled_for", now); }
    public List<Row> scheduledReminders() { return db.query("SELECT * FROM reminder WHERE status = 'Scheduled' ORDER BY scheduled_for"); }
    public void setReminderStatus(long id, String status) { db.exec("UPDATE reminder SET status = ? WHERE reminder_id = ?", status, id); }
    public List<Row> events() { return db.query("SELECT * FROM event ORDER BY event_id"); }

    // notifications
    public long insertNotification(String role, Long guardianId, String category, String title, String body, boolean safety, String at, String suppressed) {
        return db.insert("INSERT INTO notification (recipient_role, guardian_id, category, title, body, is_safety, created_at, delivered, suppressed_reason) VALUES (?,?,?,?,?,?,?,?,?)",
                role, guardianId, category, title, body, safety ? 1 : 0, at, suppressed == null ? 0 : 1, suppressed);
    }
    public List<Row> undelivered() { return db.query("SELECT * FROM notification WHERE delivered = 0 ORDER BY notification_id"); }
    public void markDelivered(long id) { db.exec("UPDATE notification SET delivered = 1 WHERE notification_id = ?", id); }
    public Boolean pref(long guardianId, String category) {
        Row r = db.first("SELECT enabled FROM notification_pref WHERE guardian_id = ? AND category = ?", guardianId, category);
        return r == null ? null : r.bool("enabled");
    }
    public void setPref(long guardianId, String category, boolean on) {
        db.exec("INSERT OR REPLACE INTO notification_pref (guardian_id, category, enabled) VALUES (?,?,?)", guardianId, category, on ? 1 : 0);
    }
}
