package com.nahidwin.client;

import com.nahidwin.NahIdWin;
import com.nahidwin.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NahIdWin.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TOTEM.get(), TotemRenderer::new);
        event.registerEntityRenderer(ModEntities.VFX.get(), VfxRenderer::new);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(VfxRenderer.HAND_LAYER, VfxRenderer::createHandLayer);
    }

    @SubscribeEvent
    public static void overlays(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(NahIdWin.id("cinematic"), ClientFx::renderOverlay);
    }

    private ClientSetup() {}
}
