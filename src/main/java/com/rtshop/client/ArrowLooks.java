package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.EffectArrowItem;
import com.rtshop.net.StoryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.4.0 화살의 모습 (화면 쪽): 사람 몸에 꽂힌 효과 화살의 색 띠 · 남이 당기는 활의 화살 (서버 StuckArrows 가 보냄).
 */
public final class ArrowLooks {
    private ArrowLooks() {
    }

    /** 엔티티 번호 → 몸에 꽂힌 화살 (차례, −1 = 바닐라). */
    static final Map<Integer, int[]> STUCK = new ConcurrentHashMap<>();
    /** 엔티티 번호 → 당기는 활의 화살 종류. */
    static final Map<Integer, Integer> DRAWING = new ConcurrentHashMap<>();

    static void receive(int kind, String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        int id = o.get("id").getAsInt();
        if (kind == StoryPacket.STUCK) {
            JsonArray a = o.getAsJsonArray("k");
            int[] k = new int[a.size()];
            for (int i = 0; i < k.length; i++) k[i] = a.get(i).getAsInt();
            if (k.length == 0) STUCK.remove(id);
            else STUCK.put(id, k);
        } else {
            int k = o.get("k").getAsInt();
            if (k < 0) DRAWING.remove(id);
            else DRAWING.put(id, k);
        }
    }

