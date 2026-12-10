package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** CHILD, ALLERGY, FAMILY and CLASSROOM. */
public class ChildRepository {
    private final Db db;
    public ChildRepository(Db db) { this.db = db; }

    private static final String SELECT = "SELECT c.*, r.room_name, r.staff_child_ratio, f.family_name FROM child c "
            + "JOIN classroom r ON r.classroom_id = c.classroom_id JOIN family f ON f.family_id = c.family_id ";

    public Row get(long childId) { return db.first(SELECT + "WHERE c.child_id = ?", childId); }
    public List<Row> inRoom(long roomId) { return db.query(SELECT + "WHERE c.classroom_id = ? ORDER BY c.child_id", roomId); }
    public List<Row> ofFamily(long familyId) { return db.query(SELECT + "WHERE c.family_id = ? ORDER BY c.child_id", familyId); }
    public List<Row> all() { return db.query(SELECT + "ORDER BY c.child_id"); }

    public List<String> allergies(long childId) {
        List<String> out = new ArrayList<>();
        for (Row r : db.query("SELECT allergen FROM allergy WHERE child_id = ? ORDER BY allergy_id", childId)) out.add(r.str("allergen"));
        return out;
    }

    /** Every allergen of every child in the room, used to vet snacks. */
    public Set<String> roomAllergens(long roomId) {
        Set<String> out = new LinkedHashSet<>();
        for (Row r : db.query("SELECT DISTINCT a.allergen FROM allergy a JOIN child c ON c.child_id = a.child_id WHERE c.classroom_id = ? ORDER BY a.allergen", roomId)) out.add(r.str("allergen"));
        return out;
    }

    public Row room(long roomId) { return db.first("SELECT * FROM classroom WHERE classroom_id = ?", roomId); }
    public List<Row> rooms() { return db.query("SELECT * FROM classroom ORDER BY classroom_id"); }
    public Row family(long familyId) { return db.first("SELECT * FROM family WHERE family_id = ?", familyId); }
    public List<Row> families() { return db.query("SELECT * FROM family ORDER BY family_id"); }
    public long familiesInRoom(long roomId) { return db.count("SELECT count(DISTINCT family_id) FROM child WHERE classroom_id = ?", roomId); }
}
