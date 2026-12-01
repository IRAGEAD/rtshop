package com.rtshop.test;

import com.google.gson.JsonObject;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.LootRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.1 자체 점검 (사용자 12-01 22:48 FL-1 "낚시 등의 방법에서 낚시와 관련이 없는 아이템(인챈트 북, 스킬북 등)이 나오지 않도록"):
 * 낚시 · 물물교환 · 선물 · 고고학 같은 채집 표에서 인챈트 북 · 스킬북 · 모드 장비가 빠지는가, 낚싯대를 들고 여는 표(Starcatcher 의 보물)는 어느 표든 그런가,
 * 상자 · 몹 · 블록 · RT Shop 의 표는 이 규칙을 타지 않는가.
 */
final class Test3941 {
    private Test3941() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.1 (12-01: fishing and other gathering give no books or unrelated items)");
        Test389.step("fishing, bartering and gifts give no enchanted books or skill books", () -> gather(server, level, a));
        Test389.step("wild chests and fishing give nothing enchanted", () -> enchanted(server, level, a));
        Test389.step("the item list shows what fishing gives", Test3941::list);
    }

    private static LootContext ctx(LootParams p, String table) {
        LootContext lc = new LootContext.Builder(p).create(null);
        lc.setQueriedLootTableId(new ResourceLocation(table));
        return lc;
    }

    private static void gather(MinecraftServer server, ServerLevel level, FakePlayer a) {
        // 규칙
        ItemPolicy.Config d = ItemPolicy.Config.defaults();
        Item skill = ForgeRegistries.ITEMS.getValue(new ResourceLocation("epicfight:skillbook"));
        boolean hasSkill = skill != null && skill != Items.AIR;
        JsonObject old = d.toJson();
        old.addProperty("version", 11);
        old.remove("gatherBan");
        old.remove("fishingKeep");
        ItemPolicy.Config read = ItemPolicy.Config.fromJson(old);
        boolean rules = d.gatherBan.contains("minecraft:enchanted_book") && d.gatherBan.contains("epicfight:skillbook") && d.gatherNoModGear && d.fishingOnlyRelated
                && read.gatherBan.containsAll(d.gatherBan) && read.fishingKeep.containsAll(d.fishingKeep)
                && ItemPolicy.gatherBanned(new ItemStack(Items.ENCHANTED_BOOK), true) && ItemPolicy.gatherBanned(new ItemStack(Items.ENCHANTED_BOOK), false)
                && (!hasSkill || (ItemPolicy.gatherBanned(new ItemStack(skill), true) && ItemPolicy.gatherBanned(new ItemStack(skill), false)));
        for (Item keep : new Item[]{Items.COD, Items.SALMON, Items.PUFFERFISH, Items.NAME_TAG, Items.SADDLE, Items.NAUTILUS_SHELL, Items.BOW, Items.FISHING_ROD, Items.BOOK, Items.LILY_PAD}) {
            if (ItemPolicy.gatherBanned(new ItemStack(keep), true)) rules = false;
        }
        // 어느 굴림이 채집이고 낚시인가
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        LootParams fish = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, a).create(LootContextParamSets.FISHING);
        LootParams gift = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).withParameter(LootContextParams.THIS_ENTITY, a).create(LootContextParamSets.GIFT);
        LootParams chest = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).create(LootContextParamSets.CHEST);
        List<String> wrong = new ArrayList<>();
        Object[][] cases = {
                {"minecraft:gameplay/fishing", fish, true, true}, {"minecraft:gameplay/fishing/treasure", chest, true, true},
                {"minecraft:chests/simple_dungeon", fish, true, true}, {"minecraft:chests/simple_dungeon", chest, false, false},
                {"minecraft:gameplay/piglin_bartering", gift, true, false}, {"minecraft:gameplay/cat_morning_gift", gift, true, false},
                {"minecraft:archaeology/desert_pyramid", chest, true, false},
                {"rtshop:quest/reward", fish, false, true}, {"rtshop_abyss:floor_1/chest_1", fish, false, true},
                {"minecraft:entities/zombie", fish, false, true}, {"minecraft:blocks/stone", fish, false, true}};
        for (Object[] c : cases) {
            LootContext lc = ctx((LootParams) c[1], (String) c[0]);
            boolean g = LootRules.gathered(lc);
            if (g != (Boolean) c[2] || (g && LootRules.fishingRoll(lc) != (Boolean) c[3])) wrong.add((String) c[0]);
        }
        // 상자를 그냥 여는 것은 여전히 야생 상자 규칙 쪽이다
        if (!LootRules.wildContainer(ctx(chest, "minecraft:chests/simple_dungeon")) || LootRules.wildContainer(ctx(fish, "minecraft:chests/simple_dungeon"))) wrong.add("wild");
        check("3.94.1 FL-1 the gathering rule: enchanted books, skill books and mod gear are banned from fishing, bartering, gifts and archaeology (vanilla catches stay); "
                        + "a roll counts as fishing when it is a fishing table or any table opened with a tool and no block; chests, mobs, blocks and RT Shop's own tables are left alone",
                rules && wrong.isEmpty(), "rules " + rules + " skillbook " + hasSkill + " wrong " + wrong);

        // 진짜 굴림
        String book = "minecraft:enchanted_book";
        ResourceLocation treasure = new ResourceLocation("minecraft:gameplay/fishing/treasure");
        int before = LootRules.gatherRemovedForTest;
        Map<String, LootRules.Stat> t = LootRules.sampleGather(level, treasure, 300, true);
        int removed = LootRules.gatherRemovedForTest - before;
        Map<String, LootRules.Stat> raw;
        LootRules.gatherOff = true;
        try {
            raw = LootRules.sampleGather(level, treasure, 300, true);
        } finally {
            LootRules.gatherOff = false;
        }
        Map<String, LootRules.Stat> all = LootRules.sampleGather(level, new ResourceLocation("minecraft:gameplay/fishing"), 400, true);
        Map<String, LootRules.Stat> lib = LootRules.sampleGather(level, new ResourceLocation("minecraft:chests/stronghold_library"), 60, true);
        Map<String, LootRules.Stat> barter = LootRules.sampleGather(level, new ResourceLocation("minecraft:gameplay/piglin_bartering"), 600, false);
        List<String> leaked = new ArrayList<>();
        for (Map<String, LootRules.Stat> m : List.of(t, all, lib)) leaks(m, true, leaked);
        leaks(barter, false, leaked);
        boolean still = (t.containsKey("minecraft:name_tag") || t.containsKey("minecraft:saddle") || t.containsKey("minecraft:nautilus_shell"))
                && all.containsKey("minecraft:cod") && !lib.isEmpty() && !barter.isEmpty();
        check("3.94.1 FL-1 really rolling: 300 fishing treasures, 400 casts, a library chest opened the way Starcatcher opens its treasure, and 600 piglin barters give no enchanted book, "
                        + "skill book or other banned item — while name tags, saddles, shells and fish still come",
                leaked.isEmpty() && still && (removed > 0 || !raw.containsKey(book)),
                "leaked " + leaked + " removed " + removed + " rawBook " + (raw.containsKey(book) ? raw.get(book).hits : 0) + " treasure " + t.keySet() + " casts " + all.size()
                        + " library " + lib.size() + " barter " + barter.size());
    }

    /** WC-1 (사용자 12-01 23:07 "야생의 상자에서 인챈트가 발린 장비가 나오지 않도록"): 인챈트가 붙은 물건은 야생의 상자 · 낚시에서 물건째로 빠진다. */
    private static void enchanted(MinecraftServer server, ServerLevel level, FakePlayer a) {
        ItemPolicy.Config d = ItemPolicy.Config.defaults();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD), bow = new ItemStack(Items.BOW), boots = new ItemStack(Items.LEATHER_BOOTS);
        sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 3);
        bow.enchant(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS, 2);
        boots.enchant(net.minecraft.world.item.enchantment.Enchantments.BINDING_CURSE, 1);
        boolean rules = d.chestNoEnchanted && d.gatherNoEnchanted
                && ItemPolicy.chestBanned(sword) && ItemPolicy.chestBanned(bow) && ItemPolicy.chestBanned(boots)
                && ItemPolicy.gatherBanned(bow, true) && ItemPolicy.gatherBanned(sword, false)
                && !ItemPolicy.chestBanned(new ItemStack(Items.DIAMOND_SWORD)) && !ItemPolicy.chestBanned(new ItemStack(Items.IRON_CHESTPLATE))
                && !ItemPolicy.gatherBanned(new ItemStack(Items.BOW), true) && !ItemPolicy.gatherBanned(new ItemStack(Items.FISHING_ROD), true);
        // 진짜 상자: 엔드 시티(장비가 늘 인챈트되어 나오는 상자)를 60번, 보루 보물 상자를 40번 열어도 인챈트가 붙은 것이 없다 — 다른 것은 여전히 나온다
        LootParams chest = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).create(LootContextParamSets.CHEST);
        int before = LootRules.chestRemovedForTest, bad = 0, items = 0;
        List<String> seen = new ArrayList<>();
        for (String[] t : new String[][]{{"minecraft:chests/end_city_treasure", "60"}, {"minecraft:chests/bastion_treasure", "40"}, {"minecraft:chests/simple_dungeon", "40"}}) {
            net.minecraft.world.level.storage.loot.LootTable lt = server.getLootData().getLootTable(new ResourceLocation(t[0]));
            for (int i = 0; i < Integer.parseInt(t[1]); i++) {
                for (ItemStack st : lt.getRandomItems(chest)) {
                    if (st.isEmpty()) continue;
                    items++;
                    if (st.isEnchanted() || st.is(Items.ENCHANTED_BOOK)) {
                        bad++;
                        if (seen.size() < 6) seen.add(String.valueOf(ForgeRegistries.ITEMS.getKey(st.getItem())));
                    }
                }
            }
        }
        int removed = LootRules.chestRemovedForTest - before;
        // 낚시의 보물: 인챈트 활 · 인챈트 낚싯대도 빠진다
        LootParams fish = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, a.position()).withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
                .withParameter(LootContextParams.THIS_ENTITY, a).create(LootContextParamSets.FISHING);
        net.minecraft.world.level.storage.loot.LootTable tr = server.getLootData().getLootTable(new ResourceLocation("minecraft:gameplay/fishing/treasure"));
        int fishBad = 0, fishItems = 0;
        for (int i = 0; i < 300; i++) {
            for (ItemStack st : tr.getRandomItems(fish)) {
                if (st.isEmpty()) continue;
                fishItems++;
                if (st.isEnchanted() || st.is(Items.ENCHANTED_BOOK)) fishBad++;
            }
        }
        check("3.94.1 WC-1 nothing enchanted comes out of a wild chest (end city, bastion and dungeon chests opened 140 times) or out of fishing treasure (300 rolls) — "
                        + "the item is taken out whole, plain gear and everything else still comes",
                rules && bad == 0 && items > 100 && removed > 0 && fishBad == 0 && fishItems > 50,
                "rules " + rules + " chest items " + items + " enchanted " + bad + " " + seen + " removed " + removed + " | fishing items " + fishItems + " enchanted " + fishBad);
    }

    private static void leaks(Map<String, LootRules.Stat> got, boolean fishing, List<String> leaked) {
        for (String id : got.keySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
            if (it != null && it != Items.AIR && ItemPolicy.gatherBanned(new ItemStack(it), fishing) && !leaked.contains(id)) leaked.add(id);
        }
    }

    /** 3.92.1 의 점검이 이미 뽑아 둔 loot_items.txt 에 낚시 · 채집의 절이 있는가 (전체 모드팩에서는 그 내용이 CI 의 기록에 남는다). */
    private static void list() {
        java.nio.file.Path f = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export").resolve("loot_items.txt");
        int four = 0, five = 0, where = 0;
        String star = "";
        List<String> gone = new ArrayList<>(), leaked = new ArrayList<>();
        try {
            for (String l : java.nio.file.Files.readAllLines(f)) {
                if (l.startsWith("## 4.")) where = 4;
                else if (l.startsWith("## 5.")) where = 5;
                else if (l.startsWith("## Starcatcher")) where = 6;
                else if (l.startsWith("## ")) where = 0;
                else if (where == 6 && !l.isBlank()) star += l + " | ";
                int cut = l.indexOf(" — ");
                if (where < 4 || where > 5 || cut <= 0 || l.startsWith("#")) continue;
                String id = l.substring(0, cut);
                if (where == 4) {
                    four++;
                    ResourceLocation rl = ResourceLocation.tryParse(id);
                    Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
                    if (it != null && it != Items.AIR && ItemPolicy.gatherBanned(new ItemStack(it), false)) leaked.add(id);
                } else {
                    five++;
                    if (gone.size() < 40) gone.add(id);
                }
            }
        } catch (Throwable ignored) {
        }
        check("3.94.1 FL-1 loot_items.txt now lists what fishing, bartering, gifts and archaeology give after the rules (nothing banned among them) and what the new rule took out",
                four > 10 && leaked.isEmpty() && gone.contains("minecraft:enchanted_book"),
                four + " items, " + five + " taken out " + gone + " leaked " + leaked + " | " + star);
    }
}
