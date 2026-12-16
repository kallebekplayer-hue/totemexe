package com.nahidwin.registry;

import com.nahidwin.NahIdWin;
import com.nahidwin.entity.TotemEntity;
import com.nahidwin.entity.VfxEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NahIdWin.MODID);

    public static final RegistryObject<EntityType<TotemEntity>> TOTEM = ENTITIES.register("totem",
            () -> EntityType.Builder.<TotemEntity>of(TotemEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.2F).noSave().noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(1).build("nahidwin:totem"));

    public static final RegistryObject<EntityType<VfxEntity>> VFX = ENTITIES.register("vfx",
            () -> EntityType.Builder.<VfxEntity>of(VfxEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).noSave().noSummon().fireImmune()
                    .clientTrackingRange(8).updateInterval(1).build("nahidwin:vfx"));

    private ModEntities() {}
}
