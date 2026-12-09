package com.app.vidubl;

import static org.junit.Assert.*;
import org.junit.Test;

public class NarrationGainTest {
    @Test public void boostsQuietSpeechWithoutAffectingPolarity() {
        short boosted = NarrationGain.toPcm(0.2f, NarrationGain.DEFAULT);
        assertTrue(boosted > NarrationGain.toPcm(0.2f, 1f));
        assertEquals(-boosted, NarrationGain.toPcm(-0.2f, NarrationGain.DEFAULT));
    }

    @Test public void limitsPeaksAndSupportsMute() {
        short peak = NarrationGain.toPcm(1f, NarrationGain.MAX);
        assertTrue(peak > NarrationGain.toPcm(0.6f, NarrationGain.MAX));
        assertTrue(peak < Short.MAX_VALUE);
        assertEquals(0, NarrationGain.toPcm(1f, 0f));
        assertEquals(0, NarrationGain.toPcm(Float.NaN, NarrationGain.MAX));
    }
}
