package com.littlesteps.core.data;

import com.littlesteps.core.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * Seeds "Mia's demo day": the Sunflowers Room on the current date, with Mia not yet checked in,
 * nine classmates already present, an unsigned Whoops Report from yesterday, a serious injury
 * alert from the Butterflies Room, tuition due this month, and snack-duty dates next week.
 * Every date is relative to today, so the demo is always "live".
 */
public final class DemoSeeder {
    private DemoSeeder() {}

    private static final String[] COLORS = {"#E57373", "#64B5F6", "#81C784", "#FFB74D", "#BA68C8", "#4DB6AC", "#F06292", "#7986CB", "#A1887F", "#4FC3F7", "#AED581", "#FF8A65", "#90A4AE"};

    public static void seed(Db db, Clock clock) {
        db.inTransaction(() -> run(db, clock));
    }

    private static void run(Db db, Clock clock) {
        LocalDate today = clock.today();
        LocalDate yesterday = today.minusDays(1);
        String t = today.toString();
        String y = yesterday.toString();

        db.exec("INSERT INTO classroom VALUES (1,'Sunflowers Room','Toddlers (18-36 mo)',12,'1:6')");
        db.exec("INSERT INTO classroom VALUES (2,'Butterflies Room','Preschool (3-5 yr)',16,'1:8')");
        db.exec("INSERT INTO classroom VALUES (3,'Ladybugs Room','Infants (6-18 mo)',8,'1:4')");

        Object[][] staff = {
                {1, 1, "Jada", "Rivera", "Teacher", "JR", "Ms. Rivera"}, {2, 1, "Sam", "Okafor", "Teacher", "SO", "Mr. Okafor"},
                {3, 2, "Tom", "Hale", "Teacher", "TH", "Mr. Hale"}, {4, null, "Grace", "Kim", "Director", "GK", "Dr. Kim"},
                {5, null, "Lena", "Diaz", "Administrator", "LD", "Ms. Diaz"}, {6, null, "Joy", "Park", "Float", "JP", "Ms. Park"}};
        for (Object[] s : staff) db.exec("INSERT INTO staff VALUES (?,?,?,?,?,?,?)", s);

        // children of the Sunflowers Room (child_id 1..12) + Leo Park in Butterflies (13)
        Object[][] kids = {
                {"Mia", "Lopez", "Peanuts"}, {"Noah", "Kim", null}, {"Ava", "Patel", "Eggs"}, {"Liam", "Chen", null},
                {"Zoe", "Martin", null}, {"Ethan", "Brown", null}, {"Sofia", "Garcia", "Dairy"}, {"Lucas", "Nguyen", null},
                {"Emma", "Davis", null}, {"Owen", "Wilson", null}, {"Chloe", "Adams", null}, {"Leo", "Rossi", null}, {"Leo", "Park", null}};
        String[] parents = {"Maria", "Jin", "Priya", "Wei", "Claire", "Marcus", "Lucia", "Thao", "Rachel", "Ben", "Nina", "Marco", "Hana"};
        for (int i = 0; i < kids.length; i++) {
            int id = i + 1;
            String last = (String) kids[i][1];
            db.exec("INSERT INTO family VALUES (?,?,?, 'Active')", id, last, parents[i].toLowerCase(java.util.Locale.ROOT) + "." + last.toLowerCase(java.util.Locale.ROOT) + "@example.com");
            int room = id == 13 ? 2 : 1;
            String dob = id == 1 ? "2024-03-03" : today.minusMonths(20 + i).withDayOfMonth(Math.min(28, 3 + i)).toString();
            db.exec("INSERT INTO child VALUES (?,?,?,?,?,?,?,?,?)", id, id, room, kids[i][0], last, dob, today.minusMonths(8).withDayOfMonth(1).toString(),
                    id == 1 ? "Mild hay fever (spring)" : null, COLORS[i]);
            if (kids[i][2] != null) db.exec("INSERT INTO allergy (child_id, allergen, severity) VALUES (?,?,?)", id, kids[i][2], id == 1 ? "Severe" : "Moderate");
        }

        // guardians: Lopez family has three (Carlos co-parent, David restricted by court order)
        db.exec("INSERT INTO guardian VALUES (1,1,'Maria','Lopez','(310) 555-0101','maria.lopez@example.com','2468','Push','21:00-07:00','Mother',1,1,NULL)");
        db.exec("INSERT INTO guardian VALUES (2,1,'Carlos','Lopez','(310) 555-0182','carlos.lopez@example.com','1357','Push',NULL,'Father',1,1,NULL)");
        db.exec("INSERT INTO guardian VALUES (3,1,'David','Lopez','(310) 555-0177',NULL,NULL,'SMS',NULL,'Guardian',0,1,'Court order on file (restricted from pick-up). Set by the center.')");
        for (int i = 1; i < kids.length; i++) {
            int fam = i + 1;
            db.exec("INSERT INTO guardian (family_id, first_name, last_name, phone, email, checkin_pin, relationship) VALUES (?,?,?,?,?,?, 'Parent')",
                    fam, parents[i], kids[i][1], String.format(java.util.Locale.US, "(310) 555-%04d", 200 + i), parents[i].toLowerCase(java.util.Locale.ROOT) + "@example.com", String.format(java.util.Locale.US, "%04d", 1000 + i * 37));
        }
        db.exec("INSERT INTO contact VALUES (1,1,'Ana Ruiz','Grandmother','(310) 555-0144','photo://ana',0,1,0,NULL)");
        db.exec("INSERT INTO contact VALUES (2,1,'Rosa Lopez','aunt','(310) 555-0199',NULL,1,0,0,NULL)");
        db.exec("INSERT INTO contact VALUES (3,1,'Dr. Patel','pediatrician','(310) 555-0110',NULL,1,0,0,NULL)");
        db.exec("INSERT INTO contact VALUES (4,13,'Ken Park','grandfather','(310) 555-0233',NULL,1,1,1,NULL)");

        // media consent for everyone except Zoe (5)
        for (int id = 1; id <= kids.length; id++) {
            if (id == 5) continue;
            long g = db.first("SELECT guardian_id FROM guardian WHERE family_id = ? ORDER BY guardian_id", id).lng("guardian_id");
            db.exec("INSERT INTO consent (child_id, guardian_id, consent_type, signed_date, expiry_date, status, signature_name) VALUES (?,?, 'Media', ?, NULL, 'Active', 'on enrollment form')", id, g, today.minusMonths(8).toString());
        }

        // today's attendance: Noah..Owen present (2..10). Mia, Chloe and Leo Rossi not in yet. Leo Park present in Butterflies.
        LocalDateTime leoIn = past(clock, today.atTime(7, 55), 20);
        for (int id = 2; id <= 10; id++) {
            LocalDateTime in = past(clock, today.atTime(7, 30).plusMinutes((id - 1) * 3L), 40 - id * 3);
            db.exec("INSERT INTO attendance (child_id, attend_date, checkin_time, status, confirmed_by_staff_id, checkin_method) VALUES (?,?,?, 'Present', 1, 'QR')", id, t, in.toString());
        }
        db.exec("INSERT INTO attendance (child_id, attend_date, checkin_time, status, confirmed_by_staff_id, checkin_method) VALUES (13,?,?, 'Present', 3, 'PIN')", t, leoIn.toString());

        // yesterday: Mia's full day, used for the "Daily report sent" entry and an unsigned Whoops Report
        db.exec("INSERT INTO attendance (child_id, checkout_guardian_id, attend_date, checkin_time, checkout_time, wake_time, breakfast, morning_notes, status, confirmed_by_staff_id, checkin_method) "
                + "VALUES (1,1,?,?,?, '06:50', 'Oatmeal', '', 'CheckedOut', 1, 'QR')", y, yesterday.atTime(8, 5).toString(), yesterday.atTime(16, 45).toString());
        db.exec("INSERT INTO activity_log (child_id, staff_id, activity_type, start_time, end_time, details) VALUES (1,1,'Nap',?,?, '1h 40m')", yesterday.atTime(12, 30).toString(), yesterday.atTime(14, 10).toString());
        db.exec("INSERT INTO activity_log (child_id, staff_id, activity_type, start_time, end_time, details) VALUES (1,1,'Meal',?,?, 'Most|Turkey & cheese wrap')", yesterday.atTime(11, 45).toString(), yesterday.atTime(11, 45).toString());
        db.exec("INSERT INTO activity_log (child_id, staff_id, activity_type, start_time, end_time, details) VALUES (1,2,'Mood',?,?, '😄 Happy')", yesterday.atTime(15, 0).toString(), yesterday.atTime(15, 0).toString());
        db.exec("INSERT INTO incident_report (child_id, staff_id, incident_time, location, description, treatment, witnesses, photo_url, severity, sent_at) VALUES (1,1,?, 'Playground', "
                + "'Tripped on the slide steps and scraped her left knee.', 'Cleaned with water and covered with a bandage. Ice pack for 5 minutes.', 'Ms. Rivera, Mr. Okafor', 'photo://knee', 'Minor', ?)",
                yesterday.atTime(10, 20).toString(), yesterday.atTime(10, 31).toString());

        // serious injury this morning in the Butterflies Room -> open director alert
        // never before Leo arrived, never in the future (the demo can be opened at any hour)
        LocalDateTime inj = past(clock, today.atTime(9, 5), 8);
        if (inj.isBefore(leoIn)) inj = leoIn;
        LocalDateTime injSent = inj.plusMinutes(4).isAfter(clock.now()) ? inj : inj.plusMinutes(4);
        long incId = db.insert("INSERT INTO incident_report (child_id, staff_id, incident_time, location, description, treatment, witnesses, photo_url, severity, sent_at) VALUES (13,3,?, 'Playground', "
                + "'Fell from climber, possible wrist injury.', 'Ice applied, arm supported with a sling', 'Mr. Hale', NULL, 'Serious', ?)", inj.toString(), injSent.toString());
        db.exec("INSERT INTO safety_alert (kind, level, classroom_id, child_id, incident_id, title, body, report_summary, raised_at) VALUES ('injury','urgent',2,13,?, "
                + "'Serious injury: Leo Park (Butterflies)', 'Fell from climber, possible wrist injury. Ice applied; needs medical check.', 'Ice applied, arm supported with a sling. Witnesses: Mr. Hale', ?)", incId, injSent.toString());

        // staff on shift
        db.exec("INSERT INTO staff_shift (staff_id, classroom_id, shift_date, clock_in) VALUES (1,1,?,?)", t, past(clock, today.atTime(7, 0), 50).toString());
        db.exec("INSERT INTO staff_shift (staff_id, classroom_id, shift_date, clock_in) VALUES (2,1,?,?)", t, past(clock, today.atTime(7, 15), 45).toString());
        db.exec("INSERT INTO staff_shift (staff_id, classroom_id, shift_date, clock_in) VALUES (3,2,?,?)", t, past(clock, today.atTime(7, 0), 50).toString());

        // supplies for Mia
        db.exec("INSERT INTO supply_flag (child_id, item, flag_type, flag_date, resolved) VALUES (1,'Bibs (last clean one used)','Bring',?,0)", t);
        db.exec("INSERT INTO supply_flag (child_id, item, flag_type, flag_date, resolved) VALUES (1,'Bag of wet clothes','Take home',?,0)", t);

        // announcements, closure, menu
        db.exec("INSERT INTO announcement (staff_id, classroom_id, category, title, body, publish_at) VALUES (4,NULL,'News','Winter picture day is Thursday','Photos start at 9:30 AM in each room. Picture forms went home Monday.',?)",
                yesterday.atTime(15, 10).toString());
        int year = today.isAfter(LocalDate.of(today.getYear(), 12, 26)) ? today.getYear() + 1 : today.getYear();
        LocalDate c1 = LocalDate.of(year, 12, 22), c2 = LocalDate.of(year, 12, 26);
        db.exec("INSERT INTO announcement (staff_id, classroom_id, category, title, body, effective_date, effective_end_date, publish_at) VALUES (4,NULL,'Closure',?, 'Winter break. Check-in is turned off on these days.',?,?,?)",
                "Closed " + c1.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US) + ", " + Clock.shortDate(c1.toString()) + " – " + c2.getDayOfWeek().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.US) + ", " + Clock.shortDate(c2.toString()),
                c1.toString(), c2.toString(), today.withDayOfMonth(1).atTime(9, 0).toString());
        String[][] menu = {{"Mon", "Turkey & cheese wrap, apple slices", "Dairy,Wheat"}, {"Tue", "Mac & cheese with fruit", "Dairy,Wheat"}, {"Wed", "Bean & rice bowl, carrots", ""},
                {"Thu", "Chicken noodle soup, crackers", "Wheat,Eggs"}, {"Fri", "Cheese pizza, salad", "Dairy,Wheat"}};
        for (String[] m : menu) db.exec("INSERT INTO announcement (staff_id, classroom_id, category, title, body, publish_at, tags) VALUES (4,1,'Menu',?,?,?,?)", m[0], m[1], today.withDayOfMonth(1).atTime(9, 0).toString(), m[2]);

        // recurring events
        db.exec("INSERT INTO event VALUES (1,1,'Toy Share Friday','WEEKLY;BYDAY=FR','One toy from home','1 day before, 7:00 PM')");
        db.exec("INSERT INTO event VALUES (2,1,'Blanket Day','WEEKLY;BYDAY=MO','Nap blanket','1 day before, 7:00 PM')");
        db.exec("INSERT INTO event VALUES (3,NULL,'Water Play','WEEKLY;BYDAY=WE (summer)','Swimsuit, towel, sunscreen','1 day before, 7:00 PM')");
        LocalDate fri = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY));
        db.exec("INSERT INTO reminder (guardian_id, event_id, reminder_type, message, scheduled_for, channel, status) VALUES (1,1,'Event','Toy Share Friday: pack one toy from home for Mia.',?, 'Push', 'Scheduled')",
                fri.minusDays(1).atTime(19, 0).toString());

        // snack duty next week: Tue and Thu are taken
        LocalDate mon = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        db.exec("INSERT INTO snack_duty (family_id, classroom_id, duty_date, snack_item) VALUES (2,1,?, 'Fruit cups')", mon.plusDays(1).toString());
        db.exec("INSERT INTO snack_duty (family_id, classroom_id, duty_date, snack_item) VALUES (4,1,?, 'Veggie sticks')", mon.plusDays(3).toString());

        // tuition for this month (created by the automatic run on the 1st); some families have paid
        LocalDate first = today.withDayOfMonth(1);
        for (int fam = 1; fam <= kids.length; fam++) {
            double amt = fam == 13 ? 1050 : 1150;
            long inv = db.insert("INSERT INTO invoice (family_id, billing_month, due_date, grace_end_date, amount_due, late_fee, status) VALUES (?,?,?,?,?,0,'Open')",
                    fam, first.toString(), first.toString(), first.plusDays(9).toString(), amt);
            double paid = (fam == 1 || fam == 12) ? 0 : fam == 4 ? 600 : amt;
            if (paid > 0) db.exec("INSERT INTO payment (invoice_id, payment_date, amount, method, receipt_number) VALUES (?,?,?, 'Card', ?)", inv, first.plusDays(fam % 5).toString(), paid, String.format(java.util.Locale.US, "R-%05d", 1000 + fam));
            if (paid >= amt) db.exec("UPDATE invoice SET status = 'Paid' WHERE invoice_id = ?", inv);
        }
        db.exec("INSERT INTO payment_plan (family_id, start_date, end_date, installment_amount, status) VALUES (4,?,?,575,'Active')", first.toString(), first.plusMonths(1).toString());
        db.exec("INSERT INTO reminder (guardian_id, reminder_type, message, scheduled_for, channel, status) VALUES (1,'Tuition','Tuition notice sent.',?, 'Push', 'Sent')", first.atTime(6, 0).toString());

        // demo accounts
        Object[][] users = {
                {1, "Parent", 1, null, "Maria Lopez", "Mia Lopez only"}, {2, "Parent", 2, null, "Carlos Lopez", "Mia Lopez only"},
                {3, "Teacher", null, 1, "Jada Rivera", "Sunflowers Room only"}, {4, "Teacher", null, 2, "Sam Okafor", "Sunflowers Room only"},
                {5, "Teacher", null, 3, "Tom Hale", "Butterflies Room only"}, {6, "Director", null, 4, "Dr. Grace Kim", "All rooms and records"}};
        for (Object[] u : users) db.exec("INSERT INTO app_user (user_id, role, guardian_id, staff_id, display_name, access_scope, active) VALUES (?,?,?,?,?,?,1)", u);

        db.exec("INSERT INTO app_setting VALUES ('schema_version', ?)", String.valueOf(DatabaseInitializer.SCHEMA_VERSION));
        db.exec("INSERT INTO app_setting VALUES ('seeded_on', ?)", t);
        db.exec("INSERT INTO app_setting VALUES ('clock_offset_days', '0')");
    }

    /**
     * Seeded "earlier today" times must not be in the future when the demo opens early in the morning.
     * A time later than now becomes {@code minutesAgo} before now (but never before midnight).
     */
    static LocalDateTime past(Clock clock, LocalDateTime when, int minutesAgo) {
        LocalDateTime now = clock.now().withSecond(0).withNano(0);
        if (!when.isAfter(now)) return when;
        LocalDateTime t = now.minusMinutes(Math.max(1, minutesAgo));
        LocalDateTime midnight = now.toLocalDate().atStartOfDay();
        return t.isBefore(midnight) ? midnight : t;
    }
}
