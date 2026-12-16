package com.nahidwin.session;

import static com.nahidwin.entity.TotemEntity.HAND_FIST;
import static com.nahidwin.entity.TotemEntity.HAND_GRIP;
import static com.nahidwin.entity.TotemEntity.HAND_OPEN;
import static com.nahidwin.entity.TotemEntity.HAND_SQUEEZE;
import static com.nahidwin.entity.TotemEntity.PALM_DOWN;
import static com.nahidwin.entity.TotemEntity.PALM_FWD;
import static com.nahidwin.entity.TotemEntity.PALM_IN;
import static com.nahidwin.entity.TotemEntity.PALM_UP;
import static com.nahidwin.entity.TotemEntity.hand;

import com.nahidwin.combat.CombatUtil;
import com.nahidwin.combat.Gore;
import com.nahidwin.combat.SlicePlanes;
import com.nahidwin.config.ServerConfig;
import com.nahidwin.ai.Allies;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.VfxEntity;
import com.nahidwin.entity.VfxType;
import com.nahidwin.network.FxPacket;
import com.nahidwin.registry.ModSounds;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;

/** Os seis finais da execucao. Cada um e uma linha do tempo (k = ticks desde o fim da transformacao). */
final class Finishers {

    interface Cleanup {
        void cleanup();
    }

    static Cutscene.Scene create(Cutscene.Finisher f, Cutscene c) {
        return switch (f) {
            case SMASH -> new Smash(c);
            case CLAP -> new Clap(c);
            case SLICE -> new Slice(c);
            case THROW -> new Throw(c);
            case HEAD -> new Head(c);
            case RAILGUN -> new Railgun(c);
        };
    }

