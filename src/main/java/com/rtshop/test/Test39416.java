package com.rtshop.test;

import com.rtshop.shop.GearValue;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;

/**
 * 3.94.16 자체 점검:
 * GP-4 (사용자 12-05 12:16 "한방이 센 무기는 공격 속도가 느린 만큼 지금처럼 너무 비싸지 않고 저렴하게 해줘"
 * → 고른 것 「느린 만큼 낮추되 네더라이트와 같은 고급 재료는 그래도 가격이 좀 있게」):
 * 검(초당 1.6)보다 느린 무기는 초당 피해로 성능을 재고, 네더라이트 · 루비 · 에테르늄 무기는 네더라이트급 값(10만)까지는 (3.94.15 값보다 비싸지지는 않게).
 */
final class Test39416 {
    private Test39416() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.16 (12-05 12:16 GP-4: slow heavy weapons cost less — by damage per second, netherite-grade keeps the netherite price)");
        Test389.step("slow weapons", Test39416::slow);
        Test389.step("slow weapons in the shops", Test39416::shops);
    }

    private static int price(double dmg, double speed, boolean premium, PricingConfig pc) {
        return GearValue.meleeValue(dmg, speed, premium, pc).price;
    }

    private static void slow() {
        PricingConfig pc = PricingConfig.get();
        SelfTest.check("3.94.16 GP-4 pricing.json (file version 10 or later) has gearSlowSpeed 1.6 (a sword's attack speed) and the premium materials netherite · ruby · aeternium",
                PricingConfig.FILE_VERSION >= 10 && pc.gearSlowSpeed == 1.6 && pc.gearPremiumWords.contains("netherite") && pc.gearPremiumWords.contains("ruby")
                        && pc.gearPremiumWords.contains("aeternium"), pc.gearSlowSpeed + " " + pc.gearPremiumWords);
        // 3.95.0 (EC-2): 지금 값은 절반 (Test395) — 아래는 셈법을 3.94.16 의 단계 값으로 본다
        PricingConfig old = Test395.oldTiers();
        // WoM 철 대도끼: 한 방 10 · 초당 1.15 → 3.94.15 129,500 (×5 = 647,500) → 초당 피해로 35,650 (×5 = 178,250)
        int greataxe = price(9, -2.85, false, old);
        // 바닐라 철 도끼: 한 방 9 · 초당 0.9 → 14,400 → 1,400
        int axe = price(8, -3.1, false, old);
        // 검 속도 (1.6) · 빠른 무기 (2.3) 는 3.94.15 그대로
        int sword = price(7, -2.4, false, old);
        int fast = price(5, -1.7, false, old);
        int fastOld = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(5, -1.7)), old));
        SelfTest.check("3.94.16 GP-4 a weapon slower than a sword is priced by its damage per second (Weapons of Miracles iron greataxe 129,500 → 35,650 before ×5, "
                        + "iron axe 14,400 → 1,400); a sword-speed or faster weapon keeps its 3.94.15 price (netherite sword 102,500)",
                greataxe == 35650 && axe == 1400 && sword == 102500 && fast == fastOld, greataxe + " " + axe + " " + sword + " " + fast + "/" + fastOld);
        // 고급 재료: Paladins 네더라이트 대형 망치 (한 방 15.1 · 0.8) 58,100 → 하한 100,000, Archers 네더라이트 창 (8 · 1.4) 은 3.94.15 값 53,100 보다 비싸지지 않게
        int hammer = price(14.1, -3.2, true, old);
        int hammerPlain = price(14.1, -3.2, false, old);
        int spear = price(7, -2.6, true, old);
        int spearOld = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(7, -2.6)), old));
        String note = GearValue.meleeValue(14.1, -3.2, true, old).basis();
        SelfTest.check("3.94.16 GP-4 a slow weapon of a premium material (netherite, ruby, aeternium) keeps at least the netherite price 100,000 "
                        + "(Paladins netherite great hammer 58,100 → 100,000) but never more than it cost in 3.94.15 (Archers netherite spear stays 53,100)",
                hammerPlain == 58100 && hammer == 100000 && spear == 53100 && spearOld == 53100 && note.contains("고급 재료"),
                hammerPlain + " → " + hammer + " · spear " + spear + "/" + spearOld + " · " + note);
        PricingConfig off = Test395.oldTiers();
        off.gearSlowSpeed = 0;
        SelfTest.check("3.94.16 GP-4 gearSlowSpeed 0 turns it off (the iron greataxe back to 129,500)", price(9, -2.85, false, off) == 129500, price(9, -2.85, false, off));
    }

    private static void shops() {
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l == null) {
            SelfTest.check("3.94.16 GP-4 shops are loaded", false, null);
            return;
        }
        if (!ModList.get().isLoaded("wom") || !ModList.get().isLoaded("paladins") || !ModList.get().isLoaded("archers")) {
            SelfTest.info("3.94.16 GP-4 Weapons of Miracles · Paladins · Archers are not in this pack — the shop prices are checked in the full pack");
            return;
        }
        Integer iron = l.perfPrices.get("wom:iron_greataxe"), neth = l.perfPrices.get("wom:netherite_greataxe");
        Integer hammer = l.perfPrices.get("paladins:netherite_great_hammer"), spear = l.perfPrices.get("archers:netherite_spear");
        ShopLoader.Price ironP = l.prices.get("wom:iron_greataxe"), nethP = l.prices.get("wom:netherite_greataxe");
        // 4.9.6 (사용자 12-12 21:34 값 제안표 가): 철 대검은 공식 값 (35,650 ×5) 대신 정한 값 15,000 G 에 판다 (고유 스킬이 없는 철 등급 — blacksmith_special 의 "exact")
        SelfTest.check("3.94.16 GP-4 in the shops (3.95.0: all half of these): Weapons of Miracles iron greataxe by the formula 35,650 (4.9.6: sold at the decided 15,000) · netherite greataxe 500,000 (100,000 ×5, premium floor) · "
                        + "Paladins netherite great hammer 100,000 · Archers netherite spear 53,100",
                Test395.scaled(iron, 35650) && Test395.scaled(neth, 100000) && Test395.scaled(hammer, 100000) && Test395.scaled(spear, 53100)
                        && ironP != null && ironP.price == 15000 && nethP != null && Test395.scaled(nethP.price, 500000),
                iron + " " + neth + " " + hammer + " " + spear + " · final " + (ironP == null ? "-" : ironP.price) + " " + (nethP == null ? "-" : nethP.price));
    }
}
