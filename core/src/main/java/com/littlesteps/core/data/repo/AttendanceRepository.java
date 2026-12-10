package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** ATTENDANCE: one row per child per day, holding the morning log, check-in and check-out. */
public class AttendanceRepository {
    private final Db db;
    public AttendanceRepository(Db db) { this.db = db; }

    public Row forDay(long childId, String date) { return db.first("SELECT * FROM attendance WHERE child_id = ? AND attend_date = ?", childId, date); }

    /** Returns the row for the day, creating an "Expected" row if needed. */
    public Row ensure(long childId, String date) {
        Row r = forDay(childId, date);
        if (r != null) return r;
        db.insert("INSERT INTO attendance (child_id, attend_date, status) VALUES (?,?, 'Expected')", childId, date);
        return forDay(childId, date);
    }

    public void saveMorningLog(long attendanceId, String wake, String breakfast, String notes) {
        db.exec("UPDATE attendance SET wake_time = ?, breakfast = ?, morning_notes = ? WHERE attendance_id = ?", wake, breakfast, notes, attendanceId);
    }
    public void checkIn(long attendanceId, String at, String method) {
        db.exec("UPDATE attendance SET status = 'Pending', checkin_time = ?, checkin_method = ? WHERE attendance_id = ?", at, method, attendanceId);
    }
    public void cancelCheckIn(long attendanceId) {
        db.exec("UPDATE attendance SET status = 'Expected', checkin_time = NULL, checkin_method = NULL WHERE attendance_id = ?", attendanceId);
    }
    public void confirm(long attendanceId, long staffId) {
        db.exec("UPDATE attendance SET status = 'Present', confirmed_by_staff_id = ? WHERE attendance_id = ?", staffId, attendanceId);
    }
    public void unconfirm(long attendanceId) {
        db.exec("UPDATE attendance SET status = 'Pending', confirmed_by_staff_id = NULL WHERE attendance_id = ?", attendanceId);
    }
    public void checkOut(long attendanceId, String at, Long guardianId, Long contactId) {
        db.exec("UPDATE attendance SET status = 'CheckedOut', checkout_time = ?, checkout_guardian_id = ?, checkout_contact_id = ? WHERE attendance_id = ?", at, guardianId, contactId, attendanceId);
    }
    public long presentInRoom(long roomId, String date) {
        return db.count("SELECT count(*) FROM attendance a JOIN child c ON c.child_id = a.child_id WHERE c.classroom_id = ? AND a.attend_date = ? AND a.status = 'Present'", roomId, date);
    }
    public List<Row> between(String from, String to) {
        return db.query("SELECT a.*, c.first_name, c.last_name, c.classroom_id, r.room_name FROM attendance a JOIN child c ON c.child_id = a.child_id "
                + "JOIN classroom r ON r.classroom_id = c.classroom_id WHERE a.attend_date BETWEEN ? AND ? AND a.status <> 'Expected' ORDER BY a.attend_date DESC, c.child_id", from, to);
    }
}
