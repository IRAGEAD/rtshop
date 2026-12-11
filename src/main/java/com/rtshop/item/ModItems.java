package com.rtshop.item;

import com.rtshop.RtShop;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    private ModItems() {
    }

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, RtShop.MODID);

    /** 4.3.0 소서러 시련의 지팡이 셋 (시련 장비 — 시련 안에서만, 끝나면 사라짐). */
    public static final RegistryObject<Item> TRIAL_WAND_ARCANE = ITEMS.register("trial_wand_arcane",
            () -> new com.rtshop.growth.TrialWandItem(com.rtshop.growth.TrialWandItem.Spell.ARCANE, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TRIAL_WAND_FIRE = ITEMS.register("trial_wand_fire",
            () -> new com.rtshop.growth.TrialWandItem(com.rtshop.growth.TrialWandItem.Spell.FIRE, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TRIAL_WAND_ICE = ITEMS.register("trial_wand_ice",
            () -> new com.rtshop.growth.TrialWandItem(com.rtshop.growth.TrialWandItem.Spell.ICE, new Item.Properties().stacksTo(1)));

    /** Gold 수표: 우클릭하면 적힌 금액이 소지금에 들어온다. */
    public static final RegistryObject<Item> GOLD_CHECK = ITEMS.register("gold_check",
            () -> new CheckItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> FIRST_LAND_DEED = ITEMS.register("first_land_deed",
            () -> new DeedItem(DeedItem.Type.FIRST, new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> LAND_DEED = ITEMS.register("land_deed",
            () -> new DeedItem(DeedItem.Type.NORMAL, new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> LARGE_LAND_DEED = ITEMS.register("large_land_deed",
            () -> new DeedItem(DeedItem.Type.LARGE, new Item.Properties().stacksTo(16)));

    /** 구획 지팡이 (OP 전용): 칸 단위 모양의 구획 토지를 고른다. */
    public static final RegistryObject<Item> PLOT_WAND = ITEMS.register("plot_wand",
            () -> new PlotWandItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** 일일 출석 진행도 복구권. */
    public static final RegistryObject<Item> RESTORE_TICKET = ITEMS.register("attendance_restore_ticket",
            () -> new RestoreTicketItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** 뽑기 티켓: 종류(무기·펫·장신구) × 단계(일반·중급·고급). 주고받을 수 있다. 무기 티켓은 예전 이름 그대로. */
    public static final RegistryObject<Item> TICKET_NORMAL = ticket("gacha_ticket_normal", "weapon", 0);
    public static final RegistryObject<Item> TICKET_MID = ticket("gacha_ticket_mid", "weapon", 1);
    public static final RegistryObject<Item> TICKET_HIGH = ticket("gacha_ticket_high", "weapon", 2);
    public static final RegistryObject<Item> PET_TICKET_NORMAL = ticket("gacha_ticket_pet_normal", "pet", 0);
    public static final RegistryObject<Item> PET_TICKET_MID = ticket("gacha_ticket_pet_mid", "pet", 1);
    public static final RegistryObject<Item> PET_TICKET_HIGH = ticket("gacha_ticket_pet_high", "pet", 2);
    public static final RegistryObject<Item> ACC_TICKET_NORMAL = ticket("gacha_ticket_accessory_normal", "accessory", 0);
    public static final RegistryObject<Item> ACC_TICKET_MID = ticket("gacha_ticket_accessory_mid", "accessory", 1);
    public static final RegistryObject<Item> ACC_TICKET_HIGH = ticket("gacha_ticket_accessory_high", "accessory", 2);

    private static RegistryObject<Item> ticket(String id, String cat, int tier) {
        net.minecraft.world.item.Rarity r = tier == 2 ? net.minecraft.world.item.Rarity.RARE
                : tier == 1 ? net.minecraft.world.item.Rarity.UNCOMMON : net.minecraft.world.item.Rarity.COMMON;
        return ITEMS.register(id, () -> new TooltipItem(new Item.Properties().stacksTo(64).rarity(r), tier == 2,
                "item.rtshop.gacha_ticket.tip_" + cat, "item.rtshop.gacha_ticket.tip2"));
    }

    /** 주간 레이드: 참가 티켓(레이드 상인에게서 구매), 소환의 눈(입장하면 지급, 제단에 사용), 탈출권(입장하면 지급). */
    public static final RegistryObject<Item> RAID_TICKET = ITEMS.register("raid_ticket",
            () -> new TooltipItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE), false,
                    "item.rtshop.raid_ticket.tip1", "item.rtshop.raid_ticket.tip2"));
    public static final RegistryObject<Item> RAID_EYE = ITEMS.register("raid_eye",
            () -> new TooltipItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant(), true,
                    "item.rtshop.raid_eye.tip1", "item.rtshop.raid_eye.tip2"));
    public static final RegistryObject<Item> RAID_ESCAPE = ITEMS.register("raid_escape",
            () -> new RaidEscapeItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** 귀환권: 마을의 기준 자리로 돌아간다 (일반 = 가로 10000칸 안, 고급 = 어디서든·하루 5장). */
    public static final RegistryObject<Item> RETURN_TICKET = ITEMS.register("return_ticket",
            () -> new ReturnTicketItem(new Item.Properties().stacksTo(16), false));
    public static final RegistryObject<Item> RETURN_TICKET_PLUS = ITEMS.register("return_ticket_plus",
            () -> new ReturnTicketItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE), true));
    /** 3.96.0 (FB-1 메모 11): 이동 상인 호출권 — 마을 밖에서 쓰면 이동 상인이 5분 동안 곁에 온다 (shop/TravelMerchant). 잡화점 1,500 G. */
    public static final RegistryObject<Item> MERCHANT_CALL = ITEMS.register("merchant_call_ticket",
            () -> new MerchantCallItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));
    /** 3.96.0 (FB-1 메모 13): 종합 뽑기권 — 주간 순위 1위 보상. 우클릭하면 무기 · 펫 · 장신구 가운데 하나를 희귀 이상으로 (gacha/Gacha.useGrand). */
    public static final RegistryObject<Item> GACHA_TICKET_GRAND = ITEMS.register("gacha_ticket_grand",
            () -> new GrandTicketItem(new Item.Properties().stacksTo(64).rarity(net.minecraft.world.item.Rarity.EPIC)));
    /** 3.84: 성 이동권 — 마을 안에서 성으로 (성 곁이면 분수 광장으로). */
    public static final RegistryObject<Item> CASTLE_PASS = ITEMS.register("castle_pass",
            () -> new TravelTicketItem(new Item.Properties().stacksTo(64), TravelTicketItem.Kind.CASTLE));
    /** 3.84: 귀가권 — 내 침대 → 내 토지 → 분수 광장. */
    public static final RegistryObject<Item> HOME_TICKET = ITEMS.register("home_ticket",
            () -> new TravelTicketItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON), TravelTicketItem.Kind.HOME));
    /** 3.90: 보스 재도전권 — 이야기 보스와 싸우다 쓰러진 뒤 10분 안에 쓰면 그 보스 구역으로 (story/BossRetry). 잡화점 15,000 G. */
    public static final RegistryObject<Item> BOSS_RETRY = ITEMS.register("boss_retry_ticket",
            () -> new BossRetryItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));
    /**
     * 3.86 (사용자 11-29 M-50 "티켓 판매원이 카지노 칩을 판매하도록" · M-57 "카지노의 환전소(카지노 칩 -> 골드)추가"): 카지노 칩.
     * 티켓 판매원이 1,000 G 에 팔고, 티켓 판매원 · 카지노 환전소가 900 G 에 사 준다 (수수료 10%). 카지노 게임(MineVegas)은 이 칩만 베팅으로 받는다
     * (data/roulettecasino/tags/items/bets · not_bets). 만들거나 줍는 길은 없다.
     */
    public static final RegistryObject<Item> CASINO_CHIP = ITEMS.register("casino_chip",
            () -> new TooltipItem(new Item.Properties().stacksTo(64).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false,
                    "item.rtshop.casino_chip.tip1", "item.rtshop.casino_chip.tip2"));

    /** 이야기 물건: 서장에서 꿈속의 기사가 건네는 불씨 (버릴 수 있지만 끝까지 필요하다). */
    public static final RegistryObject<Item> UNDYING_EMBER = ITEMS.register("undying_ember",
            () -> new StoryItem(new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC), true, 3));
    /** 잿빛 연대기의 찢긴 페이지. */
    public static final RegistryObject<Item> CHRONICLE_PAGE = ITEMS.register("chronicle_page",
            () -> new StoryItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false, 2));
    /** 프로스트모가 품고 있던 얼음 결정 (불을 잠재우는 얼음). */
    public static final RegistryObject<Item> FROST_HEART = ITEMS.register("frost_heart",
            () -> new StoryItem(new Item.Properties().stacksTo(4).rarity(net.minecraft.world.item.Rarity.RARE), true, 2));
    /** 스킬라의 단서 (단서 ID 는 NBT, 이름·설명은 config/rtshop/scylla.json). */
    public static final RegistryObject<Item> SCYLLA_CLUE = ITEMS.register("scylla_clue",
            () -> new ClueItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));
    /** 수도회 견습 서약서 (1장 증표). */
    public static final RegistryObject<Item> OATH_SCROLL = ITEMS.register("oath_scroll",
            () -> new StoryItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false, 2));

    /** 해독제: 독·시듦·허기를 없앤다. */
    public static final RegistryObject<Item> ANTIDOTE = ITEMS.register("antidote", () -> new AntidoteItem(new Item.Properties().stacksTo(16)));

    // ---- 이야기 물건 (2판 스토리) ----
    public static final RegistryObject<Item> MOTHER_JOURNAL = story("mother_journal", 1, net.minecraft.world.item.Rarity.RARE, true, 3);
    public static final RegistryObject<Item> GREY_COIN = story("grey_coin", 16, net.minecraft.world.item.Rarity.UNCOMMON, false, 2);
    public static final RegistryObject<Item> OLD_EXPEDITION_MAP = story("old_expedition_map", 1, net.minecraft.world.item.Rarity.RARE, false, 3);
    public static final RegistryObject<Item> EXPEDITION_TAG = story("expedition_tag", 12, net.minecraft.world.item.Rarity.UNCOMMON, false, 2);
    public static final RegistryObject<Item> BROKEN_SUN_MASK = story("broken_sun_mask", 1, net.minecraft.world.item.Rarity.RARE, true, 3);
    public static final RegistryObject<Item> CREW_NAME_TAG = story("crew_name_tag", 16, net.minecraft.world.item.Rarity.UNCOMMON, false, 2);
    public static final RegistryObject<Item> FROZEN_LOGBOOK = story("frozen_logbook", 1, net.minecraft.world.item.Rarity.RARE, true, 3);
    public static final RegistryObject<Item> GREY_ASH = story("grey_ash", 1, net.minecraft.world.item.Rarity.EPIC, true, 3);
    public static final RegistryObject<Item> MEMORY_SHARD = story("memory_shard", 8, net.minecraft.world.item.Rarity.RARE, true, 2);
    public static final RegistryObject<Item> CHRONICLE_LAST_PAGE = story("chronicle_last_page", 1, net.minecraft.world.item.Rarity.EPIC, true, 3);
    /** 4.5.0 (5단계 이야기): 주인공이 목에 건 나무 패 (낚싯바늘과 물결 무늬) · 소금 곶 고아원 원장의 편지 묶음 (읽을거리). */
    public static final RegistryObject<Item> WOODEN_TOKEN = story("wooden_token", 1, net.minecraft.world.item.Rarity.UNCOMMON, false, 2);
    public static final RegistryObject<Item> MATRON_LETTER = story("matron_letter", 1, net.minecraft.world.item.Rarity.UNCOMMON, false, 2);
    /** 4.8.0 (5단계 이야기 · 4장): 다리 끝에서 장로가 건넨 곶의 마을 명부의 끝 장 — 「갓난아이 하나. 곶 끝 집.」 (읽을거리). */
    public static final RegistryObject<Item> NAMELESS_LIST = story("nameless_list", 1, net.minecraft.world.item.Rarity.RARE, false, 2);
    /** 4.9.0 (5단계 이야기 · 종장): 레아의 할아버지 게르트가 평생 봉한 채 지닌 편지 — 곶 끝 집의 아라가 「이 아이를 맞는 이에게」 쓴 것 (읽을거리, 이사벨이 옮겨 적은 것). */
    public static final RegistryObject<Item> MOTHERS_LETTER = story("mothers_letter", 1, net.minecraft.world.item.Rarity.EPIC, false, 2);
    /** 4.5.0 습격 전리품 상자 (기습 습격 1 ~ 3위 — world/AmbushChestItem). */
    public static final RegistryObject<Item> AMBUSH_CHEST = ITEMS.register("ambush_chest",
            () -> new com.rtshop.world.AmbushChestItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));
    /** 조사대 나침반: 진행 중인 퀘스트가 찾는 구조물 쪽을 가리킨다 (제작하거나 비싸게 산다). */
    public static final RegistryObject<Item> SURVEY_COMPASS = ITEMS.register("survey_compass",
            () -> new SurveyCompassItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    /** 조사대 도감: 마주친 몹·잡은 몹·손에 넣은 장비가 적힌다 (story/Codex). 처음 들어올 때 한 권 받고, 잃어버리면 잡화점에서 다시 산다. */
    public static final RegistryObject<Item> CODEX = ITEMS.register("codex",
            () -> new CodexItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false));

    /** 조사대 안내서(가이드북): 모드팩의 시스템과 쓰는 법을 갈래별로 적은 책 (story/Guide). */
    public static final RegistryObject<Item> GUIDEBOOK = ITEMS.register("guidebook",
            () -> new CodexItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), true));

    /** 조사 수첩 (3.75.0): 살펴본 흔적이 적힌 수첩. 처음 들어올 때(예전부터 하던 사람은 다음에 들어올 때) 한 권 받고, 잃어버리면 잡화점에서 다시 산다. */
    public static final RegistryObject<Item> SURVEY_NOTEBOOK = ITEMS.register("survey_notebook",
            () -> new CodexItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON), CodexItem.NOTEBOOK));

    /** 무기 설명서: 특수기가 있는 무기를 처음 얻으면 한 권씩 받는다. 우클릭하면 그 무기의 사용법이 펼쳐진다. */
    public static final RegistryObject<Item> WEAPON_MANUAL = ITEMS.register("weapon_manual",
            () -> new WeaponManualItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    private static RegistryObject<Item> story(String id, int stack, net.minecraft.world.item.Rarity r, boolean foil, int lines) {
        return ITEMS.register(id, () -> new StoryItem(new Item.Properties().stacksTo(stack).rarity(r), foil, lines));
    }

    /** 뽑기 조각: 뽑은 아이템을 분해하면 나오고, 모아서 원하는 아이템과 바꾼다. */
    public static final RegistryObject<Item> SHARD = ITEMS.register("gacha_shard",
            () -> new TooltipItem(new Item.Properties().stacksTo(64), false, "item.rtshop.gacha_shard.tip"));
    /** 펫 소환권 (뽑기에서 나오는 펫). */
    public static final RegistryObject<Item> PET_SUMMON = ITEMS.register("pet_summon",
            () -> new PetSummonItem(new Item.Properties().stacksTo(1)));

    /** 강화 모루 (블록). */
    public static final RegistryObject<Item> ENHANCE_ANVIL = ITEMS.register("enhance_anvil",
            () -> new net.minecraft.world.item.BlockItem(com.rtshop.enhance.ModEnhance.ANVIL.get(),
                    new Item.Properties().rarity(net.minecraft.world.item.Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.enhance_anvil.tip1").withStyle(net.minecraft.ChatFormatting.GRAY));
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.enhance_anvil.tip2").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
    /** 강화 보호권: 강화 모루 위, 장비 옆 칸에 함께 올려 두면 그 강화 1번에 한 장이 쓰인다 (결과와 상관없이 소모). 손에 들고 우클릭하면 쓰는 법만 알려 준다. */
    public static final RegistryObject<Item> GUARD_DAMAGE = ITEMS.register("enhance_guard_damage",
            () -> new com.rtshop.enhance.GuardItem(new Item.Properties().stacksTo(64).rarity(net.minecraft.world.item.Rarity.UNCOMMON), false,
                    com.rtshop.enhance.Enhance.Guard.DAMAGE, "item.rtshop.enhance_guard_damage.tip", "item.rtshop.enhance_guard.tip"));
    public static final RegistryObject<Item> GUARD_DESTROY = ITEMS.register("enhance_guard_destroy",
            () -> new com.rtshop.enhance.GuardItem(new Item.Properties().stacksTo(64).rarity(net.minecraft.world.item.Rarity.RARE), false,
                    com.rtshop.enhance.Enhance.Guard.DESTROY, "item.rtshop.enhance_guard_destroy.tip", "item.rtshop.enhance_guard.tip"));
    public static final RegistryObject<Item> GUARD_FULL = ITEMS.register("enhance_guard_full",
            () -> new com.rtshop.enhance.GuardItem(new Item.Properties().stacksTo(64).rarity(net.minecraft.world.item.Rarity.EPIC), true,
                    com.rtshop.enhance.Enhance.Guard.FULL, "item.rtshop.enhance_guard_full.tip", "item.rtshop.enhance_guard.tip"));

    /** 조합 증서 (3.72.0): 조합 · 주 수 · 일련번호는 NBT. 은행원(증권 창구)에게서 사고 되판다. */
    public static final RegistryObject<Item> STOCK_CERTIFICATE = ITEMS.register("stock_certificate",
            () -> new StockCertificateItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    /** 히든 직업의 도구 (3.76.0): 위조 도구 꾸러미(위조자) · 감정 돋보기(조사관). 숨은 퀘스트의 보상으로만 얻는다 (상점에 없음). */
    public static final RegistryObject<Item> FORGER_KIT = ITEMS.register("forger_kit",
            () -> new ForgeryToolItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE), ForgeryToolItem.KIT));
    public static final RegistryObject<Item> APPRAISAL_LOUPE = ITEMS.register("appraisal_loupe",
            () -> new ForgeryToolItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE), ForgeryToolItem.LOUPE));

    /** 조합 시세판 (블록, 3.72.0): 우클릭하면 시세판. */
    public static final RegistryObject<Item> STOCK_BOARD = ITEMS.register("stock_board",
            () -> new net.minecraft.world.item.BlockItem(com.rtshop.enhance.ModEnhance.STOCK_BOARD.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.stock_board.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** 리더보드 「불씨의 비석」 (블록, 3.90): 놓으면 가로 2칸 · 높이 3칸. 운영자가 광장에 세운다 (상점에 없음). */
    public static final RegistryObject<Item> LEADERBOARD = ITEMS.register("leaderboard",
            () -> new net.minecraft.world.item.BlockItem(com.rtshop.enhance.ModEnhance.LEADERBOARD.get(), new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.leaderboard.tip1").withStyle(net.minecraft.ChatFormatting.GRAY));
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.leaderboard.tip2").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    /** 플레이어 상점 진열대 (블록). */
    public static final RegistryObject<Item> PLAYER_SHOP = ITEMS.register("player_shop",
            () -> new net.minecraft.world.item.BlockItem(com.rtshop.enhance.ModEnhance.PSHOP.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.level.Level level,
                                            java.util.List<net.minecraft.network.chat.Component> tip, net.minecraft.world.item.TooltipFlag flag) {
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.player_shop.tip1").withStyle(net.minecraft.ChatFormatting.GRAY));
                    tip.add(net.minecraft.network.chat.Component.translatable("block.rtshop.player_shop.tip2").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });
}
