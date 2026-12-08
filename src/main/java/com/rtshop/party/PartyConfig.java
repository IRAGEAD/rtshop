package com.rtshop.party;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** config/rtshop/party.json : 파티 인원, 보스 처치 인정 기준, 보스 목록. */
public final class PartyConfig {
    public int maxMembers = 12;
    /** 보스 최대 체력의 몇 % 이상을 직접 입혀야 처치로 인정하는가. */
    public double bossCreditPercent = 10.0;
    /**
     * 3.90.4 (Q-2, 사용자 11-30 09:38 "인원이 많으면 기준을 낮추는 식으로"): 처치 인정 기준 = bossCreditPercent 와
     * "공평한 몫(100% ÷ 함께 싸운 사람 수) × bossCreditFairShare" 가운데 작은 쪽. 0.5 = 공평한 몫의 절반 (4명 10% · 8명 6.25% · 12명 4.17%). 0 = 끔 (늘 bossCreditPercent).
     */
    public double bossCreditFairShare = 0.5;
    /**
     * 3.90.4 (Q-1): 보스별 체력 배율 (엔티티 ID → 배율, 1 = 그대로 · 0.5 = 절반 · 2 = 두 배). 최대 체력을 바꾸는 대신 받는 피해를 배율로 나눈다
     * (인원별 보정과 같은 방식 — 체력 한도 1024 에 걸리지 않음). 인원별 보정과 곱해진다. 레이드 보스는 레이드의 배율만 쓴다.
     */
    public final java.util.Map<String, Double> bossHealthMul = new java.util.LinkedHashMap<>();
    /**
     * 보스별 체력 배율의 기본값 — 사용자가 체력 표(docs/boss_health_3904.md)를 보고 정한 값.
     * (11-30 10:2x) 선장 카스(밤의 망령) 300 → 240 (×0.8, 「라」), 위더 600 → 450 (×0.75), 일루저너 1,000 은 유지.
     * (11-30 10:4x, Q-6 "1장의 보스들에 비해 후반의 보스들의 체력이 더 낮은 것 같은데" → 「다 · 뒤로 갈수록 뚜렷이」)
     * 2장의 보스 ×2 · 3장의 보스 ×2.5 (네라키스는 방어 20 이라 그대로) · 4장의 보스 ×1.3 · 종장의 이그니스 ×1.6.
     * 여러 장에 나오는 위더 · 워든과 엔더 드래곤 · 엘더 가디언 · 스킬라 · 월드 보스는 그대로.
     */
    /**
     * 3.94.21 (WN-1, 사용자 12-06 20:16 "1장의 첫 보스인 위더를 너프시켜줘. 지금 너무 강해서 클리어를 한 사람이 아예 없어." → 표를 보고 고른 「나. 보통」):
     * 위더(모드팩의 Wither: Reincarnated 가 체력 600 · 해골 16 · 큰 해골 22 + 폭발 18 · 돌진 30 으로 바꿔 놓음)의 체력 배율 0.75 → 0.5
     * (혼자 450 → 300 = 바닐라 위더, 2명 540 · 4명 1,020) + 위더가 플레이어에게 주는 피해 ×0.65 (−35%, 아래 bossDamageMul).
     * 옛 기본값(0.75) 그대로인 파일만 한 번 옮긴다 (bossTuneVersion 1). 운영자가 고친 값은 그대로.
     */
    public static final double WITHER_HEALTH_MUL = 0.5, OLD_WITHER_HEALTH_MUL = 0.75, WITHER_DAMAGE_MUL = 0.65;
    /**
     * 3.94.22 (BN-1, 사용자 12-06 21:36 "엔더 드래곤과 뒤틀린 워든 모두 보통으로 변경해줘." — 위더와 같은 「보통」):
     * 엔더 드래곤(Ender Dragon Plus 가 세계에 들어올 때 체력 400 · 기술 피해 = 10 × 배율, 종언의 신성 30 으로 바꿔 놓음) 체력 ×0.75 (400 → 300) · 주는 피해 ×0.65,
     * 뒤틀린 워든(ydtwo, 체력 500 · 공격 20) 체력 ×0.75 (500 → 375) · 주는 피해 ×0.65. 옛 파일에는 그 칸이 없을 때만 한 번 적는다 (bossTuneVersion 2).
     */
    public static final List<String> TUNED_3_94_22 = List.of("minecraft:ender_dragon", "ydtwo:twisted_warden");
    public static final double TUNED_HEALTH_MUL = 0.75, TUNED_DAMAGE_MUL = 0.65;
    public static final int BOSS_TUNE_VERSION = 4;
    /**
     * 4.1.2 (사용자 12-09 00:52 「모든 시스템이 보스와 몹 등의 밸런스와 너무 어긋나지 않도록 해줘.」 → 견주기 docs/balance_growth_1209.md 안 「가」):
     * 스킬 트리 · 전직이 쌓이는 뒤쪽 보스를 조금 올림 — 4장 ×1.3 → ×1.5 · 이그니스 ×1.6 → ×1.9 · 월드 보스 셋 ×1.2 (전에는 그대로). 옛 기본값 그대로인 파일만 옮김 (판 4).
     */
    public static final double OLD_CHAPTER4_HEALTH_MUL = 1.3, CHAPTER4_HEALTH_MUL = 1.5, OLD_IGNIS_HEALTH_MUL = 1.6, IGNIS_HEALTH_MUL = 1.9, WORLD_BOSS_HEALTH_MUL = 1.2;
    public static final String IGNIS = "cataclysm:ignis";
    public static final List<String> WORLD_BOSSES = List.of("bosses_of_mass_destruction:obsidilith", "bosses_of_mass_destruction:gauntlet",
            "bosses_of_mass_destruction:void_blossom");
    /**
     * 3.94.23 (BN-2, 사용자 12-06 22:45 "모두 네 추천대로 진행해줘." — docs/review_bosses_ch2plus_39422.md 6절의 추천안):
     * ① 방어가 높은데 체력까지 2배였던 두 보스: 애쉬로드(방어 25) ×2 → ×1.2 (250 → 300), 시로크(방어 20 · 실제 체력 200) ×2 → ×1.5 (→ 300). 옛 기본값(2.0) 그대로일 때만 옮긴다.
     * ② bossMemberScale: 보스별 「인원 보정의 몫」 (엔티티 ID → 배율, 1 = 그대로 · 0.5 = 한 명마다 +80% 대신 +40% · 0 = 인원 보정 없음).
     *    Cataclysm 의 보스는 1초에 받는 피해에 상한(dpsCap 13 ~ 20)이 있고 그 상한이 우리 배율로 나누기 전에 걸려, 사람이 늘어도 초당 깎는 양이 늘지 않는다 → 8종은 0.5.
     * ③ witherProjectileShare: 위더가 갑옷 상태(Wither: Reincarnated 는 체력 1/3 이하)일 때 플레이어의 투사체(화살 · 주문 투사체)가 주는 피해의 몫.
     *    0 = 모드 그대로(모두 튕김) · 0.5 = 절반만 받음 (기본) · 1 = 온전히 받음. mixin.WitherArmorMixin · rules.WitherArmor.
     */
    public static final String ASHLORD = "block_factorys_bosses:infernal_dragon", SIROK = "block_factorys_bosses:sandworm";
    /** 3.94.23 (BN-3, 사용자 12-06 22:46 "강철의 기사 피해도 줄여줘."): 강철의 기사(공격 30 · 내려찍기 45)가 주는 피해 ×0.65 (19.5 · 29.3). 옛 파일에는 그 칸이 없을 때만. */
    public static final String WROUGHTNAUT = "mowziesmobs:ferrous_wroughtnaut";
    public static final double ASHLORD_HEALTH_MUL = 1.2, SIROK_HEALTH_MUL = 1.5, OLD_CHAPTER2_HEALTH_MUL = 2.0;
    public static final List<String> DPS_CAPPED_BOSSES = List.of("cataclysm:netherite_monstrosity", "cataclysm:ancient_remnant", "cataclysm:the_harbinger",
            "cataclysm:the_leviathan", "cataclysm:ender_guardian", "cataclysm:maledictus", "cataclysm:ignis", "cataclysm:scylla");
    public static final double DPS_CAPPED_MEMBER_SCALE = 0.5;
    public final java.util.Map<String, Double> bossMemberScale = new java.util.LinkedHashMap<>();
    public double witherProjectileShare = 0.5;

