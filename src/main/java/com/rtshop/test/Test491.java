package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 4.9.1 자체 점검 — 12-11 16:44 「모든 작업이 완벽하게 완료되었는지 확인해줘」 에서 찾은 종장의 빠진 곳 (docs/story_s5_ch5_plan.md 와 맞춤):
 * 이어지는 장면 ("then") 도 저마다 byFlag 로 갈림 (QuestManager.sceneFor) · 곶과 빈 줄에서 레아에게 한 말 · 계단의 장로 (장갑 아래의 대답) · 부두의 오스카 (3장 식탁) ·
 * 폭풍의 눈의 창 문구 · 곶에 남는 레아 · 스킬라 숨은 이야기 끝의 마지막 마중 · 레아 · 니코 · 하루의 대화 · 영어판.
 */
final class Test491 {
    private Test491() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.1 (12-11 16:44 'check that everything is perfectly finished' — the finale's missing returns filled in)");
        UUID id = UUID.nameUUIDFromBytes("rtshop:t491_hero".getBytes(StandardCharsets.UTF_8));
        FakePlayer p = FakePlayerFactory.get(level, new GameProfile(id, "t491_hero"));
        try {
            chains(p);
            returns(p);
            talks(p);
            english();
        } finally {
            QuestManager.reset(p);
        }
    }

    private static String text(JsonObject o) {
        return o != null && o.has("text") ? o.get("text").getAsString() : "";
    }

    private static String speaker(JsonObject o) {
        return o != null && o.has("speaker") ? o.get("speaker").getAsString() : "";
    }

    private static JsonObject then(JsonObject o) {
        return o != null && o.has("then") && o.get("then").isJsonObject() ? o.getAsJsonObject("then") : null;
    }

    private static boolean noBranch(JsonObject o) {
        for (JsonObject c = o; c != null; c = then(c)) if (c.has("byFlag")) return false;
        return true;
    }

    private static JsonObject scene(FakePlayer p, String quest, boolean done, String... flags) {
        QuestDef q = QuestManager.loaded().quests.get(quest);
        JsonObject s = q == null ? null : done ? q.sceneDone : q.sceneAccept;
        if (s == null) return null;
        QuestManager.reset(p);
        for (String f : flags) QuestManager.setFlag(p, f, true);
        JsonObject out = QuestManager.sceneFor(p, s);
        QuestManager.reset(p);
        return out;
    }

    // ------------------------------------------------------------------ 이어지는 장면의 갈래

    private static void chains(FakePlayer p) {
        JsonObject dockNone = scene(p, "story_5_12", false), dockBoth = scene(p, "story_5_12", false, "ch3_table_bread", "fin_forgave"),
                dockStar = scene(p, "story_5_12", false, "ch3_table_star", "fin_erased");
        boolean dock = dockNone != null && speaker(dockNone).equals("어부 오스카") && text(dockNone).contains("배가 다 들어오지")
                && text(then(dockNone)).contains("문틈으로") && text(dockBoth).contains("빵을 구워 왔소") && speaker(then(dockBoth)).equals("부두 끝")
                && text(then(dockBoth)).contains("처음으로 바다를 본다") && text(dockStar).contains("우리가 귀항했소") && text(then(dockStar)).contains("문틈으로")
                && noBranch(dockNone) && noBranch(dockBoth);
        JsonObject letter = scene(p, "story_5_11d", false, "ch2_plea_nico", "ch4_lea_together"), letterNone = scene(p, "story_5_11d", false);
        boolean seal = letter != null && speaker(letter).equals("니코") && text(then(letter)).contains("처음부터 내 가방에")
                && text(letterNone).contains("눈이 지나가기 전에요") && text(then(letterNone)).contains("무게가 없는데 무거웠어") && noBranch(letter);
        JsonObject stairs = scene(p, "story_5_11", true, "fin_erased", "ch4_refused"), stairsNone = scene(p, "story_5_11", true, "fin_forgave");
        boolean down = stairs != null && text(stairs).contains("그가 지운 사람들") && text(then(stairs)).contains("놓아줄 차례")
                && text(stairsNone).startsWith("에르윈") && text(then(stairsNone)).contains("아무 말 없이") && noBranch(stairs);
        SelfTest.check("4.9.1 scenes that follow one another branch on their own (each 'then' scene follows its own choice): at the dock Oscar recalls the "
                        + "captain's table (chapter 3) and then the Elder at the pier or behind the door (the line of ash); before the letter, the plea of chapter 2 "
                        + "then Lea's words (chapter 4); after the line of ash, the Elder on the stairs follows the answer beneath the glove",
                dock && seal && down, dock + "/" + seal + "/" + down + " · " + text(dockBoth) + " / " + text(then(dockBoth)));
    }

    // ------------------------------------------------------------------ 안대로 돌아오는 곳

