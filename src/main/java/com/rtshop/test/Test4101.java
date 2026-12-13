package com.rtshop.test;

import com.google.gson.JsonObject;
import com.rtshop.gacha.GachaConfig;

/**
 * 4.10.1 자체 점검 (서버) — 사용자 12-14 00:59 「종합 뽑기권의 확률을 낮춰줘.」 (고른 안 「강하게」 · 받는 장 수는 그대로):
 * 종합 뽑기권의 등급 비율 희귀 70 · 영웅 25 · 전설 4.5 · 야마토 0.5 → 90 · 9 · 0.95 · 0.05. 옛 기본값 그대로인 gacha.json 만 한 번 옮긴다.
 */
final class Test4101 {
    private Test4101() {
    }

    static void run() {
        SelfTest.section("4.10.1 (12-14: the grand gacha ticket's odds are lowered — Rare 90 · Epic 9 · Legendary 0.95 · Yamato 0.05)");
        Test389.step("4.10.1 grand odds", Test4101::odds);
    }

    private static JsonObject grand(double rare, double epic, double legendary, double yamato) {
        JsonObject g = new JsonObject();
        g.addProperty("rare", rare);
        g.addProperty("epic", epic);
        g.addProperty("legendary", legendary);
        g.addProperty("yamato", yamato);
        return g;
    }

    private static void odds() {
        GachaConfig c = GachaConfig.get();
        boolean defaults = GachaConfig.GRAND_DEFAULT.get("rare") == 90.0 && GachaConfig.GRAND_DEFAULT.get("epic") == 9.0
                && GachaConfig.GRAND_DEFAULT.get("legendary") == 0.95 && GachaConfig.GRAND_DEFAULT.get("yamato") == 0.05;
        double sum = 0;
        for (double v : GachaConfig.GRAND_DEFAULT.values()) sum += v;
        // 영웅 이상이 나올 비율: 전에는 30% 였다
        double epicUp = (GachaConfig.GRAND_DEFAULT.get("epic") + GachaConfig.GRAND_DEFAULT.get("legendary") + GachaConfig.GRAND_DEFAULT.get("yamato")) / sum;
        SelfTest.check("4.10.1 the grand ticket's default odds are Rare 90 · Epic 9 · Legendary 0.95 · Yamato 0.05 (sum 100), so Epic or better is at most 10% (was 30%)",
                defaults && Math.abs(sum - 100) < 1e-9 && epicUp <= 0.1 + 1e-9, GachaConfig.GRAND_DEFAULT + " sum " + sum + " · epic+ " + epicUp + " · now " + c.grand);

        // 옛 파일 읽기: 지금 설정을 그대로 적은 것에서 grand 만 바꿔 읽는다 (등급 목록은 같다)
        JsonObject oldDefault = c.toJson();
        oldDefault.add("grand", grand(70, 25, 4.5, 0.5));
        oldDefault.remove("grandVersion");
        GachaConfig a = GachaConfig.fromJson(oldDefault);
        JsonObject custom = c.toJson();
        custom.add("grand", grand(60, 30, 9, 1));
        custom.remove("grandVersion");
        GachaConfig b = GachaConfig.fromJson(custom);
        JsonObject marked = c.toJson();
        marked.add("grand", grand(70, 25, 4.5, 0.5));
        marked.addProperty("grandVersion", GachaConfig.GRAND_VERSION);
        GachaConfig d = GachaConfig.fromJson(marked);
        boolean moved = a.grand.get("rare") == 90.0 && a.grand.get("epic") == 9.0 && a.grand.get("legendary") == 0.95 && a.grand.get("yamato") == 0.05 && a.grandMigrated;
        boolean kept = b.grand.get("rare") == 60.0 && b.grand.get("yamato") == 1.0 && b.grandMigrated;   // 표식만 적는다
        boolean chosen = d.grand.get("rare") == 70.0 && d.grand.get("yamato") == 0.5 && !d.grandMigrated;   // 4.10.1 뒤에 운영자가 일부러 적은 값
        boolean written = a.toJson().has("grandVersion") && a.toJson().get("grandVersion").getAsInt() == GachaConfig.GRAND_VERSION;
        SelfTest.check("4.10.1 a gacha.json that still has the old default odds (70 · 25 · 4.5 · 0.5) moves to the new ones once; odds an operator set are kept, "
                        + "and the old numbers written after 4.10.1 (with the marker) are kept too",
                moved && kept && chosen && written, "old default → " + a.grand + " migrated " + a.grandMigrated + " · custom → " + b.grand + " · marked → " + d.grand + " · marker " + written);
    }
}
