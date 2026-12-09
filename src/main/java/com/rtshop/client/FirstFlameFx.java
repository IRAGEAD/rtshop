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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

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
    private static final DustParticleOptions GOLD_SMALL = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.4F), 0.35F);
    public static final double FP_SIDE = 0.55, FP_DOWN = 0.6;
    /** 점검용: 1인칭 연출 수 · 마지막 불티 자리 (눈에서). */
    public static volatile int firstPersonFxForTest;
    public static volatile Vec3 lastTipForTest = Vec3.ZERO;
    /** 점검용. */
    public static volatile int drawFxForTest, flashesForTest;

    public static void flash(float strength) {
        flashAt = Util.getMillis();
        flashStrength = Math.max(0.2F, Math.min(1F, strength));
        flashesForTest++;
    }

    /** 맞은 자리 둘레: 0.7초 동안 화면 가장자리에 금빛 (가운데는 맑게). */
    public static void render(GuiGraphics g, int sw, int sh) {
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
        if (!wasDrawing) {
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.25F, 1.6F, false);
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.5F, 1.4F, false);
        }
        if (power >= 1F && !full) {
            full = true;
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F, false);
            mc.level.playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.35F, 1.6F, false);
        }
        wasDrawing = true;
        Vec3 look = p.getViewVector(1F);
        boolean main = p.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND;
        boolean right = main == (mc.options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        if (mc.options.getCameraType().isFirstPerson() && mc.getCameraEntity() == p) {
            // 4.4.0 (사용자 12-09 18:05 「1인칭 시점에서 너무 앞을 가리는 것 같아」): 1인칭에서는 눈앞 대신 활을 쥔 쪽 화면 아래 가장자리에 —
            // 시야각 · 활을 당길 때의 줌을 따라 늘 화면의 같은 자리 (가로 55% · 세로 60% 바깥쪽) 에 작고 적게, 조준점 앞에는 아무것도 두지 않는다.
            double d = 0.9;
            double fov = mc.options.fov().get() * (p instanceof net.minecraft.client.player.AbstractClientPlayer acp ? acp.getFieldOfViewModifier() : 1.0F);
            double tanHalf = Math.tan(Math.toRadians(Math.max(20.0, Math.min(150.0, fov)) / 2.0));
            double aspect = mc.getWindow().getHeight() > 0 ? mc.getWindow().getWidth() / (double) mc.getWindow().getHeight() : 16.0 / 9.0;
            Vec3 up = side.cross(look).normalize();   // 화면의 위쪽
            Vec3 tip = p.getEyePosition(1F).add(look.scale(d)).add(side.scale((right ? 1 : -1) * FP_SIDE * d * tanHalf * aspect))
                    .add(up.scale(-FP_DOWN * d * tanHalf));
            int n = power >= 0.5F ? 2 : 1;
            for (int i = 0; i < n; i++) {
                double ox = (p.getRandom().nextDouble() - 0.5) * 0.12, oy = (p.getRandom().nextDouble() - 0.5) * 0.1, oz = (p.getRandom().nextDouble() - 0.5) * 0.12;
                mc.level.addParticle(GOLD_SMALL, tip.x + ox, tip.y + oy, tip.z + oz, -ox * 0.1, -oy * 0.1, -oz * 0.1);
            }
            lastTipForTest = tip.subtract(p.getEyePosition(1F));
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
