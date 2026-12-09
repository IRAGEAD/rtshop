package com.rtshop.arrow;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.RtShop;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 4.4.0 화살의 모습 (사용자 12-09 16:08 「여러 화살들의 모습이 인게임에서 실제 사용할 때 (장전할 때, 날아갈 때, 맞을 때 등) 에도 제대로」 · 답 「몸에 꽂힌 화살 = 사람 몸에만」).
 * <ul>
 * <li>몸에 꽂힌 화살: 바닐라는 사람 몸에 꽂힌 화살을 수 (arrow count) 로만 기억하고 바닐라 화살로 그린다 — 몇째 화살이 어떤 효과 화살인지 기억해 보는 사람들에게 보내고
 * (StoryPacket STUCK), 화면 쪽 StuckArrowBands 가 같은 자리 · 같은 방향의 화살대에 그 화살 색 띠를 두른다. 바닐라는 마지막에 꽂힌 것부터 빠지므로 쌓기 (끝에서 뺌).</li>
 * <li>활을 당기는 남: 남의 가방은 화면 쪽이 모르므로, 활 · 쇠뇌를 당기기 시작할 때 무슨 화살인지 보는 사람들에게 보냄 (StoryPacket DRAW) — 화면 쪽 BowArrowModels 가 그 화살 그림을 덧그림.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StuckArrows {
    private StuckArrows() {
    }

    /** 이번 틱에 이 사람에게 꽂힌 효과 화살 (곧 늘어날 수 하나에 붙음). */
    private static final Map<UUID, Integer> PENDING = new HashMap<>();
    /** 사람마다 꽂힌 화살 (차례대로, −1 = 바닐라 화살 · 다른 모드 화살). */
    private static final Map<UUID, List<Integer>> LISTS = new HashMap<>();
    /** 활을 당기는 사람이 쥔 화살 (보낸 것). */
    private static final Map<UUID, Integer> DRAWING = new HashMap<>();

    static synchronized void hit(Player p, ArrowKind k) {
        PENDING.put(p.getUUID(), k.ordinal());
    }

    public static void hitForTest(Player p, ArrowKind k) {
        hit(p, k);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer() == null) return;
        synchronized (StuckArrows.class) {
            for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) reconcile(p);
            PENDING.clear();
        }
    }

    /** 바닐라가 센 꽂힌 화살 수와 기억한 차례를 맞춤 (늘었으면 이번 틱에 맞힌 효과 화살을 붙이고, 줄었으면 끝에서 뺌) — 바뀌면 보냄. */
    static synchronized boolean reconcile(ServerPlayer p) {
        UUID id = p.getUUID();
        int count = p.getArrowCount();
        List<Integer> l = LISTS.get(id);
        int had = l == null ? 0 : l.size();
        if (count == had) return false;
        if (l == null) {
            l = new ArrayList<>();
            LISTS.put(id, l);
        }
        while (l.size() < count) {
            Integer pend = PENDING.remove(id);
            l.add(pend == null ? -1 : pend);
        }
        while (l.size() > count) l.remove(l.size() - 1);
        if (p.connection != null) send(p, PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), l);
        if (l.isEmpty()) LISTS.remove(id);
        return true;
    }

    /** 시험용 (가짜 플레이어는 서버의 사람 목록에 없음). */
    public static boolean reconcileForTest(ServerPlayer p) {
        return reconcile(p);
    }

    public static synchronized Integer drawingForTest(UUID id) {
        return DRAWING.get(id);
    }

    private static void send(ServerPlayer p, PacketDistributor.PacketTarget to, List<Integer> l) {
        JsonObject o = new JsonObject();
        o.addProperty("id", p.getId());
        JsonArray a = new JsonArray();
        for (int k : l) a.add(k);
        o.add("k", a);
        ShopNet.CHANNEL.send(to, new StoryPacket(StoryPacket.STUCK, o.toString()));
    }

    /** 새로 보이기 시작한 사람에게: 그 사람에게 꽂혀 있는 화살 · 당기고 있는 화살. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        try {
            onStartTracking$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onStartTracking", rtshop$t);
        }
    }

    private static void onStartTracking$safe(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof ServerPlayer target) || !(event.getEntity() instanceof ServerPlayer watcher)) return;
        synchronized (StuckArrows.class) {
            List<Integer> l = LISTS.get(target.getUUID());
            if (l != null && !l.isEmpty()) send(target, PacketDistributor.PLAYER.with(() -> watcher), l);
            Integer k = DRAWING.get(target.getUUID());
            if (k != null) sendDraw(target, PacketDistributor.PLAYER.with(() -> watcher), k);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        synchronized (StuckArrows.class) {
            LISTS.remove(event.getEntity().getUUID());
            DRAWING.remove(event.getEntity().getUUID());
            PENDING.remove(event.getEntity().getUUID());
        }
    }

    // ------------------------------------------------------------------ 남이 당기는 활의 화살

    @SubscribeEvent
    public static void onUseStart(LivingEntityUseItemEvent.Start event) {
        try {
            onUseStart$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onUseStart", rtshop$t);
        }
    }

    private static void onUseStart$safe(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem)) return;
        ItemStack ammo = p.getProjectile(event.getItem());
        int k = ammo.getItem() instanceof EffectArrowItem ei ? ei.kind.ordinal() : -1;
        synchronized (StuckArrows.class) {
            Integer was = DRAWING.get(p.getUUID());
            if (k < 0 && was == null) return;
            if (k < 0) DRAWING.remove(p.getUUID());
            else DRAWING.put(p.getUUID(), k);
        }
        sendDraw(p, PacketDistributor.TRACKING_ENTITY.with(() -> p), k);
    }

    @SubscribeEvent
    public static void onUseStop(LivingEntityUseItemEvent.Stop event) {
        try {
            onUseStop$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onUseStop", rtshop$t);
        }
    }

    private static void onUseStop$safe(LivingEntityUseItemEvent.Stop event) {
        stopDraw(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        try {
            onUseFinish$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StuckArrows.onUseFinish", rtshop$t);
        }
    }

    private static void onUseFinish$safe(LivingEntityUseItemEvent.Finish event) {
        stopDraw(event.getEntity());
    }

    private static void stopDraw(net.minecraft.world.entity.LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) return;
        synchronized (StuckArrows.class) {
            if (DRAWING.remove(p.getUUID()) == null) return;
        }
        sendDraw(p, PacketDistributor.TRACKING_ENTITY.with(() -> p), -1);
    }

    private static void sendDraw(ServerPlayer p, PacketDistributor.PacketTarget to, int kind) {
        JsonObject o = new JsonObject();
        o.addProperty("id", p.getId());
        o.addProperty("k", kind);
        ShopNet.CHANNEL.send(to, new StoryPacket(StoryPacket.DRAW, o.toString()));
    }

    /** 시험용: 이 사람에게 꽂힌 화살 (차례). */
    public static synchronized List<Integer> listForTest(UUID id) {
        List<Integer> l = LISTS.get(id);
        return l == null ? List.of() : new ArrayList<>(l);
    }
}
