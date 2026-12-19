package com.rtshop.shop;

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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * config/rtshop/pricing.json : 레시피 원가 기반 가격 산정과 품질(무게) 배율 설정.
 *
 * 음식은 "재료를 상점에서 사서 만드는 최소 비용"에 조리 단계의 수고비와 마진을 더한 값으로 매입한다.
 * 그래서 재료를 사서 조리해 팔면 적자가 나지 않는다.
 */
public final class PricingConfig {
    /** 상점에서 산 물건을 되팔 때 받는 비율 (0.5 = 50% 감가). */
    public double sellRatio = 0.5;
    public boolean recipePricing = true;
    /** 음식의 상점 판매가 = 매입가 × 이 값 (재판매 50% 감가 규칙과 맞추기 위해 2.0). */
    public double foodBuyMultiplier = 2.0;
    /**
     * 가격표에 없는 말단 재료의 추정가. 공짜로 얻을 수 있는 재료일 수도 있으므로 낮게 둔다
     * (높으면 그 재료가 들어간 음식값이 부풀어 돈벌이 수단이 된다). 값을 제대로 쳐 주려면 상점 파일에 가격을 적는다.
     */
    public double defaultIngredientValue = 2;
    /** 가격표에 없는 '먹을 수 있는' 말단 재료의 추정가 = 포만감 공식 가격 × 이 값. */
    public double edibleEstimateFactor = 2.0;
    /**
     * 요리 매입가 하한: "레시피의 재료를 모두 상점에서 사서 만들어 팔아도 손해가 없게" 한다.
     * 켜 두면 어떤 레시피로 만들든 (재료 구입비 × (1+margin) + labor) 이상으로 매입한다.
     */
    public boolean purchaseFloor = true;
    /**
     * 자유 조리법(Kaleidoscope Cookery 의 flex 냄비: 재료 한 벌만 넣어도 같은 음식이 나오고 품질 꼬리표가 붙는다)으로 만든 요리를
     * 그 조리법의 재료 한 벌 값 기준으로 따로 산다. 끄면 정식 조리법 기준의 매입가로 똑같이 산다 (차액이 그대로 남는다).
     */
    public boolean flexDishPricing = true;
    /**
     * 보스 모드의 장비·재료는 상점이 팔지 않는다 (보스를 잡아서 얻는 것이 스토리의 보상이므로). 플레이어가 상점에 파는 것은 된다.
     */
    public final java.util.Set<String> notForSaleMods = new java.util.LinkedHashSet<>(java.util.List.of("cataclysm", "mowziesmobs", "aquamirae"));
    /**
     * 손으로 만드는 요리(화로에 바로 구울 수 없는 것)의 매입가 하한에 더하는 이익: 0.10 = 재료비의 110% 이상.
     * 요리사는 여기에 직업 보너스(jobs.json 의 dishSell)가 더 붙는다.
     */
    public double handCookedMargin = 0.10;
    /**
     * 3.87 (사용자 11-29 09:51 M-67 ① "가를 통해 해결, 굽기로만 끝나는 요리는 본전보다 살짝만 이득을 볼 수 있게"): 손질(도마 · 반죽) 뒤 화로 · 훈연기 · 모닥불로
     * 끝나는 길이 가장 싼 음식은 그 길의 재료비 × (1 + bakeMargin) 보다 비싸게 사 주지 않는다 (0.10 = 10%). 음수면 끈다.
     * 상점 재료를 그대로 굽는 음식은 지금처럼 본전 (깔때기 자동화).
     */
    public double bakeMargin = 0.10;
    /**
     * 3.94.7 (CP-1, 사용자 12-02 23:06 "철 주괴 하나를 npc에게 팔았을 때 75gold이지만, 철 곡괭이를 제작하여 팔았을 때에는 452gold … 이런 종류의 모든 문제를 해결해줘"
     * → 고른 것 「재료 값과 같게」 · 「음식은 그대로」): 음식이 아닌 제작품은 그 재료를 그냥 팔 때 받는 값의 합 × (1 + craftMargin) 보다 비싸게 사 주지 않는다.
     * craftCap false = 예전처럼 재료를 상점에서 사는 값만큼 사 준다. 상점 판매가는 바꾸지 않는다.
     */
    public boolean craftCap = true;
    public double craftMargin = 0.0;
    /**
     * 3.88 (사용자 11-29 14:20 경제 A "가"): 요리의 매입가 하한을 셀 때 손질한 재료(반죽 · 생선 조각 · 손질한 고기 등)는 상점에서 사는 값과
     * 재료를 사서 직접 손질하는 값 가운데 싼 쪽으로 센다 (화로 길을 막으려고 올린 상점가 · 식당 메뉴 값으로 세면 그 재료를 쓰는 요리가 설계값보다 비쌌다).
     */
    public boolean trueIntermediateCost = true;
    /**
     * 3.88 (경제 B "나"): 요리사 손요리 판매 보너스(jobs.json 의 dishSell)는 한 개에 이 값(G)까지. 음수면 끝없음.
     * 3.94.7 (CK-5, 고른 것 「+35% · 상한 100 · 식당 +10%」): 50 → 100 (옛 기본값 50 그대로인 파일만 옮김).
     */
    public double dishBonusCap = 100;
    /**
     * 3.94.7 (GA-5, 사용자 12-03 02:03 "황금사과와 같은 음식들도 재료비와 판매가의 밸런스를 조정해줘" → 「조합대로 만드는 음식 전부」):
     * 조합대로 만들 수 있는 음식은 그 재료를 그냥 팔 때의 값의 합까지만 산다 (황금 사과 2,450 → 약 1,225 G). 식당 · 상점 판매가도 따라 내려간다.
     */
    public boolean instantSellCap = true;
    /**
     * 3.94.7 (CK-5, 사용자 12-03 02:39 "요리사 … 적자가 나기 쉬운 구조" → 「보통 재료 기준」): 음식 조합법의 재료 칸(태그 · 여러 후보)에 상점에서 바로 사는
     * 후보가 있으면 그 가운데서만 골라 값을 센다 (다른 모드의 손질로 갈아타는 가장 싼 길을 쓰지 않음). 소고기 스튜 식당 77 → 약 140 G.
     */
    public boolean typicalIngredients = true;
    /**
     * 3.94.8 (EC-1, 사용자 12-03 08:11 "양동이의 보증금은 그대로 해줘 … 이러한 문제가 다시는 발생하지 않도록"): 보증금 품목 — 칭호 효과(단골 할인 · 장사 수완)와
     * 직업 판매 보너스를 붙이지 않는다. 빈 양동이는 450 G 보증금, 물 · 우유 양동이는 보증금 + 1 · 2 G 라, 할인 2% 로 사서 장사 수완 +2% 로 되팔면
     * 한 번에 17 G 까지 남았다 (칭호 '단골손님' 0.5% 만으로도 1 G). 값(보증금)은 그대로 두고 효과만 뺀다.
     */
    public final java.util.Set<String> noBonusItems = new java.util.LinkedHashSet<>(java.util.List.of("minecraft:bucket", "minecraft:water_bucket", "minecraft:milk_bucket"));
    /**
     * 3.88 (경제 C "가"): 조합대로 바로 만드는 길이 가장 싼 음식(황금 당근 등)은 손요리 마진 · 요리사 보너스 · 식당 덧값 없이 재료비 그대로 산다
     * (순식간에 사서 만들어 팔기를 끝없이 되풀이할 수 있어서). 시간이 걸리는 조리(냄비 · 육수 냄비 · 찜기 · 술통)는 그대로.
     */
    public boolean instantAtCost = true;
    /**
     * 3.94.13 (CK-7, 사용자 12-04 11:17 "요리사가 아직도 적자가 나는 것 같은데" → 고른 것 ① 「요리사만 본전」): 조합대로 만드는 음식(케이크 · 샌드위치 · 꼬치 등)을
     * 요리사가 식당에 팔면 재료를 모두 상인에게서 산 값(가장 싼 조합법)만큼 받는다 — 손해도 이익도 없음. 다른 사람과 식품 상인은 그대로(재료를 그냥 판 값).
     * 금 · 철 같은 광물로 만드는 음식(황금 사과 · 황금 당근 · 황금 샐러드)은 그대로. false = 끄기.
     */
    public boolean cookEvenCrafting = true;
    /**
     * 3.94.13 (CK-7 ② 「제값으로」): 조합법이 없어 자리값(300 G)이 남던 음식의 값을 다른 품목과 같게 — 아이템 → 같은 값으로 칠 품목.
     * 애벌레 = 상추 (상추를 거두면 10% 로 나옴).
     */
    public final Map<String, String> priceSameAs = new LinkedHashMap<>(Map.of("kaleidoscope_cookery:caterpillar", "kaleidoscope_cookery:lettuce"));
    /** 3.94.13 (CK-7 ②): 요리에 실패하면 나오는 것 (재료 하나로도 나옴) — 1 G 에 산다. */
    public final java.util.Set<String> failedDishes = new java.util.LinkedHashSet<>(List.of("kaleidoscope_cookery:dark_cuisine", "kaleidoscope_cookery:suspicious_stir_fry"));
    /**
     * 3.94.13 (CK-7 ②): 잔치 블록에서 그릇으로 떠 내는 한 접시(조합법이 없는 것) = 블록 값 ÷ 접시 수 + 그릇. Farmer's Delight 의 잔치 블록은 저절로 읽고,
     * 그 밖의 블록은 feastServings 에 "블록 아이템": "접시 아이템*접시 수 +그릇 -다 떠 내면 돌려받는 것" 으로 적는다 (B&C 퐁뒤: 그릇으로 3접시, 다 뜨면 가마솥 · 뼈). false = 끄기.
     */
    public boolean feastServingPricing = true;
    public final Map<String, String> feastServings = new LinkedHashMap<>(Map.of("brewinandchewin:fiery_fondue_pot", "brewinandchewin:fiery_fondue*3 +minecraft:bowl -minecraft:cauldron -minecraft:bone"));
    /**
     * 3.94.15 (GP-2, 사용자 12-05 03:43 "제작이 막혀있는 무기나 장비들은 가격 책정 기준을 제작 재료나 어려운 정도가 아닌 성능에 따라" → 고른 것 「지금 수준」):
     * 플레이어가 만들 수 없는(조합법이 막혔거나 없는) 무기 · 방어구 · 활은 성능 단계로 값을 매긴다 (GearValue). false = 예전처럼 재료 · 조합법 값.
     */
    public boolean gearPerformancePricing = true;
    /** 단계 2 (철급) · 3 (다이아급) · 4 (네더라이트급) 무기 한 자루 값. 단계 사이는 곱셈으로 잇는다. */
    public double gearTierIron = 3000, gearTierDiamond = 15000, gearTierNetherite = 50000;   // 3.95.0 (EC-2): 6,000 · 30,000 · 100,000 의 절반
    /** 네더라이트급 위로 한 단계마다 × 이 값 · 철급 아래로 한 단계마다 ÷ gearTierBelow · 단계 상한. */
    public double gearTierStep = 1.55, gearTierBelow = 3, gearTierMax = 9;
    /** 방어구 한 벌 = 같은 단계 무기 값 × 이 값 (조각은 부위 몫: 머리 · 발 15% · 몸 40% · 다리 30%). */
    public double gearArmorSet = 2.0;
    /** 성능으로 값을 매긴 장비를 상점에 팔 때 받는 몫 (사는 값의 20%). */
    public double gearSellRatio = 0.20;
    /**
     * 3.94.16 (GP-4, 사용자 12-05 12:16 "한방이 센 무기는 공격 속도가 느린 만큼 … 저렴하게" → 고른 것 「느린 만큼, 네더라이트 같은 고급 재료는 그래도 값이 좀 있게」):
     * 공격 속도가 이것(검 1.6)보다 느린 근접 무기는 초당 피해로 성능을 잰다 (성능 × √(속도 ÷ 1.6)). 0 = 끔 (3.94.15 처럼).
     */
    public double gearSlowSpeed = 1.6;
    /** 고급 재료 (아이템 ID 에 든 말): 느린 무기라도 네더라이트급 값(gearTierNetherite)까지는 — 3.94.15 값보다 비싸지지는 않게. */
    public List<String> gearPremiumWords = new ArrayList<>(List.of("netherite", "ruby", "aeternium"));
    /** 요리 재료인데 어느 상점에서도 팔지 않는 농산물·식재료를 식품 상인에 자동으로 올린다. */
    public boolean autoListFoodIngredients = true;
    /** 자동으로 올린 재료 중 값을 알 수 없는(먹을 수 없는) 것의 판매가. 먹을 수 있는 것은 포만감 공식 가격 × 2. */
    public int autoIngredientPrice = 20;
    public final Map<String, Double> margins = new LinkedHashMap<>();
    public final Map<String, Double> labor = new LinkedHashMap<>();
    public final Map<String, Double> flatExtra = new LinkedHashMap<>();
    /**
     * 3.65.0: 가격표에 없는 재료의 값 (G). 레시피 원가를 셀 때만 쓰이고 상점에는 오르지 않는다.
     * 적지 않은 재료는 defaultIngredientValue(2 G)로 추정되어, 네더의 별 · 겉날개 같은 귀한 재료로 만드는 물건의 원가가 너무 낮게 잡혔다.
     * 광석의 돌 변형(Spelunkery 의 안산암 철광석 등)은 같은 바닐라 광석의 값을 쓴다 (ShopLoader).
     */
    public final Map<String, Double> ingredientValues = new LinkedHashMap<>();
    public final Map<String, String> fluidCosts = new LinkedHashMap<>();
    public final Map<String, List<String>> typeExtras = new LinkedHashMap<>();

