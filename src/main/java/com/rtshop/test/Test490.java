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
 * 4.9.0 자체 점검 — 5단계 이야기 · 종장 「연대기의 마지막 장」 을 주인공 중심으로 다시 씀 (docs/story_s5_ch5_plan.md — 추천안: 14 퀘스트 · 봉한 편지 · 도담 · 쉬는 어머니).
 * 자료 (합친 셋 · 14 퀘스트 · 줄기 · 요약 · 장의 Gold · 합친 자리의 걸음 · 구출 · 곶의 막 넷 · 호위 · 폭풍의 눈 · 빈 줄의 선택 · 앞 장의 선택이 돌아오는 장면 · 영어판),
 * 고른 것에 따라 달라지는 장면 (byFlag), 봉한 편지 (아이템 · 읽을거리) · 채운 줄 · 나무 패 셋째 쪽 · 다섯째 편지, 돌아오는 대화, 새 장치 (밤에만 나타나는 동행 ·
 * 생물 군계 여럿 · 끝음을 올린 가락 · 창 앞의 사람의 모습), 진행도 옮기기 (story_v17).
 */
final class Test490 {
    private Test490() {
    }

    private static final String K = "cataclysm";
    private static final String[] CAPE_ACT = {"story_5_11a", "story_5_11b", "story_5_11c", "story_5_11d"};

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.0 (12-11: story stage 5 — the finale rewritten around the hero: the cape · the one at the window · the eye of the storm · "
                + "the sealed letter · the empty line)");
        data();
        FakePlayer p = fresh(level, "t490_hero");
        try {
            scenes(p);
            readables(p);
            talks(p);
            systems(p);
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

    private static boolean byFlag(JsonObject scene, String... flags) {
        if (scene == null || !scene.has("byFlag")) return false;
        JsonObject by = scene.getAsJsonObject("byFlag");
        for (String f : flags) if (!by.has(f)) return false;
        return true;
    }

    private static String text(JsonObject o) {
        return o != null && o.has("text") ? o.get("text").getAsString() : "";
    }

    private static JsonObject then(JsonObject o) {
        return o != null && o.has("then") && o.get("then").isJsonObject() ? o.getAsJsonObject("then") : null;
    }

    // ------------------------------------------------------------------ 이야기 자료

    private static void data() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        boolean cat = QuestDef.modOk(K);
        List<String> still = new ArrayList<>();
        for (String id : QuestManager.S9_MERGED.keySet()) if (qs.containsKey(id)) still.add(id);
        List<QuestDef> ch5 = new ArrayList<>();
        for (QuestDef q : qs.values()) if (q.id.startsWith("story_5_")) ch5.add(q);
        ch5.sort(java.util.Comparator.comparingInt(q -> q.order));
        Pattern num = Pattern.compile("^종장 연대기의 마지막 장 \\((\\d+)/(\\d+)\\)$");
        List<String> bad = new ArrayList<>();
        long gold = 0;
        int noSummary = 0;
        for (int i = 0; i < ch5.size(); i++) {
            QuestDef q = ch5.get(i);
            Matcher m = num.matcher(q.chain == null ? "" : q.chain);
            if (!m.matches() || Integer.parseInt(m.group(1)) != i + 1 || Integer.parseInt(m.group(2)) != 14) bad.add(q.id + " chain '" + q.chain + "'");
            if (i > 0 && !q.requires.contains(ch5.get(i - 1).id)) bad.add(q.id + " requires " + q.requires);
            for (String r : q.requires) if (!qs.containsKey(r)) bad.add(q.id + "→" + r);
            if (q.summary == null || q.summary.isBlank()) noSummary++;
            gold += q.rewardGold;
        }
        QuestDef first = ch5.isEmpty() ? null : ch5.get(0), last = ch5.isEmpty() ? null : ch5.get(ch5.size() - 1);
        boolean ends = first != null && "story_5_01".equals(first.id) && first.requires.contains("story_4_29") && last != null && "story_5_12".equals(last.id)
                && last.requires.contains("story_5_11d") && last.rewardFlags.contains("story_done")
                && last.rewardItems.stream().anyMatch(i -> "rtshop:chronicle_last_page".equals(i.item));
        SelfTest.check("4.9.0 the finale is rewritten in place: the 3 merged quests are gone (their goals live on in the quests they joined), 14 quests in one line "
                        + "numbered 1..14 after 'The Lamp Gone Out', every quest has a summary for the skip card, the chapter's gold is unchanged (123,000 G) and "
                        + "'The Dock After the Storm' still closes the story (story_done, the last page of the Chronicle)",
                still.isEmpty() && ch5.size() == 14 && bad.isEmpty() && noSummary == 0 && gold == 123_000 && ends,
                "left " + still + " · " + ch5.size() + " quests · " + (bad.size() > 4 ? bad.subList(0, 4) : bad) + " · no summary " + noSummary + " · gold " + gold + " · ends " + ends);

        // 합친 자리: 방벽 밑의 재 (오스카가 그 자리에서) · 결계와 손바닥 (한 걸음) · 아르덴의 말 → 셋째 줄 (끝 장면)
        QuestDef q04 = qs.get("story_5_04"), q06 = qs.get("story_5_06"), q10 = qs.get("story_5_10");
        QuestDef.Objective ash = find(q04, QuestDef.Type.INSPECT, "c5_ash");
        boolean m04 = ash != null && "c5_dot2".equals(ash.after) && q04.sceneDone != null && text(q04.sceneDone).contains("스승님")
                && q04.rewardItems.stream().anyMatch(i -> "rtshop:memory_shard".equals(i.item));
        QuestDef.Objective ward = find(q06, QuestDef.Type.INSPECT, cat ? "c5_ward" : "c5_ward_f");
        boolean m06 = ward != null && "rtshop:frost_heart".equals(ward.use) && q06.objectives.stream().anyMatch(o -> o.type == QuestDef.Type.KILL)
                && q06.sceneDone != null && q06.sceneDone.get("title").getAsString().contains("손바닥") && q06.companion != null
                && "quest_order_captain".equals(q06.giver) && "quest_order_captain".equals(q06.turnInNpc());
        boolean m10 = q10 != null && q10.objectives.size() == 2 && q10.objectives.get(0).type == QuestDef.Type.TALK && "quest_order_archivist".equals(q10.objectives.get(0).target)
                && q10.objectives.get(1).target.equals("quest_order_elder") && q10.objectives.get(1).last && "quest_order_elder".equals(q10.turnInNpc())
                && q10.rewardFlags.contains("clue_orel_chose") && q10.rewardFlags.contains("third_line_found");
        // 구출: 무너지는 경기장의 이사벨 (모드가 없으면 요새 안쪽)
        QuestDef rescue = qs.get("story_5_08a");
        JsonObject rc = rescue == null ? null : rescue.companion;
        boolean rescueOk = rc != null && "order_archivist".equals(rc.get("npc").getAsString()) && rc.get("at").getAsString().contains("|minecraft:fortress")
                && rc.get("after").getAsString().contains("c5_isa") && rc.getAsJsonObject("lines").has("lost") && !rescue.objectives.isEmpty()
                && rescue.objectives.get(rescue.objectives.size() - 1).type == QuestDef.Type.ESCORT && "quest_order_captain".equals(rescue.giver)
                && "quest_order_archivist".equals(rescue.turnInNpc()) && rescue.requires.contains("story_5_08");
        SelfTest.check("4.9.0 merged steps happen on the spot: Oscar listens to the ash under the ramparts in hell (no walk back), Roran sets the crystal and Isabel "
                        + "writes 'Arden' on her palm in one step, Arden's words open 'The Erased Third Line' before the Elder's end scene; and Isabel is carried out of "
                        + "the collapsing arena (a fortress without Cataclysm)",
                m04 && m06 && m10 && rescueOk, m04 + "/" + m06 + "/" + m10 + "/" + rescueOk);

        // 곶의 막: 곶 (흔적 넷, 차례대로) · 창 앞의 사람 (호위, 밤에만) · 마중 (등불 · 폭풍의 눈) · 빈 줄 (봉한 편지 · ◆ 셋)
        QuestDef cape = qs.get("story_5_11a"), walk = qs.get("story_5_11b"), meet = qs.get("story_5_11c"), line = qs.get("story_5_11d");
        boolean capeOk = cape != null && cape.companion != null && "nico".equals(cape.companion.get("npc").getAsString());
        for (String[] s : new String[][]{{"c5_bay", ""}, {"c5_knock", "c5_bay"}, {"c5_homes", "c5_bay"}, {"c5_tip", "c5_homes"}}) {
            QuestDef.Objective o = find(cape, QuestDef.Type.INSPECT, s[0]);
            capeOk &= o != null && o.at.startsWith("biome:") && o.at.contains("minecraft:stony_shore") && s[1].equals(o.after);
        }
        JsonObject wc = walk == null ? null : walk.companion;
        boolean walkOk = wc != null && "window_mother".equals(wc.get("npc").getAsString()) && com.rtshop.story.Companions.nightOnly(walk)
                && !com.rtshop.story.Companions.nightOnly(cape) && wc.get("at").getAsString().startsWith("biome:") && wc.getAsJsonObject("lines").has("lost")
                && walk.objectives.stream().anyMatch(o -> o.type == QuestDef.Type.ESCORT) && find(walk, QuestDef.Type.KILL, "minecraft:drowned") != null
                && QuestManager.loaded().npcs.containsKey("window_mother");
        QuestDef.Objective lamp = find(meet, QuestDef.Type.INSPECT, "c5_lamp");
        boolean meetOk = lamp != null && "minecraft:lantern".equals(lamp.use) && meet.sceneDone != null && "storm_eye".equals(meet.sceneDone.get("weather").getAsString())
                && "window_full".equals(meet.sceneDone.get("tune").getAsString()) && byFlag(meet.sceneDone, "ch1_window_open", "ch1_window_dark");
        QuestDef.Objective seal = find(line, QuestDef.Type.INSPECT, "c5_seal"), ink = find(line, QuestDef.Type.INSPECT, "c5_ink");
        boolean lineOk = seal != null && ink != null && "c5_seal".equals(ink.after) && line.choices.size() == 3
                && line.choices.get(0).flags.contains("fin_name_first") && line.choices.get(1).flags.contains("fin_name_given") && line.choices.get(2).flags.contains("fin_name_both")
                && line.choices.get(1).text.contains("{name}") && line.rewardFlags.contains(com.rtshop.story.WindowFigure.REST_FLAG) && line.rewardFlags.contains("ch5_cape_named")
                && line.rewardItems.stream().anyMatch(i -> "rtshop:mothers_letter".equals(i.item)) && byFlag(line.sceneAccept, "ch2_plea_name", "ch2_plea_nico", "ch2_plea_none")
                && byFlag(line.sceneDone, "fin_name_given", "fin_name_both") && then(line.sceneDone) != null && "나래".equals(then(line.sceneDone).get("speaker").getAsString());
        boolean openSet = true;
        for (String id : CAPE_ACT) openSet &= QuestManager.S9_OPEN.contains(id) && qs.containsKey(id);
        SelfTest.check("4.9.0 the cape: four steps on a stony shore (Lea waiting, Gert's knock, Nico counting twelve houses, the window frame and twenty marks of a "
                        + "boat), the one at the window walked home at night as an escort, a lantern in the window calls the storm (the eye is shown on that player's "
                        + "screen, with the tune's raised last note), and inside the eye Lea's sealed letter is opened and Nico fills the empty line (three names to choose)",
                capeOk && walkOk && meetOk && lineOk && openSet, capeOk + "/" + walkOk + "/" + meetOk + "/" + lineOk + "/" + openSet);

        // 앞 장의 선택이 돌아오는 자리
        boolean back = byFlag(qs.get("story_5_02") == null ? null : qs.get("story_5_02").sceneDone, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together")
                && byFlag(qs.get("story_5_03") == null ? null : qs.get("story_5_03").sceneDone, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together")
                && byFlag(q10 == null ? null : q10.sceneDone, "ch4_feigned", "ch4_refused")
                && byFlag(qs.get("story_5_11") == null ? null : qs.get("story_5_11").sceneDone, "fin_erased")
                && byFlag(last == null ? null : last.sceneAccept, "ch3_table_star", "ch3_table_feet", "ch3_table_bread")   // 4.9.1: 부두의 오스카 (3장 식탁) 에 이어
                && byFlag(then(last == null ? null : last.sceneAccept), "fin_forgave")                                            //        장로 (천 년 묵은 재의 한 줄)
                && byFlag(last == null ? null : last.sceneDone, "ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together");
        SelfTest.check("4.9.0 earlier choices come back: what the hero told Lea (lamp, line-up, the dock), the answer beneath the glove (the third line), the line "
                        + "of ash (written on the Chronicle, the Elder at the dock), chapter 1's window (the eye of the storm) and chapter 2's plea (the sealed letter)",
                back, String.valueOf(back));

        // 영어판: 종장의 모든 글
        List<String> missing = new ArrayList<>();
        for (QuestDef q : ch5) Test460.englishOf(q.toJson(), q.id, missing);
        SelfTest.check("4.9.0 the English story table covers every line of the rewritten finale (lines, scenes and their branches, replies, companions, choices and summaries)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));
    }

    // ------------------------------------------------------------------ 고른 것에 따라 달라지는 장면

    private static void scenes(FakePlayer p) {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        QuestDef line = qs.get("story_5_11d"), dock = qs.get("story_5_12"), meet = qs.get("story_5_11c");
        if (line == null || dock == null || meet == null || line.sceneDone == null || dock.sceneDone == null || meet.sceneDone == null) {
            SelfTest.check("4.9.0 the empty line, the dock and the eye of the storm follow what was chosen", false, "no scene");
            return;
        }
        QuestManager.reset(p);
        JsonObject first = QuestManager.sceneFor(p, line.sceneDone), dockNone = QuestManager.sceneFor(p, dock.sceneDone), eyeNone = QuestManager.sceneFor(p, meet.sceneDone);
        QuestManager.setFlag(p, "fin_name_both", true);
        QuestManager.setFlag(p, "ch4_lea_together", true);
        QuestManager.setFlag(p, "ch1_window_open", true);
        JsonObject both = QuestManager.sceneFor(p, line.sceneDone), dockTogether = QuestManager.sceneFor(p, dock.sceneDone), eyeOpen = QuestManager.sceneFor(p, meet.sceneDone);
        QuestManager.reset(p);
        QuestManager.setFlag(p, "fin_name_given", true);
        JsonObject given = QuestManager.sceneFor(p, line.sceneDone);
        JsonObject leaNone = then(dockNone), leaTogether = then(dockTogether), pier = then(leaTogether);
        boolean ok = text(first).contains("갓난아이 하나 · 도담\n") && text(both).contains("도담. 지금은 {name}.") && text(given).contains("갓난아이 하나 · {name}")
                && !both.has("byFlag") && then(both) != null && text(then(both)).contains("끝음을 올리는구나")
                && text(leaNone).contains("떠나려다 말았어") && text(leaTogether).contains("물보라") && pier != null && text(pier).contains("하나 더")
                && "window_full".equals(pier.get("tune").getAsString())
                && text(eyeNone).contains("시들지 않은 얼굴") && text(eyeOpen).contains("창을 열어 두었다") && "storm_eye".equals(eyeOpen.get("weather").getAsString());
        SelfTest.check("4.9.0 the empty line reads the chosen name (Neoul / the current name / both), Ara's last words follow it; Lea's farewell at the dock follows "
                        + "what the hero told her (together → 'Mulmaru'), then Nico counts one more at the end of the pier; the eye of the storm recalls chapter 1's window",
                ok, text(first) + " / " + text(both) + " / " + text(leaNone) + " / " + text(leaTogether) + " / " + text(eyeOpen));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 봉한 편지 · 채운 줄 · 나무 패 · 다섯째 편지

    private static String pages(FakePlayer p, String item) {
        JsonObject r = com.rtshop.story.Readables.build(p, item);
        StringBuilder sb = new StringBuilder();
        if (r != null && r.has("pages")) for (JsonElement e : r.getAsJsonArray("pages")) sb.append(e.getAsJsonObject().get("text").getAsString()).append('\n');
        return sb.toString();
    }

    private static void readables(FakePlayer p) {
        Item letter = ForgeRegistries.ITEMS.getValue(new ResourceLocation("rtshop", "mothers_letter"));
        boolean item = letter != null && letter != net.minecraft.world.item.Items.AIR;
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_11c");
        String before = pages(p, "rtshop:mothers_letter"), rollBefore = pages(p, "rtshop:nameless_list"), tokenBefore = pages(p, "rtshop:wooden_token");
        QuestManager.forceComplete(p, "story_5_11d");
        QuestManager.setFlag(p, "fin_name_both", true);
        String after = pages(p, "rtshop:mothers_letter"), roll = pages(p, "rtshop:nameless_list"), token = pages(p, "rtshop:wooden_token");
        boolean read = !before.contains("도담") && after.contains("이 아이를 맞는 이에게") && after.contains("끝을 올리면 배가 돌아온다고요") && after.contains("「전함」")
                && !rollBefore.contains("도담. 지금은") && roll.contains("도담. 지금은") && !tokenBefore.contains("나래의 아이") && token.contains("물보라 곶, 끝 집 나래의 아이");
        QuestManager.forceComplete(p, "story_5_12");
        QuestManager.setFlag(p, "ch1_letter_boat", true);
        String letters = pages(p, "rtshop:matron_letter"), last = pages(p, "rtshop:chronicle_last_page");
        boolean nico = letters.contains("그 작은 배 얘기") && letters.contains("이름이 둘이 됐어요") && !letters.contains("이제 도담이래요") && letters.contains("다녀왔어요. 다녀올게요.")
                && last.contains("물보라 곶, 열두 집");
        SelfTest.check("4.9.0 the sealed letter is an item to keep (Ara's letter, the back page of twelve houses, where the original went); the nameless roll gains its "
                        + "filled line with the chosen name, the wooden token its last page, the Chronicle's last page the cape, and Nico's fifth letter to the matron "
                        + "answers the line added at the end of chapter 1",
                item && read && nico, item + "/" + read + "/" + nico);
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 돌아오는 대화 · 합쳐진 ID

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = com.rtshop.story.Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static void talks(FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_11d");
        QuestManager.setFlag(p, "fin_name_first", true);
        QuestManager.setFlag(p, "fin_forgave", true);
        List<String> isa = topics(p, "quest_order_archivist"), osc = topics(p, "shop_fisher"), erw = topics(p, "quest_order_elder"), rorEarly = topics(p, "quest_order_captain");
        QuestManager.forceComplete(p, "story_5_12");
        List<String> ror = topics(p, "quest_order_captain");
        QuestManager.setFlag(p, "fin_forgave", false);
        QuestManager.setFlag(p, "fin_erased", true);
        List<String> erwErased = topics(p, "quest_order_elder");
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_08a");
        String seated = com.rtshop.story.Dialogue.buildForTest(p, "quest_order_elder").get("greet").getAsString();
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_08");
        com.google.gson.JsonObject stillGone = com.rtshop.story.Dialogue.buildForTest(p, "quest_order_elder");
        QuestManager.setFlag(p, "erwin_betrayal", true);
        boolean gone = com.rtshop.story.Dialogue.buildForTest(p, "quest_order_elder").has("absent");
        boolean ok = isa.contains("ch5_cape") && isa.contains("ch5_name_first") && !isa.contains("ch5_name_both") && osc.contains("ch5_window")
                && erw.contains("ch5_sea") && !erw.contains("ch5_door") && erwErased.contains("ch5_door") && !rorEarly.contains("ch5_count") && ror.contains("ch5_count")
                && (seated.contains("서 있을 힘이 없네") || seated.toLowerCase(java.util.Locale.ROOT).contains("strength")) && gone && stillGone != null;
        SelfTest.check("4.9.0 the cape comes back in talk: Isabel on Mulmaru and the chosen name, Oscar on the song at the window, the Elder on the sea (or through "
                        + "the cellar door), Roran's 'all present' after the dock; the Elder sits back in his place once Isabel is carried out of the arena",
                ok, "isa " + isa + " · osc " + osc.contains("ch5_window") + " · erw " + erw + "/" + erwErased + " · ror " + rorEarly.contains("ch5_count") + "/" + ror.contains("ch5_count")
                        + " · seated '" + seated + "' gone " + gone);
        SelfTest.check("4.9.0 old quest ids left in saved settings follow their merge (5_05 → 5_04 · 5_07 → 5_06 · 5_09 → 5_10; chapter 4's merges still work)",
                "story_5_04".equals(QuestManager.mergedInto("story_5_05")) && "story_5_06".equals(QuestManager.mergedInto("story_5_07"))
                        && "story_5_10".equals(QuestManager.mergedInto("story_5_09")) && "story_4_10a".equals(QuestManager.mergedInto("story_4_10b"))
                        && "story_5_08".equals(QuestManager.mergedInto("story_5_08")),
                QuestManager.mergedInto("story_5_09") + " " + QuestManager.mergedInto("story_4_10b"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 새 장치

    private static void systems(FakePlayer p) {
        float[] full = com.rtshop.story.Tunes.of("window_full"), six = com.rtshop.story.Tunes.of("window");
        boolean tune = full != null && six != null && full.length == six.length + 1 && full[full.length - 1] > six[six.length - 1];
        for (int i = 0; tune && i < six.length; i++) tune = full[i] == six[i];
        String here = p.level().getBiome(p.blockPosition()).unwrapKey().map(k -> k.location().toString()).orElse("");
        boolean biome = !here.isEmpty() && QuestManager.atStructure(p, "biome:rtshop:no_such_biome," + here) && QuestManager.atStructure(p, "biome:" + here)
                && !QuestManager.atStructure(p, "biome:rtshop:no_such_biome,rtshop:nor_this") && !QuestManager.atStructure(p, "biome:,");
        boolean look = com.rtshop.npc.NpcLooks.ALL.contains("window_mother") && "window_mother".equals(com.rtshop.npc.NpcLooks.lookOf("quest_window_mother"))
                && com.rtshop.npc.NpcLooks.quadsOf("window_mother") > 50 && "nico".equals(com.rtshop.npc.NpcLooks.lookOf("quest_nico"));
        SelfTest.check("4.9.0 new pieces: the cape's tune keeps the six notes and raises the last one, a spot may name several biomes (any of them), and the one at "
                        + "the window has her own look (a stony-shore fisherwoman; story people missing from an older npc_looks.json fall back to their default look)",
                tune && biome && look, tune + "/" + biome + " (" + here + ")/" + look);
    }

    // ------------------------------------------------------------------ 진행도 옮기기 (story_v17)

    private static List<String> liveOldKeys(String qid) {
        List<String> keys = new ArrayList<>();
        for (String k : QuestManager.S9_OLD.get(qid)) {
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
        // 가: 이그니스 뒤 옛 5_09 (아르덴의 말) 를 받아 둔 채 — 내려놓고, 새 구출은 끝낸 것으로, 다음은 셋째 줄
        QuestManager.reset(p);
        QuestData.Progress pr = QuestManager.progressOf(p);
        before(pr, "story_5_08a");
        pr.completed.add("story_5_08");
        pr.active.put("story_5_09", new int[]{0});
        boolean did = QuestManager.migrateStory17(p), again = QuestManager.migrateStory17(p);
        boolean a = did && !again && !pr.active.containsKey("story_5_09") && pr.completed.contains("story_5_08a")
                && QuestManager.isAvailable(p, QuestManager.loaded().quests.get("story_5_10")) && QuestManager.hasFlag(p, "story_v17");
        // 나: 옛 5_09 를 끝내고 셋째 줄 (5_10) 을 하던 사람 — 이사벨과 읽기는 끝낸 것으로, 장로와의 대화는 그대로
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        before(pr, "story_5_10");
        pr.completed.remove("story_5_08a");
        pr.completed.add("story_5_09");
        pr.active.put("story_5_10", new int[]{1});
        QuestManager.migrateStory17(p);
        QuestDef third = QuestManager.loaded().quests.get("story_5_10");
        int[] t = pr.active.get("story_5_10");
        boolean b = t != null && third != null && t.length == third.objectives.size() && t[0] >= third.objectives.get(0).count && t[1] == 1
                && pr.completed.contains("story_5_08a");
        // 다: 옛 잉크 점 (5_04) 을 하던 사람 — 본 흔적 · 잡은 수는 그대로, 방벽 밑의 재는 새로
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        before(pr, "story_5_04");
        List<String> keys = liveOldKeys("story_5_04");   // 이 서버의 모드로 남는 옛 목표만 (진행 칸은 불러온 목표만큼)
        int[] old = new int[keys.size()];
        for (int i = 0; i < old.length; i++) old[i] = keys.get(i).startsWith("KILL") ? 2 : 1;
        pr.active.put("story_5_04", old);
        QuestManager.migrateStory17(p);
        QuestDef dots = QuestManager.loaded().quests.get("story_5_04");
        int[] d = pr.active.get("story_5_04");
        boolean c = d != null && dots != null && d.length == dots.objectives.size() && keys.size() == 4;
        for (int j = 0; c && j < dots.objectives.size(); j++) {
            QuestDef.Objective ob = dots.objectives.get(j);
            String id = ob.target.contains("@") ? ob.target.substring(0, ob.target.indexOf('@')) : ob.target;
            int i = keys.indexOf(ob.type.name() + "|" + id);
            c = i >= 0 ? d[j] == old[i] : d[j] == 0 && id.equals("c5_ash");   // 본 점 · 잡은 수는 그대로, 방벽 밑의 재만 새로
        }
        // 라: 종장을 끝낸 사람 — 끝낸 것은 그대로, 곶의 막 넷은 열어 둔다 (어머니는 아직 쉬지 않음)
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        pr.flags.add("story_done");
        for (QuestDef q : QuestManager.loaded().quests.values()) if (q.id.startsWith("story_") && !QuestManager.S9_OPEN.contains(q.id) && !q.id.equals("story_5_08a")) pr.completed.add(q.id);
        pr.completed.addAll(List.of("story_5_05", "story_5_07", "story_5_09"));
        QuestManager.migrateStory17(p);
        boolean openCape = true;
        for (String id : CAPE_ACT) openCape &= !pr.completed.contains(id);
        boolean e = openCape && pr.completed.contains("story_5_08a") && QuestManager.isAvailable(p, QuestManager.loaded().quests.get("story_5_11a"))
                && !QuestManager.hasFlag(p, com.rtshop.story.WindowFigure.REST_FLAG);
        // 마: 아주 옛 저장 (3.39 전에 종장을 끝냄) 을 옮겨도 곶의 막은 열어 둔다
        QuestManager.reset(p);
        pr = QuestManager.progressOf(p);
        for (String f : List.of("story_v4", "story_v5", "story_v6", "story_v7", "story_done")) pr.flags.add(f);
        QuestManager.migrateStory8(p);
        boolean ancient = pr.completed.contains("story_5_12") && !pr.completed.contains("story_5_11a") && !pr.completed.contains("story_5_11d")
                && !QuestManager.hasFlag(p, com.rtshop.story.WindowFigure.REST_FLAG);
        SelfTest.check("4.9.0 moving an old save onto the rewritten finale (once): a merged quest in hand is put down and the new rescue counts as done after Ignis; "
                        + "Arden's words already read count inside 'The Erased Third Line'; progress in 'Ink Dots' moves goal by goal (the ash is new); a finished "
                        + "finale stays finished but the cape is left open (the one at the window rests only after the empty line), even for very old saves",
                a && b && c && e && ancient, a + "/" + b + " " + java.util.Arrays.toString(t) + "/" + c + " " + java.util.Arrays.toString(d) + "/" + e + "/" + ancient);
        QuestManager.reset(p);
    }
}
