package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.rank.LeaderboardBlock;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 불씨의 비석을 바라볼 때 블록 테두리(조준 표시)를 그리지 않는다 (3.90.1, 사용자 11-29 23:58 스크린샷):
 * 비석은 여섯 칸짜리 한 덩어리인데 바라보는 한 칸에만 네모가 그려져 판 위에 칸이 따로 보였다. 우클릭(순위 창)은 그대로 된다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class LeaderboardClient {
    private LeaderboardClient() {
    }

    /** 점검용: 테두리를 막은 횟수. */
    public static long hiddenForTest;

    @SubscribeEvent
    public static void onHighlight(RenderHighlightEvent.Block event) {
        try {
            onHighlight$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LeaderboardClient.onHighlight", rtshop$t);
        }
    }

    private static void onHighlight$safe(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || event.getTarget() == null) return;
        if (mc.level.getBlockState(event.getTarget().getBlockPos()).getBlock() instanceof LeaderboardBlock) {
            event.setCanceled(true);
            hiddenForTest++;
        }
    }
}
