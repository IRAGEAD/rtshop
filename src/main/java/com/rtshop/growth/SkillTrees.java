package com.rtshop.growth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.1.0 스킬 트리 (사용자 12-08 답: C 「가 · 나무 그림」 · 세기 「나 · 보통」 — 나무를 다 찍으면 그 직업의 힘이 약 2배).
 * 직업마다 갈래 셋 × 다섯 칸 + 끝 칸 하나 (세 갈래를 다 찍으면). 칸의 효과는 직업 수치(Jobs.stat 의 열쇠)에 더하는 값.
 * 값: 1 · 2 칸 1점, 3 · 4 칸 2점, 5 칸 3점, 끝 칸 5점 = 32점. 생활 직업은 칸마다 필요한 직업 레벨 (1 · 5 · 10 · 15 · 20, 끝 칸 25).
 * 이름 · 갈래 이름은 언어 파일 (rtshop.growth.<직업>.<칸>, rtshop.growth.<직업>.b0~2).
 */
public final class SkillTrees {
    private SkillTrees() {
    }

    public static final int[] COST = {1, 1, 2, 2, 3};
    public static final int CAP_COST = 5;
    public static final int[] LIFE_LEVEL = {1, 5, 10, 15, 20};
    public static final int CAP_LEVEL = 25;

    public record Node(String id, int branch, int tier, int cost, int level, Map<String, Double> effects) {
        public boolean capstone() {
            return tier == 5;
        }
    }

    public record Tree(String job, boolean life, int[] colors, List<Node> nodes) {
        public Node node(String id) {
            for (Node n : nodes) if (n.id().equals(id)) return n;
            return null;
        }
    }

    private static final Map<String, Tree> TREES = new LinkedHashMap<>();

    /** 칸 하나의 효과: "열쇠", 값, "열쇠", 값 … */
    private static Map<String, Double> fx(Object... kv) {
        Map<String, Double> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        return m;
    }

