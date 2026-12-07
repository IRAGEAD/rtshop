package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.rules.EnchantRules;
import com.rtshop.rules.MobRules;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.5 자체 점검 (사용자 12-02 11:17 "칵테일의 이윤을 다른 음식들과 비슷한 수준으로 조금 낮추고 … dead king의 두루마리는 제거"):
 * CK-1 통에서 익히는 술의 수고비 · 마진 (물어서 고름: 술과 칵테일 함께 — 20 G · 5%), 모드팩에서는 진짜 상점의 술 · 칵테일이 얼마 남는가.
 * DK-1 보스의 드랍에서 주문 두루마리를 뺀다. + 인챈트 테이블은 누르는 순간 막는다 (3.94.4 EN-1 의 보강).
 */
final class Test3945 {
    private Test3945() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.5 (12-02: cocktails and aged drinks leave about what other dishes do, bosses drop no spell scrolls)");
        Test389.step("aged drinks and cocktails", Test3945::drinks);
        Test389.step("bosses drop no spell scrolls", Test3945::scrolls);
        Test389.step("the enchanting table is stopped at the click", () -> table(level, a));
    }

    private static void drinks() {
        // 기본값과 옛 설정 파일 옮기기
        JsonObject old = JsonParser.parseString("{\"margins\":{\"kaleidoscope_tavern:barrel\":0.15,\"kaleidoscope_tavern:shaker\":0.05},"
                + "\"labor\":{\"kaleidoscope_tavern:barrel\":50.0,\"kaleidoscope_tavern:shaker\":40.0}}").getAsJsonObject();
        JsonObject mine = JsonParser.parseString("{\"margins\":{\"kaleidoscope_tavern:barrel\":0.2},\"labor\":{\"kaleidoscope_tavern:barrel\":70.0}}").getAsJsonObject();
        int moved = PricingConfig.migrateBarrel(old), kept = PricingConfig.migrateBarrel(mine);
        PricingConfig pc = PricingConfig.get();
        double m = pc.margins.getOrDefault("kaleidoscope_tavern:barrel", -1.0), l = pc.labor.getOrDefault("kaleidoscope_tavern:barrel", -1.0);
        // 3.94.25 (CK-6): 통 수고비 20 → 30 G — 옛 파일(50)은 곧장 지금 기본값으로 옮겨진다
        boolean conf = PricingConfig.BARREL_MARGIN == 0.05 && PricingConfig.BARREL_LABOR == 30.0 && moved == 2 && kept == 0
                && old.getAsJsonObject("labor").get("kaleidoscope_tavern:barrel").getAsDouble() == 30.0
                && old.getAsJsonObject("margins").get("kaleidoscope_tavern:barrel").getAsDouble() == 0.05
                && old.getAsJsonObject("labor").get("kaleidoscope_tavern:shaker").getAsDouble() == 40.0
                && mine.getAsJsonObject("labor").get("kaleidoscope_tavern:barrel").getAsDouble() == 70.0
                && Math.abs(m - 0.05) < 1e-9 && Math.abs(l - 30.0) < 1e-9
                && Math.abs(pc.labor.getOrDefault("kaleidoscope_tavern:shaker", -1.0) - 40.0) < 1e-9;
        check("3.94.5 CK-1 a drink aged in a barrel now earns 5% and a 30 G fee (15% and 50 G at first, 20 G until 3.94.25 CK-6; the shaker stays at 5% and 40 G) — a pricing.json still holding the old "
                        + "defaults is moved once, one the operator changed is left alone",
                conf, "moved " + moved + " kept " + kept + " live barrel " + m + " / " + l);

        // 모드팩: 진짜 상점에서 재료를 모두 사서 만들어 팔 때 남는 돈
        String name = "3.94.5 CK-1 the real shops (only in the pack): buying every ingredient and selling the drink leaves about 30 to 60 G for an aged drink and about 75 to 255 G "
                + "for a cocktail (53 to 90 and 220 to 400 at first, 20 to 50 and 66 to 220 until 3.94.25 CK-6 raised the barrel fee from 20 to 30 G)";
        Item rum = ForgeRegistries.ITEMS.getValue(new ResourceLocation("kaleidoscope_tavern:rum"));
        ShopLoader.Loaded loaded = ShopServer.loaded();
        if (rum == null || rum == Items.AIR || loaded == null) {
            check(name, true, "(Kaleidoscope Tavern not present)");
            return;
        }
        Map<String, Double> best = new TreeMap<>();
        for (ShopData d : loaded.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                ResourceLocation rl = ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (rl == null || !rl.getNamespace().equals("kaleidoscope_tavern") || !e.sellable || e.sellUnit <= 0 || e.stack.hasTag()) continue;
                best.merge(rl.getPath(), e.sellUnit, Math::max);
            }
        }
        Map<String, ShopLoader.BuyRoute> routes = ShopLoader.buyRoutes(loaded);
        // 3.94.7 (CK-5): 식당 덧값이 5% → 10% 로 올랐다 — 술 · 칵테일의 마진 · 수고비(CK-1)를 보려고 덧값은 예전 5% 로 되돌려 센다
        double restaurantNow = 1 + com.rtshop.shop.Restaurant.config().bonus;
        List<String> rows = new ArrayList<>();
        double maxAged = 0, maxCocktail = 0, minCocktail = 9999, rumGain = -1, maryGain = -1;
        int aged = 0, cocktails = 0;
        for (Map.Entry<String, Double> e : best.entrySet()) {
            ShopLoader.BuyRoute br = routes.get("kaleidoscope_tavern:" + e.getKey());
            if (br == null || br.cost() < 0.005 || br.type() == null) continue;
            double gain = e.getValue() / restaurantNow * 1.05 - br.cost();
            if (br.type().endsWith(":barrel")) {
                aged++;
                maxAged = Math.max(maxAged, gain);
            } else if (br.type().endsWith(":shaker")) {
                cocktails++;
                maxCocktail = Math.max(maxCocktail, gain);
                minCocktail = Math.min(minCocktail, gain);
            } else {
                continue;
            }
            if (e.getKey().equals("rum")) rumGain = gain;
            if (e.getKey().equals("bloody_mary")) maryGain = gain;
            rows.add(String.format(Locale.ROOT, "%s %.0f-%.0f=+%.0f", e.getKey(), e.getValue(), br.cost(), gain));
        }
        check(name, aged >= 10 && cocktails >= 8 && rumGain > 24 && rumGain < 42 && maxAged < 72 && maryGain > 108 && maryGain < 188 && maxCocktail < 290 && minCocktail > 68,
                "aged " + aged + " (most +" + Math.round(maxAged) + ") cocktails " + cocktails + " (+" + Math.round(minCocktail) + " to +" + Math.round(maxCocktail) + ") | " + rows);
    }

    private static void scrolls() {
        MobRules.Config c = MobRules.get();
        boolean def = MobRules.fresh().bossBanItems.contains("irons_spellbooks:scroll") && MobRules.fresh().bossNoBooks;
        boolean had = c.bossBanItems.contains("minecraft:paper"), books = c.bossNoBooks;
        boolean on, off, other;
        try {
            c.bossNoBooks = true;
            if (!had) c.bossBanItems.add("minecraft:paper");
            on = MobRules.bossBook(new ItemStack(Items.PAPER)) && MobRules.bossBook(new ItemStack(Items.ENCHANTED_BOOK));
            other = !MobRules.bossBook(new ItemStack(Items.DIAMOND)) && !MobRules.bossBook(new ItemStack(Items.BOOK));
            c.bossNoBooks = false;
            off = !MobRules.bossBook(new ItemStack(Items.PAPER));
        } finally {
            c.bossNoBooks = books;
            if (!had) c.bossBanItems.remove("minecraft:paper");
        }
        Item scroll = ForgeRegistries.ITEMS.getValue(new ResourceLocation("irons_spellbooks:scroll"));
        boolean pack = scroll != null && scroll != Items.AIR;
        boolean real = !pack || MobRules.bossBook(new ItemStack(scroll));
        // 3.92.1 의 점검이 뽑아 둔 목록의 보스 절에 두루마리가 없어야 한다
        int bossRows = 0;
        boolean listed = false;
        try {
            java.nio.file.Path f = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export").resolve("loot_items.txt");
            int where = 0;
            for (String line : java.nio.file.Files.readAllLines(f)) {
                if (line.startsWith("## 3.")) where = 3;
                else if (line.startsWith("## ")) where = 0;
                else if (where == 3 && line.contains(" — ")) {
                    bossRows++;
                    if (line.startsWith("irons_spellbooks:scroll ")) listed = true;
                }
            }
        } catch (Throwable ignored) {
        }
        check("3.94.5 DK-1 bosses drop no spell scrolls either (mob_rules.json drops.bossBanItems, Iron's Spells' scroll by default — the Dead King dropped them); "
                        + "in the pack the list of what bosses really drop no longer has it",
                def && on && off && other && real && !listed && (!pack || bossRows > 5),
                "default " + def + " on " + on + " off " + off + " other " + other + " pack " + pack + " real " + real + " boss rows " + bossRows + " listed " + listed);
    }

    private static void table(ServerLevel level, FakePlayer a) {
        com.rtshop.rules.ItemPolicy.Config c = com.rtshop.rules.ItemPolicy.get();
        boolean t0 = c.noEnchantTable;
        BlockPos pos = a.blockPosition().offset(7, 3, 6);
        try {
            level.setBlock(pos, Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            level.setBlock(pos.east(), Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
            c.noEnchantTable = true;
            EnchantRules.lastKeyForTest = "";
            PlayerInteractEvent.RightClickBlock on = click(a, pos), bench = click(a, pos.east());
            String key = EnchantRules.lastKeyForTest;
            c.noEnchantTable = false;
            PlayerInteractEvent.RightClickBlock off = click(a, pos);
            check("3.94.5 EN-1 the enchanting table is stopped at the click itself, on the server (so no scene starts and nothing opens); other blocks are untouched and "
                            + "noEnchantTable = false opens it again",
                    on.isCanceled() && !bench.isCanceled() && !off.isCanceled() && "rtshop.enchant.no_table".equals(key),
                    "table " + on.isCanceled() + " bench " + bench.isCanceled() + " off " + off.isCanceled() + " " + key);
        } finally {
            c.noEnchantTable = t0;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static PlayerInteractEvent.RightClickBlock click(FakePlayer p, BlockPos pos) {
        PlayerInteractEvent.RightClickBlock ev = new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        EnchantRules.onUseTable(ev);
        return ev;
    }
}
