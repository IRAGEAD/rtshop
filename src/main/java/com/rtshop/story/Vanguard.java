package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.land.LandManager;
import com.rtshop.quest.QuestData;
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
 * <p>4.9.6 (사용자 12-12 20:36 「잿빛 무리가 제대로 나오지 않아. 이런 형식의 퀘스트에 이런 문제가 없도록 해줘」):
 * <ul>
 * <li>나타나지 않던 까닭: 플레이어가 하늘을 못 보면(나무 아래 · 건물 안) · 남의 땅 위면 · 둘레 36자리가 나무 · 물 · 비탈로 막히면 아무 말 없이 건너뛰었다.
 *     → 나무 아래도 땅 위로 친다, 자리를 더 넓게(거리 6가지 × 16방향) 찾고, 땅 위에서 못 찾거나 지붕 아래면 같은 층에서 찾는다 (건물 · 맨션 안),
 *     그래도 없으면 1분에 한 번 까닭을 알린다 (남의 땅 · 자리 없음).</li>
 * <li>같은 형식의 퀘스트: 습격 · 맨션에서만 나오는 우민 (파괴수 · 변명자 · 약탈자) 을 잡으라는 목표는 모두 불러낸다 (SUMMONED) — 1장 「깃발에 적힌 노래」의
 *     잿빛 무리 (전초기지의 약탈자, 전초기지 곁에서), 숨은 이야기 「천 번 고쳐 쓴 한 줄」 의 종가의 문지기 (맨션 안 — 바닐라 맨션의 우민은 MansionIllagers 가 지우므로
 *     지금까지 나올 수 없었다), 전사 직업 퀘스트의 약탈자, 모드가 없을 때의 대체 목표. 그 목표보다 앞의 (처치가 아닌) 목표를 다 한 뒤에, 퀘스트에 구조물 목표가 있으면
 *     그 구조물 곁에서만. 곁(48칸)에 이미 있는 같은 몹만큼은 덜 부른다. 기억의 문에서 싸우는 몹 (소환사 등) 은 빼고.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Vanguard {
    private Vanguard() {
    }

    /** 처음의 선두 무리 퀘스트 (알림 글이 「잿빛 무리의 선두」). */
    public static final Set<String> QUESTS = Set.of("story_1_24");
    /** 4.9.6: 퀘스트가 불러내는 몹 — 바닐라에서는 습격 · 맨션 · 전초기지에서만 나와 들판에서 찾을 수 없는 우민. 이 몹을 잡는 퀘스트 목표는 모두 불러낸다. */
    public static final Set<String> SUMMONED = Set.of("minecraft:ravager", "minecraft:vindicator", "minecraft:pillager");
    public static final String KEY = "rtshop_vanguard_for";
    public static final int NEAR = 64, FAR = 128, COOLDOWN_TICKS = 20 * 20, AWAY_SECONDS = 30, MAX = 10, ZONE_MARGIN = 10;
    /** 4.9.6: 곁에 이미 있는 같은 몹을 세는 거리 · 구조물 곁으로 치는 거리 · 까닭 알림 사이 (틱). */
    public static final int COUNT_RANGE = 48, STRUCTURE_MARGIN = 32, HINT_TICKS = 20 * 60;
    private static final int[] ANGLES = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180, 15, -15, 45, -45, 75, -75, 105, -105, 135, -135, 165, -165};
    private static final int[] DISTANCES = {18, 14, 22, 10, 26, 30};
    private static final int[] LOCAL_DISTANCES = {7, 5, 9, 11, 13};
    private static final int[] LOCAL_DY = {0, -1, 1, -2, 2, -3, 3};
    private static final Map<UUID, Long> HINT_AT = new HashMap<>();

    private static final Map<UUID, List<Mob>> LIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<UUID, Integer> AWAY = new HashMap<>();
    private static final Set<UUID> HINTED = new HashSet<>();
    /** 세는 것 (자체 점검 · 진단). */
    public static int spawned, cleaned, orphans;

    /** 4.9.6: 불러낼 것 하나 — 퀘스트 · 몹 · 목표 글 · 그 퀘스트의 구조물 목표 (없으면 "") · 남은 수. */
    public static final class Need {
        public final String quest, target, text, structure;
        public final int left;

        Need(String quest, String target, String text, String structure, int left) {
            this.quest = quest;
            this.target = target;
            this.text = text == null ? "" : text;
            this.structure = structure == null ? "" : structure;
            this.left = left;
        }

        @Override
        public String toString() {
            return quest + ":" + target + "×" + left + (structure.isEmpty() ? "" : "@" + structure);
        }
    }

    /**
     * 4.9.6: 이 사람이 진행 중인 퀘스트에서 불러내야 하는 것들. 불러내는 몹(SUMMONED)을 잡는 목표 가운데 아직 남은 것 —
     * 그 목표보다 앞의 (처치가 아닌) 목표를 다 했을 때만. 기억의 문에서 싸우는 몹은 뺀다.
     */
    public static List<Need> needs(ServerPlayer p) {
        List<Need> out = new ArrayList<>();
        QuestData.Progress pr = QuestManager.progressOf(p);
        if (pr == null || pr.active == null) return out;
        for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
            QuestDef q = QuestManager.loaded().quests.get(e.getKey());
            int[] pg = e.getValue();
            if (q == null || pg == null) continue;
            String structure = "";
            for (QuestDef.Objective o : q.objectives) {
                if (o.type == QuestDef.Type.STRUCTURE && o.target != null && !o.target.isEmpty()) {
                    structure = o.target;
                    break;
                }
            }
            boolean open = true;
            for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
                QuestDef.Objective o = q.objectives.get(i);
                if (o.type == QuestDef.Type.KILL && o.target != null && SUMMONED.contains(o.target) && !StoryArena.supports(o.target)) {
                    int left = o.count - pg[i];
                    if (left > 0 && open) out.add(new Need(q.id, o.target, o.text, structure, left));
                } else if (o.type != QuestDef.Type.KILL && pg[i] < Math.max(1, o.count)) {
                    open = false;
                }
            }
        }
        return out;
    }

    /** 이 사람이 아직 잡아야 하는 것: 엔티티 ID → 남은 수 (불러내는 목표를 진행 중일 때만). */
    public static Map<String, Integer> need(ServerPlayer p) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (Need n : needs(p)) out.merge(n.target, n.left, Integer::sum);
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
        HINT_AT.remove(owner);
        LAST.remove(owner);
        AWAY.remove(owner);
        HINTED.remove(owner);
    }

    /** 1분에 한 번만 까닭을 알린다. */
    private static void hint(ServerPlayer p, String ko, String en) {
        long now = p.serverLevel().getGameTime();
        Long at = HINT_AT.get(p.getUUID());
        if (at != null && now - at < HINT_TICKS) return;
        HINT_AT.put(p.getUUID(), now);
        hintsForTest++;
        tell(p, ko, en);
    }

    /** 점검 · 진단용: 까닭을 알린 수 · 같은 층에서 자리를 찾은 수 · 마지막으로 건너뛴 까닭. */
    public static int hintsForTest, localForTest;
    public static String lastSkipForTest = "";

    /** 4.9.6: 땅 위에 서 있는가 — 나무 아래도 땅 위 (잎은 빼고 본 가장 높은 블록에서 2칸 안). 지붕 · 동굴 아래는 아님. */
    public static boolean onSurface(ServerLevel level, BlockPos at) {
        return at.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) - 2;
    }

    /** 4.9.6: 이 구조물 안이거나 곁(STRUCTURE_MARGIN 칸)인가. 모르는 구조물 (모드가 없음 · 태그) 이면 막지 않는다. */
    public static boolean nearStructure(ServerLevel level, BlockPos at, String id) {
        if (id == null || id.isEmpty() || id.startsWith("#")) return true;
        try {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            net.minecraft.world.level.levelgen.structure.Structure st = rl == null ? null
                    : level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(rl);
            if (st == null) return true;
            for (int dx = -STRUCTURE_MARGIN; dx <= STRUCTURE_MARGIN; dx += STRUCTURE_MARGIN) {
                for (int dz = -STRUCTURE_MARGIN; dz <= STRUCTURE_MARGIN; dz += STRUCTURE_MARGIN) {
                    if (level.structureManager().getStructureAt(at.offset(dx, 0, dz), st).isValid()) return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return true;
        }
    }

    /** 매초: 불러낼 것이 있는지 · 치울 것이 있는지. */
    public static void update(ServerPlayer p) {
        UUID id = p.getUUID();
        List<Need> needs = needs(p);
        if (needs.isEmpty()) {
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
        if (level.dimension() != Level.OVERWORLD || VoidGuard.guarded(level)) {
            lastSkipForTest = "dimension";
            return;
        }
        BlockPos at = p.blockPosition();
        // 무엇을 부를지: 구조물 목표가 있는 퀘스트는 그 구조물 곁에서만
        Map<String, Integer> want = new LinkedHashMap<>();
        String label = "";
        boolean first = false;
        for (Need n : needs) {
            if (!n.structure.isEmpty() && !nearStructure(level, at, n.structure)) continue;
            want.merge(n.target, n.left, Integer::sum);
            if (label.isEmpty()) label = n.text;
            if (QUESTS.contains(n.quest)) first = true;
        }
        if (want.isEmpty()) {
            lastSkipForTest = "far from the structure";
            return;   // 구조물에 가면 나타난다 (퀘스트 HUD 가 구조물을 안내한다)
        }
        String what = first ? StoryText.pick(p, "잿빛 무리의 선두", "The Ashen Band's vanguard")
                : label.isEmpty() ? StoryText.pick(p, "잡아야 할 적", "The enemies to defeat") : "「" + StoryText.t(p, label) + "」";
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            lastSkipForTest = "peaceful";
            if (HINTED.add(id)) tell(p, "난이도가 평화로움이라 " + what + "이(가) 나타나지 않습니다.", what + " does not appear on Peaceful difficulty.");
            return;
        }
        if (LandManager.inCastleZone(level, at)) {
            lastSkipForTest = "town";
            if (HINTED.add(id)) tell(p, what + "은(는) 마을 밖에 있습니다. 마을을 나서면 나타납니다.", what + " is outside the town. Step outside and it will come.");
            return;
        }
        if (LandManager.landAt(level, at) != null) {
            lastSkipForTest = "claimed land";
            hint(p, "누군가의 땅(영역) 위라 " + what + "이(가) 나타나지 않습니다. 영역 밖으로 나가 보세요.",
                    what + " does not appear on claimed land. Step outside the claim.");
            return;
        }
        // 곁에 이미 있는 같은 몹 (스스로 생긴 것 · 습격 · 전초기지) 만큼은 덜 부른다
        for (Map.Entry<String, Integer> e : new ArrayList<>(want.entrySet())) {
            int there = nearby(level, p, e.getKey());
            if (there >= e.getValue()) want.remove(e.getKey());
            else if (there > 0) e.setValue(e.getValue() - there);
        }
        if (want.isEmpty()) {
            lastSkipForTest = "already nearby";
            return;
        }
        if (anyNear(p)) {
            lastSkipForTest = "another group nearby";
            return;
        }
        Long last = LAST.get(id);
        if (last != null && level.getGameTime() - last < COOLDOWN_TICKS) {
            lastSkipForTest = "cooldown";
            return;
        }
        boolean big = want.containsKey("minecraft:ravager");
        BlockPos base = onSurface(level, at) ? findBase(level, p) : null;
        boolean local = false;
        if (base == null) {
            base = findLocal(level, p, big);
            if (base == null && big) base = findLocal(level, p, false);   // 파괴수가 들어갈 틈이 없으면 우선 작은 몹부터
            local = base != null;
        }
        if (base == null) {
            lastSkipForTest = "no room";
            hint(p, what + "이(가) 나타날 자리가 없습니다 — 둘레가 나무 · 물 · 비탈로 막혀 있어요. 조금 더 탁 트인 곳으로 가 보세요.",
                    "There is no room for " + what + " to appear — trees, water or slopes block the way. Try a more open place.");
            return;
        }
        List<Mob> made = spawnAt(level, p, base, want, local);
        if (made.isEmpty()) {
            lastSkipForTest = "could not spawn";
            return;
        }
        if (local) localForTest++;
        lastSkipForTest = "";
        LAST.put(id, level.getGameTime());
        tell(p, what + "이(가) 나타났습니다!", what + " is here!");
    }

    /** 곁(COUNT_RANGE 칸)에 살아 있는 이 몹의 수 (누가 불렀든 스스로 생겼든). */
    static int nearby(ServerLevel level, ServerPlayer p, String target) {
        ResourceLocation rl = ResourceLocation.tryParse(target);
        EntityType<?> type = rl == null || !ForgeRegistries.ENTITY_TYPES.containsKey(rl) ? null : ForgeRegistries.ENTITY_TYPES.getValue(rl);
        if (type == null) return 0;
        return level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(COUNT_RANGE), m -> m.getType() == type && m.isAlive() && !m.isRemoved()).size();
    }

    /**
     * 4.9.6: 같은 층에서 자리를 찾는다 (지붕 아래 · 건물 · 맨션 안, 또는 땅 위에서 못 찾았을 때): 플레이어 곁 5 ~ 13칸, 높이 ±3,
     * 단단한 바닥 · 물이 아님 · 몹이 들어갈 틈 · 마을과 남의 땅 밖 — 플레이어 눈에서 보이는 자리를 먼저 (벽 너머 닫힌 방에 나오지 않게).
     */
    public static BlockPos findLocal(ServerLevel level, ServerPlayer p, boolean big) {
        EntityType<?> size = big ? EntityType.RAVAGER : EntityType.VINDICATOR;
        BlockPos seen = null, any = null;
        net.minecraft.world.phys.Vec3 eye = p.getEyePosition();
        for (int dist : LOCAL_DISTANCES) {
            for (int deg : ANGLES) {
                double rad = Math.toRadians(deg);
                int x = (int) Math.floor(p.getX() + Math.cos(rad) * dist), z = (int) Math.floor(p.getZ() + Math.sin(rad) * dist);
                for (int dy : LOCAL_DY) {
                    BlockPos spot = new BlockPos(x, p.getBlockY() + dy, z);
                    if (!level.hasChunkAt(spot) || !roomFor(level, size, spot)) continue;
                    if (LandManager.inCastleZone(level, spot) || LandManager.landAt(level, spot) != null) continue;
                    net.minecraft.world.phys.Vec3 c = new net.minecraft.world.phys.Vec3(spot.getX() + 0.5, spot.getY() + 1.0, spot.getZ() + 0.5);
                    boolean visible = level.clip(new net.minecraft.world.level.ClipContext(eye, c, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
                    if (visible) {
                        seen = spot;
                        break;
                    }
                    if (any == null) any = spot;
                }
                if (seen != null) return seen;
            }
        }
        return any;
    }

    /** 이 몹이 여기 설 수 있는가: 단단한 바닥 · 물이 아님 · 몸이 들어갈 틈. */
    static boolean roomFor(ServerLevel level, EntityType<?> type, BlockPos spot) {
        return level.getBlockState(spot.below()).isFaceSturdy(level, spot.below(), Direction.UP)
                && level.getFluidState(spot).isEmpty() && level.getFluidState(spot.below()).isEmpty()
                && level.noCollision(type.getAABB(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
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
        return spawnAt(level, p, base, need, false);
    }

    /** local = 같은 층에서 찾은 자리 (둘레 자리도 땅 위가 아니라 같은 높이 ±1 에서). 몸이 들어갈 자리가 없는 몹은 이번에는 건너뛴다 (20초 뒤 다시). */
    public static List<Mob> spawnAt(ServerLevel level, ServerPlayer p, BlockPos base, Map<String, Integer> need, boolean local) {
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
                    int sx = base.getX() + (int) Math.round(Math.cos(rad) * (local ? 2 : 3)), sz = base.getZ() + (int) Math.round(Math.sin(rad) * (local ? 2 : 3));
                    BlockPos s = null;
                    if (local) {
                        for (int dy : new int[]{0, 1, -1}) {
                            BlockPos c = new BlockPos(sx, base.getY() + dy, sz);
                            if (level.hasChunkAt(c) && roomFor(level, type, c)) {
                                s = c;
                                break;
                            }
                        }
                    } else {
                        BlockPos c = surface(level, sx, sz);
                        if (c != null && Math.abs(c.getY() - base.getY()) <= 4 && level.getFluidState(c).isEmpty()
                                && level.noCollision(type.getAABB(c.getX() + 0.5, c.getY(), c.getZ() + 0.5))) s = c;
                    }
                    if (s != null) at = s;
                }
                // 4.9.6: 가운데 자리에도 몸이 들어가지 않으면 (작은 몹 크기로 찾은 자리에 파괴수) 이번에는 건너뛴다
                if (!level.noCollision(type.getAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5))) {
                    raw.discard();
                    continue;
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
        HINT_AT.remove(id);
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
        HINT_AT.clear();
        LIVE.clear();
        LAST.clear();
        AWAY.clear();
        HINTED.clear();
    }
}
