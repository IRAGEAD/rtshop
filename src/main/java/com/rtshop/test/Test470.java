package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
 * 4.7.0 자체 점검 — 5단계 이야기 · 3장 「얼어붙은 바다의 항해일지」 를 주인공 중심으로 다시 씀 (사용자 12-11 「추천대로」, docs/story_s5_ch3_plan.md).
 * 자료 (합친 12 · 30 퀘스트 · 줄기 · 요약 · 받는 사람 · 구출 · 식탁의 선택 · 영어판), 고른 것에 따라 달라지는 선장의 마지막 말 (장면의 byFlag),
 * 돌아오는 대화, 원장의 넷째 편지, 진행도 옮기기 (story_v15).
 */
final class Test470 {
    private Test470() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.7.0 (12-11: story stage 5 — chapter 3 rewritten around the hero: Nico · Lea · Oscar's rescue · the captain's table · the storm and the small boat · the Elder's hand)");
        data();
        FakePlayer p = fresh(level, "t470_hero");
        try {
            sceneByFlag(p);
            endScene(p);
            talksAndLetter(p);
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

    // ------------------------------------------------------------------ 이야기 자료

    private static void data() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        List<String> still = new ArrayList<>();
        for (String id : QuestManager.S7_MERGED) if (qs.containsKey(id)) still.add(id);
        List<QuestDef> ch3 = new ArrayList<>();
        for (QuestDef q : qs.values()) if (q.id.startsWith("story_3_")) ch3.add(q);
        ch3.sort(java.util.Comparator.comparingInt(q -> q.order));
        Pattern num = Pattern.compile("^3장 얼어붙은 바다의 항해일지 \\((\\d+)/(\\d+)\\)$");
        List<String> bad = new ArrayList<>();
        long gold = 0;
        int noSummary = 0;
        for (int i = 0; i < ch3.size(); i++) {
            QuestDef q = ch3.get(i);
            Matcher m = num.matcher(q.chain == null ? "" : q.chain);
            if (!m.matches() || Integer.parseInt(m.group(1)) != i + 1 || Integer.parseInt(m.group(2)) != 30) bad.add(q.id + " chain '" + q.chain + "'");
            if (i > 0 && !q.requires.contains(ch3.get(i - 1).id)) bad.add(q.id + " requires " + q.requires);
            for (String r : q.requires) if (!qs.containsKey(r)) bad.add(q.id + "→" + r);
            if (q.summary == null || q.summary.isBlank()) noSummary++;
            gold += q.rewardGold;
        }
        QuestDef first4 = qs.get("story_4_01");
        SelfTest.check("4.7.0 chapter 3 is rewritten in place: the 12 merged quests are gone (their goals live on in the quests they joined), 30 quests in one line "
                        + "numbered 1..30, every quest has a summary for the skip card, the chapter's gold is unchanged (145,600 G) and chapter 4 still follows its last quest",
                still.isEmpty() && ch3.size() == 30 && bad.isEmpty() && noSummary == 0 && gold == 145_600 && first4 != null && first4.requires.contains("story_3_39"),
                "left " + still + " · " + ch3.size() + " quests · " + (bad.size() > 4 ? bad.subList(0, 4) : bad) + " · no summary " + noSummary + " · gold " + gold);

        // 돌아가 듣기만 하던 걸음은 그 퀘스트의 끝으로 (받는 사람과의 대화 · 내는 물건 — 받는 사람의 대화는 멀리서도 열림)
        String[][] ends = {{"story_3_04", "shop_blacksmith", "DELIVER"}, {"story_3_08", "shop_fisher", "TALK"}, {"story_3_15", "quest_order_archivist", "TALK"},
                {"story_3_17", "quest_order_archivist", "INSPECT"}, {"story_3_23", "shop_blacksmith", "DELIVER"}, {"story_3_25", "quest_order_captain", "TALK"},
                {"story_3_30", "quest_order_archivist", "TALK"}, {"story_3_33a", "quest_order_captain", "DELIVER"}, {"story_3_36", "quest_order_archivist", "TALK"},
                {"story_3_39", "quest_order_archivist", "TALK"}};
        StringBuilder eb = new StringBuilder();
        boolean endsOk = true;
        for (String[] t : ends) {
            QuestDef q = qs.get(t[0]);
            boolean ok = q != null && t[1].equals(q.turnInNpc()) && !q.objectives.isEmpty()
                    && q.objectives.get(q.objectives.size() - 1).type.name().equals(t[2]);
            endsOk &= ok;
            if (!ok) eb.append(t[0]).append(' ');
        }
        QuestDef nest = qs.get("story_3_17");
        boolean nestAfterDeck = false;
        if (nest != null) for (QuestDef.Objective ob : nest.objectives) if (ob.target.startsWith("c3_nest")) nestAfterDeck = "c3_deck".equals(ob.after);
        QuestDef elder = qs.get("story_3_39");
        boolean elderTalk = elder != null && elder.objectives.stream().anyMatch(o -> o.type == QuestDef.Type.TALK && o.target.equals("quest_order_elder"));
        SelfTest.check("4.7.0 walking back only to listen is gone: Bram hands over the crampons and the diving helmet, Oscar reads the name tags, Isabel reads the "
                        + "Morning Star's record, Roran and Isabel explain the scale, the Morning Star's drawing is looked at after the pirate deck, and the captain's "
                        + "map is taken to the Elder by the hero", endsOk && nestAfterDeck && elderTalk, eb + " nest " + nestAfterDeck + " elder " + elderTalk);

        // 3_11 구출: 등불 자국 → 붙든 영혼 → 데리고 나오기 (은신처가 없으면 이글루)
        QuestDef rescue = qs.get("story_3_11");
        JsonObject comp = rescue == null ? null : rescue.companion;
        boolean rescueOk = comp != null && "oscar".equals(comp.get("npc").getAsString()) && comp.get("at").getAsString().contains("|minecraft:igloo")
                && comp.get("after").getAsString().contains("c3_tracks") && !rescue.objectives.isEmpty()
                && rescue.objectives.get(rescue.objectives.size() - 1).type == QuestDef.Type.ESCORT && "shop_fisher".equals(rescue.turnInNpc());
        // 3_30 식탁의 선택 셋 → 3_32 선장의 마지막 말 셋
        QuestDef table = qs.get("story_3_30"), capt = qs.get("story_3_32");
        boolean choices = table != null && table.choices.size() == 3 && table.choices.get(0).flags.contains("ch3_table_star")
                && table.choices.get(1).flags.contains("ch3_table_feet") && table.choices.get(2).flags.contains("ch3_table_bread");
        JsonObject by = capt == null || capt.sceneDone == null || !capt.sceneDone.has("byFlag") ? null : capt.sceneDone.getAsJsonObject("byFlag");
        boolean lastWords = by != null && by.has("ch3_table_star") && by.has("ch3_table_feet") && by.has("ch3_table_bread");
        SelfTest.check("4.7.0 Oscar's rescue (follow his lamp's drips, free him from the souls, lead him out of the maze — an igloo stands in for the shelter when "
                        + "Aquamirae is missing), and what the hero says at the captain's table (three choices) changes the captain's last words",
                rescueOk && choices && lastWords, rescueOk + "/" + choices + "/" + lastWords);

        // 영어판: 3장의 모든 글 (대사 · 장면 · 대답 · 동행의 말 · 선택 · 요약 · 장면의 갈래)
        List<String> missing = new ArrayList<>();
        for (QuestDef q : ch3) Test460.englishOf(q.toJson(), q.id, missing);
        SelfTest.check("4.7.0 the English story table covers every line of the rewritten chapter 3 (lines, scenes and their branches, replies, companions, choices and summaries)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));
    }

    // ------------------------------------------------------------------ 고른 것에 따라 달라지는 장면 (QuestManager.sceneFor)

    private static void sceneByFlag(FakePlayer p) {
        QuestDef capt = QuestManager.loaded().quests.get("story_3_32");
        if (capt == null || capt.sceneDone == null) {
            SelfTest.check("4.7.0 the captain's last words follow what was said at her table", false, "no scene");
            return;
        }
        QuestManager.reset(p);
        JsonObject none = QuestManager.sceneFor(p, capt.sceneDone);
        QuestManager.setFlag(p, "ch3_table_bread", true);
        JsonObject bread = QuestManager.sceneFor(p, capt.sceneDone);
        QuestManager.reset(p);
        QuestManager.setFlag(p, "ch3_table_feet", true);
        JsonObject feet = QuestManager.sceneFor(p, capt.sceneDone);
        String base = capt.sceneDone.get("text").getAsString();
        boolean ok = !none.has("byFlag") && base.equals(none.get("text").getAsString())
                && bread.get("text").getAsString().contains("뭍의 빵") && !bread.has("byFlag") && feet.get("text").getAsString().contains("발밑")
                && "칼을 놓는 코넬리아 선장".equals(bread.get("speaker").getAsString()) && capt.sceneDone.has("byFlag");
        SelfTest.check("4.7.0 the captain's last words follow what was said at her table (bread → 'it was good', feet → 'my feet are cold'); with no choice "
                + "(an old save) the old words stay, and the branch table itself is never sent", ok, none.get("text") + " / " + bread.get("text") + " / " + feet.get("text"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 끝 장면 대화 ("last") — 다녀온 뒤의 이야기를 받자마자 듣지 않게

    private static void endScene(FakePlayer p) {
        QuestManager.reset(p);
        String isa = "quest_order_archivist";
        QuestDef q = QuestDef.parse(JsonParser.parseString("{\"id\":\"t470_end\",\"giver\":\"" + isa + "\",\"objectives\":["
                + "{\"type\":\"INSPECT\",\"target\":\"t470_trace\"},{\"type\":\"DELIVER\",\"target\":\"minecraft:paper\",\"count\":1},"
                + "{\"type\":\"TALK\",\"target\":\"" + isa + "\",\"lines\":[\"-\"],\"last\":true},"
                + "{\"type\":\"TALK\",\"target\":\"shop_fisher\",\"lines\":[\"-\"]}],\"reward\":{\"gold\":1}}").getAsJsonObject());
        QuestManager.loaded().quests.put(q.id, q);
        try {
            boolean parsed = q.objectives.size() == 4 && q.objectives.get(2).last && !q.objectives.get(3).last
                    && q.toJson().getAsJsonArray("objectives").get(2).getAsJsonObject().get("last").getAsBoolean();
            QuestManager.accept(p, q.id, isa);
            int[] pg = QuestManager.progressOf(p, q.id);
            boolean free = pg != null && QuestManager.talkReady(q, pg, 3);   // 끝 장면이 아닌 대화는 언제나
            boolean waits = pg != null && !QuestManager.talkReady(q, pg, 2) && com.rtshop.story.Dialogue.pendingSceneOwn(p, isa) == null;
            QuestManager.onTalkOwn(p, isa, true);
            boolean notTaken = pg != null && pg[2] == 0;
            if (pg != null) pg[0] = 1;   // 흔적을 봄 — 내는 물건 (종이) 은 가방에서 세므로 기다리지 않는다
            boolean opens = pg != null && QuestManager.talkReady(q, pg, 2) && com.rtshop.story.Dialogue.pendingSceneOwn(p, isa) != null;
            QuestManager.onTalkOwn(p, isa, true);
            boolean taken = pg != null && pg[2] == q.objectives.get(2).count;
            SelfTest.check("4.7.0 an end-scene talk (\"last\") opens only after the steps before it (not on accepting, not from afar, not by watching another scene); "
                            + "items to hand in don't hold it back, and ordinary talks stay open any time as before",
                    parsed && free && waits && notTaken && opens && taken, parsed + "/" + free + "/" + waits + "/" + notTaken + "/" + opens + "/" + taken);
        } finally {
            QuestManager.abandon(p, q.id);
            QuestManager.loaded().quests.remove(q.id);
            QuestManager.reset(p);
        }
    }

    // ------------------------------------------------------------------ 돌아오는 대화 · 원장의 넷째 편지

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = com.rtshop.story.Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static String letterText(FakePlayer p) {
        JsonObject r = com.rtshop.story.Readables.build(p, "rtshop:matron_letter");
        StringBuilder sb = new StringBuilder();
        if (r != null && r.has("pages")) for (JsonElement e : r.getAsJsonArray("pages")) sb.append(e.getAsJsonObject().get("text").getAsString()).append('\n');
        return sb.toString();
    }

    private static void talksAndLetter(FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_3_32");
        QuestManager.setFlag(p, "ch3_table_bread", true);
        List<String> osc = topics(p, "shop_fisher"), isa = topics(p, "quest_order_archivist");
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_3_30");
        QuestManager.setFlag(p, "ch3_table_star", true);
        List<String> early = topics(p, "shop_fisher");
        boolean talk = osc.contains("ch3_table_bread") && !osc.contains("ch3_table_star") && isa.contains("ch3_table_bread") && !early.contains("ch3_table_star");
        SelfTest.check("4.7.0 what the hero said at the captain's table comes back with Oscar and Isabel once the captain is at rest (not before)",
                talk, "oscar " + osc.contains("ch3_table_bread") + " isabel " + isa.contains("ch3_table_bread") + " before the fight " + early.contains("ch3_table_star"));

        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_3_36");
        String before = letterText(p);
        QuestManager.forceComplete(p, "story_3_38");
        String plain = letterText(p);
        QuestManager.setFlag(p, "ch1_letter_boat", true);
        String asked = letterText(p);
        boolean letter = !before.contains("건네주듯이") && plain.contains("건네주듯이") && plain.contains("폭풍 얘기를 자주") && !plain.contains("다시 해 달라고")
                && asked.contains("다시 해 달라고") && !asked.contains("폭풍 얘기를 자주");
        SelfTest.check("4.7.0 the matron's fourth letter (the storm circled the small boat 'as if handing it over') is added once Oscar's net is cast again; "
                        + "its first lines answer the question the hero added to Nico's letter in chapter 1, if they did",
                letter, before.contains("건네주듯이") + "/" + plain.contains("건네주듯이") + "/" + asked.contains("다시 해 달라고"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 진행도 옮기기 (story_v15)

    private static int[] oldOf(String qid, int value) {
        List<String> keys = new ArrayList<>();
        for (String k : QuestManager.S7_OLD.get(qid)) {
            String[] parts = k.split("\\|", -1);
            if (QuestDef.modOk(parts[2])) keys.add(parts[0] + "|" + parts[1]);
        }
        int[] a = new int[keys.size()];
        java.util.Arrays.fill(a, value);
        return a;
    }

    private static List<String> liveOldKeys(String qid) {
        List<String> keys = new ArrayList<>();
        for (String k : QuestManager.S7_OLD.get(qid)) {
            String[] parts = k.split("\\|", -1);
            // 4.8.0: 조사 목표는 「id@구조물」 에서 id 만 (QuestManager.objectiveKey) — 이미 본 흔적은 본 채로 남는다
            if (QuestDef.modOk(parts[2])) keys.add(parts[0] + "|" + (parts[0].equals("INSPECT") && parts[1].indexOf('@') > 0 ? parts[1].substring(0, parts[1].indexOf('@')) : parts[1]));
        }
        return keys;
    }

    private static void migration(FakePlayer p) {
        // 가: 유령선을 하던 중 (옛 3_30 의 법전 · 명부까지 봄) + 합쳐진 옛 3_31 (식탁) 은 아직 · 합쳐진 3_09 를 받아 둔 사람
        QuestManager.reset(p);
        p.getInventory().clearContent();
        QuestData.Progress pr = QuestManager.progressOf(p);
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_3_") && q.order < QuestManager.loaded().quests.get("story_3_30").order) pr.completed.add(q.id);
        pr.active.put("story_3_30", oldOf("story_3_30", 1));
        pr.active.put("story_3_09", new int[]{0});
        boolean did = QuestManager.migrateStory15(p), again = QuestManager.migrateStory15(p);
        QuestDef ship = QuestManager.loaded().quests.get("story_3_30");
        int[] now = pr.active.get("story_3_30");
        List<String> keys = liveOldKeys("story_3_30");
        boolean kept = now != null && ship != null && now.length == ship.objectives.size();
        for (int j = 0; kept && j < ship.objectives.size(); j++) {
            QuestDef.Objective ob = ship.objectives.get(j);
            boolean wasThere = keys.contains(ob.type.name() + "|" + ob.target);
            kept = wasThere ? now[j] == 1 : now[j] == 0;   // 법전 · 명부는 그대로, 식탁 · 로란의 대화는 새로
        }
        SelfTest.check("4.7.0 moving an old save onto the rewritten chapter 3 (once): a merged quest in hand is put down, progress in a quest that changed moves "
                        + "goal by goal (what was already seen on the ghost ship stays seen; the captain's table is new)",
                did && !again && kept && !pr.active.containsKey("story_3_09") && QuestManager.hasFlag(p, "story_v15"),
                did + "/" + again + " · " + java.util.Arrays.toString(now) + " · merged left " + pr.active.containsKey("story_3_09"));

        // 나: 합쳐진 뒤 퀘스트가 주던 길잡이 · 표식은 앞 퀘스트를 끝낸 사람에게 (성채로 가는 말쿠트의 눈 · 섬으로 가는 게부라의 눈 · 거울을 만든 손)
        QuestManager.reset(p);
        p.getInventory().clearContent();
        pr = QuestManager.progressOf(p);
        pr.completed.add("story_3_25");
        pr.completed.add("story_3_36");
        QuestManager.migrateStory15(p);
        Item eye = ForgeRegistries.ITEMS.getValue(new ResourceLocation("fdbosses", "eye_of_geburah"));
        boolean hasEyeItem = eye != null && eye != net.minecraft.world.item.Items.AIR;
        boolean gotEye = !hasEyeItem || p.getInventory().contains(new ItemStack(eye));
        boolean mirror = QuestManager.hasFlag(p, "clue_mirror_maker");
        // 다: 3장을 끝낸 사람은 그대로 (식탁의 말은 고르지 않은 채로)
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.flags.add("story_ch3_done");
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_3_")) pr.completed.add(q.id);
        int before = pr.completed.size();
        QuestManager.migrateStory15(p);
        boolean doneStays = pr.completed.size() == before && !QuestManager.hasFlag(p, "ch3_table_star") && !QuestManager.hasFlag(p, "ch3_table_feet")
                && !QuestManager.hasFlag(p, "ch3_table_bread");
        SelfTest.check("4.7.0 what a merged later quest used to hand over is given to those who already finished the quest it joined (the eye that guides to the "
                        + "Scale Island" + (hasEyeItem ? "" : " — not in this pack") + ", the 'mirror maker' clue), and a finished chapter 3 stays finished",
                gotEye && mirror && doneStays, gotEye + "/" + mirror + "/" + doneStays);
        QuestManager.reset(p);
        p.getInventory().clearContent();
    }
}