    /**
     * 직접 낚은 물고기(무게 정보가 있는 것)의 매입가 배율. 기준 = 가격표 가격의 50%.
     * 3.67.0: 2.0(가격표 그대로) → 1.7(85%). 어부가 다른 생활 직업보다 크게 벌던 것을 맞춤 (pricing.json 의 version 2, 옛 기본값 2.0 그대로인 파일만 고침).
     */
    public double fishBaseMultiplier = 1.7;
    /** pricing.json 의 판: 2 = 3.67.0 (물고기 매입가 85%). 3 = 3.88 (경제 A · B · C 설정을 파일에 적음). */
    /** 5 (3.94.7 CK-5 · GA-5): dishBonusCap 50 → 100 (옛 기본값일 때만), instantSellCap · typicalIngredients 를 적음. 6 (3.94.8 EC-1): noBonusItems 를 적음.
     *  8 (3.94.13 CK-7): cookEvenCrafting · priceSameAs · failedDishes · feastServingPricing · feastServings 를 적음.
     *  9 (3.94.15 GP-2): gearPerformancePricing · gearTier* · gearArmorSet · gearSellRatio 를 적음.
     * 10 (3.94.16 GP-4): gearSlowSpeed · gearPremiumWords 를 적음.
     * 11 (3.94.25 CK-6): 통 · 술통 발효의 수고비 20 → 30 G (옛 기본값일 때만).
     * 12 (3.95.0 EC-2, 사용자 12-07 "시장 경제도 다시 검토, 수정하고 내가 따로 저장한 가격도 네 설정대로" · 고른 「가. 모두 절반」):
     *    장비 단계 값 철 6,000 → 3,000 · 다이아 30,000 → 15,000 · 네더라이트 100,000 → 50,000 — 파일에 고친 값이 있어도 덮는다. */
    /** 13 (4.10.10, 사용자 12-19 19:00 「오늘의 물고기 시스템을 상점가에도 적용해줘」 · 고른 「2배」): fishOfTheDayMultiplier 를 적음. */
    public static final int FILE_VERSION = 13;
    /** 3.95.0 (EC-2) 앞의 장비 단계 값 (철 · 다이아 · 네더라이트). */
    public static final double[] GEAR_TIERS_OLD = {6000, 30000, 100000};
    /** 3.94.10 (BC-1): Brewin' And Chewin' 의 술통 발효 조합법 종류. */
    public static final String KEG = "brewinandchewin:fermenting";
    /** 통에서 익히는 술의 마진 · 수고비 (3.94.5 부터 0.05 · 20, 그 앞은 0.15 · 50. 3.94.25 CK-6 사용자 12-07 "칵테일 수입은 상향": 수고비 20 → 30). */
    public static final double BARREL_MARGIN = 0.05, BARREL_LABOR = 30.0;
    /** 3.94.5 ~ 3.94.24 의 통 수고비 (옛 기본값 — 파일에 이 값 그대로면 새 값으로 옮긴다). */
    public static final double BARREL_LABOR_OLD = 20.0;
    /** 물고기 무게 보정 폭: 가장 무거우면 +25%, 가장 가벼우면 -25% (기본값이면 가격표 가격의 75%~125%). */
    public double fishWeightBonus = 0.25;
    /** 황금 물고기의 배율 (기준 = 가격표 가격의 50%). 기본값 6.0 = 가격표 가격의 3배. */
    public double fishGoldenMultiplier = 6.0;
    /** 무게 정보가 없는 물고기(상점에서 산 것, 몹 드롭 등)의 배율. 1.0 = 상점 판매가의 50%. */
    public double fishNoInfoMultiplier = 1.0;
    /**
     * 4.10.10 (사용자 12-19 19:00 「starcatcher의 오늘의 물고기 시스템을 상점가에도 적용해줘.」 · 고른 「2배」): Starcatcher 5 의 「오늘의 물고기」 를 팔 때 매입가에 곱하는 수.
     * 직접 낚은 것 (무게 정보가 있는 것) 에만 — 상점에서 산 물고기에 곱하면 사서 되파는 돈벌이가 된다. 1 = 끔. Starcatcher 의 Selling Bin 은 10배.
     */
    public double fishOfTheDayMultiplier = 2.0;

