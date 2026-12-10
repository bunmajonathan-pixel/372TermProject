package com.littlesteps.core.service;

import com.littlesteps.core.Clock;
import com.littlesteps.core.RuleViolation;
import com.littlesteps.core.data.Row;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Tuition (activity diagram 6, stories P-E8, A-E4):
 *  - Invoices are created automatically for every family on the 1st, due on the 1st, with a grace
 *    period that ends on the 10th, and a "tuition due" notice is sent.
 *  - After the grace period an unpaid balance gets a one-time late fee and the invoice becomes Overdue.
 *  - Payments can't exceed the balance; each one gets a receipt number; a zero balance marks it Paid.
 */
public class BillingService {
    public static final double LATE_FEE = 25.0;
    public static final int GRACE_DAYS = 9; // due the 1st, grace ends the 10th
    private final ServiceContext ctx;
    private final NotificationService notify;
    public BillingService(ServiceContext ctx, NotificationService notify) { this.ctx = ctx; this.notify = notify; }

    public String currentMonth() { return ctx.clock.today().withDayOfMonth(1).toString(); }

    public static double tuitionFor(String roomName) { return roomName.startsWith("Butterflies") ? 1050 : 1150; }

    /** The automatic monthly run plus the late-fee sweep. Safe to call any time. */
    public void runAutomatic() {
        String month = currentMonth();
        LocalDate first = LocalDate.parse(month);
        for (Row fam : ctx.children.families()) {
            long famId = fam.lng("family_id");
            if (ctx.billing.invoice(famId, month) != null) continue;
            Row kid = ctx.children.ofFamily(famId).isEmpty() ? null : ctx.children.ofFamily(famId).get(0);
            if (kid == null) continue;
            double amt = tuitionFor(kid.str("room_name"));
            ctx.billing.insertInvoice(famId, month, month, first.plusDays(GRACE_DAYS).toString(), amt);
            notify.toFamily(famId, "billing", "Tuition due: " + Clock.monthLabel(month), money(amt) + " is due. Pay by " + Clock.shortDate(first.plusDays(GRACE_DAYS).toString()) + " to avoid a late fee.");
        }
        for (Row inv : ctx.billing.invoicesForMonth(month)) settle(inv);
    }

    private void settle(Row inv) {
        double paid = ctx.billing.paid(inv.lng("invoice_id"));
        double fee = inv.dbl("late_fee");
        boolean pastGrace = ctx.clock.today().isAfter(LocalDate.parse(inv.str("grace_end_date")));
        if (paid < inv.dbl("amount_due") && pastGrace && fee == 0) {
            fee = LATE_FEE;
            notify.toFamily(inv.lng("family_id"), "billing", "Tuition overdue", "The grace period ended " + Clock.shortDate(inv.str("grace_end_date")) + ". A " + money(LATE_FEE) + " late fee was added.");
        }
        double balance = inv.dbl("amount_due") + fee - paid;
        String status = balance <= 0.001 ? "Paid" : (pastGrace ? "Overdue" : "Open");
        if (fee != inv.dbl("late_fee") || !status.equals(inv.str("status"))) ctx.billing.update(inv.lng("invoice_id"), fee, status);
    }

    public Row invoiceFor(long familyId) { return ctx.billing.invoice(familyId, currentMonth()); }

    public double balance(Row inv) { return inv.dbl("amount_due") + inv.dbl("late_fee") - ctx.billing.paid(inv.lng("invoice_id")); }

    public String payByCard(Session s) {
        s.require("Parent");
        Row inv = invoiceFor(s.familyId);
        if (inv == null) throw new RuleViolation("NO_INVOICE", "There is no bill this month.");
        double bal = balance(inv);
        if (bal <= 0.001) throw new RuleViolation("PAID", "This month is already paid.");
        return pay(inv, bal, "Card");
    }

    public String recordPayment(Session s, long familyId, double amount, String method) {
        s.require("Director");
        Row inv = invoiceFor(familyId);
        if (inv == null) throw new RuleViolation("NO_INVOICE", "There is no bill this month.");
        double bal = balance(inv);
        if (!(amount > 0)) throw new RuleViolation("BAD_AMOUNT", "Enter an amount above $0.");
        if (amount > bal + 0.001) throw new RuleViolation("OVERPAY", "That's more than the balance of " + money(bal) + ".");
        return pay(inv, amount, method == null ? "Check" : method);
    }

    private String pay(Row inv, double amount, String method) {
        String receipt = String.format(Locale.US, "R-%05d", ctx.billing.paymentCount() + 1001);
        ctx.billing.insertPayment(inv.lng("invoice_id"), ctx.today(), amount, method, receipt);
        settle(ctx.billing.invoiceById(inv.lng("invoice_id")));
        notify.toFamily(inv.lng("family_id"), "billing", "Payment received", money(amount) + " by " + method.toLowerCase(Locale.US) + ". Receipt " + receipt + ".");
        return receipt;
    }

    public static String money(double v) {
        return (Math.abs(v - Math.round(v)) < 0.001) ? String.format(Locale.US, "$%,d", Math.round(v)) : String.format(Locale.US, "$%,.2f", v);
    }
}
