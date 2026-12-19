package com.rtshop.auction;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.net.StoryPacket;
import com.rtshop.notice.Notice;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 4.5.0 서버 경매 (주 1회 — 고르신 「나 · 보통」: 토요일 밤 9시, 5개 · 화면 「다 · 경매대형」, client/AuctionStageScreen).
 * 서버가 귀한 것을 하나씩 내놓는다 (한 물건 30초, 「하나 · 둘 · 셋」 — 마지막 10초 안의 입찰은 10초로 되돌림). 낸 돈은 사라진다 (물가를 조금 누름).
 * 1시간 · 10분 전에 미리 알리고, 그 시각부터 30분 안에 접속한 사람이 있으면 연다. 낙찰품은 낙찰함으로.
 */
public final class ServerAuction {
    private ServerAuction() {
    }

    static final class Live {
        final List<ItemStack> items = new ArrayList<>();
        final List<Long> starts = new ArrayList<>();
        int idx = -1, bids;
        long price, endsAt;
        UUID bidder;
        String bidderName = "";
        final List<String[]> log = new ArrayList<>();
        final Set<UUID> watchers = new HashSet<>();
    }

    static Live live;
    /** 미리 알린 이번 주의 물건 (연 뒤에는 비움). */
    static final List<Integer> planned = new ArrayList<>();
    static final RandomSource RNG = RandomSource.create();
    public static volatile int startedForTest, soldForTest, unsoldForTest, announcedForTest;
    public static volatile String lastStateForTest = "";

    public static boolean running() {
        return live != null;
    }

    static ZoneId zone() {
        try {
            return ZoneId.of(AuctionConfig.get().zone);
        } catch (Exception e) {
            return ZoneId.systemDefault();
        }
    }

    public static long weekIndex(ZonedDateTime t) {
        return t.with(DayOfWeek.MONDAY).toLocalDate().toEpochDay();
    }

    /** 이번 주 서버 경매의 시각. */
    public static ZonedDateTime when(ZonedDateTime t) {
        AuctionConfig c = AuctionConfig.get();
        return t.with(DayOfWeek.MONDAY).plusDays(c.serverDay - 1L).withHour(c.serverHour).withMinute(c.serverMinute).withSecond(0).withNano(0);
    }

