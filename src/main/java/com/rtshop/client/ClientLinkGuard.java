package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.net.LinkGuard;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 3.94.9 (DC-7 후속): 화면 쪽 연결의 읽기 시간 초과도 늘린다 — 서버가 잠깐 멈춰(30 초 넘게) 아무것도 보내지 못해도 화면이 먼저 끊지 않게.
 * 자세한 까닭은 {@link LinkGuard}.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ClientLinkGuard {
    private ClientLinkGuard() {
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        try {
            onLoggingIn$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientLinkGuard.onLoggingIn", rtshop$t);
        }
    }

    private static void onLoggingIn$safe(ClientPlayerNetworkEvent.LoggingIn event) {
        String r = LinkGuard.widen(event.getConnection());
        LinkGuard.noteClient(r);
        if (r.contains("->")) RtShop.LOGGER.info("[rtshop] 서버 연결: 읽기 시간 초과 {} (서버가 잠깐 멈춰도 먼저 끊지 않게)", r);
    }
}
