package com.rtshop.test;

import com.rtshop.economy.Economy;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import com.rtshop.shop.ShopUnlocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;

import java.util.List;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.89 자체 점검 (사용자 11-29 16:04: N-23 광석류는 한 세트 납품해야 · N-24 장비는 직접 만들어 하나 납품해야 장비 상인에게서 살 수 있음, 사람마다 따로).
 */
final class Test389 {
    private Test389() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.89 (11-29 16:04 requests: buying ores and gear from the Equipment Merchant opens by delivering them)");
        step("delivery rules", Test389::rules);
        step("delivery in the shop", () -> deliveries(server, a, b));
        step("player data wipe", () -> wipe(server, a, b));
    }

    // ------------------------------------------------------------------ N-25 플레이어 데이터 초기화 (OP 명령 하나)

    private static void wipe(MinecraftServer server, FakePlayer a, FakePlayer b) throws Exception {
        // 1) 파일: 사람마다의 것은 백업 폴더로 옮기고 (폴더는 남김), 월드의 것은 그대로
        java.nio.file.Path root = java.nio.file.Files.createTempDirectory("rtshop_wipe389");
        java.nio.file.Path backup = root.resolve("rtshop_wipe_backup").resolve("t");
        try {
            String[] gone = {"playerdata/a.dat", "playerdata/a.dat_old", "advancements/a.json", "stats/a.json", "data/rtshop_quests.dat", "data/rtshop_economy.dat",
                    "data/rtshop_jobs.dat", "data/rtshop_shop_unlocks.dat", "data/rtshop_stocks.dat", "diorama-world-id.txt", "diorama-drawings.json", "data/somemod_players.dat"};
            String[] kept = {"level.dat", "region/r.0.0.mca", "data/rtshop_land.dat", "data/rtshop_npc_layout.dat", "data/rtshop_npc_places.dat", "data/rtshop_crops.dat",
                    "data/raids.dat", "diorama-web-markers.json", "serverconfig/x.toml"};
            for (String f : gone) write(root.resolve(f));
            for (String f : kept) write(root.resolve(f));
            List<String> moved = com.rtshop.rules.PlayerWipe.moveFiles(root, backup, List.of("data/somemod_players.dat", "../outside.txt", ""));
            boolean filesOk = moved.size() == gone.length;
            for (String f : gone) filesOk &= !java.nio.file.Files.exists(root.resolve(f)) && java.nio.file.Files.exists(backup.resolve(f));
            for (String f : kept) filesOk &= java.nio.file.Files.exists(root.resolve(f));
            for (String d : com.rtshop.rules.PlayerWipe.PLAYER_DIRS) filesOk &= java.nio.file.Files.isDirectory(root.resolve(d));
            check("3.89 N-25 the wipe moves every player's files (playerdata, advancements, stats, RT Shop's per-player records, Diorama's map id and shared drawings, extra paths) "
                            + "into a backup folder and keeps the world (level.dat, regions, plots, NPC places, raids, operator map markers, configs); the player folders stay for the game to write in",
                    filesOk, moved.toString());
        } finally {
            try (java.util.stream.Stream<java.nio.file.Path> w = java.nio.file.Files.walk(root)) {
                w.sorted(java.util.Comparator.reverseOrder()).forEach(x -> x.toFile().delete());
            }
        }
        // 2) 토지: 구획은 판매 상태로, 문서로 만든 땅은 없앰, 받은 기록 · PIN 은 지움 (새 LandData 에서)
        com.rtshop.land.LandData ld = new com.rtshop.land.LandData();
        com.rtshop.land.LandData.Land plot = ld.createPlot("p", 1000);
        plot.owner = a.getUUID();
        plot.ownerName = "a";
        plot.paid = 1000;
        plot.shopLot = true;
        plot.rentOwed = 50;
        com.rtshop.land.LandData.Land free = ld.createPlot("q", 1000);
        com.rtshop.land.LandData.Land deed = ld.createLand(b.getUUID(), "b");
        com.rtshop.land.LandData.Land none = ld.createLand(com.rtshop.land.LandData.NO_OWNER, "");
        ld.setStarterGiven(a.getUUID(), true);
        ld.markFirstDeed(b.getUUID());
        int[] n = ld.wipePlayers();
        boolean landOk = n[0] == 1 && n[1] == 1 && plot.forSale() && plot.paid == 0 && plot.rentOwed == 0 && plot.ownerName.isEmpty() && free.forSale()
                && ld.land(deed.id) == null && ld.land(none.id) != null && !ld.starterGiven(a.getUUID()) && !ld.firstDeedUsed(b.getUUID());
        check("3.89 N-25 land after the wipe: bought plots go back on sale (no rent owed), land made with deeds is removed, the starter-field and first-deed records are cleared",
                landOk, java.util.Arrays.toString(n) + " sale=" + plot.forSale() + " deed=" + (ld.land(deed.id) == null) + " none=" + (ld.land(none.id) != null));
        // 3) Diorama: 새 지도 이름 (Xaero 의 레벨 ID 글: 0 다음 int)
        byte[] pl = com.rtshop.rules.PlayerWipe.levelIdPayload(0x12345678);
        boolean mapOk = pl.length == 5 && pl[0] == 0 && pl[1] == 0x12 && pl[2] == 0x34 && pl[3] == 0x56 && pl[4] == 0x78
                && com.rtshop.rules.PlayerWipe.MAP_CHANNELS[0].toString().equals("xaeroworldmap:main");
        // 4) 명령: 확인 번호 → 다음 시작 때 지우도록 표시 → 그만두기 (이 시험 세계에 표시를 남기지 않는다)
        net.minecraft.commands.CommandSourceStack src = server.createCommandSourceStack();
        boolean node = server.getCommands().getDispatcher().findNode(List.of("rtshop", "wipeplayers", "confirm")) != null;
        String code = com.rtshop.rules.PlayerWipe.ask(src);
        boolean wrong = !com.rtshop.rules.PlayerWipe.confirm(src, code.equals("0000") ? "0001" : "0000");
        boolean marked, cancelled;
        try {
            String code2 = com.rtshop.rules.PlayerWipe.ask(src);
            marked = com.rtshop.rules.PlayerWipe.confirm(src, code2) && com.rtshop.rules.PlayerWipe.pending(server);
        } finally {
            cancelled = com.rtshop.rules.PlayerWipe.cancel(server) && !com.rtshop.rules.PlayerWipe.pending(server);
        }
        boolean host = !com.rtshop.rules.PlayerWipe.clearLoadedPlayerTag(server) || server.getWorldData().getLoadedPlayerTag() == null;
        check("3.89 N-25 /rtshop wipeplayers asks for a code; a wrong code does nothing, the right one marks the wipe for the next start, and cancel removes the mark; "
                        + "Diorama gets a new map name in Xaero's level-id format",
                node && wrong && marked && cancelled && mapOk && host && com.rtshop.rules.PlayerWipe.generation() >= 0,
                node + " " + wrong + " " + marked + " " + cancelled + " map=" + mapOk + " host=" + host);
    }

    private static void write(java.nio.file.Path f) throws java.io.IOException {
        java.nio.file.Files.createDirectories(f.getParent());
        java.nio.file.Files.writeString(f, "x");
    }

    static void step(String name, Test386.Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.89 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.89 {} crashed", name, t);
        }
    }

    // ------------------------------------------------------------------ 어느 품목이 어떻게 열리나

    private static ShopData.Entry entry(Item item, String category) {
        return new ShopData.Entry(new ItemStack(item), 100, 50, category, false, true, true, false);
    }

    private static ShopData shop(String id) {
        return new ShopData(id, 1, "t", "장비 상인", "", List.of(), List.of(), new double[]{1, 1, 1}, 1, 0, 1, 1);
    }

    private static void rules() {
        ShopUnlocks.setConfigForTest(new ShopUnlocks.Config());
        try {
            ShopData bs = shop("blacksmith"), gen = shop("general");
            String k = "" + ShopUnlocks.kind(bs, entry(Items.IRON_INGOT, "mineral")).ordinal()              // 1 광석류: 한 세트
                    + ShopUnlocks.kind(bs, entry(Items.DIAMOND, "mineral")).ordinal()                      // 1
                    + ShopUnlocks.kind(bs, entry(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, "mineral")).ordinal()   // 0 업그레이드 형판은 뺌
                    + ShopUnlocks.kind(bs, entry(Items.IRON_SWORD, "weapon")).ordinal()                    // 2 바닐라 장비: 직접 만들어
                    + ShopUnlocks.kind(bs, entry(Items.DIAMOND_CHESTPLATE, "armor")).ordinal()             // 2
                    + ShopUnlocks.kind(bs, entry(Items.ARROW, "ammo")).ordinal()                           // 0 소모품은 그대로
                    + ShopUnlocks.kind(gen, entry(Items.IRON_INGOT, "mineral")).ordinal();                 // 0 다른 상점은 그대로
            ShopUnlocks.Config off = new ShopUnlocks.Config();
            off.enabled = false;
            ShopUnlocks.setConfigForTest(off);
            int offKind = ShopUnlocks.kind(bs, entry(Items.IRON_INGOT, "mineral")).ordinal();
            ShopUnlocks.setConfigForTest(new ShopUnlocks.Config());
            // 다른 모드의 이름 맞추기: Epic Fight 는 무기 칸만, RPG 시리즈 · Iron's 는 지팡이만
            ShopUnlocks.Config c = new ShopUnlocks.Config();
            String m = "" + (matches(c, "epicfight:iron_greatsword", "weapon") ? 1 : 0)
                    + (matches(c, "epicfight:stray_hat", "armor") ? 1 : 0)
                    + (matches(c, "wizards:staff_fire", "weapon") ? 1 : 0)
                    + (matches(c, "wizards:wizard_robe_chest", "armor") ? 1 : 0)
                    + (matches(c, "paladins:holy_staff", "weapon") ? 1 : 0)
                    + (matches(c, "paladins:iron_claymore", "weapon") ? 1 : 0)
                    + (matches(c, "irons_spellbooks:graybeard_staff", "weapon") ? 1 : 0)
                    + (matches(c, "irons_spellbooks:artificer_cane", "weapon") ? 1 : 0)
                    + (matches(c, "irons_spellbooks:magehunter", "weapon") ? 1 : 0)
                    + (matches(c, "rogues:iron_dagger", "weapon") ? 1 : 0);
            check("3.89 N-23 · N-24 the Equipment Merchant's ores and ingots open with a delivered stack (not the upgrade template, not ammo, not other shops), vanilla gear with one you crafted; "
                            + "Epic Fight base weapons and RPG Series / Iron's staffs too, other mods' weapons stay as they were; shop_unlocks.json can turn it off",
                    k.equals("1102200") && offKind == 0 && m.equals("1010101100"), k + " off=" + offKind + " mods=" + m);
            // 16:24: 네더라이트는 16개, 나머지는 한 묶음 (64), 납품하는 몫은 매입가의 25%
            int nIngot = ShopUnlocks.need(entry(Items.NETHERITE_INGOT, "mineral")), nScrap = ShopUnlocks.need(entry(Items.NETHERITE_SCRAP, "mineral")),
                    nDiamond = ShopUnlocks.need(entry(Items.DIAMOND, "mineral"));
            check("3.89 N-23 netherite (ingot and scrap) needs 16 delivered, other ores a full stack of 64; a delivery pays 25% of the usual price",
                    nIngot == 16 && nScrap == 16 && nDiamond == 64 && Math.abs(ShopUnlocks.pay() - 0.25) < 1e-9, nIngot + " " + nScrap + " " + nDiamond + " pay " + ShopUnlocks.pay());
            // N-26: 강화 모루 · 룬 제단은 어느 NPC 상점에도 없다
            Item anvil = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("rtshop", "enhance_anvil"));
            Item orb = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("rtshop", "arcane_orb"));
            boolean banned = anvil != null && orb != null && anvil != Items.AIR && orb != Items.AIR
                    && com.rtshop.rules.ItemPolicy.shopBanned(new ItemStack(anvil)) && com.rtshop.rules.ItemPolicy.shopBanned(new ItemStack(orb));
            int listed = 0;
            if (ShopServer.loaded() != null) {
                for (ShopData sd : ShopServer.loaded().shops.values()) {
                    for (ShopData.Entry e : sd.entries) if (e.stack.is(anvil) || e.stack.is(orb)) listed++;
                }
            }
            check("3.89 N-26 the enhance anvil and the rune altar (Starlight Orb) are in no NPC shop, whatever the settings say", banned && listed == 0, banned + " listed=" + listed);
        } finally {
            ShopUnlocks.setConfigForTest(null);
        }
    }

    private static boolean matches(ShopUnlocks.Config c, String id, String category) {
        return c.craftCategories.contains(category) && ShopUnlocks.matches(c.craftItems, id, category);
    }

    // ------------------------------------------------------------------ 실제 상점에서 팔고(납품) 사기

    private static int count(FakePlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (!s.isEmpty() && s.is(item)) n += s.getCount();
        return n;
    }

    private static void deliveries(MinecraftServer server, FakePlayer a, FakePlayer b) {
        ShopUnlocks.setConfigForTest(new ShopUnlocks.Config());
        ShopData d = ShopServer.loaded() == null ? null : ShopServer.loaded().shops.get("blacksmith");
        int iron = -1, sword = -1;
        if (d != null) {
            for (int i = 0; i < d.entries.size(); i++) {
                ShopData.Entry e = d.entries.get(i);
                if (!e.buyable) continue;
                if (iron < 0 && e.stack.is(Items.IRON_INGOT) && "mineral".equals(e.category)) iron = i;
                if (sword < 0 && e.stack.is(Items.IRON_SWORD) && e.sellable) sword = i;
            }
        }
        if (d == null || iron < 0 || sword < 0) {
            check("3.89 N-23 the Equipment Merchant sells iron ingots and iron swords", false, d == null ? "no blacksmith" : iron + " " + sword);
            ShopUnlocks.setConfigForTest(null);
            return;
        }
        ShopData.Entry ironE = d.entries.get(iron), swordE = d.entries.get(sword);
        ShopUnlocks.Data data = ShopUnlocks.data(server);
        data.forget(a.getUUID());
        data.forget(b.getUUID());
        a.getStats().setValue(a, Stats.ITEM_CRAFTED.get(Items.IRON_SWORD), 0);
        a.getInventory().clearContent();
        try {
            Economy.setWallet(a, 1_000_000);
            ShopServer.openShop(a, "blacksmith", -1);
            // 1) 처음에는 철 주괴를 살 수 없다 (잠김 · 돈 그대로)
            String n0 = ShopUnlocks.lockNote(a, d, ironE);
            ShopServer.handleTransaction(a, "blacksmith", d.version, iron, false, 1, 0);
            boolean refused = count(a, Items.IRON_INGOT) == 0 && Economy.wallet(a) == 1_000_000;
            // 2) 40개를 팔면 40/64, 24개를 더 팔면 열린다 (판 값은 받는다)
            a.getInventory().add(ironE.stack.copyWithCount(40));
            long w0 = Economy.wallet(a);
            long key = d.variantKey(ironE, ironE.stack);
            double unit = ShopServer.sellUnit(a, ironE, key / 100.0);
            ShopServer.handleTransaction(a, "blacksmith", d.version, iron, true, 40, key);
            String n40 = ShopUnlocks.lockNote(a, d, ironE);
            long got40 = Economy.wallet(a) - w0, want40 = ShopData.revenue(unit * 0.25, 40);
            boolean paid = got40 > 0 && got40 == want40;
            // 남은 24개까지만 납품(25%), 나머지 6개는 평소 값
            a.getInventory().add(ironE.stack.copyWithCount(30));
            long w30 = Economy.wallet(a);
            ShopServer.handleTransaction(a, "blacksmith", d.version, iron, true, 30, key);
            long got30 = Economy.wallet(a) - w30, want30 = ShopData.revenue(unit * 0.25, 24) + ShopData.revenue(unit, 6);
            boolean mixed = got30 == want30;
            String nOpen = ShopUnlocks.lockNote(a, d, ironE);
            // 열린 뒤에는 평소 값
            a.getInventory().add(ironE.stack.copyWithCount(10));
            long w10 = Economy.wallet(a);
            ShopServer.handleTransaction(a, "blacksmith", d.version, iron, true, 10, key);
            boolean normal = Economy.wallet(a) - w10 == ShopData.revenue(unit, 10);
            long w1 = Economy.wallet(a);
            ShopServer.handleTransaction(a, "blacksmith", d.version, iron, false, 2, 0);
            boolean bought = count(a, Items.IRON_INGOT) == 2 && Economy.wallet(a) < w1;   // (열린 뒤에 판 10개는 이미 팔렸다)
            // 사람마다 따로: b 는 아직 잠김
            String nB = ShopUnlocks.lockNote(b, d, ironE);
            check("3.89 N-23 iron ingots can't be bought until a full stack (64) has been delivered: selling counts, a delivered ingot pays 25% of the usual price "
                            + "(40 → 40/64; 30 more → 24 delivered + 6 at the usual price), afterwards selling pays as usual and buying works — for that player only",
                    refused && n0 != null && n0.startsWith("rtshop.unlock.stack|0|64") && paid && n40 != null && n40.startsWith("rtshop.unlock.stack|40|64")
                            && mixed && nOpen == null && normal && bought && nB != null && nB.startsWith("rtshop.unlock.stack|0|64"),
                    refused + " " + n0 + " / paid " + got40 + "=" + want40 + " " + n40 + " / mixed " + got30 + "=" + want30 + " " + nOpen + " normal " + normal + " " + bought + " / b " + nB);
            // 3) 철 검: 직접 만든 적이 없으면 팔아도 열리지 않고, 만든 적이 있으면 하나를 팔아 열린다
            a.getInventory().clearContent();
            String s0 = ShopUnlocks.lockNote(a, d, swordE);
            a.getInventory().add(swordE.stack.copy());
            ShopServer.handleTransaction(a, "blacksmith", d.version, sword, true, 1, d.variantKey(swordE, swordE.stack));
            boolean soldUncrafted = count(a, Items.IRON_SWORD) == 0;
            String s1 = ShopUnlocks.lockNote(a, d, swordE);
            a.getStats().setValue(a, Stats.ITEM_CRAFTED.get(Items.IRON_SWORD), 1);   // 조합대에서 하나 만들었다 (가짜 플레이어는 통계가 오르지 않아 직접 적는다)
            String s2 = ShopUnlocks.lockNote(a, d, swordE);
            a.getInventory().add(swordE.stack.copy());
            ShopServer.handleTransaction(a, "blacksmith", d.version, sword, true, 1, d.variantKey(swordE, swordE.stack));
            String s3 = ShopUnlocks.lockNote(a, d, swordE);
            long w2 = Economy.wallet(a);
            ShopServer.handleTransaction(a, "blacksmith", d.version, sword, false, 1, 0);
            boolean swordBought = count(a, Items.IRON_SWORD) == 1 && Economy.wallet(a) < w2;
            check("3.89 N-24 an iron sword can't be bought until you have crafted one yourself and delivered (sold) one: selling one you never crafted doesn't count",
                    s0 != null && s0.startsWith("rtshop.unlock.craft|") && soldUncrafted && s1 != null && s1.startsWith("rtshop.unlock.craft|")
                            && s2 != null && s2.startsWith("rtshop.unlock.craft_done|") && s3 == null && swordBought,
                    s0 + " / sold " + soldUncrafted + " " + s1 + " / " + s2 + " / " + s3 + " " + swordBought);
            // 4) 만드는 방법이 없는 장비(삼지창)는 하나를 팔면 열린다 · 창에 보내는 잠김 목록
            ShopData.Entry trident = null;
            for (ShopData.Entry e : d.entries) if (e.buyable && e.stack.is(Items.TRIDENT)) trident = e;
            boolean uncraftable = trident == null || (!ShopUnlocks.craftable(server, Items.TRIDENT) && ShopUnlocks.lockNote(a, d, trident).startsWith("rtshop.unlock.any|")
                    && ShopUnlocks.onSold(a, d, trident, 1) && ShopUnlocks.lockNote(a, d, trident) == null);
            int locksA = ShopUnlocks.locksFor(a, d).size(), locksB = ShopUnlocks.locksFor(b, d).size();
            check("3.89 N-24 gear that can't be crafted (trident) opens by delivering one found anywhere; the shop window gets each player's own locked rows",
                    uncraftable && ShopUnlocks.craftable(server, Items.IRON_SWORD) && locksB > locksA && locksA > 0, uncraftable + " " + locksA + " < " + locksB);
            // 5) 상점 데이터의 잠김이 화면으로 그대로 간다 (보내고 받기)
            ShopData view = d.copyView();
            view.entryLocks.putAll(ShopUnlocks.locksFor(b, d));
            io.netty.buffer.ByteBuf raw = io.netty.buffer.Unpooled.buffer();
            net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(raw);
            view.write(buf);
            ShopData back = ShopData.read(buf);
            raw.release();
            check("3.89 N-23 the locked rows and their reasons reach the shop window intact",
                    back.entryLocks.equals(view.entryLocks) && back.entryLock(iron) != null && back.entryLock(iron).startsWith("rtshop.unlock.stack|0|64"),
                    back.entryLocks.size() + " / " + view.entryLocks.size());
        } finally {
            data.forget(a.getUUID());
            data.forget(b.getUUID());
            a.getStats().setValue(a, Stats.ITEM_CRAFTED.get(Items.IRON_SWORD), 0);
            a.getInventory().clearContent();
            Economy.setWallet(a, 0);
            ShopUnlocks.setConfigForTest(null);
        }
    }
}
