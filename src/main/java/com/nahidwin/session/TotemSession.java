package com.nahidwin.session;

import com.nahidwin.ai.ThreatScanner;
import com.nahidwin.ai.TotemBrain;
import com.nahidwin.combat.Ability;
import com.nahidwin.combat.CombatUtil;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import com.nahidwin.network.FxPacket;
import com.nahidwin.network.Net;
import com.nahidwin.registry.ModEntities;
import com.nahidwin.registry.ModSounds;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Estado de um totem desperto, um por jogador. So existe no servidor e nao e salvo. */
public class TotemSession {
    private record Task(long due, Runnable action) {}

    private final UUID ownerId;
    private ServerPlayer owner;
    private TotemEntity totem;
    private ServerLevel level;

    private int age;
    private int remaining;
    private int awakening;
    private int protection;
    private int rage;
    private int calm;
    private int busy;
    private int returning;
    private int animHold;
    private int nextAttack;
    private int nextAbility;
    private int lungeTicks;
    private float anger;
    private LivingEntity lungeTarget;
    private Cutscene cutscene;

    private List<Task> tasks = new ArrayList<>();
    private List<LivingEntity> threats = new ArrayList<>();
    private final Map<UUID, Long> provoked = new HashMap<>();
    private final Map<UUID, Long> anchored = new HashMap<>();
    private final EnumMap<Ability, Integer> readyAt = new EnumMap<>(Ability.class);

    TotemSession(ServerPlayer owner) {
        this.ownerId = owner.getUUID();
        this.owner = owner;
        this.level = owner.serverLevel();
        this.remaining = ServerConfig.COMPANION_SECONDS.get() * 20;
        spawnTotem();
    }

    private void spawnTotem() {
        Vec3 look = owner.getLookAngle().multiply(1, 0, 1);
        if (look.lengthSqr() < 1.0E-4) look = new Vec3(0, 0, 1);
        totem = new TotemEntity(ModEntities.TOTEM.get(), level);
        totem.setPos(owner.position().add(look.normalize().scale(2.2)).add(0, 0.9, 0));
        totem.setYRot(owner.getYRot() + 180);
        level.addFreshEntity(totem);
    }

