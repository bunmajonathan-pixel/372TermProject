package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Afternoon pick-up (activity diagram 4, stories P-E3, T-E6):
 *  - Only approved people can collect a child: the parent, guardians not removed from the list,
 *    and contacts with can_pick_up. A guardian with a custody restriction, or anyone not listed,
 *    is blocked; the child stays in care and the director gets an urgent alert.
 *  - Unsigned Whoops Reports must be signed before a hand-over can be requested.
 *  - First-time pick-up people show photo ID; a mismatch refuses release and alerts the director.
 *  - Hand-over records check-out on ATTENDANCE, clears take-home flags, updates the ratio,
 *    and schedules a 7 PM "bring tomorrow" reminder.
 * Person keys: "me", "g:<guardian_id>", "c:<contact_id>", "stranger".
 */
public class PickupService {
    private final ServiceContext ctx;
    private final NotificationService notify;
    private final RatioService ratio;
    public PickupService(ServiceContext ctx, NotificationService notify, RatioService ratio) { this.ctx = ctx; this.notify = notify; this.ratio = ratio; }

    public long addPerson(Session s, long childId, String name, String rel, String phone, boolean photo) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        RuleViolation.Form f = new RuleViolation.Form();
        f.check(name == null || name.trim().split("\\s+").length < 2, "name", "Enter first and last name, as on their ID.");
        f.check(CheckInService.blank(rel), "rel", "Pick a relationship.");
        f.check(phone == null || phone.replaceAll("\\D", "").length() != 10, "phone", "Enter a 10-digit mobile number.");
        f.check(!photo, "photo", "Add a photo so teachers can recognize them.");
        f.throwIfAny();
        for (Row g : ctx.guardians.guardiansOf(child.lng("family_id")))
            if (g.str("custody_restriction") != null && (g.str("first_name") + " " + g.str("last_name")).equalsIgnoreCase(name.trim()))
                throw new RuleViolation("RESTRICTED", name.trim() + " is restricted from pick-up by a court order on file. Only the center can change this.");
        String digits = phone.replaceAll("\\D", "");
        String pretty = "(" + digits.substring(0, 3) + ") " + digits.substring(3, 6) + "-" + digits.substring(6);
        return ctx.guardians.addPickupContact(child.lng("family_id"), name.trim(), rel, pretty);
    }

    public void setPersonAllowed(Session s, long childId, String key, boolean allowed) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        if (key.startsWith("c:")) {
            Row c = ctx.guardians.contact(Long.parseLong(key.substring(2)));
            if (c == null || c.lng("family_id") != child.lng("family_id")) throw new RuleViolation("NOT_FOUND", "That person isn't on your list.");
            ctx.guardians.setContactPickup(c.lng("contact_id"), allowed);
        } else if (key.startsWith("g:")) {
            Row g = ctx.guardians.guardian(Long.parseLong(key.substring(2)));
            if (g == null || g.lng("family_id") != child.lng("family_id")) throw new RuleViolation("NOT_FOUND", "That person isn't on your list.");
            if (g.lng("guardian_id") == s.guardianId) throw new RuleViolation("SELF", "You can't remove yourself.");
            if (g.str("custody_restriction") != null) throw new RuleViolation("RESTRICTED", "Court-order restrictions can only be changed by the center.");
            ctx.guardians.setGuardianPickup(g.lng("guardian_id"), allowed);
        } else throw new RuleViolation("NOT_FOUND", "Unknown person.");
    }

    private static class Person { Long guardianId, contactId; String name, rel, block; boolean verified; }

    private Person resolve(Session s, Row child, String key) {
        Person p = new Person();
        long fam = child.lng("family_id");
        if ("me".equals(key)) key = "g:" + s.guardianId;
        if (key.startsWith("g:")) {
            Row g = ctx.guardians.guardian(Long.parseLong(key.substring(2)));
            if (g == null || g.lng("family_id") != fam) { p.name = "Unlisted adult"; p.rel = "Unknown"; p.block = "This adult is not on " + child.str("first_name") + "'s approved pick-up list."; return p; }
            p.guardianId = g.lng("guardian_id"); p.name = g.str("first_name") + " " + g.str("last_name"); p.rel = g.str("relationship", "Guardian"); p.verified = g.bool("id_verified");
            if (g.str("custody_restriction") != null) p.block = p.name + " is restricted from picking up " + child.str("first_name") + " by a court order on file.";
            else if (!g.bool("pickup_allowed")) p.block = p.name + " was removed from " + child.str("first_name") + "'s pick-up list.";
        } else if (key.startsWith("c:")) {
            Row c = ctx.guardians.contact(Long.parseLong(key.substring(2)));
            if (c == null || c.lng("family_id") != fam) { p.name = "Unlisted adult"; p.rel = "Unknown"; p.block = "This adult is not on " + child.str("first_name") + "'s approved pick-up list."; return p; }
            p.contactId = c.lng("contact_id"); p.name = c.str("full_name"); p.rel = c.str("relationship"); p.verified = c.bool("id_verified");
            if (!c.bool("can_pick_up")) p.block = p.name + " is not on " + child.str("first_name") + "'s approved pick-up list.";
            else if (c.str("one_time_date") != null && !c.str("one_time_date").equals(ctx.today())) p.block = p.name + " is only approved for " + Clock.shortDate(c.str("one_time_date")) + ".";
        } else {
            p.name = "Unlisted adult"; p.rel = "Unknown"; p.block = "This adult is not on " + child.str("first_name") + "'s approved pick-up list.";
        }
        return p;
    }

    /** Step 1: who is picking up. Blocked people end the flow here, with a director alert. Returns true if allowed. */
    public boolean selectPerson(Session s, long childId, String key) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Person p = resolve(s, child, key);
        if (p.block != null) { block(child, p); return false; }
        if (ctx.ops.refusedToday(childId, p.guardianId, p.contactId, ctx.today()))
            throw new RuleViolation("ID_REFUSED", "Release to " + p.name + " was refused today after a photo-ID mismatch. Choose another approved adult.");
        return true;
    }

    private void block(Row child, Person p) {
        long childId = child.lng("child_id");
        ctx.ops.insertPickup(childId, p.guardianId, p.contactId, p.name, p.rel, "Blocked", p.block, null, ctx.now());
        String title = "Unauthorized pick-up attempt: " + child.str("first_name") + " " + child.str("last_name");
        ctx.ops.insertAlert("pickup", "urgent", child.lng("classroom_id"), childId, null, title, p.name + " (" + p.rel + ") tried to check out " + child.str("first_name") + ". " + p.block, null, ctx.now());
        notify.toStaff("Director", "alert", title, p.block);
        notify.toStaff("Teacher", "pickup", "Do not release " + child.str("first_name"), p.block + " Keep " + child.str("first_name") + " in care.");
    }

    /** Step 3: request the hand-over after verifying by QR or PIN. */
    public void request(Session s, long childId, String key, String method) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Present".equals(att.str("status"))) throw new RuleViolation("NOT_PRESENT", child.str("first_name") + " isn't checked in, so there is nothing to pick up.");
        Row open = ctx.ops.latestPickup(childId, ctx.today());
        if (open != null && ("Requested".equals(open.str("stage")) || "VerifyId".equals(open.str("stage")))) throw new RuleViolation("IN_PROGRESS", "A pick-up is already in progress.");
        Person p = resolve(s, child, key);
        if (p.block != null) throw new RuleViolation("BLOCKED", p.block).alsoRecord(() -> block(child, p));
        // P-E3.US2.AC4: after a photo-ID mismatch the same person can't simply try again today.
        if (ctx.ops.refusedToday(childId, p.guardianId, p.contactId, ctx.today()))
            throw new RuleViolation("ID_REFUSED", "Release to " + p.name + " was refused today after a photo-ID mismatch. The director is contacting the parents; choose another approved adult.");
        if (!ctx.incidents.unsigned(childId).isEmpty()) throw new RuleViolation("INCIDENT_UNSIGNED", "Sign the Whoops Report before check-out.");
        String stage = p.verified ? "Requested" : "VerifyId";
        ctx.ops.insertPickup(childId, p.guardianId, p.contactId, p.name, p.rel, stage, null, method, ctx.now());
        notify.toStaff("Teacher", "pickup", p.name + " is here for " + child.str("first_name"), p.verified ? "Bring " + child.str("first_name") + " to the door." : "First pick-up: check their photo ID.");
    }

    public void cancel(Session s, long childId) {
        s.require("Parent");
        s.requireAccessTo(ctx.children.get(childId));
        Row r = ctx.ops.latestPickup(childId, ctx.today());
        if (r != null && !"Done".equals(r.str("stage"))) ctx.ops.setPickupStage(r.lng("request_id"), "Cancelled", ctx.now());
    }

    public void verifyId(Session s, long requestId, boolean matches) {
        s.require("Teacher");
        Row r = request(s, requestId);
        if (!"VerifyId".equals(r.str("stage"))) throw new RuleViolation("NO_ID_CHECK", "This pick-up doesn't need an ID check.");
        Row child = ctx.children.get(r.lng("child_id"));
        if (matches) {
            if (r.lngOrNull("contact_id") != null) ctx.guardians.markContactVerified(r.lng("contact_id"));
            if (r.lngOrNull("guardian_id") != null) ctx.guardians.markGuardianVerified(r.lng("guardian_id"));
            ctx.ops.setPickupStage(requestId, "Requested", null);
        } else {
            ctx.ops.setPickupStage(requestId, "Refused", ctx.now());
            String title = "Photo ID did not match: " + child.str("first_name") + " " + child.str("last_name");
            String teacher = ctx.ops.staff(s.staffId).str("title_name");
            ctx.ops.insertAlert("pickup", "urgent", child.lng("classroom_id"), child.lng("child_id"), null, title,
                    r.str("person_name") + " (" + r.str("person_relationship") + ") showed an ID that didn't match their profile. Release refused by " + teacher + ".", null, ctx.now());
            notify.toStaff("Director", "alert", title, "Release refused. Call the parents.");
            notify.toGuardiansOfChild(child.lng("child_id"), "pickup", "Pick-up refused for " + child.str("first_name"),
                    r.str("person_name") + "'s photo ID didn't match. " + child.str("first_name") + " is safe and staying in care.");
        }
    }

    public void toggleHanded(Session s, long flagId) {
        s.require("Teacher");
        Row f = ctx.care.flag(flagId);
        if (f == null) throw new RuleViolation("NOT_FOUND", "That item is gone.");
        s.requireAccessTo(ctx.children.get(f.lng("child_id")));
        ctx.care.setFlagResolved(flagId, !f.bool("resolved"));
    }

    public void handover(Session s, long requestId) {
        s.require("Teacher");
        Row r = request(s, requestId);
        if (!"Requested".equals(r.str("stage"))) throw new RuleViolation("NOT_READY", "Verify the pick-up person before handing over.");
        long childId = r.lng("child_id");
        Row child = ctx.children.get(childId);
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att == null || !"Present".equals(att.str("status"))) throw new RuleViolation("NOT_PRESENT", child.str("first_name") + " isn't in care.");
        if (!ctx.incidents.unsigned(childId).isEmpty()) throw new RuleViolation("INCIDENT_UNSIGNED", "A Whoops Report still needs the parent's signature.");
        Row nap = ctx.activities.runningNap(childId);
        if (nap != null) ctx.activities.endNap(nap.lng("activity_id"), ctx.now(), "Woken for pick-up");
        ctx.attendance.checkOut(att.lng("attendance_id"), ctx.now(), r.lngOrNull("guardian_id"), r.lngOrNull("contact_id"));
        ctx.ops.setPickupStage(requestId, "Done", ctx.now());
        StringBuilder bring = new StringBuilder();
        for (Row f : ctx.care.openFlags(childId)) {
            if ("Take home".equals(f.str("flag_type"))) ctx.care.setFlagResolved(f.lng("flag_id"), true);
            else { if (bring.length() > 0) bring.append(", "); bring.append(f.str("item")); }
        }
        ratio.check(child.lng("classroom_id"), "check-out");
        notify.toGuardiansOfChild(childId, "pickup", child.str("first_name") + " checked out",
                "Picked up by " + r.str("person_name") + " at " + Clock.timeLabel(ctx.now()) + ". Today's report is in the timeline.");
        if (bring.length() > 0) {
            LocalDateTime when = ctx.clock.today().atTime(LocalTime.of(19, 0));
            if (!when.isAfter(ctx.clock.now())) when = ctx.clock.now().plusMinutes(1);
            for (Row g : ctx.guardians.guardiansOf(child.lng("family_id")))
                if (g.str("custody_restriction") == null)
                    ctx.comms.insertReminder(g.lng("guardian_id"), null, "Supply", "Bring tomorrow for " + child.str("first_name") + ": " + bring + ".", when.toString());
        }
    }

    private Row request(Session s, long requestId) {
        Row r = ctx.ops.pickup(requestId);
        if (r == null) throw new RuleViolation("NOT_FOUND", "That pick-up was cancelled.");
        s.requireAccessTo(ctx.children.get(r.lng("child_id")));
        return r;
    }
}
