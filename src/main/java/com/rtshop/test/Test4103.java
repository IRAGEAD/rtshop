package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.rules.RangedBalance;
import com.rtshop.rules.RepairRules;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.10.3 자체 점검 (서버) — 사용자 12-14 07:38 「수리 재료는 네 추천대로 해줘.」: 신비한 정수 (보스 드랍뿐) 가 드는 신비한 천 · 신비한 주괴로만 고쳐지던
 * Iron's Spells 마법사 장비 39종 (상점에서 팖) 을 장비 상인이 파는 재료로도 고친다 — 견습 마법사 한 벌 금 주괴 · 다른 갑옷 37 중 32 와 마법사 사냥꾼 다이아몬드 · 비참함 네더라이트 파편.
 */
final class Test4103 {
    private Test4103() {
    }

    static void run(ServerLevel level) {
        SelfTest.section("4.10.3 (12-14: Iron's Spells mage gear that only boss-only Arcane Essence could repair can also be repaired with materials the gear merchant sells)");
        Test389.step("4.10.3 repair defaults", Test4103::defaults);
        Test389.step("4.10.3 anvil in the pack", () -> anvil(level));
    }

    private static Set<Item> sold() {
        Set<Item> out = new HashSet<>();
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l == null) return out;
        for (ShopData sh : l.shops.values()) for (ShopData.Entry e : sh.entries) if (e.buyable && e.price > 0 && !e.stack.isEmpty()) out.add(e.stack.getItem());
        return out;
    }

    private static void defaults() {
        Map<String, String> m = RangedBalance.REPAIR_4103;
        long gold = m.values().stream().filter("minecraft:gold_ingot"::equals).count();
        long diamond = m.values().stream().filter("minecraft:diamond"::equals).count();
        long scrap = m.values().stream().filter("minecraft:netherite_scrap"::equals).count();
        boolean ids = m.keySet().stream().allMatch(k -> k.startsWith("irons_spellbooks:")) && "minecraft:netherite_scrap".equals(m.get("irons_spellbooks:misery"))
                && "minecraft:diamond".equals(m.get("irons_spellbooks:magehunter")) && "minecraft:gold_ingot".equals(m.get("irons_spellbooks:wizard_hat"))
                && "minecraft:diamond".equals(m.get("irons_spellbooks:cryomancer_chestplate"));
        Set<Item> sold = sold();
        boolean buyable = sold.contains(Items.GOLD_INGOT) && sold.contains(Items.DIAMOND) && sold.contains(Items.NETHERITE_SCRAP);
        boolean inDefaults = RangedBalance.REPAIR_DEFAULTS.entrySet().containsAll(m.entrySet()) && "miningmaster:fire_ruby".equals(RangedBalance.REPAIR_DEFAULTS.get("archers:ruby_heavy_crossbow"));
        SelfTest.check("4.10.3 39 Iron's Spells mage items get a shop-bought repair material by default (5 apprentice pieces: gold ingot · 32 mage armor pieces and the Magehunter: diamond · "
                        + "Misery: netherite scrap), each sold by a merchant; the ruby crossbows keep the fire ruby",
                m.size() == 39 && gold == 5 && diamond == 33 && scrap == 1 && ids && buyable && inDefaults,
                m.size() + " · gold " + gold + " diamond " + diamond + " scrap " + scrap + " · ids " + ids + " · sold " + buyable + " · in defaults " + inDefaults);

        // 옛 판의 ranged.json: 4.10.3 의 줄만 더하고 운영자가 적은 줄 · 지운 줄은 건드리지 않는다
        Map<String, String> old = new LinkedHashMap<>();
        old.put("archers:ruby_rapid_crossbow", "miningmaster:fire_ruby");   // heavy 는 운영자가 지웠다
        old.put("irons_spellbooks:misery", "minecraft:emerald");             // 운영자가 미리 적어 둔 것
        int added = RangedBalance.upgradeRepair(old, 1);
        int again = RangedBalance.upgradeRepair(old, RangedBalance.REPAIR_VERSION);
        boolean kept = "minecraft:emerald".equals(old.get("irons_spellbooks:misery")) && !old.containsKey("archers:ruby_heavy_crossbow")
                && "minecraft:diamond".equals(old.get("irons_spellbooks:priest_helmet"));
        boolean written = new RangedBalance.Config().repair.size() == RangedBalance.REPAIR_DEFAULTS.size();
        SelfTest.check("4.10.3 an older ranged.json gets the 38 missing lines once (an operator's own line for Misery and a removed ruby line are left as they were), "
                        + "and a file already at the new version gets none",
                added == 38 && again == 0 && kept && old.size() == 40 && written && RangedBalance.REPAIR_VERSION == 2,
                "added " + added + " again " + again + " kept " + kept + " size " + old.size());
    }

    private static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || !ForgeRegistries.ITEMS.containsKey(rl) ? null : ForgeRegistries.ITEMS.getValue(rl);
    }

    /** 반쯤 닳은 물건을 재료 하나와 모루에 올렸을 때 나온 물건 (없으면 빈 것). */
    private static ItemStack onAnvil(FakePlayer p, Item gear, Item mat) {
        ItemStack left = new ItemStack(gear);
        left.setDamageValue(left.getMaxDamage() / 2);
        AnvilUpdateEvent e = new AnvilUpdateEvent(left, new ItemStack(mat, 1), "", 0, p);
        MinecraftForge.EVENT_BUS.post(e);
        return e.getOutput();
    }

    private static void anvil(ServerLevel level) {
        Item misery = item("irons_spellbooks:misery"), boots = item("irons_spellbooks:wizard_boots"), coat = item("irons_spellbooks:cryomancer_chestplate"),
                hunter = item("irons_spellbooks:magehunter"), ingot = item("irons_spellbooks:arcane_ingot");
        if (misery == null || boots == null || coat == null || hunter == null) {
            SelfTest.info("4.10.3 anvil: Iron's Spells is not in this game — the materials are checked in the full pack");
            return;
        }
        UUID id = UUID.nameUUIDFromBytes("rtshop:t4103".getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, "t4103"));
        Map<String, String> keep = new LinkedHashMap<>(RangedBalance.get().repair);
        try {
            RangedBalance.get().repair.putAll(RangedBalance.REPAIR_4103);   // 시험 세계의 ranged.json 이 어떻든 기본값으로 본다
            ItemStack m = onAnvil(p, misery, Items.NETHERITE_SCRAP), b = onAnvil(p, boots, Items.GOLD_INGOT), c = onAnvil(p, coat, Items.DIAMOND), h = onAnvil(p, hunter, Items.DIAMOND);
            ItemStack wrong = onAnvil(p, misery, Items.IRON_INGOT);
            boolean fixed = !m.isEmpty() && m.getDamageValue() < m.getMaxDamage() / 2 && !b.isEmpty() && b.getDamageValue() < b.getMaxDamage() / 2
                    && !c.isEmpty() && c.getDamageValue() < c.getMaxDamage() / 2 && !h.isEmpty() && h.getDamageValue() < h.getMaxDamage() / 2;
            boolean quarter = !m.isEmpty() && m.getMaxDamage() / 2 - m.getDamageValue() == Math.min(m.getMaxDamage() / 2, m.getMaxDamage() / 4);
            boolean original = ingot == null || misery.isValidRepairItem(new ItemStack(misery), new ItemStack(ingot));
            SelfTest.check("4.10.3 in the pack a worn Misery is repaired on the anvil with netherite scrap, the apprentice boots with a gold ingot, a cryomancer coat and the Magehunter with a diamond "
                            + "(a quarter of the durability each); an iron ingot does nothing, and the Arcane Ingot still works",
                    fixed && quarter && wrong.isEmpty() && original && RepairRules.materialFor(new ItemStack(misery)) == Items.NETHERITE_SCRAP,
                    "misery " + m.getDamageValue() + "/" + m.getMaxDamage() + " boots " + b.getDamageValue() + " coat " + c.getDamageValue() + " hunter " + h.getDamageValue()
                            + " · quarter " + quarter + " · iron " + wrong + " · arcane ingot " + original);
        } finally {
            RangedBalance.get().repair.clear();
            RangedBalance.get().repair.putAll(keep);
        }
    }
}
