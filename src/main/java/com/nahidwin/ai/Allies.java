package com.nahidwin.ai;

import com.nahidwin.config.ServerConfig;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

public final class Allies {
    /** Unica porta de entrada: nada recebe dano do totem se isto retornar true. */
    public static boolean isAlly(ServerPlayer owner, LivingEntity e) {
        if (e == owner || e instanceof ArmorStand) return true;
        if (owner.isAlliedTo(e)) return true;
        if (e instanceof OwnableEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) return true;
        if (e.hasPassenger(owner) || owner.hasPassenger(e)) return true;
        List<? extends String> list = ServerConfig.ALLIES.get();
        if (e instanceof Player player) {
            return player.isCreative() || player.isSpectator()
                    || ServerConfig.PROTECT_PLAYERS.get()
                    || !owner.canHarmPlayer(player)
                    || list.contains(player.getGameProfile().getName());
        }
        // Pets de outros jogadores protegidos tambem sao poupados.
        if (ServerConfig.PROTECT_PLAYERS.get() && e instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return true;
        return list.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString());
    }

    private Allies() {}
}