    private static PricingConfig instance;

    public static synchronized PricingConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    /** 3.88: 불러온 설정이 있으면 그 dishBonusCap, 없으면 기본값 50 (화면 쪽의 설명에서 설정 파일을 만들지 않게). */
    public static synchronized double peekDishBonusCap() {
        return instance != null ? instance.dishBonusCap : 50;
    }

    public static synchronized PricingConfig reload() {
        instance = load();
        return instance;
    }

    private void defaults() {
        // 마진(%)과 수고비(G/조리 1회). 사람이 직접 손을 써야 하는 조리 단계에만 붙인다.
        // 화로·조합대처럼 자동화하거나 한꺼번에 찍어 낼 수 있는 단계에는 붙이지 않는다 (붙이면 돈이 무한히 불어난다).
        // 수고비는 "조리 1회"에 붙는다 (한 번에 9인분을 볶아도 1회). 여러 대를 동시에 돌릴 수 있는 도구일수록 낮게 잡았다.
        for (String t : new String[]{"kaleidoscope_cookery:pot", "kaleidoscope_cookery:flex_pot"}) {
            margins.put(t, 0.05);
            labor.put(t, 80.0);
        }
        for (String t : new String[]{"kaleidoscope_cookery:stockpot", "kaleidoscope_cookery:flex_stockpot"}) {
            margins.put(t, 0.05);
            labor.put(t, 60.0);
        }
        margins.put("kaleidoscope_cookery:steamer", 0.05);
        labor.put("kaleidoscope_cookery:steamer", 10.0);
        margins.put("kaleidoscope_cookery:teapot", 0.05);
        labor.put("kaleidoscope_cookery:teapot", 20.0);
        // 3.94.5 (CK-1, 사용자 12-02 11:17 "칵테일의 이윤을 다른 음식들과 비슷한 수준으로" → 물어서 고름 "술과 칵테일 함께"): 통에서 익히는 술 15% · 50 G → 5% · 20 G.
        // 칵테일(셰이커)은 익힌 술 세 병을 섞으므로 술의 수고비가 세 번 겹친다 — 한 잔 +207~351 G 이던 것이 약 +107~179 G (냄비 요리 한 솥 +80~120 G 와 비슷).
        // 3.94.25 (CK-6, 사용자 12-07 14:29 "칵테일 수입은 상향" — 물었던 값 그대로): 통의 수고비 20 → 30 G (마진 5% · 셰이커 5% · 40 G 는 그대로). 익힌 술 한 병 약 +10 G, 칵테일 한 잔 약 +30 G.
        margins.put("kaleidoscope_tavern:barrel", BARREL_MARGIN);
        labor.put("kaleidoscope_tavern:barrel", BARREL_LABOR);
        margins.put("kaleidoscope_tavern:shaker", 0.05);
        labor.put("kaleidoscope_tavern:shaker", 40.0);
        // 3.94.10 (BC-1, 사용자가 고름 「팔 수 있게」 — 술집 술처럼): Brewin' And Chewin' 의 술통 발효도 통에서 익히는 술과 같게 5% · 20 G (1,000 mB = 4 잔)
        margins.put(KEG, BARREL_MARGIN);
        labor.put(KEG, BARREL_LABOR);
        // Farmer's Delight 의 조리 냄비는 호퍼로 재료를 넣어 자동으로 돌릴 수 있어서 기본값으로는 수고비를 주지 않는다 (본전).
        // 자동화를 막아 둔 서버라면 pricing.json 에 "farmersdelight:cooking" 을 추가해 수고비를 줄 수 있다.
        // 액체 1회 사용분을 아이템으로 환산
        fluidCosts.put("minecraft:lava", "minecraft:lava_bucket*1");
        fluidCosts.put("minecraft:milk", "minecraft:milk_bucket*1");
        fluidCosts.put("minecraft:cod_bucket", "minecraft:cod_bucket*1");
        fluidCosts.put("minecraft:salmon_bucket", "minecraft:salmon_bucket*1");
        fluidCosts.put("minecraft:pufferfish_bucket", "minecraft:pufferfish_bucket*1");
        fluidCosts.put("minecraft:tropical_fish_bucket", "minecraft:tropical_fish_bucket*1");
        fluidCosts.put("kaleidoscope_tavern:grape_juice", "kaleidoscope_tavern:grape*2");
        fluidCosts.put("kaleidoscope_tavern:green_grape_juice", "kaleidoscope_tavern:green_grape*2");
        fluidCosts.put("kaleidoscope_tavern:gold_grape_juice", "kaleidoscope_tavern:gold_grape*2");
        fluidCosts.put("kaleidoscope_tavern:ice_grape_juice", "kaleidoscope_tavern:ice_grape*2");
        fluidCosts.put("kaleidoscope_tavern:sweet_berries_juice", "minecraft:sweet_berries*2");
        fluidCosts.put("kaleidoscope_tavern:glow_berries_juice", "minecraft:glow_berries*2");
        // 3.94.10 (BC-1): Brewin' And Chewin' 의 꿀(술통에 꿀병 4 개 = 1,000 mB) — 꿀술 · 피클의 바탕
        fluidCosts.put("brewinandchewin:honey", "minecraft:honey_bottle*4");
        List<String> rice = new ArrayList<>();
        rice.add("#forge:cooked_rice");
        typeExtras.put("kaleidoscope_cookery:rice_bowl", rice);
        // 귀한 재료의 값 (3.65.0). 바닐라: 보스 · 희귀 전리품
        Object[][] values = {
                {"minecraft:nether_star", 20000}, {"minecraft:dragon_egg", 50000}, {"minecraft:elytra", 15000}, {"minecraft:enchanted_golden_apple", 10000},
                {"minecraft:dragon_head", 5000}, {"minecraft:totem_of_undying", 3000}, {"minecraft:wither_skeleton_skull", 2000},
                {"minecraft:diamond_horse_armor", 4000}, {"minecraft:golden_horse_armor", 1500}, {"minecraft:iron_horse_armor", 600},
                {"minecraft:sculk_catalyst", 800}, {"minecraft:echo_shard", 600}, {"minecraft:creeper_head", 500}, {"minecraft:goat_horn", 500},
                {"minecraft:bell", 500}, {"minecraft:disc_fragment_5", 500}, {"minecraft:dragon_breath", 300}, {"minecraft:ghast_tear", 300},
                {"minecraft:skeleton_skull", 200}, {"minecraft:sculk_sensor", 200}, {"minecraft:wither_rose", 200}, {"minecraft:phantom_membrane", 150},
                {"minecraft:spore_blossom", 100}, {"minecraft:gilded_blackstone", 100}, {"minecraft:crying_obsidian", 60}, {"minecraft:torchflower", 50},
                {"minecraft:pitcher_plant", 50}, {"minecraft:shroomlight", 30},
                // 모드의 보스 재료 · 귀한 재료 (없는 모드의 것은 쓰이지 않는다)
                {"cataclysm:lacrima", 3000}, {"cataclysm:essence_of_the_storm", 3000}, {"cataclysm:void_core", 5000}, {"cataclysm:void_jaw", 3000},
                {"cataclysm:monstrous_horn", 3000}, {"cataclysm:sandstorm_in_a_bottle", 3000}, {"cataclysm:athame", 5000}, {"cataclysm:khopesh", 5000},
                {"cataclysm:infernal_forge", 5000}, {"cataclysm:gauntlet_of_guard", 5000}, {"cataclysm:kobolediator_skull", 1000}, {"cataclysm:dying_ember", 500},
                {"cataclysm:amethyst_crab_shell", 500}, {"cataclysm:crystallized_coral_fragments", 200}, {"cataclysm:koboleton_bone", 100},
                {"cataclysm:coral_chunk", 100}, {"cataclysm:void_stone", 100},
                {"irons_spellbooks:pyrium_ingot", 3000}, {"irons_spellbooks:dragonskin", 3000}, {"irons_spellbooks:divine_soulshard", 3000},
                {"irons_spellbooks:arcane_debris", 1500}, {"irons_spellbooks:raw_mithril", 1500}, {"irons_spellbooks:dead_king_phylactery_shard", 1000},
                {"irons_spellbooks:ancient_knowledge_fragment", 500}, {"irons_spellbooks:ice_spider_egg", 500}, {"irons_spellbooks:cinder_essence", 300},
                {"irons_spellbooks:permafrost_shard", 300}, {"irons_spellbooks:lightning_bottle", 300}, {"irons_spellbooks:bloody_vellum", 200},
                {"irons_spellbooks:frozen_bone", 100}, {"irons_spellbooks:ruined_book", 100}, {"irons_spellbooks:arcane_essence", 50}, {"irons_spellbooks:hogskin", 50},
                {"efn:deepdark_heart", 5000}, {"wom:demon_seal", 3000}, {"wom:eternal_fire_arcane", 3000}, {"wom:overly_large_cylinder", 500},
                {"wom:claw", 200}, {"wom:fur", 50}, {"aquamirae:ship_graveyard_echo", 1000}, {"aquamirae:pirate_pouch", 500}, {"aquamirae:anglers_fang", 300},
                {"mowziesmobs:captured_grottol", 1000}, {"mowziesmobs:naga_fang", 500}, {"block_factorys_bosses:kraken_tooth", 2000},
                {"block_factorys_bosses:dragon_bone", 2000}, {"fdbosses:polished_justicestone", 500},
                {"armory_rpgs:champion_upgrade_crystal", 2000}, {"armory_rpgs:conqueror_upgrade_crystal", 2000}, {"armory_rpgs:redeemer_upgrade_crystal", 2000},
                {"armory_rpgs:vanquisher_upgrade_crystal", 2000}, {"armory_rpgs:champion_forgotten_upgrade_crystal", 3000},
                {"armory_rpgs:conqueror_forgotten_upgrade_crystal", 3000}, {"armory_rpgs:redeemer_forgotten_upgrade_crystal", 3000},
                {"armory_rpgs:vanquisher_forgotten_upgrade_crystal", 3000},
                {"jewelry:citrine", 300}, {"jewelry:jade", 300}, {"jewelry:ruby", 300}, {"jewelry:sapphire", 300}, {"jewelry:tanzanite", 300}, {"jewelry:topaz", 300},
                {"create:zinc_ore", 180}, {"create:deepslate_zinc_ore", 180},
        };
        for (Object[] v : values) {
            ingredientValues.put((String) v[0], ((Number) v[1]).doubleValue());
        }
    }

