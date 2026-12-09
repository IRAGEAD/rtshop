package com.rtshop.arrow;

import com.rtshop.RtShop;
import com.rtshop.notice.Notice;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 4.0.0 최초의 불꽃을 담은 화살 (사용자 12-08 15:30 「매우 강력한 화살 · 특별한 의뢰나 퀘스트로 얻게」, 15:31 「이펙트를 특별하게」,
 * 15:41 답: 「가 · ×3 · 낙인 초당 3 · 파문 8 · 대기 10초」 · 「종장 뒤 숨은 이야기 네 걸음」 · 「한 발 · 쏘면 돌아옴」).
 * <ul>
 *   <li>한 사람에 한 발: 숨은 이야기 「최초의 불꽃」 마지막 걸음의 표식(first_flame_arrow)이 있으면 손에 들려 준다. 잃으면(죽음 · 상자 · 남의 손) 곧 다시 손에 —
 *       화살마다 번호(id)가 있어 옛 번호의 것은 재로 사라진다.</li>
 *   <li>버릴 수 없음 · 팔 수 없음 · 땅에 떨어지지 않음 · 활에만 (쇠뇌 안 됨) · 바퀴에서 골랐거나 왼손에 들었을 때만 나간다.</li>
 *   <li>맞으면 피해 ×3 (언데드 ×1.5 더) · 낙인 5초 동안 초당 3 (불 면역 · 물도 소용없음) · 맞은 자리 둘레 3칸에 파문 8 (나 · 파티 · 우리 펫은 무사).</li>
 *   <li>맞히거나 3초가 지나면 불티가 되어 주인에게 돌아온다 · 쏜 뒤 10초 동안 다시 쏠 수 없음 (아이템 재사용 대기).</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class FirstFlame {
    private FirstFlame() {
    }

    /** 숨은 이야기 마지막 걸음이 주는 표식 (이것이 있으면 화살을 들려 준다). */
    public static final String FLAG = "first_flame_arrow";
    public static final String ITEM_ID = RtShop.MODID + ":first_flame_arrow";
    public static final double DAMAGE_MUL = 3.0, UNDEAD_MUL = 1.5;
    public static final int BRAND_TICKS = 100;
    public static final float BRAND_DAMAGE = 3.0F;
    /**
     * 4.4.0 (사용자 12-09 18:09 「성능도 재검토」 → 답 「나 · 낙인 · 파문이 피해를 따라감」): 맞힘 ×3 은 그대로, 낙인 = 맞힌 피해의 25% 를 5초에 나눠
     * (초당 5%, 적어도 초당 BRAND_DAMAGE), 파문 = 맞힌 피해의 30% (적어도 RIPPLE_DAMAGE). 맞힌 피해 = 화살이 친 그대로의 값 (치명 포함, 강화 · 직업 보정 앞 —
     * 낙인 · 파문도 이 화살이 주는 피해라 같은 보정을 받으므로, 결국 보정 뒤 맞힌 피해의 25% · 30%).
     */
    public static final double BRAND_SHARE = 0.25, RIPPLE_SHARE = 0.30;
    public static final double RIPPLE_RADIUS = 3.0;
    public static final float RIPPLE_DAMAGE = 8.0F;

    /** 맞힌 피해 hit 에서 낙인의 초당 피해 (적어도 BRAND_DAMAGE). */
    public static float brandPerSecond(float hit) {
        return Math.max(BRAND_DAMAGE, (float) (hit * BRAND_SHARE / (BRAND_TICKS / 20.0)));
    }

    /** 맞힌 피해 hit 에서 파문의 피해 (적어도 RIPPLE_DAMAGE). */
    public static float rippleDamage(float hit) {
        return Math.max(RIPPLE_DAMAGE, (float) (hit * RIPPLE_SHARE));
    }
    public static final int COOLDOWN = 200, RETURN_AFTER = 60;
    /** 아이템의 표식 (주인 · 번호) · 사람의 기록 (지금 번호 · 날아가 있는 동안의 게임 시간). */
    static final String TAG = "rtshop_ff", K_OWNER = "o", K_ID = "id", DATA = "rtshop_ff", K_OUT = "out";
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(RtShop.MODID, "first_flame"));
    public static volatile int fadedForTest, issuedForTest, returnedForTest;

    // ------------------------------------------------------------------ 아이템

    public static boolean is(ItemStack s) {
        return s != null && !s.isEmpty() && s.getItem() instanceof FirstFlameArrowItem;
    }

    public static UUID ownerOf(ItemStack s) {
        CompoundTag t = s.getTagElement(TAG);
        return t != null && t.hasUUID(K_OWNER) ? t.getUUID(K_OWNER) : null;
    }

    public static String idOf(ItemStack s) {
        CompoundTag t = s.getTagElement(TAG);
        return t == null ? "" : t.getString(K_ID);
    }

    static ItemStack make(Player p, String id) {
        ItemStack s = new ItemStack(EffectArrows.FIRST_FLAME.get());
        CompoundTag t = s.getOrCreateTagElement(TAG);
        t.putUUID(K_OWNER, p.getUUID());
        t.putString(K_ID, id);
        return s;
    }

    static CompoundTag data(Player p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag d = per.getCompound(DATA);
        per.put(DATA, d);
        root.put(Player.PERSISTED_NBT_TAG, per);
        return d;
    }

    public static String currentId(Player p) {
        return data(p).getString(K_ID);
    }

    /** 이 사람의 지금 화살인가 (주인 · 번호). 화면 쪽은 주인만 본다. */
    public static boolean valid(Player p, ItemStack s) {
        if (!is(s) || p == null || !p.getUUID().equals(ownerOf(s))) return false;
        return p.level().isClientSide() || idOf(s).equals(currentId(p));
    }

    /**
     * 이 활로 지금 이 불꽃 화살을 쏠 수 있는가: 활(쇠뇌 안 됨) · 내 것 · 재사용 대기 아님 · 바퀴에서 골랐거나 왼손에 들었음.
     * (바닐라가 가방 앞 칸부터 고르다 이 화살을 집어도, 고르지 않았으면 다른 화살로 쏜다 — 귀한 한 발을 모르게 쓰지 않게.)
     */
    public static boolean usable(Player p, ItemStack s, ItemStack weapon) {
        if (!is(s) || !(weapon.getItem() instanceof BowItem) || !valid(p, s)) return false;
        if (p.getCooldowns().isOnCooldown(s.getItem())) return false;
        return ArrowPick.base(ArrowPick.keyFor(p)).equals(ITEM_ID) || p.getOffhandItem() == s;
    }

    /** 불꽃 화살을 빼고 이 무기가 쏠 화살 (왼손 → 가방 앞 칸부터). 없으면 창작 모드는 화살, 아니면 빈 것. */
    static ItemStack fallback(Player p, ProjectileWeaponItem pw) {
        Predicate<ItemStack> ammo = pw.getAllSupportedProjectiles();
        if (ammo.test(p.getOffhandItem()) && !is(p.getOffhandItem())) return p.getOffhandItem();
        for (ItemStack s : p.getInventory().items) if (ammo.test(s) && !is(s)) return s;
        return p.getAbilities().instabuild ? new ItemStack(Items.ARROW) : ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ 들려 주기 · 거두기

    /** 4.4.0: 창작 모드에서는 화살을 마우스로 옮기는 동안 서버에 빈 칸으로 보인다 — 마지막으로 본 뒤 이만큼(5초)은 새 화살을 주지 않고 기다린다. */
    public static final int CREATIVE_GRACE = 100;
    /** 4.4.0: 묶이지 않은 것이 재가 될 때 관리자에게 시험 명령을 알려 주는 사이 (같은 사람에게 1분에 한 번). */
    public static final int HINT_EVERY = 1200;
    private static final java.util.Map<UUID, Long> SEEN = new java.util.concurrent.ConcurrentHashMap<>(), HINTED = new java.util.concurrent.ConcurrentHashMap<>();
    public static volatile int adoptedForTest, hintedForTest;

    /**
     * 1초마다: 가방 · 엔더 상자 · 손에 쥔 것(창 안의 마우스)의 불꽃 화살 가운데 한 발만 남긴다 — 표식이 있는 사람의 지금 번호의 것.
     * 4.4.0 (사용자 12-09 17:48 「테스트 하려고 하는데 자꾸 인벤토리에서 사라져」): 창작 모드는 시험용 — 지금 번호의 것이 없으면 주인 없는 것
     * (창작 탭 · JEI · /give) 이나 내 옛 번호의 것 하나를 나에게 묶어 남긴다 (표식은 주지 않음 — 생존 모드로 돌아가 표식이 없으면 재가 된다).
     * 나머지(남의 것 · 옛 번호 · 두 번째)는 재로 사라지고, 표식이 있는데 한 발도 없고 날아가 있지도 않으면 새 번호로 들려 준다. 들려 주었으면 true.
     */
    public static boolean check(ServerPlayer p) {
        boolean owner = QuestManager.hasFlag(p, FLAG);
        boolean test = p.isCreative();
        String cur = currentId(p);
        List<ItemStack> found = new ArrayList<>();
        List<Runnable> remove = new ArrayList<>();
        gather(p.getInventory(), found, remove);
        gather(p.getEnderChestInventory(), found, remove);
        ItemStack carried = p.containerMenu == null ? ItemStack.EMPTY : p.containerMenu.getCarried();
        if (is(carried)) {
            found.add(carried);
            remove.add(() -> p.containerMenu.setCarried(ItemStack.EMPTY));
        }
        int keep = -1;
        if ((owner || test) && !cur.isEmpty()) {
            for (int i = 0; i < found.size() && keep < 0; i++) {
                if (p.getUUID().equals(ownerOf(found.get(i))) && cur.equals(idOf(found.get(i)))) keep = i;
            }
        }
        if (keep < 0 && test) {
            for (int i = 0; i < found.size() && keep < 0; i++) {
                UUID o = ownerOf(found.get(i));
                if (o == null || o.equals(p.getUUID())) keep = i;
            }
            if (keep >= 0) cur = adopt(p, found.get(keep));
        }
        int faded = 0;
        boolean loose = false;
        for (int i = 0; i < found.size(); i++) {
            if (i == keep) {
                if (found.get(i).getCount() > 1) found.get(i).setCount(1);
                continue;
            }
            if (ownerOf(found.get(i)) == null) loose = true;
            remove.get(i).run();
            faded++;
        }
        long now = p.level().getGameTime();
        if (keep >= 0) SEEN.put(p.getUUID(), now);
        if (faded > 0) {
            fadedForTest += faded;
            Notice.send(p, Component.translatable("rtshop.firstflame.faded").withStyle(ChatFormatting.GOLD), true);
            if (loose) hint(p, now);
        }
        if (!owner || keep >= 0 || data(p).getLong(K_OUT) > now) return false;
        Long seen = SEEN.get(p.getUUID());
        if (test && seen != null && now >= seen && now - seen < CREATIVE_GRACE) return false;
        String id = UUID.randomUUID().toString();
        ItemStack s = make(p, id);
        if (!p.getInventory().add(s)) {
            if (p.tickCount % 200 < 20) Notice.send(p, Component.translatable("rtshop.firstflame.no_room").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        boolean first = cur.isEmpty();
        CompoundTag d = data(p);
        d.putString(K_ID, id);
        d.putLong(K_OUT, 0L);
        issuedForTest++;
        Notice.send(p, Component.translatable(first ? "rtshop.firstflame.given" : "rtshop.firstflame.back").withStyle(ChatFormatting.GOLD), true);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.4F);
        return true;
    }

    private static void gather(Container c, List<ItemStack> found, List<Runnable> remove) {
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (!is(s)) continue;
            int at = i;
            found.add(s);
            remove.add(() -> c.setItem(at, ItemStack.EMPTY));
        }
    }

    /** 4.4.0 창작 모드의 시험용: 이 화살을 이 사람의 지금 번호로 묶는다 (번호가 없으면 새로 — 표식은 주지 않는다). 그 번호. */
    static String adopt(ServerPlayer p, ItemStack s) {
        String id = currentId(p);
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            data(p).putString(K_ID, id);
        }
        CompoundTag t = s.getOrCreateTagElement(TAG);
        t.putUUID(K_OWNER, p.getUUID());
        t.putString(K_ID, id);
        adoptedForTest++;
        return id;
    }

    /**
     * 4.4.0: 주인 없는 것(창작 탭 · JEI · /give)이 재가 되었을 때 관리자에게만 시험하는 길을 알려 준다 — 숨은 이야기의 표식을 주는 명령
     * (눌러서 채팅 칸에 넣음). 같은 사람에게 1분에 한 번.
     */
    static void hint(ServerPlayer p, long now) {
        if (!p.hasPermissions(2)) return;
        Long last = HINTED.get(p.getUUID());
        if (last != null && now >= last && now - last < HINT_EVERY) return;
        HINTED.put(p.getUUID(), now);
        hintedForTest++;
        String cmd = "/rtshop quest flag " + p.getGameProfile().getName() + " set " + FLAG;
        Component link = Component.literal(cmd).withStyle(st -> st.withColor(ChatFormatting.AQUA).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, cmd))
                .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                        Component.translatable("rtshop.firstflame.test_hint_hover"))));
        p.sendSystemMessage(Component.translatable("rtshop.firstflame.test_hint", link).withStyle(ChatFormatting.GRAY));
    }

    /** 점검용: 창작 모드에서 마지막으로 본 때를 그만큼 앞당긴다 (기다림이 지난 것처럼). */
    public static void ageSeenForTest(ServerPlayer p, long ticks) {
        SEEN.computeIfPresent(p.getUUID(), (k, v) -> v - ticks);
    }

    /** 쏘았다: 날아가 있는 동안(최대 10초)은 새로 들려 주지 않는다. */
    static void launched(ServerPlayer p) {
        data(p).putLong(K_OUT, p.level().getGameTime() + COOLDOWN);
    }

    /** 불티가 주인에게 돌아옴: 지금 번호의 화살이면 가방으로 (창작 모드라 줄지 않았으면 더 주지 않음), 맞은 자리에서 주인까지 불티 줄. */
    public static void comeBack(ServerLevel level, Vec3 from, Entity owner, String id) {
        if (!(owner instanceof ServerPlayer p) || p.isRemoved() || id == null || id.isEmpty()) return;
        CompoundTag d = data(p);
        if (!id.equals(d.getString(K_ID))) return;   // 옛 번호 (그새 새로 들려 줌)
        d.putLong(K_OUT, 0L);
        boolean have = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (valid(p, p.getInventory().getItem(i))) have = true;
        if (!have && !p.getInventory().add(make(p, id))) return;   // 가방이 차 있으면 check 가 빈칸이 날 때 다시 들려 준다
        returnedForTest++;
        if (p.level() == level) {
            // 4.4.1 (그림 「나 · 태양」): 긴 꼬리의 금빛 혜성이 COMET_TICKS 틱에 걸쳐 주인 손으로 (아이템은 벌써 가방에)
            Vec3 first = p.position().add(0, p.getBbHeight() * 0.6, 0);
            DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.82F, 0.38F), 1.1F);
            DustParticleOptions white = new DustParticleOptions(new Vector3f(1.0F, 0.98F, 0.9F), 1.3F);
            later(level, COMET_TICKS, (l, step) -> {
                Vec3 to = p.isRemoved() || p.level() != l ? first : p.position().add(0, p.getBbHeight() * 0.6, 0);
                Vec3 d2 = to.subtract(from);
                double u0 = step / (double) COMET_TICKS, u1 = (step + 1) / (double) COMET_TICKS;
                int n = (int) Math.min(24, Math.max(4, d2.length() * 2 / COMET_TICKS + 4));
                for (int i = 0; i <= n; i++) {
                    Vec3 at = from.add(d2.scale(u0 + (u1 - u0) * i / n));
                    l.sendParticles(gold, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0);
                }
                Vec3 head = from.add(d2.scale(u1));
                l.sendParticles(white, head.x, head.y, head.z, 3, 0.05, 0.05, 0.05, 0);
                l.sendParticles(ParticleTypes.END_ROD, head.x, head.y, head.z, 1, 0.02, 0.02, 0.02, 0.005);
                cometStepsForTest++;
            });
        }
        level.playSound(null, p.getX(), p.getY(), p.getZ(), ArrowSounds.FF_RETURN.get(), SoundSource.PLAYERS, ArrowSounds.FF_RETURN_VOL, 1.0F);
    }

    // ------------------------------------------------------------------ 낙인 (5초 동안 초당 3, 불 면역 · 물도 소용없음)

    private static final class Brand {
        Level level;
        LivingEntity target;
        Entity owner;
        Entity arrow;
        int left;
        float dmg = BRAND_DAMAGE;
    }

    private static final List<Brand> BRANDS = new ArrayList<>();

    public static void brand(LivingEntity target, Entity owner, Entity arrow, float perSecond) {
        synchronized (BRANDS) {
            for (Brand b : BRANDS) {
                if (b.target == target) {
                    b.left = BRAND_TICKS;   // 다시 맞으면 처음부터 (겹치지 않음 — 더 센 쪽으로)
                    b.owner = owner;
                    b.arrow = arrow;
                    b.dmg = Math.max(b.dmg, perSecond);
                    return;
                }
            }
            Brand b = new Brand();
            b.level = target.level();
            b.target = target;
            b.owner = owner;
            b.arrow = arrow;
            b.left = BRAND_TICKS;
            b.dmg = perSecond;
            BRANDS.add(b);
        }
    }

    public static DamageSource source(Level level, Entity direct, Entity owner) {
        var reg = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        var h = reg.getHolder(DAMAGE);
        if (h.isPresent()) return new DamageSource(h.get(), direct, owner);
        return level.damageSources().indirectMagic(direct == null ? owner : direct, owner);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            tickBrands();
            tickLater();
        }
    }

    static void tickBrands() {
        List<Brand> now;
        synchronized (BRANDS) {
            if (BRANDS.isEmpty()) return;
            now = new ArrayList<>(BRANDS);
        }
        List<Brand> done = new ArrayList<>();
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.3F), 1.0F);
        for (Brand b : now) {
            LivingEntity t = b.target;
            if (t == null || !t.isAlive() || t.isRemoved() || --b.left < 0) {
                done.add(b);
                continue;
            }
            if (t.level() instanceof ServerLevel sl) {
                if (b.left % 4 == 0) {
                    // 4.4.1 (그림 「나 · 태양」): 맞은 것의 머리 위에 작은 해가 떠서 빛을 내리쬠
                    double sy = t.getY() + t.getBbHeight() + 0.55;
                    sl.sendParticles(ParticleTypes.END_ROD, t.getX(), sy, t.getZ(), 1, 0.02, 0.02, 0.02, 0);
                    sl.sendParticles(gold, t.getX(), sy, t.getZ(), 5, 0.16, 0.16, 0.16, 0);
                    if (b.left % 8 == 0) {
                        for (int i = 0; i < 3; i++) {
                            sl.sendParticles(gold, t.getX() + (sl.random.nextDouble() - 0.5) * t.getBbWidth() * 0.8, sy - 0.3 - i * 0.28,
                                    t.getZ() + (sl.random.nextDouble() - 0.5) * t.getBbWidth() * 0.8, 1, 0, 0, 0, 0);
                        }
                        sl.sendParticles(ParticleTypes.FLAME, t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ(), 2, t.getBbWidth() * 0.35, t.getBbHeight() * 0.35, t.getBbWidth() * 0.35, 0.01);
                    }
                    brandSunsForTest++;
                }
                if (b.left % 20 == 0) {
                    t.invulnerableTime = 0;
                    t.hurt(source(sl, b.arrow, b.owner), b.dmg);
                    sl.playSound(null, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), ArrowSounds.FF_BRAND.get(), SoundSource.PLAYERS, ArrowSounds.FF_BRAND_VOL,
                            0.95F + sl.random.nextFloat() * 0.1F);
                    sl.sendParticles(ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(), 4, 0.2, 0.3, 0.2, 0.03);
                }
            }
        }
        synchronized (BRANDS) {
            BRANDS.removeAll(done);
        }
    }

    public static void tickForTest(int n) {
        for (int i = 0; i < n; i++) tickBrands();
    }

    public static boolean brandedForTest(LivingEntity e) {
        synchronized (BRANDS) {
            for (Brand b : BRANDS) if (b.target == e) return true;
        }
        return false;
    }

    public static void clearForTest() {
        synchronized (BRANDS) {
            BRANDS.clear();
        }
        synchronized (LATER) {
            LATER.clear();
        }
    }

    // ------------------------------------------------------------------ 파문 · 맞은 자리의 연출

    /** 맞은 자리 둘레 3칸에 피해 dmg (4.4.0: 맞힌 피해의 30%, 적어도 8 — 바로 맞은 것 · 나 · 파티 · 우리 펫 · 갑옷 거치대는 빼고). 맞은 수. */
    static int ripple(ServerLevel sl, Vec3 at, Entity arrow, Entity owner, Entity direct, float dmg) {
        int n = 0;
        DamageSource src = source(sl, arrow, owner);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(RIPPLE_RADIUS))) {
            if (e == direct || !e.isAlive() || e.distanceToSqr(at) > RIPPLE_RADIUS * RIPPLE_RADIUS + 1.0 || EffectArrow.spared(sl, e, owner)) continue;
            if (e.hurt(src, dmg)) {
                Vec3 d = e.position().subtract(at);
                double len = Math.max(0.3, d.horizontalDistance());
                e.push(d.x / len * 0.4, 0.2, d.z / len * 0.4);
                e.hurtMarked = true;
                n++;
            }
        }
        return n;
    }

    /** 불기둥 · 두 겹 고리 · 날아드는 글자(마법 부여 글자) · 종소리 · 둘레 사람들 화면 가장자리에 금빛. */
    /**
     * 4.4.1 (사용자 12-09 18:4x 답 그림 「나 · 태양」 · 소리 「ㄷ · 태양 폭발」): 맞은 자리에 작은 해가 터진다 — 번쩍 · 흰 금빛 몸 · 사방으로 뻗는 빛살 스물넷 ·
     * 땅에 충격파 고리 셋 (1 · 2 · 3칸, 2틱 사이로 — 파문의 넓이) · 아주 큰 폭음 (96칸). 둘레 24칸 안의 사람은 화면 가장자리가 금빛으로 번쩍 (전과 같음).
     */
    public static void impactFx(ServerLevel sl, Vec3 at) {
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.42F), 1.8F);
        DustParticleOptions white = new DustParticleOptions(new Vector3f(1.0F, 0.98F, 0.9F), 1.6F);
        double cy = at.y + 0.9;
        sl.sendParticles(ParticleTypes.FLASH, at.x, cy, at.z, 1, 0, 0, 0, 0);
        sl.sendParticles(white, at.x, cy, at.z, 40, 0.32, 0.32, 0.32, 0);
        sl.sendParticles(gold, at.x, cy, at.z, 50, 0.6, 0.6, 0.6, 0);
        for (int i = 0; i < SUN_RAYS; i++) {   // 고르게 흩은 구면 위의 빛살 (해바라기 씨 꼴)
            double u = (i + 0.5) / SUN_RAYS, phi = Math.acos(1 - 2 * u), th = Math.PI * (1 + Math.sqrt(5)) * i;
            double dx = Math.sin(phi) * Math.cos(th), dy = Math.cos(phi), dz = Math.sin(phi) * Math.sin(th);
            sl.sendParticles(ParticleTypes.END_ROD, at.x + dx * 0.3, cy + dy * 0.3, at.z + dz * 0.3, 0, dx, dy, dz, 0.38);
            sl.sendParticles(ParticleTypes.END_ROD, at.x + dx * 0.3, cy + dy * 0.3, at.z + dz * 0.3, 0, dx, dy, dz, 0.22);
        }
        sl.sendParticles(ParticleTypes.FLAME, at.x, cy, at.z, 30, 0.5, 0.5, 0.5, 0.08);
        sl.sendParticles(ParticleTypes.LAVA, at.x, cy, at.z, 6, 0.4, 0.3, 0.4, 0);
        ring(sl, at, RIPPLE_RADIUS / 3.0, 0);   // 첫 고리는 바로, 나머지 둘은 2틱 · 4틱 뒤
        later(sl, 4, (l, step) -> {
            if (step == 1) ring(l, at, RIPPLE_RADIUS * 2 / 3.0, 1);
            if (step == 3) ring(l, at, RIPPLE_RADIUS, 2);
        });
        sl.playSound(null, at.x, at.y, at.z, ArrowSounds.FF_IMPACT.get(), SoundSource.PLAYERS, ArrowSounds.FF_IMPACT_VOL, 1.0F);
        impactsForTest++;
        for (ServerPlayer sp : sl.players()) {
            double d = sp.distanceToSqr(at);
            if (d > 24 * 24 || sp instanceof FakePlayer || sp.connection == null) continue;
            float strength = (float) Math.max(0.25, 1.0 - Math.sqrt(d) / 24.0);
            com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp),
                    new com.rtshop.net.StoryPacket(com.rtshop.net.StoryPacket.FLAME, Float.toString(strength)));
        }
    }

    public static final int SUN_RAYS = 24, COMET_TICKS = 8;
    public static volatile int impactsForTest, ringsForTest, cometStepsForTest, brandSunsForTest;

    /** 땅 위 반지름 r 의 충격파 고리 (k = 몇째 — 바깥일수록 붉게). */
    static void ring(ServerLevel sl, Vec3 at, double r, int k) {
        DustParticleOptions gold = new DustParticleOptions(new Vector3f(1.0F, 0.86F - k * 0.1F, 0.46F - k * 0.12F), 1.5F);
        int n = (int) Math.max(12, r * 22);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            double x = at.x + Math.cos(a) * r, z = at.z + Math.sin(a) * r;
            sl.sendParticles(gold, x, at.y + 0.12, z, 1, 0.03, 0.02, 0.03, 0);
            if (i % 3 == 0) sl.sendParticles(ParticleTypes.END_ROD, x, at.y + 0.12, z, 0, Math.cos(a), 0.12, Math.sin(a), 0.07);
        }
        ringsForTest++;
    }

    /** 몇 틱에 걸쳐 그리는 연출 (충격파 고리 · 돌아오는 혜성) — 서버 틱마다 step 0, 1, … */
    private static final class Later {
        ServerLevel level;
        int step, steps;
        java.util.function.BiConsumer<ServerLevel, Integer> fn;
    }

    private static final List<Later> LATER = new ArrayList<>();

    static void later(ServerLevel sl, int steps, java.util.function.BiConsumer<ServerLevel, Integer> fn) {
        Later l = new Later();
        l.level = sl;
        l.steps = steps;
        l.fn = fn;
        synchronized (LATER) {
            LATER.add(l);
        }
    }

    static void tickLater() {
        List<Later> now;
        synchronized (LATER) {
            if (LATER.isEmpty()) return;
            now = new ArrayList<>(LATER);
        }
        List<Later> done = new ArrayList<>();
        for (Later l : now) {
            try {
                l.fn.accept(l.level, l.step);
            } catch (RuntimeException ex) {
                l.step = l.steps;
            }
            if (++l.step >= l.steps) done.add(l);
        }
        synchronized (LATER) {
            LATER.removeAll(done);
        }
    }

    /** 점검용: 남은 연출을 n 틱 돌린다. */
    public static void laterForTest(int n) {
        for (int i = 0; i < n; i++) tickLater();
    }

    // ------------------------------------------------------------------ 묶임 (버리기 · 땅에 떨어지기 · 접속)

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onToss(ItemTossEvent e) {
        try {
            onToss$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onToss", rtshop$t);
        }
    }

    private static void onToss$safe(ItemTossEvent e) {
        ItemStack s = e.getEntity().getItem();
        if (!is(s)) return;
        e.setCanceled(true);
        if (e.getPlayer() instanceof ServerPlayer p) {
            if (valid(p, s)) p.getInventory().add(s.copy());
            Notice.send(p, Component.translatable("rtshop.firstflame.no_drop").withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** 4.4.0: 이 화살이 친 그대로의 피해 (치명 포함 · 강화 · 직업 · 보스 보정 앞) 를 화살에 적는다 — 낙인 · 파문의 바탕. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAttack(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        try {
            onAttack$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(net.minecraftforge.event.entity.living.LivingAttackEvent e) {
        if (e.getSource().getDirectEntity() instanceof FirstFlameArrow a && e.getSource().is(net.minecraft.world.damagesource.DamageTypes.ARROW)) a.rawHit = e.getAmount();
    }

    /** 어떤 길로든 땅에 떨어지려는 불꽃 화살(쓰러짐 · 부서진 상자 …)은 떨어지지 않는다 — 주인의 손에는 곧 다시 들린다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent e) {
        try {
            onJoin$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof ItemEntity ie) || !is(ie.getItem())) return;
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent e) {
        try {
            onPlayerTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (p.tickCount % 20 == 7) check(p);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        try {
            onLogin$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) check(p);
    }

    /** 4.4.0: 나간 사람의 창작 모드 기다림 · 알림 기록을 지운다. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        try {
            onLogout$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent e) {
        SEEN.remove(e.getEntity().getUUID());
        HINTED.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        try {
            onRespawn$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("FirstFlame.onRespawn", rtshop$t);
        }
    }

    private static void onRespawn$safe(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) check(p);
    }

    /** 점검용: 그 사람의 기록을 지운다. */
    public static void resetForTest(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        per.remove(DATA);
        root.put(Player.PERSISTED_NBT_TAG, per);
        SEEN.remove(p.getUUID());
        HINTED.remove(p.getUUID());
    }

    public static MinecraftServer serverOf(Entity e) {
        return e.level().getServer();
    }
}
