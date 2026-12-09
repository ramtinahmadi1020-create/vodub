package com.app.vidubl;

/** Converts a server-time snapshot to a process-local monotonic deadline. */
final class AccountAccess {
    private AccountAccess() {}
    static long deadline(long elapsedMs, long serverSeconds, long expirySeconds) {
        if (elapsedMs < 0 || serverSeconds <= 0 || expirySeconds <= serverSeconds) return 0;
        long seconds = expirySeconds - serverSeconds;
        if (seconds > (Long.MAX_VALUE - elapsedMs) / 1000L) return 0;
        return elapsedMs + seconds * 1000L;
    }
}
