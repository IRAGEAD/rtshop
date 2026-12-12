package com.rtshop.test;

import com.rtshop.party.BossScale;
import com.rtshop.party.PartyConfig;
import com.rtshop.rules.RangedBalance;
import com.rtshop.shop.GearReport;
import com.rtshop.shop.GearValue;
import com.rtshop.shop.PricingConfig;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.94.15 자체 점검:
 * BM-1 (사용자 12-05 03:29 "보스전에서 솔로 플레이보다 다인 플레이가 더 쉽도록 해줘" → 「체력 +80%」): 둘째 사람부터 한 명마다 보스 체력 +80% · 공격력 +0%.
 * BW-1 · GP-1 · GP-2 (03:42 · 03:43): 활을 실제로 쏘아 재고 무기 · 장비의 값과 성능을 나란히 내보낸다 (gear.tsv · bows.tsv).
 * BW-1 고름 「같은 단계끼리 맞춤」: 활 · 쇠뇌의 한 발 피해를 단계마다 같은 성능으로. GP-2 고름 「지금 수준」: 만들 수 없는 무기 · 방어구 · 활은 성능 단계 값.
 */
final class Test39415 {
    private Test39415() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.15 (12-05 03:29 BM-1: bosses are easier with more fighters — +80% health a fighter, no extra attack)");
        Test389.step("boss scaling", Test39415::bossScale);
        SelfTest.section("3.94.15 (12-05 03:42 BW-1 · GP-1 · GP-2: weapons, armour and bows measured next to their prices)");
        Test389.step("bow damage by tier", Test39415::ranged);
        Test389.step("performance prices", Test39415::perf);
        Test389.step("gear report", () -> gear(server, level, a));
    }

    private static boolean near(double a, double b, double tol) {
        return Math.abs(a - b) <= tol;
    }

    /** BW-1 「같은 단계끼리 맞춤」: 활 무기 API 의 원거리 피해를 고른 값으로 (양손 모두), 바닐라 활은 그대로. */
    private static void ranged() {
        java.util.Map<String, Double> d = RangedBalance.DEFAULTS;
        double[][] tiers = {{9.8, 1.5}, {7.2, 0.8}, {8.0, 1.0}, {11.0, 1.5}, {11.9, 1.75}, {8.9, 0.8}, {12.2, 1.5}, {10.0, 1.0}, {13.2, 1.75}, {11.0, 1.0}, {14.6, 1.75}, {14.7, 1.5}, {15.9, 1.75}};
        double[] want = {8, 8, 8, 9, 9, 10, 10, 10, 10, 11, 11, 12, 12};
        boolean same = true;
        StringBuilder why = new StringBuilder();
        for (int i = 0; i < tiers.length; i++) {
            double S = tiers[i][0] / Math.sqrt(tiers[i][1]);
            if (Math.abs(S - want[i]) > 0.06) {
                same = false;
                why.append(tiers[i][0]).append("→").append(S).append(' ');
            }
        }
        SelfTest.check("3.94.15 BW-1 the chosen shot damage puts every bow of a tier on the same performance (shot ÷ √draw seconds: base 8 · next 9 · netherite 10 · ruby 11 · Arsenal 12), "
                        + "19 bows and crossbows; the vanilla bow and the Air Malachite bow are not touched",
                same && d.size() == 19 && d.get("archers:composite_longbow") == 9.8 && d.get("archers:ruby_heavy_crossbow") == 14.6 && d.get("arsenal:unique_heavy_crossbow_sw") == 15.9
                        && !d.containsKey("minecraft:bow") && !d.containsKey("miningmaster:air_malachite_bow") && RangedBalance.target(Items.CROSSBOW) == 8.9 && RangedBalance.target(Items.BOW) < 0,
                why + " · " + d.size() + " · crossbow " + RangedBalance.target(Items.CROSSBOW));
        Attribute dmg = ForgeRegistries.ATTRIBUTES.getValue(RangedBalance.DAMAGE);
        if (dmg == null) {
            SelfTest.info("3.94.15 BW-1 the ranged weapon API is not in this pack — bow damage is left alone");
            return;
        }
        double bowMain = sum(new ItemStack(Items.BOW).getAttributeModifiers(EquipmentSlot.MAINHAND), dmg);
        double xMain = sum(new ItemStack(Items.CROSSBOW).getAttributeModifiers(EquipmentSlot.MAINHAND), dmg);
        double xOff = sum(new ItemStack(Items.CROSSBOW).getAttributeModifiers(EquipmentSlot.OFFHAND), dmg);
        String detail = "bow " + bowMain + " · crossbow " + xMain + "/" + xOff;
        boolean archers = true;
        Item longbow = ForgeRegistries.ITEMS.getValue(new ResourceLocation("archers", "composite_longbow"));
        Item heavy = ForgeRegistries.ITEMS.getValue(new ResourceLocation("archers", "ruby_heavy_crossbow"));
        if (longbow != null && longbow != Items.AIR && heavy != null && heavy != Items.AIR) {
            double lm = sum(new ItemStack(longbow).getAttributeModifiers(EquipmentSlot.MAINHAND), dmg), lo = sum(new ItemStack(longbow).getAttributeModifiers(EquipmentSlot.OFFHAND), dmg);
            double hm = sum(new ItemStack(heavy).getAttributeModifiers(EquipmentSlot.MAINHAND), dmg);
            archers = near(lm, 9.8, 1e-9) && near(lo, 9.8, 1e-9) && near(hm, 14.6, 1e-9);
            detail += " · composite longbow " + lm + "/" + lo + " · ruby heavy " + hm;
        }
        SelfTest.check("3.94.15 BW-1 the ranged damage on the item is the chosen one in either hand (crossbow 8.9, composite longbow 9.8, ruby heavy crossbow 14.6) and the vanilla bow keeps 6 — "
                        + "the tooltip and the arrow use the same number",
                near(bowMain, 6, 1e-9) && near(xMain, 8.9, 1e-9) && near(xOff, 8.9, 1e-9) && archers, detail);
    }

    private static double sum(com.google.common.collect.Multimap<Attribute, AttributeModifier> m, Attribute a) {
        double v = 0;
        for (AttributeModifier x : m.get(a)) if (x.getOperation() == AttributeModifier.Operation.ADDITION) v += x.getAmount();
        return v;
    }

    /** GP-2 「지금 수준」: 만들 수 없는 무기 · 방어구 · 활은 성능 단계 값, 팔 때 20%, 만들 수 있는 바닐라 장비는 그대로. */
    private static void perf() {
        PricingConfig pc = PricingConfig.get();
        // 3.95.0 (EC-2): 지금 값은 절반 (Test395) — 여기서는 셈법을 3.94.15 의 단계 값(6,000 · 30,000 · 100,000)으로 본다
        PricingConfig old = Test395.oldTiers();
        SelfTest.check("3.94.15 GP-2 a weapon's price by tier: 2 (iron) 6,000 · 3 (diamond) 30,000 · 4 (netherite) 100,000 · then ×1.55 a tier up to tier 9 (894,500), "
                        + "and the tier lines sit between the sword and the axe of each metal (3.94.15 tiers; 3.95.0 halves them)",
                pc.gearPerformancePricing && PricingConfig.FILE_VERSION >= 9 && GearValue.round(GearValue.weaponPrice(2, old)) == 6000 && GearValue.round(GearValue.weaponPrice(3, old)) == 30000
                        && GearValue.round(GearValue.weaponPrice(4, old)) == 100000 && GearValue.round(GearValue.weaponPrice(5, old)) == 155000
                        && GearValue.round(GearValue.weaponPrice(9, old)) == 894500 && GearValue.round(GearValue.weaponPrice(12, old)) == 894500
                        && near(GearValue.tierS(8.07), 2, 1e-9) && near(GearValue.tierS(8.93), 3, 1e-9) && near(GearValue.tierS(10.06), 4, 1e-9)
                        && near(GearValue.tierA(15), 2, 1e-9) && near(GearValue.tierA(24), 3, 1e-9) && near(GearValue.tierA(30), 4, 1e-9),
                GearValue.weaponPrice(5, old) + " · " + GearValue.weaponPrice(9, old));
        int iron = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(5, -2.4)), old));
        int dia = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(6, -2.4)), old));
        int neth = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(7, -2.4)), old));
        int ironAxe = GearValue.round(GearValue.weaponPrice(GearValue.tierS(GearValue.meleeIndex(8, -3.1)), old));
        SelfTest.check("3.94.15 GP-2 the prices told to the player (12-05 08:50, 3.94.15 tiers): iron sword 3,950 · iron axe 14,400 · diamond sword 26,050 · netherite sword 102,500",
                iron == 3950 && ironAxe == 14400 && dia == 26050 && neth == 102500, iron + " " + ironAxe + " " + dia + " " + neth);
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l == null) {
            SelfTest.check("3.94.15 GP-2 shops are loaded", false, null);
            return;
        }
        // 성능 값을 매긴 것: 사는 값 = 성능 값 × 모드 배수, 팔 때 20%
        int n = 0, bad = 0, decided = 0;
        StringBuilder why = new StringBuilder();
        for (java.util.Map.Entry<String, Integer> e : l.perfPrices.entrySet()) {
            ShopLoader.Price p = l.prices.get(e.getKey());
            // 4.9.6: 상점 파일에서 값을 정한 장비 (특수 능력 장비 — "exact") 는 성능 값 대신 그 값에 판다 (Test496Prices 가 본다)
            if (p != null && p.exactPrice > 0) {
                decided++;
                continue;
            }
            n++;
            if (p == null || !p.perfPriced) {
                if (bad++ < 5) why.append(e.getKey()).append(" not marked; ");
                continue;
            }
            GearValue.Value v = GearValue.of(p.stack, pc);
            double f = Math.max(com.rtshop.rules.ItemPolicy.priceFactor(p.stack), 1);   // 장비 값 올리기는 없고 모드 배수만
            int expect = v == null ? -1 : f != 1 ? Math.max((int) Math.ceil(v.price * pc.gearSellRatio), com.rtshop.shop.Pricing.nice(v.price * f)) : v.price;
            boolean ok = v != null && v.price == e.getValue() && p.price >= expect && (p.fixedSell || p.sellUnit + 1e-6 >= p.price * pc.gearSellRatio && p.sellUnit <= p.price);
            if (!ok && bad++ < 5) why.append(e.getKey()).append(' ').append(p.price).append(" vs ").append(expect).append(" sell ").append(p.sellUnit).append("; ");
        }
        SelfTest.check("3.94.15 GP-2 every weapon, armour piece and bow that players cannot craft is priced by its performance tier (× the mod's factor, e.g. Weapons of Miracles ×5) "
                + "and sells back for 20% of its price (or what it smelts into, if more) — gear whose price the shop file decides (4.9.6 special-ability gear) is checked apart",
                bad == 0, n + " priced · " + decided + " decided · " + why);
        // 만들 수 있는 바닐라 장비는 그대로 (재료 값)
        String[] open = {"minecraft:iron_sword", "minecraft:diamond_sword", "minecraft:iron_chestplate", "minecraft:bow", "minecraft:crossbow"};
        StringBuilder touched = new StringBuilder();
        for (String id : open) if (l.perfPrices.containsKey(id)) touched.append(id).append(' ');
        SelfTest.check("3.94.15 GP-2 gear players can craft (vanilla iron and diamond gear, bow, crossbow) keeps its material-based price", touched.length() == 0, touched);
        if (ModList.get().isLoaded("archers") && ModList.get().isLoaded("arsenal")) {
            // Iron's Spellbooks 처럼 주문 칸 꼬리표를 붙여 파는 갑옷도 성능 값 (12-05 시안의 「Iron's 화염술사 한 벌 20.8k → 196k」)
            boolean nbtArmor = false;
            for (java.util.Map.Entry<String, Integer> e : l.perfPrices.entrySet()) {
                if (e.getKey().startsWith("irons_spellbooks:pyromancer_chestplate{")) nbtArmor = true;
            }
            SelfTest.check("3.94.15 GP-2 gear the shop sells with its mod's own data (an Iron's Spellbooks chestplate with its spell slot) is priced by performance too",
                    nbtArmor || !ModList.get().isLoaded("irons_spellbooks"), l.perfPrices.size());
            Integer longbow = l.perfPrices.get("archers:composite_longbow");
            Integer ruby = l.perfPrices.get("archers:ruby_heavy_crossbow");
            Integer arsenal = l.perfPrices.get("arsenal:unique_longbow_1");
            boolean staffKept = l.perfSkipped.contains("arsenal:unique_staff_damage_1") && !l.perfPrices.containsKey("arsenal:unique_staff_damage_1");
            SelfTest.check("3.94.15 GP-2 bows are priced by the chosen damage (composite longbow 5,650 · ruby heavy crossbow 146,000 · Arsenal longbow 212,500 — 3.95.0: half), "
                            + "and a spell staff whose strength is spell power keeps its price",
                    Test395.scaled(longbow, 5650) && Test395.scaled(ruby, 146000) && Test395.scaled(arsenal, 212500) && staffKept,
                    longbow + " · " + ruby + " · " + arsenal + " · staff skipped " + staffKept + " · skipped " + l.perfSkipped.size());
        } else {
            SelfTest.info("3.94.15 GP-2 performance-priced items in this pack: " + l.perfPrices.size() + " (skipped " + l.perfSkipped.size() + ")");
        }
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
        double[] lb = GearReport.lastFull.get("archers:composite_longbow");
        if (lb != null) {
            double[] heavy = GearReport.lastFull.get("archers:ruby_heavy_crossbow");
            SelfTest.check("3.94.15 BW-1 shot for real, the composite longbow fully drawn deals the chosen 9.8 (hit 10) — the shooter standing still",
                    near(lb[0], 9.8, 0.35) && lb[1] >= 10 && lb[1] <= 11,
                    "longbow " + java.util.Arrays.toString(lb) + " · ruby heavy " + (heavy == null ? "-" : java.util.Arrays.toString(heavy)));
        }
    }
}
