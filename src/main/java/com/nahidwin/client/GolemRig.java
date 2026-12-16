package com.nahidwin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Modelo do golem desenhado cubo a cubo (sem ModelPart), em pixels (1/16 de bloco), com os pes em y=0.
 * Local: +X = esquerda do golem, +Y = cima, +Z = frente. O layout de textura (128x128) espelha
 * tools/gerar_texturas_golem.py. Os bracos sao dois segmentos resolvidos por cinematica inversa:
 * no modo gigante o servidor manda onde cada punho deve estar.
 */
public final class GolemRig {
    private record Cube(int u, int v, int w, int h, int d) {}

    private static final Cube SKULL = new Cube(0, 0, 8, 5, 8), JAW = new Cube(0, 13, 8, 3, 8),
            CREST = new Cube(0, 24, 2, 2, 8), EAR = new Cube(0, 34, 1, 3, 3),
            TORSO = new Cube(32, 0, 12, 12, 7), HIPS = new Cube(32, 19, 10, 4, 6),
            LEG = new Cube(70, 0, 4, 8, 4), PAD = new Cube(70, 12, 6, 4, 6),
            LIMB = new Cube(86, 0, 4, 8, 4), ELBOW = new Cube(86, 12, 5, 5, 5),
            FIST = new Cube(102, 0, 6, 6, 6), FINGER = new Cube(102, 12, 2, 4, 2);

    private static final float UPPER = 12, LOWER = 12;
    private static final float SHOULDER_X = 9, SHOULDER_Y = 22.5F;

    /** Tudo que muda de um quadro para o outro. */
    public static final class Pose {
        float headPitch, headYaw, headRoll, jaw, twist, lean, legL, legR;
        // bracos: alvo do punho no espaco do tronco (pixels)
        final Vector3f fistL = new Vector3f(), fistR = new Vector3f();
        int handL, handR;
    }

    // ---------------------------------------------------------------- poses
    public static Pose pose(TotemEntity e, float partial, float yawDeg) {
        Pose p = new Pose();
        float age = e.tickCount + partial;
        if (e.isGiant()) {
            float scale = Math.max(0.05F, e.renderScale(partial));
            p.lean = e.renderLean(partial);
            p.headPitch = e.renderPitch(partial);
            p.jaw = e.renderJaw(partial);
            p.legL = Mth.sin(age * 0.05F) * 0.02F;
            p.legR = -p.legL;
            toTrunk(p.fistL, e.renderFistL(partial), yawDeg, scale, p.lean);
            toTrunk(p.fistR, e.renderFistR(partial), yawDeg, scale, p.lean);
            p.handL = e.handL();
            p.handR = e.handR();
            return p;
        }
        small(p, e.getAnim(), e.animTime(partial), age);
        p.jaw = Math.max(p.jaw, e.renderJaw(partial));
        return p;
    }

    private static void toTrunk(Vector3f out, Vector3f worldOffset, float yawDeg, float scale, float lean) {
        out.set(worldOffset).rotateY(yawDeg * Mth.DEG_TO_RAD).mul(16.0F / scale);
        out.y += 16;
        out.sub(0, 12, 0).rotateX(-lean).add(0, 12, 0);
    }

    private static void arm(Pose p, boolean left, float pitch, float roll, float ext) {
        float side = left ? 1 : -1;
        float cp = Mth.cos(pitch), sp = Mth.sin(pitch), cr = Mth.cos(roll), sr = Mth.sin(roll);
        Vector3f dir = new Vector3f(side * sr, -cr * cp, cr * sp).normalize();
        Vector3f t = new Vector3f(side * SHOULDER_X, SHOULDER_Y, 0).add(dir.mul(ext * (UPPER + LOWER)));
        (left ? p.fistL : p.fistR).set(t);
        if (left) p.handL = TotemEntity.hand(TotemEntity.HAND_FIST, TotemEntity.PALM_FWD);
        else p.handR = TotemEntity.hand(TotemEntity.HAND_FIST, TotemEntity.PALM_FWD);
    }

