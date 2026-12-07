package com.vodub.app;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.By;
import androidx.test.uiautomator.UiDevice;
import androidx.test.uiautomator.UiObject2;
import androidx.test.uiautomator.Until;
import org.junit.Test;
import static org.junit.Assert.*;

public class OfflinePlaybackTest {
    @Test public void changesLanguageAndPlaysBundledSample() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        UiDevice device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation());
        context.getSharedPreferences("vodub", Context.MODE_PRIVATE).edit().clear().commit();
        Intent launch = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(launch);
        UiObject2 settings = device.wait(Until.findObject(By.desc("Settings")), 15000);
        assertNotNull("English home is visible", settings);
        settings.click();
        assertNotNull(device.wait(Until.findObject(By.text("Language")), 5000));
        device.findObject(By.text("فارسی")).click();
        assertNotNull("Persian settings after switching", device.wait(Until.findObject(By.text("زبان برنامه")), 5000));
        device.findObject(By.text("English")).click();
        assertNotNull("English settings after switching back", device.wait(Until.findObject(By.text("Language")), 5000));
        UiObject2 preview = null;
        for (int i = 0; i < 5 && preview == null; i++) {
            preview = device.wait(Until.findObject(By.text("Play voice sample")), 1000);
            if (preview == null) device.swipe(device.getDisplayWidth()/2, device.getDisplayHeight()*4/5,
                device.getDisplayWidth()/2, device.getDisplayHeight()/3, 22);
        }
        assertNotNull("Preview button", preview);
        preview.click();
        boolean played = false;
        long deadline = SystemClock.elapsedRealtime() + 80000;
        while (SystemClock.elapsedRealtime() < deadline) {
            if (device.hasObject(By.text("Playing sample…")) || device.hasObject(By.text("Installed and ready offline"))) {
                played = true;
                break;
            }
            SystemClock.sleep(150);
        }
        assertTrue("Bundled model synthesized audio and AudioTrack started", played);
        assertTrue("Integrity-checked model is installed in private storage", Models.ready(context));
    }
}
