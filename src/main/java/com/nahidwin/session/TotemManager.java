package com.nahidwin.session;

import com.nahidwin.NahIdWin;
import com.nahidwin.combat.CombatUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NahIdWin.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TotemManager {
    private static final Map<UUID, TotemSession> SESSIONS = new HashMap<>();

    public static TotemSession get(ServerPlayer player) {
        return SESSIONS.get(player.getUUID());
    }

    public static TotemSession getOrCreate(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), id -> new TotemSession(player));
    }

    public static void remove(UUID id) {
        TotemSession s = SESSIONS.remove(id);
        if (s != null) s.dispose();
    }

    /** Prioridade mais baixa: se outro mod cancelar o totem, nao despertamos. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            getOrCreate(player).awaken();
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) return;
        // Copia das chaves: um golpe pode despertar outro totem durante a iteracao.
        for (UUID id : List.copyOf(SESSIONS.keySet())) {
            TotemSession s = SESSIONS.get(id);
            if (s == null) continue;
            try {
                if (!s.tick(event.getServer())) remove(id);
            } catch (RuntimeException e) {
                NahIdWin.LOGGER.error("Erro no totem; sessao encerrada para proteger o servidor", e);
                remove(id);
            }
        }
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TotemSession s = get(player);
            // /kill e o vazio continuam funcionando.
            if (s != null && s.isProtected() && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                event.setCanceled(true);
                player.clearFire();
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TotemSession s = get(player);
            if (s != null && s.totem() != null && s.owner() != null) {
                LivingEntity attacker = event.getSource().getEntity() instanceof LivingEntity l && l != player ? l : null;
                s.onOwnerHurt(event.getAmount(), attacker);
            }
        }
    }

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        for (TotemSession s : SESSIONS.values()) {
            if (s.isAnchored(event.getEntityLiving().getUUID())) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        remove(event.getEntity().getUUID());
    }

    /** Antes de salvar o mundo: solta qualquer alvo paralisado. */
    @SubscribeEvent
    public static void onStopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        SESSIONS.values().forEach(TotemSession::abortCutscene);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        SESSIONS.clear();
        CombatUtil.clear();
    }

    private TotemManager() {}
}