    /** Totem pequeno: as animacoes antigas, agora com bracos, pernas e boca. */
    private static void small(Pose p, TotemAnim anim, float t, float age) {
        float breathe = Mth.sin(age * 0.1F);
        float lp = 0, lr = 0.35F + breathe * 0.1F, rp = 0, rr = lr, le = 0.85F, re = 0.85F;
        p.legL = Mth.sin(age * 0.12F) * 0.15F;
        p.legR = -p.legL;
        switch (anim) {
            case AWAKEN -> {
                float raise = Mth.clamp((t - 25) / 20, 0, 1);
                p.headPitch = (1 - raise) * 0.7F;
                lr = rr = Mth.lerp(raise, 0.05F, 2.0F);
                le = re = 0.95F;
            }
            case FLOAT -> p.headRoll = Mth.sin(age * 0.05F) * 0.08F;
            case OBSERVE -> {
                p.headYaw = Mth.sin(t * 0.09F) * 0.75F;
                p.headPitch = 0.12F;
            }
            case ANNOYED -> {
                lp = rp = 1.2F;
                lr = rr = -0.5F;
                le = re = 0.55F;
                p.headRoll = 0.22F;
                p.headYaw = Mth.sin(t * 1.3F) * 0.18F;
            }
            case FURY -> {
                float j = Mth.sin(age * 2.9F) * 0.12F;
                lr = 2.3F + j;
                rr = 2.3F - j;
                le = re = 1.0F;
                p.headPitch = -0.2F;
                p.headRoll = j;
                p.twist = j * 0.5F;
                p.jaw = 0.35F + Math.abs(j) * 1.5F;
            }
            case ATTACK -> {
                float sw = Mth.sin(Mth.clamp(t / 10, 0, 1) * Mth.PI);
                rp = 2.6F * sw;
                rr = 0.3F;
                re = 1.0F;
                lp = -0.7F * sw;
                p.twist = -0.5F * sw;
                p.headPitch = 0.3F * sw;
                p.jaw = 0.5F * sw;
            }
            case CAST -> {
                float lift = Mth.clamp(t / 8, 0, 1);
                lp = rp = 2.9F * lift;
                lr = rr = 0.2F;
                le = re = 1.0F;
                p.headPitch = -0.35F * lift;
                p.jaw = 0.25F * lift;
            }
            case VICTORY -> {
                rr = 2.9F;
                lr = 0.8F;
                re = 1.0F;
                p.headPitch = -0.3F;
                p.jaw = 0.4F;
            }
            case TAUNT -> {
                p.headRoll = -0.35F;
                rp = 1.5F + Mth.sin(t * 0.8F) * 0.45F;
                rr = 0.1F;
                lr = 0.9F;
                p.jaw = 0.2F + 0.2F * Math.max(0, Mth.sin(t * 0.8F));
            }
            case RETURN -> lr = rr = 1.4F;
            case STARE -> {
                p.headRoll = Mth.sin(t * 0.12F) * 0.3F;
                p.headPitch = -0.08F;
            }
            case PLAY -> {
                float beat = t % 36;
                if (beat < 18) {
                    lp = rp = 2.5F;
                    lr = rr = -0.35F;
                    le = re = 0.45F;
                    p.headPitch = 0.2F;
                } else {
                    lr = rr = 2.2F + Mth.sin(t * 1.1F) * 0.4F;
                    p.headRoll = Mth.sin(t * 0.7F) * 0.35F;
                    p.jaw = 0.4F;
                }
            }
            case LOOK -> {
                rp = 1.55F;
                rr = 0;
                re = 1.0F;
                p.headRoll = 0.18F;
            }
            case NOD -> p.headPitch = Math.max(0, Mth.sin(t * 0.55F)) * 0.6F;
            case ASCEND -> {
                float lift = Mth.clamp(t / 20, 0, 1);
                lr = rr = 2.6F * lift;
                p.headPitch = 0.45F * lift;
                p.jaw = 0.3F * lift;
            }
            case GIANT -> {}
        }
        arm(p, true, lp, lr, le);
        arm(p, false, rp, rr, re);
    }

