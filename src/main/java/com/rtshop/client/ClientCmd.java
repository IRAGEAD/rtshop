package com.rtshop.client;

import com.rtshop.net.ShopNet;
import com.rtshop.net.UiCommandPacket;
import net.minecraft.client.Minecraft;

/**
 * 3.94.7 (DC-6): RT Shop 화면의 단추가 서버에 명령을 보낼 때 쓴다. RT Shop 서버면 패킷(UiCommandPacket)으로 — 바닐라의 채팅 도배 검사에 걸려
 * OP 가 아닌 사람이 튕기지 않게. RT Shop 이 없는 서버이거나 RT Shop 명령이 아니면 예전처럼 채팅 명령으로.
 */
public final class ClientCmd {
    private ClientCmd() {
    }

    public static void send(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || cmd == null) return;
        String c = cmd.startsWith("/") ? cmd.substring(1) : cmd;
        boolean viaPacket = false;
        try {
            viaPacket = UiCommandPacket.allowed(c) && ShopNet.CHANNEL.isRemotePresent(mc.getConnection().getConnection());
        } catch (Throwable ignored) {
        }
        if (viaPacket) {
            ShopNet.CHANNEL.sendToServer(new UiCommandPacket(c));
        } else {
            mc.player.connection.sendCommand(c);
        }
    }
}
