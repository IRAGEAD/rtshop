package com.rtshop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rtshop.arrow.FirstFlameArrow;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * 4.0.0 날아가는 최초의 불꽃: 흰 금빛 화살 그림을 늘 밝게 (밤 · 동굴에서도 빛나 보이게). 꼬리 불티는 엔티티가 그린다.
 * 4.4.1 (사용자 12-09 18:4x 답 그림 「나 · 태양」): 화살을 감싸는 작은 해 — 늘 카메라를 보는 빛 (더해져 빛나는 그림, 천천히 돎).
 */
public class FirstFlameRenderer extends ArrowRenderer<FirstFlameArrow> {
    private static final ResourceLocation TEX = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow/first_flame.png");
    private static final ResourceLocation SUN = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow/first_flame_sun.png");
    /** 작은 해의 반지름 (칸). */
    public static final float SUN_SIZE = 0.6F;
    public static volatile int sunDrawnForTest;

    public FirstFlameRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(FirstFlameArrow e) {
        return TEX;
    }

    @Override
    protected int getBlockLightLevel(FirstFlameArrow e, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(FirstFlameArrow e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(e, yaw, partial, pose, buffers, light);
        pose.pushPose();
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.mulPose(Axis.ZP.rotationDegrees((e.tickCount + partial) * 7.0F));
        float pulse = 1.0F + 0.08F * (float) Math.sin((e.tickCount + partial) * 0.9F);
        float s = SUN_SIZE * pulse;
        PoseStack.Pose last = pose.last();
        Matrix4f m = last.pose();
        Matrix3f n = last.normal();
        VertexConsumer vc = buffers.getBuffer(RenderType.eyes(SUN));
        vertex(vc, m, n, -s, -s, 0, 1);
        vertex(vc, m, n, s, -s, 1, 1);
        vertex(vc, m, n, s, s, 1, 0);
        vertex(vc, m, n, -s, s, 0, 0);
        pose.popPose();
        sunDrawnForTest++;
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float u, float v) {
        vc.vertex(m, x, y, 0.0F).color(255, 255, 255, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(0xF000F0).normal(n, 0.0F, 1.0F, 0.0F).endVertex();
    }
}
