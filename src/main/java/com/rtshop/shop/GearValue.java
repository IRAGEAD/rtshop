package com.rtshop.shop;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 3.94.15 (GP-2, 사용자 12-05 03:43 "제작이 막혀있는 무기나 장비들은 가격 책정 기준을 제작 재료나 어려운 정도가 아닌 성능에 따라 조정해줘" → 고른 것 「지금 수준」):
 * 무기 · 방어구 · 활의 성능 → 단계 → 값.
 * <ul>
 * <li>근접 무기: 성능 S = (1 + 공격력) × √(4 + 공격 속도) — 철 검 7.59 · 다이아 검 8.85 · 네더라이트 검 10.12 (도끼 8.54 · 9.0 · 10.0).
 * 단계 2 · 3 · 4 = 같은 재료의 검과 도끼의 가운데 (8.07 · 8.93 · 10.06).</li>
 * <li>활 · 쇠뇌 (바닐라 활 · 쇠뇌와 활 무기 API 의 활 · 쇠뇌만): 성능 S = 한 발 피해 ÷ √당기는 초 (근접과 같은 단계표).</li>
 * <li>방어구: A = (방어 + 단단함 ½ + 밀려남 저항 × 10 + 직업 능력치) ÷ 부위 몫 (머리 · 발 0.15 · 몸 0.40 · 다리 0.30).
 * 직업 능력치는 마법 · 활 · 근접 능력치를 방어 점수로 바꾼 것 (조각마다 −5 ~ 12).</li>
 * <li>값: 단계 2 (철급) = gearTierIron, 3 (다이아급) = gearTierDiamond, 4 (네더라이트급) = gearTierNetherite, 그 위 한 단계마다 × gearTierStep,
 * 2 아래 한 단계마다 ÷ gearTierBelow (단계 gearTierMax 까지, 100 G 아래로는 내리지 않음). 방어구 조각 = gearArmorSet × 같은 단계 무기 값 × 부위 몫.</li>
 * </ul>
 * 성능으로 잴 수 없는 것 (방패 · 도구 · 지팡이, 마법 능력치가 성능인 무기, 지키는 능력치가 없는 착용품, 특수한 활)은 null — 값을 바꾸지 않는다.
 */
public final class GearValue {
    private GearValue() {
    }

    public static final class Value {
        /** weapon · ranged · armor */
        public final String kind;
        /** 근접 · 활 = S, 방어구 = A */
        public final double index;
        public final double tier;
        /** 방어구의 부위 몫 (무기 · 활 = 1). */
        public final double share;
        /** 다듬은 사는 값 (모드 배수를 곱하기 전). */
        public final int price;
        /** 덧붙임 (3.94.16: 느린 무기 · 고급 재료 하한). */
        public final String note;

        Value(String kind, double index, double tier, double share, double price) {
            this(kind, index, tier, share, price, "");
        }

        Value(String kind, double index, double tier, double share, double price, String note) {
            this.kind = kind;
            this.index = index;
            this.tier = tier;
            this.share = share;
            this.price = round(price);
            this.note = note == null ? "" : note;
        }

        /** 값 계산의 근거 (상점의 basis · 내보내기에 적는다). */
        public String basis() {
            return String.format(Locale.ROOT, "성능 %s %.2f → 단계 %.2f", kind.equals("armor") ? "A" : "S", index, tier) + (note.isEmpty() ? "" : " · " + note);
        }
    }

    public static final String RWA_BOW = "net.fabric_extras.ranged_weapon.api.CustomBow";
    public static final String RWA_CROSSBOW = "net.fabric_extras.ranged_weapon.api.CustomCrossbow";

