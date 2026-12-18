package com.rtshop.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 4.10.8 (사용자 12-18 19:56 「모드 갑옷의 텍스처가 깨져서 보라색/검은색 사각형으로 보이는 문제를 해결해줘.」):
 * Forge 의 갑옷 갈고리가 답을 돌려줄 때, Armor Model API 의 갑옷 (RPG Series 의 로브 · 갑옷) 이면 그 3D 모형과 제 그림으로 바꾼다 — Epic Fight 가 전투 모드에서
 * 이 갈고리로 모형과 그림을 묻는다 (client/GeoArmorBridge). Forge 의 메서드라 이름이 바뀌지 않는다 (remap = false). 붙지 않으면 전과 같다 (require = 0).
 */
@Mixin(value = ForgeHooksClient.class, remap = false)
public abstract class GeoArmorHooksMixin {
    @Inject(method = "getArmorModel(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;Lnet/minecraft/client/model/HumanoidModel;)Lnet/minecraft/client/model/Model;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void rtshop$geoArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> fallback, CallbackInfoReturnable<Model> cir) {
        try {
            HumanoidModel<?> m = com.rtshop.client.GeoArmorBridge.model(stack, slot);
            if (m != null) cir.setReturnValue(m);
        } catch (Throwable ignored) {
            // 원래 답 그대로
        }
    }

    @Inject(method = "getArmorTexture(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Ljava/lang/String;Lnet/minecraft/world/entity/EquipmentSlot;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void rtshop$geoArmorTexture(Entity entity, ItemStack stack, String fallback, EquipmentSlot slot, String type, CallbackInfoReturnable<String> cir) {
        try {
            if (type != null) return;   // 염색 덧그림 같은 것은 그대로
            String t = com.rtshop.client.GeoArmorBridge.texture(stack);
            if (t != null) cir.setReturnValue(t);
        } catch (Throwable ignored) {
            // 원래 답 그대로
        }
    }
}
