package com.rtshop.test;

import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.Vanguard;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.util.FakePlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.9.6 자체 점검 (서버) — 12-12 20:36 「잿빛 무리가 제대로 나오지 않아. 이런 형식의 퀘스트에 이런 문제가 없도록 해줘」:
 * 습격 · 맨션에서만 나오는 우민을 잡으라는 목표는 모두 불러낸다 (앞의 목표를 다 한 뒤, 구조물 목표가 있으면 그 곁에서),
 * 나무 아래도 땅 위로 치고, 지붕 아래 · 건물 안이면 같은 층에서 보이는 자리에 불러낸다.
 */
final class Test496 {
    private Test496() {
    }

    private static final int X = 3560, Y = 210, Z = 3560;

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.6 (12-12 evening: quests that summon raid illagers — the Ashen Band and every quest of that kind)");
        FakePlayer p = Test398.fresh(level, "t496_summon");
        Map<String, int[]> keep = new LinkedHashMap<>(QuestManager.progressOf(p).active);
        try {
            QuestManager.progressOf(p).active.clear();
            needs(p);
        } finally {
            QuestManager.progressOf(p).active.clear();
            QuestManager.progressOf(p).active.putAll(keep);
        }
        room(level, p);
        talk(level);
    }

    /** 12-12 20:25 「니코와 레아에게 말을 걸 때 무슨 일이세요가 아닌 각자의 캐릭터에 맞는 대사가 나오게 … 일상적인 대화 기능도」. */
    private static void talk(ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t496_talk");
        String[] flags = {"ch1_nico_named", "story_ch1_done", "story_ch2_done", "story_ch3_done", "ch4_jar_mark", "story_ch4_done", "story_done", "clue_scale_open", "clue_cape_tablet"};
        double roll = com.rtshop.story.Dialogue.forcedRoll;
        try {
            for (String f : flags) QuestManager.setFlag(p, f, false);
            com.rtshop.story.Dialogue.forcedRoll = 0.99;   // 가끔 나오는 인사는 빼고
            com.google.gson.JsonObject n0 = com.rtshop.story.Dialogue.buildForTest(p, "quest_nico"), h0 = com.rtshop.story.Dialogue.buildForTest(p, "quest_lea");
            String gn0 = n0.get("greet").getAsString(), gh0 = h0.get("greet").getAsString();
            int tn = n0.getAsJsonArray("topics").size(), th = h0.getAsJsonArray("topics").size();
            QuestManager.setFlag(p, "story_ch2_done", true);
            String gn2 = com.rtshop.story.Dialogue.buildForTest(p, "quest_nico").get("greet").getAsString();
            QuestManager.setFlag(p, "clue_cape_tablet", true);
            com.google.gson.JsonObject h4 = com.rtshop.story.Dialogue.buildForTest(p, "quest_lea");
            String gh4 = h4.get("greet").getAsString(), topics4 = h4.getAsJsonArray("topics").toString();
            SelfTest.check("4.9.6 Nico and Hilde greet in their own voices instead of the shop default 「무슨 일이세요?」, the greeting follows the story "
                            + "(Nico counts twice after Chapter 2; Hilde can face you after reading her grandfather's name), and like other NPCs they have small talk and topics",
                    !"무슨 일이세요?".equals(gn0) && gn0.contains("밥은 먹었어") && gh0.contains("또 너야") && gn2.contains("몇 번 셌어") && gh4.contains("할아버지 이름 앞에서")
                            && tn >= 3 && th >= 3 && topics4.contains("지크문트의 빚") && !topics4.contains("\"할아버지\""),
                    "nico " + gn0 + " → " + gn2 + " · hilde " + gh0 + " → " + gh4 + " · topics " + tn + "/" + th);
        } finally {
            com.rtshop.story.Dialogue.forcedRoll = roll;
            for (String f : flags) QuestManager.setFlag(p, f, false);
        }
    }

    private static int[] fresh(FakePlayer p, String quest) {
        QuestDef q = QuestManager.loaded().quests.get(quest);
        if (q == null) return null;
        int[] pg = new int[q.objectives.size()];
        QuestManager.progressOf(p).active.put(quest, pg);
        return pg;
    }

    private static int index(String quest, QuestDef.Type type) {
        QuestDef q = QuestManager.loaded().quests.get(quest);
        if (q == null) return -1;
        for (int i = 0; i < q.objectives.size(); i++) if (q.objectives.get(i).type == type) return i;
        return -1;
    }

    private static void needs(FakePlayer p) {
        // 1장 「종이 울리면」: 처음부터 파괴수 1 · 변명자 4
        int[] bell = fresh(p, "story_1_24");
        String bellNeeds = String.valueOf(Vanguard.needs(p));
        boolean bellOk = bell != null && Integer.valueOf(1).equals(Vanguard.need(p).get("minecraft:ravager")) && Integer.valueOf(4).equals(Vanguard.need(p).get("minecraft:vindicator"));
        QuestManager.progressOf(p).active.remove("story_1_24");
        // 1장 「깃발에 적힌 노래」: 전초기지를 찾은 뒤에 잿빛 무리 (약탈자) 6 — 전초기지 곁에서
        int[] flag = fresh(p, "story_1_08");
        int before = Vanguard.needs(p).size();
        int s = index("story_1_08", QuestDef.Type.STRUCTURE);
        if (flag != null && s >= 0) flag[s] = 1;
        List<Vanguard.Need> afterFound = Vanguard.needs(p);
        boolean flagOk = flag != null && before == 0 && afterFound.size() == 1 && "minecraft:pillager".equals(afterFound.get(0).target)
                && afterFound.get(0).left == 6 && "minecraft:pillager_outpost".equals(afterFound.get(0).structure);
        QuestManager.progressOf(p).active.remove("story_1_08");
        // 숨은 이야기 「천 번 고쳐 쓴 한 줄」: 맨션을 찾고 초고를 읽은 뒤에 문지기 (변명자) 2 — 맨션 안에서 (바닐라 맨션의 우민은 지워지므로 지금까지 나올 수 없었다)
        int[] gate = fresh(p, "hidden_illusioner_2");
        int g0 = Vanguard.needs(p).size();
        int gs = index("hidden_illusioner_2", QuestDef.Type.STRUCTURE), gi = index("hidden_illusioner_2", QuestDef.Type.INSPECT);
        if (gate != null && gs >= 0) gate[gs] = 1;
        int g1 = Vanguard.needs(p).size();
        if (gate != null && gi >= 0) gate[gi] = 1;
        List<Vanguard.Need> g2 = Vanguard.needs(p);
        // 이 숨은 이야기는 그 모드 ("mod": "illusioner") 가 있을 때만 읽힌다 — 없으면 (기본 게임 시험) 건너뛴다
        boolean gateSkip = gate == null;
        boolean gateOk = gateSkip || (g0 == 0 && g1 == 0 && g2.size() == 1 && "minecraft:vindicator".equals(g2.get(0).target) && g2.get(0).left == 2
                && "minecraft:mansion".equals(g2.get(0).structure));
        QuestManager.progressOf(p).active.remove("hidden_illusioner_2");
        SelfTest.check("4.9.6 every quest that asks for raid illagers (ravager · vindicator · pillager) summons them once the steps before are done: "
                        + "'When the Bell Rings' at once (1 Ravager · 4 Vindicators), 'The Song on the Banner' after the outpost is found (6 pillagers, at the outpost), "
                        + "'A Line Rewritten a Thousand Times' after the drafts are read (2 vindicator gatekeepers, in the mansion — they could never appear before)",
                bellOk && flagOk && gateOk, "bell " + bellNeeds + " · banner before " + before + " after " + afterFound
                        + " · gatekeepers " + (gateSkip ? "(no illusioner quest here)" : g0 + "/" + g1 + "/" + g2));
    }

    private static void room(ServerLevel level, FakePlayer p) {
        // 하늘에 지붕 있는 방 (안쪽 17×17, 높이 4) — 건물 · 맨션 안처럼 땅 위가 아닌 곳
        BlockPos c = new BlockPos(X, Y, Z);
        Map<BlockPos, BlockState> was = new LinkedHashMap<>();
        double px = p.getX(), py = p.getY(), pz = p.getZ();
        try {
            for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) level.getChunk((X >> 4) + cx, (Z >> 4) + cz);
            for (int dx = -9; dx <= 9; dx++) {
                for (int dz = -9; dz <= 9; dz++) {
                    for (int dy = -1; dy <= 5; dy++) {
                        BlockPos b = c.offset(dx, dy, dz);
                        was.put(b, level.getBlockState(b));
                        boolean shell = dy == -1 || dy == 5 || Math.abs(dx) == 9 || Math.abs(dz) == 9;
                        level.setBlock(b, shell ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
            p.setPos(X + 0.5, Y, Z + 0.5);
            boolean roofed = !Vanguard.onSurface(level, p.blockPosition());
            BlockPos spot = Vanguard.findLocal(level, p, false);
            boolean inside = spot != null && Math.abs(spot.getX() - X) <= 8 && Math.abs(spot.getZ() - Z) <= 8 && spot.getY() >= Y && spot.getY() <= Y + 1;
            List<Mob> made = spot == null ? List.of() : Vanguard.spawnAt(level, p, spot, new LinkedHashMap<>(Map.of("minecraft:vindicator", 2)), true);
            int in = 0;
            for (Mob m : made) {
                if (Math.abs(m.getX() - X) < 9 && Math.abs(m.getZ() - Z) < 9 && m.getY() >= Y && m.getY() < Y + 2) in++;
            }
            int gone = Vanguard.dismiss(p.getUUID());
            // 나무 아래 (잎 지붕) 는 땅 위로 친다
            level.setBlock(c.offset(0, 5, 0), Blocks.AIR.defaultBlockState(), 2);
            for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) level.setBlock(c.offset(dx, 5, dz), Blocks.OAK_LEAVES.defaultBlockState(), 2);
            boolean underLeaves = Vanguard.onSurface(level, p.blockPosition());
            SelfTest.check("4.9.6 under a roof (a building or the mansion) the summoned enemies come on the same floor where the player can see them, not on the roof; under tree leaves still counts as open ground",
                    roofed && inside && made.size() == 2 && in == 2 && gone == 2 && underLeaves,
                    "roofed " + roofed + " · spot " + spot + " inside " + inside + " · made " + made.size() + " in the room " + in + " · cleared " + gone + " · under leaves " + underLeaves);
        } finally {
            Vanguard.dismiss(p.getUUID());
            for (Map.Entry<BlockPos, BlockState> e : was.entrySet()) level.setBlock(e.getKey(), e.getValue(), 2);
            p.setPos(px, py, pz);
        }
    }
}
