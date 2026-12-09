package com.rtshop.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 4.4.3: 에픽 파이트가 한 사람의 꽂힌 화살을 그리기 시작할 때 — 몇 번째 화살인지 세는 수를 처음으로 (EfStuckBandMixin 이 그 차례로 띠의 색을 고름). */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.renderer.patched.layer.PatchedStuckInBodyLayer", remap = false)
public abstract class EfStuckResetMixin {
    @Inject(method = "renderLayer", at = @At("HEAD"), remap = false, require = 0)
    private void rtshop$reset(CallbackInfo ci) {
        com.rtshop.client.ArrowLooks.efReset();
    }
}
