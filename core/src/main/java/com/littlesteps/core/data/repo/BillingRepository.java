package com.littlesteps.core.data.repo;

import com.littlesteps.core.data.Db;
import com.littlesteps.core.data.Row;
import java.util.List;

/** INVOICE, PAYMENT and PAYMENT_PLAN. */
public class BillingRepository {
    private final Db db;
    public BillingRepository(Db db) { this.db = db; }

    public Row invoice(long familyId, String month) { return db.first("SELECT * FROM invoice WHERE family_id = ? AND billing_month = ?", familyId, month); }
    public Row invoiceById(long id) { return db.first("SELECT * FROM invoice WHERE invoice_id = ?", id); }
    public List<Row> invoicesForMonth(String month) {
        return db.query("SELECT i.*, f.family_name FROM invoice i JOIN family f ON f.family_id = i.family_id WHERE i.billing_month = ? ORDER BY i.family_id", month);
    }
    public long insertInvoice(long familyId, String month, String due, String graceEnd, double amount) {
        return db.insert("INSERT INTO invoice (family_id, billing_month, due_date, grace_end_date, amount_due, late_fee, status) VALUES (?,?,?,?,?,0,'Open')", familyId, month, due, graceEnd, amount);
    }
    public void update(long invoiceId, double lateFee, String status) { db.exec("UPDATE invoice SET late_fee = ?, status = ? WHERE invoice_id = ?", lateFee, status, invoiceId); }
    public double paid(long invoiceId) {
        Row r = db.first("SELECT coalesce(sum(amount),0) AS s FROM payment WHERE invoice_id = ?", invoiceId);
        return r == null ? 0 : r.dbl("s");
    }
    public List<Row> payments(long invoiceId) { return db.query("SELECT * FROM payment WHERE invoice_id = ? ORDER BY payment_id", invoiceId); }
    public long insertPayment(long invoiceId, String date, double amount, String method, String receipt) {
        return db.insert("INSERT INTO payment (invoice_id, payment_date, amount, method, receipt_number) VALUES (?,?,?,?,?)", invoiceId, date, amount, method, receipt);
    }
    public long paymentCount() { return db.count("SELECT count(*) FROM payment"); }
}
