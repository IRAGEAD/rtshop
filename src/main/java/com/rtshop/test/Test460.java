package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.CompanionEntity;
import com.rtshop.story.Companions;
import com.rtshop.story.StoryText;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 4.6.0 자체 점검 — 5단계 이야기 · 2장 「녹슨 맹세」 를 주인공 중심으로 다시 씀 (사용자 12-10 「추천대로」, docs/story_s5_ch2_plan.md).
 * 이야기 자료 (합친 14 · 39 퀘스트 · 줄기 번호 · 요약 · 선택 둘 · 영어판 · 받는 사람), 진행도 옮기기 (story_v14), 고른 것이 돌아오는 대화,
 * 둘을 함께 데려가는 호위 (companion.with · "a|b" 자리), 물속에서 숨 쉬는 동행. 화면 쪽 (심연의 가락) 은 ClientSelfTest2.
 */
final class Test460 {
    private Test460() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.6.0 (12-10: story stage 5 — chapter 2 rewritten around the hero: Nico · Lea · the blizzard rescue · two choices · the Elder's hand)");
        data();
        FakePlayer p = fresh(level, "t460_hero");
        try {
            migration(p);
            talks(p);
            partner(level, p);
        } finally {
            QuestManager.reset(p);
            p.getInventory().clearContent();
        }
    }

