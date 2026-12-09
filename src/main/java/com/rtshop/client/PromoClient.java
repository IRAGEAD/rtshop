package com.rtshop.client;

import com.rtshop.RtShop;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 4.3.0 센티넬 「강철 성벽」의 클라이언트 몫: 방패를 들고 있는 동안 느려지지 않는다.
 * 바닐라는 이 이벤트 뒤에 아이템을 쓰는 동안의 입력을 0.2 배로 줄이므로, 여기서 5 배로 맞춰 둔다 (서버 Promotion.currentKey → ClientGrowth.promo).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class PromoClient {
    private PromoClient() {
    }

    public static final String SENTINEL = "tank.2b";

    @SubscribeEvent
    public static void onInput(MovementInputUpdateEvent event) {
        try {
            onInput$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoClient.onInput", rtshop$t);
        }
    }

    private static void onInput$safe(MovementInputUpdateEvent event) {
        try {
            Player pl = event.getEntity();
            if (!SENTINEL.equals(ClientGrowth.promo) || pl.isPassenger() || !pl.isUsingItem() || !(pl.getUseItem().getItem() instanceof ShieldItem)) return;
            event.getInput().leftImpulse *= 5.0F;
            event.getInput().forwardImpulse *= 5.0F;
            steadyForTest++;
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoClient.onInput", rtshop$t);
        }
    }

    public static int steadyForTest;
}
