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
        Test389.step("4.10.10 fish of the day", () -> fishOfTheDay(server));
        Test389.step("4.10.10 fish of the day with Starcatcher", () -> realFishOfTheDay(server, level));
    }

    private static void netherStar(MinecraftServer server) {
        ItemPolicy.prepare(server);   // 앞의 점검들이 설정을 바꿔 가며 셈해 둔 보스 아이템 묶음을 지금 설정으로 다시 셈한다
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

    /** 사용자 12-19 19:00 「starcatcher의 오늘의 물고기 시스템을 상점가에도 적용해줘.」 · 고른 「2배」 */
    private static void fishOfTheDay(MinecraftServer server) {
        PricingConfig pc = PricingConfig.get();
        ShopData fisher = null;
        ShopData.Entry cod = null, salmon = null;
        for (ShopData d : ShopServer.shops().values()) {
            for (ShopData.Entry e : d.entries) {
                if (!e.fish || !e.sellable || e.stack.hasTag()) continue;
                if (e.stack.is(Items.COD)) {
                    fisher = d;
                    cod = e;
                }
                if (e.stack.is(Items.SALMON)) salmon = e;
            }
        }
        boolean starcatcher = net.minecraftforge.fml.ModList.get().isLoaded("starcatcher");
        boolean available = com.rtshop.compat.FishDay.available();
        SelfTest.check("4.10.10 the fish-of-the-day multiplier is a pricing setting (2x by default) and RT Shop can ask Starcatcher 5 which fish it is (without Starcatcher it is simply never the day's fish)",
                PricingConfig.FILE_VERSION >= 13 && pc.fishOfTheDayMultiplier == 2.0 && ShopData.fishDay == 2.0 && (!starcatcher || available)
                        && !com.rtshop.compat.FishDay.is(new ItemStack(Items.STONE)),
                "setting " + pc.fishOfTheDayMultiplier + " · in use " + ShopData.fishDay + " · starcatcher " + starcatcher + " · available " + available
                        + " · today " + com.rtshop.compat.FishDay.key());
        if (cod == null || salmon == null || fisher == null) {
            SelfTest.check("4.10.10 a caught fish of the day sells for twice the price", false, "no cod / salmon in a fish shop");
            return;
        }
        ItemStack caught = new ItemStack(Items.COD);
        CompoundTag info = new CompoundTag();
        info.putFloat("percentile", 50f);
        info.putString("rarity", "common");
        caught.getOrCreateTag().put(ShopData.FISH_INFO_TAG, info);
        ItemStack bought = new ItemStack(Items.COD);
        ItemStack other = new ItemStack(Items.SALMON);
        other.getOrCreateTag().put(ShopData.FISH_INFO_TAG, info.copy());
        double before = fisher.sellUnitFor(cod, caught), beforeBought = fisher.sellUnitFor(cod, bought), beforeOther = fisher.sellUnitFor(salmon, other);
        double day, dayBought, dayOther, off;
        double keep = ShopData.fishDay;
        try {
            com.rtshop.compat.FishDay.forTest = new net.minecraft.resources.ResourceLocation("minecraft", "cod");
            day = fisher.sellUnitFor(cod, caught);
            dayBought = fisher.sellUnitFor(cod, bought);
            dayOther = fisher.sellUnitFor(salmon, other);
            ShopData.fishDay = 1.0;
            off = fisher.sellUnitFor(cod, caught);
        } finally {
            ShopData.fishDay = keep;
            com.rtshop.compat.FishDay.forTest = null;
        }
        SelfTest.check("4.10.10 a caught fish that is the fish of the day sells for twice its price; the same fish bought from a shop (no catch info) and other fish do not, "
                        + "and with the multiplier at 1 nothing changes",
                Math.abs(day - before * 2.0) < 1.0e-6 && Math.abs(dayBought - beforeBought) < 1.0e-9 && Math.abs(dayOther - beforeOther) < 1.0e-9 && Math.abs(off - before) < 1.0e-9
                        && dayBought < cod.price,
                "caught " + before + " -> " + day + " · bought " + beforeBought + " -> " + dayBought + " (shop sells at " + cod.price + ") · salmon " + beforeOther + " -> " + dayOther
                        + " · off " + off);
    }

    /**
     * 진짜 Starcatcher 로: 그 모드의 「오늘의 물고기」 를 한 종으로 정해 놓고 (FishOfTheDay.set) RT Shop 이 그 종을 알아보는지, 낚은 그 물고기의 매입가가 두 배가 되는지 본다.
     * 끝나면 원래 것으로 되돌린다. Starcatcher 5 가 없으면 건너뛴다.
     */
    private static void realFishOfTheDay(MinecraftServer server, ServerLevel level) {
        if (!com.rtshop.compat.FishDay.available()) {
            SelfTest.check("4.10.10 with Starcatcher 5: the fish Starcatcher names as fish of the day is the one that sells for twice (skipped: no Starcatcher 5 here)", true, "skipped");
            return;
        }
        ShopData shop = null;
        ShopData.Entry a = null, b = null;
        for (ShopData d : ShopServer.shops().values()) {
            for (ShopData.Entry e : d.entries) {
                if (!e.fish || !e.sellable || e.stack.hasTag()) continue;
                net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (rl == null || !rl.getNamespace().equals("starcatcher")) continue;
                if (a == null) {
                    a = e;
                    shop = d;
                } else if (b == null && d == shop) {
                    b = e;
                }
            }
        }
        if (a == null || b == null) {
            SelfTest.check("4.10.10 with Starcatcher 5: the fish Starcatcher names as fish of the day is the one that sells for twice", false, "no two Starcatcher fish in a fish shop");
            return;
        }
        net.minecraft.resources.ResourceLocation idA = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(a.stack.getItem());
        CompoundTag info = new CompoundTag();
        info.putFloat("percentile", 50f);
        info.putString("rarity", "common");
        ItemStack caughtA = new ItemStack(a.stack.getItem());
        caughtA.getOrCreateTag().put(ShopData.FISH_INFO_TAG, info);
        ItemStack caughtB = new ItemStack(b.stack.getItem());
        caughtB.getOrCreateTag().put(ShopData.FISH_INFO_TAG, info.copy());
        String before = com.rtshop.compat.FishDay.key();
        String trace = "";
        boolean isA = false, isB = true;
        double plainA = 0, dayA = 0, dayB = 0, plainB = 0;
        String now = "";
        try {
            java.lang.reflect.Method set = Class.forName("com.wdiscute.starcatcher.fish.FishOfTheDay").getMethod("set", ServerLevel.class, net.minecraft.resources.ResourceLocation.class);
            ServerLevel overworld = server.overworld();
            // 먼저 다른 종 (b) 으로: a 는 제값
            set.invoke(null, overworld, net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(b.stack.getItem()));
            plainA = shop.sellUnitFor(a, caughtA);
            dayB = shop.sellUnitFor(b, caughtB);
            // 이제 a 로
            set.invoke(null, overworld, idA);
            now = com.rtshop.compat.FishDay.key();
            isA = com.rtshop.compat.FishDay.is(caughtA);
            isB = com.rtshop.compat.FishDay.is(caughtB);
            dayA = shop.sellUnitFor(a, caughtA);
            plainB = shop.sellUnitFor(b, caughtB);
            if (!before.isEmpty()) set.invoke(null, overworld, new net.minecraft.resources.ResourceLocation(before));
        } catch (Throwable t) {
            trace = " · " + (t.getCause() == null ? t : t.getCause());
        }
        SelfTest.check("4.10.10 with Starcatcher 5: the fish Starcatcher names as fish of the day is the one that sells for twice — set to one species it doubles that one only, and changes when the day's fish changes",
                isA && !isB && plainA > 0 && Math.abs(dayA - plainA * ShopData.fishDay) < 1.0e-6 && Math.abs(dayB - plainB * ShopData.fishDay) < 1.0e-6 && ShopData.fishDay == 2.0
                        && idA != null && idA.toString().equals(now),
                idA + ": " + plainA + " -> " + dayA + " · other: " + plainB + " -> " + dayB + " · today " + now + " (was " + before + ") · is " + isA + "/" + isB + trace);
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
        boolean headOk = fisher != null && rows.size() > 1 && rows.get(0).getAsJsonArray().size() == 6
                && Double.parseDouble(rows.get(0).getAsJsonArray().get(5).getAsString()) == ShopData.fishDay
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
