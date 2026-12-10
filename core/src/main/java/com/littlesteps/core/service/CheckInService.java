package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalTime;

/**
 * Morning drop-off (activity diagram 1).
 *  - Morning log: today only, wake time can't be in the future, breakfast required, locked after check-out.
 *  - Check-in: blocked on a closure day, QR must be scanned at the center, family PIN with 3 tries.
 *  - The child is "Pending" until the teacher confirms they are in the room; confirming updates the ratio.
 */
public class CheckInService {
    public static final int PIN_TRIES = 3;
    private final ServiceContext ctx;
    private final NotificationService notify;
    private final RatioService ratio;
    public CheckInService(ServiceContext ctx, NotificationService notify, RatioService ratio) { this.ctx = ctx; this.notify = notify; this.ratio = ratio; }

    public void saveMorningLog(Session s, long childId, String wake, String food, String notes) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.ensure(childId, ctx.today());
        if ("CheckedOut".equals(att.str("status"))) throw new RuleViolation("LOCKED", child.str("first_name") + " was checked out, so today's log can't be changed.");
        RuleViolation.Form f = new RuleViolation.Form();
        f.check(blank(wake), "wake", "Add the time " + child.str("first_name") + " woke up.");
        if (!f.has("wake")) {
            LocalTime w;
            try { w = LocalTime.parse(wake); } catch (Exception e) { w = null; }
            f.check(w == null, "wake", "Use a time like 06:45.");
            if (w != null) f.check(w.isAfter(ctx.clock.now().toLocalTime()), "wake", "Wake-up time can't be later than now (" + Clock.timeLabel(ctx.clock.now().toLocalTime()) + "). Check AM/PM.");
        }
        f.check(blank(food), "food", "Tap a breakfast or type what " + child.str("first_name") + " ate.");
        f.throwIfAny();
        ctx.attendance.saveMorningLog(att.lng("attendance_id"), wake, food.trim(), notes == null ? "" : notes.trim());
    }

    public void clearMorningLog(Session s, long childId) {
        s.require("Parent");
        s.requireAccessTo(ctx.children.get(childId));
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att != null && !"CheckedOut".equals(att.str("status"))) ctx.attendance.saveMorningLog(att.lng("attendance_id"), null, null, null);
    }

    public int pinTriesLeft(Session s) {
        String v = ctx.ops.setting("pin_tries:" + s.guardianId);
        return v == null ? PIN_TRIES : Integer.parseInt(v);
    }

    /** method is QR or PIN. For QR, atCenter says whether the scan happened at the classroom door. */
    public void checkIn(Session s, long childId, String method, String pin, boolean atCenter) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row closure = ctx.comms.closureOn(ctx.today(), child.lng("classroom_id"));
        if (closure != null) throw new RuleViolation("CLOSED", "The center is closed today: " + closure.str("title"));
        Row att = ctx.attendance.ensure(childId, ctx.today());
        if (!"Expected".equals(att.str("status"))) throw new RuleViolation("ALREADY", child.str("first_name") + " is already checked in today.");
        if ("QR".equals(method)) {
            if (!atCenter) throw new RuleViolation("NOT_AT_CENTER", "This QR code must be scanned at the center. Scan the code by the " + child.str("room_name") + " door, or use your PIN at the front desk.");
        } else if ("PIN".equals(method)) {
            int left = pinTriesLeft(s);
            if (left <= 0) throw new RuleViolation("PIN_LOCKED", "Too many tries. Ask the front desk to check " + child.str("first_name") + " in and reset your PIN.");
            String real = ctx.guardians.guardian(s.guardianId).str("checkin_pin");
            if (pin == null || !pin.equals(real)) {
                final int remaining = left - 1;
                left = remaining;
                throw new RuleViolation("PIN_WRONG", left > 0
                        ? "That PIN doesn't match your family account. Check the 4 digits and try again (" + left + " tries left)."
                        : "Too many tries. Ask the front desk to check " + child.str("first_name") + " in and reset your PIN.")
                        .alsoRecord(() -> ctx.ops.setSetting("pin_tries:" + s.guardianId, String.valueOf(remaining)));
            }
            ctx.ops.setSetting("pin_tries:" + s.guardianId, String.valueOf(PIN_TRIES));
        } else {
            throw new RuleViolation("BAD_METHOD", "Check in with the QR code or your PIN.");
        }
        ctx.attendance.checkIn(att.lng("attendance_id"), ctx.now(), method);
        notify.toStaff("Teacher", "checkin", child.str("first_name") + " is arriving",
                "Checked in by " + s.displayName + " at " + Clock.timeLabel(ctx.now()) + ". Confirm when " + child.str("first_name") + " is in the room.");
    }

    public void cancelCheckIn(Session s, long childId) {
        s.require("Parent");
        s.requireAccessTo(ctx.children.get(childId));
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Pending".equals(att.str("status"))) throw new RuleViolation("NOT_PENDING", "Check-in can only be cancelled before the teacher confirms.");
        ctx.attendance.cancelCheckIn(att.lng("attendance_id"));
    }

    public void confirmArrival(Session s, long childId) {
        s.require("Teacher");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Pending".equals(att.str("status"))) throw new RuleViolation("NOT_PENDING", child.str("first_name") + " hasn't been checked in by a parent.");
        ctx.attendance.confirm(att.lng("attendance_id"), s.staffId);
        ratio.check(child.lng("classroom_id"), "check-in of " + child.str("first_name"));
        String teacher = ctx.ops.staff(s.staffId).str("title_name");
        notify.toGuardiansOfChild(childId, "checkin", child.str("first_name") + " is in the room", teacher + " confirmed " + child.str("first_name") + " is checked in.");
    }

    public void undoConfirm(Session s, long childId) {
        s.require("Teacher");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Present".equals(att.str("status"))) return;
        ctx.attendance.unconfirm(att.lng("attendance_id"));
        ratio.check(child.lng("classroom_id"), "undo");
    }

    static boolean blank(String v) { return v == null || v.trim().isEmpty(); }
}