    public static java.util.Map<String, Double> defaultBossMemberScale() {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        for (String id : DPS_CAPPED_BOSSES) m.put(id, DPS_CAPPED_MEMBER_SCALE);
        return m;
    }

    /** 옛 파일을 지금 판으로: 1 = 위더 체력 0.75 → 0.5 (옛 기본값일 때만), 2 = 엔더 드래곤 · 뒤틀린 워든의 두 배율 (그 칸이 없을 때만),
     *  3 = 애쉬로드 · 시로크 · 강철의 기사, 4 = 4.1.2 4장 ×1.5 · 이그니스 ×1.9 (옛 기본값일 때만) · 월드 보스 ×1.2 (그 칸이 없을 때만). */
    public static void upgradeTune(java.util.Map<String, Double> health, java.util.Map<String, Double> damage, int from) {
        if (from < 1) {
            Double w = health.get("minecraft:wither");
            if (w != null) health.put("minecraft:wither", upgradeWitherHealth(w));
        }
        if (from < 2) {
            for (String id : TUNED_3_94_22) {
                health.putIfAbsent(id, TUNED_HEALTH_MUL);
                damage.putIfAbsent(id, TUNED_DAMAGE_MUL);
            }
        }
        if (from < 3) {
            Double ash = health.get(ASHLORD), sirok = health.get(SIROK);
            if (ash != null && ash == OLD_CHAPTER2_HEALTH_MUL) health.put(ASHLORD, ASHLORD_HEALTH_MUL);
            if (sirok != null && sirok == OLD_CHAPTER2_HEALTH_MUL) health.put(SIROK, SIROK_HEALTH_MUL);
            damage.putIfAbsent(WROUGHTNAUT, TUNED_DAMAGE_MUL);
        }
        if (from < 4) {   // 4.1.2: 4장 · 이그니스는 옛 기본값 그대로일 때만, 월드 보스는 그 칸이 없을 때만
            for (String id : CHAPTER4_BOSSES) {
                Double v = health.get(id);
                if (v != null && v == OLD_CHAPTER4_HEALTH_MUL) health.put(id, CHAPTER4_HEALTH_MUL);
            }
            Double ig = health.get(IGNIS);
            if (ig != null && ig == OLD_IGNIS_HEALTH_MUL) health.put(IGNIS, IGNIS_HEALTH_MUL);
            for (String id : WORLD_BOSSES) health.putIfAbsent(id, WORLD_BOSS_HEALTH_MUL);
        }
    }
    /**
     * 3.94.21 (WN-1): 보스별 「주는 피해」 배율 (엔티티 ID → 배율, 1 = 그대로 · 0.65 = −35%). 그 보스가 (쏜 것 · 터뜨린 것도) 플레이어에게 주는 피해에 곱한다 —
     * 방어구 계산 앞(LivingHurtEvent)이라 방어구 · 저항은 그 뒤에 그대로 든다. 인원별 공격력 보정(bossDamagePerMember)과 곱해진다. 레이드 보스는 빼고.
     * 불 · 시듦 같은 지속 피해(때린 이가 없는 피해)는 그대로.
     */
    public final java.util.Map<String, Double> bossDamageMul = new java.util.LinkedHashMap<>();

