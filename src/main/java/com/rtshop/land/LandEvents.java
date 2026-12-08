package com.rtshop.land;

import com.rtshop.RtShop;
import com.rtshop.item.DeedItem;
import com.rtshop.land.LandData.Claim;
import com.rtshop.land.LandData.Land;
import com.rtshop.net.ContainerInfoPacket;
import com.rtshop.net.PinPromptPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.shop.ShopServer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 토지 보호: 권한 없는 플레이어의 블록 파괴·설치·상호작용을 막는다. 모든 판정은 서버에서 한다. */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class LandEvents {
    private LandEvents() {
    }

    private static final Map<UUID, Long> LAST_MSG = new HashMap<>();
    /** 마지막으로 우클릭한 보관함: 플레이어 -> {x, y, z, 게임 시각}. */
    private static final Map<UUID, long[]> LAST_STORAGE = new HashMap<>();

    /** 막았음을 알린다 (한 줄, 1초에 한 번). 3.84: 농작물 수확을 막는 HarvestGuard 도 쓴다. */
    static void deny(ServerPlayer p, Land land) {
        long now = p.level().getGameTime();
        Long last = LAST_MSG.get(p.getUUID());
        if (last == null || now - last >= 20 || now < last) {
            LAST_MSG.put(p.getUUID(), now);
            Component msg = land == LandManager.ZONE ? Component.translatable("rtshop.castle.zone_denied")
                    : land != null && land.forSale() && !land.group.isEmpty()
                    ? Component.translatable("rtshop.plot.denied_starter", land.name)
                    : land != null && land.forSale()
                    ? Component.translatable("rtshop.plot.denied_sale", land.name, String.format("%,d", PlotManager.priceFor(p, land)))
                    : Component.translatable("rtshop.land.denied", land == null ? "?" : land.ownerName);
            com.rtshop.notice.Notice.send(p, msg.copy().withStyle(ChatFormatting.RED), true);
        }
    }

    private static Land landAt(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) {
            return null;
        }
        return LandManager.guardAt(sl, pos);
    }

    /** 성 영역(산 토지 밖)의 문·다락문·울타리 문·버튼은 누구나 쓸 수 있다. */
    public static boolean zoneDoor(Land land, BlockState st) {
        if (land != LandManager.ZONE) return false;
        net.minecraft.world.level.block.Block b = st.getBlock();
        return b instanceof net.minecraft.world.level.block.DoorBlock || b instanceof net.minecraft.world.level.block.TrapDoorBlock
                || b instanceof net.minecraft.world.level.block.FenceGateBlock || b instanceof net.minecraft.world.level.block.ButtonBlock
                || st.is(net.minecraft.tags.BlockTags.BUTTONS) || st.is(net.minecraft.tags.BlockTags.DOORS) || st.is(net.minecraft.tags.BlockTags.TRAPDOORS)
                || st.is(net.minecraft.tags.BlockTags.FENCE_GATES);
    }

    /** 3.94.7 (TP-1 · TP-2): 마을(성 영역)에 누구나 놓을 수 있는 블록인가 (land.json castleZonePlaceable — 기본 Kaleidoscope Tavern · Starcatcher 태클 박스). */
    public static boolean zonePlaceBlock(BlockState st) {
        if (st == null || st.isAir()) return false;
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        return id != null && ZoneUse.match(LandConfig.get().castleZonePlaceable, id);
    }

    /** 3.94.7 (TP-1): 손에 든 것이 마을에 놓을 수 있는 것인가 (아이템 ID 나 놓이는 블록 ID). */
    public static boolean zonePlaceItem(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        List<String> l = LandConfig.get().castleZonePlaceable;
        if (ZoneUse.match(l, ForgeRegistries.ITEMS.getKey(s.getItem()))) return true;
        return s.getItem() instanceof net.minecraft.world.item.BlockItem bi && ZoneUse.match(l, ForgeRegistries.BLOCKS.getKey(bi.getBlock()));
    }

    /** 3.94.7 (TP-1 · TP-2): 마을에 이 사람이 놓은 블록인가 — 놓은 사람은 다시 집고(부수고), 보관함(태클 박스)이라도 연다. */
    public static boolean zoneOwn(ServerLevel level, BlockPos pos, Land land, ServerPlayer sp) {
        return land == LandManager.ZONE && zonePlaceBlock(level.getBlockState(pos)) && ZonePlaced.get(level.getServer()).ownedBy(level, pos, sp.getUUID());
    }

    private static boolean zonePlaceOk(Land land, ItemStack held) {
        return land == LandManager.ZONE && zonePlaceItem(held);
    }

    /** 3.94.7 (TP-1): 마을의 빈 칸(공기)에 놓을 수 있는 블록이 놓였는가. 풀 · 꽃 같은 마을 장식을 덮어쓰지는 않는다. */
    private static boolean zonePlaceAt(ServerLevel level, Land land, BlockSnapshot snap) {
        if (land != LandManager.ZONE || !zonePlaceBlock(level.getBlockState(snap.getPos()))) return false;
        BlockState was = snap.getReplacedBlock();
        return was == null || was.isAir() || zoneTransform(snap);
    }

    /**
     * 3.94.12 (TP-4, 사용자 12-03 21:36 "마을 안에서 쉐이커를 들고 컵에 우클릭했을 때 칵테일이 따라지지 않는 문제를 해결해줘"): 놓을 수 있는 블록이
     * 놓을 수 있는 다른 블록으로 바뀌는 것인가 — Kaleidoscope Tavern 셰이커가 빈 잔(empty_glassware) 자리를 칵테일 블록으로 바꾼다(ShakerItem.useOn → setBlock).
     * 바닐라 놓기처럼 '놓은 블록' 이벤트로 오는데, 빈 칸에만 놓게 한 3.94.7 규칙이 잔을 덮는 것으로 보고 막았다. 놓인 자리의 주인 기록은 그대로 둔다 (새로 놓은 수로 세지 않음).
     */
    static boolean zoneTransform(BlockSnapshot snap) {
        BlockState was = snap == null ? null : snap.getReplacedBlock();
        return was != null && !was.isAir() && zonePlaceBlock(was);
    }

    private static boolean allowed(ServerPlayer p, Land land, int perm) {
        return land == null || (LandManager.perms(p, land) & perm) != 0;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        try {
            onServerStopped$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onServerStopped", rtshop$t);
        }
    }

    private static void onServerStopped$safe(ServerStoppedEvent event) {
        LandManager.clearRuntime();
        Mounts.clearRuntime();
        LAST_MSG.clear();
        LAST_STORAGE.clear();
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        Borders.forget(id);
        LAST_MSG.remove(id);
        LAST_STORAGE.remove(id);
        LandManager.SHOW_BORDER.remove(id);
        LandManager.forgetBorder(id);
    }

    // ------------------------------------------------------------------ 블록 파괴 / 설치

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onBreak(BlockEvent.BreakEvent event) {
        try {
            onBreak$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onBreak", rtshop$t);
        }
    }

    private static void onBreak$safe(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        Land land = LandManager.guardAt(level, pos);
        if (land == null) {
            return;
        }
        if (!allowed(sp, land, LandData.BREAK)) {
            if (zoneOwn(level, pos, land, sp)) {
                ZonePlaced.get(level.getServer()).forget(level, pos);   // 3.94.7 (TP-1): 마을에 내가 놓은 것은 내가 다시 집는다
                return;
            }
            event.setCanceled(true);
            deny(sp, land);
            return;
        }
        if (land == LandManager.ZONE) ZonePlaced.get(level.getServer()).forget(level, pos);
        if (LandManager.hasPin(level, pos)) {
            if (!LandManager.isOwner(sp, land) && !LandManager.bypass(sp)) {
                event.setCanceled(true);
                com.rtshop.notice.Notice.send(sp, Component.translatable("rtshop.pin.break_denied").withStyle(ChatFormatting.RED), true);
                return;
            }
            LandManager.clearPin(level, pos);
        }
    }

    /**
     * 3.94.12 (CT-1): 이 사람이 여기 블록을 부숴도 되는가 — {@link #onBreak} 와 같은 판단을 알림 없이 (Kaleidoscope Tavern 의 타는 열기처럼
     * 부수기 이벤트 없이 블록을 없애는 효과를 미리 막으려고).
     */
    public static boolean mayBreakQuietly(ServerPlayer sp, ServerLevel level, BlockPos pos) {
        Land land = LandManager.guardAt(level, pos);
        if (land == null) return true;
        if (!allowed(sp, land, LandData.BREAK) && !zoneOwn(level, pos, land, sp)) return false;
        return !LandManager.hasPin(level, pos) || LandManager.isOwner(sp, land) || LandManager.bypass(sp);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        try {
            onPlace$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onPlace", rtshop$t);
        }
    }

    private static void onPlace$safe(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        boolean denied = false;
        Land deniedLand = null;
        // 3.94.7 (TP-1 · TP-2): 마을(성 영역)에 누구나 놓을 수 있는 블록으로 허락한 자리 · 마을 안에 놓인 모든 자리
        List<BlockPos> zoneNew = new ArrayList<>(), zoneAll = new ArrayList<>(), zoneKeep = new ArrayList<>();
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multi) {
            for (BlockSnapshot snap : multi.getReplacedBlockSnapshots()) {
                Land land = LandManager.guardAt(level, snap.getPos());
                if (land == LandManager.ZONE) zoneAll.add(snap.getPos());
                if (land == LandManager.ZONE && zoneTransform(snap)) zoneKeep.add(snap.getPos());   // 3.94.12 (TP-4): 잔 → 칵테일 — 주인 기록 그대로
                if (!allowed(sp, land, LandData.PLACE)) {
                    if (zonePlaceAt(level, land, snap)) {
                        if (!zoneKeep.contains(snap.getPos())) zoneNew.add(snap.getPos());
                        continue;
                    }
                    denied = true;
                    deniedLand = land;
                    break;
                }
            }
        } else {
            Land land = LandManager.guardAt(level, event.getPos());
            if (land == LandManager.ZONE) zoneAll.add(event.getPos());
            if (land == LandManager.ZONE && zoneTransform(event.getBlockSnapshot())) zoneKeep.add(event.getPos());   // 3.94.12 (TP-4)
            if (!allowed(sp, land, LandData.PLACE)) {
                if (zonePlaceAt(level, land, event.getBlockSnapshot())) {
                    if (!zoneKeep.contains(event.getPos())) zoneNew.add(event.getPos());
                } else {
                    denied = true;
                    deniedLand = land;
                }
            }
        }
        // 남의 보관함 옆에 호퍼를 붙여 아이템을 빼가는 것을 막는다
        if (!denied && event.getPlacedBlock().getBlock() instanceof HopperBlock) {
            for (Direction dir : Direction.values()) {
                BlockPos n = event.getPos().relative(dir);
                if (!LandManager.isStorage(level, n)) {
                    continue;
                }
                Land land = LandManager.guardAt(level, n);
                if (land == null) {
                    continue;
                }
                boolean owner = LandManager.isOwner(sp, land) || LandManager.bypass(sp);
                if (!allowed(sp, land, LandData.CONTAINER) || (!owner && LandManager.hasPin(level, n))) {
                    denied = true;
                    deniedLand = land;
                    break;
                }
            }
        }
        // 넓은 범위에 작용하는 블록(자동 수확 상자 등)은 남의 토지 근처에 놓을 수 없다
        if (!denied) {
            try {
                ResourceLocation id = ForgeRegistries.BLOCKS.getKey(event.getPlacedBlock().getBlock());
                Integer range = id == null ? null : LandConfig.get().rangedBlocks.get(id.toString());
                if (range != null && range > 0) {
                    BlockPos p = event.getPos();
                    LandData data = LandManager.data(sp);
                    for (Claim o : data.claimsNear(LandManager.dim(level), p.getX(), p.getY(), p.getZ(),
                            p.getX(), p.getY(), p.getZ(), range)) {
                        Land land = data.land(o.landId);
                        if (land != null && !allowed(sp, land, LandData.BREAK)) {
                            denied = true;
                            deniedLand = land;
                            break;
                        }
                    }
                }
            } catch (Throwable t) {
                RtShop.LOGGER.debug("[rtshop] ranged block check failed", t);
            }
        }
        if (denied) {
            event.setCanceled(true);
            deny(sp, deniedLand);
            sp.inventoryMenu.sendAllDataToRemote();
            return;
        }
        if (!zoneAll.isEmpty()) {
            ZonePlaced zp = ZonePlaced.get(level.getServer());
            if (!zoneNew.isEmpty()) {
                int max = LandConfig.get().castleZonePlaceMax;
                int have = max > 0 ? zp.count(level.getServer(), sp.getUUID()) : 0;
                if (max > 0 && have + zoneNew.size() > max) {
                    event.setCanceled(true);
                    sp.inventoryMenu.sendAllDataToRemote();
                    com.rtshop.notice.Notice.send(sp, Component.literal(com.rtshop.story.StoryText.pick(sp,
                            "마을에는 한 사람이 이런 것을 " + max + "개까지 놓아 둘 수 있습니다. 먼저 놓은 것을 다시 집어 주세요.",
                            "You can keep up to " + max + " of these in town. Pick one of yours up first.")).withStyle(ChatFormatting.RED), true);
                    return;
                }
            }
            for (BlockPos q : zoneAll) {
                if (zoneNew.contains(q)) zp.put(level, q, sp.getUUID());
                else if (!zoneKeep.contains(q)) zp.forget(level, q);   // OP 처럼 놓을 수 있는 사람이 놓은 자리: 예전 기록을 지운다 (잔 → 칵테일은 그대로)
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        try {
            onTrample$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onTrample", rtshop$t);
        }
    }

    private static void onTrample$safe(BlockEvent.FarmlandTrampleEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Land land = LandManager.guardAt(level, event.getPos());
            if (land != null && !(event.getEntity() instanceof ServerPlayer sp && allowed(sp, land, LandData.BREAK))) {
                event.setCanceled(true);
            }
        }
    }

    // ------------------------------------------------------------------ 우클릭

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            onRightClickBlock$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onRightClickBlock", rtshop$t);
        }
    }

    private static void onRightClickBlock$safe(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.getItemStack().is(com.rtshop.item.ModItems.PLOT_WAND.get()) && com.rtshop.util.Perm.op(sp)) {
            return; // 구획 지팡이(OP)는 토지 위에서도 칸을 고를 수 있어야 한다
        }
        BlockPos pos = event.getPos();
        if (level.getBlockState(pos).getBlock() instanceof com.rtshop.pshop.PlayerShopBlock && !sp.isSecondaryUseActive()) {
            return; // 플레이어 상점은 남의 토지 위에 있어도 누구나 열어 살 수 있다 (관리·부수기는 상점이 주인만 허락)
        }
        Land land = LandManager.guardAt(level, pos);
        boolean storage = LandManager.isStorage(level, pos);
        // 아이템 사용(블록 설치, 양동이, 부싯돌 등): 대상 칸이나 그 앞 칸이 남의 토지면 막는다
        Direction face = event.getFace();
        BlockPos front = face == null ? pos : pos.relative(face);
        Land frontLand = LandManager.guardAt(level, front);
        // 3.94.7 (TP-1 · TP-2): 마을에 누구나 놓을 수 있는 것(Tavern · 태클 박스)은 마을 칸을 겨눠도 손에 든 것을 쓸 수 있다 (놓는 자리는 onPlace 가 본다)
        ItemStack heldNow = event.getItemStack();
        boolean itemOk = (allowed(sp, land, LandData.PLACE) || zonePlaceOk(land, heldNow)) && (allowed(sp, frontLand, LandData.PLACE) || zonePlaceOk(frontLand, heldNow));
        if (land != null) {
            int perm = storage ? LandData.CONTAINER : LandData.USE;
            // 3.84: 운영자가 고른 블록 · 마을에서 누구나 쓰는 블록(작업대 · 강화 모루 · 룬 제단 · 조리 도구 · 의자 · 카지노)은 쓸 수 있다 (부수기 · 놓기는 그대로 막힘)
            // 3.94.10 (MT-1): 마을 울타리에는 끌고 온 내 생물을 묶을 수 있다 (그 자리의 매듭이 남의 것이 아니면)
            if (!allowed(sp, land, perm) && !ZoneUse.usable(level, pos, land, level.getBlockState(pos), storage) && !zoneOwn(level, pos, land, sp)
                    && !(land == LandManager.ZONE && Mounts.tieToFence(sp, level, pos))) {
                BlockState st = level.getBlockState(pos);
                if (storage || st.getMenuProvider(level, pos) != null || interactive(st)) {
                    deny(sp, land);
                }
                if (!itemOk) {
                    // 블록 사용도 아이템 사용도 안 되면 이벤트 자체를 취소한다 (다른 모드의 우클릭 기능까지 함께 막기 위함)
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.PASS);
                    if (!event.getItemStack().isEmpty()) {
                        sp.inventoryMenu.sendAllDataToRemote();
                    }
                    LAST_STORAGE.remove(sp.getUUID());
                    return;
                }
                event.setUseBlock(Event.Result.DENY);
            } else if (storage && LandManager.needsPin(sp, level, pos)) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new PinPromptPacket(pos));
                return;
            }
        }
        if (!itemOk && !event.getItemStack().isEmpty()) {
            event.setUseItem(Event.Result.DENY);
        }
        if (storage && land != null) {
            LAST_STORAGE.put(sp.getUUID(), new long[]{pos.getX(), pos.getY(), pos.getZ(), level.getGameTime()});
        } else {
            LAST_STORAGE.remove(sp.getUUID());
        }
    }

    /** 문·스위치처럼 눌러서 쓰는 블록인가 (거부 안내를 띄울지 판단하는 용도). */
    private static boolean interactive(BlockState st) {
        Block b = st.getBlock();
        return b instanceof DoorBlock || b instanceof TrapDoorBlock || b instanceof FenceGateBlock || b instanceof ButtonBlock
                || b instanceof LeverBlock || b instanceof BedBlock;
    }

    /** 양동이는 블록을 직접 겨누지 않아도 액체를 놓을 수 있어 따로 검사한다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        try {
            onRightClickItem$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onRightClickItem", rtshop$t);
        }
    }

    private static void onRightClickItem$safe(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (!(held.getItem() instanceof BucketItem bucket)) {
            return;
        }
        Vec3 eye = sp.getEyePosition();
        Vec3 end = eye.add(sp.getLookAngle().scale(6.0));
        boolean empty = bucket.getFluid() == Fluids.EMPTY;
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                empty ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE, sp));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockPos front = pos.relative(hit.getDirection());
        int perm = empty ? LandData.BREAK : LandData.PLACE;
        Land a = LandManager.guardAt(level, pos);
        if (empty && zoneWater(level, pos, a)) {
            return;   // 3.94.7 (TW-3): 마을의 물은 누구나 긷는다 — onFillBucket 이 물을 줄이지 않고 양동이만 채운다
        }
        Land b = LandManager.guardAt(level, front);
        if (!allowed(sp, a, perm) || !allowed(sp, b, perm)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            deny(sp, a != null ? a : b);
            sp.inventoryMenu.sendAllDataToRemote();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFillBucket(FillBucketEvent event) {
        try {
            onFillBucket$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onFillBucket", rtshop$t);
        }
    }

    private static void onFillBucket$safe(FillBucketEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.getTarget() instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            Land land = LandManager.guardAt(level, hit.getBlockPos());
            if (!allowed(sp, land, LandData.BREAK)) {
                // 3.94.7 (TW-3): 마을의 물 — 그 칸은 그대로 두고 양동이만 채워 준다 (Result.ALLOW = Forge 가 filledBucket 을 주고 블록은 건드리지 않는다)
                ItemStack filled = zoneWater(level, hit.getBlockPos(), land) ? waterFilled(event.getEmptyBucket()) : ItemStack.EMPTY;
                if (!filled.isEmpty()) {
                    event.setFilledBucket(filled);
                    event.setResult(Event.Result.ALLOW);
                    level.playSound(sp, hit.getBlockPos(), net.minecraft.sounds.SoundEvents.BUCKET_FILL, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
                    try {
                        // 화면 쪽은 물이 사라진 것으로 미리 그렸다: 그 칸을 다시 보내고 가방을 맞춘다
                        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level, hit.getBlockPos()));
                        sp.inventoryMenu.sendAllDataToRemote();
                    } catch (Throwable ignored) {
                    }
                    return;
                }
                event.setCanceled(true);
                deny(sp, land);
            }
        }
    }

    /**
     * 3.94.7 (TW-3, 사용자 12-03 01:48 "마을 내의 물은 op가 아닌 사람들도 양동이 등을 통해 사용할 수 있게 해줘"): 이 자리가 마을(성 영역, 산 토지 밖)의 물 원천인가.
     * 그런 물은 누구나 빈 양동이로 길을 수 있고, 긷는다고 줄지 않는다. 남이 산 토지의 물 · 용암 · 물 붓기는 그대로 막는다. (유리병은 블록을 바꾸지 않아 원래부터 된다.)
     */
    public static boolean zoneWater(ServerLevel level, BlockPos pos, Land land) {
        try {
            if (land != LandManager.ZONE || !LandConfig.get().castleZoneWater) return false;
            net.minecraft.world.level.material.FluidState f = level.getFluidState(pos);
            return f.isSource() && f.is(net.minecraft.tags.FluidTags.WATER);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 빈 양동이 한 개에 물을 채운 것 (바닐라 양동이 → 물 양동이, 다른 모드의 빈 통은 그 모드의 물 든 통). 채울 수 없으면 빈 것. */
    public static ItemStack waterFilled(ItemStack emptyBucket) {
        try {
            if (emptyBucket == null || emptyBucket.isEmpty() || !(emptyBucket.getItem() instanceof BucketItem b) || b.getFluid() != Fluids.EMPTY) return ItemStack.EMPTY;
            if (emptyBucket.is(net.minecraft.world.item.Items.BUCKET)) return new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET);
            ItemStack one = emptyBucket.copy();
            one.setCount(1);
            return net.minecraftforge.fluids.FluidUtil.getFluidHandler(one).map(h ->
                    h.fill(new net.minecraftforge.fluids.FluidStack(Fluids.WATER, 1000), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == 1000
                            ? h.getContainer() : ItemStack.EMPTY).orElse(ItemStack.EMPTY);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    // ------------------------------------------------------------------ 엔티티

    private static boolean protectedEntity(Entity target) {
        // 3.94.10 (MT-2 검토): 이야기 동료(이사벨 등)도 NPC 처럼 — 마을에서 말을 걸 수 있게 (동료는 플레이어에게 맞지 않는다)
        if (target instanceof Player || ShopServer.isNpc(target) || target instanceof com.rtshop.story.CompanionEntity) return false;
        // 3.94.10 (MT-2 검토): 몬스터 종류라도 길들인 펫(Quark 의 폭스하운드 — 펫 뽑기에 있음)은 남의 펫처럼 보호한다 (전에는 아무나 만지고 때렸다)
        if (target instanceof Enemy) return com.rtshop.pvp.PetGuard.tamedEnemy(target);
        return true;
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onEntityInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onEntityInteract", rtshop$t);
        }
    }

    private static void onEntityInteract$safe(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer sp && event.getLevel() instanceof ServerLevel level
                && protectedEntity(event.getTarget())) {
            Land land = LandManager.guardAt(level, event.getTarget().blockPosition());
            Entity target = event.getTarget();
            if (!allowed(sp, land, LandData.ENTITY)
                    && target instanceof net.minecraft.world.entity.decoration.LeashFenceKnotEntity k && Mounts.knotMine(sp, k)) {
                // 3.94.10 (MT-2): 내가 묶은 매듭을 풀면 묶인 생물이 다시 내 끈에 매인다 (끄는 것이 있으면 바닐라가 그것을 이 매듭에 덧묶음)
                if (Mounts.untie(sp, k, false)) {
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.SUCCESS);
                }
                return;
            }
            // 3.94.10 (MT-1 · MT-2): 내 말 · 펫 · 배 · 수레(올라타기 · 끈 매기 · 앉히기 · 안장)와 마을에서 누구나 쓰도록 정한 모드(카지노 · 의자)의 엔티티는 다룰 수 있다
            if (!allowed(sp, land, LandData.ENTITY) && !Mounts.mayHandle(sp, target) && !(land == LandManager.ZONE && Mounts.zoneUsableEntity(target))) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                deny(sp, land);
            }
        }
    }

    @SubscribeEvent
    public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        try {
            onEntityInteractSpecific$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onEntityInteractSpecific", rtshop$t);
        }
    }

    private static void onEntityInteractSpecific$safe(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getEntity() instanceof ServerPlayer sp && event.getLevel() instanceof ServerLevel level
                && protectedEntity(event.getTarget())) {
            Land land = LandManager.guardAt(level, event.getTarget().blockPosition());
            if (!allowed(sp, land, LandData.ENTITY) && !Mounts.mayHandle(sp, event.getTarget())
                    && !(land == LandManager.ZONE && Mounts.zoneUsableEntity(event.getTarget()))) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
                deny(sp, land);
            }
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.level() instanceof ServerLevel level
                && protectedEntity(event.getTarget())) {
            Land land = LandManager.guardAt(level, event.getTarget().blockPosition());
            Entity target = event.getTarget();
            if (!allowed(sp, land, LandData.ENTITY)
                    && target instanceof net.minecraft.world.entity.decoration.LeashFenceKnotEntity k && Mounts.knotMine(sp, k)) {
                // 3.94.10 (MT-2): 내 매듭을 때려도 풀린다 — 끈을 떨어뜨리지 않고 내 끈으로 옮긴다 (마을에서 놓인 동물이 지워지지 않게)
                Mounts.untie(sp, k, true);
                event.setCanceled(true);
                return;
            }
            // 3.94.10 (MT-2): 내 배 · 수레는 부숴서 거둘 수 있다 (생물은 내 것이어도 그대로 막음)
            if (!allowed(sp, land, LandData.ENTITY)
                    && !(!(target instanceof net.minecraft.world.entity.LivingEntity) && Mounts.vehicleLike(target) && Mounts.mine(sp, target))) {
                event.setCanceled(true);
                deny(sp, land);
            }
        }
    }

    @SubscribeEvent
    public static void onMount(net.minecraftforge.event.entity.EntityMountEvent event) {
        try {
            onMount$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onMount", rtshop$t);
        }
    }

    /** 3.94.10 (MT-2): 주인 없는 탈것(배 · 수레 · 안장 얹은 돼지 · 스트라이더 · 낙타 …)에 처음 탄 사람을 주인으로 적는다 — 마을에서 내렸다가 다시 탈 수 있게. */
    private static void onMount$safe(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (event.isMounting() && !event.isCanceled() && event.getLevel() instanceof ServerLevel) {
            Mounts.claimOnMount(event.getEntityMounting(), event.getEntityBeingMounted());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onVehicleJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        try {
            onVehicleJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onVehicleJoin", rtshop$t);
        }
    }

    /** 3.94.10 (MT-2): 새로 놓인 배 · 수레(배 모드의 배 포함)는 그것을 들고 있던 가까운 사람의 것 — 마을 물가에 놓은 배에 탈 수 있게. */
    private static void onVehicleJoin$safe(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.isCanceled() && !event.loadedFromDisk() && event.getLevel() instanceof ServerLevel) {
            Mounts.claimOnPlace(event.getEntity(), event.getLevel(), false);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            PlotBrowser.tickJobs();
            Mounts.tick();   // 3.94.10 (MT-1): 이번 틱에 마을 울타리에 묶은 매듭에 묶은 사람을 적는다
        }
    }

    // ------------------------------------------------------------------ 성 영역: 몬스터 스폰 금지

    private static boolean monster(net.minecraft.world.entity.EntityType<?> type) {
        return type.getCategory() == net.minecraft.world.entity.MobCategory.MONSTER;
    }

    @SubscribeEvent
    public static void onSpawnCheck(net.minecraftforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck event) {
        try {
            onSpawnCheck$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onSpawnCheck", rtshop$t);
        }
    }

    private static void onSpawnCheck$safe(net.minecraftforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck event) {
        if (monster(event.getEntityType()) && LandManager.inCastleZone(event.getLevel().getLevel(), event.getPos())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn event) {
        try {
            onFinalizeSpawn$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onFinalizeSpawn", rtshop$t);
        }
    }

    private static void onFinalizeSpawn$safe(net.minecraftforge.event.entity.living.MobSpawnEvent.FinalizeSpawn event) {
        var mob = event.getEntity();
        if (!(mob instanceof Enemy) && !monster(mob.getType())) {
            return;
        }
        var type = event.getSpawnType();
        if (type == net.minecraft.world.entity.MobSpawnType.SPAWN_EGG || type == net.minecraft.world.entity.MobSpawnType.COMMAND
                || type == net.minecraft.world.entity.MobSpawnType.BUCKET) {
            return;
        }
        if (LandManager.inCastleZone(event.getLevel().getLevel(), mob.blockPosition())) {
            event.setSpawnCancelled(true);
        }
    }

    // ------------------------------------------------------------------ 폭발 / 피스톤

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        try {
            onExplosion$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onExplosion", rtshop$t);
        }
    }

    private static void onExplosion$safe(ExplosionEvent.Detonate event) {
        if (!LandConfig.get().protectFromExplosions || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        event.getAffectedBlocks().removeIf(pos -> LandManager.guardAt(level, pos) != null);
        event.getAffectedEntities().removeIf(e -> protectedEntity(e) && !(e instanceof net.minecraft.world.entity.LivingEntity)
                && LandManager.guardAt(level, e.blockPosition()) != null);
    }

    @SubscribeEvent
    public static void onPiston(PistonEvent.Pre event) {
        try {
            onPiston$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onPiston", rtshop$t);
        }
    }

    private static void onPiston$safe(PistonEvent.Pre event) {
        if (!LandConfig.get().protectFromPistons) {
            return;
        }
        LevelAccessor acc = event.getLevel();
        if (!(acc instanceof ServerLevel level)) {
            return;
        }
        try {
            Land own = LandManager.guardAt(level, event.getPos());
            UUID owner = own == null ? null : own.owner;
            var helper = event.getStructureHelper();
            if (helper == null) {
                return;
            }
            helper.resolve();
            Direction dir = event.getPistonMoveType().isExtend ? event.getDirection() : event.getDirection().getOpposite();
            List<BlockPos> push = helper.getToPush();
            List<BlockPos> destroy = helper.getToDestroy();
            if (crosses(level, owner, event.getFaceOffsetPos()) || crossesAll(level, owner, push, null)
                    || crossesAll(level, owner, push, dir) || crossesAll(level, owner, destroy, null)) {
                event.setCanceled(true);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] piston check failed", t);
        }
    }

    private static boolean crosses(ServerLevel level, UUID pistonOwner, BlockPos pos) {
        Land land = LandManager.guardAt(level, pos);
        return land != null && !land.owner.equals(pistonOwner);
    }

    private static boolean crossesAll(ServerLevel level, UUID pistonOwner, List<BlockPos> list, Direction offset) {
        for (BlockPos p : list) {
            if (crosses(level, pistonOwner, offset == null ? p : p.relative(offset))) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ 보관함 PIN 버튼 정보

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        try {
            onContainerOpen$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onContainerOpen", rtshop$t);
        }
    }

    private static void onContainerOpen$safe(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !(sp.level() instanceof ServerLevel level)) {
            return;
        }
        long[] last = LAST_STORAGE.get(sp.getUUID());
        if (last == null || Math.abs(level.getGameTime() - last[3]) > 5) {
            return;
        }
        BlockPos pos = new BlockPos((int) last[0], (int) last[1], (int) last[2]);
        Land land = LandManager.guardAt(level, pos);
        if (land == null) {
            return;
        }
        boolean owner = LandManager.isOwner(sp, land) || LandManager.bypass(sp);
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp),
                new ContainerInfoPacket(event.getContainer().containerId, pos, owner, LandManager.hasPin(level, pos)));
    }

    // ------------------------------------------------------------------ 경계 표시 (입자)

    private static final Vector3f GREEN = new Vector3f(0.3F, 1.0F, 0.3F);
    private static final Vector3f RED = new Vector3f(1.0F, 0.25F, 0.2F);
    private static final Vector3f AQUA = new Vector3f(0.3F, 0.8F, 1.0F);
    private static final Vector3f ORANGE = new Vector3f(1.0F, 0.6F, 0.1F);
    private static final Vector3f WHITE = new Vector3f(1.0F, 1.0F, 1.0F);

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LandEvents.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)
                || !(sp.level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if ((now + sp.getId()) % 10 != 0) {
            return;
        }
        try {
            com.rtshop.pvp.Pvp.borders(sp);
            tickBorders(sp, level, now);
        } finally {
            Borders.flush(sp);
        }
    }

    private static void tickBorders(ServerPlayer sp, ServerLevel level, long now) {
        if (PlotManager.tick(sp, level, now)) {
            return; // 구획 지팡이를 든 OP: 선택 영역을 그렸음
        }
        DeedItem deed = null;
        if (sp.getMainHandItem().getItem() instanceof DeedItem d) {
            deed = d;
        } else if (sp.getOffhandItem().getItem() instanceof DeedItem d) {
            deed = d;
        }
        LandData data = LandManager.data(sp);
        String dim = LandManager.dim(level);
        if (deed != null) {
            LandManager.Candidate c = LandManager.candidate(sp, deed.type);
            Borders.box(sp, c.x0, c.y0, c.z0, c.x1, c.y1, c.z1, Borders.rgb(c.error == null ? GREEN : RED));
            int shown = 0;
            for (Claim o : data.claimsNear(dim, c.x0, c.y0, c.z0, c.x1, c.y1, c.z1, 24)) {
                Land l = data.land(o.landId);
                Borders.claim(sp, o, Borders.rgb(l != null && l.owner.equals(sp.getUUID()) ? AQUA : ORANGE));
                if (++shown >= 6) {
                    break;
                }
            }
            return;
        }
        if (LandManager.borderOn(sp)) {
            // 명령어로 켠 경계 표시: 지금 서 있는 토지·농경지의 둘레 (작물 위에 서 있으면 발 위치가 한 칸 위일 수 있다)
            Land here = data.landAt(dim, sp.blockPosition());
            if (here == null) here = data.landAt(dim, sp.blockPosition().below());
            if (here != null) {
                Vector3f col = here.owner.equals(sp.getUUID()) ? AQUA : here.forSale() ? WHITE : ORANGE;
                int shown = 0;
                for (Claim o : here.claims) {
                    if (!o.dim.equals(dim) || (o.mask == null
                            && sp.distanceToSqr((o.x0 + o.x1) / 2.0, sp.getY(), (o.z0 + o.z1) / 2.0) > 128 * 128)) {
                        continue;
                    }
                    Borders.claim(sp, o, Borders.rgb(col));
                    if (++shown >= 8) {
                        break;
                    }
                }
            }
        }
        long[] show = LandManager.SHOW_BORDER.get(sp.getUUID());
        if (show != null) {
            if (show[1] < now) {
                LandManager.SHOW_BORDER.remove(sp.getUUID());
            } else {
                Land land = data.land((int) show[0]);
                if (land != null) {
                    int shown = 0;
                    for (Claim o : land.claims) {
                        if (!o.dim.equals(dim) || (o.mask == null
                                && sp.distanceToSqr((o.x0 + o.x1) / 2.0, sp.getY(), (o.z0 + o.z1) / 2.0) > 96 * 96)) {
                            continue;
                        }
                        Borders.claim(sp, o, Borders.rgb(AQUA));
                        if (++shown >= 6) {
                            break;
                        }
                    }
                }
            }
        }
    }

    /** 구역 경계를 그린다. 칸 모양 구역은 바닥 둘레를 지면 높이를 따라 그린다. */
    static void drawClaim(ServerLevel level, ServerPlayer sp, Claim o, Vector3f color, int step) {
        if (o.mask != null) {
            PlotManager.drawOutline(level, sp, o::hasColumn, o.x0, o.z0, o.x1, o.z1, color, 1200);
        } else {
            drawBox(level, sp, o.x0, o.y0, o.z0, o.x1, o.y1, o.z1, color, step);
        }
    }

    private static void drawBox(ServerLevel level, ServerPlayer sp, int x0, int y0, int z0, int x1, int y1, int z1,
                                Vector3f color, int step) {
        DustParticleOptions dust = new DustParticleOptions(color, 1.5F);
        double ax = x0, az = z0, bx = x1 + 1.0, bz = z1 + 1.0;
        // 토지가 하늘 끝까지 이어지므로 위아래는 플레이어 근처만 그린다 (입자가 너무 많아지지 않게)
        double ay = Math.max(y0, Math.floor(sp.getY()) - 12);
        double by = Math.min(y1 + 1.0, Math.floor(sp.getY()) + 20);
        if (by <= ay) {
            return;
        }
        for (double x = ax; x <= bx + 0.01; x += step) {
            dot(level, sp, dust, x, ay, az);
            dot(level, sp, dust, x, ay, bz);
            dot(level, sp, dust, x, by, az);
            dot(level, sp, dust, x, by, bz);
        }
        for (double y = ay; y <= by + 0.01; y += step) {
            dot(level, sp, dust, ax, y, az);
            dot(level, sp, dust, ax, y, bz);
            dot(level, sp, dust, bx, y, az);
            dot(level, sp, dust, bx, y, bz);
        }
        for (double z = az; z <= bz + 0.01; z += step) {
            dot(level, sp, dust, ax, ay, z);
            dot(level, sp, dust, ax, by, z);
            dot(level, sp, dust, bx, ay, z);
            dot(level, sp, dust, bx, by, z);
        }
    }

    private static void dot(ServerLevel level, ServerPlayer sp, DustParticleOptions dust, double x, double y, double z) {
        level.sendParticles(sp, dust, true, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
    }
}
