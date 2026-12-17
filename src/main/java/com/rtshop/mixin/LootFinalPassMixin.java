package com.rtshop.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 4.10.6 (사용자 12-18 00:56 「고대 도시나 항아리 등에서 아직도 인챈트가 적용된 장비들이 스폰돼. 나오지 않게 제대로 모든 곳을 막아줘.」):
 * RT Shop 의 전리품 규칙은 전역 전리품 변경(GLM)의 하나라, 차례가 뒤인 다른 모드의 변경이 더한 것은 보지 못한다. Forge 가 모든 변경을 끝내고 결과를 돌려주는
 * 자리(ForgeHooks.modifyLoot 의 끝)에서 한 번 더 본다 — 인챈트가 붙은 것만 (LootRules.finalHook). Forge 의 메서드라 이름이 바뀌지 않는다 (remap = false).
 * 붙지 않아도 게임은 그대로 돌고 (require = 0), 그때는 RT Shop 의 차례에서만 본다.
 */
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class LootFinalPassMixin {
    @Inject(method = "modifyLoot(Lnet/minecraft/resources/ResourceLocation;Lit/unimi/dsi/fastutil/objects/ObjectArrayList;Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At("RETURN"), remap = false, require = 0)
    private static void rtshop$finalLoot(ResourceLocation id, ObjectArrayList<ItemStack> loot, LootContext ctx, CallbackInfoReturnable<ObjectArrayList<ItemStack>> cir) {
        try {
            com.rtshop.rules.LootRules.finalHook(id, cir.getReturnValue(), ctx);
        } catch (Throwable ignored) {
            // 손질하지 못하면 원래 결과 그대로
        }
    }
}
