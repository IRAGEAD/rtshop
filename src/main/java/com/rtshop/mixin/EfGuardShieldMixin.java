package com.rtshop.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 4.10.0 (사용자 12-13 12:18 「방패로 막기와 가드/패링의 조작키를 분리할 수 있도록 해줘」): Epic Fight 는 방패를 들고 있으면 가드 요청을 보내지 않는다
 * (ControlEngine.maybeGuard 의 ShieldItem.class.isAssignableFrom(…) 둘 — 주 손 · 보조 손). 가드 키가 「사용」 키와 다른 키일 때만 그 검사를 「방패 아님」 으로
 * 답하게 한다 (client.GuardSplit). Epic Fight 20.14.16 ~ 20.15.2 의 소스에서 같은 모양임을 확인 — 모양이 달라지면 붙지 않고 (require = 0) Epic Fight 그대로 돈다.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.events.engine.ControlEngine", remap = false)
public abstract class EfGuardShieldMixin {
    @Redirect(method = "maybeGuard", at = @At(value = "INVOKE", target = "Ljava/lang/Class;isAssignableFrom(Ljava/lang/Class;)Z"), remap = false, require = 0)
    private boolean rtshop$shieldBlocksGuard(Class<?> shield, Class<?> held) {
        return com.rtshop.client.GuardSplit.shieldBlocks(shield, held);
    }
}
