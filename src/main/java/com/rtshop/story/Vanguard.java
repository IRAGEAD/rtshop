package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.land.LandManager;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 3.94.24 (RQ-2, 사용자 12-06 23:57 "퀘스트를 받으면 선두 무리가 나타나게 해줘."): 1장 「종이 울리면」(story_1_24)은 파괴수 1 · 변명자 4 를 잡으라는데
 * 그 몹은 바닐라에서 습격(레이드)에만 나오고(변명자는 맨션에도 — 그건 MansionIllagers 가 지움) 퀘스트가 불러내지도 않아, 흉조를 얻어 주민 마을에서 습격을 일으켜야만 했다.
 * <p>이제 그 퀘스트를 진행 중인 사람이 **마을(성 영역) 밖의 땅 위**에 서면 곁(동쪽을 먼저 본다, 14 ~ 22칸)에 선두 무리를 불러낸다 — 남은 처치 수만큼만.
 * 마을 안에서는 몬스터가 지워지므로(ZoneCreatures) 마을 안에서는 "마을을 나서면 나타난다"고 한 번 알린다.
 * <ul>
 * <li>가까이(64칸)에 다른 사람의 선두 무리가 살아 있으면 새로 부르지 않는다 (파티는 처치를 함께 채운다).</li>
 * <li>무리가 다 쓰러졌는데 처치가 모자라면 20초 뒤 남은 수만큼 다시. 주인이 30초 넘게 128칸 밖이면 치운다 (돌아오면 다시 나타남).</li>
 * <li>퀘스트를 마치거나 포기하거나 나가면 치운다. 서버가 꺼졌다 켜져 남은 것은 청크와 함께 불러올 때 지운다 (KEY 표시).</li>
 * <li>표시는 저장 자료(KEY)에만 적는다 — "rtshop" 꼬리표를 붙이면 마을이 그 몹을 남겨 두므로(ZoneCreatures.keep) 붙이지 않는다: 마을로 쫓아 들어오면 지워진다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Vanguard {
    private Vanguard() {
    }

    public static final Set<String> QUESTS = Set.of("story_1_24");
    public static final String KEY = "rtshop_vanguard_for";
    public static final int NEAR = 64, FAR = 128, COOLDOWN_TICKS = 20 * 20, AWAY_SECONDS = 30, MAX = 10, ZONE_MARGIN = 10;
    private static final int[] ANGLES = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};
    private static final int[] DISTANCES = {18, 14, 22};

    private static final Map<UUID, List<Mob>> LIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<UUID, Integer> AWAY = new HashMap<>();
    private static final Set<UUID> HINTED = new HashSet<>();
    /** 세는 것 (자체 점검 · 진단). */
    public static int spawned, cleaned, orphans;

    /** 이 사람이 아직 잡아야 하는 것: 엔티티 ID → 남은 수 (선두 무리 퀘스트를 진행 중일 때만). */
    public static Map<String, Integer> need(ServerPlayer p) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String id : QUESTS) {
            if (!QuestManager.isActive(p, id)) continue;
            QuestDef q = QuestManager.loaded().quests.get(id);
            int[] pr = QuestManager.progressOf(p, id);
            if (q == null || pr == null) continue;
            for (int i = 0; i < q.objectives.size() && i < pr.length; i++) {
                QuestDef.Objective o = q.objectives.get(i);
                if (o.type != QuestDef.Type.KILL || o.target == null || o.target.startsWith("#") || !o.target.contains(":")) continue;
                int left = o.count - pr[i];
                if (left > 0) out.merge(o.target, left, Integer::sum);
            }
        }
        return out;
    }

    /** 이 사람의 살아 있는 선두 무리 수. */
    public static int alive(UUID owner) {
        List<Mob> l = LIVE.get(owner);
        if (l == null) return 0;
        l.removeIf(m -> !m.isAlive() || m.isRemoved());
        return l.size();
    }

    public static boolean isVanguard(Entity e) {
        return e != null && e.getPersistentData().contains(KEY);
    }

    private static boolean anyNear(ServerPlayer p) {
        for (List<Mob> l : LIVE.values()) {
            for (Mob m : l) {
                if (m.isAlive() && !m.isRemoved() && m.level() == p.level() && m.distanceToSqr(p) <= (double) NEAR * NEAR) return true;
            }
        }
        return false;
    }

    /** 이 사람의 선두 무리를 치운다. 치운 수. */
    public static int dismiss(UUID owner) {
        AWAY.remove(owner);
        List<Mob> l = LIVE.remove(owner);
        if (l == null) return 0;
        int n = 0;
        for (Mob m : l) {
            if (!m.isAlive() || m.isRemoved()) continue;
            if (m.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.POOF, m.getX(), m.getY() + 1, m.getZ(), 12, 0.4, 0.6, 0.4, 0.01);
            m.discard();
            n++;
        }
        cleaned += n;
        return n;
    }

    private static void tell(ServerPlayer p, String ko, String en) {
        com.rtshop.notice.Notice.send(p, Component.literal(StoryText.pick(p, ko, en)).withStyle(ChatFormatting.GOLD));
    }

    /** 점검용: 이 사람의 기다림 · 알림 기록을 지운다. */
    public static void resetForTest(UUID owner) {
        LAST.remove(owner);
        AWAY.remove(owner);
        HINTED.remove(owner);
    }

    /** 매초: 불러낼 것이 있는지 · 치울 것이 있는지. */
    public static void update(ServerPlayer p) {
        UUID id = p.getUUID();
        Map<String, Integer> need = need(p);
        if (need.isEmpty()) {
            if (LIVE.containsKey(id)) dismiss(id);
            HINTED.remove(id);
            LAST.remove(id);
            return;
        }
        if (p.isSpectator() || p.isCreative() || !p.isAlive()) return;
        ServerLevel level = p.serverLevel();
        List<Mob> mine = LIVE.get(id);
        if (mine != null) {
            boolean close = false;
            for (Mob m : mine) {
                if (m.isAlive() && !m.isRemoved() && m.level() == level && m.distanceToSqr(p) <= (double) FAR * FAR) close = true;
            }
            if (close) {
                AWAY.remove(id);
                return;
            }
            if (alive(id) > 0 && AWAY.merge(id, 1, Integer::sum) < AWAY_SECONDS) return;   // 잠깐 물러난 것일 수 있다
            dismiss(id);
            LAST.put(id, level.getGameTime());
        }
        if (level.dimension() != Level.OVERWORLD || VoidGuard.guarded(level)) return;
        BlockPos at = p.blockPosition();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            if (HINTED.add(id)) tell(p, "난이도가 평화로움이라 잿빛 무리의 선두가 나타나지 않습니다.", "The Ashen Band's vanguard does not appear on Peaceful difficulty.");
            return;
        }
        if (LandManager.inCastleZone(level, at)) {
            if (HINTED.add(id)) tell(p, "잿빛 무리의 선두는 마을 밖 들판에 있습니다. 마을을 나서면 나타납니다.",
                    "The Ashen Band's vanguard is in the fields outside the town. Step outside and it will come.");
            return;
        }
        if (LandManager.landAt(level, at) != null || !level.canSeeSky(at.above())) return;
        if (anyNear(p)) return;
        Long last = LAST.get(id);
        if (last != null && level.getGameTime() - last < COOLDOWN_TICKS) return;
        BlockPos base = findBase(level, p);
        if (base == null) return;
        List<Mob> made = spawnAt(level, p, base, need);
        if (made.isEmpty()) return;
        LAST.put(id, level.getGameTime());
        tell(p, "잿빛 무리의 선두가 나타났습니다!", "The Ashen Band's vanguard is here!");
    }

    private static BlockPos surface(ServerLevel level, int x, int z) {
        BlockPos col = new BlockPos(x, 0, z);
        if (!level.hasChunkAt(col)) return null;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
    }

    /** 선두 무리가 설 만한 자리인가: 땅 위 · 물이 아님 · 파괴수가 들어갈 틈 · 마을(여유 10칸)과 남의 땅 밖 · 높이 차 10칸 안. */
    public static boolean fits(ServerLevel level, BlockPos spot, int nearY) {
        return whyNot(level, spot, nearY).isEmpty();
    }

    /** 설 수 없는 까닭 (설 수 있으면 빈 글) — 점검 · 진단용. */
    public static String whyNot(ServerLevel level, BlockPos spot, int nearY) {
        if (spot == null) return "chunk not loaded";
        if (Math.abs(spot.getY() - nearY) > 10) return "height " + spot.getY() + " vs " + nearY;
        if (!level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)) return "no solid ground at " + spot.getY();
        if (!level.getFluidState(spot).isEmpty() || !level.getFluidState(spot.below()).isEmpty()) return "water";
        if (!level.noCollision(EntityType.RAVAGER.getAABB(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5))) return "no room";
        for (int dx = -ZONE_MARGIN; dx <= ZONE_MARGIN; dx += ZONE_MARGIN) {
            for (int dz = -ZONE_MARGIN; dz <= ZONE_MARGIN; dz += ZONE_MARGIN) {
                if (LandManager.inCastleZone(level, spot.offset(dx, 0, dz))) return "town";
            }
        }
        return LandManager.landAt(level, spot) == null ? "" : "claimed land";
    }

    /** 점검 · 진단용: 이 사람 곁의 후보 자리마다 설 수 없는 까닭. */
    public static String explain(ServerLevel level, ServerPlayer p) {
        StringBuilder sb = new StringBuilder();
        for (int deg : ANGLES) {
            double rad = Math.toRadians(deg);
            BlockPos spot = surface(level, (int) Math.floor(p.getX() + Math.cos(rad) * DISTANCES[0]), (int) Math.floor(p.getZ() + Math.sin(rad) * DISTANCES[0]));
            sb.append(deg).append("°: ").append(whyNot(level, spot, p.blockPosition().getY())).append("; ");
        }
        return sb.toString();
    }

    /** 플레이어 곁에서 무리의 가운데 자리를 찾는다 (동쪽부터 둘러본다). 없으면 null. */
    public static BlockPos findBase(ServerLevel level, ServerPlayer p) {
        for (int dist : DISTANCES) {
            for (int deg : ANGLES) {
                double rad = Math.toRadians(deg);
                BlockPos spot = surface(level, (int) Math.floor(p.getX() + Math.cos(rad) * dist), (int) Math.floor(p.getZ() + Math.sin(rad) * dist));
                if (fits(level, spot, p.blockPosition().getY())) return spot;
            }
        }
        return null;
    }

    /** base 둘레에 need 만큼 불러낸다 (자리 검사는 findBase 가 한 것으로 본다). 불러낸 것들. */
    public static List<Mob> spawnAt(ServerLevel level, ServerPlayer p, BlockPos base, Map<String, Integer> need) {
        List<Mob> made = new ArrayList<>();
        int index = 0;
        for (Map.Entry<String, Integer> e : need.entrySet()) {
            ResourceLocation rl = ResourceLocation.tryParse(e.getKey());
            EntityType<?> type = rl == null || !ForgeRegistries.ENTITY_TYPES.containsKey(rl) ? null : ForgeRegistries.ENTITY_TYPES.getValue(rl);
            if (type == null) continue;
            for (int n = 0; n < e.getValue() && made.size() < MAX; n++, index++) {
                Entity raw = type.create(level);
                if (!(raw instanceof Mob mob)) {
                    if (raw != null) raw.discard();
                    continue;
                }
                BlockPos at = base;
                if (index > 0) {
                    double rad = Math.toRadians(index * 72.0);
                    BlockPos s = surface(level, base.getX() + (int) Math.round(Math.cos(rad) * 3), base.getZ() + (int) Math.round(Math.sin(rad) * 3));
                    if (s != null && Math.abs(s.getY() - base.getY()) <= 4 && level.getFluidState(s).isEmpty()
                            && level.noCollision(type.getAABB(s.getX() + 0.5, s.getY(), s.getZ() + 0.5))) at = s;
                }
                float yaw = (float) (Math.toDegrees(Math.atan2(p.getZ() - at.getZ(), p.getX() - at.getX())) - 90.0);
                mob.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
                try {
                    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
                } catch (Throwable t) {
                    RtShop.LOGGER.debug("[rtshop] vanguard finalize", t);
                }
                if (mob instanceof Vindicator && mob.getMainHandItem().isEmpty()) mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
                mob.setPersistenceRequired();
                mob.getPersistentData().putString(KEY, p.getUUID().toString());
                if (!level.addFreshEntity(mob)) {
                    mob.discard();
                    continue;
                }
                if (!p.isCreative() && !p.isSpectator()) mob.setTarget(p);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mob.getX(), mob.getY() + 1, mob.getZ(), 6, 0.3, 0.5, 0.3, 0.01);
                made.add(mob);
            }
        }
        if (!made.isEmpty()) {
            LIVE.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).addAll(made);
            spawned += made.size();
        }
        return made;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Vanguard.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side.isClient()) return;
        if (event.player instanceof ServerPlayer sp && sp.tickCount % 20 == 7) update(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Vanguard.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        dismiss(id);
        HINTED.remove(id);
        LAST.remove(id);
    }

    /** 서버가 꺼졌다 켜져 남은 선두 무리(주인을 모름): 청크와 함께 불러올 때 지운다 — 필요하면 다시 불러낸다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Vanguard.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.loadedFromDisk() || !isVanguard(event.getEntity())) return;
        event.setCanceled(true);
        orphans++;
    }

    @SubscribeEvent
    public static void onStop(ServerStoppingEvent event) {
        try {
            onStop$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Vanguard.onStop", rtshop$t);
        }
    }

    private static void onStop$safe(ServerStoppingEvent event) {
        LIVE.clear();
        LAST.clear();
        AWAY.clear();
        HINTED.clear();
    }
}
