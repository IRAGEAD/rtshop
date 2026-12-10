package com.rtshop.client;

import com.rtshop.arrow.ArrowKind;
import com.rtshop.arrow.ArrowSounds;
import com.rtshop.arrow.EffectArrow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 4.4.0 로켓 추진 화살 (화면 쪽): 불꽃 · 연기 꼬리와 소리 (사용자 12-09 16:21 「속도감을 잘 표현하는 효과음 — 특히 날아갈 때」 → 고른 ㄱ-3 「찢는 미사일」).
 * <ul>
 * <li>점화 전: 심지 「치지직」 (24칸) 과 작은 불똥.</li>
 * <li>타는 동안: 소리 두 겹 (느릴 때 · 빠를 때) 이 화살을 따라 움직이며, 빠를수록 「빠를 때」 쪽으로 섞이고 높아지고 커짐. 듣는 사람에게 다가오면 높게 ·
 * 멀어지면 낮게 (도플러 — 매 틱 음 높이를 바꿈, 마인크래프트의 한계 0.5 ~ 2배). 거리는 이쪽에서 셈 (96칸까지 곧게 작아짐 — 소리 크기로 넓이와 크기를 따로
 * 정할 수 없어서 소리 자체는 거리 감쇠 없이 틀고 크기를 바꿈). 꼬리에 불꽃 · 연기 (빠를수록 길게).</li>
 * <li>곁 8칸 안을 지나가면 「휘익」 (화살을 따라 움직임, 한 번).</li>
 * </ul>
 * 점화 「푸슉!」 · 맞을 때 · 꺼질 때는 서버가 튼다 (모두에게 같은 자리에서).
 */
public final class RocketClient {
    private RocketClient() {
    }

    /** 1칸 = 1m 로 본 소리 빠르기 (칸 / 틱). */
    static final double SOUND_SPEED = 343.0 / 20.0;

    private static final class State {
        Loop fuse, low, high;
        boolean passed;
        byte last = -1;
        Vec3 prev;
        /** 이쪽에서 센 틱 (화살 자신의 tickCount 는 그 화살의 틱을 건너뛰면 멈춤). */
        int age;
    }

    private static final Map<EffectArrow, State> STATES = new WeakHashMap<>();