    public RecipeSolver.Config solverConfig() {
        RecipeSolver.Config c = new RecipeSolver.Config();
        c.margins.putAll(margins);
        c.labor.putAll(labor);
        c.flatExtra.putAll(flatExtra);
        c.fluidCosts.putAll(fluidCosts);
        c.typeExtras.putAll(typeExtras);
        return c;
    }

    /** 3.94.10 (BC-1): pricing.json 에 술통 발효(margins · labor)와 B&C 꿀(fluidCosts)이 없으면 더한다. 더한 칸의 수. */
    public static int migrateKeg(JsonObject o) {
        int n = 0;
        if (o.has("margins") && o.get("margins").isJsonObject() && !o.getAsJsonObject("margins").has(KEG)) {
            o.getAsJsonObject("margins").addProperty(KEG, BARREL_MARGIN);
            n++;
        }
        if (o.has("labor") && o.get("labor").isJsonObject() && !o.getAsJsonObject("labor").has(KEG)) {
            o.getAsJsonObject("labor").addProperty(KEG, BARREL_LABOR);
            n++;
        }
        if (o.has("fluidCosts") && o.get("fluidCosts").isJsonObject() && !o.getAsJsonObject("fluidCosts").has("brewinandchewin:honey")) {
            o.getAsJsonObject("fluidCosts").addProperty("brewinandchewin:honey", "minecraft:honey_bottle*4");
            n++;
        }
        return n;
    }

