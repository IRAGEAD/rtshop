package com.rtshop.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 3.90 (M-36): PartyGlowMixin 과 같은 일을 낮은 priority 로 한 번 더 건다 — 같은 물음(Minecraft.shouldEntityAppearGlowing)의 맨 앞에 끼어드는 다른 모드가
 * 있을 때, mixin 을 붙이는 차례가 어느 쪽이든 우리 것 하나는 그 모드보다 먼저 답하게 하려는 것이다. 파티원 · 핑이 아닌 생물은 건드리지 않는다.
 */
@Mixin(value = Minecraft.class, remap = false, priority = 400)
public abstract class PartyGlowEarlyMixin {
    @Inject(method = "*(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void rtshop$partyGlowEarly(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.rtshop.client.PartyClient.hook(entity) >= 0) cir.setReturnValue(true);
        } catch (Throwable ignored) {
        }
    }
}
