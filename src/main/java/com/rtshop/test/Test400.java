package com.rtshop.test;

import com.rtshop.enhance.EnhanceConfig;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 4.0.0 자체 점검 — 3단계 마무리 (사용자 12-08 14:35 답): 강화 비용표 「가」 · 농부 땅 (구획 2개 · 둘째 2배 · 씨앗은 농경지에만) · 효과 화살,
 * 15:07 ~ 15:41: 화살 바꿔 쏘기 (바퀴) · 화살 여섯 가지 더 · 최초의 불꽃을 담은 화살 (숨은 이야기).
 */
final class Test400 {
    private Test400() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("4.0.0 (12-08: enhancement costs -30% · farmland rules · effect arrows)");
        Test389.step("4.0.0 enhance costs", Test400::enhance);
        Test389.step("4.0.0 farmland", () -> Test400Land.run(server, level));
        Test389.step("4.0.0 effect arrows", () -> Test400Arrows.run(server, level));
        Test389.step("4.0.0 First Flame", () -> Test400Flame.run(server, level));
    }

    private static void enhance() {
        EnhanceConfig d = new EnhanceConfig();
        d.defaults();
        long[] want = {0, 300, 600, 1200, 2000, 2800, 4500, 7000, 10000, 14000, 19000, 26000};
        StringBuilder got = new StringBuilder();
        boolean ok = true;
        for (int i = 1; i <= EnhanceConfig.MAX_LEVEL; i++) {
            got.append(i == 1 ? "" : " ").append(d.level(i).gold);
            ok &= d.level(i).gold == want[i];
        }
        SelfTest.check("4.0.0 enhancement Gold per level is the chosen table 가: +1 ~ +4 unchanged, +5 ~ +11 2,800 / 4,500 / 7,000 / 10,000 / 14,000 / 19,000 / 26,000 (odds and materials as before)",
                ok && d.level(5).success == 37 && d.level(11).success == 5 && d.level(11).destroy == 34, got.toString());
        long[] m = EnhanceConfig.migrateV4ForTest();
        long[] v3 = EnhanceConfig.v3GoldForTest();
        SelfTest.check("4.0.0 an enhance.json from 3.99 moves each level still on the old default Gold to the new Gold and keeps a level the server changed",
                m[5] == 3333 && m[6] == 4500 && m[11] == 26000 && m[4] == 2000 && v3[11] == 40000 && EnhanceConfig.CONFIG_VERSION >= 4,   // 4.10.5: 5판 (방패 · 방어 한도 설정 더함)
                m[4] + " " + m[5] + " " + m[6] + " … " + m[11]);
        ShopLoader.Price fp = ShopServer.loaded().prices.get("rtshop:enhance_guard_full");
        SelfTest.check("4.0.0 the full protection ticket costs 25,000 G (35,000 before) and an installed shop still at the old default is repriced once",
                fp != null && fp.price == 25000 && java.util.Arrays.asList(ShopLoader.REPRICED).contains("blacksmith:rtshop:enhance_guard_full=35000>25000@1"),
                fp == null ? "?" : String.valueOf(fp.price));
    }
}
