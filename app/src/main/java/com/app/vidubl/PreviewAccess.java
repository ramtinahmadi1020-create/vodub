package com.app.vidubl;

/** Local preview only, never a source of truth for paid access. */
final class PreviewAccess {
    static final long PERIOD = 14L * 24 * 60 * 60 * 1000;
    static final long QUOTA = 20 * 60 * 1000L;
    static long window(long now) { return Math.floorDiv(now, PERIOD); }
    static long remaining(long used) { return Math.max(0, QUOTA - Math.max(0, used)); }
    static long extend(long now, long expiry, int months) {
        return java.time.Instant.ofEpochMilli(Math.max(now, expiry)).atZone(java.time.ZoneOffset.UTC)
            .plusMonths(months).toInstant().toEpochMilli();
    }
    private PreviewAccess() {}
}
