package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rtshop.quest.LoanGear;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.shop.TravelMerchant;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 3.99.1 자체 점검 — 이동 상인의 값 = 마을 값 + 20% (12-08 사용자 요청, 그 전 + 30%).
 * 기본값 · 설정 판 2 로 올릴 때 옛 기본값 30 그대로인 파일만 20 으로 (운영자가 바꾼 값은 그대로). 상점의 실제 값은 Test396 이 지금 설정으로 확인한다.
 */
final class Test3991 {
    private Test3991() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.99.1 (12-08: the traveling merchant sells at the town price + 20% · loaned gear is chosen from several pieces)");
        Test389.step("3.99.1 traveling merchant markup", Test3991::markup);
        Test389.step("3.99.1 loan candidates", Test3991::candidates);
        Test389.step("3.99.1 loan choice", () -> choice(level));
    }

    // ------------------------------------------------------------------ 대여 장비 고르기 (12-08 07:30 요청 · 고른 것: 시안 가 · 직업마다 둘 · 마을에서 바꾸기)

    private static void candidates() {
        StringBuilder bad = new StringBuilder();
        boolean pack = ModList.get().isLoaded("wom") && ModList.get().isLoaded("arsenal") && ModList.get().isLoaded("irons_spellbooks") && ModList.get().isLoaded("archers")
                && ModList.get().isLoaded("paladins") && ModList.get().isLoaded("rogues") && ModList.get().isLoaded("wizards") && ModList.get().isLoaded("miningmaster");
        int total = 0;
        for (String qid : LoanGear.config().quests.keySet()) {
            List<LoanGear.Choice> cs = LoanGear.candidates(qid, "archer");
            total += cs.size();
            long recs = cs.stream().filter(c -> c.rec).count();
            boolean archerFirst = !cs.isEmpty() && "archer".equals(cs.get(0).job) && cs.get(0).rec;
            long distinct = cs.stream().map(c -> c.id).distinct().count();
            if (cs.size() < 2 || recs != 1 || !archerFirst || distinct != cs.size()) bad.append(qid).append(' ').append(cs.size()).append('/').append(recs).append("; ");
            if (pack && cs.size() != 10) bad.append(qid).append(" has ").append(cs.size()).append(" (want 10); ");
            for (String j : LoanGear.JOBS) if (pack && cs.stream().filter(c -> c.job.equals(j)).count() != 2) bad.append(qid).append(' ').append(j).append("; ");
        }
        SelfTest.check("3.99.1 every loan quest offers several pieces to choose (two per job in the modpack — 10), my job's row first with exactly one recommended (what you get if you don't choose), no piece twice",
                bad.length() == 0, total + " candidates · " + bad);
    }

    private static int loans(FakePlayer p, String qid) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (LoanGear.is(s) && qid.equals(LoanGear.questOf(s))) n++;
        }
        return n;
    }

    private static void choice(ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t3991_loan");
        String qid = "story_1_21";
        QuestDef q = QuestManager.loaded().quests.get(qid);
        if (q == null) return;
        LoanGear.allowFakeForTest(true);
        try {
            LoanGear.clearForTest(p);
            p.getInventory().clearContent();
            QuestManager.setCompletedForTest(p, qid, false);
            QuestManager.progressOf(p).active.put(qid, new int[Math.max(1, q.objectives.size())]);
            List<LoanGear.Choice> cs = LoanGear.candidates(qid, LoanGear.job(p));
            LoanGear.questStarted(p, q);
            String def = LoanGear.currentId(p, qid);
            JsonObject view = LoanGear.lastViewForTest;
            int shown = 0;
            if (view != null) for (JsonElement r : view.getAsJsonArray("rows")) shown += r.getAsJsonObject().getAsJsonArray("items").size();
            String other = cs.stream().map(c -> c.id).filter(id -> !id.equals(def)).findFirst().orElse("");
            String r1 = LoanGear.choose(p, qid, other);
            String now1 = LoanGear.currentId(p, qid);
            int n1 = loans(p, qid);
            boolean seenDef = LoanGear.seen(p).contains(def);
            SelfTest.check("3.99.1 taking the quest lends the recommended piece and opens the choice shelf (all candidates); choosing another swaps it in place — one loan, the first noted as borrowed before",
                    !def.isEmpty() && view != null && "start".equals(view.get("mode").getAsString()) && shown == cs.size() && "ok".equals(r1) && other.equals(now1) && n1 == 1 && seenDef,
                    "default " + def + " · shown " + shown + "/" + cs.size() + " · " + r1 + " → " + now1 + " · loans " + n1 + " · seen " + seenDef);
            String r2 = LoanGear.choose(p, qid, def);
            LoanGear.townForTest = false;
            String r3 = LoanGear.change(p, qid);
            LoanGear.townForTest = true;
            String r4 = LoanGear.change(p, qid);
            String mode = LoanGear.lastViewForTest == null ? "-" : LoanGear.lastViewForTest.get("mode").getAsString();
            String r5 = LoanGear.choose(p, qid, "minecraft:stick");
            String r6 = LoanGear.choose(p, qid, now1);
            String third = cs.stream().map(c -> c.id).filter(id -> !id.equals(def) && !id.equals(other)).findFirst().orElse(def);
            String r7 = LoanGear.choose(p, qid, third);
            SelfTest.check("3.99.1 after the first choice the gear changes only in town ([Change loaned gear] from whoever gave the quest — never mid-fight outside), "
                            + "and only to a candidate that isn't the current one",
                    "not_now".equals(r2) && "not_now".equals(r3) && "ok".equals(r4) && "town".equals(mode) && "not_candidate".equals(r5) && "same".equals(r6) && "ok".equals(r7)
                            && third.equals(LoanGear.currentId(p, qid)) && loans(p, qid) == 1,
                    r2 + " · " + r3 + " · " + r4 + "(" + mode + ") · " + r5 + " · " + r6 + " · " + r7 + " → " + LoanGear.currentId(p, qid));
            // 다시 접속했는데 장비가 없으면 고른 것으로 다시 빌려준다
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (LoanGear.is(p.getInventory().getItem(i))) p.getInventory().setItem(i, ItemStack.EMPTY);
            int again = LoanGear.login(p);
            String afterLogin = LoanGear.currentId(p, qid);
            LoanGear.questEnded(p, qid, false);
            SelfTest.check("3.99.1 a missing loan is lent again as the piece you chose (login), and giving up the quest takes it back and forgets the choice",
                    again == 1 && third.equals(afterLogin) && loans(p, qid) == 0 && LoanGear.currentId(p, qid).isEmpty() && LoanGear.changeQuestFor(p, q.giver) == null,
                    "relent " + again + " " + afterLogin + " · after giving up " + loans(p, qid));
            QuestManager.progressOf(p).active.put(qid, new int[Math.max(1, q.objectives.size())]);
            LoanGear.questStarted(p, q);
            SelfTest.check("3.99.1 the quest giver's dialogue offers [Change loaned gear] for an active loan quest (only that giver)",
                    qid.equals(LoanGear.changeQuestFor(p, q.giver)) && LoanGear.changeQuestFor(p, "shop_farmer") == null, q.giver);
        } finally {
            LoanGear.townForTest = null;
            LoanGear.allowFakeForTest(false);
            QuestManager.progressOf(p).active.remove(qid);
            LoanGear.clearForTest(p);
            p.getInventory().clearContent();
        }
    }

    private static void markup() throws Exception {
        int def = new TravelMerchant.Config().markupPct;
        Path f = TravelMerchant.file();
        String before = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : null;
        int fromOld = -1, fromCustom = -1;
        String disk = "";
        try {
            Files.createDirectories(f.getParent());
            Files.writeString(f, "{\"version\": 1, \"markupPct\": 30}", StandardCharsets.UTF_8);
            TravelMerchant.reload();
            fromOld = TravelMerchant.config().markupPct;
            disk = Files.readString(f, StandardCharsets.UTF_8);
            Files.writeString(f, "{\"version\": 1, \"markupPct\": 45}", StandardCharsets.UTF_8);
            TravelMerchant.reload();
            fromCustom = TravelMerchant.config().markupPct;
        } finally {
            if (before != null) Files.writeString(f, before, StandardCharsets.UTF_8);
            else Files.deleteIfExists(f);
            TravelMerchant.reload();
        }
        SelfTest.check("3.99.1 the traveling merchant's markup is 20% by default; a server's settings still at the old default 30% move to 20% (written back as version 2), an operator's own value stays",
                def == 20 && TravelMerchant.VERSION == 2 && fromOld == 20 && disk.contains("\"version\": 2") && disk.contains("\"markupPct\": 20") && fromCustom == 45
                        && TravelMerchant.config().markupPct == 20,
                "default " + def + " · old 30 → " + fromOld + " · custom 45 → " + fromCustom + " · now " + TravelMerchant.config().markupPct);
    }
}
