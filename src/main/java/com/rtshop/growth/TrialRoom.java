package com.rtshop.growth;

import com.google.gson.JsonObject;
import com.rtshop.RtShop;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 4.2.0 직업 시련 방 (사용자 12-09 00:46 「블레이드 시련의 방은 옛 수련장으로」 · 0시 답 「튕겨내기 몇 번 + 쓰러뜨리기 · 보통」).
 * 기억의 차원 (StoryArena.level) 의 z = 4096 줄에 칸마다 옛 수련장을 짓고, 그 사람만 들어간다. 내 가방은 맡기고 (persistent data) 시련 장비로 싸운다.
 * 시련관 「검의 그림자」 (위더 스켈레톤 — 시듦 없음) 가 2.5 ~ 4초마다 큰 공격을 예고하고 (1초 · 2차 0.8초), 예고의 끝 0.45 · 0.35초 안에 맞받아치면 튕겨내기
 * (3초 비틀거림 · 받는 피해 2배). 못 하면 큰 피해. 튕겨내기 3번 전에는 시련관의 체력이 1 아래로 내려가지 않는다. 이기면 시련 표식, 지면 (치명 피해를 막아) 실패.
 * 어느 쪽이든 가방 · 체력을 돌려받고 처음 자리로. 접속을 끊으면 진 것으로 하고 다음 접속 때 돌려준다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class TrialRoom {
    private TrialRoom() {
    }

    public static final String MASTER_TAG = "rtshop_trial_master";
    /** 4.3.0: 시련이 부른 몹 (소서러 시련의 별빛 정령) — 처치 · 전리품 · 경험치로 치지 않는다. */
    public static final String ADD_TAG = TrialSorcerer.ADD_TAG;
    private static final String NBT_STASH = "rtshop_trial_stash", NBT_FROM = "rtshop_trial_from", NBT_HEALTH = "rtshop_trial_health";
    private static final int SPACING = 256, ROW_Z = 4096, FLOOR_Y = 100, R = 8;

    // 고른 수치 「보통」 (plan_promotion_1208.md 8절) — 1차 · 2차
    public static final int NEED_PARRIES = 3;
    public static final float[] MASTER_HP = {200F, 400F}, BIG_HIT = {8F, 12F}, SWING = {3F, 4F};
    public static final int[] WINDUP = {20, 16}, WINDOW = {9, 7};
    public static final int STAGGER = 60, IDLE_MIN = 50, IDLE_MAX = 80, LIMIT = 20 * 60 * 5;
    public static final float STAGGER_MUL = 2.0F, BIG_REACH = 4.5F;

    public static final int IDLE = 0, WIND = 1, DAZED = 2;

    public static final class Session {
        public UUID player;
        public String job;
        public int stage, slot, parries, phase = IDLE;
        public UUID master;
        /** 세운 시련관 그 자체 — 방의 청크가 막 실려 아직 「보이는」 상태가 아니면 level.getEntity 가 못 찾는다 (같은 틱 · 시험). */
        public LivingEntity masterRef;
        public long started, phaseEnd;
        public boolean over;
        // 4.3.0 다른 직업 시련의 셈 (TrialKind): 밀려난 수 · 투지 겹 · 다음 행동 · 보호막 · 시련 마나 · 둘레를 도는 각 · 돌진 방향 · 부른 몹
        public int misses, stacks;
        public long stackUntil, nextAct, nextAdd, pushAt;
        public float shield, shieldMax, mana;
        public double angle, dir = 1, tx, tz;
        public boolean pushCheck;
        public final java.util.List<UUID> adds = new ArrayList<>();
    }

    /** 4.3.0: 직업마다의 시련 (검사 = 이 파일의 옛 수련장 · 튕겨내기 그대로). */
    static final Map<String, TrialKind> KINDS = Map.of("warrior", new TrialFighter(), "tank", new TrialGuardian(), "archer", new TrialHunter(), "mage", new TrialSorcerer());

    static TrialKind kind(Session s) {
        return s == null ? null : KINDS.get(s.job);
    }

    static BlockPos centerOf(MinecraftServer server, Session s) {
        return center(server, s.slot);
    }

    /** 시련관이 사람을 친다 (시련이 정한 공격 — 막지 않음). */
    static void masterHit(ServerPlayer p, Entity m, float damage, double knock) {
        bigHit = true;
        try {
            p.hurt(m.level().damageSources().mobAttack((LivingEntity) m), damage);
        } finally {
            bigHit = false;
        }
        if (knock > 0) {
            p.knockback(knock, m.getX() - p.getX(), m.getZ() - p.getZ());
            p.hurtMarked = true;
        }
    }

    static void hudNow(ServerPlayer p, Session s, ServerLevel level) {
        hud(p, s, level);
    }

    /** 이 시련의 시련관 (찾지 못하면 세운 것 그대로). */
    static Entity master(MinecraftServer server, Session s) {
        Entity e = level(server).getEntity(s.master);
        return e != null ? e : s.masterRef;
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    static long now;
    static final java.util.Random RNG = new java.util.Random();

    /** 점검용: 기억의 차원 대신 오버월드 먼 하늘 (가짜 플레이어는 차원을 옮길 수 없다). */
    public static boolean testOverworld;

    public static Map<UUID, Session> sessionsForTest() {
        return SESSIONS;
    }

    public static ServerLevel level(MinecraftServer server) {
        return testOverworld ? server.overworld() : com.rtshop.story.StoryArena.level(server);
    }

    public static BlockPos center(MinecraftServer server, int slot) {
        if (!testOverworld && server.getLevel(com.rtshop.story.StoryArena.DIM) != null) return new BlockPos(slot * SPACING, FLOOR_Y, ROW_Z);
        return new BlockPos(-30000 - slot * SPACING, 290, -26000);
    }

    public static Session of(ServerPlayer p) {
        return p == null ? null : SESSIONS.get(p.getUUID());
    }

    public static Session ofMaster(Entity e) {
        if (e == null || !e.getTags().contains(MASTER_TAG)) return null;
        for (Session s : SESSIONS.values()) if (e.getUUID().equals(s.master)) return s;
        return null;
    }

    /** 들어갈 수 없는 까닭 (언어 키) 또는 null. */
    public static String cannotEnter(ServerPlayer p, String job, int stage) {
        if (SESSIONS.containsKey(p.getUUID())) return "rtshop.trial.err.already";
        if (p.getPersistentData().contains(NBT_STASH)) return "rtshop.trial.err.stash";
        if (!Promotion.READY.contains(job)) return "rtshop.promo.err.building";
        if (p.isPassenger()) p.stopRiding();
        return null;
    }

    // ------------------------------------------------------------------ 들어가기 · 나오기

    public static boolean enter(ServerPlayer p, String job, int stage) {
        MinecraftServer server = p.server;
        int slot = 0;
        java.util.Set<Integer> used = new java.util.HashSet<>();
        for (Session s : SESSIONS.values()) used.add(s.slot);
        while (used.contains(slot)) slot++;
        ServerLevel level = level(server);
        BlockPos c = center(server, slot);
        TrialKind k = KINDS.get(job);
        if (k == null) build(level, c);
        else k.build(level, c);
        // 처음 자리 · 체력 · 가방을 맡긴다
        CompoundTag from = new CompoundTag();
        from.putString("dim", p.level().dimension().location().toString());
        from.putDouble("x", p.getX());
        from.putDouble("y", p.getY());
        from.putDouble("z", p.getZ());
        from.putFloat("yaw", p.getYRot());
        from.putFloat("pitch", p.getXRot());
        p.getPersistentData().put(NBT_FROM, from);
        p.getPersistentData().putFloat(NBT_HEALTH, p.getHealth());
        p.getPersistentData().put(NBT_STASH, p.getInventory().save(new ListTag()));
        p.getInventory().clearContent();
        if (k == null) gear(p, stage);
        else {
            k.gear(p, stage);
            p.inventoryMenu.broadcastChanges();
        }
        Session s = new Session();
        s.player = p.getUUID();
        s.job = job;
        s.stage = stage;
        s.slot = slot;
        s.started = now;
        s.phaseEnd = now + 60;   // 들어가서 3초 뒤부터
        // 서버가 시련 중에 꺼졌으면 그때의 시련관이 방에 남아 있다 — 새로 세우기 전에 치운다
        int box = (k == null ? R : TrialArena.A) + 4;
        for (Entity old : level.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(c).inflate(box, 10, box),
                e -> e.getTags().contains(MASTER_TAG) || e.getTags().contains(TrialSorcerer.ADD_TAG))) old.discard();
        Mob m = k == null ? spawnMaster(level, c, stage) : dress(level, k.create(level, c, stage), job);
        if (m == null) {
            restore(p);
            return false;
        }
        s.master = m.getUUID();
        s.masterRef = m;
        SESSIONS.put(p.getUUID(), s);
        net.minecraft.world.phys.Vec3 at = k == null ? new net.minecraft.world.phys.Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() - R + 2.5) : k.start(c);
        if (p instanceof FakePlayer) p.setPos(at.x, at.y, at.z);
        else p.teleportTo(level, at.x, at.y, at.z, 0F, 0F);
        p.setHealth(p.getMaxHealth());
        if (k != null) k.begin(s, p);
        level.playSound(null, c, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 0.6F);
        com.rtshop.notice.Notice.send(p, Component.translatable(k == null ? "rtshop.trial.inside" : "rtshop.trial.inside." + job,
                Component.translatable("rtshop.trial.master." + job), NEED_PARRIES).withStyle(ChatFormatting.GOLD), true);
        hud(p, s, level);
        return true;
    }

    /** 시련 장비: 1차 = 철 검 (날카로움 II) + 철 갑옷, 2차 = 다이아 검 (날카로움 III) + 다이아 갑옷. 시련 장비 표시를 붙인다. */
    private static void gear(ServerPlayer p, int stage) {
        boolean two = stage >= 2;
        ItemStack sword = new ItemStack(two ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
        sword.enchant(Enchantments.SHARPNESS, two ? 3 : 2);
        ItemStack[] armor = two ? new ItemStack[]{new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_HELMET)}
                : new ItemStack[]{new ItemStack(Items.IRON_BOOTS), new ItemStack(Items.IRON_LEGGINGS), new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.IRON_HELMET)};
        mark(sword);
        p.getInventory().items.set(0, sword);
        p.getInventory().selected = 0;
        for (int i = 0; i < 4; i++) {
            mark(armor[i]);
            p.getInventory().armor.set(i, armor[i]);
        }
        p.inventoryMenu.broadcastChanges();
    }

    static void mark(ItemStack s) {
        s.getOrCreateTag().putBoolean("rtshop_trial_gear", true);
        s.getOrCreateTag().putBoolean("Unbreakable", true);
    }

    /** 나온다: 가방 · 체력을 돌려주고 처음 자리로 (시련 장비는 사라짐). */
    public static void restore(ServerPlayer p) {
        CompoundTag pd = p.getPersistentData();
        if (pd.contains(NBT_STASH)) {
            p.getInventory().clearContent();
            p.getInventory().load(pd.getList(NBT_STASH, 10));
            pd.remove(NBT_STASH);
            p.inventoryMenu.broadcastChanges();
        }
        if (pd.contains(NBT_HEALTH)) {
            p.setHealth(Math.max(1F, Math.min(p.getMaxHealth(), pd.getFloat(NBT_HEALTH))));
            pd.remove(NBT_HEALTH);
        }
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        p.removeEffect(MobEffects.WITHER);
        p.clearFire();
        if (pd.contains(NBT_FROM)) {
            CompoundTag f = pd.getCompound(NBT_FROM);
            pd.remove(NBT_FROM);
            ServerLevel to = p.server.getLevel(ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, new ResourceLocation(f.getString("dim"))));
            if (to == null) to = p.server.overworld();
            if (p instanceof FakePlayer) p.setPos(f.getDouble("x"), f.getDouble("y"), f.getDouble("z"));
            else p.teleportTo(to, f.getDouble("x"), f.getDouble("y"), f.getDouble("z"), f.getFloat("yaw"), f.getFloat("pitch"));
        }
        p.fallDistance = 0;
    }

    /** 이겼다 / 졌다 / 나갔다: 시련관을 치우고, 이겼으면 시련 표식, 가방을 돌려준다. */
    public static void finish(MinecraftServer server, Session s, boolean won, String why) {
        if (s.over) return;
        s.over = true;
        SESSIONS.remove(s.player);
        Entity m = master(server, s);
        if (m != null) m.discard();
        TrialKind k = kind(s);
        if (k != null) k.cleanup(level(server), s);
        ServerPlayer p = server.getPlayerList().getPlayer(s.player);
        if (p == null) p = testPlayers.get(s.player);
        if (p == null) return;   // 접속을 끊었다: 다음 접속 때 돌려준다
        if (won) QuestManager.setFlag(p, Promotion.trialFlag(s.job, s.stage), true);
        restore(p);
        if (won) QuestManager.checkVisits(p);   // 의뢰의 「시련」 목표 (표식)를 바로 채운다 — 돌아오자마자 [전직하기]
        sendOff(p);
        com.rtshop.notice.Notice.send(p, Component.translatable(won ? "rtshop.trial.won" : why == null ? "rtshop.trial.lost" : why,
                Component.translatable("rtshop.trial.master." + s.job)).withStyle(won ? ChatFormatting.GOLD : ChatFormatting.RED), false);
        p.level().playSound(null, p.blockPosition(), won ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F, 1.0F);
        if (won) Promotion.open(p, s.job);
    }

    /** /rtshop promo leave · 수련장의 문: 시련을 그만둔다 (진 것으로). */
    public static boolean leave(ServerPlayer p) {
        Session s = of(p);
        if (s == null) return false;
        finish(p.server, s, false, "rtshop.trial.left");
        return true;
    }

    // ------------------------------------------------------------------ 옛 수련장

    /** 옛 수련장: 안쪽 17 × 17 (반지름 8) · 높이 6, 가문비 마루 + 짙은 참나무 테두리 · 기둥, 흰 양털 종이 벽, 사슬에 단 등불, 뒤 벽의 붉은 깃발, 앞 벽의 문. */
    public static int build(ServerLevel level, BlockPos c) {
        TrialArena.clear(level, c);   // 4.4.2: 다른 시련 (숲 · 대장간 …) 이 쓰던 자리일 수 있다
        int n = 0;
        BlockState air = Blocks.AIR.defaultBlockState(), floor = Blocks.SPRUCE_PLANKS.defaultBlockState(), rim = Blocks.DARK_OAK_PLANKS.defaultBlockState(),
                post = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState(), paper = Blocks.WHITE_WOOL.defaultBlockState(), roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        int top = 7;
        for (int dx = -R - 1; dx <= R + 1; dx++) {
            for (int dz = -R - 1; dz <= R + 1; dz++) {
                boolean wall = Math.abs(dx) == R + 1 || Math.abs(dz) == R + 1;
                boolean edge = Math.abs(dx) == R || Math.abs(dz) == R;
                level.setBlock(c.offset(dx, 0, dz), wall ? rim : edge ? rim : floor, 2);
                level.setBlock(c.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 2);
                for (int y = 1; y < top; y++) {
                    BlockState b = air;
                    if (wall) {
                        boolean pillar = (dx + 64) % 4 == 0 && Math.abs(dz) == R + 1 || (dz + 64) % 4 == 0 && Math.abs(dx) == R + 1 || Math.abs(dx) == R + 1 && Math.abs(dz) == R + 1;
                        b = pillar ? post : y == 1 || y == top - 1 ? rim : paper;
                    }
                    level.setBlock(c.offset(dx, y, dz), b, 2);
                }
                level.setBlock(c.offset(dx, top, dz), roof, 2);
            }
        }
        // 등불 (사슬에 매달아)
        for (int[] q : new int[][]{{-5, -5}, {5, -5}, {-5, 5}, {5, 5}, {0, 0}}) {
            level.setBlock(c.offset(q[0], top - 1, q[1]), Blocks.CHAIN.defaultBlockState(), 2);
            level.setBlock(c.offset(q[0], top - 2, q[1]), Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true), 2);
        }
        // 뒤 벽 (남쪽, z = +R+1) 안쪽 면에 붉은 깃발 셋
        for (int dx : new int[]{-4, 0, 4}) {
            level.setBlock(c.offset(dx, 4, R), Blocks.RED_WALL_BANNER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 2);
        }
        // 앞 벽 (북쪽) 가운데의 문 — 오른쪽 클릭하면 시련을 그만둔다
        level.setBlock(c.offset(0, 1, -R - 1), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 2);
        level.setBlock(c.offset(0, 2, -R - 1), Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        // 다다미 같은 깔개 두 줄
        for (int dx = -2; dx <= 2; dx++) {
            level.setBlock(c.offset(dx, 1, -R + 1), Blocks.YELLOW_CARPET.defaultBlockState(), 2);
            level.setBlock(c.offset(dx, 1, R - 1), Blocks.YELLOW_CARPET.defaultBlockState(), 2);
        }
        n++;
        return n;
    }

    /** 문인가 (수련장의 앞 벽 가운데 두 칸). */
    private static boolean door(MinecraftServer server, Session s, BlockPos at) {
        BlockPos c = center(server, s.slot);
        TrialKind k = kind(s);
        BlockPos d = k == null ? c.offset(0, 1, -R - 1) : k.door(c);
        return at.getX() == d.getX() && at.getZ() == d.getZ() && at.getY() >= d.getY() && at.getY() <= d.getY() + 1;
    }

    /** 4.3.0 다른 직업의 시련관에 공통으로: 표식 · 이름 · 저장 · 세상에 넣기. */
    private static Mob dress(ServerLevel level, Mob m, String job) {
        if (m == null) return null;
        m.setPersistenceRequired();
        m.addTag(MASTER_TAG);
        m.setCustomName(Component.translatable("rtshop.trial.master." + job));
        m.setCustomNameVisible(true);
        m.setSilent(false);
        level.addFreshEntity(m);
        return m;
    }

    /** 시련관의 칼: 보이기만 하고 공격력은 더하지 않는다 (빈 AttributeModifiers — 보통 공격은 SWING 그대로, 철 검이면 +5 가 붙어 큰 공격만큼 아팠다). */
    public static ItemStack blade(int k) {
        ItemStack b = new ItemStack(k == 1 ? Items.DIAMOND_SWORD : Items.IRON_SWORD);
        b.getOrCreateTag().put("AttributeModifiers", new ListTag());
        return b;
    }

    private static WitherSkeleton spawnMaster(ServerLevel level, BlockPos c, int stage) {
        WitherSkeleton m = EntityType.WITHER_SKELETON.create(level);
        if (m == null) return null;
        int k = stage >= 2 ? 1 : 0;
        m.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + R - 3.5, 180F, 0F);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MASTER_HP[k]);
        m.setHealth(MASTER_HP[k]);
        m.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(SWING[k]);
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        if (m.getAttribute(Attributes.FOLLOW_RANGE) != null) m.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(32);
        m.setItemSlot(EquipmentSlot.MAINHAND, blade(k));
        m.setDropChance(EquipmentSlot.MAINHAND, 0F);
        m.setPersistenceRequired();
        m.addTag(MASTER_TAG);
        m.setCustomName(Component.translatable("rtshop.trial.master.swordsman"));
        m.setCustomNameVisible(true);
        level.addFreshEntity(m);
        return m;
    }

    // ------------------------------------------------------------------ 시련의 흐름

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        now++;
        if (SESSIONS.isEmpty()) return;
        MinecraftServer server = event.getServer();
        for (Session s : new ArrayList<>(SESSIONS.values())) tick(server, s);
    }

    /** 점검용: 시련 시계를 n 틱 돌린다. */
    public static void tickForTest(MinecraftServer server, int ticks) {
        for (int i = 0; i < ticks; i++) {
            now++;
            for (Session s : new ArrayList<>(SESSIONS.values())) tick(server, s);
        }
    }

    public static long nowForTest() {
        return now;
    }

    static void tick(MinecraftServer server, Session s) {
        if (s.over) return;
        ServerLevel level = level(server);
        ServerPlayer p = server.getPlayerList().getPlayer(s.player);
        if (p == null) p = testPlayers.get(s.player);
        Entity me = master(server, s);
        if (p == null) {
            finish(server, s, false, null);
            return;
        }
        if (!(me instanceof Mob m) || !m.isAlive()) {
            // 쓰러뜨린 것은 onDeath 가 먼저 끝낸다 — 여기는 사라진 것 (쓰러진 채면 튕겨내기 3번일 때만 이김)
            finish(server, s, s.parries >= NEED_PARRIES && me instanceof LivingEntity l && l.isDeadOrDying(), null);
            return;
        }
        if (now - s.started > LIMIT) {
            finish(server, s, false, "rtshop.trial.timeout");
            return;
        }
        if (!(p instanceof FakePlayer) && (p.level() != level || p.distanceToSqr(m) > 40 * 40)) {
            finish(server, s, false, "rtshop.trial.left");
            return;
        }
        TrialKind kind = kind(s);
        if (kind != null) {
            kind.tick(server, s, p, m, level, now);
            if (!s.over) TrialArena.ambient(level, center(server, s.slot), kind.theme(), now);   // 4.4.2 하늘 알갱이
            if (!s.over && now % 5 == 0) hud(p, s, level);
            return;
        }
        int k = s.stage >= 2 ? 1 : 0;
        m.setTarget(p);
        if (s.phase == IDLE && now >= s.phaseEnd) {
            // 큰 공격 예고: 멈춰 서서 칼날이 붉게 번쩍 + 종소리
            s.phase = WIND;
            s.phaseEnd = now + WINDUP[k];
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WINDUP[k] + 2, 9, false, false));
            m.getLookControl().setLookAt(p);
            level.playSound(null, m.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 1.6F);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, m.getX(), m.getY() + 1.6, m.getZ(), 24, 0.4, 0.5, 0.4, 0.02);
            hud(p, s, level);
        } else if (s.phase == WIND && now >= s.phaseEnd) {
            // 튕겨내지 못함: 큰 공격
            s.phase = IDLE;
            s.phaseEnd = now + IDLE_MIN + RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
            level.playSound(null, m.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0F, 0.6F);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, m.getX(), m.getY() + 1.0, m.getZ(), 3, 1.0, 0.2, 1.0, 0.0);
            if (p.distanceTo(m) <= BIG_REACH) {
                bigHitsForTest++;
                bigHit = true;
                try {
                    p.hurt(level.damageSources().mobAttack(m), BIG_HIT[k]);
                } finally {
                    bigHit = false;
                }
                p.knockback(0.8, m.getX() - p.getX(), m.getZ() - p.getZ());
                p.hurtMarked = true;
            }
            hud(p, s, level);
        } else if (s.phase == DAZED && now >= s.phaseEnd) {
            s.phase = IDLE;
            s.phaseEnd = now + IDLE_MIN + RNG.nextInt(IDLE_MAX - IDLE_MIN + 1);
            hud(p, s, level);
        } else if (now % 5 == 0) {
            hud(p, s, level);
        }
        if (s.phase == DAZED && now % 4 == 0) {
            level.sendParticles(ParticleTypes.CRIT, m.getX(), m.getY() + 2.1, m.getZ(), 4, 0.3, 0.1, 0.3, 0.0);
        }
    }

    private static boolean bigHit;
    public static int bigHitsForTest;

    /** 튕겨내기: 예고의 끝 틈 안에 시련관을 맞혔다. */
    static boolean parry(MinecraftServer server, Session s) {
        int k = s.stage >= 2 ? 1 : 0;
        if (s.phase != WIND || now < s.phaseEnd - WINDOW[k] || now > s.phaseEnd) return false;
        s.parries++;
        s.phase = DAZED;
        s.phaseEnd = now + STAGGER;
        ServerLevel level = level(server);
        Entity me = master(server, s);
        if (me instanceof LivingEntity m) {
            m.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STAGGER, 4, false, false));
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STAGGER, 4, false, false));
            level.playSound(null, m.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.7F, 1.8F);
            level.sendParticles(ParticleTypes.FLASH, m.getX(), m.getY() + 1.2, m.getZ(), 1, 0, 0, 0, 0);
        }
        ServerPlayer p = server.getPlayerList().getPlayer(s.player);
        if (p == null) p = testPlayers.get(s.player);
        if (p != null) {
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.parried", s.parries, NEED_PARRIES).withStyle(ChatFormatting.AQUA), true);
            hud(p, s, level);
        }
        return true;
    }

    /** 점검용: 지금이 예고의 틈 안이 되도록 시계를 맞춘다. */
    public static void windForTest(Session s, boolean inWindow) {
        int k = s.stage >= 2 ? 1 : 0;
        s.phase = WIND;
        s.phaseEnd = now + (inWindow ? WINDOW[k] / 2 : WINDUP[k]);
    }

    public static void hud(ServerPlayer p, Session s, ServerLevel level) {
        if (p == null || p.connection == null || p instanceof FakePlayer) return;
        JsonObject o = new JsonObject();
        o.addProperty("on", s != null && !s.over);
        if (s != null) {
            int k = s.stage >= 2 ? 1 : 0;
            Entity me = master(level.getServer(), s);
            o.addProperty("job", s.job);
            o.addProperty("stage", s.stage);
            o.addProperty("hp", me instanceof LivingEntity m ? m.getHealth() : 0);
            o.addProperty("max", me instanceof LivingEntity m2 ? m2.getMaxHealth() : MASTER_HP[k]);
            o.addProperty("parries", s.parries);
            o.addProperty("need", NEED_PARRIES);
            o.addProperty("phase", s.phase);
            o.addProperty("left", Math.max(0, s.phaseEnd - now));
            o.addProperty("windup", WINDUP[k]);
            o.addProperty("window", WINDOW[k]);
            TrialKind kind = kind(s);
            if (kind != null) kind.hud(s, o);
        }
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.TRIAL, o.toString()));
    }

    private static void sendOff(ServerPlayer p) {
        if (p == null || p.connection == null || p instanceof FakePlayer) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(StoryPacket.TRIAL, "{\"on\":false}"));
    }

    // ------------------------------------------------------------------ 이벤트

    /** 시련관을 맞힘 → 튕겨내기 판정. 시련관의 보통 공격은 예고 · 비틀거림 중에는 막는다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent event) {
        if (SESSIONS.isEmpty() || event.getEntity().level().isClientSide()) return;
        Session onMaster = ofMaster(event.getEntity());
        MinecraftServer server = event.getEntity().getServer();
        if (onMaster != null && server != null) {
            Entity by = event.getSource().getEntity();
            TrialKind k = kind(onMaster);
            if (k == null) {
                if (by != null && by.getUUID().equals(onMaster.player)) parry(server, onMaster);
                return;
            }
            ServerPlayer p = player(server, onMaster);
            if (p != null && by == p && event.getEntity() instanceof Mob m && k.masterAttacked(server, onMaster, p, m, event.getSource(), now)) event.setCanceled(true);
            else if (p != null && by != p && by != null && !(by instanceof ServerPlayer)) event.setCanceled(true);   // 시련관끼리 · 정령 · 구슬은 시련관을 다치게 하지 않음
            return;
        }
        Entity src = event.getSource().getEntity();
        Session byMaster = ofMaster(src);
        if (byMaster == null && src != null && src.getTags().contains(TrialSorcerer.ADD_TAG) && event.getEntity() instanceof ServerPlayer tp) byMaster = of(tp);
        if (byMaster == null) return;
        TrialKind k = kind(byMaster);
        if (k == null) {
            if (!bigHit && byMaster.phase != IDLE) event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer tp && byMaster.player.equals(tp.getUUID()) && k.playerAttacked(byMaster, tp, event.getSource())) event.setCanceled(true);
    }

    static ServerPlayer player(MinecraftServer server, Session s) {
        ServerPlayer p = server.getPlayerList().getPlayer(s.player);
        return p != null ? p : testPlayers.get(s.player);
    }

    /** 비틀거리는 시련관은 2배로 맞는다. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        if (SESSIONS.isEmpty() || event.getEntity().level().isClientSide()) return;
        // 4.3.0 시련 주문 (소서러 시련의 지팡이): 피해는 주문이 정함 · 얼음 창은 느리게
        TrialWandItem.Spell spell = TrialWandItem.spellOf(event.getSource());
        if (spell != null) {
            event.setAmount(spell.damage);
            if (spell == TrialWandItem.Spell.ICE) event.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        }
        Session s = ofMaster(event.getEntity());
        MinecraftServer server = event.getEntity().getServer();
        if (s != null && server != null) {
            TrialKind k = kind(s);
            if (k == null) {
                if (s.phase == DAZED) event.setAmount(event.getAmount() * STAGGER_MUL);
            } else {
                ServerPlayer p = player(server, s);
                if (p != null && event.getEntity() instanceof Mob m) event.setAmount(k.masterHurt(server, s, p, m, event.getSource(), event.getAmount(), now));
            }
            return;
        }
        if (event.getEntity() instanceof ServerPlayer p) {
            Session mine = of(p);
            TrialKind k = kind(mine);
            if (k != null) event.setAmount(k.playerHurt(mine, p, event.getSource(), event.getAmount()));
        }
    }

    /** 튕겨내기 3번 전에는 시련관이 쓰러지지 않는다 · 시련 중인 사람은 죽지 않고 진다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        try {
            onDamage$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onDamage", rtshop$t);
        }
    }

    private static void onDamage$safe(LivingDamageEvent event) {
        if (SESSIONS.isEmpty() || event.isCanceled()) return;
        LivingEntity e = event.getEntity();
        Session s = ofMaster(e);
        if (s != null && s.parries < NEED_PARRIES && event.getAmount() >= e.getHealth() - 1) {
            event.setAmount(Math.max(0, e.getHealth() - 1));
            MinecraftServer server = e.getServer();
            ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(s.player);
            if (p == null) p = testPlayers.get(s.player);
            if (p != null) com.rtshop.notice.Notice.send(p, Component.translatable(kind(s) == null ? "rtshop.trial.need_parry" : "rtshop.trial.need." + s.job, NEED_PARRIES - s.parries)
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        if (e instanceof ServerPlayer p) {
            Session mine = of(p);
            if (mine != null && event.getAmount() >= p.getHealth()) {
                event.setCanceled(true);
                p.setHealth(1F);
                finish(p.server, mine, false, null);
            } else if (mine != null && kind(mine) != null) {
                kind(mine).playerDamaged(mine, p, event.getSource(), event.getAmount(), now);
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent event) {
        if (SESSIONS.isEmpty()) return;
        Session s = ofMaster(event.getEntity());
        MinecraftServer server = event.getEntity().getServer();
        if (s != null && server != null) {
            finish(server, s, s.parries >= NEED_PARRIES, null);
            return;
        }
        // 4.3.0: 시련이 부른 몹 (소서러의 별빛 정령)
        if (server != null && event.getEntity().getTags().contains(TrialSorcerer.ADD_TAG)) {
            for (Session x : new ArrayList<>(SESSIONS.values())) {
                if (!x.adds.contains(event.getEntity().getUUID())) continue;
                ServerPlayer p = player(server, x);
                TrialKind k = kind(x);
                if (p != null && k != null) k.addDied(x, p, event.getEntity(), event.getSource());
            }
        }
    }

    /** 시련관은 아무것도 떨어뜨리지 않는다. */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        try {
            onDrops$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onDrops", rtshop$t);
        }
    }

    private static void onDrops$safe(LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(MASTER_TAG) || event.getEntity().getTags().contains(TrialSorcerer.ADD_TAG)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onXp(LivingExperienceDropEvent event) {
        try {
            onXp$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onXp", rtshop$t);
        }
    }

    private static void onXp$safe(LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(MASTER_TAG) || event.getEntity().getTags().contains(TrialSorcerer.ADD_TAG)) event.setCanceled(true);
    }

    /** 시련관의 칼은 시듦을 걸지 않는다 (위더 스켈레톤이지만). */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable event) {
        try {
            onEffect$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onEffect", rtshop$t);
        }
    }

    private static void onEffect$safe(MobEffectEvent.Applicable event) {
        if (SESSIONS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || of(p) == null) return;
        if (event.getEffectInstance().getEffect() == MobEffects.WITHER || event.getEffectInstance().getEffect() == MobEffects.LEVITATION) event.setResult(Event.Result.DENY);
    }

    /** 4.3.0 시련 주문이 블록에 닿으면 사라진다 (불꽃 화살이 불을 놓거나 마법 화살이 꽂혀 남지 않게). */
    @SubscribeEvent
    public static void onImpact(net.minecraftforge.event.entity.ProjectileImpactEvent event) {
        try {
            onImpact$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onImpact", rtshop$t);
        }
    }

    private static void onImpact$safe(net.minecraftforge.event.entity.ProjectileImpactEvent event) {
        if (event.getEntity().level().isClientSide() || TrialWandItem.spellOf(event.getEntity()) == null) return;
        if (event.getRayTraceResult().getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            event.setCanceled(true);
            event.getEntity().discard();
        }
    }

    /** 수련장의 문을 오른쪽 클릭하면 그만둔다. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUse$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onUse", rtshop$t);
        }
    }

    private static void onUse$safe(PlayerInteractEvent.RightClickBlock event) {
        if (SESSIONS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Session s = of(p);
        if (s != null && door(p.server, s, event.getPos())) {
            event.setCanceled(true);
            finish(p.server, s, false, "rtshop.trial.left");
        }
    }

    /** 시련 장비는 버릴 수 없다. */
    @SubscribeEvent
    public static void onToss(net.minecraftforge.event.entity.item.ItemTossEvent event) {
        try {
            onToss$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onToss", rtshop$t);
        }
    }

    private static void onToss$safe(net.minecraftforge.event.entity.item.ItemTossEvent event) {
        ItemStack s = event.getEntity().getItem();
        if (s.hasTag() && s.getTag().getBoolean("rtshop_trial_gear")) {
            event.getPlayer().getInventory().add(s.copy());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Session s = of(p);
        if (s == null) return;
        // 나가는 중인 사람은 옮기지 않는다: 시련은 진 것으로 끝내고, 맡긴 가방 · 자리는 그대로 두어 다음 접속 때 돌려준다 (onLogin)
        s.over = true;
        SESSIONS.remove(s.player);
        Entity m = master(p.server, s);
        if (m != null) m.discard();
        TrialKind k = kind(s);
        if (k != null) k.cleanup(level(p.server), s);   // 4.3.0: 별빛 정령 · 구슬도 치운다
    }

    /** 서버가 시련 중에 꺼져 저장된 옛 시련관은 불러올 때 지운다 (지금 시련의 것이 아니면 — 새로 세우는 것은 디스크에서 오지 않음). */
    @SubscribeEvent
    public static void onJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.loadedFromDisk()) return;
        Entity e = event.getEntity();
        if (e.getTags().contains(MASTER_TAG)) {
            if (ofMaster(e) == null) event.setCanceled(true);
        } else if (e.getTags().contains(ADD_TAG)) {
            // 4.3.0: 지금 시련이 부른 것이 아닌 별빛 정령 (서버가 시련 중에 꺼졌던 것)
            boolean live = false;
            for (Session s : SESSIONS.values()) if (s.adds.contains(e.getUUID())) live = true;
            if (!live) event.setCanceled(true);
        }
    }

    /** 시련 중에 나갔다 들어왔거나 서버가 꺼졌던 사람: 가방 · 자리를 돌려준다. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TrialRoom.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || of(p) != null) return;
        if (p.getPersistentData().contains(NBT_STASH)) {
            restore(p);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.trial.restored").withStyle(ChatFormatting.YELLOW), false);
        }
    }

    // ------------------------------------------------------------------ 점검용

    private static final Map<UUID, ServerPlayer> testPlayers = new HashMap<>();

    public static void addTestPlayer(ServerPlayer p) {
        testPlayers.put(p.getUUID(), p);
    }

    public static void clearForTest(MinecraftServer server) {
        for (Session s : new ArrayList<>(SESSIONS.values())) finish(server, s, false, null);
        SESSIONS.clear();
        testPlayers.clear();
    }

    public static LivingEntity masterForTest(MinecraftServer server, Session s) {
        Entity e = master(server, s);
        return e instanceof LivingEntity l ? l : null;
    }

    public static boolean stashedForTest(ServerPlayer p) {
        return p.getPersistentData().contains(NBT_STASH);
    }

    public static Level levelForTest(MinecraftServer server) {
        return level(server);
    }
}
