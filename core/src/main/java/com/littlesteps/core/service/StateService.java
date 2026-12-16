package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.data.Row;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Builds the read model the screens render from, scoped to the signed-in account:
 * parents get only their own child, teachers only their room, the director everything.
 */
public class StateService {
    public static final long DEMO_CHILD = 1; // Mia Lopez
    private final ServiceContext ctx;
    private final Services sv;
    public StateService(ServiceContext ctx, Services sv) { this.ctx = ctx; this.sv = sv; }

    public JSONObject accounts() {
        JSONObject o = new JSONObject();
        JSONArray arr = new JSONArray();
        for (Row u : ctx.ops.users()) arr.put(user(u));
        o.put("accounts", arr);
        return o;
    }

    private JSONObject user(Row u) {
        return new JSONObject().put("id", u.lng("user_id")).put("name", u.str("display_name")).put("role", u.str("role"))
                .put("scope", u.str("access_scope")).put("active", u.bool("active"));
    }

    public JSONObject snapshot(Session s) {
        sv.billing.runAutomatic();
        JSONObject o = accounts();
        String today = ctx.today();
        o.put("todayLabel", Clock.dayLabel(ctx.clock.today()));
        o.put("todayIso", today);
        o.put("demo", new JSONObject().put("offsetDays", ctx.clock.getOffsetDays()));
        if (s == null) { o.put("me", JSONObject.NULL); return o; }

        long demoChild = DEMO_CHILD;
        Long roomId = s.roomId;
        if (s.isParent()) {
            List<Row> mine = ctx.children.ofFamily(s.familyId);
            demoChild = mine.get(0).lng("child_id");
            roomId = mine.get(0).lng("classroom_id");
        } else if (s.isTeacher()) {
            // a teacher only ever sees their own room, so the "focus" child must come from it
            List<Row> room = ctx.children.inRoom(s.roomId);
            if (!room.isEmpty()) demoChild = room.get(0).lng("child_id");
        } else if (s.isDirector()) {
            roomId = ctx.children.get(DEMO_CHILD).lng("classroom_id");
        }
        Row room = ctx.children.room(roomId);
        Row childRow = ctx.children.get(demoChild);

        JSONObject me = new JSONObject().put("userId", s.userId).put("role", s.role.toLowerCase(java.util.Locale.ROOT)).put("name", s.displayName)
                .put("first", s.displayName.replace("Dr. ", "").split(" ")[0]).put("childId", String.valueOf(demoChild))
                .put("childFirst", childRow.str("first_name")).put("childName", childRow.str("first_name") + " " + childRow.str("last_name"))
                .put("roomId", roomId).put("roomName", room.str("room_name"));
        if (s.staffId != null) me.put("staffTitle", ctx.ops.staff(s.staffId).str("title_name")).put("initials", ctx.ops.staff(s.staffId).str("initials"));
        Row lead = ctx.db.first("SELECT * FROM staff WHERE classroom_id = ? AND role = 'Teacher' ORDER BY staff_id", roomId);
        me.put("leadTeacher", lead == null ? "the teacher" : lead.str("title_name"));
        o.put("me", me);

        // children in scope
        List<Row> kids;
        if (s.isParent()) kids = ctx.children.ofFamily(s.familyId);
        else if (s.isTeacher()) kids = ctx.children.inRoom(s.roomId);
        else kids = ctx.children.all();
        JSONArray kidArr = new JSONArray();
        List<Long> kidIds = new ArrayList<>();
        for (Row k : kids) { kidArr.put(kid(k, today)); kidIds.add(k.lng("child_id")); }
        o.put("kids", kidArr);

        // morning log + consents for the demo child
        Row att = ctx.attendance.forDay(demoChild, today);
        if (att != null && att.str("wake_time") != null)
            o.put("morning", new JSONObject().put("wake", att.str("wake_time")).put("food", att.str("breakfast")).put("notes", att.str("morning_notes", "")));
        else o.put("morning", JSONObject.NULL);
        o.put("morningByKid", morningByKid(kidIds, today));
        o.put("medConsent", sv.meds.hasConsent(demoChild));
        o.put("mediaConsent", sv.media.hasMediaConsent(demoChild));

        // medication
        JSONArray meds = new JSONArray();
        for (Row m : ctx.meds.forDay(today)) {
            if (!kidIds.contains(m.lng("child_id"))) continue;
            JSONObject doses = new JSONObject();
            for (Row d : ctx.meds.doses(m.lng("medication_id")))
                doses.put(d.str("scheduled_slot"), new JSONObject().put("at", Clock.timeLabel(d.str("given_time"))).put("amt", d.str("amount_given")).put("ini", d.str("initials")).put("correction", d.bool("is_correction")));
            meds.put(new JSONObject().put("id", String.valueOf(m.lng("medication_id"))).put("kid", String.valueOf(m.lng("child_id")))
                    .put("name", m.str("medicine_name")).put("dose", m.str("dose")).put("times", new JSONArray(Arrays.asList(m.str("times_to_give").split(","))))
                    .put("reason", m.str("reason")).put("status", m.str("status").toLowerCase(java.util.Locale.ROOT).replace("handover", "handover")).put("doses", doses));
        }
        o.put("meds", meds);
        o.put("doseSlots", new JSONArray(MedicationService.SLOTS));

        // incidents
        JSONArray inc = new JSONArray();
        List<Row> incRows = new ArrayList<>();
        if (s.isParent()) incRows.addAll(ctx.incidents.forChild(demoChild));
        else if (s.isTeacher()) incRows.addAll(ctx.incidents.forRoomSince(s.roomId, ctx.clock.today().minusDays(1).toString()));
        else incRows.addAll(ctx.incidents.between(ctx.clock.today().minusDays(30).toString(), today));
        for (Row w : incRows) inc.put(incident(w));
        o.put("incidents", inc);

        o.put("timeline", timeline(s, kidIds, today, demoChild));

        // pick-up people (parent)
        JSONArray pickups = new JSONArray();
        JSONObject restricted = null;
        long fam = childRow.lng("family_id");
        for (Row g : ctx.guardians.guardiansOf(fam)) {
            String name = g.str("first_name") + " " + g.str("last_name");
            if (g.str("custody_restriction") != null) { if (restricted == null) restricted = new JSONObject().put("id", "g:" + g.lng("guardian_id")).put("name", name).put("note", g.str("custody_restriction")); continue; }
            if (s.guardianId != null && g.lng("guardian_id") == s.guardianId) continue;
            if (!g.bool("pickup_allowed")) continue;
            pickups.put(new JSONObject().put("id", "g:" + g.lng("guardian_id")).put("name", name).put("rel", g.str("relationship", "Guardian"))
                    .put("phone", g.str("phone", "")).put("verified", g.bool("id_verified")).put("color", "#5C6BC0"));
        }
        for (Row c : ctx.guardians.pickupContacts(fam)) {
            pickups.put(new JSONObject().put("id", "c:" + c.lng("contact_id")).put("name", c.str("full_name")).put("rel", c.str("relationship", ""))
                    .put("phone", c.str("phone", "")).put("verified", c.bool("id_verified")).put("color", c.lng("contact_id") % 2 == 0 ? "#7E57C2" : "#26A69A")
                    .put("photo", c.str("photo_url") != null && c.str("photo_url").startsWith("photo://")).put("once", c.str("one_time_date") == null ? JSONObject.NULL : Clock.shortDate(c.str("one_time_date"))));
        }
        o.put("pickups", pickups);
        o.put("restricted", restricted == null ? JSONObject.NULL : restricted);
        JSONArray ec = new JSONArray();
        for (Row c : ctx.guardians.emergencyContacts(fam)) ec.put(c.str("full_name") + " (" + c.str("relationship") + ") · " + c.str("phone"));
        o.put("emergencyContacts", ec);

        // news, menu, closure
        JSONArray news = new JSONArray();
        for (Row n : ctx.comms.newsFor(roomId)) {
            Row r = n.lngOrNull("classroom_id") == null ? null : ctx.children.room(n.lng("classroom_id"));
            news.put(new JSONObject().put("id", String.valueOf(n.lng("announcement_id"))).put("type", "Closure".equals(n.str("category")) ? "Closure" : "Announcement")
                    .put("title", n.str("title")).put("body", n.str("body", "")).put("at", ctx.clock.relativeLabel(n.str("publish_at"))).put("aud", r == null ? "All families" : r.str("room_name")));
        }
        o.put("news", news);
        JSONArray menu = new JSONArray();
        for (Row m : ctx.comms.menu()) {
            JSONArray tags = new JSONArray();
            if (m.str("tags") != null && !m.str("tags").isEmpty()) for (String t : m.str("tags").split(",")) tags.put(t);
            menu.put(new JSONArray().put(m.str("title")).put(m.str("body")).put(tags));
        }
        o.put("menu", menu);
        Row closure = ctx.comms.closureOn(today, roomId);
        o.put("closureToday", closure != null);
        o.put("closureNote", closure == null ? "" : closure.str("title"));

        // notifications preferences
        if (s.guardianId != null) {
            JSONObject notif = new JSONObject();
            for (String c : new String[]{"incident", "pickup", "dose", "media", "news"}) notif.put(c, sv.notify.isEnabled(s.guardianId, c));
            o.put("notif", notif);
        } else o.put("notif", new JSONObject());

        // tuition for the demo child's family
        Row inv = sv.billing.invoiceFor(fam);
        if (inv != null) {
            double paid = ctx.billing.paid(inv.lng("invoice_id"));
            double bal = sv.billing.balance(inv);
            o.put("tuition", new JSONObject().put("month", Clock.monthLabel(inv.str("billing_month"))).put("monthShort", Clock.monthLabel(inv.str("billing_month")).split(" ")[0])
                    .put("amount", inv.dbl("amount_due")).put("lateFee", inv.dbl("late_fee")).put("paidAmount", paid).put("balance", bal)
                    .put("paid", bal <= 0.001).put("status", inv.str("status")).put("overdue", "Overdue".equals(inv.str("status")))
                    .put("graceEnd", Clock.shortDate(inv.str("grace_end_date"))).put("notice", Clock.shortDate(inv.str("billing_month"))));
        }

        // snack duty
        JSONArray opts = new JSONArray();
        for (String[] x : sv.comms.snackOptions(roomId)) opts.put(new JSONArray().put(x[0]).put("1".equals(x[1])).put(x[2]));
        Row mine = ctx.comms.nextSnackDutyForFamily(fam, today);
        o.put("snack", new JSONObject().put("options", opts).put("allergyList", String.join(", ", sv.comms.snackAllergyList(roomId)))
                .put("saved", mine == null ? JSONObject.NULL : new JSONObject().put("date", Clock.chipDate(LocalDate.parse(mine.str("duty_date")))).put("item", mine.str("snack_item"))));

        // ratio
        RatioService.State rs = sv.ratio.state(roomId);
        o.put("staff", rs.staff).put("limit", rs.limit).put("inRoom", rs.present).put("overRatio", rs.over).put("floatAssigned", rs.floatName == null ? JSONObject.NULL : rs.floatName);

        // pick-up in progress
        JSONObject cr = checkoutReq(demoChild, today); o.put("checkoutReq", cr == null ? JSONObject.NULL : cr);
        JSONArray waiting = new JSONArray();
        if (!s.isParent()) for (Row r : ctx.ops.pickupsAwaitingStaff(today)) if (kidIds.contains(r.lng("child_id"))) waiting.put(pickupJson(r));
        o.put("pickupQueue", waiting);

        // supplies for the demo child
        JSONArray sup = new JSONArray();
        for (Row f : ctx.care.openFlags(demoChild)) sup.put(new JSONObject().put("id", String.valueOf(f.lng("flag_id"))).put("label", f.str("item")).put("kind", "Bring".equals(f.str("flag_type")) ? "bring" : "take").put("handed", false));
        for (Row f : ctx.db.query("SELECT * FROM supply_flag WHERE child_id = ? AND resolved = 1 AND flag_type = 'Take home' AND flag_date = ?", demoChild, today)) {
            Row a2 = ctx.attendance.forDay(demoChild, today);
            if (a2 != null && "CheckedOut".equals(a2.str("status"))) continue;
            sup.put(new JSONObject().put("id", String.valueOf(f.lng("flag_id"))).put("label", f.str("item")).put("kind", "take").put("handed", true));
        }
        o.put("supplies", sup);

        // running naps
        JSONObject naps = new JSONObject();
        for (Row n : ctx.activities.runningNaps()) {
            if (!kidIds.contains(n.lng("child_id"))) continue;
            long ms = LocalDateTime.parse(n.str("start_time")).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            naps.put(String.valueOf(n.lng("child_id")), new JSONObject().put("label", Clock.timeLabel(n.str("start_time"))).put("ms", ms));
        }
        o.put("naps", naps);

        if (s.isDirector()) {
            o.put("alerts", alerts());
            o.put("families", families());
            o.put("users", o.getJSONArray("accounts"));
            o.put("rooms", rooms());
            o.put("audienceCounts", new JSONObject().put("All families", sv.comms.audienceFamilies("All families"))
                    .put("Sunflowers Room", sv.comms.audienceFamilies("Sunflowers Room")).put("Butterflies Room", sv.comms.audienceFamilies("Butterflies Room")).put("Ladybugs Room", sv.comms.audienceFamilies("Ladybugs Room")));
            o.put("enrollment", enrollment(DEMO_CHILD));
        }
        return o;
    }

