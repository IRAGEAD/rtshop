package com.rtshop.mixin;

import net.minecraft.client.renderer.OutlineBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 3.90 (M-36 윤곽 「나」): 발광 윤곽의 색을 정하는 곳(OutlineBufferSource.setColor — 빨강 · 초록 · 파랑 · 투명도)에서, 방금 물어본 생물이
 * 파티원이나 핑이 찍힌 생물이면 그 색(PartyClient.pendingOutline)으로 바꾼다. 게임은 생물마다 "윤곽을 그릴까 → 색 정하기"를 잇달아 하므로 그 값은 같은 생물의 것이다.
 * 이름 대신 꼴(정수 넷을 받는 메서드 — 그 클래스에 하나뿐)로 찾는다.
 */
@Mixin(value = OutlineBufferSource.class, remap = false)
public abstract class PartyGlowColorMixin {
    @ModifyVariable(method = "*(IIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false, require = 0)
    private int rtshop$red(int r) {
        int c = com.rtshop.client.PartyClient.pendingOutline;
        return c >= 0 ? c >> 16 & 255 : r;
    }

    @ModifyVariable(method = "*(IIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0)
    private int rtshop$green(int g) {
        int c = com.rtshop.client.PartyClient.pendingOutline;
        return c >= 0 ? c >> 8 & 255 : g;
    }

    @ModifyVariable(method = "*(IIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 2, remap = false, require = 0)
    private int rtshop$blue(int b) {
        int c = com.rtshop.client.PartyClient.pendingOutline;
        return c >= 0 ? c & 255 : b;
    }
}
