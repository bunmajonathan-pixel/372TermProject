package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Daily care logging (activity diagram 2): naps, diapers, meals and moods for one or many children.
 * Only children who are checked in and confirmed can be logged. A teacher can undo their own entries.
 */
public class CareService {
    private final ServiceContext ctx;
    public CareService(ServiceContext ctx) { this.ctx = ctx; }

    private Row presentChild(Session s, long childId) {
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Present".equals(att.str("status")))
            throw new RuleViolation("NOT_PRESENT", "Care can only be logged for children who are checked in. " + child.str("first_name") + " isn't.");
        return child;
    }

    /** type is Diaper, Meal or Mood. Returns the new ACTIVITY_LOG ids (for undo). */
    public List<Long> log(Session s, String type, List<Long> childIds, String details) {
        s.require("Teacher");
        if (childIds == null || childIds.isEmpty()) throw new RuleViolation("NO_CHILDREN", "Pick at least one child.");
        if (!(type.equals("Diaper") || type.equals("Meal") || type.equals("Mood"))) throw new RuleViolation("BAD_TYPE", "Unknown care type.");
        if (CheckInService.blank(details)) throw new RuleViolation("NO_DETAILS", "Choose the details before saving.");
        for (long id : childIds) presentChild(s, id);
        List<Long> ids = new ArrayList<>();
        String now = ctx.now();
        for (long id : childIds) ids.add(ctx.activities.insert(id, s.staffId, type, now, now, details));
        return ids;
    }

    public void startNap(Session s, List<Long> childIds) {
        s.require("Teacher");
        if (childIds == null || childIds.isEmpty()) throw new RuleViolation("NO_CHILDREN", "Pick at least one child.");
        for (long id : childIds) {
            Row c = presentChild(s, id);
            if (ctx.activities.runningNap(id) != null) throw new RuleViolation("NAPPING", c.str("first_name") + " is already napping.");
        }
        for (long id : childIds) ctx.activities.insert(id, s.staffId, "Nap", ctx.now(), null, null);
    }

    /** Ends the running nap and stores its duration. Returns the activity id. */
    public long endNap(Session s, long childId) {
        s.require("Teacher");
        Row c = ctx.children.get(childId);
        s.requireAccessTo(c);
        Row nap = ctx.activities.runningNap(childId);
        if (nap == null) throw new RuleViolation("NOT_NAPPING", c.str("first_name") + " isn't napping.");
        long mins = Math.max(1, Duration.between(LocalDateTime.parse(nap.str("start_time")), ctx.clock.now()).toMinutes());
        String dur = (mins / 60 > 0 ? (mins / 60) + "h " : "") + (mins % 60) + "m";
        ctx.activities.endNap(nap.lng("activity_id"), ctx.now(), dur);
        return nap.lng("activity_id");
    }

    /** Undo is limited to the teacher who saved the entry, within 10 minutes. */
    public void undo(Session s, List<Long> activityIds) {
        s.require("Teacher");
        for (long id : activityIds) {
            Row a = ctx.activities.get(id);
            if (a == null) continue;
            if (a.lng("staff_id") != s.staffId) throw new RuleViolation("NOT_YOURS", "You can only undo your own entries.");
            if (Duration.between(LocalDateTime.parse(a.str("start_time")), ctx.clock.now()).toMinutes() > 10 && a.str("end_time") != null
                    && Duration.between(LocalDateTime.parse(a.str("end_time")), ctx.clock.now()).toMinutes() > 10)
                throw new RuleViolation("TOO_LATE", "Entries can only be undone for 10 minutes. Ask the director to correct it.");
        }
        for (long id : activityIds) {
            Row a = ctx.activities.get(id);
            if (a == null) continue;
            if ("Nap".equals(a.str("activity_type"))) ctx.activities.endNap(id, null, null); // re-open the nap
            else ctx.activities.delete(id);
        }
    }

    static String timeOf(String iso) { return Clock.timeLabel(iso); }
}