    private JSONObject kid(Row k, String today) {
        long id = k.lng("child_id");
        Row a = ctx.attendance.forDay(id, today);
        String st = a == null ? "Expected" : a.str("status");
        String status = "Present".equals(st) ? "in" : "Pending".equals(st) ? "pending" : "CheckedOut".equals(st) ? "gone" : "out";
        return new JSONObject().put("id", String.valueOf(id)).put("name", k.str("first_name") + " " + k.str("last_name")).put("first", k.str("first_name"))
                .put("status", status).put("allergies", new JSONArray(ctx.children.allergies(id))).put("consent", sv.media.hasMediaConsent(id))
                .put("color", k.str("avatar_color", "#90A4AE")).put("room", k.str("room_name"))
                .put("checkin", a == null || a.str("checkin_time") == null ? JSONObject.NULL : Clock.timeLabel(a.str("checkin_time")))
                .put("checkout", a == null || a.str("checkout_time") == null ? JSONObject.NULL : Clock.timeLabel(a.str("checkout_time")))
                .put("dob", k.str("date_of_birth")).put("medical", k.str("medical_notes", ""));
    }

    private JSONObject morningByKid(List<Long> ids, String today) {
        JSONObject o = new JSONObject();
        for (long id : ids) {
            Row a = ctx.attendance.forDay(id, today);
            if (a != null && a.str("wake_time") != null)
                o.put(String.valueOf(id), new JSONObject().put("wake", a.str("wake_time")).put("food", a.str("breakfast")).put("notes", a.str("morning_notes", "")));
        }
        return o;
    }

