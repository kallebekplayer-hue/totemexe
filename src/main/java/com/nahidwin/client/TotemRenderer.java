package com.nahidwin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nahidwin.NahIdWin;
import com.nahidwin.entity.Mood;
import com.nahidwin.entity.TotemAnim;
import com.nahidwin.entity.TotemEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class TotemRenderer extends EntityRenderer<TotemEntity> {
    private static final ResourceLocation BODY = NahIdWin.id("textures/entity/totem.png");
    private static final ResourceLocation EYES = NahIdWin.id("textures/entity/totem_eyes.png");
    private static final ResourceLocation BLOOD = NahIdWin.id("textures/entity/totem_blood.png");

    public TotemRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(TotemEntity totem, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (totem.isHidden()) return;
        TotemAnim anim = totem.getAnim();
        boolean giant = totem.isGiant();
        float t = totem.animTime(partial);
        float age = totem.tickCount + partial;
        float scale = totem.renderScale(partial), spin = 0, lift = giant ? 0 : Mth.sin(age * 0.09F) * 0.08F;

        if (!giant) {
            switch (anim) {
                case AWAKEN -> {
                    float p = Mth.clamp(t / 40, 0, 1);
                    float ease = 1 - (1 - p) * (1 - p) * (1 - p);
                    scale *= 0.3F + 1.0F * ease;
                    spin = 1080 * ease;
                    lift += (ease - 1) * 0.9F;
                }
                case FURY -> scale *= 1.18F;
                case CAST -> lift += Mth.clamp(t / 10, 0, 1) * 0.35F;
                case VICTORY -> {
                    float p = Mth.clamp(t / 20, 0, 1);
                    spin = 360 * p;
                    lift += Mth.sin(p * Mth.PI) * 0.7F;
                }
                case RETURN -> {
                    scale *= Mth.clamp(1 - t / 34, 0.1F, 1);
                    spin = t * 30;
                }
                case PLAY -> {
                    float beat = t % 36;
                    if (beat > 18) spin = 360 * Mth.clamp((beat - 18) / 12, 0, 1);
                    lift += Math.abs(Mth.sin(t * 0.35F)) * 0.25F;
                }
                case NOD -> scale *= 1.1F;
                case ASCEND -> scale *= 1.0F + Mth.clamp(t / 30, 0, 1) * 0.9F;
                default -> {}
            }
            if (totem.getMood() == Mood.FURIOUS) {
                pose.translate(Mth.sin(age * 7) * 0.015F, 0, Mth.cos(age * 9) * 0.015F);
            }
        }

        float yawDeg = Mth.rotLerp(partial, totem.yRotO, totem.getYRot());
        GolemRig.Pose rig = GolemRig.pose(totem, partial, yawDeg);
        if (anim == TotemAnim.ATTACK && !giant) rig.lean += 0.6F * Mth.sin(Mth.clamp(t / 10, 0, 1) * Mth.PI);

        // no espaco nao ha luz do mundo: o golem fica sempre iluminado
        int packed = totem.getY() > totem.level().getMaxBuildHeight() + 100 ? 0xF000F0 : light;

        pose.pushPose();
        pose.translate(0, lift, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yawDeg + spin));
        pose.scale(scale, scale, scale);
        pose.translate(0, -1.0F, 0);                 // o centro do golem fica na posicao da entidade
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        GolemRig.draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(BODY)), packed, 1, 1, 1, 1, rig);
        if (giant || totem.isGlowingEyes()) {
            GolemRig.draw(pose, buffers.getBuffer(RenderType.eyes(EYES)), 0xF000F0, 1, 1, 1, 1, rig);
        }
        int blood = totem.blood();
        if (blood > 0) {
            GolemRig.draw(pose, buffers.getBuffer(RenderType.entityTranslucent(BLOOD)), packed, 1, 1, 1, Math.min(1, blood / 70.0F), rig);
        }
        pose.popPose();
        super.render(totem, yaw, partial, pose, buffers, light);
    }

    @Override
    protected int getBlockLightLevel(TotemEntity totem, BlockPos pos) {
        return totem.isGlowingEyes() || totem.isGiant() ? 15 : Math.max(7, super.getBlockLightLevel(totem, pos));
    }

    @Override
    public ResourceLocation getTextureLocation(TotemEntity totem) {
        return BODY;
    }
}
