package com.rtshop.auction;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyData;
import com.rtshop.net.ShopNet;
import com.rtshop.net.StoryPacket;
import com.rtshop.notice.Notice;
import com.rtshop.story.StoryText;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 4.5.0 (6단계 세계 사건 · 의견 47 「경매」, 사용자 12-10 13:21 「추천대로」 — 화면 「가 · 목록형」, 수치 「나 · 보통」, docs/plan_world_1210.md):
 * <ul>
 * <li>은행원에게 말을 걸어 [경매장] (또는 /rtshop auction). 물건을 올리면 가방에서 빠져 경매장에 맡겨짐 — 시작가 · (넣고 싶으면) 즉시 구매가 (시작가의 1.2배 이상) · 기간 (1 · 6 · 24시간).</li>
 * <li>등록 수수료 시작가의 1% (적어도 50 G, 돌려주지 않음) · 팔린 값의 5% (판 사람이 냄) · 한 사람이 한꺼번에 5개.</li>
 * <li>입찰은 현재가의 5% 이상 올려야 함 (적어도 10 G). 더 높은 입찰이 오면 앞 사람의 돈은 곧바로 돌려줌. 마감 2분 안의 입찰은 2분 늘림 (많아야 10분).</li>
 * <li>낙찰품 · 유찰품 · 판 돈은 낙찰함으로 (가방이 차도 잃지 않음). 접속하지 않은 동안 생긴 일은 다음 접속 때 모아서 알림.</li>
 * <li>올릴 수 없는 것: 이야기 · 퀘스트 물건, 빌린 장비, 최초의 불꽃, Gold 수표, 안에 무언가 든 상자. Gold 로만 거래.</li>
 * <li>서버 경매 (주 1회 토요일 밤 9시, 「다 · 경매대형」): ServerAuction.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Auction {
    private Auction() {
    }

    /** 점검용: 0 보다 크면 지금 시각 (ms). */
    public static volatile long testNow;
    public static volatile int notesForTest, settledForTest;
    public static volatile String lastViewForTest = "", lastNoteForTest = "";

    public static long now() {
        return testNow > 0 ? testNow : System.currentTimeMillis();
    }

    static List<ServerPlayer> online(MinecraftServer server) {
        return new ArrayList<>(server.getPlayerList().getPlayers());
    }

    static ServerPlayer player(MinecraftServer server, UUID id) {
        if (id == null) return null;
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p : FAKES.get(id);
    }

    /** 점검용 가짜 플레이어 (세계의 플레이어 목록에 없음 — 접속한 것으로 다룬다). */
    public static final java.util.Map<UUID, ServerPlayer> FAKES = new java.util.HashMap<>();

    // ------------------------------------------------------------------ 올릴 수 있는가

    /** 올릴 수 없는 까닭 (올릴 수 있으면 null). */
    public static Component refusal(ItemStack s) {
        if (s == null || s.isEmpty()) return Component.translatable("rtshop.auction.no_item");
        if (com.rtshop.quest.LoanGear.is(s)) return Component.translatable("rtshop.auction.no_loan");
        if (com.rtshop.arrow.FirstFlame.is(s)) return Component.translatable("rtshop.auction.no_flame");
        if (s.getItem() instanceof com.rtshop.item.StoryItem || storyId(s)) return Component.translatable("rtshop.auction.no_story");
        if (s.is(com.rtshop.item.ModItems.GOLD_CHECK.get())) return Component.translatable("rtshop.auction.no_check");
        CompoundTag bet = s.getTag() == null ? null : s.getTag().getCompound("BlockEntityTag");
        if (bet != null && bet.contains("Items") && !bet.getList("Items", 10).isEmpty()) return Component.translatable("rtshop.auction.no_full_box");
        return null;
    }

    /** 이야기 · 퀘스트에 쓰는 RT Shop 물건 (수첩 · 서약서 · 연대기 · 단서 · 안내서 · 시련 지팡이 …). */
    static final java.util.Set<String> STORY = java.util.Set.of("oath_scroll", "chronicle_page", "chronicle_last_page", "scylla_clue", "frost_heart", "survey_compass",
            "codex", "guidebook", "survey_notebook", "weapon_manual", "antidote", "trial_wand_arcane", "trial_wand_fire", "trial_wand_ice", "first_land_deed", "plot_wand");

    static boolean storyId(ItemStack s) {
        net.minecraft.resources.ResourceLocation id = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && RtShop.MODID.equals(id.getNamespace()) && STORY.contains(id.getPath());
    }

    /** 목록의 갈래: weapon 무기 · armor 갑옷 · material 재료 (그 밖의 모든 것). */
    public static String category(ItemStack s) {
        if (s.getItem() instanceof ArmorItem || s.getItem() instanceof ShieldItem || s.getItem() instanceof ElytraItem) return "armor";
        if (s.getItem() instanceof SwordItem || s.getItem() instanceof AxeItem || s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem
                || s.getItem() instanceof TridentItem) return "weapon";
        try {
            if (s.getMaxStackSize() == 1 && com.rtshop.compat.EfWeapons.capability(s) != null && !(s.getItem() instanceof net.minecraft.world.item.DiggerItem)) return "weapon";
        } catch (Throwable ignored) {
        }
        return "material";
    }

    public static int count(AuctionData d, UUID seller) {
        int n = 0;
        for (AuctionData.Lot l : d.lots.values()) if (seller.equals(l.seller)) n++;
        return n;
    }

    // ------------------------------------------------------------------ 올리기 · 입찰 · 즉시 구매 · 거두기

    /** 가방 slot 칸의 물건을 올린다. 되면 null, 안 되면 까닭. */
    public static Component post(ServerPlayer p, int slot, long start, long buyout, int hours) {
        AuctionConfig c = AuctionConfig.get();
        if (!c.enabled) return Component.translatable("rtshop.auction.off");
        if (slot < 0 || slot >= p.getInventory().items.size()) return Component.translatable("rtshop.auction.no_item");
        ItemStack s = p.getInventory().items.get(slot);
        Component no = refusal(s);
        if (no != null) return no;
        AuctionData d = AuctionData.get(p.server);
        if (count(d, p.getUUID()) >= c.maxListings) return Component.translatable("rtshop.auction.too_many", c.maxListings);
        boolean okHours = false;
        for (int h : c.durations) okHours |= h == hours;
        if (!okHours) return Component.translatable("rtshop.auction.bad_hours");
        if (start < c.minStart || start > c.maxStart) return Component.translatable("rtshop.auction.bad_start", c.minStart);
        long minBuyout = (long) Math.ceil(start * c.buyoutMinMul);
        if (buyout != 0 && (buyout < minBuyout || buyout > c.maxStart * 10)) return Component.translatable("rtshop.auction.bad_buyout", String.format("%,d", minBuyout));
        long fee = c.listingFee(start);
        if (Economy.wallet(p) < fee) return Component.translatable("rtshop.auction.no_fee", String.format("%,d", fee));
        Economy.addWallet(p, -fee);
        com.rtshop.rank.Ranks.spent(p, fee);
        AuctionData.Lot l = new AuctionData.Lot();
        l.id = d.nextId++;
        l.seller = p.getUUID();
        l.sellerName = p.getGameProfile().getName();
        l.stack = s.copy();
        p.getInventory().items.set(slot, ItemStack.EMPTY);
        l.start = start;
        l.buyout = buyout;
        l.listedAt = now();
        l.ends = l.listedAt + hours * 3_600_000L;
        l.fee = fee;
        d.lots.put(l.id, l);
        d.setDirty();
        RtShop.LOGGER.info("[rtshop] 경매 올림 #{}: {} {} x{} · {} G (즉시 {}) · {}시간 · 수수료 {}", l.id, l.sellerName, net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(l.stack.getItem()),
                l.stack.getCount(), start, buyout, hours, fee);
        if (start >= c.announceFrom) {
            for (ServerPlayer o : online(p.server)) {
                if (o == p) continue;
                Notice.send(o, tag().append(Component.translatable(buyout > 0 ? "rtshop.auction.posted_buyout" : "rtshop.auction.posted", l.sellerName, AuctionSpoil.name(o, l.stack, l.seller),
                        l.stack.getCount(), String.format("%,d", start), String.format("%,d", buyout)).withStyle(ChatFormatting.WHITE)).append(" ").append(link("rtshop.auction.view", "/rtshop auction open lot " + l.id)));
            }
        }
        return null;
    }

    /** 입찰. 되면 null. 즉시 구매가 이상이면 즉시 구매로. */
    public static Component bid(ServerPlayer p, long id, long amount) {
        AuctionConfig c = AuctionConfig.get();
        AuctionData d = AuctionData.get(p.server);
        AuctionData.Lot l = d.lots.get(id);
        if (l == null || l.ends <= now()) return Component.translatable("rtshop.auction.gone");
        if (p.getUUID().equals(l.seller)) return Component.translatable("rtshop.auction.own");
        if (p.getUUID().equals(l.bidder)) return Component.translatable("rtshop.auction.already_top");
        if (l.buyout > 0 && amount >= l.buyout) return buy(p, id);
        long min = c.nextBid(l.start, l.price, l.bids);
        if (amount < min) return Component.translatable("rtshop.auction.too_low", String.format("%,d", min));
        if (Economy.wallet(p) < amount) return Component.translatable("rtshop.auction.no_money", String.format("%,d", amount));
        Economy.addWallet(p, -amount);
        UUID prev = l.bidder;
        long prevPrice = l.price;
        l.price = amount;
        l.bidder = p.getUUID();
        l.bidderName = p.getGameProfile().getName();
        l.bids++;
        long left = l.ends - now();
        boolean extended = false;
        if (c.snipeSeconds > 0 && left < c.snipeSeconds * 1000L && l.extended < c.maxExtendSeconds * 1000L) {
            long add = Math.min(c.snipeSeconds * 1000L, c.maxExtendSeconds * 1000L - l.extended);
            l.ends += add;
            l.extended += add;
            extended = true;
        }
        d.setDirty();
        if (prev != null) {
            refund(p.server, prev, prevPrice);
            note(p.server, prev, "outbid", l.stack, amount, l.bidderName, 0, l.id);
        }
        if (extended) {
            for (UUID who : new UUID[]{l.seller, prev}) {
                ServerPlayer o = player(p.server, who);
                if (o != null) Notice.send(o, tag().append(Component.translatable("rtshop.auction.extended", AuctionSpoil.name(o, l.stack, l.seller), c.snipeSeconds / 60).withStyle(ChatFormatting.YELLOW)));
            }
            Notice.send(p, tag().append(Component.translatable("rtshop.auction.extended", AuctionSpoil.name(p, l.stack, l.seller), c.snipeSeconds / 60).withStyle(ChatFormatting.YELLOW)));
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
        return null;
    }

    /** 즉시 구매. 되면 null. */
    public static Component buy(ServerPlayer p, long id) {
        AuctionData d = AuctionData.get(p.server);
        AuctionData.Lot l = d.lots.get(id);
        if (l == null || l.ends <= now()) return Component.translatable("rtshop.auction.gone");
        if (l.buyout <= 0) return Component.translatable("rtshop.auction.no_buyout");
        if (p.getUUID().equals(l.seller)) return Component.translatable("rtshop.auction.own");
        if (Economy.wallet(p) < l.buyout) return Component.translatable("rtshop.auction.no_money", String.format("%,d", l.buyout));
        Economy.addWallet(p, -l.buyout);
        UUID prev = l.bidder;
        long prevPrice = l.price;
        if (prev != null) {
            refund(p.server, prev, prevPrice);
            if (!prev.equals(p.getUUID())) note(p.server, prev, "outbid", l.stack, l.buyout, p.getGameProfile().getName(), 0, l.id);
        }
        l.price = l.buyout;
        l.bidder = p.getUUID();
        l.bidderName = p.getGameProfile().getName();
        l.bids++;
        settle(p.server, d, l);
        return null;
    }

    /** 입찰이 없는 내 물건을 거둔다 (수수료는 돌려주지 않음). 되면 null. */
    public static Component cancel(ServerPlayer p, long id) {
        AuctionData d = AuctionData.get(p.server);
        AuctionData.Lot l = d.lots.get(id);
        if (l == null || !p.getUUID().equals(l.seller)) return Component.translatable("rtshop.auction.gone");
        if (l.bids > 0) return Component.translatable("rtshop.auction.has_bids");
        d.lots.remove(id);
        AuctionData.Box b = new AuctionData.Box();
        b.kind = "cancel";
        b.stack = l.stack.copy();
        b.at = now();
        d.box(p.getUUID()).add(b);
        d.setDirty();
        claim(p, d.box(p.getUUID()).size() - 1);
        return null;
    }

    /** 낙찰함에서 받는다 (index < 0 = 모두). 가방이 차서 남은 것은 그대로 둔다. 받은 수. */
    public static int claim(ServerPlayer p, int index) {
        AuctionData d = AuctionData.get(p.server);
        List<AuctionData.Box> box = d.boxes.get(p.getUUID());
        if (box == null || box.isEmpty()) return 0;
        int got = 0;
        for (int i = box.size() - 1; i >= 0; i--) {
            if (index >= 0 && i != index) continue;
            AuctionData.Box b = box.get(i);
            if (!b.stack.isEmpty()) {
                ItemStack give = b.stack.copy();
                if (!p.getInventory().add(give)) {
                    b.stack = give;   // 가방이 참 — 남은 만큼 그대로
                    if (index >= 0) Notice.send(p, Component.translatable("rtshop.auction.bag_full").withStyle(ChatFormatting.RED));
                    continue;
                }
            }
            if (b.gold > 0) {
                Economy.addWallet(p, b.gold);
                if ("sold".equals(b.kind)) com.rtshop.rank.Ranks.earned(p, b.gold);
            }
            box.remove(i);
            got++;
        }
        d.setDirty();
        return got;
    }

    static void refund(MinecraftServer server, UUID who, long gold) {
        if (gold <= 0 || who == null) return;
        ServerPlayer o = player(server, who);
        if (o != null) Economy.addWallet(o, gold);
        else {
            EconomyData ed = EconomyData.get(server);
            ed.setBank(who, ed.bank(who) + gold);
        }
    }

    /** 마감: 입찰이 있으면 낙찰 (산 사람의 낙찰함에 물건, 판 사람의 낙찰함에 수수료 뺀 돈), 없으면 유찰 (판 사람의 낙찰함으로). */
    static void settle(MinecraftServer server, AuctionData d, AuctionData.Lot l) {
        AuctionConfig c = AuctionConfig.get();
        d.lots.remove(l.id);
        settledForTest++;
        long t = now();
        if (l.bids > 0 && l.bidder != null) {
            AuctionData.Box item = new AuctionData.Box();
            item.kind = "won";
            item.stack = l.stack.copy();
            item.price = l.price;
            item.at = t;
            d.box(l.bidder).add(item);
            long net = c.payout(l.price);
            if (l.seller != null) {
                AuctionData.Box gold = new AuctionData.Box();
                gold.kind = "sold";
                gold.gold = net;
                gold.ref = l.stack.copy();
                gold.price = l.price;
                gold.at = t;
                d.box(l.seller).add(gold);
                com.rtshop.stats.IncomeStats.add(server, l.seller, l.sellerName, "auction", net);
                note(server, l.seller, "sold", l.stack, l.price, l.bidderName, net, l.id);
            }
            note(server, l.bidder, "won", l.stack, l.price, l.sellerName, 0, l.id);
            RtShop.LOGGER.info("[rtshop] 경매 낙찰 #{}: {} → {} · {} G (판 사람 {} G)", l.id, l.sellerName, l.bidderName, l.price, net);
        } else if (l.seller != null) {
            AuctionData.Box back = new AuctionData.Box();
            back.kind = "expired";
            back.stack = l.stack.copy();
            back.at = t;
            d.box(l.seller).add(back);
            note(server, l.seller, "expired", l.stack, 0, "", 0, l.id);
        }
        d.setDirty();
    }

    // ------------------------------------------------------------------ 알림

    static MutableComponent tag() {
        return Component.literal("[").append(Component.translatable("rtshop.auction.tag")).append("] ").withStyle(ChatFormatting.GOLD);
    }

    static MutableComponent link(String key, String cmd) {
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(key))));
    }

    /** 한 사람에게 알림 (쪽지 + 채팅 한 줄). 접속하지 않았으면 모아 두었다가 다음 접속 때. kind = outbid · won · sold · expired. */
    static void note(MinecraftServer server, UUID who, String kind, ItemStack item, long price, String other, long net, long lot) {
        if (who == null) return;
        ServerPlayer p = player(server, who);
        AuctionData d = AuctionData.get(server);
        if (p == null) {
            long[] a = d.away(who);
            switch (kind) {
                case "won" -> a[0]++;
                case "sold" -> {
                    a[1]++;
                    a[2] += net;
                }
                case "outbid" -> a[3]++;
                default -> a[4]++;
            }
            d.setDirty();
            return;
        }
        notesForTest++;
        // 4.5.2: 판 사람에게 가는 알림 (팔림 · 유찰) 은 늘 진짜로, 산 사람 · 밀린 사람에게는 모르는 보스의 재료를 「???」 로
        UUID own = "sold".equals(kind) || "expired".equals(kind) ? who : null;
        Component name = AuctionSpoil.name(p, item, own);
        JsonObject o = new JsonObject();
        o.addProperty("kind", kind);
        o.addProperty("item", AuctionSpoil.view(p, item, own).save(new CompoundTag()).toString());
        o.addProperty("count", item.getCount());
        o.addProperty("price", price);
        o.addProperty("other", other);
        o.addProperty("net", net);
        o.addProperty("lot", lot);
        o.addProperty("fee", AuctionConfig.get().saleFeePct);
        send(p, StoryPacket.AUCTION_NOTE, o);
        lastNoteForTest = kind + " " + price;
        MutableComponent line = tag();
        String num = String.format("%,d", price);
        switch (kind) {
            case "outbid" -> line.append(Component.translatable("rtshop.auction.note_outbid", name, num, other).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.rebid", "/rtshop auction open lot " + lot));
            case "won" -> line.append(Component.translatable("rtshop.auction.note_won", name, num).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.box", "/rtshop auction open box"));
            case "sold" -> line.append(Component.translatable("rtshop.auction.note_sold", name, num, String.format("%,d", net)).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.box", "/rtshop auction open box"));
            default -> line.append(Component.translatable("rtshop.auction.note_expired", name).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.box", "/rtshop auction open box"));
        }
        Notice.send(p, line);
        if (!(p instanceof FakePlayer)) p.playNotifySound("won".equals(kind) || "sold".equals(kind) ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_BASS.value(),
                SoundSource.PLAYERS, 0.5F, 1.2F);
    }

    static void send(ServerPlayer p, int kind, JsonObject o) {
        String s = StoryText.json(p, o).toString();
        if (kind == StoryPacket.AUCTION) lastViewForTest = s;
        if (p instanceof FakePlayer || p.connection == null) return;
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new StoryPacket(kind, s));
    }

    // ------------------------------------------------------------------ 화면에 보내는 것

    public static JsonObject view(ServerPlayer p, String tab, long focus) {
        AuctionConfig c = AuctionConfig.get();
        AuctionData d = AuctionData.get(p.server);
        JsonObject o = new JsonObject();
        o.addProperty("tab", tab == null ? "all" : tab);
        o.addProperty("focus", focus);
        o.addProperty("wallet", Economy.wallet(p));
        o.addProperty("now", now());
        JsonObject cfg = new JsonObject();
        cfg.addProperty("feePct", c.listingFeePct);
        cfg.addProperty("minFee", c.minListingFee);
        cfg.addProperty("salePct", c.saleFeePct);
        cfg.addProperty("max", c.maxListings);
        JsonArray du = new JsonArray();
        for (int h : c.durations) du.add(h);
        cfg.add("durations", du);
        cfg.addProperty("buyoutMul", c.buyoutMinMul);
        cfg.addProperty("raisePct", c.raisePct);
        cfg.addProperty("minRaise", c.minRaise);
        cfg.addProperty("snipe", c.snipeSeconds);
        cfg.addProperty("minStart", c.minStart);
        o.add("cfg", cfg);
        List<AuctionData.Lot> lots = new ArrayList<>(d.lots.values());
        lots.sort(Comparator.comparingLong(l -> l.ends));
        JsonArray la = new JsonArray();
        int mine = 0;
        for (AuctionData.Lot l : lots) {
            JsonObject x = new JsonObject();
            x.addProperty("id", l.id);
            x.addProperty("item", AuctionSpoil.view(p, l.stack, l.seller).save(new CompoundTag()).toString());   // 4.5.2: 모르는 보스의 재료는 물음표
            x.addProperty("seller", l.sellerName);
            x.addProperty("mine", p.getUUID().equals(l.seller));
            x.addProperty("top", p.getUUID().equals(l.bidder));
            x.addProperty("start", l.start);
            x.addProperty("buyout", l.buyout);
            x.addProperty("price", l.price);
            x.addProperty("bids", l.bids);
            x.addProperty("bidder", l.bidderName);
            x.addProperty("ends", l.ends);
            x.addProperty("next", c.nextBid(l.start, l.price, l.bids));
            x.addProperty("cat", category(l.stack));
            la.add(x);
            if (p.getUUID().equals(l.seller)) mine++;
        }
        o.add("lots", la);
        o.addProperty("mineCount", mine);
        JsonArray ba = new JsonArray();
        List<AuctionData.Box> box = d.boxes.get(p.getUUID());
        if (box != null) {
            for (int i = 0; i < box.size(); i++) {
                AuctionData.Box b = box.get(i);
                JsonObject x = new JsonObject();
                x.addProperty("i", i);
                x.addProperty("kind", b.kind);
                UUID own = "won".equals(b.kind) || "server".equals(b.kind) ? null : p.getUUID();   // 유찰 · 거둠 · 팔림 = 내 물건이었으니 진짜로
                if (!b.stack.isEmpty()) x.addProperty("item", AuctionSpoil.view(p, b.stack, own).save(new CompoundTag()).toString());
                if (!b.ref.isEmpty()) x.addProperty("ref", AuctionSpoil.view(p, b.ref, own).save(new CompoundTag()).toString());
                x.addProperty("gold", b.gold);
                x.addProperty("price", b.price);
                x.addProperty("at", b.at);
                ba.add(x);
            }
        }
        o.add("box", ba);
        return o;
    }

    public static void open(ServerPlayer p, String tab, long focus) {
        if (!AuctionConfig.get().enabled) {
            Notice.send(p, Component.translatable("rtshop.auction.off").withStyle(ChatFormatting.RED));
            return;
        }
        send(p, StoryPacket.AUCTION, view(p, tab, focus));
    }

    private static void after(ServerPlayer p, Component no, String tab, long focus) {
        if (no != null) Notice.send(p, no.copy().withStyle(ChatFormatting.RED));
        open(p, tab, focus);
    }

    // ------------------------------------------------------------------ 시간 · 접속

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Auction.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer() == null || event.getServer().getTickCount() % 20 != 7) return;
        expire(event.getServer());
        ServerAuction.tick(event.getServer());
    }

    /** 마감 시각이 지난 것을 모두 끝낸다 (서버가 꺼져 있던 동안 지난 것도). 끝낸 수. */
    public static int expire(MinecraftServer server) {
        AuctionData d = AuctionData.get(server);
        long t = now();
        int n = 0;
        for (AuctionData.Lot l : new ArrayList<>(d.lots.values())) {
            if (l.ends <= t) {
                settle(server, d, l);
                n++;
            }
        }
        return n;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Auction.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        AuctionData d = AuctionData.get(p.server);
        long[] a = d.away.remove(p.getUUID());
        if (a != null && (a[0] + a[1] + a[3] + a[4]) > 0) {
            d.setDirty();
            Notice.send(p, tag().append(Component.translatable("rtshop.auction.away", a[0], a[1], String.format("%,d", a[2]), a[3], a[4]).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.box", "/rtshop auction open box")));
        }
        List<AuctionData.Box> box = d.boxes.get(p.getUUID());
        if ((a == null || a[0] + a[1] + a[4] == 0) && box != null && !box.isEmpty()) {
            Notice.send(p, tag().append(Component.translatable("rtshop.auction.box_waiting", box.size()).withStyle(ChatFormatting.WHITE))
                    .append(" ").append(link("rtshop.auction.box", "/rtshop auction open box")));
        }
        ServerAuction.onLogin(p);
    }

    // ------------------------------------------------------------------ 명령

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Auction.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("auction")
                .executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), "all", 0);
                    return 1;
                })
                .then(Commands.literal("open").executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), "all", 0);
                    return 1;
                }).then(Commands.literal("lot").then(Commands.argument("id", LongArgumentType.longArg(0)).executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), "all", LongArgumentType.getLong(ctx, "id"));
                    return 1;
                }))).then(Commands.argument("tab", StringArgumentType.word()).executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "tab"), 0);
                    return 1;
                })))
                .then(Commands.literal("post").then(Commands.argument("slot", IntegerArgumentType.integer(0, 35)).then(Commands.argument("start", LongArgumentType.longArg(1))
                        .then(Commands.argument("buyout", LongArgumentType.longArg(0)).then(Commands.argument("hours", IntegerArgumentType.integer(1, 168)).executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            Component no = post(p, IntegerArgumentType.getInteger(ctx, "slot"), LongArgumentType.getLong(ctx, "start"), LongArgumentType.getLong(ctx, "buyout"),
                                    IntegerArgumentType.getInteger(ctx, "hours"));
                            if (no == null) Notice.send(p, tag().append(Component.translatable("rtshop.auction.posted_me").withStyle(ChatFormatting.GREEN)));
                            after(p, no, "mine", 0);
                            return no == null ? 1 : 0;
                        }))))))
                .then(Commands.literal("bid").then(Commands.argument("id", LongArgumentType.longArg(0)).then(Commands.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    long id = LongArgumentType.getLong(ctx, "id");
                    Component no = bid(p, id, LongArgumentType.getLong(ctx, "amount"));
                    if (no == null) Notice.send(p, tag().append(Component.translatable("rtshop.auction.bid_ok").withStyle(ChatFormatting.GREEN)));
                    after(p, no, "all", id);
                    return no == null ? 1 : 0;
                }))))
                .then(Commands.literal("buy").then(Commands.argument("id", LongArgumentType.longArg(0)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    long id = LongArgumentType.getLong(ctx, "id");
                    Component no = buy(p, id);
                    after(p, no, no == null ? "box" : "all", id);
                    return no == null ? 1 : 0;
                })))
                .then(Commands.literal("cancel").then(Commands.argument("id", LongArgumentType.longArg(0)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    Component no = cancel(p, LongArgumentType.getLong(ctx, "id"));
                    after(p, no, "mine", 0);
                    return no == null ? 1 : 0;
                })))
                .then(Commands.literal("claim").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    claim(p, -1);
                    open(p, "box", 0);
                    return 1;
                }).then(Commands.argument("index", IntegerArgumentType.integer(0)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    claim(p, IntegerArgumentType.getInteger(ctx, "index"));
                    open(p, "box", 0);
                    return 1;
                })))
                .then(Commands.literal("live").executes(ctx -> {
                    ServerAuction.watch(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("leave").executes(ctx -> {   // 4.10.11: 서버 경매 창을 닫았다 (더는 상태를 보내지 않는다)
                    ServerAuction.unwatch(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("livebid").then(Commands.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    Component no = ServerAuction.bid(p, LongArgumentType.getLong(ctx, "amount"));
                    if (no != null) Notice.send(p, no.copy().withStyle(ChatFormatting.RED));
                    return no == null ? 1 : 0;
                })))
                .then(Commands.literal("server").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    boolean ok = ServerAuction.startNow(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.literal(ok ? "서버 경매를 열었습니다" : "서버 경매를 열지 못했습니다 (이미 열렸거나 내놓을 것이 없음)"), true);
                    return ok ? 1 : 0;
                }))));
    }
}
