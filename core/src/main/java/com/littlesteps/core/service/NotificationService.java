package com.littlesteps.core.service;

import com.littlesteps.core.data.Row;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Creates push notifications. Rules:
 *  - Safety categories (incident, pickup) are always delivered, whatever the parent's settings.
 *  - Other categories respect each guardian's on/off preference.
 *  - A guardian under a custody restriction never receives notices about the child.
 * Scheduled REMINDER rows become notifications once they are due.
 */
public class NotificationService {
    public static final List<String> SAFETY = Arrays.asList("incident", "pickup");
    private final ServiceContext ctx;
    public NotificationService(ServiceContext ctx) { this.ctx = ctx; }

    public void toGuardiansOfChild(long childId, String category, String title, String body) {
        Row child = ctx.children.get(childId);
        toFamily(child.lng("family_id"), category, title, body);
    }

    public void toFamily(long familyId, String category, String title, String body) {
        boolean safety = SAFETY.contains(category);
        for (Row g : ctx.guardians.guardiansOf(familyId)) {
            if (g.str("custody_restriction") != null) continue;
            Boolean pref = ctx.comms.pref(g.lng("guardian_id"), category);
            String suppressed = (!safety && pref != null && !pref) ? "Turned off in notification settings" : null;
            ctx.comms.insertNotification("Parent", g.lng("guardian_id"), category, title, body, safety, ctx.now(), suppressed);
        }
    }

    public void toStaff(String role, String category, String title, String body) {
        ctx.comms.insertNotification(role, null, category, title, body, SAFETY.contains(category) || "alert".equals(category), ctx.now(), null);
    }

    public boolean isEnabled(long guardianId, String category) {
        if (SAFETY.contains(category)) return true;
        Boolean p = ctx.comms.pref(guardianId, category);
        return p == null || p;
    }

    public void setEnabled(long guardianId, String category, boolean on) {
        if (SAFETY.contains(category) && !on) throw new com.littlesteps.core.RuleViolation("SAFETY_LOCKED", "Safety alerts can't be turned off.");
        ctx.comms.setPref(guardianId, category, on);
    }

    /** Turns due reminders into notifications, then returns and marks every undelivered notification. */
    public List<Row> drain() {
        for (Row r : ctx.comms.dueReminders(ctx.now())) {
            String title = "Reminder: " + r.str("reminder_type");
            ctx.comms.insertNotification("Parent", r.lng("guardian_id"), "reminder", title, r.str("message"), false, ctx.now(), null);
            ctx.comms.setReminderStatus(r.lng("reminder_id"), "Sent");
        }
        List<Row> out = new ArrayList<>(ctx.comms.undelivered());
        for (Row n : out) ctx.comms.markDelivered(n.lng("notification_id"));
        return out;
    }
}
