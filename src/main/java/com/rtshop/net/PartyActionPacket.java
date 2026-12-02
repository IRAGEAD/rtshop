package com.rtshop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 클라이언트 -> 서버 (3.90, M-36): 파티 화면의 단추(만들기 · 초대 · 수락 · 거절 · 나가기 · 내보내기 · 파티장 넘기기 · 초대 취소 · 새로 고침)와 핑.
 * arg = 이름 또는 핑 종류, x · y · z · entity · block = 핑의 자리 (대상이 생물이면 entity, 블록이면 block).
 */
public final class PartyActionPacket {
    public static final int OPEN = 0, CREATE = 1, INVITE = 2, ACCEPT = 3, DECLINE = 4, LEAVE = 5, KICK = 6, PROMOTE = 7, CANCEL = 8, PING = 9;
    public final int action;
    public final String arg;
    public final double x, y, z;
    public final int entity;
    public final boolean block;

    public PartyActionPacket(int action, String arg) {
        this(action, arg, 0, 0, 0, -1, false);
    }

    public PartyActionPacket(int action, String arg, double x, double y, double z, int entity, boolean block) {
        this.action = action;
        this.arg = arg == null ? "" : arg;
        this.x = x;
        this.y = y;
        this.z = z;
        this.entity = entity;
        this.block = block;
    }

    public static void encode(PartyActionPacket m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.action);
        buf.writeUtf(m.arg, 64);
        buf.writeBoolean(m.action == PING);
        if (m.action == PING) {
            buf.writeDouble(m.x);
            buf.writeDouble(m.y);
            buf.writeDouble(m.z);
            buf.writeVarInt(m.entity + 1);
            buf.writeBoolean(m.block);
        }
    }

    public static PartyActionPacket decode(FriendlyByteBuf buf) {
        int action = buf.readVarInt();
        String arg = buf.readUtf(64);
        if (!buf.readBoolean()) return new PartyActionPacket(action, arg);
        double x = buf.readDouble(), y = buf.readDouble(), z = buf.readDouble();
        int entity = buf.readVarInt() - 1;
        return new PartyActionPacket(action, arg, x, y, z, entity, buf.readBoolean());
    }

    public static void handle(PartyActionPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(com.rtshop.util.Safe.task("PartyActionPacket", () -> {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) com.rtshop.party.Party.handleAction(p, m);
        }));
        ctx.get().setPacketHandled(true);
    }
}
