package com.rtshop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 3.94.7 (DC-6, 사용자 12-03 02:12 "서버에서 대부분이 자주 튕기는 현상"): 화면 → 서버. RT Shop 화면의 단추(대화 주제 · 퀘스트 · 토지 · 직업 · 조사 흔적 …)가
 * 보내던 명령을 채팅 명령 대신 이 패킷으로 보낸다. 바닐라는 채팅 · 명령을 1초에 한 번 넘게 이어 보내면(10번 쌓이면) OP 가 아닌 사람을
 * "도배"로 내보내고(disconnect.spam), 명령마다 채팅 순서 · 서명 검사도 한다 — 대화창을 빨리 넘기다 OP 가 아닌 사람만 튕길 수 있었다.
 * 서버는 같은 명령을 그 사람의 권한으로 그대로 실행한다 (CommandEvent · 권한 검사도 같다). RT Shop 의 명령(ROOTS)만 받고, 한 사람이 1초에 20번까지.
 */
public final class UiCommandPacket {
    /** 이 패킷으로 받는 명령의 첫 낱말. */
    public static final Set<String> ROOTS = Set.of("rtshop", "bounty", "pvp");
    public static final int PER_SECOND = 20;
    private static final Map<UUID, long[]> RATE = new ConcurrentHashMap<>();

    private final String command;

    public UiCommandPacket(String command) {
        this.command = command == null ? "" : command;
    }

    public static void encode(UiCommandPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.command, 256);
    }

    public static UiCommandPacket decode(FriendlyByteBuf buf) {
        return new UiCommandPacket(buf.readUtf(256));
    }

    public static void handle(UiCommandPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(com.rtshop.util.Safe.task("UiCommandPacket", () -> {
            ServerPlayer p = c.getSender();
            if (p != null) run(p, msg.command);
        }));
        c.setPacketHandled(true);
    }

    /** 받는 명령인가 ("/" 없이). */
    public static boolean allowed(String cmd) {
        if (cmd == null) return false;
        String s = cmd.startsWith("/") ? cmd.substring(1) : cmd;
        s = s.trim();
        if (s.isEmpty() || s.length() > 256 || s.indexOf('\n') >= 0) return false;
        int sp = s.indexOf(' ');
        return ROOTS.contains(sp < 0 ? s : s.substring(0, sp));
    }

    /** 그 사람의 권한으로 실행한다. 받지 않는 명령이거나 너무 잦으면 false. */
    public static boolean run(ServerPlayer p, String cmd) {
        if (!allowed(cmd)) return false;
        long now = System.currentTimeMillis();
        long[] r = RATE.computeIfAbsent(p.getUUID(), k -> new long[]{now, 0});
        if (now - r[0] >= 1000) {
            r[0] = now;
            r[1] = 0;
        }
        if (++r[1] > PER_SECOND) return false;
        String s = (cmd.startsWith("/") ? cmd.substring(1) : cmd).trim();
        p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(), s);
        return true;
    }
}