    private JSONObject incident(Row w) {
        return new JSONObject().put("id", String.valueOf(w.lng("incident_id"))).put("kid", String.valueOf(w.lng("child_id")))
                .put("time", ctx.clock.relativeLabel(w.str("incident_time"))).put("location", w.str("location")).put("desc", w.str("description"))
                .put("treat", w.str("treatment")).put("wit", w.str("witnesses")).put("photo", w.str("photo_url") != null)
                .put("serious", "Serious".equals(w.str("severity"))).put("status", w.str("signed_at") != null ? "Signed" : "Sent")
                .put("sentAt", w.str("sent_at") == null ? "" : Clock.timeLabel(w.str("sent_at"))).put("reportedBy", w.str("staff_title", "Staff"))
                .put("signedAt", w.str("signed_at") == null ? JSONObject.NULL : ctx.clock.relativeLabel(w.str("signed_at"))).put("signer", w.str("signature_name", ""));
    }

    private JSONArray timeline(Session s, List<Long> kidIds, String today, long demoChild) {
        List<Object[]> ev = new ArrayList<>(); // [sortKey, json]
        List<Long> scope = s.isParent() ? java.util.Collections.singletonList(demoChild) : kidIds;
        for (long id : scope) {
            Row a = ctx.attendance.forDay(id, today);
            if (a != null && a.str("checkin_time") != null) {
                boolean confirmed = !"Pending".equals(a.str("status"));
                String by = a.str("checkout_time") == null && !confirmed ? "Waiting for teacher to confirm" : "In the " + ctx.children.get(id).str("room_name");
                ev.add(new Object[]{a.str("checkin_time"), ev(id, Clock.timeLabel(a.str("checkin_time")), "🚪", confirmed ? "Checked in · confirmed by " + staffTitle(a.lngOrNull("confirmed_by_staff_id")) : "Checked in", by, null, null)});
            }
            if (a != null && a.str("checkout_time") != null) {
                String who = a.lngOrNull("checkout_guardian_id") != null ? fullName(ctx.guardians.guardian(a.lng("checkout_guardian_id"))) : ctx.guardians.contact(a.lng("checkout_contact_id")).str("full_name");
                ev.add(new Object[]{a.str("checkout_time"), ev(id, Clock.timeLabel(a.str("checkout_time")), "👋", "Checked out by " + who, "Daily report sent", null, null)});
            }
            for (Row l : ctx.activities.forChildOnDay(id, today)) {
                String t = l.str("activity_type"), d = l.str("details", "");
                String by = staffInitialName(l.lng("staff_id"));
                JSONObject j;
                if ("Nap".equals(t)) {
                    if (l.str("end_time") == null) continue;
                    j = ev(id, Clock.timeLabel(l.str("end_time")), "😴", "Nap " + Clock.timeLabel(l.str("start_time")) + " – " + Clock.timeLabel(l.str("end_time")), d, by, null);
                    ev.add(new Object[]{l.str("end_time"), j.put("aid", l.lng("activity_id"))});
                    continue;
                } else if ("Diaper".equals(t)) j = ev(id, Clock.timeLabel(l.str("start_time")), "🧷", "Diaper: " + d, "", by, null);
                else if ("Meal".equals(t)) { String[] p = d.split("\\|", 2); j = ev(id, Clock.timeLabel(l.str("start_time")), "🍽️", "Lunch: ate " + p[0].toLowerCase(java.util.Locale.ROOT), p.length > 1 ? p[1] : "", by, null); }
                else { j = ev(id, Clock.timeLabel(l.str("start_time")), "🙂", "Mood: " + d, "", by, null); j.put("cat", "mood"); }
                ev.add(new Object[]{l.str("start_time"), j.put("aid", l.lng("activity_id"))});
            }
            for (Row m : ctx.care.mediaForChildOnDay(id, today))
                ev.add(new Object[]{m.str("captured_at"), ev(id, Clock.timeLabel(m.str("captured_at")), "📷", "New photo", m.str("caption"), null, m.str("caption"))});
            for (Row d : ctx.db.query("SELECT d.*, m.medicine_name FROM medication_dose d JOIN medication m ON m.medication_id = d.medication_id JOIN consent c ON c.consent_id = m.consent_id WHERE c.child_id = ? AND substr(d.given_time,1,10) = ?", id, today))
                ev.add(new Object[]{d.str("given_time"), ev(id, Clock.timeLabel(d.str("given_time")), "💊", d.str("medicine_name") + " given" + (d.bool("is_correction") ? " (correction)" : ""), d.str("amount_given") + " · " + d.str("initials"), null, null)});
            for (Row w : ctx.db.query("SELECT * FROM incident_report WHERE child_id = ? AND substr(incident_time,1,10) = ?", id, today))
                ev.add(new Object[]{w.str("incident_time"), ev(id, Clock.timeLabel(w.str("incident_time")), "🩹", "Whoops Report: " + w.str("location"), w.str("treatment"), null, null)});
        }
        ev.sort((x, y) -> ((String) y[0]).compareTo((String) x[0]));
        JSONArray out = new JSONArray();
        for (Object[] e : ev) out.put(e[1]);
        // yesterday's daily report summary for the parent view
        if (s.isParent()) {
            String y = ctx.clock.today().minusDays(1).toString();
            Row ya = ctx.attendance.forDay(demoChild, y);
            if (ya != null && ya.str("checkout_time") != null) {
                List<String> parts = new ArrayList<>();
                for (Row l : ctx.activities.forChildOnDay(demoChild, y)) {
                    if ("Nap".equals(l.str("activity_type"))) parts.add("Nap " + l.str("details", ""));
                    else if ("Meal".equals(l.str("activity_type"))) parts.add("Ate " + l.str("details", "").split("\\|")[0].toLowerCase(java.util.Locale.ROOT) + " of lunch");
                    else if ("Mood".equals(l.str("activity_type"))) parts.add(l.str("details", "").replaceAll("^\\S+ ", ""));
                }
                out.put(ev(demoChild, "Yesterday", "🌙", "Daily report sent", String.join(" · ", parts), null, null));
            }
        }
        return out;
    }