    static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return it == null || it == Items.AIR ? null : it;
    }

    /** 이 게임에 있는 것 가운데 n 개 (같은 것 없이) — pool 의 번호. */
    static List<Integer> pick(int n) {
        AuctionConfig c = AuctionConfig.get();
        List<Integer> have = new ArrayList<>();
        for (int i = 0; i < c.pool.size(); i++) if (item(c.pool.get(i).item) != null) have.add(i);
        List<Integer> out = new ArrayList<>();
        while (!have.isEmpty() && out.size() < n) out.add(have.remove(RNG.nextInt(have.size())));
        return out;
    }

    static Component names(List<Integer> idx, ServerPlayer viewer) {
        AuctionConfig c = AuctionConfig.get();
        MutableComponent out = Component.empty();
        for (int k = 0; k < idx.size(); k++) {
            AuctionConfig.Pool p = c.pool.get(idx.get(k));
            Item it = item(p.item);
            if (it == null) continue;
            if (k > 0) out.append(" · ");
            out.append(AuctionSpoil.name(viewer, new ItemStack(it), null));   // 4.5.2: 모르는 보스의 재료는 「???」
            if (p.count > 1) out.append(" ×" + p.count);
        }
        return out;
    }

    /** 1초마다 (Auction 의 틱에서). */
    static void tick(MinecraftServer server) {
        if (live != null) {
            step(server);
            return;
        }
        AuctionConfig c = AuctionConfig.get();
        if (!c.enabled || !c.serverAuction) return;
        ZonedDateTime t = Instant.ofEpochMilli(Auction.now()).atZone(zone());
        long week = weekIndex(t);
        AuctionData d = AuctionData.get(server);
        if (d.serverWeek == week) return;
        long until = Duration.between(t, when(t)).toMillis();
        if (d.announcedWeek != week) {
            d.announcedWeek = week;
            d.announced = 0;
            planned.clear();
            d.setDirty();
        }
        if (until > 0 && until <= 60 * 60_000L && d.announced == 0) {
            announce(server, until);
            d.announced = until <= 10 * 60_000L ? 2 : 1;
            d.setDirty();
        } else if (until > 0 && until <= 10 * 60_000L && d.announced == 1) {
            announce(server, until);
            d.announced = 2;
            d.setDirty();
        } else if (until <= 0 && until > -30 * 60_000L && !server.getPlayerList().getPlayers().isEmpty()) {
            if (begin(server)) {
                d.serverWeek = week;
                d.setDirty();
            }
        }
    }

    static void announce(MinecraftServer server, long untilMs) {
        if (planned.isEmpty()) planned.addAll(pick(AuctionConfig.get().serverLots));
        if (planned.isEmpty()) return;
        announcedForTest++;
        long mins = Math.max(1, Math.round(untilMs / 60_000.0));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_soon", mins, names(planned, p)).withStyle(ChatFormatting.WHITE)));
        }
    }

    /** OP 명령 · 점검: 지금 연다. */
    public static boolean startNow(MinecraftServer server) {
        return live == null && begin(server);
    }

    static boolean begin(MinecraftServer server) {
        AuctionConfig c = AuctionConfig.get();
        List<Integer> idx = planned.isEmpty() ? pick(c.serverLots) : new ArrayList<>(planned);
        planned.clear();
        if (idx.isEmpty()) return false;
        Live l = new Live();
        for (int i : idx) {
            AuctionConfig.Pool p = c.pool.get(i);
            Item it = item(p.item);
            if (it == null) continue;
            l.items.add(new ItemStack(it, Math.max(1, Math.min(it.getMaxStackSize(), p.count))));
            l.starts.add(Math.max(1, p.start));
        }
        if (l.items.isEmpty()) return false;
        live = l;
        startedForTest++;
        RtShop.LOGGER.info("[rtshop] 서버 경매를 엽니다: {}개", l.items.size());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_start", names(idx, p)).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(Auction.link("rtshop.auction.join_live", "/rtshop auction live")));
        }
        next(server);
        return true;
    }

    static void next(MinecraftServer server) {
        Live l = live;
        if (l == null) return;
        l.idx++;
        l.price = 0;
        l.bidder = null;
        l.bidderName = "";
        l.bids = 0;
        l.log.clear();
        if (l.idx >= l.items.size()) {
            end(server);
            return;
        }
        l.endsAt = Auction.now() + AuctionConfig.get().serverLotSeconds * 1000L;
        push(server);
    }

    /** 1초마다: 시간이 다 되면 그 물건을 끝내고 다음으로. */
    static void step(MinecraftServer server) {
        Live l = live;
        if (l == null) return;
        if (Auction.now() < l.endsAt) {
            push(server);
            return;
        }
        ItemStack it = l.items.get(l.idx);
        if (l.bidder != null) {
            AuctionData d = AuctionData.get(server);
            AuctionData.Box b = new AuctionData.Box();
            b.kind = "server";
            b.stack = it.copy();
            b.price = l.price;
            b.at = Auction.now();
            d.box(l.bidder).add(b);
            d.setDirty();
            soldForTest++;
            Auction.note(server, l.bidder, "won", it, l.price, Component.translatable("rtshop.auction.server").getString(), 0, -1);
            for (UUID w : l.watchers) {
                ServerPlayer p = Auction.player(server, w);
                if (p != null) Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_sold", AuctionSpoil.name(p, it, null), l.bidderName,
                        String.format("%,d", l.price)).withStyle(ChatFormatting.GOLD)));
            }
            RtShop.LOGGER.info("[rtshop] 서버 경매 낙찰: {} x{} → {} · {} G (사라짐)", ForgeRegistries.ITEMS.getKey(it.getItem()), it.getCount(), l.bidderName, l.price);
        } else {
            unsoldForTest++;
            for (UUID w : l.watchers) {
                ServerPlayer p = Auction.player(server, w);
                if (p != null) Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_unsold", AuctionSpoil.name(p, it, null)).withStyle(ChatFormatting.GRAY)));
            }
        }
        next(server);
    }

    static void end(MinecraftServer server) {
        Live l = live;
        live = null;
        JsonObject o = new JsonObject();
        o.addProperty("on", false);
        if (l != null) {
            for (UUID w : l.watchers) {
                ServerPlayer p = Auction.player(server, w);
                if (p != null) Auction.send(p, StoryPacket.AUCTION_LIVE, o);
            }
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_end").withStyle(ChatFormatting.GRAY)));
        }
    }

    /** 다음 입찰의 최소 금액. */
    public static long min() {
        Live l = live;
        if (l == null || l.idx < 0 || l.idx >= l.items.size()) return 0;
        return AuctionConfig.get().nextBid(l.starts.get(l.idx), l.price, l.bids);
    }

    /** 서버 경매에 입찰 (amount = 부르는 값 전체). 되면 null. */
    public static Component bid(ServerPlayer p, long amount) {
        Live l = live;
        if (l == null || l.idx < 0 || l.idx >= l.items.size()) return Component.translatable("rtshop.auction.server_none");
        if (p.getUUID().equals(l.bidder)) return Component.translatable("rtshop.auction.already_top");
        long min = min();
        if (amount < min) return Component.translatable("rtshop.auction.too_low", String.format("%,d", min));
        if (Economy.wallet(p) < amount) return Component.translatable("rtshop.auction.no_money", String.format("%,d", amount));
        Economy.addWallet(p, -amount);
        com.rtshop.rank.Ranks.spent(p, amount);
        if (l.bidder != null) Auction.refund(p.getServer(), l.bidder, l.price);
        l.price = amount;
        l.bidder = p.getUUID();
        l.bidderName = p.getGameProfile().getName();
        l.bids++;
        l.log.add(0, new String[]{l.bidderName, Long.toString(amount)});
        while (l.log.size() > 6) l.log.remove(l.log.size() - 1);
        l.watchers.add(p.getUUID());
        long reset = AuctionConfig.get().serverResetSeconds * 1000L;
        if (l.endsAt - Auction.now() < reset) l.endsAt = Auction.now() + reset;
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6F, 1.5F);
        push(p.getServer());
        return null;
    }

    /** 서버 경매 화면을 연다 (보는 사람으로 더함). */
    public static void watch(ServerPlayer p) {
        Live l = live;
        if (l == null) {
            AuctionConfig c = AuctionConfig.get();
            Notice.send(p, Component.translatable("rtshop.auction.server_next", Component.translatable("rtshop.auction.day." + c.serverDay), c.serverHour,
                    String.format("%02d", c.serverMinute)).withStyle(ChatFormatting.YELLOW));
            return;
        }
        l.watchers.add(p.getUUID());
        Auction.send(p, StoryPacket.AUCTION_LIVE, state(p));
    }

    /**
     * 4.10.11 (사용자 12-19 21:02 「서버 경매 창을 중간에 닫을 수 있게 해줘.」): 보는 사람에서 뺀다 — 화면을 닫으면 클라이언트가 `/rtshop auction leave` 를 보낸다.
     * 보는 사람에게는 1초마다 상태를 보내고 클라이언트는 그것을 받으면 창을 열기 때문에, 빼지 않으면 닫아도 1초 뒤에 다시 열렸다.
     * 낸 입찰은 그대로 남고, `/rtshop auction live` (안내 줄의 [다시 보기]) 나 새 입찰로 다시 들어온다.
     */
    public static void unwatch(ServerPlayer p) {
        Live l = live;
        if (l == null || !l.watchers.remove(p.getUUID()) || p instanceof FakePlayer) return;
        Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.left_live").withStyle(ChatFormatting.WHITE))
                .append(" ").append(Auction.link("rtshop.auction.join_live_again", "/rtshop auction live")));
    }

    /** 점검용: 이 사람이 지금 서버 경매를 보고 있는가. */
    public static boolean watchingForTest(UUID id) {
        Live l = live;
        return l != null && l.watchers.contains(id);
    }

    static JsonObject state(ServerPlayer p) {
        Live l = live;
        JsonObject o = new JsonObject();
        if (l == null || l.idx < 0 || l.idx >= l.items.size()) {
            o.addProperty("on", false);
            return o;
        }
        o.addProperty("on", true);
        o.addProperty("idx", l.idx + 1);
        o.addProperty("total", l.items.size());
        o.addProperty("item", AuctionSpoil.view(p, l.items.get(l.idx), null).save(new CompoundTag()).toString());   // 4.5.2: 모르는 보스의 재료는 물음표
        o.addProperty("start", l.starts.get(l.idx));
        o.addProperty("price", l.price);
        o.addProperty("top", l.bidderName);
        o.addProperty("topMe", p.getUUID().equals(l.bidder));
        o.addProperty("left", Math.max(0, (l.endsAt - Auction.now()) / 1000.0));
        o.addProperty("lotSecs", AuctionConfig.get().serverLotSeconds);
        o.addProperty("min", min());
        o.addProperty("wallet", Economy.wallet(p));
        JsonArray next = new JsonArray();
        for (int i = l.idx + 1; i < l.items.size(); i++) next.add(AuctionSpoil.view(p, l.items.get(i), null).save(new CompoundTag()).toString());
        o.add("next", next);
        JsonArray log = new JsonArray();
        for (String[] e : l.log) {
            JsonArray x = new JsonArray();
            x.add(e[0]);
            x.add(Long.parseLong(e[1]));
            log.add(x);
        }
        o.add("log", log);
        return o;
    }

    static void push(MinecraftServer server) {
        Live l = live;
        if (l == null) return;
        l.watchers.removeIf(w -> Auction.player(server, w) == null);
        for (UUID w : l.watchers) {
            ServerPlayer p = Auction.player(server, w);
            JsonObject s = state(p);
            lastStateForTest = s.toString();
            Auction.send(p, StoryPacket.AUCTION_LIVE, s);
        }
    }

    static void onLogin(ServerPlayer p) {
        if (live == null || p instanceof FakePlayer) return;
        Notice.send(p, Auction.tag().append(Component.translatable("rtshop.auction.server_running").withStyle(ChatFormatting.WHITE))
                .append(" ").append(Auction.link("rtshop.auction.join_live", "/rtshop auction live")));
    }

    /** 점검용: 1초 흐름을 한 번 (Auction 의 틱과 같음). */
    public static void stepForTest(MinecraftServer server) {
        tick(server);
    }

    /** 점검용: 지금 물건의 시간을 끝낸 것으로. */
    public static void expireLotForTest() {
        if (live != null) live.endsAt = Auction.now() - 1;
    }

    /** 점검용: 접는다. */
    public static void stopForTest(MinecraftServer server) {
        if (live != null) {
            if (live.bidder != null) Auction.refund(server, live.bidder, live.price);
            live = null;
        }
        planned.clear();
    }

    public static int lotIndexForTest() {
        return live == null ? -1 : live.idx;
    }

    public static long endsAtForTest() {
        return live == null ? 0 : live.endsAt;
    }
}
