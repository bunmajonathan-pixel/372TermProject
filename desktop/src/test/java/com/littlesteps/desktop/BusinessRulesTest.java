package com.littlesteps.desktop;

import static org.junit.Assert.*;

import com.littlesteps.core.api.ApiRouter;
import com.littlesteps.core.data.Row;
import java.time.LocalTime;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/**
 * Exercises the service layer through the same API the app uses, on a fresh seeded SQLite database.
 * Accounts: 1 Maria Lopez (parent), 3 Jada Rivera (teacher, Sunflowers), 5 Tom Hale (teacher, Butterflies), 6 Dr. Kim (director).
 */
public class BusinessRulesTest {
    static final int MARIA = 1, RIVERA = 3, HALE = 5, KIM = 6;
    static final int MIA = 1, ZOE = 5, NOAH = 2;
    ApiRouter api;

    @Before public void setUp() { api = new ApiRouter(JdbcDb.inMemory()); }

    JSONObject call(String m, Object... kv) {
        JSONObject a = new JSONObject();
        for (int i = 0; i < kv.length; i += 2) a.put((String) kv[i], kv[i + 1]);
        return new JSONObject(api.call(m, a.toString()));
    }
    Object ok(String m, Object... kv) { JSONObject r = call(m, kv); assertTrue(m + " should succeed but got " + r, r.getBoolean("ok")); return r.opt("data"); }
    JSONObject err(String m, Object... kv) { JSONObject r = call(m, kv); assertFalse(m + " should be refused", r.getBoolean("ok")); return r.getJSONObject("error"); }
    void as(int user) { ok("auth.login", "userId", user); }
    JSONObject state() { return (JSONObject) ok("state"); }
    JSONObject kid(JSONObject st, int id) { JSONArray k = st.getJSONArray("kids"); for (int i = 0; i < k.length(); i++) if (k.getJSONObject(i).getString("id").equals(String.valueOf(id))) return k.getJSONObject(i); return null; }
    String earlier() { LocalTime t = LocalTime.now().minusMinutes(5); return LocalTime.now().getHour() == 0 && LocalTime.now().getMinute() < 6 ? "00:00" : String.format("%02d:%02d", t.getHour(), t.getMinute()); }

