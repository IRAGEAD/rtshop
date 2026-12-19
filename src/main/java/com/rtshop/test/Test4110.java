package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.rtshop.rules.ItemNotes;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/**
 * 4.10.10 자체 점검 (서버) — 사용자 12-19 18:45 「값은 60000, 방법은 2번으로 해줘. 그리고 starcatcher 물고기의 가격을 에메랄드뿐만 아니라 G로도 표시되도록 해줘.」
 */
final class Test4110 {
    private Test4110() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.10.10 (12-19: the nether star is sold in the general shop for 60,000 G while staying a boss item; fish show the shop's price in G)");
        Test389.step("4.10.10 nether star", () -> netherStar(server));
        Test389.step("4.10.10 fish prices", () -> fishPrices(server));
    }

    private static void netherStar(MinecraftServer server) {
        ItemPolicy.Config c = ItemPolicy.get();
        boolean listed = c.shopAllowBossItems.contains("minecraft:nether_star");
        boolean boss = ItemPolicy.bossItem(Items.NETHER_STAR);
        boolean starOpen = !ItemPolicy.shopBanned(new ItemStack(Items.NETHER_STAR));
        boolean eggShut = ItemPolicy.shopBanned(new ItemStack(Items.DRAGON_EGG));
        SelfTest.check("4.10.10 the nether star is on the list of boss items that shops may sell: it is still a boss item, shops may list it, and the dragon egg (not on the list) stays out",
                ItemPolicy.Config.VERSION >= 20 && listed && boss && starOpen && eggShut && ItemPolicy.shopAllowedBoss("minecraft:nether_star")
                        && !ItemPolicy.shopAllowedBoss("minecraft:dragon_egg"),
                "version " + ItemPolicy.Config.VERSION + " · listed " + listed + " · boss " + boss + " · star open " + starOpen + " · egg shut " + eggShut);

        ShopData general = ShopServer.shops().get("general");
        ShopData.Entry star = null;
        if (general != null) {
            for (ShopData.Entry e : general.entries) {
                if (e.stack.is(Items.NETHER_STAR)) star = e;
            }
        }
        SelfTest.check("4.10.10 the general shop sells the nether star for 60,000 G and does not buy it back",
                star != null && star.price == 60000 && star.buyable && !star.sellable && "material".equals(star.category),
                star == null ? "not in the general shop" : "price " + star.price + " · buyable " + star.buyable + " · sellable " + star.sellable + " · category " + star.category);

        PricingConfig pc = PricingConfig.get();
        Double cost = ShopLoader.bossCostValue("minecraft:nether_star", true, pc);
        Double unlisted = ShopLoader.bossCostValue("minecraft:nether_star", false, pc);
        Double other = ShopLoader.bossCostValue("minecraft:ender_pearl", true, pc);
        SelfTest.check("4.10.10 things made from a nether star are costed at its material value (20,000 G), not at the shop price — ordinary shop goods keep using the shop price",
                cost != null && cost < 60000 && cost.equals(pc.ingredientValues.get("minecraft:nether_star")) && unlisted == null && other == null,
                "cost value " + cost + " · when not sold " + unlisted + " · ender pearl " + other);

        List<String[]> notes = ItemNotes.of("minecraft:nether_star");
        boolean sold = false, bossListed = false, bossPlain = false;
        for (String[] n : notes) {
            if (n.length >= 3 && n[0].equals("rtshop.note.sold_by") && n[2].equals("60000")) sold = true;
            if (n[0].equals("rtshop.note.boss_listed")) bossListed = true;
            if (n[0].equals("rtshop.note.boss")) bossPlain = true;
        }
        boolean eggPlain = false;
        for (String[] n : ItemNotes.of("minecraft:dragon_egg")) if (n[0].equals("rtshop.note.boss")) eggPlain = true;
        SelfTest.check("4.10.10 the item note of the nether star says where it is sold (60,000 G) and no longer claims shops do not trade it; the dragon egg keeps the old note",
                sold && bossListed && !bossPlain && eggPlain, "sold_by " + sold + " · boss_listed " + bossListed + " · boss " + bossPlain + " · egg " + eggPlain);
    }