    private JSONObject ev(long kid, String t, String icon, String title, String sub, String by, String photo) {
        JSONObject j = new JSONObject().put("kid", String.valueOf(kid)).put("t", t).put("icon", icon).put("title", title).put("sub", sub == null ? "" : sub);
        if (by != null) j.put("by", by);
        if (photo != null) j.put("photo", photo);
        return j;
    }

    private String staffTitle(Long staffId) { return staffId == null ? "teacher" : ctx.ops.staff(staffId).str("title_name"); }
    private String staffInitialName(long staffId) { Row st = ctx.ops.staff(staffId); return st.str("first_name").charAt(0) + ". " + st.str("last_name"); }
    private static String fullName(Row g) { return g.str("first_name") + " " + g.str("last_name"); }

    private JSONObject checkoutReq(long childId, String today) {
        Row r = ctx.ops.latestPickup(childId, today);
        return r == null ? null : pickupJson(r);
    }

    private JSONObject pickupJson(Row r) {
        String stage = r.str("stage");
        String ui = "Requested".equals(stage) ? "requested" : "VerifyId".equals(stage) ? "verify" : "Done".equals(stage) ? "done" : "Refused".equals(stage) ? "refused" : "blocked";
        JSONObject person = new JSONObject().put("name", r.str("person_name")).put("rel", r.str("person_relationship", ""));
        if (r.lngOrNull("contact_id") != null) {
            Row c = ctx.guardians.contact(r.lng("contact_id"));
            person.put("id", "c:" + c.lng("contact_id")).put("phone", c.str("phone", "")).put("verified", c.bool("id_verified")).put("color", c.lng("contact_id") % 2 == 0 ? "#7E57C2" : "#26A69A");
        } else if (r.lngOrNull("guardian_id") != null) {
            Row g = ctx.guardians.guardian(r.lng("guardian_id"));
            person.put("id", "g:" + g.lng("guardian_id")).put("phone", g.str("phone", "")).put("verified", g.bool("id_verified")).put("color", "#EF6C00");
        } else person.put("id", "stranger").put("color", "#9E9E9E").put("verified", false);
        return new JSONObject().put("id", String.valueOf(r.lng("request_id"))).put("kid", String.valueOf(r.lng("child_id"))).put("stage", ui)
                .put("reason", r.str("reason", "")).put("person", person);
    }

