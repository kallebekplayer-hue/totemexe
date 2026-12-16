package com.nahidwin.registry;

import com.nahidwin.NahIdWin;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, NahIdWin.MODID);

    public static final RegistryObject<SoundEvent> AWAKEN = register("awaken");
    public static final RegistryObject<SoundEvent> EYES = register("eyes");
    public static final RegistryObject<SoundEvent> SHOCKWAVE = register("shockwave");
    public static final RegistryObject<SoundEvent> CRUSH = register("crush");
    public static final RegistryObject<SoundEvent> JUDGMENT = register("judgment");
    public static final RegistryObject<SoundEvent> RUPTURE = register("rupture");
    public static final RegistryObject<SoundEvent> GRASP = register("grasp");
    public static final RegistryObject<SoundEvent> RAGE = register("rage");
    public static final RegistryObject<SoundEvent> FINAL_CHARGE = register("final_charge");
    public static final RegistryObject<SoundEvent> FINAL_BLAST = register("final_blast");
    public static final RegistryObject<SoundEvent> ATTACK = register("attack");
    public static final RegistryObject<SoundEvent> ANNOYED = register("annoyed");
    public static final RegistryObject<SoundEvent> VICTORY = register("victory");
    public static final RegistryObject<SoundEvent> TAUNT = register("taunt");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(NahIdWin.id(name)));
    }

    private ModSounds() {}
}
