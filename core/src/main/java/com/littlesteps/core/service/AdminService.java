package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalDate;

/**
 * Director tools (stories A-E5, A-E6):
 *  - An injury alert closes only after the parents (or an emergency contact) were reached
 *    and the state report filing date is logged; a pick-up alert only after the parents were called.
 *  - Accounts can be deactivated (they lose access at once); a director can't deactivate themself.
 *  - Demo clock: shift the date to show time-based rules such as the tuition grace period.
 */
public class AdminService {
    private final ServiceContext ctx;
    public AdminService(ServiceContext ctx) { this.ctx = ctx; }

    private Row alert(Session s, long id) {
        s.require("Director");
        Row a = ctx.ops.alert(id);
        if (a == null) throw new RuleViolation("NOT_FOUND", "That alert no longer exists.");
        if (a.str("resolved_at") != null) throw new RuleViolation("ALREADY_CLOSED", "This alert is already closed.");
        return a;
    }

    public void logCall(Session s, long id, String result) {
        Row a = alert(s, id);
        if (!"injury".equals(a.str("kind"))) throw new RuleViolation("WRONG_KIND", "Only injury alerts log a call result.");
        if (!"Reached".equals(result) && !"No answer".equals(result)) throw new RuleViolation("BAD_RESULT", "Pick Reached or No answer.");
        ctx.ops.updateAlert(id, "call_result", result);
        ctx.ops.updateAlert(id, "call_at", ctx.now());
    }

    public void logEmergencyContact(Session s, long id) {
        Row a = alert(s, id);
        if (!"No answer".equals(a.str("call_result"))) throw new RuleViolation("CALL_PARENTS_FIRST", "Try the parents first.");
        ctx.ops.updateAlert(id, "emergency_contact_reached", 1);
    }

    public void setFiled(Session s, long id, String date) {
        alert(s, id);
        if (date == null || date.isEmpty()) { ctx.ops.updateAlert(id, "state_report_filed", null); return; }
        LocalDate d;
        try { d = LocalDate.parse(date); } catch (Exception e) { throw new RuleViolation("BAD_DATE", "Pick a valid date."); }
        if (d.isAfter(ctx.clock.today())) throw new RuleViolation("FUTURE", "The filing date can't be in the future.");
        ctx.ops.updateAlert(id, "state_report_filed", date);
    }

    public void logParentsCalled(Session s, long id) {
        alert(s, id);
        ctx.ops.updateAlert(id, "parents_called", 1);
    }

    public void resolve(Session s, long id) {
        Row a = alert(s, id);
        String kind = a.str("kind");
        if ("injury".equals(kind)) {
            boolean reached = "Reached".equals(a.str("call_result")) || a.bool("emergency_contact_reached");
            if (!reached || a.str("state_report_filed") == null) throw new RuleViolation("STEPS_MISSING", "Log the call and the state report filing date before closing.");
        } else if ("pickup".equals(kind)) {
            if (!a.bool("parents_called")) throw new RuleViolation("STEPS_MISSING", "Call the parents before closing.");
        } else if ("ratio".equals(kind)) {
            throw new RuleViolation("STEPS_MISSING", "Assign a float teacher; the alert closes when the ratio is back within the limit.");
        }
        String note = "Closed at " + Clock.timeLabel(ctx.now()) + (a.str("state_report_filed") != null ? " · state report filed " + Clock.shortDate(a.str("state_report_filed")) : "");
        ctx.ops.resolveAlert(id, ctx.now(), note);
    }

    public void setUserActive(Session s, long userId, boolean active) {
        s.require("Director");
        if (userId == s.userId && !active) throw new RuleViolation("SELF", "You can't deactivate your own account.");
        if (ctx.ops.user(userId) == null) throw new RuleViolation("NOT_FOUND", "No such account.");
        ctx.ops.setUserActive(userId, active);
    }

    public void setClockOffset(Session s, long days) {
        s.require("Director");
        if (days < 0 || days > 60) throw new RuleViolation("BAD_OFFSET", "Pick 0 to 60 days.");
        ctx.clock.setOffsetDays(days);
        ctx.ops.setSetting("clock_offset_days", String.valueOf(days));
    }
}
