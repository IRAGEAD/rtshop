package com.rtshop.arrow;

/**
 * 4.0.0 효과 화살 열 가지 (사용자 12-08 14:35 「종류를 더 추가할 수 있는지 알아보고, 화살의 능력과 밸런스에 따라 값을 잘 조정해줘」).
 * 차례는 상점 · 안내서 · 그림(tools/gen_arrow_tex.py)과 같다. chapter = 장비 상인이 팔기 시작하는 장 (만들기는 처음부터).
 * 15:25 「화살 종류도 더 추가할 수 있으면」: 바람 · 물 · 연막 · 독구름 · 흡혈 · 화살비 여섯을 더해 열여섯 (차례 = 장, 같은 장에서는 값).
 * 값은 상점 파일(blacksmith_arrows.json)에 있다: 조명 10 · 바람 12 · 불꽃 12 · 서리 12 · 물 18 · 축복 18 · 관통 20 · 연막 20 · 속박 25 · 독구름 25 ·
 * 분열 35 · 표식 30 · 흡혈 35 · 폭발 40 · 화살비 60 · 번개 60 G (4.1.2: 분열 30 → 35 · 화살비 50 → 60 — 차례는 그대로 둔다, ordinal 이 저장 · 동기화에 쓰임).
 */
public enum ArrowKind {
    TORCH("torch", 1, 0xFFE08A),
    GUST("gust", 1, 0xDCF4FF),
    FIRE("fire", 1, 0xF0682A),
    FROST("frost", 1, 0x9CD6F2),
    DOUSE("douse", 2, 0x3C8CF0),
    HOLY("holy", 2, 0xEAC248),
    PIERCE("pierce", 2, 0xC0C8D2),
    SMOKE("smoke", 2, 0x6E6E72),
    SNARE("snare", 2, 0x84CE60),
    VENOM("venom", 2, 0x8C50C8),
    SPLIT("split", 3, 0x46AA9C),
    MARK("mark", 3, 0xDE3440),
    LEECH("leech", 3, 0xA01E32),
    BLAST("blast", 3, 0x585860),
    VOLLEY("volley", 4, 0xD2B48C),
    STORM("storm", 4, 0xF0D040);

    public final String id;
    public final int chapter;
    public final int color;

    ArrowKind(String id, int chapter, int color) {
        this.id = id;
        this.chapter = chapter;
        this.color = color;
    }

    public String itemId() {
        return id + "_arrow";
    }

    public static ArrowKind byIndex(int i) {
        ArrowKind[] v = values();
        return i >= 0 && i < v.length ? v[i] : TORCH;
    }

