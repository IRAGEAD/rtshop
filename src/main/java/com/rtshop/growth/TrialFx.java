package com.rtshop.growth;

import com.rtshop.RtShop;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 4.4.2 시련 공간의 하늘 알갱이 (사용자 12-09 17:32 — 파이터 「거인의 대장간」 · 헌터 「숲속 빈터」 · 소서러 「별 관측탑」):
 * 스스로 빛나는 작은 알갱이 셋. 서버가 TrialArena.ambient 에서 뿌리고, 모습 (색 · 깜빡임 · 떠다님) 은 화면 쪽 AmbientGlowParticle 이 정한다.
 * <ul>
 *   <li>firefly — 반딧불이: 연두빛, 천천히 떠돌며 깜빡임 (숲속 빈터)</li>
 *   <li>ember — 불티: 주황빛, 위로 날아오르며 식음 (거인의 대장간)</li>
 *   <li>twinkle — 별빛: 희푸른 빛, 제자리에서 반짝 켜졌다 꺼짐 (별 관측탑)</li>
 * </ul>
 */
public final class TrialFx {
    private TrialFx() {
    }

    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, RtShop.MODID);

    public static final RegistryObject<SimpleParticleType> FIREFLY = PARTICLES.register("firefly", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> EMBER = PARTICLES.register("ember", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> TWINKLE = PARTICLES.register("twinkle", () -> new SimpleParticleType(false));
    /** 4.4.4: 흘러내리는 불티 — 흰 금빛에서 주황으로 식으며 아래로 떨어짐 (최초의 불꽃 1인칭 화살촉). 바닐라 가루 알갱이는 늘 위로 떠서 바꿈. */
    public static final RegistryObject<SimpleParticleType> DRIP = PARTICLES.register("spark_drip", () -> new SimpleParticleType(false));

    public static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }
}
