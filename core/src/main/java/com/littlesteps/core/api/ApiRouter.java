package com.littlesteps.core.api;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.DatabaseInitializer;
import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.DemoSeeder;
import com.littlesteps.core.data.Row;
import com.littlesteps.core.service.ServiceContext;
import com.littlesteps.core.service.Services;
import com.littlesteps.core.service.Session;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The single entry point the UI layer talks to: call(method, jsonArgs) -> JSON envelope
 *   {"ok":true,"data":...} or {"ok":false,"error":{"code","message","fields"}}.
 * Each call runs in one database transaction, so a refused rule leaves no partial writes.
 * The same router is used by the Android JavaScript bridge and the desktop dev server.
 */
public class ApiRouter {
    private final Db db;
    private final Clock clock;
    private final Services sv;

    public ApiRouter(Db db) {
        this.db = db;
        this.clock = new Clock();
        this.sv = new Services(new ServiceContext(db, clock));
        openOrSeed(false);
    }

    public Services services() { return sv; }
    public Clock clock() { return clock; }

    /** Seeds on first launch, and re-seeds when the demo day is stale (a new calendar day) or on request. */
    public synchronized void openOrSeed(boolean force) {
        boolean init = DatabaseInitializer.isInitialized(db);
        String seeded = init ? sv.ctx.ops.setting("seeded_on") : null;
        String realToday = java.time.LocalDate.now().toString();
        // a new APK with different demo data (schema_version) re-seeds too, even on the same day
        boolean stale = init && !String.valueOf(DatabaseInitializer.SCHEMA_VERSION).equals(sv.ctx.ops.setting("schema_version"));
        if (force || !init || stale || !realToday.equals(seeded)) {
            String user = init ? sv.ctx.ops.setting("current_user") : null;
            clock.setOffsetDays(0);
            DatabaseInitializer.recreate(db);
            DemoSeeder.seed(db, clock);
            if (user != null) sv.ctx.ops.setSetting("current_user", user);
        } else {
            String off = sv.ctx.ops.setting("clock_offset_days");
            clock.setOffsetDays(off == null ? 0 : Long.parseLong(off));
        }
    }

    public synchronized String call(String method, String argsJson) {
        JSONObject args = argsJson == null || argsJson.isEmpty() ? new JSONObject() : new JSONObject(argsJson);
        JSONObject out = new JSONObject();
        try {
            final Object[] result = new Object[1];
            if ("demo.reset".equals(method)) {
                openOrSeed(true);
                result[0] = sv.state.snapshot(sv.auth.current());
            } else {
                db.inTransaction(() -> result[0] = dispatch(method, args));
            }
            out.put("ok", true).put("data", result[0] == null ? JSONObject.NULL : result[0]);
        } catch (RuleViolation e) {
            if (e.afterRollback != null) db.inTransaction(e.afterRollback);
            JSONObject fields = new JSONObject();
            for (Map.Entry<String, String> f : e.fields.entrySet()) fields.put(f.getKey(), f.getValue());
            out.put("ok", false).put("error", new JSONObject().put("code", e.code).put("message", e.getMessage()).put("fields", fields));
        } catch (RuntimeException e) {
            out.put("ok", false).put("error", new JSONObject().put("code", "INTERNAL").put("message", "Something went wrong: " + e).put("fields", new JSONObject()));
        }
        return out.toString();
    }

    /** Pending notifications for the native layer to show (and due reminders). */
    public synchronized List<Row> drainNotifications() {
        final List<Row> out = new ArrayList<>();
        db.inTransaction(() -> out.addAll(sv.notify.drain()));
        return out;
    }

    /** Future reminders, so the native layer can schedule alarms for them. */
    public synchronized List<Row> scheduledReminders() { return sv.ctx.comms.scheduledReminders(); }

