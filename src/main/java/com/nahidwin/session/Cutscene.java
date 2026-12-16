package com.nahidwin.session;

import com.nahidwin.NahIdWin;
import com.nahidwin.ai.Allies;
import com.nahidwin.ai.ThreatScanner;
import com.nahidwin.combat.BlockDamage;
import com.nahidwin.combat.CombatUtil;
import com.nahidwin.combat.Gore;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import com.nahidwin.network.FxPacket;
import com.nahidwin.network.Net;
import com.nahidwin.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Execucao cinematografica. Abertura (encara, brinca, olha o alvo, acena), o totem vira um golem gigante,
 * um dos seis finais (ver {@link Finishers}) e a despedida. Roda no servidor, um tick por vez.
 * A camera e uma entidade invisivel ({@link CamRig}) que o cliente adota como ponto de vista.
 */
@Mod.EventBusSubscriber(modid = NahIdWin.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Cutscene {

    public enum Finisher {
        SMASH, CLAP, SLICE, THROW, HEAD, RAILGUN;

        public static Finisher byName(String name) {
            for (Finisher f : values()) if (f.name().equalsIgnoreCase(name)) return f;
            return null;
        }
    }

    interface Scene {
        void tick(int k);
    }

    static final float GS = 7.0F;      // escala do golem gigante (1 = 2 blocos de altura)
    static final double GD = 4.4;      // distancia do golem ao alvo
    static final int PLAY = 20, LOOK = 52, BACK = 70, NOD = 80, GROW = 92, FINISH = 138;

    private static final String TAG = "nahidwin_frozen";
    private static final Set<UUID> FROZEN = new HashSet<>();
    private static LivingEntity executing;

    final TotemSession s;
    final ServerPlayer owner;
    final ServerLevel level;
    final TotemEntity totem;
    final LivingEntity target;
    final Finisher finisher;
    final Vec3 feet;      // onde o alvo foi paralisado
    final Vec3 dir;       // jogador -> alvo, na horizontal
    final Vec3 spot;      // lugar do totem diante do jogador
    final float height, width;

    Vec3 gf, gl;          // frente e esquerda do golem
    Vec3 goal, look;
    double speed = 0.2;
    double scale = TotemEntity.BASE_SCALE;
    Vec3 holdFeet;        // onde o alvo fica preso
    float holdYaw, holdPitch;
    CamRig cam;
    Scene scene;
    int t;
    boolean killed, ended;
    private int outro = -1;
    private int broken;

    Cutscene(TotemSession s, LivingEntity target, Finisher finisher) {
        this.s = s;
        this.owner = s.owner();
        this.level = s.level();
        this.totem = s.totem();
        this.target = target;
        this.finisher = finisher;
        this.feet = target.position();
        this.height = target.getBbHeight();
        this.width = target.getBbWidth();
        Vec3 flat = feet.subtract(owner.position()).multiply(1, 0, 1);
        if (flat.lengthSqr() < 1.0E-4) flat = owner.getLookAngle().multiply(1, 0, 1).add(0, 0, 1.0E-3);
        this.dir = flat.normalize();
        double front = Mth.clamp(flat.length() * 0.55, 1.6, 2.8);
        this.spot = owner.getEyePosition().add(dir.scale(front)).add(0, -0.75, 0);
        this.holdFeet = feet;
        this.holdYaw = yawOf(dir.scale(-1));
        groundFrame();
        start();
    }

    /** Frame padrao: o golem fica atras do alvo, de frente para o jogador. */
    void groundFrame() {
        gf = dir.scale(-1);
        gl = new Vec3(gf.z, 0, -gf.x);
    }

    Vec3 groundSpot() { return feet.add(dir.scale(GD)); }

    // ---------------------------------------------------------------- escolha do alvo e do final
    /** Pode ser executado? Nunca jogadores, aliados nem bosses. */
    public static boolean eligible(ServerPlayer owner, LivingEntity e) {
        return e.isAlive() && !(e instanceof Player) && !e.isInvulnerable() && !Allies.isAlly(owner, e)
                && !CombatUtil.isBoss(e) && !FROZEN.contains(e.getUUID());
    }

    /** O mob na mira do jogador; sem mira, a ameaca mais proxima visivel. */
    static LivingEntity pickTarget(TotemSession s) {
        ServerPlayer owner = s.owner();
        Vec3 eye = owner.getEyePosition();
        Vec3 end = eye.add(owner.getLookAngle().scale(20));
        LivingEntity aimed = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity e : owner.serverLevel().getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(20))) {
            if (e == owner || !eligible(owner, e) || !owner.hasLineOfSight(e)) continue;
            var hit = e.getBoundingBox().inflate(0.3).clip(eye, end);
            if (hit.isPresent() && hit.get().distanceToSqr(eye) < best) {
                best = hit.get().distanceToSqr(eye);
                aimed = e;
            }
        }
        if (aimed != null) return aimed;
        LivingEntity nearest = null;
        for (LivingEntity e : ThreatScanner.scan(owner, s.provoked())) {
            if (eligible(owner, e) && owner.hasLineOfSight(e)
                    && (nearest == null || e.distanceToSqr(owner) < nearest.distanceToSqr(owner))) nearest = e;
        }
        return nearest;
    }

    /** Sorteia entre os finais ligados na config. O railgun so entra no sorteio automatico se a config deixar. */
    static Finisher randomFinisher(ServerPlayer owner, LivingEntity target) {
        List<Finisher> pool = new ArrayList<>();
        for (Finisher f : Finisher.values()) {
            boolean off = false;
            for (String name : ServerConfig.DISABLED_FINISHERS.get()) if (f.name().equalsIgnoreCase(name)) off = true;
            if (off) continue;
            if (f == Finisher.RAILGUN && (!ServerConfig.AUTO_RAILGUN.get() || !owner.serverLevel().canSeeSky(target.blockPosition()))) continue;
            pool.add(f);
        }
        if (pool.isEmpty()) pool.add(Finisher.SMASH);
        return pool.get(owner.getRandom().nextInt(pool.size()));
    }

    // ---------------------------------------------------------------- inicio
    private void start() {
        FROZEN.add(target.getUUID());
        target.stopRiding();
        target.ejectPassengers();
        target.removeEffect(MobEffects.GLOWING);
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("noGravity", target.isNoGravity());
        if (target instanceof Mob mob) {
            tag.putBoolean("noAi", mob.isNoAi());
            mob.setTarget(null);
            mob.getNavigation().stop();
            mob.setNoAi(true);
        }
        target.getPersistentData().put(TAG, tag);
        target.setNoGravity(true);
        for (LivingEntity other : s.threats()) {
            if (other != target) CombatUtil.stun(other, 600);
        }
        s.protect(1400);
        s.anchor(target, 1400);
        totem.setHidden(false);
        totem.setGlowingEyes(false);
        totem.playAnim(TotemAnim.STARE);
        goal = spot;
        look = owner.getEyePosition();
        cam = new CamRig(level, owner.getEyePosition(), spot);
        s.fx(FxPacket.screen(FxPacket.Kind.CAMERA, 0, 0, cam.id()));
        fx(FxPacket.screen(FxPacket.Kind.DARKEN, 300, 0.35F, -1));
        sound(ModSounds.EYES.get(), 1.0F);
        VfxEntity.spawn(level, VfxType.MARK, feet, width + 1.0F, 120);
        scene = Finishers.create(finisher, this);
    }

    /** @return false quando a cena acabou */
    boolean tick() {
        t++;
        if (!killed && outro < 0 && (!target.isAlive() || target.isRemoved() || target.level() != level)) {
            release();
            startOutro();
        }
        moveTotem();
        if (outro >= 0) {
            tickOutro();
        } else {
            if (target instanceof net.minecraft.world.entity.monster.Creeper creeper) creeper.setSwellDir(-1);
            if (t < GROW) intro();
            else if (t < FINISH) grow(t - GROW);
            else scene.tick(t - FINISH);
            if (!killed && outro < 0) hold();
        }
        return !ended;
    }

    private void intro() {
        Vec3 eye = owner.getEyePosition();
        Vec3 aim = t >= LOOK && t < BACK ? target.getEyePosition() : totem.position().add(0, 0.3, 0);
        cam.ease(eye, aim, 0.25);
        if (t == PLAY) {
            totem.playAnim(TotemAnim.PLAY);
            sound(ModSounds.TAUNT.get(), 1.3F);
            s.say("cutscene_play", 3);
        }
        if (t > PLAY && t < LOOK) {
            double a = (t - PLAY) * 0.32;
            Vec3 side = new Vec3(-dir.z, 0, dir.x);
            goal = spot.add(side.scale(Math.sin(a) * 1.1)).add(0, Math.abs(Math.sin(a * 2)) * 0.35, 0);
            if (t % 8 == 0) particles(ParticleTypes.TOTEM_OF_UNDYING, totem.position().add(0, 0.6, 0), 8, 0.2, 0.15);
        }
        if (t == LOOK) {
            goal = spot;
            totem.playAnim(TotemAnim.LOOK);
            look = target.getEyePosition();
            sound(ModSounds.ANNOYED.get(), 0.8F);
        }
        if (t == BACK) {
            totem.playAnim(TotemAnim.STARE);
            look = owner.getEyePosition();
        }
        if (t == NOD) {
            totem.playAnim(TotemAnim.NOD);
            totem.setGlowingEyes(true);
            sound(ModSounds.EYES.get(), 0.8F);
            s.say("cutscene_nod", 3);
        }
    }

    // ---------------------------------------------------------------- transformacao
    private void grow(int k) {
        Vec3 g = groundSpot();
        int span = FINISH - GROW;
        if (k == 0) {
            totem.setGiant(true);
            totem.setGlowingEyes(true);
            totem.playAnim(TotemAnim.GIANT);
            totem.setHeadPitch(0.2F);
            sound(ModSounds.RAGE.get(), 0.55F);
            sound(ModSounds.FINAL_CHARGE.get(), 0.7F);
            sound(vanilla("entity.ender_dragon.growl"), 0.6F);
            s.flash(10);
            s.shake(span + 10, 1.8F);
            VfxEntity.spawn(level, VfxType.SHOCKRING, g.add(0, 0.2, 0), 20, 34);
            VfxEntity.spawn(level, VfxType.SIGIL, g.add(0, 0.1, 0), 7, 50);
            s.say("cutscene_grow", 3);
        }
        double p = Mth.clamp(k / (span - 6.0), 0, 1);
        double ease = p * p * (3 - 2 * p);
        scale = Mth.lerp(ease, TotemEntity.BASE_SCALE, GS);
        totem.setGolemScale((float) scale);
        double m = Mth.clamp(k / 22.0, 0, 1);
        m = m * m * (3 - 2 * m);
        Vec3 flat = spot.add(g.subtract(spot).scale(m));
        Vec3 pos = new Vec3(flat.x, Mth.lerp(m, spot.y, g.y + scale), flat.z);
        goal = pos;
        speed = 1.0;
        look = pos.add(gf.scale(10));
        totem.setJaw(k < 10 ? 0.0F : 0.6F + 0.3F * Mth.sin(k * 0.7F));
        rest();
        // particulas: aneis de luz subindo e terra levantada
        double r = 1 + scale * 0.9;
        for (int i = 0; i < 3; i++) {
            double a = k * 0.5 + i * Math.PI * 2 / 3;
            particles(ParticleTypes.END_ROD, g.add(Math.cos(a) * r, (k % 12) * 0.35, Math.sin(a) * r), 2, 0.05, 0.02);
        }
        crumble(g, 6, r);
        // camera: recua para enquadrar o golem crescendo
        Vec3 wide = g.add(gf.scale(GD + 9.5)).add(gl.scale(4)).add(0, 3.5, 0);
        cam.ease(wide, g.add(0, scale * 0.9, 0), 0.1);
        if (k == span - 1) {
            totem.setJaw(0);
            sound(ModSounds.SHOCKWAVE.get(), 0.6F);
            s.shake(20, 2.5F);
        }
    }

    /** Punhos relaxados ao lado do corpo. */
    void rest() {
        fists(gw(5.2, 2.5, 1.5), gw(-5.2, 2.5, 1.5), TotemEntity.hand(TotemEntity.HAND_FIST, TotemEntity.PALM_FWD),
                TotemEntity.hand(TotemEntity.HAND_FIST, TotemEntity.PALM_FWD));
    }

    // ---------------------------------------------------------------- despedida
    void startOutro() {
        outro = 0;
        goal = owner.getEyePosition().add(owner.getLookAngle().multiply(1, 0, 1).normalize().scale(2.2)).add(0, -0.75, 0);
        speed = 0.18;
        look = owner.getEyePosition();
        totem.setJaw(0);
        totem.setLean(0);
        totem.setHeadPitch(0);
        totem.playAnim(TotemAnim.FLOAT);
    }

    private void tickOutro() {
        outro++;
        look = owner.getEyePosition();
        if (totem.isGiant()) {
            scale = Math.max(TotemEntity.BASE_SCALE, scale - (GS - TotemEntity.BASE_SCALE) / 24.0);
            totem.setGolemScale((float) scale);
            rest();
            if (scale <= TotemEntity.BASE_SCALE * 1.3) {
                totem.setGiant(false);
                totem.playAnim(TotemAnim.FLOAT);
                particles(ParticleTypes.TOTEM_OF_UNDYING, totem.position(), 25, 0.4, 0.3);
            }
        }
        cam.ease(owner.getEyePosition(), totem.position().add(0, 0.4, 0), 0.15);
        if (outro == 22) {
            totem.setGlowingEyes(false);
            totem.playAnim(TotemAnim.PLAY);
            sound(ModSounds.VICTORY.get(), 1.0F);
            s.say("cutscene_after", 3);
        }
        if (outro > 22 && outro < 58 && outro % 6 == 0) {
            particles(ParticleTypes.TOTEM_OF_UNDYING, totem.position().add(0, 0.8, 0), 14, 0.3, 0.2);
        }
        if (outro == 58) totem.playAnim(TotemAnim.NOD);
        if (outro >= 80) end();
    }

    // ---------------------------------------------------------------- apoio
    /** Mantem o alvo parado no ponto escolhido pelo final. */
    private void hold() {
        target.setPos(holdFeet);
        target.setDeltaMovement(Vec3.ZERO);
        target.fallDistance = 0;
        target.setYRot(holdYaw);
        target.setYBodyRot(holdYaw);
        target.setYHeadRot(holdYaw);
        target.setXRot(holdPitch);
        target.hurtMarked = true;
    }

    private void moveTotem() {
        Vec3 next = totem.position().add(goal.subtract(totem.position()).scale(speed));
        totem.setPos(next);
        totem.setYRot(yawOf(look.subtract(next)));
    }

    static float yawOf(Vec3 d) {
        return (float) (Mth.atan2(d.z, d.x) * (180 / Math.PI)) - 90;
    }

    /** Pes do golem agora (a entidade fica no centro do corpo). */
    Vec3 feetNow() { return totem.position().subtract(0, scale, 0); }

    /** Ponto no referencial do golem: esquerda, cima, frente (blocos), a partir dos pes. */
    Vec3 gw(double left, double up, double fwd) {
        return feetNow().add(gl.scale(left)).add(0, up, 0).add(gf.scale(fwd));
    }

    void fists(Vec3 left, Vec3 right, int handLeft, int handRight) {
        Vec3 p = totem.position();
        totem.setFists(left.subtract(p), right.subtract(p), handLeft, handRight);
    }

    void golem(double lean, double headPitch, double jaw) {
        totem.setLean((float) lean);
        totem.setHeadPitch((float) headPitch);
        totem.setJaw((float) jaw);
    }

    Vec3 mobCenter() { return feet.add(0, height * 0.5, 0); }

    void body(FxPacket packet) { Net.sendNearby(level, feet, 128, packet); }

    void screenBlood(float power, int ticks) {
        s.fx(FxPacket.screen(FxPacket.Kind.BLOODSCREEN, ticks, power, -1));
    }

    void sound(SoundEvent sound, float pitch) {
        Net.sound(level, owner.position(), sound, pitch);
    }

    void loud(SoundEvent sound, float pitch) {
        sound(sound, pitch);
        sound(sound, pitch * 0.97F);
    }

    static SoundEvent vanilla(String path) {
        return SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace(path));
    }

    void particles(ParticleOptions type, Vec3 at, int count, double spread, double speed) {
        level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, speed);
    }

    void fx(FxPacket packet) {
        if (packet.kind() == FxPacket.Kind.DISSOLVE) Net.sendNearby(level, feet, 64, packet);
        else s.fx(packet);
    }

    int groundY(double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    // ---------------------------------------------------------------- morte e liberacao
    void kill() {
        killed = true;
        if (target.isAlive()) {
            executing = target;
            try {
                CombatUtil.execute(owner, totem, target);
            } finally {
                executing = null;
            }
        }
        target.clearFire();
        if (!target.isAlive()) {
            FROZEN.remove(target.getUUID());
            Net.sendNearby(level, feet, 128, FxPacket.screen(FxPacket.Kind.CUT_END, 0, 0, target.getId()));
            target.discard();
        } else {
            release();
        }
    }

    /** Devolve a IA e a gravidade ao alvo, no lugar onde foi paralisado. */
    private void release() {
        FROZEN.remove(target.getUUID());
        if (!target.isRemoved()) {
            target.clearFire();
            target.setPos(feet);
            target.setXRot(0);
            restore(target);
        }
        Net.sendNearby(level, feet, 128, FxPacket.screen(FxPacket.Kind.CUT_END, 0, 0, target.getId()));
    }

    private static void restore(net.minecraft.world.entity.Entity e) {
        CompoundTag data = e.getPersistentData();
        if (!data.contains(TAG)) return;
        CompoundTag tag = data.getCompound(TAG);
        e.setNoGravity(tag.getBoolean("noGravity"));
        if (e instanceof Mob mob) mob.setNoAi(tag.getBoolean("noAi"));
        data.remove(TAG);
    }

    /** Encerra a cena a qualquer momento, sem deixar ninguem paralisado nem a camera presa. */
    void end() {
        if (ended) return;
        ended = true;
        if (!killed) release();
        if (scene instanceof Finishers.Cleanup c) c.cleanup();
        if (cam != null) cam.discard();
        totem.resetGolem();
        totem.setGlowingEyes(false);
        totem.playAnim(TotemAnim.FLOAT);
        if (!owner.hasDisconnected()) {
            owner.fallDistance = 0;
            s.fx(FxPacket.screen(FxPacket.Kind.CAMERA, 0, 0, -1));
            s.fx(FxPacket.screen(FxPacket.Kind.DARKEN, 1, 0, -1));
            s.fx(FxPacket.screen(FxPacket.Kind.BLACKOUT, 1, 0, -1));
            s.fx(FxPacket.screen(FxPacket.Kind.SPACE, 1, 0, -1));
        }
    }

    // ---------------------------------------------------------------- terreno
    /** Cratera em tigela, aberta em aneis. Poupa o chao perto de qualquer jogador. */
    void crater(Vec3 center, int step, int steps, int radius) {
        if (radius <= 0) return;
        double inner = step == 0 ? -1 : radius * (double) step / (steps + 1);
        double outer = radius * (double) (step + 1) / (steps + 1);
        BlockPos origin = BlockPos.containing(center);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= inner || d > outer) continue;
                int depth = Mth.floor(radius * 0.55 * (1 - d * d / (radius * radius))) + 1;
                for (int dy = 3; dy >= -depth; dy--) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (broken >= 2500 || nearPlayer(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (!BlockDamage.canCrater(owner, pos, state)) continue;
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    broken++;
                    if (broken % 6 == 0) particles(new BlockParticleOption(ParticleTypes.BLOCK, state), Vec3.atCenterOf(pos), 6, 0.3, 0.25);
                    if (broken % 29 == 0) VfxEntity.spawn(level, VfxType.FLOATING_BLOCK, Vec3.atBottomCenterOf(pos), 1, 34, state);
                }
            }
        }
    }

    int craterRadius() { return ServerConfig.CRATER_RADIUS.get(); }

    private boolean nearPlayer(BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            double dx = pos.getX() + 0.5 - p.getX(), dz = pos.getZ() + 0.5 - p.getZ();
            if (dx * dx + dz * dz < 12.25 && Math.abs(p.getY() - pos.getY()) < 6) return true;
        }
        return false;
    }

    void crumble(Vec3 at, int count, double spread) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z));
        if (!ground.isAir()) particles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0, 0.2, 0), count, spread, 0.3);
    }

    // ---------------------------------------------------------------- protecoes
    /** Ninguem mais mata o alvo no meio da cena (/kill continua valendo). */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity e = event.getEntity();
        if (!e.level().isClientSide && e != executing && FROZEN.contains(e.getUUID())
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    /** Se o mundo foi salvo no meio de uma cena (queda, chunk descarregado), descongela ao carregar. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && !FROZEN.contains(event.getEntity().getUUID())) restore(event.getEntity());
    }
}
