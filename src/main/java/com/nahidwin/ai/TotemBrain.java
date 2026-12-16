package com.nahidwin.ai;

import com.nahidwin.combat.Ability;
import com.nahidwin.combat.CombatUtil;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.entity.Mood;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import com.nahidwin.registry.ModSounds;
import com.nahidwin.session.TotemSession;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** Decisoes do totem: humor, movimento, ataques automaticos e escolha de habilidades. */
public final class TotemBrain {

    public static void tick(TotemSession s) {
        ServerPlayer owner = s.owner();
        TotemEntity totem = s.totem();
        updateMood(s, owner, totem);
        move(s, owner, totem);
        if (s.age() % 5 == 0) counterImmediateDanger(s, owner);
        if (s.busy() || s.calmed()) return;

        List<LivingEntity> threats = s.threats();
        if (threats.isEmpty()) return;

        if (s.attackReady()) {
            LivingEntity target = threats.get(0);
            if (target.isAlive()) basicAttack(s, target);
            s.delayAttack(totem.getMood().attackInterval);
        }
        if (s.abilityReady()) {
            Ability choice = choose(s, owner, threats);
            if (choice != null) com.nahidwin.combat.AbilityExecutor.execute(s, choice);
            double mood = totem.getMood() == Mood.FURIOUS ? 2.0 : 1.0;
            s.delayAbility((int) (100 / (ServerConfig.ABILITY_FREQUENCY.get() * mood)));
        }
    }

    private static void updateMood(TotemSession s, ServerPlayer owner, TotemEntity totem) {
        Mood mood;
        if (s.calmed()) mood = Mood.CALM;
        else if (s.raging()) mood = Mood.FURIOUS;
        else if (owner.getHealth() < owner.getMaxHealth() * 0.35F && !s.threats().isEmpty()) mood = Mood.PROTECTIVE;
        else if (s.anger() >= 60) mood = Mood.ANGRY;
        else if (s.anger() >= 25) mood = Mood.ANNOYED;
        else if (!s.threats().isEmpty()) mood = Mood.CURIOUS;
        else mood = Mood.CALM;

        if (mood != totem.getMood()) {
            totem.setMood(mood);
            if (s.animExpired() || !s.holdingAnim()) totem.playAnim(idleAnim(mood));
            totem.setGlowingEyes(mood == Mood.FURIOUS || mood == Mood.ANGRY || mood == Mood.PROTECTIVE);
        } else if (s.animExpired()) {
            totem.playAnim(idleAnim(mood));
        }
        // Gesto provocativo ocasional.
        if (!s.busy() && s.age() % 300 == 150 && mood != Mood.PROTECTIVE) {
            totem.playAnim(TotemAnim.TAUNT);
            s.holdAnim(30);
            s.sound(ModSounds.TAUNT.get(), 0.9F + owner.getRandom().nextFloat() * 0.3F);
            s.say("taunt", 4);
        }
    }

    private static TotemAnim idleAnim(Mood mood) {
        return switch (mood) {
            case CALM -> TotemAnim.FLOAT;
            case CURIOUS -> TotemAnim.OBSERVE;
            case ANNOYED -> TotemAnim.ANNOYED;
            case ANGRY, FURIOUS -> TotemAnim.FURY;
            case PROTECTIVE -> TotemAnim.OBSERVE;
        };
    }

    private static void move(TotemSession s, ServerPlayer owner, TotemEntity totem) {
        LivingEntity focus = s.threats().isEmpty() ? null : s.threats().get(0);
        Mood mood = totem.getMood();
        double orbit = s.age() * (mood == Mood.CALM ? 0.035 : 0.07);
        Vec3 goal = owner.position().add(Math.cos(orbit) * 1.8, 1.5 + Math.sin(s.age() * 0.08) * 0.2, Math.sin(orbit) * 1.8);

        LivingEntity attacking = s.lunging();
        if (attacking != null) {
            Vec3 from = owner.position().subtract(attacking.position()).normalize();
            goal = attacking.position().add(from.scale(attacking.getBbWidth() * 0.5 + 0.8)).add(0, attacking.getBbHeight() * 0.6, 0);
        } else if (focus != null && mood == Mood.PROTECTIVE) {
            Vec3 dir = focus.position().subtract(owner.position()).normalize();
            goal = owner.position().add(dir.scale(1.6)).add(0, 1.2, 0);
        } else if (focus != null && (mood == Mood.ANGRY || mood == Mood.FURIOUS)) {
            // Persegue a ameaca, sem se afastar alem do alcance de deteccao.
            Vec3 dir = owner.position().subtract(focus.position()).normalize();
            goal = focus.position().add(dir.scale(3)).add(0, 2.0, 0);
        } else if (mood == Mood.ANNOYED) {
            goal = goal.add((owner.getRandom().nextDouble() - 0.5) * 0.6, 0, (owner.getRandom().nextDouble() - 0.5) * 0.6);
        }

        Vec3 pos = totem.position();
        double speed = attacking != null ? 0.55 : mood.speed;
        Vec3 next = pos.distanceToSqr(goal) > 32 * 32 ? goal : pos.add(goal.subtract(pos).scale(speed));
        totem.setPos(next);

        Vec3 lookAt = focus != null ? focus.getEyePosition() : owner.getEyePosition();
        Vec3 d = lookAt.subtract(next);
        totem.setYRot((float) (Mth.atan2(d.z, d.x) * (180 / Math.PI)) - 90);
    }

