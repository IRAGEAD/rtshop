package com.rtshop.net;

import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

/** rtshop 전용 네트워크 채널 (다른 모드와 채널 이름이 겹치지 않음). */
public final class ShopNet {
    private ShopNet() {
    }

    /**
     * 3.96.0: 28 — 퀘스트 창(QuestOpenPacket)에 대화하는 NPC 의 엔티티 · 모습과 글에 나오는 사람의 모습 (FB-1 2단계: 대화 카메라 · 초상 · 만화 칸).
     * 3.95.0: 27 — 퀘스트 창(QuestOpenPacket)에 멀리서 연 대화 · 이어 들을 사람 · 요약 · 보스 공략 메모, 퀘스트 HUD(QuestHudPacket)에 어디서나 보고 켜짐 (FB-1).
     * 3.94.7: 26 — 직업 동기화(JobSyncPacket)에 모드 음식 규칙을 실었고(CK-4) 화면의 단추가 보내는 명령을 패킷으로 보낸다(DC-6, UiCommandPacket).
     * 판이 다른 RT Shop 끼리는 접속할 때 바로 알려 준다 (읽는 모양이 어긋나 접속 중에 끊기는 일이 없게).
     * 25 = 3.90: 파티 화면 · 핑 (PartyActionPacket).
     */
    private static final String PROTOCOL = "28";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RtShop.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    /**
     * 3.94.8 (DC-7, 사용자 12-03 10:09 "게임 진행 중에 특정 상호작용과 상관 없이 게임이 크래시가 나면서 멈추거나 튕기는 현상이 모두 해결되었는지도 확인해줘"):
     * RT Shop 패킷의 크기를 종류 · 방향마다 가장 큰 값으로 잰다. 바닐라는 서버 → 화면 1 MiB, 화면 → 서버 32 KiB 를 넘는 자료 패킷을 보내지 못하고
     * 그 사람의 연결을 끊는다 — 한도의 75% 를 넘으면 한 번 경고를 남긴다 (logs/latest.log). 시험이 이 표로 한도 안인지 본다.
     */
    public static final java.util.concurrent.ConcurrentHashMap<String, Integer> MAX_BYTES = new java.util.concurrent.ConcurrentHashMap<>();
    public static final int S2C_LIMIT = 1_048_576;
    public static final int C2S_LIMIT = 32_767;
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 지금 스레드가 서버 쪽인가 (서버 → 화면으로 보냄). 렌더 스레드 · 클라이언트 쪽이면 화면 → 서버. */
    static boolean serverSide() {
        String t = Thread.currentThread().getName();
        return t.contains("Server") || t.contains("server");
    }

    static <M> java.util.function.BiConsumer<M, net.minecraft.network.FriendlyByteBuf> measured(String name, java.util.function.BiConsumer<M, net.minecraft.network.FriendlyByteBuf> enc) {
        return (msg, buf) -> {
            int start = buf.writerIndex();
            enc.accept(msg, buf);
            try {
                int bytes = buf.writerIndex() - start;
                boolean s2c = serverSide();
                String key = (s2c ? "S2C " : "C2S ") + name;
                MAX_BYTES.merge(key, bytes, Math::max);
                int limit = s2c ? S2C_LIMIT : C2S_LIMIT;
                if (bytes > limit * 3 / 4 && WARNED.add(key)) {
                    RtShop.LOGGER.warn("[rtshop] 패킷 {} 이(가) {} 바이트 — 한도 {} 의 {}% (넘으면 연결이 끊긴다)", key, bytes, limit, bytes * 100L / limit);
                }
            } catch (Throwable ignored) {
            }
        };
    }