    void miaCheckedInAndConfirmed() {
        as(MARIA);
        ok("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "2468");
        as(RIVERA);
        ok("checkin.confirm", "childId", MIA);
    }

    @Test public void seedHas23ErdTablesAndScopesDataByRole() {
        long erd = api.services().ctx.db.count("SELECT count(*) FROM sqlite_master WHERE type='table' AND name IN ('family','classroom','staff','guardian','contact','child','allergy','attendance','activity_log','supply_flag','media','media_tag','consent','medication','medication_dose','incident_report','announcement','event','snack_duty','invoice','payment','payment_plan','reminder')");
        assertEquals(23, erd);
        as(MARIA); assertEquals("parent sees only their own child", 1, state().getJSONArray("kids").length());
        as(RIVERA); assertEquals("teacher sees only their room", 12, state().getJSONArray("kids").length());
        as(KIM); assertEquals("director sees everyone", 13, state().getJSONArray("kids").length());
    }

    @Test public void signedOutCallsAreRefused() {
        assertEquals("SIGNED_OUT", err("checkin.checkIn", "childId", MIA, "method", "QR").getString("code"));
    }

    @Test public void parentCannotTouchAnotherFamilysChild() {
        as(MARIA);
        assertEquals("FORBIDDEN", err("checkin.morningLog", "childId", NOAH, "wake", "06:00", "food", "Toast").getString("code"));
    }

    @Test public void morningLogValidatesAndLocksAfterCheckout() {
        as(MARIA);
        JSONObject e = err("checkin.morningLog", "childId", MIA, "wake", "", "food", "");
        assertTrue(e.getJSONObject("fields").has("wake"));
        assertTrue(e.getJSONObject("fields").has("food"));
        Assume.assumeTrue("needs a time after 00:10", LocalTime.now().isAfter(LocalTime.of(0, 10)) && LocalTime.now().isBefore(LocalTime.of(23, 50)));
        String future = LocalTime.now().plusMinutes(5).toString().substring(0, 5);
        assertTrue(err("checkin.morningLog", "childId", MIA, "wake", future, "food", "Toast").getJSONObject("fields").getString("wake").contains("later than now"));
        ok("checkin.morningLog", "childId", MIA, "wake", earlier(), "food", "Toast");
        assertEquals("Toast", state().getJSONObject("morning").getString("food"));
    }

    @Test public void checkInPinHasThreeTriesAndQrMustBeAtCenter() {
        as(MARIA);
        assertEquals("NOT_AT_CENTER", err("checkin.checkIn", "childId", MIA, "method", "QR", "atCenter", false).getString("code"));
        assertTrue(err("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "1111").getString("message").contains("2 tries left"));
        err("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "1111");
        assertEquals("PIN_WRONG", err("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "1111").getString("code"));
        assertEquals("PIN_LOCKED", err("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "2468").getString("code"));
        ok("checkin.checkIn", "childId", MIA, "method", "QR", "atCenter", true);
        assertEquals("pending", kid(state(), MIA).getString("status"));
    }

    @Test public void closureDayBlocksCheckIn() {
        as(KIM);
        ok("post.publish", "type", "Closure", "aud", "All families", "title", "Closed today: burst pipe", "body", "", "date", api.clock().todayIso());
        as(MARIA);
        assertEquals("CLOSED", err("checkin.checkIn", "childId", MIA, "method", "QR", "atCenter", true).getString("code"));
        assertTrue(state().getBoolean("closureToday"));
    }

    @Test public void closureInThePastIsRefused() {
        as(KIM);
        assertTrue(err("post.publish", "type", "Closure", "aud", "All families", "title", "x", "date", api.clock().today().minusDays(1).toString()).getJSONObject("fields").has("date"));
    }

    @Test public void teacherConfirmsArrivalAndRatioAlertsWhenOverLimit() {
        miaCheckedInAndConfirmed();
        JSONObject st = state();
        assertEquals("in", kid(st, MIA).getString("status"));
        assertEquals(10, st.getInt("inRoom"));
        ok("ratio.clockOut"); // 10 children, 1 staff, limit 1:6 -> over
        as(KIM);
        JSONArray alerts = state().getJSONArray("alerts");
        String ratioId = null;
        for (int i = 0; i < alerts.length(); i++) if (alerts.getJSONObject(i).getString("kind").equals("ratio") && !alerts.getJSONObject(i).getBoolean("resolved")) ratioId = alerts.getJSONObject(i).getString("id");
        assertNotNull("over-ratio alert raised", ratioId);
        assertEquals("STEPS_MISSING", err("alert.resolve", "alertId", Long.parseLong(ratioId)).getString("code"));
        ok("alert.assignFloat", "alertId", Long.parseLong(ratioId), "who", "Ms. Park (Float)");
        as(RIVERA);
        JSONObject after = state();
        assertFalse(after.getBoolean("overRatio"));
        assertEquals("Ms. Park (Float)", after.getString("floatAssigned"));
    }

    @Test public void careLoggingOnlyForPresentChildrenAndUndoWorks() {
        as(RIVERA);
        assertEquals("NOT_PRESENT", err("care.log", "type", "Meal", "childIds", new JSONArray().put(MIA), "details", "All|Mac").getString("code"));
        JSONArray ids = (JSONArray) ok("care.log", "type", "Diaper", "childIds", new JSONArray().put(NOAH).put(3), "details", "Wet");
        assertEquals(2, ids.length());
        ok("care.undo", "activityIds", ids);
        ok("care.startNap", "childIds", new JSONArray().put(NOAH));
        assertEquals("NAPPING", err("care.startNap", "childIds", new JSONArray().put(NOAH)).getString("code"));
        ok("care.endNap", "childId", NOAH);
        boolean found = false;
        JSONArray tl = state().getJSONArray("timeline");
        for (int i = 0; i < tl.length(); i++) if (tl.getJSONObject(i).getString("title").startsWith("Nap")) found = true;
        assertTrue(found);
    }

    @Test public void medicationNeedsConsentLabelCheckAndBlocksDoubleDose() {
        as(MARIA);
        JSONArray times = new JSONArray().put("9:00 AM");
        assertEquals("CONSENT_REQUIRED", err("meds.add", "childId", MIA, "name", "Children's Zyrtec", "dose", "2.5 mL", "times", times, "reason", "Hay fever").getString("code"));
        assertEquals("SIGNATURE", err("meds.add", "childId", MIA, "name", "Children's Zyrtec", "dose", "2.5 mL", "times", times, "reason", "Hay fever", "signature", "Maria").getString("code"));
        long medId = ((Number) ok("meds.add", "childId", MIA, "name", "Children's Zyrtec", "dose", "2.5 mL", "times", times, "reason", "Hay fever", "signature", "Maria Lopez")).longValue();
        assertTrue(state().getBoolean("medConsent"));
        ok("checkin.checkIn", "childId", MIA, "method", "PIN", "pin", "2468");
        as(RIVERA);
        assertEquals("LABEL_MISMATCH", err("meds.accept", "medId", medId, "container", true, "label", true, "dose", false).getString("code"));
        ok("meds.accept", "medId", medId, "container", true, "label", true, "dose", true);
        assertEquals("NOT_PRESENT", err("meds.dose", "medId", medId, "slot", "9:00 AM", "time", earlier(), "amount", "2.5 mL", "initials", "JR").getString("code"));
        ok("checkin.confirm", "childId", MIA);
        assertEquals("NOT_SCHEDULED", err("meds.dose", "medId", medId, "slot", "3:00 PM", "time", earlier(), "amount", "2.5 mL", "initials", "JR").getString("code"));
        ok("meds.dose", "medId", medId, "slot", "9:00 AM", "time", earlier(), "amount", "2.5 mL", "initials", "JR");
        assertEquals("DUPLICATE_DOSE", err("meds.dose", "medId", medId, "slot", "9:00 AM", "time", earlier(), "amount", "2.5 mL", "initials", "JR").getString("code"));
        ok("meds.dose", "medId", medId, "slot", "9:00 AM", "time", earlier(), "amount", "2.5 mL", "initials", "JR", "correction", true);
        assertEquals("audit keeps both entries", 2, api.services().ctx.db.count("SELECT count(*) FROM medication_dose WHERE medication_id = ?", medId));
    }

    @Test public void returnedMedicineCannotBeDosed() {
        as(MARIA);
        long medId = ((Number) ok("meds.add", "childId", MIA, "name", "Tylenol", "dose", "5 mL", "times", new JSONArray().put("12:00 PM"), "reason", "Fever", "signature", "Maria Lopez")).longValue();
        miaCheckedInAndConfirmed();
        ok("meds.return", "medId", medId);
        assertEquals("NOT_ACCEPTED", err("meds.dose", "medId", medId, "slot", "12:00 PM", "time", earlier(), "amount", "5 mL", "initials", "JR").getString("code"));
    }

    @Test public void incidentRequiresFieldsSeriousAlertsDirectorAndUnsignedBlocksPickup() {
        miaCheckedInAndConfirmed();
        JSONObject e = err("incident.file", "childId", "", "time", earlier(), "location", "", "desc", "", "treat", "", "wit", "");
        assertEquals(5, e.getJSONObject("fields").length());
        ok("incident.file", "childId", MIA, "time", earlier(), "location", "Classroom", "desc", "Bumped head on table", "treat", "Ice pack", "wit", "Mr. Okafor", "serious", true);
        as(KIM);
        int injuries = 0;
        JSONArray alerts = state().getJSONArray("alerts");
        for (int i = 0; i < alerts.length(); i++) if (alerts.getJSONObject(i).getString("kind").equals("injury")) injuries++;
        assertEquals("seeded Leo Park + new one", 2, injuries);
        as(MARIA);
        assertEquals("INCIDENT_UNSIGNED", err("pickup.request", "childId", MIA, "key", "me", "method", "QR").getString("code"));
    }

    @Test public void restrictedGuardianAndStrangerAreBlockedWithAlert() {
        miaCheckedInAndConfirmed();
        as(MARIA);
        assertFalse((Boolean) ok("pickup.select", "childId", MIA, "key", "g:3"));
        assertEquals("blocked", state().getJSONObject("checkoutReq").getString("stage"));
        ok("pickup.cancel", "childId", MIA);
        assertFalse((Boolean) ok("pickup.select", "childId", MIA, "key", "stranger"));
        as(KIM);
        int pickupAlerts = 0;
        JSONArray alerts = state().getJSONArray("alerts");
        for (int i = 0; i < alerts.length(); i++) if (alerts.getJSONObject(i).getString("kind").equals("pickup")) pickupAlerts++;
        assertEquals(2, pickupAlerts);
        as(MARIA);
        ok("pickup.cancel", "childId", MIA);
        assertEquals("a blocked request is still recorded after the refusal", "BLOCKED", err("pickup.request", "childId", MIA, "key", "g:3", "method", "QR").getString("code"));
        assertEquals(3, api.services().ctx.db.count("SELECT count(*) FROM safety_alert WHERE kind = 'pickup'"));
        as(KIM);
        alerts = state().getJSONArray("alerts");
        String id = null;
        for (int i = 0; i < alerts.length(); i++) if (alerts.getJSONObject(i).getString("kind").equals("pickup")) { id = alerts.getJSONObject(i).getString("id"); break; }
        assertEquals("STEPS_MISSING", err("alert.resolve", "alertId", Long.parseLong(id)).getString("code"));
        ok("alert.parentsCalled", "alertId", Long.parseLong(id));
        ok("alert.resolve", "alertId", Long.parseLong(id));
    }

    @Test public void fullPickupWithFirstTimeIdCheck() {
        miaCheckedInAndConfirmed();
        as(MARIA);
        long inc = api.services().ctx.db.first("SELECT incident_id FROM incident_report WHERE child_id = 1").lng("incident_id");
        ok("incident.sign", "incidentId", inc, "signature", "Maria Lopez");
        ok("pickup.request", "childId", MIA, "key", "c:1", "method", "PIN"); // Ana Ruiz, not yet verified
        assertEquals("verify", state().getJSONObject("checkoutReq").getString("stage"));
        as(RIVERA);
        JSONObject req = state().getJSONArray("pickupQueue").getJSONObject(0);
        long rid = Long.parseLong(req.getString("id"));
        assertEquals("NOT_READY", err("pickup.handover", "requestId", rid).getString("code"));
        ok("pickup.verifyId", "requestId", rid, "matches", true);
        ok("pickup.handover", "requestId", rid);
        JSONObject st = state();
        assertEquals("gone", kid(st, MIA).getString("status"));
        assertTrue("7 PM bring-tomorrow reminder scheduled", api.services().ctx.db.count("SELECT count(*) FROM reminder WHERE reminder_type = 'Supply' AND status = 'Scheduled'") >= 1);
        assertEquals(1, api.services().ctx.db.count("SELECT count(*) FROM contact WHERE contact_id = 1 AND id_verified = 1"));
        as(MARIA);
        assertEquals("LOCKED", err("checkin.morningLog", "childId", MIA, "wake", "06:00", "food", "Toast").getString("code"));
    }

    @Test public void idMismatchRefusesRelease() {
        miaCheckedInAndConfirmed();
        as(MARIA);
        ok("incident.sign", "incidentId", api.services().ctx.db.first("SELECT incident_id FROM incident_report WHERE child_id = 1").lng("incident_id"), "signature", "Maria Lopez");
        ok("pickup.request", "childId", MIA, "key", "c:1", "method", "QR");
        as(RIVERA);
        long rid = Long.parseLong(state().getJSONArray("pickupQueue").getJSONObject(0).getString("id"));
        ok("pickup.verifyId", "requestId", rid, "matches", false);
        assertEquals("in", kid(state(), MIA).getString("status"));
        as(MARIA);
        assertEquals("the refused person can't simply try again", "ID_REFUSED", err("pickup.request", "childId", MIA, "key", "c:1", "method", "QR").getString("code"));
        assertEquals("ID_REFUSED", err("pickup.select", "childId", MIA, "key", "c:1").getString("code"));
        ok("pickup.request", "childId", MIA, "key", "me", "method", "QR"); // another approved adult still can
    }

    @Test public void teacherInAnotherRoomGetsAFocusChildFromTheirOwnRoom() {
        as(HALE);
        JSONObject st = state();
        String focus = st.getJSONObject("me").getString("childId");
        assertEquals("Leo Park (13) is the only Butterflies child", "13", focus);
        assertNotNull("the focus child is in the teacher's own list", kid(st, 13));
        assertNull("Mia's data must not leak to the Butterflies teacher", kid(st, MIA));
        for (int i = 0; i < st.getJSONArray("supplies").length(); i++) assertFalse(st.getJSONArray("supplies").getJSONObject(i).getString("label").contains("Bibs"));
        ok("supply.flag", "childId", 13, "kind", "bring", "item", "Wipes");
    }

    @Test public void directorAlertsListTheChildsOwnFamilyToCall() {
        as(KIM);
        JSONArray alerts = state().getJSONArray("alerts");
        JSONObject leo = null;
        for (int i = 0; i < alerts.length(); i++) if ("injury".equals(alerts.getJSONObject(i).getString("kind"))) leo = alerts.getJSONObject(i);
        assertNotNull(leo);
        assertEquals("Hana Park", leo.getJSONObject("parent").getString("name"));
        String calls = leo.getJSONArray("callList").toString();
        assertTrue(calls, calls.contains("Ken Park"));
        assertFalse("another family's contacts are never shown", calls.contains("Rosa Lopez") || calls.contains("Patel"));

        miaCheckedInAndConfirmed();
        as(MARIA);
        ok("pickup.select", "childId", MIA, "key", "stranger");
        as(KIM);
        alerts = state().getJSONArray("alerts");
        JSONObject pick = null;
        for (int i = 0; i < alerts.length(); i++) if ("pickup".equals(alerts.getJSONObject(i).getString("kind"))) pick = alerts.getJSONObject(i);
        assertEquals("Maria Lopez", pick.getJSONObject("parent").getString("name"));
        calls = pick.getJSONArray("callList").toString();
        assertTrue(calls, calls.contains("Carlos Lopez") && calls.contains("Ana Ruiz") && calls.contains("Rosa Lopez"));
        assertFalse("a guardian under a court order is never on the call list", calls.contains("David"));
    }

    @Test public void onlyNotificationsForDemoAccountsReachThePhone() {
        as(KIM);
        api.drainNotifications();
        ok("post.publish", "type", "News", "aud", "All families", "title", "Pajama day", "body", "Wear pajamas on Friday.");
        List<Row> shown = api.drainNotifications();
        for (Row n : shown) if ("Parent".equals(n.str("recipient_role"))) assertTrue("guardian " + n.lngOrNull("guardian_id"), n.lng("guardian_id") <= 2);
        long logged = api.services().ctx.db.count("SELECT count(*) FROM notification WHERE recipient_role = 'Parent' AND (title LIKE '%Pajama%' OR body LIKE '%Pajama%')");
        assertTrue("every family is still notified in the outbox", logged >= 13);
    }

    @Test public void seededTimesAreNeverInTheFuture() {
        String now = api.services().ctx.now();
        for (Row r : api.services().ctx.db.query("SELECT checkin_time AS t FROM attendance WHERE checkin_time IS NOT NULL UNION ALL SELECT incident_time FROM incident_report UNION ALL SELECT raised_at FROM safety_alert UNION ALL SELECT clock_in FROM staff_shift"))
            assertTrue(r.str("t") + " should not be after " + now, r.str("t").compareTo(now) <= 0);
    }

    @Test public void photoBlockedWithoutConsent() {
        as(RIVERA);
        assertEquals("NO_MEDIA_CONSENT", err("media.share", "childIds", new JSONArray().put(NOAH).put(ZOE)).getString("code"));
        ok("media.share", "childIds", new JSONArray().put(NOAH));
        miaCheckedInAndConfirmed();
        as(MARIA);
        ok("media.setConsent", "childId", MIA, "allowed", false);
        as(RIVERA);
        assertEquals("NO_MEDIA_CONSENT", err("media.share", "childIds", new JSONArray().put(MIA)).getString("code"));
    }

    @Test public void snackDutyChecksAllergensAndTakenDates() {
        as(MARIA);
        JSONArray opts = state().getJSONObject("snack").getJSONArray("options");
        String taken = null, open = null;
        for (int i = 0; i < opts.length(); i++) { JSONArray o = opts.getJSONArray(i); if (o.getBoolean(1)) taken = o.getString(2); else if (open == null) open = o.getString(2); }
        assertTrue(err("snack.signUp", "childId", MIA, "date", taken, "item", "Fruit cups").getJSONObject("fields").has("date"));
        assertTrue(err("snack.signUp", "childId", MIA, "date", open, "item", "Peanut butter crackers").getJSONObject("fields").getString("item").contains("peanuts"));
        assertTrue(err("snack.signUp", "childId", MIA, "date", open, "item", "Cheese sticks").getJSONObject("fields").getString("item").contains("dairy"));
        ok("snack.signUp", "childId", MIA, "date", open, "item", "Fruit cups");
        assertFalse(state().getJSONObject("snack").isNull("saved"));
    }

    @Test public void tuitionGracePeriodAddsLateFeeAndPaymentsCapAtBalance() {
        as(MARIA);
        JSONObject t = state().getJSONObject("tuition");
        assertEquals(1150, t.getDouble("balance"), 0.01);
        as(KIM);
        long daysToLate = java.time.temporal.ChronoUnit.DAYS.between(api.clock().today(), api.clock().today().withDayOfMonth(11));
        Assume.assumeTrue("only meaningful before the 11th", daysToLate > 0);
        ok("demo.setClockOffset", "days", daysToLate);
        as(MARIA);
        t = state().getJSONObject("tuition");
        assertTrue(t.getBoolean("overdue"));
        assertEquals(1175, t.getDouble("balance"), 0.01);
        as(KIM);
        assertEquals("OVERPAY", err("billing.record", "familyId", 1, "amount", 5000, "method", "Check").getString("code"));
        ok("billing.record", "familyId", 1, "amount", 175, "method", "Check");
        as(MARIA);
        ok("billing.pay");
        assertTrue(state().getJSONObject("tuition").getBoolean("paid"));
    }

    @Test public void deactivatedAccountCannotSignInAndDirectorCannotDeactivateSelf() {
        as(KIM);
        assertEquals("SELF", err("admin.setUserActive", "userId", KIM, "active", false).getString("code"));
        ok("admin.setUserActive", "userId", RIVERA, "active", false);
        assertEquals("DEACTIVATED", err("auth.login", "userId", RIVERA).getString("code"));
    }

    @Test public void teacherOutsideTheRoomIsRefused() {
        miaCheckedInAndConfirmed();
        as(HALE);
        assertEquals("FORBIDDEN", err("care.log", "type", "Mood", "childIds", new JSONArray().put(MIA), "details", "Happy").getString("code"));
    }

    @Test public void safetyNotificationsIgnoreParentSettings() {
        as(MARIA);
        assertEquals("SAFETY_LOCKED", err("notif.set", "category", "incident", "on", false).getString("code"));
        ok("notif.set", "category", "media", "on", false);
        api.drainNotifications();
        miaCheckedInAndConfirmed();
        ok("media.share", "childIds", new JSONArray().put(MIA));
        ok("incident.file", "childId", MIA, "time", earlier(), "location", "Classroom", "desc", "Pinched finger", "treat", "Comforted", "wit", "None");
        api.drainNotifications();
        List<Row> out = api.services().ctx.db.query("SELECT * FROM notification");
        boolean mediaSuppressed = false, incidentDelivered = false;
        for (Row n : out) {
            if (n.lngOrNull("guardian_id") == null || n.lng("guardian_id") != 1) continue;
            if ("media".equals(n.str("category")) && n.str("suppressed_reason") != null) mediaSuppressed = true;
            if ("incident".equals(n.str("category")) && n.str("suppressed_reason") == null) incidentDelivered = true;
        }
        assertTrue(mediaSuppressed);
        assertTrue(incidentDelivered);
    }

    @Test public void resetRestoresTheDemoDay() {
        as(MARIA);
        ok("checkin.checkIn", "childId", MIA, "method", "QR", "atCenter", true);
        ok("demo.reset");
        assertEquals("out", kid(state(), MIA).getString("status"));
    }
}
