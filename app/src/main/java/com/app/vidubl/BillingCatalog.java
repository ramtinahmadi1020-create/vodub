package com.app.vidubl;

/** Stable publisher-console IDs. Display prices here are planned, not checkout quotes. */
final class BillingCatalog {
    enum Store { MYKET, BAZAAR, PHONE_ONLY, UNSUPPORTED }

    static Store storeForInstaller(String installer) {
        return storeForInstaller(installer, false);
    }

    static Store storeForInstaller(String installer, boolean tv) {
        if (tv) return Store.PHONE_ONLY;
        if ("ir.mservices.market".equals(installer)) return Store.MYKET;
        if ("com.farsitel.bazaar".equals(installer)) return Store.BAZAAR;
        return Store.UNSUPPORTED;
    }

    enum Pass {
        MONTH("vodub_pass_1m", 1, 50_000), QUARTER("vodub_pass_3m", 3, 150_000),
        HALF_YEAR("vodub_pass_6m", 6, 300_000), YEAR("vodub_pass_12m", 12, 600_000);
        final String sku;
        final int months, toman;
        Pass(String sku, int months, int toman) { this.sku = sku; this.months = months; this.toman = toman; }
    }

    private BillingCatalog() {}
}