    /**
     * 4.4.2: 화면 쪽 틱마다 (ProjectileWatch) 이 세상의 로켓을 모두 돌본다 — 화살 자신의 틱에서 부르면, 화면 밖 · 블록 뒤의 개체는 틱을 건너뛰는 모드
     * (모드팩의 Entity Culling) 가 있을 때 점화 소리 · 꼬리가 시작되지 않았음 (모드팩 화면 시험). 자리는 서버가 매 틱 보내 주므로 그대로 따라감.
     */
    static void watch(Minecraft mc) {
        if (mc.level == null) return;
        for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof EffectArrow a && a.kind() == ArrowKind.ROCKET && !a.isRemoved()) tick(a);
        }
    }

    public static void tick(EffectArrow a) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || a.isChild()) return;
        State s = STATES.get(a);
        if (s == null) {
            s = new State();
            STATES.put(a, s);
            seenForTest++;   // 4.5.1 점검: 화면이 본 로켓 수
        }
        s.age++;
        byte st = a.rocketState();
        if (st == EffectArrow.ROCKET_ARMED && s.last != EffectArrow.ROCKET_ARMED) armedSeenForTest++;
        Vec3 now = a.position(), prev = s.prev == null ? new Vec3(a.xo, a.yo, a.zo) : s.prev;
        s.prev = now;
        if (st == EffectArrow.ROCKET_ARMED && !a.stuck()) {
            if (s.fuse == null) {
                s.fuse = new Loop(a, ArrowSounds.ROCKET_FUSE.get(), 0);
                mc.getSoundManager().play(s.fuse);
            }
            if (s.age % 2 == 0) a.level().addParticle(ParticleTypes.SMALL_FLAME, a.getX(), a.getY(), a.getZ(), 0, 0, 0);
        }
        if (st == EffectArrow.ROCKET_BURNING && !a.stuck()) {
            if (s.low == null) {
                s.low = new Loop(a, ArrowSounds.ROCKET_LOW.get(), 1);
                s.high = new Loop(a, ArrowSounds.ROCKET_HIGH.get(), 2);
                mc.getSoundManager().play(s.low);
                mc.getSoundManager().play(s.high);
                burnsForTest++;
            }
            if (prev.distanceToSqr(now) > 1e-6) trail(a, prev, now);
            passBy(mc, a, s);
        }
        if (st == EffectArrow.ROCKET_SPENT && s.last == EffectArrow.ROCKET_BURNING && a.stuck()) {
            a.level().addParticle(ParticleTypes.LAVA, a.getX(), a.getY(), a.getZ(), 0, 0, 0);
        }
        if (a.stuck() && s.age % 3 == 0 && st != EffectArrow.ROCKET_NONE && s.age < 400) {
            a.level().addParticle(ParticleTypes.SMOKE, a.getX(), a.getY(), a.getZ(), 0, 0.02, 0);
        }
        s.last = st;
    }

    /** 꼬리: 지난 틱 자리에서 지금 자리까지 0.6칸마다 불꽃 + 연기 (한 틱에 많아야 24) — 빠를수록 긴 줄. */
    private static void trail(EffectArrow a, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        int n = Math.min(24, Math.max(1, (int) Math.ceil(len / 0.6)));
        Vec3 back = len > 1e-4 ? d.normalize().scale(-0.04) : Vec3.ZERO;
        for (int i = 0; i < n; i++) {
            Vec3 p = from.add(d.scale(i / (double) n));
            a.level().addParticle(ParticleTypes.FLAME, p.x, p.y, p.z, back.x, back.y, back.z);
            if (i % 2 == 0) a.level().addParticle(ParticleTypes.SMOKE, p.x, p.y, p.z, back.x * 0.5, 0.01, back.z * 0.5);
        }
        a.level().addParticle(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 0, 0.01, 0);
    }

    /** 곁 8칸 안을 지나가는 순간 (가장 가까워지기 3틱 전) 「휘익」 한 번 — 쏜 사람 바로 옆에서 막 나갈 때는 빼고. */
    private static void passBy(Minecraft mc, EffectArrow a, State s) {
        if (s.passed || mc.player == null || a.getOwner() == mc.player && s.age < ArrowKind.ROCKET_IGNITE + 6) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 v = a.getDeltaMovement();
        double vv = v.lengthSqr();
        if (vv < 1e-4) return;
        Vec3 rel = cam.subtract(a.position());
        double t = rel.dot(v) / vv;   // 가장 가까워지는 때 (틱)
        if (t < 0 || t > 4) return;
        double closest = rel.subtract(v.scale(t)).length();
        if (closest > ArrowKind.ROCKET_PASS) return;
        s.passed = true;
        mc.getSoundManager().play(new Loop(a, ArrowSounds.ROCKET_PASS.get(), 3));
        passedForTest++;
    }

    public static volatile int passedForTest;
    /** 점검용: 화면 쪽에서 타오르기 시작한 로켓 수 (날아가는 소리 고리를 튼 수). */
    public static volatile int burnsForTest;
    /** 점검용 (4.5.1): 화면이 본 로켓 수 · 심지가 붙은 것을 본 수. */
    public static volatile int seenForTest, armedSeenForTest;

    /** 화살을 따라 움직이는 소리 (0 심지 · 1 느릴 때 · 2 빠를 때 · 3 곁을 지날 때). */
    static final class Loop extends AbstractTickableSoundInstance {
        private final EffectArrow arrow;
        private final int layer;
        private int age;
        private float fade = 1F;
        private boolean ending;

        Loop(EffectArrow arrow, SoundEvent ev, int layer) {
            super(ev, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.arrow = arrow;
            this.layer = layer;
            this.looping = layer != 3;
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
        public boolean canPlaySound() {
            return !arrow.isSilent();
        }

        @Override
        public void tick() {
            age++;
            byte st = arrow.rocketState();
            boolean alive = !arrow.isRemoved() && !arrow.stuck();
            boolean wanted = layer == 0 ? st == EffectArrow.ROCKET_ARMED : layer == 3 ? age < 18 : st == EffectArrow.ROCKET_BURNING;
            if (!alive || !wanted) ending = true;
            if (ending) {
                fade *= layer == 0 ? 0.5F : arrow.stuck() || arrow.isRemoved() ? 0.2F : 0.75F;
                if (fade < 0.02F) {
                    stop();
                    return;
                }
            }
            if (!arrow.isRemoved()) {
                x = arrow.getX();
                y = arrow.getY();
                z = arrow.getZ();
            }
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
            Vec3 pos = new Vec3(x, y, z);
            double d = cam.distanceTo(pos);
            double range = layer == 0 ? ArrowKind.ROCKET_FUSE_HEAR : layer == 3 ? 32 : ArrowKind.ROCKET_HEAR;
            double gain = Math.max(0, 1 - d / range);
            double sn = arrow.rocketNormNow();
            double mix = layer == 1 ? Math.cos(sn * Math.PI / 2) : layer == 2 ? Math.sin(sn * Math.PI / 2) : 1;
            double level = layer == 0 ? 0.6 : layer == 3 ? 1.0 : 0.70 + 0.30 * sn;
            double rise = Math.min(1, age / (layer == 0 ? 2.0 : 3.0));
            volume = (float) Math.max(0.0001, gain * mix * level * rise * fade);
            Vec3 v = arrow.getDeltaMovement();
            double vr = d > 1e-3 ? v.dot(cam.subtract(pos)) / d : 0;
            double dop = SOUND_SPEED / Math.max(1e-3, SOUND_SPEED - vr);
            double base = layer == 0 || layer == 3 ? 1.0 : 0.82 + 0.46 * sn;
            pitch = (float) Mth.clamp(base * dop, 0.5, 2.0);
        }
    }
}
