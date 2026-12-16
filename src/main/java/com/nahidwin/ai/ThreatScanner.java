package com.nahidwin.ai;

import com.nahidwin.config.ServerConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;

public final class ThreatScanner {
    /**
     * @param provoked entidades que feriram o dono (UUID -> expiracao), viram ameaca mesmo se neutras
     */
    public static List<LivingEntity> scan(ServerPlayer owner, Map<UUID, Long> provoked) {
        double radius = ServerConfig.DETECTION_RADIUS.get();
        List<LivingEntity> found = new ArrayList<>(owner.serverLevel().getEntitiesOfClass(LivingEntity.class,
                owner.getBoundingBox().inflate(radius),
                e -> e.distanceToSqr(owner) <= radius * radius && isThreat(owner, e, provoked)));
        found.sort(Comparator.<LivingEntity>comparingInt(e -> priority(owner, e, provoked))
                .thenComparingDouble(e -> e.distanceToSqr(owner)));
        int max = ServerConfig.MAX_TARGETS.get();
        return found.size() > max ? new ArrayList<>(found.subList(0, max)) : found;
    }

    public static boolean isThreat(ServerPlayer owner, LivingEntity e, Map<UUID, Long> provoked) {
        if (!e.isAlive() || e.isInvulnerable() || Allies.isAlly(owner, e)) return false;
        if (provoked.containsKey(e.getUUID())) return true;
        if (ServerConfig.IGNORED.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString())) return false;
        boolean aimsAtOwner = e instanceof Mob mob && mob.getTarget() == owner;
        if (aimsAtOwner) return true;
        // Neutros (endermen, piglins zumbis...) so contam se estiverem hostis ao dono.
        if (e instanceof NeutralMob neutral) return neutral.isAngryAt(owner);
        return e instanceof Enemy;
    }

    private static int priority(ServerPlayer owner, LivingEntity e, Map<UUID, Long> provoked) {
        if (provoked.containsKey(e.getUUID())) return 0;
        ThreatCategory c = ThreatCategory.of(e);
        if (c == ThreatCategory.CREEPER && e.distanceToSqr(owner) < 36) return 0;
        if (c == ThreatCategory.BOSS) return 1;
        if (e instanceof Mob mob && mob.getTarget() == owner) return 2;
        return c == ThreatCategory.ILLAGER || c == ThreatCategory.WITHER_SKELETON ? 3 : 4;
    }

    private ThreatScanner() {}
}
