package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Announcements, closures and snack duty (activity diagram 5, stories A-E1, P-E6, P-E7).
 *  - Only the director publishes. A closure needs a date that isn't in the past and blocks check-in that day.
 *  - Snack duty: one family per room per date; snacks are checked against the room's allergy list
 *    (plus the center's nut-free policy); reminders are scheduled 7 days and 1 day before.
 */
public class CommsService {
    private final ServiceContext ctx;
    private final NotificationService notify;
    public CommsService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public Long roomIdForAudience(String audience) {
        if (audience == null || "All families".equals(audience)) return null;
        for (Row r : ctx.children.rooms()) if (r.str("room_name").equals(audience)) return r.lng("classroom_id");
        throw new RuleViolation("BAD_AUDIENCE", "Choose who should get this.");
    }

    public long audienceFamilies(String audience) {
        Long room = roomIdForAudience(audience);
        return room == null ? ctx.children.families().size() : ctx.children.familiesInRoom(room);
    }

    public long publish(Session s, String type, String audience, String title, String body, String date) {
        s.require("Director");
        RuleViolation.Form f = new RuleViolation.Form();
        f.check(CheckInService.blank(title), "title", "Add a title so families know what this is about.");
        boolean closure = "Closure".equals(type);
        if (closure) {
            LocalDate d = null;
            try { d = LocalDate.parse(date); } catch (Exception e) { /* below */ }
            f.check(d == null, "date", "Pick the closure date.");
            if (d != null) f.check(d.isBefore(ctx.clock.today()), "date", "A closure can't be in the past.");
        }
        f.throwIfAny();
        Long room = roomIdForAudience(audience);
        long id = ctx.comms.insertAnnouncement(s.staffId, room, closure ? "Closure" : "News", title.trim(), body == null ? "" : body.trim(), closure ? date : null, null, ctx.now());
        String note = closure ? "Closed " + Clock.shortDate(date) + ": " + title.trim() : title.trim();
        if (room == null) for (Row fam : ctx.children.families()) notify.toFamily(fam.lng("family_id"), "news", closure ? "Center closure" : "New announcement", note);
        else for (Row fam : ctx.db.query("SELECT DISTINCT family_id FROM child WHERE classroom_id = ?", room)) notify.toFamily(fam.lng("family_id"), "news", closure ? "Room closure" : "New announcement", note);
        return id;
    }

    public void unpublish(Session s, long id) {
        s.require("Director");
        ctx.comms.deleteAnnouncement(id);
    }

    // ---------- snack duty ----------
    public static final Map<String, String[]> ALLERGEN_WORDS = new LinkedHashMap<>();
    static {
        ALLERGEN_WORDS.put("Peanuts", new String[]{"peanut"});
        ALLERGEN_WORDS.put("Tree nuts", new String[]{"nut", "almond", "cashew", "walnut", "pecan", "pistachio", "hazelnut", "nutella"});
        ALLERGEN_WORDS.put("Eggs", new String[]{"egg", "mayo", "custard", "meringue"});
        ALLERGEN_WORDS.put("Dairy", new String[]{"cheese", "milk", "yogurt", "yoghurt", "butter", "cream", "ice cream"});
        ALLERGEN_WORDS.put("Wheat", new String[]{"wheat", "bread", "cracker", "pretzel", "cookie"});
    }

    /** The room's allergens plus the center-wide nut-free policy. */
    public List<String> snackAllergyList(long roomId) {
        Set<String> set = new java.util.LinkedHashSet<>();
        for (String a : ctx.children.roomAllergens(roomId)) if (a.equals("Peanuts")) set.add(a);
        set.add("Tree nuts");
        for (String a : ctx.children.roomAllergens(roomId)) set.add(a);
        return new ArrayList<>(set);
    }

    /** The weekdays of next week, with whether each is taken. */
    public List<String[]> snackOptions(long roomId) {
        LocalDate mon = ctx.clock.today().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            LocalDate d = mon.plusDays(i);
            boolean taken = ctx.comms.snackDutyOn(roomId, d.toString()) != null;
            out.add(new String[]{Clock.chipDate(d), taken ? "1" : "0", d.toString()});
        }
        return out;
    }

    public long signUpSnack(Session s, long childId, String isoDate, String item) {
        s.require("Parent");
        Row child = ctx.children.get(childId);
        s.requireAccessTo(child);
        long room = child.lng("classroom_id");
        RuleViolation.Form f = new RuleViolation.Form();
        LocalDate d = null;
        try { d = LocalDate.parse(isoDate); } catch (Exception e) { /* below */ }
        f.check(d == null, "date", "Pick an open date.");
        if (d != null) {
            f.check(!d.isAfter(ctx.clock.today()), "date", "Pick a future date.");
            f.check(ctx.comms.snackDutyOn(room, isoDate) != null, "date", "That date was just taken. Pick another.");
        }
        f.check(CheckInService.blank(item), "item", "Say what you'll bring.");
        if (!f.has("item")) {
            String low = item.toLowerCase(Locale.US);
            for (String allergen : snackAllergyList(room)) {
                String[] words = ALLERGEN_WORDS.get(allergen);
                if (words == null) continue;
                for (String w : words) if (low.contains(w)) {
                    f.check(true, "item", "\"" + item.trim() + "\" may contain " + allergen.toLowerCase(java.util.Locale.ROOT) + ", which is on the class allergy list. Please choose another snack, like fruit cups or veggie sticks.");
                }
            }
        }
        f.throwIfAny();
        long id = ctx.comms.insertSnackDuty(child.lng("family_id"), room, isoDate, item.trim());
        for (int days : new int[]{7, 1}) {
            LocalDateTime when = d.minusDays(days).atTime(LocalTime.of(19, 0));
            if (when.isAfter(ctx.clock.now())) ctx.comms.insertReminder(s.guardianId, null, "Snack", "Snack duty " + (days == 1 ? "tomorrow" : "in a week") + ": bring " + item.trim() + " on " + Clock.chipDate(d) + ".", when.toString());
        }
        return id;
    }
}
