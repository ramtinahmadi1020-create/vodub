package com.app.vidubl;

enum VoiceModel {
    GANJI("Ganji", "ganji-medium", 67186157, "6eae2acccd1b4460159fa5acdad4bb5d2df6d64d8da3e4029dbdff4db14e7a7a", null),
    VOICE_01("Reza Ibrahim", "reza_ibrahim-medium", 67187249, "c5a6c1da647f93e284c7956013dd2262210365b80a4870bc28f1ba7bc1f00bfe", "vodub_voice_01"),
    VOICE_02("Reza Ibrahim (FP16)", "reza_ibrahim-medium-fp16", 35912283, "e673f42eabbb5d632d252aaa8505720e56ba2dac54447354ff67f1ccad8a6685", "vodub_voice_02"),
    VOICE_03("Gyro", "gyro-medium", 67183308, "75dc485f0c0528b1b07800464e5c72f4229339919525b3f634aa89690988d30e", "vodub_voice_03"),
    VOICE_04("Gyro (FP16)", "gyro-medium-fp16", 35885451, "13a3a9c90362697cfa3ace308e08236fd9c39178ad503ed17ba2254767f2b885", "vodub_voice_04"),
    VOICE_05("Ganji Adabi", "ganji_adabi-medium", 67221431, "c2c64b5b6e6f2a68b5e5e566ba7d0c87932b5b110ae98ad8c865774263a1155c", "vodub_voice_05"),
    VOICE_06("Ganji Adabi (FP16)", "ganji_adabi-medium-fp16", 35920397, "c4470517d378d8b1459a34fb5b19b996240d60b3d4658020e6fd2bf906821e25", "vodub_voice_06"),
    VOICE_07("Amir", "amir-medium", 67180373, "46af65c1cdd86ec300db3998f2bf31a68d9e38da930c0655c1ff6f610e84f864", "vodub_voice_07"),
    VOICE_08("Amir (FP16)", "amir-medium-fp16", 35907916, "d134cf417e21a96e7d510abaf3bed2a19b52db8219f5bdf7875b7fbc10a32baf", "vodub_voice_08"),
    VOICE_09("Amir (INT8)", "amir-medium-int8", 20666906, "b79dbf0b6b9629a36fd541bfda83817ec12e2697557d87b918638445971eac46", "vodub_voice_09"),
    VOICE_10("Gyro (INT8)", "gyro-medium-int8", 20964438, "99bd3b912261c1a87a3f7930555622b36174b3e459e6bc153ba5fc743b931d9d", "vodub_voice_10");

    final String title, archive, hash, sku;
    final int bytes;
    VoiceModel(String title, String slug, int bytes, String hash, String sku) {
        this.title = title;
        this.archive = "vits-piper-fa_IR-" + slug + ".tar.bz2";
        this.bytes = bytes;
        this.hash = hash;
        this.sku = sku;
    }
    boolean isCompactVariant() { return title.endsWith("(FP16)") || title.endsWith("(INT8)"); }
    boolean isFree() { return sku == null; }
}
