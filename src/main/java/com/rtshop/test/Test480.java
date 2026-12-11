package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 4.8.0 자체 점검 — 5단계 이야기 · 4장 「일곱 봉인」 을 주인공 중심으로 다시 씀 (docs/story_s5_ch4_plan.md — 추천안: 36 퀘스트 · 세 걸음 · 레아의 돌판 · 「곶에 간 편지」).
 * 자료 (합친 15 · 36 퀘스트 · 줄기 · 요약 · 받는 사람 · 끝 장면 · 구출 · 호위 · 항아리 · 레아의 선택 · 앞 장의 선택이 돌아오는 장면 · 영어판),
 * 고른 것에 따라 달라지는 장면 (byFlag), 이름 없는 명단의 끝 장 (아이템 · 읽을거리) · 나무 패의 둘째 쪽, 돌아오는 대화, 진행도 옮기기 (story_v16).
 */
final class Test480 {
    private Test480() {
    }

    private static final String K = "cataclysm";

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.8.0 (12-11: story stage 5 — chapter 4 rewritten around the hero: the cape on the captain's map · Lea's jar · the eight bars · "
                + "the knight's tablet · the nameless roll · the letter to the cape)");
        data();
        FakePlayer p = fresh(level, "t480_hero");
        try {
            scenes(p);
            readables(p);
            talks(p);
            migration(p);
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

    private static QuestDef.Objective find(QuestDef q, QuestDef.Type type, String target) {
        if (q != null) for (QuestDef.Objective ob : q.objectives) if (ob.type == type && ob.target.equals(target)) return ob;
        return null;
    }

    private static boolean endsWithLastTalk(QuestDef q, String npc) {
        if (q == null || q.objectives.isEmpty()) return false;
        QuestDef.Objective ob = q.objectives.get(q.objectives.size() - 1);
        return ob.type == QuestDef.Type.TALK && ob.target.equals(npc) && ob.last;
    }

    private static boolean byFlag(JsonObject scene, String... flags) {
        if (scene == null || !scene.has("byFlag")) return false;
        JsonObject by = scene.getAsJsonObject("byFlag");
        for (String f : flags) if (!by.has(f)) return false;
        return true;
    }

    // ------------------------------------------------------------------ 이야기 자료

    private static void data() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        boolean cat = QuestDef.modOk(K);
        List<String> still = new ArrayList<>();
        for (String id : QuestManager.S8_MERGED.keySet()) if (qs.containsKey(id)) still.add(id);
        List<QuestDef> ch4 = new ArrayList<>();
        for (QuestDef q : qs.values()) if (q.id.startsWith("story_4_")) ch4.add(q);
        ch4.sort(java.util.Comparator.comparingInt(q -> q.order));
        Pattern num = Pattern.compile("^4장 일곱 봉인 \\((\\d+)/(\\d+)\\)$");
        List<String> bad = new ArrayList<>();
        long gold = 0;
        int noSummary = 0;
        for (int i = 0; i < ch4.size(); i++) {
            QuestDef q = ch4.get(i);
            Matcher m = num.matcher(q.chain == null ? "" : q.chain);
            if (!m.matches() || Integer.parseInt(m.group(1)) != i + 1 || Integer.parseInt(m.group(2)) != 36) bad.add(q.id + " chain '" + q.chain + "'");
            if (i > 0 && !q.requires.contains(ch4.get(i - 1).id)) bad.add(q.id + " requires " + q.requires);
            for (String r : q.requires) if (!qs.containsKey(r)) bad.add(q.id + "→" + r);
            if (q.summary == null || q.summary.isBlank()) noSummary++;
            gold += q.rewardGold;
        }
        QuestDef first = ch4.isEmpty() ? null : ch4.get(0), first5 = qs.get("story_5_01");
        SelfTest.check("4.8.0 chapter 4 is rewritten in place: the 15 merged quests are gone (their goals live on in the quests they joined), 36 quests in one line "
                        + "numbered 1..36 after chapter 3, every quest has a summary for the skip card, the chapter's gold is unchanged (293,900 G) and the last chapter "
                        + "still follows 'The Lamp Gone Out'",
                still.isEmpty() && ch4.size() == 36 && bad.isEmpty() && noSummary == 0 && gold == 293_900 && first != null && first.requires.contains("story_3_39")
                        && first5 != null && first5.requires.contains("story_4_29"),
                "left " + still + " · " + ch4.size() + " quests · " + (bad.size() > 4 ? bad.subList(0, 4) : bad) + " · no summary " + noSummary + " · gold " + gold);

        // 돌아가 듣기만 하던 걸음은 그 퀘스트의 끝 장면으로 (앞 걸음을 끝낸 뒤에야 열림)
        QuestDef q01 = qs.get("story_4_01"), q04 = qs.get("story_4_04"), q06 = qs.get("story_4_06"), q14a = qs.get("story_4_14a"), q23e = qs.get("story_4_23e"),
                q28 = qs.get("story_4_28");
        QuestDef.Objective ledger = find(q01, QuestDef.Type.TALK, "shop_blacksmith");
        boolean ends = q01 != null && "shop_blacksmith".equals(q01.turnInNpc()) && ledger != null && ledger.last
                && q04 != null && find(q04, QuestDef.Type.TALK, "quest_order_elder") != null && find(q04, QuestDef.Type.TALK, "quest_order_elder").last
                && endsWithLastTalk(q06, "attendance") && q14a != null && "quest_order_captain".equals(q14a.turnInNpc()) && endsWithLastTalk(q14a, "quest_order_captain")
                && endsWithLastTalk(q23e, "quest_order_captain") && q28 != null && "quest_order_captain".equals(q28.giver) && "quest_order_elder".equals(q28.turnInNpc())
                && endsWithLastTalk(q28, "quest_order_elder") && q28.choices.size() == 2 && q28.rewardFlags.contains("erwin_betrayal");
        // 합친 자리의 걸음 순서 (모드가 있을 때만 있는 흔적): 망치걸이는 문 뒤, 두드림은 주문서 뒤, 표석은 정원지기 뒤, 서랍은 시계 뒤, 답은 말뚝 뒤 …
        String[][] order = {{"story_4_02", "c4_pegs1", "c4_bar"}, {"story_4_04", "c4_knock", "c4_order"}, {"story_4_07", "c4_canal1", "c4_yoke"},
                {"story_4_12", "c4_cards1", "c4_clock"}, {"story_4_13", "c4_ans1", "c4_stake"}, {"story_4_17", "c4_cells1", "c4_hymn"},
                {"story_4_21", "c4_wax1", "c4_seven"}, {"story_4_24", "c4_melt1", "c4_cell"}};
        StringBuilder ob = new StringBuilder();
        boolean ordered = true;
        for (String[] t : order) {
            QuestDef.Objective o = find(qs.get(t[0]), QuestDef.Type.INSPECT, t[1]);
            boolean ok = cat ? o != null && t[2].equals(o.after) : o == null;
            ordered &= ok;
            if (!ok) ob.append(t[0]).append(' ');
        }
        SelfTest.check("4.8.0 walking back only to listen is gone: Bram's ledger, the Elder at the forge door, Morris and Haru on the 'far branch', Roran after the "
                        + "printout and at the order's door become end scenes that open only after the steps before them, and merged steps keep their order"
                        + (cat ? "" : " (Cataclysm missing: its spots are absent)"),
                ends && ordered, ends + " · " + ob);

        // 4_09 구출 (벽 너머의 목소리 → 검투사 → 데리고 나오기; 모드가 없으면 사막 피라미드) · 4_13 호위 (말뚝을 뽑은 뒤 프라울러에게 쫓기는 장로)
        QuestDef rescue = qs.get("story_4_09"), clock = qs.get("story_4_13");
        JsonObject rc = rescue == null ? null : rescue.companion, cc = clock == null ? null : clock.companion;
        boolean rescueOk = rc != null && "order_archivist".equals(rc.get("npc").getAsString()) && rc.get("at").getAsString().contains("|minecraft:desert_pyramid")
                && rc.get("after").getAsString().contains("c4_voice") && rc.getAsJsonObject("lines").has("lost") && !rescue.objectives.isEmpty()
                && rescue.objectives.get(rescue.objectives.size() - 1).type == QuestDef.Type.ESCORT && "quest_order_archivist".equals(rescue.turnInNpc());
        boolean hasEscort = clock != null && clock.objectives.stream().anyMatch(o -> o.type == QuestDef.Type.ESCORT);
        boolean escortOk = cc != null && "order_elder".equals(cc.get("npc").getAsString()) && "c4_stake".equals(cc.get("after").getAsString())
                && cc.getAsJsonObject("lines").has("lost") && hasEscort == cat && clock.rewardFlags.contains("clue_211th") && clock.rewardFlags.contains("seal_harbinger");
        // 4_15 주인 없는 항아리: 마을 안에서 슬라임 볼 둘로 마지막 조각을 붙인다
        QuestDef jar = qs.get("story_4_15");
        QuestDef.Objective jo = find(jar, QuestDef.Type.INSPECT, "c4_jar");
        boolean jarOk = jo != null && "town".equals(jo.at) && "minecraft:slime_ball".equals(jo.use) && jo.useCount == 2 && jar.rewardFlags.contains("ch4_jar_mark")
                && "quest_order_archivist".equals(jar.turnInNpc());
        SelfTest.check("4.8.0 Isabel's rescue in the shifted pyramid (follow her voice, put the gladiator to rest, lead her out — a desert pyramid stands in "
                        + "without Cataclysm), the Elder's escort from the clock (only with Cataclysm, after the stake is pulled), and Lea's jar in town (two slime balls)",
                rescueOk && escortOk && jarOk, rescueOk + "/" + escortOk + "/" + jarOk);

        // 레아의 돌판 (◆ 셋) · 이름 없는 명단 · 앞 장의 선택이 돌아오는 장면
        QuestDef scale = qs.get("story_4_23a"), bridge = qs.get("story_4_23d");
        boolean tablet = find(scale, QuestDef.Type.INSPECT, QuestDef.modOk("fdbosses") ? "c4_tablet" : "c4_tablet_f") != null;
        boolean lea = scale != null && scale.choices.size() == 3 && scale.choices.get(0).flags.contains("ch4_lea_absolve")
                && scale.choices.get(1).flags.contains("ch4_lea_quiet") && scale.choices.get(2).flags.contains("ch4_lea_together")
                && scale.rewardFlags.contains("clue_cape_tablet") && byFlag(scale.sceneDone, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together");
        boolean roll = bridge != null && bridge.rewardItems.stream().anyMatch(i -> "rtshop:nameless_list".equals(i.item)) && bridge.sceneDream != null
                && bridge.rewardFlags.contains("ch4_nameless_list") && byFlag(bridge.sceneDone, "ch2_plea_name", "ch2_plea_nico", "ch2_plea_none");
        boolean back = byFlag(qs.get("story_4_17") == null ? null : qs.get("story_4_17").sceneDone, "ch3_table_star", "ch3_table_feet", "ch3_table_bread")
                && byFlag(qs.get("story_4_18") == null ? null : qs.get("story_4_18").sceneDone, "ch1_window_open", "ch1_window_dark")
                && byFlag(q23e == null ? null : q23e.sceneDone, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together")
                && byFlag(q28 == null ? null : q28.sceneAccept, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together");
        SelfTest.check("4.8.0 Lea reads her grandfather's crime aloud on the Scale Island (a rubbing at the edge of the End without the fdbosses mod) and the hero "
                        + "answers her (three choices); the Elder hands over the cape village's nameless roll at the bridge; earlier choices come back (chapter 1's "
                        + "window, chapter 2's plea, chapter 3's table) and Lea's answer follows her to the farewell and the order's door",
                tablet && lea && roll && back, tablet + "/" + lea + "/" + roll + "/" + back);

        // 영어판: 4장의 모든 글 (대사 · 장면 · 장면의 갈래 · 대답 · 동행의 말 · 선택 · 요약)
        List<String> missing = new ArrayList<>();
        for (QuestDef q : ch4) Test460.englishOf(q.toJson(), q.id, missing);
        SelfTest.check("4.8.0 the English story table covers every line of the rewritten chapter 4 (lines, scenes and their branches, replies, companions, choices and summaries)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));
    }

    // ------------------------------------------------------------------ 고른 것에 따라 달라지는 장면 (QuestManager.sceneFor)

    private static void scenes(FakePlayer p) {
        QuestDef scale = QuestManager.loaded().quests.get("story_4_23a"), sea = QuestManager.loaded().quests.get("story_4_18");
        if (scale == null || scale.sceneDone == null || sea == null || sea.sceneDone == null) {
            SelfTest.check("4.8.0 Lea's answer and the window's tune follow what was chosen", false, "no scene");
            return;
        }
        QuestManager.reset(p);
        JsonObject none = QuestManager.sceneFor(p, scale.sceneDone), seaNone = QuestManager.sceneFor(p, sea.sceneDone);
        QuestManager.setFlag(p, "ch4_lea_together", true);
        QuestManager.setFlag(p, "ch1_window_open", true);
        JsonObject together = QuestManager.sceneFor(p, scale.sceneDone), open = QuestManager.sceneFor(p, sea.sceneDone);
        QuestManager.reset(p);
        QuestManager.setFlag(p, "ch4_lea_quiet", true);
        QuestManager.setFlag(p, "ch1_window_dark", true);
        JsonObject quiet = QuestManager.sceneFor(p, scale.sceneDone), dark = QuestManager.sceneFor(p, sea.sceneDone);
        boolean ok = !none.has("byFlag") && scale.sceneDone.get("text").getAsString().equals(none.get("text").getAsString())
                && together.get("text").getAsString().contains("같이 갚을게") && quiet.get("text").getAsString().contains("나도야")
                && "조사대원 레아".equals(together.get("speaker").getAsString()) && !together.has("byFlag")
                && seaNone.get("text").getAsString().contains("흥얼거리던") && open.get("text").getAsString().contains("창을 열어 두던")
                && dark.get("text").getAsString().contains("등불을 끄던");
        SelfTest.check("4.8.0 Lea's answer on the Scale Island follows what the hero said (together → 'we'll repay it together', quiet → 'me too'), and the eight "
                        + "bars recall the window of chapter 1 (opened or darkened); with no choice the plain line stays, and the branch table is never sent",
                ok, none.get("text") + " / " + together.get("text") + " / " + quiet.get("text") + " / " + open.get("text"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 이름 없는 명단의 끝 장 (아이템 · 읽을거리) · 나무 패의 둘째 쪽

    private static String pages(FakePlayer p, String item) {
        JsonObject r = com.rtshop.story.Readables.build(p, item);
        StringBuilder sb = new StringBuilder();
        if (r != null && r.has("pages")) for (JsonElement e : r.getAsJsonArray("pages")) sb.append(e.getAsJsonObject().get("text").getAsString()).append('\n');
        return sb.toString();
    }

    private static void readables(FakePlayer p) {
        Item roll = ForgeRegistries.ITEMS.getValue(new ResourceLocation("rtshop", "nameless_list"));
        boolean item = roll != null && roll != net.minecraft.world.item.Items.AIR;
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_4_23a");
        String before = pages(p, "rtshop:nameless_list");
        QuestManager.forceComplete(p, "story_4_23d");
        String after = pages(p, "rtshop:nameless_list");
        QuestManager.forceCompleteChain(p, "story_4_28");
        String gloves = pages(p, "rtshop:nameless_list");
        boolean list = !before.contains("곶 끝 집") && after.contains("갓난아이 하나. 곶 끝 집.") && after.contains("자네 줄일세") && !after.contains("눈금이었네")
                && gloves.contains("곶에 간 편지도 내가 썼네");
        QuestManager.reset(p);
        String token = pages(p, "rtshop:wooden_token");
        QuestManager.setFlag(p, "ch4_jar_mark", true);
        String token2 = pages(p, "rtshop:wooden_token");
        boolean tag = !token.contains("곶 끝 집") && token2.contains("곶 끝 집") && token2.contains("짝이 살아 있어야");
        SelfTest.check("4.8.0 the last page of the nameless roll is an item to keep: it reads the burned lines and 'One infant. The house at the cape's end.' once "
                        + "the Elder hands it over, and adds his words from under the glove after 'Beneath the Glove'; the wooden token gains a page once its mark is read on Lea's jar",
                item && list && tag, item + "/" + list + "/" + tag);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 돌아오는 대화 · 옛 저장에서 지난 항아리

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = com.rtshop.story.Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static void talks(FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_4_23a");
        QuestManager.setFlag(p, "ch4_lea_together", true);
        List<String> ror = topics(p, "quest_order_captain"), isa = topics(p, "quest_order_archivist");
        QuestManager.setFlag(p, "ch4_jar_missed", true);
        List<String> isaMissed = topics(p, "quest_order_archivist");
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_4_23");
        QuestManager.setFlag(p, "ch4_lea_together", true);
        List<String> early = topics(p, "quest_order_captain");
        boolean ok = ror.contains("ch4_lea_together") && !ror.contains("ch4_lea_quiet") && !early.contains("ch4_lea_together")
                && !isa.contains("ch4_jar_retold") && isaMissed.contains("ch4_jar_retold");
        SelfTest.check("4.8.0 what the hero told Lea comes back with Roran once the Scale Island is done (not before), and Isabel retells Lea's jar to those who "
                        + "had passed that quest before 4.8.0", ok, "roran " + ror.contains("ch4_lea_together") + " early " + early.contains("ch4_lea_together")
                        + " · isabel " + isa.contains("ch4_jar_retold") + "/" + isaMissed.contains("ch4_jar_retold"));
        SelfTest.check("4.8.0 old quest ids left in saved settings follow their merge (stock news on 'A Seed' now waits for 'The Garden Behind the Gate')",
                "story_4_10a".equals(QuestManager.mergedInto("story_4_10b")) && "story_4_05".equals(QuestManager.mergedInto("story_4_05")),
                QuestManager.mergedInto("story_4_10b"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 진행도 옮기기 (story_v16)

    private static List<String> liveOldKeys(String qid) {
        List<String> keys = new ArrayList<>();
        for (String k : QuestManager.S8_OLD.get(qid)) {
            String[] parts = k.split("\\|", -1);
            if (QuestDef.modOk(parts[2])) keys.add(parts[0] + "|" + (parts[0].equals("INSPECT") && parts[1].indexOf('@') > 0 ? parts[1].substring(0, parts[1].indexOf('@')) : parts[1]));
        }
        return keys;
    }

    private static void before(QuestData.Progress pr, String id) {
        int order = QuestManager.loaded().quests.get(id).order;
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_") && q.order < order) pr.completed.add(q.id);
    }

    private static void migration(FakePlayer p) {
        // 가: 시계의 도시 — 옛 4_13 (태엽) 을 하던 중 (시계 · 레드스톤 · 말뚝까지) + 합쳐진 4_12a 도 받아 둔 채
        QuestManager.reset(p);
        p.getInventory().clearContent();
        QuestData.Progress pr = QuestManager.progressOf(p);
        before(pr, "story_4_13");
        List<String> keys = liveOldKeys("story_4_13");
        int[] old = new int[keys.size()];
        for (int i = 0; i < old.length; i++) old[i] = keys.get(i).startsWith("KILL") ? 0 : 1;
        pr.active.put("story_4_13", old);
        pr.active.put("story_4_12a", new int[]{1, 0, 0});
        boolean did = QuestManager.migrateStory16(p), again = QuestManager.migrateStory16(p);
        QuestDef clock = QuestManager.loaded().quests.get("story_4_13");
        int[] now = pr.active.get("story_4_13");
        boolean kept = now != null && clock != null && now.length == clock.objectives.size();
        for (int j = 0; kept && j < clock.objectives.size(); j++) {
            QuestDef.Objective ob = clock.objectives.get(j);
            String key = ob.type.name() + "|" + ob.target;
            int i = keys.indexOf(key);
            kept = i >= 0 ? now[j] == old[i] : now[j] == 0;   // 시계 · 레드스톤 · 말뚝 (흔적) 은 그대로, 호위 · 답 줍기는 새로
        }
        SelfTest.check("4.8.0 moving an old save onto the rewritten chapter 4 (once): a merged quest in hand is put down, progress in a quest that changed moves "
                        + "goal by goal — spots already looked at stay looked at (the stake), the new escort and the answers start fresh",
                did && !again && kept && !pr.active.containsKey("story_4_12a") && QuestManager.hasFlag(p, "story_v16"),
                did + "/" + again + " · " + java.util.Arrays.toString(now) + " · merged left " + pr.active.containsKey("story_4_12a"));

        // 나: 수도회 문 앞 (옛 4_27a) 을 마치고 장갑 아래를 하던 사람 — 앞머리의 두 셈은 끝낸 것으로, 장로와의 대화만 남음
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        before(pr, "story_4_28");
        pr.completed.add("story_4_27a");
        pr.active.put("story_4_28", new int[]{0});
        QuestManager.migrateStory16(p);
        QuestDef glove = QuestManager.loaded().quests.get("story_4_28");
        int[] g = pr.active.get("story_4_28");
        boolean counted = g != null && glove != null && g.length == glove.objectives.size();
        for (int j = 0; counted && j < glove.objectives.size(); j++) {
            QuestDef.Objective ob = glove.objectives.get(j);
            counted = ob.target.equals("quest_order_elder") ? g[j] == 0 : g[j] >= ob.count;
        }
        // 다: 지나온 새 장면의 표식과 물건 (명단의 끝 장 · 항아리 — 이사벨이 들려줌), 합쳐진 뒤 퀘스트의 표식 (이백열한 번째 물음 · 저울에 물음)
        QuestManager.reset(p);
        p.getInventory().clearContent();
        pr = QuestManager.progressOf(p);
        before(pr, "story_4_24");
        pr.completed.remove("story_4_13a");
        pr.completed.remove("story_4_21a");
        QuestManager.migrateStory16(p);
        Item roll = ForgeRegistries.ITEMS.getValue(new ResourceLocation("rtshop", "nameless_list"));
        boolean gotRoll = roll != null && p.getInventory().contains(new ItemStack(roll));
        boolean marks = QuestManager.hasFlag(p, "ch4_jar_mark") && QuestManager.hasFlag(p, "ch4_jar_missed") && QuestManager.hasFlag(p, "clue_cape_tablet")
                && QuestManager.hasFlag(p, "ch4_nameless_list") && QuestManager.hasFlag(p, "clue_211th") && QuestManager.hasFlag(p, "clue_asked_scale");
        // 라: 4장을 끝낸 사람은 그대로 (레아에게 한 말은 고르지 않은 채로)
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.flags.add("story_ch4_done");
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_4_")) pr.completed.add(q.id);
        int n = pr.completed.size();
        QuestManager.migrateStory16(p);
        boolean doneStays = pr.completed.size() == n && !QuestManager.hasFlag(p, "ch4_lea_absolve") && !QuestManager.hasFlag(p, "ch4_lea_quiet")
                && !QuestManager.hasFlag(p, "ch4_lea_together");
        SelfTest.check("4.8.0 those who had finished the old 'At the Order's Door' keep both counts in 'Beneath the Glove'; scenes already passed hand over their "
                        + "marks and the nameless roll's last page; marks of merged later quests go to those who finished the quest they joined; a finished chapter 4 stays finished",
                counted && gotRoll && marks && doneStays, java.util.Arrays.toString(g) + " · roll " + gotRoll + " · marks " + marks + " · done " + doneStays);
        QuestManager.reset(p);
        p.getInventory().clearContent();
    }
}
