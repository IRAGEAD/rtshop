package com.rtshop.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 4.4.3 (사용자 12-10 06:25 「진행」): 에픽 파이트가 사람 몸을 그릴 때는 바닐라 층 대신 PatchedArrowLayer 가 몸에 꽂힌 화살을 그 모델의 뼈대를 따라 그린다 —
 * 화살 하나를 그리기 직전 (자리 · 방향이 정해진 때) 같은 자리에 효과 화살의 색 띠를 두른다 (ArrowLooks.efBand). 에픽 파이트가 없으면 붙지 않는다.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.renderer.patched.layer.PatchedArrowLayer", remap = false)
public abstract class EfStuckBandMixin {
    @Inject(method = "renderStuckItem", at = @At("HEAD"), remap = false, require = 0)
    private void rtshop$band(PoseStack pose, MultiBufferSource buffers, int light, Entity entity, float x, float y, float z, float partialTick, CallbackInfo ci) {
        try {
            com.rtshop.client.ArrowLooks.efBand(pose, buffers, light, entity, x, y, z);
        } catch (Throwable ignored) {
            // 띠만 빠짐
        }
    }
}
