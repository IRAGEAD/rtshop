package com.rtshop.land;

import com.rtshop.RtShop;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.84 (사용자 11-29 "마을 구역에서 플레이어를 제외한 모든 생명체 스폰, 진입 금지" → "추천대로, 이미 있는 동물도 삭제"):
 * 마을(성 영역)에는 플레이어와 정해 둔 것만 있을 수 있다.
 * <ul>
 *   <li>남는 것: 플레이어, RT Shop 의 NPC · 동료 · 뽑기 펫(태그가 rtshop 으로 시작), 주인이 있는 것(길들인 동물 · 내 펫 · 탈것), 목줄에 묶인 것,
 *       누가 탔거나 무엇에 실린 것, 이름표를 붙인 것, 갑옷 거치대, land.json castleCreatureKeep 에 적은 것 (카지노의 딜러 등).</li>
 *   <li>공용 구역(산 토지 밖)에서는 그 밖의 생물이 저절로 생기지 않고(자연 · 새끼 · 행사 …), 1초마다 들어온 것 · 이미 있던 것을 지운다 (떨어뜨리는 것 없이).</li>
 *   <li>플레이어가 산 땅 위의 동물은 그대로 두고, 몬스터는 산 땅 위에서도 지운다.</li>
 *   <li>3.94.20 (BR-1): 사람이 기른 동물이 교배로 낳은 새끼는 남는다 ({@link #onBred}).</li>
 * </ul>
 * land.json 의 castleNoCreatures=false 면 끈다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class ZoneCreatures {
    private ZoneCreatures() {
    }

    /** 점검용: 지운 수 · 막은 스폰 수. */
    public static volatile int removedForTest, blockedForTest, bredForTest;

    /** 3.94.20 (BR-1): 사람이 기른 동물이 교배로 낳은 새끼의 표시 (rtshop 으로 시작 → 마을에 있어도 된다). */
    public static final String BRED_TAG = "rtshop_bred";
    private static long lastLog;
    private static int sinceLog;

    public static boolean on() {
        return LandConfig.get().castleNoCreatures;
    }

    /** 이 생물은 마을에 있어도 되는가 (자리와 상관없이 그 생물만 보고). */
    public static boolean keep(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof Player || e instanceof ArmorStand) return true;
        for (String t : e.getTags()) if (t.startsWith("rtshop")) return true;
        if (com.rtshop.shop.ShopServer.isNpc(e) || e instanceof com.rtshop.story.CompanionEntity) return true;
        if (e.hasCustomName() && !com.rtshop.compat.TavernDrinks.grummOnly(e)) return true;   // 3.94.12 (CT-1): 스크루드라이버의 "Grumm" 은 이름으로 치지 않음
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return true;
        if (e instanceof AbstractHorse h && (h.isTamed() || h.getOwnerUUID() != null)) return true;
        if (Mounts.claimed(e)) return true;   // 3.94.10 (MT-2): 뽑기 펫 · 누가 처음 탄 탈것(안장 얹은 돼지 · 스트라이더 · 낙타 …)
        if (e instanceof Mob m && m.isLeashed()) return true;
        if (e.isVehicle() || e.isPassenger()) return true;
        if (summoned(e)) return true;
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id != null && ZoneUse.match(LandConfig.get().castleCreatureKeep, id)) return true;
        // 3.92.1 (P-1, 사용자 12-01 "성 영역 안에 길들인 생물/펫(말, 펫 뽑기에서 얻은 펫 등)은 들어올 수 있도록"):
        // ① 펫 · 탈것 모드의 생물과 펫 뽑기 목록의 생물은 야생에 생기지 않으므로 마을에 있다면 누군가의 펫이다 — 주인 표시를 그 모드가 제 방식으로 적어도(Fantasy Mounts 등),
        //    모드가 그 펫을 다시 만들어 내면서(어깨에서 내려놓기 · 불러오기) 뽑기 태그가 떨어져도 남긴다.
        // ② 그 밖의 모드 생물: 길들였는지를 그 생물에게 직접 묻는다 (isTame / isTamed / getOwnerUUID / getOwner … 또는 저장 자료의 Owner · Tame).
        try {
            if (com.rtshop.rules.MobRules.noNaturalSpawn(e.getType())) return true;
        } catch (Throwable ignored) {
        }
        return tamedSomehow(e);
    }

    private static final java.util.Map<Class<?>, java.lang.reflect.Method[]> TAME_METHODS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final String[] TAME_BOOL = {"isTame", "isTamed", "isOwned", "hasOwner"}, TAME_OWNER = {"getOwnerUUID", "getOwnerId", "getOwner", "getOwnerUuid"};

    /**
     * 3.92.1 (P-1): OwnableEntity 나 말 종류가 아닌 모드 생물이 제 방식으로 길들여졌는가. 먼저 흔한 이름의 메서드를 찾아 묻고(클래스마다 한 번만 찾는다),
     * 없으면 저장 자료에 주인이 적혔는지 본다. 마을 안에서 지워질 뻔한 생물에게만 묻으므로 부담이 없다.
     */
    public static boolean tamedSomehow(Entity e) {
        try {
            java.lang.reflect.Method[] ms = TAME_METHODS.computeIfAbsent(e.getClass(), c -> {
                List<java.lang.reflect.Method> found = new ArrayList<>();
                for (java.lang.reflect.Method m : c.getMethods()) {
                    if (m.getParameterCount() != 0) continue;
                    String n = m.getName();
                    boolean bool = m.getReturnType() == boolean.class && java.util.Arrays.asList(TAME_BOOL).contains(n);
                    boolean owner = !m.getReturnType().isPrimitive() && java.util.Arrays.asList(TAME_OWNER).contains(n);
                    if (bool || owner) {
                        try {
                            m.trySetAccessible();
                        } catch (Throwable ignored) {
                        }
                        found.add(m);
                    }
                }
                return found.toArray(new java.lang.reflect.Method[0]);
            });
            for (java.lang.reflect.Method m : ms) {
                Object r = m.invoke(e);
                if (r instanceof Boolean b ? b : r instanceof java.util.Optional<?> o ? o.isPresent() : r != null) return true;
            }
        } catch (Throwable ignored) {
        }
        try {
            net.minecraft.nbt.CompoundTag t = e.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            if (t.hasUUID("Owner") || t.hasUUID("OwnerUUID") || t.hasUUID("owner") || t.hasUUID("OwnerId")) return true;
            for (String k : new String[]{"Owner", "OwnerUUID", "owner", "OwnerName"}) if (t.contains(k, 8) && !t.getString(k).isEmpty()) return true;
            return t.getBoolean("Tame") || t.getBoolean("Tamed") || t.getBoolean("tamed") || t.getBoolean("IsTamed");
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Iron's Spells 같은 주문으로 불러낸 것인가 (그 모드의 MagicSummon 따위 이름의 인터페이스). */
    static boolean summoned(Entity e) {
        for (Class<?> c = e.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Class<?> i : c.getInterfaces()) {
                String n = i.getSimpleName();
                if (n.equals("MagicSummon") || n.equals("IMagicSummon") || n.equals("ISummon")) return true;
            }
        }
        return false;
    }

    /** 몬스터인가 (산 땅 위에서도 지운다). */
    static boolean monster(Entity e) {
        return e instanceof Enemy || e.getType().getCategory() == MobCategory.MONSTER;
    }

    /** 이 자리의 이 생물을 지워야 하는가. */
    public static boolean unwanted(ServerLevel level, Entity e) {
        if (!on() || keep(e)) return false;
        BlockPos pos = e.blockPosition();
        if (!LandManager.inCastleZone(level, pos)) return false;
        if (monster(e)) return true;
        return LandManager.guardAt(level, pos) == LandManager.ZONE;   // 공용 구역만 (플레이어가 산 땅의 동물은 그대로)
    }

    /** 저절로 생기는 스폰을 막는다 (뽑기 펫 · 스폰 알은 생긴 뒤에 길들여지므로 여기서 막지 않는다 — 1초마다 보는 쪽이 지운다). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFinalize(MobSpawnEvent.FinalizeSpawn event) {
        try {
            onFinalize$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ZoneCreatures.onFinalize", rtshop$t);
        }
    }

    private static void onFinalize$safe(MobSpawnEvent.FinalizeSpawn event) {
        try {
            if (!on()) return;
            var t = event.getSpawnType();
            if (t == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG || t == net.minecraft.world.entity.MobSpawnType.COMMAND
                    || t == net.minecraft.world.entity.MobSpawnType.BUCKET || t == net.minecraft.world.entity.MobSpawnType.MOB_SUMMONED) return;
            ServerLevel sl = event.getLevel().getLevel();
            if (sl == null) return;
            Mob mob = event.getEntity();
            if (unwanted(sl, mob)) {
                event.setSpawnCancelled(true);
                blockedForTest++;
            }
        } catch (Throwable ignored) {
        }
    }

    /**
     * 3.94.20 (BR-1, 사용자 12-06 11:48 "마을 안에서 동물을 교배시켜서 나온 생물이 사라지지 않게 해줘."):
     * 사람이 먹이를 주어 낳게 한 새끼, 또는 마을에 있어도 되는 부모(내 말 · 펫 · 이름표 · 끈 …)가 낳은 새끼에 {@link #BRED_TAG} 를 붙여 남긴다
     * (세계에 들어오기 전에 붙으므로 {@link #onJoin} 이 막지 않는다). 마을 공용 구역에서는 내 것만 만질 수 있어 교배하는 것은 내 말 · 펫 · 탈것인데,
     * 바닐라의 말 · 당나귀 · 라마의 새끼는 길들지 않은 채 태어나 바로 지워졌다.
     * 먹이를 준 사람이 있으면 그 사람의 것으로 적는다 ({@link Mounts#OWNER_KEY} — 마을 · 남의 땅에서도 끌고 갈 수 있게, 길들이기는 바닐라 그대로).
     * 몬스터(호글린 등)의 새끼는 그대로 지운다. 다른 모드가 새끼를 바꾼 뒤에 보도록 늦게(LOW) 본다.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBred(BabyEntitySpawnEvent event) {
        try {
            onBred$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ZoneCreatures.onBred", rtshop$t);
        }
    }

    private static void onBred$safe(BabyEntitySpawnEvent event) {
        AgeableMob child = event.getChild();
        if (child == null || child.level().isClientSide() || monster(child)) return;
        Mob pa = event.getParentA(), pb = event.getParentB();
        Player p = event.getCausedByPlayer();
        // 먹이를 준 사람: 이벤트가 접속한 사람만 알려 주므로(먹인 뒤 나간 사람은 빠짐) 부모의 저장 자료(LoveCause)로도 찾는다
        java.util.UUID cause = p != null ? p.getUUID() : loveCause(pa);
        if (cause == null) cause = loveCause(pb);
        if (cause == null && !(pa != null && keep(pa)) && !(pb != null && keep(pb))) return;   // 아무도 기르지 않은 동물끼리
        child.addTag(BRED_TAG);
        if (cause != null && Mounts.ownerOf(child) == null) child.getPersistentData().putUUID(Mounts.OWNER_KEY, cause);
        bredForTest++;
    }

    /** 이 동물에게 먹이를 주어 사랑에 빠지게 한 사람 (바닐라의 LoveCause, 없으면 null). */
    static java.util.UUID loveCause(Mob m) {
        if (!(m instanceof net.minecraft.world.entity.animal.Animal)) return null;
        try {
            net.minecraft.nbt.CompoundTag t = m.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            return t.hasUUID("LoveCause") ? t.getUUID("LoveCause") : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 새끼 · 알에서 깬 것 · 소환된 것: 세계에 들어오는 순간 (저장돼 있던 것은 1초마다 보는 쪽이). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ZoneCreatures.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        try {
            if (event.loadedFromDisk() || !on() || !(event.getLevel() instanceof ServerLevel sl) || !(event.getEntity() instanceof Mob mob)) return;
            if (mob.isBaby() && unwanted(sl, mob)) {
                event.setCanceled(true);
                blockedForTest++;
            }
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ZoneCreatures.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel sl) || sl.getGameTime() % 20 != 7) return;
        try {
            if (!on() || !CastlePlots.zoneActive(sl.getServer()) || !LandManager.dim(sl).equals(CastlePlots.def().dim)) return;
            sweep(sl);
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] 마을 생물 정리 실패: {}", t.toString());
        }
    }

    /** 마을 안의 지울 생물을 지운다. 지운 수. */
    public static int sweep(ServerLevel sl) {
        return sweep(sl, sl.getAllEntities());
    }

    /** 이 생물들 가운데 마을 안의 지울 것을 지운다 (점검은 막 불러온 청크의 생물을 직접 건넨다). 지운 수. */
    public static int sweep(ServerLevel sl, Iterable<Entity> entities) {
        int[] box = CastlePlots.zoneBox();
        if (box == null) return 0;
        List<Entity> gone = new ArrayList<>();
        for (Entity e : entities) {
            if (!(e instanceof LivingEntity) || e instanceof Player || !e.isAlive()) continue;
            double x = e.getX(), z = e.getZ();
            if (x < box[0] || x > box[2] || z < box[1] || z > box[3]) continue;
            if (unwanted(sl, e)) gone.add(e);
        }
        for (Entity e : gone) {
            e.ejectPassengers();
            e.discard();
        }
        if (!gone.isEmpty()) {
            removedForTest += gone.size();
            sinceLog += gone.size();
            long now = System.currentTimeMillis();
            if (now - lastLog > 60_000) {
                RtShop.LOGGER.info("[rtshop] 마을(성 영역)에 들어온 생물 {}마리를 지웠습니다 (castleNoCreatures). 예: {}", sinceLog,
                        ForgeRegistries.ENTITY_TYPES.getKey(gone.get(0).getType()));
                lastLog = now;
                sinceLog = 0;
            }
        }
        return gone.size();
    }
}