    // ---------------------------------------------------------------- desenho
    public static void draw(PoseStack ps, VertexConsumer vc, int light, float r, float g, float b, float a, Pose p) {
        C c = new C(vc, light, r, g, b, a);
        leg(ps, c, 2.5F, p.legL);
        leg(ps, c, -2.5F, p.legR);
        box(ps, c, HIPS, -5, 8, -3, 5, 12, 3);

        ps.pushPose();
        ps.translate(0, 12, 0);
        ps.mulPose(Axis.XP.rotation(p.lean));
        ps.mulPose(Axis.YP.rotation(p.twist));
        ps.translate(0, -12, 0);

        box(ps, c, TORSO, -6, 12, -3.5F, 6, 24, 3.5F);
        box(ps, c, PAD, 6, 21, -3, 12, 25, 3);
        box(ps, c, PAD, -12, 21, -3, -6, 25, 3);

        // cabeca
        ps.pushPose();
        ps.translate(0, 24, 0);
        ps.mulPose(Axis.XP.rotation(p.headPitch));
        ps.mulPose(Axis.ZP.rotation(p.headRoll));
        ps.mulPose(Axis.YP.rotation(p.headYaw));
        box(ps, c, SKULL, -4, 3, -4, 4, 8, 4);
        box(ps, c, CREST, -1, 8, -4, 1, 10, 4);
        box(ps, c, EAR, 4, 3.5F, -1.5F, 5, 6.5F, 1.5F);
        box(ps, c, EAR, -5, 3.5F, -1.5F, -4, 6.5F, 1.5F);
        ps.pushPose();
        ps.translate(0, 3, -3.5F);
        ps.mulPose(Axis.XP.rotation(p.jaw * 0.65F));
        ps.translate(0, -3, 3.5F);
        box(ps, c, JAW, -4, 0, -4, 4, 3, 4);
        ps.popPose();
        ps.popPose();

        limbs(ps, c, true, p.fistL, p.handL);
        limbs(ps, c, false, p.fistR, p.handR);
        ps.popPose();
    }

    private static void leg(PoseStack ps, C c, float x, float swing) {
        ps.pushPose();
        ps.translate(x, 8, 0);
        ps.mulPose(Axis.XP.rotation(swing));
        box(ps, c, LEG, -2, -8, -2, 2, 0, 2);
        ps.popPose();
    }

    private static void limbs(PoseStack ps, C c, boolean left, Vector3f target, int handBits) {
        float side = left ? 1 : -1;
        Vector3f s = new Vector3f(side * SHOULDER_X, SHOULDER_Y, 0);
        Vector3f d = new Vector3f(target).sub(s);
        float dist = d.length();
        float max = UPPER + LOWER - 0.05F;
        if (dist < 1.5F) {
            d.set(0, -1, 0).mul(1.5F);
            dist = 1.5F;
        } else if (dist > max) {
            d.mul(max / dist);
            dist = max;
        }
        Vector3f t = new Vector3f(s).add(d);
        Vector3f u = new Vector3f(d).div(dist);
        float half = dist / 2;
        float h = (float) Math.sqrt(Math.max(0, UPPER * UPPER - half * half));
        Vector3f pole = new Vector3f(side * 0.5F, -0.5F, -0.9F);
        pole.sub(new Vector3f(u).mul(pole.dot(u)));
        if (pole.lengthSquared() < 1.0E-4F) pole.set(0, 0, -1);
        pole.normalize();
        Vector3f e = new Vector3f(s).add(new Vector3f(u).mul(half)).add(new Vector3f(pole).mul(h));

        segment(ps, c, s, e, 4.4F);
        ps.pushPose();
        ps.translate(e.x, e.y, e.z);
        box(ps, c, ELBOW, -2.5F, -2.5F, -2.5F, 2.5F, 2.5F, 2.5F);
        ps.popPose();
        segment(ps, c, e, t, 4.0F);
        hand(ps, c, t, new Vector3f(t).sub(e).normalize(), side, handBits);
    }

    private static void segment(PoseStack ps, C c, Vector3f a, Vector3f b, float thick) {
        Vector3f d = new Vector3f(b).sub(a);
        float len = d.length();
        if (len < 1.0E-3F) return;
        ps.pushPose();
        ps.translate(a.x, a.y, a.z);
        ps.mulPose(new Quaternionf().rotationTo(0, -1, 0, d.x / len, d.y / len, d.z / len));
        box(ps, c, LIMB, -thick / 2, -len, -thick / 2, thick / 2, 0, thick / 2);
        ps.popPose();
    }

