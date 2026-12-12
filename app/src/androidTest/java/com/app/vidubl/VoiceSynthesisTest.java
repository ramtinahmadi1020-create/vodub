package com.app.vidubl;

import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class VoiceSynthesisTest {
    @Test public void ganjiDownloadsAndSynthesizesPersianPcm() throws Exception {
        assumeTrue("Network-enabled TTS smoke run only", "true".equals(
            InstrumentationRegistry.getArguments().getString("voiceNetwork")));
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        VoiceModel voice = VoiceModel.GANJI;
        Models.delete(Models.root(context, voice));
        try {
            int[] downloaded = {0};
            Models.install(context, voice, false, (percent, attempt) -> downloaded[0] = percent);
            assertEquals(100, downloaded[0]);
            assertTrue(Models.ready(context, voice));
            Speech.verifySynthesis(Models.root(context, voice));
        } finally { Models.delete(Models.root(context, voice)); }
    }
}