    private static void fishPrices(MinecraftServer server) {
        JsonArray rows = ItemNotes.fishPrices();
        ShopData fisher = null;
        ShopData.Entry cod = null;
        for (ShopData d : ShopServer.shops().values()) {
            for (ShopData.Entry e : d.entries) {
                if (e.fish && e.sellable && e.stack.is(Items.COD) && !e.stack.hasTag()) {
                    fisher = d;
                    cod = e;
                }
            }
        }
        String head = rows.size() > 0 ? rows.get(0).toString() : "-";
        double sent = -1;
        for (JsonElement le : rows) {
            JsonArray a = le.getAsJsonArray();
            if (a.size() >= 2 && a.get(0).getAsString().equals("minecraft:cod")) sent = Double.parseDouble(a.get(1).getAsString());
        }
        boolean headOk = fisher != null && rows.size() > 1 && rows.get(0).getAsJsonArray().size() == 5
                && Double.parseDouble(rows.get(0).getAsJsonArray().get(1).getAsString()) == fisher.fishBase
                && Double.parseDouble(rows.get(0).getAsJsonArray().get(3).getAsString()) == fisher.fishGolden;
        SelfTest.check("4.10.10 the server sends the fish price table with the item notes: the weight and golden multipliers and each fish's base sell price (raw cod as the sample)",
                cod != null && headOk && Math.abs(sent - cod.sellUnit) < 1.0e-6,
                "rows " + rows.size() + " · head " + head + " · cod sent " + sent + " · shop " + (cod == null ? "-" : cod.sellUnit));
        if (cod == null || fisher == null) return;

        // 상점이 셈하는 값과 표로 셈하는 값이 같다: 정보 없음 · 가장 무거움 · 황금
        ItemStack plain = new ItemStack(Items.COD);
        ItemStack heavy = new ItemStack(Items.COD);
        CompoundTag hi = new CompoundTag();
        hi.putFloat("percentile", 0f);
        hi.putString("rarity", "common");
        heavy.getOrCreateTag().put(ShopData.FISH_INFO_TAG, hi);
        ItemStack gold = new ItemStack(Items.COD);
        CompoundTag gi = new CompoundTag();
        gi.putFloat("percentile", 50f);
        gi.putString("rarity", "golden");
        gold.getOrCreateTag().put(ShopData.FISH_INFO_TAG, gi);
        double qPlain = ShopData.fishQuality(plain, fisher.fishBase, fisher.fishBonus, fisher.fishGolden);
        double qHeavy = ShopData.fishQuality(heavy, fisher.fishBase, fisher.fishBonus, fisher.fishGolden);
        double qGold = ShopData.fishQuality(gold, fisher.fishBase, fisher.fishBonus, fisher.fishGolden);
        boolean same = qPlain < 0
                && Math.abs(fisher.sellUnitFor(cod, plain) - cod.sellUnit * fisher.fishNoInfo) < 1.0e-6
                && Math.abs(fisher.sellUnitFor(cod, heavy) - cod.sellUnit * qHeavy) < 1.0e-6
                && Math.abs(fisher.sellUnitFor(cod, gold) - cod.sellUnit * qGold) < 1.0e-6
                && Math.abs(qHeavy - fisher.fishBase * (1 + fisher.fishBonus)) < 1.0e-9 && qGold == fisher.fishGolden;
        SelfTest.check("4.10.10 the price a tooltip works out from the table equals what the shop pays: a fish without catch info, the heaviest catch and a golden catch",
                same, "no info " + fisher.sellUnitFor(cod, plain) + " · heaviest " + fisher.sellUnitFor(cod, heavy) + " (x" + qHeavy + ") · golden " + fisher.sellUnitFor(cod, gold) + " (x" + qGold + ")");
    }
}
