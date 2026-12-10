package com.littlesteps.core.service;

import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;

/** Demo sign-in. A deactivated account (Director > Records > Access) can't sign in. */
public class AuthService {
    private final ServiceContext ctx;
    public AuthService(ServiceContext ctx) { this.ctx = ctx; }

    public Session login(long userId) {
        Row u = ctx.ops.user(userId);
        if (u == null) throw new RuleViolation("NOT_FOUND", "No such account.");
        if (!u.bool("active")) throw new RuleViolation("DEACTIVATED", u.str("display_name") + "'s account was deactivated by the director, so it can't sign in.");
        ctx.ops.setSetting("current_user", String.valueOf(userId));
        return current();
    }

    public void logout() { ctx.ops.setSetting("current_user", null); }

    /** The signed-in session, or null. */
    public Session current() {
        String id = ctx.ops.setting("current_user");
        if (id == null) return null;
        Row u = ctx.ops.user(Long.parseLong(id));
        if (u == null || !u.bool("active")) { logout(); return null; }
        Long guardianId = u.lngOrNull("guardian_id");
        Long staffId = u.lngOrNull("staff_id");
        Long familyId = null, roomId = null;
        if (guardianId != null) familyId = ctx.guardians.guardian(guardianId).lng("family_id");
        if (staffId != null) roomId = ctx.ops.staff(staffId).lngOrNull("classroom_id");
        return new Session(userId(u), u.str("role"), u.str("display_name"), guardianId, familyId, staffId, roomId);
    }

    public Session requireSession() {
        Session s = current();
        if (s == null) throw new RuleViolation("SIGNED_OUT", "Please choose a demo account first.");
        return s;
    }

    private static long userId(Row u) { return u.lng("user_id"); }
}
