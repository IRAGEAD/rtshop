package com.rtshop.test;

import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestManager;
import com.rtshop.story.Recap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 4.9.5 자체 점검 (서버) — 12-12 오후 「이미 1장을 진행한 사람들이 … 변경된 스토리를 알려 주면」 (시안 나 「다시 쓴 연대기」 화면):
 * 예전 판으로 지나온 장 (다시 쓸 때 합쳐져 없어진 퀘스트를 끝낸 기록) 을 알아보고, 지나온 장만 열며, 접속 때 한 번만 자동으로 연다.
 */
final class Test495 {
    private Test495() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.5 (12-12 afternoon: \"The Chronicle, Rewritten\" for characters who played the old story)");
        ServerPlayer p = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
        states();
        if (p != null) auto(p);
    }

    private static void states() {
        QuestData.Progress oldOne = new QuestData.Progress();
        oldOne.completed.add("story_0_01");
        oldOne.completed.add("story_1_05");   // 4.5.0 에서 합쳐져 없어진 퀘스트 = 예전 판의 1장
        oldOne.completed.add("story_1_42");
        oldOne.completed.add("story_2_01");
        QuestData.Progress fresh = new QuestData.Progress();
        fresh.completed.add("story_0_01");
        fresh.completed.add("story_1_42");
        fresh.active.put("story_2_01", new int[1]);
        QuestData.Progress none = new QuestData.Progress();
        int[] a = Recap.states(oldOne), b = Recap.states(fresh), c = Recap.states(none);
        boolean ok = a.length == 5 && a[0] == Recap.DONE_OLD && a[1] == Recap.PROGRESS && a[2] == Recap.LOCKED && a[4] == Recap.LOCKED
                && b[0] == Recap.DONE && b[1] == Recap.PROGRESS && b[3] == Recap.LOCKED
                && c[0] == Recap.LOCKED && Recap.playedOld(oldOne) && !Recap.playedOld(fresh) && !Recap.playedOld(none);
        SelfTest.check("4.9.5 the chronicle knows the chapters played in the old version (a quest merged away by the rewrite is in the record), opens only the chapters passed, and not for a character who started on the new story",
                ok, java.util.Arrays.toString(a) + " " + java.util.Arrays.toString(b) + " " + java.util.Arrays.toString(c));
        // 장마다의 표시 (합쳐져 없어진 퀘스트) 가 지금의 이야기에 없는지 — 새로 시작한 사람은 끝낼 수 없어야 한다
        Set<String> defined = new HashSet<>();
        try {
            defined.addAll(QuestManager.loaded().quests.keySet());
        } catch (Throwable ignored) {
        }
        java.util.List<String> live = new ArrayList<>();
        for (Recap.Part part : Recap.parts()) for (String id : part.oldMarks()) if (defined.contains(id)) live.add(id);
        SelfTest.check("4.9.5 every old-version mark is a quest that no longer exists (a new player can never have it)",
                !defined.isEmpty() && live.isEmpty(), "defined " + defined.size() + " still live " + live);
    }

    private static void auto(ServerPlayer p) {
        QuestData.Progress pr = QuestManager.progressOf(p);
        Set<String> keepDone = new HashSet<>(pr.completed), keepFlags = new HashSet<>(pr.flags);
        Map<String, int[]> keepActive = new HashMap<>(pr.active);
        int sent0 = Recap.sentForTest, auto0 = Recap.autoForTest;
        boolean first, second, newPlayer;
        try {
            pr.flags.remove(Recap.SHOWN_FLAG);
            pr.completed.add("story_1_05");
            first = Recap.maybeAuto(p);
            second = Recap.maybeAuto(p);   // 한 번만
            pr.flags.remove(Recap.SHOWN_FLAG);
            pr.completed.remove("story_1_05");
            for (Recap.Part part : Recap.parts()) part.oldMarks().forEach(pr.completed::remove);
            newPlayer = Recap.maybeAuto(p);   // 새 판으로 시작한 사람은 자동으로 열지 않는다 (표식만)
        } finally {
            pr.completed.clear();
            pr.completed.addAll(keepDone);
            pr.flags.clear();
            pr.flags.addAll(keepFlags);
            pr.active.clear();
            pr.active.putAll(keepActive);
        }
        SelfTest.check("4.9.5 a character who played the old story gets the chronicle once at login (with a notice and an [Open] link); never twice, and never for a character on the new story",
                first && !second && !newPlayer && Recap.autoForTest == auto0 + 1 && Recap.sentForTest == sent0 + 1,
                "first " + first + " second " + second + " new " + newPlayer + " sent " + (Recap.sentForTest - sent0));
    }
}
