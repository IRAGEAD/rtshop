package com.rtshop.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 3.94.14 (CR-1): Epic Fight 의 TransformSheet.getInterpolationInfo 도 AnimationClip 과 같은 이진 찾기라, 시간이 NaN 이면 끝나지 않는다.
 * 들어오는 시간이 NaN · 무한이면 0 으로 바꾼다 (EfNanGuard). Epic Fight 가 없으면 아무 일도 하지 않는다.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.api.animation.TransformSheet", remap = false)
public abstract class EfSheetNanGuardMixin {
    @ModifyVariable(method = "getInterpolationInfo", at = @At("HEAD"), argsOnly = true, ordinal = 0, remap = false, require = 0)
    private float rtshop$finiteTime(float time) {
        return com.rtshop.compat.EfNanGuard.time(time);
    }
}
