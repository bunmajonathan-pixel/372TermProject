package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Medication (user stories P-E1.US2, T-E1.US2, T-E2.US2):
 *  - A parent can't add medicine without a signed, unexpired medication CONSENT.
 *  - At drop-off the teacher compares the labeled container with the consent: all three checks
 *    must pass to accept; otherwise the medicine is returned and no dose is scheduled.
 *  - Doses can only be recorded for accepted medicine at a scheduled time, for a child in care.
 *    Recording a second dose for the same time is refused unless it is marked as a correction
 *    (the earlier entry is kept for audit).
 */
public class MedicationService {
    public static final List<String> SLOTS = Arrays.asList("9:00 AM", "12:00 PM", "3:00 PM");
    private final ServiceContext ctx;
    private final NotificationService notify;
    public MedicationService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public boolean hasConsent(long childId) { return ctx.meds.activeConsent(childId, "Medication", ctx.today()) != null; }

    /** Returns the medication id. Throws CONSENT_REQUIRED when no consent is on file and no signature was given. */
    public long add(Session s, long childId, String name, String dose, List<String> times, String reason, String signature) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        RuleViolation.Form f = new RuleViolation.Form();
        f.check(CheckInService.blank(name), "name", "Enter the medicine name from the label.");
        f.check(CheckInService.blank(dose), "dose", "Enter the dose, e.g., 2.5 mL.");
        f.check(times == null || times.isEmpty(), "times", "Pick at least one time.");
        if (times != null) for (String t : times) f.check(!SLOTS.contains(t), "times", "Pick from the scheduled dose times.");
        f.check(CheckInService.blank(reason), "reason", "Say why " + child.str("first_name") + " needs it.");
        f.throwIfAny();
        Row att = ctx.attendance.forDay(childId, ctx.today());
        if (att != null && "CheckedOut".equals(att.str("status"))) throw new RuleViolation("LOCKED", child.str("first_name") + " has gone home for today.");
        Row consent = ctx.meds.activeConsent(childId, "Medication", ctx.today());
        if (consent == null) {
            if (signature == null) throw new RuleViolation("CONSENT_REQUIRED", "Sign the medication consent form to save this medicine.");
            requireFullName(signature);
            long cid = ctx.meds.insertConsent(childId, s.guardianId, "Medication", ctx.today(), ctx.clock.today().plusYears(1).toString(), signature.trim());
            consent = ctx.meds.activeConsent(childId, "Medication", ctx.today());
            if (consent == null || consent.lng("consent_id") != cid) throw new IllegalStateException("consent not saved");
        }
        List<String> sorted = new ArrayList<>(times);
        sorted.sort((a, b) -> Clock.parseLabel(a).compareTo(Clock.parseLabel(b)));
        long id = ctx.meds.insertMedication(consent.lng("consent_id"), name.trim(), dose.trim(), String.join(",", sorted), reason.trim(), ctx.today());
        notify.toStaff("Teacher", "dose", "Medicine to collect: " + child.str("first_name"), name.trim() + " " + dose.trim() + " at " + String.join(", ", sorted) + ". Check the label at drop-off.");
        return id;
    }

    public void accept(Session s, long medId, boolean originalContainer, boolean labelShowsChild, boolean doseMatches) {
        s.require("Teacher");
        Row m = med(s, medId);
        if (!"Handover".equals(m.str("status"))) throw new RuleViolation("NOT_WAITING", "This medicine was already " + m.str("status").toLowerCase(java.util.Locale.ROOT) + ".");
        Row att = ctx.attendance.forDay(m.lng("child_id"), ctx.today());
        if (att == null || "Expected".equals(att.str("status")) || "CheckedOut".equals(att.str("status")))
            throw new RuleViolation("NOT_HERE", "Medicine is collected at drop-off, once the child is checked in.");
        if (!(originalContainer && labelShowsChild && doseMatches))
            throw new RuleViolation("LABEL_MISMATCH", "All three label checks must be true to accept. If anything differs, return the medicine.");
        ctx.meds.setStatus(medId, "Accepted", s.staffId);
    }

    public void returnToParent(Session s, long medId) {
        s.require("Teacher");
        Row m = med(s, medId);
        if (!"Handover".equals(m.str("status"))) throw new RuleViolation("NOT_WAITING", "Only medicine waiting for collection can be returned.");
        ctx.meds.setStatus(medId, "Returned", s.staffId);
        Row child = ctx.children.get(m.lng("child_id"));
        notify.toGuardiansOfChild(child.lng("child_id"), "dose", m.str("medicine_name") + " returned",
                "The label didn't match the consent form, so no dose will be given to " + child.str("first_name") + ".");
    }

    public long recordDose(Session s, long medId, String slot, String timeGiven, String amount, String initials, boolean correction) {
        s.require("Teacher");
        Row m = med(s, medId);
        Row child = ctx.children.get(m.lng("child_id"));
        if (!"Accepted".equals(m.str("status"))) throw new RuleViolation("NOT_ACCEPTED", "Doses can only be given for medicine that was checked and accepted.");
        if (!Arrays.asList(m.str("times_to_give").split(",")).contains(slot)) throw new RuleViolation("NOT_SCHEDULED", "The parent didn't authorize a dose at " + slot + ".");
        Row att = ctx.attendance.forDay(child.lng("child_id"), ctx.today());
        if (att == null || !"Present".equals(att.str("status"))) throw new RuleViolation("NOT_PRESENT", child.str("first_name") + " isn't in care right now.");
        Row prior = ctx.meds.doseForSlot(medId, slot);
        if (prior != null && !correction)
            throw new RuleViolation("DUPLICATE_DOSE", m.str("medicine_name") + " was already given at " + Clock.timeLabel(prior.str("given_time")) + " by " + prior.str("initials") + ". Recording it again could mean a double dose.");
        RuleViolation.Form f = new RuleViolation.Form();
        LocalTime t = null;
        try { t = LocalTime.parse(timeGiven); } catch (Exception e) { /* handled below */ }
        f.check(t == null, "time", "Enter the time the dose was given.");
        if (t != null) f.check(t.isAfter(ctx.clock.now().toLocalTime()), "time", "The time given can't be in the future.");
        f.check(CheckInService.blank(amount), "amount", "Enter the amount given.");
        f.check(CheckInService.blank(initials), "initials", "Add your initials.");
        f.throwIfAny();
        String given = ctx.clock.today().atTime(t).toString();
        long id = ctx.meds.insertDose(medId, s.staffId, given, amount.trim(), slot, initials.trim().toUpperCase(java.util.Locale.ROOT), prior != null);
        notify.toGuardiansOfChild(child.lng("child_id"), "dose", m.str("medicine_name") + " given",
                child.str("first_name") + " had " + amount.trim() + " at " + Clock.timeLabel(given) + " (" + initials.trim().toUpperCase(java.util.Locale.ROOT) + ").");
        return id;
    }

    private Row med(Session s, long medId) {
        Row m = ctx.meds.get(medId);
        if (m == null) throw new RuleViolation("NOT_FOUND", "That medicine entry no longer exists.");
        s.requireAccessTo(ctx.children.get(m.lng("child_id")));
        return m;
    }

    static void requireFullName(String signature) {
        if (signature == null || signature.trim().split("\\s+").length < 2)
            throw new RuleViolation("SIGNATURE", "Type your first and last name to sign.");
    }
}
