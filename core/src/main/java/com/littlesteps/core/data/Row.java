package com.littlesteps.core.data;

import java.util.LinkedHashMap;

/** One result row, keyed by column name. */
public class Row extends LinkedHashMap<String, Object> {
    public String str(String k) { Object v = get(k); return v == null ? null : String.valueOf(v); }
    public String str(String k, String def) { String s = str(k); return s == null ? def : s; }
    public long lng(String k) { Object v = get(k); return v == null ? 0 : ((Number) v).longValue(); }
    public Long lngOrNull(String k) { Object v = get(k); return v == null ? null : ((Number) v).longValue(); }
    public int integer(String k) { return (int) lng(k); }
    public double dbl(String k) { Object v = get(k); return v == null ? 0 : ((Number) v).doubleValue(); }
    public boolean bool(String k) { Object v = get(k); return v != null && ((Number) v).longValue() != 0; }
    public boolean isNull(String k) { return get(k) == null; }
}
