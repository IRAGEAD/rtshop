package com.rtshop.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.net.QuestActionPacket;
import com.rtshop.net.QuestHudPacket;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.quest.QuestView;
import com.rtshop.shop.GearValue;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import com.rtshop.shop.ShopUnlocks;
import com.rtshop.story.StorySystems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 3.95.0 자체 점검 (사용자 12-07 17:21 FB-1 「이 메모의 내용을 … 대격변」 1단계 · 17:53 EC-2 「시장 경제도 다시 검토, 수정하고 내가 따로 저장한 가격도 네 설정대로」):
 * <ul>
 * <li>어디서나 보고 · 다음 의뢰 (고른 방식 「보고 · 다음 의뢰만 어디서나」): 목표를 다 채운 퀘스트는 멀리서 보고, 앞 퀘스트에 이어지는 의뢰는 멀리서 받는다.
 * 처음 의뢰 · 다른 사람과의 대화 목표는 찾아가서.</li>
 * <li>HUD 의 찾는 법 (메모 40), 보스 공략 메모 (메모 25), 건너뛸 때의 요약 칸 (메모 28)</li>
 * <li>귀환권 1,000 · 3,000 G, 장비 값 절반 (철 3,000 · 다이아 15,000 · 네더라이트 50,000 · 장비 값 올리기 1 · 1.5 · 2.5 배), 강화 보석을 처음부터 판매, 저장한 가격 되돌리기</li>
 * </ul>
 * 화면 쪽(한 문장씩 · 건너뛰기 · 소리 · 자동으로 여는 보고)은 ClientSelfTest2.
 */