    private JSONArray alerts() {
        JSONArray out = new JSONArray();
        for (Row a : ctx.ops.alerts()) {
            if (a.str("resolved_at") != null && !a.str("resolved_at").startsWith(ctx.today()) && !a.str("raised_at").startsWith(ctx.today())) continue;
            out.put(new JSONObject().put("id", String.valueOf(a.lng("alert_id"))).put("kind", a.str("kind")).put("level", a.str("level"))
                    .put("room", a.lngOrNull("classroom_id") == null ? "" : ctx.children.room(a.lng("classroom_id")).str("room_name"))
                    .put("title", a.str("title")).put("body", a.str("body")).put("report", a.str("report_summary") == null ? JSONObject.NULL : a.str("report_summary"))
                    .put("at", ctx.clock.relativeLabel(a.str("raised_at"))).put("call", a.str("call_result") == null ? JSONObject.NULL : a.str("call_result"))
                    .put("callAt", a.str("call_at") == null ? "" : Clock.timeLabel(a.str("call_at"))).put("filed", a.str("state_report_filed", ""))
                    .put("ec", a.bool("emergency_contact_reached")).put("called", a.bool("parents_called"))
                    .put("resolved", a.str("resolved_at") != null).put("note", a.str("resolution_note", "")));
            if (a.lngOrNull("child_id") != null) addCallList(out.getJSONObject(out.length() - 1), ctx.children.get(a.lng("child_id")).lng("family_id"));
        }
        return out;
    }

