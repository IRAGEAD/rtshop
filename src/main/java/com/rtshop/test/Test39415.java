package com.rtshop.test;

import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import com.rtshop.shop.GearReport;
import com.rtshop.shop.ShopServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.94.15 자체 점검:
 * BM-1 (사용자 12-05 03:29 "보스전에서 솔로 플레이보다 다인 플레이가 더 쉽도록 해줘" → 「체력 +80%」): 둘째 사람부터 한 명마다 보스 체력 +80% · 공격력 +0%.
 * BW-1 · GP-1 · GP-2 (03:42 · 03:43): 활을 실제로 쏘아 재고 무기 · 장비의 값과 성능을 나란히 내보낸다 (gear.tsv · bows.tsv) — 수치는 사용자가 고른 뒤에 바꾼다.
 */
final class Test39415 {
    private Test39415() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.15 (12-05 03:29 BM-1: bosses are easier with more fighters — +80% health a fighter, no extra attack)");
        Test389.step("boss scaling", Test39415::bossScale);
        SelfTest.section("3.94.15 (12-05 03:42 BW-1 · GP-1 · GP-2: weapons, armour and bows measured next to their prices)");
        Test389.step("gear report", () -> gear(server, level, a));
    }

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(c.getContents());
    }

    private static void bossScale() {
        PartyConfig c = PartyConfig.get();
        double s2 = BossScale.healthMul(2) / 2, s4 = BossScale.healthMul(4) / 4, s8 = BossScale.healthMul(8) / 8, s12 = BossScale.healthMul(12) / 12;
        SelfTest.check("3.94.15 BM-1 each fighter's share of a boss's health shrinks as more fight together: 2 = 90%, 4 = 85%, 8 = 82.5%, 12 ≈ 81.7% (before: 110% · 115% · 117.5% · 118%)",
                Math.abs(s2 - 0.90) < 1e-9 && Math.abs(s4 - 0.85) < 1e-9 && Math.abs(s8 - 0.825) < 1e-9 && Math.abs(s12 - 9.8 / 12) < 1e-9 && s12 < s8 && s8 < s4 && s4 < s2 && s2 < 1,
                s2 + " " + s4 + " " + s8 + " " + s12);
        SelfTest.check("3.94.15 BM-1 the boss no longer hits harder with more fighters (attack ×1 for 2, 4 and 12)",
                BossScale.damageMul(2) == 1.0 && BossScale.damageMul(4) == 1.0 && BossScale.damageMul(12) == 1.0, BossScale.damageMul(12));
        SelfTest.check("3.94.15 BM-1 an old party.json still at the earlier defaults (+120% · +5%, or the first +50%) moves once to +80% · +0%; values an operator changed stay",
                PartyConfig.BOSS_SCALE_VERSION == 3 && PartyConfig.upgradeScale(1.2) == 0.8 && PartyConfig.upgradeScale(0.5) == 0.8 && PartyConfig.upgradeScale(1.5) == 1.5
                        && PartyConfig.upgradeDamage(0.05) == 0.0 && PartyConfig.upgradeDamage(0.1) == 0.1
                        && new PartyConfig().toJson().get("bossScaleVersion").getAsInt() == 3
                        && new PartyConfig().toJson().get("bossHealthPerMember").getAsDouble() == 0.8 && new PartyConfig().toJson().get("bossDamagePerMember").getAsDouble() == 0.0);
        Component m3 = BossScale.scaledMessage(3);
        double keepDmg = c.bossDamagePerMember;
        String withDamage;
        try {
            c.bossDamagePerMember = 0.05;
            withDamage = key(BossScale.scaledMessage(3));
        } finally {
            c.bossDamagePerMember = keepDmg;
        }
        SelfTest.check("3.94.15 BM-1 when the count is taken, fighters are told the boss's extra health and their own share (3 fighters: +160% · 87%), "
                        + "not that the boss grew stronger; with an attack bonus set the old message comes back",
                "rtshop.party.boss_scaled_hp".equals(key(m3)) && "rtshop.party.boss_scaled".equals(withDamage) && "160".equals(String.valueOf(Math.round((BossScale.healthMul(3) - 1) * 100)))
                        && "87".equals(BossScale.share(3)), key(m3) + " · " + withDamage + " · " + BossScale.share(3));
    }

    private static void gear(MinecraftServer server, ServerLevel level, FakePlayer a) throws Exception {
        GearReport.write(ShopServer.loaded(), server, level, a);
        int[] vb = GearReport.lastVanillaBow;
        SelfTest.check("3.94.15 BW-1 · GP-1 gear.tsv lists the weapons and armour in the shops and gacha with their prices and stats, and bows.tsv measures every bow by shooting it "
                        + "(the vanilla bow fully drawn: 6–7 damage from 20 ticks)",
                GearReport.lastRows > 0 && GearReport.lastBows > 0 && vb[0] >= 6 && vb[0] <= 7 && vb[1] >= 15 && vb[1] <= 25,
                GearReport.lastRows + " rows · " + GearReport.lastBows + " bows · vanilla bow " + vb[0] + " dmg at " + vb[1] + " ticks");
    }
}
