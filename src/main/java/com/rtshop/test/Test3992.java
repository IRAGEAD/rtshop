package com.rtshop.test;

import com.rtshop.attendance.Attendance;
import com.rtshop.attendance.AttendanceConfig;
import com.rtshop.attendance.AttendanceData;
import com.rtshop.economy.Economy;
import com.rtshop.magic.MagicConfig;
import com.rtshop.magic.MagicGacha;
import com.rtshop.quest.QuestManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.99.2 자체 점검 — 출석 인정 명령 (12-08 13:40 요청 「출석 일수를 명령어로 인정 · 보상도 같이」) · 무한 인챈트는 3장부터 (의견 46).
 */
final class Test3992 {
    private Test3992() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.99.2 (12-08: an operator can credit attendance days with their rewards · Infinity only from Chapter 3)");
        Test389.step("3.99.2 attendance credit", () -> credit(level));
        Test389.step("3.99.2 infinity after chapter 2", () -> infinity(level));
    }

    private static long gold(AttendanceConfig c, int from, int to) {
        long g = 0;
        for (int s = from; s <= to; s++) {
            int idx = Attendance.rewardIndex(s, c);
            if (idx >= 0) g += c.days.get(idx).gold;
        }
        return g;
    }

    private static void credit(ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t3992_attendance");
        AttendanceConfig c = AttendanceConfig.get();
        try {
            Attendance.reset(p);
            Economy.setWallet(p, 0);
            long today = Attendance.dayOf(Attendance.clock.getAsLong(), c), w = Attendance.weekOf(today, c);
            Attendance.Credit r = Attendance.credit(p, 3);
            // 이번 주의 오늘 앞 빈 날이 채워지고 (요일에 따라 0~3일) 새로 채워진 주간 보상
            int filled = (int) Math.min(3, today - w);
            long weeklyGold = 0;
            int weeklyWant = 0;
            for (AttendanceConfig.Weekly t : c.weekly) if (t.days <= filled) {
                weeklyGold += t.reward.gold;
                weeklyWant++;
            }
            long want = gold(c, 1, 3) + weeklyGold;
            boolean ok1 = r.before() == 0 && r.after() == 3 && r.rewards() == (c.days.isEmpty() ? 0 : 3) && r.weekly() == weeklyWant && Economy.wallet(p) == want;
            AttendanceData.Entry e = AttendanceData.get(p.server).of(p.getUUID());
            boolean today1 = Attendance.doCheckIn(p, false);
            int afterToday = e.streak;
            SelfTest.check("3.99.2 /rtshop attendance credit: crediting 3 days raises the streak 0 → 3 and pays each day's reward (+ weekly rewards the week now reaches), and today's own check-in still continues it",
                    ok1 && today1 && afterToday == 4,
                    r + " · wallet " + Economy.wallet(p) + " (want " + want + " before today's) · today " + today1 + " → " + afterToday);
            // 서버가 멈춰 사흘을 빠져 끊긴 연속 출석 → 인정하면 되살리고 이어 간다
            Attendance.setStreak(p, 10);
            e = AttendanceData.get(p.server).of(p.getUUID());
            e.lastDay = today - 4;
            e.graceUsed = true;
            Economy.setWallet(p, 0);
            Attendance.Credit r2 = Attendance.credit(p, 3);
            SelfTest.check("3.99.2 a streak broken by missed days is restored first, then the credited days continue it with their rewards (10 → 13, three daily rewards)",
                    r2.restored() == 10 && r2.after() == 13 && r2.rewards() == (c.days.isEmpty() ? 0 : 3) && Economy.wallet(p) >= gold(c, 11, 13)
                            && AttendanceData.get(p.server).of(p.getUUID()).lastDay == today - 1,
                    r2 + " · wallet " + Economy.wallet(p) + " (days ≥ " + gold(c, 11, 13) + ")");
        } finally {
            Attendance.reset(p);
            Economy.setWallet(p, 0);
            p.getInventory().clearContent();
        }
    }

    private static void infinity(ServerLevel level) {
        FakePlayer p = Test398.fresh(level, "t3992_infinity");
        MagicConfig c = MagicConfig.get();
        MagicConfig.Ench inf = null;
        for (MagicConfig.Ench e : c.enchants) if ("minecraft:infinity".equals(e.id) && e.weight > 0) inf = e;
        if (inf == null) {
            SelfTest.info("3.99.2 Infinity is not in this world's rune-altar list — nothing to gate");
            return;
        }
        ItemStack bow = new ItemStack(Items.BOW);
        RandomSource rng = RandomSource.create(3992);
        try {
            QuestManager.setFlag(p, "story_ch2_done", false);
            boolean closed = !MagicGacha.enchantOpen(c, inf, p);
            int before = 0;
            for (int i = 0; i < 3000; i++) {
                MagicConfig.Ench e = MagicGacha.rollEnchant(c, bow, rng, p);
                if (e != null && "minecraft:infinity".equals(e.id)) before++;
            }
            QuestManager.setFlag(p, "story_ch2_done", true);
            boolean open = MagicGacha.enchantOpen(c, inf, p);
            int after = 0;
            for (int i = 0; i < 3000; i++) {
                MagicConfig.Ench e = MagicGacha.rollEnchant(c, bow, rng, p);
                if (e != null && "minecraft:infinity".equals(e.id)) after++;
            }
            SelfTest.check("3.99.2 the rune altar never rolls Infinity before Chapter 2 is finished (3000 bow rerolls), and does once Chapter 3 begins (story_ch2_done)",
                    closed && before == 0 && open && after > 0 && c.afterChapter2.contains("minecraft:infinity"),
                    "before " + before + "/3000 · after " + after + "/3000 · grade " + inf.grade);
        } finally {
            QuestManager.setFlag(p, "story_ch2_done", false);
        }
    }
}
