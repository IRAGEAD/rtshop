package com.rtshop.test;

import com.rtshop.shop.EconomyAudit;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * 4.10.9 자체 점검 (서버) — 사용자 12-18 19:56 「starcatcher 모드를 업데이트하는 것이 아예 안되는 건지 알아봐 주고, 문제되는 부분을 알려주거나 해결해줘.」
 * Starcatcher 5 의 낚시 상자 보트 염색은 보이는 결과 (참나무 보트) 와 실제 결과 (넣은 보트) 가 다르다 — 경제 점검이 보이는 결과로 셈해 돈 불리기 16건으로 보았다.
 */
final class Test4109 {
    private Test4109() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.10.9 (12-18: a recipe whose shown result is only a display — it hands back what was put in, like Starcatcher 5's tackle box boat dyeing — is not counted as a way to make money)");
        Test389.step("4.10.9 display-only recipes", () -> displayOnly(server));
    }

    /** 보트 (참나무 · 가문비) + 붉은 염료 → 보이는 결과는 참나무 보트. keep = 실제로는 넣은 보트를 돌려준다. */
    private static CraftingRecipe recolor(boolean keep) {
        NonNullList<Ingredient> ings = NonNullList.create();
        ings.add(Ingredient.of(Items.OAK_BOAT, Items.SPRUCE_BOAT));
        ings.add(Ingredient.of(Items.RED_DYE));
        return new CraftingRecipe() {
            @Override
            public CraftingBookCategory category() {
                return CraftingBookCategory.MISC;
            }

            @Override
            public boolean matches(CraftingContainer grid, Level lv) {
                return true;
            }

            @Override
            public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
                if (!keep) return new ItemStack(Items.OAK_BOAT);
                for (int i = 0; i < grid.getContainerSize(); i++) {
                    ItemStack st = grid.getItem(i);
                    if (st.is(Items.OAK_BOAT) || st.is(Items.SPRUCE_BOAT)) return st.copyWithCount(1);
                }
                return ItemStack.EMPTY;
            }

            @Override
            public boolean canCraftInDimensions(int w, int h) {
                return w * h >= 2;
            }

            @Override
            public ItemStack getResultItem(RegistryAccess access) {
                return new ItemStack(Items.OAK_BOAT);
            }

            @Override
            public NonNullList<Ingredient> getIngredients() {
                return ings;
            }

            @Override
            public ResourceLocation getId() {
                return new ResourceLocation("rtshop", "test_recolor_" + keep);
            }

            @Override
            public RecipeSerializer<?> getSerializer() {
                return RecipeSerializer.SHAPELESS_RECIPE;
            }
        };
    }

    private static void displayOnly(MinecraftServer server) {
        boolean keeps = EconomyAudit.displayOnly(recolor(true), new ItemStack(Items.OAK_BOAT), server);
        boolean makes = EconomyAudit.displayOnly(recolor(false), new ItemStack(Items.OAK_BOAT), server);
        // 흔한 조합법 (결과가 재료에 없는 것) 은 만들어 보지도 않는다
        boolean plain = false;
        Recipe<?> planks = server.getRecipeManager().byKey(new ResourceLocation("minecraft", "oak_planks")).orElse(null);
        if (planks instanceof CraftingRecipe cr) plain = EconomyAudit.displayOnly(cr, cr.getResultItem(server.registryAccess()), server);
        SelfTest.check("4.10.9 a recipe that shows one result but hands back the item put in (any boat + dye shown as an oak boat) is recognised as display-only; one that really makes the shown "
                        + "item, and an ordinary recipe, are not",
                keeps && !makes && !plain && planks != null, "keeps " + keeps + " · makes " + makes + " · oak planks " + plain);

        // Starcatcher 5 가 있으면: 그 염색 조합법이 실제로 그렇게 읽힌다
        Recipe<?> dye = server.getRecipeManager().byKey(new ResourceLocation("starcatcher", "dye_tackle_box_boat_red")).orElse(null);
        if (dye instanceof CraftingRecipe cr) {
            ItemStack shown = cr.getResultItem(server.registryAccess());
            boolean seen = EconomyAudit.displayOnly(cr, shown, server);
            SelfTest.check("4.10.9 Starcatcher 5's tackle box boat dyeing (shown as an oak tackle box boat, really the boat put in) is recognised as display-only",
                    seen, "shown " + shown + " · display-only " + seen);
        } else {
            SelfTest.check("4.10.9 Starcatcher 5's tackle box boat dyeing is recognised as display-only (skipped: this Starcatcher has no such recipe)", true, "no starcatcher:dye_tackle_box_boat_red");
        }
    }
}
