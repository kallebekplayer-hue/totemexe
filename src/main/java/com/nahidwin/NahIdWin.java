package com.nahidwin;

import com.mojang.logging.LogUtils;
import com.nahidwin.config.ClientConfig;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.network.Net;
import com.nahidwin.registry.ModEntities;
import com.nahidwin.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(NahIdWin.MODID)
public class NahIdWin {
    public static final String MODID = "nahidwin";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NahIdWin(FMLJavaModLoadingContext context) {
        IEventBus modBus = context.getModEventBus();
        ModEntities.ENTITIES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        modBus.addListener(this::commonSetup);
        context.registerConfig(ModConfig.Type.COMMON, ServerConfig.SPEC);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(Net::register);
        LOGGER.info("[Nah I'd Win] O totem esta dormindo. Nao o provoque.");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
