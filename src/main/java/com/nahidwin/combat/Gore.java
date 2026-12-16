package com.nahidwin.combat;

import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Sangue, carne e ossos: particulas, pocas no chao e pedacos voando. Tudo so visual. */
public final class Gore {
    private static final BlockState[] FLESH = {
            Blocks.REDSTONE_BLOCK.defaultBlockState(), Blocks.NETHER_WART_BLOCK.defaultBlockState(),
            Blocks.RED_CONCRETE.defaultBlockState(), Blocks.NETHER_WART_BLOCK.defaultBlockState()};
    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.55F, 0.0F, 0.02F), 1.7F);
    private static final DustParticleOptions BLOOD_DARK = new DustParticleOptions(new Vector3f(0.32F, 0.0F, 0.01F), 2.2F);

    /** Explosao radial de sangue, carne e osso. power ~1 = pequeno, 3 = enorme. */
    public static void burst(ServerLevel l, Vec3 at, double spread, float power) {
        int n = (int) (40 * power);
        l.sendParticles(BLOOD, at.x, at.y, at.z, n * 2, spread, spread, spread, 0.25 * power);
        l.sendParticles(BLOOD_DARK, at.x, at.y, at.z, n, spread, spread, spread, 0.12 * power);
        for (BlockState s : FLESH) {
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, at.y, at.z,
                    (int) (n * 0.6), spread, spread, spread, 0.45 * power);
        }
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                at.x, at.y, at.z, (int) (n * 0.3), spread, spread, spread, 0.5 * power);
        l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.ROTTEN_FLESH)),
                at.x, at.y, at.z, (int) (n * 0.5), spread, spread, spread, 0.4 * power);
        l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE)),
                at.x, at.y, at.z, (int) (n * 0.25), spread, spread, spread, 0.4 * power);
    }

    /** Jato direcional (vel = direcao x velocidade). */
    public static void jet(ServerLevel l, Vec3 at, Vec3 vel, int count) {
        RandomSource r = l.getRandom();
        for (int i = 0; i < count; i++) {
            Vec3 v = vel.add((r.nextDouble() - 0.5) * 0.25, (r.nextDouble() - 0.3) * 0.2, (r.nextDouble() - 0.5) * 0.25);
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, FLESH[r.nextInt(FLESH.length)]),
                    at.x, at.y, at.z, 0, v.x, v.y, v.z, 1.0);
        }
        l.sendParticles(BLOOD, at.x, at.y, at.z, 0, vel.x, vel.y, vel.z, 1.0);
    }

    /** Neblina de sangue parada no ar. */
    public static void mist(ServerLevel l, Vec3 at, double spread, int count) {
        l.sendParticles(BLOOD, at.x, at.y, at.z, count, spread, spread, spread, 0.02);
        l.sendParticles(BLOOD_DARK, at.x, at.y, at.z, count / 2, spread, spread, spread, 0.02);
    }

    /** Gotas caindo. */
    public static void drip(ServerLevel l, Vec3 at, double spread, int count) {
        l.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.RED_CONCRETE.defaultBlockState()),
                at.x, at.y, at.z, count, spread, 0.05, spread, 0.0);
    }

    /** Poca no chao (decalque). */
    public static void pool(ServerLevel l, Vec3 at, float radius, int life) {
        VfxEntity.spawnFacing(l, VfxType.BLOOD, at, radius, life, l.getRandom().nextInt(360));
    }

    /** Pedacos de carne e osso arremessados (entidades visuais com fisica simples). */
    public static void chunks(ServerLevel l, Vec3 at, int count, double speed) {
        RandomSource r = l.getRandom();
        for (int i = 0; i < count; i++) {
            BlockState s = r.nextInt(4) == 0 ? Blocks.BONE_BLOCK.defaultBlockState() : FLESH[r.nextInt(FLESH.length)];
            double a = r.nextDouble() * Math.PI * 2;
            Vec3 v = new Vec3(Math.cos(a) * speed * r.nextDouble(), speed * (0.6 + r.nextDouble()), Math.sin(a) * speed * r.nextDouble());
            VfxEntity.spawnChunk(l, at, v, 0.18F + r.nextFloat() * 0.3F, 50, s);
        }
    }

    private Gore() {}
}
