package com.rtshop.land;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.94.10 (MT-1, 사용자 12-03 15:44 "마을 내에서 말이나 펫과 같은 탈것들을 타거나 끌고갈 수 없는 문제도 해결해줘" ·
 * MT-2, 16:00 "위의 오류들과 같은 문제들이 더 없도록 제대로 검토해보고, 플레이어가 길들인 말을 마을 내의 울타리에 묶어 놓을 수 있도록 해줘"):
 * 땅 보호(마을의 공용 구역 · 남의 땅)는 엔티티에 오른쪽 클릭하는 것을 모두 막아, 내 말에 올라타기 · 끈 매기 · 풀기 · 펫 앉히기도, 내가 놓은 배에 타기도 막혔다.
 * 여기서 '내 것'을 가린다.
 * <ul>
 *   <li>내 것 = 내가 탄 것, 또는 주인이 나인 것: 길들인 동물 · 말(바닐라의 주인), 뽑기 펫(부를 때 적음), 그 모드가 제 방식으로 적은 주인,
 *       그리고 내가 놓은 배 · 수레 · 배 모드의 배와 내가 처음 탄 주인 없는 탈것(안장 얹은 돼지 · 스트라이더 · 낙타 …) — 이 둘은 엔티티에 {@link #OWNER_KEY} 로 적는다.</li>
 *   <li>끈에 묶였다는 것만으로는 내 것이 아니다: 길들이지 않은 동물의 끈을 마을에서 풀면 마을이 그 동물을 지우므로(ZoneCreatures) 막아 둔다.</li>
 *   <li>마을 울타리에는 끌고 온 생물을 묶을 수 있고, 매듭에 묶은 사람을 적어 그 사람만 푼다. 풀면 생물이 다시 그 사람의 끈에 매인다(떨어진 끈에서 놓여 지워지지 않게).</li>
 *   <li>남의 펫 · 주인 없는 마을 생물(이름표를 붙인 장식 동물 등) · 남이 묶은 매듭 · 남의 배는 그대로 보호한다.</li>
 * </ul>
 */
public final class Mounts {
    private Mounts() {
    }

    /** 엔티티의 영구 자료에 적는 주인: 뽑기 펫(부른 사람) · 놓은 배와 수레(놓은 사람) · 주인 없던 탈것(처음 탄 사람). */
    public static final String OWNER_KEY = "rtshop_pet_owner";
    /** 울타리 매듭에 붙이는 '묶은 사람' 태그의 앞부분 (뒤에 UUID). */
    public static final String KNOT_TAG = "rtshop_knot_";
    /** 울타리에 묶을 때 끈에 묶인 생물을 찾는 거리 (바닐라 LeadItem.bindPlayerMobs 와 같다). */
    static final double TIE_RANGE = 7.0;
    /** 끈의 최대 길이 (바닐라: 10 칸을 넘으면 끊어진다) — 매듭에 묶인 생물을 찾는 거리. */
    static final double LEASH_RANGE = 10.0;

    /** 점검용: 땅 보호를 넘겨 허락한 횟수 · 적은 주인 수. */
    public static volatile int allowedForTest, claimedForTest;

    /** 땅 보호가 막는 자리에서도 이 사람이 이 엔티티를 다뤄도 되는가: 내 것이거나, 내가 묶은 울타리 매듭. */
    public static boolean mayHandle(Player p, Entity e) {
        boolean ok = e instanceof LeashFenceKnotEntity k ? knotMine(p, k) : mine(p, e);
        if (ok) allowedForTest++;
        return ok;
    }

    /** 내 것인가: 내가 탔거나 주인이 나. */
    public static boolean mine(Player p, Entity e) {
        if (p == null || e == null || e instanceof Player) return false;
        if (p.getVehicle() == e || e.hasPassenger(p)) return true;
        UUID o = ownerOf(e);
        if (o == null && legacyPet(e)) {
            // 3.94.10 전에 뽑기로 부른 펫인데 그 모드가 주인을 어디에도 남기지 않았다: 먼저 손댄 사람(보통 그 펫과 함께 다니는 주인)의 것으로 적는다
            e.getPersistentData().putUUID(OWNER_KEY, p.getUUID());
            claimedForTest++;
            return true;
        }
        return o != null && o.equals(p.getUUID());
    }

    /** 펫 뽑기로 부른 펫인가 (3.84 부터 붙는 태그). */
    static boolean legacyPet(Entity e) {
        return e instanceof LivingEntity && e.getTags().contains(com.rtshop.item.PetSummonItem.PET_TAG);
    }

    /**
     * 주인의 UUID (모르면 null). 차례로: 바닐라의 주인(길들인 동물 · 말) → RT Shop 이 적은 주인({@link #OWNER_KEY}) → 그 모드의 주인 메서드
     * (getOwnerUUID · getOwnerId · getOwner …) → 저장 자료의 Owner · OwnerUUID. 엔티티에 손을 댈 때만 물으므로 부담이 없다.
     * 바닐라의 주인이 먼저다: 누가 먼저 탔던 야생 말을 다른 사람이 길들였으면 길들인 사람의 것.
     */
    public static UUID ownerOf(Entity e) {
        if (e == null) return null;
        try {
            if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return o.getOwnerUUID();
        } catch (Throwable ignored) {
        }
        try {
            if (e instanceof AbstractHorse h && h.getOwnerUUID() != null) return h.getOwnerUUID();
        } catch (Throwable ignored) {
        }
        try {
            CompoundTag pd = e.getPersistentData();
            if (pd.hasUUID(OWNER_KEY)) return pd.getUUID(OWNER_KEY);
        } catch (Throwable ignored) {
        }
        if (e instanceof Boat || e instanceof AbstractMinecart) return null;   // 바닐라 배 · 수레에는 주인 자료가 없다
        UUID r = reflectOwner(e);
        return r != null ? r : savedOwner(e);
    }

    /** RT Shop 이 적은 주인이 있는가 (마을이 지우지 않는다 — ZoneCreatures). */
    public static boolean claimed(Entity e) {
        try {
            return e != null && e.getPersistentData().hasUUID(OWNER_KEY);
        } catch (Throwable t) {
            return false;
        }
    }

    private static final Map<Class<?>, Method[]> OWNER_METHODS = new ConcurrentHashMap<>();
    /** getSummoner: Iron's Spells 의 소환수(유령 말 등 — MagicSummon)는 부른 사람을 이렇게 알려 준다. */
    private static final String[] OWNER_NAMES = {"getOwnerUUID", "getOwnerId", "getOwnerUuid", "getOwner", "getSummoner", "getSummonerUUID"};

    private static UUID reflectOwner(Entity e) {
        Method[] ms = OWNER_METHODS.computeIfAbsent(e.getClass(), c -> {
            List<Method> found = new ArrayList<>();
            for (String n : OWNER_NAMES) {
                for (Method m : c.getMethods()) {
                    if (!m.getName().equals(n) || m.getParameterCount() != 0 || m.getReturnType().isPrimitive()) continue;
                    found.add(m);
                    break;
                }
            }
            // 그 밖에 이름에 owner · tamer · summoner 가 든 인자 없는 메서드 (모드마다 다른 이름 — getOwnerUUIDValue, getTamer …)
            for (Method m : c.getMethods()) {
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (m.getParameterCount() != 0 || m.getReturnType().isPrimitive() || m.getReturnType() == Void.TYPE || found.contains(m)) continue;
                if ((n.contains("owner") || n.contains("tamer") || n.contains("summoner")) && !n.contains("team")) found.add(m);
            }
            for (Method m : found) {
                try {
                    m.trySetAccessible();
                } catch (Throwable ignored) {
                }
            }
            return found.toArray(new Method[0]);
        });
        for (Method m : ms) {
            try {
                UUID u = asUuid(m.invoke(e));
                if (u != null) return u;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static UUID asUuid(Object r) {
        if (r instanceof Optional<?> o) r = o.orElse(null);
        if (r instanceof UUID u) return u;
        if (r instanceof Entity en) return en.getUUID();
        if (r instanceof com.mojang.authlib.GameProfile gp) return gp.getId();
        if (r instanceof String s && s.length() == 36) {
            try {
                return UUID.fromString(s);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    private static UUID savedOwner(Entity e) {
        try {
            CompoundTag t = e.saveWithoutId(new CompoundTag());
            for (String k : new String[]{"Owner", "OwnerUUID", "owner", "OwnerId", "ownerUUID"}) {
                if (t.hasUUID(k)) return t.getUUID(k);
                if (t.contains(k, 8)) {
                    UUID u = asUuid(t.getString(k));
                    if (u != null) return u;
                }
            }
            // 그 밖에 이름에 owner · tamer 가 든 칸 (한 단계 안쪽 묶음까지) — 모드마다 다른 이름
            UUID u = ownerIn(t);
            if (u != null) return u;
            for (String k : t.getAllKeys()) {
                if (t.contains(k, 10)) {
                    u = ownerIn(t.getCompound(k));
                    if (u != null) return u;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static UUID ownerIn(CompoundTag t) {
        for (String k : t.getAllKeys()) {
            String n = k.toLowerCase(Locale.ROOT);
            if (!(n.contains("owner") || n.contains("tamer")) || n.contains("team")) continue;
            if (t.hasUUID(k)) return t.getUUID(k);
            if (t.contains(k, 8)) {
                UUID u = asUuid(t.getString(k));
                if (u != null) return u;
            }
            // 옛 방식: xxxMost · xxxLeast 두 칸
            if (k.endsWith("Most") && t.contains(k, 4)) {
                String least = k.substring(0, k.length() - 4) + "Least";
                if (t.contains(least, 4)) {
                    UUID u = new UUID(t.getLong(k), t.getLong(least));
                    if (u.getMostSignificantBits() != 0 || u.getLeastSignificantBits() != 0) return u;
                }
            }
        }
        return null;
    }

    /** 시험용: 주인을 알아보지 못한 엔티티의 owner · tame 가 든 메서드 이름과 저장 칸 (다음에 그 모드를 알아보게 고칠 실마리). */
    public static String ownerHints(Entity e) {
        StringBuilder sb = new StringBuilder();
        try {
            for (Method m : e.getClass().getMethods()) {
                String n = m.getName().toLowerCase(Locale.ROOT);
                if (m.getParameterCount() == 0 && (n.contains("owner") || n.contains("tame") || n.contains("player"))) {
                    sb.append(m.getName()).append(':').append(m.getReturnType().getSimpleName()).append(' ');
                }
            }
            CompoundTag t = e.saveWithoutId(new CompoundTag());
            sb.append("| nbt ");
            for (String k : t.getAllKeys()) sb.append(k).append('(').append(t.getTagType(k)).append(") ");
        } catch (Throwable x) {
            sb.append(x);
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 주인 적기: 놓은 배 · 수레, 처음 탄 주인 없는 탈것

    private static final Map<Class<?>, Boolean> VEHICLE_CLASS = new ConcurrentHashMap<>();

    /** 배 · 수레 같은 탈것(생물이 아닌 것)인가: 바닐라 배 · 수레, 또는 클래스 이름에 Boat · Ship · Cart · Vehicle · Raft · Canoe 가 든 모드 엔티티 (Small Ships 등). */
    public static boolean vehicleLike(Entity e) {
        if (e instanceof Boat || e instanceof AbstractMinecart) return true;
        if (e == null || e instanceof LivingEntity || e instanceof HangingEntity) return false;
        return VEHICLE_CLASS.computeIfAbsent(e.getClass(), c -> {
            for (Class<?> k = c; k != null && k != Entity.class && k != Object.class; k = k.getSuperclass()) {
                String n = k.getSimpleName().toLowerCase(Locale.ROOT);
                if (n.contains("boat") || n.contains("ship") || n.contains("cart") || n.contains("vehicle") || n.contains("raft") || n.contains("canoe")) return true;
            }
            return false;
        });
    }

    /** 처음 탈 때 주인으로 적어도 되는 것인가: 배 · 수레, 또는 길들이지 않고 타는 생물(안장 얹은 돼지 · 스트라이더 · 낙타 · 모드 탈것). 길들이는 중인 말 · 몬스터는 아니다. */
    static boolean claimable(Entity e) {
        if (e == null || e instanceof Player || e instanceof Enemy) return false;
        if (e instanceof LivingEntity) {
            if (e instanceof AbstractHorse h && !h.isTamed() && !(e instanceof net.minecraft.world.entity.animal.camel.Camel)) return false;
            return !(e instanceof TamableAnimal t && !t.isTame());
        }
        return vehicleLike(e);
    }

    /** 탈 때 (LandEvents · EntityMountEvent): 주인 없는 탈것이면 처음 탄 사람을 주인으로 적는다. 적었으면 true. */
    public static boolean claimOnMount(Entity rider, Entity vehicle) {
        if (!(rider instanceof ServerPlayer p) || !claimable(vehicle) || ownerOf(vehicle) != null) return false;
        vehicle.getPersistentData().putUUID(OWNER_KEY, p.getUUID());
        claimedForTest++;
        return true;
    }

    /**
     * 새로 생긴 배 · 수레 (LandEvents · EntityJoinLevelEvent): 8 칸 안에서 배 · 수레(또는 그 모드의 아이템)를 들고 있는 가장 가까운 사람이 놓은 것으로 적는다.
     * 바닐라는 배 · 수레를 세계에 넣은 다음에 손의 아이템을 줄이므로 그때 아직 손에 들려 있다. 적었으면 true.
     */
    public static boolean claimOnPlace(Entity e, Level level, boolean fromDisk) {
        if (fromDisk || !(level instanceof ServerLevel sl)) return false;
        return claimNearest(e, sl.players());
    }

    /** claimOnPlace 의 본체: 이 사람들 가운데 8 칸 안에서 배 · 수레를 든 가장 가까운 사람 (시험은 가짜 플레이어를 건넨다). */
    public static boolean claimNearest(Entity e, List<? extends ServerPlayer> players) {
        if (!vehicleLike(e) || claimed(e)) return false;
        ServerPlayer best = null;
        double bd = 64.0;
        for (ServerPlayer p : players) {
            double d = p.distanceToSqr(e);
            if (d < bd && holdsVehicleItem(p, e)) {
                best = p;
                bd = d;
            }
        }
        if (best == null) return false;
        e.getPersistentData().putUUID(OWNER_KEY, best.getUUID());
        claimedForTest++;
        return true;
    }

    static boolean holdsVehicleItem(Player p, Entity e) {
        ResourceLocation eid = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        for (ItemStack st : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            if (st.isEmpty()) continue;
            Item it = st.getItem();
            if (it instanceof BoatItem || it instanceof MinecartItem) return true;
            ResourceLocation iid = ForgeRegistries.ITEMS.getKey(it);
            if (iid != null && eid != null && !iid.getNamespace().equals("minecraft") && iid.getNamespace().equals(eid.getNamespace())) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 울타리 매듭

    /** 이 매듭을 이 사람이 풀어도(오른쪽 클릭 · 때리기) 되는가: 묶은 사람이 이 사람이거나, (묶은 사람이 적히지 않은 매듭) 묶인 생물이 있고 모두 이 사람의 것. */
    public static boolean knotMine(Player p, LeashFenceKnotEntity k) {
        if (p == null || k == null) return false;
        String me = KNOT_TAG + p.getUUID();
        boolean someone = false;
        for (String t : k.getTags()) {
            if (t.equals(me)) return true;
            if (t.startsWith(KNOT_TAG)) someone = true;
        }
        if (someone) return false;
        List<Mob> tied = tiedTo(k);
        if (tied.isEmpty()) return false;
        for (Mob m : tied) {
            if (!mine(p, m)) return false;
        }
        return true;
    }

    static List<Mob> tiedTo(LeashFenceKnotEntity k) {
        return k.level().getEntitiesOfClass(Mob.class, k.getBoundingBox().inflate(LEASH_RANGE), m -> m.getLeashHolder() == k);
    }

    /** 이 사람이 끌고 있는(끈을 쥔) 생물 — 울타리 자리 둘레 7 칸 (바닐라와 같은 범위). */
    public static List<Mob> led(Player p, Level level, BlockPos pos) {
        AABB box = new AABB(pos.getX() - TIE_RANGE, pos.getY() - TIE_RANGE, pos.getZ() - TIE_RANGE,
                pos.getX() + TIE_RANGE, pos.getY() + TIE_RANGE, pos.getZ() + TIE_RANGE);
        return level.getEntitiesOfClass(Mob.class, box, m -> m.getLeashHolder() == p);
    }

    public static LeashFenceKnotEntity knotAt(Level level, BlockPos pos) {
        for (LeashFenceKnotEntity k : level.getEntitiesOfClass(LeashFenceKnotEntity.class, new AABB(pos).inflate(1.0))) {
            if (k.getPos().equals(pos)) return k;
        }
        return null;
    }

    /**
     * 내 매듭을 푼다 (땅 보호가 막는 자리에서): 묶인 생물을 다시 내 끈에 매고 매듭을 없앤다. 바닐라는 끈을 떨어뜨려 생물을 놓아 주는데,
     * 마을에서 놓인 길들이지 않은 동물은 곧 지워지므로(ZoneCreatures) 내 끈으로 옮긴다. always=false 면 내가 끄는 생물이 있을 때(바닐라가 그것을 이 매듭에 묶는다) 손대지 않는다.
     * 풀었으면 true.
     */
    public static boolean untie(ServerPlayer p, LeashFenceKnotEntity k, boolean always) {
        if (k == null || k.isRemoved()) return false;
        if (!always && !led(p, k.level(), k.getPos()).isEmpty()) return false;
        for (Mob m : tiedTo(k)) m.setLeashedTo(p, true);
        k.playSound(SoundEvents.LEASH_KNOT_BREAK, 1.0F, 1.0F);
        k.discard();
        return true;
    }

    private record Pending(ServerLevel level, BlockPos pos, UUID who) {
    }

    /** 이번 틱에 묶기를 허락한 울타리 (틱 끝에 그 자리 매듭에 묶은 사람을 적는다). 서버 스레드에서만. */
    private static final List<Pending> PENDING = new ArrayList<>();

    /**
     * 마을 울타리에 끌고 온 생물을 묶어도 되는가: 울타리이고, 이 사람이 끄는 생물이 둘레에 있고, 그 자리의 매듭이 없거나 이 사람의 것.
     * 되면 이번 틱 끝에 그 매듭에 묶은 사람을 적는다 (남이 풀지 못하게).
     */
    public static boolean tieToFence(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(BlockTags.FENCES) || led(p, level, pos).isEmpty()) return false;
        LeashFenceKnotEntity k = knotAt(level, pos);
        if (k != null && !knotMine(p, k)) return false;
        PENDING.add(new Pending(level, pos.immutable(), p.getUUID()));
        allowedForTest++;
        return true;
    }

    /** 서버 틱 끝 (LandEvents): 허락한 울타리의 매듭에 묶은 사람을 적는다. 적은 수. */
    public static int tick() {
        if (PENDING.isEmpty()) return 0;
        int n = 0;
        for (Pending t : PENDING) {
            LeashFenceKnotEntity k = knotAt(t.level(), t.pos());
            if (k == null) continue;
            boolean has = false;
            for (String tag : k.getTags()) {
                if (tag.startsWith(KNOT_TAG)) {
                    has = true;
                    break;
                }
            }
            if (!has && k.addTag(KNOT_TAG + t.who())) n++;
        }
        PENDING.clear();
        return n;
    }

    public static void clearRuntime() {
        PENDING.clear();
    }

    /** 마을에서 누구나 쓰도록 정한 블록 목록(castleZoneUsable · castleZoneUsableStorage — 카지노 · 의자 …)에 맞는 엔티티인가 (그 모드의 생물 · 탈 것을 오른쪽 클릭). */
    public static boolean zoneUsableEntity(Entity e) {
        if (e == null || e instanceof LivingEntity && !(e instanceof Mob)) return false;   // 갑옷 거치대 · 플레이어는 아니다
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id == null) return false;
        LandConfig c = LandConfig.get();
        return ZoneUse.match(c.castleZoneUsable, id) || ZoneUse.match(c.castleZoneUsableStorage, id);
    }
}
