package com.rtshop.compat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.rtshop.RtShop;
import com.rtshop.story.StoryArena;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.90 (사용자 11-29 17:45 "bosses of mass destruction 모드의 night lich만 따로 빼서 카스로 변경 … 카스와 나머지 3마리와 관련된 모든 것들은
 * 자연에서 생성되지 않도록"): Bosses of Mass Destruction (BOMD-Forge 1.1.2) 은 이야기의 선장 카스(Night Lich)에만 쓴다.
 * <ul>
 * <li>리치는 기억의 문(StoryArena)이 세운 것만 세계에 들어온다 — 탑의 제단 · 명령 · 저장돼 있던 것은 막는다.</li>
 * <li>옵시딜리스 · 지옥의 건틀릿 · 공허의 꽃은 세계에 들어오지 못한다.</li>
 * <li>영혼의 별(리치의 탑을 찾고 리치를 부르는 물건)은 떨어지지도 던져지지도 않는다. 그 모드의 「언데드 50마리마다 영혼의 별」 도 끈다.</li>
 * <li>리치가 싸우는 동안 세계의 시간을 밤으로 묶는 설정(eternalNighttime)을 끈다.</li>
 * </ul>
 * 구조물(리치의 탑 등)은 structures.json 의 off, 조합법 · 전리품 · 상점은 item_policy.json 이 막는다. 여기 설정은 config/rtshop/bomd.json.
 * <p>3.90.2 (P-18, 사용자 11-30 02:18 "night lich를 제외한 bomd의 나머지 보스들을 낮은 확률로 야생에서 스폰되는 월드 보스로 … 기존처럼 제단에 상호작용하여 … 드랍템은 고가치 아이템들도"):
 * 옵시딜리스 · 지옥의 건틀릿 · 공허의 꽃은 <b>야생의 월드 보스</b>다 — 그 모드의 건축물이 드물게(간격 5배, structures.json 의 sets) 생기고,
 * 원래 방식대로 부른다 (옵시딜리스: 엔드의 제단에 엔더의 눈, 건틀릿: 네더 경기장의 봉인된 검은암을 캠, 공허의 꽃: 깊은 지하 동굴에 다가감).
 * 쓰러뜨리면 그 자리에 보상 한 벌 (답: Gold 수표 30,000 G + 희귀 보석 1 + 네더 보석 2 + 30% 강화 보호권 1). 그 모드의 아이템은 계속 막는다 (답 「계속 막기」).
 * 리치(선장 카스) · 영혼의 별 · 리치의 탑은 3.90 그대로.
 * <p>3.90.4 (Q-5, 사용자 11-30 09:38 "월드 보스에 대해선 인원별 보정, 보스 등장 연출 및 소개 글, 순위, 처치 시 알림을 모두 추가"):
 * 세 보스가 party.json 의 보스 목록에 들어간다 (인원별 보정 BossScale · 처치 인정 BossCredit · 순위 「보스 처치」 Ranks),
 * 등장 연출과 소개 글은 story.json (StoryConfig.defaults), 쓰러뜨리면 서버 전체 알림 (announceKill).
 * 그 모드의 설정 객체는 이름으로 찾는다 (없거나 모양이 바뀌었으면 그 줄만 건너뛰고 로그에 남긴다).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class BomdRules {
    private BomdRules() {
    }

    public static final String MOD = "bosses_of_mass_destruction";
    public static final String LICH = MOD + ":lich", SOUL_STAR = MOD + ":soul_star";
    public static final List<String> OTHER_BOSSES = List.of(MOD + ":obsidilith", MOD + ":gauntlet", MOD + ":void_blossom");

    public static final class Config {
        public String _help = "Bosses of Mass Destruction 은 이야기의 선장 카스(Night Lich)에만 씁니다. lichOnlyInStory: 리치는 기억의 문 보스전에서만 나옴. "
                + "noOtherBosses: 옵시딜리스 · 건틀릿 · 공허의 꽃은 세계에 나오지 않음. noSoulStar: 영혼의 별이 떨어지거나 던져지지 않음 (언데드 처치 보상도 끔). "
                + "noEternalNight: 리치가 싸우는 동안 시간을 밤으로 묶지 않음. 구조물은 structures.json 의 off, 조합법 · 전리품은 item_policy.json.";
        /** 파일의 판: 없음(0) = 3.90.0 / 3.90.1 의 파일 → 2 (3.90.2): noOtherBosses 를 한 번 false 로 (나머지 보스 = 월드 보스). */
        public int version;
        public boolean lichOnlyInStory = true, noOtherBosses = false, noSoulStar = true, noEternalNight = true;
        /** 3.90.2 (P-18): 월드 보스(옵시딜리스 · 건틀릿 · 공허의 꽃)를 쓰러뜨리면 그 자리에 떨어지는 보상 한 벌. */
        public boolean worldBossReward = true;
        public long rewardGold = 30000;
        public int rewardRareGems = 1, rewardNetherGems = 2;
        public double rewardGuardChance = 0.3;
        public String rewardGuardItem = "rtshop:enhance_guard_full";
        /** 3.90.4 (Q-5): 월드 보스를 쓰러뜨리면 서버 모두에게 알린다 (처치로 인정된 사람 이름과 함께). */
        public boolean announceKill = true;
        public String _help2 = "3.90.2: noOtherBosses=false 면 옵시딜리스 · 건틀릿 · 공허의 꽃은 야생의 월드 보스 (건축물 빈도는 structures.json 의 sets). "
                + "worldBossReward: 쓰러뜨리면 그 자리에 보상 한 벌 — rewardGold G 수표, 희귀 보석 rewardRareGems 개 · 네더 보석 rewardNetherGems 개 (enhance.json 의 gem_rare · gem_nether 에서 무작위), "
                + "rewardGuardChance 확률로 rewardGuardItem 1개. 플레이어가 잡았을 때만. "
                + "3.90.4: announceKill = 쓰러뜨리면 서버 전체 알림. 월드 보스의 인원별 보정 · 처치 인정 · 순위 기록은 party.json 의 bosses 목록에 들어 있어서 받는다 (등장 연출 · 소개 글은 story.json).";
    }

    public static final int VERSION = 2;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static Config config;
    /** 점검용: 막은 수 · 설정을 고친 결과 · 리치를 그냥 들여보내기. */
    public static volatile int blockedForTest;
    public static volatile String appliedForTest = "";
    public static volatile boolean allowForTest;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("bomd.json");
    }

    public static synchronized Config get() {
        if (config == null) {
            Config c = null;
            try {
                if (Files.exists(file())) c = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Config.class);
            } catch (Exception e) {
                RtShop.LOGGER.warn("[rtshop] bomd.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
            }
            if (c != null && upgrade(c)) {
                try {
                    Files.writeString(file(), GSON.toJson(c), StandardCharsets.UTF_8);
                    RtShop.LOGGER.info("[rtshop] bomd.json 을 새 판으로 고쳤습니다: 옵시딜리스 · 건틀릿 · 공허의 꽃 = 야생의 월드 보스.");
                } catch (Exception e) {
                    RtShop.LOGGER.warn("[rtshop] bomd.json 을 쓰지 못했습니다: {}", e.toString());
                }
            }
            if (c == null) {
                c = new Config();
                c.version = VERSION;
                try {
                    Files.createDirectories(file().getParent());
                    Files.writeString(file(), GSON.toJson(c), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    RtShop.LOGGER.warn("[rtshop] bomd.json 을 쓰지 못했습니다: {}", e.toString());
                }
            }
            config = c;
        }
        return config;
    }

    public static synchronized void reload() {
        config = null;
    }

    /** 3.90.2: 3.90.0 / 3.90.1 의 파일(판 번호 없음) — 나머지 보스를 월드 보스로 푼다 (보상 항목은 기본값으로 적힌다). 바뀌었으면 true. */
    public static boolean upgrade(Config c) {
        if (c.version >= VERSION) return false;
        c.noOtherBosses = false;
        c.version = VERSION;
        return true;
    }

    /** 점검용: 옛 파일의 글을 읽어 올린 결과. */
    public static Config upgradedForTest(String json) {
        Config c = GSON.fromJson(json, Config.class);
        upgrade(c);
        return c;
    }

    public static synchronized void setForTest(Config c) {
        config = c;
    }

    public static boolean loaded() {
        try {
            return ModList.get().isLoaded(MOD);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 이 엔티티는 세계에 들어오지 못하는가 (까닭, 들어와도 되면 null). */
    public static String refuse(Entity e) {
        Config c = get();
        if (e instanceof ItemEntity it) {
            ResourceLocation item = ForgeRegistries.ITEMS.getKey(it.getItem().getItem());
            return c.noSoulStar && item != null && SOUL_STAR.equals(item.toString()) ? "soul star item" : null;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id == null || !MOD.equals(id.getNamespace())) return null;
        String s = id.toString();
        if (c.noOtherBosses && OTHER_BOSSES.contains(s)) return "boss not used in the story";
        if (c.noSoulStar && SOUL_STAR.equals(s)) return "soul star";
        if (c.lichOnlyInStory && LICH.equals(s) && !allowForTest && !e.getTags().contains(StoryArena.BOSS_TAG)) return "lich outside the Memory Gate";
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BomdRules.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        String why;
        try {
            why = refuse(event.getEntity());
        } catch (Throwable t) {
            return;
        }
        if (why == null) return;
        event.setCanceled(true);
        blockedForTest++;
        if (LOGGED.add(why)) RtShop.LOGGER.info("[rtshop] Bosses of Mass Destruction: {} 은(는) 세계에 넣지 않습니다 ({})", event.getEntity().getType(), why);
    }

    /** 그 모드의 설정(메모리의 값)을 고친다: 영혼의 별 보상 끔 · 밤으로 묶기 끔. 결과: "absent" · "ok…" · 오류 글. */
    public static String apply() {
        if (!loaded()) return appliedForTest = "absent";
        Config c = get();
        StringBuilder out = new StringBuilder("ok");
        try {
            Object cfg = Class.forName("com.cerbon.bosses_of_mass_destruction.entity.BMDEntities").getField("mobConfig").get(null);
            Object lich = cfg.getClass().getField("lichConfig").get(cfg);
            if (c.noEternalNight) {
                lich.getClass().getField("eternalNighttime").setBoolean(lich, false);
                out.append(" night=off");
            }
            if (c.noSoulStar) {
                Object summon = lich.getClass().getField("summonMechanic").get(lich);
                summon.getClass().getField("isEnabled").setBoolean(summon, false);
                out.append(" soulStar=off");
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] Bosses of Mass Destruction 의 설정을 고치지 못했습니다 (모드 판이 달라졌을 수 있음): {}", t.toString());
            return appliedForTest = t.toString();
        }
        RtShop.LOGGER.info("[rtshop] Bosses of Mass Destruction: 이야기용 설정 적용 ({})", out);
        return appliedForTest = out.toString();
    }

    @SubscribeEvent
    public static void onServer(ServerAboutToStartEvent event) {
        try {
            onServer$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BomdRules.onServer", rtshop$t);
        }
    }

    private static void onServer$safe(ServerAboutToStartEvent event) {
        apply();
    }

    // ------------------------------------------------------------------ 3.90.2 (P-18) 월드 보스의 보상

    /** 이 엔티티는 월드 보스(옵시딜리스 · 건틀릿 · 공허의 꽃)인가. */
    public static boolean worldBoss(Entity e) {
        ResourceLocation id = e == null ? null : ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        return id != null && OTHER_BOSSES.contains(id.toString());
    }

    private static final Set<java.util.UUID> REWARDED = ConcurrentHashMap.newKeySet();
    public static volatile int rewardedForTest;

    /** 묶음(enhance.json 의 groups)에서 게임에 있는 보석 n 개를 무작위로. */
    private static void gems(List<net.minecraft.world.item.ItemStack> out, String group, int n, net.minecraft.util.RandomSource r) {
        if (n <= 0) return;
        List<net.minecraft.world.item.Item> have = new java.util.ArrayList<>();
        List<String> ids = com.rtshop.enhance.EnhanceConfig.get().groups.get(group);
        if (ids != null) {
            for (String id : ids) {
                ResourceLocation rl = ResourceLocation.tryParse(id);
                net.minecraft.world.item.Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
                if (it != null && it != net.minecraft.world.item.Items.AIR) have.add(it);
            }
        }
        if (have.isEmpty()) return;   // 그 보석 모드가 없다
        for (int i = 0; i < n; i++) out.add(new net.minecraft.world.item.ItemStack(have.get(r.nextInt(have.size()))));
    }

    /** 보상 한 벌 (수표는 서버 장부에 올린다). guardRoll = 강화 보호권 굴림 (0 ~ 1). */
    public static List<net.minecraft.world.item.ItemStack> reward(net.minecraft.server.MinecraftServer server, Config c, net.minecraft.util.RandomSource r, double guardRoll) {
        List<net.minecraft.world.item.ItemStack> out = new java.util.ArrayList<>();
        if (c.rewardGold > 0) {
            java.util.UUID id = java.util.UUID.randomUUID();
            com.rtshop.economy.EconomyData.get(server).setCheck(id, c.rewardGold);
            out.add(com.rtshop.item.CheckItem.create(id, c.rewardGold, "World Boss"));
        }
        gems(out, "gem_rare", c.rewardRareGems, r);
        gems(out, "gem_nether", c.rewardNetherGems, r);
        if (c.rewardGuardChance > 0 && guardRoll < c.rewardGuardChance) {
            ResourceLocation rl = ResourceLocation.tryParse(c.rewardGuardItem == null ? "" : c.rewardGuardItem);
            net.minecraft.world.item.Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
            if (it != null && it != net.minecraft.world.item.Items.AIR) out.add(new net.minecraft.world.item.ItemStack(it));
        }
        return out;
    }

    /** 월드 보스가 플레이어에게 쓰러졌다: 그 자리에 보상 한 벌을 떨어뜨린다 (보스마다 한 번). 떨어뜨린 개수. */
    public static int dropReward(net.minecraft.world.entity.LivingEntity boss, double guardRoll) {
        if (!(boss.level() instanceof net.minecraft.server.level.ServerLevel level) || !REWARDED.add(boss.getUUID())) return 0;
        Config c = get();
        if (!c.worldBossReward) return 0;
        int n = 0;
        for (net.minecraft.world.item.ItemStack s : reward(level.getServer(), c, boss.getRandom(), guardRoll)) {
            ItemEntity it = new ItemEntity(level, boss.getX(), boss.getY() + 0.5, boss.getZ(), s);
            it.setDefaultPickUpDelay();
            it.setGlowingTag(true);            // 넓은 싸움터에서 눈에 띄게
            it.setUnlimitedLifetime();          // 보스 연출이 긴 동안 사라지지 않게
            if (level.addFreshEntity(it)) n++;
        }
        rewardedForTest++;
        RtShop.LOGGER.info("[rtshop] 월드 보스 {} 처치 — 보상 {}개를 떨어뜨렸습니다 ({})", boss.getType(), n, boss.blockPosition());
        return n;
    }

    // ------------------------------------------------------------------ 3.90.4 (Q-5) 월드 보스 처치 알림

    /** 월드 보스의 이름 (언어 파일의 키). */
    public static final java.util.Map<String, String> WORLD_BOSS_NAMES = java.util.Map.of(
            MOD + ":obsidilith", "rtshop.boss.obsidilith", MOD + ":gauntlet", "rtshop.boss.gauntlet", MOD + ":void_blossom", "rtshop.boss.void_blossom");
    public static volatile int announcedForTest;
    private static final Set<java.util.UUID> ANNOUNCED = ConcurrentHashMap.newKeySet();

    public static net.minecraft.network.chat.Component bossName(Entity boss) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        String key = id == null ? null : WORLD_BOSS_NAMES.get(id.toString());
        return key == null ? boss.getType().getDescription() : net.minecraft.network.chat.Component.translatable(key);
    }

    /** 서버 전체 알림 글: 「월드 보스 %1$s 처치 — %2$s」 (who 가 비면 null). */
    public static net.minecraft.network.chat.Component slainMessage(Entity boss, List<? extends net.minecraft.world.entity.player.Player> who) {
        if (who == null || who.isEmpty()) return null;
        net.minecraft.network.chat.MutableComponent names = net.minecraft.network.chat.Component.empty();
        int shown = 0;
        for (net.minecraft.world.entity.player.Player p : who) {
            if (shown > 0) names.append(", ");
            names.append(p.getName());
            shown++;
        }
        return net.minecraft.network.chat.Component.translatable("rtshop.worldboss.slain",
                        bossName(boss).copy().withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), names.withStyle(net.minecraft.ChatFormatting.WHITE))
                .withStyle(net.minecraft.ChatFormatting.GOLD);
    }

    /** 월드 보스를 쓰러뜨렸다고 서버 모두에게 알린다 (보스마다 한 번). 알렸으면 true. */
    public static boolean announce(net.minecraft.world.entity.LivingEntity boss, List<? extends net.minecraft.world.entity.player.Player> who) {
        net.minecraft.server.MinecraftServer server = boss.getServer();
        if (server == null || !get().announceKill || !ANNOUNCED.add(boss.getUUID())) return false;
        net.minecraft.network.chat.Component msg = slainMessage(boss, who);
        if (msg == null) return false;
        com.rtshop.notice.Notice.broadcast(server, msg, false);
        announcedForTest++;
        return true;
    }

    /**
     * 월드 보스가 쓰러졌다: 서버 전체 알림(처치로 인정된 사람 이름) + 보상 한 벌.
     * LOW 에서 받는다 — 처치 인정 기록(BossCredit)은 LOWEST 에서 지워지므로 그 전에 읽어야 한다.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBossDeath(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        try {
            onBossDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BomdRules.onBossDeath", rtshop$t);
        }
    }

    private static void onBossDeath$safe(net.minecraftforge.event.entity.living.LivingDeathEvent event) {
        try {
            net.minecraft.world.entity.LivingEntity e = event.getEntity();
            if (e.level().isClientSide() || event.isCanceled() || !worldBoss(e)) return;
            net.minecraft.server.MinecraftServer server = e.getServer();
            net.minecraft.server.level.ServerPlayer hitter = server == null ? null : com.rtshop.pvp.Pvp.attackerOf(event.getSource(), server);
            boolean byPlayer = e.getKillCredit() instanceof net.minecraft.world.entity.player.Player || hitter != null;
            if (!byPlayer) return;   // 명령 · 낙사 등으로 사라진 것은 보상 없음
            try {
                List<net.minecraft.world.entity.player.Player> who = new java.util.ArrayList<>(com.rtshop.party.BossCredit.qualified(e, server));
                if (who.isEmpty()) {
                    if (hitter != null) who.add(hitter);
                    else if (e.getKillCredit() instanceof net.minecraft.world.entity.player.Player kp) who.add(kp);
                }
                announce(e, who);
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 월드 보스 처치 알림을 보내지 못했습니다: {}", t.toString());
            }
            dropReward(e, e.getRandom().nextDouble());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 월드 보스 보상을 떨어뜨리지 못했습니다: {}", t.toString());
        }
    }
}