    public static java.util.Map<String, Double> defaultBossDamageMul() {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        m.put("minecraft:wither", WITHER_DAMAGE_MUL);
        for (String id : TUNED_3_94_22) m.put(id, TUNED_DAMAGE_MUL);   // 3.94.22 (BN-1)
        m.put(WROUGHTNAUT, TUNED_DAMAGE_MUL);                           // 3.94.23 (BN-3)
        return m;
    }

    /** 3.94.21 (WN-1): 옛 파일의 위더 체력 배율이 그때의 기본값(0.75) 그대로면 새 기본값(0.5)으로. 운영자가 고친 값은 그대로. */
    public static double upgradeWitherHealth(double mul) {
        return mul == OLD_WITHER_HEALTH_MUL ? WITHER_HEALTH_MUL : mul;
    }

    public static java.util.Map<String, Double> defaultBossHealthMul() {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        m.put("bosses_of_mass_destruction:lich", 0.8);
        m.put("minecraft:wither", WITHER_HEALTH_MUL);   // 3.94.21 (WN-1): 0.75 → 0.5
        for (String id : TUNED_3_94_22) m.put(id, TUNED_HEALTH_MUL);   // 3.94.22 (BN-1): 엔더 드래곤 400 → 300 · 뒤틀린 워든 500 → 375
        for (String id : CHAPTER2_BOSSES) m.put(id, 2.0);
        m.put(ASHLORD, ASHLORD_HEALTH_MUL);   // 3.94.23 (BN-2): 방어 25
        m.put(SIROK, SIROK_HEALTH_MUL);       // 3.94.23 (BN-2): 방어 20 · 실제 체력 200
        for (String id : CHAPTER3_BOSSES) m.put(id, 2.5);
        for (String id : CHAPTER4_BOSSES) m.put(id, CHAPTER4_HEALTH_MUL);   // 4.1.2: 1.3 → 1.5
        m.put(IGNIS, IGNIS_HEALTH_MUL);                                      // 4.1.2: 1.6 → 1.9
        for (String id : WORLD_BOSSES) m.put(id, WORLD_BOSS_HEALTH_MUL);     // 4.1.2: 월드 보스 셋 ×1.2
        return m;
    }

