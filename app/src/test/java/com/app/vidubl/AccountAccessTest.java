package com.app.vidubl;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AccountAccessTest {
    @Test public void usesSignedInServerTimeDeltaInsteadOfWallClock() {
        assertEquals(6500L, AccountAccess.deadline(500L, 100L, 106L));
    }
    @Test public void expiredOrMalformedSnapshotCannotGrantAccess() {
        assertEquals(0L, AccountAccess.deadline(500L, 100L, 100L));
        assertEquals(0L, AccountAccess.deadline(500L, 0L, 100L));
        assertEquals(0L, AccountAccess.deadline(500L, 100L, Long.MAX_VALUE));
    }
}
