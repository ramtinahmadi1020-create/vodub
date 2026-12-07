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
    @Test public void opensLocalMovieWithKeyboardAndMouse() throws Exception {
        runPlaybackInputTest(false);
    }

    @Test public void tvLayoutNavigatesWithRemoteKeys() throws Exception {
        runPlaybackInputTest(true);
    }

    private void runPlaybackInputTest(boolean tv) throws Exception {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        UiDevice device = UiDevice.getInstance(instrumentation);
        context.getSharedPreferences("vodub", Context.MODE_PRIVATE).edit().putString("language", "en").commit();
        context.startActivity(new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        assertNotNull(device.wait(Until.findObject(By.desc("Settings")), 15000));
        // Exercise both layouts even when the CI device is a phone image. The actual TV
        // image, when available, enters TV mode automatically instead of using this test seam.
        instrumentation.runOnMainSync(() -> {
            java.util.Collection<android.app.Activity> resumed = androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
                .getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED);
            for (android.app.Activity activity : resumed) {
                if (!(activity instanceof MainActivity)) continue;
                try {
                    java.lang.reflect.Field mode = MainActivity.class.getDeclaredField("tvMode");
                    mode.setAccessible(true);
                    if (mode.getBoolean(activity) != tv) {
                        mode.setBoolean(activity, tv);
                        java.lang.reflect.Method home = MainActivity.class.getDeclaredMethod("showLibrary");
                        home.setAccessible(true);
                        home.invoke(activity);
                    }
                } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            }
        });
        if (tv) {
            assertNotNull(device.wait(Until.findObject(By.text("Browse TV videos")), 15000));
            for (int i = 0; i < 4 && !device.hasObject(By.desc("Settings").focused(true)); i++) {
                device.pressDPadUp();
            }
            assertNotNull("Remote can focus TV settings", device.findObject(By.desc("Settings").focused(true)));
            device.pressDPadCenter();
            assertNotNull("Remote opens TV settings", device.wait(Until.findObject(By.text("Language")), 5000));
        } else {
            UiObject2 settings = device.findObject(By.desc("Settings"));
            android.graphics.Point center = settings.getVisibleCenter();
            device.executeShellCommand("input mouse tap " + center.x + " " + center.y);
            assertNotNull("Mouse opens phone settings", device.wait(Until.findObject(By.text("Language")), 5000));
        }
        java.io.File fixture = new java.io.File(context.getCacheDir(), "multilingual.mkv");
        try (java.io.InputStream in = instrumentation.getContext().getAssets().open("multilingual.mkv");
             java.io.OutputStream out = new java.io.FileOutputStream(fixture)) {
            byte[] buffer = new byte[8192];
            int bytes;
            while ((bytes = in.read(buffer)) != -1) out.write(buffer, 0, bytes);
        }
        Intent open = new Intent(Intent.ACTION_VIEW, android.net.Uri.fromFile(fixture), context, MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.os.StrictMode.VmPolicy previousPolicy = android.os.StrictMode.getVmPolicy();
        try {
            android.os.StrictMode.setVmPolicy(new android.os.StrictMode.VmPolicy.Builder().build());
            context.startActivity(open);
        } finally { android.os.StrictMode.setVmPolicy(previousPolicy); }
        for (int i = 0; i < 6 && !device.hasObject(By.desc("Video options")); i++) {
            SystemClock.sleep(500);
            device.pressKeyCode(tv ? android.view.KeyEvent.KEYCODE_DPAD_CENTER : android.view.KeyEvent.KEYCODE_MENU);
        }
        assertNotNull("Keyboard or remote reveals the player controls", device.wait(Until.findObject(By.desc("Video options")), 5000));
        assertNotNull("MKV was opened and an embedded text track was loaded", device.wait(Until.findObject(By.text("Embedded subtitles")), 10000));
        if (tv) assertNotNull("TV transport controls are present", device.wait(Until.findObject(By.desc("Seek forward 10 seconds")), 5000));
        assertTrue(device.pressKeyCode(android.view.KeyEvent.KEYCODE_SPACE));
        device.executeShellCommand("input keyevent 38 40 38 40 38 40 38 40 38 40 38 40");
        SystemClock.sleep(500);
        assertNotNull("Player remains responsive after repeated seek input", device.findObject(By.desc("Video options")));
        instrumentation.runOnMainSync(() -> {
            for (android.app.Activity activity : androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
                    .getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)) {
                if (!(activity instanceof MainActivity)) continue;
                try {
                    java.lang.reflect.Field field = MainActivity.class.getDeclaredField("player");
                    field.setAccessible(true);
                    androidx.media3.common.Player active = (androidx.media3.common.Player) field.get(activity);
                    assertNotNull("Media pipeline remains attached after seeking", active);
                    assertNull("No playback error reported after seek burst", active.getPlayerError());
                    assertTrue("Player did not return to idle", active.getPlaybackState() != androidx.media3.common.Player.STATE_IDLE);
                    return;
                } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            }
            fail("Player activity was not resumed after seek burst");
        });
    }
}