    /** 장별 보스 (이야기 퀘스트가 잡으라고 하는 순서, quests/story.json). */
    public static final List<String> CHAPTER2_BOSSES = List.of("mowziesmobs:ferrous_wroughtnaut", "block_factorys_bosses:underworld_knight", "block_factorys_bosses:sandworm",
            "mowziesmobs:frostmaw", "block_factorys_bosses:yeti", "mowziesmobs:sculptor", "block_factorys_bosses:infernal_dragon", "mowziesmobs:umvuthi");
    public static final List<String> CHAPTER3_BOSSES = List.of("aquamirae:maze_mother", "aquamirae:captain_cornelia");
    public static final List<String> CHAPTER4_BOSSES = List.of("cataclysm:netherite_monstrosity", "cataclysm:ancient_remnant", "cataclysm:the_harbinger",
            "cataclysm:the_leviathan", "cataclysm:ender_guardian", "cataclysm:maledictus");
    /** 일반 몹 처치 목표를 함께 채우는 파티원 거리 (블록). */
    public int shareRadius = 64;
    /** 파티원끼리 PvP 피해를 막는다. */
    public boolean noFriendlyFire = true;
    /**
     * 3.90 (사용자 11-29 18:03 「나」): 함께 싸우는 사람 수에 따른 보스 보정 — 둘째 사람부터 한 명마다 체력 · 공격력을 올림 (혼자는 그대로). 수치는 아래.
     * 세계의 보스는 처음 맞을 때 때린 사람의 파티원 가운데 bossScaleRadius 칸 안에 있는 사람을 센다.
     */
    public boolean bossScale = true;
    /**
     * 3.94.15 (BM-1, 사용자 12-05 03:29 "보스전에서 솔로 플레이보다 다인 플레이가 더 쉽도록 해줘" → 「체력 +80%」): 체력 +80% · 공격력 +0% —
     * 한 사람이 깎아야 하는 몫이 2명 90% · 4명 85% · 8명 82.5% · 12명 81.7% (여럿일수록 쉬움), 인원이 많아도 보스가 더 세게 때리지 않는다.
     * 그 전(3.90.4 Q-4 「라」)은 체력 +120% · 공격력 +5% (한 사람 몫 2명 110% · 12명 118%), 3.90 은 +50%.
     * 옛 기본값(체력 0.5 · 1.2, 공격력 0.05) 그대로인 파일은 한 번 새 기본값으로 바뀐다 (bossScaleVersion 3). 운영자가 고친 값은 그대로.
     */
    public double bossHealthPerMember = 0.80, bossDamagePerMember = 0.0;
    /**
     * 3.90.4 (Q-7, 사용자 11-30 10:43 "처치가 불가능할 정도로 강하게 하진 말아줘") 안전장치 둘:
     * bossHealthMulCap = 체력 배율의 천장 (인원 배율 × 보스별 배율이 이 값을 넘지 않음, 0 = 천장 없음). 기본 20 —
     * 3.94.15 의 +80% 로는 3장 보스(×2.5)만 11명부터 걸린다 (2장 보스 ×2 · 이그니스 ×1.6 은 12명이어도 아래). 그보다 적은 인원은 고른 수치 그대로.
     * bossHealScale = 배율이 1 보다 큰 보스의 회복량을 배율로 나눈다 (받는 피해를 나누는 방식이라, 그대로 두면 보스의 회복이 배율만큼 세지는 것을 막음).
     */
    public double bossHealthMulCap = 20.0;
    public boolean bossHealScale = true;
    public static final int BOSS_SCALE_VERSION = 3;
    public static final double OLD_BOSS_HEALTH_PER_MEMBER = 0.50;
    /** 3.90.4 ~ 3.94.14 의 기본값 (bossScaleVersion 2). */
    public static final double OLD2_BOSS_HEALTH_PER_MEMBER = 1.20, OLD2_BOSS_DAMAGE_PER_MEMBER = 0.05;
    public int bossScaleRadius = 64;
    /** 3.90 (M-36): 파티원 윤곽 · 핑. pingSeconds = 핑이 보이는 시간, pingRange = 핑을 찍을 수 있는 거리(칸), pingBurst / pingWindowSeconds = 도배 막기 (3초에 2번). */
    public boolean outlines = true, pings = true;
    public int pingSeconds = 8, pingRange = 128, pingBurst = 2, pingWindowSeconds = 3;
    public final Set<String> bosses = new LinkedHashSet<>();

