package com.nahidwin.ai;

import com.nahidwin.config.ServerConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.common.Tags;

/** A ordem das verificacoes importa: boss primeiro, Wither Skeleton antes de esqueleto. */
public enum ThreatCategory {
    BOSS, ZOMBIE, SKELETON, WITHER_SKELETON, CREEPER, SPIDER, ILLAGER, ENDERMAN, OTHER;

    public static ThreatCategory of(LivingEntity e) {
        if (isBoss(e)) return BOSS;
        if (e instanceof WitherSkeleton) return WITHER_SKELETON;
        if (e instanceof AbstractSkeleton) return SKELETON;
        if (e instanceof Zombie) return ZOMBIE;
        if (e instanceof Creeper) return CREEPER;
        if (e instanceof Spider) return SPIDER;
        if (e instanceof AbstractIllager || e instanceof Ravager) return ILLAGER;
        if (e instanceof EnderMan) return ENDERMAN;
        return OTHER;
    }

    private static boolean isBoss(LivingEntity e) {
        if (e instanceof EnderDragon || e instanceof WitherBoss) return true;
        if (e.getType().is(Tags.EntityTypes.BOSSES)) return true;
        if (ServerConfig.EXTRA_BOSSES.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString())) return true;
        return e instanceof net.minecraft.world.entity.monster.Enemy
                && e.getMaxHealth() >= ServerConfig.BOSS_HEALTH_THRESHOLD.get();
    }
}
