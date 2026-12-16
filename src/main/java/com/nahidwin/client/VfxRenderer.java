package com.nahidwin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.nahidwin.NahIdWin;
import com.nahidwin.entity.VfxEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public class VfxRenderer extends EntityRenderer<VfxEntity> {
    public static final ModelLayerLocation HAND_LAYER = new ModelLayerLocation(NahIdWin.id("hand"), "main");
    private static final ResourceLocation SIGIL = NahIdWin.id("textures/entity/sigil.png");
    private static final ResourceLocation MARK = NahIdWin.id("textures/entity/mark.png");
    private static final ResourceLocation RING = NahIdWin.id("textures/entity/ring.png");
    private static final ResourceLocation BEAM = NahIdWin.id("textures/entity/beam.png");
    private static final ResourceLocation HAND = NahIdWin.id("textures/entity/hand.png");
    private static final ResourceLocation BLOOD_TEX = NahIdWin.id("textures/entity/blood.png");
    private static final ResourceLocation VORTEX = NahIdWin.id("textures/entity/vortex.png");
    private static final ResourceLocation STARS = NahIdWin.id("textures/entity/stars.png");
    private static final ResourceLocation EARTH = NahIdWin.id("textures/entity/earth.png");
    private static final ResourceLocation HALO = NahIdWin.id("textures/entity/halo.png");
    private static final ResourceLocation GLOW = NahIdWin.id("textures/entity/glow.png");
    private static final ResourceLocation RAILBEAM = NahIdWin.id("textures/entity/railbeam.png");
    private final ModelPart hand;

    public VfxRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.hand = context.bakeLayer(HAND_LAYER);
    }

    public static LayerDefinition createHandLayer() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder cubes = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2, 0, -2, 4, 12, 4)   // braco
                .texOffs(0, 16).addBox(-4, 12, -1.5F, 8, 5, 3); // palma
        for (int i = 0; i < 4; i++) {
            cubes.texOffs(24, 0).addBox(-4 + i * 2.15F, 17, -1, 1.5F, 6, 2); // dedos
        }
        mesh.getRoot().addOrReplaceChild("hand", cubes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void render(VfxEntity fx, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = fx.tickCount + partial;
        float life = Math.max(1, fx.life());
        float fade = Mth.clamp(Math.min(age / 6, (life - age) / 8), 0, 1);
        float r = fx.radius();
        pose.pushPose();
        switch (fx.vfxType()) {
            case SIGIL -> {
                pose.mulPose(Axis.YP.rotationDegrees(age * 6));
                flat(pose, buffers, SIGIL, r * (0.4F + 0.6F * Mth.clamp(age / 8, 0, 1)), 0, fade);
            }
            case SKY_SIGIL -> {
                pose.mulPose(Axis.YP.rotationDegrees(age * (r > 10 ? 1.5F : -4)));
                flat(pose, buffers, SIGIL, r * Mth.clamp(age / 30, 0.05F, 1), 0, fade);
            }
            case MARK -> flat(pose, buffers, MARK, r, 0.04F, fade * 0.85F);
            case SHOCKRING -> {
                float p = Mth.clamp(age / life, 0, 1);
                flat(pose, buffers, RING, Math.max(0.1F, r * p), 0.1F, 1 - p * p);
            }
            case BEAM -> {
                float width = r * (0.6F + 0.4F * Mth.sin(age * 1.5F)) * fade;
                pose.mulPose(Axis.YP.rotationDegrees(age * 12));
                for (int i = 0; i < 4; i++) {
                    pose.mulPose(Axis.YP.rotationDegrees(45));
                    pillar(pose, buffers, width, 48, fade * 0.75F);
                }
            }
            case HAND -> {
                float rise = Mth.clamp(Math.min(age / 8, (life - age) / 8), 0, 1);
                float height = r * 1.45F; // altura do modelo = 23/16 blocos
                pose.translate(0, (rise - 1) * height, 0);
                pose.mulPose(Axis.YP.rotationDegrees((fx.getId() * 77) % 360 + Mth.sin(age * 0.2F) * 12));
                pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 0.3F + fx.getId()) * 8));
                pose.scale(r, r, r);
                hand.render(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(HAND)),
                        0xF000F0, OverlayTexture.NO_OVERLAY);
            }
            case CAMERA -> {}
            case SPACE -> space(pose, buffers, age);
            case RAILGUN -> railgun(pose, buffers, age, r, fade);
            case VORTEX -> {
                pose.mulPose(Axis.YP.rotationDegrees(age * 14));
                flat(pose, buffers, VORTEX, r * Mth.clamp(age / 6, 0.1F, 1), 0.06F, fade);
            }
            case BLOOD -> {
                float grow = 1 - (float) Math.pow(1 - Mth.clamp(age / 14, 0.05F, 1), 3);
                float a = Mth.clamp(Math.min(1, (life - age) / 60.0F), 0, 1);
                pose.mulPose(Axis.YP.rotationDegrees(fx.getYRot()));
                VertexConsumer c = buffers.getBuffer(RenderType.entityTranslucent(BLOOD_TEX));
                PoseStack.Pose pp = pose.last();
                float s = r * grow;
                lit(c, pp, -s, 0.03F, -s, 0, 0, a, light);
                lit(c, pp, -s, 0.03F, s, 0, 1, a, light);
                lit(c, pp, s, 0.03F, s, 1, 1, a, light);
                lit(c, pp, s, 0.03F, -s, 1, 0, a, light);
            }
            case GORE -> {
                pose.mulPose(Axis.YP.rotationDegrees(age * 23 + fx.getId() * 41));
                pose.mulPose(Axis.XP.rotationDegrees(age * 31));
                float sz = Math.max(0.1F, r);
                pose.scale(sz, sz, sz);
                pose.translate(-0.5F, -0.5F, -0.5F);
                Minecraft.getInstance().getBlockRenderer()
                        .renderSingleBlock(fx.block(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
            case FLOATING_BLOCK -> {
                float p = age / life;
                pose.translate(0, Mth.sin(p * Mth.PI) * 1.8F, 0);
                pose.mulPose(Axis.YP.rotationDegrees(age * 9 + fx.getId() * 31));
                pose.mulPose(Axis.XP.rotationDegrees(age * 7));
                pose.scale(0.45F, 0.45F, 0.45F);
                pose.translate(-0.5F, -0.5F, -0.5F);
                Minecraft.getInstance().getBlockRenderer()
                        .renderSingleBlock(fx.block(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }
        }
        pose.popPose();
    }


    private static void lit(VertexConsumer c, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                            float alpha, int light) {
        c.addVertex(pose, x, y, z).setColor(0.8F, 0.8F, 0.8F, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    // ---------------------------------------------------------------- espaco
    /** Cupula de estrelas, a Terra iluminada pelo sol e o brilho do sol, tudo em volta da camera. */
    private void space(PoseStack pose, MultiBufferSource buffers, float age) {
        Minecraft mc = Minecraft.getInstance();
        float far = mc.options.getEffectiveRenderDistance() * 16 * 4 * 0.85F;
        float f = Math.min(1.0F, far / 520.0F);
        sphere(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(STARS)), 400 * f, 40, 20, null, 0);

        float cx = 30 * f, cy = -110 * f, cz = 120 * f, radius = 90 * f;
        float[] sun = {-0.7F, 0.25F, 0.65F};
        float sl = Mth.sqrt(sun[0] * sun[0] + sun[1] * sun[1] + sun[2] * sun[2]);
        sun = new float[] {sun[0] / sl, sun[1] / sl, sun[2] / sl};
        pose.pushPose();
        pose.translate(cx, cy, cz);
        sphere(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(EARTH)), radius, 64, 32, sun, age * 0.0004F);
        pose.popPose();

        Quaternionf cam = mc.gameRenderer.getMainCamera().rotation();
        float d = Mth.sqrt(cx * cx + cy * cy + cz * cz);
        float silhouette = radius / Mth.sqrt(Math.max(0.05F, 1 - (radius * radius) / (d * d)));
        pose.pushPose();
        pose.translate(cx, cy, cz);
        pose.mulPose(cam);
        billboard(pose, buffers.getBuffer(RenderType.eyes(HALO)), silhouette / 0.86F, 1.0F);
        pose.popPose();

        pose.pushPose();
        pose.translate(sun[0] * 350 * f, sun[1] * 350 * f, sun[2] * 350 * f);
        pose.mulPose(cam);
        billboard(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 90 * f, 1.0F);
        billboard(pose, buffers.getBuffer(RenderType.eyes(GLOW)), 28 * f, 1.0F);
        pose.popPose();
    }

    private static void billboard(PoseStack pose, VertexConsumer c, float s, float alpha) {
        PoseStack.Pose p = pose.last();
        vertex(c, p, -s, -s, 0, 0, 1, alpha);
        vertex(c, p, -s, s, 0, 0, 0, alpha);
        vertex(c, p, s, s, 0, 1, 0, alpha);
        vertex(c, p, s, -s, 0, 1, 1, alpha);
    }

    /** Esfera com UV equirretangular; com sun != null aplica luz difusa por vertice. */
    private static void sphere(PoseStack pose, VertexConsumer c, float r, int seg, int rings, float[] sun, float uOff) {
        PoseStack.Pose p = pose.last();
        for (int i = 0; i < rings; i++) {
            for (int j = 0; j < seg; j++) {
                sphereVertex(c, p, r, i, j, seg, rings, sun, uOff);
                sphereVertex(c, p, r, i, j + 1, seg, rings, sun, uOff);
                sphereVertex(c, p, r, i + 1, j + 1, seg, rings, sun, uOff);
                sphereVertex(c, p, r, i + 1, j, seg, rings, sun, uOff);
            }
        }
    }

    private static void sphereVertex(VertexConsumer c, PoseStack.Pose p, float r, int i, int j, int seg, int rings,
                                     float[] sun, float uOff) {
        float lat = Mth.PI * (0.5F - (float) i / rings), lon = Mth.TWO_PI * j / seg;
        float nx = Mth.cos(lat) * Mth.cos(lon), ny = Mth.sin(lat), nz = Mth.cos(lat) * Mth.sin(lon);
        float shade = 1.0F;
        if (sun != null) {
            float dot = nx * sun[0] + ny * sun[1] + nz * sun[2];
            shade = (float) Math.pow(Math.max(0.05F, dot * 0.9F + 0.1F), 0.75);
        }
        c.addVertex(p, nx * r, ny * r, nz * r).setColor(shade, shade, shade * 1.03F, 1.0F)
                .setUv((float) j / seg + uOff, (float) i / rings)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, nx, ny, nz);
    }

    // ---------------------------------------------------------------- railgun orbital
    private void railgun(PoseStack pose, MultiBufferSource buffers, float age, float r, float fade) {
        float pulse = 1 + 0.06F * Mth.sin(age * 1.7F);
        float scroll = -age * 0.35F;
        float a = fade;
        column(pose, buffers.getBuffer(RenderType.eyes(RAILBEAM)), r * pulse, 0, scroll, 1, 1, 1, a);
        column(pose, buffers.getBuffer(RenderType.eyes(RAILBEAM)), r * 1.05F, r * 0.07F, scroll * 1.1F, 1.0F, 0.12F, 0.12F, a * 0.8F);
        column(pose, buffers.getBuffer(RenderType.eyes(RAILBEAM)), r * 1.05F, -r * 0.07F, scroll * 0.9F, 0.15F, 0.3F, 1.0F, a * 0.8F);
        column(pose, buffers.getBuffer(RenderType.eyes(RAILBEAM)), r * 1.7F, 0, scroll * 0.6F, 0.5F, 1.0F, 0.7F, a * 0.28F);
    }

    private static void column(PoseStack pose, VertexConsumer c, float r, float xOff, float scroll,
                               float cr, float cg, float cb, float alpha) {
        PoseStack.Pose p = pose.last();
        int seg = 28;
        float h = 900, v1 = h / 10.0F;
        for (int j = 0; j < seg; j++) {
            float a0 = Mth.TWO_PI * j / seg, a1 = Mth.TWO_PI * (j + 1) / seg;
            float x0 = Mth.cos(a0) * r + xOff, z0 = Mth.sin(a0) * r, x1 = Mth.cos(a1) * r + xOff, z1 = Mth.sin(a1) * r;
            colored(c, p, x0, 0, z0, 0.4F, scroll + v1, cr, cg, cb, alpha);
            colored(c, p, x1, 0, z1, 0.6F, scroll + v1, cr, cg, cb, alpha);
            colored(c, p, x1, h, z1, 0.6F, scroll, cr, cg, cb, alpha);
            colored(c, p, x0, h, z0, 0.4F, scroll, cr, cg, cb, alpha);
        }
    }

    private static void colored(VertexConsumer c, PoseStack.Pose p, float x, float y, float z, float u, float v,
                                float r, float g, float b, float a) {
        c.addVertex(p, x, y, z).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 1, 0);
    }

    private static void flat(PoseStack pose, MultiBufferSource buffers, ResourceLocation texture,
                             float r, float y, float alpha) {
        VertexConsumer c = buffers.getBuffer(RenderType.entityTranslucentEmissive(texture));
        PoseStack.Pose p = pose.last();
        vertex(c, p, -r, y, -r, 0, 0, alpha);
        vertex(c, p, -r, y, r, 0, 1, alpha);
        vertex(c, p, r, y, r, 1, 1, alpha);
        vertex(c, p, r, y, -r, 1, 0, alpha);
    }

    private static void pillar(PoseStack pose, MultiBufferSource buffers, float width, float height, float alpha) {
        VertexConsumer c = buffers.getBuffer(RenderType.entityTranslucentEmissive(BEAM));
        PoseStack.Pose p = pose.last();
        vertex(c, p, -width, 0, 0, 0, 1, alpha);
        vertex(c, p, width, 0, 0, 1, 1, alpha);
        vertex(c, p, width, height, 0, 1, 0, alpha);
        vertex(c, p, -width, height, 0, 0, 0, alpha);
    }

    private static void vertex(VertexConsumer c, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, float alpha) {
        c.addVertex(pose, x, y, z)
                .setColor(1.0F, 1.0F, 1.0F, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(pose, 0, 1, 0);
    }

    @Override
    public ResourceLocation getTextureLocation(VfxEntity fx) {
        return SIGIL;
    }
}
