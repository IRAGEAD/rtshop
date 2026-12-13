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
 * <p>4.9.9 (사용자 12-13 12:15 「변명자 처치 퀘스트를 이미 진행 중이던 사람들에게는 변명자와 파괴수가 나타나지 않는 것 같아」): 아무 말 없이 건너뛰던 곳을 모두 없앴다.
 * <ul>
 * <li>곁(64칸)에 다른 사람의 무리가 있으면 부르지 않던 것 → 사람마다 제 무리. 같은 파티원의 무리만 함께 센다 (파티는 처치를 함께 채운다).</li>
 * <li>곁에 이미 있는 같은 몹: 48칸 정육면체(땅속 · 건물 안 포함) → 옆 40칸 · 위아래 24칸, 남(파티 아님)의 무리는 세지 않음. 그 몹 때문에 부르지 않을 때는
 *     방향 · 거리를 알리고 잠깐 빛나게 한다.</li>
 * <li>내 무리가 살아 있는데 멀리(32칸 넘게) 있으면 방향 · 거리를 알린다. 크리에이티브 · 관전, 오버월드 밖, 구조물에서 멀 때도 까닭을 한 번 알린다.</li>
 * <li>{@code /rtshop vanguard} — 그 자리에서 다시 시도하고 까닭을 보여 준다 (OP: {@code /rtshop vanguard <이름>}).</li>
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
    public static final int COUNT_RANGE = 40, STRUCTURE_MARGIN = 32, HINT_TICKS = 20 * 60;
    /** 4.9.9: 곁의 같은 몹을 세는 위아래 거리 · 내 무리가 이보다 멀면 어디 있는지 알림. */
    public static final int COUNT_DY = 24, POINT_FROM = 32;
    private static final int[] ANGLES = {0, 30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180, 15, -15, 45, -45, 75, -75, 105, -105, 135, -135, 165, -165};
    private static final int[] DISTANCES = {18, 14, 22, 10, 26, 30};
    private static final int[] LOCAL_DISTANCES = {7, 5, 9, 11, 13};
    private static final int[] LOCAL_DY = {0, -1, 1, -2, 2, -3, 3};
    private static final Map<UUID, Long> HINT_AT = new HashMap<>();

    private static final Map<UUID, List<Mob>> LIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static final Map<UUID, Integer> AWAY = new HashMap<>();
    private static final Set<UUID> HINTED = new HashSet<>();
    /** 4.9.9: 한 번만 알린 까닭 (접속 동안, "사람:까닭") · 마지막으로 나오지 않은 까닭 (한 · 영, /rtshop vanguard 가 보여 줌). */
    private static final Set<String> ONCE = new HashSet<>();
    private static final Map<UUID, String[]> WHY = new HashMap<>();
    /** 세는 것 (자체 점검 · 진단). */
    public static int spawned, cleaned, orphans;

    /** 4.9.6: 불러낼 것 하나 — 퀘스트 · 몹 · 목표 글 · 그 퀘스트의 구조물 목표 (없으면 "") · 남은 수. */
    public static final class Need {
        public final String quest, target, text, structure;
        /** 4.9.9: 구조물 목표의 글 (안내용). */
        public String structureText = "";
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
            String structure = "", structureText = "";
            for (QuestDef.Objective o : q.objectives) {
                if (o.type == QuestDef.Type.STRUCTURE && o.target != null && !o.target.isEmpty()) {
                    structure = o.target;
                    structureText = o.text == null ? "" : o.text;
                    break;
                }
            }
            boolean open = true;
            for (int i = 0; i < q.objectives.size(); i++) {
                QuestDef.Objective o = q.objectives.get(i);
                int done = i < pg.length ? pg[i] : 0;   // 4.9.9: 진행 칸이 모자라면 (옛 판에서 받은 퀘스트) 0 으로 친다 — 전에는 그 목표를 건너뛰었다
                if (o.type == QuestDef.Type.KILL && o.target != null && SUMMONED.contains(o.target) && !StoryArena.supports(o.target)) {
                    int left = o.count - done;
                    if (left > 0 && open) {
                        Need n = new Need(q.id, o.target, o.text, structure, left);
                        n.structureText = structureText;
                        out.add(n);
                    }
                } else if (o.type != QuestDef.Type.KILL && done < Math.max(1, o.count)) {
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
        WHY.remove(owner);
        ONCE.removeIf(k -> k.startsWith(owner + ":"));
    }

    /** 4.9.9: 접속 동안 한 번만 알린다 (까닭마다). */
    private static void once(ServerPlayer p, String key, String ko, String en) {
        if (ONCE.add(p.getUUID() + ":" + key)) {
            hintsForTest++;
            tell(p, ko, en);
        }
    }

    /** 4.9.9: 나오지 않은 까닭을 적어 둔다 (/rtshop vanguard 가 보여 준다). */
    private static void why(ServerPlayer p, String code, String ko, String en) {
        lastSkipForTest = code;
        WHY.put(p.getUUID(), new String[]{ko, en, code});
    }

    /** 점검 · 명령용: 마지막으로 나오지 않은 까닭의 이름 ("" = 나왔거나 기록 없음). */
    public static String whyCode(UUID id) {
        String[] w = WHY.get(id);
        return w == null ? "" : w[2];
    }

    /** 4.9.9: from 에서 본 to 의 여덟 방향 (한 · 영). */
    public static String[] direction(double fromX, double fromZ, double toX, double toZ) {
        double deg = Math.toDegrees(Math.atan2(toX - fromX, -(toZ - fromZ)));   // 0 = 북(-Z), 90 = 동(+X)
        int i = (int) Math.floor(((deg + 360 + 22.5) % 360) / 45.0);
        String[][] d = {{"북쪽", "north"}, {"북동쪽", "north-east"}, {"동쪽", "east"}, {"남동쪽", "south-east"},
                {"남쪽", "south"}, {"남서쪽", "south-west"}, {"서쪽", "west"}, {"북서쪽", "north-west"}};
        return d[Math.max(0, Math.min(7, i))];
    }

    private static UUID ownerOf(Entity e) {
        try {
            return UUID.fromString(e.getPersistentData().getString(KEY));
        } catch (Exception ex) {
            return null;
        }
    }

    /** 4.9.9: 같은 파티인가 (파티는 처치를 함께 채운다). */
    static boolean sameParty(ServerPlayer p, UUID other) {
        if (other == null) return false;
        try {
            com.rtshop.party.Party.Group g = com.rtshop.party.Party.of(p.server, p.getUUID());
            return g != null && g.members.contains(other);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 4.9.9: 이 몹을 이 사람의 몫으로 칠 수 있는가 — 스스로 생긴 것 · 제 무리 · 같은 파티원의 무리. 남의 무리는 아님 (그 사람의 몫). */
    static boolean countsFor(ServerPlayer p, Mob m) {
        if (!isVanguard(m)) return true;
        UUID owner = ownerOf(m);
        return owner == null || owner.equals(p.getUUID()) || sameParty(p, owner);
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
            WHY.remove(id);
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        // 무엇을 부를지: 구조물 목표가 있는 퀘스트는 그 구조물 곁에서만
        Map<String, Integer> want = new LinkedHashMap<>();
        String label = "", farText = "";
        boolean first = false;
        for (Need n : needs) {
            if (QUESTS.contains(n.quest)) first = true;
            if (!n.structure.isEmpty() && !nearStructure(level, at, n.structure)) {
                if (farText.isEmpty()) farText = n.structureText;
                continue;
            }
            want.merge(n.target, n.left, Integer::sum);
            if (label.isEmpty()) label = n.text;
        }
        if (label.isEmpty()) label = needs.get(0).text;
        String what = first ? StoryText.pick(p, "잿빛 무리의 선두", "The Ashen Band's vanguard")
                : label.isEmpty() ? StoryText.pick(p, "잡아야 할 적", "The enemies to defeat") : "「" + StoryText.t(p, label) + "」";
        if (p.isSpectator() || p.isCreative() || !p.isAlive()) {
            why(p, "game mode", "크리에이티브 · 관전 모드에서는 나타나지 않습니다.", "It does not appear in Creative or Spectator mode.");
            if (p.isAlive()) once(p, "mode", "크리에이티브 · 관전 모드에서는 " + what + "이(가) 나타나지 않습니다. 서바이벌 모드로 바꿔 주세요.",
                    what + " does not appear in Creative or Spectator mode. Switch to Survival.");
            return;
        }
        List<Mob> mine = LIVE.get(id);
        if (mine != null) {
            Mob nearest = null;
            for (Mob m : mine) {
                if (m.isAlive() && !m.isRemoved() && m.level() == level && m.distanceToSqr(p) <= (double) FAR * FAR
                        && (nearest == null || m.distanceToSqr(p) < nearest.distanceToSqr(p))) nearest = m;
            }
            if (nearest != null) {
                AWAY.remove(id);
                int far = (int) Math.round(Math.sqrt(nearest.distanceToSqr(p)));
                String[] dir = direction(p.getX(), p.getZ(), nearest.getX(), nearest.getZ());
                why(p, "already out", what + "이(가) 이미 나타나 있습니다: " + dir[0] + " " + far + "칸 (남은 " + alive(id) + "마리).",
                        what + " is already out: " + far + " blocks to the " + dir[1] + " (" + alive(id) + " left).");
                // 4.9.9: 멀리 있어 보이지 않으면 어디 있는지 알린다 (골짜기에 빠졌거나 숲에 가려 못 찾는 일)
                if (far > POINT_FROM) {
                    hint(p, what + "이(가) " + dir[0] + " " + far + "칸 떨어진 곳에 있습니다.", what + " is " + far + " blocks to the " + dir[1] + ".");
                    for (Mob m : mine) if (m.isAlive()) m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 200, 0, false, false));
                }
                return;
            }
            if (alive(id) > 0 && AWAY.merge(id, 1, Integer::sum) < AWAY_SECONDS) {   // 잠깐 물러난 것일 수 있다
                why(p, "away", what + "이(가) 멀리 떨어져 있습니다. " + AWAY_SECONDS + "초 뒤 곁에 다시 나타납니다.",
                        what + " is far away. It will come again near you in " + AWAY_SECONDS + " seconds.");
                return;
            }
            dismiss(id);
            LAST.put(id, level.getGameTime());
        }
        if (level.dimension() != Level.OVERWORLD || VoidGuard.guarded(level)) {
            why(p, "dimension", "오버월드(지상 세계)에서만 나타납니다.", "It only appears in the Overworld.");
            once(p, "dimension", what + "은(는) 오버월드(지상 세계)의 마을 밖에서 나타납니다.", what + " appears outside the town in the Overworld.");
            return;
        }
        if (want.isEmpty()) {
            String where = farText.isEmpty() ? StoryText.pick(p, "퀘스트의 구조물", "the quest's structure") : "「" + StoryText.t(p, farText) + "」";
            why(p, "far from the structure", where + " 곁에서 나타납니다.", "It appears near " + where + ".");
            once(p, "structure", what + "은(는) " + where + " 곁에서 나타납니다. 퀘스트 안내를 따라가 보세요.",
                    what + " appears near " + where + ". Follow the quest guide.");
            return;   // 구조물에 가면 나타난다 (퀘스트 HUD 가 구조물을 안내한다)
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            why(p, "peaceful", "난이도가 평화로움입니다.", "The difficulty is Peaceful.");
            if (HINTED.add(id)) tell(p, "난이도가 평화로움이라 " + what + "이(가) 나타나지 않습니다.", what + " does not appear on Peaceful difficulty.");
            return;
        }
        if (LandManager.inCastleZone(level, at)) {
            why(p, "town", "마을 안입니다. 마을을 나서면 나타납니다.", "You are in the town. Step outside and it will come.");
            if (HINTED.add(id)) tell(p, what + "은(는) 마을 밖에 있습니다. 마을을 나서면 나타납니다.", what + " is outside the town. Step outside and it will come.");
            return;
        }
        if (LandManager.landAt(level, at) != null) {
            why(p, "claimed land", "누군가의 땅(영역) 위입니다. 영역 밖으로 나가면 나타납니다.", "You are on claimed land. Step outside the claim.");
            hint(p, "누군가의 땅(영역) 위라 " + what + "이(가) 나타나지 않습니다. 영역 밖으로 나가 보세요.",
                    what + " does not appear on claimed land. Step outside the claim.");
            return;
        }
        // 곁에 이미 있는 같은 몹 (스스로 생긴 것 · 습격 · 전초기지 · 같은 파티원의 무리) 만큼은 덜 부른다 — 남의 무리는 세지 않는다 (4.9.9)
        List<Mob> there = new ArrayList<>();
        for (Map.Entry<String, Integer> e : new ArrayList<>(want.entrySet())) {
            List<Mob> same = nearbyMobs(level, p, e.getKey());
            if (same.size() >= e.getValue()) want.remove(e.getKey());
            else if (!same.isEmpty()) e.setValue(e.getValue() - same.size());
            there.addAll(same);
        }
        if (want.isEmpty()) {
            Mob nearest = null;
            for (Mob m : there) if (nearest == null || m.distanceToSqr(p) < nearest.distanceToSqr(p)) nearest = m;
            int far = nearest == null ? 0 : (int) Math.round(Math.sqrt(nearest.distanceToSqr(p)));
            String[] dir = nearest == null ? new String[]{"", ""} : direction(p.getX(), p.getZ(), nearest.getX(), nearest.getZ());
            String ko = "곁에 잡아야 할 몹이 이미 " + there.size() + "마리 있습니다 (가장 가까운 것: " + dir[0] + " " + far + "칸). 그 몹을 잡으면 됩니다.";
            String en = "There are already " + there.size() + " of the mobs to defeat nearby (nearest: " + far + " blocks to the " + dir[1] + "). Defeat those.";
            why(p, "already nearby", ko, en);
            hint(p, ko, en);
            for (Mob m : there) m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 200, 0, false, false));
            return;
        }
        Long last = LAST.get(id);
        if (last != null && level.getGameTime() - last < COOLDOWN_TICKS) {
            long sec = Math.max(1, (COOLDOWN_TICKS - (level.getGameTime() - last)) / 20);
            why(p, "cooldown", sec + "초 뒤 다시 나타납니다.", "It comes again in " + sec + " seconds.");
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
            why(p, "no room", "나타날 자리가 없습니다 — 둘레가 나무 · 물 · 비탈로 막혀 있습니다. 조금 더 탁 트인 곳으로 가 보세요.",
                    "There is no room — trees, water or slopes block the way. Try a more open place.");
            hint(p, what + "이(가) 나타날 자리가 없습니다 — 둘레가 나무 · 물 · 비탈로 막혀 있어요. 조금 더 탁 트인 곳으로 가 보세요.",
                    "There is no room for " + what + " to appear — trees, water or slopes block the way. Try a more open place.");
            return;
        }
        List<Mob> made = spawnAt(level, p, base, want, local);
        if (made.isEmpty()) {
            why(p, "could not spawn", "자리는 찾았지만 몹을 세우지 못했습니다 (다른 모드나 규칙이 막았을 수 있습니다). 조금 옮겨서 다시 해 보세요.",
                    "A spot was found but the mobs could not be placed (another mod or rule may have blocked it). Move a little and try again.");
            hint(p, what + "을(를) 세우지 못했습니다. 조금 옮겨 보시고, 계속되면 운영자에게 /rtshop vanguard 결과를 알려 주세요.",
                    what + " could not be placed. Move a little; if it goes on, tell an operator what /rtshop vanguard shows.");
            return;
        }
        if (local) localForTest++;
        lastSkipForTest = "";
        WHY.remove(id);
        LAST.put(id, level.getGameTime());
        tell(p, what + "이(가) 나타났습니다!", what + " is here!");
    }

    /** 곁에 살아 있는 이 몹의 수 — 이 사람의 몫으로 칠 수 있는 것 (스스로 생긴 것 · 제 무리 · 같은 파티원의 무리). */
    static int nearby(ServerLevel level, ServerPlayer p, String target) {
        return nearbyMobs(level, p, target).size();
    }

    /** 점검용. */
    public static boolean countsForTest(ServerPlayer p, Mob m) {
        return countsFor(p, m);
    }

    /** 점검용. */
    public static int nearbyCountForTest(ServerLevel level, ServerPlayer p, String target) {
        return nearbyMobs(level, p, target).size();
    }

    /** 4.9.9: 곁(옆 COUNT_RANGE 칸 · 위아래 COUNT_DY 칸)에 살아 있는 이 몹 가운데 이 사람의 몫으로 칠 수 있는 것. */
    static List<Mob> nearbyMobs(ServerLevel level, ServerPlayer p, String target) {
        ResourceLocation rl = ResourceLocation.tryParse(target);
        EntityType<?> type = rl == null || !ForgeRegistries.ENTITY_TYPES.containsKey(rl) ? null : ForgeRegistries.ENTITY_TYPES.getValue(rl);
        if (type == null) return new ArrayList<>();
        return level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(COUNT_RANGE, COUNT_DY, COUNT_RANGE),
                m -> m.getType() == type && m.isAlive() && !m.isRemoved() && countsFor(p, m));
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

    /**
     * 4.9.9: 이 사람의 불러내기 상태를 글로 (/rtshop vanguard). 그 자리에서 한 번 다시 시도한 뒤 — 기다림(20초) · 알림 간격은 건너뛴다 —
     * 무엇을 잡아야 하는지와, 나오지 않았으면 그 까닭을 viewer 의 말로 돌려준다.
     */
    public static List<String> report(ServerPlayer p, ServerPlayer viewer) {
        ServerPlayer v = viewer == null ? p : viewer;
        List<String> out = new ArrayList<>();
        UUID id = p.getUUID();
        List<Need> needs = needs(p);
        if (needs.isEmpty()) {
            // 앞의 목표에 막혀 있는 처치 목표가 있으면 그것을 알린다
            QuestData.Progress pr = QuestManager.progressOf(p);
            if (pr != null && pr.active != null) {
                for (Map.Entry<String, int[]> e : pr.active.entrySet()) {
                    QuestDef q = QuestManager.loaded().quests.get(e.getKey());
                    int[] pg = e.getValue();
                    if (q == null || pg == null) continue;
                    String blocker = null;
                    for (int i = 0; i < q.objectives.size(); i++) {
                        QuestDef.Objective o = q.objectives.get(i);
                        int done = i < pg.length ? pg[i] : 0;
                        if (o.type == QuestDef.Type.KILL && o.target != null && SUMMONED.contains(o.target) && !StoryArena.supports(o.target)) {
                            if (o.count - done > 0 && blocker != null) {
                                out.add(StoryText.pick(v, "「" + StoryText.t(v, q.title) + "」: 「" + StoryText.t(v, blocker) + "」 을(를) 먼저 하면 「" + StoryText.t(v, o.text) + "」 이(가) 나타납니다.",
                                        "'" + StoryText.t(v, q.title) + "': do '" + StoryText.t(v, blocker) + "' first, then '" + StoryText.t(v, o.text) + "' will appear."));
                            }
                        } else if (o.type != QuestDef.Type.KILL && done < Math.max(1, o.count) && blocker == null) {
                            blocker = o.text;
                        }
                    }
                }
            }
            if (out.isEmpty()) out.add(StoryText.pick(v, "지금 불러낼 처치 목표가 없습니다 (약탈자 · 변명자 · 파괴수를 잡는 퀘스트를 진행 중일 때만 나타납니다).",
                    "Nothing to call right now (it appears only while a quest asks you to defeat pillagers, vindicators or ravagers)."));
            return out;
        }
        for (Need n : needs) {
            QuestDef q = QuestManager.loaded().quests.get(n.quest);
            String title = q == null ? n.quest : StoryText.t(v, q.title);
            out.add(StoryText.pick(v, "· 「" + title + "」: " + StoryText.t(v, n.text) + " " + n.left + "마리 남음", "· '" + title + "': " + n.left + " × " + StoryText.t(v, n.text) + " left"));
        }
        HINT_AT.remove(id);
        LAST.remove(id);
        ONCE.removeIf(k -> k.startsWith(id + ":"));
        HINTED.remove(id);
        int before = alive(id);
        update(p);
        int now = alive(id);
        String[] w = WHY.get(id);
        if (w != null) out.add(StoryText.pick(v, "→ ", "→ ") + w[StoryText.en(v) ? 1 : 0]);
        else if (now > before) out.add(StoryText.pick(v, "→ 지금 " + (now - before) + "마리가 나타났습니다.", "→ " + (now - before) + " appeared just now."));
        else out.add(StoryText.pick(v, "→ 지금 " + now + "마리가 나타나 있습니다.", "→ " + now + " are out now."));
        return out;
    }

    @SubscribeEvent
    public static void onCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Vanguard.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("rtshop").then(net.minecraft.commands.Commands.literal("vanguard")
                .executes(ctx -> {
                    ServerPlayer me = ctx.getSource().getPlayerOrException();
                    for (String line : report(me, me)) ctx.getSource().sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GOLD), false);
                    return 1;
                })
                .then(net.minecraft.commands.Commands.argument("player", net.minecraft.commands.arguments.EntityArgument.player()).requires(src -> src.hasPermission(2))
                        .executes(ctx -> {
                            ServerPlayer target = net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "player");
                            ServerPlayer viewer = ctx.getSource().getEntity() instanceof ServerPlayer sp ? sp : target;
                            ctx.getSource().sendSuccess(() -> Component.literal("[" + target.getGameProfile().getName() + "]").withStyle(ChatFormatting.YELLOW), false);
                            for (String line : report(target, viewer)) ctx.getSource().sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GOLD), false);
                            return 1;
                        }))));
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
        WHY.remove(id);
        ONCE.removeIf(k -> k.startsWith(id + ":"));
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
        WHY.clear();
        ONCE.clear();
    }
}
