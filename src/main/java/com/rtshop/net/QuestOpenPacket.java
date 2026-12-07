package com.rtshop.net;

import com.rtshop.client.ClientHooks;
import com.rtshop.quest.QuestView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** 서버 -> 클라이언트: 퀘스트 창을 열거나(이미 열려 있으면 내용만 새로 고침). journal 이면 수첩. */
public final class QuestOpenPacket {
    private static final int S = 4096;

    public final String npcKey;
    public final String title;
    public final String greeting;
    public final boolean journal;
    public final List<QuestView> views;
    /** 3.95.0 (FB-1): 멀리서 연 대화 (보고 · 다음 의뢰만). */
    public final boolean remote;
    /** 3.95.0 (FB-1): 멀리서도 이어 들을 수 있는 다른 사람 {NPC 키, 이름} — 보고할 퀘스트나 다음 의뢰가 있는 사람. */
    public final List<String[]> next;
    /** 3.96.0 (FB-1 2단계): 대화하는 NPC 의 엔티티 번호 (가까이서 = 그 번호 → 대화 카메라, -1 = 없음, -2 = 멀리서), 그 NPC 의 모습, 글에 나오는 사람의 모습 {이름, 모습}. */
    public final int entity;
    public final String look;
    public final List<String[]> looks;

    public QuestOpenPacket(String npcKey, String title, String greeting, boolean journal, List<QuestView> views) {
        this(npcKey, title, greeting, journal, views, false, List.of());
    }

    public QuestOpenPacket(String npcKey, String title, String greeting, boolean journal, List<QuestView> views, boolean remote, List<String[]> next) {
        this(npcKey, title, greeting, journal, views, remote, next, -1, "", List.of());
    }

    public QuestOpenPacket(String npcKey, String title, String greeting, boolean journal, List<QuestView> views, boolean remote, List<String[]> next,
                           int entity, String look, List<String[]> looks) {
        this.entity = entity;
        this.look = look == null ? "" : look;
        this.looks = looks == null ? List.of() : looks;
        this.npcKey = npcKey;
        this.title = title;
        this.greeting = greeting;
        this.journal = journal;
        this.views = views;
        this.remote = remote;
        this.next = next == null ? List.of() : next;
    }

    public static void encode(QuestOpenPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.npcKey, 128);
        buf.writeUtf(msg.title, 256);
        buf.writeUtf(msg.greeting, S);
        buf.writeBoolean(msg.journal);
        buf.writeVarInt(msg.views.size());
        for (QuestView v : msg.views) {
            buf.writeUtf(v.id(), 128);
            buf.writeUtf(v.title(), 256);
            buf.writeUtf(v.chain(), 256);
            buf.writeVarInt(v.state());
            buf.writeUtf(v.text(), S);
            buf.writeVarInt(v.objectives().size());
            for (QuestView.ObjView o : v.objectives()) {
                buf.writeVarInt(o.type());
                buf.writeUtf(o.target(), 256);
                buf.writeUtf(o.text(), 512);
                buf.writeVarInt(o.cur());
                buf.writeVarInt(o.need());
            }
            buf.writeVarLong(v.rewardGold());
            buf.writeVarInt(v.rewardItems().size());
            for (QuestView.RewardItem r : v.rewardItems()) {
                buf.writeUtf(r.item(), 1024);   // 3.86: NBT 가 붙을 수 있다 (스킬북)
                buf.writeVarInt(r.count());
            }
            buf.writeVarInt(v.choices().size());
            for (String c : v.choices()) {
                buf.writeUtf(c, 512);
            }
            buf.writeUtf(v.npc() == null ? "" : v.npc(), 256);
            buf.writeUtf(v.arena() == null ? "" : v.arena(), 256);
            buf.writeUtf(cut(v.summary(), 1024), 1024);
            buf.writeUtf(cut(v.note(), S), S);
        }
        buf.writeBoolean(msg.remote);
        buf.writeVarInt(Math.min(8, msg.next.size()));
        for (int i = 0; i < Math.min(8, msg.next.size()); i++) {
            buf.writeUtf(cut(msg.next.get(i)[0], 128), 128);
            buf.writeUtf(cut(msg.next.get(i)[1], 256), 256);
        }
        buf.writeInt(msg.entity);
        buf.writeUtf(cut(msg.look, 64), 64);
        buf.writeVarInt(Math.min(12, msg.looks.size()));
        for (int i = 0; i < Math.min(12, msg.looks.size()); i++) {
            buf.writeUtf(cut(msg.looks.get(i)[0], 128), 128);
            buf.writeUtf(cut(msg.looks.get(i)[1], 64), 64);
        }
    }

    /** 3.95.0: 새 칸은 길이 한도를 넘기면 패킷이 깨지므로 잘라서 보낸다. */
    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    public static QuestOpenPacket decode(FriendlyByteBuf buf) {
        String npcKey = buf.readUtf(128);
        String title = buf.readUtf(256);
        String greeting = buf.readUtf(S);
        boolean journal = buf.readBoolean();
        int n = buf.readVarInt();
        List<QuestView> views = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String id = buf.readUtf(128);
            String qt = buf.readUtf(256);
            String chain = buf.readUtf(256);
            int state = buf.readVarInt();
            String text = buf.readUtf(S);
            int on = buf.readVarInt();
            List<QuestView.ObjView> objs = new ArrayList<>();
            for (int j = 0; j < on; j++) {
                objs.add(new QuestView.ObjView(buf.readVarInt(), buf.readUtf(256), buf.readUtf(512),
                        buf.readVarInt(), buf.readVarInt()));
            }
            long gold = buf.readVarLong();
            int rn = buf.readVarInt();
            List<QuestView.RewardItem> items = new ArrayList<>();
            for (int j = 0; j < rn; j++) {
                items.add(new QuestView.RewardItem(buf.readUtf(1024), buf.readVarInt()));
            }
            int cn = buf.readVarInt();
            List<String> choices = new ArrayList<>();
            for (int j = 0; j < cn; j++) {
                choices.add(buf.readUtf(512));
            }
            String npc = buf.readUtf(256);
            String arena = buf.readUtf(256);
            views.add(new QuestView(id, qt, chain, state, text, objs, gold, items, choices, npc, arena, buf.readUtf(1024), buf.readUtf(S)));
        }
        boolean remote = buf.readBoolean();
        int nn = buf.readVarInt();
        List<String[]> next = new ArrayList<>();
        for (int i = 0; i < nn; i++) next.add(new String[]{buf.readUtf(128), buf.readUtf(256)});
        int entity = buf.readInt();
        String look = buf.readUtf(64);
        int ln = buf.readVarInt();
        List<String[]> looks = new ArrayList<>();
        for (int i = 0; i < ln; i++) looks.add(new String[]{buf.readUtf(128), buf.readUtf(64)});
        return new QuestOpenPacket(npcKey, title, greeting, journal, views, remote, next, entity, look, looks);
    }

    public static void handle(QuestOpenPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(com.rtshop.util.Safe.task("QuestOpenPacket", () -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openQuest(msg))));
        ctx.get().setPacketHandled(true);
    }
}