    /** 3.95.0 (EC-2): 장비 단계 값(철 · 다이아 · 네더라이트)을 새 기본값으로 덮는다 (파일 · 읽은 값 모두). 바꾼 칸의 수. */
    public static int migrateGearHalf(JsonObject o, PricingConfig c) {
        PricingConfig d = new PricingConfig();
        int n = 0;
        if (Math.abs(c.gearTierIron - d.gearTierIron) > 1e-9) n++;
        if (Math.abs(c.gearTierDiamond - d.gearTierDiamond) > 1e-9) n++;
        if (Math.abs(c.gearTierNetherite - d.gearTierNetherite) > 1e-9) n++;
        c.gearTierIron = d.gearTierIron;
        c.gearTierDiamond = d.gearTierDiamond;
        c.gearTierNetherite = d.gearTierNetherite;
        o.addProperty("gearTierIron", d.gearTierIron);
        o.addProperty("gearTierDiamond", d.gearTierDiamond);
        o.addProperty("gearTierNetherite", d.gearTierNetherite);
        return n;
    }

    /** 3.94.25 (CK-6): pricing.json 의 통 · 술통 발효 수고비가 옛 기본값(20)이면 새 기본값(30)으로. 운영자가 고친 값은 그대로. 바꾼 칸의 수. */
    public static int migrateBarrelFee(JsonObject o) {
        int n = 0;
        if (o.has("labor") && o.get("labor").isJsonObject()) {
            JsonObject l = o.getAsJsonObject("labor");
            for (String k : new String[]{"kaleidoscope_tavern:barrel", KEG}) {
                if (l.has(k) && l.get(k).isJsonPrimitive() && Math.abs(l.get(k).getAsDouble() - BARREL_LABOR_OLD) < 1e-9) {
                    l.addProperty(k, BARREL_LABOR);
                    n++;
                }
            }
        }
        return n;
    }

    /** 3.94.5 (CK-1): pricing.json 의 통(barrel) 마진 · 수고비가 옛 기본값(0.15 · 50)이면 새 기본값으로. 바꾼 칸의 수. */
    public static int migrateBarrel(JsonObject o) {
        int n = 0;
        String k = "kaleidoscope_tavern:barrel";
        if (o.has("margins") && o.get("margins").isJsonObject()) {
            JsonObject m = o.getAsJsonObject("margins");
            if (m.has(k) && Math.abs(m.get(k).getAsDouble() - 0.15) < 1e-9) {
                m.addProperty(k, BARREL_MARGIN);
                n++;
            }
        }
        if (o.has("labor") && o.get("labor").isJsonObject()) {
            JsonObject l = o.getAsJsonObject("labor");
            if (l.has(k) && Math.abs(l.get(k).getAsDouble() - 50.0) < 1e-9) {
                l.addProperty(k, BARREL_LABOR);
                n++;
            }
        }
        return n;
    }

    /** 3.94.13 (CK-7): 새 설정 칸을 파일에 적는다 (이미 있으면 그대로). */
    /** 3.94.15 (GP-2): 성능 값 설정 — 파일에 없을 때만 적는다 (운영자가 적은 값은 그대로). */
    public static void writeGp2(JsonObject o, PricingConfig c) {
        if (!o.has("gearPerformancePricing")) o.addProperty("gearPerformancePricing", c.gearPerformancePricing);
        if (!o.has("gearTierIron")) o.addProperty("gearTierIron", c.gearTierIron);
        if (!o.has("gearTierDiamond")) o.addProperty("gearTierDiamond", c.gearTierDiamond);
        if (!o.has("gearTierNetherite")) o.addProperty("gearTierNetherite", c.gearTierNetherite);
        if (!o.has("gearTierStep")) o.addProperty("gearTierStep", c.gearTierStep);
        if (!o.has("gearTierBelow")) o.addProperty("gearTierBelow", c.gearTierBelow);
        if (!o.has("gearTierMax")) o.addProperty("gearTierMax", c.gearTierMax);
        if (!o.has("gearArmorSet")) o.addProperty("gearArmorSet", c.gearArmorSet);
        if (!o.has("gearSellRatio")) o.addProperty("gearSellRatio", c.gearSellRatio);
    }

    /** 3.94.16 (GP-4): 느린 무기 · 고급 재료 — 파일에 없을 때만 적는다. */
    public static void writeGp4(JsonObject o, PricingConfig c) {
        if (!o.has("gearSlowSpeed")) o.addProperty("gearSlowSpeed", c.gearSlowSpeed);
        if (!o.has("gearPremiumWords")) {
            JsonArray a = new JsonArray();
            c.gearPremiumWords.forEach(a::add);
            o.add("gearPremiumWords", a);
        }
    }

