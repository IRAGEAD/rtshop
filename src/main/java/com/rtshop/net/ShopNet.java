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
     * 3.94.7: 26 — 직업 동기화(JobSyncPacket)에 모드 음식 규칙을 실었고(CK-4) 화면의 단추가 보내는 명령을 패킷으로 보낸다(DC-6, UiCommandPacket).
     * 판이 다른 RT Shop 끼리는 접속할 때 바로 알려 준다 (읽는 모양이 어긋나 접속 중에 끊기는 일이 없게).
     * 25 = 3.90: 파티 화면 · 핑 (PartyActionPacket).
     */
    private static final String PROTOCOL = "26";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(RtShop.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, OpenShopPacket.class, OpenShopPacket::encode, OpenShopPacket::decode, OpenShopPacket::handle);
        CHANNEL.registerMessage(id++, ResultPacket.class, ResultPacket::encode, ResultPacket::decode, ResultPacket::handle);
        CHANNEL.registerMessage(id++, BalancePacket.class, BalancePacket::encode, BalancePacket::decode, BalancePacket::handle);
        CHANNEL.registerMessage(id++, OpenBankPacket.class, OpenBankPacket::encode, OpenBankPacket::decode, OpenBankPacket::handle);
        CHANNEL.registerMessage(id++, BankPacket.class, BankPacket::encode, BankPacket::decode, BankPacket::handle);
        CHANNEL.registerMessage(id++, TransactionPacket.class, TransactionPacket::encode, TransactionPacket::decode, TransactionPacket::handle);
        CHANNEL.registerMessage(id++, ClosePacket.class, ClosePacket::encode, ClosePacket::decode, ClosePacket::handle);
        CHANNEL.registerMessage(id++, SellAllPacket.class, SellAllPacket::encode, SellAllPacket::decode, SellAllPacket::handle);
        CHANNEL.registerMessage(id++, OpenHudEditorPacket.class, OpenHudEditorPacket::encode, OpenHudEditorPacket::decode, OpenHudEditorPacket::handle);
        CHANNEL.registerMessage(id++, LandInfoPacket.class, LandInfoPacket::encode, LandInfoPacket::decode, LandInfoPacket::handle);
        CHANNEL.registerMessage(id++, LandActionPacket.class, LandActionPacket::encode, LandActionPacket::decode, LandActionPacket::handle);
        CHANNEL.registerMessage(id++, ContainerInfoPacket.class, ContainerInfoPacket::encode, ContainerInfoPacket::decode, ContainerInfoPacket::handle);
        CHANNEL.registerMessage(id++, PinPromptPacket.class, PinPromptPacket::encode, PinPromptPacket::decode, PinPromptPacket::handle);
        CHANNEL.registerMessage(id++, PinActionPacket.class, PinActionPacket::encode, PinActionPacket::decode, PinActionPacket::handle);
        CHANNEL.registerMessage(id++, QuestOpenPacket.class, QuestOpenPacket::encode, QuestOpenPacket::decode, QuestOpenPacket::handle);
        CHANNEL.registerMessage(id++, QuestActionPacket.class, QuestActionPacket::encode, QuestActionPacket::decode, QuestActionPacket::handle);
        CHANNEL.registerMessage(id++, QuestEditorPacket.class, QuestEditorPacket::encode, QuestEditorPacket::decode, QuestEditorPacket::handle);
        CHANNEL.registerMessage(id++, QuestEditActionPacket.class, QuestEditActionPacket::encode, QuestEditActionPacket::decode, QuestEditActionPacket::handle);
        CHANNEL.registerMessage(id++, JobOpenPacket.class, JobOpenPacket::encode, JobOpenPacket::decode, JobOpenPacket::handle);
        CHANNEL.registerMessage(id++, JobChoosePacket.class, JobChoosePacket::encode, JobChoosePacket::decode, JobChoosePacket::handle);
        CHANNEL.registerMessage(id++, JobSyncPacket.class, JobSyncPacket::encode, JobSyncPacket::decode, JobSyncPacket::handle);
        CHANNEL.registerMessage(id++, JobEditorPacket.class, JobEditorPacket::encode, JobEditorPacket::decode, JobEditorPacket::handle);
        CHANNEL.registerMessage(id++, JobEditSavePacket.class, JobEditSavePacket::encode, JobEditSavePacket::decode, JobEditSavePacket::handle);
        CHANNEL.registerMessage(id++, QuestHudPacket.class, QuestHudPacket::encode, QuestHudPacket::decode, QuestHudPacket::handle);
        CHANNEL.registerMessage(id++, AttendancePacket.class, AttendancePacket::encode, AttendancePacket::decode, AttendancePacket::handle);
        CHANNEL.registerMessage(id++, AttendanceActionPacket.class, AttendanceActionPacket::encode, AttendanceActionPacket::decode, AttendanceActionPacket::handle);
        CHANNEL.registerMessage(id++, GachaPacket.class, GachaPacket::encode, GachaPacket::decode, GachaPacket::handle);
        CHANNEL.registerMessage(id++, GachaActionPacket.class, GachaActionPacket::encode, GachaActionPacket::decode, GachaActionPacket::handle);
        CHANNEL.registerMessage(id++, EnhancePacket.class, EnhancePacket::encode, EnhancePacket::decode, EnhancePacket::handle);
        CHANNEL.registerMessage(id++, PlotListPacket.class, PlotListPacket::encode, PlotListPacket::decode, PlotListPacket::handle);
        CHANNEL.registerMessage(id++, PlotPreviewPacket.class, PlotPreviewPacket::encode, PlotPreviewPacket::decode, PlotPreviewPacket::handle);
        CHANNEL.registerMessage(id++, PlotActionPacket.class, PlotActionPacket::encode, PlotActionPacket::decode, PlotActionPacket::handle);
        CHANNEL.registerMessage(id++, BorderPacket.class, BorderPacket::encode, BorderPacket::decode, BorderPacket::handle);
        CHANNEL.registerMessage(id++, EnhanceActionPacket.class, EnhanceActionPacket::encode, EnhanceActionPacket::decode, EnhanceActionPacket::handle);
        CHANNEL.registerMessage(id++, ShopEditDataPacket.class, ShopEditDataPacket::encode, ShopEditDataPacket::decode, ShopEditDataPacket::handle);
        CHANNEL.registerMessage(id++, ShopEditActionPacket.class, ShopEditActionPacket::encode, ShopEditActionPacket::decode, ShopEditActionPacket::handle);
        CHANNEL.registerMessage(id++, NpcQuestPacket.class, NpcQuestPacket::encode, NpcQuestPacket::decode, NpcQuestPacket::handle);
        CHANNEL.registerMessage(id++, PShopDataPacket.class, PShopDataPacket::encode, PShopDataPacket::decode, PShopDataPacket::handle);
        CHANNEL.registerMessage(id++, PShopActionPacket.class, PShopActionPacket::encode, PShopActionPacket::decode, PShopActionPacket::handle);
        CHANNEL.registerMessage(id++, RulesActionPacket.class, RulesActionPacket::encode, RulesActionPacket::decode, RulesActionPacket::handle);
        CHANNEL.registerMessage(id++, RulesDataPacket.class, RulesDataPacket::encode, RulesDataPacket::decode, RulesDataPacket::handle);
        CHANNEL.registerMessage(id++, PvpPacket.class, PvpPacket::encode, PvpPacket::decode, PvpPacket::handle);
        CHANNEL.registerMessage(id++, RaidPacket.class, RaidPacket::encode, RaidPacket::decode, RaidPacket::handle);
        CHANNEL.registerMessage(id++, RaidActionPacket.class, RaidActionPacket::encode, RaidActionPacket::decode, RaidActionPacket::handle);
        CHANNEL.registerMessage(id++, ShopMenuPacket.class, ShopMenuPacket::encode, ShopMenuPacket::decode, ShopMenuPacket::handle);
        CHANNEL.registerMessage(id++, PartyPacket.class, PartyPacket::encode, PartyPacket::decode, PartyPacket::handle);
        CHANNEL.registerMessage(id++, StoryPacket.class, StoryPacket::encode, StoryPacket::decode, StoryPacket::handle);
        CHANNEL.registerMessage(id++, ItemStatsPacket.class, ItemStatsPacket::encode, ItemStatsPacket::decode, ItemStatsPacket::handle);
        CHANNEL.registerMessage(id++, NoticePacket.class, NoticePacket::encode, NoticePacket::decode, NoticePacket::handle);
        CHANNEL.registerMessage(id++, MagicPacket.class, MagicPacket::encode, MagicPacket::decode, MagicPacket::handle);
        CHANNEL.registerMessage(id++, MagicActionPacket.class, MagicActionPacket::encode, MagicActionPacket::decode, MagicActionPacket::handle);
        CHANNEL.registerMessage(id++, PetitionPacket.class, PetitionPacket::encode, PetitionPacket::decode, PetitionPacket::handle);
        CHANNEL.registerMessage(id++, StockPacket.class, StockPacket::encode, StockPacket::decode, StockPacket::handle);
        CHANNEL.registerMessage(id++, ShopLocksPacket.class, ShopLocksPacket::encode, ShopLocksPacket::decode, ShopLocksPacket::handle);   // 3.89 (N-23 · N-24)
        CHANNEL.registerMessage(id++, PartyActionPacket.class, PartyActionPacket::encode, PartyActionPacket::decode, PartyActionPacket::handle);   // 3.90 (M-36)
        CHANNEL.registerMessage(id++, UiCommandPacket.class, UiCommandPacket::encode, UiCommandPacket::decode, UiCommandPacket::handle);   // 3.94.7 (DC-6)
    }
}
