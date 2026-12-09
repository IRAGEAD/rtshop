package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.arrow.FirstFlame;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * 4.0.0 최초의 불꽃의 화면 쪽 연출 (15:31 「매우 특별한 설정과 위력을 지닌 만큼 이펙트를 특별하게」):
 * 당기는 동안 활 끝에 불티가 모이고(당긴 만큼 많이) 낮은 울림 · 다 당기면 맑은 종소리 한 번, 맞은 자리 둘레에 있으면 화면 가장자리가 금빛으로 번쩍.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class FirstFlameFx {
    private FirstFlameFx() {
    }

    private static long flashAt = -100000L;
    private static float flashStrength;
    private static boolean wasDrawing, full;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.4F), 0.8F);
    /** 4.4.0: 1인칭에서 쓰는 작은 불티 · 화면에서의 자리 (가운데에서 가로 · 세로 몇 할 바깥). */
    public static final double FP_SIDE = 0.55, FP_DOWN = 0.6;
    /**
     * 4.4.1 「라 · 빛나는 화살촉」: 바닐라 1인칭에서 끝까지 당긴 활의 화살촉 자리 — 눈 기준 (옆 / 앞, 아래 / 앞). 손은 시야 70° 고정으로 그려지므로 (활 당김의 확대와 상관없이)
     * 화면에서는 가로 TIP_VX / (tan35° · 화면비), 세로 TIP_VY / tan35° 바깥 (16:9 에서 가로 반 폭의 55% · 세로 9% — 화면 시험 「440_first_flame_draw_fp」 에서 잰 값).
     * 덜 당겼을 때는 화살촉이 조금 앞 (화면 왼쪽) 에 있다 (활 그림 bow_pulling_0 · 1).
     */
    public static final double TIP_VX = 0.687, TIP_VY = 0.0644, TIP_STAGE_DX = 0.045;
    private static final double HAND_TAN = Math.tan(Math.toRadians(35.0));
    private static final net.minecraft.resources.ResourceLocation TIP = new net.minecraft.resources.ResourceLocation(RtShop.MODID, "textures/gui/first_flame_tip.png"),
            TIP_STAR = new net.minecraft.resources.ResourceLocation(RtShop.MODID, "textures/gui/first_flame_tip_star.png");
    private static volatile float tipPower;
    private static volatile int tipStage = 2;

    /** 화살촉의 화면 가로 자리 (가운데에서 반 폭의 몇 할) — 화면비 · 당긴 단계 (0 · 1 · 2) 에 따라. */
    static double tipFracX(double aspect, int stage) {
        return TIP_VX / (HAND_TAN * Math.max(0.5, aspect)) - (2 - stage) * TIP_STAGE_DX;
    }
    private static volatile boolean tipRight = true;
    /** 화살촉의 빛을 마지막으로 정한 틱 (내 플레이어의 tickCount) — 화면이 느려도 (그림 한 장에 0.1초 넘게) 당기는 동안은 그리도록 시계가 아닌 틱으로 셈. */
    private static volatile int tipTick = -1000;
    public static volatile int tipDrawnForTest, drawSoundsForTest;
    /** 점검용: 1인칭 연출 수 · 마지막 불티 자리 (눈에서). */
    public static volatile int firstPersonFxForTest;
    public static volatile Vec3 lastTipForTest = Vec3.ZERO;
    /**
     * 4.4.3 (사용자 12-10 06:25 「진행」): 실제로 그려진 활 그림에서 잰 화살촉 자리 (화면 NDC, −1 ~ 1, 위 +) — ItemRenderer 가 활을 그리기 직전 (mixin FirstFlameTipMixin)
     * 그 그림의 화살촉 칸을 지금 그리기 행렬로 화면에 옮겨 잼. 다른 모드 (모드팩의 에픽 파이트 1인칭 몸 — 팔이 보이고 활이 화면 오른쪽 끝) 가 1인칭 활을 바꿔 그려도
     * 빛 · 불티가 그 화살촉에서 나옴. 이 장면 (frame) 에 잰 것이 없으면 바닐라 1인칭에 맞춘 자리 (TIP_VX · TIP_VY) 를 씀.
     */
    private static volatile float capX, capY;
    private static volatile int capFrame = -10, capRank;
    private static int frame;
    /** 바닐라 활 그림 bow_pulling_0 · 1 · 2 의 화살촉 (흰 회색 세 칸의 가운데 — 그림 칸, 왼쪽 위 0). */
    static final float[][] TIP_PIXEL = {{1.83F, 1.17F}, {2.83F, 2.17F}, {3.83F, 3.17F}};
    /** 점검용: 활 그림에서 화살촉 자리를 잰 횟수 · 마지막으로 잰 자리 (NDC) · 그때의 그리기 맥락. */
    public static volatile int capturedForTest;
    public static volatile String capturedWhereForTest = "";
    /** 점검용. */
    public static volatile int drawFxForTest, flashesForTest;

    /** 점검용: 마지막으로 잰 화살촉 자리 (NDC x, y). */
    public static double[] capturedAtForTest() {
        return new double[]{capX, capY};
    }

    public static void flash(float strength) {
        flashAt = Util.getMillis();
        flashStrength = Math.max(0.2F, Math.min(1F, strength));
        flashesForTest++;
    }

    /** 맞은 자리 둘레: 0.7초 동안 화면 가장자리에 금빛 (가운데는 맑게). 4.4.1: 1인칭으로 당기는 동안 화살촉의 빛 (renderTip). */
    public static void render(GuiGraphics g, int sw, int sh) {
        renderTip(g, sw, sh);
        frame++;   // 다음 장면에 잴 것과 구분 (그리기 순서: 세상 · 손 (여기서 잼) → 화면 표시 (여기))
        float t = (Util.getMillis() - flashAt) / 700F;
        if (t < 0F || t >= 1F) return;
        float a = (t < 0.15F ? t / 0.15F : 1F - (t - 0.15F) / 0.85F) * 0.55F * flashStrength;
        int edge = Fx2D.rgba(0xFFD27A, a), clear = Fx2D.rgba(0xFFD27A, 0F);
        float bw = sw * 0.16F, bh = sh * 0.2F;
        try {
            Fx2D.begin(g, true);
            Fx2D.rect(0, 0, sw, bh, edge, edge, clear, clear);
            Fx2D.rect(0, sh - bh, sw, sh, clear, clear, edge, edge);
            Fx2D.rect(0, 0, bw, sh, edge, clear, clear, edge);
            Fx2D.rect(sw - bw, 0, sw, sh, clear, edge, edge, clear);
            Fx2D.end();
        } catch (RuntimeException e) {
            Fx2D.abort();
        }
    }

    /**
     * 4.4.1 「라 · 빛나는 화살촉」: 화살촉 자리에 흰 금빛 둥근 빛 (당긴 만큼 커짐 — 화살촉보다 조금 큰 만큼만), 다 당기면 작은 네 갈래 빛이 깜빡임.
     * 빛은 더해서 그림 (어두운 곳은 그대로). 당기기를 멈추면 곧바로 사라짐.
     */
    static void renderTip(GuiGraphics g, int sw, int sh) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isUsingItem() || mc.player.tickCount < tipTick || mc.player.tickCount - tipTick > 2 || sw <= 0 || sh <= 0) return;
        float pw = Math.max(0F, Math.min(1F, tipPower));
        double aspect = sw / (double) sh;
        float cx = sw / 2F + (tipRight ? 1 : -1) * (float) tipFracX(aspect, tipStage) * sw / 2F, cy = sh / 2F + (float) (TIP_VY / HAND_TAN) * sh / 2F;
        if (capFrame == frame) {   // 4.4.3: 이 장면에 실제로 그려진 활에서 잰 자리
            cx = (capX + 1F) / 2F * sw;
            cy = (1F - capY) / 2F * sh;
        }
        int d = Math.max(3, Math.round(sh * (0.02F + 0.022F * pw)));
        try {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                    com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1F, 1F, 1F, 0.55F + 0.45F * pw);
            g.blit(TIP, Math.round(cx - d / 2F), Math.round(cy - d / 2F), d, d, 0, 0, 32, 32, 32, 32);
            if (pw >= 1F) {
                float tw = (Util.getMillis() % 900) / 900F;
                int ds = Math.max(5, Math.round(sh * 0.06F * (0.85F + 0.15F * (float) Math.sin(tw * Math.PI * 2))));
                com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1F, 1F, 1F, 0.9F);
                g.blit(TIP_STAR, Math.round(cx - ds / 2F), Math.round(cy - ds / 2F), ds, ds, 0, 0, 32, 32, 32, 32);
            }
            tipDrawnForTest++;
        } finally {
            com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        }
    }

    /**
     * 4.4.3: ItemRenderer.render 의 처음 (mixin FirstFlameTipMixin) — 내가 1인칭으로 최초의 불꽃을 당기는 활을 그리려 할 때, 그 그림의 화살촉 칸이 화면 어디에 그려질지 잼.
     * 1인칭 맥락 (바닐라 손) 을 먼저, 없으면 3인칭 손 맥락 (에픽 파이트의 1인칭 몸은 손에 든 것을 3인칭 손으로 그림).
     */
    public static void captureItem(ItemStack stack, ItemDisplayContext ctx, boolean leftHand, com.mojang.blaze3d.vertex.PoseStack pose,
                                   net.minecraft.client.resources.model.BakedModel model) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || stack == null || stack.isEmpty() || !p.isUsingItem() || stack != p.getUseItem() || !(stack.getItem() instanceof BowItem)) return;
        if (p.tickCount < tipTick || p.tickCount - tipTick > 2 || !mc.options.getCameraType().isFirstPerson()) return;
        int rank = ctx.firstPerson() ? 2 : ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? 1 : 0;
        if (rank == 0 || capFrame == frame && capRank > rank) return;
        com.mojang.blaze3d.vertex.PoseStack tmp = new com.mojang.blaze3d.vertex.PoseStack();
        tmp.last().pose().set(pose.last().pose());
        tmp.last().normal().set(pose.last().normal());
        model.applyTransform(ctx, tmp, leftHand);
        tmp.translate(-0.5F, -0.5F, -0.5F);
        float pull = p.getTicksUsingItem() / 20F;
        float[] px = TIP_PIXEL[pull >= 0.9F ? 2 : pull >= 0.65F ? 1 : 0];
        // 그리기 행렬 = 투영 × 모델뷰 × 지금 자세 (그림 칸 → 화면)
        org.joml.Matrix4f m = new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix())
                .mul(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix()).mul(tmp.last().pose());
        // 아이템 그림은 두께 1칸 (앞면 z 8.5 · 뒷면 7.5) — 1인칭 활은 눈 바로 앞이라 두 면이 화면에서 꽤 떨어짐: 카메라에 가까운 (보이는) 면을 씀
        Vector4f a = m.transform(new Vector4f(px[0] / 16F, 1F - px[1] / 16F, 7.5F / 16F, 1F));
        Vector4f b = m.transform(new Vector4f(px[0] / 16F, 1F - px[1] / 16F, 8.5F / 16F, 1F));
        Vector4f v = a.w() > 1.0E-4F && (b.w() <= 1.0E-4F || a.w() < b.w()) ? a : b;
        if (v.w() <= 1.0E-4F) return;
        float x = v.x() / v.w(), y = v.y() / v.w();
        if (!Float.isFinite(x) || !Float.isFinite(y) || Math.abs(x) > 1.3F || Math.abs(y) > 1.3F) return;   // 화면 밖 (그림자 그리기 같은 다른 시점) 은 버림
        capX = x;
        capY = y;
        capFrame = frame;
        capRank = rank;
        capturedForTest++;
        // 점검용: 화면 그림과 견주도록 창 픽셀로 — 화살촉 (보이는 면 / 다른 면) · 두 활 끝 (pulling_2 의 (15.5, 3.5) · (3.5, 15.5))
        Vector4f o = a == v ? b : a;
        capturedWhereForTest = ctx.name().toLowerCase() + String.format(" (%.3f, %.3f)", capX, capY) + " px " + winPx(v) + " other face " + winPx(o)
                + " limbs " + winPx(m.transform(new Vector4f(15.5F / 16F, 1F - 3.5F / 16F, 0.5F, 1F))) + " " + winPx(m.transform(new Vector4f(3.5F / 16F, 1F - 15.5F / 16F, 0.5F, 1F)));
    }

    private static String winPx(Vector4f c) {
        if (c.w() <= 1.0E-4F) return "(behind)";
        Minecraft mc = Minecraft.getInstance();
        int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
        return String.format("(%d, %d)", Math.round((c.x() / c.w() + 1F) / 2F * w), Math.round((1F - c.y() / c.w()) / 2F * h));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlameFx.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.level == null || mc.isPaused()) {
            wasDrawing = false;
            return;
        }
        boolean drawing = p.isUsingItem() && p.getUseItem().getItem() instanceof BowItem;
        ItemStack ammo = drawing ? p.getProjectile(p.getUseItem()) : ItemStack.EMPTY;
        boolean flame = drawing && FirstFlame.is(ammo);
        if (!flame) {
            wasDrawing = false;
            full = false;
            return;
        }
        float power = BowItem.getPowerForTime(p.getTicksUsingItem());
        // 4.4.1 (소리 「ㄷ · 태양 폭발」): 당기기 시작하면 땅속 같은 우르릉이 차오르고, 다 당기면 낮은 「훔」
        if (!wasDrawing) {
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), com.rtshop.arrow.ArrowSounds.FF_DRAW.get(), SoundSource.PLAYERS, 0.9F, 1.0F, false);
            drawSoundsForTest++;
        }
        if (power >= 1F && !full) {
            full = true;
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), com.rtshop.arrow.ArrowSounds.FF_FULL.get(), SoundSource.PLAYERS, 0.9F, 1.0F, false);
        }
        wasDrawing = true;
        Vec3 look = p.getViewVector(1F);
        boolean main = p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND;
        boolean right = main == (mc.options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        if (mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == p) {
            // 4.4.1 (사용자 12-09 18:5x 답 「라 · 빛나는 화살촉」): 1인칭에서는 화살촉만 흰 금빛으로 달아오르고 (화면 위 빛 — renderTip), 불티가 아래로 흘러내림.
            // 화살촉의 자리 = 화면 가운데에서 가로 TIP_X · 세로 TIP_Y 바깥 (바닐라 1인칭 활의 화살촉 — 화면 시험 「441_first_flame_tip」 으로 맞춤).
            double d = 1.0;
            double fov = mc.options.fov().get() * (p instanceof net.minecraft.client.player.AbstractClientPlayer acp ? acp.getFieldOfViewModifier() : 1.0F);
            double tanHalf = Math.tan(Math.toRadians(Math.max(20.0, Math.min(150.0, fov)) / 2.0));
            double aspect = mc.getWindow().getHeight() > 0 ? mc.getWindow().getWidth() / (double) mc.getWindow().getHeight() : 16.0 / 9.0;
            Vec3 up = side.cross(look).normalize();
            // 활 그림의 단계 (바닐라 「pull」 = 당긴 틱 / 20 — 0.65 · 0.9 에서 바뀜)
            float pull = p.getTicksUsingItem() / 20F;
            int stage = pull >= 0.9F ? 2 : pull >= 0.65F ? 1 : 0;
            double fx = (right ? 1 : -1) * tipFracX(aspect, stage), fy = -TIP_VY / HAND_TAN;   // 화면의 자리 (가운데에서 반 폭 · 반 높이의 몇 할, 오른쪽 · 위 +)
            if (frame - capFrame <= 3) {   // 4.4.3: 실제로 그려진 활에서 잰 자리
                fx = capX;
                fy = capY;
            }
            // 세상의 불티도 같은 화면 자리에 — 세상은 활 당김으로 확대된 시야라 그 시야로 되짚음
            Vec3 tip = p.getEyePosition(1F).add(look.scale(d)).add(side.scale(fx * d * tanHalf * aspect)).add(up.scale(fy * d * tanHalf));
            tipStage = stage;
            int n = power >= 1F ? 2 : (p.tickCount % 2 == 0 ? 1 : 0);
            for (int i = 0; i < n; i++) {
                double ox = (p.getRandom().nextDouble() - 0.5) * 0.012, oz = (p.getRandom().nextDouble() - 0.5) * 0.012;
                // 4.4.4: 바닐라 가루 (GOLD_SMALL) 는 만들 때 위로 0.01 씩 떠올라 화살촉 위에 맺혔음 — 아래로 흘러내리는 불티로
                mc.level.addParticle(com.rtshop.growth.TrialFx.DRIP.get(), tip.x + ox * 0.3, tip.y - 0.003, tip.z + oz * 0.3, ox * 0.02, -0.003, oz * 0.02);
            }
            lastTipForTest = tip.subtract(p.getEyePosition(1F));
            tipPower = power;
            tipRight = right;
            tipTick = p.tickCount;
            firstPersonFxForTest++;
        } else {
            // 활 끝 (눈 앞 · 쥔 손 쪽) 에 불티가 모인다 (3인칭)
            Vec3 tip = p.getEyePosition(1F).add(look.scale(0.75)).add(side.scale(main ? 0.28 : -0.28)).add(0, -0.18, 0);
            int n = 1 + Math.round(power * 3);
            for (int i = 0; i < n; i++) {
                double ox = (p.getRandom().nextDouble() - 0.5) * 0.5, oy = (p.getRandom().nextDouble() - 0.5) * 0.4, oz = (p.getRandom().nextDouble() - 0.5) * 0.5;
                // 둘레에서 끝으로 모여드는 불티
                mc.level.addParticle(GOLD, tip.x + ox, tip.y + oy, tip.z + oz, -ox * 0.15, -oy * 0.15, -oz * 0.15);
            }
            if (p.tickCount % 2 == 0) mc.level.addParticle(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 0, 0.005, 0);
            if (power >= 1F && p.tickCount % 3 == 0) mc.level.addParticle(ParticleTypes.END_ROD, tip.x, tip.y, tip.z, look.x * 0.02, 0.01, look.z * 0.02);
        }
        drawFxForTest++;
    }
}