    /**
     * Who the director phones for this alert, from the child's own family (A-E5.US2.AC2):
     * the first parent, then the other guardians allowed to pick up, authorized pick-up persons and emergency contacts.
     * Guardians under a custody restriction are never listed.
     */
    private void addCallList(JSONObject alert, long familyId) {
        JSONObject parent = null;
        JSONArray others = new JSONArray();
        for (Row g : ctx.guardians.guardiansOf(familyId)) {
            if (g.str("custody_restriction") != null) continue;
            String line = fullName(g) + " (" + g.str("relationship", "Guardian").toLowerCase(java.util.Locale.ROOT) + ") · " + g.str("phone", "no phone on file");
            if (parent == null) parent = new JSONObject().put("name", fullName(g)).put("phone", g.str("phone", ""));
            else if (g.bool("pickup_allowed")) others.put(line);
        }
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (Row c : ctx.guardians.pickupContacts(familyId)) {
            if (c.str("one_time_date") != null && !c.str("one_time_date").equals(ctx.today())) continue;
            seen.add(c.lng("contact_id"));
            others.put(c.str("full_name") + " (" + c.str("relationship", "pick-up") + ") · " + c.str("phone", ""));
        }
        for (Row c : ctx.guardians.emergencyContacts(familyId))
            if (seen.add(c.lng("contact_id"))) others.put(c.str("full_name") + " (" + c.str("relationship", "emergency contact") + ") · " + c.str("phone", ""));
        alert.put("parent", parent == null ? JSONObject.NULL : parent).put("callList", others);
    }

