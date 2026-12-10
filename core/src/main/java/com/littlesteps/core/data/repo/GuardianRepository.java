package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** GUARDIAN and CONTACT (approved pick-up people, emergency contacts). */
public class GuardianRepository {
    private final Db db;
    public GuardianRepository(Db db) { this.db = db; }

    public Row guardian(long id) { return db.first("SELECT * FROM guardian WHERE guardian_id = ?", id); }
    public List<Row> guardiansOf(long familyId) { return db.query("SELECT * FROM guardian WHERE family_id = ? ORDER BY guardian_id", familyId); }
    public Row contact(long id) { return db.first("SELECT * FROM contact WHERE contact_id = ?", id); }
    public List<Row> pickupContacts(long familyId) { return db.query("SELECT * FROM contact WHERE family_id = ? AND can_pick_up = 1 ORDER BY contact_id", familyId); }
    public List<Row> emergencyContacts(long familyId) { return db.query("SELECT * FROM contact WHERE family_id = ? AND is_emergency_contact = 1 ORDER BY contact_id", familyId); }

    public long addPickupContact(long familyId, String name, String rel, String phone) {
        return db.insert("INSERT INTO contact (family_id, full_name, relationship, phone, photo_url, is_emergency_contact, can_pick_up, id_verified) VALUES (?,?,?,?,?,0,1,0)",
                familyId, name, rel, phone, "photo://pending-upload");
    }
    public void setContactPickup(long contactId, boolean allowed) { db.exec("UPDATE contact SET can_pick_up = ? WHERE contact_id = ?", allowed ? 1 : 0, contactId); }
    public void setGuardianPickup(long guardianId, boolean allowed) { db.exec("UPDATE guardian SET pickup_allowed = ? WHERE guardian_id = ?", allowed ? 1 : 0, guardianId); }
    public void markContactVerified(long contactId) { db.exec("UPDATE contact SET id_verified = 1 WHERE contact_id = ?", contactId); }
    public void markGuardianVerified(long guardianId) { db.exec("UPDATE guardian SET id_verified = 1 WHERE guardian_id = ?", guardianId); }
}