final class Test395 {
    private Test395() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.95.0 (12-07: report and take follow-up requests from anywhere, HUD hints, boss notes, return tickets 1,000 · 3,000 G, gear prices halved, "
                + "enhance gems sold from the start, saved prices reset to the new settings)");
        Test389.step("3.95.0 remote report", () -> remote(level));
        Test389.step("3.95.0 HUD hints and notes", () -> hints(level));
        Test389.step("3.95.0 return tickets", Test395::tickets);
        Test389.step("3.95.0 gear prices", Test395::gear);
        Test389.step("3.95.0 enhance gems", Test395::gems);
        Test389.step("3.95.0 saved prices reset", Test395::resetPrices);
    }

    /** 3.95.0 앞의 장비 값 단계 (철 6,000 · 다이아 30,000 · 네더라이트 100,000) — 옛 시험이 셈법 자체를 볼 때 쓴다. */
    static PricingConfig oldTiers() {
        PricingConfig c = new PricingConfig();
        c.gearTierIron = PricingConfig.GEAR_TIERS_OLD[0];
        c.gearTierDiamond = PricingConfig.GEAR_TIERS_OLD[1];
        c.gearTierNetherite = PricingConfig.GEAR_TIERS_OLD[2];
        return c;
    }

    /** 지금 장비 값이 3.95.0 앞의 값의 몇 배인가 (기본 0.5). */
    static double gearScale() {
        return PricingConfig.get().gearTierIron / PricingConfig.GEAR_TIERS_OLD[0];
    }

    /** 새 값이 옛 값 × gearScale 와 다듬기 차이 안에서 같은가 (10만 G 아래 50 G, 위로는 500 G 단위로 다듬는다). */
    static boolean scaled(Integer now, int old) {
        if (now == null) return false;
        double want = old * gearScale();
        return Math.abs(now - want) <= Math.max(60, want * 0.006);
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        return p;
    }

    private static QuestDef quest(String json) {
        QuestDef q = QuestDef.parse(JsonParser.parseString(json).getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        return q;
    }

    private static boolean done(FakePlayer p, String id) {
        return QuestManager.isCompleted(p, id);
    }

    private static boolean allFilled(FakePlayer p, String id) {
        int[] pg = QuestManager.progressOf(p, id);
        QuestDef q = QuestManager.loaded().quests.get(id);
        if (pg == null || q == null) return false;
        for (int i = 0; i < q.objectives.size(); i++) if (i >= pg.length || pg[i] < Math.max(1, q.objectives.get(i).count)) return false;
        return true;
    }

    // ------------------------------------------------------------------ FB-1 어디서나 보고 · 다음 의뢰

    private static void remote(ServerLevel level) {
        String x = "t395_npc_x", y = "t395_npc_y", z = "t395_npc_z";
        List<String> made = new ArrayList<>(List.of("t395_a", "t395_b", "t395_c", "t395_d", "t395_e"));
        String before = StorySystems.remoteTalk;
        FakePlayer p = fresh(level, "t395_remote");
        try {
            StorySystems.remoteTalk = "report";
            quest("{\"id\":\"t395_a\",\"title\":\"t395 a\",\"giver\":\"" + x + "\",\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"count\":1}]}");
            quest("{\"id\":\"t395_b\",\"title\":\"t395 b\",\"giver\":\"" + x + "\",\"requires\":[\"t395_a\"],\"objectives\":[{\"type\":\"TALK\",\"target\":\"" + x + "\"}]}");
            quest("{\"id\":\"t395_c\",\"title\":\"t395 c\",\"giver\":\"" + y + "\",\"requires\":[\"t395_a\"],\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"count\":1}]}");
            quest("{\"id\":\"t395_d\",\"title\":\"t395 d\",\"giver\":\"" + x + "\",\"requires\":[\"t395_b\"],\"objectives\":[{\"type\":\"TALK\",\"target\":\"" + z + "\"}]}");
            quest("{\"id\":\"t395_e\",\"title\":\"t395 e\",\"giver\":\"" + x + "\",\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"count\":1}]}");
            SelfTest.check("3.95.0 FB-1 the server setting remoteTalk is \"report\" by default (report and take follow-up requests from anywhere; \"off\" = only in person)",
                    "report".equals(StorySystems.REMOTE_DEFAULT) && QuestManager.remoteOn(), StorySystems.remoteTalk);

            boolean took = QuestManager.accept(p, "t395_a", x);
            boolean earlyNo = !QuestManager.remoteReason(p, x) && !QuestManager.reportRemote(p, "t395_a");
            QuestManager.progressOf(p, "t395_a")[0] = 1;
            boolean opened = QuestManager.reportRemote(p, "t395_a");
            boolean session = QuestManager.remoteSession(p, x);
            QuestManager.handleAction(p, QuestActionPacket.TURN_IN, "t395_a", -1);
            SelfTest.check("3.95.0 FB-1 a quest whose objectives are all done is reported from anywhere: the giver's talk opens from afar and [Report] works there "
                            + "(nothing opens before the objectives are done)",
                    took && earlyNo && opened && session && done(p, "t395_a"), took + " " + earlyNo + " " + opened + " " + session + " " + done(p, "t395_a"));

            List<String> remoteIds = new ArrayList<>();
            for (QuestView v : QuestManager.remoteViews(p, x)) remoteIds.add(v.id());
            QuestManager.handleAction(p, QuestActionPacket.ACCEPT, "t395_e", -1);
            boolean firstRefused = QuestManager.progressOf(p, "t395_e") == null;
            SelfTest.check("3.95.0 FB-1 from afar only follow-up requests are offered (a first request — no quest before it — is taken in person and refused from afar)",
                    remoteIds.contains("t395_b") && !remoteIds.contains("t395_e") && firstRefused, remoteIds + " first refused " + firstRefused);

            QuestManager.handleAction(p, QuestActionPacket.ACCEPT, "t395_b", -1);
            boolean readyAtOnce = allFilled(p, "t395_b");
            QuestManager.handleAction(p, QuestActionPacket.TURN_IN, "t395_b", -1);
            SelfTest.check("3.95.0 FB-1 a follow-up request taken from afar whose only step is talking to the giver is done at once (accept → story → report in one talk)",
                    readyAtOnce && done(p, "t395_b"), readyAtOnce + " " + done(p, "t395_b"));

            List<String[]> next = QuestManager.nextTalks(p, x);
            boolean nextY = false;
            for (String[] n : next) if (n[0].equals(y)) nextY = true;
            SelfTest.check("3.95.0 FB-1 the remote talk lists the other people who have a report or a follow-up request waiting ([talk from afar] to them)",
                    nextY && next.size() <= 4, next.size() + " " + (next.isEmpty() ? "" : next.get(0)[0]));

            QuestManager.handleAction(p, QuestActionPacket.ACCEPT, "t395_d", -1);
            boolean taken = QuestManager.progressOf(p, "t395_d") != null;
            boolean notByRemote = taken && !allFilled(p, "t395_d");
            boolean zClosed = !QuestManager.openRemote(p, z);
            QuestManager.onTalk(p, z);
            boolean inPerson = allFilled(p, "t395_d");
            SelfTest.check("3.95.0 FB-1 talking to someone else (not the giver or the one to report to) still means going to them: a remote talk doesn't fill it, they can't be "
                            + "called from afar, talking to them in person does",
                    taken && notByRemote && zClosed && inPerson, taken + " " + notByRemote + " " + zClosed + " " + inPerson);

            StorySystems.remoteTalk = "off";
            boolean offNo = !QuestManager.remoteOn() && !QuestManager.reportRemote(p, "t395_d");
            StorySystems.remoteTalk = "report";
            SelfTest.check("3.95.0 FB-1 remoteTalk \"off\" turns remote talks off (report in person as before)", offNo, offNo);

            JsonObject bad = JsonParser.parseString("{\"remoteTalk\":\"sometimes\"}").getAsJsonObject();
            SelfTest.check("3.95.0 FB-1 an unknown remoteTalk value falls back to \"report\"", "report".equals(StorySystems.normRemote(bad.get("remoteTalk").getAsString()))
                    && "off".equals(StorySystems.normRemote("OFF")), StorySystems.normRemote("sometimes"));
        } finally {
            StorySystems.remoteTalk = before;
            QuestManager.closeSession(p);
            QuestManager.reset(p);
            for (String id : made) QuestManager.loaded().quests.remove(id);
        }
    }

    // ------------------------------------------------------------------ 메모 40 · 25 · 28

    private static void hints(ServerLevel level) {
        FakePlayer p = fresh(level, "t395_hints");
        try {
            QuestDef s = quest("{\"id\":\"t395_s\",\"title\":\"t395 s\",\"giver\":\"t395_npc_x\",\"summary\":\"요약 글\","
                    + "\"objectives\":[{\"type\":\"STRUCTURE\",\"target\":\"#minecraft:village\"}]}");
            QuestDef w = quest("{\"id\":\"t395_w\",\"title\":\"t395 w\",\"giver\":\"t395_npc_x\",\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:wither\"}]}");
            QuestManager.progressOf(p).active.put(s.id, new int[s.objectives.size()]);
            QuestManager.progressOf(p).active.put(w.id, new int[w.objectives.size()]);
            String ws = "", ww = "";
            for (QuestHudPacket.Entry e : QuestManager.hudEntries(p)) {
                if (e.id().equals(s.id)) ws = e.where();
                if (e.id().equals(w.id)) ww = e.where();
            }
            boolean arena = com.rtshop.story.StoryArena.supports("minecraft:wither");
            SelfTest.check("3.95.0 memo 40 when the next step has no known place the quest HUD tells how to find it: a building → the Survey Compass, "
                            + "a story boss fought through the Memory Gate → the [Memory Gate · Boss fight] button",
                    QuestManager.HINT_COMPASS.equals(ws) && (arena ? QuestManager.HINT_ARENA.equals(ww) : ww.isEmpty()), ws + " · " + ww + " (gate " + arena + ")");

            String note = com.rtshop.story.BossNotes.forQuest(p, w);
            int notes = com.rtshop.story.BossNotes.all().size();
            boolean file = java.nio.file.Files.exists(com.rtshop.story.BossNotes.path());
            SelfTest.check("3.95.0 memo 25 boss quests carry boss notes (config/rtshop/boss_notes.json, kept apart from the story text so a rewrite keeps them; 31 bosses), "
                            + "in the player's story language",
                    file && notes >= 31 && note.contains("방패") && com.rtshop.story.BossNotes.forQuest(p, s).isEmpty(), notes + " · " + note);

            JsonObject back = s.toJson();
            SelfTest.check("3.95.0 memo 28 a quest can have a summary for the [Skip] card (saved with the quest; empty = the last thing said)",
                    "요약 글".equals(s.summary) && back.has("summary") && "요약 글".equals(back.get("summary").getAsString()) && w.summary.isEmpty() && !w.toJson().has("summary"),
                    back.get("summary"));
        } finally {
            QuestManager.reset(p);
            QuestManager.loaded().quests.remove("t395_s");
            QuestManager.loaded().quests.remove("t395_w");
        }
    }

    // ------------------------------------------------------------------ 귀환권 · 장비 값 · 강화 보석 (EC-2)

    private static int price(String shop, String item) {
        ShopData sd = ShopServer.shops().get(shop);
        if (sd == null) return -1;
        for (ShopData.Entry e : sd.entries) {
            ResourceLocation rl = ForgeRegistries.ITEMS.getKey(e.stack.getItem());
            if (rl != null && rl.toString().equals(item) && e.buyable) return e.price;
        }
        return -1;
    }

    private static void tickets() {
        int t = price("general", "rtshop:return_ticket"), tp = price("general", "rtshop:return_ticket_plus");
        SelfTest.check("3.95.0 FB-1 return tickets cost 1,000 G and the greater one 3,000 G (were 10,000 · 30,000; how they work and their waits are unchanged)",
                t == 1000 && tp == 3000, t + " " + tp);
    }

    private static void gear() {
        PricingConfig pc = PricingConfig.get();
        com.rtshop.rules.ItemPolicy.Config ip = com.rtshop.rules.ItemPolicy.get();
        SelfTest.check("3.95.0 EC-2 gear tiers are halved: iron 3,000 · diamond 15,000 · netherite 50,000, then ×1.55 a tier (pricing.json file version 12 moves every server once, "
                        + "saved numbers too)",
                PricingConfig.FILE_VERSION >= 12 && pc.gearTierIron == 3000 && pc.gearTierDiamond == 15000 && pc.gearTierNetherite == 50000
                        && GearValue.round(GearValue.weaponPrice(2, pc)) == 3000 && GearValue.round(GearValue.weaponPrice(3, pc)) == 15000
                        && GearValue.round(GearValue.weaponPrice(4, pc)) == 50000 && GearValue.round(GearValue.weaponPrice(5, pc)) == 77500,
                pc.gearTierIron + " " + pc.gearTierDiamond + " " + pc.gearTierNetherite + " · tier 5 " + GearValue.round(GearValue.weaponPrice(5, pc)));
        JsonObject saved = JsonParser.parseString("{\"gearTierIron\":8000,\"gearTierDiamond\":30000,\"gearTierNetherite\":100000}").getAsJsonObject();
        PricingConfig c = new PricingConfig();
        c.gearTierIron = 8000;
        c.gearTierDiamond = 30000;
        c.gearTierNetherite = 100000;
        int moved = PricingConfig.migrateGearHalf(saved, c);
        SelfTest.check("3.95.0 EC-2 the move to the new gear tiers overwrites saved numbers as well (the user asked that saved prices follow the new settings)",
                moved == 3 && c.gearTierIron == 3000 && c.gearTierDiamond == 15000 && c.gearTierNetherite == 50000 && saved.get("gearTierIron").getAsDouble() == 3000,
                moved + " " + saved);
        SelfTest.check("3.95.0 EC-2 the gear price raise for other gear is halved too: ×1 · ×1.5 · ×2.5 (was ×2 · ×3 · ×5; item_policy.json version 15 moves it once)",
                com.rtshop.rules.ItemPolicy.Config.VERSION >= 15 && ip.gearRaiseLow == 1 && ip.gearRaiseMid == 1.5 && ip.gearRaiseHigh == 2.5
                        && com.rtshop.rules.ItemPolicy.gearRaiseForTest(0, 2400) == 1 && com.rtshop.rules.ItemPolicy.gearRaiseForTest(0, 44402) == 2.5,
                ip.gearRaiseLow + " " + ip.gearRaiseMid + " " + ip.gearRaiseHigh);
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l != null && !l.perfPrices.isEmpty()) {
            int bad = 0;
            StringBuilder why = new StringBuilder();
            PricingConfig old = oldTiers();
            for (Map.Entry<String, Integer> e : l.perfPrices.entrySet()) {
                ShopLoader.Price p = l.prices.get(e.getKey());
                if (p == null) continue;
                GearValue.Value now = GearValue.of(p.stack, pc), was = GearValue.of(p.stack, old);
                if (now == null || was == null) continue;
                if (now.price > was.price * 0.5 + Math.max(60, was.price * 0.006)) {
                    if (bad++ < 5) why.append(e.getKey()).append(' ').append(was.price).append("→").append(now.price).append("; ");
                }
            }
            SelfTest.check("3.95.0 EC-2 every performance-priced weapon, armour piece and bow costs about half of what it did", bad == 0, l.perfPrices.size() + " · " + why);
        }
    }

    private static void gems() {
        ShopUnlocks.Config cfg = ShopUnlocks.config();
        boolean free = true;
        for (String id : new String[]{"miningmaster:fire_ruby", "spelunkery:cinnabar", "spelunkery:rough_diamond"}) {
            free &= ShopUnlocks.matches(cfg.stackExclude, id, "enhance");
        }
        SelfTest.check("3.95.0 EC-2 enhance gems and Spelunkery enhance materials are sold from the start (no 64-delivery first; shop_unlocks.json file version 3)",
                ShopUnlocks.FILE_VERSION >= 3 && free && ShopUnlocks.ENHANCE_FREE.contains("miningmaster:*"), cfg.stackExclude);
        Item ruby = ForgeRegistries.ITEMS.getValue(new ResourceLocation("miningmaster:fire_ruby"));
        if (ruby == null || ruby == net.minecraft.world.item.Items.AIR) {
            SelfTest.info("3.95.0 EC-2 Mining Master is not in this pack — the gem prices are checked in the full pack");
            return;
        }
        int common = price("blacksmith", "miningmaster:ice_sapphire"), fine = price("blacksmith", "miningmaster:fire_ruby");
        SelfTest.check("3.95.0 EC-2 the equipment merchant sells the gems: common 1,200 · fine 2,000 · nether 3,500 · rare 6,000 G",
                common == 1200 && fine == 2000, common + " " + fine);
    }

    // ------------------------------------------------------------------ EC-2 저장한 가격 되돌리기

    private static void resetPrices() {
        JsonObject fresh = JsonParser.parseString("{\"title\":\"T\",\"items\":[{\"item\":\"minecraft:bread\",\"price\":10}],"
                + "\"auto\":[{\"match\":{\"mods\":[\"minecraft\"],\"tags\":[\"minecraft:planks\"]},\"formula\":\"fixed\",\"price\":5}]}").getAsJsonObject();
        JsonObject old = JsonParser.parseString("{\"title\":\"My Shop\",\"items\":[{\"item\":\"minecraft:bread\",\"price\":999},"
                + "{\"item\":\"minecraft:oak_planks\",\"price\":77,\"exact\":true},{\"item\":\"minecraft:diamond\",\"price\":12345,\"category\":\"mine\"}],"
                + "\"categories\":[{\"id\":\"mine\",\"name\":\"Mine\"}],\"exclude\":[\"minecraft:stick\"]}").getAsJsonObject();
        int[] n = new int[3];
        JsonObject out = ShopLoader.mergeForTest("t395", old, fresh, n);
        String s = out.toString();
        boolean bread = s.contains("\"minecraft:bread\",\"price\":10") && !s.contains("999");
        boolean planks = !s.contains("oak_planks");
        boolean diamond = s.contains("12345") && s.contains("\"id\":\"mine\"");
        boolean kept = "My Shop".equals(out.get("title").getAsString()) && s.contains("minecraft:stick");
        SelfTest.check("3.95.0 EC-2 saved prices are reset to the new settings: a default item gets the new default, an item the shop lists by itself goes back to its "
                        + "automatic price, items the owner added, removed items and the shop's name stay",
                bread && planks && diamond && kept && n[0] == 1 && n[1] == 1 && n[2] == 1, java.util.Arrays.toString(n) + " " + s);
        JsonObject same = ShopLoader.mergeForTest("t395", fresh, fresh, n = new int[3]);
        SelfTest.check("3.95.0 EC-2 a shop file that already matches the defaults is not rewritten", same.equals(fresh) && n[0] + n[1] + n[2] == 0, java.util.Arrays.toString(n));
        boolean marked = false;
        try {
            java.nio.file.Path list = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("added_shops.txt");
            marked = java.nio.file.Files.readAllLines(list, StandardCharsets.UTF_8).contains(ShopLoader.PRICE_RESET_MARK);
        } catch (Exception ignored) {
        }
        SelfTest.check("3.95.0 EC-2 the reset runs once per server (marked in added_shops.txt; /rtshop prices reset runs it again)", marked, ShopLoader.PRICE_RESET_MARK);
        try {
            Map<String, JsonObject> fd = ShopLoader.freshDefaultsForTest();
            JsonObject gen = fd.get("general");
            String g = gen == null ? "" : gen.toString();
            SelfTest.check("3.95.0 EC-2 the comparison uses what a new server would install (base shops with every added part; return tickets at their new prices)",
                    fd.containsKey("blacksmith") && g.contains("rtshop:return_ticket") && g.contains("\"price\":1000"), fd.keySet());
        } catch (Exception e) {
            SelfTest.check("3.95.0 EC-2 the comparison uses what a new server would install", false, e.toString());
        }
    }
}
