package com.app.vidubl;

/** Accumulates rapid seek input without submitting every intermediate decoder flush. */
final class SeekBurst {
    private long pending = -1;

    long target(long position, long delta, long duration) {
        return absolute((pending < 0 ? position : pending) + delta, duration);
    }

    long absolute(long position, long duration) {
        pending = Math.max(0, Math.min(position, duration));
        return pending;
    }

    long consume() {
        long value = pending;
        pending = -1;
        return value;
    }

    boolean queued() { return pending >= 0; }
}
