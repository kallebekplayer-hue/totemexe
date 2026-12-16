package com.nahidwin.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Corpo do totem / golem. A inteligencia roda no servidor (TotemSession/TotemBrain/Cutscene);
 * a entidade apenas sincroniza posicao, humor, animacao e, no modo gigante, escala, maos e mandibula.
 */
public class TotemEntity extends Entity {
    public static final float BASE_SCALE = 0.7F;

    // estados de mao (bits 0-1) e orientacao da palma (bits 2-3)
    public static final int HAND_FIST = 0, HAND_OPEN = 1, HAND_GRIP = 2, HAND_SQUEEZE = 3;
    public static final int PALM_FWD = 0, PALM_DOWN = 1, PALM_IN = 2, PALM_UP = 3;

    private static final EntityDataAccessor<Integer> MOOD = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ANIM_SEQ = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GLOW = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HIDDEN = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> JAW = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> LEAN = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> BLOOD = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GIANT = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> FIST_L = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3f> FIST_R = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> HAND_L = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HAND_R = SynchedEntityData.defineId(TotemEntity.class, EntityDataSerializers.INT);

    private int clientAnimStart;
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYaw;
    private int unhideIn;

    // suavizacao no cliente (valor anterior e atual a cada tick)
    private final Vector3f lOld = new Vector3f(), lNow = new Vector3f(), rOld = new Vector3f(), rNow = new Vector3f();
    private float scaleOld = BASE_SCALE, scaleNow = BASE_SCALE, jawOld, jawNow, pitchOld, pitchNow, leanOld, leanNow;
    private boolean smoothInit;

