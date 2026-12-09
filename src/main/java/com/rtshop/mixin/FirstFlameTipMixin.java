package com.rtshop.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 4.4.3 (사용자 12-10 06:25 「진행」): 아이템을 그리기 직전 — 내가 1인칭으로 최초의 불꽃을 당기는 활이면 그 그림의 화살촉이 화면 어디에 그려질지 잰다
 * (FirstFlameFx.captureItem). 다른 모드가 1인칭 활을 바꿔 그려도 (모드팩의 에픽 파이트 1인칭 몸) 화살촉의 빛 · 불티가 그 자리에서 나오게.
 * 이 모드는 mixin 이름표 (refmap) 를 만들지 않으므로 메서드 이름 대신 모양 (인자) 으로 고름 — 개발 환경과 실제 게임에서 이름이 달라도 붙음.
 */
@Mixin(value = ItemRenderer.class, remap = false)
public abstract class FirstFlameTipMixin {
    @Inject(method = "*(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At("HEAD"), remap = false, require = 0)
    private void rtshop$firstFlameTip(ItemStack stack, ItemDisplayContext ctx, boolean leftHand, PoseStack pose, MultiBufferSource buffer, int light, int overlay,
                                      BakedModel model, CallbackInfo ci) {
        try {
            com.rtshop.client.FirstFlameFx.captureItem(stack, ctx, leftHand, pose, model);
        } catch (Throwable ignored) {
            // 재지 못하면 바닐라 1인칭에 맞춘 자리를 씀
        }
    }
}
