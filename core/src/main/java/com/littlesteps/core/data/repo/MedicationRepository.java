package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** CONSENT, MEDICATION and MEDICATION_DOSE. */
public class MedicationRepository {
    private final Db db;
    public MedicationRepository(Db db) { this.db = db; }

    /** An Active consent of the given type that has not expired on the given date. */
    public Row activeConsent(long childId, String type, String onDate) {
        return db.first("SELECT * FROM consent WHERE child_id = ? AND consent_type = ? AND status = 'Active' AND (expiry_date IS NULL OR expiry_date >= ?) ORDER BY consent_id DESC", childId, type, onDate);
    }
    public long insertConsent(long childId, long guardianId, String type, String signed, String expiry, String signature) {
        return db.insert("INSERT INTO consent (child_id, guardian_id, consent_type, signed_date, expiry_date, status, signature_name) VALUES (?,?,?,?,?, 'Active', ?)", childId, guardianId, type, signed, expiry, signature);
    }
    public void withdrawConsents(long childId, String type) { db.exec("UPDATE consent SET status = 'Withdrawn' WHERE child_id = ? AND consent_type = ? AND status = 'Active'", childId, type); }

    public long insertMedication(long consentId, String name, String dose, String times, String reason, String endDate) {
        return db.insert("INSERT INTO medication (consent_id, medicine_name, dose, times_to_give, reason, end_date, status) VALUES (?,?,?,?,?,?, 'Handover')", consentId, name, dose, times, reason, endDate);
    }

    private static final String SELECT = "SELECT m.*, c.child_id FROM medication m JOIN consent c ON c.consent_id = m.consent_id ";
    public Row get(long medicationId) { return db.first(SELECT + "WHERE m.medication_id = ?", medicationId); }
    public List<Row> forDay(String date) { return db.query(SELECT + "WHERE m.end_date = ? ORDER BY m.medication_id", date); }
    public void setStatus(long medicationId, String status, Long staffId) { db.exec("UPDATE medication SET status = ?, checked_by_staff_id = ? WHERE medication_id = ?", status, staffId, medicationId); }

    public List<Row> doses(long medicationId) { return db.query("SELECT * FROM medication_dose WHERE medication_id = ? ORDER BY dose_id", medicationId); }
    public Row doseForSlot(long medicationId, String slot) { return db.first("SELECT * FROM medication_dose WHERE medication_id = ? AND scheduled_slot = ? ORDER BY dose_id DESC", medicationId, slot); }
    public long insertDose(long medicationId, long staffId, String given, String amount, String slot, String initials, boolean correction) {
        return db.insert("INSERT INTO medication_dose (medication_id, staff_id, given_time, amount_given, scheduled_slot, initials, is_correction) VALUES (?,?,?,?,?,?,?)", medicationId, staffId, given, amount, slot, initials, correction ? 1 : 0);
    }
    public List<Row> dosesBetween(String from, String to) {
        return db.query("SELECT d.*, m.medicine_name, c.child_id FROM medication_dose d JOIN medication m ON m.medication_id = d.medication_id JOIN consent c ON c.consent_id = m.consent_id "
                + "WHERE substr(d.given_time, 1, 10) BETWEEN ? AND ? ORDER BY d.given_time DESC", from, to);
    }
}
