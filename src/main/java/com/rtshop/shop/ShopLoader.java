package com.rtshop.shop;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.farm.FarmConfig;
import com.rtshop.farm.SeedRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.Tags;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * config/rtshop/shops/*.json 을 읽어 상점들을 만든다. (파일 이름 = 상점 ID)
 *
 * 가격은 전 상점 공통이다: 같은 아이템은 어느 상점에서나 같은 값이므로 상점 사이의 차익 거래가 없다.
 *  1) "items": 가격을 직접 적은 품목
 *  2) "auto":  태그·모드·종류로 아이템을 모으고 공식으로 가격을 매기는 규칙
 *  3) 레시피 원가 계산: 만들 수 있는 물건은 "재료를 사서 만드는 비용(+조리 수고비)"으로 매입한다.
 *
 * 가격 원칙
 *  - 원재료(만들 수 없는 것)와 원가 이하로 파는 기본 재료: 상점가의 50% 에 매입.
 *  - 만들 수 있고 상점가가 원가보다 비싼 것(완제품): 재료 원가만큼 매입하고, 상점가는 그 2배 이상으로 맞춘다.
 *    -> 재료를 상점에서 사서 만들어 팔면 본전 이상이고, 만들어서 되파는 것만으로 돈이 불어나지도 않는다.
 *
 * items 항목: item, price, category, nbt, seed(심기 전용으로 판매), buy/sell(false 면 그 상점에서 안 팔거나 안 삼),
 *            sellPrice(매입가를 직접 지정), looseSell, fish, dynamic(레시피가 있으면 원가로 가격 결정)
 * auto 항목 : match{mod(s), tag(s), notTag(s), class(es), recipeType(s)}, category, formula(fixed|gear|food|auto),
 *            price, multiplier, rarityScale, sellPrice, buy, sell, looseSell, fish, seed, dynamic
 */
public final class ShopLoader {
    /** 시험용: 마지막으로 가격표를 만들 때 무기 · 장비 값을 올린 수 {낮은 배수, 중간, 높은}. */
    public static volatile int[] lastGearRaisedForTest = new int[3];

    private ShopLoader() {
    }

    public static final String[] DEFAULTS = {"blacksmith", "farmer", "fisher", "food", "general", "land"};

    /** 기본 상점 파일의 세대. 가격 체계가 바뀌면 올린다 (이전 세대의 파일은 백업 폴더로 옮기고 새 기본값을 설치). */
    public static final int DEFAULTS_VERSION = 3;

    private static int versionCounter = 0;