    // ---- 효과 수치 (안내서 · 그림의 글과 같게)
    /** 서리: 느림 II 3초 (보스 · 플레이어는 느림 I 1.5초), 몸이 얼어 떠는 시간을 더함. */
    public static final int FROST_TICKS = 60, FROST_AMP = 1;
    /** 속박: 느림 VII 2초 = 거의 못 움직임 (보스 · 플레이어는 느림 II 1초). */
    public static final int SNARE_TICKS = 40, SNARE_AMP = 6, SNARE_BOSS_TICKS = 20, SNARE_BOSS_AMP = 1;
    /** 축복: 언데드에게 피해 × 1.5. */
    public static final double HOLY_MUL = 1.5;
    /** 관통: 3마리까지 (꿰뚫는 수 2), 방어(와 방어 강도)를 절반만 셈. */
    public static final byte PIERCE_LEVEL = 2;
    /** 표식: 8초 동안 빛나고 받는 피해 × 1.15 (플레이어 · 플레이어의 펫 · 소환수가 때릴 때). */
    public static final int MARK_TICKS = 160;
    public static final double MARK_MUL = 1.15;
    /** 분열: 쏜 뒤 1틱(끝까지 당기면 약 3칸 앞)에 곁으로 두 발 (8도, 피해 절반, 줍지 못함) — 12-08 15:16 「갈라지는 때는 네 생각」 → 3틱(약 9칸)에서 1틱으로.
     *  퍼지는 방향은 바퀴에서 고른 「가로」(좌우) · 「세로」(위아래). */
    public static final int SPLIT_AT_TICK = 1;
    public static final float SPLIT_ANGLE = 8.0F;
    /** 4.1.2 (사용자 12-09 「폭 ±1.5칸 · 곁 35% · 35 G」): 곁 화살 피해 50% → 35% (몹의 무적을 무시하므로 큰 몹 한 마리에 셋 다 맞으면 170%). */
    public static final double SPLIT_SIDE_DAMAGE = 0.35;
    /** 4.1.2 (사용자 12-09 「조준한 곳에 맞춰 자동」): 쏠 때 조준점까지의 거리(SPLIT_AIM_RANGE 칸 안)를 재서, 그 자리에서 곁 두 발이 SPLIT_WIDTH 칸씩
     *  벌어지도록 갈라지는 자리를 정한다 = 조준점 − SPLIT_WIDTH / tan(SPLIT_ANGLE) (약 10.7칸 앞), 가장 가까이 SPLIT_MIN 칸. 갈라질 때 남은 거리로 각도를 다시 재어
     *  폭을 맞춘다 (가까운 조준점이면 각도를 넓힘, 최대 SPLIT_MAX_ANGLE). 조준점이 없으면 예전처럼 쏘고 1틱. */
    public static final double SPLIT_WIDTH = 1.5, SPLIT_MIN = 3.0, SPLIT_AIM_RANGE = 64.0;
    public static final float SPLIT_MAX_ANGLE = 25.0F;
    /** 4.1.2 (사용자 12-09 「몇몇 공격만 무시」 → 「분열 곁 화살 + 화살비 여섯 발」 · 「보스는 무시하되 피해 절반」): 이 두 가지는 몹이 맞은 뒤의 무적(0.5초)을
     *  무시하고, 보스(파티 설정의 보스 · 투기장 보스 · 보스 태그)에게는 피해 × MULTI_BOSS_MUL. 플레이어는 그대로 무적. */
    public static final double MULTI_BOSS_MUL = 0.5;
    /** 폭발: 반경 2.5 · 피해 6 (나 · 파티원 · 우리 펫은 무사, 블록은 그대로). */
    public static final double BLAST_RADIUS = 2.5;
    public static final float BLAST_DAMAGE = 6.0F;
    /** 번개: 하늘이 보이면 반경 2 · 피해 8 + 불 3초, 막혀 있으면 반경 1.5 · 전기 피해 5. */
    public static final double STORM_RADIUS = 2.0, STORM_RADIUS_COVERED = 1.5;
    public static final float STORM_DAMAGE = 8.0F, STORM_DAMAGE_COVERED = 5.0F;
    public static final int STORM_FIRE_SECONDS = 3;
    /** 바람: 세게 밀침 (밀치기 II 정도) + 살짝 띄움 (보스 · 플레이어는 약하게). */
    public static final double GUST_PUSH = 1.5, GUST_PUSH_TOUGH = 0.5, GUST_LIFT = 0.3;
    /** 물: 불에 강한 몹(불 면역 · 블레이즈 · 마그마 큐브 · 위더 스켈레톤 …)에게 피해 × 1.5, 맞은 것과 둘레 1.5칸의 불을 끔. */
    public static final double DOUSE_MUL = 1.5, DOUSE_RADIUS = 1.5;
    /** 연막: 반경 3 · 5초 — 안에 있는 것은 실명, 몹(보스 빼고)은 쫓던 대상을 놓침. */
    public static final double SMOKE_RADIUS = 3.0;
    public static final int SMOKE_TICKS = 100;
    /** 독구름: 반경 2.5 · 4초 — 안에 있는 것은 독 I (나 · 파티 · 우리 펫 빼고). */
    public static final double VENOM_RADIUS = 2.5;
    public static final int VENOM_TICKS = 80;
    /** 흡혈: 이 화살이 준 피해의 20% 를 쏜 사람이 회복 (한 발에 최대 3, 플레이어를 맞히면 절반). */
    public static final double LEECH_SHARE = 0.20;
    public static final float LEECH_MAX = 3.0F;
    /** 화살비: 꽂히고 0.5초 뒤 위(10칸)에서 화살 여섯 발이 반경 2.2 안에 떨어짐 (줍지 못함). */
    public static final int VOLLEY_DELAY = 10, VOLLEY_COUNT = 6;
    /** 4.1.2 (사용자 12-09 「화살비 한 발의 피해가 너무 약해지지 않도록」): 한 발 50% → 40% (몹의 무적을 무시 — 보스에게는 20%), 값 50 → 60 G. */
    public static final double VOLLEY_RADIUS = 2.2, VOLLEY_HEIGHT = 10.0, VOLLEY_DAMAGE = 0.4;
}
