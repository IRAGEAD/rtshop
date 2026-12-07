package com.rtshop.magic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 3.96.0 (FB-1 메모 14, 사용자 12-07 "지정한 사람만 인챈트 2칸은 우리 서버에서 특정 기간마다 건축 콘테스트를 열어 평가한 후 1위에게만 줄 것이기 때문에 문제 없을 것 같아"):
 * OP 가 지정한 사람은 룬 제단의 인챈트 재설정에서 인챈트가 <b>두 칸</b>이 된다 — 칸마다 고정(1 · 2 키)할 수 있고, 고정하지 않은 칸만 다시 뽑힌다.
 * 같은 인챈트 · 함께 붙을 수 없는 인챈트는 두 칸에 나오지 않는다. 주문서는 한 번에 지금처럼 (rerollCost).
 * <ul>
 * <li>/rtshop enchant2 add &lt;플레이어&gt; [일수] — 일수를 적지 않으면 거둘 때까지</li>
 * <li>/rtshop enchant2 remove &lt;플레이어&gt; · /rtshop enchant2 list</li>
 * </ul>
 * 기간이 끝나거나 거두어도 이미 붙은 인챈트는 그대로 남고, 다음 재설정부터 한 칸이다. 저장: config/rtshop/enchant2.json.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Enchant2 {
    private Enchant2() {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static final class Entry {
        public String name = "";
        /** 끝나는 때 (밀리초, 0 = 거둘 때까지). */
        public long until;
        public long since;
    }

    public static final class Data {
        public String _help = "인챈트 두 칸 (3.96.0): OP 가 지정한 사람. /rtshop enchant2 add <플레이어> [일수] · remove · list. until 0 = 거둘 때까지.";
        public Map<String, Entry> players = new LinkedHashMap<>();
    }

    private static Data data;

    public static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("enchant2.json");
    }

    static synchronized Data data() {
        if (data == null) {
            Data d = null;
            try {
                if (Files.exists(file())) d = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
            } catch (Exception e) {
                RtShop.LOGGER.warn("[rtshop] enchant2.json 을 읽지 못했습니다: {}", e.toString());
            }
            if (d == null) d = new Data();
            if (d.players == null) d.players = new LinkedHashMap<>();
            data = d;
        }
        return data;
    }

    static synchronized void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(data()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] enchant2.json 을 쓰지 못했습니다: {}", e.toString());
        }
    }

    public static synchronized void reload() {
        data = null;
    }

    /** 이 사람이 지금 인챈트 두 칸을 쓰는가. */
    public static boolean has(ServerPlayer p) {
        if (p == null) return false;
        Entry e = data().players.get(p.getUUID().toString());
        return e != null && (e.until <= 0 || System.currentTimeMillis() < e.until);
    }

    /** 지정한다 (days ≤ 0 = 거둘 때까지). */
    public static void grant(UUID id, String name, int days) {
        Entry e = new Entry();
        e.name = name == null ? "" : name;
        e.since = System.currentTimeMillis();
        e.until = days > 0 ? e.since + days * 86_400_000L : 0;
        data().players.put(id.toString(), e);
        save();
    }

    public static boolean revoke(UUID id) {
        boolean had = data().players.remove(id.toString()) != null;
        if (had) save();
        return had;
    }

    private static String when(long ms) {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(ms));
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Enchant2.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("enchant2").requires(s -> s.hasPermission(2))
                .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> add(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), 0))
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 3650))
                                .executes(ctx -> add(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), IntegerArgumentType.getInteger(ctx, "days"))))))
                .then(Commands.literal("remove").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                    boolean had = revoke(t.getUUID());
                    ctx.getSource().sendSuccess(() -> Component.translatable(had ? "rtshop.enchant2.removed" : "rtshop.enchant2.not_listed", t.getDisplayName()), true);
                    if (had) com.rtshop.notice.Notice.send(t, Component.translatable("rtshop.enchant2.revoked_you").withStyle(ChatFormatting.GRAY));
                    return had ? 1 : 0;
                })))
                .then(Commands.literal("list").executes(ctx -> {
                    Map<String, Entry> ps = data().players;
                    if (ps.isEmpty()) {
                        ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.enchant2.none"), false);
                        return 0;
                    }
                    long now = System.currentTimeMillis();
                    for (Entry e : ps.values()) {
                        Component line = e.until <= 0 ? Component.translatable("rtshop.enchant2.row_forever", e.name)
                                : now < e.until ? Component.translatable("rtshop.enchant2.row_until", e.name, when(e.until))
                                : Component.translatable("rtshop.enchant2.row_over", e.name, when(e.until));
                        ctx.getSource().sendSuccess(() -> line, false);
                    }
                    return ps.size();
                }))));
    }

    private static int add(net.minecraft.commands.CommandSourceStack src, ServerPlayer t, int days) {
        grant(t.getUUID(), t.getGameProfile().getName(), days);
        src.sendSuccess(() -> days > 0 ? Component.translatable("rtshop.enchant2.added_days", t.getDisplayName(), days)
                : Component.translatable("rtshop.enchant2.added", t.getDisplayName()), true);
        com.rtshop.notice.Notice.send(t, (days > 0 ? Component.translatable("rtshop.enchant2.granted_days", days)
                : Component.translatable("rtshop.enchant2.granted")).withStyle(ChatFormatting.LIGHT_PURPLE));
        RtShop.LOGGER.info("[rtshop] 인챈트 두 칸: {} ({})", t.getGameProfile().getName(), days > 0 ? days + "일" : "거둘 때까지");
        return 1;
    }
}
