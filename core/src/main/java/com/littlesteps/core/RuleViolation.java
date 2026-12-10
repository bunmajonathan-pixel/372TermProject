package com.littlesteps.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thrown by the service layer when a business rule refuses an action.
 * The UI shows {@link #getMessage()} and, for forms, the per-field messages.
 */
public class RuleViolation extends RuntimeException {
    public final String code;
    public final Map<String, String> fields;
    /** Work that must be saved even though the action is refused (e.g. a failed PIN try, an alert). */
    public Runnable afterRollback;

    public RuleViolation alsoRecord(Runnable work) { this.afterRollback = work; return this; }

    public RuleViolation(String code, String message) {
        this(code, message, new LinkedHashMap<>());
    }

    public RuleViolation(String code, String message, Map<String, String> fields) {
        super(message);
        this.code = code;
        this.fields = fields;
    }

    /** Collects form errors and throws once if there are any. */
    public static class Form {
        private final Map<String, String> errs = new LinkedHashMap<>();
        public Form check(boolean bad, String field, String msg) { if (bad && !errs.containsKey(field)) errs.put(field, msg); return this; }
        public boolean has(String field) { return errs.containsKey(field); }
        public void throwIfAny() {
            if (!errs.isEmpty()) {
                int n = errs.size();
                throw new RuleViolation("VALIDATION", n + " required field" + (n > 1 ? "s" : "") + " missing or invalid", errs);
            }
        }
    }
}