    private static void returns(FakePlayer p) {
        JsonObject fire = scene(p, "story_5_11a", true, "ch4_lea_quiet"), fireNone = scene(p, "story_5_11a", true),
                eye = scene(p, "story_5_11c", true, "ch1_window_dark"), eyeOpen = scene(p, "story_5_11c", true, "ch1_window_open"),
                quietEnd = scene(p, "story_5_12", true, "ch4_lea_quiet");
        boolean cape = fire != null && text(fire).contains("담요") && text(fireNone).contains("처음 와 봐") && speaker(fire).equals("조사대원 레아");
        boolean window = eye != null && text(eye).contains("그날 끈 등불을, 오늘은 켜서 걸었다") && text(eyeOpen).contains("그날처럼 창을 열어 두었다");
        boolean lea = quietEnd != null && text(then(quietEnd)).contains("그날 저울 앞에서 못 한 말을, 당신이 그제야 한다") && text(then(then(quietEnd))).contains("하나 더");
        JsonObject steps = scene(p, "story_4_29", true, "ch4_lea_absolve"), stepsNone = scene(p, "story_4_29", true);
        boolean lamp = steps != null && text(then(steps)).contains("등불이 다시 켜질 때까지") && then(stepsNone) == null && "window".equals(steps.get("tune").getAsString());
        QuestDef six = QuestManager.loaded().quests.get("hidden_scylla_6");
        boolean scylla = six == null;   // 숨은 이야기가 없는 서버면 건너뜀
        if (six != null) {
            JsonObject sw = scene(p, "hidden_scylla_6", true, "ch5_cape_named"), sn = scene(p, "hidden_scylla_6", true);
            scylla = sw != null && text(then(sw)).contains("마지막 마중") && text(then(sw)).contains("등대 앞에") && then(sn) == null && noBranch(sw);
        }
        SelfTest.check("4.9.1 what the plans promised comes back where they said: Lea by the fire on the cape (chapter 4's answer), the eye of the storm in chapter 1's "
                        + "own words (the window left open / the lamp put out, now lit), the hero finally saying what was left unsaid at the scale when Lea stays at "
                        + "the cape, the admiral's last welcome at the end of the hidden Scylla story for those who went to the cape, and Lea on the archive steps "
                        + "when the lamp goes out (chapter 4's own plan)",
                cape && window && lea && scylla && lamp, cape + "/" + window + "/" + lea + "/" + scylla + "/" + lamp);
    }

    // ------------------------------------------------------------------ 레아 · 니코 · 하루의 대화

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = com.rtshop.story.Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    private static void talks(FakePlayer p) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_11d");
        QuestManager.setFlag(p, "ch4_lea_quiet", true);
        List<String> rorBefore = topics(p, "quest_order_captain"), lorBefore = topics(p, "shop_restaurant"), haruNoSeed = topics(p, "attendance");
        QuestManager.forceComplete(p, "story_5_12");
        QuestManager.setFlag(p, "scylla_seed", true);
        List<String> ror = topics(p, "quest_order_captain"), lor = topics(p, "shop_restaurant"), haru = topics(p, "attendance");
        boolean ok = !rorBefore.contains("ch5_lea_quiet") && ror.contains("ch5_lea_quiet") && !ror.contains("ch5_lea_together")
                && !lorBefore.contains("ch5_nico_letter") && lor.contains("ch5_nico_letter") && !haruNoSeed.contains("ch5_ledger") && haru.contains("ch5_ledger");
        SelfTest.check("4.9.1 Lea and Nico come back in everyday talk after the dock — Roran on where Lea went (by what the hero told her), Lorenzo on Nico's letter — "
                        + "and Haru writes the storm's small boat into his arrivals ledger for those who began the Scylla story",
                ok, "roran " + rorBefore.contains("ch5_lea_quiet") + ">" + ror.contains("ch5_lea_quiet") + " · lorenzo " + lor.contains("ch5_nico_letter")
                        + " · haru " + haruNoSeed.contains("ch5_ledger") + ">" + haru.contains("ch5_ledger"));
        QuestManager.reset(p);
    }

    // ------------------------------------------------------------------ 영어판

    private static void english() {
        Map<String, QuestDef> qs = QuestManager.loaded().quests;
        List<String> missing = new ArrayList<>();
        for (QuestDef q : qs.values()) if (q.id.startsWith("story_5_") || q.id.equals("hidden_scylla_6") || q.id.equals("story_4_29")) Test460.englishOf(q.toJson(), q.id, missing);
        SelfTest.check("4.9.1 the English story table covers the new lines too (the finale and the end of the hidden Scylla story)",
                missing.isEmpty(), missing.size() + " missing " + (missing.size() > 4 ? missing.subList(0, 4) : missing));
    }
}
