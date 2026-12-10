package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.util.List;

/**
 * Staff-to-child ratio. A room is over ratio when children are present and
 * (no staff are clocked in, or children / staff exceeds the state limit stored on CLASSROOM).
 * Going over raises one urgent director alert; getting back under resolves it.
 */
public class RatioService {
    private final ServiceContext ctx;
    private final NotificationService notify;
    public RatioService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public static class State {
        public long present; public long staff; public int limit; public boolean over; public String floatName;
    }

    public State state(long roomId) {
        State s = new State();
        s.present = ctx.attendance.presentInRoom(roomId, ctx.today());
        s.staff = ctx.ops.openShifts(roomId, ctx.today()).size();
        String ratio = ctx.children.room(roomId).str("staff_child_ratio");
        s.limit = Integer.parseInt(ratio.substring(ratio.indexOf(':') + 1).trim());
        s.over = s.present > 0 && (s.staff == 0 || (double) s.present / s.staff > s.limit);
        Row f = ctx.ops.floatShift(roomId, ctx.today());
        s.floatName = f == null ? null : f.str("label").substring("Float:".length());
        return s;
    }

    public State check(long roomId, String reason) {
        State s = state(roomId);
        Row open = ctx.ops.openAlert("ratio", roomId);
        String room = ctx.children.room(roomId).str("room_name");
        if (s.over && open == null) {
            String body = s.present + " children with " + s.staff + " staff (limit 1:" + s.limit + "). Triggered by " + reason + ".";
            ctx.ops.insertAlert("ratio", "urgent", roomId, null, null, "Over ratio: " + room, body, null, ctx.now());
            notify.toStaff("Director", "alert", "Over ratio: " + room, body);
        } else if (!s.over && open != null) {
            ctx.ops.resolveAlert(open.lng("alert_id"), ctx.now(), "Ratio back within limit at " + Clock.timeLabel(ctx.now()));
        }
        return s;
    }

    public State clockIn(Session s) {
        s.require("Teacher");
        ctx.ops.clockIn(null, s.roomId, ctx.today(), ctx.now(), "Staff member");
        return check(s.roomId, "staff clock-in");
    }

    public State clockOut(Session s) {
        s.require("Teacher");
        List<Row> open = ctx.ops.openShifts(s.roomId, ctx.today());
        if (open.isEmpty()) throw new RuleViolation("NO_STAFF", "Nobody is clocked in to this room.");
        ctx.ops.clockOut(open.get(open.size() - 1).lng("shift_id"), ctx.now());
        return check(s.roomId, "staff clock-out");
    }

    /** Director sends a float teacher to the room named on the ratio alert. */
    public void assignFloat(Session s, long alertId, String who) {
        s.require("Director");
        Row a = ctx.ops.alert(alertId);
        if (a == null || !"ratio".equals(a.str("kind"))) throw new RuleViolation("NOT_FOUND", "That ratio alert no longer exists.");
        if (a.str("resolved_at") != null) throw new RuleViolation("ALREADY_CLOSED", "This alert is already closed.");
        long roomId = a.lng("classroom_id");
        ctx.ops.clockIn(null, roomId, ctx.today(), ctx.now(), "Float:" + who);
        ctx.ops.resolveAlert(alertId, ctx.now(), who + " assigned at " + Clock.timeLabel(ctx.now()));
        notify.toStaff("Teacher", "alert", "Float teacher on the way", who + " is coming to " + ctx.children.room(roomId).str("room_name") + ".");
        check(roomId, "float teacher");
    }
}
