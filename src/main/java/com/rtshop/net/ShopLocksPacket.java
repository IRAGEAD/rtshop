package com.rtshop.net;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 3.89 (N-23 · N-24): 서버 -> 클라이언트: 열려 있는 상점에서 이 사람이 아직 살 수 없는 품목 (납품해야 열림)과 그 까닭.
 * 팔아서(납품해서) 판 수가 늘거나 품목이 열렸을 때 창을 닫지 않고 바로 반영한다.
 */
public final class ShopLocksPacket {
    public final String shopId;
    public final int version;
    public final int[] index;
    public final String[] notes;

    public ShopLocksPacket(String shopId, int version, int[] index, String[] notes) {
        this.shopId = shopId;
        this.version = version;
        this.index = index;
        this.notes = notes;
    }

    public static void encode(ShopLocksPacket m, FriendlyByteBuf buf) {
        buf.writeUtf(m.shopId);
        buf.writeVarInt(m.version);
        int n = Math.min(m.index.length, m.notes.length);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeVarInt(m.index[i]);
            buf.writeUtf(m.notes[i]);
        }
    }

    public static ShopLocksPacket decode(FriendlyByteBuf buf) {
        String id = buf.readUtf();
        int version = buf.readVarInt();
        int n = Math.min(buf.readVarInt(), 8192);
        int[] idx = new int[n];
        String[] notes = new String[n];
        for (int i = 0; i < n; i++) {
            idx[i] = buf.readVarInt();
            notes[i] = buf.readUtf();
        }
        return new ShopLocksPacket(id, version, idx, notes);
    }

    public static void handle(ShopLocksPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(com.rtshop.util.Safe.task("ShopLocksPacket", () -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.rtshop.client.ClientHooks.shopLocks(m.shopId, m.version, m.index, m.notes))));
        ctx.get().setPacketHandled(true);
    }
}