    /** 이 사람이 지금 당기는 활에 걸린 효과 화살 (나는 가방에서, 남은 서버가 알려 준 것), 없으면 null. */
    public static ArrowKind drawing(LivingEntity e, ItemStack bow) {
        if (e == null) return null;
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player) {
            ItemStack ammo = mc.player.getProjectile(bow);
            return ammo.getItem() instanceof EffectArrowItem ei ? ei.kind : null;
        }
        Integer k = DRAWING.get(e.getId());
        return k == null ? null : ArrowKind.byIndex(k);
    }

    /** 시험용. */
    /** 점검용: 띠를 그린 횟수. */
    public static volatile int bandsForTest;

    public static int[] stuckForTest(int id) {
        return STUCK.get(id);
    }

    // ------------------------------------------------------------------ 몸에 꽂힌 화살의 색 띠

    /**
     * 바닐라 ArrowLayer (StuckInBodyLayer) 와 똑같은 난수 차례로 꽂힌 자리 · 방향을 다시 짚어, 효과 화살이 꽂힌 자리의 화살대 (깃 바로 앞) 에
     * 그 화살 색 띠 (작은 상자) 를 두른다 — 바닐라 화살 그림은 그대로 두고 (몸에 묻힌 머리 대신) 띠로 알아보게 (그림 a4_5 의 「바뀐 뒤」).
     */
    public static final class Bands extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        private static final ResourceLocation WHITE = new ResourceLocation(com.rtshop.RtShop.MODID, "textures/entity/arrow_band.png");

        public Bands(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                           float partialTick, float age, float headYaw, float headPitch) {
            vanillaLayerRunsForTest++;
            int n = player.getArrowCount();
            int[] kinds = STUCK.get(player.getId());
            if (n <= 0 || kinds == null) return;
            bandsForTest++;
            RandomSource random = RandomSource.create(player.getId());
            for (int j = 0; j < n; j++) {
                pose.pushPose();
                ModelPart part = getParentModel().getRandomModelPart(random);
                ModelPart.Cube cube = part.getRandomCube(random);
                part.translateAndRotate(pose);
                float f = random.nextFloat(), f1 = random.nextFloat(), f2 = random.nextFloat();
                float x = Mth.lerp(f, cube.minX, cube.maxX) / 16.0F, y = Mth.lerp(f1, cube.minY, cube.maxY) / 16.0F, z = Mth.lerp(f2, cube.minZ, cube.maxZ) / 16.0F;
                pose.translate(x, y, z);
                float dx = -1.0F * (f * 2.0F - 1.0F), dy = -1.0F * (f1 * 2.0F - 1.0F), dz = -1.0F * (f2 * 2.0F - 1.0F);
                if (j < kinds.length && kinds[j] >= 0) band(pose, buffers, light, ArrowKind.byIndex(kinds[j]).color, dx, dy, dz);
                pose.popPose();
            }
        }

        /** ArrowLayer.renderStuckItem + ArrowRenderer 의 돌림 · 줄임을 그대로 따라 화살 좌표 (x −12 ~ 4, 머리가 +x) 에서 x −7.6 ~ −5.6 자리에 띠. */
        static void band(PoseStack pose, MultiBufferSource buffers, int light, int rgb, float x, float y, float z) {
            float h = Mth.sqrt(x * x + z * z);
            float yRot = (float) (Math.atan2(x, z) * (180F / Math.PI)), xRot = (float) (Math.atan2(y, h) * (180F / Math.PI));
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(yRot - 90.0F));
            pose.mulPose(Axis.ZP.rotationDegrees(xRot));
            pose.scale(0.05625F, 0.05625F, 0.05625F);
            pose.translate(-4.0F, 0.0F, 0.0F);
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE));
            float r = ((rgb >> 16) & 255) / 255F, g = ((rgb >> 8) & 255) / 255F, b = (rgb & 255) / 255F;
            box(pose, vc, light, -7.6F, -0.9F, -0.9F, -5.6F, 0.9F, 0.9F, r, g, b);
            pose.popPose();
        }

        private static void box(PoseStack pose, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1, float r, float g, float b) {
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            float[][] faces = {
                    {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1},
                    {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1},
                    {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0},
                    {x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0},
                    {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0},
                    {x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0}};
            for (float[] q : faces) {
                for (int i = 0; i < 4; i++) {
                    vc.vertex(m, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).color(r, g, b, 1F).uv(i == 0 || i == 3 ? 0F : 1F, i < 2 ? 1F : 0F)
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, q[12], q[13], q[14]).endVertex();
                }
            }
        }
    }

    // ------------------------------------------------------------------ 4.4.3 에픽 파이트가 몸을 그릴 때

    private static int efIndex, efEntity = Integer.MIN_VALUE;
    /** 점검용: 에픽 파이트의 꽂힌 화살에 두른 띠 수 · 에픽 파이트가 꽂힌 화살 층을 그린 횟수 · 바닐라 띠 층이 불린 횟수 (화살이 없어도). */
    public static volatile int efBandsForTest, efLayerRunsForTest, vanillaLayerRunsForTest;

    /** 한 사람의 꽂힌 화살을 그리기 시작함 (mixin EfStuckResetMixin). */
    public static void efReset() {
        efLayerRunsForTest++;
        efIndex = 0;
        efEntity = Integer.MIN_VALUE;
    }

    /**
     * 에픽 파이트의 PatchedArrowLayer 가 j 번째 꽂힌 화살을 그리기 직전 (mixin EfStuckBandMixin) — 자리 · 방향은 이미 정해져 있고 (그 모델의 뼈대), (x, y, z) 는
     * 바닐라 ArrowLayer 와 같은 뜻 (화살의 방향) 이라 바닐라 때와 같은 띠를 그대로 두른다. 차례는 바닐라와 같은 j (몇 번째 화살인지 — STUCK 의 차례).
     */
    public static void efBand(PoseStack pose, MultiBufferSource buffers, int light, net.minecraft.world.entity.Entity e, float x, float y, float z) {
        if (e == null) return;
        if (e.getId() != efEntity) {
            efEntity = e.getId();
            efIndex = 0;
        }
        int j = efIndex++;
        int[] kinds = STUCK.get(e.getId());
        if (kinds == null || j >= kinds.length || kinds[j] < 0) return;
        Bands.band(pose, buffers, light, ArrowKind.byIndex(kinds[j]).color, x, y, z);
        bandsForTest++;
        efBandsForTest++;
    }

    /** 점검용: 에픽 파이트가 그리는 꽂힌 화살의 최대 수 (설정 — 0 이면 꽂힌 화살을 아예 그리지 않음), 없으면 −1. */
    public static int efMaxStuckForTest() {
        try {
            return Class.forName("yesman.epicfight.config.ClientConfig").getField("maxStuckProjectiles").getInt(null);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 플레이어 몸 그림에 띠를 더함 (ClientModEvents 의 AddLayers). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void addLayers(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            net.minecraft.client.renderer.entity.LivingEntityRenderer r = event.getSkin(skin);
            if (r instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) pr.addLayer(new Bands(pr));
        }
    }

    /** 사람이 아니게 된 번호 정리 (세계를 바꿀 때). */
    public static void clear() {
        STUCK.clear();
        DRAWING.clear();
    }

    static boolean isPlayer(net.minecraft.world.entity.Entity e) {
        return e instanceof Player;
    }
}