    /** branches[b][t] = 효과 (fx), cap = 끝 칸 효과. */
    private static void tree(String job, boolean life, int[] colors, Map<String, Double>[][] branches, Map<String, Double> cap) {
        List<Node> nodes = new ArrayList<>();
        String[] ids = {"a", "b", "c"};
        for (int b = 0; b < 3; b++) {
            for (int t = 0; t < 5; t++) {
                nodes.add(new Node(ids[b] + (t + 1), b, t, COST[t], life ? LIFE_LEVEL[t] : 1, branches[b][t]));
            }
        }
        nodes.add(new Node("cap", -1, 5, CAP_COST, life ? CAP_LEVEL : 1, cap));
        TREES.put(job, new Tree(job, life, colors, nodes));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Double>[] row(Map<String, Double>... m) {
        return m;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Double>[][] rows(Map<String, Double>[]... r) {
        return r;
    }

    /** 한 열쇠만 다섯 칸에 다른 값으로. */
    private static Map<String, Double>[] same(String key, double... v) {
        @SuppressWarnings("unchecked")
        Map<String, Double>[] out = new Map[5];
        for (int i = 0; i < 5; i++) out[i] = fx(key, v[i]);
        return out;
    }

    static {
        // ---- 전투
        tree("swordsman", false, new int[]{0xEC7860, 0x6EBEEC, 0x96D678}, rows(
                same("critDamage", 0.04, 0.04, 0.06, 0.06, 0.08),
                row(fx("attackSpeed", 0.03), fx("moveSpeed", 0.02), fx("attackSpeed", 0.04), fx("moveSpeed", 0.03), fx("attackSpeed", 0.05)),
                row(fx("damageTaken", 0.02), fx("knockbackResist", 0.05), fx("damageTaken", 0.03), fx("maxHealth", 2), fx("damageTaken", 0.04))),
                fx("critDamage", 0.15, "attackSpeed", 0.05));
        tree("warrior", false, new int[]{0xE89048, 0xD8505A, 0xC8B45A}, rows(
                same("jobWeaponDamage", 0.02, 0.02, 0.02, 0.02, 0.02),
                row(fx("maxHealth", 1), fx("maxHealth", 1), fx("damageTaken", 0.02), fx("maxHealth", 2), fx("damageTaken", 0.03)),
                row(fx("moveSpeed", 0.02), fx("knockbackResist", 0.05), fx("attackSpeed", 0.03), fx("moveSpeed", 0.03), fx("knockbackResist", 0.10))),
                fx("jobWeaponDamage", 0.05, "maxHealth", 2));
        tree("tank", false, new int[]{0x9AA4B4, 0x6E9AE0, 0x8CC07A}, rows(
                same("damageTaken", 0.02, 0.02, 0.02, 0.02, 0.02),
                row(fx("shieldReflect", 0.01), fx("shieldKnockback", 0.15), fx("shieldReflect", 0.01), fx("shieldKnockback", 0.20), fx("shieldReflect", 0.02)),
                row(fx("maxHealth", 1), fx("knockbackResist", 0.05), fx("maxHealth", 1), fx("knockbackResist", 0.10), fx("armor", 2))),
                fx("damageTaken", 0.05, "maxHealth", 2));
        tree("archer", false, new int[]{0xE6C85A, 0xB48C5A, 0x7CCC9A}, rows(
                same("distanceBonus", 0.02, 0.02, 0.03, 0.03, 0.05),
                same("arrowSave", 0.02, 0.02, 0.02, 0.02, 0.02),
                row(fx("moveSpeed", 0.02), fx("maxHealth", 1), fx("moveSpeed", 0.02), fx("maxHealth", 1), fx("jobWeaponDamage", 0.05))),
                fx("distanceBonus", 0.05, "jobWeaponDamage", 0.05));
        tree("mage", false, new int[]{0xB48CFF, 0x5AB4F0, 0xE6A0C8}, rows(
                same("spellPower", 0.01, 0.02, 0.02, 0.02, 0.03),
                same("maxMana", 0.02, 0.02, 0.02, 0.02, 0.02),
                row(fx("maxHealth", 1), fx("damageTaken", 0.02), fx("maxHealth", 1), fx("damageTaken", 0.02), fx("moveSpeed", 0.03))),
                fx("spellPower", 0.05, "maxMana", 0.05));
        // ---- 생활 (레벨 × 1.5 와 함께 — 농부 별 등급 +35% → Lv 30 · 나무를 다 찍으면 약 +77%)
        tree("farmer", true, new int[]{0xA0784A, 0xF0D264, 0x8CD27A}, rows(
                same("extraHarvest", 0.01, 0.02, 0.02, 0.02, 0.03),
                same("starUp", 0.03, 0.03, 0.04, 0.05, 0.05),
                same("jobXp", 0.05, 0.05, 0.10, 0.10, 0.10)),
                fx("extraHarvest", 0.05, "starUp", 0.05));
        tree("fisher", true, new int[]{0x5AAAE6, 0xF0C85A, 0x8CD27A}, rows(
                same("extraFish", 0.01, 0.01, 0.02, 0.02, 0.02),
                same("fishSell", 0.02, 0.02, 0.03, 0.03, 0.04),
                same("jobXp", 0.05, 0.05, 0.10, 0.10, 0.10)),
                fx("extraFish", 0.03, "fishSell", 0.05));
        tree("miner", true, new int[]{0xB4B4BE, 0x5AD2C8, 0xF0C85A}, rows(
                same("mineSpeed", 0.02, 0.02, 0.03, 0.03, 0.05),
                same("extraOre", 0.01, 0.01, 0.02, 0.02, 0.02),
                same("oreSell", 0.02, 0.02, 0.03, 0.03, 0.04)),
                fx("extraOre", 0.03, "oreSell", 0.05));
        tree("cook", true, new int[]{0xE6825A, 0xF0C85A, 0x8CD27A}, rows(
                same("foodBonus", 0.02, 0.02, 0.03, 0.03, 0.04),
                same("dishSell", 0.03, 0.03, 0.04, 0.05, 0.05),
                same("jobXp", 0.05, 0.05, 0.10, 0.10, 0.10)),
                fx("foodBonus", 0.05, "dishSell", 0.05));
    }

    public static Tree of(String job) {
        return job == null ? null : TREES.get(job);
    }

    public static Map<String, Tree> all() {
        return TREES;
    }

    /** 이 나무를 다 찍는 데 드는 점수. */
    public static int fullCost(Tree t) {
        int n = 0;
        for (Node x : t.nodes()) n += x.cost();
        return n;
    }
}
