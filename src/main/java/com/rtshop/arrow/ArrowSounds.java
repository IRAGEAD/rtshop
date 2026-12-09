package com.rtshop.arrow;

import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 4.4.0 새 화살의 소리 (사용자 12-09 16:21 「속도감을 잘 표현하는 효과음 — 특히 날아갈 때」 · 16:44 「점화 더 실감나게」 · 16:40 · 17:13 「맞았을 때 타격감 · 실제처럼」
 * → 고르신 ㄱ-3 「찢는 미사일」 · 맞을 때 「나 · 더 날카롭게」). 소리 파일은 모두 tools/gen_rocket_sounds.py 가 숫자로 합성한 것 (sounds/arrow/…).
 * 날아가는 소리 셋 (심지 · 느릴 때 · 빠를 때) 은 화면 쪽 RocketSounds 가 화살을 따라 움직이며 크기 · 높이를 매 틱 바꾼다 (거리도 그쪽에서 셈 — 이 셋은 sounds.json 에서 attenuation 없음).
 * 맞을 때는 재질 다섯 × 세기 셋 (빠르기로 고름), 쏜 사람에게만 가는 알림 셋.
 */
public final class ArrowSounds {
    private ArrowSounds() {
    }

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, RtShop.MODID);

    public static final String[] MATERIALS = {"flesh", "wood", "stone", "metal", "soft"};

    public static final RegistryObject<SoundEvent> ROCKET_FUSE = reg("arrow.rocket.fuse");
    public static final RegistryObject<SoundEvent> ROCKET_LOW = reg("arrow.rocket.flight_low");
    public static final RegistryObject<SoundEvent> ROCKET_HIGH = reg("arrow.rocket.flight_high");
    public static final RegistryObject<SoundEvent> ROCKET_IGNITE = reg("arrow.rocket.ignite");
    public static final RegistryObject<SoundEvent> ROCKET_PASS = reg("arrow.rocket.passby");
    public static final RegistryObject<SoundEvent> ROCKET_SPUTTER = reg("arrow.rocket.sputter");
    public static final RegistryObject<SoundEvent> ROCKET_FIZZLE = reg("arrow.rocket.fizzle");
    @SuppressWarnings("unchecked")
    private static final RegistryObject<SoundEvent>[][] HIT = new RegistryObject[MATERIALS.length][3];
    @SuppressWarnings("unchecked")
    private static final RegistryObject<SoundEvent>[] CONFIRM = new RegistryObject[3];
    /** 도탄 화살이 튕길 때 「땅!」 (쇳소리 + 휘는 소리). */
    public static final RegistryObject<SoundEvent> RICOCHET = reg("arrow.ricochet.bounce");
    /** 산탄 화살을 쏠 때 「퍽」. */
    public static final RegistryObject<SoundEvent> SCATTER_SHOT = reg("arrow.scatter.shot");

    static {
        for (int m = 0; m < MATERIALS.length; m++) {
            for (int i = 0; i < 3; i++) HIT[m][i] = reg("arrow.rocket.hit_" + MATERIALS[m] + "_" + (i + 1));
        }
        for (int i = 0; i < 3; i++) CONFIRM[i] = reg("arrow.rocket.confirm_" + (i + 1));
    }

    private static RegistryObject<SoundEvent> reg(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(RtShop.MODID, id)));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
    }

    /** 세기 1 ~ 3 (빠르기 0 ~ 1 을 셋으로). */
    public static int level(double speedNorm) {
        return speedNorm < 0.34 ? 1 : speedNorm < 0.67 ? 2 : 3;
    }

    public static SoundEvent hit(int material, double speedNorm) {
        return HIT[Math.max(0, Math.min(MATERIALS.length - 1, material))][level(speedNorm) - 1].get();
    }

    public static SoundEvent confirm(double speedNorm) {
        return CONFIRM[level(speedNorm) - 1].get();
    }
}