    public static final List<String> DEFAULT_BOSSES = List.of(
            "minecraft:wither", "minecraft:ender_dragon", "minecraft:elder_guardian", "minecraft:warden",
            "mowziesmobs:ferrous_wroughtnaut", "mowziesmobs:frostmaw", "mowziesmobs:umvuthi", "mowziesmobs:sculptor",
            "aquamirae:captain_cornelia", "aquamirae:maze_mother",
            "cataclysm:ignis", "cataclysm:netherite_monstrosity", "cataclysm:ender_guardian", "cataclysm:the_harbinger",
            "cataclysm:the_leviathan", "cataclysm:ancient_remnant", "cataclysm:maledictus", "cataclysm:scylla",
            "illusioner:illusioner",
            "block_factorys_bosses:underworld_knight", "block_factorys_bosses:yeti", "block_factorys_bosses:kraken",
            "block_factorys_bosses:sandworm", "block_factorys_bosses:infernal_dragon", "bosses_of_mass_destruction:lich",
            "bosses_of_mass_destruction:obsidilith", "bosses_of_mass_destruction:gauntlet", "bosses_of_mass_destruction:void_blossom");
    /** 3.33 에서 더한 보스 (Bosses'Rise): 예전 설정 파일에도 한 번 넣어 준다. */
    private static final List<String> ADDED_333 = List.of("block_factorys_bosses:underworld_knight", "block_factorys_bosses:yeti",
            "block_factorys_bosses:kraken", "block_factorys_bosses:sandworm", "block_factorys_bosses:infernal_dragon");
    /** 3.90 에서 더한 보스 (Bosses of Mass Destruction 의 Night Lich = 선장 카스): 예전 설정 파일에도 한 번 넣어 준다. */
    public static final List<String> ADDED_390 = List.of("bosses_of_mass_destruction:lich");
    /** 3.90.4 (Q-5) 에서 더한 보스 (월드 보스: 옵시딜리스 · 지옥의 건틀릿 · 공허의 꽃): 인원별 보정 · 처치 인정 · 순위 기록을 받는다. */
    public static final List<String> ADDED_3904 = List.of("bosses_of_mass_destruction:obsidilith", "bosses_of_mass_destruction:gauntlet",
            "bosses_of_mass_destruction:void_blossom");
    /** 지금 파일에 적는 bossesAdded 값. */
    public static final int BOSSES_ADDED = 3904;

    /** 직접 때릴 수 없는 보스(Qliphoth Awakening): 피해량 대신 "그 자리에서 함께 싸운 사람"을 처치로 친다. */
    public static final List<String> DEFAULT_ARENA_BOSSES = List.of("fdbosses:chesed", "fdbosses:malkuth", "fdbosses:geburah");
    public final java.util.Set<String> arenaBosses = new java.util.LinkedHashSet<>();
    public int arenaRadius = 64;

    private static PartyConfig current;

    public static synchronized PartyConfig get() {
        if (current == null) current = load();
        return current;
    }

    public static synchronized void reload() {
        current = null;
    }

    public static synchronized void setForTest(PartyConfig c) {
        current = c;
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("party.json");
    }

    public static PartyConfig fresh() {
        PartyConfig c = new PartyConfig();
        c.bosses.addAll(DEFAULT_BOSSES);
        c.arenaBosses.addAll(DEFAULT_ARENA_BOSSES);
        c.bossHealthMul.putAll(defaultBossHealthMul());
        c.bossDamageMul.putAll(defaultBossDamageMul());
        c.bossMemberScale.putAll(defaultBossMemberScale());
        return c;
    }

