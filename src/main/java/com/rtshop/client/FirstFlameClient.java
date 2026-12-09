package com.rtshop.client;

import com.rtshop.arrow.ArrowSounds;
import com.rtshop.arrow.FirstFlameArrow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 4.4.1 날아가는 최초의 불꽃의 소리 (사용자 12-09 18:4x 답 「ㄷ · 태양 폭발」): 거센 불 + 아주 낮은 울림 + 끓는 소리 (2초 고리) 를 화살을 따라 튼다 —
 * 64칸까지 (거리는 우리가 셈 · 가까울수록 크게), 다가오면 높게 · 멀어지면 낮게 (도플러). 화살이 사라지면 빨리 잦아듦.
 */
public final class FirstFlameClient {
    private FirstFlameClient() {
    }

    private static final Map<FirstFlameArrow, Loop> LOOPS = new WeakHashMap<>();
    public static volatile int loopsForTest;

    /** 4.4.2: 화면 쪽 틱마다 (ProjectileWatch) — 화살 자신의 틱을 건너뛰는 모드 (Entity Culling) 가 있어도 날아가는 소리가 시작되게. */
    static void watch(Minecraft mc) {
        if (mc.level == null) return;
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof FirstFlameArrow a && !a.isRemoved() && !LOOPS.containsKey(a)) tick(a);
        }
    }

    public static void tick(FirstFlameArrow a) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || a.isRemoved()) return;
        Loop l = LOOPS.get(a);
        if (l == null) {
            l = new Loop(a);
            LOOPS.put(a, l);
            mc.getSoundManager().play(l);
            loopsForTest++;
        }
    }

    static final class Loop extends AbstractTickableSoundInstance {
        private final FirstFlameArrow arrow;
        private int age;
        private float fade = 1F;

        Loop(FirstFlameArrow arrow) {
            super(ArrowSounds.FF_FLIGHT.get(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.arrow = arrow;
            this.looping = true;
            this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = false;
            this.volume = 0.0001F;
            this.pitch = 1F;
            this.x = arrow.getX();
            this.y = arrow.getY();
            this.z = arrow.getZ();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            age++;
            if (arrow.isRemoved()) {
                fade *= 0.35F;
                if (fade < 0.02F) {
                    stop();
                    return;
                }
            } else {
                x = arrow.getX();
                y = arrow.getY();
                z = arrow.getZ();
            }
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 pos = new Vec3(x, y, z);
            double d = cam.distanceTo(pos);
            double gain = Math.max(0, 1 - d / ArrowSounds.FF_FLIGHT_HEAR);
            double rise = Math.min(1, age / 3.0);
            volume = (float) Math.max(0.0001, 0.95 * gain * gain * rise * fade);
            Vec3 v = arrow.getDeltaMovement();
            Vec3 to = cam.subtract(pos);
            double vr = to.lengthSqr() > 1e-6 ? v.dot(to.normalize()) : 0;   // 다가오는 빠르기 (칸/틱)
            double c = 343.0 / 20.0;
            pitch = (float) Mth.clamp(1.0 / Math.max(0.2, 1 - vr / c), 0.5, 2.0);
        }
    }
}
