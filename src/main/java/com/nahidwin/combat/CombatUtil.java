package com.nahidwin.combat;

import com.nahidwin.NahIdWin;
import com.nahidwin.ai.ThreatCategory;
import com.nahidwin.config.ServerConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class CombatUtil {
    public static final ResourceKey<DamageType> VERDICT =
            ResourceKey.create(Registries.DAMAGE_TYPE, NahIdWin.id("verdict"));
    private static final int BOSS_WINDOW = 100;

    /** Janela de dano por boss, compartilhada entre todos os totens. */
    private static final Map<UUID, float[]> BOSS_DAMAGE = new HashMap<>();

    public static boolean isBoss(LivingEntity e) {
        return ThreatCategory.of(e) == ThreatCategory.BOSS;
    }

    public static boolean damage(ServerPlayer owner, Entity totem, LivingEntity target, float base) {
        if (!target.isAlive()) return false;
        float amount = (float) (base * ServerConfig.DAMAGE_MULTIPLIER.get());
        if (isBoss(target)) amount = limitBossDamage(owner.serverLevel(), target, amount);
        return hurt(owner, totem, target, amount);
    }

    /** Golpe final da cutscene (nunca chamado em bosses). */
    public static boolean execute(ServerPlayer owner, Entity totem, LivingEntity target) {
        return hurt(owner, totem, target, Float.MAX_VALUE);
    }

    private static boolean hurt(ServerPlayer owner, Entity totem, LivingEntity target, float amount) {
        if (amount <= 0) return false;
        DamageSource source = new DamageSource(owner.serverLevel().registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(VERDICT), totem, owner);
        target.invulnerableTime = 0;
        return target.hurt(source, amount);
    }

    private static float limitBossDamage(ServerLevel level, LivingEntity boss, float amount) {
        long now = level.getServer().getTickCount();
        float[] window = BOSS_DAMAGE.computeIfAbsent(boss.getUUID(), k -> new float[] {now, 0});
        if (now - window[0] >= BOSS_WINDOW || now < window[0]) {
            window[0] = now;
            window[1] = 0;
        }
        float cap = (float) (boss.getMaxHealth() * ServerConfig.BOSS_MAX_PERCENT.get());
        float allowed = Math.max(0, Math.min(amount, cap - window[1]));
        window[1] += allowed;
        return allowed;
    }

    public static void clear() {
        BOSS_DAMAGE.clear();
    }

    /** Arremessa para longe do centro. Bosses ignoram controle de grupo. */
    public static void knock(LivingEntity target, Vec3 center, double strength, double lift) {
        if (isBoss(target)) return;
        Vec3 dir = target.position().subtract(center).multiply(1, 0, 1);
        if (dir.lengthSqr() < 1.0E-4) dir = new Vec3(1, 0, 0);
        dir = dir.normalize().scale(strength);
        target.setDeltaMovement(dir.x, lift, dir.z);
        target.hurtMarked = true;
    }

    public static void stun(LivingEntity target, int ticks) {
        if (isBoss(target)) return;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false));
        if (target instanceof Mob mob) mob.getNavigation().stop();
    }

    private CombatUtil() {}
}