    public TotemEntity(EntityType<? extends TotemEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MOOD, 0);
        builder.define(ANIM, TotemAnim.FLOAT.ordinal());
        builder.define(ANIM_SEQ, 0);
        builder.define(GLOW, false);
        builder.define(HIDDEN, false);
        builder.define(SCALE, BASE_SCALE);
        builder.define(JAW, 0.0F);
        builder.define(PITCH, 0.0F);
        builder.define(LEAN, 0.0F);
        builder.define(BLOOD, 0);
        builder.define(GIANT, false);
        builder.define(FIST_L, new Vector3f());
        builder.define(FIST_R, new Vector3f());
        builder.define(HAND_L, 0);
        builder.define(HAND_R, 0);
    }

    public Mood getMood() { return Mood.byId(entityData.get(MOOD)); }
    public void setMood(Mood mood) { entityData.set(MOOD, mood.ordinal()); }
    public TotemAnim getAnim() { return TotemAnim.byId(entityData.get(ANIM)); }
    public boolean isGlowingEyes() { return entityData.get(GLOW); }
    public void setGlowingEyes(boolean value) { entityData.set(GLOW, value); }
    public boolean isHidden() { return entityData.get(HIDDEN); }
    public void setHidden(boolean value) { entityData.set(HIDDEN, value); }
    public boolean isGiant() { return entityData.get(GIANT); }
    public int blood() { return entityData.get(BLOOD); }

    // ---------------------------------------------------------------- servidor: modo golem
    public void setGolemScale(float v) { entityData.set(SCALE, v); }
    public void setJaw(float v) { entityData.set(JAW, Mth.clamp(v, 0, 1)); }
    public void setHeadPitch(float v) { entityData.set(PITCH, v); }
    public void setLean(float v) { entityData.set(LEAN, v); }
    public void setBlood(int v) { entityData.set(BLOOD, Mth.clamp(v, 0, 100)); }
    public void setGiant(boolean v) { entityData.set(GIANT, v); }

    /** Alvos dos punhos, em coordenadas do mundo relativas a posicao do totem. */
    public void setFists(Vec3 left, Vec3 right, int handLeft, int handRight) {
        entityData.set(FIST_L, new Vector3f((float) left.x, (float) left.y, (float) left.z));
        entityData.set(FIST_R, new Vector3f((float) right.x, (float) right.y, (float) right.z));
        entityData.set(HAND_L, handLeft);
        entityData.set(HAND_R, handRight);
    }

    public static int hand(int state, int palm) { return state | (palm << 2); }

    /** Volta ao totem pequeno e comum. */
    public void resetGolem() {
        setGiant(false);
        setGolemScale(BASE_SCALE);
        setJaw(0);
        setHeadPitch(0);
        setLean(0);
        setBlood(0);
        setHidden(false);
    }

    /** Teleporte sem rastro: some por alguns ticks para a interpolacao do cliente nao riscar o ceu. */
    public void blink(Vec3 to) {
        setHidden(true);
        setPos(to);
        unhideIn = 4;
    }

    public void playAnim(TotemAnim anim) {
        entityData.set(ANIM, anim.ordinal());
        entityData.set(ANIM_SEQ, entityData.get(ANIM_SEQ) + 1);
    }

    // ---------------------------------------------------------------- cliente
    public float animTime(float partialTick) { return tickCount - clientAnimStart + partialTick; }
    public float renderScale(float p) { return Mth.lerp(p, scaleOld, scaleNow); }
    public float renderJaw(float p) { return Mth.lerp(p, jawOld, jawNow); }
    public float renderPitch(float p) { return Mth.lerp(p, pitchOld, pitchNow); }
    public float renderLean(float p) { return Mth.lerp(p, leanOld, leanNow); }
    public Vector3f renderFistL(float p) { return new Vector3f(lOld).lerp(lNow, p); }
    public Vector3f renderFistR(float p) { return new Vector3f(rOld).lerp(rNow, p); }
    public int handL() { return entityData.get(HAND_L); }
    public int handR() { return entityData.get(HAND_R); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ANIM_SEQ.equals(key)) clientAnimStart = tickCount;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = Math.max(1, steps);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (unhideIn > 0 && --unhideIn == 0) setHidden(false);
            return;
        }
        if (lerpSteps > 0) {
            double f = 1.0 / lerpSteps;
            setPos(getX() + (lerpX - getX()) * f, getY() + (lerpY - getY()) * f, getZ() + (lerpZ - getZ()) * f);
            setYRot(getYRot() + Mth.wrapDegrees(lerpYaw - getYRot()) * (float) f);
            lerpSteps--;
        }
        smooth();
        if (!isHidden()) spawnMoodParticles();
    }

    private void smooth() {
        Vector3f tl = entityData.get(FIST_L), tr = entityData.get(FIST_R);
        float ts = entityData.get(SCALE);
        if (!smoothInit) {
            smoothInit = true;
            lNow.set(tl); rNow.set(tr);
            scaleNow = ts;
        }
        lOld.set(lNow); rOld.set(rNow);
        scaleOld = scaleNow; jawOld = jawNow; pitchOld = pitchNow; leanOld = leanNow;
        lNow.lerp(tl, 0.6F);
        rNow.lerp(tr, 0.6F);
        scaleNow += (ts - scaleNow) * 0.5F;
        jawNow += (entityData.get(JAW) - jawNow) * 0.5F;
        pitchNow += (entityData.get(PITCH) - pitchNow) * 0.3F;
        leanNow += (entityData.get(LEAN) - leanNow) * 0.3F;
    }

    private void spawnMoodParticles() {
        if (isGiant()) return;
        Mood mood = getMood();
        Vector3f color = new Vector3f((mood.color >> 16 & 255) / 255F, (mood.color >> 8 & 255) / 255F, (mood.color & 255) / 255F);
        int amount = mood == Mood.FURIOUS ? 5 : mood == Mood.ANGRY ? 3 : 1;
        for (int i = 0; i < amount; i++) {
            level().addParticle(new DustParticleOptions(color, 1.0F),
                    getRandomX(0.9), getY() + random.nextDouble() * 1.3, getRandomZ(0.9), 0, 0.02, 0);
        }
        if (mood == Mood.FURIOUS && random.nextBoolean()) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getRandomX(0.6), getY(), getRandomZ(0.6), 0, 0.06, 0);
        }
        if (mood == Mood.ANNOYED && tickCount % 15 == 0) {
            level().addParticle(ParticleTypes.ANGRY_VILLAGER, getRandomX(0.5), getY() + 1.3, getRandomZ(0.5), 0, 0, 0);
        }
        if (isGlowingEyes() && tickCount % 3 == 0) {
            level().addParticle(ParticleTypes.END_ROD, getRandomX(0.4), getY() + 0.9, getRandomZ(0.4), 0, 0.01, 0);
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 512.0 * 512.0; }

    @Override
    public boolean hurt(DamageSource source, float amount) { return false; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