    static void readGp4(JsonObject o, PricingConfig c) {
        if (o.has("gearSlowSpeed")) c.gearSlowSpeed = Math.max(0, Math.min(10, o.get("gearSlowSpeed").getAsDouble()));
        if (o.has("gearPremiumWords") && o.get("gearPremiumWords").isJsonArray()) {
            List<String> w = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("gearPremiumWords")) {
                String t = e.getAsString().trim().toLowerCase(java.util.Locale.ROOT);
                if (!t.isEmpty()) w.add(t);
            }
            c.gearPremiumWords = w;
        }
    }

    static void readGp2(JsonObject o, PricingConfig c) {
        if (o.has("gearPerformancePricing")) c.gearPerformancePricing = o.get("gearPerformancePricing").getAsBoolean();
        if (o.has("gearTierIron")) c.gearTierIron = Math.max(1, o.get("gearTierIron").getAsDouble());
        if (o.has("gearTierDiamond")) c.gearTierDiamond = Math.max(1, o.get("gearTierDiamond").getAsDouble());
        if (o.has("gearTierNetherite")) c.gearTierNetherite = Math.max(1, o.get("gearTierNetherite").getAsDouble());
        if (o.has("gearTierStep")) c.gearTierStep = Math.max(1, Math.min(10, o.get("gearTierStep").getAsDouble()));
        if (o.has("gearTierBelow")) c.gearTierBelow = Math.max(1, Math.min(10, o.get("gearTierBelow").getAsDouble()));
        if (o.has("gearTierMax")) c.gearTierMax = Math.max(1, Math.min(20, o.get("gearTierMax").getAsDouble()));
        if (o.has("gearArmorSet")) c.gearArmorSet = Math.max(0.1, Math.min(10, o.get("gearArmorSet").getAsDouble()));
        if (o.has("gearSellRatio")) c.gearSellRatio = Math.max(0, Math.min(0.9, o.get("gearSellRatio").getAsDouble()));
    }

    public static void writeCk7(JsonObject o, PricingConfig c) {
        if (!o.has("cookEvenCrafting")) o.addProperty("cookEvenCrafting", c.cookEvenCrafting);
        if (!o.has("priceSameAs")) {
            JsonObject m = new JsonObject();
            c.priceSameAs.forEach(m::addProperty);
            o.add("priceSameAs", m);
        }
        if (!o.has("failedDishes")) o.add("failedDishes", strings(c.failedDishes));
        if (!o.has("feastServingPricing")) o.addProperty("feastServingPricing", c.feastServingPricing);
        if (!o.has("feastServings")) {
            JsonObject m = new JsonObject();
            c.feastServings.forEach(m::addProperty);
            o.add("feastServings", m);
        }
    }

    private static void readStrings(JsonObject o, String key, Map<String, String> target) {
        if (o.has(key) && o.get(key).isJsonObject()) {
            target.clear();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject(key).entrySet()) {
                if (e.getValue().isJsonPrimitive()) target.put(e.getKey().trim(), e.getValue().getAsString().trim());
            }
        }
    }

    private static void readDoubles(JsonObject o, String key, Map<String, Double> target) {
        if (o.has(key) && o.get(key).isJsonObject()) {
            target.clear();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject(key).entrySet()) {
                target.put(e.getKey(), e.getValue().getAsDouble());
            }
        }
    }

    private static JsonArray strings(java.util.Collection<String> l) {
        JsonArray a = new JsonArray();
        for (String x : l) a.add(x);
        return a;
    }

    private static JsonObject doubles(Map<String, Double> m) {
        JsonObject o = new JsonObject();
        m.forEach(o::addProperty);
        return o;
    }

    private static PricingConfig load() {
        PricingConfig c = new PricingConfig();
        c.defaults();
        Path p = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("pricing.json");
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("sellRatio")) c.sellRatio = Math.max(0, Math.min(1, o.get("sellRatio").getAsDouble()));
                if (o.has("recipePricing")) c.recipePricing = o.get("recipePricing").getAsBoolean();
                if (o.has("foodBuyMultiplier")) c.foodBuyMultiplier = Math.max(1.0, o.get("foodBuyMultiplier").getAsDouble());
                if (o.has("defaultIngredientValue")) c.defaultIngredientValue = Math.max(0.01, o.get("defaultIngredientValue").getAsDouble());
                if (o.has("edibleEstimateFactor")) c.edibleEstimateFactor = Math.max(0, o.get("edibleEstimateFactor").getAsDouble());
                if (o.has("purchaseFloor")) c.purchaseFloor = o.get("purchaseFloor").getAsBoolean();
                if (o.has("flexDishPricing")) c.flexDishPricing = o.get("flexDishPricing").getAsBoolean();
                if (o.has("notForSaleMods") && o.get("notForSaleMods").isJsonArray()) {
                    c.notForSaleMods.clear();
                    for (com.google.gson.JsonElement e : o.getAsJsonArray("notForSaleMods")) c.notForSaleMods.add(e.getAsString());
                }
                if (o.has("handCookedMargin")) c.handCookedMargin = Math.max(0, Math.min(1, o.get("handCookedMargin").getAsDouble()));
                if (o.has("bakeMargin")) c.bakeMargin = Math.max(-1, Math.min(1, o.get("bakeMargin").getAsDouble()));
                if (o.has("craftCap")) c.craftCap = o.get("craftCap").getAsBoolean();
                if (o.has("craftMargin")) c.craftMargin = Math.max(0, Math.min(1, o.get("craftMargin").getAsDouble()));
                if (o.has("trueIntermediateCost")) c.trueIntermediateCost = o.get("trueIntermediateCost").getAsBoolean();
                if (o.has("dishBonusCap")) c.dishBonusCap = o.get("dishBonusCap").getAsDouble();
                if (o.has("instantAtCost")) c.instantAtCost = o.get("instantAtCost").getAsBoolean();
                if (o.has("instantSellCap")) c.instantSellCap = o.get("instantSellCap").getAsBoolean();
                if (o.has("typicalIngredients")) c.typicalIngredients = o.get("typicalIngredients").getAsBoolean();
                if (o.has("noBonusItems") && o.get("noBonusItems").isJsonArray()) {
                    c.noBonusItems.clear();
                    for (com.google.gson.JsonElement e : o.getAsJsonArray("noBonusItems")) c.noBonusItems.add(e.getAsString().trim());
                }
                if (o.has("cookEvenCrafting")) c.cookEvenCrafting = o.get("cookEvenCrafting").getAsBoolean();
                if (o.has("feastServingPricing")) c.feastServingPricing = o.get("feastServingPricing").getAsBoolean();
                readStrings(o, "priceSameAs", c.priceSameAs);
                readStrings(o, "feastServings", c.feastServings);
                if (o.has("failedDishes") && o.get("failedDishes").isJsonArray()) {
                    c.failedDishes.clear();
                    for (com.google.gson.JsonElement e : o.getAsJsonArray("failedDishes")) c.failedDishes.add(e.getAsString().trim());
                }
                readGp2(o, c);
                readGp4(o, c);
                if (o.has("autoListFoodIngredients")) c.autoListFoodIngredients = o.get("autoListFoodIngredients").getAsBoolean();
                if (o.has("autoIngredientPrice")) c.autoIngredientPrice = Math.max(1, o.get("autoIngredientPrice").getAsInt());
                if (o.has("fishBaseMultiplier")) c.fishBaseMultiplier = Math.max(0, o.get("fishBaseMultiplier").getAsDouble());
                if (o.has("fishWeightBonus")) c.fishWeightBonus = Math.max(0, Math.min(0.9, o.get("fishWeightBonus").getAsDouble()));
                if (o.has("fishGoldenMultiplier")) c.fishGoldenMultiplier = Math.max(1, o.get("fishGoldenMultiplier").getAsDouble());
                if (o.has("fishNoInfoMultiplier")) c.fishNoInfoMultiplier = Math.max(0, o.get("fishNoInfoMultiplier").getAsDouble());
                if (o.has("fishOfTheDayMultiplier")) c.fishOfTheDayMultiplier = Math.max(1, o.get("fishOfTheDayMultiplier").getAsDouble());
                int fileVer = o.has("version") && o.get("version").isJsonPrimitive() ? o.get("version").getAsInt() : 1;
                if (fileVer < FILE_VERSION) {
                    // 3.67.0: 물고기 매입가 100% → 85% — 옛 기본값(2.0) 그대로일 때만 바꾸고, 판 번호를 적어 한 번만
                    if (fileVer < 2 && o.has("fishBaseMultiplier") && Math.abs(c.fishBaseMultiplier - 2.0) < 1e-9) {
                        c.fishBaseMultiplier = 1.7;
                        o.addProperty("fishBaseMultiplier", 1.7);
                    }
                    // 3.94.5 (CK-1): 통에서 익히는 술 15% · 50 G → 5% · 20 G — 옛 기본값 그대로일 때만 바꾼다 (운영자가 고친 값은 그대로)
                    if (fileVer < 4) migrateBarrel(o);
                    // 3.94.7 (CK-5): 요리사 판매 보너스 한 개 상한 50 → 100 G — 옛 기본값 그대로일 때만
                    if (fileVer < 5 && o.has("dishBonusCap") && Math.abs(c.dishBonusCap - 50) < 1e-9) {
                        c.dishBonusCap = 100;
                        o.addProperty("dishBonusCap", 100.0);
                    }
                    if (!o.has("instantSellCap")) o.addProperty("instantSellCap", c.instantSellCap);
                    if (!o.has("typicalIngredients")) o.addProperty("typicalIngredients", c.typicalIngredients);
                    // 3.94.8 (EC-1): 보증금 품목 (칭호 · 직업 효과 없음)
                    if (!o.has("noBonusItems")) o.add("noBonusItems", strings(c.noBonusItems));
                    // 3.94.10 (BC-1): 술통 발효의 마진 · 수고비와 B&C 꿀 — 파일에 없을 때만 더한다 (운영자가 적은 값은 그대로)
                    if (fileVer < 7) migrateKeg(o);
                    // 3.94.13 (CK-7): 요리사 본전 · 같은 값 · 실패 요리 · 잔치 한 접시 — 파일에 없을 때만 적는다
                    writeCk7(o, c);
                    // 3.94.15 (GP-2): 조합법이 막힌 장비의 성능 값 — 파일에 없을 때만 적는다
                    writeGp2(o, c);
                    // 3.94.16 (GP-4): 느린 무기는 초당 피해로 · 고급 재료 하한
                    writeGp4(o, c);
                    // 3.94.25 (CK-6): 통 · 술통 발효의 수고비 20 → 30 G — 옛 기본값 그대로일 때만
                    if (fileVer < 11) migrateBarrelFee(o);
                    // 3.95.0 (EC-2): 장비 단계 값을 절반으로 — 사용자가 "따로 저장한 가격도 네 설정대로" 라고 해 고친 값도 덮는다
                    if (fileVer < 12) migrateGearHalf(o, c);
                    // 3.88: 새 설정 (경제 A · B · C) 을 파일에 적어 둔다 (이미 있으면 그대로)
                    // 4.10.10: 오늘의 물고기 배율 — 파일에 없을 때만 적는다
                    if (!o.has("fishOfTheDayMultiplier")) o.addProperty("fishOfTheDayMultiplier", c.fishOfTheDayMultiplier);
                    if (!o.has("trueIntermediateCost")) o.addProperty("trueIntermediateCost", c.trueIntermediateCost);
                    if (!o.has("dishBonusCap")) o.addProperty("dishBonusCap", c.dishBonusCap);
                    if (!o.has("instantAtCost")) o.addProperty("instantAtCost", c.instantAtCost);
                    o.addProperty("version", FILE_VERSION);
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
                    RtShop.LOGGER.info("[rtshop] pricing.json 을 {}판으로 올렸습니다 (물고기 매입가 배율 {})", FILE_VERSION, c.fishBaseMultiplier);
                }
                readDoubles(o, "margins", c.margins);
                readDoubles(o, "labor", c.labor);
                readDoubles(o, "flatExtra", c.flatExtra);
                readDoubles(o, "ingredientValues", c.ingredientValues);
                if (o.has("fluidCosts") && o.get("fluidCosts").isJsonObject()) {
                    c.fluidCosts.clear();
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("fluidCosts").entrySet()) {
                        c.fluidCosts.put(e.getKey(), e.getValue().getAsString());
                    }
                }
                if (o.has("typeExtras") && o.get("typeExtras").isJsonObject()) {
                    c.typeExtras.clear();
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("typeExtras").entrySet()) {
                        List<String> l = new ArrayList<>();
                        e.getValue().getAsJsonArray().forEach(x -> l.add(x.getAsString()));
                        c.typeExtras.put(e.getKey(), l);
                    }
                }
            } else {
                JsonObject o = new JsonObject();
                JsonArray help = new JsonArray();
                help.add("sellRatio: 되팔 때 받는 비율 (0.5 = 구매가의 50%)");
                help.add("recipePricing: 레시피 원가로 음식 가격을 자동 계산 (끄면 상점 파일의 가격만 사용)");
                help.add("margins: 레시피 종류별 마진(0.05 = 5%) · labor: 조리 1회당 수고비(G) · flatExtra: 1회당 추가 원가(기본 없음)");
                help.add("주의: 화로·조합대처럼 자동화할 수 있는 레시피 종류에 margin/labor/flatExtra 를 주면 재료를 사서 만들어 파는 것만으로 돈이 불어납니다");
                help.add("음식 매입가 = (재료 원가 + flatExtra) × (1 + margin) + labor, 음식 판매가 = 매입가 × foodBuyMultiplier");
                help.add("ingredientValues (3.65.0): 가격표에 없는 귀한 재료의 값(G). 레시피 원가를 셀 때만 쓰고 상점에는 오르지 않는다 (적지 않은 재료는 defaultIngredientValue).");
                help.add("notForSaleMods: 이 모드들의 아이템은 상점이 팔지 않습니다 (보스를 잡아서 얻는 스토리 보상). 플레이어가 파는 것은 됩니다");
                help.add("purchaseFloor 가 켜져 있으면 어떤 조리법으로 만들든 재료를 상점에서 산 값 이상으로 매입합니다");
                help.add("flexDishPricing: 자유 조리법(Kaleidoscope Cookery 의 flex 냄비, 품질 꼬리표가 붙는 요리)으로 만든 요리는 재료 한 벌 값 + 손 조리 이익으로 삽니다. 최상급(Superb)만 정식 조리법과 같은 값");
                help.add("defaultIngredientValue: 가격표에 없는 재료의 추정가(낮게 유지 권장) · edibleEstimateFactor: 먹을 수 있는 재료의 추정가 배율");
                help.add("handCookedMargin: 손으로 만든 요리를 팔 때 재료비 위로 더 받는 몫 (0.10 = 10%). 화로에 바로 구울 수 있는 음식은 자동화 때문에 본전");
                help.add("craftCap · craftMargin (3.94.7): 음식이 아닌 제작품(장비 · 도구 · 잡화)은 그 재료를 그냥 팔 때 받는 값의 합 × (1 + craftMargin) 까지만 삽니다 "
                        + "(철 주괴 75 G × 3 + 막대기 → 철 곡괭이 약 226 G). craftMargin 0.10 = 만든 수고비 10%. craftCap false = 예전처럼 재료를 상점에서 사는 값만큼. 상점 판매가는 바뀌지 않습니다");
                help.add("bakeMargin (3.87): 손질(도마 · 반죽) 뒤 화로 · 훈연기 · 모닥불로 끝나는 음식은 상점 재료로 손질까지 한 가장 싼 값 × (1 + 이 값) 까지만 삽니다 (0.10 = 10%, 음수 = 끔)");
                help.add("trueIntermediateCost (3.88): 요리의 매입가 하한에서 손질한 재료는 사는 값과 직접 손질하는 값 가운데 싼 쪽 · dishBonusCap: 요리사 판매 보너스의 한 개당 상한(G, 음수 = 끝없음) · instantAtCost: 조합대로 바로 만드는 음식은 재료비 그대로 (마진 · 요리사 보너스 · 식당 덧값 없음)");
                help.add("purchaseFloor: 재료를 모두 상점에서 사서 만들어 팔아도 손해가 없도록 음식 매입가를 올림 · autoListFoodIngredients/autoIngredientPrice: 상점에 없는 요리 재료를 식품 상인에 자동으로 올림");
                help.add("instantSellCap (3.94.7): 조합대로 만들 수 있는 음식은 그 재료를 그냥 팔 때의 값의 합까지만 삽니다 (황금 사과 2,450 → 약 1,225 G, 식당 · 상점 값도 그 2배로). "
                        + "typicalIngredients (3.94.7): 음식 조합법의 재료 칸에 상점에서 바로 사는 후보가 있으면 그 가운데서만 골라 값을 셉니다 (다른 모드의 손질로 갈아타는 가장 싼 길 대신 보통 재료)");
                help.add("noBonusItems (3.94.8): 보증금 품목 — 칭호 효과(단골 할인 · 장사 수완)와 직업 판매 보너스를 붙이지 않습니다 (빈 양동이 보증금 450 G · 물 양동이 451 G 를 할인받아 사서 보너스를 받고 되팔면 남던 것). 값은 그대로");
                help.add("cookEvenCrafting (3.94.13): 조합대로 만드는 음식을 요리사가 식당에 팔면 재료를 모두 상인에게서 산 값만큼 (본전). 금 · 철 같은 광물로 만드는 음식은 빼고. "
                        + "priceSameAs: 조합법이 없는 음식을 다른 품목과 같은 값으로 (애벌레 = 상추) · failedDishes: 요리에 실패하면 나오는 것 (1 G) · "
                        + "feastServingPricing · feastServings: 잔치 블록에서 떠 내는 한 접시 = (블록 값 − 다 떠 내면 돌려받는 것) ÷ 접시 수 + 그릇 (Farmer's Delight 잔치는 저절로, 그 밖은 \"블록\": \"접시*수 +그릇 -돌려받는것\")");
                help.add("gearPerformancePricing (3.94.15): 플레이어가 만들 수 없는 무기 · 방어구 · 활은 성능 단계로 값을 매깁니다 — 무기 한 자루 철급 gearTierIron · 다이아급 gearTierDiamond · "
                        + "네더라이트급 gearTierNetherite, 그 위 한 단계마다 × gearTierStep (단계 gearTierMax 까지), 방어구 한 벌 = 무기 × gearArmorSet (조각은 부위 몫), 팔 때 사는 값의 gearSellRatio. "
                        + "편집기 · 상점 파일에 값을 적은 것과 방패 · 도구 · 지팡이는 그대로. false = 예전처럼 재료 · 조합법 값");
                help.add("gearSlowSpeed (3.94.16): 공격 속도가 이보다 느린 근접 무기는 초당 피해로 값을 매깁니다 (느린 만큼 싸게, 0 = 끔) · gearPremiumWords: 이 말이 아이템 ID 에 든 고급 재료 무기는 "
                        + "느려도 네더라이트급 값(gearTierNetherite)까지는 받습니다 (3.94.15 값보다 비싸지지는 않게)");
                help.add("fluidCosts: 레시피에 쓰이는 액체 1회분을 '아이템ID*개수'로 환산 · typeExtras: 레시피 파일에 없지만 실제로 드는 재료");
                help.add("물고기 매입가 = 기준 매입가(상점 판매가×sellRatio) × fishBaseMultiplier × (1 ± fishWeightBonus). 무거울수록 비쌈");
                help.add("fishGoldenMultiplier: 황금 물고기 배율 · fishNoInfoMultiplier: 무게 정보가 없는 물고기(상점에서 산 것 등) 배율");
                help.add("fishOfTheDayMultiplier (4.10.10): Starcatcher 5 의 「오늘의 물고기」 를 팔 때 매입가에 곱하는 수 — 직접 낚은 것에만. 1 = 끔 (Starcatcher 의 Selling Bin 은 10).");
                o.add("_설명", help);
                o.addProperty("sellRatio", c.sellRatio);
                o.addProperty("recipePricing", c.recipePricing);
                o.addProperty("foodBuyMultiplier", c.foodBuyMultiplier);
                o.addProperty("defaultIngredientValue", c.defaultIngredientValue);
                o.addProperty("edibleEstimateFactor", c.edibleEstimateFactor);
                o.addProperty("purchaseFloor", c.purchaseFloor);
                o.addProperty("flexDishPricing", c.flexDishPricing);
            com.google.gson.JsonArray nfs = new com.google.gson.JsonArray();
            for (String m : c.notForSaleMods) nfs.add(m);
            o.add("notForSaleMods", nfs);
                o.addProperty("handCookedMargin", c.handCookedMargin);
                o.addProperty("bakeMargin", c.bakeMargin);
                o.addProperty("craftCap", c.craftCap);
                o.addProperty("craftMargin", c.craftMargin);
                o.addProperty("trueIntermediateCost", c.trueIntermediateCost);
                o.addProperty("dishBonusCap", c.dishBonusCap);
                o.addProperty("instantAtCost", c.instantAtCost);
                o.addProperty("instantSellCap", c.instantSellCap);
                o.addProperty("typicalIngredients", c.typicalIngredients);
                o.add("noBonusItems", strings(c.noBonusItems));
                writeCk7(o, c);
                writeGp2(o, c);
                writeGp4(o, c);
                o.addProperty("autoListFoodIngredients", c.autoListFoodIngredients);
                o.addProperty("autoIngredientPrice", c.autoIngredientPrice);
                o.addProperty("version", FILE_VERSION);
                o.addProperty("fishBaseMultiplier", c.fishBaseMultiplier);
                o.addProperty("fishWeightBonus", c.fishWeightBonus);
                o.addProperty("fishGoldenMultiplier", c.fishGoldenMultiplier);
                o.addProperty("fishNoInfoMultiplier", c.fishNoInfoMultiplier);
                o.addProperty("fishOfTheDayMultiplier", c.fishOfTheDayMultiplier);
                o.add("margins", doubles(c.margins));
                o.add("labor", doubles(c.labor));
                o.add("flatExtra", doubles(c.flatExtra));
            o.add("ingredientValues", doubles(c.ingredientValues));
                JsonObject fl = new JsonObject();
                c.fluidCosts.forEach(fl::addProperty);
                o.add("fluidCosts", fl);
                JsonObject te = new JsonObject();
                c.typeExtras.forEach((k, v) -> {
                    JsonArray a = new JsonArray();
                    v.forEach(a::add);
                    te.add(k, a);
                });
                o.add("typeExtras", te);
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
            }
        } catch (Exception ex) {
            RtShop.LOGGER.error("[rtshop] pricing.json 을 읽지 못해 기본값을 사용합니다.", ex);
        }
        return c;
    }
}