    private static FakePlayer fresh(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(("rtshop:" + name).getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, name));
        p.getInventory().clearContent();
        QuestManager.reset(p);
        return p;
    }

    // ------------------------------------------------------------------ 이야기 자료

    private static void data() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        List<String> still = new ArrayList<>();
        for (String id : QuestManager.S6_MERGED) if (qs.containsKey(id)) still.add(id);
        List<QuestDef> ch2 = new ArrayList<>();
        for (QuestDef q : qs.values()) if (q.id.startsWith("story_2_")) ch2.add(q);
        ch2.sort(java.util.Comparator.comparingInt(q -> q.order));
        Pattern num = Pattern.compile("^2장 녹슨 맹세 \\((\\d+)/(\\d+)\\)$");
        List<String> bad = new ArrayList<>();
        long gold = 0;
        int noSummary = 0;
        for (int i = 0; i < ch2.size(); i++) {
            QuestDef q = ch2.get(i);
            Matcher m = num.matcher(q.chain == null ? "" : q.chain);
            if (!m.matches() || Integer.parseInt(m.group(1)) != i + 1 || Integer.parseInt(m.group(2)) != 39) bad.add(q.id + " chain '" + q.chain + "'");
            if (i > 0 && !q.requires.contains(ch2.get(i - 1).id)) bad.add(q.id + " requires " + q.requires);
            for (String r : q.requires) if (!qs.containsKey(r)) bad.add(q.id + "→" + r);
            if (q.summary == null || q.summary.isBlank()) noSummary++;
            gold += q.rewardGold;
        }
        QuestDef first3 = qs.get("story_3_01");
        SelfTest.check("4.6.0 chapter 2 is rewritten in place: the 14 merged quests are gone (their goals live on in the quests they joined), 39 quests in one line "
                        + "numbered 1..39, every quest has a summary for the skip card, the chapter's gold is unchanged (163,900 G) and chapter 3 still follows its last quest",
                still.isEmpty() && ch2.size() == 39 && bad.isEmpty() && noSummary == 0 && gold == 163_900 && first3 != null && first3.requires.contains("story_2_26"),
                "left " + still + " · " + ch2.size() + " quests · " + (bad.size() > 4 ? bad.subList(0, 4) : bad) + " · no summary " + noSummary + " · gold " + gold);

        // 돌아가 말만 듣던 걸음은 그 자리의 끝 장면으로 (받는 사람의 대화 목표 — 멀리서도 열림)
        String[][] turnIns = {{"story_2_03", "shop_blacksmith"}, {"story_2_06a", "shop_blacksmith"}, {"story_2_06b", "shop_blacksmith"}, {"story_2_12", "quest_order_archivist"},
                {"story_2_14", "quest_order_captain"}, {"story_2_16", "quest_order_archivist"}, {"story_2_18b", "quest_order_elder"}, {"story_2_24c", "shop_blacksmith"},
                {"story_2_24g", "quest_order_captain"}, {"story_2_24k", "quest_order_archivist"}};
        List<String> listenAtEnd = List.of("story_2_03", "story_2_06a", "story_2_06b", "story_2_18b", "story_2_24c");   // 옛 「돌아가서 듣기」 가 끝 장면이 된 곳
        StringBuilder ti = new StringBuilder();
        boolean turnOk = true;
        for (String[] t : turnIns) {
            QuestDef q = qs.get(t[0]);
            boolean ok = q != null && t[1].equals(q.turnInNpc());
            if (ok && listenAtEnd.contains(t[0])) {
                QuestDef.Objective last = q.objectives.get(q.objectives.size() - 1);   // 받는 사람과의 대화가 마지막 목표 (멀리서도 열린다)
                ok = last.type == QuestDef.Type.TALK && last.target.equals(t[1]);
            }
            turnOk &= ok;
            if (!ok) ti.append(t[0]).append(' ');
        }
        SelfTest.check("4.6.0 walking back only to listen is gone: Bram reads the armour, mends Helvar's sword, closes the ledger and explains the cave as the ends of "
                + "those quests (a talk with the one you report to, which opens from anywhere), and the Elder hears of Ashlord as its last scene", turnOk, ti);

        // 선택 둘 (6막 애쉬로드 뒤 · 9막 말쿠트의 청) + 그대로인 카엘의 선택
        QuestDef ash = qs.get("story_2_18b"), plea = qs.get("story_2_24k"), kael = qs.get("story_2_22");
        boolean choices = ash != null && ash.choices.size() == 2 && ash.choices.get(0).flags.contains("ch2_banner_laid") && ash.choices.get(1).flags.contains("ch2_apples_left")
                && plea != null && plea.choices.size() == 3 && plea.choices.get(0).flags.contains("ch2_plea_name") && plea.choices.get(1).flags.contains("ch2_plea_nico")
                && plea.choices.get(2).flags.contains("ch2_plea_none") && kael != null && kael.choices.size() == 2;
        SelfTest.check("4.6.0 two new choices: after putting Ashlord to rest (lay the banner over it / fill the basket by the window), and the hero's own line on "
                        + "Malkuth's wall (where my name came from / that Nico is never forgotten / ask for nothing); Kael's choice is as it was",
                choices, (ash == null ? "-" : ash.choices.size()) + "/" + (plea == null ? "-" : plea.choices.size()) + "/" + (kael == null ? "-" : kael.choices.size()));

        // 눈보라 속의 대장: 호위 둘 (로란 + 니코), 은신처가 없으면 이글루 · 심연의 기억 장면 끝의 가락
        QuestDef snow = qs.get("story_2_14"), abyss = qs.get("story_2_06");
        JsonObject comp = snow == null ? null : snow.companion;
        boolean rescue = comp != null && comp.has("with") && "nico".equals(comp.getAsJsonObject("with").get("npc").getAsString())
                && comp.get("at").getAsString().contains("|minecraft:igloo") && comp.get("after").getAsString().contains("|")
                && !snow.objectives.isEmpty() && snow.objectives.get(snow.objectives.size() - 1).type == QuestDef.Type.ESCORT;
        JsonObject then = abyss == null || abyss.sceneDone == null || !abyss.sceneDone.has("then") ? null : abyss.sceneDone.getAsJsonObject("then");
        boolean tune = then != null && "window".equals(then.get("tune").getAsString()) && "vision".equals(abyss.sceneDone.get("kind").getAsString());
        SelfTest.check("4.6.0 'The Captain in the Blizzard' is a rescue: follow the footprints, light a fire, then lead Roran and Nico out together (an igloo stands in "
                        + "for the hideout when Bosses'Rise is missing); the Abyss's memory is two scenes and the second ends on the window figure's tune",
                rescue && tune, rescue + "/" + tune);

        // 영어판: 2장의 모든 글 (대사 · 장면 · 대답 · 동행의 말 · 요약)
        List<String> missing = new ArrayList<>();
        for (QuestDef q : ch2) englishOf(q.toJson(), q.id, missing);
        SelfTest.check("4.6.0 the English story table covers every line of the rewritten chapter 2 (lines, scenes, replies, companions, choices and summaries)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));
    }

    /** 한국어가 섞인 모든 글이 영어 표에 있는가. */
    static void englishOf(JsonElement e, String where, List<String> missing) {
        if (e == null) return;
        if (e.isJsonObject()) {
            for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
                String k = en.getKey();
                if (k.startsWith("_") || k.equals("id") || k.equals("requires") || k.equals("flags") || k.equals("giver") || k.equals("turnIn")
                        || k.equals("target") || k.equals("item") || k.equals("npc") || k.equals("at") || k.equals("after") || k.equals("use") || k.equals("tune")) continue;
                englishOf(en.getValue(), where, missing);
            }
        } else if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) englishOf(x, where, missing);
        } else if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            boolean hangul = false;
            for (int i = 0; i < s.length() && !hangul; i++) hangul = s.charAt(i) >= 0xAC00 && s.charAt(i) <= 0xD7A3;
            if (hangul && !StoryText.hasEnglish(s)) missing.add(where + ": " + (s.length() > 30 ? s.substring(0, 30) + "…" : s));
        }
    }

    // ------------------------------------------------------------------ 진행도 옮기기 (story_v14)

    private static int countOf(FakePlayer p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    private static void migration(FakePlayer p) {
        // 가: 헬바르의 투기장을 하던 중 — 옛 2_06h1 (검을 붙이는 브람) 을 끝내고 2_06a 를 하던 사람, 합쳐진 2_06h2 도 받아 둠
        QuestManager.reset(p);
        p.getInventory().clearContent();
        QuestData.Progress pr = QuestManager.progressOf(p);
        for (String id : List.of("story_2_01", "story_2_02", "story_2_03", "story_2_04", "story_2_05", "story_2_06", "story_2_06h1")) pr.completed.add(id);
        QuestDef helvar = QuestManager.loaded().quests.get("story_2_06a");
        List<String> oldKeys = new ArrayList<>();
        for (String k : QuestManager.S6_OLD.get("story_2_06a")) {
            String[] parts = k.split("\\|", -1);
            // 4.8.0: 조사 목표는 「id@구조물」 에서 id 만 (QuestManager.objectiveKey) — 이미 본 흔적은 본 채로 남는다
            if (QuestDef.modOk(parts[2])) oldKeys.add(parts[0] + "|" + (parts[0].equals("INSPECT") && parts[1].indexOf('@') > 0 ? parts[1].substring(0, parts[1].indexOf('@')) : parts[1]));
        }
        int[] old = new int[oldKeys.size()];
        java.util.Arrays.fill(old, 1);
        pr.active.put("story_2_06a", old);
        pr.active.put("story_2_06h2", new int[]{0, 0});
        boolean did = QuestManager.migrateStory14(p), again = QuestManager.migrateStory14(p);
        int[] now = pr.active.get("story_2_06a");
        boolean kept = now != null && helvar != null && now.length == helvar.objectives.size();
        boolean talkCarried = false;
        for (int j = 0; kept && j < helvar.objectives.size(); j++) {
            QuestDef.Objective ob = helvar.objectives.get(j);
            String key = ob.type.name() + "|" + ob.target;
            if (oldKeys.contains(key)) kept = now[j] == 1;   // 같은 목표는 그대로
            else if (ob.type == QuestDef.Type.TALK) talkCarried = now[j] >= ob.count;   // 2_06h1 에서 이미 들은 브람의 이야기
            else if (ob.type != QuestDef.Type.DELIVER) kept = now[j] == 0;
        }
        boolean merged = !pr.active.containsKey("story_2_06h2");
        int gold = countOf(p, Items.GOLD_INGOT), blaze = countOf(p, Items.BLAZE_ROD);
        SelfTest.check("4.6.0 moving an old save onto the rewritten chapter 2 (once): a merged quest in hand is put down, progress in a quest that changed moves "
                        + "goal by goal, what was already done in the quest it absorbed counts as done, and the gold and blaze rods already handed to Bram are given back",
                did && !again && kept && talkCarried && merged && gold == 4 && blaze == 2 && QuestManager.hasFlag(p, "story_v14"),
                did + "/" + again + " · " + java.util.Arrays.toString(now) + " · talk " + talkCarried + " · merged " + merged + " · gold " + gold + " blaze " + blaze);

        // 나: 눈보라 속의 대장 (옛 = 모닥불 · 고기 갖다 주기) 은 구출로 바뀌어 처음부터, 2장을 끝낸 사람은 그대로 (새 선택은 고르지 않은 채로)
        QuestManager.reset(p);
        p.getInventory().clearContent();
        pr = QuestManager.progressOf(p);
        pr.active.put("story_2_14", new int[]{0, 0});
        QuestManager.migrateStory14(p);
        QuestDef snow = QuestManager.loaded().quests.get("story_2_14");
        int[] rescue = pr.active.get("story_2_14");
        boolean fresh = rescue != null && snow != null && rescue.length == snow.objectives.size() && java.util.Arrays.stream(rescue).allMatch(v -> v == 0);
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.flags.add("story_ch2_done");
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_2_")) pr.completed.add(q.id);
        int before = pr.completed.size();
        QuestManager.migrateStory14(p);
        boolean doneStays = pr.completed.size() == before && !QuestManager.hasFlag(p, "ch2_banner_laid") && !QuestManager.hasFlag(p, "ch2_apples_left")
                && !QuestManager.hasFlag(p, "ch2_plea_name") && !QuestManager.hasFlag(p, "ch2_plea_nico") && !QuestManager.hasFlag(p, "ch2_plea_none");
        SelfTest.check("4.6.0 a quest rewritten from the front (the blizzard: deliveries → a rescue) starts over, and a finished chapter 2 stays finished with the new "
                        + "choices left unchosen", fresh && doneStays, java.util.Arrays.toString(rescue) + " · " + doneStays);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 고른 것이 돌아온다 (3.77 규칙)

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = com.rtshop.story.Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static void talks(FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_2_24m");
        QuestManager.setFlag(p, "ch2_banner_laid", true);
        QuestManager.setFlag(p, "ch2_plea_nico", true);
        List<String> elder = topics(p, "quest_order_elder"), isa = topics(p, "quest_order_archivist"), ror = topics(p, "quest_order_captain"), bram = topics(p, "shop_blacksmith");
        QuestManager.setFlag(p, "erwin_betrayal", true);
        List<String> elderAfter = topics(p, "quest_order_elder");
        boolean ok = elder.contains("ch2_banner") && !elder.contains("ch2_apples") && isa.contains("ch2_plea_nico") && !isa.contains("ch2_plea_name")
                && ror.contains("ch2_blizzard") && ror.contains("ch2_once") && bram.contains("old_knight") && !elderAfter.contains("ch2_banner");
        SelfTest.check("4.6.0 what you chose comes back in conversation: the Elder on the banner (or the basket), Isabel on your line on Malkuth's wall, Roran on "
                        + "the blizzard fire and counting once; Bram's crest story now opens after 'The Rusted Door' (the armour quest it was tied to is merged)",
                ok, "elder " + elder + " · isabel " + isa.size() + " " + isa.contains("ch2_plea_nico") + " · roran " + ror.contains("ch2_blizzard") + "/" + ror.contains("ch2_once")
                        + " · bram " + bram.contains("old_knight") + " · after betrayal " + elderAfter.contains("ch2_banner"));
        QuestManager.reset(p);

        // 고침: 1장 「어머니의 목소리」 뒤 부두에 나가 앉은 이사벨은 곁이야기 「침묵의 날」 을 하지 않아도 「빈 서가」 뒤에는 책상으로 돌아온다
        // (4.5.0 에서 「침묵의 날」 이 곁이야기가 된 뒤로, 하지 않은 사람에게는 계속 자리를 비워 다음 의뢰 「엘레나의 열나흘」 을 받을 수 없었음)
        QuestManager.forceCompleteChain(p, "story_1_34");
        boolean away = com.rtshop.story.Dialogue.absentText(p, "quest_order_archivist") != null;
        QuestManager.forceCompleteChain(p, "story_1_36");
        boolean back = com.rtshop.story.Dialogue.absentText(p, "quest_order_archivist") == null && !topics(p, "quest_order_archivist").isEmpty();
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_1_34");
        QuestManager.forceComplete(p, "story_1_35");
        boolean sideToo = com.rtshop.story.Dialogue.absentText(p, "quest_order_archivist") == null;
        SelfTest.check("4.6.0 (fix) Isabel, who goes to sit on the docks after 'A Mother's Voice', is back at her desk after 'The Empty Shelves' even if the side story "
                        + "'A Day of Silence' was skipped (since 4.5.0 she stayed away until that side story was done, so 'Elena's Fourteen Days' could not be taken from her)",
                away && back && sideToo, away + "/" + back + "/" + sideToo);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 둘을 함께 데려가기 (companion.with) · "a|b" 자리 · 물속

    private static void partner(ServerLevel level, FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.NpcDef lead = new QuestManager.NpcDef(), two = new QuestManager.NpcDef();
        lead.id = "t460_roran";
        lead.name = "Roran";
        two.id = "t460_nico";
        two.name = "Nico";
        QuestManager.loaded().npcs.put(lead.id, lead);
        QuestManager.loaded().npcs.put(two.id, two);
        QuestDef q = QuestDef.parse(JsonParser.parseString("{\"id\":\"t460_snow\",\"giver\":\"quest_guide\",\"objectives\":["
                + "{\"type\":\"INSPECT\",\"target\":\"t460_two\"},{\"type\":\"ESCORT\",\"target\":\"far:20\",\"text\":\"Both — out (20)\"}],"
                + "\"companion\":{\"npc\":\"t460_roran\",\"style\":\"none\",\"at\":\"t460:nowhere|dim:minecraft:overworld\",\"after\":\"t460_gone|t460_two\","
                + "\"lines\":{\"arrive\":[\"Up.\"],\"lost\":[\"Lost.\"],\"low\":[\"Ow.\"]},"
                + "\"with\":{\"npc\":\"t460_nico\",\"style\":\"none\",\"lines\":{\"arrive\":[\"Me too.\"],\"lost\":[\"Where?\"],\"done\":[\"Made it.\"]}}},"
                + "\"reward\":{\"gold\":1}}").getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        double x0 = p.getX(), y0 = p.getY(), z0 = p.getZ();
        List<CompanionEntity> made = new ArrayList<>();
        try {
            boolean onlyFirst = !Companions.atAny(p, "t460:nowhere") && Companions.atAny(p, "t460:nowhere|dim:minecraft:overworld") && Companions.atAny(p, "");
            QuestManager.accept(p, q.id, "quest_guide");
            Companions.updateForTest(p);
            boolean waits = Companions.of(p, q.id) == null;
            int[] pg = QuestManager.progressOf(p, q.id);
            if (pg != null) pg[0] = 1;   // 둘을 찾았다
            int partners0 = Companions.partnersForTest;
            Companions.updateForTest(p);
            CompanionEntity c = Companions.of(p, q.id), w = Companions.partnerOf(p, q.id);
            if (c != null) made.add(c);
            if (w != null) made.add(w);
            boolean both = c != null && w != null && w.leaderForTest() == c && c.escortForTest() && w.escortForTest() && Companions.partnersForTest == partners0 + 1
                    && Companions.said(p, q.id, "arrive") && Companions.said(p, q.id, "w:arrive") && c.canBreatheUnderwater() && w.canBreatheUnderwater();
            // 닿기: 첫째만 곁에 있으면 아직, 둘째도 곁에 오면 끝
            boolean waitsForSecond = false, reached = false;
            if (c != null && w != null && pg != null) {
                c.setNoGravity(true);
                w.setNoGravity(true);
                p.moveTo(x0 + 24, y0, z0, 0, 0);
                c.moveTo(x0 + 23, y0, z0, 0, 0);
                w.moveTo(x0 + 2, y0, z0, 0, 0);
                QuestManager.checkVisits(p);
                waitsForSecond = pg[1] == 0;
                w.moveTo(x0 + 22, y0, z0 + 1, 0, 0);
                QuestManager.checkVisits(p);
                reached = pg[1] == 1 && !c.escortForTest() && !w.escortForTest();
            }
            SelfTest.check("4.6.0 leading two at once (Roran and Nico out of the blizzard): both appear after their trace is found (a place may be 'a|b' — either one), "
                            + "each speaks their own lines, both breathe under water, and the goal is met only when both are out and beside you",
                    onlyFirst && waits && both && waitsForSecond && reached, onlyFirst + "/" + waits + "/" + both + "/" + waitsForSecond + "/" + reached);

            // 둘째가 쓰러져도 둘 다 처음 자리로 (벌 없음, 목표는 그대로), 첫째가 떠나면 둘째도 떠난다
            QuestManager.abandon(p, q.id);
            for (CompanionEntity x : made) if (!x.isRemoved()) x.discard();
            QuestManager.reset(p);
            p.moveTo(x0, y0, z0, 0, 0);
            QuestManager.accept(p, q.id, "quest_guide");
            int[] pg2 = QuestManager.progressOf(p, q.id);
            if (pg2 != null) pg2[0] = 1;
            Companions.updateForTest(p);
            CompanionEntity c2 = Companions.of(p, q.id), w2 = Companions.partnerOf(p, q.id);
            if (c2 != null) made.add(c2);
            if (w2 != null) made.add(w2);
            int failed0 = Companions.escortsFailedForTest;
            if (w2 != null) w2.hurt(level.damageSources().generic(), 10000F);
            boolean fellBack = c2 != null && w2 != null && c2.isRemoved() && w2.isRemoved() && Companions.of(p, q.id) == null && Companions.escortsFailedForTest == failed0 + 1
                    && pg2 != null && pg2[1] == 0 && "t460_nico".equals(Companions.lastFailWhoForTest);   // 알림에는 쓰러진 둘째의 이름
            Companions.updateForTest(p);
            CompanionEntity c3 = Companions.of(p, q.id), w3 = Companions.partnerOf(p, q.id);
            if (c3 != null) made.add(c3);
            if (w3 != null) made.add(w3);
            boolean again = c3 != null && w3 != null && c3 != c2 && w3.leaderForTest() == c3;
            SelfTest.check("4.6.0 if the second one falls, both go back to where you found them (no penalty, the goal stays open) and both appear again when you return",
                    fellBack && again, fellBack + "/" + again);
        } finally {
            for (CompanionEntity x : made) if (!x.isRemoved()) x.discard();
            QuestManager.abandon(p, q.id);
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.loaded().npcs.remove(lead.id);
            QuestManager.loaded().npcs.remove(two.id);
            p.moveTo(x0, y0, z0, 0, 0);
            QuestManager.reset(p);
        }
    }
}
