package com.littlesteps.core.service;

import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;

/** The signed-in demo account and the role-based access rules that go with it. */
public class Session {
    public final long userId;
    public final String role;          // Parent, Teacher, Director
    public final String displayName;
    public final Long guardianId;
    public final Long familyId;
    public final Long staffId;
    public final Long roomId;          // teacher's room

    public Session(long userId, String role, String displayName, Long guardianId, Long familyId, Long staffId, Long roomId) {
        this.userId = userId; this.role = role; this.displayName = displayName;
        this.guardianId = guardianId; this.familyId = familyId; this.staffId = staffId; this.roomId = roomId;
    }

    public boolean isParent() { return "Parent".equals(role); }
    public boolean isTeacher() { return "Teacher".equals(role); }
    public boolean isDirector() { return "Director".equals(role); }

    public void require(String... roles) {
        for (String r : roles) if (r.equals(role)) return;
        throw new RuleViolation("FORBIDDEN", "Your " + role.toLowerCase(java.util.Locale.ROOT) + " account can't do that.");
    }

    /** Parents may act only on their own children; teachers only on children in their room; directors on everyone. */
    public void requireAccessTo(Row child) {
        if (child == null) throw new RuleViolation("NOT_FOUND", "That child isn't enrolled.");
        if (isDirector()) return;
        if (isParent() && familyId != null && familyId == child.lng("family_id")) return;
        if (isTeacher() && roomId != null && roomId == child.lng("classroom_id")) return;
        throw new RuleViolation("FORBIDDEN", "You can only see children you are responsible for.");
    }
}
