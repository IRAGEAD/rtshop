package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 4.4.2 화면 쪽 화살 돌보기: 로켓 추진 화살 (점화 · 날아가는 소리 · 꼬리) 과 최초의 불꽃 (날아가는 소리) 을 화살 자신의 틱이 아니라 화면 틱마다 돌본다.
 * 모드팩의 Entity Culling 처럼 화면 밖 · 블록 뒤라고 본 개체의 틱을 건너뛰는 모드가 있으면, 화살의 틱에서 시작하던 소리 · 꼬리가 나오지 않았음
 * (모드팩 화면 시험 「4.4.0 a fully drawn rocket arrow ignites on the screen too」 가 세 번 이어 실패).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ProjectileWatch {
    private ProjectileWatch() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ProjectileWatch.onClientTick", rtshop$t);
        }
    }

    private static void onClientTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        RocketClient.watch(mc);
        FirstFlameClient.watch(mc);
    }
}
