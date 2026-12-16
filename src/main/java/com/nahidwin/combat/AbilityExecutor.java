package com.nahidwin.combat;

import com.nahidwin.config.ServerConfig;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import com.nahidwin.network.FxPacket;
import com.nahidwin.network.Net;
import com.nahidwin.registry.ModSounds;
import com.nahidwin.session.TotemSession;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Cada habilidade e uma linha do tempo agendada na sessao. */
public final class AbilityExecutor {

    public static int execute(TotemSession s, Ability ability) {
        ServerPlayer owner = s.owner();
        TotemEntity totem = s.totem();
        if (owner == null || totem == null || s.inCutscene()) return 0;
        if (ability == Ability.EXECUTION) {
            if (!s.startCutscene(null)) return 0;
            s.startCooldown(ability);
            owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(ability.translationKey())
                    .withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD), true);
            return 1;
        }
        s.refreshThreats();
        List<LivingEntity> targets = new ArrayList<>(s.threats());
        s.startCooldown(ability);
        s.holdAnim(30);
        totem.playAnim(ability == Ability.WRATH ? TotemAnim.FURY : TotemAnim.CAST);
        owner.displayClientMessage(net.minecraft.network.chat.Component.translatable(ability.translationKey())
                .withStyle(net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.BOLD), true);
        switch (ability) {
            case SOUL_CRUSHER -> soulCrusher(s, targets);
            case DIVINE_JUDGMENT -> divineJudgment(s, targets);
            case RUPTURE -> rupture(s);
            case ETERNAL_GRASP -> eternalGrasp(s, targets);
            case WRATH -> wrath(s);
            case EXECUTION -> {}
        }
        return targets.size();
    }

    /** Alvo ainda valido: vivo, no mesmo mundo e ainda nao virou aliado. */
    private static boolean valid(TotemSession s, LivingEntity t) {
        return t.isAlive() && s.owner() != null && t.level() == s.owner().level() && !com.nahidwin.ai.Allies.isAlly(s.owner(), t);
    }

    private static void hit(TotemSession s, LivingEntity t, float amount) {
        if (valid(s, t)) CombatUtil.damage(s.owner(), s.totem(), t, amount);
    }

    // ---------------------------------------------------------------- SOUL CRUSHER
    private static void soulCrusher(TotemSession s, List<LivingEntity> targets) {
        s.sound(ModSounds.CRUSH.get(), 1.0F);
        for (LivingEntity t : targets) {
            t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, false, false));
            VfxEntity.spawn(s.level(), VfxType.MARK, t.position(), t.getBbWidth() + 0.5F, 40);
            if (CombatUtil.isBoss(t)) continue;
            double height = t.getY() + 3.5;
            CombatUtil.stun(t, 40);
            for (int i = 1; i <= 30; i++) {
                s.schedule(i, () -> {
                    if (!valid(s, t)) return;
                    t.setDeltaMovement(0, Math.min(0.35, (height - t.getY()) * 0.25), 0);
                    t.fallDistance = 0;
                    t.hurtMarked = true;
                    s.level().sendParticles(ParticleTypes.SOUL, t.getX(), t.getY(), t.getZ(), 2, 0.3, 0.2, 0.3, 0.02);
                });
            }
        }
        s.schedule(32, () -> {
            Vec3 c = s.totem().position();
            VfxEntity.spawn(s.level(), VfxType.SHOCKRING, s.owner().position().add(0, 0.6, 0), 12, 16);
            s.level().sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 0.5, c.z, 1, 0, 0, 0, 0);
            s.sound(ModSounds.SHOCKWAVE.get(), 1.0F);
            s.shake(14, 1.2F);
            for (LivingEntity t : targets) {
                if (!valid(s, t)) continue;
                hit(s, t, 12);
                CombatUtil.knock(t, s.owner().position(), 2.0, 0.8);
            }
        });
    }

    // ---------------------------------------------------------------- DIVINE JUDGMENT
    private static void divineJudgment(TotemSession s, List<LivingEntity> targets) {
        LivingEntity primary = targets.stream().filter(CombatUtil::isBoss).findFirst()
                .orElseGet(() -> targets.stream()
                        .max(java.util.Comparator.comparingDouble(LivingEntity::getMaxHealth)).orElse(null));
        Vec3 aim;
        if (primary != null) {
            aim = primary.position();
        } else {
            HitResult look = s.owner().pick(20, 1.0F, false);
            aim = look.getLocation();
        }
        Vec3[] spot = {aim};
        float height = primary == null ? 3 : primary.getBbHeight() + 2;
        VfxEntity sigil = VfxEntity.spawn(s.level(), VfxType.SIGIL, aim.add(0, height, 0), 3.5F, 45);
        s.sound(ModSounds.JUDGMENT.get(), 1.0F);
        for (int i = 1; i < 30; i++) {
            s.schedule(i, () -> {
                if (primary != null && valid(s, primary)) {
                    spot[0] = primary.position();
                    sigil.setPos(spot[0].add(0, height, 0));
                }
            });
        }
        s.schedule(32, () -> {
            Vec3 p = spot[0];
            VfxEntity.spawn(s.level(), VfxType.BEAM, p, 2.5F, 18);
            VfxEntity.spawn(s.level(), VfxType.MARK, p, 4.0F, 100);
            lightning(s.level(), p);
            s.level().sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 0.5, p.z, 1, 0, 0, 0, 0);
            s.shake(20, 1.6F);
            s.flash(8);
            for (LivingEntity t : targets) {
                if (!valid(s, t) || t.distanceToSqr(p) > 36) continue;
                hit(s, t, t == primary ? 30 : 12);
                if (t != primary) CombatUtil.knock(t, p, 1.0, 0.5);
            }
        });
    }

    // ---------------------------------------------------------------- RUPTURE
    private static void rupture(TotemSession s) {
        Vec3 c = s.owner().position();
        double max = Math.min(14, ServerConfig.DETECTION_RADIUS.get());
        Set<UUID> hitOnce = new HashSet<>();
        int[] broken = {0};
        s.sound(ModSounds.RUPTURE.get(), 1.0F);
        s.shake(30, 1.0F);
        VfxEntity.spawn(s.level(), VfxType.SHOCKRING, c.add(0, 0.15, 0), (float) max, 28);
        VfxEntity.spawn(s.level(), VfxType.MARK, c, 5.0F, 140);
        for (int i = 1; i <= 28; i++) {
            double r = max * i / 28.0;
            boolean raiseBlocks = i % 3 == 0;
            s.schedule(i, () -> {
                ServerLevel level = s.level();
                int points = (int) (r * 5) + 8;
                for (int p = 0; p < points; p++) {
                    double a = Math.PI * 2 * p / points;
                    double x = c.x + Math.cos(a) * r, z = c.z + Math.sin(a) * r;
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, c.y + 0.2, z, 1, 0.1, 0.1, 0.1, 0.05);
                    for (int dy = 1; dy >= -1; dy--) {
                        BlockPos pos = BlockPos.containing(x, c.y + dy, z);
                        BlockState state = level.getBlockState(pos);
                        if (state.isAir()) continue;
                        if (p % 9 == 0 && raiseBlocks && state.isSolidRender(level, pos)) {
                            VfxEntity.spawn(level, VfxType.FLOATING_BLOCK, Vec3.atBottomCenterOf(pos.above()), 1, 30, state);
                        }
                        // So quebra do nivel dos pes para cima, para nao abrir buracos no chao.
                        if (dy >= 0 && broken[0] < ServerConfig.MAX_BLOCKS_PER_RUPTURE.get()
                                && BlockDamage.tryBreak(s.owner(), pos)) broken[0]++;
                    }
                }
                for (LivingEntity t : s.threats()) {
                    double d = t.position().distanceTo(c);
                    if (d <= r && valid(s, t) && hitOnce.add(t.getUUID())) {
                        hit(s, t, 10);
                        CombatUtil.knock(t, c, 1.1, 0.7);
                    }
                }
            });
        }
    }

    // ---------------------------------------------------------------- ETERNAL GRASP
    private static void eternalGrasp(TotemSession s, List<LivingEntity> targets) {
        s.sound(ModSounds.GRASP.get(), 1.0F);
        for (LivingEntity t : targets) {
            boolean boss = CombatUtil.isBoss(t);
            int duration = boss ? 30 : 80;
            Vec3 feet = t.position();
            for (int h = 0; h < 3; h++) {
                double a = Math.PI * 2 * h / 3;
                double r = t.getBbWidth() * 0.5 + 0.3;
                VfxEntity.spawn(s.level(), VfxType.HAND, feet.add(Math.cos(a) * r, 0, Math.sin(a) * r),
                        Math.max(0.8F, t.getBbHeight() * 0.55F), duration);
            }
            VfxEntity.spawn(s.level(), VfxType.MARK, feet, t.getBbWidth() + 0.8F, duration);
            if (boss) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 1, false, false));
            } else {
                CombatUtil.stun(t, duration);
                s.anchor(t, duration);
            }
            for (int i = 1; i <= duration; i++) {
                int tick = i;
                s.schedule(i, () -> {
                    if (!valid(s, t)) return;
                    if (!boss) {
                        Vec3 pull = feet.subtract(t.position()).scale(0.3);
                        t.setDeltaMovement(pull.x, Math.min(0, t.getDeltaMovement().y), pull.z);
                        t.hurtMarked = true;
                    }
                    if (tick % 20 == 0) hit(s, t, 4);
                });
            }
        }
    }

    // ---------------------------------------------------------------- WRATH OF THE FALLEN
    private static void wrath(TotemSession s) {
        int ticks = ServerConfig.RAGE_SECONDS.get() * 20;
        s.enrage(ticks);
        s.sound(ModSounds.RAGE.get(), 1.0F);
        s.totem().setGlowingEyes(true);
        s.owner().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, 1, false, true));
        s.fx(FxPacket.screen(FxPacket.Kind.DISTORT, ticks, 1.0F, -1));
        s.shake(20, 1.0F);
        Vec3 p = s.totem().position();
        VfxEntity.spawn(s.level(), VfxType.SHOCKRING, p, 6, 14);
        s.level().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.5, p.z, 80, 0.4, 0.6, 0.4, 0.2);
    }

    private static void lightning(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(pos.x, level.isLoaded(BlockPos.containing(pos)) ? pos.y : level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) pos.x, (int) pos.z), pos.z);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private AbilityExecutor() {}
}
