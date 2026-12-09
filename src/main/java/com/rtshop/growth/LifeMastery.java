package com.rtshop.growth;

import com.rtshop.RtShop;
import com.rtshop.job.Jobs;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 4.3.1 생활 직업의 끝 솜씨 — Lv 30 이 되면 「장인」 (사용자 12-09 낮 답 Q, 모두 추천안):
 * 농부 「풍년의 낫」 = 다 자란 작물을 오른쪽 클릭으로 거두면 둘레 3×3 의 다 자란 작물도 함께 (다시 심기도 — FarmEvents.harvestArea, 웅크리면 하나만) ·
 * 어부 「바다의 눈」 = 찌가 물기까지의 기다림 −30% · 광부 「한 번에 캐기」 = 붙어 있는 같은 광석을 모두 8개까지 함께 (웅크리면 끔) ·
 * 요리사 「잔칫상」 = 그 요리사가 만든 음식의 효과 시간 두 배 (요리사 음식의 1.5배 대신, 파는 값은 그대로 — CookMade.FEAST · FoodScale).
 * 이름은 「장인 농부」 꼴 (직업 화면 · 가방의 직업 딱지 · 스킬 트리 — Promotion.displayName).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class LifeMastery {
    private LifeMastery() {
    }

    public static final String[] JOBS = {"farmer", "fisher", "miner", "cook"};
    public static final int HARVEST_RADIUS = 1, VEIN_MAX = 8;
    public static final double SEA_EYE = 0.30, FEAST_TIME = 2.0;

    /** 점검용: 가짜 플레이어도 장인 솜씨를 쓴다 (기계 — 배치기 · 채굴기 — 는 쓰지 않음). */
    public static boolean fakeForTest;

    public static boolean has(String job) {
        for (String j : JOBS) if (j.equals(job)) return true;
        return false;
    }

    /** 그 생활 직업의 장인인가 (지금 생활 직업이고 Lv 30). */
    public static boolean master(ServerPlayer p, String job) {
        if (p == null || p instanceof FakePlayer && !fakeForTest || job == null || !has(job)) return false;
        return job.equals(Jobs.entry(p).life) && Growth.level(p, job) >= Growth.MAX_LEVEL;
    }

    /** 화면에 쓰는 생활 직업 이름: 장인이면 「장인 농부」 (그 직업의 Lv 30 — 지금 직업이 아니어도). */
    public static String displayName(ServerPlayer p, String job, String base) {
        if (p == null || !has(job) || Growth.level(p, job) < Growth.MAX_LEVEL) return base;
        return com.rtshop.story.StoryText.t(p, "장인") + " " + base;
    }

    /** 끝 솜씨의 설명 (직업 화면 · Lv 30 알림). */
    public static String skill(String job, boolean en) {
        return switch (job == null ? "" : job) {
            case "farmer" -> en ? "'Bountiful Sickle': harvesting a ripe crop with right-click also reaps the ripe crops in the 3×3 around it (replanted too; sneak to take one)"
                    : "「풍년의 낫」: 다 자란 작물을 오른쪽 클릭으로 거두면 둘레 3×3 의 다 자란 작물도 함께 (다시 심기도, 웅크리면 하나만)";
            case "fisher" -> en ? "'Eye of the Sea': fish bite 30% sooner" : "「바다의 눈」: 찌가 물기까지 30% 빨라짐";
            case "miner" -> en ? "'One Swing': connected ore of the same kind comes out together, up to 8 blocks (sneak to mine one)"
                    : "「한 번에 캐기」: 붙어 있는 같은 광석을 8개까지 함께 캠 (웅크리면 하나만)";
            case "cook" -> en ? "'Feast': food effects of the dishes you make last twice as long (same price)" : "「잔칫상」: 만든 음식의 효과 시간 두 배 (값은 그대로)";
            default -> "";
        };
    }

    /** 직업 설명의 한 줄 (그 직업이 아니면 ""). */
    public static String describe(String job, boolean en) {
        String k = skill(job, en);
        return k.isEmpty() ? "" : (en ? "Lv 30 Master — " : "Lv 30 장인 — ") + k;
    }

    // ------------------------------------------------------------------ 어부 「바다의 눈」

    private static Field lured, hooked;
    private static boolean fieldsTried;
    private static final Map<UUID, Double> SEA = new HashMap<>();

    /**
     * FishingHook 의 기다리는 시간 칸 (timeUntilLured · timeUntilHooked). 개발 환경은 이름으로, 실제 게임(SRG 이름)은 소스의 차례로 —
     * 인스턴스 int (final 아님) 다섯 = outOfWaterTime · life · nibble · timeUntilLured · timeUntilHooked. 다섯이 아니면 (다른 모드가 칸을 더함) 쓰지 않는다.
     */
    public static synchronized boolean fishFields() {
        if (fieldsTried) return lured != null && hooked != null;
        fieldsTried = true;
        try {
            try {
                lured = FishingHook.class.getDeclaredField("timeUntilLured");
                hooked = FishingHook.class.getDeclaredField("timeUntilHooked");
            } catch (NoSuchFieldException e) {
                List<Field> ints = new ArrayList<>();
                for (Field f : FishingHook.class.getDeclaredFields()) {
                    int m = f.getModifiers();
                    if (f.getType() == int.class && !Modifier.isStatic(m) && !Modifier.isFinal(m)) ints.add(f);
                }
                if (ints.size() == 5) {
                    lured = ints.get(3);
                    hooked = ints.get(4);
                }
            }
            if (lured != null && hooked != null) {
                lured.setAccessible(true);
                hooked.setAccessible(true);
            } else {
                lured = hooked = null;
                RtShop.LOGGER.warn("[rtshop] 어부 「바다의 눈」: 낚싯찌의 기다리는 시간 칸을 찾지 못해 쓰지 않습니다.");
            }
        } catch (Throwable t) {
            lured = hooked = null;
            RtShop.LOGGER.warn("[rtshop] 어부 「바다의 눈」을 켜지 못했습니다: {}", t.toString());
        }
        return lured != null && hooked != null;
    }

    public static int luredForTest(FishingHook h) {
        try {
            return fishFields() ? lured.getInt(h) : -1;
        } catch (IllegalAccessException e) {
            return -1;
        }
    }

    public static int hookedForTest(FishingHook h) {
        try {
            return fishFields() ? hooked.getInt(h) : -1;
        } catch (IllegalAccessException e) {
            return -1;
        }
    }

    public static void setWaitForTest(FishingHook h, int lure, int hook) {
        try {
            if (!fishFields()) return;
            lured.setInt(h, lure);
            hooked.setInt(h, hook);
        } catch (IllegalAccessException ignored) {
        }
    }

    /**
     * 찌 하나의 한 틱: 기다림을 30% 줄인다 (빠르기 1 / 0.7 배 — 틱마다 0.43 틱만큼 더 흐르게). 물고기가 다가오는 중이면 그 시간을, 아니면 물고기를 기다리는 시간을
     * 하나 더 줄인다 (1 아래로는 내리지 않아 넘어가는 것은 게임이 한다). 줄였으면 true.
     */
    public static boolean seaEye(ServerPlayer p, FishingHook h) {
        if (!fishFields()) return false;
        double acc = SEA.getOrDefault(p.getUUID(), 0.0) + SEA_EYE / (1.0 - SEA_EYE);
        if (acc < 1.0) {
            SEA.put(p.getUUID(), acc);
            return false;
        }
        SEA.put(p.getUUID(), acc - 1.0);
        try {
            int hk = hooked.getInt(h);
            if (hk > 1) {
                hooked.setInt(h, hk - 1);
                return true;
            }
            if (hk <= 0) {
                int lu = lured.getInt(h);
                if (lu > 1) {
                    lured.setInt(h, lu - 1);
                    return true;
                }
            }
        } catch (IllegalAccessException ignored) {
        }
        return false;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LifeMastery.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            FishingHook h = p.fishing;
            if (h == null || !h.isAlive() || !master(p, "fisher")) continue;
            seaEye(p, h);
        }
    }

    // ------------------------------------------------------------------ 광부 「한 번에 캐기」

    private static boolean veining;
    public static int veinForTest;

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreak(BlockEvent.BreakEvent event) {
        try {
            onBreak$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LifeMastery.onBreak", rtshop$t);
        }
    }

    private static void onBreak$safe(BlockEvent.BreakEvent event) {
        if (veining || event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer p) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockState st = event.getState();
        if (!st.is(Tags.Blocks.ORES) || p.isShiftKeyDown() || p.isCreative() || !master(p, "miner") || !p.hasCorrectToolForDrops(st)) return;
        List<BlockPos> more = vein(level, event.getPos(), st, VEIN_MAX - 1);
        if (more.isEmpty()) return;
        veining = true;
        try {
            for (BlockPos n : more) {
                if (p.getMainHandItem().isEmpty()) break;   // 도구가 부서졌다
                if (p.gameMode.destroyBlock(n)) veinForTest++;   // 보통 캐기와 같게: 땅 보호 · 전리품 · 경험치 · 도구 닳음 · 광부 경험치
            }
        } finally {
            veining = false;
        }
    }

    /** 처음 칸에 이어 붙은 같은 광석 (둘레 26칸씩 퍼져, 처음 칸을 빼고 많아야 n 개). 같은 광석 = 같은 갈래 (forge:ores/iron — 심층암 철도) 또는 같은 블록. */
    public static List<BlockPos> vein(Level level, BlockPos start, BlockState st, int n) {
        TagKey<Block> kind = oreKind(st);
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        seen.add(start);
        Deque<BlockPos> q = new ArrayDeque<>();
        q.add(start);
        while (!q.isEmpty() && out.size() < n) {
            BlockPos c = q.poll();
            for (int dx = -1; dx <= 1 && out.size() < n; dx++) {
                for (int dy = -1; dy <= 1 && out.size() < n; dy++) {
                    for (int dz = -1; dz <= 1 && out.size() < n; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos x = c.offset(dx, dy, dz);
                        if (!seen.add(x)) continue;
                        BlockState s = level.getBlockState(x);
                        if (kind != null ? s.is(kind) : s.is(st.getBlock())) {
                            out.add(x);
                            q.add(x);
                        }
                    }
                }
            }
        }
        return out;
    }

    /** 그 광석의 갈래 태그 (forge:ores/…), 없으면 null. */
    static TagKey<Block> oreKind(BlockState st) {
        return st.getTags().filter(t -> "forge".equals(t.location().getNamespace()) && t.location().getPath().startsWith("ores/")).findFirst().orElse(null);
    }
}
