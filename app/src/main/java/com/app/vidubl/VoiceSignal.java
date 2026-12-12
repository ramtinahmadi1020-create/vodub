package com.app.vidubl;

/** Rejects empty results and brief transients; does not assess voice quality or intelligibility. */
final class VoiceSignal {
    private VoiceSignal() {}
    static boolean usable(float[] samples, int rate, String text) {
        if (samples == null || rate < 8000 || rate > 192000) return false;
        int letters = 0;
        for (int i = 0; i < text.length(); i++) if (Character.isLetter(text.charAt(i))) letters++;
        long minimumMs = Math.min(600, Math.max(80, letters * 13L));
        if (samples.length * 1000L < rate * minimumMs) return false;
        int window = rate / 50;
        int voiced = 0;
        for (int offset = 0; offset + window <= samples.length; offset += window) {
            double energy = 0;
            for (int i = offset; i < offset + window; i++) {
                float v = samples[i];
                if (!Float.isFinite(v)) return false;
                energy += v * (double)v;
            }
            if (energy >= window * 0.000004 && ++voiced * 20L >= Math.min(200, minimumMs / 3)) return true;
        }
        return false;
    }
}
