package com.rtshop.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 3.90 (M-36 윤곽 「나」): 게임이 "이 생물에 발광 윤곽을 그릴까"를 물을 때(Minecraft.shouldEntityAppearGlowing), 파티원과 핑이 찍힌 생물이면 그리게 한다 —
 * 화면에서만 켜는 것이라 다른 사람 · 서버에는 아무 표시도 생기지 않는다. 그 윤곽의 색은 바로 뒤에 PartyGlowColorMixin 이 정한다.
 * 이 모드는 mixin 이름표(refmap)를 만들지 않으므로 이름 대신 꼴(생물 하나를 받아 참 · 거짓을 돌려주는 메서드 — 그 클래스에 하나뿐)로 찾는다.
 */
@Mixin(value = Minecraft.class, remap = false)
public abstract class PartyGlowMixin {
    @Inject(method = "*(Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void rtshop$partyGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        try {
            int color = com.rtshop.client.PartyClient.outlineColor(entity);
            com.rtshop.client.PartyClient.pendingOutline = color;
            if (color >= 0 && !cir.getReturnValueZ()) cir.setReturnValue(true);
        } catch (Throwable ignored) {
            // 윤곽을 못 그릴 뿐, 게임은 그대로
        }
    }
}
