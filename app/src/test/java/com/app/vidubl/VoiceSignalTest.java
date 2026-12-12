package com.app.vidubl;

import org.junit.Test;
import static org.junit.Assert.*;

public class VoiceSignalTest {
    private static final String PHRASE = "سلام، این یک آزمون برای خواندن جملهٔ فارسی است.";
    @Test public void rejectsBreathLengthAndSilence() {
        float[] shortBurst = new float[800];
        java.util.Arrays.fill(shortBurst, .1f);
        assertFalse(VoiceSignal.usable(shortBurst, 16000, PHRASE));
        assertFalse(VoiceSignal.usable(new float[16000], 16000, PHRASE));
        float[] isolated = new float[16000];
        isolated[0] = .1f;
        assertFalse(VoiceSignal.usable(isolated, 16000, PHRASE));
    }
    @Test public void acceptsSustainedAudio() {
        float[] pcm = new float[16000];
        for (int i = 0; i < pcm.length; i++) pcm[i] = (float)(.05 * Math.sin(i * .08));
        assertTrue(VoiceSignal.usable(pcm, 16000, PHRASE));
    }
}
