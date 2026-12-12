package com.rtshop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 4.9.5 서버 -> 클라이언트: 「다시 쓴 연대기」 화면 열기 (장마다의 상태 — story.Recap). */
public final class RecapPacket {
    public final boolean auto, old;
    public final List<String> ids;
    public final int[] states;

    public RecapPacket(boolean auto, boolean old, List<String> ids, int[] states) {
        this.auto = auto;
        this.old = old;
        this.ids = ids;
        this.states = states;
    }

    public static void encode(RecapPacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.auto);
        buf.writeBoolean(msg.old);
        int n = Math.min(msg.ids.size(), msg.states.length);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(msg.ids.get(i), 32);
            buf.writeByte(msg.states[i]);
        }
    }

    public static RecapPacket decode(FriendlyByteBuf buf) {
        boolean auto = buf.readBoolean(), old = buf.readBoolean();
        int n = Math.min(32, buf.readVarInt());
        List<String> ids = new ArrayList<>();
        int[] st = new int[n];
        for (int i = 0; i < n; i++) {
            ids.add(buf.readUtf(32));
            st[i] = buf.readByte();
        }
        return new RecapPacket(auto, old, ids, st);
    }

    public static void handle(RecapPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(com.rtshop.util.Safe.task("RecapPacket", () -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.rtshop.client.ClientHooks.openRecap(msg.auto, msg.old, msg.ids, msg.states))));
        ctx.get().setPacketHandled(true);
    }
}
