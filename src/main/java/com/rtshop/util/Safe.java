package com.rtshop.util;

import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 3.94.6 (SG-1, 사용자 12-02 14:04 "모드팩의 그 어느 부분에서도 오류가 나오지 않도록"): RT Shop 의 안전망.
 *
 * Forge 는 이벤트 처리기에서 난 예외를 그대로 다시 던진다 — 틱 처리기라면 서버가 꺼지고, 접속 처리기라면 그 사람이 들어오지 못한다.
 * 패킷 처리(enqueueWork)는 거꾸로 예외를 아무 말 없이 삼켜서, 단추를 눌러도 아무 일이 없는데 까닭을 알 길이 없다.
 * 그래서 RT Shop 의 모든 Forge 이벤트 처리기와 패킷 처리를 이 클래스로 감쌌다 (tools/add_safe.py 가 감싼다):
 * 예외가 나면 ① 게임은 계속되고 ② 서버 로그와 logs/rtshop-errors.log 에 어디서 무엇이 났는지 적고 ③ 접속 중인 운영자에게 노란 글로 알린다.
 * 같은 자리의 오류는 처음 한 번만 통째로 적고, 그 뒤로는 1분에 한 줄만 적는다 (틱마다 나는 오류가 로그를 메우지 않게).
 * 자체 점검은 끝에서 {@link #total()} 이 0 인지 본다 — 안전망이 오류를 숨기지 않게.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Safe {
    private Safe() {
    }

    private static final ConcurrentHashMap<String, AtomicInteger> COUNTS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Long> LAST = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String> FIRST = new ConcurrentHashMap<>();
    private static final AtomicInteger TOTAL = new AtomicInteger();
    private static final long MAX_FILE = 2_000_000L;
    private static final Object FILE_LOCK = new Object();
    public static final String FILE = "logs/rtshop-errors.log";

    /** 감싼 처리기 안에서 난 예외를 적는다. 다시 던지지 않는다 (메모리 부족 같은 JVM 오류만 그대로 던진다). */
    public static void report(String site, Throwable t) {
        if (t instanceof VirtualMachineError && !(t instanceof StackOverflowError)) {
            throw (VirtualMachineError) t;
        }
        try {
            int n = COUNTS.computeIfAbsent(site, k -> new AtomicInteger()).incrementAndGet();
            TOTAL.incrementAndGet();
            long now = System.currentTimeMillis();
            if (n == 1) {
                FIRST.put(site, String.valueOf(t));
                LAST.put(site, now);
                RtShop.LOGGER.error("[rtshop] 오류를 막았습니다 ({}) — 게임은 계속됩니다. {} 에도 적었습니다", site, FILE, t);
                write(site, t, n, true);
                tellOps(site, String.valueOf(t));
            } else {
                Long last = LAST.get(site);
                if (last == null || now - last >= 60_000L) {
                    LAST.put(site, now);
                    RtShop.LOGGER.error("[rtshop] 같은 오류가 이어집니다 ({}): {}번째 — {}", site, n, String.valueOf(t));
                    write(site, t, n, false);
                }
            }
        } catch (Throwable ignored) {
            // 안전망이 스스로 넘어져서는 안 된다
        }
    }

    /** 패킷 처리처럼 나중에 도는 일을 감싼다. */
    public static Runnable task(String site, Runnable r) {
        return () -> {
            try {
                r.run();
            } catch (Throwable t) {
                report(site, t);
            }
        };
    }

    /** 서버(또는 클라이언트)가 켜진 뒤 막은 오류의 수. */
    public static int total() {
        return TOTAL.get();
    }

    /** 자리마다 몇 번. */
    public static Map<String, Integer> counts() {
        Map<String, Integer> out = new TreeMap<>();
        for (Map.Entry<String, AtomicInteger> e : COUNTS.entrySet()) out.put(e.getKey(), e.getValue().get());
        return out;
    }

    /** 자리마다 한 줄: "자리 ×수 — 처음 난 예외". */
    public static List<String> lines() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts().entrySet()) {
            out.add(e.getKey() + " ×" + e.getValue() + " — " + cut(FIRST.getOrDefault(e.getKey(), "?"), 160));
        }
        return out;
    }

    /** 점검용: 기록을 비운다. */
    public static void clearForTest() {
        COUNTS.clear();
        LAST.clear();
        FIRST.clear();
        TOTAL.set(0);
    }

    private static String cut(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n) + "…";
    }

    private static void write(String site, Throwable t, int n, boolean full) {
        synchronized (FILE_LOCK) {
            try {
                Path f = FMLPaths.GAMEDIR.get().resolve(FILE);
                if (Files.exists(f) && Files.size(f) > MAX_FILE) return;
                Files.createDirectories(f.getParent());
                StringBuilder sb = new StringBuilder();
                sb.append('[').append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("] RT Shop ")
                        .append(RtShop.class.getPackage().getImplementationVersion() == null ? "" : RtShop.class.getPackage().getImplementationVersion())
                        .append(" | ").append(site).append(" | ").append(n).append("번째 | ").append(t).append('\n');
                if (full) {
                    StringWriter sw = new StringWriter();
                    t.printStackTrace(new PrintWriter(sw));
                    String[] ls = sw.toString().split("\n");
                    for (int i = 0; i < ls.length && i < 60; i++) sb.append("    ").append(ls[i].replace("\r", "")).append('\n');
                }
                Files.writeString(f, sb.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void tellOps(String site, String what) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> {
            try {
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (!p.hasPermissions(2)) continue;
                    p.sendSystemMessage(Component.literal("[RT Shop] ⚠ " + pick(p,
                            "오류를 막았습니다 (" + site + ": " + cut(what, 120) + "). 게임은 계속됩니다 — " + FILE + " 파일을 보내 주세요.",
                            "An error was caught (" + site + ": " + cut(what, 120) + "). The game goes on — please send the file " + FILE + "."))
                            .withStyle(ChatFormatting.YELLOW));
                }
            } catch (Throwable ignored) {
            }
        });
    }

    private static String pick(ServerPlayer p, String ko, String en) {
        try {
            return com.rtshop.story.StoryText.pick(p, ko, en);
        } catch (Throwable t) {
            return ko;
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p) || !p.hasPermissions(2) || TOTAL.get() == 0) return;
            p.sendSystemMessage(Component.literal("[RT Shop] ⚠ " + pick(p,
                    "서버가 켜진 뒤 RT Shop 이 막은 오류가 " + TOTAL.get() + "건(" + COUNTS.size() + "곳) 있습니다. /rtshop errors 로 보고, " + FILE + " 파일을 보내 주세요.",
                    "RT Shop has caught " + TOTAL.get() + " errors (" + COUNTS.size() + " places) since the server started. See /rtshop errors and please send the file " + FILE + "."))
                    .withStyle(ChatFormatting.YELLOW));
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("errors").requires(s -> s.hasPermission(2)).executes(ctx -> {
                List<String> ls = lines();
                int shown = 0;
                try {
                    com.rtshop.rules.DataGuard.recheckConfigs();
                    boolean en = !com.rtshop.story.StoryText.pick(ctx.getSource(), "k", "e").equals("k");
                    for (String[] w : com.rtshop.rules.DataGuard.notes()) {
                        String l = w[en ? 1 : 0];
                        ctx.getSource().sendSuccess(() -> Component.literal("[RT Shop] ⚠ " + l).withStyle(ChatFormatting.YELLOW), false);
                        shown++;
                    }
                } catch (Throwable ignored) {
                }
                if (ls.isEmpty() && shown > 0) return shown;
                if (ls.isEmpty()) {
                    ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                            "서버가 켜진 뒤 RT Shop 이 막은 오류가 없습니다.", "RT Shop has caught no errors since the server started.")), false);
                    return 0;
                }
                ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                        "RT Shop 이 막은 오류 " + total() + "건 (자세한 것은 " + FILE + "):", "Errors RT Shop caught: " + total() + " (details in " + FILE + "):"))
                        .withStyle(ChatFormatting.YELLOW), false);
                for (int i = 0; i < ls.size() && i < 20; i++) {
                    String l = ls.get(i);
                    ctx.getSource().sendSuccess(() -> Component.literal(" · " + l), false);
                }
                return ls.size();
            })));
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] /rtshop errors 명령어를 넣지 못했습니다: {}", t.toString());
        }
    }
}
