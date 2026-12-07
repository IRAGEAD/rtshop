package com.rtshop.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.economy.Economy;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.Commissions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 3.99.0 자체 점검 — 1~3장 장비 의뢰 묶음 (EC-4 「이어서 1~3장 묶음」, docs/plan_gear_1207.md 2-2):
 * 다섯 묶음의 차례 · 1~3장 의뢰 사슬(앞 의뢰 + 그 보스로 가는 이야기 걸음) · 모드팩의 장비 · 재료 · 직업마다 하나씩 · 내력 · 옛 판(1) 설정을 올릴 때 묶음을 붙이고 장 차례대로 ·
 * 1장 묶음으로 의뢰 → 고르기 → 다시 의뢰 (바닐라 네더라이트 장비라 모드가 없어도 돈다).
 */
final class Test399 {
    private Test399() {
    }

    static final List<String> CH1 = List.of("commission_ch1_1", "commission_ch1_2", "commission_ch1_3");
    static final List<String> CH2 = List.of("commission_ch2_1", "commission_ch2_2", "commission_ch2_3", "commission_ch2_4", "commission_ch2_5");
    static final List<String> CH3 = List.of("commission_ch3_1", "commission_ch3_2", "commission_ch3_3", "commission_ch3_4", "commission_ch3_5", "commission_ch3_6");
    static final Map<String, String> AFTER = Map.ofEntries(Map.entry("commission_ch1_1", "story_1_20"), Map.entry("commission_ch1_2", "story_1_33"),
            Map.entry("commission_ch1_3", "story_1_38"), Map.entry("commission_ch2_1", "story_2_06a"), Map.entry("commission_ch2_2", "story_2_09a"),
            Map.entry("commission_ch2_3", "story_2_11"), Map.entry("commission_ch2_4", "story_2_12"), Map.entry("commission_ch2_5", "story_2_18a"),
            Map.entry("commission_ch3_1", "story_3_07"), Map.entry("commission_ch3_2", "story_2_24c"), Map.entry("commission_ch3_3", "story_3_17"),
            Map.entry("commission_ch3_4", "story_2_24j"), Map.entry("commission_ch3_5", "story_3_30"), Map.entry("commission_ch3_6", "story_3_33a"));
    static final String HELMET = "minecraft:netherite_helmet", CHEST = "minecraft:netherite_chestplate";

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.99.0 (12-08: gear commissions for chapters 1-3 — First Netherite · Wrought Iron and Ruby · Iron of the Frozen Sea)");
        FakePlayer p = Test398.fresh(level, "t399_commission");
        try {
            Test389.step("3.99.0 bundles", Test399::bundles);
            Test389.step("3.99.0 upgrade", Test399::upgrade);
            Test389.step("3.99.0 chapter 1 flow", () -> flow(p));
            Test389.step("3.99.0 shop stack", Test399::shopStack);
        } finally {
            Test398.reset(p);
            for (String q : List.of("story_1_01", "story_1_20")) {
                QuestManager.setCompletedForTest(p, q, false);
                QuestManager.progressOf(p).active.remove(q);
            }
            for (String q : CH1) {
                QuestManager.setCompletedForTest(p, q, false);
                QuestManager.progressOf(p).active.remove(q);
            }
            p.getInventory().clearContent();
            Economy.setWallet(p, 0);
        }
    }

    // ------------------------------------------------------------------ 묶음

    private static void bundles() {
        Commissions.Config d = Commissions.defaults();
        List<String> ids = new ArrayList<>();
        StringBuilder bad = new StringBuilder();
        int chapter = 0;
        for (Commissions.Bundle b : d.bundles) {
            ids.add(b.id);
            if (b.chapter <= chapter) bad.append(b.id).append(" out of chapter order; ");
            chapter = b.chapter;
        }
        Map<String, List<String>> chains = Map.of("ch1", CH1, "ch2", CH2, "ch3", CH3);
        Map<String, String> opens = Map.of("ch1", "story_1_01", "ch2", "story_2_01", "ch3", "story_3_01");
        int orders = 0;
        for (String bid : List.of("ch1", "ch2", "ch3")) {
            Commissions.Bundle b = null;
            for (Commissions.Bundle x : d.bundles) if (x.id.equals(bid)) b = x;
            if (b == null) {
                bad.append(bid).append(" missing; ");
                continue;
            }
            if (!b.opens.equals(List.of(opens.get(bid)))) bad.append(bid).append(" opens ").append(b.opens).append("; ");
            List<String> want = chains.get(bid), got = new ArrayList<>();
            for (Commissions.Order o : b.orders) got.add(o.quest);
            if (!got.equals(want)) bad.append(bid).append(" orders ").append(got).append("; ");
            String prev = null;
            for (String qid : want) {
                QuestDef q = QuestManager.loaded().quests.get(qid);
                List<String> req = new ArrayList<>();
                if (prev != null) req.add(prev);
                req.add(AFTER.get(qid));
                if (q == null) bad.append(qid).append(" missing; ");
                else {
                    orders++;
                    if (!Commissions.NPC.equals(q.giver) || !q.requires.equals(req) || q.objectives.isEmpty()) bad.append(qid).append(" ").append(q.giver).append(" ").append(q.requires).append("; ");
                    if (!QuestManager.loaded().quests.containsKey(AFTER.get(qid))) bad.append(qid).append(" after a missing quest; ");
                }
                prev = qid;
            }
            List<String> all = new ArrayList<>();
            for (Commissions.Group g : b.groups) all.addAll(g.items);
            if (!b.lore.keySet().containsAll(all) || !all.containsAll(b.lore.keySet())) bad.append(bid).append(" lore does not match its items; ");
        }
        SelfTest.check("3.99.0 EC-4 five bundles come in chapter order (1장 · 2장 · 3장 · 4장 · 종장, config version 2); chapters 1-3 open with their first story quest and have chains of 3 · 5 · 6 orders from Bram, "
                        + "each after the previous order and the story step that leads to its boss, and every item has Bram's line",
                ids.equals(List.of("ch1", "ch2", "ch3", "ch4", "ch5")) && d.version == 2 && orders == 14 && bad.length() == 0, ids + " v" + d.version + " · " + orders + " orders · " + bad);
        if (ModList.get().isLoaded("wom") && ModList.get().isLoaded("arsenal") && ModList.get().isLoaded("irons_spellbooks") && ModList.get().isLoaded("epicfight")) {
            StringBuilder miss = new StringBuilder(), jobs = new StringBuilder();
            for (String bid : List.of("ch1", "ch2", "ch3")) {
                Commissions.Bundle b = Commissions.bundle(bid);
                if (b == null) continue;
                for (Commissions.Group g : b.groups) for (String id : g.items) if (Test398.item(id) == null) miss.append(id).append(' ');
                for (Commissions.Mat m : b.again) {
                    if (!QuestDef.modOk(m.mod)) continue;
                    for (String part : m.item.split(",")) if (Test398.item(part) == null) miss.append(part).append(' ');
                }
                for (String qid : chains.get(bid)) {
                    QuestDef q = QuestManager.loaded().quests.get(qid);
                    if (q == null) continue;
                    for (QuestDef.Objective ob : q.objectives) if (ob.type == QuestDef.Type.DELIVER && Test398.item(ob.target) == null) miss.append(ob.target).append(' ');
                }
                for (String job : List.of("swordsman", "warrior", "tank", "archer", "mage")) {
                    if ("mage".equals(job) && "ch3".equals(bid)) continue;   // 3장은 마법검만 (지팡이 없음)
                    boolean any = false;
                    for (String id : b.items()) any |= Commissions.recommended(job, new ItemStack(Test398.item(id)));
                    if (!any) jobs.append(bid).append('/').append(job).append(' ');
                }
            }
            SelfTest.check("3.99.0 EC-4 in the modpack every chapter 1-3 item, order material and 'order again' material exists, and each bundle has gear for every combat job (3장: no staff)",
                    miss.length() == 0 && jobs.length() == 0, "missing " + miss + " · no fit " + jobs);
        }
    }

    // ------------------------------------------------------------------ 옛 판 설정 올리기

    private static void upgrade() throws Exception {
        Path f = Commissions.file();
        String before = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
        try {
            JsonObject v1 = new JsonObject();
            v1.addProperty("version", 1);
            v1.addProperty("feePct", 20);
            JsonArray arr = new JsonArray();
            JsonObject old4 = new JsonObject();
            old4.addProperty("id", "ch4");
            old4.addProperty("chapter", 4);
            arr.add(old4);
            JsonObject mine = new JsonObject();
            mine.addProperty("id", "t399_mine");
            mine.addProperty("chapter", 9);
            arr.add(mine);
            v1.add("bundles", arr);
            Files.createDirectories(f.getParent());
            Files.writeString(f, v1.toString(), StandardCharsets.UTF_8);
            Commissions.reload();
            Commissions.Config c = Commissions.config();
            List<String> ids = new ArrayList<>();
            for (Commissions.Bundle b : c.bundles) ids.add(b.id);
            Commissions.Bundle b4 = Commissions.bundle("ch4");
            String disk = Files.readString(f, StandardCharsets.UTF_8);
            SelfTest.check("3.99.0 EC-4 a server's version-1 commissions.json gets the new bundles on update: same ids take the new defaults, an operator's own bundle stays, all in chapter order",
                    c.version == 2 && ids.equals(List.of("ch1", "ch2", "ch3", "ch4", "ch5", "t399_mine")) && b4 != null && !b4.groups.isEmpty() && disk.contains("\"version\": 2"),
                    "v" + c.version + " " + ids);
        } finally {
            if (before != null) Files.writeString(f, before, StandardCharsets.UTF_8);
            else Files.deleteIfExists(f);
            Commissions.reload();
        }
    }

    // ------------------------------------------------------------------ 상점이 파는 모습 그대로

    private static void shopStack() {
        ItemStack helm = Commissions.stackFor(net.minecraft.world.item.Items.NETHERITE_HELMET);
        boolean plain = helm.is(net.minecraft.world.item.Items.NETHERITE_HELMET) && helm.getCount() == 1;
        String detail = "helmet " + plain;
        boolean spell = true;
        Item gale = Test398.item("irons_spellbooks:twilight_gale");
        if (gale != null && Commissions.shopEntry(gale) != null) {
            ItemStack g = Commissions.stackFor(gale);
            long price = Commissions.shopPrice(gale);
            long fee = Commissions.fee("irons_spellbooks:twilight_gale");
            spell = g.hasTag() && g.getTag().toString().contains("spell_container") && g.getCount() == 1
                    && fee == (long) Math.ceil(price * Commissions.config().feePct / 100.0 - 1.0e-9);
            detail += " · gale " + price + " → fee " + fee + " · " + (g.hasTag() ? g.getTag().toString().substring(0, Math.min(120, g.getTag().toString().length())) : "no tag");
        }
        SelfTest.check("3.99.0 EC-4 commission (and loaned) gear is the very stack the shop sells — a spellblade keeps its imbued spell — and its fee is 20% of that shop price",
                plain && spell, detail);
    }

    // ------------------------------------------------------------------ 1장 묶음으로 한 바퀴

    private static void flow(FakePlayer p) {
        Commissions.Bundle b = Commissions.bundle("ch1");
        boolean has = b != null && b.items().contains(HELMET) && b.items().contains(CHEST);
        QuestManager.setCompletedForTest(p, "story_1_01", true);
        QuestManager.setCompletedForTest(p, "story_1_20", true);
        Commissions.showShelf(p, null);
        JsonObject v = Test398.bundleOf(Commissions.lastViewForTest, "ch1");
        String st = v == null || v.getAsJsonArray("chain").size() == 0 ? "?" : v.getAsJsonArray("chain").get(0).getAsJsonObject().get("state").getAsString();
        QuestDef q1 = QuestManager.loaded().quests.get(CH1.get(0));
        int[] pg = new int[q1.objectives.size()];
        for (int i = 0; i < q1.objectives.size(); i++) {
            QuestDef.Objective ob = q1.objectives.get(i);
            if (ob.type == QuestDef.Type.DELIVER) Test398.give(p, ob.target, ob.count);
            else pg[i] = ob.count;
        }
        QuestManager.progressOf(p).active.put(q1.id, pg);
        boolean turned = QuestManager.turnIn(p, q1.id, Commissions.NPC, -1);
        long fee = Commissions.fee(HELMET);
        Economy.setWallet(p, fee + 10);
        String r1 = Commissions.pick(p, "ch1", HELMET);
        for (String q : CH1) QuestManager.setCompletedForTest(p, q, true);
        long fee2 = Commissions.fee(CHEST);
        Economy.setWallet(p, fee2 + 10);
        for (Commissions.Mat m : b.again) if (QuestDef.modOk(m.mod)) Test398.give(p, m.item, m.count);
        String r2 = Commissions.again(p, "ch1", CHEST);
        SelfTest.check("3.99.0 EC-4 chapter 1 round trip: the wither order shows as next after story_1_20, handing in a nether star + 6 diamonds gives a pick, "
                        + "the netherite helmet costs its 20% fee, and after the chain 'order again' (any chapter 1 boss material + 8 diamonds) gives the chestplate",
                has && "next".equals(st) && turned && Commissions.picks(p, "ch1") == 0 && "ok".equals(r1) && "ok".equals(r2) && Economy.wallet(p) == 10
                        && Commissions.got(p, "ch1").containsAll(List.of(HELMET, CHEST)) && QuestManager.countItems(p, "minecraft:diamond") == 0,
                "items " + has + " · " + st + " · turned " + turned + " · " + r1 + " (fee " + fee + ") · " + r2 + " (fee " + fee2 + ") · wallet " + Economy.wallet(p)
                        + " · diamonds left " + QuestManager.countItems(p, "minecraft:diamond"));
    }
}
