package com.app.vidubl;

import org.junit.Test;
import static org.junit.Assert.*;

public class BillingCatalogTest {
    @Test public void recognizesOnlySupportedInstallerPackages() {
        assertEquals(BillingCatalog.Store.MYKET, BillingCatalog.storeForInstaller("ir.mservices.market"));
        assertEquals(BillingCatalog.Store.BAZAAR, BillingCatalog.storeForInstaller("com.farsitel.bazaar"));
        assertEquals(BillingCatalog.Store.UNSUPPORTED, BillingCatalog.storeForInstaller(null));
        assertEquals(BillingCatalog.Store.UNSUPPORTED, BillingCatalog.storeForInstaller("com.android.packageinstaller"));
    }
    @Test public void televisionNeverRoutesToDirectCheckout() {
        assertEquals(BillingCatalog.Store.PHONE_ONLY, BillingCatalog.storeForInstaller("ir.mservices.market", true));
        assertEquals(BillingCatalog.Store.PHONE_ONLY, BillingCatalog.storeForInstaller("com.farsitel.bazaar", true));
    }

    @Test public void voiceCatalogHasOneFreeDefaultAndTenPinnedPacks() {
        assertEquals(11, VoiceModel.values().length);
        assertTrue(VoiceModel.values()[0].isFree());
        for (int i = 1; i <= 10; i++) {
            VoiceModel voice = VoiceModel.values()[i];
            assertEquals(String.format(java.util.Locale.ROOT, "vodub_voice_%02d", i), voice.sku);
            assertTrue(voice.hash.matches("[a-f0-9]{64}"));
            assertTrue(voice.bytes > 0);
        }
    }
}