    public static Path dir() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("shops");
    }

    /** 전 상점 공통 가격 정보. */
    public static final class Price {
        public ItemStack stack;
        public int price;
        /** 3.94.10 (BC-1): 상점에서 살 수 없던 요리 재료라 자동으로 식품 상인에 올린 것 (addMissingFoodIngredients). */
        public boolean autoIngredient;
        public double sellUnit = -1;
        public boolean dynamicFood;
        public boolean fixedSell;
        public boolean buyableSomewhere;
        public boolean sellableSomewhere;
        /**
         * 광물 기준가: 상점 파일에 값을 직접 적은 광물(주괴·원석·보석 등). 모드의 광석 가공(분쇄·세척으로 양 불리기, 자갈 세척 등)으로
         * 원가를 낮춰 잡지 않고 상점 값을 그대로 기준으로 쓴다 (그렇지 않으면 철 주괴 매입가가 0 에 가깝게 떨어진다).
         */
        public boolean anchor;
        /** 장비 공식으로 가격이 정해진 품목(무기·방어구·도구). 만들 수 있으면 항상 재료 원가 기준으로 매입한다. */
        public boolean gear;
        /** 3.65.0: 어느 상점도 팔지 않던 지팡이로 올린 품목 (값은 임시 고정가: 레시피 원가를 알면 그것으로 바꾼다). */
        public boolean staffFallback;
        /** 상점 파일에 값을 직접 적은 품목 (관리자가 정한 값: "만들면 훨씬 싼데 비싸게 파는" 규칙으로 내리지 않는다). */
        public boolean explicitPrice;
        /**
         * 3.90.1 (P-11): 상점 파일의 "exact": true — 적힌 값이 곧 사는 값이다 (무기 · 장비 값 올리기 · 묶음 배수 · autoMarkup 을 곱하지 않는다).
         * 게임 안 상점 편집기에서 값을 고치면 붙는다: 편집기는 올린 뒤의 값을 보여 주므로, 거기에 적은 값이 한 번 더 2 ~ 5배가 되면 안 된다.
         */
        public boolean exact;
        /**
         * 3.90.1 (P-11): 0 보다 크면 — 자동 규칙으로 값이 매겨지는 물건(무기 등)을 편집기에서 값만 고친 것.
         * 원가 · 매입가 · 다른 물건의 값은 자동 그대로 두고, 맨 끝에서 사는 값만 이 값으로 바꾼다.
         * 적은 값이 매입가보다 싸면 (P-13 "내가 설정한 그 가격 그대로") 값은 그대로 두고 그 물건의 매입가를 적은 값까지 내린다 (사서 되파는 돈벌이 방지).
         */
        public int exactPrice;
        public String basis = "";
        public double cost = -1;
        /** 매입가를 계산한 조리법의 재료(가장 싼 것 기준)와 1회 생산량. */
        public List<ShopData.Part> parts = List.of();
        public float partsOut = 1.0F;
        /** 자유 조리법(flex)으로 만든 요리의 매입가: 그 조리법의 재료 한 벌 값 + 손 조리 이익. 0 = 자유 조리법이 없음. */
        public double flexUnit;
        /** 만들 수 있는데 상점가가 원가보다 비싼 품목(완제품)인가. */
        public boolean finished;
        /** 어느 상점이 '재료'(요리·음료가 아닌 구분)로 파는 품목: 사서 쓰는 원재료이므로 매입가 하한을 걸지 않는다. */
        public boolean rawStock;
        /** 매입가가 "재료를 상점에서 사서 만드는 값" 기준으로 정해졌다 (parts 가 이미 채워져 있음). */
        public boolean purchaseBasis;
        /** 3.94.7 (CP-1): 재료 값의 합으로 내리기 전의 매입가 (내리지 않았으면 -1). */
        public double sellBeforeCraftCap = -1;
        /** 3.94.7: applySellCap(사서 만들면 더 싸서 재료비로 내림)이 매입가를 정했다 — 조합법에서 나온 값이다. */
        public boolean sellCapped;
        /** 재료를 모두 상점에서 사서 만들 때 가장 비싼 조리법의 1개당 필요 매입가 (없으면 -1). */
        public double purchaseNeed = -1;
        /** 상점 재료를 화로에 바로 넣어 만드는 값 (없으면 -1). 요리사 판매 보너스를 줄지 판단하는 데 쓴다. */
        public double autoMin = -1;
        /** 손으로 만드는 요리 (재료를 사서 만들 수 있고, 화로에 바로 구워 만드는 길이 없음): 이익 하한과 요리사 보너스 대상. */
        public boolean handMade;
        /** 요리사 판매 보너스 대상: 손으로 만드는 요리 중 화로에 바로 넣어 만드는 길이 아예 없는 것. */
        public boolean cookable;
        /** 3.88 (경제 C 가): 조합대로 바로 만드는 길이 가장 싼 음식 — 재료비 그대로, 손요리 마진 · 요리사 보너스 · 식당 덧값 없음. */
        public boolean instant;
        /**
         * 3.94.13 (CK-7, 고른 것 ① 「요리사만 본전」): 0 보다 크면 — 조합대로 만드는 음식을 요리사가 식당에 팔 때 받는 1개 값 = 재료를 모두 상인에게서 산 값
         * (가장 싼 조합대 조합법, 돌려받는 그릇은 되판 값을 뺌). 식품 상인 · 다른 사람에게는 sellUnit(재료를 그냥 판 값) 그대로.
         */
        public double cookEven = -1;
        /**
         * 3.85 (사용자 11-29 M-46 "조금 비싼 값에" → "자동 값의 1.5배"): 0 보다 크면 이 품목의 사는 값 = 자동 값(레시피 원가의 2배, 장비 값 올리기 포함) × 이 배수.
         * 원가를 모르면 상점 파일의 price 가 자동 값을 대신한다. 상점 파일 items 의 "autoMarkup".
         */
        public double autoMarkup;
        /**
         * 3.94.15 (GP-2, 고른 것 「지금 수준」): 플레이어가 만들 수 없는 무기 · 방어구 · 활이라 사는 값을 성능 단계로 매겼다 (GearValue).
         * 팔 때 받는 값 = 사는 값 × gearSellRatio, 장비 값 올리기(gearRaise)는 하지 않음 (모드 배수는 곱함).
         */
        public boolean perfPriced;
        /** 성능 값의 근거 ("성능 S 8.85 → 단계 2.91"). basis(조합법 ID)는 그대로 둔다. */
        public String perfBasis = "";
        /** 성능 값을 매기기 전의 사는 값 (점검용). */
        public int perfBefore = -1;
    }

    private static final class Ref {
        String key;
        String category;
        boolean buy;
        boolean sell;
        Boolean loose;
        boolean fish;
    }

    private static final class Raw {
        String id;
        JsonObject json;
        final List<ShopData.Category> categories = new ArrayList<>();
        final List<Ref> refs = new ArrayList<>();
        final Set<String> keys = new HashSet<>();
        /** 3.90.1 (P-11): "exact": true 인 직접 항목 중 이 상점의 자동 규칙이 올리는 물건 — 자동 규칙을 다 읽은 뒤에 사는 값만 덮는다. */
        final Map<String, JsonObject> exactLater = new LinkedHashMap<>();
        final Set<String> excludeIds = new HashSet<>();
        final Set<String> excludeNamespaces = new HashSet<>();
        /** 3.74.0 (사용자 W-15): 이 상점들이 다루는 품목은 이 상점에 올리지 않는다 (식품 상인 ← 농작물 상인). */
        final List<String> skipItemsOf = new ArrayList<>();
        /** 3.85 (M-46): 구분 ID → 그 구분을 살 수 있는 직업 (categories 의 "job"). */
        final Map<String, String> catJobs = new LinkedHashMap<>();
    }

    public static final class Loaded {
        public final Map<String, ShopData> shops = new LinkedHashMap<>();
        public final Map<String, Price> prices = new LinkedHashMap<>();
        public final List<String> notes = new ArrayList<>();
        public RecipeSolver.Result solved;
        public RecipeScan.Scan scan;
        /** 3.87: 굽기로 끝나는 가장 싼 길의 재료비(+bakeMargin)로 값을 내린 음식 (아이템 ID). */
        public final Set<String> bakeCapped = new java.util.HashSet<>();
        /** 3.87: applyPurchaseFloor 가 화로 길을 막으려고 상점가를 올린 중간 재료 (반죽 · 손질한 고기 등) — 실제로는 직접 만들어 쓰므로 '사서 만드는 값'에서는 만드는 값으로 센다. */
        public final Set<String> raisedIntermediates = new java.util.HashSet<>();
        public long loadMillis;
        /** 3.94.15 (GP-2): 성능 단계로 값을 매긴 품목 (아이템 ID → 사는 값, 모드 배수 전) · 만들 수 없지만 성능으로 잴 수 없어 그대로 둔 장비. */
        public final Map<String, Integer> perfPrices = new LinkedHashMap<>();
        public final Set<String> perfSkipped = new java.util.TreeSet<>();
        public long pricingMillis;
        /** 3.94.8 (EC-1): 아이템 1 개를 상점에서 사거나(가장 큰 단골 할인) 산 재료로 만들어 마련하는 가장 싼 값 — 주민 '물건 → 에메랄드' 거래의 개수 하한이 쓴다. */
        public Map<String, Double> buyCosts = Map.of();
        /**
         * 3.94.8 (EC-1, 고른 것 「그 품목엔 칭호 효과 없음」): 칭호 · 직업 효과를 받으면 '사서 (만들어) 팔기'가 남는 본전 품목 — 값은 그대로 두고
         * 사는 쪽(noDiscount: 단골 할인 없음)과 파는 쪽(noSellBonus: 장사 수완 · 직업 판매 보너스 없음)에서 효과를 뺀다. 가격표를 읽을 때 EconomyAudit 가 셈한다.
         */
        public Set<String> noDiscount = Set.of();
        public Set<String> noSellBonus = Set.of();
    }

    /**
     * 기본 상점 파일 설치. 처음 실행이거나, 이전 버전(가격 체계가 다른)의 파일만 있을 때 실행된다.
     * 이전 파일은 지우지 않고 config/rtshop/backup/ 아래로 옮긴다.
     */
    private static void installDefaults(Path dir, List<String> notes) throws IOException {
        Path root = FMLPaths.CONFIGDIR.get().resolve("rtshop");
        Path marker = root.resolve("defaults_version.txt");
        boolean had = Files.exists(dir);
        int installed = 0;
        if (Files.exists(marker)) {
            try {
                installed = Integer.parseInt(Files.readString(marker, StandardCharsets.UTF_8).trim());
            } catch (Exception ignored) {
            }
        }
        if (had && installed >= DEFAULTS_VERSION) {
            installAdded(dir, root, false);
            return;
        }
        if (had) {
            List<Path> old = new ArrayList<>();
            try (Stream<Path> st = Files.list(dir)) {
                st.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(old::add);
            }
            if (!old.isEmpty()) {
                Path backup = root.resolve("backup").resolve("shops_before_v" + DEFAULTS_VERSION + "_" + System.currentTimeMillis());
                Files.createDirectories(backup);
                for (Path f : old) {
                    Files.move(f, backup.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
                String msg = "이전 버전의 상점 파일 " + old.size() + "개를 " + backup + " 로 옮기고 새 기본 상점을 설치했습니다.";
                notes.add(msg);
                RtShop.LOGGER.warn("[rtshop] {}", msg);
            }
        }
        Files.createDirectories(dir);
        for (String name : DEFAULTS) {
            try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/" + name + ".json")) {
                if (in != null) {
                    Files.write(dir.resolve(name + ".json"), in.readAllBytes());
                }
            }
        }
        Files.writeString(marker, Integer.toString(DEFAULTS_VERSION), StandardCharsets.UTF_8);
        RtShop.LOGGER.info("[rtshop] 기본 상점 설정을 생성했습니다: {}", dir);
        installAdded(dir, root, true); // 기본 상점을 새로 깔았으니 나중에 생긴 상점도 함께
    }

    /** 나중 버전에서 새로 생긴 기본 상점 (기존 상점 파일은 건드리지 않고, 한 번만 설치한다). */
    public static final String[] ADDED = {"attendance_shop", "gacha_shop", "raid",
            "magic",    // 3.85 (M-18 · M-46 · M-48 · M-60): 대마법사 엘리스의 마법 상점 (잉크 · 기본 마법서 · 낮은 등급 주문서)
            "casino_exchange"};   // 3.86 (M-57): 카지노 환전소 (칩 → Gold 900)
    /** 기본 내용이 크게 바뀐 상점: "이름@판" 이 기록에 없으면 기존 파일을 backup 으로 옮기고 새 기본 파일로 바꾼다 (한 번만). */
    public static final String[] UPGRADED = {"gacha_shop@2"};
    /** 기존 상점 파일에 품목을 덧붙임: "상점+조각파일@판" (조각의 categories/items 중 없는 것만 추가, 한 번만). */
    public static final String[] APPENDED = {"blacksmith+blacksmith_enhance@1", "blacksmith+blacksmith_enhance@2", "general+general_pshop@1",
            "gacha_shop+gacha_shop_magic@1", "general+general_return@1", "general+general_books@1",
            "general+general_books@2",   // 3.75.0: 조사 수첩 (이미 있는 것은 건너뛰고 새 것만)
            "general+general_travel@1",  // 3.84: 성 이동권 · 귀가권
            "general+general_ships@1",   // 3.84: Small Ships 의 배 (만들기 · 전리품 금지, 잡화점에서만)
            "gacha_shop+gacha_shop_casino@1",   // 3.86 (M-50): 티켓 판매원의 카지노 칩
            "food+food_potions@1",   // 3.87 (M-23 · M-65): 식품 상인의 「물약」 구분 (요리사의 물약 — 식당 메뉴로)
            "general+general_revival@1",   // 3.88 (N-17): 잡화점의 부활 회복약 5,000 G
            "food+food_potions@2",   // 3.88 (N-16): 신속의 물약 둘 (이미 있는 물약은 그대로)
            "general+general_retry@1",   // 3.90 (P-4): 잡화점의 보스 재도전권 15,000 G
            "general+general_traveler@1",   // 3.96.0 (FB-1 메모 11): 잡화점의 이동 상인 호출권 1,500 G
            "blacksmith+blacksmith_rough@1",   // 3.94.3 (SU-1): 장비 상인의 광물 칸에 Spelunkery 의 거친 진사 240 G · 거친 청금석 48 G (64개 납품 뒤 구매)
            "food+food_bnc@1",   // 3.94.10 (BC-1): Brewin' And Chewin' 의 술통 술을 「음료·주류」로 (술집 술처럼, 값은 재료 값 기준)
            "food+food_bnc@2",   // 3.94.13 (아래 줄 설명)
            "blacksmith+blacksmith_arrows@1",   // 4.0.0 (사용자 12-08 메모 46): 장비 상인의 효과 화살 열 가지 · 물약 화살 다섯 가지 (사 주지 않음, 장으로 잠금은 StoryGates)
            "blacksmith+blacksmith_arrows@2",   // 4.4.0 (사용자 12-09): 도탄 25 · 산탄 50 · 지뢰 55 · 로켓 추진 80 G (이미 있는 화살은 그대로)
            "blacksmith+blacksmith_special@1",
            "general+general_boss@1"};   // 4.10.10 (사용자 12-19 18:45 「값은 60000, 방법은 2번으로 해줘.」): 잡화점 「재료」 에 네더의 별 60,000 G (사기만)   // 4.9.6 (사용자 12-12 20:33): 고유 스킬 · 능력이 있는 모드 장비의 사는 값 ("exact") · 개발용 시험 아이템 빼기 (exclude)
    // 3.94.13 (BC-2, 사용자 12-04 11:36 "brewin' and chewin' 모드의 음식들이 상인들에게서 구매와 판매가 모두 막혀"): 술통에서 익히는 음식 · 퐁뒤 냄비 · 그 밖의 B&C 음식

    /** 한 번만 하는 상점 파일 고치기 (3.74.0 부터): 이름 → 할 일. 기록(added_shops.txt)에 이름이 없을 때 한 번. */
    public static final String[] MIGRATED = {"food-skip-farmer@1", "food-skip-fisher@1",
            "magic-prices@1"};   // 3.87 (사용자 11-29 09:51): 엘리스의 구리 마법서 600 G · 일반 등급 주문서 2,500 G

    /** 기본값이 바뀐 품목: "상점:품목=옛값>새값@판". 설치된 파일의 값이 옛 기본값 그대로일 때만 새 값으로 고친다 (한 번만). */
    public static final String[] REPRICED = {"general:rtshop:return_ticket=1500>5000@1", "general:rtshop:return_ticket_plus=12000>30000@1",
            "general:rtshop:return_ticket=5000>10000@2",   // 3.55: 일반 귀환권 5,000 → 10,000 G (위의 @1 다음에 차례로 적용된다)
            "general:minecraft:bricks=10>2@1",             // 3.65.0: 벽돌은 만들면 1~4 G
            // 3.66.0: 당근 · 감자 · 양파 씨앗 50 → 30 G (거두는 값이 씨앗값과 비슷했다)
            "farmer:minecraft:carrot=50>30@1", "farmer:minecraft:potato=50>30@1", "farmer:farmersdelight:onion=50>30@1",
            // 3.69.0: 파괴 방지권 20,000 → 4,000 G (+5 ~ +6 에서 쓸모가 있게. 손상 방지권 · 강화 보호권은 그대로)
            "blacksmith:rtshop:enhance_guard_destroy=20000>4000@1",
            // 3.87 (사용자 11-29 09:51 "성 이동권의 가격을 귀가권과 비슷한 정도로 인상해줘"): 300 → 5,000 G
            "general:rtshop:castle_pass=300>5000@1",
            // 3.90.1 (P-15, 사용자 11-30 01:58 "rough emerald는 600gold, rough diamond는 800gold로"): 강화 재료 원석 에메랄드 2,500 → 600 G · 원석 다이아몬드 3,000 → 800 G
            "blacksmith:spelunkery:rough_emerald=2500>600@1", "blacksmith:spelunkery:rough_diamond=3000>800@1",
            // 4.0.0 (사용자 12-08 14:35 강화 비용표 「가」): 강화 보호권 35,000 → 25,000 G (+7 부터 쓰는 보호권 — 강화 Gold 와 함께 약 30% 내림)
            "blacksmith:rtshop:enhance_guard_full=35000>25000@1",
            // 4.0.0 (사용자 12-08 14:35 「화살의 능력과 밸런스에 따라 값을 잘 조정해줘」): 분광 화살 50 → 15 G (빛나게만 하는 화살 — 효과 화살 값에 맞춤)
            "blacksmith:minecraft:spectral_arrow=50>15@1",
            // 4.1.2 (사용자 12-09 「폭 ±1.5칸 · 곁 35% · 35 G」 · 「보스는 무시하되 피해 절반」 — 화살비 60 G): 조준 자동 분열 · 무적을 무시하는 곁 화살 · 화살비
            "blacksmith:rtshop:split_arrow=30>35@1", "blacksmith:rtshop:volley_arrow=50>60@1",
            // 4.4.0 (사용자 12-09 17:32 「화살비의 개수와 범위를 훨씬 늘리고 … 가격을 조정」 → 24발 · 반경 4.5 · 85 G)
            "blacksmith:rtshop:volley_arrow=60>85@1"};

    /**
     * 설치된 상점 파일의 매입가(sellPrice) 고치기: "상점:품목=옛 값>새 값@판". 옛 기본값 그대로일 때만 (주인이 고친 값은 그대로).
     * 3.94.8 (EC-1, 사용자 12-03 08:11 "이러한 문제가 다시는 발생하지 않도록 … 확실하게 점검해줘" · 고른 원칙 「재료 값과 같게」): 화약 2 → 1 G —
     * Kaleidoscope Cookery 맷돌에 부싯돌(1 G)을 갈면 화약이 나와, 갈기만 해도 두 배였다.
     */
    public static final String[] RESOLD = {"general:minecraft:gunpowder=2>1@1", "blacksmith:minecraft:gunpowder=2>1@1"};

    private static void installAdded(Path dir, Path root, boolean force) throws IOException {
        Path list = root.resolve("added_shops.txt");
        List<String> done = Files.exists(list) ? new ArrayList<>(Files.readAllLines(list, StandardCharsets.UTF_8)) : new ArrayList<>();
        boolean changed = false;
        for (String name : ADDED) {
            if (done.contains(name) && !force) {
                continue;
            }
            Path f = dir.resolve(name + ".json");
            if (!Files.exists(f)) {
                try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/" + name + ".json")) {
                    if (in != null) {
                        Files.write(f, in.readAllBytes());
                        RtShop.LOGGER.info("[rtshop] 새 기본 상점 {} 을(를) 설치했습니다.", name);
                    }
                }
            }
            if (!done.contains(name)) {
                done.add(name);
            }
            changed = true;
        }
        for (String mark : UPGRADED) {
            if (done.contains(mark)) {
                continue;
            }
            String name = mark.substring(0, mark.indexOf('@'));
            Path f = dir.resolve(name + ".json");
            if (Files.exists(f) && !force) {
                Path backup = root.resolve("backup");
                Files.createDirectories(backup);
                Files.move(f, backup.resolve(name + "_before_" + mark.substring(mark.indexOf('@') + 1) + "_" + System.currentTimeMillis() + ".json"),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/" + name + ".json")) {
                if (in != null) {
                    Files.write(f, in.readAllBytes());
                    RtShop.LOGGER.info("[rtshop] 기본 상점 {} 을(를) 새 판으로 바꿨습니다 (이전 파일은 backup 폴더).", name);
                }
            }
            done.add(mark);
            changed = true;
        }
        for (String mark : APPENDED) {
            if (done.contains(mark) && !force) {
                continue; // 기본 상점을 새로 깔았을 때(force)는 다시 덧붙인다 (이미 있는 품목은 건너뜀)
            }
            String target = mark.substring(0, mark.indexOf('+'));
            String frag = mark.substring(mark.indexOf('+') + 1, mark.indexOf('@'));
            try {
                appendItems(dir.resolve(target + ".json"), frag);
            } catch (Exception ex) {
                RtShop.LOGGER.error("[rtshop] 상점 {} 에 새 품목을 덧붙이지 못했습니다: {}", target, ex.toString());
            }
            if (!done.contains(mark)) {
                done.add(mark);
            }
            changed = true;
        }
        for (String mark : REPRICED) {
            if (done.contains(mark)) {
                continue;
            }
            try {
                String shop = mark.substring(0, mark.indexOf(':'));
                String item = mark.substring(mark.indexOf(':') + 1, mark.indexOf('='));
                long from = Long.parseLong(mark.substring(mark.indexOf('=') + 1, mark.indexOf('>')));
                long to = Long.parseLong(mark.substring(mark.indexOf('>') + 1, mark.indexOf('@')));
                reprice(dir.resolve(shop + ".json"), item, from, to);
            } catch (Exception ex) {
                RtShop.LOGGER.error("[rtshop] 품목 값 고치기 {} 실패: {}", mark, ex.toString());
            }
            done.add(mark);
            changed = true;
        }
        for (String mark : RESOLD) {
            String key = "sell:" + mark;
            if (done.contains(key)) {
                continue;
            }
            try {
                String shop = mark.substring(0, mark.indexOf(':'));
                String item = mark.substring(mark.indexOf(':') + 1, mark.indexOf('='));
                double from = Double.parseDouble(mark.substring(mark.indexOf('=') + 1, mark.indexOf('>')));
                double to = Double.parseDouble(mark.substring(mark.indexOf('>') + 1, mark.indexOf('@')));
                resell(dir.resolve(shop + ".json"), item, from, to);
            } catch (Exception ex) {
                RtShop.LOGGER.error("[rtshop] 품목 매입가 고치기 {} 실패: {}", mark, ex.toString());
            }
            done.add(key);
            changed = true;
        }
        for (String mark : MIGRATED) {
            if (done.contains(mark)) {
                continue;
            }
            try {
                if (mark.equals("food-skip-farmer@1")) {
                    migrateFoodSkipFarmer(dir.resolve("food.json"));
                } else if (mark.equals("food-skip-fisher@1")) {
                    migrateFoodSkipFisher(dir.resolve("food.json"));
                } else if (mark.equals("magic-prices@1")) {
                    migrateMagicPrices(dir.resolve("magic.json"));
                }
            } catch (Exception ex) {
                RtShop.LOGGER.error("[rtshop] 상점 파일 고치기 {} 실패: {}", mark, ex.toString());
            }
            done.add(mark);
            changed = true;
        }
        if (changed) {
            Files.write(list, done, StandardCharsets.UTF_8);
        }
    }

    /**
     * 3.87 (사용자 11-29 09:51 "대마법사가 판매하는 구리 마법서와 일반 등급 주문서의 판매 가격을 조금만 인상해줘"): 설치된 마법 상점 파일에서
     * 구리 마법서가 3.85 기본값(자동 값 × 1.5 = 약 435 G)이면 price 300 으로 정하고 (무기 · 장비 값 올리기 ×2 → 사는 값 600 G), 주문서 값이 2,000 G 이면 2,500 G 로.
     * 주인이 고친 값은 그대로. 고쳤으면 true.
     */
    public static boolean migrateMagicPrices(Path file) throws IOException {
        if (!Files.exists(file)) {
            return false;
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        boolean changed = false;
        if (shop.has("items") && shop.get("items").isJsonArray()) {
            for (com.google.gson.JsonElement e : shop.getAsJsonArray("items")) {
                if (!e.isJsonObject()) continue;
                com.google.gson.JsonObject o = e.getAsJsonObject();
                if (!"irons_spellbooks:copper_spell_book".equals(str(o, "item", ""))) continue;
                boolean oldAuto = o.has("autoMarkup") && Math.abs(o.get("autoMarkup").getAsDouble() - 1.5) < 1e-9;
                boolean oldPrice = o.has("price") && o.get("price").getAsLong() == 2000;
                if (oldAuto && oldPrice) {
                    o.remove("autoMarkup");
                    o.addProperty("price", 300);
                    changed = true;
                }
            }
        }
        if (shop.has("scrolls") && shop.get("scrolls").isJsonObject()) {
            com.google.gson.JsonObject sc = shop.getAsJsonObject("scrolls");
            if (sc.has("price") && sc.get("price").getAsLong() == 2000) {
                sc.addProperty("price", 2500);
                changed = true;
            }
        }
        if (changed) {
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop), StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop] 마법 상점의 구리 마법서 · 일반 등급 주문서 값을 올렸습니다 (600 G · 2,500 G).");
        }
        return changed;
    }

    /**
     * 3.74.0 (사용자 W-15): 설치된 식품 상인 파일에 skipItemsOf ["farmer"] 를 넣고 (농작물 상인과 겹치는 품목은 불러올 때 빠진다),
     * 예전 기본 이름 그대로인 '농산물' 구분은 '식재료' 로 바꾼다. 이미 있거나 주인이 고친 값은 그대로 둔다. 고쳤으면 true.
     */
    public static boolean migrateFoodSkipFarmer(Path file) throws IOException {
        if (!Files.exists(file)) {
            return false;
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        boolean changed = false;
        if (!shop.has("skipItemsOf")) {
            com.google.gson.JsonArray a = new com.google.gson.JsonArray();
            a.add("farmer");
            shop.add("skipItemsOf", a);
            changed = true;
        }
        if (shop.has("categories") && shop.get("categories").isJsonArray()) {
            for (com.google.gson.JsonElement e : shop.getAsJsonArray("categories")) {
                if (!e.isJsonObject()) {
                    continue;
                }
                com.google.gson.JsonObject c = e.getAsJsonObject();
                if ("ingredient".equals(str(c, "id", "")) && "농산물".equals(str(c, "name", ""))) {
                    c.addProperty("name", "식재료");
                    if ("minecraft:carrot".equals(str(c, "icon", ""))) {
                        c.addProperty("icon", "farmersdelight:wheat_dough");
                    }
                    changed = true;
                }
            }
        }
        if (changed) {
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop),
                    StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop] 식품 상인 파일에 농작물 상인과 겹치는 품목 빼기(skipItemsOf)를 넣었습니다.");
        }
        return changed;
    }

    /**
     * 3.78.0 (사용자 W-15 "어부 가게와 겹치는 항목 빼기"): 설치된 식품 상인 파일의 skipItemsOf 가 3.74 의 기본값 ["farmer"] 그대로(또는 없음)이면
     * 수산물 상인 "fisher" 를 더한다 (물고기 · 말린 켈프 · 수련잎은 수산물 상인에게서만). 주인이 고친 목록은 그대로 둔다. 고쳤으면 true.
     */
    public static boolean migrateFoodSkipFisher(Path file) throws IOException {
        if (!Files.exists(file)) {
            return false;
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        com.google.gson.JsonArray a;
        if (!shop.has("skipItemsOf")) {
            a = new com.google.gson.JsonArray();
            a.add("farmer");
        } else if (shop.get("skipItemsOf").isJsonArray() && shop.getAsJsonArray("skipItemsOf").size() == 1
                && "farmer".equals(shop.getAsJsonArray("skipItemsOf").get(0).getAsString())) {
            a = shop.getAsJsonArray("skipItemsOf");
        } else {
            return false;
        }
        a.add("fisher");
        shop.add("skipItemsOf", a);
        Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop),
                StandardCharsets.UTF_8);
        RtShop.LOGGER.info("[rtshop] 식품 상인 파일에 수산물 상인과 겹치는 품목 빼기(skipItemsOf fisher)를 더했습니다.");
        return true;
    }

    /** 상점 파일에서 이 품목의 값이 옛 기본값(from) 그대로면 새 값(to)으로 고친다. 고친 수를 돌려준다. */
    public static int reprice(Path file, String item, long from, long to) throws IOException {
        if (!Files.exists(file)) {
            return 0;
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!shop.has("items") || !shop.get("items").isJsonArray()) {
            return 0;
        }
        int n = 0;
        for (com.google.gson.JsonElement e : shop.getAsJsonArray("items")) {
            if (!e.isJsonObject()) {
                continue;
            }
            com.google.gson.JsonObject o = e.getAsJsonObject();
            if (o.has("item") && item.equals(o.get("item").getAsString()) && o.has("price") && o.get("price").isJsonPrimitive()
                    && o.get("price").getAsJsonPrimitive().isNumber() && o.get("price").getAsLong() == from) {
                o.addProperty("price", to);
                n++;
            }
        }
        if (n > 0) {
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop),
                    StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop] 상점 {} 의 {} 값을 {} -> {} 로 고쳤습니다.", file.getFileName(), item, from, to);
        }
        return n;
    }

    /** 3.94.8: 상점 파일에서 이 품목의 매입가(sellPrice)가 옛 기본값(from) 그대로면 새 값(to)으로 고친다. 고친 수를 돌려준다. */
    public static int resell(Path file, String item, double from, double to) throws IOException {
        if (!Files.exists(file)) {
            return 0;
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        if (!shop.has("items") || !shop.get("items").isJsonArray()) {
            return 0;
        }
        int n = 0;
        for (com.google.gson.JsonElement e : shop.getAsJsonArray("items")) {
            if (!e.isJsonObject()) {
                continue;
            }
            com.google.gson.JsonObject o = e.getAsJsonObject();
            if (o.has("item") && item.equals(o.get("item").getAsString()) && o.has("sellPrice") && o.get("sellPrice").isJsonPrimitive()
                    && o.get("sellPrice").getAsJsonPrimitive().isNumber() && Math.abs(o.get("sellPrice").getAsDouble() - from) < 1.0e-9) {
                if (to == Math.rint(to)) o.addProperty("sellPrice", (long) to);
                else o.addProperty("sellPrice", to);
                n++;
            }
        }
        if (n > 0) {
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop),
                    StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop] 상점 {} 의 {} 매입가를 {} -> {} 로 고쳤습니다.", file.getFileName(), item, from, to);
        }
        return n;
    }

    /** 상점 파일에 조각 파일(rtshop_defaults/조각.json)의 카테고리·품목 중 없는 것만 덧붙인다. */
    /**
     * 3.94.10 (BC-1, 사용자가 고름 「한 덩이의 1/4 로」): 자동으로 올린 요리 재료가 상점에서 사는 물건 하나를 여러 개로 나눈 것이면
     * (Brewin' And Chewin' 의 치즈 한 덩이 → 도마로 조각 4), 사는 값을 '통째로 사서 나누는 값'(덩이 사는 값 ÷ 나오는 개수, 올림)보다 비싸지 않게.
     * 재료가 하나뿐이고(태그가 아닌 한 품목 1 개) 첫 결과물이 2 개 넘게 나오는 조합법만 본다. 바꾼 품목 "id 옛값→새값" 목록.
     */
    static List<String> applySplitPieces(Map<String, Price> prices, RecipeScan.Scan scan, double sellRatio) {
        Map<String, Price> byId = new HashMap<>();
        for (Price p : prices.values()) {
            if (p.stack != null && isPlain(p.stack)) byId.putIfAbsent(itemId(p.stack), p);
        }
        List<String> changed = new ArrayList<>();
        for (Price p : prices.values()) {
            if (!p.autoIngredient || p.exact || p.stack == null) continue;
            String id = itemId(p.stack);
            int best = Integer.MAX_VALUE;
            for (RecipeSolver.Recipe r : scan.recipes) {
                if (r.ingredients.size() != 1 || r.outputs.isEmpty()) continue;
                RecipeSolver.Out o = r.outputs.get(0);
                if (!o.item.equals(id) || o.count < 2) continue;
                RecipeSolver.Ing ing = r.ingredients.get(0);
                if (ing.alts.size() != 1 || ing.alts.get(0).startsWith("#") || Math.abs(ing.count - 1) > 1e-9) continue;
                Price parent = byId.get(ing.alts.get(0));
                if (parent == null || parent == p || !parent.buyableSomewhere || parent.price <= 0) continue;
                best = Math.min(best, (int) Math.ceil(parent.price / o.count - 1e-9));
            }
            if (best != Integer.MAX_VALUE && best < p.price) {
                changed.add(id + " " + p.price + "→" + Math.max(1, best));
                p.price = Math.max(1, best);
                // 되파는 값도 새 사는 값의 sellRatio 를 넘지 않게 (원가로 정해 둔 되파는 값 5 G 가 사는 값 5 G 와 같아지던 것 — 3.94.10 시험)
                double r = sellRatio > 0 ? sellRatio : 0.5;
                if (p.sellUnit >= 0 && !p.fixedSell) p.sellUnit = Math.min(p.sellUnit, p.price * r);
                // 나눈 조각은 사서 쓰는 기본 재료 (수박 조각처럼) — 만들어 파는 완제품이 아니다: 「원가보다 싸게 파는 음식」 점검에서 빠진다 (3.94.10 시험)
                p.finished = false;
            }
        }
        return changed;
    }

    public static List<String> applySplitPiecesForTest(Map<String, Price> prices, RecipeScan.Scan scan) {
        return applySplitPieces(prices, scan, 0.5);
    }

    /** 덧붙일 때 「이미 있다」를 가리는 열쇠: 품목은 아이템 ID (+ nbt — 4.0.0 물약 화살처럼 같은 아이템에 다른 nbt), 구분은 id. */
    private static String appendKey(com.google.gson.JsonObject o, String idKey) {
        String id = o.get(idKey).getAsString();
        return o.has("nbt") && !o.get("nbt").isJsonNull() ? id + "|" + o.get("nbt").getAsString() : id;
    }

    public static int appendItems(Path file, String frag) throws IOException {
        if (!Files.exists(file)) {
            return 0;
        }
        com.google.gson.JsonObject add;
        try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/" + frag + ".json")) {
            if (in == null) {
                return 0;
            }
            add = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
        com.google.gson.JsonObject shop = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        int n = 0;
        // 3.94.10 (BC-1): 자동 목록 규칙(auto)도 — 같은 match 의 규칙이 없을 때만 덧붙인다
        if (add.has("auto") && add.get("auto").isJsonArray()) {
            com.google.gson.JsonArray arr = shop.has("auto") && shop.get("auto").isJsonArray() ? shop.getAsJsonArray("auto") : new com.google.gson.JsonArray();
            Set<String> have = new HashSet<>();
            for (com.google.gson.JsonElement e : arr) {
                if (e.isJsonObject() && e.getAsJsonObject().has("match")) have.add(e.getAsJsonObject().get("match").toString());
            }
            for (com.google.gson.JsonElement e : add.getAsJsonArray("auto")) {
                if (e.isJsonObject() && e.getAsJsonObject().has("match") && have.add(e.getAsJsonObject().get("match").toString())) {
                    arr.add(e.deepCopy());
                    n++;
                }
            }
            shop.add("auto", arr);
        }
        // 4.9.6: 빼는 목록(exclude)도 — 없는 줄만 덧붙인다 (개발용 시험 아이템 등)
        if (add.has("exclude") && add.get("exclude").isJsonArray()) {
            com.google.gson.JsonArray arr = shop.has("exclude") && shop.get("exclude").isJsonArray() ? shop.getAsJsonArray("exclude") : new com.google.gson.JsonArray();
            Set<String> have = new HashSet<>();
            for (com.google.gson.JsonElement e : arr) {
                if (e.isJsonPrimitive()) have.add(e.getAsString());
            }
            for (com.google.gson.JsonElement e : add.getAsJsonArray("exclude")) {
                if (e.isJsonPrimitive() && have.add(e.getAsString())) {
                    arr.add(e.getAsString());
                    n++;
                }
            }
            shop.add("exclude", arr);
        }
        for (String key : new String[]{"categories", "items"}) {
            if (!add.has(key)) {
                continue;
            }
            String idKey = key.equals("categories") ? "id" : "item";
            com.google.gson.JsonArray arr = shop.has(key) ? shop.getAsJsonArray(key) : new com.google.gson.JsonArray();
            Set<String> have = new HashSet<>();
            for (com.google.gson.JsonElement e : arr) {
                if (e.isJsonObject() && e.getAsJsonObject().has(idKey)) {
                    have.add(appendKey(e.getAsJsonObject(), idKey));
                }
            }
            for (com.google.gson.JsonElement e : add.getAsJsonArray(key)) {
                String id = appendKey(e.getAsJsonObject(), idKey);
                if (have.add(id)) {
                    arr.add(e.deepCopy());
                    n++;
                }
            }
            shop.add(key, arr);
        }
        if (n > 0) {
            Files.writeString(file, new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(shop),
                    StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop] 상점 {} 에 새 품목 {}개를 덧붙였습니다.", file.getFileName(), n);
        }
        return n;
    }

    public static synchronized Loaded loadAll(MinecraftServer server) {
        long startedAt = System.nanoTime();
        Loaded out = new Loaded();
        List<Raw> raws = new ArrayList<>();
        com.rtshop.rules.ItemPolicy.beginShops();
        try {
            Path dir = dir();
            installDefaults(dir, out.notes);
            List<Path> files = new ArrayList<>();
            try (Stream<Path> st = Files.list(dir)) {
                st.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(files::add);
            }
            files.sort(Comparator.comparing(p -> p.getFileName().toString()));
            for (Path f : files) {
                String name = f.getFileName().toString();
                String id = name.substring(0, name.length() - 5).toLowerCase(Locale.ROOT);
                if (!id.matches("[a-z0-9_]+")) {
                    RtShop.LOGGER.warn("[rtshop] 상점 파일 이름은 영문 소문자/숫자/_ 만 가능합니다. 건너뜀: {}", name);
                    continue;
                }
                try {
                    Raw r = new Raw();
                    r.id = id;
                    r.json = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                    raws.add(r);
                } catch (Exception ex) {
                    RtShop.LOGGER.error("[rtshop] {} 을(를) 읽지 못했습니다(JSON 문법 오류일 수 있음). 이 상점은 건너뜁니다.", name, ex);
                    out.notes.add("상점 파일 오류: " + name + " - " + ex.getMessage());
                }
            }
        } catch (Exception ex) {
            RtShop.LOGGER.error("[rtshop] 상점 폴더를 읽는 중 오류", ex);
        }

        versionCounter++;
        PricingConfig pc = PricingConfig.get();
        ShopData.fishDay = Math.max(1.0, pc.fishOfTheDayMultiplier);   // 4.10.10: 오늘의 물고기 배율 (ShopData.fishDayFactor)
        Map<String, Price> prices = out.prices;

        // 레시피를 먼저 모은다: "이 조리법으로 만들어지는 아이템" 규칙과 원가 계산에 쓴다
        RecipeScan.Scan scan = null;
        Map<String, Set<String>> outputTypes = new HashMap<>();
        if (pc.recipePricing && server != null) {
            try {
                scan = RecipeScan.collect(server, pc);
                // 3.65.0: 조합법을 통째로 지우는 모드(Create · TaCZ)가 '다른 모드의 물건'을 만드는 조합법은 게임에 없는 싼 길이다
                // (Create 의 케이크 조합법으로 케이크 원가 12.6 G → 케이크 조각 4 G → 조각 7개로 케이크를 만들어 157 G 에 팔기, 분쇄로 금 조각 5.3 G 등).
                // 원가 계산에서 뺀다. 그 모드 자신의 물건을 만드는 조합법은 그 물건의 값을 매기려고 남긴다.
                int foreign = scan.recipes.size();
                scan.recipes.removeIf(ShopLoader::foreignBannedRoute);
                foreign -= scan.recipes.size();
                if (foreign > 0) {
                    RtShop.LOGGER.info("[rtshop] 값 계산에서 뺀 조합법(게임에서 지운 모드가 다른 모드의 물건을 만드는 것): {}개", foreign);
                }
                for (RecipeSolver.Recipe rc : scan.recipes) {
                    for (RecipeSolver.Out o : rc.outputs) {
                        outputTypes.computeIfAbsent(o.item, k -> new HashSet<>()).add(rc.type);
                    }
                }
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] 레시피 수집 중 오류", t);
            }
        }

        // 3.95.0 (EC-2, 사용자 12-07 "내가 따로 저장한 가격도 네 설정대로 바뀌도록 해줘"): 편집기 · 파일에 저장한 값을 새 기본값으로 (한 번, 또는 /rtshop prices reset)
        try {
            resetSavedPrices(raws, outputTypes, out.notes, server);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 저장한 가격을 새 설정으로 되돌리는 중 오류 (상점 파일은 그대로)", t);
        }

        // 1단계: 직접 적은 품목 (모든 상점)
        for (Raw r : raws) {
            parseHeader(r);
            parseExplicit(r, prices, out.notes, outputTypes);
        }
        // 2단계: 자동 규칙
        List<Item> allItems = new ArrayList<>(ForgeRegistries.ITEMS.getValues());
        allItems.sort(Comparator.comparing(i -> String.valueOf(ForgeRegistries.ITEMS.getKey(i))));
        for (Raw r : raws) {
            parseAuto(r, prices, allItems, outputTypes);
        }
        // 3.90.1 (P-11): 편집기에서 값만 고친 자동 상품 — 자동 규칙대로 만든 뒤, 사는 값만 적은 값으로 (다른 계산은 고치기 전과 같다)
        for (Raw r : raws) {
            try {
                applyExactLater(r, prices, out.notes, outputTypes);
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] ({}) 편집기에서 정한 값을 적용하는 중 오류", r.id, t);
            }
        }
        try {
            addMissingSeeds(raws, prices, allItems, out.notes);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 빠진 씨앗을 상점에 올리는 중 오류", t);
        }
        try {
            addMissingStaffs(raws, prices, allItems, out.notes);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 빠진 지팡이를 상점에 올리는 중 오류", t);
        }
        try {
            addOreVariants(raws, prices, allItems, out.notes);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 광석의 돌 변형을 상점에 올리는 중 오류", t);
        }
        try {
            addScrolls(raws, prices, out.notes);   // 3.85 (M-60): 엘리스의 마법 상점에 낮은 등급 주문서
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 주문서를 마법 상점에 올리는 중 오류", t);
        }
        if (scan != null && pc.autoListFoodIngredients) {
            try {
                addMissingFoodIngredients(raws, prices, scan, pc, out.notes);
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] 빠진 요리 재료를 식품 상인에 올리는 중 오류", t);
            }
        }
        try {
            applySkipItemsOf(raws, out.notes);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 다른 상점과 겹치는 품목을 빼는 중 오류", t);
        }
        for (Raw r : raws) {
            for (Ref ref : r.refs) {
                if (ref.buy) {
                    prices.get(ref.key).buyableSomewhere = true;
                    if (!"dish".equals(ref.category) && !"drink".equals(ref.category)) {
                        prices.get(ref.key).rawStock = true;
                    }
                }
                if (ref.sell) {
                    prices.get(ref.key).sellableSomewhere = true;
                }
            }
        }

        // 3단계: 레시피 원가 계산
        long pricingAt = System.nanoTime();
        if (scan != null) {
            try {
                applyRecipePricing(scan, pc, out);
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] 레시피 원가 계산 중 오류 (상점 파일의 가격만 사용합니다)", t);
                out.notes.add("레시피 원가 계산 실패: " + t);
            }
        }
        if (scan != null) {
            try {
                List<String> split = applySplitPieces(prices, scan, pc.sellRatio);
                if (!split.isEmpty()) {
                    out.notes.add("자동으로 올린 요리 재료 가운데 상점 물건을 나눈 것(도마로 자르기 등)의 사는 값을 '통째로 사서 나누는 값'으로 내렸습니다: " + String.join(", ", split));
                    // 3.94.13: 나눈 재료(치즈 조각 44 → 5 G, 되파는 값 5 → 2.5 G)로 만드는 조합대 음식의 값 · 요리사 본전 · 잔치 한 접시를 다시 —
                    // 앞서 옛 값으로 셈해 B&C 햄 치즈 샌드위치가 재료를 그냥 판 값보다 2.5 G 비쌌다 (경제 점검 C)
                    applyInstantSellCap(scan, pc, out, true);
                    applyCookEven(scan, pc, out);
                    applyFeastServings(scan, pc, out);
                }
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] 나눈 재료의 사는 값을 맞추는 중 오류", t);
            }
        }
        // 3.85 (M-46): "자동 값 × 배수" 품목 (마법서) — 자동 값 = 레시피 원가의 2배 (원가를 모르면 상점 파일의 값), 장비 값 올리기는 아래에서 그대로
        for (Price p : prices.values()) {
            if (p.autoMarkup <= 0) continue;
            Double c = out.solved == null ? null : out.solved.cost.get(itemId(p.stack));
            if (c != null && c >= 0.005) {
                p.cost = c;
                p.price = Math.max(1, Pricing.nice(buyPrice(c, 1.0 / (pc.sellRatio > 0 ? pc.sellRatio : 0.5))));
                p.basis = String.valueOf(out.solved.costRecipe.get(itemId(p.stack)));
                if (p.sellUnit < 0 || !p.fixedSell) p.sellUnit = Math.min(c, p.price * pc.sellRatio);
            }
        }
        // 3.94.15 (GP-2): 플레이어가 만들 수 없는 무기 · 방어구 · 활 = 성능 단계 값 (재료 · 조합법 값 대신)
        try {
            applyPerformancePricing(raws, prices, pc, out, server);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 장비의 성능 값을 매기는 중 오류 (재료 · 조합법 값 그대로)", t);
            out.notes.add("장비 성능 값 계산 실패: " + t);
        }
        for (Price p : prices.values()) {
            if (p.sellUnit < 0) {
                p.sellUnit = p.price * pc.sellRatio;
            }
        }
        // 아이템 규칙: 묶음별 상점가 배수 (예: Weapons of Miracles x5). 매입가는 그대로 두고 사는 값만 바꾼다.
        // 3.80.0: 무기 · 장비 값 올리기 (item_policy.json 의 gearRaise*, 사용자 11-28 13:35 다안) — 묶음 배수와 겹치면 큰 쪽만. 이것도 사는 값만.
        int[] raised = new int[3];
        for (Price p : prices.values()) {
            if (p.exact) continue;   // 3.90.1 (P-11): 편집기에서 정한 값은 그대로 사는 값
            // 4.9.6: 값만 고친 자동 상품(exactPrice)도 여기서 자동 값 · 매입가를 그대로 셈한다 — 사는 값은 맨 끝에서 적은 값으로 덮는다
            // (예전엔 건너뛰어 성능 값 장비의 매입가가 자동 값의 20% 가 아니라 올리기 전 값의 50% 로 남아, 적은 값까지 깎여 산 값 그대로 되팔렸다)
            double factor = com.rtshop.rules.ItemPolicy.priceFactor(p.stack);
            double gear = p.perfPriced ? 1 : com.rtshop.rules.ItemPolicy.gearRaise(p.stack, p.price);   // 3.94.15 (GP-2): 성능 값은 그대로 (모드 배수만)
            if (gear > 1) {
                if (gear >= com.rtshop.rules.ItemPolicy.get().gearRaiseHigh) raised[2]++;
                else if (gear >= com.rtshop.rules.ItemPolicy.get().gearRaiseMid) raised[1]++;
                else raised[0]++;
            }
            double f = Math.max(factor, gear);
            if (f != 1) {
                p.price = (int) Math.max(Math.max(1, Math.ceil(p.sellUnit)), Pricing.nice(p.price * f));
                if (factor != 1) com.rtshop.rules.ItemPolicy.noteRaised(p.stack);
            }
            if (p.perfPriced && !p.fixedSell) p.sellUnit = p.price * pc.gearSellRatio;   // 팔 때 = 산 값의 20%
        }
        // 3.94.15 (GP-2): 성능 값의 20% 에 사 주는 장비를 게임 안의 조합법(녹이기 등)으로 가공해 팔면 더 받는 일이 없게 — 팔 때 값의 하한 = 나오는 것의 매입가 합
        if (scan != null) {
            try {
                applyPerfSellFloor(scan, prices, out);
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 성능 값 장비의 가공 하한을 맞추지 못했습니다: {}", t.toString());
            }
        }
        if (raised[0] + raised[1] + raised[2] > 0) {
            com.rtshop.rules.ItemPolicy.Config ip = com.rtshop.rules.ItemPolicy.get();
            out.notes.add(String.format(java.util.Locale.ROOT, "무기 · 장비 %d종의 사는 값을 올렸습니다 (item_policy.json 의 gearRaise): %s배 %d종 · %s배 %d종 · %s배 %d종 — 상점이 사 주는 값(매입가)은 그대로",
                    raised[0] + raised[1] + raised[2], Pricing.trim(ip.gearRaiseLow), raised[0], Pricing.trim(ip.gearRaiseMid), raised[1], Pricing.trim(ip.gearRaiseHigh), raised[2]));
        }
        lastGearRaisedForTest = raised.clone();
        // 3.85 (M-46): 자동 값(장비 값 올리기까지) × 배수
        List<String> marked = new ArrayList<>();
        for (Price p : prices.values()) {
            if (p.autoMarkup <= 0 || p.exact || p.exactPrice > 0) continue;
            int before = p.price;
            p.price = Math.max(1, Pricing.nice(p.price * p.autoMarkup));
            marked.add(itemId(p.stack) + " " + before + "→" + p.price);
        }
        if (!marked.isEmpty()) out.notes.add("자동 값 × autoMarkup 품목 " + marked.size() + "종: " + String.join(", ", marked));
        // 3.90.1 (P-11 · P-13 "내가 설정한 그 가격 그대로"): 편집기에서 값만 고친 자동 상품 — 사는 값 = 적은 값.
        // 상점이 사 주는 값(매입가)이 그보다 비싸면 사서 되파는 돈벌이가 되므로, 그때는 그 물건의 매입가를 적은 값까지 내린다 (값은 그대로).
        // 4.9.9: 제작품의 매입가를 자동 값 단계가 모두 끝난 뒤의 재료 값으로 한 번 더 맞춘다 (앞에서 이미 내린 품목만). Starcatcher 5.0 의 꾸민 낚싯대 12종이
        // 재료 (낚싯대 + 꾸밈 틀) 보다 4.17 G 비싸게 남던 것 — 재료 값이 제작품을 내린 뒤의 단계에서 더 내려갔다.
        // 편집기에서 적은 값 (아래 exactPrice) 보다는 앞에 둔다: 적은 값은 「그 물건의 매입가만」 내리고 다른 물건은 그대로 두기로 했다 (3.90.1 P-13).
        if (scan != null && out.solved != null && !lastCraftCapForTest.isEmpty()) {
            try {
                applyCraftCap(scan, pc, out, out.solved, new HashSet<>(lastCraftCapForTest.keySet()));
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop] 제작품 매입가의 마지막 맞춤 중 오류 (앞의 값 그대로)", t);
            }
        }
        List<String> exacts = new ArrayList<>();
        for (Price p : prices.values()) {
            if (p.exactPrice <= 0) continue;
            int before = p.price;
            p.price = p.exactPrice;
            String cut = "";
            // 4.9.6: 성능 값 장비는 사 주는 값이 사는 값의 gearSellRatio (20%) 를 넘지 않게 — 값을 올린 것은 자동 매입가 그대로, 내린 것은 새 값의 20% 로
            if (p.perfPriced && !p.fixedSell && p.sellUnit > p.price * pc.gearSellRatio) {
                cut = String.format(Locale.ROOT, " (매입가 %.2f → %.2f: 장비는 사는 값의 %.0f%%)", p.sellUnit, p.price * pc.gearSellRatio, pc.gearSellRatio * 100);
                p.sellUnit = p.price * pc.gearSellRatio;
            }
            if (p.sellUnit > p.price) {
                cut = String.format(Locale.ROOT, " (매입가 %.2f → %d: 사는 값보다 비싸게 사 줄 수 없음)", p.sellUnit, p.price);
                p.sellUnit = p.price;
            }
            exacts.add(itemId(p.stack) + " " + before + "→" + p.price + cut);
        }
        if (!exacts.isEmpty()) out.notes.add("편집기에서 값을 정한 자동 상품 " + exacts.size() + "종 (\"exact\": true — 적은 값 그대로, 장비 값 올리기를 곱하지 않음): " + String.join(", ", exacts));

        FarmConfig fc = FarmConfig.get();
        for (Raw r : raws) {
            List<ShopData.Entry> entries = new ArrayList<>();
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                boolean loose = ref.loose != null ? ref.loose : defaultLoose(p.stack);
                entries.add(new ShopData.Entry(p.stack, p.price, p.sellUnit, ref.category, loose, ref.buy, ref.sell, ref.fish,
                        p.parts, p.partsOut).withFlex(p.flexUnit));
            }
            JsonObject o = r.json;
            List<ShopData.Category> cats = r.categories;
            {
                // 겹치는 품목을 빼서 비게 된 구분(예: 예전 기본값의 '농산물')은 탭을 보이지 않는다.
                // 3.84: 모든 상점 — 덧붙인 구분의 아이템이 이 모드팩에 없을 때(예: Small Ships 가 없는 서버의 '배')도 빈 탭을 보이지 않는다
                Set<String> used = new HashSet<>();
                for (ShopData.Entry e : entries) {
                    used.add(e.category);
                }
                List<ShopData.Category> kept = new ArrayList<>();
                for (ShopData.Category c : r.categories) {
                    if (used.contains(c.id)) {
                        kept.add(c);
                    }
                }
                if (!kept.isEmpty() || !r.skipItemsOf.isEmpty()) cats = kept;
            }
            ShopData built = new ShopData(r.id, versionCounter, str(o, "title", r.id), str(o, "npcName", r.id),
                    str(o, "profession", ""), cats, entries,
                    fc.starMultipliers.clone(), pc.fishBaseMultiplier, pc.fishWeightBonus, pc.fishGoldenMultiplier,
                    pc.fishNoInfoMultiplier);
            built.catJobs.putAll(r.catJobs);
            out.shops.put(r.id, built);
            RtShop.LOGGER.info("[rtshop] 상점 '{}' 로드: 품목 {}개", r.id, entries.size());
        }
        try {
            Restaurant.install(out, server, versionCounter);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 식당 상점을 준비하지 못했습니다", t);
        }
        try {
            TravelMerchant.install(out, versionCounter);   // 3.96.0: 이동 상인 (마을 상점 값 + 웃돈, 식당 값까지 본 뒤)
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 이동 상인 상점을 준비하지 못했습니다", t);
        }
        try {
            long t0 = System.nanoTime();
            EconomyAudit.computeEffectExclusions(out, server);   // 3.94.8 (EC-1): 본전 품목엔 칭호 효과 없음
            out.buyCosts = EconomyAudit.computeBuyCosts(out, server);   // 3.94.8 (EC-1): 주민 '물건 → 에메랄드' 개수 하한
            RtShop.LOGGER.info("[rtshop] 본전 품목 (칭호 효과 없음): 사는 쪽 {}종 · 파는 쪽 {}종, {} ms", out.noDiscount.size(), out.noSellBonus.size(),
                    (System.nanoTime() - t0) / 1_000_000L);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 본전 품목 · 사서 마련하는 값을 셈하지 못했습니다", t);
        }
        long now = System.nanoTime();
        out.loadMillis = (now - startedAt) / 1_000_000L;
        out.pricingMillis = (now - pricingAt) / 1_000_000L;
        RtShop.LOGGER.info("[rtshop] 가격표 준비 {} ms (레시피 {}개, 원가 계산 {} ms)", out.loadMillis,
                scan == null ? 0 : scan.recipes.size(), out.pricingMillis);
        return out;
    }

    /**
     * 3.94.15 (GP-2, 사용자 12-05 03:43 "제작이 막혀있는 무기나 장비들은 가격 책정 기준을 제작 재료나 어려운 정도가 아닌 성능에 따라 조정해줘" → 고른 것 「지금 수준」):
     * 상점에서 파는 무기 · 방어구 · 활 가운데 플레이어가 만들 수 없는 것 (조합법이 막혔거나 없음 — 납품 해금으로 여는 장비는 만들 수 있는 것으로 침)은
     * 사는 값을 성능 단계 값으로 (GearValue). 편집기(exact) · 상점 파일에 값을 적은 것 · autoMarkup 품목 · 성능으로 잴 수 없는 것은 그대로.
     */
    private static void applyPerformancePricing(List<Raw> raws, Map<String, Price> prices, PricingConfig pc, Loaded out, MinecraftServer server) {
        if (!pc.gearPerformancePricing) return;
        // 납품 해금으로 조합법을 여는 장비 (값 계산 중이라 상점 파일의 항목으로 본다)
        Set<Item> gated = new HashSet<>();
        for (Raw r : raws) {
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                if (p == null || p.stack.isEmpty()) continue;
                if (ShopUnlocks.craftKindRaw(r.id, ref.category, ShopUnlocks.key(p.stack), ref.buy, ref.sell)) gated.add(p.stack.getItem());
            }
        }
        com.rtshop.rules.ItemPolicy.CraftView view = com.rtshop.rules.ItemPolicy.craftView(server);
        int n = 0, up = 0, down = 0;
        long before = 0, after = 0;
        for (Price p : prices.values()) {
            // 4.9.6: 값만 고친 자동 상품(exactPrice)도 성능 값으로 셈해 매입가를 자동대로 (사는 값은 맨 끝에서 적은 값으로 덮음)
            if (!p.buyableSomewhere || p.exact || p.explicitPrice || p.autoMarkup > 0 || p.stack.isEmpty() || !perfStackOk(p.stack)) continue;
            String kind = GearReport.kind(p.stack);
            if (!"weapon".equals(kind) && !"armor".equals(kind) && !"ranged".equals(kind)) continue;
            // 활 모양으로 쓰는 다른 물건 (귀환 · 이동 표, 지팡이 등)은 장비가 아니다
            if ("ranged".equals(kind) && !(p.stack.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem)) continue;
            if (!view.blocked(p.stack.getItem(), gated)) continue;
            GearValue.Value v = GearValue.of(p.stack, pc);
            if (v == null) {
                out.perfSkipped.add(key(p.stack));
                continue;
            }
            p.perfBefore = p.price;
            p.price = Math.max(1, v.price);
            p.perfPriced = true;
            p.perfBasis = v.basis();
            if (!p.fixedSell) p.sellUnit = p.price * pc.gearSellRatio;
            out.perfPrices.put(key(p.stack), p.price);
            n++;
            before += p.perfBefore;
            after += p.price;
            if (p.price > p.perfBefore) up++;
            else if (p.price < p.perfBefore) down++;
        }
        if (n > 0 || !out.perfSkipped.isEmpty()) {
            String msg = String.format(Locale.ROOT, "만들 수 없는 무기 · 방어구 · 활 %d종의 사는 값을 성능 단계로 매겼습니다 (오름 %d · 내림 %d, 합 %,d → %,d G, 모드 배수 전) — "
                    + "성능으로 잴 수 없어 그대로 둔 것 %d종 (마법 지팡이 · 특수한 활 · 지키는 능력치가 없는 착용품)", n, up, down, before, after, out.perfSkipped.size());
            out.notes.add(msg);
            RtShop.LOGGER.info("[rtshop] {}", msg);
        }
    }

    /**
     * 3.94.15 (GP-2): 성능 값을 매길 수 있는 상점 물건 — 꼬리표가 없거나, 모드가 처음부터 붙여 파는 꼬리표(Iron's Spellbooks 의 주문 칸 · 옷 모양 등)만 있는 것.
     * 마법 부여 · 능력치 꼬리표 · RT Shop 의 강화 표시가 붙은 것은 그 값이 성능 식에 들지 않으므로 그대로 둔다.
     */
    static boolean perfStackOk(ItemStack s) {
        if (isPlain(s)) return true;
        CompoundTag t = s.getTag();
        if (t == null) return true;
        for (String k : t.getAllKeys()) {
            if (k.equals("Enchantments") || k.equals("StoredEnchantments") || k.equals("AttributeModifiers") || k.startsWith("rtshop")) return false;
        }
        return true;
    }

    /**
     * 3.94.15 (GP-2): 성능 값을 매긴 장비 하나만 넣는 게임 안의 조합법 (Archers 의 「네더라이트 순찰자 갑옷 → 네더라이트 파편」 녹이기 등)이 있으면,
     * 그 장비를 팔 때 받는 값을 나오는 것의 매입가 합 이상으로 (경제 점검 C 「가공해서 더 받기」 · CP-1). 사는 값보다 비싸지면 사는 값도 그 2배까지.
     */
    private static void applyPerfSellFloor(RecipeScan.Scan scan, Map<String, Price> prices, Loaded out) {
        Map<String, Price> perf = new HashMap<>();
        for (Price p : prices.values()) {
            if (p.perfPriced && !p.fixedSell && isPlain(p.stack)) perf.put(itemId(p.stack), p);
        }
        if (perf.isEmpty()) return;
        List<String> raised = new ArrayList<>();
        for (RecipeSolver.Recipe r : inGameRecipes(scan)) {
            if (r.ingredients.size() != 1 || r.outputs.isEmpty()) continue;
            RecipeSolver.Ing ing = r.ingredients.get(0);
            if (ing.count <= 0) continue;
            double outV = 0;
            for (RecipeSolver.Out o : r.outputs) {
                Price q = prices.get(o.item);
                if (q == null || !q.sellableSomewhere || q.sellUnit <= 0 || !isPlain(q.stack)) continue;
                outV += q.sellUnit * o.count;
            }
            if (outV <= 0) continue;
            double per = outV / ing.count;
            Set<String> alts = new HashSet<>();
            for (String a : ing.alts) {
                if (a.startsWith("#")) {
                    if (scan.env != null) alts.addAll(scan.env.tagItems(a.substring(1)));
                } else {
                    alts.add(a);
                }
            }
            for (String a : alts) {
                Price p = perf.get(a);
                if (p == null || p.sellUnit >= per - 1.0e-9) continue;
                double before = p.sellUnit;
                p.sellUnit = per;
                if (p.price < 2 * per) p.price = Math.max(p.price, Pricing.nice(2 * per));
                raised.add(String.format(Locale.ROOT, "%s %.0f→%.0f (%s)", a, before, per, r.id));
            }
        }
        if (!raised.isEmpty()) {
            out.notes.add("성능 값 장비 가운데 녹이면 더 받던 것의 매입가를 나오는 것의 값으로 올렸습니다: " + String.join(", ", raised));
        }
    }

    /**
     * 씨앗은 상점에서만 구할 수 있으므로, 어느 상점도 '심을 수 있는 형태'로 팔지 않는 씨앗이 있으면
     * 그 작물은 아예 키울 수 없게 된다. 가격표에 없는 모드 작물이 그렇게 되지 않도록,
     * 빠진 씨앗과 '작물 겸 씨앗'의 심기 전용 품목을 씨앗을 파는 상점에 자동으로 올린다.
     */
    private static void addMissingSeeds(List<Raw> raws, Map<String, Price> prices, List<Item> allItems, List<String> notes) {
        FarmConfig fc = FarmConfig.get();
        if (!fc.requireShopSeeds || !fc.autoListMissingSeeds) {
            return;
        }
        Raw target = null;
        String category = "";
        int best = 0;
        Set<String> sold = new HashSet<>();
        for (Raw r : raws) {
            Map<String, Integer> cats = new HashMap<>();
            int n = 0;
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                if (p != null && ref.buy && SeedRules.isLicensed(p.stack)) {
                    n++;
                    sold.add(itemId(p.stack));
                    cats.merge(ref.category, 1, Integer::sum);
                }
            }
            if (n > best) {
                best = n;
                target = r;
                category = cats.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
            }
        }
        if (target == null) {
            return; // 씨앗을 파는 상점이 하나도 없다: 관리자가 일부러 없앤 것으로 본다
        }
        List<String> added = new ArrayList<>();
        for (Item item : allItems) {
            ItemStack plain = new ItemStack(item);
            String id = itemId(plain);
            if (sold.contains(id) || !SeedRules.isPlantable(plain) || com.rtshop.rules.ItemPolicy.shopBanned(plain)) {
                continue;
            }
            int colon = id.indexOf(':');
            if (target.excludeIds.contains(id) || (colon > 0 && target.excludeNamespaces.contains(id.substring(0, colon)))) {
                continue;
            }
            ItemStack stack = SeedRules.license(plain);
            String key = key(stack);
            if (!target.keys.add(key)) {
                continue;
            }
            Price p = prices.get(key);
            if (p == null) {
                p = new Price();
                p.stack = stack;
                int price = fc.autoSeedPrice;
                if (SeedRules.isDual(plain)) {
                    Price crop = prices.get(id);
                    int cropPrice = crop != null ? crop.price : fc.autoSeedPrice;
                    price = (int) Math.ceil(cropPrice * fc.autoDualSeedFactor - 1e-9);
                }
                p.price = Math.max(1, price);
                prices.put(key, p);
            }
            Ref ref = new Ref();
            ref.key = key;
            ref.category = category;
            ref.buy = true;
            ref.sell = true;
            target.refs.add(ref);
            added.add(id + "=" + p.price);
        }
        if (!added.isEmpty()) {
            RtShop.LOGGER.info("[rtshop] 가격표에 없던 씨앗 {}종을 상점 '{}' 에 자동으로 올렸습니다: {}", added.size(), target.id, added);
            notes.add("가격표에 없던 씨앗 " + added.size() + "종을 상점 '" + target.id + "' 에 자동으로 올렸습니다 (farming.json 의 autoListMissingSeeds): "
                    + String.join(", ", added));
        }
    }

    /**
     * 지팡이는 만들 수 없고 상점에서 사야 하므로(아이템 규칙), 어느 상점도 팔지 않는 지팡이를 대장장이에게 올린다.
     * 값은 장비 공식(공격력·내구도)의 5배와 희귀도에 따른 기본값 중 큰 쪽.
     */
    /**
     * 3.65.0: 바닐라 광석은 매입용(사지 않고 팔기만)으로 올라 있는데, 같은 광석의 돌 변형(Spelunkery 의 안산암 · 섬록암 · 화강암 · 응회암 철광석 등)은
     * 팔 곳이 없었다 → 그 바닐라 광석을 사들이는 상점에 같은 값 · 같은 분류로 올린다 (매입만).
     */
    private static void addOreVariants(List<Raw> raws, Map<String, Price> prices, List<Item> allItems, List<String> notes) {
        Map<String, Raw> shopOf = new HashMap<>();
        Map<String, Price> priceOf = new HashMap<>();
        Map<String, String> catOf = new HashMap<>();
        Set<String> listed = new HashSet<>();
        for (Raw r : raws) {
            listed.addAll(r.keys);
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                if (p == null || !ref.sell || ref.buy || !isPlain(p.stack)) continue;
                String id = itemId(p.stack);
                if (id.startsWith("minecraft:") && id.endsWith("_ore") && !shopOf.containsKey(id)) {
                    shopOf.put(id, r);
                    priceOf.put(id, p);
                    catOf.put(id, ref.category);
                }
            }
        }
        if (shopOf.isEmpty()) return;
        List<String> added = new ArrayList<>();
        for (Item item : allItems) {
            ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
            if (rl == null || rl.getNamespace().equals("minecraft") || rl.getNamespace().equals(RtShop.MODID) || !rl.getPath().endsWith("_ore")) continue;
            ItemStack plain = new ItemStack(item);
            String key = key(plain);
            if (listed.contains(key) || com.rtshop.rules.ItemPolicy.shopBanned(plain)) continue;
            String path = rl.getPath();
            String vid = null;
            for (String w : ORE_WORDS) {
                if (!path.contains(w)) continue;
                for (String v : new String[]{"minecraft:" + w + "_ore", "minecraft:nether_" + w + "_ore", "minecraft:deepslate_" + w + "_ore"}) {
                    if (priceOf.containsKey(v)) {
                        vid = v;
                        break;
                    }
                }
                if (vid != null) break;
            }
            if (vid == null) continue;
            Raw target = shopOf.get(vid);
            if (!target.keys.add(key)) continue;
            Price p = prices.get(key);
            if (p == null) {
                p = new Price();
                p.stack = plain;
                p.price = priceOf.get(vid).price;
                prices.put(key, p);
            }
            Ref ref = new Ref();
            ref.key = key;
            ref.category = catOf.get(vid);
            ref.buy = false;
            ref.sell = true;
            target.refs.add(ref);
            listed.add(key);
            added.add(rl + "=" + p.price);
        }
        if (!added.isEmpty()) {
            RtShop.LOGGER.info("[rtshop] 팔 곳이 없던 광석의 돌 변형 {}종을 바닐라 광석과 같은 값의 매입 품목으로 올렸습니다: {}", added.size(), added);
            notes.add("팔 곳이 없던 광석의 돌 변형 " + added.size() + "종을 바닐라 광석과 같은 값의 매입 품목으로 올렸습니다: " + String.join(", ", added));
        }
    }

    /**
     * 3.85 (사용자 11-29 M-60 "주문서를 얻는 경로 추가" → 추천: 대마법사 엘리스의 상점에서 낮은 등급 주문서): 상점 파일의 "scrolls" 설정
     * {rarity(0 일반), price, category, mods, sell, casterDropChance} 대로 Iron's Spells 의 주문서를 그 상점에 올린다 (MagicShop.scrolls).
     */
    private static void addScrolls(List<Raw> raws, Map<String, Price> prices, List<String> notes) {
        for (Raw r : raws) {
            if (!r.json.has("scrolls") || !r.json.get("scrolls").isJsonObject()) continue;
            JsonObject sc = r.json.getAsJsonObject("scrolls");
            int rarity = sc.has("rarity") ? sc.get("rarity").getAsInt() : 0;
            int price = sc.has("price") ? Math.max(1, sc.get("price").getAsInt()) : 2000;
            String cat = str(sc, "category", "scroll");
            boolean sell = bool(sc, "sell", false);
            if (sc.has("casterDropChance")) MagicShop.casterDropChance = Math.max(0, Math.min(1, sc.get("casterDropChance").getAsDouble()));
            List<ItemStack> list = MagicShop.scrolls(rarity, strings(sc, "mod", "mods"));
            int n = 0;
            for (ItemStack st : list) {
                if (com.rtshop.rules.ItemPolicy.shopBanned(st)) continue;
                String key = key(st);
                if (!r.keys.add(key)) continue;
                Price p = prices.get(key);
                if (p == null) {
                    p = new Price();
                    p.stack = st;
                    p.price = price;
                    p.explicitPrice = true;
                    p.fixedSell = true;
                    p.sellUnit = sell ? price * 0.5 : 0;
                    prices.put(key, p);
                }
                Ref ref = new Ref();
                ref.key = key;
                ref.category = cat;
                ref.buy = true;
                ref.sell = sell;
                r.refs.add(ref);
                n++;
            }
            MagicShop.remember(list);
            if (n > 0) {
                notes.add("상점 '" + r.id + "' 에 낮은 등급 주문서 " + n + "종을 " + price + " G 에 올렸습니다 (scrolls 설정, 주문 쓰는 몹의 드롭 "
                        + Math.round(MagicShop.casterDropChance * 1000) / 10.0 + "%)");
            }
        }
    }

    private static void addMissingStaffs(List<Raw> raws, Map<String, Price> prices, List<Item> allItems, List<String> notes) {
        com.rtshop.rules.ItemPolicy.Config ic = com.rtshop.rules.ItemPolicy.get();
        if (!ic.enabled || !ic.recipeBanStaffs || !ic.listStaffs) {
            return;
        }
        Raw target = null;
        Set<String> sold = new HashSet<>();
        for (Raw r : raws) {
            if (r.id.equals(ic.staffShop)) {
                target = r;
            }
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                if (p != null && ref.buy) {
                    sold.add(itemId(p.stack));
                }
            }
        }
        if (target == null) {
            return;
        }
        List<String> added = new ArrayList<>();
        for (Item item : allItems) {
            if (item == Items.AIR || !com.rtshop.rules.ItemPolicy.staff(item)) {
                continue;
            }
            ItemStack plain = new ItemStack(item);
            String id = itemId(plain);
            int colon = id.indexOf(':');
            if (sold.contains(id) || id.startsWith(RtShop.MODID + ":") || com.rtshop.rules.ItemPolicy.shopBanned(plain)) {
                continue;
            }
            if (target.excludeIds.contains(id) || (colon > 0 && target.excludeNamespaces.contains(id.substring(0, colon)))) {
                continue;
            }
            String key = key(plain);
            if (!target.keys.add(key)) {
                continue;
            }
            Price p = prices.get(key);
            if (p == null) {
                p = new Price();
                p.stack = plain;
                double rare = switch (plain.getRarity()) {
                    case UNCOMMON -> 1.5;
                    case RARE -> 2.5;
                    case EPIC -> 4.0;
                    default -> 1.0;
                };
                int g = Pricing.gear(plain);
                p.price = Math.max(1, Pricing.nice(Math.max(g * 5.0, ic.staffPrice * rare)));
                // 3.65.0: 지팡이는 장비다. 레시피 원가를 알면 그것으로 값을 다시 매긴다(applyRecipePricing) —
                // 전에는 공격력이 낮은 완드가 장비로 잡히지 않아 초보 완드도 네더라이트 완드도 6,000 G 그대로였다.
                p.gear = true;
                p.staffFallback = true;
                prices.put(key, p);
            }
            Ref ref = new Ref();
            ref.key = key;
            ref.category = ic.staffCategory;
            ref.buy = true;
            ref.sell = true;
            target.refs.add(ref);
            added.add(id + "=" + p.price);
            com.rtshop.rules.ItemPolicy.noteStaff(id + "=" + p.price);
        }
        if (!added.isEmpty()) {
            RtShop.LOGGER.info("[rtshop] 어느 상점도 팔지 않던 지팡이 {}종을 상점 '{}' 에 올렸습니다: {}", added.size(), target.id, added);
            notes.add("어느 상점도 팔지 않던 지팡이 " + added.size() + "종을 상점 '" + target.id + "' 에 올렸습니다 (item_policy.json 의 listStaffs): "
                    + String.join(", ", added));
        }
    }

    // ------------------------------------------------------------------ 레시피 원가

    private static final String[] ORE_WORDS = {"diamond", "emerald", "gold", "iron", "copper", "redstone", "lapis", "coal", "quartz"};

    /** 광석의 돌 변형(…_iron_ore 등)의 값: 같은 광물의 바닐라 광석 값 (상점의 매입용 광석 가격). 광석이 아니면 null. */
    static Double oreVariantValue(ResourceLocation rl, Map<String, Double> base, Map<String, Double> hints) {
        if (rl == null || rl.getNamespace().equals("minecraft") || !rl.getPath().endsWith("_ore")) {
            return null;
        }
        String path = rl.getPath();
        for (String w : ORE_WORDS) {
            if (!path.contains(w)) continue;
            for (String v : new String[]{"minecraft:" + w + "_ore", "minecraft:nether_" + w + "_ore", "minecraft:deepslate_" + w + "_ore"}) {
                Double x = hints.get(v);
                if (x == null) x = base.get(v);
                if (x != null && x > 0) return x;
            }
        }
        return null;
    }

    /**
     * 4.10.10 (사용자 12-19 18:45 「값은 60000, 방법은 2번으로 해줘.」): 상점에 올린 보스 아이템 (item_policy.json 의 shopAllowBossItems — 네더의 별) 으로 만드는 물건의
     * 원가에 쓸 값. 상점가 (60,000) 가 아니라 pricing.json 의 ingredientValues (20,000). 그런 아이템이 아니거나 값이 없으면 null (평소대로 상점가).
     */
    public static Double bossCostValue(String id, boolean buyableSomewhere, PricingConfig pc) {
        if (!buyableSomewhere || pc == null || !com.rtshop.rules.ItemPolicy.shopAllowedBoss(id)) return null;
        Double v = pc.ingredientValues.get(id);
        return v != null && v > 0 ? v : null;
    }

    private static void applyRecipePricing(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        Map<String, Price> prices = out.prices;
        applySameAsAndFailed(prices, pc);   // 3.94.13 (CK-7 ②): 애벌레 = 상추 · 실패한 요리 1 G (조합법 값 셈 전에 — 그것으로 만드는 요리의 원가도 따라옴)
        // 기준 가격: 상점에서 실제로 살 수 있는 고정 가격 품목만
        Map<String, Double> base = new HashMap<>();
        Map<String, Double> hints = new HashMap<>();
        Set<String> craftable = new HashSet<>();
        for (RecipeSolver.Recipe r : scan.recipes) {
            for (RecipeSolver.Out o : r.outputs) {
                craftable.add(o.item);
            }
        }
        for (Price p : prices.values()) {
            String id = itemId(p.stack);
            if (p.dynamicFood && craftable.contains(id)) {
                continue; // 레시피 원가로 값이 정해질 품목: 상점 파일의 임시 가격을 기준표에 넣지 않는다
            }
            Double bossValue = bossCostValue(id, p.buyableSomewhere, pc);
            if (bossValue != null) {
                // 4.10.10: 상점에 올린 보스 아이템 (네더의 별 60,000 G) 은 그것으로 만드는 물건의 원가를 상점가가 아니라 재료 값 (20,000) 으로 셈한다 —
                // 상점가로 셈하면 신호기 같은 물건의 값 · 매입가가 세 배가 되어, 위더를 잡아 만든 물건을 파는 돈이 부푼다.
                hints.put(id, bossValue);
            } else if (p.buyableSomewhere) {
                base.merge(id, (double) p.price, Math::min);
            } else if (isPlain(p.stack)) {
                // 상점에서 살 수 없는 재료의 값: 매입가를 직접 정한 품목은 그 매입가(직접 길러서 쓰는 재료의 기회비용)
                hints.put(id, p.fixedSell && !p.buyableSomewhere ? Math.max(0.01, p.sellUnit) : (double) p.price);
            }
        }
        Set<String> anchors = new HashSet<>();
        for (Price p : prices.values()) {
            if (p.anchor && p.buyableSomewhere && base.containsKey(itemId(p.stack))) {
                anchors.add(itemId(p.stack));
            }
        }
        // 3.65.0: 가격표에 없는 귀한 재료의 값(pricing.json 의 ingredientValues). 상점에 오르지 않는 재료라 기준 값으로만 쓴다.
        for (Map.Entry<String, Double> e : pc.ingredientValues.entrySet()) {
            if (e.getValue() != null && e.getValue() > 0 && !base.containsKey(e.getKey()) && !hints.containsKey(e.getKey())) {
                hints.put(e.getKey(), e.getValue());
            }
        }
        // 3.94.7 (CK-5 「보통 재료 기준」): 음식 조합법의 재료 칸은 상점에서 바로 사는 후보가 있으면 그 가운데서만 고른다 (RecipeSolver.setTypical)
        RecipeSolver.setTypical(pc.typicalIngredients ? foodOutput(prices) : null, rawSupply(prices));
        RecipeScan.solve(scan, base, hints, anchors, pc, id -> {
            // 가격표에 없는 말단 재료의 추정가. 공짜로 얻을 수 있는 재료일 수도 있으므로 낮게 잡는다
            // (높게 잡으면 그 재료가 들어간 음식값이 부풀어 돈벌이 수단이 된다).
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Double ore = oreVariantValue(rl, base, hints);
            if (ore != null) {
                return ore;   // 3.65.0: 광석의 돌 변형(Spelunkery 의 안산암 철광석 등)은 같은 바닐라 광석의 값
            }
            Item item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
            if (item != null && item != Items.AIR) {
                int f = Pricing.food(new ItemStack(item));
                if (f > 0) {
                    return Math.max(pc.defaultIngredientValue, f * pc.edibleEstimateFactor);
                }
            }
            return pc.defaultIngredientValue;
        });
        RecipeSolver.Result res = scan.result;
        out.solved = res;
        out.scan = scan;
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        int adjusted = 0;
        List<String> zeroCost = new ArrayList<>();
        for (Map.Entry<String, Price> e : prices.entrySet()) {
            Price p = e.getValue();
            if (!isPlain(p.stack) || p.fixedSell) {
                continue; // NBT 가 붙은 품목(상점 씨앗 등)과 매입가를 직접 적은 품목은 그대로 둔다
            }
            String id = itemId(p.stack);
            if (anchors.contains(id)) {
                p.cost = p.price;
                continue; // 광물 기준가: 상점가의 sellRatio 에 매입 (아래에서 채움)
            }
            if (p.anchor && !p.buyableSomewhere) {
                // 3.94.8 (EC-1, 사용자 12-03 08:11 "고대 잔해의 가격도 맞춰주고"): 상점에서 팔지 않는 기준 광물(고대 잔해 · 광석 블록 · 보석)도 조합법으로 값을 정하지 않는다.
                // 고대 잔해는 Iron's Spells 의 'Pyrium 주괴 1 → 고대 잔해 5' (값을 모르는 재료 추정)로 600 G 까지 내려가, 녹여 만든 네더라이트 파편(1,500 G)이 2.5 배였다.
                p.cost = p.price;
                continue;
            }
            Double c = res.cost.get(id);
            Double v = res.value.get(id);
            if (c != null) {
                p.cost = c;
            }
            if (c == null || v == null) {
                continue; // 만들 수 없는 원재료
            }
            if (c < 0.005 || v < 0.005) {
                // 원가가 0 으로 계산됨 = 레시피 해석이 잘못된 것 (공짜로 만들 수 있는 물건은 없다): 레시피 원가를 쓰지 않는다
                zeroCost.add(id + " (" + res.costRecipe.get(id) + ")");
                p.cost = -1;
                continue;
            }
            boolean food = p.stack.isEdible() || res.processed.contains(id);
            if (p.dynamicFood) {
                // 음식·조리 도구: 상점 파일의 가격 대신 "재료 원가 + 수고비"로 매입한다.
                p.sellUnit = v;
                p.price = buyPrice(v, pc.foodBuyMultiplier);
                p.basis = String.valueOf(res.valueRecipe.get(id));
                p.finished = true;
                adjusted++;
            } else if (p.sellableSomewhere && (p.gear || p.price >= 1.5 * c - 1.0e-9)) {
                // 완제품: 장비이거나, 상점가가 만드는 원가보다 훨씬(1.5배 이상) 비싼 품목.
                // 재료 원가만큼 매입하고, 되팔 때 50% 규칙이 지켜지도록 상점가를 원가의 2배 이상으로 맞춘다.
                p.finished = true;
                if (food) {
                    p.sellUnit = v;
                    p.price = Math.max(p.price, buyPrice(v, pc.foodBuyMultiplier));
                    p.basis = String.valueOf(res.valueRecipe.get(id));
                    adjusted++;
                } else if (res.exact.contains(id)) {
                    // 가격표에 있는 재료만으로 만드는 물건: 재료값 그대로 매입 (재료를 사서 만들어 팔면 본전)
                    p.sellUnit = c;
                    // 임시 고정가로 올린 지팡이는 원가 기준 값으로 바꾼다 (재료 단계만큼 값이 달라진다, 3.65.0)
                    p.price = p.staffFallback ? buyPrice(c, 1.0 / ratio) : Math.max(p.price, buyPrice(c, 1.0 / ratio));
                    p.basis = String.valueOf(res.costRecipe.get(id));
                } else {
                    // 가격을 추정한 재료가 섞인 물건: 추정이 틀려도 손해가 없도록 보수적으로 (상점가의 50% 와 원가 중 낮은 쪽)
                    if (p.staffFallback) {
                        p.price = Math.max(p.price, buyPrice(c, 1.0 / ratio));   // 지팡이: 임시가보다 원가가 높으면 원가 기준
                    }
                    p.sellUnit = Math.min(p.price * ratio, c);
                    p.basis = String.valueOf(res.costRecipe.get(id));
                }
            }
            // 그 밖 = 원가와 비슷하거나 더 싸게 파는 기본 재료(설탕, 기름, 숯 등): 상점가의 50% 에 매입 (아래에서 채움)
        }
        if (!zeroCost.isEmpty()) {
            out.notes.add("원가가 0 으로 계산되어 레시피 원가를 쓰지 않은 품목 " + zeroCost.size() + "종: "
                    + String.join(", ", zeroCost.subList(0, Math.min(20, zeroCost.size()))));
        }
        // 3.65.0: 플레이어가 직접 만들 수 있는 물건(가격표에 있는 재료만으로)인데 상점가가 만드는 값의 6배를 넘으면, 만드는 값의 2배로 내린다
        // (나무 삽 205 G 처럼 만들면 몇 G 인 것을 공식 가격으로 비싸게 팔던 일). 앵커 · 음식 · 지팡이 임시가 · 막힌 조합법 · 상점 파일에 직접 적은 값은 그대로.
        List<String> lowered = new ArrayList<>();
        for (Price p : prices.values()) {
            if (!isPlain(p.stack) || !p.buyableSomewhere || p.dynamicFood || p.staffFallback || p.explicitPrice || p.stack.isEdible()) {
                continue;
            }
            String id = itemId(p.stack);
            Double c = res.cost.get(id);
            if (anchors.contains(id) || c == null || c < 0.005 || !res.exact.contains(id) || res.processed.contains(id)) {
                continue;
            }
            int fair = buyPrice(c, 1.0 / ratio);
            if (p.price <= fair * 3 || p.price - fair < 5) {
                continue;
            }
            String recipe = String.valueOf(res.costRecipe.get(id));
            ResourceLocation rid = ResourceLocation.tryParse(recipe);
            ResourceLocation oid = ResourceLocation.tryParse(id);
            if (rid == null || oid == null || com.rtshop.rules.ItemPolicy.recipeBannedForPricing(rid, oid)) {
                continue;
            }
            lowered.add(id + " " + p.price + "→" + fair);
            p.price = fair;
            if (p.sellUnit > p.price * ratio) {
                p.sellUnit = p.price * ratio;
            }
        }
        if (!lowered.isEmpty()) {
            out.notes.add("만들면 훨씬 싼데 비싸게 팔던 품목 " + lowered.size() + "종의 상점가를 만드는 값의 2배로 내렸습니다: "
                    + String.join(", ", lowered.subList(0, Math.min(40, lowered.size()))));
            RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
        }
        applySellCap(scan, pc, out, res);
        applyCraftCap(scan, pc, out, res);   // 3.94.7 (CP-1): 만들어 팔아도 재료를 그냥 판 값까지만
        if (pc.purchaseFloor) {
            applyPurchaseFloor(scan, pc, out);
        }
        applyBakeCap(scan, pc, out);   // 3.87 (M-67 ① 가): 손질 뒤 굽기로 끝나는 음식은 그 길의 재료비 + 살짝
        applyInstantSellCap(scan, pc, out);   // 3.94.7 (GA-5): 조합대로 만드는 음식은 재료를 그냥 판 값까지
        applyCookEven(scan, pc, out);   // 3.94.13 (CK-7 ①): 그 음식을 요리사가 식당에 팔면 재료를 산 값만큼 (본전)
        applyFeastServings(scan, pc, out);   // 3.94.13 (CK-7 ②): 잔치 블록의 한 접시 = 블록 값 ÷ 접시 수 + 그릇
        // 가격 근거(어떤 재료 기준으로 값을 매겼는지)를 상점 화면에 보여 주기 위해 정리한다
        for (Price p : prices.values()) {
            if (!p.finished || p.basis.isEmpty() || p.purchaseBasis) {
                continue;
            }
            try {
                RecipeSolver.Recipe r = scan.byId(p.basis);
                if (r == null) {
                    continue;
                }
                String id = itemId(p.stack);
                boolean food = p.dynamicFood || p.stack.isEdible() || res.processed.contains(id);
                List<ShopData.Part> parts = new ArrayList<>();
                for (RecipeSolver.Pick pick : RecipeSolver.picks(r, res, scan.env, food)) {
                    Item item = findItem(pick.item);
                    if (item != null) {
                        parts.add(new ShopData.Part(item, (float) pick.count));
                    }
                }
                double n = RecipeSolver.outputCount(r, id, scan.env);
                if (!parts.isEmpty() && n > 0) {
                    p.parts = parts;
                    p.partsOut = (float) n;
                }
            } catch (Throwable ignored) {
                // 표시용 정보이므로 실패해도 가격에는 영향이 없다
            }
        }
        out.notes.add(String.format("레시피 파일 %d개 중 %d개 해석, 계산에 쓰지 못한 레시피 %d개, 가격을 추정한 재료 %d종, 원가 기준으로 가격을 정한 음식 %d종",
                scan.files, scan.parsed, res.recipesUnresolved, res.estimated.size(), adjusted));
        RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
    }


    // ------------------------------------------------------------------ "재료를 사서 만들어 팔 때" 손해 없음

    private static final Set<String> COOKING_MODS = Set.of("farmersdelight", "kaleidoscope_cookery", "kaleidoscope_tavern",
            "farm_and_charm", "handson_delight", "brewinandchewin", "cookingforblockheads");
    private static final String[] FOOD_TAG_PREFIXES = {"crops", "vegetables", "fruits", "grain", "mushrooms", "eggs", "milk",
            "salad_ingredients", "raw_", "cooking_oil", "flour", "dough", "rice", "berries", "nuts", "spices", "herbs"};

    private static Collection<String> slotItems(RecipeSolver.Ing ing, Map<String, List<String>> tagCache) {
        List<String> out = new ArrayList<>();
        for (String alt : ing.alts) {
            if (alt.startsWith("#")) {
                out.addAll(tagCache.computeIfAbsent(alt.substring(1), k -> {
                    List<String> l = new ArrayList<>();
                    try {
                        ResourceLocation rl = ResourceLocation.tryParse(k);
                        if (rl != null && ForgeRegistries.ITEMS.tags() != null) {
                            ForgeRegistries.ITEMS.tags().getTag(ItemTags.create(rl)).stream().forEach(item -> {
                                ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
                                if (key != null) {
                                    l.add(key.toString());
                                }
                            });
                        }
                    } catch (Throwable ignored) {
                    }
                    return l;
                }));
            } else {
                out.add(alt);
            }
        }
        return out;
    }

    /** 식품 상인에 올려도 되는 '식재료'인가 (먹을 수 있거나, 요리 모드의 재료이거나, 농산물·식재료 태그가 있는 것). */
    private static boolean foodish(String id) {
        Item item = findItem(id);
        if (item == null) {
            return false;
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || rl.getPath().startsWith("wild_")) {
            return false; // 야생 작물 덤불은 채집용
        }
        ItemStack st = new ItemStack(item);
        if (st.getMaxStackSize() <= 1 || st.getRarity() != net.minecraft.world.item.Rarity.COMMON) {
            return false; // 하나뿐인 특별한 물건(유물·장비 등)은 팔지 않는다
        }
        if (st.isEdible() || COOKING_MODS.contains(rl.getNamespace())) {
            return !st.isDamageableItem();
        }
        try {
            return st.getTags().anyMatch(t -> {
                if (!t.location().getNamespace().equals("forge")) {
                    return false;
                }
                String path = t.location().getPath();
                for (String pre : FOOD_TAG_PREFIXES) {
                    if (path.startsWith(pre)) {
                        return true;
                    }
                }
                return false;
            });
        } catch (Throwable t) {
            return false;
        }
    }

    /** 요리 조리법인가: 결과물이 먹을 수 있는 것이거나, 수고비·마진이 붙는 조리 기구 레시피. */
    private static boolean foodRecipe(RecipeSolver.Recipe r, PricingConfig pc) {
        if (pc.margins.containsKey(r.type) || pc.labor.containsKey(r.type)) {
            return true;
        }
        for (RecipeSolver.Out o : r.outputs) {
            Item item = findItem(o.item);
            if (item != null && new ItemStack(item).isEdible()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 요리 재료인데 어느 상점에서도 살 수 없는 식재료를 식품 상인에 자동으로 올린다.
     * 그래야 "재료를 모두 상점에서 사서 요리"할 수 있고, 그 값이 요리 매입가 하한에 반영된다.
     */
    private static void addMissingFoodIngredients(List<Raw> raws, Map<String, Price> prices, RecipeScan.Scan scan, PricingConfig pc,
                                                  List<String> notes) {
        Raw food = null;
        for (Raw r : raws) {
            if (r.id.equals("food")) {
                food = r;
            }
        }
        if (food == null) {
            return;
        }
        Map<String, List<String>> tagCache = new HashMap<>();
        Set<String> obtainable = new HashSet<>();
        for (Raw r : raws) {
            for (Ref ref : r.refs) {
                Price p = prices.get(ref.key);
                if (ref.buy && p != null && isPlain(p.stack)) {
                    obtainable.add(itemId(p.stack));
                }
            }
        }
        List<RecipeSolver.Recipe> foodRecipes = new ArrayList<>();
        for (RecipeSolver.Recipe r : scan.recipes) {
            if (foodRecipe(r, pc)) {
                foodRecipes.add(r);
            }
        }
        Set<String> craftable = new HashSet<>();
        for (RecipeSolver.Recipe r : scan.recipes) {
            for (RecipeSolver.Out o : r.outputs) {
                craftable.add(o.item);
            }
        }
        Map<String, Integer> added = new LinkedHashMap<>();
        for (int round = 0; round < 6; round++) {
            // 살 수 있는 것만으로 만들 수 있는 것까지 넓힌다
            boolean grew = true;
            int guard = 0;
            while (grew && guard++ < 40) {
                grew = false;
                for (RecipeSolver.Recipe r : scan.recipes) {
                    boolean newOut = false;
                    for (RecipeSolver.Out o : r.outputs) {
                        if (!obtainable.contains(o.item)) {
                            newOut = true;
                            break;
                        }
                    }
                    if (!newOut) {
                        continue;
                    }
                    boolean ok = true;
                    for (RecipeSolver.Ing ing : r.ingredients) {
                        boolean any = false;
                        for (String it : slotItems(ing, tagCache)) {
                            if (obtainable.contains(it)) {
                                any = true;
                                break;
                            }
                        }
                        if (!any) {
                            ok = false;
                            break;
                        }
                    }
                    if (ok) {
                        for (RecipeSolver.Out o : r.outputs) {
                            grew |= obtainable.add(o.item);
                        }
                    }
                }
            }
            // 요리 조리법의 재료 칸 중 마련할 방법이 없는 칸: 그 칸에 들어갈 식재료 하나를 올린다 (만들 수 없는 것 우선)
            Map<String, Integer> want = new LinkedHashMap<>();
            for (RecipeSolver.Recipe r : foodRecipes) {
                for (RecipeSolver.Ing ing : r.ingredients) {
                    Collection<String> items = slotItems(ing, tagCache);
                    boolean any = false;
                    for (String it : items) {
                        if (obtainable.contains(it)) {
                            any = true;
                            break;
                        }
                    }
                    if (any) {
                        continue;
                    }
                    String pick = null;
                    for (String it : items) {
                        if (!craftable.contains(it) && foodish(it)) {
                            pick = it;
                            break;
                        }
                    }
                    if (pick == null) {
                        for (String it : items) {
                            if (foodish(it)) {
                                pick = it;
                                break;
                            }
                        }
                    }
                    if (pick != null) {
                        want.merge(pick, 1, Integer::sum);
                    }
                }
            }
            if (want.isEmpty()) {
                break;
            }
            for (String id : want.keySet()) {
                int colon = id.indexOf(':');
                if (food.excludeIds.contains(id) || (colon > 0 && food.excludeNamespaces.contains(id.substring(0, colon)))) {
                    obtainable.add(id); // 관리자가 뺀 품목: 다시 고르지 않게만 표시
                    continue;
                }
                Item item = findItem(id);
                ItemStack stack = new ItemStack(item);
                if (com.rtshop.rules.ItemPolicy.shopBanned(stack)) {
                    obtainable.add(id); // 아이템 규칙이 막은 품목: 다시 고르지 않게만 표시
                    continue;
                }
                String key = key(stack);
                Price p = prices.get(key);
                if (p == null) {
                    p = new Price();
                    p.stack = stack;
                    int f = Pricing.food(stack);
                    p.price = f > 0 ? Math.max(pc.autoIngredientPrice / 2, Pricing.nice(f * 2.0)) : pc.autoIngredientPrice;
                    p.autoIngredient = true;
                    prices.put(key, p);
                }
                boolean had = false;
                for (Ref ref : food.refs) {
                    if (ref.key.equals(key)) {
                        ref.buy = true;
                        had = true;
                    }
                }
                if (!had && food.keys.add(key)) {
                    Ref ref = new Ref();
                    ref.key = key;
                    ref.category = "ingredient";
                    ref.buy = true;
                    ref.sell = true;
                    ref.loose = true;
                    food.refs.add(ref);
                }
                obtainable.add(id);
                added.put(id, p.price);
            }
        }
        if (!added.isEmpty()) {
            List<String> list = new ArrayList<>();
            added.forEach((k, v) -> list.add(k + "=" + v));
            RtShop.LOGGER.info("[rtshop] 상점에서 살 수 없던 요리 재료 {}종을 식품 상인에 올렸습니다: {}", added.size(), list);
            notes.add("상점에서 살 수 없던 요리 재료 " + added.size() + "종을 식품 상인에 올렸습니다 (pricing.json 의 autoListFoodIngredients): "
                    + String.join(", ", list));
        }
    }

    /**
     * 서로 되돌릴 수 있는 보관용 조리법(작물 상자 <-> 작물 9개, 블록 <-> 주괴 등)을 찾는다.
     * 이런 조리법은 "요리"가 아니므로 매입가 하한 계산에서 뺀다.
     */
    private static Set<RecipeSolver.Recipe> storageRecipes(RecipeScan.Scan scan) {
        Map<String, List<RecipeSolver.Recipe>> singleByIn = new HashMap<>();
        Map<RecipeSolver.Recipe, String> inOf = new java.util.IdentityHashMap<>();
        Map<String, List<String>> tagCache = new HashMap<>();
        for (RecipeSolver.Recipe r : scan.recipes) {
            if (r.ingredients.isEmpty() || r.outputs.size() != 1) {
                continue;
            }
            Set<String> ins = new HashSet<>();
            for (RecipeSolver.Ing ing : r.ingredients) {
                Collection<String> items = slotItems(ing, tagCache);
                if (items.size() != 1) {
                    ins.add("?multi");
                }
                ins.addAll(items);
            }
            if (ins.size() == 1) {
                String in = ins.iterator().next();
                inOf.put(r, in);
                singleByIn.computeIfAbsent(in, k -> new ArrayList<>()).add(r);
            }
        }
        Set<RecipeSolver.Recipe> out = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Map.Entry<RecipeSolver.Recipe, String> e : inOf.entrySet()) {
            String in = e.getValue();
            String outItem = e.getKey().outputs.get(0).item;
            for (RecipeSolver.Recipe back : singleByIn.getOrDefault(outItem, List.of())) {
                if (back.outputs.get(0).item.equals(in)) {
                    out.add(e.getKey());
                    out.add(back);
                }
            }
        }
        return out;
    }

    /** 매입가 하한을 걸 품목인가: 상점에서 파는(되사는) 음식·조리 가공품 중, 원재료로 파는 것이 아닌 것. */
    private static boolean floorTarget(Price p, RecipeSolver.Result res) {
        if (p == null || !isPlain(p.stack) || !p.sellableSomewhere || p.rawStock) {
            return false;
        }
        String id = itemId(p.stack);
        return p.dynamicFood || p.stack.isEdible() || (res != null && res.processed.contains(id));
    }

    /**
     * 화로·훈연기·조합대처럼 수고비가 없는(=자동화할 수 있는) 조리법인가.
     * 이런 조리법으로 싸게 만들 수 있는 음식은 그 값을 넘는 하한을 주지 않는다 (자동화로 돈을 찍어 내지 못하게).
     */
    private static final Set<String> HOPPER_TYPES = Set.of("minecraft:smelting", "minecraft:smoking", "minecraft:blasting");

    private static boolean automatable(RecipeSolver.Recipe r, PricingConfig pc) {
        // 이 모드팩에는 자동 조합기가 없으므로, 사람 손 없이 돌릴 수 있는 것은 깔때기로 넣는 화로·훈연기·용광로뿐이다
        return HOPPER_TYPES.contains(r.type) && !pc.labor.containsKey(r.type);
    }

    private record Need(double value, RecipeSolver.Recipe by, List<RecipeSolver.Pick> picks, double cheapest, List<RecipeSolver.Recipe> skipped,
                        double autoMin, double fullMax, List<AutoRoute> autoRoutes, List<RecipeCost> costs) {
    }

    /** 재료의 수를 정하지 않은 자유 조리법인가 (Kaleidoscope Cookery 의 flex_pot · flex_stockpot: 재료 한 벌만 넣어도 음식이 나온다). */
    static boolean isFlexRecipe(RecipeSolver.Recipe r) {
        return r != null && r.type != null && r.type.contains(":flex_");
    }

    /** 조리법 하나의 재료비와 쓰인 재료. */
    private record RecipeCost(RecipeSolver.Recipe recipe, double cost, Set<String> items) {
    }

    /** 상점에서 산 재료를 그대로 화로에 넣어 만드는 길. */
    private record AutoRoute(RecipeSolver.Recipe recipe, List<RecipeSolver.Pick> picks, double cost) {
    }

    /**
     * 한 음식의 매입가 하한: 재료를 모두 살 수 있는 조리법들의 순수 재료비 중 가장 큰 값.
     * 단 자동화할 수 있는 조리법으로 더 싸게 만들 수 있으면, 그보다 비싼 조리법은 보호하지 않는다 (skipped).
     */
    /** 매입가 하한으로 지켜 주는 조리법: 가장 싼 조리법 재료비의 이 배수까지 (3.65.0). */
    static final double ALT_RECIPE_LIMIT = 1.15;

    private static Need need(String id, Map<String, List<RecipeSolver.Recipe>> makers, Map<String, Double> pcost, RecipeSolver.Env env,
                             RecipeSolver.Config pure, PricingConfig pc, Map<String, Double> supply) {
        List<RecipeSolver.Recipe> rs = makers.getOrDefault(id, List.of());
        double autoMin = Double.MAX_VALUE;
        double min = Double.MAX_VALUE;
        double minFull = Double.MAX_VALUE;
        double[] costs = new double[rs.size()];
        double fullMax = -1;
        List<AutoRoute> routes = new ArrayList<>();
        List<RecipeCost> all = new ArrayList<>();
        for (int i = 0; i < rs.size(); i++) {
            List<RecipeSolver.Pick> used = new ArrayList<>();
            costs[i] = RecipeSolver.purchaseRequirement(rs.get(i), id, pcost, env, pure, used);
            if (costs[i] > 0) {
                Set<String> items = new HashSet<>();
                for (RecipeSolver.Pick u : used) {
                    items.add(u.item);
                }
                all.add(new RecipeCost(rs.get(i), costs[i], items));
                min = Math.min(min, costs[i]);
                // 자유 조리법으로 만든 요리는 따로(flexUnit) 사므로 정식 값으로 팔 수 없다 → '가장 싼 조리법'에서 뺀다
                if (!(pc.flexDishPricing && isFlexRecipe(rs.get(i)))) {
                    minFull = Math.min(minFull, costs[i]);
                }
                // 재료를 상점에서 산 그대로 화로에 넣어 만들 수 있는 경우만 '자동화 가능'으로 본다
                boolean direct = !used.isEmpty();
                for (RecipeSolver.Pick u : used) {
                    direct &= supply.containsKey(u.item);
                }
                if (direct && automatable(rs.get(i), pc)) {
                    autoMin = Math.min(autoMin, costs[i]);
                    routes.add(new AutoRoute(rs.get(i), used, costs[i]));
                }
                fullMax = Math.max(fullMax, costs[i]);
            }
        }
        double best = -1;
        RecipeSolver.Recipe by = null;
        List<RecipeSolver.Recipe> skipped = new ArrayList<>();
        for (int i = 0; i < rs.size(); i++) {
            if (costs[i] <= 0) {
                continue;
            }
            if (costs[i] > autoMin + 1.0e-6) {
                skipped.add(rs.get(i));
                continue;
            }
            // 3.65.0: 가장 싼 조리법보다 15% 넘게 비싼 조리법은 하한으로 지켜 주지 않는다. 지켜 주면 같은 음식을 싼 조리법으로 만들어
            // 그 비싼 값에 팔아 돈이 불어난다 (손요리 마진까지 합쳐 최대 약 26% 남는 것이 한도).
            double cheapest = minFull < Double.MAX_VALUE ? minFull : min;
            if (cheapest < Double.MAX_VALUE && costs[i] > cheapest * ALT_RECIPE_LIMIT + 1.0e-6) {
                skipped.add(rs.get(i));
                continue;
            }
            if (costs[i] > best) {
                best = costs[i];
                by = rs.get(i);
            }
        }
        List<RecipeSolver.Pick> picks = new ArrayList<>();
        if (by != null) {
            RecipeSolver.purchaseRequirement(by, id, pcost, env, pure, picks);
        }
        return new Need(best, by, picks, min == Double.MAX_VALUE ? -1 : min, skipped, autoMin == Double.MAX_VALUE ? -1 : autoMin,
                fullMax, routes, all);
    }

    /** 다 쓰고 돌려받는 그릇(빈 양동이·병 등)을 되팔 때 받는 값. */
    static Map<String, Double> refunds(Map<String, Price> prices, PricingConfig pc) {
        Map<String, Double> m = new HashMap<>();
        for (Price p : prices.values()) {
            if (p.sellableSomewhere && isPlain(p.stack)) {
                double v = p.sellUnit >= 0 ? p.sellUnit : p.price * pc.sellRatio;
                m.merge(itemId(p.stack), v, Math::max);
            }
        }
        return m;
    }

    /** 지금 가격표에서 살 수 있는 일반 아이템의 가장 싼 판매가. */
    private static Map<String, Double> supply(Map<String, Price> prices) {
        Map<String, Double> m = new HashMap<>();
        for (Price p : prices.values()) {
            if (p.buyableSomewhere && isPlain(p.stack) && p.price > 0) {
                m.merge(itemId(p.stack), (double) p.price, Math::min);
            }
        }
        return m;
    }

    /**
     * 3.94.13 (CK-7): 게임에서 정말 상인에게서 살 수 있는 일반 아이템의 가장 싼 값. 식당이 요리 · 음료 칸을 맡으면(Restaurant.takesDishes)
     * 식품 상인은 그 칸의 음식(손질한 재료 · 익힌 재료 · 반죽 속 등)을 팔지 않는다 — 그런 것은 산 재료로 직접 만드는 값으로 센다.
     * (supply 는 식당이 그 칸을 끄기 전의 값이라, 사지 못하는 싼 중간 재료로 굽기 음식 · 요리사 본전 값을 낮게 셈했다 — KC 삼사 −17%.)
     */
    static Map<String, Double> realSupply(Map<String, Price> prices) {
        Map<String, Double> m = supply(prices);
        if (!Restaurant.takesDishes()) {
            return m;
        }
        for (Price p : prices.values()) {
            if (isPlain(p.stack) && (p.dynamicFood || p.stack.isEdible()) && !p.rawStock) {
                m.remove(itemId(p.stack));
            }
        }
        return m;
    }

    /**
     * 운영자가 조합법 편집기(/rtshop recipes)에서 막은 조리법인가: 그 조리법 하나(ID) · 그 모드 전부(mod:) · 그 아이템을 만드는 것 전부(item:).
     * 막힌 조리법으로는 만들 수 없으므로 음식 매입가의 기준("남은 조리법 가운데 가장 비싼 것")에서 뺀다 (C-6).
     */
    static boolean blockedByOperator(RecipeSolver.Recipe r, Set<String> blocked) {
        if (blocked == null || blocked.isEmpty() || r == null || r.id == null) {
            return false;
        }
        if (blocked.contains(r.id)) {
            return true;
        }
        int c = r.id.indexOf(':');
        if (c > 0 && blocked.contains("mod:" + r.id.substring(0, c))) {
            return true;
        }
        for (RecipeSolver.Out o : r.outputs) {
            if (blocked.contains("item:" + o.item)) {
                return true;
            }
        }
        return false;
    }

    public static boolean blockedForTest(RecipeSolver.Recipe r, Set<String> blocked) {
        return blockedByOperator(r, blocked);
    }

    /**
     * 게임에 실제로 남는 조합법인가: item_policy 가 지우는 조합법(Create 전체 · 막은 장비 등)은 값 계산이 읽는 조합법 파일에는 그대로 있어서,
     * 음식 매입가의 하한이 게임에 없는 조합법을 '가장 싼 길'로 치지 않게 뺀다 (3.65.0).
     */
    static boolean inGame(RecipeSolver.Recipe r) {
        if (r == null || r.id == null) {
            return true;
        }
        if (machineBanned(r.type)) {
            return false;   // 3.94.8 (EC-1): 조합법을 통째로 막은 모드의 기계로만 하는 가공 (다른 모드가 더한 create:crushing 등) — 기계를 만들 수 없다
        }
        try {
            ResourceLocation rid = ResourceLocation.tryParse(r.id);
            ResourceLocation out = r.outputs.isEmpty() ? null : ResourceLocation.tryParse(r.outputs.get(0).item);
            return rid == null || !com.rtshop.rules.ItemPolicy.recipeBannedForPricing(rid, out);
        } catch (Throwable t) {
            return true;
        }
    }

    /**
     * 3.94.8 (EC-1): 이 조합법 종류의 모드가 item_policy 의 recipeBanMods 에 있는가 — 그 모드의 기계를 만들 수 없다 (예: Spelunkery 가 더한 create:crushing ·
     * create:sandpaper_polishing). 그런 조합법은 값 계산 · 경제 점검에서 뺀다 (Create 분쇄로 다이아가 2.75 개 나온다고 셈하던 것). minecraft · forge 는 아니다.
     */
    static boolean machineBanned(String type) {
        if (type == null) return false;
        int i = type.indexOf(':');
        if (i <= 0) return false;
        String ns = type.substring(0, i);
        if (ns.equals("minecraft") || ns.equals("forge")) return false;
        try {
            com.rtshop.rules.ItemPolicy.Config c = com.rtshop.rules.ItemPolicy.get();
            return c != null && c.enabled && c.recipeBanMods.contains(ns);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean inGameForTest(RecipeSolver.Recipe r) {
        return inGame(r);
    }

    /** 조합법을 통째로 지우는 모드(item_policy 의 recipeBanMods)의 조합법인데 결과가 다른 모드의 물건인가 (3.65.0). */
    static boolean foreignBannedRoute(RecipeSolver.Recipe r) {
        try {
            com.rtshop.rules.ItemPolicy.Config c = com.rtshop.rules.ItemPolicy.get();
            if (c == null || !c.enabled || r == null || r.id == null) {
                return false;
            }
            int i = r.id.indexOf(':');
            // 3.94.10 (BC-1): 조합법 ID 가 다른 모드여도 그 '종류'가 막은 모드의 기계면 같다 — Brewin' And Chewin' 이 더한 create:emptying
            // (우유 양동이 비우기)이 빈 양동이 원가를 450 → 2 G 로 만들어 양동이 도구 · 우유 · 물 요리 값이 크게 흔들렸다. Spelunkery 의 create:crushing 도.
            if (i <= 0 || !(c.recipeBanMods.contains(r.id.substring(0, i)) || machineBanned(r.type))) {
                return false;
            }
            for (RecipeSolver.Out o : r.outputs) {
                int j = o.item.indexOf(':');
                String ns = j > 0 ? o.item.substring(0, j) : "minecraft";
                if (!c.recipeBanMods.contains(ns)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean foreignBannedRouteForTest(RecipeSolver.Recipe r) {
        return foreignBannedRoute(r);
    }

    public static boolean machineBannedForTest(String type) {
        return machineBanned(type);
    }

    static List<RecipeSolver.Recipe> inGameRecipes(RecipeScan.Scan scan) {
        List<RecipeSolver.Recipe> l = new ArrayList<>();
        for (RecipeSolver.Recipe r : scan.recipes) {
            if (inGame(r)) {
                l.add(r);
            }
        }
        return l;
    }

    private static Map<String, List<RecipeSolver.Recipe>> byOutput(RecipeScan.Scan scan, Set<RecipeSolver.Recipe> skip) {
        Map<String, List<RecipeSolver.Recipe>> m = new HashMap<>();
        Set<String> blocked = Set.of();
        try {
            blocked = com.rtshop.rules.RecipeRules.get().disabled;   // 운영자가 조합법 편집기에서 막은 것
        } catch (Throwable ignored) {
        }
        for (RecipeSolver.Recipe r : scan.recipes) {
            if (skip.contains(r) || blockedByOperator(r, blocked) || !inGame(r)) {
                continue;
            }
            for (RecipeSolver.Out o : r.outputs) {
                List<RecipeSolver.Recipe> l = m.computeIfAbsent(o.item, k -> new ArrayList<>());
                if (!l.contains(r)) {
                    l.add(r);
                }
            }
        }
        return m;
    }

    /**
     * 요리 매입가 하한: 레시피의 재료를 모두 상점에서 사서 만들어 팔아도 손해가 없게 한다.
     * 음식마다 "재료를 상점에서 살 수 있는" 모든 조리법 중 가장 비싼 것의 재료비 이상으로 매입하고,
     * 되팔기 규칙(50%)을 지키도록 상점 판매가도 그 2배 이상으로 맞춘다.
     * 요리가 다른 요리의 재료이면 앞 요리의 상점가가 오르면서 뒤 요리도 오르므로 바뀌지 않을 때까지 몇 번 반복한다.
     */
    private static void applyPurchaseFloor(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        // 하한은 '순수 재료비'로만 잡는다 (수고비·마진 제외). 수고비가 붙은 조리법과 화로처럼 자동화되는 조리법이 같은 음식을 만들 때,
        // 수고비까지 하한에 넣으면 화로로 만들어 팔기만 해도 돈이 불어나기 때문이다. 수고비는 원래 계산(가장 싼 방법 + 수고비)에 이미 들어 있다.
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        Set<RecipeSolver.Recipe> storage = storageRecipes(scan);
        // 3.65.0: 재료를 사서 마련하는 길에는 보관용 조리법(주괴 → 조각 9개 등)도 넣는다. 빼면 금 조각을 '금 장비를 녹여서'처럼 터무니없이
        // 비싼 길로만 마련할 수 있다고 계산해, 황금 당근의 매입가가 5,585 G 가 되었다 (주괴로 만들면 300 G 안팎 → 사서 만들어 팔면 큰돈).
        // 매입가 하한을 걸 음식의 조리법(makers)에서는 그대로 뺀다.
        List<RecipeSolver.Recipe> usable = inGameRecipes(scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(scan, storage);
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        int raised = 0;
        Set<String> raisedIds = new HashSet<>();
        Set<String> raisedInputs = new java.util.TreeSet<>();
        java.util.function.Predicate<String> relax = trueCostItems(out);
        for (int round = 0; round < 8; round++) {
            RecipeSolver.setRefunds(refunds(out.prices, pc));
            Map<String, Double> sup = supply(out.prices);
            Map<String, Double> pcost = RecipeSolver.purchaseCosts(sup, usable, scan.env, cfg);
            // 3.88 경제 A 가: 요리의 하한은 손질한 재료를 직접 손질하는 값으로 (사는 값이 더 비싸면). 화로 길 막기(아래 중간 재료 값 올리기)는 상점 값 그대로
            Map<String, Double> pcostTrue = pc.trueIntermediateCost ? RecipeSolver.purchaseCostsMin(sup, usable, scan.env, cfg, relax) : pcost;
            boolean changed = false;
            for (Price p : out.prices.values()) {
                if (!floorTarget(p, out.solved)) {
                    continue;
                }
                String id = itemId(p.stack);
                Need n = need(id, makers, pcost, scan.env, cfg, pc, sup);
                // 화로에 바로 넣는 싼 길 때문에 다른 조리법이 보호받지 못하는 경우: 그 화로 재료가 '만들어 쓰는 중간 재료'(반죽 등)이면
                // 중간 재료의 상점가를 올려 화로 길도 같은 값이 되게 한다. 고기 같은 원재료 값은 건드리지 않는다.
                if (n.fullMax() > 0) {
                    for (AutoRoute route : n.autoRoutes()) {
                        if (route.picks().size() != 1) {
                            continue;
                        }
                        RecipeSolver.Pick in = route.picks().get(0);
                        // 목표 값은 이 중간 재료를 쓰지 않는 조리법들로만 정한다 (쓰는 조리법까지 넣으면 올릴수록 목표도 올라 끝없이 오른다)
                        double others = -1;
                        for (RecipeCost rc : n.costs()) {
                            if (!rc.items().contains(in.item)) {
                                others = Math.max(others, rc.cost());
                            }
                        }
                        double target = others * (1.0 + pc.handCookedMargin);
                        if (others <= 0 || route.cost() + 1.0e-6 >= target) {
                            continue;
                        }
                        if (!makers.containsKey(in.item) || in.count <= 0) {
                            continue; // 원재료
                        }
                        Price ip = out.prices.get(in.item);
                        if (ip == null || ip.fixedSell || !ip.buyableSomewhere || ip.rawStock) {
                            continue; // 상점이 원재료(농산물·고기 등)로 파는 것은 값을 바꾸지 않는다
                        }
                        double outN = RecipeSolver.outputCount(route.recipe(), id, scan.env);
                        int newPrice = (int) Math.ceil(target * outN / in.count - 1.0e-9);
                        if (newPrice > ip.price) {
                            if (ip.sellUnit < 0) {
                                ip.sellUnit = ip.price * ratio; // 되파는 값은 그대로 (올린 판매가로 되팔아 이익을 보지 못하게)
                            }
                            ip.price = newPrice;
                            changed = true;
                            raisedInputs.add(in.item + "=" + newPrice);
                            out.raisedIntermediates.add(in.item);
                        }
                    }
                }
                Need nv = pcostTrue == pcost ? n : need(id, makers, pcostTrue, scan.env, cfg, pc, sup);
                p.purchaseNeed = nv.value();
                p.autoMin = n.autoMin();   // 자동화(상점에서 산 그대로 화로에)는 상점 값으로
                // C-6: 자유 조리법(flex)으로 만든 요리는 그 조리법의 재료 한 벌 값을 기준으로 따로 산다 (정식 조리법 기준의 매입가는 그대로)
                double flexCost = -1;
                if (pc.flexDishPricing) {
                    for (RecipeCost rc : nv.costs()) {
                        if (isFlexRecipe(rc.recipe())) flexCost = Math.max(flexCost, rc.cost());
                    }
                }
                p.flexUnit = flexCost > 0 ? flexCost * (1.0 + pc.handCookedMargin) : 0;
                if (nv.value() <= 0) {
                    continue;
                }
                // 3.88 경제 C 가: 조합대로 바로 만드는 길이 가장 싸면 재료비 그대로 (손요리 마진 · 요리사 보너스 없음, 더 비싼 조리법도 지켜 주지 않음)
                double inst = pc.instantAtCost ? instantCost(nv, pc) : -1;
                p.instant = inst > 0;
                if (p.instant) {
                    p.handMade = false;
                    p.cookable = false;
                    p.purchaseNeed = inst;
                    double nowI = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
                    if (nowI > inst + 1.0e-6 && !p.fixedSell) {
                        p.sellUnit = inst;   // 사서 조합대로 만들어 팔면 본전
                        int buyI = buyPrice(inst, Math.max(pc.foodBuyMultiplier, 1.0 / ratio));
                        if (!p.explicitPrice && buyI < p.price) {
                            p.price = buyI;
                        }
                        changed = true;
                        continue;
                    }
                }
                // 손으로 만드는 요리는 재료비보다 조금(handCookedMargin) 더. 단 상점 재료를 화로에 바로 넣어 그보다 싸게 만들 수 있으면
                // (화로 자동화로 돈을 찍어 낼 수 있으므로) 본전.
                double handFloor = nv.value() * (1.0 + pc.handCookedMargin);
                if (!p.instant) {
                    p.handMade = n.autoMin() <= 0 || n.autoMin() + 1.0e-6 >= handFloor;
                    p.cookable = n.autoMin() <= 0;
                }
                double floorV = p.instant ? inst : p.handMade ? handFloor : nv.value();
                double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
                if (now + 1.0e-6 >= floorV) {
                    continue;
                }
                p.sellUnit = floorV;
                p.price = Math.max(p.price, buyPrice(floorV, Math.max(pc.foodBuyMultiplier, 1.0 / ratio)));
                p.finished = true;
                p.basis = nv.by().id;
                p.purchaseBasis = true;
                List<ShopData.Part> parts = new ArrayList<>();
                for (RecipeSolver.Pick pick : nv.picks()) {
                    Item item = findItem(pick.item);
                    if (item != null) {
                        parts.add(new ShopData.Part(item, (float) pick.count));
                    }
                }
                double cnt = RecipeSolver.outputCount(nv.by(), id, scan.env);
                if (!parts.isEmpty() && cnt > 0) {
                    p.parts = parts;
                    p.partsOut = (float) cnt;
                }
                changed = true;
                if (raisedIds.add(id)) {
                    raised++;
                }
            }
            if (!changed) {
                break;
            }
        }
        out.notes.add("재료를 모두 상점에서 사서 만들어도 손해가 없도록 매입가를 올린 음식: " + raised + "종 (pricing.json 의 purchaseFloor)");
        if (!raisedInputs.isEmpty()) {
            out.notes.add("화로에 바로 넣어 싸게 만드는 길을 막으려고 판매가를 올린 중간 재료: " + String.join(", ", raisedInputs));
        }
        RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
    }

    /**
     * 3.88 경제 A 가: 사는 값 대신 직접 만드는 값(더 싸면)으로 셀 품목 — 음식 · 조리 가공품 (상점이 원재료로 파는 것은 빼고).
     */
    static java.util.function.Predicate<String> trueCostItems(Loaded out) {
        return trueCostItems(out.prices, out.solved);
    }

    static java.util.function.Predicate<String> trueCostItems(Map<String, Price> prices, RecipeSolver.Result solved) {
        return id -> {
            Price rp = prices.get(id);
            if (rp == null) {
                return solved != null && solved.processed.contains(id);
            }
            return !rp.rawStock && !rp.anchor && (rp.dynamicFood || rp.stack.isEdible() || (solved != null && solved.processed.contains(id)));
        };
    }

    /** 조합대로 바로 만드는 조리법인가 (바닐라 조합대 · 요리사 조합법). 화로 · 냄비 · 도마 등은 아니다. */
    static boolean instantRecipe(RecipeSolver.Recipe r) {
        return r != null && r.type != null && (r.type.startsWith("minecraft:crafting") || r.type.equals("rtshop:job_shapeless"));
    }

    /**
     * 3.88 경제 C 가: 조합대로 바로 만드는 길이 그 음식의 가장 싼 길이면 그 재료비 (아니면 -1).
     * 자유 조리법(flex)은 따로 사므로 비교에서 뺀다.
     */
    static double instantCost(Need n, PricingConfig pc) {
        double inst = -1, other = -1;
        for (RecipeCost rc : n.costs()) {
            if (rc.cost() <= 0 || (pc.flexDishPricing && isFlexRecipe(rc.recipe()))) {
                continue;
            }
            if (instantRecipe(rc.recipe())) {
                inst = inst < 0 ? rc.cost() : Math.min(inst, rc.cost());
            } else {
                other = other < 0 ? rc.cost() : Math.min(other, rc.cost());
            }
        }
        return inst > 0 && (other < 0 || inst <= other + 1.0e-6) ? inst : -1;
    }

    /** 같은 음식의 조리법끼리 재료비가 30% 이상 차이 나는 경우 (싼 조리법으로 만들면 이익이 크게 남는 음식). */
    public static List<String> purchaseSpread(Loaded loaded) {
        List<String> out = new ArrayList<>();
        if (loaded.scan == null || loaded.scan.env == null) {
            return out;
        }
        PricingConfig pc = PricingConfig.get();
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        Set<RecipeSolver.Recipe> storage = storageRecipes(loaded.scan);
        List<RecipeSolver.Recipe> usable = inGameRecipes(loaded.scan);   // 3.65.0: applyPurchaseFloor 와 같게 (보관용 조리법도 재료 마련에, 게임에 없는 조합법은 빼고)
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(loaded.scan, storage);
        RecipeSolver.setRefunds(refunds(loaded.prices, pc));
        Map<String, Double> sup = supply(loaded.prices);
        Map<String, Double> pcost = RecipeSolver.purchaseCosts(sup, usable, loaded.scan.env, cfg);
        for (Price p : loaded.prices.values()) {
            if (!floorTarget(p, loaded.solved)) {
                continue;
            }
            String id = itemId(p.stack);
            Need n = need(id, makers, pcost, loaded.scan.env, cfg, pc, sup);
            // 자유 조리법(flex)으로 만든 요리는 따로 값을 매기므로(Price.flexUnit) 차이로 치지 않는다
            double cheapestFixed = -1;
            for (RecipeCost rc : n.costs()) {
                if (pc.flexDishPricing && isFlexRecipe(rc.recipe())) continue;
                if (cheapestFixed < 0 || rc.cost() < cheapestFixed) cheapestFixed = rc.cost();
            }
            if (n.value() > 0 && cheapestFixed > 0 && n.value() > cheapestFixed * 1.3) {
                out.add(String.format(Locale.ROOT, "%s | 매입가 %.1f | 싼 조리법 재료비 %.1f | 비싼 조리법 재료비 %.1f (%s)",
                        id, p.sellUnit, cheapestFixed, n.value(), n.by() == null ? "" : n.by().type));
                // 조리법마다의 재료비와 재료 (어느 조리법이 싸고 비싼지 보고 고칠 수 있게)
                List<RecipeCost> detail = new ArrayList<>(n.costs());
                detail.sort((x, y) -> Double.compare(x.cost(), y.cost()));
                for (RecipeCost rc : detail) {
                    out.add(String.format(Locale.ROOT, "    · %s [%s] 재료비 %.1f : %s", rc.recipe().id, rc.recipe().type, rc.cost(),
                            String.join(", ", new java.util.TreeSet<>(rc.items()))));
                }
            }
            for (RecipeSolver.Recipe r : n.skipped()) {
                out.add(String.format(Locale.ROOT, "%s | 보호 안 함: %s [%s] (더 싼 길이 있음: 상점 재료를 화로에 바로 넣거나, 가장 싼 조리법 재료비의 1.15배를 넘음)", id, r.id, r.type));
            }
        }
        return out;
    }

    /** 재료를 모두 상점에서 사서 만드는 가장 싼 길: 재료비 · 조합법 · 재료. */
    public record BuyRoute(double cost, String recipe, String type, List<RecipeSolver.Pick> picks) {
    }

    /**
     * 재료를 모두 상점에서 사서 게임에 있는 조합법(보관용 포함, 자유 조리법 제외)으로 만들 때 가장 싼 길 (아이템 → 길).
     * 사서 만들어 팔면 남는 길(돈 불리기)을 찾고 막는 데 쓴다. 만들 길이 없거나 재료를 살 수 없으면 맵에 없다.
     */
    private static Map<String, BuyRoute> buyRoutes(RecipeScan.Scan scan, Map<String, Price> prices, PricingConfig pc) {
        return buyRoutes(scan, prices, pc, Set.of());
    }

    /** 3.87: 상점가를 일부러 올린 중간 재료(raised)는 상점에서 사는 대신 직접 만드는 값으로 센다 (밀 · 달걀 → 반죽 → 빵 처럼 실제로 가는 길). */
    static Set<String> cheapSupplyIgnoring(Map<String, Double> sup, Set<String> raised) {
        if (raised != null) sup.keySet().removeAll(raised);
        return raised;
    }

    private static Map<String, BuyRoute> buyRoutes(RecipeScan.Scan scan, Map<String, Price> prices, PricingConfig pc, Set<String> raised) {
        Map<String, BuyRoute> res = new HashMap<>();
        if (scan == null || scan.env == null) {
            return res;
        }
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        List<RecipeSolver.Recipe> usable = inGameRecipes(scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(scan, Set.of());
        RecipeSolver.setRefunds(refunds(prices, pc));
        Map<String, Double> sup = realSupply(prices);   // 3.94.13: 정말 살 수 있는 것만
        cheapSupplyIgnoring(sup, raised);
        // 3.88 경제 A 가: 손질한 음식 재료는 사는 값과 직접 손질하는 값 가운데 싼 쪽
        Map<String, Double> pcost = pc.trueIntermediateCost ? RecipeSolver.purchaseCostsMin(sup, usable, scan.env, cfg, trueCostItems(prices, scan.result))
                : RecipeSolver.purchaseCosts(sup, usable, scan.env, cfg);
        for (Map.Entry<String, List<RecipeSolver.Recipe>> e : makers.entrySet()) {
            double best = -1;
            RecipeSolver.Recipe by = null;
            for (RecipeSolver.Recipe r : e.getValue()) {
                if (pc.flexDishPricing && isFlexRecipe(r)) {
                    continue;
                }
                double c = RecipeSolver.purchaseRequirement(r, e.getKey(), pcost, scan.env, cfg, null);
                // 3.88 경제 D: 값이 같으면 굽기(화로 · 훈연기 · 모닥불) 길을 고른다 — KC 양갈비 · 소 내장 · 고기 조각 구이가 냄비 길로 잡혀 굽기 상한을 피하던 것
                boolean tieBake = by != null && Math.abs(c - best) <= 1.0e-6 && BAKE_TYPES.contains(r.type) && !BAKE_TYPES.contains(by.type);
                if (c > 0 && (best < 0 || c < best - 1.0e-6 || tieBake)) {
                    best = c;
                    by = r;
                }
            }
            if (by != null) {
                List<RecipeSolver.Pick> picks = new ArrayList<>();
                RecipeSolver.purchaseRequirement(by, e.getKey(), pcost, scan.env, cfg, picks);
                res.put(e.getKey(), new BuyRoute(best, by.id, by.type, picks));
            }
        }
        return res;
    }

    /** 점검용(diag · 자체 점검): 지금 가격표로 본 buyRoutes. */
    public static Map<String, BuyRoute> buyRoutes(Loaded loaded) {
        return buyRoutes(loaded.scan, loaded.prices, PricingConfig.get(), loaded.raisedIntermediates);
    }

    /** 음식이 아닌 물건인가 (음식은 손요리 마진 · 수고비 · 매입가 하한이 따로 있다). */
    static boolean nonFood(Price p, RecipeSolver.Result res) {
        String id = itemId(p.stack);
        return !p.dynamicFood && !p.stack.isEdible() && (res == null || !res.processed.contains(id));
    }

    /**
     * 3.65.0: 재료를 모두 상점에서 사서 게임에 있는 조합법으로 만들 수 있는 물건(음식 제외)은 그 재료비보다 비싸게 사 주지 않는다.
     * 비싸게 사 주면 사서 만들어 팔기만 해도 돈이 불어난다. 음식은 매입가 하한(applyPurchaseFloor)이 따로 맡는다.
     */
    private static void applySellCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out, RecipeSolver.Result res) {
        if (scan == null || scan.env == null) {
            return;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        Map<String, BuyRoute> routes = buyRoutes(scan, out.prices, pc);
        List<String> capped = new ArrayList<>();
        for (Price p : out.prices.values()) {
            if (!isPlain(p.stack) || !p.sellableSomewhere || !nonFood(p, res)) {
                continue;
            }
            String id = itemId(p.stack);
            BuyRoute b = routes.get(id);
            if (b == null) {
                continue;
            }
            double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
            if (now <= b.cost() + 1.0) {
                continue;
            }
            p.sellUnit = b.cost();
            p.sellCapped = true;
            capped.add(String.format(Locale.ROOT, "%s %.1f→%.1f (%s)", id, now, b.cost(), b.recipe()));
        }
        if (!capped.isEmpty()) {
            out.notes.add("사서 만들면 더 싸서 매입가를 재료비로 내린 품목 " + capped.size() + "종: "
                    + String.join(", ", capped.subList(0, Math.min(40, capped.size()))));
            RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
        }
    }

    /** 3.94.7 점검용: 마지막으로 매입가를 내린 제작품 (아이템 ID → {원래 매입가, 내린 매입가}). */
    public static final Map<String, double[]> lastCraftCapForTest = new java.util.concurrent.ConcurrentHashMap<>();
    /** 3.94.7: 그 목록을 사람이 읽는 줄로 ("아이템 원래→지금 (조합법)", 많이 내린 순). /rtshop export 와 모드팩 시험이 파일로 쓴다. */
    public static final List<String> lastCraftCapLines = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * 값이 있는 모든 일반 아이템의 "그냥 팔 때 받는 값": NPC 가 사 주면 그 매입가(가장 잘 쳐 주는 값), 사 주지 않는 것(막대기 · 판자)은 상점가 × ratio.
     */
    static Map<String, Double> sellSupply(Map<String, Price> prices, double ratio) {
        Map<String, Double> m = new HashMap<>();
        for (Price p : prices.values()) {
            if (!isPlain(p.stack)) {
                continue;
            }
            double v = p.sellableSomewhere && p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
            if (v > 0) {
                m.merge(itemId(p.stack), v, Math::max);
            }
        }
        return m;
    }

    /**
     * 이 물건을 만드는 재료를 그냥 팔 때 받는 값의 합 (조합법 가운데 가장 작은 것, 1개당). 길이 없으면 조합법 원가 × ratio, 그것도 없으면 -1. by[0] = 근거.
     */
    private static double craftBest(Price p, String id, Map<String, List<RecipeSolver.Recipe>> makers, Map<String, Double> pcost, RecipeScan.Scan scan,
                                    RecipeSolver.Config cfg, RecipeSolver.Result res, double ratio, String[] by, Map<String, Price> prices) {
        double best = -1;
        List<RecipeSolver.Recipe> rs = makers.get(id);
        if (rs != null) {
            for (RecipeSolver.Recipe r : rs) {
                if (isFlexRecipe(r)) {
                    continue;
                }
                List<RecipeSolver.Pick> picks = p.anchor ? new ArrayList<>() : null;
                double c = RecipeSolver.purchaseRequirement(r, id, pcost, scan.env, cfg, picks);
                if (p.anchor && (c < 0.005 || mineralish(picks, prices))) {
                    continue;   // 3.94.8: 기준 광물은 광물끼리의 가공(광석 → 주괴 · 조각 → 주괴)으로는 내리지 않는다
                }
                if (c >= 0.005 && (best < 0 || c < best)) {
                    best = c;
                    by[0] = r.id;
                }
            }
        }
        if (best < 0) {
            if (p.anchor) {
                return -1;   // 기준 광물은 값을 모르는 재료의 추정으로 내리지 않는다 (고대 잔해 ← Pyrium)
            }
            Double c = res == null ? null : res.cost.get(id);
            if (c == null || c < 0.005 || p.basis.isEmpty() || p.purchaseBasis) {
                return -1;
            }
            best = c * ratio;
            by[0] = p.basis + " (값을 모르는 재료는 추정)";
        }
        return best;
    }

    /**
     * 재료 값의 합으로 매입가를 내릴 대상인가: 음식이 아니고, 꼬리표가 없고, NPC 가 사 주고, 운영자가 매입가를 직접 적지 않았고(fixedSell — 빈 양동이의 보증금 등),
     * **기준 광물이 아닌 것**(anchor: 구분이 mineral 이거나 광석에서 나오는 것 — 주괴 · 다이아 · 석탄. 광물 값은 다른 모든 값의 기준이라 가공 모드의 조합법으로 내리지 않는다),
     * 그리고 **매입가를 조합법에서 정한 것**. 상점 파일의 값의 절반에 사 주는 기본 재료(진사 · 거친 다이아 · 염료)는 대상이 아니다.
     */
    static boolean craftCapTarget(Price p, RecipeSolver.Result res) {
        // 3.94.8 (EC-1, 사용자 12-03 08:11 "이러한 문제가 다시는 발생하지 않도록 … 확실하게 점검해줘"): 상점 파일의 값의 절반에 사 주는 기본 재료(화살 · 폭죽 · 염료 · 분광 화살 …)도
        // 만들어 팔면 재료보다 더 받던 것이라 함께 내린다 (화살: 부싯돌 + 막대기 + 깃털 3.5 G → 화살 4 개 10 G 이던 것). 매입가를 직접 적은 것 · 음식은 그대로.
        // 기준 광물도 광물이 아닌 것으로 만드는 길이 있으면 그 재료 값까지 (숯: 음식을 화로에 태운 숯 덩이 8 개 0.8 G → 숯 8 G 이던 것) — craftBest 가 광물 재료의 길은 뺀다.
        // 3.94.15 (GP-2): 성능 값을 매긴 장비는 플레이어가 만들 수 없다 (조합법이 막혔거나 없음) — 팔 때 = 산 값의 20%, 재료 값과 견주지 않는다
        return isPlain(p.stack) && p.sellableSomewhere && !p.fixedSell && !p.perfPriced && nonFood(p, res);
    }

    /** 3.94.8: 고른 재료 가운데 광물(기준 광물 · 주괴 · 원석 · 보석 · 조각 · 가루 · 광석 · 광물 블록)이 있는가. */
    static boolean mineralish(List<RecipeSolver.Pick> picks, Map<String, Price> prices) {
        if (picks == null) return false;
        for (RecipeSolver.Pick k : picks) {
            Price q = prices == null ? null : prices.get(k.item);
            if (q != null && q.anchor) return true;
            Item it = findItem(k.item);
            if (it == null) continue;
            ItemStack st = new ItemStack(it);
            if (oreProduct(st) || st.is(ItemTags.create(new ResourceLocation("forge", "ores"))) || st.is(ItemTags.create(new ResourceLocation("forge", "storage_blocks")))) {
                return true;
            }
        }
        return false;
    }

    /** 점검용: 지금 가격표에서 아직 재료 값의 합보다 비싸게 사 주는 제작품 ("아이템 매입가>상한 (조합법)"). 비어 있어야 한다. */
    public static List<String> craftCapLeft(Loaded l) {
        return craftCapOver(l, false);
    }

    /** 대상에서 뺀 것(기준 광물 · 매입가를 직접 적은 것) 가운데, 재료 값의 합보다 비싸게 사 주는 것 — 운영자가 볼 목록 (export/craft_cap.txt 의 둘째 묶음). */
    public static List<String> craftCapExempt(Loaded l) {
        return craftCapOver(l, true);
    }

    private static List<String> craftCapOverInner(Loaded l, boolean exempt) {
        List<String> left = new ArrayList<>();
        PricingConfig pc = PricingConfig.get();
        if (l == null || l.scan == null || l.scan.env == null) {
            return left;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        double mul = 1.0 + Math.max(0, pc.craftMargin);
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(l.scan, Set.of());
        RecipeSolver.setRefunds(refunds(l.prices, pc));
        Map<String, Double> pcost = RecipeSolver.purchaseCosts(sellSupply(l.prices, ratio), inGameRecipes(l.scan), l.scan.env, cfg);
        for (Price p : l.prices.values()) {
            boolean target = craftCapTarget(p, l.solved);
            if (exempt ? target || !isPlain(p.stack) || !p.sellableSomewhere || !nonFood(p, l.solved) : !target) {
                continue;
            }
            String id = itemId(p.stack);
            String[] by = {null};
            double best = craftBest(p, id, makers, pcost, l.scan, cfg, l.solved, ratio, by, l.prices);
            double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
            if (best >= 0 && now > best * mul + 0.02) {
                left.add(exempt ? String.format(Locale.ROOT, "%s 매입가 %.1f · 재료 값의 합 %.1f (%s) — %s", id, now, best * mul, by[0],
                                p.anchor ? "기준 광물" : p.fixedSell ? "매입가를 직접 적음" : p.perfPriced ? "만들 수 없는 장비 (성능 값, 조합법은 게임에서 막힘)" : "음식")
                        : String.format(Locale.ROOT, "%s %.2f>%.2f (%s)", id, now, best * mul, by[0]));
            }
        }
        java.util.Collections.sort(left);
        return left;
    }

    /**
     * 3.94.7 (CP-1, 사용자 12-02 23:06 "철 주괴 하나 … 75gold이지만, 철 곡괭이를 제작하여 팔았을 때에는 452gold … 이윤이 두배 이상 남는 문제 … 이런 종류의 모든 문제를 해결해줘"
     * → 「재료 값과 같게」 · 「음식은 그대로」): 음식이 아닌 물건은, 게임에 있는 어느 조합법으로 만들든 **그 재료를 그냥 팔 때 받는 값의 합**보다 비싸게 사 주지 않는다.
     * 지금까지는 완제품(장비 · 도구 · 잡화)을 "재료를 상점에서 사는 값"만큼 사 줬다(사서 만들어 팔면 본전). 재료는 그냥 팔면 그 절반이라, 캐거나 주운 재료로 만들어 팔면 두 배가 됐다.
     * - 재료의 값: NPC 가 사 주는 것은 그 매입가, 사 주지 않는 것은 상점가 × sellRatio, 값이 없는 중간 재료는 그 재료의 합. 돌려받는 그릇은 뺀다.
     * - 값을 모르는 재료가 섞여 길이 없는 물건은, 매입가를 조합법 원가에서 정한 것이면 그 원가(추정 포함) × sellRatio.
     * - 운영자가 매입가를 직접 적은 것(fixedSell) · 기준 광물(anchor) · 음식 · 꼬리표가 붙은 물건은 건드리지 않는다 (craftCapTarget). 올리는 일은 없다. 상점 판매가도 그대로.
     * - 만든 것이 다시 재료가 되는 사슬(다이아 곡괭이 → 네더라이트 곡괭이)을 위해 값이 멈출 때까지 되풀이하되, 한 물건을 세 번 넘게 내리지 않는다
     *   (재료가 되돌아 늘어나는 고리에서 값이 0 으로 내려가지 않게).
     */
    /**
     * 3.94.8 (EC-1): 재료를 그냥 팔 때의 값으로 맞추는 셈(CP-1 · GA-5)은 「보통 재료 기준」(CK-5, 요리 값을 정할 때만)을 끄고 가장 싼 재료로 한다 —
     * 보통 재료(닭고기)로 셈하면 더 싼 재료(Farm & Charm 의 닭고기 부위)로 만든 날 미트볼 · 케이크가 재료보다 비싸게 팔렸다 (경제 점검 C).
     */
    private static <T> T cheapest(java.util.function.Supplier<T> body) {
        Object[] typical = RecipeSolver.typicalForTest();
        try {
            RecipeSolver.setTypical(null, Set.of());
            return body.get();
        } finally {
            RecipeSolver.restoreTypicalForTest(typical);
        }
    }

    private static void applyCraftCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out, RecipeSolver.Result res) {
        applyCraftCap(scan, pc, out, res, null);
    }

    /**
     * only != null = 마지막 맞춤 (4.9.9): 앞에서 이미 내린 품목(only)만 다시 본다 — 기록을 지우지 않고 더한다.
     * 재료 값은 제작품을 내린 뒤의 단계 (나눈 재료 · 성능 값 · 만들면 싼 품목의 상점가 내리기 …) 에서도 내려갈 수 있어, 맨 끝의 값으로 한 번 더 맞춘다.
     */
    private static void applyCraftCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out, RecipeSolver.Result res, Set<String> only) {
        cheapest(() -> {
            applyCraftCapInner(scan, pc, out, res, only);
            return null;
        });
    }

    private static void applyInstantSellCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        applyInstantSellCap(scan, pc, out, false);
    }

    /** again = 한 번 더 (나눈 재료의 값을 내린 뒤): 앞의 기록을 지우지 않고 더한다. */
    private static void applyInstantSellCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out, boolean again) {
        cheapest(() -> {
            applyInstantSellCapInner(scan, pc, out, again);
            return null;
        });
    }

    private static List<String> craftCapOver(Loaded l, boolean exempt) {
        return cheapest(() -> craftCapOverInner(l, exempt));
    }

    private static void applyCraftCapInner(RecipeScan.Scan scan, PricingConfig pc, Loaded out, RecipeSolver.Result res, Set<String> only) {
        if (only == null) {
            lastCraftCapForTest.clear();
            lastCraftCapLines.clear();
        }
        if (scan == null || scan.env == null || !pc.craftCap) {
            return;
        }
        double slack = only == null ? 0.01 : 0.02;   // 마지막 맞춤은 점검 (craftCapLeft) 과 같은 여유 — 이미 맞는 값은 한 푼도 건드리지 않는다
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        double mul = 1.0 + Math.max(0, pc.craftMargin);
        RecipeSolver.Config cfg = new RecipeSolver.Config();   // 마진 · 수고비 · 추가 원가 없이: 재료 값의 합만
        List<RecipeSolver.Recipe> usable = inGameRecipes(scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(scan, Set.of());
        Map<String, double[]> changed = new LinkedHashMap<>();
        Map<String, String> why = new HashMap<>();
        Map<String, Integer> times = new HashMap<>();
        // 4.9.9: 재료가 내려가면 그 재료로 만든 것은 다음 바퀴에 한 번 더 내려가야 한다 — 재료가 세 번 내려가는 사슬 (Starcatcher 5.0 의 낚싯대 → 꾸민 낚싯대,
        // 대장간 조합법) 에서는 만든 것이 네 번 내려가야 하는데 「한 품목 세 번」 에 걸려 재료보다 4.17 G 비싸게 남았다 → 바퀴 14 · 한 품목 6번.
        for (int pass = 0; pass < 14; pass++) {
            Map<String, Double> sell = sellSupply(out.prices, ratio);
            RecipeSolver.setRefunds(refunds(out.prices, pc));
            Map<String, Double> pcost = RecipeSolver.purchaseCosts(sell, usable, scan.env, cfg);
            int n = 0;
            for (Price p : out.prices.values()) {
                if (!craftCapTarget(p, res)) {
                    continue;
                }
                String id = itemId(p.stack);
                if (only != null && !only.contains(id)) {
                    continue;
                }
                if (times.getOrDefault(id, 0) >= 6) {
                    continue;
                }
                double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
                String[] by0 = {null};
                double best = craftBest(p, id, makers, pcost, scan, cfg, res, ratio, by0, out.prices);
                if (best < 0) {
                    continue;
                }
                String by = by0[0];
                double cap = best * mul;
                if (now <= cap + slack) {
                    continue;
                }
                if (p.sellBeforeCraftCap < 0) {
                    p.sellBeforeCraftCap = now;
                }
                p.sellUnit = cap;
                double[] old = changed.get(id);
                changed.put(id, new double[]{old == null ? now : old[0], cap});
                why.put(id, by);
                times.merge(id, 1, Integer::sum);
                n++;
            }
            if (n == 0) {
                break;
            }
        }
        if (changed.isEmpty()) {
            return;
        }
        if (only != null) {
            // 처음에 내리기 전의 값은 앞의 기록 것을 그대로 둔다
            for (Map.Entry<String, double[]> e : changed.entrySet()) {
                double[] first = lastCraftCapForTest.get(e.getKey());
                if (first != null) e.setValue(new double[]{first[0], e.getValue()[1]});
            }
        }
        lastCraftCapForTest.putAll(changed);
        List<Map.Entry<String, double[]>> rows = new ArrayList<>(changed.entrySet());
        rows.sort((a, b) -> Double.compare(b.getValue()[0] - b.getValue()[1], a.getValue()[0] - a.getValue()[1]));
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, double[]> e : rows) {
            lines.add(String.format(Locale.ROOT, "%s %.1f→%.1f (%s)", e.getKey(), e.getValue()[0], e.getValue()[1], why.get(e.getKey())));
        }
        if (only != null) {
            lastCraftCapLines.removeIf(ln -> changed.containsKey(ln.substring(0, Math.max(0, ln.indexOf(' ')))));
        }
        lastCraftCapLines.addAll(lines);
        out.notes.add((only != null ? "(마지막 맞춤) " : "") + "만들어 팔면 재료를 그냥 팔 때보다 많이 받던 제작품 " + lines.size() + "종의 매입가를 재료 값의 합"
                + (pc.craftMargin > 0 ? "(+" + Math.round(pc.craftMargin * 100) + "%)" : "") + "으로 내렸습니다: "
                + String.join(", ", lines.subList(0, Math.min(40, lines.size()))));
        RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
    }

    /**
     * 3.94.7 (CK-5): 상점이 원재료로 파는 것 (농산물 · 고기 · 생선 · 달걀 …, 요리 · 음료 구분이 아닌 것). 「보통 재료 기준」은 재료 칸에 이런 후보가 있을 때만
     * 그 가운데서 고른다 — 상점이 파는 반죽 같은 손질 재료(값을 올려 화로 길을 막는 것)는 건드리지 않는다.
     */
    static Set<String> rawSupply(Map<String, Price> prices) {
        Set<String> s = new HashSet<>();
        for (Price p : prices.values()) {
            if (p.buyableSomewhere && p.rawStock && isPlain(p.stack) && p.price > 0) s.add(itemId(p.stack));
        }
        return s;
    }

    /** 점검용 (3.94.7 CK-5): 이 음식을 만드는 조리법마다 재료를 사서 마련하는 값과 고른 재료 ("조합법 [종류] 값 : 재료×수"). */
    public static List<String> floorDebug(Loaded l, String id) {
        List<String> out = new ArrayList<>();
        if (l == null || l.scan == null || l.scan.env == null) return out;
        PricingConfig pc = PricingConfig.get();
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        Set<RecipeSolver.Recipe> storage = storageRecipes(l.scan);
        List<RecipeSolver.Recipe> usable = inGameRecipes(l.scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(l.scan, storage);
        RecipeSolver.setRefunds(refunds(l.prices, pc));
        Map<String, Double> sup = supply(l.prices);
        Map<String, Double> pcost = pc.trueIntermediateCost ? RecipeSolver.purchaseCostsMin(sup, usable, l.scan.env, cfg, trueCostItems(l))
                : RecipeSolver.purchaseCosts(sup, usable, l.scan.env, cfg);
        for (RecipeSolver.Recipe r : makers.getOrDefault(id, List.of())) {
            List<RecipeSolver.Pick> picks = new ArrayList<>();
            double c = RecipeSolver.purchaseRequirement(r, id, pcost, l.scan.env, cfg, picks);
            StringBuilder sb = new StringBuilder(r.id + " [" + r.type + "] " + String.format(Locale.ROOT, "%.2f", c) + " :");
            for (RecipeSolver.Pick pk : picks) sb.append(' ').append(pk.item).append('x').append(pk.count);
            for (RecipeSolver.Ing ing : r.ingredients) sb.append(" | ").append(String.join("/", ing.alts));
            out.add(sb.toString());
        }
        Object[] t = RecipeSolver.typicalForTest();
        out.add("typical " + (t[0] != null) + " raw-buyable " + ((Set<?>) t[1]).size() + " beef " + ((Set<?>) t[1]).contains("minecraft:beef"));
        return out;
    }

    /** 3.94.7 (CK-5): 결과물이 음식인가 (가격표의 음식 · 먹을 수 있는 아이템). RecipeSolver 의 「보통 재료 기준」이 음식 조합법에만 걸리게. */
    static java.util.function.Predicate<String> foodOutput(Map<String, Price> prices) {
        return id -> {
            Price p = prices.get(id);
            if (p != null) {
                return p.dynamicFood || p.stack.isEdible();
            }
            ResourceLocation rl = ResourceLocation.tryParse(id);
            Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
            return it != null && it != Items.AIR && it.isEdible();
        };
    }

    /** 3.94.7 (GA-5) 점검용: 조합대 음식의 매입가를 내린 것 (아이템 ID → {원래 매입가, 내린 매입가}) · export/food_cap.txt 의 줄. */
    public static final Map<String, double[]> lastInstantCapForTest = new java.util.concurrent.ConcurrentHashMap<>();
    public static final List<String> lastInstantCapLines = new java.util.concurrent.CopyOnWriteArrayList<>();

    /**
     * 3.94.7 (GA-5, 사용자 12-03 02:03 "황금사과와 같은 음식들도 재료비와 판매가의 밸런스를 조정해줘" → 고른 것 「조합대로 만드는 음식 전부」):
     * 조합대(작업대, 누구나 쓰는 조합법 — 요리사 조합법은 빼고)로 만들 수 있는 음식은 그 재료를 그냥 팔 때 받는 값의 합까지만 사 준다 (CP-1 과 같은 셈을 음식에도).
     * 예) 금 주괴 8 + 사과 → 황금 사과: 2,450 → 약 1,225 G. 냄비 · 프라이팬 · 통 · 셰이커 같은 조리 도구로만 만드는 요리는 그대로.
     * 상점 · 식당 판매가도 새 매입가의 foodBuyMultiplier 배까지 내린다. 손요리가 아니므로(instant) 요리사 판매 보너스 · 식당 덧값은 붙지 않는다.
     * 매입가를 직접 적은 것(fixedSell)은 그대로, 올리는 일은 없다. pricing.json 의 instantSellCap false = 끄기.
     */
    private static void applyInstantSellCapInner(RecipeScan.Scan scan, PricingConfig pc, Loaded out, boolean again) {
        if (!again) {
            lastInstantCapForTest.clear();
            lastInstantCapLines.clear();
        }
        if (scan == null || scan.env == null || !pc.instantSellCap) {
            return;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        RecipeSolver.Config cfg = new RecipeSolver.Config();   // 마진 · 수고비 없이: 재료 값의 합만
        List<RecipeSolver.Recipe> usable = inGameRecipes(scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(scan, Set.of());
        // 깔때기로 넣는 화로 · 훈연기 · 용광로의 재료(반죽 · 날 미트볼 …)는 판매가를 그 화로에서 나오는 것의 매입가 아래로 내리지 않는다
        // — 그 값은 "사서 구워 팔기" 길을 막으려고 매겨 둔 것이라 (빵 · 미트볼 구이). 화로 조합법: 재료 한 칸 → 결과물.
        List<RecipeSolver.Recipe> hopper = new ArrayList<>();
        for (RecipeSolver.Recipe r : usable) {
            if (r.type != null && HOPPER_TYPES.contains(r.type) && r.ingredients.size() == 1) hopper.add(r);
        }
        Map<String, double[]> changed = new LinkedHashMap<>();
        Map<String, String> why = new HashMap<>();
        Map<String, Integer> times = new HashMap<>();
        for (int pass = 0; pass < 6; pass++) {
            Map<String, Double> sell = sellSupply(out.prices, ratio);
            RecipeSolver.setRefunds(refunds(out.prices, pc));
            Map<String, Double> pcost = RecipeSolver.purchaseCosts(sell, usable, scan.env, cfg);
            Map<String, Double> furnaceFloor = new HashMap<>();
            for (RecipeSolver.Recipe r : hopper) {
                double outVal = 0;
                for (RecipeSolver.Out o : r.outputs) outVal += sell.getOrDefault(o.item, 0.0) * o.count;
                RecipeSolver.Ing ing = r.ingredients.get(0);
                double per = outVal / Math.max(1e-9, ing.count);
                if (per <= 0) continue;
                for (String alt : ing.alts) {
                    Collection<String> items = alt.startsWith("#") ? scan.env.tagItems(alt.substring(1)) : List.of(alt);
                    for (String it : items) furnaceFloor.merge(it, per, Math::max);
                }
            }
            int n = 0;
            for (Price p : out.prices.values()) {
                if (!isPlain(p.stack) || !p.sellableSomewhere || p.fixedSell || !(p.dynamicFood || p.stack.isEdible())) {
                    continue;
                }
                String id = itemId(p.stack);
                List<RecipeSolver.Recipe> rs = makers.get(id);
                if (rs == null || times.getOrDefault(id, 0) >= 3) {
                    continue;
                }
                double best = -1;
                String by = null;
                for (RecipeSolver.Recipe r : rs) {
                    // 누구나 쓰는 조합대 조합법만 (요리사 조합법 rtshop:job_shapeless 는 요리사의 일이라 빼다 — 요리사 물약 등)
                    if (r == null || r.type == null || !r.type.startsWith("minecraft:crafting")) {
                        continue;
                    }
                    double v = RecipeSolver.purchaseRequirement(r, id, pcost, scan.env, cfg, null);
                    if (v > 0.005 && (best < 0 || v < best)) {
                        best = v;
                        by = r.id;
                    }
                }
                if (best <= 0) {
                    continue;
                }
                double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
                if (now <= best + 0.01) {
                    continue;
                }
                p.sellUnit = best;
                p.instant = true;
                p.handMade = false;
                p.cookable = false;
                if (!p.explicitPrice && !out.raisedIntermediates.contains(id)) {
                    int b = buyPrice(best, Math.max(pc.foodBuyMultiplier, 1.0 / ratio));
                    Double ff = furnaceFloor.get(id);
                    if (ff != null) b = Math.max(b, (int) Math.ceil(ff - 1.0e-9) + 1);   // 화로에서 나오는 것보다 싸게 사서 굽지 못하게
                    if (b < p.price) {
                        p.price = b;
                    }
                }
                double[] old = changed.get(id);
                changed.put(id, new double[]{old == null ? now : old[0], best});
                why.put(id, by);
                times.merge(id, 1, Integer::sum);
                n++;
            }
            if (n == 0) {
                break;
            }
        }
        if (changed.isEmpty()) {
            return;
        }
        for (Map.Entry<String, double[]> e : changed.entrySet()) {
            double[] before = lastInstantCapForTest.get(e.getKey());
            lastInstantCapForTest.put(e.getKey(), before == null ? e.getValue() : new double[]{before[0], e.getValue()[1]});   // 처음 값은 그대로
        }
        List<Map.Entry<String, double[]>> rows = new ArrayList<>(changed.entrySet());
        rows.sort((a, b) -> Double.compare(b.getValue()[0] - b.getValue()[1], a.getValue()[0] - a.getValue()[1]));
        if (again) {
            lastInstantCapLines.removeIf(line -> changed.containsKey(line.substring(0, Math.max(0, line.indexOf(' ')))));
        }
        for (Map.Entry<String, double[]> e : rows) {
            double[] v = lastInstantCapForTest.get(e.getKey());
            lastInstantCapLines.add(String.format(Locale.ROOT, "%s %.1f→%.1f (%s)", e.getKey(), v[0], v[1], why.get(e.getKey())));
        }
        out.notes.add("조합대로 만드는 음식 " + lastInstantCapLines.size() + "종의 매입가를 재료를 그냥 팔 때의 값으로 내렸습니다: "
                + String.join(", ", lastInstantCapLines.subList(0, Math.min(40, lastInstantCapLines.size()))));
        RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
    }

    // ------------------------------------------------------------------ 3.94.13 (CK-7)

    /** 3.94.13 (CK-7) 점검용: 요리사 본전 값을 준 음식 (아이템 ID → {재료를 그냥 판 값(매입가), 요리사 본전 값}). */
    public static final Map<String, double[]> lastCookEvenForTest = new java.util.concurrent.ConcurrentHashMap<>();
    /** 금 · 철 같은 광물로 만드는 조합법만 있어 요리사 본전을 주지 않은 조합대 음식 (사용자 「황금 사과 · 당근 · 샐러드는 그대로」). */
    public static final Set<String> lastCookEvenMineral = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** 잔치 한 접시로 값을 정한 것: 접시 → {블록 매입가(돌려받는 것을 뺀), 접시 수, 그릇을 되판 값, 새 매입가, 요리사 본전 값, 돌려받는 것을 사는 값, 그릇을 사는 값}. */
    public static final Map<String, double[]> lastFeastForTest = new java.util.concurrent.ConcurrentHashMap<>();
    /** 접시 → 그 잔치 블록. */
    public static final Map<String, String> lastFeastBlock = new java.util.concurrent.ConcurrentHashMap<>();
    public static final List<String> lastFeastLines = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** 같은 값 · 실패 요리로 값을 정한 것: 아이템 → 매입가. */
    public static final Map<String, Double> lastSameAsForTest = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 금 — 이것으로 만드는 음식은 요리사 본전에서 뺀다 (사용자 12-04 11:3x 「금으로 만드는 황금 사과 · 당근 · 샐러드는 그대로」).
     * 철 · 보석까지 넣으면 빈 양동이(철) → 우유 양동이 → 우유 꼬리표로 번져 파이 껍질 · 셰퍼드 파이까지 빠졌다 (그릇은 돌려받는다).
     */
    static final String[] MINERAL_TAGS = {"forge:ingots/gold", "forge:nuggets/gold", "forge:storage_blocks/gold", "forge:raw_materials/gold", "forge:ores/gold"};
    static final String[] MINERAL_ITEMS = {"minecraft:gold_ingot", "minecraft:gold_nugget", "minecraft:gold_block", "minecraft:raw_gold"};

    /**
     * 3.94.13 (CK-7 ② 「제값으로」): 조합법이 없어 자리값(300 G, 식당 165 G)이 남던 음식 — 애벌레는 상추와 같은 값(priceSameAs),
     * 요리에 실패하면 나오는 다크 요리 · 수상한 볶음은 1 G (failedDishes). 조합법 값 셈 전에 정해, 그것으로 만드는 요리(애벌레 튀김 등)의 원가도 따라온다.
     * 운영자가 상점 파일에 값을 적은 것은 그대로.
     */
    private static void applySameAsAndFailed(Map<String, Price> prices, PricingConfig pc) {
        lastSameAsForTest.clear();
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        for (Map.Entry<String, String> e : pc.priceSameAs.entrySet()) {
            Price p = prices.get(e.getKey());
            Price q = prices.get(e.getValue());
            if (p == null || q == null || p == q || p.explicitPrice || p.fixedSell) {
                continue;
            }
            double qs = q.sellUnit >= 0 ? q.sellUnit : q.price * ratio;
            if (qs <= 0) {
                continue;
            }
            p.sellUnit = qs;
            p.price = Math.max(1, q.price);
            fixedFood(p, "같은 값: " + e.getValue());
            lastSameAsForTest.put(e.getKey(), qs);
        }
        for (String id : pc.failedDishes) {
            Price p = prices.get(id);
            if (p == null || p.explicitPrice || p.fixedSell) {
                continue;
            }
            p.sellUnit = 1;
            p.price = 2;
            fixedFood(p, "요리에 실패하면 나오는 것");
            lastSameAsForTest.put(id, 1.0);
        }
    }

    private static void fixedFood(Price p, String basis) {
        p.fixedSell = true;
        p.dynamicFood = false;
        p.instant = true;   // 손요리가 아니다: 요리사 보너스 · 식당 덧값 없음
        p.handMade = false;
        p.cookable = false;
        p.basis = basis;
    }

    private static void applyCookEven(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        cheapest(() -> {
            applyCookEvenInner(scan, pc, out);
            return null;
        });
    }

    /**
     * 3.94.13 (CK-7, 사용자 12-04 11:17 "요리사가 아직도 적자가 나는 것 같은데" · 11:41 "재료를 모두 상인에게서 구매해서 판매할 때 기준으로 이익이 나는 것이 맞아?"
     * → 고른 것 ① 「요리사만 본전」): GA-5 로 '재료를 그냥 팔 때의 값'까지 내린 조합대 음식(케이크 −51% · 샌드위치 · 햄버거 · 꼬치 등 34가지)을
     * 요리사가 식당에 팔면 재료를 모두 상인에게서 산 값(가장 싼 조합대 조합법, 돌려받는 그릇은 되판 값을 뺌)만큼 받는다 — 손해도 이익도 없음.
     * 다른 길(냄비 · 화로)이 더 싸면 그 값까지만 (싼 길로 만들어 본전 값에 팔아 남지 않게). 금 · 철 같은 광물로만 만드는 음식은 그대로.
     * 식당의 그 품목 판매가는 이 값 + 1 G 이상 (사서 되팔아 남지 않게). 식품 상인 · 다른 사람에게 파는 값은 그대로.
     */
    private static void applyCookEvenInner(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        lastCookEvenForTest.clear();
        lastCookEvenMineral.clear();
        for (Price p : out.prices.values()) {
            p.cookEven = -1;
        }
        if (scan == null || scan.env == null || !pc.cookEvenCrafting) {
            return;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        RecipeSolver.Config cfg = new RecipeSolver.Config();   // 마진 · 수고비 없이: 재료를 사는 값만
        List<RecipeSolver.Recipe> usable = inGameRecipes(scan);
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(scan, Set.of());
        RecipeSolver.setRefunds(refunds(out.prices, pc));
        // 실제로 상인에게서 살 수 있는 것만: 요리 · 음료 칸의 음식은 식당이 만들면 식품 상인이 팔지 않는다 (Restaurant.install) — 그런 재료(익힌 베이컨 ·
        // 달걀 프라이 · 생선 조각 …)는 산 재료로 직접 만드는 값으로 (경제 점검의 '사서 만들어 팔기'와 같은 셈)
        Map<String, Double> pcost = RecipeSolver.purchaseCostsMin(realSupply(out.prices), usable, scan.env, cfg, trueCostItems(out));
        Set<String> mineral = mineralItems(scan, usable);
        for (Price p : out.prices.values()) {
            if (!p.instant || !isPlain(p.stack) || !p.sellableSomewhere || p.fixedSell || !(p.dynamicFood || p.stack.isEdible())) {
                continue;
            }
            String id = itemId(p.stack);
            List<RecipeSolver.Recipe> rs = makers.get(id);
            if (rs == null) {
                continue;
            }
            double craft = -1;
            double any = -1;
            boolean mineralSeen = false;
            for (RecipeSolver.Recipe r : rs) {
                if (r == null || r.type == null || (pc.flexDishPricing && isFlexRecipe(r))) {
                    continue;
                }
                double v = RecipeSolver.purchaseRequirement(r, id, pcost, scan.env, cfg, null);
                if (v <= 0.005) {
                    continue;
                }
                if (any < 0 || v < any) {
                    any = v;
                }
                if (!r.type.startsWith("minecraft:crafting")) {
                    continue;
                }
                if (needsMineral(r, scan.env, mineral)) {
                    mineralSeen = true;
                    continue;
                }
                if (craft < 0 || v < craft) {
                    craft = v;
                }
            }
            if (craft <= 0) {
                if (mineralSeen) {
                    lastCookEvenMineral.add(id);
                }
                continue;
            }
            double even = Math.min(craft, any);   // 냄비 · 화로처럼 더 싼 길이 있으면 그 값까지
            double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
            if (p.explicitPrice && p.buyableSomewhere && p.price <= even) {
                even = p.price - 1;   // 운영자가 적은 사는 값보다 비싸게 사 주지 않는다 (사서 되팔기)
            }
            if (even <= now + 0.01) {
                continue;
            }
            p.cookEven = even;
            if (!p.explicitPrice) {
                p.price = Math.max(p.price, (int) Math.ceil(even - 1.0e-9) + 1);   // 식당에서 사서 식당에 되팔아 남지 않게
            }
            lastCookEvenForTest.put(id, new double[]{now, even});
        }
        if (!lastCookEvenForTest.isEmpty()) {
            out.notes.add("조합대로 만드는 음식 " + lastCookEvenForTest.size() + "종은 요리사가 식당에 팔면 재료를 상인에게서 산 값만큼 받습니다 (본전, pricing.json 의 cookEvenCrafting)"
                    + (lastCookEvenMineral.isEmpty() ? "" : " — 광물로 만드는 " + lastCookEvenMineral.size() + "종은 그대로: " + String.join(", ", new java.util.TreeSet<>(lastCookEvenMineral))));
            RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
        }
    }

    /** 금 + 그것으로만 채워지는 재료 칸이 있는 조합대 조합법의 결과물 (금 주괴 → 황금 사과 → 황금 샐러드, 4 단계까지). */
    private static Set<String> mineralItems(RecipeScan.Scan scan, List<RecipeSolver.Recipe> usable) {
        Set<String> m = new HashSet<>(List.of(MINERAL_ITEMS));
        for (String t : MINERAL_TAGS) {
            try {
                m.addAll(scan.env.tagItems(t));
            } catch (Throwable ignored) {
            }
        }
        for (int pass = 0; pass < 4; pass++) {
            boolean grew = false;
            for (RecipeSolver.Recipe r : usable) {
                if (r == null || r.type == null || !r.type.startsWith("minecraft:crafting") || r.outputs.isEmpty() || !needsMineral(r, scan.env, m)) {
                    continue;
                }
                for (RecipeSolver.Out o : r.outputs) {
                    grew |= m.add(o.item);
                }
            }
            if (!grew) {
                break;
            }
        }
        return m;
    }

    /** 이 조합법에 광물로만 채워지는 재료 칸이 있는가. */
    private static boolean needsMineral(RecipeSolver.Recipe r, RecipeSolver.Env env, Set<String> mineral) {
        for (RecipeSolver.Ing ing : r.ingredients) {
            if (ing == null || ing.alts == null || ing.alts.isEmpty()) {
                continue;
            }
            boolean all = true;
            for (String alt : ing.alts) {
                Collection<String> items = alt.startsWith("#") ? env.tagItems(alt.substring(1)) : List.of(alt);
                if (items == null || items.isEmpty()) {
                    all = false;
                    break;
                }
                for (String it : items) {
                    if (!mineral.contains(it)) {
                        all = false;
                        break;
                    }
                }
                if (!all) {
                    break;
                }
            }
            if (all) {
                return true;
            }
        }
        return false;
    }

    /** 잔치 블록 하나: 블록 아이템 · 한 접시 · 접시 수 · 접시마다 드는 그릇(없으면 null) · 다 떠 내면 돌려받는 것(가마솥 · 뼈 등). */
    public record Feast(String block, String serving, int servings, String container, List<String> leftovers) {
    }

    /** 지금 게임의 잔치 블록 (Farmer's Delight 의 FeastBlock 을 저절로 + pricing.json 의 feastServings). */
    public static List<Feast> feasts(PricingConfig pc) {
        Map<String, Feast> m = new LinkedHashMap<>();
        for (net.minecraft.world.level.block.Block b : ForgeRegistries.BLOCKS) {
            Feast f = fdFeast(b);
            if (f != null) {
                m.putIfAbsent(f.block(), f);
            }
        }
        for (Map.Entry<String, String> e : pc.feastServings.entrySet()) {
            try {
                // "접시*수 +그릇 -돌려받는것 -돌려받는것" (띄어 쓰기로 나눔)
                String[] tok = e.getValue().trim().replace("+", " +").split("\\s+");
                String head = tok[0];
                String container = null;
                List<String> left = new ArrayList<>();
                for (int i = 1; i < tok.length; i++) {
                    String t = tok[i].trim();
                    if (t.startsWith("+") && t.length() > 1 && findItem(t.substring(1)) != null) container = t.substring(1);
                    else if (t.startsWith("-") && t.length() > 1 && findItem(t.substring(1)) != null) left.add(t.substring(1));
                }
                int star = head.indexOf('*');
                String serving = (star > 0 ? head.substring(0, star) : head).trim();
                int n = star > 0 ? Integer.parseInt(head.substring(star + 1).trim()) : 1;
                if (n > 0 && findItem(e.getKey()) != null && findItem(serving) != null) {
                    m.put(e.getKey().trim(), new Feast(e.getKey().trim(), serving, n, container, List.copyOf(left)));
                }
            } catch (Exception ex) {
                RtShop.LOGGER.warn("[rtshop] pricing.json 의 feastServings '{}' 를 읽지 못했습니다: {}", e.getKey(), ex.toString());
            }
        }
        return new ArrayList<>(m.values());
    }

    /** Farmer's Delight 의 잔치 블록이면 그 접시 · 접시 수 (반사: FeastBlock.getServingItem(BlockState) · getMaxServings()). */
    private static Feast fdFeast(net.minecraft.world.level.block.Block b) {
        try {
            boolean fd = false;
            for (Class<?> k = b.getClass(); k != null; k = k.getSuperclass()) {
                if (k.getName().equals("vectorwing.farmersdelight.common.block.FeastBlock")) {
                    fd = true;
                    break;
                }
            }
            if (!fd) {
                return null;
            }
            java.lang.reflect.Method serving = b.getClass().getMethod("getServingItem", net.minecraft.world.level.block.state.BlockState.class);
            java.lang.reflect.Method max = b.getClass().getMethod("getMaxServings");
            ItemStack s = (ItemStack) serving.invoke(b, b.defaultBlockState());
            int n = ((Number) max.invoke(b)).intValue();
            Item blockItem = b.asItem();
            if (s == null || s.isEmpty() || n <= 0 || blockItem == null || blockItem == Items.AIR) {
                return null;
            }
            ItemStack rem = s.getCraftingRemainingItem();
            return new Feast(itemId(new ItemStack(blockItem)), itemId(s), n, rem.isEmpty() ? null : itemId(rem), List.of());
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 3.94.13 (CK-7 ② 「제값으로」): 잔치 블록에서 그릇으로 떠 내는 한 접시(통닭 · 꿀 바른 햄 · 셰퍼드 파이 · 속 채운 호박 · 반짝이 샐러드 · B&C 퐁뒤)는
     * 조합법이 없어 자리값(식당 165 G)이 남아, 블록 하나를 4접시로 떠서 660 G 에 팔 수 있었다 → 한 접시 = 블록 매입가 ÷ 접시 수 + 그릇을 되판 값.
     * 블록에 요리사 본전 값이 있으면 한 접시에도 (그 값 ÷ 접시 수 + 그릇을 사는 값). 손요리가 아니다 (요리사 보너스 · 식당 덧값 없음 — 블록째 팔면 받는다).
     * 접시에 조합법이 있으면(김밥 모둠의 김밥처럼) 그대로.
     */
    private static void applyFeastServings(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        lastFeastForTest.clear();
        lastFeastBlock.clear();
        lastFeastLines.clear();
        if (!pc.feastServingPricing) {
            return;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        Map<String, Double> sellV = sellSupply(out.prices, ratio);
        Map<String, Double> buy = realSupply(out.prices);
        Set<String> craftable = new HashSet<>();
        Map<String, Double> pcost = new HashMap<>(buy);
        if (scan != null) {
            for (RecipeSolver.Recipe r : scan.recipes) {
                for (RecipeSolver.Out o : r.outputs) {
                    craftable.add(o.item);
                }
            }
            if (scan.env != null) {
                RecipeSolver.setRefunds(refunds(out.prices, pc));
                pcost = RecipeSolver.purchaseCosts(buy, inGameRecipes(scan), scan.env, new RecipeSolver.Config());
            }
        }
        for (Feast f : feasts(pc)) {
            Price bp = out.prices.get(f.block());
            Price sp = out.prices.get(f.serving());
            if (bp == null || sp == null || bp == sp || sp.explicitPrice || sp.fixedSell || craftable.contains(f.serving())) {
                continue;
            }
            // 다 떠 내면 돌려받는 것 (퐁뒤의 가마솥 · 뼈): 블록 값에서 뺀다 — 빼지 않으면 가마솥 값을 접시로 받고 가마솥도 남아 다시 쓴다.
            // 블록 값에 든 그것의 값은 사는 값(+ 손요리 마진) 또는 그냥 팔 때의 값 — 큰 쪽을 뺀다 (접시를 모아 팔아 블록보다 남지 않게)
            double left = 0, leftBuy = 0;
            for (String lo : f.leftovers()) {
                double b = pcost.getOrDefault(lo, 0.0);
                leftBuy += b;
                left += Math.max(sellV.getOrDefault(lo, 0.0), b * (1.0 + pc.handCookedMargin));
            }
            double blockSell = Math.max(0, (bp.sellUnit >= 0 ? bp.sellUnit : bp.price * ratio) - left);
            double bowlSell = f.container() == null ? 0 : sellV.getOrDefault(f.container(), 0.0);
            double bowlBuy = f.container() == null ? 0 : buy.getOrDefault(f.container(), pcost.getOrDefault(f.container(), bowlSell));
            double unit = blockSell / f.servings() + bowlSell;
            if (unit <= 0) {
                unit = 0.01;
            }
            sp.sellUnit = unit;
            sp.instant = true;
            sp.handMade = false;
            sp.cookable = false;
            sp.dynamicFood = false;
            sp.cost = bp.cost > leftBuy ? (bp.cost - leftBuy) / f.servings() + bowlBuy : -1;
            sp.basis = "잔치 " + f.block() + " ÷ " + f.servings() + (f.container() == null ? "" : " + " + f.container());
            sp.cookEven = bp.cookEven > leftBuy ? (bp.cookEven - leftBuy) / f.servings() + bowlBuy : -1;
            if (sp.cookEven > 0 && sp.cookEven <= unit + 0.01) {
                sp.cookEven = -1;
            }
            int price = buyPrice(unit, Math.max(pc.foodBuyMultiplier, 1.0 / ratio));
            if (sp.cookEven > 0) {
                price = Math.max(price, (int) Math.ceil(sp.cookEven - 1.0e-9) + 1);
            }
            sp.price = price;
            lastFeastForTest.put(f.serving(), new double[]{blockSell, f.servings(), bowlSell, unit, sp.cookEven, leftBuy, bowlBuy});
            lastFeastBlock.put(f.serving(), f.block());
            lastFeastLines.add(String.format(Locale.ROOT, "%s = %s %.2f%s ÷ %d%s → %.2f G%s", f.serving(), f.block(), blockSell,
                    left > 0 ? String.format(Locale.ROOT, " (돌려받는 %s %.2f 뺌)", String.join(" · ", f.leftovers()), left) : "", f.servings(),
                    f.container() == null ? "" : String.format(Locale.ROOT, " + %s %.2f", f.container(), bowlSell), unit,
                    sp.cookEven > 0 ? String.format(Locale.ROOT, " (요리사 %.2f)", sp.cookEven) : ""));
        }
        if (!lastFeastLines.isEmpty()) {
            out.notes.add("잔치 블록의 한 접시 " + lastFeastLines.size() + "종의 값을 블록 값 ÷ 접시 수 + 그릇으로: " + String.join(", ", lastFeastLines));
            RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
        }
    }

    /** 3.87: 굽기로 끝나는 조리법 (화로 · 훈연기 · 용광로 · 모닥불). */
    static final Set<String> BAKE_TYPES = Set.of("minecraft:smelting", "minecraft:smoking", "minecraft:blasting", "minecraft:campfire_cooking");

    /** 3.87 점검용: 마지막으로 값을 내린 굽기 음식 (아이템 ID → {원래 매입가, 내린 매입가, 재료비}). */
    public static final Map<String, double[]> lastBakeCapForTest = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 3.87 (사용자 11-29 09:51 M-67 ① "가를 통해 해결, 굽기로만 끝나는 요리는 본전보다 살짝만 이득을 볼 수 있게"): 가장 싼 길이 손질(도마 · 반죽 등, 상점에서
     * 사는 것보다 만드는 편이 싼 재료) 뒤 화로 · 훈연기 · 모닥불로 끝나는 음식은 그 길의 재료비(상점 재료로 손질까지) × (1 + bakeMargin) 까지만 사 준다
     * (예: 밀 · 달걀 → 반죽 → 빵). 상점 재료를 그대로 굽는 음식은 그 재료비까지 (본전, 깔때기 자동화). 그런 음식은 요리사 판매 보너스(손요리)도 받지 않는다.
     */
    private static void applyBakeCap(RecipeScan.Scan scan, PricingConfig pc, Loaded out) {
        lastBakeCapForTest.clear();
        out.bakeCapped.clear();
        if (scan == null || scan.env == null || pc.bakeMargin < 0) {
            return;
        }
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        RecipeSolver.setRefunds(refunds(out.prices, pc));
        Map<String, Double> sup = realSupply(out.prices);   // 3.94.13: 식당이 맡아 식품 상인이 팔지 않는 요리 칸 음식은 직접 만드는 값으로
        cheapSupplyIgnoring(sup, out.raisedIntermediates);   // 반죽 · 손질한 고기는 상점가(올려 둔 값) 대신 직접 만드는 값으로
        Map<String, Double> pcost = pc.trueIntermediateCost ? RecipeSolver.purchaseCostsMin(sup, inGameRecipes(scan), scan.env, cfg, trueCostItems(out))
                : RecipeSolver.purchaseCosts(sup, inGameRecipes(scan), scan.env, cfg);
        Map<String, BuyRoute> routes = buyRoutes(scan, out.prices, pc, out.raisedIntermediates);
        List<String> capped = new ArrayList<>();
        for (Price p : out.prices.values()) {
            if (!floorTarget(p, out.solved) || p.fixedSell) {
                continue;
            }
            String id = itemId(p.stack);
            BuyRoute b = routes.get(id);
            if (b == null || b.cost() <= 0 || !BAKE_TYPES.contains(b.type())) {
                continue;
            }
            // 굽는 재료를 상점에서 산 값 그대로 쓰는가 (= 손질 없이 바로 굽는 음식)
            boolean direct = !b.picks().isEmpty();
            for (RecipeSolver.Pick u : b.picks()) {
                Double shop = sup.get(u.item);
                Double best = pcost.get(u.item);
                direct &= shop != null && (best == null || shop <= best + 1.0e-6);
            }
            // 사용자가 고른 15-1 가: 가장 싼 길(손질 뒤 굽기)의 재료비 기준 — 그보다 비싼 손 조리법(밀 3개로 빵 등)을 지켜 주던 매입가 하한은 따르지 않는다
            double cap = b.cost() * (direct ? 1.0 : 1.0 + pc.bakeMargin);
            p.autoMin = Math.max(p.autoMin, b.cost());   // 요리사 판매 보너스(손요리)를 받지 않게 (handCooked)
            double now = p.sellUnit >= 0 ? p.sellUnit : p.price * ratio;
            if (now <= cap + 1.0e-6) {
                continue;
            }
            p.sellUnit = cap;
            p.purchaseNeed = Math.min(p.purchaseNeed, cap);
            out.bakeCapped.add(id);
            int buy = buyPrice(cap, Math.max(pc.foodBuyMultiplier, 1.0 / ratio));
            if (!p.explicitPrice && buy < p.price) {
                p.price = buy;
            }
            lastBakeCapForTest.put(id, new double[]{now, cap, b.cost()});
            capped.add(String.format(Locale.ROOT, "%s %.1f→%.1f (%s%s)", id, now, cap, b.recipe(), direct ? ", 바로 굽기" : ""));
        }
        if (!capped.isEmpty()) {
            out.notes.add("굽기로 끝나는 음식의 매입가를 재료비(+" + Math.round(pc.bakeMargin * 100) + "%, 바로 굽는 것은 본전)로 내린 품목 " + capped.size() + "종: "
                    + String.join(", ", capped.subList(0, Math.min(40, capped.size()))));
            RtShop.LOGGER.info("[rtshop] {}", out.notes.get(out.notes.size() - 1));
        }
    }

    /** 결과 점검: 재료를 상점에서 사서 어떤 조리법으로 만들어도 매입가가 재료비 이상인가. 손해인 경우의 설명 목록. */
    public static List<String> purchaseDeficits(Loaded loaded) {
        List<String> out = new ArrayList<>();
        if (loaded.scan == null || loaded.scan.env == null) {
            return out;
        }
        PricingConfig pc = PricingConfig.get();
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        cfg.flatExtra.putAll(pc.flatExtra);
        Set<RecipeSolver.Recipe> storage = storageRecipes(loaded.scan);
        List<RecipeSolver.Recipe> usable = inGameRecipes(loaded.scan);   // 3.65.0: applyPurchaseFloor 와 같게 (보관용 조리법도 재료 마련에, 게임에 없는 조합법은 빼고)
        Map<String, List<RecipeSolver.Recipe>> makers = byOutput(loaded.scan, storage);
        RecipeSolver.setRefunds(refunds(loaded.prices, pc));
        Map<String, Double> sup = supply(loaded.prices);
        Map<String, Double> pcost = RecipeSolver.purchaseCosts(sup, usable, loaded.scan.env, cfg);
        // 3.88 경제 A 가: 손질한 재료는 직접 손질하는 값으로 (applyPurchaseFloor 와 같게)
        Map<String, Double> pcostTrue = pc.trueIntermediateCost ? RecipeSolver.purchaseCostsMin(sup, usable, loaded.scan.env, cfg, trueCostItems(loaded)) : pcost;
        for (Price p : loaded.prices.values()) {
            if (!floorTarget(p, loaded.solved)) {
                continue;
            }
            String id = itemId(p.stack);
            Need n = need(id, makers, pcost, loaded.scan.env, cfg, pc, sup);
            if (n.autoMin() > 0 && p.sellUnit > n.autoMin() + 1.0e-6) {
                out.add(String.format(Locale.ROOT, "%s 화로 자동화로 이익: 매입가 %.2f > 상점 재료를 구워 만드는 값 %.2f", id, p.sellUnit, n.autoMin()));
            }
            if (loaded.bakeCapped.contains(id) || p.instant) {
                continue; // 3.87: 굽기로 끝나는 가장 싼 길의 재료비(+10%)로 사는 음식, 3.88: 조합대로 바로 만드는 음식 (재료비 그대로) — 더 비싼 조리법은 지켜 주지 않는다
            }
            Need nv = pcostTrue == pcost ? n : need(id, makers, pcostTrue, loaded.scan.env, cfg, pc, sup);
            for (RecipeSolver.Recipe r : makers.getOrDefault(id, List.of())) {
                if (nv.skipped().contains(r)) {
                    continue; // 더 싼 자동화 조리법이 있는 음식의 비싼 조리법 (보고서에 따로 적음)
                }
                double cost = RecipeSolver.purchaseRequirement(r, id, pcostTrue, loaded.scan.env, cfg, null);
                if (cost > 0 && p.sellUnit + 1.0e-6 < cost) {
                    out.add(String.format(Locale.ROOT, "%s 매입가 %.2f < 재료 구입비 %.2f (%s)", id, p.sellUnit, cost, r.id));
                }
            }
        }
        return out;
    }

    /**
     * 요리사 판매 보너스를 받는 '손으로 조리한 요리'인가: 수고비가 붙는 조리법으로 값이 정해졌고,
     * 상점 재료를 화로에 바로 넣어 만드는 길이 없는 것 (있으면 화로 자동화 + 보너스로 돈을 찍어 낼 수 있음).
     */
    /** 3.94.13 (CK-7 ①): 이 음식을 요리사가 식당에 팔 때 받는 본전 값 (없으면 -1). */
    public static double cookEven(Loaded loaded, ItemStack stack) {
        if (loaded == null || stack == null || stack.isEmpty() || !isPlain(stack)) {
            return -1;
        }
        Price p = loaded.prices.get(key(stack));
        return p == null ? -1 : p.cookEven;
    }

    public static boolean handCooked(Loaded loaded, ItemStack stack) {
        Price p = loaded.prices.get(key(stack));
        if (p == null || loaded.solved == null || p.autoMin > 0 || p.instant) {
            return false;   // 3.88 경제 C 가: 조합대로 바로 만드는 음식은 요리사 보너스 없음
        }
        if (p.cookable) {
            return true;
        }
        String id = itemId(stack);
        return loaded.solved.processed.contains(id) || p.dynamicFood;
    }

    /** 매입가의 multiplier 배 이상이 되는 가장 작은 정수 판매가. */
    private static int buyPrice(double sell, double multiplier) {
        return (int) Math.max(1, Math.min(2_000_000_000L, (long) Math.ceil(sell * multiplier - 1.0e-9)));
    }

    // ------------------------------------------------------------------ 도우미

    private static Item findItem(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !ForgeRegistries.ITEMS.containsKey(rl)) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(rl);
        if (item == null || item == Items.AIR) {
            return null;
        }
        return item;
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : def;
    }

    private static boolean bool(JsonObject o, String key, boolean def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsBoolean() : def;
    }

    private static List<String> strings(JsonObject o, String single, String plural) {
        List<String> out = new ArrayList<>();
        if (o.has(single) && o.get(single).isJsonPrimitive()) {
            out.add(o.get(single).getAsString());
        }
        if (o.has(plural) && o.get(plural).isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray(plural)) {
                out.add(e.getAsString());
            }
        }
        return out;
    }

    public static String itemId(ItemStack s) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem()));
    }

    public static String key(ItemStack s) {
        return itemId(s) + (isPlain(s) ? "" : String.valueOf(s.getTag()));
    }

    /**
     * 특별한 NBT 가 없는 '일반' 아이템인가.
     * 도구·무기·방어구는 새것도 {Damage:0} 태그를 갖고 있으므로, 그 태그만 있는 경우는 일반 아이템으로 본다
     * (그러지 않으면 장비가 "NBT 품목"으로 취급되어 재료 원가 계산에서 빠진다).
     */
    public static boolean isPlain(ItemStack s) {
        if (!s.hasTag()) {
            return true;
        }
        CompoundTag t = s.getTag();
        return t != null && t.size() == 1 && t.contains("Damage") && s.getDamageValue() == 0;
    }

    /** 판매할 때 NBT 를 무시해도 되는 품목인가 (작물·물고기·음식처럼 별 등급이나 무게가 붙는 것). */
    private static boolean defaultLoose(ItemStack s) {
        if (s.hasTag() || s.isDamageableItem()) {
            return false;
        }
        try {
            return s.isEdible() || s.is(Tags.Items.CROPS) || s.is(ItemTags.FISHES);
        } catch (Throwable t) {
            return s.isEdible();
        }
    }

    private static void parseHeader(Raw r) {
        JsonObject root = r.json;
        if (root.has("categories")) {
            for (JsonElement el : root.getAsJsonArray("categories")) {
                JsonObject o = el.getAsJsonObject();
                String id = str(o, "id", "");
                if (id.isEmpty()) {
                    continue;
                }
                Item icon = findItem(str(o, "icon", "minecraft:chest"));
                r.categories.add(new ShopData.Category(id, str(o, "name", id),
                        new ItemStack(icon == null ? Items.CHEST : icon)));
                String job = str(o, "job", "").trim();
                if (!job.isEmpty()) r.catJobs.put(id, job);   // 3.85 (M-46): 이 직업만 이 구분을 산다
            }
        }
        if (root.has("exclude")) {
            for (JsonElement el : root.getAsJsonArray("exclude")) {
                String s = el.getAsString();
                if (s.endsWith(":*")) {
                    r.excludeNamespaces.add(s.substring(0, s.length() - 2));
                } else {
                    r.excludeIds.add(s);
                }
            }
        }
        if (root.has("skipItemsOf") && root.get("skipItemsOf").isJsonArray()) {
            for (JsonElement el : root.getAsJsonArray("skipItemsOf")) {
                String s = el.getAsString().trim();
                if (!s.isEmpty() && !s.equals(r.id)) {
                    r.skipItemsOf.add(s);
                }
            }
        }
    }

    /**
     * 3.74.0 (사용자 W-15 "농작물 상인의 판매 품목은 식품 상인과 중복되지 않도록"): skipItemsOf 에 적힌 상점이 다루는 품목(같은 아이템 · 같은 꼬리표)을
     * 이 상점에서 뺀다. 직접 적은 품목이든 자동 규칙으로 모인 품목이든 같다. 뺀 수를 상점마다 적는다.
     */
    static Map<String, Integer> applySkipItemsOf(List<Raw> raws, List<String> notes) {
        Map<String, Raw> byId = new HashMap<>();
        for (Raw r : raws) {
            byId.put(r.id, r);
        }
        Map<String, Integer> removed = new LinkedHashMap<>();
        for (Raw r : raws) {
            if (r.skipItemsOf.isEmpty()) {
                continue;
            }
            Set<String> other = new HashSet<>();
            for (String id : r.skipItemsOf) {
                Raw o = byId.get(id);
                if (o != null) {
                    for (Ref ref : o.refs) {
                        other.add(ref.key);
                    }
                }
            }
            int n = 0;
            for (java.util.Iterator<Ref> it = r.refs.iterator(); it.hasNext(); ) {
                Ref ref = it.next();
                if (other.contains(ref.key)) {
                    it.remove();
                    r.keys.remove(ref.key);
                    n++;
                }
            }
            if (n > 0) {
                removed.put(r.id, n);
                notes.add(String.format("상점 '%s': %s 상점이 다루는 품목 %d개를 뺐습니다 (skipItemsOf)", r.id, String.join(", ", r.skipItemsOf), n));
            }
        }
        return removed;
    }

    private static ItemStack prepare(ItemStack stack, boolean seedFlag) {
        if (seedFlag || (FarmConfig.get().requireShopSeeds && SeedRules.isPureSeed(stack))) {
            return SeedRules.license(stack);
        }
        return stack;
    }

    private static void parseExplicit(Raw r, Map<String, Price> prices, List<String> notes, Map<String, Set<String>> outputTypes) {
        if (!r.json.has("items")) {
            return;
        }
        parseExplicit(r, r.json.getAsJsonArray("items"), prices, notes, outputTypes, true);
    }

    // ------------------------------------------------------------------ 3.95.0 (EC-2) 저장한 가격도 새 설정대로

    /** added_shops.txt 에 적는 표식: 이것이 없으면 다음 읽기에서 한 번 되돌린다. */
    public static final String PRICE_RESET_MARK = "prices-reset@3.95.0";
    /** /rtshop prices reset: 다음 읽기에서 한 번 더 되돌린다. */
    public static volatile boolean resetPricesNext = false;

    /** 되돌린 결과 (시험 · 알림용): 상점 → {새 값으로 바꾼 직접 품목, 자동 값으로 돌려보낸 품목, 그대로 둔 직접 더한 품목}. */
    public static final Map<String, int[]> lastReset = new LinkedHashMap<>();
    public static volatile Path lastResetBackup;

    /**
     * 기본 상점(DEFAULTS · ADDED)의 파일을 새로 설치한 것과 견주어, 저장된 값을 새 설정대로 되돌린다:
     * <ul>
     * <li>새 기본 파일에도 있는 직접 품목 → 새 기본 항목 그대로 (값 · 매입가 · 사고팔기)</li>
     * <li>편집기에서 값만 고친 자동 상품("exact") 처럼 새 기본 파일의 자동 규칙이 올리는 물건 → 항목을 지워 자동 값으로</li>
     * <li>그 밖의 직접 품목(운영자가 더한 것) · 지운 품목(exclude) · 상점 이름 → 그대로</li>
     * <li>RT Shop 기본에 없는 상점(직접 만든 상점) → 건드리지 않음</li>
     * </ul>
     * 바꾸기 전 상점 폴더는 config/rtshop/backup/shops_before_3.95.0_… 에 그대로 남긴다.
     */
    static void resetSavedPrices(List<Raw> raws, Map<String, Set<String>> outputTypes, List<String> notes, MinecraftServer server) throws IOException {
        Path root = FMLPaths.CONFIGDIR.get().resolve("rtshop");
        Path list = root.resolve("added_shops.txt");
        List<String> done = Files.exists(list) ? new ArrayList<>(Files.readAllLines(list, StandardCharsets.UTF_8)) : new ArrayList<>();
        boolean force = resetPricesNext;
        if (done.contains(PRICE_RESET_MARK) && !force) return;
        resetPricesNext = false;
        if (server == null) return;   // 조합법 · 꼬리표가 없으면 자동 규칙을 볼 수 없다 (서버가 켜질 때만)
        Map<String, JsonObject> fresh = freshDefaults(root);
        Path dir = dir();
        Path backup = root.resolve("backup").resolve("shops_before_3.95.0_" + System.currentTimeMillis());
        Files.createDirectories(backup);
        try (Stream<Path> st = Files.list(dir)) {
            for (Path f : (Iterable<Path>) st::iterator) {
                if (Files.isRegularFile(f)) Files.copy(f, backup.resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        lastReset.clear();
        lastResetBackup = backup;
        int reset = 0, back = 0, keptUser = 0;
        for (Raw r : raws) {
            JsonObject fr = fresh.get(r.id);
            if (fr == null) continue;   // 직접 만든 상점
            int[] n = mergeFresh(r, fr, outputTypes);
            if (n == null) continue;
            lastReset.put(r.id, n);
            reset += n[0];
            back += n[1];
            keptUser += n[2];
            Files.writeString(dir.resolve(r.id + ".json"), new com.google.gson.GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(r.json), StandardCharsets.UTF_8);
        }
        if (!done.contains(PRICE_RESET_MARK)) {
            done.add(PRICE_RESET_MARK);
            Files.write(list, done, StandardCharsets.UTF_8);
        }
        String msg = String.format("저장된 가격을 새 설정으로 되돌렸습니다: 새 값으로 바꾼 품목 %d개 · 자동 값으로 돌려보낸 품목 %d개 · 직접 더한 품목 %d개는 그대로 (전 파일: %s)",
                reset, back, keptUser, backup);
        notes.add(msg);
        RtShop.LOGGER.warn("[rtshop] {}", msg);
    }

    /** 새로 설치한 서버가 받을 상점 파일들 (임시 폴더에 설치해 읽고 지운다). 상점 ID → 내용. */
    static Map<String, JsonObject> freshDefaults(Path root) throws IOException {
        Path tmp = root.resolve("tmp_fresh_" + System.nanoTime());
        Path tdir = tmp.resolve("shops");
        Map<String, JsonObject> out = new LinkedHashMap<>();
        try {
            Files.createDirectories(tdir);
            for (String name : DEFAULTS) {
                try (InputStream in = ShopLoader.class.getResourceAsStream("/rtshop_defaults/" + name + ".json")) {
                    if (in != null) Files.write(tdir.resolve(name + ".json"), in.readAllBytes());
                }
            }
            installAdded(tdir, tmp, true);
            try (Stream<Path> st = Files.list(tdir)) {
                for (Path f : (Iterable<Path>) st::iterator) {
                    String n = f.getFileName().toString();
                    if (!n.endsWith(".json")) continue;
                    out.put(n.substring(0, n.length() - 5), JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject());
                }
            }
        } finally {
            try (Stream<Path> walk = Files.walk(tmp)) {
                walk.sorted(Comparator.reverseOrder()).forEach(q -> {
                    try {
                        Files.deleteIfExists(q);
                    } catch (IOException ignored) {
                    }
                });
            } catch (IOException ignored) {
            }
        }
        return out;
    }

    /** 직접 품목을 견줄 때 쓰는 열쇠: 아이템 · NBT · 씨앗 표시. */
    static String entryKey(JsonObject o) {
        return str(o, "item", "").trim() + "|" + (o.has("nbt") ? o.get("nbt").getAsString() : "") + "|" + bool(o, "seed", false);
    }

    /** 한 상점 파일을 새 기본과 합친다 (r.json 을 바꾼다). 바뀐 것이 없으면 null, 아니면 {새 값, 자동으로, 그대로 둔 더한 것}. */
    static int[] mergeFresh(Raw r, JsonObject fresh, Map<String, Set<String>> outputTypes) {
        JsonObject old = r.json;
        JsonObject out = fresh.deepCopy();
        for (String k : new String[]{"title", "npcName", "profession"}) {
            if (old.has(k)) out.add(k, old.get(k).deepCopy());
        }
        // 지운 품목(편집기의 exclude)은 그대로
        java.util.LinkedHashSet<String> ex = new java.util.LinkedHashSet<>();
        for (JsonObject src : new JsonObject[]{fresh, old}) {
            if (src.has("exclude") && src.get("exclude").isJsonArray()) {
                for (JsonElement e : src.getAsJsonArray("exclude")) ex.add(e.getAsString());
            }
        }
        if (!ex.isEmpty()) {
            JsonArray ea = new JsonArray();
            ex.forEach(ea::add);
            out.add("exclude", ea);
        }
        // 자동 규칙을 볼 수 있게: 새 기본 파일 + 합친 exclude 로 만든 임시 Raw
        Raw probe = new Raw();
        probe.id = r.id;
        probe.json = out;
        for (String s : ex) {
            if (s.endsWith(":*")) probe.excludeNamespaces.add(s.substring(0, s.length() - 2));
            else probe.excludeIds.add(s);
        }
        Map<String, JsonObject> freshItems = new LinkedHashMap<>();
        if (fresh.has("items") && fresh.get("items").isJsonArray()) {
            for (JsonElement e : fresh.getAsJsonArray("items")) {
                if (e.isJsonObject()) freshItems.putIfAbsent(entryKey(e.getAsJsonObject()), e.getAsJsonObject());
            }
        }
        com.google.gson.JsonArray items = out.has("items") && out.get("items").isJsonArray() ? out.getAsJsonArray("items") : new com.google.gson.JsonArray();
        int reset = 0, back = 0, kept = 0;
        Set<String> keptCats = new java.util.HashSet<>();
        if (old.has("items") && old.get("items").isJsonArray()) {
            for (JsonElement e : old.getAsJsonArray("items")) {
                if (!e.isJsonObject()) continue;
                JsonObject o = e.getAsJsonObject();
                String k = entryKey(o);
                JsonObject f = freshItems.get(k);
                if (f != null) {
                    if (!f.equals(o)) reset++;
                    continue;   // 새 기본 항목이 이미 들어 있다
                }
                ItemStack st = probeStack(o);
                if (st != null && autoWouldList(probe, st, outputTypes)) {
                    back++;   // 자동 규칙이 올리는 물건: 자동 값으로
                    continue;
                }
                items.add(o.deepCopy());   // 운영자가 더한 품목은 그대로
                kept++;
                keptCats.add(str(o, "category", ""));
            }
        }
        out.add("items", items);
        // 그대로 둔 품목의 구분이 새 기본에 없으면 옛 구분을 가져온다
        if (old.has("categories") && old.get("categories").isJsonArray()) {
            com.google.gson.JsonArray cats = out.has("categories") && out.get("categories").isJsonArray() ? out.getAsJsonArray("categories") : new com.google.gson.JsonArray();
            Set<String> have = new java.util.HashSet<>();
            for (JsonElement c : cats) if (c.isJsonObject()) have.add(str(c.getAsJsonObject(), "id", ""));
            for (JsonElement c : old.getAsJsonArray("categories")) {
                if (!c.isJsonObject()) continue;
                String id = str(c.getAsJsonObject(), "id", "");
                if (!id.isEmpty() && keptCats.contains(id) && have.add(id)) cats.add(c.deepCopy());
            }
            out.add("categories", cats);
        }
        if (out.equals(old)) return null;
        r.json = out;
        return new int[]{reset, back, kept};
    }

    /** 시험용: 상점 파일 하나를 새 기본과 합친다. counts = {새 값, 자동으로, 그대로 둔 더한 것} (바뀐 것이 없으면 모두 0). */
    public static JsonObject mergeForTest(String id, JsonObject old, JsonObject fresh, int[] counts) {
        Raw r = new Raw();
        r.id = id;
        r.json = old.deepCopy();
        int[] n = mergeFresh(r, fresh, null);
        if (counts != null && n != null) System.arraycopy(n, 0, counts, 0, Math.min(3, counts.length));
        return r.json;
    }

    /** 시험용: 새로 설치한 서버가 받을 상점 파일들. */
    public static Map<String, JsonObject> freshDefaultsForTest() throws IOException {
        return freshDefaults(FMLPaths.CONFIGDIR.get().resolve("rtshop"));
    }

    /** 직접 항목의 물건 (자동 규칙을 보려고). 없는 아이템이면 null. */
    private static ItemStack probeStack(JsonObject o) {
        try {
            Item it = findItem(str(o, "item", ""));
            if (it == null || it == Items.AIR) return null;
            ItemStack stack = new ItemStack(it);
            if (o.has("nbt")) stack.setTag(TagParser.parseTag(o.get("nbt").getAsString()));
            return prepare(stack, bool(o, "seed", false));
        } catch (Exception e) {
            return null;
        }
    }

    /** 3.90.1 (P-11): 이 상점의 자동 규칙(auto)이 이 물건을 올리는가 — parseAuto 와 같은 조건으로 본다. */
    private static boolean autoWouldList(Raw r, ItemStack plain, Map<String, Set<String>> outputTypes) {
        try {
            if (!r.json.has("auto") || plain.isEmpty() || !isPlain(plain)) return false;   // 새 장비의 {Damage:0} 은 보통 물건
            ResourceLocation rl = ForgeRegistries.ITEMS.getKey(plain.getItem());
            if (rl == null || rl.getNamespace().equals(RtShop.MODID)
                    || r.excludeNamespaces.contains(rl.getNamespace()) || r.excludeIds.contains(rl.toString())) {
                return false;
            }
            for (JsonElement el : r.json.getAsJsonArray("auto")) {
                JsonObject rule = el.getAsJsonObject();
                JsonObject match = rule.has("match") ? rule.getAsJsonObject("match") : new JsonObject();
                List<String> mods = strings(match, "mod", "mods");
                List<String> classes = strings(match, "class", "classes");
                List<TagKey<Item>> tags = new ArrayList<>();
                for (String t : strings(match, "tag", "tags")) {
                    ResourceLocation trl = ResourceLocation.tryParse(t);
                    if (trl != null) tags.add(ItemTags.create(trl));
                }
                List<TagKey<Item>> notTags = new ArrayList<>();
                for (String t : strings(match, "notTag", "notTags")) {
                    ResourceLocation trl = ResourceLocation.tryParse(t);
                    if (trl != null) notTags.add(ItemTags.create(trl));
                }
                List<String> recipeTypes = strings(match, "recipeType", "recipeTypes");
                if (mods.isEmpty() && classes.isEmpty() && tags.isEmpty() && recipeTypes.isEmpty()) continue;
                if (!mods.isEmpty() && !mods.contains(rl.getNamespace())) continue;
                if (!recipeTypes.isEmpty()) {
                    Set<String> made = outputTypes == null ? null : outputTypes.get(rl.toString());
                    boolean any = false;
                    if (made != null) {
                        for (String t : recipeTypes) any |= made.contains(t);
                    }
                    if (!any) continue;
                }
                if (!matches(plain, tags, notTags, classes)) continue;
                int fixed = rule.has("price") ? rule.get("price").getAsInt() : -1;
                if (computePrice(plain, str(rule, "formula", "fixed"), fixed, bool(rule, "rarityScale", false)) <= 0) continue;
                return true;
            }
        } catch (Throwable t) {
            return false;
        }
        return false;
    }

    /** 3.90.1 (P-11): 뒤로 미뤄 둔 "exact" 항목 — 자동 규칙이 올린 물건이면 사는 값(과 구분 · 사기/팔기)만 덮고, 아니면 직접 항목으로 읽는다. */
    private static void applyExactLater(Raw r, Map<String, Price> prices, List<String> notes, Map<String, Set<String>> outputTypes) {
        for (Map.Entry<String, JsonObject> e : r.exactLater.entrySet()) {
            JsonObject o = e.getValue();
            int typed = Math.max(1, o.get("price").getAsInt());
            Ref ref = null;
            for (Ref x : r.refs) {
                if (x.key.equals(e.getKey())) {
                    ref = x;
                    break;
                }
            }
            Price p = prices.get(e.getKey());
            if (ref == null || p == null) {
                JsonArray one = new JsonArray();
                one.add(o);
                parseExplicit(r, one, prices, notes, outputTypes, false);
                Price q = prices.get(e.getKey());
                if (q != null && !q.exact) q.exactPrice = typed;   // 다른 상점이 먼저 값을 매긴 물건
                continue;
            }
            p.exactPrice = typed;
            if (o.has("category")) ref.category = str(o, "category", ref.category);
            if (o.has("buy")) ref.buy = bool(o, "buy", true);
            if (o.has("sell")) ref.sell = bool(o, "sell", true);
            if (o.has("looseSell")) ref.loose = o.get("looseSell").getAsBoolean();
            if (o.has("sellPrice") && !o.get("sellPrice").isJsonNull()) {
                p.sellUnit = Math.max(0, o.get("sellPrice").getAsDouble());
                p.fixedSell = true;
            }
        }
    }

    private static void parseExplicit(Raw r, JsonArray arr, Map<String, Price> prices, List<String> notes, Map<String, Set<String>> outputTypes,
                                      boolean mayDefer) {
        for (JsonElement el : arr) {
            try {
                JsonObject o = el.getAsJsonObject();
                String id = str(o, "item", "");
                Item item = findItem(id);
                if (item == null) {
                    RtShop.LOGGER.warn("[rtshop] ({}) 알 수 없는 아이템이라 건너뜁니다: {}", r.id, id);
                    continue;
                }
                ItemStack stack = new ItemStack(item);
                if (o.has("nbt") && !o.get("nbt").isJsonNull()) {
                    CompoundTag tag = TagParser.parseTag(o.get("nbt").getAsString());
                    stack.setTag(tag);
                }
                if (com.rtshop.rules.ItemPolicy.shopBanned(stack)) {
                    com.rtshop.rules.ItemPolicy.noteSkipped(r.id, stack); // 아이템 규칙: NPC 상점에 오르지 않는 물건
                    notes.add(String.format("%s: 아이템 규칙(item_policy.json)으로 NPC 상점에 올릴 수 없어 상점 '%s'에서 뺐습니다", id, r.id));
                    continue;
                }
                stack = prepare(stack, bool(o, "seed", false));
                String key = key(stack);
                // 3.90.1 (P-11): 편집기에서 값만 고친 자동 상품은 자동 규칙을 읽은 뒤에 다룬다 (applyExactLater)
                if (mayDefer && o.has("price") && bool(o, "exact", false) && !r.keys.contains(key) && !r.exactLater.containsKey(key)
                        && autoWouldList(r, stack, outputTypes)) {
                    r.exactLater.put(key, o);
                    continue;
                }
                if (!r.keys.add(key)) {
                    continue; // 같은 상점에 두 번 적힌 품목
                }
                int price = Math.max(1, o.has("price") ? o.get("price").getAsInt() : 1);
                Price p = prices.get(key);
                if (p == null) {
                    p = new Price();
                    p.stack = stack;
                    p.price = price;
                    p.explicitPrice = o.has("price");
                    p.exact = o.has("price") && bool(o, "exact", false);
                    if (o.has("sellPrice") && !o.get("sellPrice").isJsonNull()) {
                        p.sellUnit = Math.max(0, o.get("sellPrice").getAsDouble());
                        p.fixedSell = true;
                    }
                    p.dynamicFood = bool(o, "dynamic", false) && isPlain(stack) && !p.fixedSell;
                    p.anchor = isPlain(stack) && !p.dynamicFood && (str(o, "category", "").equals("mineral") || oreProduct(stack));
                    if (o.has("autoMarkup") && o.get("autoMarkup").isJsonPrimitive()) p.autoMarkup = Math.max(0, o.get("autoMarkup").getAsDouble());
                    prices.put(key, p);
                } else if (o.has("price") && p.price != price) {
                    notes.add(String.format("%s: 상점 '%s'의 가격 %d 대신 먼저 정해진 가격 %d 을(를) 씁니다 (가격은 전 상점 공통)", id, r.id, price, p.price));
                }
                Ref ref = new Ref();
                ref.key = key;
                ref.category = str(o, "category", "");
                ref.buy = bool(o, "buy", true);
                ref.sell = bool(o, "sell", true);
                ref.loose = o.has("looseSell") ? o.get("looseSell").getAsBoolean() : null;
                ref.fish = bool(o, "fish", false);
                r.refs.add(ref);
            } catch (Exception ex) {
                RtShop.LOGGER.warn("[rtshop] ({}) 잘못된 아이템 항목을 건너뜁니다: {} ({})", r.id, el, ex.toString());
            }
        }
    }

    private static final String[] ORE_TAGS = {"forge:ingots", "forge:raw_materials", "forge:gems", "forge:nuggets", "forge:dusts"};

    /** 광석에서 나오는 재료(주괴·원석·보석·조각·가루)인가. */
    static boolean oreProduct(ItemStack s) {
        for (String t : ORE_TAGS) {
            ResourceLocation rl = ResourceLocation.tryParse(t);
            if (rl != null && s.is(ItemTags.create(rl))) {
                return true;
            }
        }
        return false;
    }

    private static void parseAuto(Raw r, Map<String, Price> prices, List<Item> allItems, Map<String, Set<String>> outputTypes) {
        if (!r.json.has("auto")) {
            return;
        }
        for (JsonElement el : r.json.getAsJsonArray("auto")) {
            try {
                JsonObject rule = el.getAsJsonObject();
                JsonObject match = rule.has("match") ? rule.getAsJsonObject("match") : new JsonObject();
                List<String> mods = strings(match, "mod", "mods");
                List<String> classes = strings(match, "class", "classes");
                List<TagKey<Item>> tags = new ArrayList<>();
                for (String t : strings(match, "tag", "tags")) {
                    ResourceLocation rl = ResourceLocation.tryParse(t);
                    if (rl != null) {
                        tags.add(ItemTags.create(rl));
                    }
                }
                List<TagKey<Item>> notTags = new ArrayList<>();
                for (String t : strings(match, "notTag", "notTags")) {
                    ResourceLocation rl = ResourceLocation.tryParse(t);
                    if (rl != null) {
                        notTags.add(ItemTags.create(rl));
                    }
                }
                List<String> recipeTypes = strings(match, "recipeType", "recipeTypes");
                if (mods.isEmpty() && classes.isEmpty() && tags.isEmpty() && recipeTypes.isEmpty()) {
                    continue; // 조건 없는 규칙은 모든 아이템을 쓸어 담으므로 무시
                }
                boolean forceDynamic = bool(rule, "dynamic", false);
                String category = str(rule, "category", "");
                String formula = str(rule, "formula", "fixed");
                int fixed = rule.has("price") ? rule.get("price").getAsInt() : -1;
                double mult = rule.has("multiplier") ? rule.get("multiplier").getAsDouble() : 1.0;
                boolean rarityScale = bool(rule, "rarityScale", false);
                Boolean loose = rule.has("looseSell") ? rule.get("looseSell").getAsBoolean() : null;
                boolean buy = bool(rule, "buy", true);
                boolean sell = bool(rule, "sell", true);
                boolean fish = bool(rule, "fish", false);
                boolean seed = bool(rule, "seed", false);
                double ruleSell = rule.has("sellPrice") && !rule.get("sellPrice").isJsonNull() ? rule.get("sellPrice").getAsDouble() : -1;
                int count = 0;

                for (Item item : allItems) {
                    if (item == Items.AIR) {
                        continue;
                    }
                    ResourceLocation rl = ForgeRegistries.ITEMS.getKey(item);
                    if (rl == null || rl.getNamespace().equals(RtShop.MODID)
                            || r.excludeNamespaces.contains(rl.getNamespace()) || r.excludeIds.contains(rl.toString())) {
                        continue;
                    }
                    if (!mods.isEmpty() && !mods.contains(rl.getNamespace())) {
                        continue;
                    }
                    if (!recipeTypes.isEmpty()) {
                        Set<String> made = outputTypes.get(rl.toString());
                        boolean any = false;
                        if (made != null) {
                            for (String t : recipeTypes) {
                                if (made.contains(t)) {
                                    any = true;
                                    break;
                                }
                            }
                        }
                        if (!any) {
                            continue;
                        }
                    }
                    ItemStack plain;
                    int price;
                    boolean dynamic;
                    try {
                        plain = new ItemStack(item);
                        if (plain.isEmpty() || !matches(plain, tags, notTags, classes)) {
                            continue;
                        }
                        if (com.rtshop.rules.ItemPolicy.shopBanned(plain)) {
                            com.rtshop.rules.ItemPolicy.noteSkipped(r.id, plain); // 아이템 규칙: NPC 상점에 오르지 않는 물건
                            continue;
                        }
                        price = computePrice(plain, formula, fixed, rarityScale);
                        dynamic = forceDynamic || ((formula.equals("food") || formula.equals("auto")) && plain.isEdible());
                    } catch (Throwable t) {
                        continue; // 다른 모드 아이템이 예외를 던져도 상점 로딩이 멈추지 않게 함
                    }
                    if (price <= 0) {
                        continue;
                    }
                    ItemStack stack = prepare(plain, seed);
                    String key = key(stack);
                    if (!r.keys.add(key)) {
                        continue;
                    }
                    Price p = prices.get(key);
                    if (p == null) {
                        p = new Price();
                        p.stack = stack;
                        p.price = Pricing.nice(price * mult);
                        if (ruleSell >= 0) {
                            p.sellUnit = ruleSell;
                            p.fixedSell = true;
                        }
                        p.dynamicFood = dynamic && isPlain(stack) && !p.fixedSell;
                        p.gear = formula.equals("gear") || (formula.equals("auto") && Pricing.gear(plain) > 0);
                        prices.put(key, p);
                    }
                    Ref ref = new Ref();
                    ref.key = key;
                    ref.category = category;
                    ref.buy = buy && !PricingConfig.get().notForSaleMods.contains(rl.getNamespace());
                    ref.sell = sell;
                    ref.loose = loose;
                    ref.fish = fish;
                    r.refs.add(ref);
                    count++;
                }
                RtShop.LOGGER.info("[rtshop] ({}) 자동 규칙 {} -> {}개", r.id, match, count);
            } catch (Exception ex) {
                RtShop.LOGGER.warn("[rtshop] ({}) 잘못된 auto 규칙을 건너뜁니다: {} ({})", r.id, el, ex.toString());
            }
        }
    }

    private static boolean matches(ItemStack stack, List<TagKey<Item>> tags, List<TagKey<Item>> notTags, List<String> classes) {
        if (!tags.isEmpty()) {
            boolean any = false;
            for (TagKey<Item> t : tags) {
                if (stack.is(t)) {
                    any = true;
                    break;
                }
            }
            if (!any) {
                return false;
            }
        }
        for (TagKey<Item> t : notTags) {
            if (stack.is(t)) {
                return false;
            }
        }
        if (!classes.isEmpty()) {
            boolean any = false;
            for (String c : classes) {
                if (Pricing.isClass(stack, c)) {
                    any = true;
                    break;
                }
            }
            return any;
        }
        return true;
    }

    private static int computePrice(ItemStack stack, String formula, int fixed, boolean rarityScale) {
        int p;
        switch (formula) {
            case "gear":
                p = Pricing.gear(stack);
                break;
            case "food":
                p = Pricing.food(stack);
                if (p <= 0) {
                    p = fixed;
                }
                return p;
            case "auto":
                p = Pricing.gear(stack);
                if (p <= 0 && stack.getItem().isEdible()) {
                    p = Math.max(Pricing.food(stack), fixed);
                }
                if (p <= 0 && fixed > 0) {
                    p = Pricing.nice(fixed * Pricing.rarityFactor(stack));
                }
                return p;
            default:
                p = fixed;
                break;
        }
        if (p <= 0) {
            p = fixed;
        }
        if (p > 0 && rarityScale && "fixed".equals(formula)) {
            p = Pricing.nice(p * Pricing.rarityFactor(stack));
        }
        return p;
    }

    /**
     * 3.94.13 (CK-7, 사용자 12-04 11:41 "요리사가 재료를 모두 상인에게서 구매해서 판매할 때 기준으로 이익이 나는 것이 맞아?"): 식당 요리 하나.
     * cost = 재료를 모두 상인에게서 사서 만드는 값 (손질한 재료는 산 재료로 직접 손질, 조리 도구 요리는 가장 비싼 조합법), gets = 요리사가 식당 주인에게 팔 때 받는 값
     * (요리사 판매 보너스 · 한 개 상한 · 식당 덧값, 칭호 효과 없음).
     */
    public record CookProfit(String item, String kind, double cost, double gets, String basis) {
        public double pct() {
            return cost > 0 ? (gets / cost - 1) * 100 : 0;
        }

        /** 재료를 모두 사서 만들어 팔아도 손해가 없어야 하는 갈래인가 (광물로 만드는 조합대 음식 · 값을 모르는 것은 빼고). */
        public boolean guarded() {
            return cost > 0 && (kind.equals(KIND_TOOL) || kind.equals(KIND_EVEN) || kind.equals(KIND_FURNACE) || kind.equals(KIND_FEAST) || kind.equals(KIND_TABLE));
        }
    }

    public static final String KIND_TOOL = "조리 도구", KIND_FURNACE = "화로 · 훈연기 · 모닥불", KIND_EVEN = "조합대 (본전)", KIND_MINERAL = "조합대 (금, 그대로)",
            KIND_TABLE = "조합대", KIND_FEAST = "잔치 한 접시 (본전)", KIND_FEAST_PLAIN = "잔치 한 접시 (블록째 팔면 보너스)", KIND_FIXED = "정한 값", KIND_OTHER = "그 밖";

    /** 3.94.13 (CK-7): 식당 요리마다 요리사가 재료를 모두 상인에게서 사서 만들어 팔 때의 값 (/rtshop export 의 cook_profit.txt · 시험). */
    public static List<CookProfit> cookProfit(Loaded l) {
        return cheapest(() -> cookProfitInner(l));
    }

    /**
     * 재료를 산 값 = 지금 상인이 실제로 파는 것만 사고 나머지(손질한 재료 · 익힌 재료)는 직접 만드는 가장 싼 길 (경제 점검의 '사서 만들어 팔기'와 같은 셈, 가장 싼 재료).
     * 잔치 한 접시는 (블록을 만드는 값 − 돌려받는 것) ÷ 접시 수 + 그릇을 사는 값.
     */
    private static List<CookProfit> cookProfitInner(Loaded l) {
        List<CookProfit> out = new ArrayList<>();
        ShopData rest = l == null ? null : l.shops.get(Restaurant.ID);
        if (rest == null) {
            return out;
        }
        double dish = EconomyAudit.jobMax("dishSell");
        RecipeSolver.Config cfg = new RecipeSolver.Config();
        Map<String, Double> pcost = null;
        Map<String, List<RecipeSolver.Recipe>> makers = Map.of();
        if (l.scan != null && l.scan.env != null) {
            Map<String, Double> buy = new HashMap<>();
            for (ShopData d : l.shops.values()) {
                for (ShopData.Entry e : d.entries) {
                    if (e.buyable && e.price > 0 && isPlain(e.stack)) {
                        buy.merge(itemId(e.stack), (double) e.price, Math::min);
                    }
                }
            }
            RecipeSolver.setRefunds(refunds(l.prices, PricingConfig.get()));
            // 모든 중간 재료를 가장 싼 길로 (purchaseCosts 는 처음 값이 정해진 길을 다시 낮추지 않아, 가격표에 없는 KC 소를 채운 반죽을
            // F&C 반죽 · 닭 부위 · 당근 36.27 G 대신 FD 반죽 길 75.33 G 로 셈해 삼사가 손해로 보였다 — 실제로는 +73%).
            // 사서 만들어 불어나는 고리가 있으면 값이 내려가지만, 그런 길은 경제 점검(B)이 따로 막는다.
            pcost = RecipeSolver.purchaseCostsMin(buy, inGameRecipes(l.scan), l.scan.env, cfg, id -> true);
            makers = byOutput(l.scan, Set.of());
        }
        for (ShopData.Entry e : rest.entries) {
            if (!e.sellable || !isPlain(e.stack)) {
                continue;
            }
            String id = itemId(e.stack);
            Price p = l.prices.get(id);
            if (p == null) {
                continue;
            }
            double gets = ShopServer.sellUnitWith(l, e, e.sellUnit, 0, 0, dish, 0);
            double cost = makeCost(id, pcost, makers, l, cfg);
            String kind;
            double[] feast = lastFeastForTest.get(id);
            if (feast != null) {
                kind = p.cookEven > 0 ? KIND_FEAST : KIND_FEAST_PLAIN;
                double block = makeCost(lastFeastBlock.get(id), pcost, makers, l, cfg);
                cost = block > 0 && feast.length > 6 ? Math.max(0, block - feast[5]) / feast[1] + feast[6] : -1;
            } else if (p.cookEven > 0) {
                kind = KIND_EVEN;
            } else if (lastCookEvenMineral.contains(id)) {
                kind = KIND_MINERAL;
            } else if (lastSameAsForTest.containsKey(id)) {
                kind = KIND_FIXED;
                cost = -1;
            } else if (p.instant) {
                kind = KIND_TABLE;
            } else if (lastBakeCapForTest.containsKey(id) || l.bakeCapped.contains(id) || p.autoMin > 0) {
                kind = KIND_FURNACE;
            } else if (handCooked(l, e.stack)) {
                kind = KIND_TOOL;
            } else {
                kind = KIND_OTHER;
            }
            out.add(new CookProfit(id, kind, cost, gets, p.basis == null ? "" : p.basis));
        }
        return out;
    }

    /** 3.94.13 점검용: 이 음식을 만드는 가장 싼 길 — 값 셈 때(buyRoutes)와 지금 상점 기준(요리사 이익 목록)의 재료를 나란히. */
    public static String cookCostDiag(Loaded l, String id) {
        return cheapest(() -> {
            StringBuilder sb = new StringBuilder(id);
            try {
                BuyRoute b = buyRoutes(l).get(id);
                sb.append(" | pricing route ").append(b == null ? "-" : String.format(Locale.ROOT, "%.2f %s %s", b.cost(), b.recipe(), picksText(b.picks())));
                if (l.scan == null || l.scan.env == null) return sb.toString();
                Map<String, Double> buy = new HashMap<>();
                for (ShopData d : l.shops.values()) {
                    for (ShopData.Entry e : d.entries) {
                        if (e.buyable && e.price > 0 && isPlain(e.stack)) buy.merge(itemId(e.stack), (double) e.price, Math::min);
                    }
                }
                RecipeSolver.setRefunds(refunds(l.prices, PricingConfig.get()));
                Map<String, Double> pcost = RecipeSolver.purchaseCostsMin(buy, inGameRecipes(l.scan), l.scan.env, new RecipeSolver.Config(), x -> true);
                Map<String, Double> real = realSupply(l.prices);
                for (RecipeSolver.Recipe r : byOutput(l.scan, Set.of()).getOrDefault(id, List.of())) {
                    List<RecipeSolver.Pick> picks = new ArrayList<>();
                    double v = RecipeSolver.purchaseRequirement(r, id, pcost, l.scan.env, new RecipeSolver.Config(), picks);
                    sb.append(" | now ").append(r.id).append(String.format(Locale.ROOT, " %.2f ", v)).append(picksText(picks));
                    for (RecipeSolver.Pick pk : picks) {
                        sb.append(String.format(Locale.ROOT, " [%s buyNow=%s real=%s pcost=%.2f]", pk.item, buy.get(pk.item), real.get(pk.item), pcost.getOrDefault(pk.item, -1.0)));
                    }
                }
            } catch (Throwable t) {
                sb.append(" error ").append(t);
            }
            return sb.toString();
        });
    }

    private static String picksText(List<RecipeSolver.Pick> picks) {
        StringBuilder sb = new StringBuilder("(");
        for (RecipeSolver.Pick p : picks) sb.append(p.count).append(' ').append(p.item).append(", ");
        return sb.append(')').toString();
    }

    /** 이 물건을 가장 싸게 만드는 값 (재료를 사는 값, 마진 없음, 자유 조리법 빼고). 길이 없으면 -1. */
    private static double makeCost(String id, Map<String, Double> pcost, Map<String, List<RecipeSolver.Recipe>> makers, Loaded l, RecipeSolver.Config cfg) {
        if (id == null || pcost == null || l.scan == null || l.scan.env == null) {
            return -1;
        }
        double best = -1;
        for (RecipeSolver.Recipe r : makers.getOrDefault(id, List.of())) {
            if (r == null || r.type == null || isFlexRecipe(r)) {
                continue;
            }
            double v = RecipeSolver.purchaseRequirement(r, id, pcost, l.scan.env, cfg, null);
            if (v > 0.005 && (best < 0 || v < best)) {
                best = v;
            }
        }
        return best;
    }

    public static List<String> cookProfitLines(Loaded l) {
        List<CookProfit> rows = cookProfit(l);
        List<String> lines = new ArrayList<>();
        lines.add("# 요리사가 재료를 모두 상인에게서 사서 만들어 식당 주인에게 팔 때 (3.94.13 CK-7) — " + rows.size() + "가지");
        lines.add("# 재료를 산 값: 지금 상인이 파는 재료를 사서 가장 싸게 만드는 길 (반죽 · 다진 고기 · 익힌 베이컨처럼 상인이 팔지 않는 것은 직접 손질) · 받는 값: 요리사 +"
                + Math.round(EconomyAudit.jobMax("dishSell") * 100) + "% (한 개 " + Math.round(PricingConfig.get().dishBonusCap) + " G 까지) · 식당 덧값, 칭호 효과 없음");
        lines.add("# 조합대 (본전) = 재료를 산 값 그대로 (사용자 고름 「요리사만 본전」) · 조합대 (금, 그대로) = 금으로 만드는 것(황금 사과 · 당근 · 샐러드)은 재료를 그냥 판 값 · 화로 = 굽기로 끝나는 가장 싼 길 기준");
        Map<String, List<CookProfit>> by = new LinkedHashMap<>();
        for (String k : new String[]{KIND_TOOL, KIND_FURNACE, KIND_EVEN, KIND_FEAST, KIND_FEAST_PLAIN, KIND_MINERAL, KIND_TABLE, KIND_FIXED, KIND_OTHER}) {
            by.put(k, new ArrayList<>());
        }
        for (CookProfit r : rows) {
            by.computeIfAbsent(r.kind(), k -> new ArrayList<>()).add(r);
        }
        for (Map.Entry<String, List<CookProfit>> e : by.entrySet()) {
            List<CookProfit> list = e.getValue();
            if (list.isEmpty()) {
                continue;
            }
            List<Double> pct = new ArrayList<>();
            int loss = 0;
            for (CookProfit r : list) {
                if (r.cost() > 0) {
                    pct.add(r.pct());
                    if (r.gets() + 0.01 < r.cost()) loss++;
                }
            }
            java.util.Collections.sort(pct);
            lines.add(String.format(Locale.ROOT, "# %s %d가지%s", e.getKey(), list.size(), pct.isEmpty() ? ""
                    : String.format(Locale.ROOT, " — 이익 가운데 %+.0f%% · 가장 적은 것 %+.0f%% · 손해 %d가지", pct.get(pct.size() / 2), pct.get(0), loss)));
        }
        lines.add("# 갈래 | 아이템 | 재료를 산 값 | 요리사가 받는 값 | 이익 | 값의 근거");
        for (Map.Entry<String, List<CookProfit>> e : by.entrySet()) {
            List<CookProfit> list = new ArrayList<>(e.getValue());
            list.sort(Comparator.comparingDouble(CookProfit::pct));
            for (CookProfit r : list) {
                lines.add(String.format(Locale.ROOT, "%s | %s | %s | %.2f | %s | %s", r.kind(), r.item(), r.cost() > 0 ? String.format(Locale.ROOT, "%.2f", r.cost()) : "-",
                        r.gets(), r.cost() > 0 ? String.format(Locale.ROOT, "%+.0f%%", r.pct()) : "-", r.basis()));
            }
        }
        return lines;
    }

    /** 현재 적용된 가격표를 config/rtshop/export/ 에 내보낸다. */
    public static int export(Loaded loaded) throws Exception {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export");
        Files.createDirectories(dir);
        int total = 0;
        for (ShopData d : loaded.shops.values()) {
            StringBuilder sb = new StringBuilder();
            sb.append("# 상점: ").append(d.title).append(" (").append(d.id).append(")\n");
            sb.append("# 아이템 | 구매가 | 기본 매입가 | 구분 | 원가 | 가격 근거(레시피)\n");
            for (ShopData.Entry e : d.entries) {
                Price p = loaded.prices.get(key(e.stack));
                sb.append(String.format(Locale.ROOT, "%s%s | %s | %s | %s%s | %s | %s%n",
                        itemId(e.stack), isPlain(e.stack) ? "" : " " + e.stack.getTag(),
                        e.buyable ? Integer.toString(e.price) : "-",
                        e.sellable ? String.format(Locale.ROOT, "%.2f", e.sellUnit) : "-",
                        e.category, e.looseSell ? " (품질 반영)" : "",
                        p != null && p.cost >= 0 ? String.format(Locale.ROOT, "%.2f", p.cost) : "-",
                        p != null ? p.basis : ""));
                total++;
            }
            Files.writeString(dir.resolve(d.id + ".txt"), sb.toString(), StandardCharsets.UTF_8);
        }
        // 3.94.7 (CP-1): 재료를 그냥 판 값의 합으로 매입가를 내린 제작품
        StringBuilder cc = new StringBuilder("# 만들어 팔면 재료를 그냥 팔 때보다 많이 받던 제작품 — 매입가를 재료 값의 합으로 내림 (" + lastCraftCapLines.size() + "종)\n"
                + "# 아이템 원래 매입가→지금 매입가 (기준 조합법), 많이 내린 순. pricing.json 의 craftCap false = 끄기, craftMargin = 만든 수고비\n");
        for (String line : lastCraftCapLines) {
            cc.append(line).append('\n');
        }
        try {
            List<String> ex = craftCapExempt(loaded);
            cc.append("\n# 그대로 둔 것 (").append(ex.size()).append("종): 기준 광물(구분 mineral · 광석에서 나오는 것) · 매입가를 직접 적은 것은 내리지 않았습니다 (3.94.8 부터 상점 값의 절반에 사는 기본 재료는 내림).\n"
                    + "# 이 가운데 가공해서 팔면 재료보다 더 받는 것 — 값을 맞추려면 상점 파일에서 그 품목의 값(price · sellPrice)을 고칩니다. 전체 점검은 economy_audit.txt\n");
            for (String line : ex) {
                cc.append("- ").append(line).append('\n');
            }
        } catch (Throwable t) {
            cc.append("\n# 그대로 둔 것의 목록을 만들지 못했습니다: ").append(t).append('\n');
        }
        Files.writeString(dir.resolve("craft_cap.txt"), cc.toString(), StandardCharsets.UTF_8);
        // 3.94.7 (GA-5): 조합대로 만드는 음식 — 재료를 그냥 판 값의 합으로 매입가를 내린 것
        StringBuilder fc = new StringBuilder("# 조합대로 만드는 음식 — 매입가를 재료를 그냥 팔 때의 값으로 내림 (" + lastInstantCapLines.size() + "종)\n"
                + "# 아이템 원래 매입가→지금 매입가 (기준 조합법), 많이 내린 순. 식당 · 상점 판매가도 그 2배까지 내려감. pricing.json 의 instantSellCap false = 끄기\n");
        for (String line : lastInstantCapLines) {
            fc.append(line).append('\n');
        }
        Files.writeString(dir.resolve("food_cap.txt"), fc.toString(), StandardCharsets.UTF_8);
        // 3.94.13 (CK-7): 요리사가 재료를 모두 상인에게서 사서 만들어 식당에 팔 때의 값 · 잔치 한 접시
        try {
            List<String> cp = new ArrayList<>(cookProfitLines(loaded));
            if (!lastFeastLines.isEmpty()) {
                cp.add("");
                cp.add("# 잔치 블록의 한 접시 = 블록 매입가 ÷ 접시 수 + 그릇을 되판 값 (" + lastFeastLines.size() + "가지)");
                cp.addAll(lastFeastLines);
            }
            Files.writeString(dir.resolve("cook_profit.txt"), String.join("\n", cp) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] cook_profit.txt 를 쓰지 못했습니다", t);
        }
        // 3.94.8 (EC-1): 돈이 불어나는 길을 모두 찾는 경제 점검
        try {
            EconomyAudit.write(dir, EconomyAudit.run(loaded, net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer()));
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 경제 점검을 쓰지 못했습니다", t);
        }
        // 점검 보고서: 음식의 매입가가 재료 원가보다 낮은 경우가 있는지
        StringBuilder audit = new StringBuilder("# RT Shop 가격 점검\n");
        for (String n : loaded.notes) {
            audit.append("- ").append(n).append('\n');
        }
        int deficits = 0;
        for (Price p : loaded.prices.values()) {
            if (p.finished && p.cost >= 0 && isPlain(p.stack) && (p.stack.isEdible() || p.dynamicFood) && p.sellUnit + 1.0e-6 < p.cost) {
                audit.append(String.format(Locale.ROOT, "적자 가능: %s 매입가 %.2f < 원가 %.2f (%s)%n", itemId(p.stack), p.sellUnit, p.cost, p.basis));
                deficits++;
            }
        }
        audit.append("적자 가능 음식: ").append(deficits).append("종\n");
        List<String> buyLoss = purchaseDeficits(loaded);
        audit.append("\n# 재료를 모두 상점에서 사서 만들어 팔 때 손해인 조리법\n");
        for (String line : buyLoss) {
            audit.append(line).append('\n');
        }
        audit.append("재료를 사서 만들면 손해인 조리법: ").append(buyLoss.size()).append("개\n");
        List<String> spread = purchaseSpread(loaded);
        audit.append("\n# 같은 음식인데 조리법에 따라 재료비 차이가 큰 경우 (음식 | 매입가 | 가장 싼 조리법 재료비 | 조리법)\n");
        audit.append("# 매입가는 가장 비싼 조리법 기준이라, 싼 조리법으로 만들면 차액만큼 남습니다. 한쪽 조리법을 /rtshop recipes 에서 막으면 기준에서 빠집니다.\n");
        audit.append("# (Kaleidoscope Cookery 의 자유 조리법 flex_pot · flex_stockpot 은 따로 값을 매기므로 여기에 넣지 않습니다: pricing.json 의 flexDishPricing)\n");
        for (String line : spread) {
            audit.append(line).append('\n');
        }
        audit.append("재료비 차이가 큰 음식: ").append(spread.stream().filter(l -> l.contains("| 매입가 ")).count()).append("종\n");
        // 요리 재료로 쓰이는데 상점에서 사는 것보다 직접 만드는 편이 싼 품목: 사서 쓰면 차액만큼 손해를 본다
        audit.append("\n# 요리 재료 중 직접 만들면 더 싼 품목 (아이템 | 상점가 | 만드는 원가 | 조리법)\n");
        audit.append("# 음식값은 가장 싼 방법 기준으로 매겨지므로, 아래 품목을 상점에서 사서 재료로 쓰면 차액만큼 손해입니다.\n");
        Set<String> usedInFood = new HashSet<>();
        if (loaded.scan != null && loaded.scan.env != null) {
            Set<String> foods = new HashSet<>();
            for (Price p : loaded.prices.values()) {
                if (isPlain(p.stack) && (p.dynamicFood || p.stack.isEdible())) {
                    foods.add(itemId(p.stack));
                }
            }
            for (RecipeSolver.Recipe r : loaded.scan.recipes) {
                boolean makesFood = false;
                for (RecipeSolver.Out o : r.outputs) {
                    makesFood |= foods.contains(o.item);
                }
                if (!makesFood) {
                    continue;
                }
                for (RecipeSolver.Ing ing : r.ingredients) {
                    for (String alt : ing.alts) {
                        if (alt.startsWith("#")) {
                            usedInFood.addAll(loaded.scan.env.tagItems(alt.substring(1)));
                        } else {
                            usedInFood.add(alt);
                        }
                    }
                }
            }
        }
        int traps = 0;
        for (Price p : loaded.prices.values()) {
            if (p.buyableSomewhere && !p.dynamicFood && isPlain(p.stack) && p.cost >= 0 && p.price > p.cost + 1.0e-6
                    && usedInFood.contains(itemId(p.stack))) {
                audit.append(String.format(Locale.ROOT, "%s | %d | %.2f | %s%n", itemId(p.stack), p.price, p.cost,
                        loaded.solved == null ? "" : String.valueOf(loaded.solved.costRecipe.get(itemId(p.stack)))));
                traps++;
            }
        }
        audit.append("해당 품목: ").append(traps).append("종\n");
        if (loaded.solved != null && !loaded.solved.estimated.isEmpty()) {
            audit.append("\n# 가격표에 없어 추정가를 쓴 재료 (상점 파일에 가격을 적으면 더 정확해집니다)\n");
            loaded.solved.estimated.forEach((k, v) -> audit.append(String.format(Locale.ROOT, "%s = %.0f%n", k, v)));
        }
        if (loaded.scan != null && !loaded.scan.unparsedTypes.isEmpty()) {
            audit.append("\n# 해석하지 못한 레시피 종류 (종류 = 개수). 이 조리법으로 만드는 물건은 원가 계산에 반영되지 않습니다.\n");
            loaded.scan.unparsedTypes.forEach((k, v) -> audit.append(k).append(" = ").append(v).append('\n'));
        }
        Files.writeString(dir.resolve("audit.txt"), audit.toString(), StandardCharsets.UTF_8);
        return total;
    }
}
