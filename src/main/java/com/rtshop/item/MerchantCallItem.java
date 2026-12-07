package com.rtshop.item;

import com.rtshop.shop.TravelMerchant;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 3.96.0 (FB-1 메모 11 「원격 상점」의 대안, 사용자 12-07 「네 추천대로」): 이동 상인 호출권. 우클릭하면 이동 상인이 곁에 와서 몇 분 동안 머문다 (TravelMerchant).
 * 부르지 못하면(마을 안 · 보스 곁 · 레이드 · 이미 와 있음) 표를 쓰지 않는다.
 */
public class MerchantCallItem extends Item {
    public MerchantCallItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("MerchantCallItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (TravelMerchant.call(sp) == null) return InteractionResultHolder.fail(stack);
            if (!sp.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        TravelMerchant.Config c = new TravelMerchant.Config();   // 기본값 (설정 파일은 서버에만 — 화면 쪽에서 파일을 만들지 않게)
        tip.add(Component.translatable("item.rtshop.merchant_call_ticket.tip1", c.minutes).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.rtshop.merchant_call_ticket.tip2", c.markupPct).withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("item.rtshop.merchant_call_ticket.tip3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
