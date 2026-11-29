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
        public boolean lichOnlyInStory = true, noOtherBosses = true, noSoulStar = true, noEternalNight = true;
    }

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
            if (c == null) {
                c = new Config();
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
        apply();
    }
}