    /** Reacoes que nao podem esperar o proximo ataque: creeper prestes a explodir e flechas. */
    private static void counterImmediateDanger(TotemSession s, ServerPlayer owner) {
        if (s.calmed()) return;
        for (LivingEntity t : s.threats()) {
            if (t instanceof Creeper creeper && creeper.isAlive() && creeper.getSwellDir() > 0 && creeper.distanceToSqr(owner) < 49) {
                creeper.setSwellDir(-1);
                CombatUtil.knock(creeper, owner.position(), 1.8, 0.6);
                s.lunge(creeper, 8);
                s.say("creeper", 1);
            }
        }
        for (AbstractArrow arrow : owner.serverLevel().getEntitiesOfClass(AbstractArrow.class, owner.getBoundingBox().inflate(4))) {
            if (arrow.getOwner() instanceof LivingEntity shooter && ThreatScanner.isThreat(owner, shooter, s.provoked())
                    && arrow.getDeltaMovement().lengthSqr() > 0.2) {
                owner.serverLevel().sendParticles(ParticleTypes.CRIT, arrow.getX(), arrow.getY(), arrow.getZ(), 8, 0.1, 0.1, 0.1, 0.2);
                arrow.discard();
            }
        }
    }

    public static void basicAttack(TotemSession s, LivingEntity target) {
        ServerPlayer owner = s.owner();
        TotemEntity totem = s.totem();
        ThreatCategory category = ThreatCategory.of(target);
        s.lunge(target, 7);
        totem.playAnim(TotemAnim.ATTACK);
        s.holdAnim(10);
        s.sound(ModSounds.ATTACK.get(), 0.9F + owner.getRandom().nextFloat() * 0.3F);
        s.schedule(5, () -> {
            if (!target.isAlive() || Allies.isAlly(owner, target)) return;
            float damage = 7;
            switch (category) {
                case ZOMBIE -> {
                    damage = 11; // golpe sagrado contra mortos-vivos
                    CombatUtil.knock(target, owner.position(), 0.9, 0.4);
                }
                case SKELETON -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 2));
                case WITHER_SKELETON -> {
                    damage = 12;
                    owner.removeEffect(MobEffects.WITHER);
                }
                case CREEPER -> {
                    ((Creeper) target).setSwellDir(-1);
                    CombatUtil.knock(target, owner.position(), 1.6, 0.9);
                }
                case SPIDER -> {
                    target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                    target.setDeltaMovement(0, -0.6, 0);
                    target.hurtMarked = true;
                }
                case ILLAGER -> {
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100));
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                    damage = 9;
                }
                case ENDERMAN -> {
                    s.anchor(target, 100);
                    damage = 10;
                }
                case BOSS -> damage = 10; // limitado pela janela de dano em CombatUtil
                case OTHER -> {}
            }
            if (s.raging()) damage *= 1.4F;
            CombatUtil.damage(owner, totem, target, damage);
            owner.serverLevel().sendParticles(ParticleTypes.FLASH, target.getX(), target.getY(0.5), target.getZ(), 1, 0, 0, 0, 0);
            owner.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT, target.getX(), target.getY(0.5), target.getZ(), 20, 0.3, 0.4, 0.3, 0.3);
        });
    }

    private static Ability choose(TotemSession s, ServerPlayer owner, List<LivingEntity> threats) {
        boolean boss = threats.stream().anyMatch(CombatUtil::isBoss);
        boolean desperate = owner.getHealth() < owner.getMaxHealth() * 0.25F;
        if (ServerConfig.AUTO_CUTSCENE.get() && s.ready(Ability.EXECUTION) && s.canExecute()) return Ability.EXECUTION;
        if (s.ready(Ability.WRATH) && s.anger() >= 75) return Ability.WRATH;
        if (s.ready(Ability.DIVINE_JUDGMENT) && boss) return Ability.DIVINE_JUDGMENT;
        if (s.ready(Ability.SOUL_CRUSHER) && threats.size() >= 4) return Ability.SOUL_CRUSHER;
        if (s.ready(Ability.ETERNAL_GRASP) && (threats.size() >= 3 || desperate)) return Ability.ETERNAL_GRASP;
        if (s.ready(Ability.RUPTURE) && threats.size() >= 2) return Ability.RUPTURE;
        if (s.ready(Ability.DIVINE_JUDGMENT)) return Ability.DIVINE_JUDGMENT;
        return null;
    }

    private TotemBrain() {}
}
