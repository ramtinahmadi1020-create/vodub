package com.app.vidubl;

import org.junit.Test;
import static org.junit.Assert.*;

public class SeekBurstTest {
    @Test public void combinesRapidSeeksIntoOneBoundedTarget() {
        SeekBurst burst = new SeekBurst();
        for (int i = 0; i < 30; i++) burst.target(2000, 1000, 20000);
        assertTrue(burst.queued());
        assertEquals(20000, burst.consume());
        assertFalse(burst.queued());
        assertEquals(-1, burst.consume());
    }

    @Test public void scrubbingReplacesQueuedTargetAndRelativeSeekUsesIt() {
        SeekBurst burst = new SeekBurst();
        burst.target(1000, 10000, 60000);
        burst.absolute(30000, 60000);
        burst.target(1000, -10000, 60000);
        assertEquals(20000, burst.consume());
        assertEquals(0, burst.target(1000, -10000, 60000));
    }
}