    private static PartyConfig load() {
        PartyConfig c = fresh();
        Path f = file();
        try {
            if (Files.exists(f)) {
                JsonObject o = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("maxMembers")) c.maxMembers = Math.max(2, Math.min(64, o.get("maxMembers").getAsInt()));
                if (o.has("bossCreditPercent")) c.bossCreditPercent = Math.max(0, Math.min(100, o.get("bossCreditPercent").getAsDouble()));
                // 3.23.0 테스트판의 기본값 5% 는 새 기본값 10% 로 올린다
                if (c.bossCreditPercent == 5.0 && !o.has("version")) {
                    c.bossCreditPercent = 10.0;
                    o.addProperty("version", 2);
                    o.addProperty("bossCreditPercent", 10.0);
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(o), StandardCharsets.UTF_8);
                }
                if (o.has("shareRadius")) c.shareRadius = Math.max(0, o.get("shareRadius").getAsInt());
                if (o.has("noFriendlyFire")) c.noFriendlyFire = o.get("noFriendlyFire").getAsBoolean();
                if (o.has("bosses")) {
                    c.bosses.clear();
                    for (JsonElement e : o.getAsJsonArray("bosses")) c.bosses.add(e.getAsString());
                }
                if (o.has("arenaBosses")) {
                    c.arenaBosses.clear();
                    for (JsonElement e : o.getAsJsonArray("arenaBosses")) c.arenaBosses.add(e.getAsString());
                }
                if (o.has("arenaRadius")) c.arenaRadius = Math.max(8, o.get("arenaRadius").getAsInt());
                if (o.has("bossScale")) c.bossScale = o.get("bossScale").getAsBoolean();
                if (o.has("bossHealthPerMember")) c.bossHealthPerMember = Math.max(0, Math.min(10, o.get("bossHealthPerMember").getAsDouble()));
                if (o.has("bossDamagePerMember")) c.bossDamagePerMember = Math.max(0, Math.min(10, o.get("bossDamagePerMember").getAsDouble()));
                if (o.has("bossScaleRadius")) c.bossScaleRadius = Math.max(8, Math.min(256, o.get("bossScaleRadius").getAsInt()));
                if (o.has("bossHealthMulCap")) c.bossHealthMulCap = Math.max(0, Math.min(1000, o.get("bossHealthMulCap").getAsDouble()));
                if (o.has("bossHealScale")) c.bossHealScale = o.get("bossHealScale").getAsBoolean();
                int scaleVersion = o.has("bossScaleVersion") ? o.get("bossScaleVersion").getAsInt() : (o.has("bossHealthPerMember") ? 1 : BOSS_SCALE_VERSION);
                boolean scaleOld = scaleVersion < BOSS_SCALE_VERSION;
                if (scaleOld) {
                    c.bossHealthPerMember = upgradeScale(c.bossHealthPerMember);
                    c.bossDamagePerMember = upgradeDamage(c.bossDamagePerMember);
                }
                if (o.has("outlines")) c.outlines = o.get("outlines").getAsBoolean();
                if (o.has("pings")) c.pings = o.get("pings").getAsBoolean();
                if (o.has("pingSeconds")) c.pingSeconds = Math.max(2, Math.min(60, o.get("pingSeconds").getAsInt()));
                if (o.has("pingRange")) c.pingRange = Math.max(8, Math.min(512, o.get("pingRange").getAsInt()));
                if (o.has("pingBurst")) c.pingBurst = Math.max(1, Math.min(20, o.get("pingBurst").getAsInt()));
                if (o.has("pingWindowSeconds")) c.pingWindowSeconds = Math.max(1, Math.min(60, o.get("pingWindowSeconds").getAsInt()));
                if (o.has("bossCreditFairShare")) c.bossCreditFairShare = Math.max(0, Math.min(1, o.get("bossCreditFairShare").getAsDouble()));
                if (o.has("bossHealthMul") && o.get("bossHealthMul").isJsonObject()) {
                    c.bossHealthMul.clear();   // 파일에 적힌 것만 쓴다 (운영자가 지운 보스는 그대로 1배). 이 칸이 없는 옛 파일은 기본값이 한 번 적힌다
                    for (java.util.Map.Entry<String, JsonElement> e : o.getAsJsonObject("bossHealthMul").entrySet()) {
                        try {
                            c.bossHealthMul.put(e.getKey(), Math.max(0.05, Math.min(50, e.getValue().getAsDouble())));
                        } catch (Exception ignored) {
                        }
                    }
                }
                if (o.has("bossDamageMul") && o.get("bossDamageMul").isJsonObject()) {
                    c.bossDamageMul.clear();   // 파일에 적힌 것만 쓴다. 이 칸이 없는 옛 파일은 기본값(위더 0.65)이 한 번 적힌다
                    for (java.util.Map.Entry<String, JsonElement> e : o.getAsJsonObject("bossDamageMul").entrySet()) {
                        try {
                            c.bossDamageMul.put(e.getKey(), Math.max(0.05, Math.min(10, e.getValue().getAsDouble())));
                        } catch (Exception ignored) {
                        }
                    }
                }
                // 3.94.21 (WN-1): 위더 체력 배율이 옛 기본값 그대로면 한 번 새 기본값으로
                if (o.has("bossMemberScale") && o.get("bossMemberScale").isJsonObject()) {
                    c.bossMemberScale.clear();   // 파일에 적힌 것만 쓴다. 이 칸이 없는 옛 파일은 기본값(대격변 8종 0.5)이 한 번 적힌다
                    for (java.util.Map.Entry<String, JsonElement> e : o.getAsJsonObject("bossMemberScale").entrySet()) {
                        try {
                            c.bossMemberScale.put(e.getKey(), Math.max(0, Math.min(10, e.getValue().getAsDouble())));
                        } catch (Exception ignored) {
                        }
                    }
                }
                if (o.has("witherProjectileShare")) c.witherProjectileShare = Math.max(0, Math.min(1, o.get("witherProjectileShare").getAsDouble()));
                // 3.94.22 (BN-1): 엔더 드래곤 · 뒤틀린 워든의 배율이 없는 파일에는 한 번 적는다. 3.94.23 (BN-2): 애쉬로드 · 시로크가 옛 기본값(2.0)이면 새 값으로
                int tune = o.has("bossTuneVersion") ? o.get("bossTuneVersion").getAsInt() : 0;
                boolean tuneOld = tune < BOSS_TUNE_VERSION;
                if (tuneOld) upgradeTune(c.bossHealthMul, c.bossDamageMul, tune);
                int added = o.has("bossesAdded") ? o.get("bossesAdded").getAsInt() : 0;
                if (upgradeBosses(c.bosses, o.has("bosses"), o.has("bossesAdded"), added) || !o.has("bossCreditFairShare") || !o.has("bossHealthMul") || scaleOld || tuneOld) {
                    // 3.90 · 3.90.4: 새 보스(선장 카스 · 월드 보스 셋)와 새 설정 칸을 예전 파일에도 적는다 (3.33 의 보스가 아직 없던 파일이면 그것도)
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
                if (!o.has("arenaBosses")) { // 3.41: 새 항목을 예전 설정 파일에도 적어 준다
                    Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
            } else {
                Files.createDirectories(f.getParent());
                Files.writeString(f, new GsonBuilder().setPrettyPrinting().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception ex) {
            RtShop.LOGGER.warn("[rtshop] party.json 을 읽지 못했습니다: {}", ex.toString());
        }
        return c;
    }

    /** 예전 파일의 보스 목록에 그 뒤에 더한 보스를 한 번 넣는다 (운영자가 지운 것은 다시 넣지 않게 bossesAdded 로 판을 적는다). 바뀌었으면 true. */
    public static boolean upgradeBosses(Set<String> bosses, boolean hasBosses, boolean hasMark, int mark) {
        if (!hasBosses || mark >= BOSSES_ADDED) return false;
        if (!hasMark) bosses.addAll(ADDED_333);
        if (mark < 390) bosses.addAll(ADDED_390);
        bosses.addAll(ADDED_3904);
        return true;
    }

    /**
     * 옛 파일의 체력 보정이 그때의 기본값 그대로면 새 기본값으로 (3.90.4: +50% → +120%, 3.94.15 BM-1: +50% · +120% → +80%). 운영자가 고친 값은 그대로.
     */
    public static double upgradeScale(double healthPerMember) {
        return healthPerMember == OLD_BOSS_HEALTH_PER_MEMBER || healthPerMember == OLD2_BOSS_HEALTH_PER_MEMBER ? new PartyConfig().bossHealthPerMember : healthPerMember;
    }

    /** 3.94.15 (BM-1): 옛 파일의 공격력 보정이 그때의 기본값(+5%) 그대로면 새 기본값(+0%)으로. 운영자가 고친 값은 그대로. */
    public static double upgradeDamage(double damagePerMember) {
        return damagePerMember == OLD2_BOSS_DAMAGE_PER_MEMBER ? new PartyConfig().bossDamagePerMember : damagePerMember;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("_help", "파티: maxMembers 최대 인원, bossCreditPercent 보스 처치로 인정받는 최소 피해(보스 최대 체력의 %), shareRadius 일반 몹 처치를 함께 채우는 파티원 거리, bosses 보스로 다루는 몹 ID, arenaBosses 직접 때릴 수 없어 피해량 대신 arenaRadius 칸 안에서 함께 싸운 사람을 처치로 치는 보스. "
                + "bossScale (3.90): 함께 싸우는 사람이 둘 이상이면 둘째 사람부터 한 명마다 보스 체력 +bossHealthPerMember(0.8 = 80%, 3.94.15 부터 — 한 사람 몫이 2명 90% · 4명 85% · 12명 82% 로 여럿일수록 쉬움) "
                + "· 공격력 +bossDamagePerMember(0 = 그대로), "
                + "세계의 보스는 처음 맞을 때 bossScaleRadius 칸 안의 파티원을 셈. outlines · pings: 파티원 윤곽 · 핑 (pingSeconds 보이는 시간, pingRange 거리, pingWindowSeconds 초에 pingBurst 번까지). 저장한 뒤 /rtshop reload");
        o.addProperty("version", 2);
        o.addProperty("maxMembers", maxMembers);
        o.addProperty("bossCreditPercent", bossCreditPercent);
        o.addProperty("_help_credit", "3.90.4: 처치 인정 기준은 bossCreditPercent 와 '공평한 몫(100% ÷ 함께 싸운 사람 수) × bossCreditFairShare' 가운데 작은 쪽 "
                + "(0.5 = 4명 10% · 8명 6.25% · 12명 4.17%, 0 = 인원과 상관없이 bossCreditPercent). "
                + "bossHealthMul: 보스별 체력 배율 — \"엔티티 ID\": 배율 (1 = 그대로, 0.5 = 절반, 2 = 두 배). 받는 피해를 배율로 나누는 방식이라 체력 막대의 숫자는 그대로다.");
        o.addProperty("bossCreditFairShare", bossCreditFairShare);
        JsonObject hm = new JsonObject();
        for (java.util.Map.Entry<String, Double> e : bossHealthMul.entrySet()) hm.addProperty(e.getKey(), e.getValue());
        o.add("bossHealthMul", hm);
        o.addProperty("_help_damage", "3.94.21: bossDamageMul = 보스별 '주는 피해' 배율 — \"엔티티 ID\": 배율 (1 = 그대로, 0.65 = 35% 약하게). 그 보스가 (쏜 것 · 터뜨린 것도) 플레이어에게 주는 피해에 곱한다 "
                + "(방어구 계산 앞). 불 · 시듦 같은 지속 피해는 그대로. 위더는 Wither: Reincarnated 모드가 해골 16 · 큰 해골 22 + 폭발 18 · 돌진 30 으로 올려 놓아 0.65 가 기본값. "
                + "3.94.22: 엔더 드래곤(Ender Dragon Plus: 체력 400 · 기술 최대 30) · 뒤틀린 워든도 체력 0.75 · 주는 피해 0.65.");
        JsonObject dm = new JsonObject();
        for (java.util.Map.Entry<String, Double> e : bossDamageMul.entrySet()) dm.addProperty(e.getKey(), e.getValue());
        o.add("bossDamageMul", dm);
        o.addProperty("bossTuneVersion", BOSS_TUNE_VERSION);
        o.addProperty("_help_members", "3.94.23: bossMemberScale = 보스별 '인원 보정의 몫' — \"엔티티 ID\": 배율 (1 = bossHealthPerMember 그대로, 0.5 = 절반, 0 = 그 보스는 인원 보정 없음). "
                + "Cataclysm 의 보스는 1초에 받는 피해에 상한이 있어 사람이 늘어도 초당 깎는 양이 늘지 않으므로 8종은 0.5 (한 명마다 +40%). "
                + "witherProjectileShare = 위더가 갑옷 상태(체력 1/3 이하)일 때 플레이어의 화살 · 주문 투사체가 주는 피해의 몫 (0 = 모두 튕김(그 모드 그대로), 0.5 = 절반, 1 = 온전히).");
        JsonObject ms = new JsonObject();
        for (java.util.Map.Entry<String, Double> e : bossMemberScale.entrySet()) ms.addProperty(e.getKey(), e.getValue());
        o.add("bossMemberScale", ms);
        o.addProperty("witherProjectileShare", witherProjectileShare);
        o.addProperty("shareRadius", shareRadius);
        o.addProperty("noFriendlyFire", noFriendlyFire);
        JsonArray b = new JsonArray();
        for (String s : bosses) b.add(s);
        o.add("bosses", b);
        o.addProperty("bossesAdded", BOSSES_ADDED);
        o.addProperty("bossScale", bossScale);
        o.addProperty("bossHealthPerMember", bossHealthPerMember);
        o.addProperty("bossDamagePerMember", bossDamagePerMember);
        o.addProperty("bossScaleVersion", BOSS_SCALE_VERSION);
        o.addProperty("_help_safety", "3.90.4 안전장치: bossHealthMulCap = 체력 배율의 천장 (인원 배율 × 보스별 배율이 이 값을 넘지 않음, 0 = 없음). "
                + "bossHealScale = 배율이 1 보다 큰 보스의 회복량을 배율로 나눔 (체력을 늘린 만큼 회복까지 세지는 것을 막음).");
        o.addProperty("bossHealthMulCap", bossHealthMulCap);
        o.addProperty("bossHealScale", bossHealScale);
        o.addProperty("bossScaleRadius", bossScaleRadius);
        o.addProperty("outlines", outlines);
        o.addProperty("pings", pings);
        o.addProperty("pingSeconds", pingSeconds);
        o.addProperty("pingRange", pingRange);
        o.addProperty("pingBurst", pingBurst);
        o.addProperty("pingWindowSeconds", pingWindowSeconds);
        JsonArray ab = new JsonArray();
        for (String s : arenaBosses) ab.add(s);
        o.add("arenaBosses", ab);
        o.addProperty("arenaRadius", arenaRadius);
        return o;
    }
}
