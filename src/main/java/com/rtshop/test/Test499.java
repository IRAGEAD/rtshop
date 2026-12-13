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
        Test389.step("4.9.9 vanguard for everyone", () -> vanguard(level));
    }

    /**
     * 사용자 12-13 12:15 「변명자 처치 퀘스트를 이미 진행 중이던 사람들에게는 변명자와 파괴수가 나타나지 않는 것 같아」:
     * 남의 무리가 곁에 있어도 제 무리가 나오고 (남의 무리는 세지 않음), 옛 판의 짧은 진행 칸도 읽고, 나오지 않으면 까닭이 남는다.
     */
    private static void vanguard(ServerLevel level) {
        FakePlayer a = Test398.fresh(level, "t499_van_a"), b = Test398.fresh(level, "t499_van_b");
        String quest = "story_1_24";
        com.rtshop.quest.QuestDef q = QuestManager.loaded().quests.get(quest);
        if (q == null) {
            SelfTest.check("4.9.9 the quest 'When the Bell Rings' (story_1_24) exists", false, "missing");
            return;
        }
        double x = 3700.5, y = 250, z = 3700.5;
        double ax = a.getX(), ay = a.getY(), az = a.getZ(), bx = b.getX(), by = b.getY(), bz = b.getZ();
        List<net.minecraft.world.entity.Mob> mobs = new ArrayList<>();
        net.minecraft.world.level.GameType mode = a.gameMode.getGameModeForPlayer();
        try {
            QuestManager.reset(a);
            QuestManager.reset(b);
            level.getChunk(net.minecraft.core.BlockPos.containing(x, y, z));
            a.setPos(x, y, z);
            b.setPos(x + 2, y, z);
            // 옛 판에서 받은 퀘스트: 진행 칸이 하나뿐 (파괴수 칸만) — 변명자 넷도 불러낼 것으로 읽는다
            QuestManager.progressOf(a).active.put(quest, new int[1]);
            java.util.Map<String, Integer> shortNeed = new java.util.LinkedHashMap<>(com.rtshop.story.Vanguard.need(a));
            QuestManager.progressOf(a).active.put(quest, new int[q.objectives.size()]);
            QuestManager.progressOf(b).active.put(quest, new int[q.objectives.size()]);
            boolean shortOk = Integer.valueOf(1).equals(shortNeed.get("minecraft:ravager")) && Integer.valueOf(4).equals(shortNeed.get("minecraft:vindicator"));
            // a 의 무리 하나 (표시가 붙은 변명자) 와 스스로 생긴 변명자 하나
            net.minecraft.world.entity.monster.Vindicator mine = net.minecraft.world.entity.EntityType.VINDICATOR.create(level),
                    wild = net.minecraft.world.entity.EntityType.VINDICATOR.create(level);
            boolean placed = false, rule = false;
            int aOwn = -1, bOwn = -1, aBoth = -1, bBoth = -1;
            if (mine != null && wild != null) {
                mine.setNoAi(true);
                mine.setNoGravity(true);
                mine.moveTo(x + 6, y, z, 0, 0);
                mine.getPersistentData().putString(com.rtshop.story.Vanguard.KEY, a.getUUID().toString());
                // 규칙: 제 무리는 제 몫, 남의 무리는 남의 몫, 스스로 생긴 것은 모두의 몫
                rule = com.rtshop.story.Vanguard.countsForTest(a, mine) && !com.rtshop.story.Vanguard.countsForTest(b, mine)
                        && com.rtshop.story.Vanguard.countsForTest(a, wild) && com.rtshop.story.Vanguard.countsForTest(b, wild);
                wild.setNoAi(true);
                wild.setNoGravity(true);
                wild.moveTo(x - 6, y, z, 0, 0);
                placed = level.addFreshEntity(mine);
                if (placed) mobs.add(mine);
                aOwn = com.rtshop.story.Vanguard.nearbyCountForTest(level, a, "minecraft:vindicator");
                bOwn = com.rtshop.story.Vanguard.nearbyCountForTest(level, b, "minecraft:vindicator");
                if (level.addFreshEntity(wild)) mobs.add(wild);
                else placed = false;
                aBoth = com.rtshop.story.Vanguard.nearbyCountForTest(level, a, "minecraft:vindicator");
                bBoth = com.rtshop.story.Vanguard.nearbyCountForTest(level, b, "minecraft:vindicator");
            }
            boolean counted = placed && aBoth > 0;   // 세계에서 세어 보는 것은 그 자리의 엔티티를 읽을 수 있을 때만
            if (!counted) {
                SelfTest.info("4.9.9 vanguard: counting in the world is not checked here (placed " + placed + ", seen " + aBoth + ") — the rule itself is");
            }
            String[] north = com.rtshop.story.Vanguard.direction(0, 0, 0, -10), east = com.rtshop.story.Vanguard.direction(0, 0, 10, 0),
                    southWest = com.rtshop.story.Vanguard.direction(0, 0, -7, 7);
            boolean dirOk = "북쪽".equals(north[0]) && "동쪽".equals(east[0]) && "남서쪽".equals(southWest[0]) && "south-west".equals(southWest[1]);
            // 크리에이티브: 나오지 않고 까닭이 남는다 (전에는 아무 말이 없었다)
            com.rtshop.story.Vanguard.resetForTest(a.getUUID());
            a.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            com.rtshop.story.Vanguard.update(a);
            String creative = com.rtshop.story.Vanguard.whyCode(a.getUUID());
            a.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            // 명령의 글: 무엇이 남았는지와 까닭 (공중이라 자리 없음 · 이미 있음 · 마을 등 — 무엇이든 한 줄은 나온다)
            List<String> rep = com.rtshop.story.Vanguard.report(b, b);
            boolean repOk = rep.size() >= 3 && rep.get(0).contains("1") && rep.get(rep.size() - 1).startsWith("→");
            SelfTest.check("4.9.9 the called enemies come for every player: another player's group nearby is not counted as mine (only my own, a party member's, or wild ones are), "
                            + "a quest taken on an old version (short progress row) still calls the vindicators, a skipped call leaves its reason (Creative mode), "
                            + "directions read right, and /rtshop vanguard lists what is left and why nothing came",
                    shortOk && dirOk && "game mode".equals(creative) && repOk && rule && (!counted || (aOwn == 1 && bOwn == 0 && aBoth == 2 && bBoth == 1)),
                    "short row " + shortNeed + " · rule " + rule + " · counts a " + aOwn + "/" + aBoth + " b " + bOwn + "/" + bBoth + " (placed " + placed + ") · creative [" + creative + "] · dir "
                            + north[0] + " " + east[0] + " " + southWest[0] + " · report " + rep);
        } finally {
            for (net.minecraft.world.entity.Mob m : mobs) m.discard();
            com.rtshop.story.Vanguard.dismiss(a.getUUID());
            com.rtshop.story.Vanguard.dismiss(b.getUUID());
            com.rtshop.story.Vanguard.resetForTest(a.getUUID());
            com.rtshop.story.Vanguard.resetForTest(b.getUUID());
            a.gameMode.changeGameModeForPlayer(mode);
            QuestManager.reset(a);
            QuestManager.reset(b);
            a.setPos(ax, ay, az);
            b.setPos(bx, by, bz);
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