    /** 이 장비를 성능으로 값 매길 수 있으면 그 값, 아니면 null. */
    public static Value of(ItemStack s, PricingConfig pc) {
        if (s == null || s.isEmpty()) return null;
        String kind = GearReport.kind(s);
        if (kind == null) return null;
        switch (kind) {
            case "weapon":
                return melee(s, pc);
            case "ranged":
                return ranged(s, pc);
            case "armor":
                return armor(s, pc);
            default:
                return null;   // 방패 · 도구 · 지팡이 — 그대로
        }
    }

    // ------------------------------------------------------------------ 능력치

    /** 이 칸에 들었을 때의 능력치: 덧셈은 add, 기본값 곱(MULTIPLY_BASE)은 mul (이름 = 능력치 ID). 전체 곱(MULTIPLY_TOTAL)은 보지 않는다 (시안과 같게). */
    static final class Stats {
        final Map<String, Double> add = new HashMap<>(), mul = new HashMap<>();

        double add(String n) {
            return add.getOrDefault(n, 0.0);
        }

        double mul(String n) {
            return mul.getOrDefault(n, 0.0);
        }

        /** 마법 능력치(주문 위력)가 있나 — 근접 성능으로 잴 수 없는 무기. */
        boolean spell() {
            for (String n : add.keySet()) if (n.startsWith("spell_power:") || n.contains("spell_power")) return true;
            for (String n : mul.keySet()) if (n.startsWith("spell_power:") || n.contains("spell_power")) return true;
            return false;
        }
    }

    static Stats stats(ItemStack s, EquipmentSlot slot) {
        Stats st = new Stats();
        for (Map.Entry<Attribute, AttributeModifier> e : s.getAttributeModifiers(slot).entries()) {
            ResourceLocation rl = BuiltInRegistries.ATTRIBUTE.getKey(e.getKey());
            if (rl == null) continue;
            String n = rl.toString();
            AttributeModifier m = e.getValue();
            if (m.getOperation() == AttributeModifier.Operation.ADDITION) st.add.merge(n, m.getAmount(), Double::sum);
            else if (m.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE) st.mul.merge(n, m.getAmount(), Double::sum);
        }
        return st;
    }

    // ------------------------------------------------------------------ 근접 · 활

    public static double meleeIndex(double attackDamage, double attackSpeed) {
        return (1 + attackDamage) * Math.sqrt(Math.max(0.05, 4 + attackSpeed));
    }

    static Value melee(ItemStack s, PricingConfig pc) {
        Stats st = stats(s, EquipmentSlot.MAINHAND);
        if (st.spell()) return null;   // Arsenal 의 마법 지팡이 등: 성능이 주문 위력이라 근접 성능으로 잴 수 없다 — 지금 값 그대로
        return meleeValue(st.add("minecraft:generic.attack_damage"), st.add("minecraft:generic.attack_speed"), premium(s, pc), pc);
    }

    /**
     * 3.94.16 (GP-4, 사용자 12-05 12:16 "한방이 센 무기는 공격 속도가 느린 만큼 … 저렴하게" → 고른 것 「느린 만큼, 네더라이트 같은 고급 재료는 그래도 값이 좀 있게」):
     * 검(초당 1.6)보다 느린 무기는 성능 S × √(속도 ÷ 1.6) — 초당 피해(한 방 × 속도)가 같으면 같은 값. 검보다 빠르거나 같은 무기는 3.94.15 그대로.
     * 고급 재료(네더라이트 · 루비 · 에테르늄) 느린 무기는 네더라이트급 값(gearTierNetherite)까지는 받는다 — 단, 3.94.15 값보다 비싸지지는 않게.
     */
    public static Value meleeValue(double attackDamage, double attackSpeed, boolean premium, PricingConfig pc) {
        double spd = 4 + attackSpeed;
        double S0 = meleeIndex(attackDamage, attackSpeed);
        double S = slowIndex(S0, spd, pc);
        double T = tierS(S);
        double p = weaponPrice(T, pc);
        String note = S < S0 ? String.format(Locale.ROOT, "느린 무기 (초당 %.2f, 3.94.15 S %.2f)", spd, S0) : "";
        if (S < S0 && premium) {
            double floor = Math.min(weaponPrice(tierS(S0), pc), pc.gearTierNetherite);
            if (floor > p) {
                p = floor;
                note += " · 고급 재료 하한";
            }
        }
        return new Value("weapon", S, T, 1, p, note);
    }

