package com.rtshop.mixin;

import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 4.9.4 (사용자 12-12 「니코와 상호작용 했을 때 크래시」 · 「같은 오류들이 앞으로 절대 발생하지 않도록」):
 * 주민의 거래 목록이 아직 없으면 바닐라는 getOffers 안에서 그 자리에서 거래 목록을 만든다 (updateTrades). 게임 쪽에서도 그렇다 —
 * 우클릭 때 Epic Fight 등이 게임 쪽 주민의 상호작용을 직접 부르면, 게임이 서버와 상관없는 거래 목록을 혼자 만든다.
 * 모드팩 18 에서는 어떤 모드에 든 Fabric API 조각(fabric-object-builder-api-v1)의 믹스인이 마스터 어부의 「마을 종류별 보트」 거래와 맞지 않아,
 * 그 거래를 만드는 순간 InjectionError 로 게임이 꺼졌다 (RT Shop NPC 는 모두 5레벨 — 어부 NPC 니코 · 수산물 상인 · 오스카).
 * <ul>
 * <li>게임 쪽: 어떤 주민이든 거래 목록을 만들지 않는다 (빈 목록). 거래 창의 목록은 서버가 보내 주므로 게임 쪽 목록은 쓰이지 않는다.</li>
 * <li>서버 쪽: RT Shop NPC 는 거래 목록을 만들지 않는다 (RT Shop 의 창을 쓰고 바닐라 거래를 열지 않는다) — 저장할 때도 만들지 않는다.</li>
 * </ul>
 * 이 모드는 mixin 이름표(refmap)를 만들지 않으므로 개발 환경의 이름과 실제 게임의 이름을 둘 다 적는다.
 */
@Mixin(value = AbstractVillager.class, remap = false)
public abstract class VillagerOffersMixin {
    @Inject(method = {"getOffers", "m_6616_"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtshop$noLocalTrades(CallbackInfoReturnable<MerchantOffers> cir) {
        try {
            MerchantOffers instead = com.rtshop.rules.VillagerSafety.offersInstead((AbstractVillager) (Object) this);
            if (instead != null) cir.setReturnValue(instead);
        } catch (Throwable ignored) {
            // 판단하지 못하면 바닐라 그대로
        }
    }
}