    /** 점검용: "S2C OpenShopPacket=12345, …" (큰 순 20개). */
    public static String sizeReport() {
        java.util.List<java.util.Map.Entry<String, Integer>> l = new java.util.ArrayList<>(MAX_BYTES.entrySet());
        l.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(20, l.size()); i++) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(l.get(i).getKey()).append('=').append(l.get(i).getValue());
        }
        return sb.toString();
    }

    /** 점검용: 한도의 75% 를 넘은 패킷 (없으면 빈 목록). */
    public static java.util.List<String> oversized() {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (java.util.Map.Entry<String, Integer> e : MAX_BYTES.entrySet()) {
            int limit = e.getKey().startsWith("S2C") ? S2C_LIMIT : C2S_LIMIT;
            if (e.getValue() > limit * 3 / 4) out.add(e.getKey() + "=" + e.getValue());
        }
        return out;
    }

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, OpenShopPacket.class, measured("OpenShopPacket", OpenShopPacket::encode), OpenShopPacket::decode, OpenShopPacket::handle);
        CHANNEL.registerMessage(id++, ResultPacket.class, measured("ResultPacket", ResultPacket::encode), ResultPacket::decode, ResultPacket::handle);
        CHANNEL.registerMessage(id++, BalancePacket.class, measured("BalancePacket", BalancePacket::encode), BalancePacket::decode, BalancePacket::handle);
        CHANNEL.registerMessage(id++, OpenBankPacket.class, measured("OpenBankPacket", OpenBankPacket::encode), OpenBankPacket::decode, OpenBankPacket::handle);
        CHANNEL.registerMessage(id++, BankPacket.class, measured("BankPacket", BankPacket::encode), BankPacket::decode, BankPacket::handle);
        CHANNEL.registerMessage(id++, TransactionPacket.class, measured("TransactionPacket", TransactionPacket::encode), TransactionPacket::decode, TransactionPacket::handle);
        CHANNEL.registerMessage(id++, ClosePacket.class, measured("ClosePacket", ClosePacket::encode), ClosePacket::decode, ClosePacket::handle);
        CHANNEL.registerMessage(id++, SellAllPacket.class, measured("SellAllPacket", SellAllPacket::encode), SellAllPacket::decode, SellAllPacket::handle);
        CHANNEL.registerMessage(id++, OpenHudEditorPacket.class, measured("OpenHudEditorPacket", OpenHudEditorPacket::encode), OpenHudEditorPacket::decode, OpenHudEditorPacket::handle);
        CHANNEL.registerMessage(id++, LandInfoPacket.class, measured("LandInfoPacket", LandInfoPacket::encode), LandInfoPacket::decode, LandInfoPacket::handle);
        CHANNEL.registerMessage(id++, LandActionPacket.class, measured("LandActionPacket", LandActionPacket::encode), LandActionPacket::decode, LandActionPacket::handle);
        CHANNEL.registerMessage(id++, ContainerInfoPacket.class, measured("ContainerInfoPacket", ContainerInfoPacket::encode), ContainerInfoPacket::decode, ContainerInfoPacket::handle);
        CHANNEL.registerMessage(id++, PinPromptPacket.class, measured("PinPromptPacket", PinPromptPacket::encode), PinPromptPacket::decode, PinPromptPacket::handle);
        CHANNEL.registerMessage(id++, PinActionPacket.class, measured("PinActionPacket", PinActionPacket::encode), PinActionPacket::decode, PinActionPacket::handle);
        CHANNEL.registerMessage(id++, QuestOpenPacket.class, measured("QuestOpenPacket", QuestOpenPacket::encode), QuestOpenPacket::decode, QuestOpenPacket::handle);
        CHANNEL.registerMessage(id++, QuestActionPacket.class, measured("QuestActionPacket", QuestActionPacket::encode), QuestActionPacket::decode, QuestActionPacket::handle);
        CHANNEL.registerMessage(id++, QuestEditorPacket.class, measured("QuestEditorPacket", QuestEditorPacket::encode), QuestEditorPacket::decode, QuestEditorPacket::handle);
        CHANNEL.registerMessage(id++, QuestEditActionPacket.class, measured("QuestEditActionPacket", QuestEditActionPacket::encode), QuestEditActionPacket::decode, QuestEditActionPacket::handle);
        CHANNEL.registerMessage(id++, JobOpenPacket.class, measured("JobOpenPacket", JobOpenPacket::encode), JobOpenPacket::decode, JobOpenPacket::handle);
        CHANNEL.registerMessage(id++, JobChoosePacket.class, measured("JobChoosePacket", JobChoosePacket::encode), JobChoosePacket::decode, JobChoosePacket::handle);
        CHANNEL.registerMessage(id++, JobSyncPacket.class, measured("JobSyncPacket", JobSyncPacket::encode), JobSyncPacket::decode, JobSyncPacket::handle);
        CHANNEL.registerMessage(id++, JobEditorPacket.class, measured("JobEditorPacket", JobEditorPacket::encode), JobEditorPacket::decode, JobEditorPacket::handle);
        CHANNEL.registerMessage(id++, JobEditSavePacket.class, measured("JobEditSavePacket", JobEditSavePacket::encode), JobEditSavePacket::decode, JobEditSavePacket::handle);
        CHANNEL.registerMessage(id++, QuestHudPacket.class, measured("QuestHudPacket", QuestHudPacket::encode), QuestHudPacket::decode, QuestHudPacket::handle);
        CHANNEL.registerMessage(id++, AttendancePacket.class, measured("AttendancePacket", AttendancePacket::encode), AttendancePacket::decode, AttendancePacket::handle);
        CHANNEL.registerMessage(id++, AttendanceActionPacket.class, measured("AttendanceActionPacket", AttendanceActionPacket::encode), AttendanceActionPacket::decode, AttendanceActionPacket::handle);
        CHANNEL.registerMessage(id++, GachaPacket.class, measured("GachaPacket", GachaPacket::encode), GachaPacket::decode, GachaPacket::handle);
        CHANNEL.registerMessage(id++, GachaActionPacket.class, measured("GachaActionPacket", GachaActionPacket::encode), GachaActionPacket::decode, GachaActionPacket::handle);
        CHANNEL.registerMessage(id++, EnhancePacket.class, measured("EnhancePacket", EnhancePacket::encode), EnhancePacket::decode, EnhancePacket::handle);
        CHANNEL.registerMessage(id++, PlotListPacket.class, measured("PlotListPacket", PlotListPacket::encode), PlotListPacket::decode, PlotListPacket::handle);
        CHANNEL.registerMessage(id++, PlotPreviewPacket.class, measured("PlotPreviewPacket", PlotPreviewPacket::encode), PlotPreviewPacket::decode, PlotPreviewPacket::handle);
        CHANNEL.registerMessage(id++, PlotActionPacket.class, measured("PlotActionPacket", PlotActionPacket::encode), PlotActionPacket::decode, PlotActionPacket::handle);
        CHANNEL.registerMessage(id++, BorderPacket.class, measured("BorderPacket", BorderPacket::encode), BorderPacket::decode, BorderPacket::handle);
        CHANNEL.registerMessage(id++, EnhanceActionPacket.class, measured("EnhanceActionPacket", EnhanceActionPacket::encode), EnhanceActionPacket::decode, EnhanceActionPacket::handle);
        CHANNEL.registerMessage(id++, ShopEditDataPacket.class, measured("ShopEditDataPacket", ShopEditDataPacket::encode), ShopEditDataPacket::decode, ShopEditDataPacket::handle);
        CHANNEL.registerMessage(id++, ShopEditActionPacket.class, measured("ShopEditActionPacket", ShopEditActionPacket::encode), ShopEditActionPacket::decode, ShopEditActionPacket::handle);
        CHANNEL.registerMessage(id++, NpcQuestPacket.class, measured("NpcQuestPacket", NpcQuestPacket::encode), NpcQuestPacket::decode, NpcQuestPacket::handle);
        CHANNEL.registerMessage(id++, PShopDataPacket.class, measured("PShopDataPacket", PShopDataPacket::encode), PShopDataPacket::decode, PShopDataPacket::handle);
        CHANNEL.registerMessage(id++, PShopActionPacket.class, measured("PShopActionPacket", PShopActionPacket::encode), PShopActionPacket::decode, PShopActionPacket::handle);
        CHANNEL.registerMessage(id++, RulesActionPacket.class, measured("RulesActionPacket", RulesActionPacket::encode), RulesActionPacket::decode, RulesActionPacket::handle);
        CHANNEL.registerMessage(id++, RulesDataPacket.class, measured("RulesDataPacket", RulesDataPacket::encode), RulesDataPacket::decode, RulesDataPacket::handle);
        CHANNEL.registerMessage(id++, PvpPacket.class, measured("PvpPacket", PvpPacket::encode), PvpPacket::decode, PvpPacket::handle);
        CHANNEL.registerMessage(id++, RaidPacket.class, measured("RaidPacket", RaidPacket::encode), RaidPacket::decode, RaidPacket::handle);
        CHANNEL.registerMessage(id++, RaidActionPacket.class, measured("RaidActionPacket", RaidActionPacket::encode), RaidActionPacket::decode, RaidActionPacket::handle);
        CHANNEL.registerMessage(id++, ShopMenuPacket.class, measured("ShopMenuPacket", ShopMenuPacket::encode), ShopMenuPacket::decode, ShopMenuPacket::handle);
        CHANNEL.registerMessage(id++, PartyPacket.class, measured("PartyPacket", PartyPacket::encode), PartyPacket::decode, PartyPacket::handle);
        CHANNEL.registerMessage(id++, StoryPacket.class, measured("StoryPacket", StoryPacket::encode), StoryPacket::decode, StoryPacket::handle);
        CHANNEL.registerMessage(id++, ItemStatsPacket.class, measured("ItemStatsPacket", ItemStatsPacket::encode), ItemStatsPacket::decode, ItemStatsPacket::handle);
        CHANNEL.registerMessage(id++, NoticePacket.class, measured("NoticePacket", NoticePacket::encode), NoticePacket::decode, NoticePacket::handle);
        CHANNEL.registerMessage(id++, MagicPacket.class, measured("MagicPacket", MagicPacket::encode), MagicPacket::decode, MagicPacket::handle);
        CHANNEL.registerMessage(id++, MagicActionPacket.class, measured("MagicActionPacket", MagicActionPacket::encode), MagicActionPacket::decode, MagicActionPacket::handle);
        CHANNEL.registerMessage(id++, PetitionPacket.class, measured("PetitionPacket", PetitionPacket::encode), PetitionPacket::decode, PetitionPacket::handle);
        CHANNEL.registerMessage(id++, StockPacket.class, measured("StockPacket", StockPacket::encode), StockPacket::decode, StockPacket::handle);
        CHANNEL.registerMessage(id++, ShopLocksPacket.class, measured("ShopLocksPacket", ShopLocksPacket::encode), ShopLocksPacket::decode, ShopLocksPacket::handle);   // 3.89 (N-23 · N-24)
        CHANNEL.registerMessage(id++, PartyActionPacket.class, measured("PartyActionPacket", PartyActionPacket::encode), PartyActionPacket::decode, PartyActionPacket::handle);   // 3.90 (M-36)
        CHANNEL.registerMessage(id++, UiCommandPacket.class, measured("UiCommandPacket", UiCommandPacket::encode), UiCommandPacket::decode, UiCommandPacket::handle);   // 3.94.7 (DC-6)
        CHANNEL.registerMessage(id++, RecapPacket.class, measured("RecapPacket", RecapPacket::encode), RecapPacket::decode, RecapPacket::handle);   // 4.9.5 다시 쓴 연대기
    }
}