    private static void hand(PoseStack ps, C c, Vector3f wrist, Vector3f f, float side, int bits) {
        int state = bits & 3, palm = bits >> 2 & 3;
        Vector3f hint = switch (palm) {
            case TotemEntity.PALM_DOWN -> new Vector3f(0, -1, 0);
            case TotemEntity.PALM_UP -> new Vector3f(0, 1, 0);
            case TotemEntity.PALM_IN -> new Vector3f(-side, 0, 0);
            default -> new Vector3f(0, 0, 1);
        };
        Quaternionf q = new Quaternionf().rotationTo(0, -1, 0, f.x, f.y, f.z);
        Vector3f z0 = new Vector3f(0, 0, 1).rotate(q);
        Vector3f proj = new Vector3f(hint).sub(new Vector3f(f).mul(hint.dot(f)));
        float roll = 0;
        if (proj.lengthSquared() > 0.04F) {
            proj.normalize();
            roll = (float) Math.atan2(f.dot(new Vector3f(z0).cross(proj)), z0.dot(proj));
        }
        float curl, hz, len;
        switch (state) {
            case TotemEntity.HAND_OPEN -> { curl = 0.0F; hz = 1.6F; len = 4.0F; }
            case TotemEntity.HAND_GRIP -> { curl = 0.55F; hz = 2.6F; len = 5.0F; }
            case TotemEntity.HAND_SQUEEZE -> { curl = 0.95F; hz = 3.2F; len = 5.5F; }
            default -> { curl = 1.0F; hz = 3.0F; len = 6.0F; }
        }
        ps.pushPose();
        ps.translate(wrist.x, wrist.y, wrist.z);
        ps.mulPose(q);
        ps.mulPose(new Quaternionf().rotateY(-roll));
        box(ps, c, FIST, -3, -len, -hz, 3, 0, hz);
        for (int i = 0; i < 4; i++) {
            ps.pushPose();
            ps.translate(-2.25F + i * 1.5F, -len, hz - 0.8F);
            ps.mulPose(Axis.ZP.rotation((i - 1.5F) * 0.09F * (state == TotemEntity.HAND_GRIP ? 2 : 0)));
            ps.mulPose(Axis.XP.rotation(-curl * 1.25F));
            box(ps, c, FINGER, -0.75F, -3, -0.75F, 0.75F, 0, 0.75F);
            ps.translate(0, -3, 0);
            ps.mulPose(Axis.XP.rotation(-curl * 1.45F));
            box(ps, c, FINGER, -0.7F, -2.6F, -0.7F, 0.7F, 0, 0.7F);
            ps.popPose();
        }
        // polegar
        ps.pushPose();
        ps.translate(side * -3.4F, -1.2F, hz - 1.0F);
        ps.mulPose(Axis.ZP.rotation(side * (0.5F - curl * 0.3F)));
        ps.mulPose(Axis.XP.rotation(-curl * 0.7F));
        box(ps, c, FINGER, -0.8F, -3, -0.8F, 0.8F, 0, 0.8F);
        ps.popPose();
        ps.popPose();
    }

    // ---------------------------------------------------------------- cubo com UV classico
    private record C(VertexConsumer vc, int light, float r, float g, float b, float a) {}

    private static void box(PoseStack ps, C c, Cube k, float x0, float y0, float z0, float x1, float y1, float z1) {
        PoseStack.Pose pp = ps.last();
        int u = k.u, v = k.v, w = k.w, h = k.h, d = k.d;
        // frente (+Z)
        quad(pp, c, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1, u + d, v + d, u + d + w, v + d + h, 0, 0, 1);
        // costas (-Z)
        quad(pp, c, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0, u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h, 0, 0, -1);
        // esquerda do golem (+X)
        quad(pp, c, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1, u + d + w, v + d, u + 2 * d + w, v + d + h, 1, 0, 0);
        // direita do golem (-X)
        quad(pp, c, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0, u, v + d, u + d, v + d + h, -1, 0, 0);
        // topo
        quad(pp, c, x1, y1, z1, x0, y1, z1, x0, y1, z0, x1, y1, z0, u + d, v, u + d + w, v + d, 0, 1, 0);
        // base
        quad(pp, c, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, u + d + w, v, u + d + 2 * w, v + d, 0, -1, 0);
    }

    private static void quad(PoseStack.Pose pp, C c,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        float s = 1.0F / 128.0F;
        vert(pp, c, ax, ay, az, u0 * s, v0 * s, nx, ny, nz);
        vert(pp, c, bx, by, bz, u1 * s, v0 * s, nx, ny, nz);
        vert(pp, c, cx, cy, cz, u1 * s, v1 * s, nx, ny, nz);
        vert(pp, c, dx, dy, dz, u0 * s, v1 * s, nx, ny, nz);
    }

    private static void vert(PoseStack.Pose pp, C c, float x, float y, float z, float u, float v,
                             float nx, float ny, float nz) {
        c.vc.addVertex(pp, x, y, z).setColor(c.r, c.g, c.b, c.a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(c.light).setNormal(pp, nx, ny, nz);
    }

    private GolemRig() {}
}