    // ---------------------------------------------------------------- utilidades
    static double ease(double x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.subtract(a).scale(t));
    }

    static final int FIST_FWD = hand(HAND_FIST, PALM_FWD);

    private static void crack(Cutscene c, float pitch) {
        c.loud(Cutscene.vanilla("block.bone_block.break"), pitch);
        c.sound(Cutscene.vanilla("entity.slime.squish"), pitch * 0.7F);
        c.sound(Cutscene.vanilla("entity.skeleton.hurt"), pitch * 0.6F);
    }

    // ================================================================ 1. ESMAGAR CONTRA O CHAO
    static final class Smash implements Cutscene.Scene {
        private final Cutscene c;
        Smash(Cutscene c) { this.c = c; }

        @Override
        public void tick(int k) {
            Vec3 m = c.feet;
            Vec3 rest = c.gw(-5.2, 2.5, 1.5), raised = c.gw(-2.0, 17, 1.5), hit = m.add(0, 0.35, 0);
            Vec3 left = c.gw(6.5, 7, 3.0);
            Vec3 r;
            double jaw = 0;
            if (k < 14) {
                r = lerp(rest, raised, ease(k / 14.0));
                jaw = k > 4 ? 1 : 0;
            } else if (k < 20) {
                double f = (k - 14) / 6.0;
                r = lerp(raised, hit, f * f);
                jaw = 0.4;
            } else if (k < 46) {
                r = hit.add(Math.sin(k * 1.9) * 0.12, Math.sin(k * 2.7) * 0.05, Math.cos(k * 2.3) * 0.12);
                jaw = 0.25;
            } else {
                r = lerp(hit, c.gw(-2.5, 12, 3.0), ease((k - 46) / 12.0));
            }
            c.golem(0.65, 0.5, jaw);
            c.fists(left, r, FIST_FWD, hand(HAND_OPEN, PALM_DOWN));
            Vec3 aim = k < 20 ? lerp(m.add(0, 4, 0), r, 0.5) : m.add(0, 2.0, 0);
            c.cam.ease(m.add(c.gl.scale(10)).add(c.gf.scale(3)).add(0, 2.2 + (k > 46 ? 2 : 0), 0), aim, 0.12);

            if (k == 4) {
                c.sound(ModSounds.RAGE.get(), 0.6F);
                c.loud(Cutscene.vanilla("entity.ravager.roar"), 0.5F);
            }
            if (k == 20) impact(m);
            if (k >= 20 && k < 30) c.crater(m, k - 20, 10, Math.min(3, c.craterRadius()));
            if (k > 20 && k < 46) {
                c.totem.setBlood(Math.min(100, (k - 20) * 5));
                if (k % 2 == 0) {
                    double a = c.level.getRandom().nextDouble() * Math.PI * 2;
                    Gore.jet(c.level, m.add(0, 0.3, 0), new Vec3(Math.cos(a) * 0.5, 0.12, Math.sin(a) * 0.5), 3);
                }
                if (k % 6 == 0) Gore.burst(c.level, m.add(0, 0.25, 0), c.width * 0.5, 0.8F);
                if (k == 28 || k == 36 || k == 42) crack(c, 0.5F + (k - 28) * 0.01F);
                if (k % 10 == 0) c.s.shake(8, 1.2F);
            }
            if (k == 48) {
                c.kill();
                Gore.burst(c.level, m.add(0, 0.2, 0), c.width * 0.6, 2.0F);
                Gore.chunks(c.level, m.add(0, 0.4, 0), 10, 0.45);
                Gore.pool(c.level, m, c.width * 3.2F + 2, 1800);
                c.sound(Cutscene.vanilla("entity.slime.squish"), 0.4F);
            }
            if (k > 48 && k < 62 && k % 3 == 0) Gore.drip(c.level, r.add(0, -0.4, 0), 0.5, 4);
            if (k == 66) c.startOutro();
        }

        private void impact(Vec3 m) {
            c.body(new FxPacket(FxPacket.Kind.SQUASH, 120, 0.0F, c.target.getId(), 0, 0, 0, ""));
            c.s.shake(34, 3.4F);
            c.s.flash(4);
            c.loud(ModSounds.CRUSH.get(), 0.6F);
            c.loud(Cutscene.vanilla("entity.generic.explode"), 0.55F);
            c.sound(Cutscene.vanilla("block.anvil.land"), 0.4F);
            c.sound(Cutscene.vanilla("entity.slime.squish"), 0.5F);
            VfxEntity.spawn(c.level, VfxType.SHOCKRING, m.add(0, 0.2, 0), 16, 24);
            Gore.burst(c.level, m.add(0, 0.4, 0), c.width * 0.8, 2.6F);
            Gore.chunks(c.level, m.add(0, 0.5, 0), 12, 0.5);
            Gore.pool(c.level, m, c.width * 2.0F + 1.5F, 1800);
            c.screenBlood(0.8F, 70);
        }
    }

    // ================================================================ 2. ESMAGAR ENTRE AS DUAS MAOS
    static final class Clap implements Cutscene.Scene {
        private final Cutscene c;
        Clap(Cutscene c) { this.c = c; }

        @Override
        public void tick(int k) {
            Vec3 m = c.feet;
            double ymid = c.height * 0.5 + 0.2;
            Vec3 mid = m.add(0, ymid, 0);
            double closed = c.width * 0.5 + 0.15;
            double gap;
            double dy;
            if (k < 16) {
                gap = 0;
                dy = 0;
            } else if (k < 24) {
                double f = (k - 16) / 8.0;
                gap = Mth.lerp(f * f, 8.0, closed);
                dy = Mth.lerp(f, 4.0, 0.0);
            } else if (k < 44) {
                gap = closed - 0.08 - Math.abs(Math.sin(k * 1.3)) * 0.1;
                dy = 0;
            } else {
                gap = closed + ease((k - 44) / 12.0) * 3.0;
                dy = ease((k - 44) / 12.0) * 1.0;
            }
            Vec3 l, r;
            if (k < 16) {
                double f = ease(k / 16.0);
                Vec3 spreadL = mid.add(c.gl.scale(8)).add(0, 4, 0), spreadR = mid.subtract(c.gl.scale(8)).add(0, 4, 0);
                l = lerp(c.gw(5.2, 2.5, 1.5), spreadL, f);
                r = lerp(c.gw(-5.2, 2.5, 1.5), spreadR, f);
            } else {
                l = mid.add(c.gl.scale(gap)).add(0, dy, 0);
                r = mid.subtract(c.gl.scale(gap)).add(0, dy, 0);
            }
            c.golem(0.45, 0.45, k >= 6 && k < 24 ? 1.0 : 0.2);
            int palm = hand(HAND_OPEN, PALM_IN);
            c.fists(l, r, palm, palm);
            c.cam.ease(m.add(c.gf.scale(9.5)).add(c.gl.scale(2)).add(0, 2.6, 0), mid.add(0, 1.2, 0), 0.12);

            if (k == 6) {
                c.sound(ModSounds.RAGE.get(), 0.65F);
                c.loud(Cutscene.vanilla("entity.ravager.roar"), 0.55F);
            }
            if (k == 24) impact(mid);
            if (k > 24 && k < 44) {
                c.totem.setBlood(Math.min(100, (k - 24) * 6));
                if (k % 2 == 0) {
                    Gore.jet(c.level, mid, c.gf.scale(0.8).add(0, 0.15, 0), 3);
                    Gore.jet(c.level, mid, c.gf.scale(-0.8).add(0, 0.15, 0), 3);
                    Gore.jet(c.level, mid, new Vec3(0, 0.6, 0), 2);
                }
                if (k % 8 == 0) c.s.shake(8, 1.4F);
                if (k == 30 || k == 38) crack(c, 0.55F);
            }
            if (k >= 44 && k < 56 && k % 2 == 0) {
                Gore.drip(c.level, mid.add(0, -0.4, 0), c.width * 0.4, 4);
                Gore.mist(c.level, mid, 0.5, 6);
            }
            if (k == 54) {
                c.kill();
                Gore.burst(c.level, mid, c.width * 0.6, 2.2F);
                Gore.chunks(c.level, mid, 12, 0.5);
                Gore.pool(c.level, m, c.width * 3.0F + 2, 1800);
                Gore.pool(c.level, m.add(c.gf.scale(2.0)), c.width * 1.6F + 1, 1800);
            }
            if (k == 72) c.startOutro();
        }

        private void impact(Vec3 mid) {
            c.body(new FxPacket(FxPacket.Kind.SQUASH, 120, 1.0F, c.target.getId(), c.gl.x, 0, c.gl.z, ""));
            c.s.shake(36, 3.6F);
            c.s.flash(5);
            c.loud(ModSounds.CRUSH.get(), 0.5F);
            c.loud(Cutscene.vanilla("entity.generic.explode"), 0.5F);
            c.loud(ModSounds.SHOCKWAVE.get(), 0.7F);
            c.sound(Cutscene.vanilla("entity.slime.squish"), 0.45F);
            VfxEntity.spawn(c.level, VfxType.SHOCKRING, c.feet.add(0, 0.3, 0), 22, 26);
            Gore.burst(c.level, mid, 0.5, 3.0F);
            Gore.jet(c.level, mid, c.gf.scale(1.2).add(0, 0.2, 0), 14);
            Gore.jet(c.level, mid, c.gf.scale(-1.2).add(0, 0.2, 0), 14);
            Gore.chunks(c.level, mid, 14, 0.55);
            c.screenBlood(0.9F, 80);
        }
    }

    // ================================================================ 3. FATIAR EM VARIAS PARTES
    static final class Slice implements Cutscene.Scene {
        private static final int N = SlicePlanes.COUNT, HIT0 = 17, STAG = 12, BURST = HIT0 + (N - 1) * STAG + 14, KILL = BURST + 33;
        private final Cutscene c;
        private List<SlicePlanes.Plane> planes;
        private Vec3[] a, b;
        private Vec3[] n;
        private int[] palm;
        private long seed;
        private Vec3 center;

        Slice(Cutscene c) { this.c = c; }

        private void init() {
            seed = c.target.getId() * 7919L;
            center = c.mobCenter();
            planes = SlicePlanes.generate(seed, c.gl.x, c.gl.z, c.height);
            a = new Vec3[N];
            b = new Vec3[N];
            n = new Vec3[N];
            palm = new int[N];
            double reach = c.height * 0.7 + 1.4;
            for (int i = 0; i < N; i++) {
                SlicePlanes.Plane p = planes.get(i);
                n[i] = new Vec3(p.nx(), p.ny(), p.nz());
                Vec3 pc = center.add(n[i].scale(p.off()));
                switch (i) {
                    case 0 -> { a[i] = pc.add(0, reach, 0); b[i] = pc.add(0, -reach * 0.8, 0); palm[i] = hand(HAND_OPEN, PALM_IN); }
                    case 1 -> { a[i] = pc.add(c.gl.scale(reach)); b[i] = pc.subtract(c.gl.scale(reach)); palm[i] = hand(HAND_OPEN, PALM_DOWN); }
                    case 2 -> { a[i] = pc.subtract(c.gl.scale(reach)); b[i] = pc.add(c.gl.scale(reach)); palm[i] = hand(HAND_OPEN, PALM_FWD); }
                    default -> { a[i] = pc.add(c.gf.scale(reach)).add(0, reach * 0.4, 0); b[i] = pc.subtract(c.gf.scale(reach)).add(0, -reach * 0.4, 0); palm[i] = hand(HAND_OPEN, PALM_DOWN); }
                }
            }
        }

        @Override
        public void tick(int k) {
            if (k == 0) init();
            Vec3 rest = c.gw(-5.2, 2.5, 1.5);
            Vec3 pos = rest, prevEnd = rest;
            int palmNow = hand(HAND_OPEN, PALM_DOWN);
            for (int i = 0; i < N; i++) {
                int hit = HIT0 + STAG * i;
                if (k < hit - 9) break;
                if (k < hit - 3) pos = lerp(prevEnd, a[i], ease((k - (hit - 9)) / 6.0));
                else if (k < hit + 3) {
                    double f = (k - (hit - 3)) / 6.0;
                    pos = lerp(a[i], b[i], 1 - (1 - f) * (1 - f));
                } else pos = b[i];
                palmNow = palm[i];
                prevEnd = b[i];
            }
            if (k >= BURST) pos = lerp(pos, c.gw(-2.5, 13, 3.0), ease((k - BURST) / 14.0));
            boolean roar = k >= BURST - 2 && k < BURST + 20;
            c.golem(k >= BURST ? -0.1 : 0.5, 0.5, roar ? 1.0 : 0.2);
            c.fists(c.gw(6.5, 7, 3.0), pos, FIST_FWD, palmNow);
            double ang = Math.sin(k * 0.03) * 1.1;
            Vec3 cam = center.add(c.gf.scale(Math.cos(ang) * 8).add(c.gl.scale(Math.sin(ang) * 8))).add(0, 1.2, 0);
            c.cam.ease(cam, center.add(0, 0.3, 0), 0.12);

            for (int i = 0; i < N; i++) {
                if (k == HIT0 + STAG * i) cut(i);
            }
            if (k == BURST) burst();
            if (k > BURST && k < KILL && k % 3 == 0) {
                Vec3 at = center.add((c.level.getRandom().nextDouble() - 0.5) * 3, 1.0, (c.level.getRandom().nextDouble() - 0.5) * 3);
                Gore.drip(c.level, at, 0.6, 5);
                Gore.mist(c.level, at, 0.5, 4);
            }
            if (k == KILL) c.kill();
            if (k == KILL + 12) c.startOutro();
        }

        private void cut(int i) {
            if (i == 0) {
                c.body(new FxPacket(FxPacket.Kind.SLICE, 86, STAG, c.target.getId(), c.gl.x, seed, c.gl.z, ""));
            }
            SlicePlanes.Plane p = planes.get(i);
            Vec3 pc = center.add(n[i].scale(p.off()));
            c.loud(Cutscene.vanilla("entity.player.attack.sweep"), 0.6F + i * 0.08F);
            c.sound(ModSounds.ATTACK.get(), 0.6F);
            c.sound(Cutscene.vanilla("entity.slime.squish"), 0.8F);
            c.particles(ParticleTypes.SWEEP_ATTACK, pc, 5, 0.6, 0);
            Gore.jet(c.level, pc, n[i].scale(0.8), 8);
            Gore.jet(c.level, pc, n[i].scale(-0.8), 8);
            Gore.burst(c.level, pc, 0.35, 0.8F);
            Gore.pool(c.level, c.feet.add(n[i].scale(1.0).multiply(1, 0, 1)), 1.4F + i * 0.2F, 1800);
            c.s.shake(8, 1.4F);
            c.s.flash(2);
            c.totem.setBlood(Math.min(100, 30 + i * 25));
        }

        private void burst() {
            c.loud(Cutscene.vanilla("entity.generic.explode"), 0.5F);
            c.loud(ModSounds.RUPTURE.get(), 0.8F);
            c.sound(ModSounds.RAGE.get(), 0.7F);
            Gore.burst(c.level, center, c.width, 3.2F);
            Gore.chunks(c.level, center, 18, 0.7);
            for (int i = 0; i < 5; i++) {
                double ang = i * Math.PI * 2 / 5;
                Gore.pool(c.level, c.feet.add(Math.cos(ang) * 1.8, 0, Math.sin(ang) * 1.8), 1.6F, 1800);
            }
            c.screenBlood(1.0F, 90);
            c.s.shake(30, 3.0F);
            c.totem.setBlood(100);
        }
    }

    // ================================================================ 4. ARREMESSO ATE O ESPACO
    static final class Throw implements Cutscene.Scene, Cleanup {
        private static final int T_GRIP = 14, T_ATTACH = 18, T_RELEASE = 47, S0 = 70, SP_END = 80, G0 = S0 + SP_END, N = 34, IMPACT = G0 + N;
        private final Cutscene c;
        private Vec3 grab, launchDir, launchFrom, spaceO, spaceCenter, earthDir, spaceFrom, meteorStart;
        private VfxEntity dome;
        private boolean attached;

        Throw(Cutscene c) { this.c = c; }

        @Override
        public void tick(int k) {
            if (k < S0) ground(k);
            else if (k < G0) space(k - S0);
            else meteor(k - G0);
        }

        /** A mao agarra, o braco volta e o alvo sobe para o ceu. */
        private void ground(int k) {
            Vec3 m = c.feet;
            grab = m.add(0, c.height * 0.5 + 0.3, 0);
            Vec3 rest = c.gw(-5.2, 2.5, 1.5);
            Vec3 p1 = c.gw(-3.5, 9, 4.5), p2 = c.gw(-4.0, 12, -5.0), p3 = c.gw(-3.0, 17, 9.0);
            Vec3 r;
            int state = HAND_OPEN;
            double lean = 0.55, jaw = 0;
            if (k < 18) {
                r = lerp(rest, grab, ease(k / 16.0));
                state = k < T_GRIP ? HAND_OPEN : (k < T_ATTACH ? HAND_GRIP : HAND_SQUEEZE);
            } else if (k < 30) {
                r = lerp(grab, p1, ease((k - 18) / 12.0));
                state = HAND_SQUEEZE;
            } else if (k < 42) {
                double f = ease((k - 30) / 12.0);
                r = lerp(p1, p2, f);
                state = HAND_SQUEEZE;
                lean = Mth.lerp(f, 0.55, -0.4);
                jaw = 1;
            } else if (k <= T_RELEASE + 6) {
                double f = (k - 42) / 6.0;
                r = lerp(p2, p3, f * f);
                state = k < T_RELEASE ? HAND_SQUEEZE : HAND_OPEN;
                lean = Mth.lerp(Mth.clamp(f, 0, 1), -0.4, 0.4);
                jaw = 0.5;
            } else {
                r = p3;
                state = HAND_OPEN;
                lean = 0.2;
            }
            c.golem(lean, 0.4, jaw);
            c.fists(c.gw(6.5, 7, 3.0), r, FIST_FWD, hand(state, PALM_IN));

            if (k >= T_ATTACH && k < T_RELEASE) {
                c.holdFeet = r.subtract(0, c.height * 0.5, 0);
                c.holdYaw += 22;
                if (!attached) {
                    attached = true;
                    crack(c, 0.8F);
                    Gore.burst(c.level, r, 0.4, 1.2F);
                    c.sound(ModSounds.GRASP.get(), 0.7F);
                }
                if (k % 4 == 0) Gore.drip(c.level, r.add(0, -0.3, 0), 0.3, 3);
            }
            if (k == 30) c.sound(ModSounds.RAGE.get(), 0.6F);
            if (k == T_RELEASE) {
                launchFrom = r;
                launchDir = c.gf.scale(0.25).add(0, 1, 0).normalize();
                c.loud(Cutscene.vanilla("entity.warden.sonic_boom"), 1.0F);
                c.sound(Cutscene.vanilla("entity.generic.explode"), 0.8F);
                c.s.shake(30, 3.0F);
                c.s.flash(4);
            }
            // subida: sai disparado para o ceu
            if (k >= T_RELEASE) {
                double tau = k - T_RELEASE;
                Vec3 p = launchFrom.add(launchDir.scale(3.4 * tau * tau)).subtract(0, c.height * 0.5, 0);
                c.holdFeet = p;
                c.holdYaw += 30;
                if (tau < 9) {
                    c.particles(ParticleTypes.CLOUD, p.add(0, c.height * 0.5, 0), 25, 0.4, 0.05);
                    c.particles(ParticleTypes.END_ROD, p.add(0, c.height * 0.5, 0), 15, 0.4, 0.1);
                }
            }
            // camera: do chao, seguindo o alvo para o alto
            Vec3 camPos = m.add(c.gf.scale(8.5)).add(c.gl.scale(5)).add(0, 1.6, 0);
            Vec3 aim = k < T_RELEASE ? r.add(0, 1, 0) : c.holdFeet.add(0, c.height * 0.5, 0);
            c.cam.ease(camPos, aim, k < T_RELEASE ? 0.14 : 0.3);
            if (k == 62) c.s.fx(FxPacket.screen(FxPacket.Kind.BLACKOUT, 18, 1.0F, -1));
        }

        /** Cutscene do mob no espaco: Terra la embaixo, o golem aparece atras e o joga de volta. */
        private void space(int sp) {
            if (sp == 0) setupSpace();
            Vec3 camBase = spaceO.add(22, 1.5, 4);
            double ox = spaceO.x, oy = spaceO.y, oz = spaceO.z;
            Vec3 mobPos = spaceCenter;
            Vec3 rest = c.gw(-5.2, 2.5, 1.5);
            if (sp < 46) {
                c.holdFeet = spaceCenter.add(0, Math.sin(sp * 0.07) * 0.3 - c.height * 0.5, Math.sin(sp * 0.05) * 0.2);
                c.holdPitch = 40;
                c.holdYaw = 0;
                Vec3 look = spaceCenter;
                c.cam.ease(camBase.add(-sp * 0.08, sp * 0.01, 0), look, 0.2);
            }
            if (sp == 34) {
                c.gf = new Vec3(0, 0, 1);
                c.gl = new Vec3(1, 0, 0);
                Vec3 center = new Vec3(ox, oy - 7.5 + Cutscene.GS, oz + 1.0);
                c.scale = Cutscene.GS;
                c.totem.setGolemScale(Cutscene.GS);
                c.goal = center;
                c.speed = 1.0;
                c.look = center.add(c.gf.scale(10));
                c.totem.setGiant(true);
                c.totem.setGlowingEyes(true);
                c.totem.playAnim(TotemAnim.GIANT);
                c.totem.blink(center);
            }
            if (sp == 38) {
                c.s.flash(8);
                c.loud(Cutscene.vanilla("entity.enderman.teleport"), 0.4F);
                c.loud(ModSounds.CRUSH.get(), 0.5F);
                c.sound(ModSounds.RAGE.get(), 0.6F);
            }
            if (sp >= 34 && sp < 70) {
                Vec3 grabNow = spaceCenter;
                Vec3 cock = c.gw(-4.0, 6, -5.0), whip = c.gw(-3.0, -4, 9.0);
                Vec3 r;
                int state = HAND_OPEN;
                double lean = 0.3, jaw = 0;
                if (sp < 46) {
                    r = lerp(rest, grabNow, ease((sp - 38) / 8.0));
                    state = sp < 44 ? HAND_OPEN : HAND_GRIP;
                } else if (sp < 62) {
                    double f = ease((sp - 46) / 16.0);
                    r = lerp(grabNow, cock, f);
                    state = HAND_SQUEEZE;
                    lean = Mth.lerp(f, 0.3, -0.4);
                    jaw = 1;
                } else {
                    double f = Mth.clamp((sp - 62) / 5.0, 0, 1);
                    r = lerp(cock, whip, f * f);
                    state = sp < 67 ? HAND_SQUEEZE : HAND_OPEN;
                    lean = Mth.lerp(f, -0.4, 0.45);
                    jaw = 0.4;
                }
                c.golem(lean, 0.3, jaw);
                c.fists(c.gw(6.5, 7, 3.0), sp < 38 ? c.gw(-5.2, 2.5, 1.5) : r, FIST_FWD, hand(state, PALM_IN));
                if (sp >= 46 && sp < 67) {
                    c.holdFeet = r.subtract(0, c.height * 0.5, 0);
                    c.holdYaw += 18;
                    c.holdPitch = 20;
                    if (sp == 46) crack(c, 0.9F);
                }
                if (sp == 67) {
                    spaceFrom = r;
                    earthDir = new Vec3(0, -0.55, 1).normalize();
                    c.loud(Cutscene.vanilla("entity.warden.sonic_boom"), 0.9F);
                    c.s.shake(26, 2.5F);
                    c.s.flash(5);
                }
                if (sp < 67) {
                    Vec3 look = spaceCenter;
                    c.cam.ease(spaceO.add(27, 3, 2), spaceO.add(0, 0, 3), 0.08);
                }
            }
            if (sp >= 67) {
                double tau = sp - 67;
                Vec3 p = spaceFrom.add(earthDir.scale(2.2 * tau * tau));
                c.holdFeet = p.subtract(0, c.height * 0.5, 0);
                c.holdYaw += 25;
                c.cam.ease(c.cam.pos(), p, 0.3);
                c.golem(0.45, 0.4, 0.3);
            }
            if (sp == 70) c.s.fx(FxPacket.screen(FxPacket.Kind.BLACKOUT, 18, 1.0F, -1));
        }

        private void setupSpace() {
            spaceO = new Vec3(c.feet.x, c.feet.y + 3200, c.feet.z);
            spaceCenter = spaceO.add(0, 1.0, 7.0);
            c.holdFeet = spaceCenter.subtract(0, c.height * 0.5, 0);
            c.holdYaw = 0;
            c.holdPitch = 40;
            Vec3 camPos = spaceO.add(22, 1.5, 4);
            c.cam.snap(camPos, spaceCenter);
            dome = VfxEntity.spawn(c.level, VfxType.SPACE, camPos, 1, 170);
            c.body(new FxPacket(FxPacket.Kind.SPACE, SP_END + 30, 1.0F, c.target.getId(), 0, 0, 0, ""));
            c.s.fx(FxPacket.screen(FxPacket.Kind.SILENCE, SP_END, 1.0F, -1));
            c.sound(ModSounds.FINAL_CHARGE.get(), 0.4F);
            c.totem.setHidden(true);
            c.totem.setGlowingEyes(true);
        }

        /** O alvo volta da orbita como um meteoro, a frente do jogador. */
        private void meteor(int m) {
            if (m == 0) {
                if (dome != null) dome.discard();
                dome = null;
                c.body(FxPacket.screen(FxPacket.Kind.CUT_END, 0, 0, c.target.getId()));
                c.s.fx(FxPacket.screen(FxPacket.Kind.SPACE, 1, 0, -1));
                c.groundFrame();
                c.scale = Cutscene.GS;
                c.totem.setGolemScale(Cutscene.GS);
                c.totem.setGiant(true);
                Vec3 g = c.groundSpot();
                Vec3 center = g.add(0, Cutscene.GS, 0);
                c.goal = center;
                c.speed = 1.0;
                c.look = center.add(c.gf.scale(10));
                c.totem.blink(center);
                meteorStart = c.feet.add(c.gl.scale(50)).add(0, 170, 0);
                c.holdFeet = meteorStart;
                c.holdPitch = 0;
                c.cam.snap(c.feet.add(c.dir.scale(-9)).add(0, 2.2, 0), meteorStart);
                c.loud(ModSounds.FINAL_CHARGE.get(), 1.5F);
                c.sound(Cutscene.vanilla("entity.generic.explode"), 0.3F);
            }
            if (m <= N) {
                double f = m / (double) N;
                Vec3 p = lerp(meteorStart, c.feet, f * f);
                c.holdFeet = p;
                c.holdYaw += 25;
                c.target.setRemainingFireTicks(40);
                Vec3 mid = p.add(0, c.height * 0.5, 0);
                c.particles(ParticleTypes.FLAME, mid, 14, 0.4, 0.05);
                c.particles(ParticleTypes.LARGE_SMOKE, mid, 8, 0.5, 0.02);
                c.particles(ParticleTypes.LAVA, mid, 2, 0.4, 0);
                c.cam.ease(c.feet.add(c.dir.scale(-9)).add(0, 2.2, 0), mid, 0.25);
                c.rest();
                c.golem(0.0, -0.3, 0);
            }
            if (m == N) impact();
            if (m >= N && m < N + 20) c.crater(c.feet, m - N, 20, c.craterRadius());
            if (m == N + 8) {
                c.sound(ModSounds.RAGE.get(), 0.6F);
                c.loud(Cutscene.vanilla("entity.ravager.roar"), 0.5F);
            }
            if (m >= N + 8 && m < N + 24) c.golem(0.0, 0.1, 1.0);
            if (m == N + 24) c.golem(0.0, 0.1, 0.0);
            if (m > N && m < N + 40) c.rest();
            if (m == N + 46) c.startOutro();
        }

        private void impact() {
            Vec3 at = c.feet.add(0, 0.5, 0);
            c.kill();
            for (int i = 0; i < 3; i++) c.particles(ParticleTypes.EXPLOSION_EMITTER, at.add((i - 1) * 1.5, 0.5 * i, 0), 1, 0, 0);
            c.particles(ParticleTypes.FLAME, at, 120, 1.5, 0.3);
            c.particles(ParticleTypes.LAVA, at, 40, 1.5, 0);
            Gore.burst(c.level, at, 1.2, 4.0F);
            Gore.chunks(c.level, at, 22, 0.9);
            for (int i = 0; i < 6; i++) {
                double ang = i * Math.PI / 3;
                Gore.pool(c.level, c.feet.add(Math.cos(ang) * 2.6, 0, Math.sin(ang) * 2.6), 2.2F, 1800);
            }
            VfxEntity.spawn(c.level, VfxType.SHOCKRING, c.feet.add(0, 0.3, 0), 24, 30);
            c.s.flash(14);
            c.s.shake(70, 4.0F);
            c.loud(Cutscene.vanilla("entity.generic.explode"), 0.5F);
            c.loud(ModSounds.FINAL_BLAST.get(), 1.2F);
            c.loud(ModSounds.RUPTURE.get(), 0.7F);
            c.screenBlood(1.0F, 100);
        }

        @Override
        public void cleanup() {
            if (dome != null) dome.discard();
        }
    }

    // ================================================================ 5. ESTOURAR A CABECA
    static final class Head implements Cutscene.Scene {
        private static final int POP = 66, DROP = 88;
        private final Cutscene c;
        private Vec3 fist = Vec3.ZERO;
        private double vy;
        private boolean released, landed;

        Head(Cutscene c) { this.c = c; }

        @Override
        public void tick(int k) {
            Vec3 m = c.feet;
            double headY = c.height * 0.92;
            Vec3 headPos = m.add(0, headY, 0);
            Vec3 rest = c.gw(-5.2, 2.5, 1.5), up = c.gw(-1.5, 8.5, 3.0);
            int state = HAND_OPEN;
            double jaw = 0;
            if (k < 16) {
                fist = lerp(rest, headPos, ease(k / 16.0));
                state = k < 12 ? HAND_OPEN : HAND_GRIP;
            } else if (k < 32) {
                fist = lerp(headPos, up, ease((k - 16) / 16.0));
                state = HAND_GRIP;
                jaw = k > 20 ? 0.6 : 0;
            } else if (k < POP) {
                double shake = (k - 32) / 34.0;
                fist = up.add(Math.sin(k * 2.1) * 0.1 * shake, Math.sin(k * 2.9) * 0.06 * shake, Math.cos(k * 2.4) * 0.1 * shake);
                state = HAND_SQUEEZE;
                jaw = 0.6 + 0.4 * shake;
            } else if (k < DROP) {
                fist = up;
                state = HAND_SQUEEZE;
                jaw = 1;
            } else {
                fist = lerp(up, c.gw(-4.0, 6, 3.0), ease((k - DROP) / 10.0));
                state = HAND_OPEN;
            }
            c.golem(0.35, 0.45, jaw);
            c.fists(c.gw(6.5, 6, 3.0), fist, FIST_FWD, hand(state, PALM_IN));

            if (k >= 16 && !released) {
                c.holdFeet = fist.subtract(0, headY, 0);
                if (k >= 32 && k < POP) c.holdFeet = c.holdFeet.add(Math.sin(k * 1.7) * 0.05, 0, Math.cos(k * 2.3) * 0.05);
                c.holdYaw = Cutscene.yawOf(c.gf.scale(-1));
            }
            Vec3 cam = up.add(c.gf.scale(7)).add(c.gl.scale(2)).add(0, 0.8, 0);
            c.cam.ease(k < 16 ? m.add(c.gf.scale(8)).add(c.gl.scale(4)).add(0, 2.5, 0) : cam, k < 16 ? headPos : up, 0.12);

            if (k == 20) c.sound(ModSounds.RAGE.get(), 0.7F);
            if (k == 14) c.sound(ModSounds.GRASP.get(), 0.7F);
            if (k == 26) c.body(new FxPacket(FxPacket.Kind.CRUSH, 90, POP - 26, c.target.getId(), 0, 0.82, 0, ""));
            if (k > 26 && k < POP) {
                double f = (k - 26) / 40.0;
                c.totem.setBlood((int) (f * 70));
                if (k % 8 == 0) c.s.shake(10, (float) (0.8 + f * 1.6));
                if (k == 34 || k == 42 || k == 50 || k == 58) crack(c, 0.55F + (float) f * 0.3F);
                if (k % 2 == 0) Gore.drip(c.level, fist.add(0, -0.5, 0), 0.4 + f, 4);
            }
            if (k == POP) pop();
            if (k > POP && k < DROP && k % 2 == 0) {
                Vec3 neck = c.holdFeet.add(0, c.height * 0.82, 0);
                double pulse = 0.35 + 0.25 * Math.abs(Math.sin(k * 0.7));
                Gore.jet(c.level, neck, new Vec3(0, pulse, 0), 5);
                Gore.drip(c.level, neck, 0.15, 4);
            }
            if (k == POP + 6 || k == POP + 14 || k == POP + 20) {
                Gore.pool(c.level, new Vec3(c.holdFeet.x, m.y, c.holdFeet.z), 1.6F + (k - POP) * 0.05F, 1800);
            }
            if (k == DROP) {
                released = true;
                vy = 0;
                c.sound(ModSounds.CRUSH.get(), 0.9F);
            }
            if (released && !landed) {
                vy -= 0.08;
                Vec3 p = c.holdFeet.add(0, vy, 0);
                if (p.y <= m.y) {
                    p = new Vec3(p.x, m.y, p.z);
                    landed = true;
                    c.holdFeet = p;
                    c.kill();
                    Gore.burst(c.level, p.add(0, 0.5, 0), 0.5, 1.6F);
                    Gore.pool(c.level, p, 2.4F, 1800);
                    c.sound(Cutscene.vanilla("entity.slime.squish"), 0.5F);
                    c.s.shake(10, 1.5F);
                } else {
                    c.holdFeet = p;
                }
            }
            if (k == 124) c.startOutro();
        }

        private void pop() {
            c.loud(Cutscene.vanilla("entity.generic.explode"), 1.3F);
            c.loud(Cutscene.vanilla("entity.slime.squish"), 0.45F);
            c.loud(Cutscene.vanilla("block.bone_block.break"), 0.5F);
            c.sound(ModSounds.CRUSH.get(), 1.2F);
            Gore.burst(c.level, fist, 0.8, 4.5F);
            Gore.mist(c.level, fist, 1.2, 40);
            Gore.chunks(c.level, fist, 16, 0.7);
            c.s.shake(24, 3.0F);
            c.s.flash(3);
            c.screenBlood(1.0F, 110);
            c.totem.setBlood(100);
        }
    }

    // ================================================================ 6. RAILGUN ORBITAL
    static final class Railgun implements Cutscene.Scene, Cleanup {
        private static final int WALK0 = 16, REACH = 28, CARRY = 76, SETDOWN = 88, ASC = 148, CHARGE = 208, DIG = 84;
        private static final double ALTITUDE = 150;
        private final Cutscene c;
        private int radius;
        private boolean terrain, stopped;
        private double walk;
        private Vec3 beamCenter, startPos, flyFrom, flyTo, putDown;
        private int bx, bz, yTop;
        private double minY;
        private int[][] cols;
        private int[] cur;
        private byte[] allowed;
        private long removed;

        Railgun(Cutscene c) { this.c = c; }

        private void init() {
            int cfg = ServerConfig.RAILGUN_RADIUS.get();
            terrain = cfg > 0 && ServerConfig.RAILGUN_TERRAIN.get();
            radius = cfg > 0 ? cfg : 11;
            bx = Mth.floor(c.feet.x / 16.0) * 16 + 8;
            bz = Mth.floor(c.feet.z / 16.0) * 16 + 8;
            int surface = c.groundY(bx, bz);
            beamCenter = new Vec3(bx + 0.5, Math.max(c.feet.y, surface), bz + 0.5);
            minY = c.level.getMinBuildHeight();
            Vec3 pp = c.owner.position();
            Vec3 away = new Vec3(pp.x - beamCenter.x, 0, pp.z - beamCenter.z);
            double pd = Math.sqrt(away.lengthSqr());
            Vec3 safeDir = pd < 1 ? c.dir.scale(-1) : away.scale(1 / pd);
            walk = Math.max(8, (radius + 30) - pd);
            c.gf = safeDir;
            c.gl = new Vec3(safeDir.z, 0, -safeDir.x);
            startPos = pp;
            c.owner.stopRiding();
        }

        @Override
        public void tick(int k) {
            if (k == 0) init();
            if (k < SETDOWN) carryPhase(k);
            else if (k < ASC) ascendPhase(k);
            else if (k < CHARGE) chargePhase(k);
            else firePhase(k - CHARGE);
        }

        private void teleportOwner(Vec3 p) {
            c.owner.connection.teleport(p.x, p.y, p.z, c.owner.getYRot(), c.owner.getXRot());
            c.owner.setDeltaMovement(Vec3.ZERO);
            c.owner.fallDistance = 0;
        }

        /** O golem anda ate o jogador, o apanha na palma da mao e o leva para longe do circulo. */
        private void carryPhase(int k) {
            Vec3 g2 = startPos.subtract(c.gf.scale(3.5));
            int palm = hand(HAND_OPEN, PALM_UP);
            if (k < WALK0) {
                c.speed = 0.25;
                c.goal = new Vec3(g2.x, startPos.y + c.scale, g2.z);
                c.look = c.totem.position().add(c.gf.scale(10));
                c.golem(0.3, 0.3, k > 4 ? 1 : 0);
                c.rest();
                if (k == 4) c.sound(ModSounds.RAGE.get(), 0.6F);
                if (k % 5 == 0) c.s.shake(8, 1.6F);
                c.cam.ease(startPos.add(c.gf.scale(-4)).add(0, 2.2, 0), c.totem.position().add(0, 3, 0), 0.12);
                return;
            }
            Vec3 rest = c.gw(-5.2, 2.5, 1.5);
            Vec3 under = new Vec3(startPos.x, startPos.y + 0.15, startPos.z);
            Vec3 fist;
            if (k < REACH) {
                fist = lerp(rest, under, ease((k - WALK0) / 12.0));
                c.golem(0.55, 0.5, 0);
            } else if (k < CARRY) {
                int w = k - REACH;
                double step = walk * ease(w / (double) (CARRY - REACH));
                Vec3 base = g2.add(c.gf.scale(step));
                c.goal = new Vec3(base.x, c.groundY(base.x, base.z) + c.scale, base.z);
                c.speed = 0.5;
                fist = lerp(under, c.gw(-3.5, 8.0, 5.5), ease(w / 8.0));
                c.golem(0.1, 0.1, 0);
                if (w % 6 == 0) c.s.shake(6, 1.1F);
                if (w % 8 == 0) c.loud(Cutscene.vanilla("entity.iron_golem.step"), 0.4F);
            } else {
                double gy = c.groundY(c.totem.getX() + c.gf.x * 5.5 + c.gl.x * -3.5, c.totem.getZ() + c.gf.z * 5.5 + c.gl.z * -3.5);
                putDown = new Vec3(c.totem.getX() + c.gf.x * 5.5 - c.gl.x * 3.5, gy, c.totem.getZ() + c.gf.z * 5.5 - c.gl.z * 3.5);
                fist = lerp(c.gw(-3.5, 8.0, 5.5), putDown.add(0, 0.15, 0), ease((k - CARRY) / 10.0));
                c.golem(0.35, 0.4, 0);
                if (k == SETDOWN - 1) c.sound(Cutscene.vanilla("entity.iron_golem.step"), 0.5F);
            }
            c.fists(c.gw(6.5, 7, 3.0), fist, FIST_FWD, palm);
            if (k >= REACH) {
                Vec3 at = fist.add(0, 0.3, 0);
                if (k == SETDOWN - 1) at = fist.add(0, 0.05, 0);
                teleportOwner(at);
            }
            c.cam.ease(fist.add(c.gf.scale(-8)).add(c.gl.scale(4)).add(0, 2.5, 0), fist.add(0, 1.0, 0), 0.12);
        }

        /** Jogador no chao, seguro. O golem decola em direcao ao ponto acima do circulo. */
        private void ascendPhase(int k) {
            if (k == SETDOWN) {
                teleportOwner(putDown.add(0, 0.05, 0));
                flyFrom = c.totem.position();
                flyTo = new Vec3(beamCenter.x, beamCenter.y + ALTITUDE, beamCenter.z);
                c.sound(ModSounds.FINAL_CHARGE.get(), 0.6F);
                c.loud(Cutscene.vanilla("entity.firework_rocket.launch"), 0.5F);
                c.s.shake(60, 2.2F);
                c.speed = 1.0;
            }
            double p = ease((k - SETDOWN) / 60.0);
            Vec3 pos = lerp(flyFrom, flyTo, p * p);
            c.goal = pos;
            c.look = new Vec3(beamCenter.x, pos.y, beamCenter.z);
            c.rest();
            c.golem(0.0, -0.25, 0);
            Vec3 feet = pos.subtract(0, c.scale, 0);
            c.particles(ParticleTypes.FLAME, feet, 30, 1.2, 0.15);
            c.particles(ParticleTypes.SOUL_FIRE_FLAME, feet, 18, 1.0, 0.12);
            c.particles(ParticleTypes.LARGE_SMOKE, feet, 12, 1.4, 0.05);
            c.particles(ParticleTypes.CLOUD, feet, 10, 1.6, 0.05);
            c.cam.ease(c.owner.getEyePosition(), pos, 0.2);
        }

        /** Maos juntas, aneis no ceu, marca vermelha no chao: o disparo esta carregando. */
        private void chargePhase(int k) {
            int w = k - ASC;
            if (w == 0) {
                c.goal = flyTo;
                c.look = new Vec3(beamCenter.x, flyTo.y, beamCenter.z);
                VfxEntity.spawn(c.level, VfxType.SKY_SIGIL, flyTo.subtract(0, 1, 0), 15, 70);
                VfxEntity.spawn(c.level, VfxType.SKY_SIGIL, flyTo.subtract(0, 3, 0), 9, 70);
                VfxEntity.spawn(c.level, VfxType.MARK, beamCenter.add(0, 0.1, 0), radius + 2, 80);
                VfxEntity.spawn(c.level, VfxType.SIGIL, beamCenter.add(0, 0.15, 0), radius * 0.8F, 80);
                c.sound(ModSounds.FINAL_CHARGE.get(), 0.9F);
                c.s.fx(FxPacket.screen(FxPacket.Kind.DARKEN, 70, 0.5F, -1));
                c.s.shake(60, 0.8F);
                c.s.say("cutscene_rail", 3);
            }
            if (w == 36) c.loud(ModSounds.FINAL_CHARGE.get(), 1.4F);
            double f = w / 60.0;
            c.golem(0.35, 0.8, 0);
            int palm = hand(HAND_OPEN, PALM_IN);
            Vec3 l = c.gw(1.2 - f * 0.6, 9.5, 5.0), r = c.gw(-1.2 + f * 0.6, 9.5, 5.0);
            c.fists(l, r, palm, palm);
            Vec3 orb = c.gw(0, 9.5, 5.0);
            c.particles(ParticleTypes.END_ROD, orb, 10, 0.6 * (1 - f) + 0.2, 0.15);
            c.particles(ParticleTypes.ELECTRIC_SPARK, orb, 6, 0.9, 0.3);
            double rr = radius * (1 - f) + 1;
            for (int i = 0; i < 6; i++) {
                double a = c.level.getRandom().nextDouble() * Math.PI * 2;
                c.particles(ParticleTypes.END_ROD, beamCenter.add(Math.cos(a) * rr, 0.4, Math.sin(a) * rr), 1, 0.05, 0.12);
            }
            Vec3 cam = flyTo.add(c.gf.scale(42)).add(0, -8, 0);
            c.cam.ease(cam, flyTo.add(0, -22 * f, 0), 0.1);
        }

        private void firePhase(int tau) {
            if (tau == 0) fire();
            if (tau <= DIG) excavate(tau);
            Vec3 ground = beamCenter;
            if (tau < 70) {
                double a = tau * 0.9;
                for (int i = 0; i < 8; i++) {
                    double ang = a + i * Math.PI / 4;
                    double rr = Mth.lerp(Mth.clamp(tau / 22.0, 0, 1), 3.5, radius);
                    c.particles(ParticleTypes.END_ROD, ground.add(Math.cos(ang) * rr, 0.5 + (tau % 5) * 0.4, Math.sin(ang) * rr), 1, 0.05, 0.25);
                }
                c.particles(ParticleTypes.ELECTRIC_SPARK, ground.add(0, 2, 0), 18, radius * 0.5, 0.5);
                c.particles(ParticleTypes.CLOUD, ground.add(0, 1, 0), 10, radius * 0.5, 0.2);
                if (tau % 7 == 0) c.s.flash(2);
            }
            if (tau % 2 == 0 && tau < 70) vaporizeEntities();
            if (tau == 10) c.kill();
            c.golem(-0.15, 0.8, 0.4);
            c.fists(c.gw(1.5, 9.5, 5.5), c.gw(-1.5, 9.5, 5.5), hand(HAND_OPEN, PALM_IN), hand(HAND_OPEN, PALM_IN));
            Vec3 cam = flyTo.add(c.gf.scale(42)).add(0, -8, 0);
            Vec3 mid = new Vec3(beamCenter.x, (beamCenter.y + flyTo.y) * 0.5, beamCenter.z);
            c.cam.ease(cam, lerp(flyTo.add(0, -22, 0), mid, ease(tau / 20.0)), 0.12);
            if (tau == 80) c.startOutro();
        }

        private void fire() {
            c.s.flash(25);
            c.s.shake(110, 3.6F);
            c.s.fx(FxPacket.screen(FxPacket.Kind.DISTORT, 90, 0.8F, -1));
            c.loud(ModSounds.FINAL_BLAST.get(), 1.0F);
            c.loud(Cutscene.vanilla("entity.lightning_bolt.thunder"), 0.5F);
            c.loud(Cutscene.vanilla("entity.warden.sonic_boom"), 0.6F);
            VfxEntity.spawn(c.level, VfxType.RAILGUN, new Vec3(beamCenter.x, minY + 2, beamCenter.z), 3.4F, 90);
            VfxEntity.spawn(c.level, VfxType.VORTEX, beamCenter.add(0, 0.12, 0), radius + 7, 40);
            VfxEntity.spawn(c.level, VfxType.SHOCKRING, beamCenter.add(0, 0.3, 0), radius + 16, 34);
            c.fx(FxPacket.screen(FxPacket.Kind.DISSOLVE, 50, 1.0F, c.target.getId()));
            c.sound(ModSounds.RAGE.get(), 0.5F);
            // preparar a escavacao: uma lista de colunas dentro do circulo
            java.util.List<int[]> list = new java.util.ArrayList<>();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz <= radius * radius) list.add(new int[] {dx, dz});
                }
            }
            cols = list.toArray(new int[0][]);
            cur = new int[cols.length];
            allowed = new byte[cols.length];
            int top = 0;
            for (int[] col : cols) top = Math.max(top, c.groundY(bx + col[0], bz + col[1]));
            yTop = Math.min(c.level.getMaxBuildHeight() - 1, top + 2);
            java.util.Arrays.fill(cur, yTop);
            // outro jogador dentro do circulo? entao o terreno fica intacto
            for (ServerPlayer p : c.level.players()) {
                if (p == c.owner || p.isSpectator()) continue;
                double dx = p.getX() - beamCenter.x, dz = p.getZ() - beamCenter.z;
                if (dx * dx + dz * dz < (radius + 3.0) * (radius + 3.0)) stopped = true;
            }
        }

        /** Evapora as colunas de cima para baixo; o circulo se abre de 3 blocos ate o raio total. */
        private void excavate(int tau) {
            if (!terrain || stopped || cols == null) return;
            double f = Mth.clamp(tau / 46.0, 0, 1);
            int front = (int) Math.floor(yTop - (yTop - minY) * Math.pow(f, 1.3));
            double rad = Mth.lerp(Mth.clamp(tau / 20.0, 0, 1), 3.5, radius);
            int budget = 5000;
            for (int i = 0; i < cols.length && budget > 0; i++) {
                int dx = cols[i][0], dz = cols[i][1];
                if (dx * dx + dz * dz > rad * rad || allowed[i] == 2) continue;
                while (cur[i] >= front && cur[i] >= minY && budget > 0) {
                    BlockPos pos = new BlockPos(bx + dx, cur[i], bz + dz);
                    cur[i]--;
                    BlockState st = c.level.getBlockState(pos);
                    if (st.isAir()) continue;
                    if (allowed[i] == 0) {
                        allowed[i] = (byte) (permitted(pos, st) ? 1 : 2);
                        if (allowed[i] == 2) break;
                    }
                    if (st.is(Blocks.BEDROCK) || st.getDestroySpeed(c.level, pos) < 0) continue;
                    c.level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    budget--;
                    removed++;
                }
            }
        }

        /** Gamerule, protecao de spawn, claims: checados uma vez por coluna, no primeiro bloco solido. */
        private boolean permitted(BlockPos pos, BlockState st) {
            if (!c.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;
            if (!c.owner.mayBuild() || !c.level.mayInteract(c.owner, pos)) return false;
            return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(c.level, pos, st, c.owner));
        }

        private void vaporizeEntities() {
            AABB box = new AABB(beamCenter.x - radius - 1, minY, beamCenter.z - radius - 1,
                    beamCenter.x + radius + 1, c.level.getMaxBuildHeight(), beamCenter.z + radius + 1);
            for (LivingEntity e : c.level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (e instanceof Player || e == c.target || e == c.totem || !e.isAlive() || Allies.isAlly(c.owner, e)) continue;
                double dx = e.getX() - beamCenter.x, dz = e.getZ() - beamCenter.z;
                if (dx * dx + dz * dz > (radius + 0.5) * (radius + 0.5)) continue;
                CombatUtil.damage(c.owner, c.totem, e, 500.0F);
            }
            for (ItemEntity item : c.level.getEntitiesOfClass(ItemEntity.class, box)) item.discard();
            for (ExperienceOrb orb : c.level.getEntitiesOfClass(ExperienceOrb.class, box)) orb.discard();
        }

        @Override
        public void cleanup() {}
    }
}