    // ---------------------------------------------------------------- despertar
    public void awaken() {
        abortCutscene();
        tasks.clear();
        returning = 0;
        calm = 0;
        remaining = ServerConfig.COMPANION_SECONDS.get() * 20;
        int d = ServerConfig.AWAKEN_TICKS.get();
        awakening = d;
        setBusy(d);
        protect(d + ServerConfig.PROTECTION_AFTER_TICKS.get());

        totem.setHidden(false);
        totem.setGlowingEyes(false);
        Vec3 look = owner.getLookAngle().multiply(1, 0, 1).normalize();
        totem.setPos(owner.position().add(look.scale(2.2)).add(0, 0.9, 0));
        totem.setYRot(owner.getYRot() + 180);
        totem.playAnim(TotemAnim.AWAKEN);
        holdAnim(d);

        fx(FxPacket.screen(FxPacket.Kind.DARKEN, d + 20, 1.0F, -1));
        fx(FxPacket.screen(FxPacket.Kind.AWAKEN, d, 1.0F, totem.getId()));
        sound(ModSounds.AWAKEN.get(), 1.0F);
        VfxEntity.spawn(level, VfxType.MARK, owner.position(), 3.0F, d + 60);

        refreshThreats();
        // Pausa cinematografica: as ameacas congelam.
        for (LivingEntity t : threats) CombatUtil.stun(t, d);

        schedule((int) (d * 0.4), () -> {
            totem.setGlowingEyes(true);
            sound(ModSounds.EYES.get(), 1.0F);
        });
        schedule((int) (d * 0.75), () -> {
            sound(ModSounds.SHOCKWAVE.get(), 0.8F);
            shake(20, 1.5F);
            title("title.nahidwin.awaken", 45);
            VfxEntity.spawn(level, VfxType.SHOCKRING, owner.position().add(0, 0.8, 0), 14, 22);
            level.sendParticles(ParticleTypes.END_ROD, totem.getX(), totem.getY() + 0.6, totem.getZ(), 120, 0.2, 0.2, 0.2, 0.45);
            refreshThreats();
            for (LivingEntity t : threats) {
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 100, 0, false, false));
                CombatUtil.knock(t, owner.position(), 0.9, 0.35);
            }
        });
        schedule(d, () -> {
            totem.playAnim(TotemAnim.FLOAT);
            anger = Math.max(anger, 40);
            nextAbility = age + 15;
            say("vengeance", 3);
        });
    }

    // ---------------------------------------------------------------- tick
    /** @return false quando a sessao terminou e deve ser removida */
    boolean tick(MinecraftServer server) {
        owner = server.getPlayerList().getPlayer(ownerId);
        if (owner == null || !owner.isAlive() || owner.isSpectator()) return false;
        age++;

        if (owner.serverLevel() != level || totem == null || totem.isRemoved()) {
            abortCutscene();
            if (totem != null) totem.discard();
            tasks.clear();
            threats.clear();
            anchored.clear();
            busy = awakening = 0;
            level = owner.serverLevel();
            spawnTotem();
        }

        if (protection > 0) protection--;
        if (calm > 0) calm--;
        if (busy > 0) busy--;
        if (awakening > 0) awakening--;
        if (animHold > 0) animHold--;
        if (lungeTicks > 0 && --lungeTicks == 0) lungeTarget = null;
        if (rage > 0 && --rage == 0) {
            totem.setGlowingEyes(false);
            anger = 20;
        }
        anger = Math.max(0, anger - 0.08F);
        long now = age;
        provoked.values().removeIf(t -> t < now);
        anchored.values().removeIf(t -> t < now);

        if (cutscene != null) {
            if (!cutscene.tick()) {
                cutscene = null;
                busy = 0;
                delayAbility(100);
                if (ServerConfig.VANISH_AFTER_CUTSCENE.get()) beginReturn();
            }
            return true;
        }

        if (returning > 0) return tickReturn();

        if (age % 10 == 0) {
            boolean hadThreats = !threats.isEmpty();
            refreshThreats();
            if (hadThreats && threats.isEmpty() && !busy()) victory();
        }

        runTasks();
        if (awakening == 0 && !totem.isHidden()) TotemBrain.tick(this);

        if (rage == 0 && !busy() && --remaining <= 0) beginReturn();
        return true;
    }

    private void runTasks() {
        if (tasks.isEmpty()) return;
        List<Task> due = new ArrayList<>();
        tasks.removeIf(t -> {
            if (t.due > age) return false;
            due.add(t);
            return true;
        });
        for (Task t : due) t.action.run();
    }

    private void victory() {
        totem.playAnim(TotemAnim.VICTORY);
        holdAnim(40);
        sound(ModSounds.VICTORY.get(), 1.0F);
        say("victory", 4);
        anger = 0;
    }

    public void beginReturn() {
        if (returning > 0) return;
        abortCutscene();
        returning = 30;
        tasks.clear();
        busy = 30;
        totem.setHidden(false);
        totem.setGlowingEyes(false);
        totem.playAnim(TotemAnim.RETURN);
        say("goodbye", 2);
    }

    private boolean tickReturn() {
        Vec3 goal = owner.position().add(0, 1.0, 0);
        totem.setPos(totem.position().add(goal.subtract(totem.position()).scale(0.15)));
        if (--returning > 0) return true;
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, goal.x, goal.y, goal.z, 30, 0.2, 0.3, 0.2, 0.2);
        return false;
    }

    void dispose() {
        abortCutscene();
        if (totem != null) totem.discard();
        tasks.clear();
        if (owner != null && !owner.hasDisconnected()) fx(FxPacket.screen(FxPacket.Kind.RESET, 0, 0, -1));
    }

    // ---------------------------------------------------------------- reacoes
    public void onOwnerHurt(float amount, LivingEntity attacker) {
        anger = Math.min(100, anger + 6 + amount * 5);
        if (attacker != null && !com.nahidwin.ai.Allies.isAlly(owner, attacker)) provoked.put(attacker.getUUID(), (long) age + 400);
        if (!busy() && animHold == 0) {
            totem.playAnim(TotemAnim.ANNOYED);
            holdAnim(20);
            sound(ModSounds.ANNOYED.get(), 1.0F);
        }
    }

    // ---------------------------------------------------------------- comandos
    public void enrage(int ticks) {
        rage = ticks;
        calm = 0;
        anger = 100;
    }

    public void calmDown() {
        abortCutscene();
        calm = 600;
        rage = 0;
        anger = 0;
        tasks.clear();
        busy = awakening = 0;
        lungeTarget = null;
        anchored.clear();
        provoked.clear();
        totem.setHidden(false);
        totem.setGlowingEyes(false);
        totem.playAnim(TotemAnim.FLOAT);
        fx(FxPacket.screen(FxPacket.Kind.RESET, 0, 0, -1));
    }

    // ---------------------------------------------------------------- cutscene
    /** @param finisher null sorteia um dos finais ligados @return false se nao ha alvo valido */
    public boolean startCutscene(Cutscene.Finisher finisher) {
        if (cutscene != null || returning > 0 || awakening > 0 || totem.isHidden()) return false;
        refreshThreats();
        LivingEntity target = Cutscene.pickTarget(this);
        if (target == null) return false;
        if (finisher == null) {
            finisher = Cutscene.randomFinisher(owner, target);
        }
        tasks.clear();
        lungeTarget = null;
        cutscene = new Cutscene(this, target, finisher);
        return true;
    }

    public boolean canExecute() { return Cutscene.pickTarget(this) != null; }
    public boolean inCutscene() { return cutscene != null; }

    public void abortCutscene() {
        if (cutscene == null) return;
        cutscene.end();
        cutscene = null;
        busy = 0;
    }

    // ---------------------------------------------------------------- utilidades
    public void schedule(int delay, Runnable action) { tasks.add(new Task((long) age + Math.max(1, delay), action)); }
    public void refreshThreats() { threats = ThreatScanner.scan(owner, provoked); }
    public void fx(FxPacket packet) { Net.send(owner, packet); }
    public void sound(SoundEvent sound, float pitch) { Net.sound(level, totem.position(), sound, pitch); }
    public void shake(int ticks, float power) { Net.sendNearby(level, owner.position(), 32, FxPacket.screen(FxPacket.Kind.SHAKE, ticks, power, -1)); }
    public void flash(int ticks) { Net.sendNearby(level, owner.position(), 32, FxPacket.screen(FxPacket.Kind.FLASH, ticks, 1.0F, -1)); }
    public void title(String key, int ticks) { fx(new FxPacket(FxPacket.Kind.TITLE, ticks, 1.0F, -1, 0, 0, 0, key)); }

    /** Fala do totem: chat.nahidwin.<grupo>.<0..variants-1> */
    public void say(String group, int variants) {
        int i = owner.getRandom().nextInt(variants);
        owner.sendSystemMessage(Component.literal("<Totem> ").withStyle(ChatFormatting.GOLD)
                .append(Component.translatable("chat.nahidwin." + group + "." + i).withStyle(ChatFormatting.YELLOW)));
    }

    public void startCooldown(Ability a) { readyAt.put(a, age + (int) (a.cooldownTicks() / (raging() ? 2.0 : 1.0))); }
    public boolean ready(Ability a) { return age >= readyAt.getOrDefault(a, 0); }
    public int cooldownLeft(Ability a) { return Math.max(0, readyAt.getOrDefault(a, 0) - age) / 20; }
    public boolean attackReady() { return age >= nextAttack; }
    public void delayAttack(int ticks) { nextAttack = age + ticks; }
    public boolean abilityReady() { return age >= nextAbility; }
    public void delayAbility(int ticks) { nextAbility = age + ticks; }
    public void setBusy(int ticks) { busy = Math.max(busy, ticks); }
    public boolean busy() { return busy > 0; }
    public void protect(int ticks) { protection = Math.max(protection, ticks); }
    public boolean isProtected() { return protection > 0; }
    public void holdAnim(int ticks) { animHold = ticks; }
    public boolean holdingAnim() { return animHold > 0; }
    public boolean animExpired() { return animHold == 0 && age % 40 == 0; }
    public void lunge(LivingEntity target, int ticks) { lungeTarget = target; lungeTicks = ticks; }
    public LivingEntity lunging() { return lungeTarget != null && lungeTarget.isAlive() ? lungeTarget : null; }
    public void anchor(LivingEntity e, int ticks) { anchored.put(e.getUUID(), (long) age + ticks); }
    public boolean isAnchored(UUID id) { return anchored.containsKey(id); }

    public int age() { return age; }
    public float anger() { return anger; }
    public boolean raging() { return rage > 0; }
    public boolean calmed() { return calm > 0; }
    public int remainingSeconds() { return remaining / 20; }
    public ServerPlayer owner() { return owner; }
    public TotemEntity totem() { return totem; }
    public ServerLevel level() { return level; }
    public List<LivingEntity> threats() { return threats; }
    public Map<UUID, Long> provoked() { return provoked; }
}
