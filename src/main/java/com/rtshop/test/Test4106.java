package com.rtshop.test;

import com.rtshop.rules.EnchantRules;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.LootRules;
import com.rtshop.rules.MobRules;
import com.rtshop.rules.RecipeRules;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.10.6 자체 점검 (서버) — 사용자 12-18 00:56 「고대 도시나 항아리 등에서 아직도 인챈트가 적용된 장비들이 스폰돼. 나오지 않게 제대로 모든 곳을 막아줘.」
 * 서버의 모드 파일을 살펴 찾은 남은 길: Supplementaries 의 항아리 (블록을 깨서 나오는 표 — 인챈트된 철 투구 · 장화), 보스의 표 (선장 코넬리아의 인챈트된 투구),
 * 결과물에 인챈트가 붙는 조합법 (크라켄 삼지창 · The Illusioner 의 인챈트 북), 그리고 우리 규칙 뒤에 다른 모드가 더하는 것.
 */
final class Test4106 {
    private Test4106() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.10.6 (12-18: nothing enchanted comes out of any loot table — block loot such as urns, boss loot, loot other mods add later — or out of a recipe)");
        Test389.step("4.10.6 enchant pass", () -> pass(server, level));
        Test389.step("4.10.6 after every loot modifier", () -> hook(server, level));
        Test389.step("4.10.6 boss drops and recipes", () -> bossAndRecipes(server, level));
        Test389.step("4.10.6 urns in the pack", () -> pack(server, level));
    }

    private static ItemStack sword() {
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.enchant(Enchantments.SHARPNESS, 3);
        return s;
    }

    private static ItemStack book() {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.MENDING, 1));
    }

    private static ObjectArrayList<ItemStack> loot() {
        ObjectArrayList<ItemStack> l = new ObjectArrayList<>();
        ItemStack legs = new ItemStack(Items.IRON_LEGGINGS);
        legs.enchant(Enchantments.SWIFT_SNEAK, 2);
        l.add(sword());
        l.add(book());
        l.add(new ItemStack(Items.IRON_CHESTPLATE));
        l.add(legs);
        return l;
    }

    private static Vec3 at(ServerLevel level) {
        return Vec3.atCenterOf(level.getSharedSpawnPos());
    }

    private static void pass(MinecraftServer server, ServerLevel level) {
        ItemPolicy.Config d = ItemPolicy.Config.defaults();
        ItemPolicy.setForTest(d);
        try {
            LootContext ctx = new LootContext.Builder(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at(level)).create(LootContextParamSets.CHEST)).create(null);
            // 이름에 reward · gift 가 들어 야생 상자로 치지 않던 표
            ObjectArrayList<ItemStack> l = loot();
            LootRules.enchantPass(new ResourceLocation("somemod", "chests/reward_gift_box"), l, ctx);
            boolean any = l.size() == 1 && l.get(0).is(Items.IRON_CHESTPLATE);
            // 블록의 표: 인챈트를 붙이지 않는 표는 그대로 (도구의 실크 터치를 묻는 유리 · 행운을 묻는 광석도)
            l = loot();
            LootRules.enchantPass(new ResourceLocation("minecraft", "blocks/glass"), l, ctx);
            boolean blockKept = l.size() == 4 && l.get(0).isEnchanted();
            boolean tables = LootRules.enchantingTable(server, new ResourceLocation("minecraft", "chests/end_city_treasure"))
                    && !LootRules.enchantingTable(server, new ResourceLocation("minecraft", "blocks/glass"))
                    && !LootRules.enchantingTable(server, new ResourceLocation("minecraft", "blocks/diamond_ore"))
                    && !LootRules.enchantingTable(server, new ResourceLocation("minecraft", "blocks/stone"));
            // 보스의 것 (bossLootTables): 물건은 남기고 인챈트만 뗀다, 인챈트 북은 뺀다
            l = loot();
            String bossTable = d.bossLootTables.isEmpty() ? "" : d.bossLootTables.iterator().next();
            boolean boss = !bossTable.isEmpty();
            if (boss) {
                LootRules.enchantPass(new ResourceLocation(bossTable), l, ctx);
                boss = l.size() == 3 && l.stream().noneMatch(EnchantRules::enchanted) && l.get(0).is(Items.DIAMOND_SWORD) && l.get(2).is(Items.IRON_LEGGINGS);
            }
            // RT Shop 의 표는 그대로
            l = loot();
            LootRules.enchantPass(new ResourceLocation("rtshop", "chests/anything"), l, ctx);
            boolean ours = l.size() == 4 && l.get(0).isEnchanted();
            // 끄면 그대로
            ItemPolicy.Config off = ItemPolicy.Config.defaults();
            off.noEnchantedSources = false;
            ItemPolicy.setForTest(off);
            l = loot();
            LootRules.enchantPass(new ResourceLocation("somemod", "chests/reward_gift_box"), l, ctx);
            boolean offKept = l.size() == 4;
            SelfTest.check("4.10.6 the enchant pass takes enchanted books and enchanted gear out of any loot table (also one a wild-chest rule skipped), strips only the enchantments from boss loot, "
                            + "leaves block tables that do not enchant, RT Shop's own tables and everything when noEnchantedSources is off",
                    any && blockKept && tables && boss && ours && offKept && d.noEnchantedSources && ItemPolicy.Config.VERSION >= 18,
                    "any=" + any + " blockKept=" + blockKept + " tables=" + tables + " boss=" + boss + " ours=" + ours + " off=" + offKept);
        } finally {
            ItemPolicy.reload();
        }
    }

    /** 진짜로 굴린다: 엔드 시티 상자 30번 — 인챈트가 붙은 것이 없고, 모든 전리품 변경 뒤의 손질 (Forge 의 전리품 갈고리에 붙인 믹스인) 이 그때마다 불린다. */
    private static void hook(MinecraftServer server, ServerLevel level) {
        int calls = LootRules.finalHookCalls;
        LootParams p = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at(level)).create(LootContextParamSets.CHEST);
        LootTable lt = server.getLootData().getLootTable(new ResourceLocation("minecraft", "chests/end_city_treasure"));
        int bad = 0, items = 0;
        for (int i = 0; i < 30; i++) {
            for (ItemStack st : lt.getRandomItems(p)) {
                if (st.isEmpty()) continue;
                items++;
                if (EnchantRules.enchanted(st)) bad++;
            }
        }
        int hooked = LootRules.finalHookCalls - calls;
        SelfTest.check("4.10.6 the enchant pass runs once more after every loot modifier has finished (the hook on Forge's loot step is in place): 30 end city chests call it 30 times and give nothing enchanted",
                hooked >= 30 && bad == 0 && items > 20, "hooked=" + hooked + " items=" + items + " enchanted=" + bad);
    }

    private static void bossAndRecipes(MinecraftServer server, ServerLevel level) {
        Vec3 v = at(level);
        // 보스가 코드로 떨어뜨리는 것: 인챈트만 떼고 준다. 보스가 주운 사람의 물건은 그대로
        ItemStack bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.POWER_ARROWS, 2);
        ItemEntity e1 = new ItemEntity(level, v.x, v.y, v.z, sword()), e2 = new ItemEntity(level, v.x, v.y, v.z, new ItemStack(Items.DIAMOND, 3)),
                e3 = new ItemEntity(level, v.x, v.y, v.z, bow.copy());
        int n = MobRules.bossEnchantStrip(List.of(e1, e2, e3), List.of(bow.copy()));
        boolean drops = n == 1 && !e1.getItem().isEnchanted() && e1.getItem().is(Items.DIAMOND_SWORD) && e3.getItem().isEnchanted() && e2.getItem().getCount() == 3;
        // 조합법: 결과물에 인챈트가 붙으면 인챈트 없이, 인챈트 북이면 막음, 보통 조합법은 그대로
        RegistryAccess reg = server.registryAccess();
        NonNullList<Ingredient> ing = NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.STICK));
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(Enchantments.LOYALTY, 1);
        ShapedRecipe shaped = new ShapedRecipe(new ResourceLocation("rtshop_test", "t4106_trident"), "", CraftingBookCategory.EQUIPMENT, 1, 1, ing, trident);
        ShapelessRecipe books = new ShapelessRecipe(new ResourceLocation("rtshop_test", "t4106_book"), "", CraftingBookCategory.MISC, book(), ing);
        ShapedRecipe plain = new ShapedRecipe(new ResourceLocation("rtshop_test", "t4106_plain"), "", CraftingBookCategory.EQUIPMENT, 1, 1, ing, new ItemStack(Items.TRIDENT));
        Recipe<?> a = EnchantRules.recipeWithoutEnchant(shaped, reg);
        boolean stripped = a != null && a != shaped && a instanceof ShapedRecipe && a.getId().equals(shaped.getId()) && a.getResultItem(reg).is(Items.TRIDENT) && !a.getResultItem(reg).isEnchanted()
                && shaped.getResultItem(reg).isEnchanted();
        boolean blocked = EnchantRules.recipeWithoutEnchant(books, reg) == null;
        boolean same = EnchantRules.recipeWithoutEnchant(plain, reg) == plain;
        // 지금 게임의 조합법 전부: 결과물에 인챈트가 붙은 것이 없다 (모드팩: 크라켄 삼지창 · The Illusioner 의 책)
        List<String> bad = new ArrayList<>();
        for (Recipe<?> r : server.getRecipeManager().getRecipes()) {
            try {
                ItemStack out = r.getResultItem(reg);
                if (EnchantRules.enchanted(out) && !ItemPolicy.lootKeepsEnchant(out) && bad.size() < 6) bad.add(r.getId().toString());
            } catch (Throwable ignored) {
            }
        }
        SelfTest.check("4.10.6 a boss's own drops lose only their enchantments (an item the boss picked up from a player keeps them), a recipe whose result is enchanted gives it plain, "
                        + "a recipe for an enchanted book is off, and no recipe in the game gives an enchanted result",
                drops && stripped && blocked && same && bad.isEmpty(),
                "drops=" + drops + " n=" + n + " stripped=" + stripped + " blocked=" + blocked + " same=" + same + " bad=" + bad + " rebuilt=" + RecipeRules.lastEnchantStripped);
    }

    /** 모드팩: Supplementaries 의 항아리 — 블록을 깨서 나오는 표라 그동안 규칙을 거치지 않았다 (인챈트된 철 투구 · 장화가 나옴). */
    private static void pack(MinecraftServer server, ServerLevel level) {
        if (!ModList.get().isLoaded("supplementaries")) return;
        ResourceLocation urn = new ResourceLocation("supplementaries", "blocks/urn"), rare = new ResourceLocation("supplementaries", "blocks/urn_loot/rare");
        boolean ench = LootRules.enchantingTable(server, urn) && LootRules.enchantingTable(server, rare);
        LootParams bp = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at(level)).withParameter(LootContextParams.BLOCK_STATE, Blocks.STONE.defaultBlockState())
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY).create(LootContextParamSets.BLOCK);
        LootTable lt = server.getLootData().getLootTable(rare);
        int[] raw = {0};
        int bad = 0, items = 0;
        String err = "";
        try {
            for (int i = 0; i < 300; i++) {
                lt.getRandomItemsRaw(bp, st -> {
                    if (EnchantRules.enchanted(st)) raw[0]++;
                });
            }
            for (int i = 0; i < 300; i++) {
                for (ItemStack st : lt.getRandomItems(bp)) {
                    if (st.isEmpty()) continue;
                    items++;
                    if (EnchantRules.enchanted(st)) bad++;
                }
            }
        } catch (Throwable t) {
            err = t.toString();
        }
        SelfTest.check("4.10.6 in the pack: a Supplementaries urn (loot that comes from breaking a block) gives nothing enchanted any more — the table itself still rolls enchanted iron gear, the rest of its loot still comes",
                ench && err.isEmpty() && raw[0] > 0 && bad == 0 && items > 100, "enchanting=" + ench + " raw enchanted=" + raw[0] + " items=" + items + " enchanted=" + bad + " " + err);
    }
}
