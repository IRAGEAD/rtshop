package com.rtshop.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rtshop.arrow.ArrowMine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * 4.4.0 지뢰 (답: 그림 가 납작 원반 · 보이기 ㄱ 「거의 안 보임」): 누구에게나 바닥에 붙은 납작하고 어두운 판 (반 칸 · 1/16칸 높이) 으로만 보이고,
 * 묻은 사람과 파티원에게만 가운데 붉은 점이 깜빡 (작동하면 0.5초마다, 작동 전에는 빠르게).
 */
public class MineRenderer extends EntityRenderer<ArrowMine> {
    private static final ResourceLocation PLATE = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow_mine.png");
    private static final ResourceLocation DOT = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow_mine_dot.png");

    public MineRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0F;
    }

    @Override
    public void render(ArrowMine m, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((m.getId() * 37) % 360));
        flat(pose, buffers.getBuffer(RenderType.entityCutout(PLATE)), light, 0.25F, 0.012F);
        if (mine(m)) {
            boolean on = m.armed() ? (m.age() / 10) % 2 == 0 : (m.age() / 3) % 2 == 0;
            if (on) flat(pose, buffers.getBuffer(RenderType.entityCutout(DOT)), LightTexture.FULL_BRIGHT, 0.05F, 0.02F);
        }
        pose.popPose();
        super.render(m, yaw, partialTick, pose, buffers, light);
    }

    /** 묻은 사람이거나 그 파티원인가 (화면 쪽: 파티 목록). */
    static boolean mine(ArrowMine m) {
        Minecraft mc = Minecraft.getInstance();
        UUID o = m.owner();
        if (o == null || mc.player == null) return false;
        if (o.equals(mc.player.getUUID())) return true;
        for (PartyClient.Member mem : PartyClient.members) {
            if (o.equals(mem.id)) return true;
        }
        return false;
    }

    private static void flat(PoseStack pose, VertexConsumer vc, int light, float half, float y) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        vc.vertex(m, -half, y, -half).color(255, 255, 255, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, -half, y, half).color(255, 255, 255, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, half, y, half).color(255, 255, 255, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        vc.vertex(m, half, y, -half).color(255, 255, 255, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(ArrowMine m) {
        return PLATE;
    }
}