    private JSONArray families() {
        JSONArray out = new JSONArray();
        for (Row inv : ctx.billing.invoicesForMonth(sv.billing.currentMonth())) {
            List<Row> kids = ctx.children.ofFamily(inv.lng("family_id"));
            double paid = ctx.billing.paid(inv.lng("invoice_id"));
            out.put(new JSONObject().put("id", String.valueOf(inv.lng("family_id"))).put("name", inv.str("family_name") + " family")
                    .put("child", kids.isEmpty() ? "" : kids.get(0).str("first_name") + " " + kids.get(0).str("last_name"))
                    .put("due", inv.dbl("amount_due") + inv.dbl("late_fee")).put("lateFee", inv.dbl("late_fee")).put("paid", paid).put("status", inv.str("status")));
        }
        return out;
    }

    private JSONArray rooms() {
        JSONArray out = new JSONArray();
        for (Row r : ctx.children.rooms()) out.put(r.str("room_name"));
        return out;
    }

    private JSONObject enrollment(long childId) {
        Row c = ctx.children.get(childId);
        JSONArray guardians = new JSONArray();
        for (Row g : ctx.guardians.guardiansOf(c.lng("family_id")))
            guardians.put(new JSONObject().put("name", fullName(g)).put("rel", g.str("relationship", "")).put("restriction", g.str("custody_restriction") == null ? JSONObject.NULL : g.str("custody_restriction")));
        JSONArray teachers = new JSONArray();
        for (Row t : ctx.db.query("SELECT * FROM staff WHERE classroom_id = ? ORDER BY staff_id", c.lng("classroom_id"))) teachers.put(t.str("first_name").charAt(0) + ". " + t.str("last_name"));
        JSONArray ec = new JSONArray();
        for (Row e : ctx.guardians.emergencyContacts(c.lng("family_id"))) ec.put(e.str("full_name") + " (" + e.str("relationship") + ") " + e.str("phone"));
        return new JSONObject().put("dob", LocalDate.parse(c.str("date_of_birth")).format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.US)))
                .put("room", c.str("room_name")).put("medical", c.str("medical_notes", "")).put("guardians", guardians).put("teachers", teachers).put("emergency", ec);
    }

    /** Licensing reports (Director > Records > Reports). */
    public JSONArray report(Session s, String type, String from, String to, String roomName, String childName) {
        s.require("Director");
        JSONArray rows = new JSONArray();
        if (from == null || from.isEmpty()) from = ctx.clock.today().withDayOfMonth(1).toString();
        if (to == null || to.isEmpty()) to = ctx.today();
        switch (type) {
            case "Attendance":
                for (Row a : ctx.attendance.between(from, to)) {
                    String name = a.str("first_name") + " " + a.str("last_name");
                    if (!matches(roomName, a.str("room_name"), childName, name)) continue;
                    String out = a.str("checkout_time") != null ? Clock.timeLabel(a.str("checkout_time")) : a.str("attend_date").equals(ctx.today()) ? ("Pending".equals(a.str("status")) ? "Arriving" : "In care") : "⚠ Missing";
                    rows.put(new JSONArray().put(Clock.shortDate(a.str("attend_date"))).put(name).put(a.str("checkin_time") == null ? "—" : Clock.timeLabel(a.str("checkin_time"))).put(out));
                }
                break;
            case "Ratio":
                for (Row r : ctx.children.rooms()) {
                    if (!matches(roomName, r.str("room_name"), "All children", "")) continue;
                    RatioService.State st = sv.ratio.state(r.lng("classroom_id"));
                    String ratio = st.staff == 0 ? (st.present == 0 ? "—" : "No staff") : "1:" + trim((double) st.present / st.staff);
                    rows.put(new JSONArray().put(Clock.shortDate(ctx.today())).put(r.str("room_name")).put(ratio + " (limit 1:" + st.limit + ")").put(st.over ? "Over" : "OK"));
                }
                for (Row a : ctx.db.query("SELECT * FROM safety_alert WHERE kind = 'ratio' AND substr(raised_at,1,10) BETWEEN ? AND ? ORDER BY raised_at DESC", from, to))
                    rows.put(new JSONArray().put(Clock.shortDate(a.str("raised_at"))).put(a.str("title")).put(Clock.timeLabel(a.str("raised_at"))).put(a.str("resolution_note", "Open")));
                break;
            case "Medication":
                for (Row d : ctx.meds.dosesBetween(from, to)) {
                    Row c = ctx.children.get(d.lng("child_id"));
                    String name = c.str("first_name") + " " + c.str("last_name");
                    if (!matches(roomName, c.str("room_name"), childName, name)) continue;
                    rows.put(new JSONArray().put(Clock.shortDate(d.str("given_time"))).put(name).put(d.str("medicine_name")).put(Clock.timeLabel(d.str("given_time")) + " " + d.str("initials")));
                }
                break;
            default:
                for (Row w : ctx.incidents.between(from, to)) {
                    Row c = ctx.children.get(w.lng("child_id"));
                    String name = c.str("first_name") + " " + c.str("last_name");
                    if (!matches(roomName, c.str("room_name"), childName, name)) continue;
                    rows.put(new JSONArray().put(Clock.shortDate(w.str("incident_time"))).put(name).put(w.str("location")).put(w.str("signed_at") != null ? "Signed" : "Unsigned"));
                }
        }
        return rows;
    }

    private static boolean matches(String roomFilter, String room, String childFilter, String child) {
        boolean r = roomFilter == null || roomFilter.isEmpty() || "All rooms".equals(roomFilter) || roomFilter.equals(room);
        boolean c = childFilter == null || childFilter.isEmpty() || "All children".equals(childFilter) || childFilter.equals(child);
        return r && c;
    }

    private static String trim(double v) { String s = String.format(java.util.Locale.US, "%.1f", v); return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s; }
}
