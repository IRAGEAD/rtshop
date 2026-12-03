package com.rtshop.stats;

import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 3.94.7 (DC-6, 사용자 12-03 02:12 "서버에서 대부분이 자주 튕기는 현상이 계속해서 발생하는데, 이 원인도 알아봐줘"): 접속 기록과 서버 멈춤 기록.
 * <ul>
 * <li>나감 기록: 누가 언제 어떤 까닭(서버가 본 끊김 문구)으로 나갔는지, 그때의 핑 · 직전 1분의 가장 긴 틱 · 접속한 사람 수 · 메모리.
 *     logs/rtshop-disconnects.log 에 한 줄씩 적고 /rtshop netlog 가 까닭별로 묶어 보여 준다.</li>
 * <li>멈춤 기록: 서버 스레드가 2초 넘게 다음 틱으로 넘어가지 못하면(틱 안이든, 틱 사이의 일이든) 지켜보는 스레드가 0.25초마다 서버 스레드의 콜 스택을 찍어 두고,
 *     풀려나면 얼마나 멈췄는지와 가장 많이 보인 모드 · 메서드, 첫 스택을 logs/rtshop-lag.log 에 적는다. 30초를 넘으면 모두가 "시간 초과"로 끊긴다.</li>
 * </ul>
 * 전용 서버에서만 지켜본다 (싱글플레이는 일시 정지하면 틱이 멈추므로).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class NetWatch {
    private NetWatch() {
    }

    public static final String LAG_FILE = "logs/rtshop-lag.log";
    public static final String DISC_FILE = "logs/rtshop-disconnects.log";
    /** 이만큼(ms) 넘게 멈추면 멈춤으로 적는다. -Drtshop.lagMs 로 바꾼다. */
    public static final long SPIKE_MS = Long.getLong("rtshop.lagMs", 2000L);
    private static final long MAX_FILE = 2_000_000L;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 지켜볼지 (전용 서버 · 시험에서 켬). */
    private static volatile boolean active;
    private static volatile Thread serverThread;
    private static volatile MinecraftServer serverRef;
    /** 마지막 틱 시작 또는 끝 (System.nanoTime). 0 = 아직. */
    private static volatile long lastBeat;
    private static volatile int beatNo;
    private static volatile Thread watcher;
    private static final List<StackTraceElement[]> SAMPLES = new CopyOnWriteArrayList<>();
    private static volatile int sampledBeat = -1;
    /** 최근 1분(1200틱)의 틱 길이 (ms). */
    private static final double[] RECENT = new double[1200];
    private static int recentAt;
    private static final Map<UUID, Long> LOGIN = new ConcurrentHashMap<>();
    private static final Object FILE_LOCK = new Object();

    public record Spike(long at, long ms, int players, String mod, String where, List<String> stack) {
    }

    public record Gone(long at, String name, String reason, int ping, double maxTickMs, int players, long minutes, long usedMb, long maxMb) {
    }

    private static final ArrayDeque<Spike> SPIKES = new ArrayDeque<>();
    private static final ArrayDeque<Gone> GONE = new ArrayDeque<>();

    // ------------------------------------------------------------------ 틱 박자

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        try {
            MinecraftServer s = event.getServer();
            serverRef = s;
            active = s.isDedicatedServer() || Boolean.getBoolean("rtshop.selftest");
            lastBeat = 0;
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("NetWatch.onStarted", t);
        }
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        try {
            onStopping$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onStopping", rtshop$t);
        }
    }

    private static void onStopping$safe(ServerStoppingEvent event) {
        active = false;
        lastBeat = 0;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        try {
            if (!active) return;
            beat(event.phase == TickEvent.Phase.END);
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("NetWatch.onServerTick", t);
        }
    }

    /** 틱의 시작(end false) 또는 끝(end true): 앞 박자에서 너무 오래 걸렸으면 멈춤으로 적는다. */
    static void beat(boolean end) {
        long now = System.nanoTime();
        long last = lastBeat;
        if (!end) serverThread = Thread.currentThread();
        if (last > 0) {
            long gap = now - last;
            if (end) {
                RECENT[recentAt] = gap / 1_000_000.0;
                recentAt = (recentAt + 1) % RECENT.length;
            }
            if (gap >= SPIKE_MS * 1_000_000L) spike(gap / 1_000_000L, end);
        }
        lastBeat = System.nanoTime();
        beatNo++;
        ensureWatcher();
    }

    /** 점검용: 지금 서버 스레드에서 박자를 하나 친다 (멈춘 뒤 바로 기록을 보려고). */
    public static void beatForTest() {
        serverThread = Thread.currentThread();
        beat(false);
    }

    private static synchronized void ensureWatcher() {
        if (watcher != null && watcher.isAlive()) return;
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(250);
                    if (!active) continue;
                    long last = lastBeat;
                    Thread st = serverThread;
                    if (last <= 0 || st == null) continue;
                    if (System.nanoTime() - last >= SPIKE_MS * 1_000_000L) {
                        int b = beatNo;
                        if (sampledBeat != b) {
                            SAMPLES.clear();
                            sampledBeat = b;
                        }
                        if (SAMPLES.size() < 240) SAMPLES.add(st.getStackTrace());
                    }
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable ignored) {
                }
            }
        }, "rtshop-netwatch");
        t.setDaemon(true);
        t.start();
        watcher = t;
    }

    /** 멈춤이 풀렸다: 찍어 둔 스택으로 까닭을 적는다. inTick = 틱 안에서 멈췄다 (아니면 틱과 틱 사이의 일). */
    private static void spike(long ms, boolean inTick) {
        List<StackTraceElement[]> got = new ArrayList<>(SAMPLES);
        SAMPLES.clear();
        Map<String, Integer> mods = new HashMap<>(), where = new HashMap<>();
        for (StackTraceElement[] st : got) {
            String mod = null, at = null;
            for (StackTraceElement e : st) {
                String m = PerfCheck.modOf(e);
                if (m == null || m.startsWith("rtshop") && e.getClassName().startsWith("com.rtshop.stats.NetWatch")) continue;
                mod = m;
                at = e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1) + "." + e.getMethodName();
                break;
            }
            mods.merge(mod == null ? "minecraft" : mod, 1, Integer::sum);
            if (at == null && st.length > 0) {
                StackTraceElement top = st[0];
                at = top.getClassName().substring(top.getClassName().lastIndexOf('.') + 1) + "." + top.getMethodName();
            }
            if (at != null) where.merge(at, 1, Integer::sum);
        }
        String mod = top(mods), at = top(where);
        List<String> stack = new ArrayList<>();
        if (!got.isEmpty()) {
            StackTraceElement[] first = got.get(Math.min(got.size() - 1, got.size() / 2));
            for (int i = 0; i < first.length && i < 30; i++) stack.add(first[i].toString());
        }
        int players = 0;
        try {
            players = serverRef == null ? 0 : serverRef.getPlayerList().getPlayerCount();
        } catch (Throwable ignored) {
        }
        Spike s = new Spike(System.currentTimeMillis(), ms, players, mod == null ? "?" : mod, at == null ? "?" : at, stack);
        synchronized (SPIKES) {
            SPIKES.addLast(s);
            while (SPIKES.size() > 50) SPIKES.removeFirst();
        }
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(LocalDateTime.now().format(TIME)).append("] 서버가 ").append(String.format(java.util.Locale.ROOT, "%.1f", ms / 1000.0)).append("초 멈춤 (")
                .append(inTick ? "틱 안" : "틱 사이의 일").append(", 접속 ").append(players).append("명, 스택 ").append(got.size()).append("장) — 가장 많이 보인 모드: ")
                .append(s.mod()).append(" · 곳: ").append(s.where());
        if (!mods.isEmpty()) sb.append(" · 모드별 ").append(sorted(mods));
        sb.append('\n');
        for (String line : stack) sb.append("    ").append(line).append('\n');
        write(LAG_FILE, sb.toString());
        RtShop.LOGGER.warn("[rtshop] 서버가 {}초 멈췄습니다 — 가장 많이 보인 모드: {} ({}). {} 에 적었습니다", String.format(java.util.Locale.ROOT, "%.1f", ms / 1000.0), s.mod(), s.where(), LAG_FILE);
    }

    private static String top(Map<String, Integer> m) {
        String best = null;
        int n = -1;
        for (Map.Entry<String, Integer> e : m.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    private static String sorted(Map<String, Integer> m) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size() && i < 5; i++) sb.append(i == 0 ? "" : ", ").append(l.get(i).getKey()).append(' ').append(l.get(i).getValue());
        return sb.toString();
    }

    /** 직전 1분의 가장 긴 틱 (ms). */
    public static double maxTickMs() {
        double m = 0;
        for (double v : RECENT) m = Math.max(m, v);
        return m;
    }

    // ------------------------------------------------------------------ 들어옴 · 나감

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            if (event.getEntity() instanceof ServerPlayer sp) LOGIN.put(sp.getUUID(), System.currentTimeMillis());
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("NetWatch.onLogin", t);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(PlayerEvent.PlayerLoggedOutEvent event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer sp) || sp instanceof net.minecraftforge.common.util.FakePlayer) return;
            String reason = null;
            try {
                if (sp.connection != null && sp.connection.connection != null) {
                    Component r = sp.connection.connection.getDisconnectedReason();
                    if (r != null) reason = r.getString();
                }
            } catch (Throwable ignored) {
            }
            Long in = LOGIN.remove(sp.getUUID());
            int players = 0;
            try {
                players = sp.server.getPlayerList().getPlayerCount();
            } catch (Throwable ignored) {
            }
            note(sp.getGameProfile().getName(), reason, sp.latency, players, in == null ? -1 : (System.currentTimeMillis() - in) / 60000L);
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("NetWatch.onLogout", t);
        }
    }

    /** 나감 한 번을 적는다 (점검에서도 부른다). */
    public static Gone note(String name, String reason, int ping, int players, long minutes) {
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024), max = rt.maxMemory() / (1024 * 1024);
        Gone g = new Gone(System.currentTimeMillis(), name, reason == null || reason.isBlank() ? "?" : reason, ping, maxTickMs(), players, minutes, used, max);
        synchronized (GONE) {
            GONE.addLast(g);
            while (GONE.size() > 200) GONE.removeFirst();
        }
        Spike near = lastSpikeWithin(60_000L);
        write(DISC_FILE, String.format(java.util.Locale.ROOT, "[%s] %s 나감 — 까닭: %s [%s] · 핑 %dms · 직전 1분 가장 긴 틱 %.0fms%s · 남은 사람 %d · 접속 %s · 메모리 %d/%dMB%n",
                LocalDateTime.now().format(TIME), name, g.reason(), kind(g.reason()), ping, g.maxTickMs(),
                near == null ? "" : String.format(java.util.Locale.ROOT, " · %d초 전 서버 %.1f초 멈춤(%s)", (System.currentTimeMillis() - near.at()) / 1000, near.ms() / 1000.0, near.mod()),
                players, minutes < 0 ? "?" : minutes + "분", used, max));
        return g;
    }

    private static Spike lastSpikeWithin(long ms) {
        synchronized (SPIKES) {
            Spike s = SPIKES.peekLast();
            return s != null && System.currentTimeMillis() - s.at() <= ms ? s : null;
        }
    }

    /** 끊김 문구 → 짧은 갈래 이름. */
    public static String kind(String reason) {
        String r = reason == null ? "" : reason.toLowerCase(java.util.Locale.ROOT);
        if (r.contains("timed out") || r.contains("timeout") || r.contains("readtimeout")) return "시간 초과";
        if (r.contains("spam")) return "도배로 추방";
        if (r.contains("out_of_order_chat") || r.contains("out-of-order") || r.contains("chat_validation") || r.contains("chat validation")) return "채팅 검증";
        if (r.contains("decoder") || r.contains("encoder") || r.contains("badly compressed") || r.contains("payload may not be larger") || r.contains("packet")) return "패킷 오류";
        if (r.contains("internal exception") || r.contains("exception")) return "연결 오류";
        if (r.contains("connection reset") || r.contains("forcibly closed") || r.contains("broken pipe") || r.contains("end of stream")) return "연결 끊김";
        if (r.equals("disconnected") || r.contains("quitting")) return "직접 나감";
        if (r.contains("kicked") || r.contains("kick")) return "추방";
        if (r.contains("server closed") || r.contains("shutting down")) return "서버 꺼짐";
        return "그 밖";
    }

    // ------------------------------------------------------------------ /rtshop netlog

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("NetWatch.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        try {
            event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("netlog").requires(s -> s.hasPermission(2)).executes(ctx -> {
                for (String line : summary(ctx.getSource())) {
                    ctx.getSource().sendSuccess(() -> Component.literal(line).withStyle(ChatFormatting.GRAY), false);
                }
                return 1;
            })));
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("NetWatch.onCommands", t);
        }
    }

    /** /rtshop netlog 의 줄들. */
    public static List<String> summary(CommandSourceStack src) {
        boolean en = false;
        try {
            en = !com.rtshop.story.StoryText.pick(src, "k", "e").equals("k");
        } catch (Throwable ignored) {
        }
        List<Gone> gone;
        List<Spike> spikes;
        synchronized (GONE) {
            gone = new ArrayList<>(GONE);
        }
        synchronized (SPIKES) {
            spikes = new ArrayList<>(SPIKES);
        }
        List<String> out = new ArrayList<>();
        Map<String, Integer> kinds = new LinkedHashMap<>();
        for (Gone g : gone) kinds.merge(kind(g.reason()), 1, Integer::sum);
        out.add((en ? "[RT Shop] Connections since start: " : "[RT Shop] 서버가 켜진 뒤 나감 ") + gone.size() + (en ? " left" : "번") + (kinds.isEmpty() ? "" : " — " + kinds)
                + (en ? ", server stalls (≥" : ", 서버 멈춤(") + SPIKE_MS / 1000.0 + (en ? " s): " : "초 넘게) ") + spikes.size() + (en ? "" : "번")
                + (en ? ", longest tick in the last minute " : ", 직전 1분 가장 긴 틱 ") + Math.round(maxTickMs()) + "ms" + (active ? "" : en ? " (stall watch off: not a dedicated server)" : " (멈춤 기록 꺼짐: 전용 서버가 아님)"));
        DateTimeFormatter hm = DateTimeFormatter.ofPattern("HH:mm:ss");
        for (int i = Math.max(0, gone.size() - 8); i < gone.size(); i++) {
            Gone g = gone.get(i);
            out.add(" · " + java.time.Instant.ofEpochMilli(g.at()).atZone(java.time.ZoneId.systemDefault()).format(hm) + " " + g.name() + " — " + kind(g.reason()) + " (" + cut(g.reason(), 70) + ")"
                    + (en ? " ping " : " 핑 ") + g.ping() + "ms" + (en ? ", longest tick " : ", 가장 긴 틱 ") + Math.round(g.maxTickMs()) + "ms");
        }
        for (int i = Math.max(0, spikes.size() - 5); i < spikes.size(); i++) {
            Spike s = spikes.get(i);
            out.add(" ! " + java.time.Instant.ofEpochMilli(s.at()).atZone(java.time.ZoneId.systemDefault()).format(hm) + (en ? " server stalled " : " 서버 ")
                    + String.format(java.util.Locale.ROOT, "%.1f", s.ms() / 1000.0) + (en ? " s — mostly " : "초 멈춤 — 가장 많이 보인 곳: ") + s.mod() + " · " + s.where());
        }
        // 3.94.8 (DC-7): RT Shop 패킷의 가장 큰 크기 (서버 → 화면 1 MiB · 화면 → 서버 32 KiB 를 넘으면 그 사람이 끊긴다)
        try {
            String sizes = com.rtshop.net.ShopNet.sizeReport();
            List<String> big = com.rtshop.net.ShopNet.oversized();
            out.add((en ? "Largest RT Shop packets (bytes): " : "RT Shop 패킷 가장 큰 크기(바이트): ") + (sizes.isEmpty() ? "-" : cut(sizes, 220))
                    + (big.isEmpty() ? "" : (en ? " — NEAR THE LIMIT: " : " — 한도에 가까움: ") + big));
        } catch (Throwable ignored) {
        }
        // 3.94.9 (DC-7 후속): 읽기 시간 초과 — 그만큼 아무것도 받지 못하면 "Timed out" 으로 끊는다 (LinkGuard 가 들어올 때 늘림)
        try {
            int pf = com.rtshop.net.LinkGuard.packetFixerTimeout();
            out.add((en ? "Read timeout: " : "읽기 시간 초과: ") + com.rtshop.net.LinkGuard.target() + (en ? " s target, last join " : " 초 목표, 마지막 접속 ")
                    + com.rtshop.net.LinkGuard.lastServer() + (pf > 0 ? (en ? " (Packet Fixer keepalive every " : " (Packet Fixer 의 연결 확인 ") + pf + (en ? " s)" : " 초마다)") : ""));
        } catch (Throwable ignored) {
        }
        out.add(en ? "Details: " + DISC_FILE + " · " + LAG_FILE + " (please send these files with logs/latest.log)"
                : "자세한 것: " + DISC_FILE + " · " + LAG_FILE + " (logs/latest.log 와 함께 보내 주세요)");
        return out;
    }

    private static String cut(String s, int n) {
        return s == null ? "?" : s.length() <= n ? s : s.substring(0, n) + "…";
    }

    private static void write(String file, String text) {
        synchronized (FILE_LOCK) {
            try {
                Path f = FMLPaths.GAMEDIR.get().resolve(file);
                if (Files.exists(f) && Files.size(f) > MAX_FILE) {
                    Files.move(f, f.resolveSibling(f.getFileName() + ".old"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
                Files.createDirectories(f.getParent());
                Files.writeString(f, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable ignored) {
            }
        }
    }

    // ------------------------------------------------------------------ 점검용

    public static boolean activeForTest() {
        return active;
    }

    public static void setActiveForTest(boolean on) {
        active = on;
    }

    public static List<Spike> spikesForTest() {
        synchronized (SPIKES) {
            return new ArrayList<>(SPIKES);
        }
    }

    public static List<Gone> goneForTest() {
        synchronized (GONE) {
            return new ArrayList<>(GONE);
        }
    }
}
