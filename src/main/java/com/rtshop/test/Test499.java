package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.Dialogue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.9.9 자체 점검 (서버) — 사용자 12-13 12:03 「힐데를 마을 어디에 배치해야 할까?」 → 12:06 「그렇게 해줘」:
 * 끝 장면에서 힐데가 다음 원정지로 떠났거나 (ch4_lea_absolve) 곶에 남은 (ch4_lea_quiet) 사람에게는 마을의 힐데가 자리를 비운 것으로 보인다.
 * 훈련장에서 신입을 가르치는 끝 (ch4_lea_together) 과 끝 장면 전에는 그대로 서 있다. 로란 · 니코의 말도 그에 맞춘다.
 */
final class Test499 {
    private Test499() {
    }

    private static final String[] FLAGS = {"ch4_lea_absolve", "ch4_lea_quiet", "ch4_lea_together"};

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.9 (12-13: Hilde is away from town for those whose ending sent her on or left her at the cape)");
        FakePlayer p = Test398.fresh(level, "t499_hilde");
        try {
            away(p);
        } finally {
            QuestManager.reset(p);
        }
    }

    private static List<String> topics(FakePlayer p, String npc) {
        List<String> out = new ArrayList<>();
        JsonObject d = Dialogue.buildForTest(p, npc);
        if (d != null && d.has("topics")) for (JsonElement e : d.getAsJsonArray("topics")) out.add(e.getAsJsonObject().get("id").getAsString());
        return out;
    }

    /** 그 NPC 의 일상 이야기 (지금 이 사람에게 나올 수 있는 말 모두). */
    private static String chatter(FakePlayer p, String npc) {
        JsonObject d = Dialogue.buildForTest(p, npc);
        if (d == null || !d.has("topics")) return "";
        for (JsonElement e : d.getAsJsonArray("topics")) {
            JsonObject t = e.getAsJsonObject();
            if ("_chatter".equals(t.get("id").getAsString()) && t.has("pool")) return t.getAsJsonArray("pool").toString();
        }
        return "";
    }

    private static void ending(FakePlayer p, String flag, boolean done) {
        QuestManager.reset(p);
        QuestManager.forceCompleteChain(p, "story_5_11d");
        for (String f : FLAGS) QuestManager.setFlag(p, f, f.equals(flag));
        if (done) QuestManager.forceComplete(p, "story_5_12");
    }

    private static void away(FakePlayer p) {
        // 끝 장면 전: 무엇을 골랐든 마을에 있다
        ending(p, "ch4_lea_absolve", false);
        boolean before = Dialogue.absentText(p, "quest_lea") == null && !Dialogue.hiddenFor(p, "quest_lea")
                && topics(p, "quest_order_captain").contains("ch4_lea_absolve") && chatter(p, "quest_nico").contains("오늘도 나보다");
        // 「다음 원정지로 떠났다」
        ending(p, "ch4_lea_absolve", true);
        String gone = Dialogue.absentText(p, "quest_lea");
        List<String> rorGone = topics(p, "quest_order_captain");
        String nicoGone = chatter(p, "quest_nico");
        boolean goneOk = gone != null && gone.contains("원정지") && Dialogue.hiddenFor(p, "quest_lea") && topics(p, "quest_lea").isEmpty()
                && rorGone.contains("ch5_lea_absolve") && !rorGone.contains("ch4_lea_absolve")
                && nicoGone.contains("먼저 갔어") && !nicoGone.contains("오늘도 나보다") && !nicoGone.contains("곶에 힐데");
        // 「곶에 남았다」
        ending(p, "ch4_lea_quiet", true);
        String cape = Dialogue.absentText(p, "quest_lea");
        List<String> rorCape = topics(p, "quest_order_captain");
        String nicoCape = chatter(p, "quest_nico");
        boolean capeOk = cape != null && cape.contains("곶") && Dialogue.hiddenFor(p, "quest_lea")
                && rorCape.contains("ch5_lea_quiet") && !rorCape.contains("ch4_lea_quiet")
                && nicoCape.contains("곶에 힐데") && !nicoCape.contains("오늘도 나보다") && !nicoCape.contains("먼저 갔어");
        // 「훈련장에서 신입을 가르친다」: 그대로 있다
        ending(p, "ch4_lea_together", true);
        List<String> rorStay = topics(p, "quest_order_captain");
        String nicoStay = chatter(p, "quest_nico");
        boolean stayOk = Dialogue.absentText(p, "quest_lea") == null && !Dialogue.hiddenFor(p, "quest_lea") && !topics(p, "quest_lea").isEmpty()
                && rorStay.contains("ch5_lea_together") && rorStay.contains("ch4_lea_together")
                && nicoStay.contains("오늘도 나보다") && !nicoStay.contains("먼저 갔어") && !nicoStay.contains("곶에 힐데");
        SelfTest.check("4.9.9 Hilde in town follows the ending: before the last quest she is there whatever was chosen; if she went on to the next expedition or stayed at the cape "
                        + "her spot is empty for that player (hidden, one line about where she went, no topics), Roran drops his Chapter 4 line about her at the training ground "
                        + "and Nico talks about her being away; if she trains the recruits she stays and they talk as before",
                before && goneOk && capeOk && stayOk,
                "before " + before + " · gone " + goneOk + " [" + gone + "] " + rorGone.contains("ch4_lea_absolve") + " · cape " + capeOk + " [" + cape + "] · stay " + stayOk);
    }
}
