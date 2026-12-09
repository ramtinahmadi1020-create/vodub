package com.app.vidubl;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class PersianUiTest {
    @Test public void translatesSettingsAndPlaybackControls() {
        assertEquals("تنظیمات", PersianUi.translate("Settings"));
        assertEquals("زبان برنامه", PersianUi.translate("Language"));
        assertEquals("پنهان کردن زیرنویس", PersianUi.translate("Hide subs"));
    }

    @Test public void retainsUnknownLabels() {
        assertEquals("movie.mkv", PersianUi.translate("movie.mkv"));
        assertEquals("Developer: Ramtin Ahmadi", PersianUi.translate("Developer: Ramtin Ahmadi"));
    }
}
