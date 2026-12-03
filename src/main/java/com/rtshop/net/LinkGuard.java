package com.rtshop.net;

import com.rtshop.RtShop;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 3.94.9 (DC-7 후속, 사용자 12-03 10:09 "게임 진행 중에 특정 상호작용과 상관 없이 게임이 크래시가 나면서 멈추거나 튕기는 현상이 모두 해결되었는지도 확인해줘"):
 * 연결의 <b>읽기 시간 초과</b>(그 시간 동안 상대에게서 아무것도 받지 못하면 "Timed out" 으로 끊는다)를 늘린다.
 * <p>
 * 모드팩의 Packet Fixer 3.3.2 (Forge 1.19.4 ~ 1.20.1 몫)는 서버의 keepalive(연결 확인)를 15 초 → 120 초마다로 늘리지만, Forge 서버의 읽기 시간 초과
 * (forge.readTimeout, 30 초)는 그대로 둔다 — 늘리려던 코드가 System.getProperty 로 값을 읽기만 한다. 바닐라에서는 15 초마다 오는 keepalive 에
 * 화면 쪽 네트워크 스레드가 곧바로 답해, 화면이 바빠도 서버가 무언가를 계속 받았다. 이 모드팩에서는 화면 쪽이 30 초 넘게 바쁘면(들어온 직후 자료 정리 ·
 * 리소스 다시 읽기 · 셰이더 바꾸기 · 긴 GC …) 그동안 서버로 가는 것이 하나도 없어 서버가 "Timed out" 으로 끊는다
 * (3.94.8 성능 측정: 전용 서버에 들어온 지 33 초 만에 Timed out, 그때 서버의 가장 긴 틱은 1.7 초).
 * <p>
 * 서버는 들어올 때(PlayerLoggedInEvent), 화면은 접속할 때(ClientLinkGuard — ClientPlayerNetworkEvent.LoggingIn) 연결 파이프라인의 "timeout" 처리기를
 * 더 긴 것으로 바꾼다: 기본 150 초, Packet Fixer 의 timeout 설정 + 30 초보다 짧지 않게. {@code -Drtshop.readTimeout=초} 로 바꾸고 0 이면 끈다.
 * 이미 더 길면 그대로 둔다. 싱글플레이(내장 서버)의 연결에는 이 처리기가 없어 건드리지 않는다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class LinkGuard {
    private LinkGuard() {
    }

    /** 바닐라 · Forge 가 연결 파이프라인에 붙이는 읽기 시간 초과 처리기의 이름. */
    public static final String HANDLER = "timeout";
    /** 기본 목표(초). */
    public static final int DEFAULT_SECONDS = 150;

    private static volatile int target = -1;
    private static volatile String lastServer = "-";
    private static volatile String lastClient = "-";

    /** 바꿀 읽기 시간 초과(초). 0 이하면 바꾸지 않는다. 처음 부를 때 한 번 정한다. */
    public static int target() {
        int t = target;
        if (t < 0) {
            t = compute(Integer.getInteger("rtshop.readTimeout", DEFAULT_SECONDS), packetFixerTimeout());
            target = t;
        }
        return t;
    }

    /** base 가 0 이하면 끔(0). Packet Fixer 가 keepalive 를 pf 초마다 보내면 그보다 30 초 길게. */
    public static int compute(int base, int pf) {
        if (base <= 0) return 0;
        return pf > 0 ? Math.max(base, pf + 30) : base;
    }

    /** config/packetfixer.properties 의 timeout(초). 파일이 없거나 읽지 못하면 0. */
    public static int packetFixerTimeout() {
        try {
            Path p = FMLPaths.CONFIGDIR.get().resolve("packetfixer.properties");
            if (!Files.isRegularFile(p)) return 0;
            Properties pr = new Properties();
            try (InputStream in = Files.newInputStream(p)) {
                pr.load(in);
            }
            String v = pr.getProperty("timeout");
            return v == null ? 0 : Integer.parseInt(v.trim());
        } catch (Throwable t) {
            return 0;
        }
    }

    /**
     * 파이프라인의 읽기 시간 초과를 seconds 초 이상으로 늘린다. 한 일을 글로 돌려준다:
     * "30s -> 150s"(바꿈) · "kept 200s"(이미 김) · "no timeout handler"(처리기 없음 — 싱글플레이) · "off"(끔).
     */
    public static String widen(ChannelPipeline p, int seconds) {
        if (seconds <= 0) return "off";
        if (p == null) return "no pipeline";
        ChannelHandler h = p.get(HANDLER);
        if (!(h instanceof IdleStateHandler idle)) return "no " + HANDLER + " handler";
        long before = idle.getReaderIdleTimeInMillis();
        if (before >= seconds * 1000L) return "kept " + before / 1000L + "s";
        p.replace(HANDLER, HANDLER, new ReadTimeoutHandler(seconds));
        return before / 1000L + "s -> " + seconds + "s";
    }

    /** 연결의 읽기 시간 초과를 target() 초 이상으로. */
    public static String widen(Connection c) {
        if (c == null) return "no connection";
        Channel ch = c.channel();
        return ch == null ? "no channel" : widen(ch.pipeline(), target());
    }

    /**
     * 모드를 읽을 때 한 번: Forge 서버의 읽기 시간 초과(ServerConnectionListener.READ_TIMEOUT = 시스템 속성 forge.readTimeout, 기본 30 초 — 서버가
     * 연결을 받기 시작할 때 읽는다)를 target() 으로 둔다 — 들어오는 중(Forge 핸드셰이크 · 레지스트리 맞추기)에도 적용되게. 이미 누가 정했으면 그대로.
     * 들어온 뒤에는 onLogin 이 연결마다 한 번 더 본다 (속성이 늦게 읽혔을 때를 위해).
     */
    public static String applyEarly() {
        try {
            int t = target();
            if (t <= 0) return "off";
            String now = System.getProperty("forge.readTimeout");
            if (now != null) return "kept forge.readTimeout=" + now;
            System.setProperty("forge.readTimeout", String.valueOf(t));
            return "forge.readTimeout=" + t;
        } catch (Throwable e) {
            return "failed: " + e;
        }
    }

    /** 서버에서 마지막으로 들어온 사람의 연결에 한 일 (/rtshop netlog 용). */
    public static String lastServer() {
        return lastServer;
    }

    /** 이 화면이 마지막으로 접속한 연결에 한 일. */
    public static String lastClient() {
        return lastClient;
    }

    public static void noteClient(String s) {
        lastClient = s == null ? "-" : s;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LinkGuard.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp instanceof net.minecraftforge.common.util.FakePlayer) return;
        if (sp.connection == null) return;
        String r = widen(sp.connection.connection);
        lastServer = r;
        if (r.contains("->")) {
            RtShop.LOGGER.info("[rtshop] {} 의 연결: 읽기 시간 초과 {} (그만큼 아무것도 받지 못해야 끊음 — 화면이 잠깐 바빠도 Timed out 으로 끊기지 않게)",
                    sp.getGameProfile().getName(), r);
        }
    }
}
