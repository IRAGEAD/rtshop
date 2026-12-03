package com.rtshop.test;

import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.LootRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 3.94.11 자체 점검 (MT-2 검토의 남은 것, 사용자 12-03 16:00 "위의 오류들과 같은 문제들이 더 없도록 제대로 검토해보고"):
 * 보스 전리품 판별(ItemPolicy)이 전리품표를 몇 번 굴려 보는 표본이라, 드물게 나오는 보스 장비(조각가의 지오맨서 갑옷 · 지팡이)를
 * 서버를 켤 때마다 다르게 잡아 대장장이 상점에 올랐다 빠졌다 했다 (CI export 마다 mowziesmobs 보스 아이템 4 ~ 9 개).
 * 표의 구조를 읽어(LootRules.possibleItems) 늘 같게 한다.
 */
final class Test39411 {
    private Test39411() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.11 (12-03 MT-2 review: boss items found the same way every start)");
        Test389.step("loot tables read by structure", () -> structure(server, level));
        Test389.step("boss items are the same every count", () -> bossSame(server));
    }

    private static boolean hasAll(Set<String> got, String... ids) {
        if (got == null) return false;
        for (String id : ids) if (!got.contains(id)) return false;
        return true;
    }

    /** 바닐라 표: 좀비(드물게 나오는 철 주괴 · 당근 · 감자까지), 낚시(다른 표를 가리키는 칸을 따라감 — 물고기 · 쓰레기 · 보물). 두 번 읽어도 같고, 표본은 늘 그 안에 든다. */
    private static void structure(MinecraftServer server, ServerLevel level) {
        Set<String> zombie = LootRules.possibleItems(server, new ResourceLocation("minecraft:entities/zombie"));
        Set<String> zombie2 = LootRules.possibleItems(server, new ResourceLocation("minecraft:entities/zombie"));
        // 흰 양의 표: 흰 양털 + 양 기본 표(양고기)를 가리키는 칸(minecraft:loot_table)을 따라간다
        Set<String> sheep = LootRules.possibleItems(server, new ResourceLocation("minecraft:entities/sheep/white"));
        boolean zombieOk = hasAll(zombie, "minecraft:rotten_flesh", "minecraft:iron_ingot", "minecraft:carrot", "minecraft:potato") && zombie.equals(zombie2);
        boolean sheepOk = hasAll(sheep, "minecraft:mutton", "minecraft:white_wool") && !sheep.contains("minecraft:black_wool");
        Set<String> sampled = LootRules.sample(level, new ResourceLocation("minecraft:entities/zombie"), 64, true).keySet();
        boolean within = zombie != null;
        for (String id : sampled) if (id.startsWith("minecraft:") && zombie != null && !zombie.contains(id)) within = false;   // 다른 모드의 특수 칸은 구조로 못 읽을 수 있다
        Set<String> none = LootRules.possibleItems(server, new ResourceLocation("rtshop:no_such_table"));
        SelfTest.check("3.94.11 a loot table is read by its structure: everything it can drop (a zombie's rare iron ingot, carrot and potato; a white sheep's table follows the plain sheep table for its mutton), "
                        + "the same every time, and whatever 64 rolls bring is inside it; a missing table reads as nothing",
                zombieOk && sheepOk && within && (none == null || none.isEmpty()),
                "zombie " + (zombie == null ? null : new TreeSet<>(zombie)) + " sheep " + sheep + " within " + within + " sampled " + sampled + " none " + none);
    }

    /** 보스 아이템을 두 번 처음부터 세어도 같다. 모드팩(Mowzie's Mobs)에서는 조각가의 장비가 모두 든다. */
    private static void bossSame(MinecraftServer server) {
        int before = ItemPolicy.structuralForTest;
        Set<Item> one = ItemPolicy.recountBossDropsForTest(server);
        Set<Item> two = ItemPolicy.recountBossDropsForTest(server);
        int read = ItemPolicy.structuralForTest - before;
        List<String> sculptor = List.of("mowziesmobs:geomancer_beads", "mowziesmobs:geomancer_belt", "mowziesmobs:geomancer_robe", "mowziesmobs:geomancer_sandals",
                "mowziesmobs:sculptor_staff");
        boolean mowzie = ForgeRegistries.ITEMS.containsKey(new ResourceLocation("mowziesmobs:geomancer_robe"));
        boolean all = true;
        StringBuilder missing = new StringBuilder();
        if (mowzie) {
            for (String id : sculptor) {
                Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
                if (it == null || !one.contains(it)) {
                    all = false;
                    missing.append(' ').append(id);
                }
            }
        }
        if (mowzie && !all) {
            // 실마리: 조각가 표의 항목 종류 · 조각가 장비가 드는 Mowzie's 의 다른 표
            ResourceLocation table = new ResourceLocation("mowziesmobs:entities/sculptor");
            java.util.Set<ResourceLocation> reached = new java.util.HashSet<>();
            Set<String> own = LootRules.possibleItems(server, table, reached);
            List<String> others = new java.util.ArrayList<>();
            for (ResourceLocation t : server.getLootData().getKeys(net.minecraft.world.level.storage.loot.LootDataType.TABLE)) {
                if (!t.getNamespace().equals("mowziesmobs") || t.equals(table)) continue;
                Set<String> got = LootRules.possibleItems(server, t);
                if (got != null && got.contains("mowziesmobs:geomancer_robe")) others.add(t.toString());
            }
            SelfTest.info("3.94.11 sculptor table: items " + own + " reached " + reached + " types " + LootRules.entryTypesForTest(server, table) + " | other tables with the robe " + others);
            missing.append(" | sculptor ").append(own).append(" reached ").append(reached).append(" others ").append(others);
        }
        // 고른 것의 까닭 보기: 수도원 상자를 bossLootTables 에서 빼면 조각가 장비가 보스 아이템이 아니게 된다 (그 상자에서도 나오므로)
        boolean because = true;
        if (mowzie) {
            Set<String> tables = ItemPolicy.get().bossLootTables;
            List<String> saved = new java.util.ArrayList<>(tables);
            try {
                tables.clear();
                Set<Item> without = ItemPolicy.recountBossDropsForTest(server);
                Item robe = ForgeRegistries.ITEMS.getValue(new ResourceLocation("mowziesmobs:geomancer_robe"));
                because = !without.contains(robe);
            } finally {
                tables.addAll(saved);
            }
        }
        ItemPolicy.forgetSampled();
        SelfTest.check("3.94.11 the boss items are counted the same way twice in a row (no more boss gear coming and going in the blacksmith's list between restarts)"
                        + (mowzie ? "; with Mowzie's Mobs every piece the Sculptor drops is a boss item (chosen: boss-only — the Sculptor's monastery chest counts as the boss's reward, "
                        + "and without that the robe would not be one, as it also comes from that chest)" : ""),
                one.equals(two) && all && because, one.size() + " / " + two.size() + " structural reads " + read + (mowzie ? " because " + because + " missing" + missing : ""));
    }
}