    /** 느린 무기의 성능: 검 속도(gearSlowSpeed)보다 느리면 느린 만큼 — 초당 피해 기준. */
    public static double slowIndex(double S, double speed, PricingConfig pc) {
        if (pc.gearSlowSpeed <= 0 || speed >= pc.gearSlowSpeed) return S;
        return S * Math.sqrt(Math.max(0.05, speed) / pc.gearSlowSpeed);
    }

    /** 고급 재료로 만든 무기인가 — 아이템 ID 에 gearPremiumWords (네더라이트 · 루비 · 에테르늄) 가 든 것. */
    public static boolean premium(ItemStack s, PricingConfig pc) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(s.getItem());
        if (id == null) return false;
        String path = id.getPath();
        for (String w : pc.gearPremiumWords) if (!w.isEmpty() && path.contains(w)) return true;
        return false;
    }

    static boolean rwa(Class<?> k, String name) {
        for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass()) if (c.getName().equals(name)) return true;
        return false;
    }

    /** 바닐라 활 · 쇠뇌 그 자체, 또는 활 무기 API 의 활 · 쇠뇌 — true = 쇠뇌, false = 활, null = 성능으로 잴 수 없는 특수한 활 (자동 장전 쇠뇌 · 보석 활 · 새총 등). */
    public static Boolean crossbow(ItemStack s) {
        Class<?> k = s.getItem().getClass();
        if (k == BowItem.class || rwa(k, RWA_BOW)) return false;
        if (k == CrossbowItem.class || rwa(k, RWA_CROSSBOW)) return true;
        return null;
    }

    static Value ranged(ItemStack s, PricingConfig pc) {
        Boolean cross = crossbow(s);
        if (cross == null) return null;
        Stats st = stats(s, EquipmentSlot.MAINHAND);
        double d = st.add.containsKey("ranged_weapon:damage") ? st.add("ranged_weapon:damage") : (cross ? 9 : 6);
        double pull = 1 + (st.add.containsKey("ranged_weapon:pull_time") ? st.add("ranged_weapon:pull_time") : (cross ? 0.25 : 0));
        if (d <= 0 || pull <= 0.05) return null;
        double S = d / Math.sqrt(pull);
        double T = tierS(S);
        return new Value("ranged", S, T, 1, weaponPrice(T, pc));
    }

    public static double tierS(double S) {
        if (S <= 8.07) return 2 + (S - 8.07) / 1.25;
        if (S <= 8.93) return 2 + (S - 8.07) / 0.86;
        if (S <= 10.06) return 3 + (S - 8.93) / 1.13;
        return 4 + (S - 10.06) / 1.13;
    }

    // ------------------------------------------------------------------ 방어구

    static final String[] SCHOOL = {"spell_power:arcane", "spell_power:fire", "spell_power:frost", "spell_power:healing", "spell_power:soul", "spell_power:lightning",
            "irons_spellbooks:fire_spell_power", "irons_spellbooks:ice_spell_power", "irons_spellbooks:lightning_spell_power", "irons_spellbooks:holy_spell_power",
            "irons_spellbooks:ender_spell_power", "irons_spellbooks:blood_spell_power", "irons_spellbooks:evocation_spell_power", "irons_spellbooks:nature_spell_power"};
    static final String[] PHYS = {"minecraft:generic.attack_damage", "ranged_weapon:damage"};
    static final String[] SPEED = {"minecraft:generic.attack_speed", "spell_power:haste", "ranged_weapon:haste"};
    static final String[] FLAT_SPELL = {"spell_power:healing", "spell_power:arcane", "spell_power:fire", "spell_power:frost"};

    /** 가장 큰 것 + 나머지 합의 ¼. */
    static double best(Map<String, Double> m, String[] keys) {
        double[] v = new double[keys.length];
        for (int i = 0; i < keys.length; i++) v[i] = m.getOrDefault(keys[i], 0.0);
        Arrays.sort(v);
        double rest = 0;
        for (int i = 0; i < v.length - 1; i++) rest += v[i];
        return v[v.length - 1] + 0.25 * rest;
    }

    /** 직업 능력치를 방어 점수로 (조각마다 −5 ~ 12). */
    static double classPart(Stats st) {
        double c = 16 * (st.mul("irons_spellbooks:spell_power") + best(st.mul, SCHOOL));
        c += 27 * best(st.mul, PHYS) + 20 * best(st.mul, SPEED);
        c += 27 * st.mul("spell_engine:evasion_chance") + 13 * st.mul("spell_power:critical_chance") + 5 * st.mul("spell_power:critical_damage");
        c += 1.6 * best(st.add, FLAT_SPELL) + 20 * st.mul("irons_spellbooks:cooldown_reduction");
        c += 1.35 * Math.min(st.add("minecraft:generic.max_health"), 10);
        c += Math.min(5, 0.005 * st.add("irons_spellbooks:max_mana"));
        return Math.max(-5, Math.min(c, 12));
    }

    public static double share(EquipmentSlot slot) {
        switch (slot) {
            case HEAD:
            case FEET:
                return 0.15;
            case CHEST:
                return 0.40;
            case LEGS:
                return 0.30;
            default:
                return 0.25;
        }
    }

    static Value armor(ItemStack s, PricingConfig pc) {
        EquipmentSlot slot = s.getItem() instanceof ArmorItem a ? a.getEquipmentSlot() : EquipmentSlot.MAINHAND;
        Stats st = stats(s, slot);
        double base = st.add("minecraft:generic.armor") + 0.5 * st.add("minecraft:generic.armor_toughness") + 10 * st.add("minecraft:generic.knockback_resistance");
        double cls = classPart(st);
        if (base <= 0 && cls == 0) return null;   // 지키는 능력치가 없는 착용품 (배낭 등) — 지금 값 그대로
        double sh = share(slot);
        double A = (base + cls) / sh;
        double T = tierA(A);
        return new Value("armor", A, T, sh, pc.gearArmorSet * weaponPrice(T, pc) * sh);
    }

    public static double tierA(double A) {
        if (A <= 15) return 2 + (A - 15) / 7.5;
        if (A <= 24) return 2 + (A - 15) / 9;
        if (A <= 30) return 3 + (A - 24) / 6;
        return 4 + 2 * Math.log(A / 30) / Math.log(2);
    }

    // ------------------------------------------------------------------ 값

    /** 단계 → 무기 한 자루 값 (다듬기 전). */
    public static double weaponPrice(double T, PricingConfig pc) {
        T = Math.min(T, pc.gearTierMax);
        double p;
        if (T <= 2) p = pc.gearTierIron * Math.pow(pc.gearTierBelow, T - 2);
        else if (T <= 3) p = pc.gearTierIron * Math.pow(pc.gearTierDiamond / pc.gearTierIron, T - 2);
        else if (T <= 4) p = pc.gearTierDiamond * Math.pow(pc.gearTierNetherite / pc.gearTierDiamond, T - 3);
        else p = pc.gearTierNetherite * Math.pow(pc.gearTierStep, T - 4);
        return Math.max(100, p);
    }

    /** 값 다듬기: 10만 G 부터는 500 G 단위 (그 아래는 상점의 보통 다듬기). */
    public static int round(double p) {
        if (p >= 100_000) return (int) Math.min(50_000_000L, Math.round(p / 500.0) * 500);
        return Pricing.nice(p);
    }
}
