package com.rtshop.rules;

import com.rtshop.RtShop;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 3.94.25 (RP-2, 사용자 12-07 14:29 "루비 쇠뇌 2종의 수리 재료를 다른 재료로 바꿔줘."): 모루에서 다른 재료로 고치기.
 * 수리 재료는 그 모드의 아이템 코드에 박혀 있어 데이터팩으로는 못 바꾼다 → 모루의 결과를 우리가 낸다 (config/rtshop/ranged.json 의 repair).
 * 셈은 바닐라의 재료 수리와 같다: 재료 하나에 최대 내구도의 1/4, 쓴 재료 수만큼 경험치 레벨, 이름을 바꾸면 +1, 고칠 때마다 다음 수리가 비싸짐, 40 레벨 이상이면 안 됨.
 * 원래 재료(네더 루비)로 고치는 길은 그대로 둔다 (바닐라 쪽 판정).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class RepairRules {
    private RepairRules() {
    }

    /** 이 물건을 모루에서 고칠 때 받는 다른 재료 (정해 둔 것이 없거나 그 재료가 이 게임에 없으면 null). */
    public static Item materialFor(ItemStack left) {
        if (left == null || left.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(left.getItem());
        if (id == null) return null;
        String m = RangedBalance.get().repair.get(id.toString());
        if (m == null || m.isBlank()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(m.trim());
        if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) return null;
        Item it = ForgeRegistries.ITEMS.getValue(rl);
        return it == null || it == Items.AIR ? null : it;
    }

    /** 고친 결과: 물건 · 경험치 레벨 · 쓴 재료 수. */
    public record Result(ItemStack output, int cost, int used) {
    }

    /** 바닐라의 재료 수리와 같은 셈. 고칠 것이 없으면 null. baseCost = 두 물건의 앞선 작업 비용의 합 (이벤트가 준다). */
    public static Result repair(ItemStack left, ItemStack right, String name, int baseCost) {
        if (!left.isDamageableItem() || left.getDamageValue() <= 0 || right.isEmpty()) return null;
        ItemStack out = left.copy();
        int per = Math.min(out.getDamageValue(), out.getMaxDamage() / 4);
        if (per <= 0) return null;
        int used = 0;
        while (per > 0 && used < right.getCount()) {
            out.setDamageValue(out.getDamageValue() - per);
            used++;
            per = Math.min(out.getDamageValue(), out.getMaxDamage() / 4);
        }
        int extra = used;
        if (name != null && !name.isBlank()) {
            if (!name.equals(left.getHoverName().getString())) {
                extra++;
                out.setHoverName(Component.literal(name));
            }
        } else if (left.hasCustomHoverName()) {
            extra++;
            out.resetHoverName();
        }
        int prior = Math.max(out.getBaseRepairCost(), right.getBaseRepairCost());
        out.setRepairCost(prior * 2 + 1);
        return new Result(out, baseCost + extra, used);
    }

    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        try {
            onAnvil$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("RepairRules.onAnvil", rtshop$t);
        }
    }

    private static void onAnvil$safe(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        Item mat = materialFor(left);
        if (mat == null || !right.is(mat) || !event.getOutput().isEmpty()) return;
        Result r = repair(left, right, event.getName(), event.getCost());
        if (r == null) return;
        boolean creative = event.getPlayer() != null && event.getPlayer().getAbilities().instabuild;
        if (r.cost() >= 40 && !creative) return;   // 바닐라의 "너무 비쌉니다" 와 같게 (결과 없음)
        event.setOutput(r.output());
        event.setCost(r.cost());
        event.setMaterialCost(r.used());
    }
}
