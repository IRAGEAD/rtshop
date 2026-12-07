package com.rtshop.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 3.96.0 (FB-1 메모 11 「어디서든 여는 원격 상점」의 대안, 사용자 12-07 「원격 상점은 네 추천대로」): <b>이동 상인 호출권</b>.
 * <ul>
 * <li>마을 밖에서 쓰면 이동 상인이 곁에 와서 minutes 분(기본 5분) 동안 머문다. 그동안 그 상인에게서 음식 · 화살 · 물약 · 소모품을 산다 (사기만).</li>
 * <li>값은 그 물건을 파는 마을 상점(식당 포함) 가운데 가장 싼 값 + markupPct % (기본 20% — 3.99.1, 그 전 30%). 마을에서 팔지 않는 물건은 목록에서 빠진다.</li>
 * <li>마을 안 · 보스 곁(48칸) · 레이드 · 기억의 문에서는 쓰지 못하고, 한 사람이 한 번에 한 상인만 부른다.</li>
 * </ul>
 * 상점 id "traveling" 은 가격표를 읽을 때 만드는 가상 상점이다 (shops/traveling.json 을 직접 만들면 그 파일을 일반 상점으로 쓴다).
 * 설정 config/rtshop/travel_merchant.json. 호출권(rtshop:merchant_call_ticket)은 잡화점 1,500 G.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class TravelMerchant {
    private TravelMerchant() {
    }

    public static final String ID = "traveling";
    /** 이동 상인 엔티티의 표 (상점 표 rtshop_shop_traveling 과 함께 붙는다). */
    public static final String TAG = "rtshop_traveling";
    static final String NBT_EXPIRE = "rtshop_travel_expire", NBT_OWNER = "rtshop_travel_owner";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Config {
        public String _help = "이동 상인 호출권 (3.96.0). minutes: 상인이 머무는 시간(분) · markupPct: 마을 값에 붙이는 웃돈(%) — 마을 상점(식당 포함) 가운데 가장 싼 값 기준 · "
                + "items: 구분(food 음식 · arrows 화살 · potions 물약 · supplies 소모품)마다 파는 아이템 ID (마을에서 팔지 않는 것은 빠짐) · bossRange: 이 거리 안에 보스가 있으면 부를 수 없음. "
                + "호출권 값은 잡화점(config/rtshop/shops/general.json). 고친 뒤 /rtshop reload.";
        public int version = VERSION;
        public boolean enabled = true;
        public int minutes = 5;
        public int markupPct = 20;   // 3.99.1: 30 → 20 (12-08 사용자 요청 「마을 값 + 20%」)
        public int bossRange = 48;
        public String title = "이동 상인";
        public String npcName = "이동 상인";
        public Map<String, List<String>> items = defaultItems();
    }

    /** 설정 판. 2 (3.99.1): 웃돈 기본값 30 → 20 — 옛 기본값 30 그대로인 파일만 20 으로 (운영자가 바꾼 값은 그대로). */
    public static final int VERSION = 2;
    static final int OLD_DEFAULT_MARKUP = 30;

    static Map<String, List<String>> defaultItems() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("food", new ArrayList<>(List.of("minecraft:bread", "minecraft:baked_potato", "minecraft:cooked_beef", "minecraft:cooked_porkchop",
                "minecraft:cooked_chicken", "minecraft:cooked_mutton", "minecraft:golden_carrot", "minecraft:apple", "minecraft:cookie", "minecraft:pumpkin_pie")));
        m.put("arrows", new ArrayList<>(List.of("minecraft:arrow", "minecraft:spectral_arrow", "minecraft:firework_rocket")));
        m.put("potions", new ArrayList<>(List.of("rtshop:cook_potion_health", "rtshop:cook_potion_mana", "rtshop:cook_potion_might", "rtshop:cook_potion_swift",
                "rtshop:cook_potion_health_lasting", "rtshop:cook_potion_mana_lasting", "rtshop:cook_potion_might_lasting", "rtshop:cook_potion_swift_lasting")));
        m.put("supplies", new ArrayList<>(List.of("minecraft:torch", "minecraft:milk_bucket", "minecraft:ender_pearl", "rtshop:revival_remedy")));
        return m;
    }

    private static final String[][] CATS = {{"food", "음식", "minecraft:bread"}, {"arrows", "화살", "minecraft:arrow"},
            {"potions", "물약", "minecraft:potion"}, {"supplies", "소모품", "minecraft:torch"}};

    private static Config config;

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("travel_merchant.json");
    }

    public static synchronized Config config() {
        if (config == null) {
            Config c = null;
            Path f = file();
            try {
                if (Files.exists(f)) c = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Config.class);
            } catch (Exception e) {
                RtShop.LOGGER.warn("[rtshop] travel_merchant.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
            }
            boolean write = c == null;
            if (c == null) c = new Config();
            if (c.version < VERSION) {
                if (c.markupPct == OLD_DEFAULT_MARKUP) c.markupPct = new Config().markupPct;
                c.version = VERSION;
                write = true;
                RtShop.LOGGER.info("[rtshop] travel_merchant.json 을 판 {} 로 올렸습니다 (웃돈 {}%).", VERSION, c.markupPct);
            }
            if (c.items == null || c.items.isEmpty()) c.items = defaultItems();
            c.minutes = Mth.clamp(c.minutes, 1, 60);
            c.markupPct = Mth.clamp(c.markupPct, 0, 1000);
            c.bossRange = Mth.clamp(c.bossRange, 0, 256);
            if (c.title == null || c.title.isBlank()) c.title = "이동 상인";
            if (c.npcName == null || c.npcName.isBlank()) c.npcName = "이동 상인";
            if (write) {
                try {
                    Files.createDirectories(f.getParent());
                    Files.writeString(f, GSON.toJson(c), StandardCharsets.UTF_8);
                } catch (Exception e) {
                    RtShop.LOGGER.warn("[rtshop] travel_merchant.json 을 쓰지 못했습니다: {}", e.toString());
                }
            }
            config = c;
        }
        return config;
    }

    public static synchronized void reload() {
        config = null;
    }

    // ------------------------------------------------------------------ 상점

    /** 가격표를 읽은 직후 (식당 다음): 이동 상인의 가상 상점을 넣는다. */
    public static void install(ShopLoader.Loaded out, int version) {
        reload();
        if (out.shops.containsKey(ID)) {
            RtShop.LOGGER.info("[rtshop] shops/{}.json 이 있어 그 파일을 이동 상인의 상점으로 씁니다", ID);
            return;
        }
        ShopData d = build(out, version);
        if (d != null) {
            out.shops.put(ID, d);
            RtShop.LOGGER.info("[rtshop] 이동 상인 상점 준비: 품목 {}종 (웃돈 {}%)", d.entries.size(), config().markupPct);
        }
    }

    /** 마을 상점들의 가장 싼 사는 값 + 웃돈으로 이동 상인의 상점을 만든다 (사기만). 팔 것이 없으면 null. */
    public static ShopData build(ShopLoader.Loaded out, int version) {
        Config c = config();
        if (!c.enabled) return null;
        Map<String, Integer> lowest = new HashMap<>();
        ShopData base = null;
        for (ShopData d : out.shops.values()) {
            if (d == null || ID.equals(d.id)) continue;
            if (base == null || "general".equals(d.id)) base = d;
            for (ShopData.Entry e : d.entries) {
                if (!e.buyable || e.price <= 0 || e.stack.isEmpty() || e.stack.hasTag()) continue;
                ResourceLocation rl = ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                if (rl != null) lowest.merge(rl.toString(), e.price, Math::min);
            }
        }
        if (base == null) return null;
        List<ShopData.Category> cats = new ArrayList<>();
        List<ShopData.Entry> entries = new ArrayList<>();
        for (String[] cat : CATS) {
            List<String> ids = c.items.get(cat[0]);
            if (ids == null) continue;
            int before = entries.size();
            for (String id : ids) {
                Integer p = lowest.get(id);
                Item item = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(id));
                if (p == null || item == null || item == Items.AIR) continue;
                long price = (long) Math.ceil(p * (100 + c.markupPct) / 100.0 - 1.0e-9);
                entries.add(new ShopData.Entry(new ItemStack(item), (int) Math.min(2_000_000_000L, Math.max(1, price)), 0.0, cat[0], false, true, false, false));
            }
            if (entries.size() > before) {
                Item icon = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(cat[2]));
                cats.add(new ShopData.Category(cat[0], cat[1], new ItemStack(icon == null ? Items.CHEST : icon)));
            }
        }
        if (entries.isEmpty()) return null;
        ShopData d = new ShopData(ID, version, c.title, c.npcName, "", cats, entries,
                base.starMult, base.fishBase, base.fishBonus, base.fishGolden, base.fishNoInfo);
        d.sellLockNote = "rtshop.traveler.sell_lock";
        return d;
    }

    // ------------------------------------------------------------------ 부르기

    private record Active(ResourceKey<Level> dim, UUID entity, long expire, boolean warned) {
    }

    /** 부른 사람 → 지금 와 있는 상인. */
    private static final Map<UUID, Active> ACTIVE = new HashMap<>();

    /** 지금 부를 수 없는 까닭 (부를 수 있으면 null). */
    public static Component refusal(ServerPlayer p) {
        Config c = config();
        if (!c.enabled || !ShopServer.ready(ID)) return Component.translatable("rtshop.traveler.off");
        if (!ignoreTownForTest && com.rtshop.rules.TownSpawn.inTown(p)) return Component.translatable("rtshop.traveler.in_town");
        try {
            if (com.rtshop.raid.Raid.inArena(p) || p.level().dimension() == com.rtshop.story.StoryArena.DIM) {
                return Component.translatable("rtshop.traveler.in_arena");
            }
        } catch (Throwable ignored) {
        }
        if (bossNear(p, c.bossRange)) return Component.translatable("rtshop.traveler.boss_near");
        if (merchantOf(p) != null) return Component.translatable("rtshop.traveler.already");
        return null;
    }

    static boolean bossNear(ServerPlayer p, int range) {
        if (range <= 0) return false;
        AABB box = p.getBoundingBox().inflate(range);
        return !p.serverLevel().getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && com.rtshop.party.BossCredit.isBoss(e)).isEmpty();
    }

    /** 이 사람이 부른 상인 (지금 세계에 있으면). */
    public static Entity merchantOf(ServerPlayer p) {
        Active a = ACTIVE.get(p.getUUID());
        if (a == null) return null;
        ServerLevel l = p.server.getLevel(a.dim());
        Entity e = l == null ? null : l.getEntity(a.entity());
        if (e == null || !e.isAlive()) {
            ACTIVE.remove(p.getUUID());
            return null;
        }
        return e;
    }

    /** 이동 상인을 부른다 (호출권을 쓸 때). 부른 상인 (못 부르면 null — 까닭은 알림으로). */
    public static Entity call(ServerPlayer p) {
        Component no = refusal(p);
        if (no != null) {
            com.rtshop.notice.Notice.send(p, no.copy().withStyle(ChatFormatting.RED));
            return null;
        }
        Config c = config();
        ServerLevel level = p.serverLevel();
        WanderingTrader t = EntityType.WANDERING_TRADER.create(level);
        if (t == null) return null;
        Vec3 pos = spot(p);
        float yaw = (float) (Mth.atan2(p.getZ() - pos.z, p.getX() - pos.x) * (180.0 / Math.PI)) - 90F;
        t.moveTo(pos.x, pos.y, pos.z, yaw, 0F);
        t.setYHeadRot(yaw);
        t.setYBodyRot(yaw);
        t.setNoAi(true);
        t.setInvulnerable(true);
        t.setSilent(true);
        t.setPersistenceRequired();
        t.setDespawnDelay(c.minutes * 1200 + 600);   // 이 모드가 치우지 못하는 때(서버를 끈 사이 등)를 위한 바닐라 쪽 안전망
        t.addTag(ShopServer.SHOP_TAG_PREFIX + ID);
        t.addTag(TAG);
        t.setCustomName(Component.literal(c.npcName));
        t.setCustomNameVisible(true);
        long expire = level.getGameTime() + c.minutes * 1200L;
        t.getPersistentData().putLong(NBT_EXPIRE, expire);
        t.getPersistentData().putUUID(NBT_OWNER, p.getUUID());
        level.addFreshEntity(t);
        ACTIVE.put(p.getUUID(), new Active(level.dimension(), t.getUUID(), expire, false));
        level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.8, pos.z, 16, 0.3, 0.5, 0.3, 0.02);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WANDERING_TRADER_REAPPEARED, SoundSource.NEUTRAL, 0.9F, 1.0F);
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.traveler.arrived", c.minutes).withStyle(ChatFormatting.GREEN));
        RtShop.LOGGER.info("[rtshop] 이동 상인: {} 이(가) 불렀습니다 ({} {})", p.getGameProfile().getName(), level.dimension().location(), BlockPos.containing(pos));
        return t;
    }

    /** 상인이 설 자리: 플레이어 앞 두 칸(발밑이 단단하고 머리 위가 빈 곳), 없으면 플레이어 곁. */
    static Vec3 spot(ServerPlayer p) {
        Level l = p.level();
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        for (double dist : new double[]{2.2, 1.6, 2.8}) {
            for (int dy : new int[]{0, 1, -1}) {
                BlockPos at = BlockPos.containing(p.getX() + look.x * dist, p.getY() + dy, p.getZ() + look.z * dist);
                if (l.getBlockState(at.below()).isFaceSturdy(l, at.below(), net.minecraft.core.Direction.UP)
                        && l.getBlockState(at).getCollisionShape(l, at).isEmpty() && l.getBlockState(at.above()).getCollisionShape(l, at.above()).isEmpty()) {
                    return new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                }
            }
        }
        return p.position();
    }

    /** 상인을 보낸다 (시간이 다 되었거나 점검). */
    static void dismiss(Entity e, ServerPlayer owner) {
        if (e.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.8, e.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
            sl.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.WANDERING_TRADER_DISAPPEARED, SoundSource.NEUTRAL, 0.9F, 1.0F);
        }
        e.discard();
        if (owner != null) com.rtshop.notice.Notice.send(owner, Component.translatable("rtshop.traveler.left").withStyle(ChatFormatting.GRAY));
    }

    /** 점검용: 이 사람이 부른 상인을 바로 보낸다. */
    public static boolean dismissForTest(ServerPlayer p) {
        Entity e = merchantOf(p);
        ACTIVE.remove(p.getUUID());
        if (e == null) return false;
        e.discard();
        return true;
    }

    /** 점검용: 남은 시간을 줄인다 (틱). */
    public static void shortenForTest(ServerPlayer p, long ticksLeft) {
        Active a = ACTIVE.get(p.getUUID());
        if (a == null) return;
        long expire = p.serverLevel().getGameTime() + ticksLeft;
        ACTIVE.put(p.getUUID(), new Active(a.dim(), a.entity(), expire, a.warned()));
        Entity e = merchantOf(p);
        if (e != null) e.getPersistentData().putLong(NBT_EXPIRE, expire);
    }

    private static int tick;
    /** 점검용: 마을 안이어도 부를 수 있게 (점검 세계의 자리가 마을 안일 수 있다). */
    public static boolean ignoreTownForTest;

    /** 점검용: 시간이 다 된 상인을 바로 치운다 (틱을 기다리지 않고). */
    public static void sweepForTest(MinecraftServer server) {
        sweep(server);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TravelMerchant.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ++tick % 20 != 0 || ACTIVE.isEmpty()) return;
        sweep(event.getServer());
    }

    private static void sweep(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Active>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Active> me = it.next();
            Active a = me.getValue();
            ServerLevel l = server.getLevel(a.dim());
            Entity e = l == null ? null : l.getEntity(a.entity());
            ServerPlayer owner = server.getPlayerList().getPlayer(me.getKey());
            if (e == null || !e.isAlive()) {
                // 상인이 있는 청크가 내려갔으면 다시 올라올 때 시간을 보고 치운다 (onJoin)
                if (l == null || l.getGameTime() >= a.expire()) it.remove();
                continue;
            }
            long left = a.expire() - l.getGameTime();
            if (left <= 0) {
                it.remove();
                dismiss(e, owner);
            } else if (left <= 600 && !a.warned()) {
                me.setValue(new Active(a.dim(), a.entity(), a.expire(), true));
                if (owner != null) com.rtshop.notice.Notice.send(owner, Component.translatable("rtshop.traveler.leaving", left / 20).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    /** 세계에 다시 올라온 이동 상인: 시간이 지났으면 치우고, 남았으면 다시 지켜본다 (서버를 다시 켠 뒤 등). */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TravelMerchant.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide() || !e.getTags().contains(TAG)) return;
        long expire = e.getPersistentData().getLong(NBT_EXPIRE);
        if (expire <= 0 || event.getLevel().getGameTime() >= expire) {
            event.setCanceled(true);
            return;
        }
        if (e.getPersistentData().hasUUID(NBT_OWNER)) {
            ACTIVE.putIfAbsent(e.getPersistentData().getUUID(NBT_OWNER), new Active(event.getLevel().dimension(), e.getUUID(), expire, false));
        }
    }
}
