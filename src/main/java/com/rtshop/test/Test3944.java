package com.rtshop.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.land.LandConfig;
import com.rtshop.land.LandManager;
import com.rtshop.land.ZoneUse;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.94.4 자체 점검 (사용자 12-02 08:59 DG-1 "다이아몬드 숫돌을 마을에서 누구나 쓰는 블록의 기본값에 추가"):
 * 기본 목록에 들어 있는가, 이미 있던 land.json 에도 한 번 덧붙는가(운영자가 고친 목록은 그대로, 나중에 지우면 다시 넣지 않는가),
 * 모드팩에서는 그 블록이 보관함으로 잡히지 않아 실제로 풀리는가.
 */
final class Test3944 {
    private Test3944() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.4 (12-02: the diamond grindstone is usable by anyone in the town, enchantments cannot be made)");
        Test389.step("the diamond grindstone is on the town's usable list", () -> grindstone(level, a));
        Test389.step("enchantments cannot be made: table, villager trades, anvil", () -> enchant(level, a));
    }

    /**
     * EN-1 (사용자 12-02 09:30 "인챈트북의 얻는 길에 대해선 다로 진행"): 인챈트 테이블 · 주민의 인챈트 북/인챈트 물건 거래 · 모루로 옮기기를 막는다.
     * 수리 · 이름 바꾸기 · 보통 거래는 그대로, item_policy.json 에서 끄면 다시 열린다.
     */
    private static void enchant(ServerLevel level, FakePlayer a) {
        com.rtshop.rules.ItemPolicy.Config c = com.rtshop.rules.ItemPolicy.get();
        com.rtshop.rules.ItemPolicy.Config d = com.rtshop.rules.ItemPolicy.Config.defaults();
        boolean def = d.noEnchantTable && d.noEnchantTrades && d.noEnchantAnvil;
        boolean t0 = c.noEnchantTable, v0 = c.noEnchantTrades, a0 = c.noEnchantAnvil;
        net.minecraft.world.item.ItemStack sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
        net.minecraft.world.item.ItemStack sharp = sword.copy();
        sharp.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 3);
        net.minecraft.world.item.ItemStack book = net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                new net.minecraft.world.item.enchantment.EnchantmentInstance(net.minecraft.world.item.enchantment.Enchantments.MENDING, 1));
        BlockPos pos = a.blockPosition().offset(6, 3, 6);
        List<net.minecraft.world.entity.Entity> made = new java.util.ArrayList<>();
        try {
            c.noEnchantTable = true;
            c.noEnchantTrades = true;
            c.noEnchantAnvil = true;
            // 모루
            boolean[] anvil = new boolean[6];
            Object[][] cases = {{sword, book}, {sword, sharp}, {sharp, book}, {sharp, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND)},
                    {sword, sword.copy()}, {sword, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOOK)}};
            for (int i = 0; i < cases.length; i++) {
                net.minecraftforge.event.AnvilUpdateEvent ev = new net.minecraftforge.event.AnvilUpdateEvent(
                        (net.minecraft.world.item.ItemStack) cases[i][0], (net.minecraft.world.item.ItemStack) cases[i][1], "", 1, a);
                com.rtshop.rules.EnchantRules.onAnvil(ev);
                anvil[i] = ev.isCanceled();
            }
            c.noEnchantAnvil = false;
            net.minecraftforge.event.AnvilUpdateEvent open = new net.minecraftforge.event.AnvilUpdateEvent(sword, book, "", 1, a);
            com.rtshop.rules.EnchantRules.onAnvil(open);
            boolean anvilOk = anvil[0] && anvil[1] && anvil[2] && !anvil[3] && !anvil[4] && !anvil[5] && !open.isCanceled();
            // 인챈트 테이블: 진짜 창에 칼과 청금석을 넣어 본다 — 고를 인챈트가 없다(값 0), 끄면 다시 생긴다
            level.setBlock(pos, Blocks.ENCHANTING_TABLE.defaultBlockState(), 2);
            int[] on = tableCosts(level, pos, a, sword), off;
            c.noEnchantTable = false;
            off = tableCosts(level, pos, a, sword);
            c.noEnchantTable = true;
            com.rtshop.rules.EnchantRules.lastKeyForTest = "";
            com.rtshop.rules.EnchantRules.onOpen(new net.minecraftforge.event.entity.player.PlayerContainerEvent.Open(a,
                    new net.minecraft.world.inventory.EnchantmentMenu(7, a.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos))));
            boolean tableOk = on[0] == 0 && on[1] == 0 && on[2] == 0 && off[0] + off[1] + off[2] > 0
                    && "rtshop.enchant.no_table".equals(com.rtshop.rules.EnchantRules.lastKeyForTest);
            // 주민: 이미 있던 거래를 지우고, 새 사서 40명에게서 인챈트 북 거래가 하나도 생기지 않는다
            net.minecraft.world.entity.npc.Villager old = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            made.add(old);
            old.getOffers().clear();
            old.getOffers().add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 10), book.copy(), 12, 1, 0.2F));
            old.getOffers().add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 20), sharp.copy(), 3, 1, 0.2F));
            old.getOffers().add(new net.minecraft.world.item.trading.MerchantOffer(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER, 24),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD), 16, 2, 0.05F));
            int cut = com.rtshop.rules.EnchantRules.filterOffers(old);
            int left = old.getOffers().size();
            int books = 0, offers = 0;
            for (int i = 0; i < 40; i++) {
                net.minecraft.world.entity.npc.Villager lib = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                made.add(lib);
                lib.setVillagerData(lib.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN).setLevel(1));
                for (net.minecraft.world.item.trading.MerchantOffer o : lib.getOffers()) {
                    offers++;
                    if (com.rtshop.rules.EnchantRules.enchanted(o.getResult())) books++;
                }
            }
            // 끄면 다시 생긴다
            c.noEnchantTrades = false;
            int booksOff = 0;
            for (int i = 0; i < 40; i++) {
                net.minecraft.world.entity.npc.Villager lib = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
                made.add(lib);
                lib.setVillagerData(lib.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN).setLevel(1));
                for (net.minecraft.world.item.trading.MerchantOffer o : lib.getOffers()) if (com.rtshop.rules.EnchantRules.enchanted(o.getResult())) booksOff++;
            }
            boolean tradeOk = cut == 2 && left == 1 && books == 0 && offers > 20 && booksOff > 0;
            check("3.94.4 EN-1 enchantments cannot be made any more: the enchanting table offers nothing and closes with a notice, an anvil gives no result when the right slot holds an "
                            + "enchanted book or enchanted item (repair, renaming and plain combining still work), villagers lose and never generate enchanted-book or enchanted-item "
                            + "trades; each of the three can be switched back on in item_policy.json",
                    def && anvilOk && tableOk && tradeOk,
                    "default " + def + " anvil " + java.util.Arrays.toString(anvil) + " open " + !open.isCanceled() + " | table on " + java.util.Arrays.toString(on) + " off "
                            + java.util.Arrays.toString(off) + " " + com.rtshop.rules.EnchantRules.lastKeyForTest + " | trades cut " + cut + " left " + left + " librarian offers " + offers
                            + " books " + books + " booksOff " + booksOff);
        } finally {
            c.noEnchantTable = t0;
            c.noEnchantTrades = v0;
            c.noEnchantAnvil = a0;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            for (net.minecraft.world.entity.Entity e : made) e.discard();
        }
    }

    /** 인챈트 테이블의 창에 물건과 청금석을 넣었을 때의 세 줄의 값(레벨). */
    private static int[] tableCosts(ServerLevel level, BlockPos pos, FakePlayer a, net.minecraft.world.item.ItemStack item) {
        net.minecraft.world.inventory.EnchantmentMenu menu = new net.minecraft.world.inventory.EnchantmentMenu(7, a.getInventory(),
                net.minecraft.world.inventory.ContainerLevelAccess.create(level, pos));
        menu.getSlot(1).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LAPIS_LAZULI, 3));
        menu.getSlot(0).set(item.copy());
        menu.slotsChanged(menu.getSlot(0).container);
        int[] out = menu.costs.clone();
        menu.getSlot(0).set(net.minecraft.world.item.ItemStack.EMPTY);
        menu.getSlot(1).set(net.minecraft.world.item.ItemStack.EMPTY);
        return out;
    }

    private static void grindstone(ServerLevel level, FakePlayer a) throws Exception {
        ResourceLocation id = new ResourceLocation("spelunkery:diamond_grindstone");
        boolean def = LandConfig.zoneUsableDefaults().contains(id.toString()) && LandConfig.zoneUsableDefaults().containsAll(LandConfig.ZONE_USABLE_384)
                && ZoneUse.match(LandConfig.zoneUsableDefaults(), id) && !ZoneUse.match(LandConfig.zoneUsableDefaults(), new ResourceLocation("minecraft:chest"));
        Path p = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("land.json");
        String keep = Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : null;
        boolean added = false, kept = false, rev = false, notAgain = false;
        try {
            if (keep != null) {
                // 3.94.3 까지의 파일: 판 표시가 없고 숫돌도 없다, 운영자가 종을 더해 두었다
                JsonObject o = JsonParser.parseString(keep).getAsJsonObject();
                o.remove("castleZoneUsableRev");
                JsonArray old = new JsonArray();
                for (String s : LandConfig.ZONE_USABLE_384) old.add(s);
                old.add("minecraft:bell");
                o.add("castleZoneUsable", old);
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                LandConfig c = LandConfig.reload();
                added = c.castleZoneUsable.contains(id.toString());
                kept = c.castleZoneUsable.contains("minecraft:bell") && c.castleZoneUsable.containsAll(LandConfig.ZONE_USABLE_384);
                JsonObject now = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                rev = now.has("castleZoneUsableRev") && now.get("castleZoneUsableRev").getAsInt() == LandConfig.ZONE_USABLE_REV
                        && now.getAsJsonArray("castleZoneUsable").toString().contains(id.toString());
                // 운영자가 나중에 숫돌을 지우면 다시 넣지 않는다
                JsonArray cut = new JsonArray();
                for (String s : c.castleZoneUsable) if (!s.equals(id.toString())) cut.add(s);
                now.add("castleZoneUsable", cut);
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(now), StandardCharsets.UTF_8);
                notAgain = !LandConfig.reload().castleZoneUsable.contains(id.toString());
            }
        } finally {
            if (keep != null) Files.writeString(p, keep, StandardCharsets.UTF_8);
            LandConfig.reload();
        }
        boolean live = LandConfig.get().castleZoneUsable.contains(id.toString());
        check("3.94.4 DG-1 Spelunkery's diamond grindstone is on the default list of blocks anyone may use in the town; a land.json written before gets it added once "
                        + "(the operator's own list is kept) and it is not put back after the operator removes it",
                def && (keep == null || (added && kept && rev && notAgain)) && live,
                "default " + def + " file " + (keep != null) + " added " + added + " kept " + kept + " rev " + rev + " notAgain " + notAgain + " live " + live);

        Block grind = ForgeRegistries.BLOCKS.getValue(id);
        String name = "3.94.4 DG-1 the real block (only in the pack): the diamond grindstone is not a storage block, so the town's list really opens it";
        if (grind == null || grind == Blocks.AIR) {
            check(name, true, "(Spelunkery not present)");
            return;
        }
        BlockPos pos = a.blockPosition().offset(340, 3, 300);
        try {
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
            level.setBlock(pos, grind.defaultBlockState(), 3);
            boolean storage = LandManager.isStorage(level, pos);
            boolean opens = ZoneUse.usable(level, pos, LandManager.ZONE, level.getBlockState(pos), storage);
            check(name, !storage && opens, "storage " + storage + " usable in the town " + opens);
        } finally {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), 2);
        }
    }
}
