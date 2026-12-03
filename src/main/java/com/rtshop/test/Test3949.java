package com.rtshop.test;

import com.rtshop.net.LinkGuard;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.timeout.IdleStateHandler;
import io.netty.handler.timeout.ReadTimeoutHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * 3.94.9 자체 점검 (DC-7 후속, 사용자 12-03 10:09 "…크래시가 나면서 멈추거나 튕기는 현상이 모두 해결되었는지도 확인해줘"):
 * 연결의 읽기 시간 초과(그만큼 아무것도 받지 못하면 "Timed out" 으로 끊음)를 30 초 → 150 초로 늘린다 ({@link LinkGuard}).
 * 진짜 전용 서버 + 화면에서 45 초 멈춰도 끊기지 않는지는 성능 측정의 DH 시험(ClientDhTest)이 본다.
 */
final class Test3949 {
    private Test3949() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.9 (12-03 DC-7 follow-up: a client that is busy for more than 30 s is no longer cut off as \"Timed out\")");
        Test389.step("read timeout", Test3949::readTimeout);
    }

    private static void readTimeout() {
        EmbeddedChannel ch = new EmbeddedChannel();
        try {
            ch.pipeline().addLast(LinkGuard.HANDLER, new ReadTimeoutHandler(30));
            String first = LinkGuard.widen(ch.pipeline(), 150);
            long after = ch.pipeline().get(LinkGuard.HANDLER) instanceof IdleStateHandler h ? h.getReaderIdleTimeInMillis() : -1L;
            String second = LinkGuard.widen(ch.pipeline(), 150);
            SelfTest.check("3.94.9 DC-7 a connection's 30 s read timeout is raised to 150 s (a client busy for longer than 30 s — joining, reloading resources — is not cut off), and a longer one is kept",
                    "30s -> 150s".equals(first) && after == 150_000L && second.startsWith("kept"), first + " / " + after + " ms / " + second);
        } finally {
            ch.finishAndReleaseAll();
        }
        EmbeddedChannel none = new EmbeddedChannel();
        try {
            String r = LinkGuard.widen(none.pipeline(), 150);
            SelfTest.check("3.94.9 DC-7 a connection without a read timeout (singleplayer) is left alone", r.startsWith("no "), r);
        } finally {
            none.finishAndReleaseAll();
        }
        // Forge 서버가 연결을 받기 시작할 때 읽는 값 (ServerConnectionListener.READ_TIMEOUT ← forge.readTimeout): 모드를 읽을 때 LinkGuard.applyEarly 가 정했다
        Object forgeValue;
        try {
            java.lang.reflect.Field f = net.minecraft.server.network.ServerConnectionListener.class.getDeclaredField("READ_TIMEOUT");
            f.setAccessible(true);
            forgeValue = f.getInt(null);
        } catch (Throwable t) {
            forgeValue = "unreadable: " + t;
        }
        SelfTest.check("3.94.9 DC-7 the server takes new connections with the raised read timeout from the start (Forge's forge.readTimeout, read when the server starts listening)",
                Integer.valueOf(LinkGuard.target()).equals(forgeValue) && String.valueOf(LinkGuard.target()).equals(System.getProperty("forge.readTimeout")),
                "READ_TIMEOUT " + forgeValue + " · property " + System.getProperty("forge.readTimeout") + " · target " + LinkGuard.target());
        SelfTest.check("3.94.9 DC-7 with Packet Fixer sending keepalives every 120 s the read timeout is longer than that (150 s), a longer Packet Fixer setting raises it, 0 turns it off",
                LinkGuard.compute(150, 120) == 150 && LinkGuard.compute(150, 200) == 230 && LinkGuard.compute(0, 120) == 0 && LinkGuard.compute(150, 0) == 150 && LinkGuard.target() >= 150,
                LinkGuard.compute(150, 120) + " " + LinkGuard.compute(150, 200) + " " + LinkGuard.compute(0, 120) + " target " + LinkGuard.target() + " pf " + LinkGuard.packetFixerTimeout());
    }
}
