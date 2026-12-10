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
    STORM("storm", 4, 0xF0D040),
    // 4.4.0 (사용자 12-09 16:08 「로켓 추진 · 지뢰 · 벽에 닿으면 각도가 바뀌어 날아가는 화살 · 산탄」 — 고르신 그림 · 세기 · 소리 · 값): 차례는 끝에 덧붙임 (ordinal 이 저장 · 동기화에 쓰임)
    ROCKET("rocket", 4, 0xFF9E3C),
    MINE("mine", 3, 0x565C3C),
    RICOCHET("ricochet", 2, 0x6EECF6),
    SCATTER("scatter", 3, 0x9298A6);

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
    /** 4.4.0 (사용자 12-09 17:29): 터지는 소리 크기 0.7 (16칸) → 4 (64칸, TNT 와 같은 넓이). */
    public static final float BLAST_SOUND_VOLUME = 4.0F;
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
    /** 화살비 (4.4.0 사용자 12-09 17:32 「개수와 범위를 훨씬 늘리고 떨어지는 타이밍을 각각 다르게 · 가격 조정」 → 17:36 「24발 · 반경 4.5 · 1.5초 · 85 G 에서
     *  떨어지기 시작하는 시간만 줄여줘」): 꽂히고 0.1초 뒤부터 1.5초에 걸쳐 스물네 발이 한 발씩 다른 때에, 반경 4.5 안의 고르게 흩어진 자리로 10 ~ 13칸 위에서 떨어짐.
     *  (4.0.0 ~ 4.3.x: 0.5초 뒤 여섯 발 · 반경 2.2 · 한꺼번에.) 넓이에 견준 빽빽함은 예전과 비슷 (여섯 / 반경 2.2 ≈ 0.40, 스물넷 / 반경 4.5 ≈ 0.38 발/칸²). */
    public static final int VOLLEY_DELAY = 2, VOLLEY_COUNT = 40, VOLLEY_WINDOW = 30;
    /** 4.1.2 (사용자 12-09 「화살비 한 발의 피해가 너무 약해지지 않도록」): 한 발 50% → 40% (몹의 무적을 무시 — 보스에게는 20%). */
    public static final double VOLLEY_RADIUS = 4.0, VOLLEY_HEIGHT = 10.0, VOLLEY_HEIGHT_JITTER = 3.0, VOLLEY_DAMAGE = 0.55;
    /**
     * 4.5.2 (사용자 12-10 17:41 「화살이 맞은 곳에도 떨어지게 · 떨어지는 각도도 랜덤하게 · 너무 약한 것 같아」): 앞의 몇 발은 맞은 곳 (맞힌 몹이면 그 몹) 둘레
     * 반경 1칸으로 — 전에는 가운데 0.6칸에 한 발도 안 떨어져 맞힌 몹이 거의 안 맞았음. 한 발마다 8 ~ 22° 비스듬히 (화살비마다 바람 방향 하나, 방향 ±25°).
     */
    public static final int VOLLEY_FOCUS = 6;
    public static final double VOLLEY_FOCUS_RADIUS = 1.0, VOLLEY_TILT_MIN = 8.0, VOLLEY_TILT_MAX = 22.0, VOLLEY_WIND_SPREAD = 25.0;

    // ---- 4.4.0 로켓 추진 화살 (12-09 답: 세기 「보통」 · 「가속을 너무 빠르게 하진 말고, 최대 속도를 4배로」 · 소리 ㄱ-3 · 맞을 때 「나 · 더 날카롭게」 · 들리는 거리 「보통」 · 값 80 G)
    /** 끝까지 당겨 쏜 것 (치명 화살 — 쇠뇌는 언제나) 만 점화: 쏘고 0.5초 뒤 점화 → 1.5초에 걸쳐 쏜 빠르기의 4배까지 → 점화 뒤 3초 동안 일직선 (쏜 순간부터 중력 없음), 그 뒤 보통 화살. */
    public static final int ROCKET_IGNITE = 10, ROCKET_RAMP = 30, ROCKET_BURN = 60;
    public static final double ROCKET_MAX_MUL = 4.0, ROCKET_MAX_SPEED = 16.0;
    /** 피해는 힘 (ROCKET_FULL_AT — 빠르기를 따름) 에 따라 오름 — 가장 셀 때 끝까지 당긴 보통 화살의 2배. 꿰뚫음: 힘 절반부터 1마리, 거의 가장 셀 때 2마리 (= 3마리까지 맞힘). */
    public static final double ROCKET_DAMAGE_MAX = 2.0, ROCKET_PIERCE_1 = 0.5, ROCKET_PIERCE_2 = 0.95;
    /** 4.4.0 (사용자 12-09 18:21 「방어 무시 수치도 조금 상향」 → 답 「가 · 35%」): 가장 셀 때 방어 35% 무시 (25 → 35). */
    public static final double ROCKET_ARMOR_IGNORE = 0.35, ROCKET_BOSS_MUL = 0.75;
    /**
     * 4.4.0 (사용자 12-09 18:17 「x2가 되는 시점을 더 빠르게」 → 답 「가 · 1초 · 78칸」): 피해 · 꿰뚫음 · 방어 무시는 빠르기가 이만큼 (점화할 때 → 가장 빠를 때의
     * 절반) 오르면 가장 셈 — 날아가는 빠르기는 그대로 (1.5초에 걸쳐 4배), 쏜 뒤 약 1초 · 78칸에서 ×2 (전에는 2초 · 300칸).
     */
    public static final double ROCKET_FULL_AT = 0.5;
    /** 들리는 거리: 점화 · 날아가는 소리 96칸, 맞을 때 48칸, 심지 24칸 · 곁 8칸 안을 지나가면 「휘익」 · 48칸 넘게 멀리서 맞히면 쏜 사람에게만 작은 알림. */
    public static final double ROCKET_HEAR = 96, ROCKET_HIT_HEAR = 48, ROCKET_FUSE_HEAR = 24, ROCKET_PASS = 8, ROCKET_CONFIRM_FAR = 48;

    // ---- 4.4.0 지뢰 화살 (12-09 답: 그림 가 납작 원반 · 보이기 ㄱ 거의 안 보임 · 세기 「강하게」 · 값 55 G)
    /** 묻고 1초 뒤 작동 · 밟은 몹 피해 14 + 둘레 2.5칸 피해 7 (보스는 절반) · 한 사람 4개까지 (다섯째를 묻으면 가장 오래된 것이 사라짐) · 3분 · 벽 · 천장에 맞으면 아래 4칸 안의 바닥에. */
    public static final int MINE_ARM = 20, MINE_LIFE = 3600, MINE_MAX = 4, MINE_FLOOR_SEARCH = 4;
    public static final float MINE_DAMAGE = 14.0F, MINE_SPLASH = 7.0F;
    public static final double MINE_RADIUS = 2.5, MINE_BOSS_MUL = 0.5;

    // ---- 4.4.0 도탄 화살 (12-09 답: 이름 「도탄 화살」 · 그림 다 지그재그 화살대 · 두 번 · 값 25 G)
    /** 벽 · 바닥 · 천장에 닿으면 들어온 각도대로 튕김 (두 번, 튕길 때마다 빠르기 — 그러니 피해도 — 85%), 그 뒤에는 보통 화살처럼 꽂힘. */
    public static final int RICOCHET_BOUNCES = 2;
    public static final double RICOCHET_KEEP = 0.85, RICOCHET_MIN_SPEED = 0.35;

    // ---- 4.4.0 산탄 화살 (12-09 답: 그림 나 쇠 꽃봉오리 · 세기 「강하게」 · 값 50 G)
    /** 쏘자마자 여덟 알이 12° 안으로 퍼짐 · 한 알 피해 30% (몹의 무적 0.5초를 무시 — 가까우면 여덟 알 모두 240%) · 맞은 몹은 크게 밀리고 느림 II 1초 · 18칸까지 ·
     *  보스는 밀리지 않고 피해 절반 (분열 곁 화살 · 화살비와 같은 규칙). */
    public static final int SCATTER_PELLETS = 8, SCATTER_SLOW_TICKS = 20, SCATTER_SLOW_AMP = 1;
    public static final double SCATTER_CONE = 12.0, SCATTER_DAMAGE = 0.30, SCATTER_RANGE = 18.0, SCATTER_PUSH = 1.0, SCATTER_LIFT = 0.18;
}
