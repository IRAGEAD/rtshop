package com.rtshop.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * 4.4.2 시련 공간의 하늘 알갱이 (TrialFx) — 스스로 빛나서 (밤 · 어두운 기억의 차원에서도) 또렷하게 보인다.
 * <ul>
 *   <li>반딧불이: 연두빛 · 천천히 떠돎 · 숨 쉬듯 깜빡임 (5 ~ 10 초)</li>
 *   <li>불티: 노란빛에서 붉은빛으로 식으며 흔들흔들 위로 (2 ~ 4 초)</li>
 *   <li>별빛: 네 갈래 반짝임 · 제자리에서 켜졌다 꺼짐 (2 ~ 4.5 초)</li>
 * </ul>
 */
public class AmbientGlowParticle extends TextureSheetParticle {
    public enum Kind {FIREFLY, EMBER, TWINKLE, DRIP}

    /** 점검용: 화면이 만든 알갱이 수 (종류마다). */
    public static final int[] CREATED = new int[4];

    private final Kind kind;
    private final float phase, size0, r0, g0, b0;

    protected AmbientGlowParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, Kind kind, SpriteSet sprites) {
        super(level, x, y, z);
        this.kind = kind;
        this.hasPhysics = false;
        this.gravity = 0F;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        pickSprite(sprites);
        switch (kind) {
            case FIREFLY -> {
                lifetime = 100 + random.nextInt(100);
                friction = 0.94F;
                size0 = 0.1F + random.nextFloat() * 0.05F;
                r0 = 0.72F + random.nextFloat() * 0.12F;
                g0 = 1.0F;
                b0 = 0.28F + random.nextFloat() * 0.12F;
                xd = vx * 0.2 + (random.nextFloat() - 0.5) * 0.02;
                yd = vy * 0.2 + (random.nextFloat() - 0.5) * 0.01;
                zd = vz * 0.2 + (random.nextFloat() - 0.5) * 0.02;
            }
            case EMBER -> {
                lifetime = 40 + random.nextInt(40);
                friction = 0.97F;
                size0 = 0.05F + random.nextFloat() * 0.05F;
                r0 = 1.0F;
                g0 = 0.7F + random.nextFloat() * 0.15F;
                b0 = 0.25F;
                xd = vx * 0.2 + (random.nextFloat() - 0.5) * 0.03;
                yd = 0.035 + random.nextFloat() * 0.035 + Math.max(0, vy) * 0.2;
                zd = vz * 0.2 + (random.nextFloat() - 0.5) * 0.03;
            }
            case DRIP -> {
                // 4.4.4 흘러내리는 불티 (최초의 불꽃 화살촉): 눈 앞 1칸에 뿌리므로 아주 작게, 짧게
                lifetime = 12 + random.nextInt(10);
                friction = 0.96F;
                size0 = 0.006F + random.nextFloat() * 0.006F;
                r0 = 1.0F;
                g0 = 0.92F;
                b0 = 0.62F;
                xd = vx + (random.nextFloat() - 0.5) * 0.002;
                yd = Math.min(0, vy) - random.nextFloat() * 0.002;
                zd = vz + (random.nextFloat() - 0.5) * 0.002;
            }
            default -> {
                lifetime = 40 + random.nextInt(50);
                friction = 0.9F;
                size0 = 0.28F + random.nextFloat() * 0.3F;
                boolean warm = random.nextInt(4) == 0;
                r0 = warm ? 1.0F : 0.82F;
                g0 = warm ? 0.93F : 0.9F;
                b0 = warm ? 0.78F : 1.0F;
                xd = vx * 0.05;
                yd = vy * 0.05;
                zd = vz * 0.05;
            }
        }
        quadSize = size0;
        setColor(r0, g0, b0);
        alpha = 0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        float t = (float) age / Math.max(1, lifetime);
        switch (kind) {
            case FIREFLY -> {
                // 떠돎: 매 틱 조금씩 다른 쪽으로 · 너무 빨라지지 않게
                xd += (random.nextFloat() - 0.5) * 0.008;
                yd += (random.nextFloat() - 0.5) * 0.005;
                zd += (random.nextFloat() - 0.5) * 0.008;
                double sp = Math.sqrt(xd * xd + yd * yd + zd * zd);
                if (sp > 0.05) {
                    xd *= 0.05 / sp;
                    yd *= 0.05 / sp;
                    zd *= 0.05 / sp;
                }
                float blink = Mth.sin(age * 0.11F + phase);
                blink = blink > 0 ? blink * blink : 0F;
                alpha = edge(t, 0.1F) * (0.25F + 0.75F * blink);
                quadSize = size0 * (0.8F + 0.35F * blink);
            }
            case EMBER -> {
                xd += Mth.sin(age * 0.3F + phase) * 0.003;
                zd += Mth.cos(age * 0.27F + phase) * 0.003;
                yd += 0.001;
                // 노랑 → 주황 → 붉게 식음
                setColor(r0, g0 * (1F - 0.65F * t), b0 * (1F - t));
                alpha = edge(t, 0.08F) * (0.85F + 0.15F * Mth.sin(age * 0.9F + phase));
                quadSize = size0 * (1F - 0.45F * t);
            }
            case DRIP -> {
                yd -= 0.0016;   // 떨어짐
                // 흰 금빛 → 주황으로 식음
                setColor(r0, g0 * (1F - 0.4F * t), b0 * (1F - 0.75F * t));
                alpha = edge(t, 0.05F);
                quadSize = size0 * (1F - 0.5F * t);
            }
            default -> {
                float s = Mth.sin(t * Mth.PI);
                float spark = 0.8F + 0.2F * Mth.sin(age * 1.3F + phase);
                alpha = s * s * spark;
                quadSize = size0 * (0.55F + 0.45F * s);
            }
        }
    }

    /** 처음과 끝을 부드럽게 (0 → 1 → 0). */
    private static float edge(float t, float w) {
        if (t < w) return t / w;
        if (t > 1F - w * 2) return Math.max(0F, (1F - t) / (w * 2));
        return 1F;
    }

    @Override
    public int getLightColor(float partialTick) {
        return 0xF000F0;   // 스스로 빛남
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final Kind kind;

        public Provider(SpriteSet sprites, Kind kind) {
            this.sprites = sprites;
            this.kind = kind;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            CREATED[kind.ordinal()]++;
            return new AmbientGlowParticle(level, x, y, z, vx, vy, vz, kind, sprites);
        }
    }
}
