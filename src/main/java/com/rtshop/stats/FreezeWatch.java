package com.rtshop.stats;

import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.LockInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 3.94.12 (CR-1, 사용자 12-03 22:03 "화면이 갑자기 사진이 된 것 처럼 멈추고 alt tab이나 그 어떠한 조작도 먹히지 않아" · 크래시 보고서가 남지 않음):
 * 게임(클라이언트) 멈춤 기록기. 게임 화면을 그리는 스레드(렌더 스레드)가 {@link #thresholdMs}(기본 5초, -Drtshop.freezeMs) 넘게
 * 다음 프레임 · 틱으로 넘어가지 못하면 지켜보는 스레드가
 * <ul>
 * <li>1초가 넘은 때부터 0.5초마다 렌더 스레드의 콜 스택을 찍고,</li>
 * <li>5초 · 15초 · 30초 · 60초, 그 뒤 1분마다(한 번 멈춤에 10번까지) 지금까지 본 것(가장 많이 보인 모드 · 곳 · 그래픽 카드를 기다린 몫),
 *     렌더 스레드의 지금 스택과 기다리는 잠금(잡고 있는 스레드의 스택까지), 교착(데드락), 자바 메모리 · GC(멈춘 동안 늘어난 것),
 *     PC 의 남은 RAM · 가상 메모리 · CPU 부하, 멈추기 전 게임 상태(월드 · 화면 · 창 · 셰이더)와 그래픽 카드, 바쁜 다른 스레드들을
 *     logs/rtshop-freeze.log 에 디스크까지 바로 적는다 (15초를 넘으면 모든 스레드를 적는다),</li>
 * <li>풀리면 몇 초 멈췄는지와 요약을 한 줄 더 적는다.</li>
 * </ul>
 * 게임을 작업 관리자로 꺼도 그때까지 적은 것은 남는다. 켤 때 "기록기 켜짐" 한 줄을 적으므로, 멈췄는데 그 뒤에 아무것도 없으면
 * 자바조차 움직이지 못한 것(PC 전체 · 그래픽 드라이버 · 메모리)이다. 화면 쪽 갈고리는 client/FreezeWatchClient.
 */
public final class FreezeWatch {
    private FreezeWatch() {
    }

    public static final String FILE = "logs/rtshop-freeze.log";
    /** 이만큼(ms) 넘게 멈추면 적는다. */
    public static final long DEFAULT_MS = Math.max(1000L, Long.getLong("rtshop.freezeMs", 5000L));
    private static final long MAX_FILE = 4_000_000L;
    private static final int MAX_SAMPLES = 1200;
    private static final int MAX_REPORTS = 10;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static volatile long thresholdMs = DEFAULT_MS;
    private static volatile boolean enabled = !Boolean.getBoolean("rtshop.noFreezeWatch");
    private static volatile Thread render;
    /** 마지막 박자 (System.nanoTime). 0 = 아직. */
    private static volatile long lastBeat;
    private static volatile int beatNo;
    /** 직전 멈춤이 풀릴 때의 길이(ms) — 화면 스레드가 다시 뛰면서 적는다. */
    private static volatile long resumedGapMs;
    /** 화면 스레드가 1초마다 고쳐 쓰는 게임 상태 · 그래픽 카드 (client/FreezeWatchClient). */
    public static volatile String state = "";
    public static volatile String gpu = "";
    private static volatile Thread watcher;

    // ---- 지켜보는 스레드만 만지는 것
    private static int freezeBeat = -1;
    private static long freezeWall;
    private static PerfCheck.Run run;
    private static long nextReportMs;
    private static int reportsThis;
    private static boolean reportedThis;
    private static long gcCalmCount, gcCalmMs;
    private static long lastTrend;
    /** 최근 10분의 (시각, 힙 MB, PC 남은 RAM MB) — 30초마다. */
    private static final ArrayDeque<long[]> TREND = new ArrayDeque<>();

    /** 점검용: 적은 기록 (마지막 20개) · 마지막 풀림 줄. */
    public static final List<String> REPORTS_FOR_TEST = new CopyOnWriteArrayList<>();
    public static volatile String lastResolvedForTest = "";

    // ------------------------------------------------------------------ 박자 (화면 스레드)

    /** 화면 스레드에서 프레임 · 틱마다 부른다 (가볍다: volatile 몇 개). */
    public static void beat() {
        if (!enabled) return;
        long now = System.nanoTime();
        long last = lastBeat;
        Thread t = Thread.currentThread();
        if (render != t) render = t;
        if (last != 0) {
            long gap = (now - last) / 1_000_000L;
            if (gap >= thresholdMs) resumedGapMs = gap;
        }
        lastBeat = now;
        int b = ++beatNo;
        Thread w = watcher;
        if (w == null || (b & 4095) == 0 && !w.isAlive()) startWatcher();
    }

    private static synchronized void startWatcher() {
        if (watcher != null && watcher.isAlive()) return;
        boolean first = watcher == null;
        Thread t = new Thread(() -> {
            if (first) write("[" + LocalDateTime.now().format(TIME) + "] 멈춤 기록기 켜짐 · RT Shop " + version() + " · 기준 " + sec(thresholdMs) + "초 · Java "
                    + System.getProperty("java.version") + " · " + System.getProperty("os.name") + " " + System.getProperty("os.version") + "\n");
            while (true) {
                try {
                    Thread.sleep(500);
                    watchOnce(System.nanoTime());
                } catch (InterruptedException e) {
                    return;
                } catch (Throwable ignored) {
                }
            }
        }, "rtshop-freezewatch");
        t.setDaemon(true);
        t.setPriority(Thread.MAX_PRIORITY);
        watcher = t;
        t.start();
    }

    // ------------------------------------------------------------------ 지켜보기 (0.5초마다)

    static void watchOnce(long nowNanos) {
        long last = lastBeat;
        Thread rt = render;
        if (last == 0 || rt == null || !enabled) return;
        int b = beatNo;
        long gap = (nowNanos - last) / 1_000_000L;
        if (freezeBeat != -1 && b != freezeBeat) {
            if (reportedThis) resolved();
            freezeBeat = -1;
            run = null;
            reportedThis = false;
        }
        if (gap < Math.min(1000L, thresholdMs / 2)) {
            calm();
            return;
        }
        if (freezeBeat != b) {
            freezeBeat = b;
            freezeWall = System.currentTimeMillis() - gap;
            run = new PerfCheck.Run("freeze", rt, 3600);
            nextReportMs = thresholdMs;
            reportsThis = 0;
            reportedThis = false;
        }
        if (run.samples < MAX_SAMPLES) PerfCheck.sample(run, rt.getStackTrace());
        if (gap >= nextReportMs && reportsThis < MAX_REPORTS) {
            report(gap, rt, gap >= 15_000L);
            reportsThis++;
            reportedThis = true;
            nextReportMs = Math.max(gap + 1, gap < 15_000L ? 15_000L : gap < 30_000L ? 30_000L : gap < 60_000L ? 60_000L : (gap / 60_000L + 1) * 60_000L);
        }
    }

    /** 멈추지 않은 때: GC 기준값과 10분 흐름을 고친다. */
    private static void calm() {
        long[] gc = gcTotals();
        gcCalmCount = gc[0];
        gcCalmMs = gc[1];
        long now = System.currentTimeMillis();
        if (now - lastTrend >= 30_000L) {
            lastTrend = now;
            Runtime r = Runtime.getRuntime();
            TREND.addLast(new long[]{now, (r.totalMemory() - r.freeMemory()) >> 20, osLong("getFreeMemorySize", "getFreePhysicalMemorySize") >> 20});
            while (TREND.size() > 20) TREND.removeFirst();
        }
    }

    private static void resolved() {
        long ms = Math.max(resumedGapMs, System.currentTimeMillis() - freezeWall);
        PerfCheck.Run r = run;
        StringBuilder sb = new StringBuilder();
        sb.append('[').append(LocalDateTime.now().format(TIME)).append("] 풀림: 게임 화면이 ").append(sec(ms)).append("초 멈췄다가 다시 움직임");
        if (r != null && r.samples > 0) sb.append(" — ").append(summary(r));
        sb.append('\n');
        String line = sb.toString();
        write(line);
        lastResolvedForTest = line;
        RtShop.LOGGER.warn("[rtshop] 게임 화면이 {}초 멈췄다가 풀렸습니다. {} 에 적었습니다", sec(ms), FILE);
    }

    private static String summary(PerfCheck.Run r) {
        StringBuilder sb = new StringBuilder();
        sb.append("스택 ").append(r.samples).append("장, 그래픽 카드 기다림 ").append(pct(r.pct(r.gpuWait))).append("%, 모드별 ");
        List<Map.Entry<String, Integer>> top = r.top(6);
        for (int i = 0; i < top.size(); i++) sb.append(i == 0 ? "" : ", ").append(top.get(i).getKey()).append(' ').append(pct(r.pct(top.get(i).getValue()))).append('%');
        List<Map.Entry<String, Integer>> w = new ArrayList<>(r.where.entrySet());
        w.sort((a, b) -> b.getValue() - a.getValue());
        if (!w.isEmpty()) {
            sb.append(" · 가장 많이 보인 곳: ");
            for (int i = 0; i < Math.min(3, w.size()); i++) sb.append(i == 0 ? "" : ", ").append(w.get(i).getKey()).append(' ').append(pct(r.pct(w.get(i).getValue()))).append('%');
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ 기록 한 장

    private static void report(long gapMs, Thread rt, boolean all) {
        StringBuilder sb = new StringBuilder(16384);
        sb.append("==== [").append(LocalDateTime.now().format(TIME)).append("] 게임 화면이 ").append(sec(gapMs)).append("초째 멈춤 (").append(reportsThis + 1)
                .append("번째 기록 · 멈춘 때 ").append(LocalDateTime.ofInstant(Instant.ofEpochMilli(freezeWall), ZoneId.systemDefault()).format(TIME)).append(")\n");
        sb.append("  RT Shop ").append(version()).append(" · Java ").append(System.getProperty("java.version")).append(" · ").append(System.getProperty("os.name"))
                .append(' ').append(System.getProperty("os.version")).append('\n');
        if (!gpu.isEmpty()) sb.append("  그래픽 카드: ").append(gpu).append('\n');
        if (!state.isEmpty()) sb.append("  멈추기 전 게임: ").append(state).append('\n');
        PerfCheck.Run r = run;
        if (r != null && r.samples > 0) sb.append("  ").append(summary(r)).append('\n');
        ThreadMXBean mx = ManagementFactory.getThreadMXBean();
        ThreadInfo ri = null;
        try {
            ThreadInfo[] got = mx.getThreadInfo(new long[]{rt.getId()}, true, true);
            if (got != null && got.length > 0) ri = got[0];
        } catch (Throwable ignored) {
        }
        sb.append("  화면 스레드 '").append(rt.getName()).append("' 상태 ").append(ri == null ? rt.getState() : ri.getThreadState());
        if (ri != null && ri.isInNative()) sb.append(" (네이티브 코드 안 — 그래픽 드라이버 · 창 처리 등)");
        if (ri != null && ri.getLockName() != null) sb.append(" · 기다리는 잠금 ").append(ri.getLockName());
        if (ri != null && ri.getLockOwnerName() != null) sb.append(" (잡고 있는 스레드 '").append(ri.getLockOwnerName()).append("')");
        sb.append('\n');
        stack(sb, ri != null ? ri.getStackTrace() : rt.getStackTrace(), 80, "    ");
        if (ri != null) locks(sb, ri, "    ");
        if (ri != null && ri.getLockOwnerId() >= 0) {
            try {
                ThreadInfo owner = mx.getThreadInfo(new long[]{ri.getLockOwnerId()}, true, true)[0];
                if (owner != null) {
                    sb.append("  잠금을 잡고 있는 스레드 '").append(owner.getThreadName()).append("' 상태 ").append(owner.getThreadState()).append('\n');
                    stack(sb, owner.getStackTrace(), 50, "    ");
                    locks(sb, owner, "    ");
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            long[] dead = mx.findDeadlockedThreads();
            if (dead == null || dead.length == 0) {
                sb.append("  교착(데드락): 없음\n");
            } else {
                sb.append("  교착(데드락) 스레드 ").append(dead.length).append("개:\n");
                for (ThreadInfo d : mx.getThreadInfo(dead, true, true)) {
                    if (d == null) continue;
                    sb.append("   '").append(d.getThreadName()).append("' ").append(d.getThreadState()).append(" 기다림 ").append(d.getLockName())
                            .append(" ← '").append(d.getLockOwnerName()).append("'\n");
                    stack(sb, d.getStackTrace(), 30, "      ");
                }
            }
        } catch (Throwable t) {
            sb.append("  교착(데드락): 확인 못 함 ").append(t).append('\n');
        }
        memory(sb);
        threads(sb, mx, rt, all);
        String text = sb.toString();
        write(text);
        REPORTS_FOR_TEST.add(text);
        while (REPORTS_FOR_TEST.size() > 20) REPORTS_FOR_TEST.remove(0);
        String mod = "?";
        if (r != null && !r.top(1).isEmpty()) mod = r.top(1).get(0).getKey();
        RtShop.LOGGER.warn("[rtshop] 게임 화면이 {}초째 멈춰 있습니다 — 가장 많이 보인 모드 {}. {} 에 적었습니다", sec(gapMs), mod, FILE);
    }

    private static void stack(StringBuilder sb, StackTraceElement[] st, int max, String pad) {
        if (st == null) return;
        for (int i = 0; i < st.length && i < max; i++) sb.append(pad).append("at ").append(st[i]).append('\n');
        if (st.length > max) sb.append(pad).append("… ").append(st.length - max).append("줄 더\n");
    }

    private static void locks(StringBuilder sb, ThreadInfo ti, String pad) {
        try {
            MonitorInfo[] mon = ti.getLockedMonitors();
            LockInfo[] syn = ti.getLockedSynchronizers();
            if ((mon == null || mon.length == 0) && (syn == null || syn.length == 0)) return;
            sb.append(pad).append("잡고 있는 잠금:");
            if (mon != null) for (MonitorInfo m : mon) sb.append(' ').append(m);
            if (syn != null) for (LockInfo l : syn) sb.append(' ').append(l);
            sb.append('\n');
        } catch (Throwable ignored) {
        }
    }

    private static void memory(StringBuilder sb) {
        try {
            MemoryUsage h = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage(), nh = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
            sb.append("  자바 메모리: 힙 ").append(mb(h.getUsed())).append(" / 최대 ").append(mb(h.getMax())).append(" MB (잡아 둔 것 ").append(mb(h.getCommitted()))
                    .append(") · 힙 밖 ").append(mb(nh.getUsed())).append(" MB");
            for (BufferPoolMXBean bp : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
                sb.append(" · ").append(bp.getName()).append(' ').append(mb(bp.getMemoryUsed())).append(" MB");
            }
            sb.append('\n');
        } catch (Throwable t) {
            sb.append("  자바 메모리: 읽지 못함 ").append(t).append('\n');
        }
        long[] gc = gcTotals();
        sb.append("  GC: 켜진 뒤 ").append(gc[0]).append("번 ").append(sec(gc[1])).append("초 · 이번 멈춤 동안 ").append(Math.max(0, gc[0] - gcCalmCount)).append("번 ")
                .append(sec(Math.max(0, gc[1] - gcCalmMs))).append("초");
        try {
            for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans()) {
                sb.append(" · ").append(g.getName()).append(' ').append(g.getCollectionCount()).append("번 ").append(sec(g.getCollectionTime())).append("초");
            }
        } catch (Throwable ignored) {
        }
        sb.append('\n');
        long total = osLong("getTotalMemorySize", "getTotalPhysicalMemorySize"), free = osLong("getFreeMemorySize", "getFreePhysicalMemorySize");
        long swapTotal = osLong("getTotalSwapSpaceSize"), swapFree = osLong("getFreeSwapSpaceSize");
        double cpuAll = osDouble("getCpuLoad", "getSystemCpuLoad"), cpuMe = osDouble("getProcessCpuLoad");
        sb.append("  PC: RAM 남음 ").append(gb(free)).append(" / ").append(gb(total)).append(" GB");
        if (swapTotal > 0) sb.append(" · 가상 메모리(페이지 파일) 남음 ").append(gb(swapFree)).append(" / ").append(gb(swapTotal)).append(" GB");
        sb.append(" · CPU 이 게임 ").append(cpuMe < 0 ? "?" : pct(cpuMe * 100)).append("% · PC 전체 ").append(cpuAll < 0 ? "?" : pct(cpuAll * 100))
                .append("% · 코어 ").append(Runtime.getRuntime().availableProcessors()).append(" · 스레드 ").append(Thread.activeCount()).append('\n');
        if (!TREND.isEmpty()) {
            sb.append("  최근 흐름 (30초마다 · 힙 MB / PC 남은 RAM MB):");
            for (long[] t : TREND) {
                sb.append(' ').append(LocalDateTime.ofInstant(Instant.ofEpochMilli(t[0]), ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss")))
                        .append(' ').append(t[1]).append('/').append(t[2] < 0 ? "?" : String.valueOf(t[2]));
            }
            sb.append('\n');
        }
    }

    /** 다른 스레드: 처음 기록은 바쁜 것(일하는 중 · 잠금에 막힘)만, 15초를 넘으면 모두. */
    private static void threads(StringBuilder sb, ThreadMXBean mx, Thread rt, boolean all) {
        try {
            ThreadInfo[] infos = mx.dumpAllThreads(all, all);
            int busy = 0, shown = 0, blocked = 0, waiting = 0;
            StringBuilder body = new StringBuilder();
            for (ThreadInfo ti : infos) {
                if (ti == null || ti.getThreadId() == rt.getId()) continue;
                Thread.State s = ti.getThreadState();
                if (s == Thread.State.BLOCKED) blocked++;
                if (s == Thread.State.WAITING || s == Thread.State.TIMED_WAITING) waiting++;
                boolean isBusy = s == Thread.State.BLOCKED || s == Thread.State.RUNNABLE && !idle(ti.getStackTrace());
                if (isBusy) busy++;
                if (!all && (!isBusy || shown >= 40)) continue;
                if (all && shown >= 600) continue;
                shown++;
                body.append("   '").append(ti.getThreadName()).append("' ").append(s);
                if (ti.isInNative()) body.append(" (네이티브)");
                if (ti.getLockName() != null) body.append(" 기다림 ").append(ti.getLockName());
                if (ti.getLockOwnerName() != null) body.append(" ← '").append(ti.getLockOwnerName()).append('\'');
                body.append('\n');
                stack(body, ti.getStackTrace(), all ? 30 : 16, "      ");
                if (all) locks(body, ti, "      ");
            }
            sb.append("  다른 스레드 ").append(infos.length - 1).append("개 (바쁨 ").append(busy).append(" · 잠금에 막힘 ").append(blocked).append(" · 기다림 ").append(waiting)
                    .append(") — ").append(all ? "모두" : "바쁜 것만").append(":\n").append(body);
        } catch (Throwable t) {
            sb.append("  다른 스레드: 읽지 못함 ").append(t).append('\n');
        }
    }

    /** 일하지 않고 기다리는 스택 (소켓 · 대기 · 잠). */
    static boolean idle(StackTraceElement[] st) {
        if (st == null || st.length == 0) return true;
        String c = st[0].getClassName(), m = st[0].getMethodName();
        return m.equals("park") || m.equals("wait") || m.equals("wait0") || m.equals("sleep") || m.equals("sleep0") || m.startsWith("poll") || m.startsWith("epoll")
                || m.equals("accept") || m.equals("accept0") || m.startsWith("read") || m.startsWith("socketRead") || m.equals("select") || m.equals("doSelect")
                || m.equals("waitForEvents") || m.equals("glfwWaitEvents") || m.equals("onSpinWait") || m.equals("yield")
                || c.startsWith("sun.nio.ch.") || c.startsWith("java.net.") || c.startsWith("sun.net.") || c.equals("java.lang.ref.Reference");
    }

    // ------------------------------------------------------------------ 값 읽기

    private static long[] gcTotals() {
        long n = 0, ms = 0;
        try {
            for (GarbageCollectorMXBean g : ManagementFactory.getGarbageCollectorMXBeans()) {
                n += Math.max(0, g.getCollectionCount());
                ms += Math.max(0, g.getCollectionTime());
            }
        } catch (Throwable ignored) {
        }
        return new long[]{n, ms};
    }

    private static Class<?> osApi;
    private static boolean osTried;

    private static Object osCall(String name) throws Exception {
        if (!osTried) {
            osTried = true;
            try {
                osApi = Class.forName("com.sun.management.OperatingSystemMXBean");
            } catch (Throwable ignored) {
            }
        }
        Object os = ManagementFactory.getOperatingSystemMXBean();
        if (osApi == null || !osApi.isInstance(os)) throw new IllegalStateException("no com.sun.management");
        return osApi.getMethod(name).invoke(os);
    }

    static long osLong(String... names) {
        for (String n : names) {
            try {
                Object v = osCall(n);
                if (v instanceof Number num) return num.longValue();
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    static double osDouble(String... names) {
        for (String n : names) {
            try {
                Object v = osCall(n);
                if (v instanceof Number num && num.doubleValue() >= 0) return num.doubleValue();
            } catch (Throwable ignored) {
            }
        }
        return -1;
    }

    private static String version() {
        try {
            return net.minecraftforge.fml.ModList.get().getModContainerById(RtShop.MODID).map(c -> c.getModInfo().getVersion().toString()).orElse("?");
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String mb(long bytes) {
        return bytes < 0 ? "?" : String.format(Locale.ROOT, "%,d", bytes >> 20);
    }

    private static String gb(long bytes) {
        return bytes < 0 ? "?" : String.format(Locale.ROOT, "%.1f", bytes / 1073741824.0);
    }

    private static String sec(long ms) {
        return String.format(Locale.ROOT, "%.1f", ms / 1000.0);
    }

    private static String pct(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }

    /** 덧붙여 쓰고 디스크까지 내린다 (게임을 강제로 꺼도 남게). */
    private static synchronized void write(String text) {
        try {
            Path f = FMLPaths.GAMEDIR.get().resolve(FILE);
            Files.createDirectories(f.getParent());
            if (Files.exists(f) && Files.size(f) > MAX_FILE) {
                Files.move(f, f.resolveSibling(f.getFileName() + ".old"), StandardCopyOption.REPLACE_EXISTING);
            }
            try (FileChannel ch = FileChannel.open(f, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
                ByteBuffer bb = ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8));
                while (bb.hasRemaining()) ch.write(bb);
                ch.force(false);
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 점검용

    public static void setThresholdForTest(long ms) {
        thresholdMs = Math.max(200L, ms);
    }

    public static long thresholdForTest() {
        return thresholdMs;
    }

    /** 화면 스레드를 ms 동안 붙잡는다 (멈춤 흉내 — 기록의 스택에 이 메서드가 보여야 한다). */
    public static void stallForTest(long ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            try {
                Thread.sleep(Math.max(1, Math.min(100, end - System.currentTimeMillis())));
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    public static Path fileForTest() {
        return FMLPaths.GAMEDIR.get().resolve(FILE);
    }
}
