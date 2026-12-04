package com.rtshop.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 3.94.14 (CR-1): Epic Fight 의 AnimationClip.getPoseInTime 은 시간이 NaN 이면 이진 찾기 while 이 끝나지 않아 게임 화면이 영원히 멈춘다
 * (사용자 12-04 23:18 멈춤 기록). 들어오는 시간이 NaN · 무한이면 0 으로 바꾼다 (EfNanGuard). Epic Fight 가 없으면 아무 일도 하지 않는다.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.animation.AnimationClip", remap = false)
public abstract class EfClipNanGuardMixin {
    @ModifyVariable(method = "getPoseInTime", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false, require = 0)
    private float rtshop$finiteTime(float time) {
        return com.rtshop.compat.EfNanGuard.time(time);
    }
}
