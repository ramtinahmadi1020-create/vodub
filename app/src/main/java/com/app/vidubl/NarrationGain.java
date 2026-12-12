package com.app.vidubl;

/** Voice-only PCM gain with a soft limiter for peaks above the clipping threshold. */
final class NarrationGain {
    static final float DEFAULT = 1.65f;
    static final float MAX = 2.5f;
    private static final float KNEE = 0.8f;

    private NarrationGain() {}

    static short toPcm(float sample, float gain) {
        if (!Float.isFinite(sample) || !Float.isFinite(gain) || gain <= 0f) return 0;
        float scaled = sample * Math.min(gain, MAX);
        float level = Math.abs(scaled);
        if (level > KNEE) {
            float excess = level - KNEE;
            level = KNEE + (1f - KNEE) * (1f - (1f - KNEE) / (excess + 1f - KNEE));
        }
        return (short) Math.round(Math.copySign(level, scaled) * Short.MAX_VALUE);
    }
}
