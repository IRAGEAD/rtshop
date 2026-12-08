package com.rtshop.test;

import com.rtshop.growth.GrowthData;
import com.rtshop.growth.Promotion;
import com.rtshop.job.JobConfig;
import com.rtshop.job.JobData;
import com.rtshop.job.Jobs;
import com.rtshop.net.JobOpenPacket;
import com.rtshop.quest.QuestManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 4.2.1 자체 점검 — 전직 이름이 직업 화면 · 가방의 직업 딱지 · 스킬 트리에 「블레이드 (검사)」 꼴로 (계획 plan_promotion_1208.md 0절 「직업 이름이 보이는 곳이 새 이름으로」).
 */
final class Test421 {
    private Test421() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.2.1 (promotion names where the job name shows)");
        Test389.step("4.2.1 promotion names", () -> names(server, level));
    }

    private static void names(MinecraftServer server, ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t421_names");
        GrowthData.get(server).remove(p.getUUID());
        JobData.Entry e = JobData.get(server).of(p.getUUID());
        e.set(JobConfig.COMBAT, "swordsman", 0);
        e.set(JobConfig.LIFE, "", 0);
        JobData.get(server).setDirty();
        QuestManager.progressOf(p).flags.removeIf(f -> f.startsWith("promo"));
        String base = com.rtshop.story.StoryText.t(p, JobConfig.get().jobs.get("swordsman").name);
        String before = Promotion.displayName(p, "swordsman", base);
        QuestManager.setFlag(p, Promotion.flag("swordsman", "1"), true);
        String blade = Promotion.displayName(p, "swordsman", base);
        QuestManager.setFlag(p, Promotion.flag("swordsman", "2b"), true);
        QuestManager.setFlag(p, "promo_branch:swordsman:b", true);
        String duelist = Promotion.displayName(p, "swordsman", base);
        String inWindow = "";
        for (JobOpenPacket.JobView v : Jobs.view(p, false).jobs) if (v.id().equals("swordsman")) inWindow = v.name();
        String warrior = Promotion.displayName(p, "warrior", "W");
        String farmer = Promotion.displayName(p, "farmer", "F");
        boolean ok = before.equals(base) && blade.equals(com.rtshop.story.StoryText.t(p, "블레이드") + " (" + base + ")")
                && duelist.equals(com.rtshop.story.StoryText.t(p, "듀얼리스트") + " (" + base + ")") && inWindow.equals(duelist) && warrior.equals("W") && farmer.equals("F")
                && Promotion.NAMES.size() == 15;
        SelfTest.check("4.2.1 a promoted job shows its new name with the old one beside it (Blade (Swordsman) → Duelist (Swordsman)) in the job window; "
                + "other jobs keep their names", ok, before + " → " + blade + " → " + duelist + " · window " + inWindow + " · " + warrior + " " + farmer);
        QuestManager.progressOf(p).flags.removeIf(f -> f.startsWith("promo"));
    }
}
