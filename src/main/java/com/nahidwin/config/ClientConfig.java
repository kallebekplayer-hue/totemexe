package com.nahidwin.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Preferencias de cada jogador. Arquivo: config/nahidwin-client.toml */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue CAMERA_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue SHAKE_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue SCREEN_EFFECTS;
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CAMERA_EFFECTS = b.comment("Tremor, zoom e foco da camera").define("cameraEffects", true);
        SHAKE_INTENSITY = b.defineInRange("shakeIntensity", 1.0, 0.0, 3.0);
        SCREEN_EFFECTS = b.comment("Escurecimento, nevoa, distorcao e clarao").define("screenEffects", true);
        SOUND_VOLUME = b.comment("Volume dos sons do mod").defineInRange("soundVolume", 1.0, 0.0, 1.0);
        SPEC = b.build();
    }

    private ClientConfig() {}
}
