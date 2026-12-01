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
        Test389.step("wild hamsters are removed however they come", () -> hamsters(level, a));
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
        ItemStack held = a.getMainHandItem();
        a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, rod);   // 낚싯대를 든 사람
        try {
            for (Object[] c : cases) {
                LootContext lc = ctx((LootParams) c[1], (String) c[0]);
                boolean g = LootRules.gathered(lc);
                if (g != (Boolean) c[2] || (g && LootRules.fishingRoll(lc) != (Boolean) c[3])) wrong.add((String) c[0]);
            }
            // 상자를 그냥 여는 것은 여전히 야생 상자 규칙 쪽이다
            if (!LootRules.wildContainer(ctx(chest, "minecraft:chests/simple_dungeon")) || LootRules.wildContainer(ctx(fish, "minecraft:chests/simple_dungeon"))) wrong.add("wild");
            // 낚싯대를 들지 않은 사람이 도구 조건으로 여는 모드의 표(숫돌 갈기 · 사금 채취 …)는 낚시가 아니다 — 그 모드의 물건이 그대로 나와야 한다
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            LootContext sluice = ctx(fish, "spelunkery:gameplay/sluice/water/dirt"), other = ctx(fish, "some_mod:machines/polishing");
            if (!LootRules.gathered(sluice) || LootRules.fishingRoll(sluice) || LootRules.gathered(other) || LootRules.fishingRoll(other)) wrong.add("tool without a rod");
            if (!LootRules.rod(rod) || LootRules.rod(new ItemStack(Items.IRON_PICKAXE)) || LootRules.rod(ItemStack.EMPTY)) wrong.add("rod");
        } finally {
            a.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        }
        check("3.94.1 FL-1 the gathering rule: enchanted books, skill books and mod gear are banned from fishing, bartering, gifts and archaeology (vanilla catches stay); "
                        + "a roll counts as fishing when it is a fishing table or any table a player holding a fishing rod opens the fishing way (a tool alone is not fishing — mods polish and sift with tools); chests, mobs, blocks and RT Shop's own tables are left alone",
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

    /**
     * HS-1 (사용자 12-01 23:15 "햄스터도 아직 그대로 스폰돼. 제대로 막아줘"): 엄격히 막는 생물은 저장된 것을 불러올 때도(지형이 만들어질 때 모드가 넣은 것이 그렇게 들어온다),
     * 새끼여도 야생이면 지운다. 기르는 것 · 기르는 것 곁의 새끼 · 기르는 것끼리 낳은 새끼는 남는다. 모드팩에서는 진짜 햄스터로도 본다.
     */
    private static void hamsters(ServerLevel level, FakePlayer a) {
        com.rtshop.rules.MobRules.Config c = com.rtshop.rules.MobRules.get();
        boolean had = c.strictNoWild.contains("minecraft:wolf");
        if (!had) c.strictNoWild.add("minecraft:wolf");
        List<net.minecraft.world.entity.Entity> made = new ArrayList<>();
        try {
            net.minecraft.core.BlockPos at = a.blockPosition();
            net.minecraft.world.entity.EntityType<net.minecraft.world.entity.animal.Wolf> W = net.minecraft.world.entity.EntityType.WOLF;
            net.minecraft.world.entity.animal.Wolf disk = W.create(level), petDisk = W.create(level), pup = W.create(level), pupHome = W.create(level), born = W.create(level),
                    mother = W.create(level);
            // 멀리 떨어진 곳: 디스크에서 온 야생의 어른, 야생의 새끼 / 집: 기르는 어미, 그 곁의 새끼, 디스크에서 온 기르는 것
            disk.moveTo(at.getX() + 24.5, at.getY() + 2, at.getZ() + 0.5, 0F, 0F);
            pup.moveTo(at.getX() + 20.5, at.getY() + 2, at.getZ() + 0.5, 0F, 0F);
            born.moveTo(at.getX() + 28.5, at.getY() + 2, at.getZ() + 20.5, 0F, 0F);
            mother.moveTo(at.getX() + 0.5, at.getY() + 2, at.getZ() + 2.5, 0F, 0F);
            pupHome.moveTo(at.getX() + 1.5, at.getY() + 2, at.getZ() + 2.5, 0F, 0F);
            petDisk.moveTo(at.getX() + 2.5, at.getY() + 2, at.getZ() + 2.5, 0F, 0F);
            pup.setBaby(true);
            pupHome.setBaby(true);
            born.setBaby(true);
            mother.tame(a);
            petDisk.tame(a);
            // 기르는 것끼리 낳은 새끼 (번식 이벤트) — 부모에게서 멀리 떨어져 있어도 남는다
            com.rtshop.rules.MobRules.onStrictBaby(new net.minecraftforge.event.entity.living.BabyEntitySpawnEvent(mother, petDisk, born));
            for (net.minecraft.world.entity.Entity w : List.of(disk, petDisk, pup, pupHome, born, mother)) {
                made.add(w);
                level.addFreshEntity(w);
            }
            com.rtshop.rules.MobRules.strictSweep(0);   // 새로 넣을 때 걸린 것부터 치운다 (disk · petDisk 는 아래에서 '불러온 것'으로 다시 넣는다)
            boolean freshGone = disk.isRemoved();
            net.minecraft.world.entity.animal.Wolf disk2 = W.create(level), petDisk2 = W.create(level);
            disk2.moveTo(at.getX() + 24.5, at.getY() + 2, at.getZ() + 4.5, 0F, 0F);
            petDisk2.moveTo(at.getX() + 24.5, at.getY() + 2, at.getZ() + 8.5, 0F, 0F);
            petDisk2.tame(a);
            made.add(disk2);
            made.add(petDisk2);
            // 저장된 것을 불러오는 길: 세계에 들어오는 이벤트가 loadedFromDisk = true 로 온다
            for (net.minecraft.world.entity.Entity w : List.of(disk2, petDisk2)) {
                com.rtshop.rules.MobRules.onStrictJoin(new net.minecraftforge.event.entity.EntityJoinLevelEvent(w, level, true));
            }
            int gone = com.rtshop.rules.MobRules.strictSweep(0);
            boolean ok = freshGone && pup.isRemoved() && disk2.isRemoved() && gone == 1
                    && !petDisk.isRemoved() && !petDisk2.isRemoved() && !mother.isRemoved() && !pupHome.isRemoved() && !born.isRemoved()
                    && pupHome.getPersistentData().getBoolean(com.rtshop.rules.MobRules.SPAWN_OK) && born.getPersistentData().getBoolean(com.rtshop.rules.MobRules.SPAWN_OK);
            check("3.94.1 HS-1 a strict no-wild creature is removed when it is loaded from disk too (what a mod's world generation puts in arrives that way) and when it is a wild baby; "
                            + "tamed ones, a baby beside a tamed one and a baby bred from tamed parents stay (and stay once grown)",
                    ok, "fresh " + freshGone + " pup " + pup.isRemoved() + " disk " + disk2.isRemoved() + " gone " + gone + " | kept pet " + !petDisk.isRemoved() + " petDisk " + !petDisk2.isRemoved()
                            + " mother " + !mother.isRemoved() + " pupHome " + !pupHome.isRemoved() + " born " + !born.isRemoved());
        } finally {
            for (net.minecraft.world.entity.Entity w : made) w.discard();
            if (!had) c.strictNoWild.remove("minecraft:wolf");
        }

        // 모드팩: 진짜 햄스터
        List<String> kinds = new ArrayList<>();
        net.minecraft.world.entity.EntityType<?> ham = null;
        for (net.minecraft.world.entity.EntityType<?> t : ForgeRegistries.ENTITY_TYPES) {
            ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(t);
            if (id == null || !id.getNamespace().equals("adorablehamsterpets")) continue;
            String kind = "?";
            try {
                net.minecraft.world.entity.Entity e = t.create(level);
                kind = e == null ? "null" : (e instanceof net.minecraft.world.entity.TamableAnimal ? "tamable" : e instanceof net.minecraft.world.entity.animal.Animal ? "animal"
                        : e instanceof net.minecraft.world.entity.Mob ? "mob" : "entity");
                if (e instanceof net.minecraft.world.entity.animal.Animal && ham == null) ham = t;
                if (e != null) e.discard();
            } catch (Throwable th) {
                kind = "error " + th;
            }
            kinds.add(id.getPath() + "=" + kind);
        }
        if (kinds.isEmpty()) {
            check("3.94.1 HS-1 the real hamster (only in the pack): a wild one put into the world or loaded from disk is removed, a tamed one stays", true, "(hamster mod not present)");
            return;
        }
        List<net.minecraft.world.entity.Entity> real = new ArrayList<>();
        String detail = String.valueOf(kinds);
        boolean ok = false;
        try {
            if (ham != null && com.rtshop.rules.MobRules.strict(ham)) {
                net.minecraft.core.BlockPos at = a.blockPosition();
                net.minecraft.world.entity.Entity wild = ham.create(level), wildDisk = ham.create(level), pet = ham.create(level);
                wild.moveTo(at.getX() + 22.5, at.getY() + 2, at.getZ() + 0.5, 0F, 0F);
                wildDisk.moveTo(at.getX() + 22.5, at.getY() + 2, at.getZ() + 4.5, 0F, 0F);
                pet.moveTo(at.getX() + 22.5, at.getY() + 2, at.getZ() + 30.5, 0F, 0F);
                real.addAll(List.of(wild, wildDisk, pet));
                boolean tamed = false;
                if (pet instanceof net.minecraft.world.entity.TamableAnimal t) {
                    t.tame(a);
                    tamed = true;
                }
                level.addFreshEntity(wild);
                level.addFreshEntity(pet);
                com.rtshop.rules.MobRules.onStrictJoin(new net.minecraftforge.event.entity.EntityJoinLevelEvent(wildDisk, level, true));
                int gone = com.rtshop.rules.MobRules.strictSweep(0);
                ok = wild.isRemoved() && wildDisk.isRemoved() && (!tamed || !pet.isRemoved());
                detail += " | wild " + wild.isRemoved() + " disk " + wildDisk.isRemoved() + " tamed " + tamed + " pet kept " + !pet.isRemoved() + " gone " + gone;
            } else {
                detail += " | no animal type or not on the strict list";
            }
        } catch (Throwable th) {
            detail += " | " + th;
        } finally {
            for (net.minecraft.world.entity.Entity w : real) w.discard();
        }
        check("3.94.1 HS-1 the real hamster (only in the pack): a wild one put into the world or loaded from disk is removed, a tamed one stays", ok, detail);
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
