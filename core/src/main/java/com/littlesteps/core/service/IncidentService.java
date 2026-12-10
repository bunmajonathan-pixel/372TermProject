package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalTime;

/**
 * Whoops Reports (activity diagram 3, stories T-E5.US1, P-E5.US1):
 *  - Every required field must be filled; the time can't be in the future.
 *  - Parents are notified the moment it is sent (safety notice, always on).
 *  - "Needs medical care" marks it Serious and raises an urgent director alert.
 *  - A guardian signs it with their full name; unsigned reports block check-out.
 */
public class IncidentService {
    private final ServiceContext ctx;
    private final NotificationService notify;
    public IncidentService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public long file(Session s, Long childId, String time, String location, String desc, String treatment, String witnesses, boolean photo, boolean serious) {
        s.require("Teacher");
        RuleViolation.Form f = new RuleViolation.Form();
        f.check(childId == null, "kid", "Choose the child.");
        LocalTime t = null;
        try { if (time != null) t = LocalTime.parse(time); } catch (Exception e) { /* below */ }
        f.check(t == null, "time", "Add the time.");
        if (t != null) f.check(t.isAfter(ctx.clock.now().toLocalTime()), "time", "The time can't be in the future.");
        f.check(CheckInService.blank(location), "location", "Choose where it happened.");
        f.check(CheckInService.blank(desc), "desc", "Describe what happened.");
        f.check(CheckInService.blank(treatment), "treat", "Say what first aid was given.");
        f.check(CheckInService.blank(witnesses), "wit", "Name who saw it, or write \"None\".");
        f.throwIfAny();
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Present".equals(att.str("status"))) throw new RuleViolation("NOT_PRESENT", child.str("first_name") + " isn't checked in today.");
        String when = ctx.clock.today().atTime(t).toString();
        long id = ctx.incidents.insert(childId, s.staffId, when, location, desc.trim(), treatment.trim(), witnesses.trim(), photo ? "photo://incident" : null, serious ? "Serious" : "Minor", ctx.now());
        notify.toGuardiansOfChild(childId, "incident", "Whoops Report for " + child.str("first_name"),
                location + " at " + Clock.timeLabel(when) + ". Please read and sign." + (serious ? " The director is calling you." : ""));
        if (serious) {
            String title = "Serious injury: " + child.str("first_name") + " " + child.str("last_name") + " (" + child.str("room_name").replace(" Room", "") + ")";
            ctx.ops.insertAlert("injury", "urgent", child.lng("classroom_id"), childId, id, title,
                    location + " at " + Clock.timeLabel(when) + ". " + desc.trim(), treatment.trim() + ". Witnesses: " + witnesses.trim(), ctx.now());
            notify.toStaff("Director", "alert", title, "Call the parents and file the state report.");
        }
        return id;
    }

    public void sign(Session s, long incidentId, String signature) {
        s.require("Parent");
        Row w = ctx.incidents.get(incidentId);
        if (w == null) throw new RuleViolation("NOT_FOUND", "That report no longer exists.");
        s.requireAccessTo(ctx.children.get(w.lng("child_id")));
        if (w.str("signed_at") != null) throw new RuleViolation("ALREADY_SIGNED", "This report was already signed.");
        MedicationService.requireFullName(signature);
        ctx.incidents.sign(incidentId, s.guardianId, ctx.now(), signature.trim());
    }
}
