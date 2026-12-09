package com.app.vidubl;

import org.junit.Test;
import static org.junit.Assert.*;

public class PreviewAccessTest {
    @Test public void quotaAndWindowBoundaries() {
        assertEquals(1, PreviewAccess.remaining(PreviewAccess.QUOTA - 1));
        assertEquals(0, PreviewAccess.remaining(PreviewAccess.QUOTA + 1));
        assertEquals(0, PreviewAccess.window(PreviewAccess.PERIOD - 1));
        assertEquals(1, PreviewAccess.window(PreviewAccess.PERIOD));
    }
    @Test public void renewalStartsFromLaterOfNowAndExpiry() {
        long jan = java.time.Instant.parse("2026-01-15T00:00:00Z").toEpochMilli();
        long feb = java.time.Instant.parse("2026-02-15T00:00:00Z").toEpochMilli();
        long may = java.time.Instant.parse("2026-05-15T00:00:00Z").toEpochMilli();
        assertEquals(feb, PreviewAccess.extend(jan, 0, 1));
        assertEquals(may, PreviewAccess.extend(jan, feb, 3));
    }
}