    private Object dispatch(String m, JSONObject a) {
        switch (m) {
            case "state": return sv.state.snapshot(sv.auth.current());
            case "auth.login": sv.auth.login(a.getLong("userId")); return sv.state.snapshot(sv.auth.current());
            case "auth.logout": sv.auth.logout(); return sv.state.snapshot(null);
            default: break;
        }
        Session s = sv.auth.requireSession();
        switch (m) {
            // parent: drop-off
            case "checkin.morningLog": sv.checkin.saveMorningLog(s, child(a), a.optString("wake"), a.optString("food"), a.optString("notes")); break;
            case "checkin.clearMorningLog": sv.checkin.clearMorningLog(s, child(a)); break;
            case "checkin.checkIn": sv.checkin.checkIn(s, child(a), a.getString("method"), a.optString("pin", null), a.optBoolean("atCenter", true)); break;
            case "checkin.pinTries": return sv.checkin.pinTriesLeft(s);
            case "checkin.cancel": sv.checkin.cancelCheckIn(s, child(a)); break;
            case "checkin.confirm": sv.checkin.confirmArrival(s, child(a)); break;
            case "checkin.undoConfirm": sv.checkin.undoConfirm(s, child(a)); break;
            // medication
            case "meds.add": return sv.meds.add(s, child(a), a.optString("name"), a.optString("dose"), strings(a.optJSONArray("times")), a.optString("reason"), a.isNull("signature") ? null : a.optString("signature", null));
            case "meds.accept": sv.meds.accept(s, a.getLong("medId"), a.optBoolean("container"), a.optBoolean("label"), a.optBoolean("dose")); break;
            case "meds.return": sv.meds.returnToParent(s, a.getLong("medId")); break;
            case "meds.dose": return sv.meds.recordDose(s, a.getLong("medId"), a.getString("slot"), a.optString("time"), a.optString("amount"), a.optString("initials"), a.optBoolean("correction"));
            // care
            case "care.log": return new JSONArray(sv.care.log(s, a.getString("type"), longs(a.optJSONArray("childIds")), a.optString("details")));
            case "care.startNap": sv.care.startNap(s, longs(a.optJSONArray("childIds"))); break;
            case "care.endNap": return sv.care.endNap(s, child(a));
            case "care.undo": sv.care.undo(s, longs(a.optJSONArray("activityIds"))); break;
            // incidents
            case "incident.file": return sv.incidents.file(s, a.isNull("childId") || a.optString("childId").isEmpty() ? null : a.getLong("childId"), a.optString("time", null),
                    a.optString("location"), a.optString("desc"), a.optString("treat"), a.optString("wit"), a.optBoolean("photo"), a.optBoolean("serious"));
            case "incident.sign": sv.incidents.sign(s, a.getLong("incidentId"), a.optString("signature")); break;
            // pick-up
            case "pickup.add": return sv.pickup.addPerson(s, child(a), a.optString("name"), a.optString("rel"), a.optString("phone"), a.optBoolean("photo"));
            case "pickup.setAllowed": sv.pickup.setPersonAllowed(s, child(a), a.getString("key"), a.getBoolean("allowed")); break;
            case "pickup.select": return sv.pickup.selectPerson(s, child(a), a.getString("key"));
            case "pickup.request": sv.pickup.request(s, child(a), a.getString("key"), a.optString("method", "QR")); break;
            case "pickup.cancel": sv.pickup.cancel(s, child(a)); break;
            case "pickup.verifyId": sv.pickup.verifyId(s, a.getLong("requestId"), a.getBoolean("matches")); break;
            case "pickup.toggleHanded": sv.pickup.toggleHanded(s, a.getLong("flagId")); break;
            case "pickup.handover": sv.pickup.handover(s, a.getLong("requestId")); break;
            // media and supplies
            case "media.share": return sv.media.sharePhoto(s, longs(a.optJSONArray("childIds")), a.optString("caption", "Painting at the art table"));
            case "media.setConsent": sv.media.setConsent(s, child(a), a.getBoolean("allowed")); break;
            case "supply.flag": return sv.media.flagSupply(s, child(a), a.getString("kind"), a.getString("item"));
            // communication
            case "post.publish": return sv.comms.publish(s, a.optString("type"), a.optString("aud"), a.optString("title"), a.optString("body"), a.optString("date"));
            case "post.unpublish": sv.comms.unpublish(s, a.getLong("id")); break;
            case "snack.signUp": return sv.comms.signUpSnack(s, child(a), a.optString("date"), a.optString("item"));
            case "notif.set": if (s.guardianId == null) throw new RuleViolation("FORBIDDEN", "Only parents have notification settings."); sv.notify.setEnabled(s.guardianId, a.getString("category"), a.getBoolean("on")); break;
            // billing
            case "billing.pay": return sv.billing.payByCard(s);
            case "billing.record": return sv.billing.recordPayment(s, a.getLong("familyId"), a.optDouble("amount", 0), a.optString("method"));
            // ratio and alerts
            case "ratio.clockIn": sv.ratio.clockIn(s); break;
            case "ratio.clockOut": sv.ratio.clockOut(s); break;
            case "alert.assignFloat": sv.ratio.assignFloat(s, a.getLong("alertId"), a.getString("who")); break;
            case "alert.call": sv.admin.logCall(s, a.getLong("alertId"), a.getString("result")); break;
            case "alert.emergencyContact": sv.admin.logEmergencyContact(s, a.getLong("alertId")); break;
            case "alert.filed": sv.admin.setFiled(s, a.getLong("alertId"), a.optString("date")); break;
            case "alert.parentsCalled": sv.admin.logParentsCalled(s, a.getLong("alertId")); break;
            case "alert.resolve": sv.admin.resolve(s, a.getLong("alertId")); break;
            // admin
            case "admin.setUserActive": sv.admin.setUserActive(s, a.getLong("userId"), a.getBoolean("active")); break;
            case "admin.report": return sv.state.report(s, a.optString("type", "Attendance"), a.optString("from"), a.optString("to"), a.optString("room"), a.optString("child"));
            case "demo.setClockOffset": sv.admin.setClockOffset(s, a.getLong("days")); break;
            default: throw new RuleViolation("UNKNOWN_METHOD", "Unknown action: " + m);
        }
        return null;
    }

    private static long child(JSONObject a) { return a.getLong("childId"); }

    private static List<Long> longs(JSONArray arr) {
        List<Long> out = new ArrayList<>();
        if (arr != null) for (int i = 0; i < arr.length(); i++) out.add(arr.getLong(i));
        return out;
    }

    private static List<String> strings(JSONArray arr) {
        List<String> out = new ArrayList<>();
        if (arr != null) for (int i = 0; i < arr.length(); i++) out.add(arr.getString(i));
        return out;
    }
}
