package com.rtshop.auction;

import com.rtshop.story.StoryText;
import com.rtshop.world.AmbushChestItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * 4.5.2 (사용자 12-10 20:51 「가 · 가려 보이기」 — 습격 상자의 스포 방지 (20:24) 를 경매에도): 경매에 나온 보스 재료는 그 보스를 싸워 봤거나
 * (도감에 마주침이 적힘) 잡은 적이 없는 사람에게 「??? 알 수 없는 보스의 재료」 로 보인다. 그 사람에게는 진짜 물건 대신 표 {@link #TAG} 를 단 종이를 보내고,
 * 화면 (AuctionScreen · AuctionStageScreen · AuctionNotes) 은 그 표를 보면 아이콘 대신 물음표를 그린다. 개수는 그대로.
 * <ul>
 *   <li>대상: 습격 전리품 상자와 같은 장별 보스 재료 표 (AmbushChestItem.BOSS — 장비 의뢰 · 전직 시련과 같은 것) 가운데 모드 물건.
 *       원래 마인크래프트에 있는 물건 (네더의 별 · 네더라이트 강화 대장장이 형판) 은 스포가 아니므로 가리지 않는다.</li>
 *   <li>올린 사람 본인 · 판 사람에게 가는 것 (팔림 · 유찰 · 거둠) 은 늘 진짜로. 낙찰받아 꺼내면 진짜 물건이 들어온다.</li>
 *   <li>끄기: config/rtshop/auction.json 의 hideUnknownBossItems.</li>
 * </ul>
 */
public final class AuctionSpoil {
    private AuctionSpoil() {
    }

    /** 가린 물건에 다는 표 (화면이 물음표로 그린다). */
    public static final String TAG = "rtshop_masked";

    /** 점검용: 가린 수. */
    public static volatile int maskedForTest;

    /** 이 아이템 (ID) 을 가려야 하는가: 장별 보스 재료 표의 모드 물건이고, 그 보스 가운데 아는 것이 하나도 없으면. */
    public static boolean hiddenId(String itemId, Predicate<String> knows) {
        if (itemId == null || itemId.isEmpty() || itemId.startsWith("minecraft:")) return false;
        String[] bosses = AmbushChestItem.bossesOf(itemId);
        if (bosses == null) return false;
        for (String b : bosses) if (knows.test(b)) return false;
        return true;
    }

    /** 이 사람에게 이 물건을 가려야 하는가. */
    public static boolean hidden(ServerPlayer viewer, ItemStack s) {
        if (viewer == null || s == null || s.isEmpty() || !AuctionConfig.get().hideUnknownBossItems) return false;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && hiddenId(id.toString(), b -> AmbushChestItem.knows(viewer, b));
    }

    /** 이 사람이 올린 (판) 사람이면 늘 진짜로. */
    public static boolean hidden(ServerPlayer viewer, ItemStack s, UUID owner) {
        return !(viewer != null && viewer.getUUID().equals(owner)) && hidden(viewer, s);
    }

    /** 가린 이름. */
    public static MutableComponent unknownName(ServerPlayer viewer) {
        return Component.literal(StoryText.pick(viewer, "??? 알 수 없는 보스의 재료", "??? An unknown boss's material"));
    }

    /** 이 사람에게 보낼 모습: 가릴 것이면 물음표 종이 (개수 · 표 {@link #TAG}), 아니면 그대로. */
    public static ItemStack view(ServerPlayer viewer, ItemStack s, UUID owner) {
        if (!hidden(viewer, s, owner)) return s;
        maskedForTest++;
        ItemStack m = new ItemStack(Items.PAPER, Math.max(1, s.getCount()));
        m.setHoverName(unknownName(viewer).withStyle(st -> st.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE)));
        ListTag lore = new ListTag();
        lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(StoryText.pick(viewer,
                "싸워 봤거나 잡은 보스의 재료만 이름이 보입니다.", "Only materials of bosses you have fought or beaten show their names."))
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.GRAY)))));
        lore.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(StoryText.pick(viewer,
                "낙찰받으면 진짜 물건이 들어옵니다.", "If you win it, you receive the real item."))
                .withStyle(st -> st.withItalic(false).withColor(ChatFormatting.DARK_GRAY)))));
        m.getOrCreateTagElement("display").put("Lore", lore);
        m.getOrCreateTag().putBoolean(TAG, true);
        return m;
    }

    /** 알림 글에 넣을 이름. */
    public static Component name(ServerPlayer viewer, ItemStack s, UUID owner) {
        return hidden(viewer, s, owner) ? unknownName(viewer) : s.getHoverName();
    }

    /** 화면 쪽: 가린 물건인가. */
    public static boolean masked(ItemStack s) {
        return s != null && !s.isEmpty() && s.hasTag() && s.getTag().getBoolean(TAG);
    }
}
