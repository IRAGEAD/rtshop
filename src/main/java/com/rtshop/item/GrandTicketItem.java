package com.rtshop.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * 3.96.0 (FB-1 메모 13 「랭킹 보상」, 사용자 12-07 「네 추천대로」): 종합 뽑기권 — 주간 순위 1위 보상.
 * 우클릭하면 그 자리에서 무기 · 펫 · 장신구 가운데 하나를 희귀 이상으로 뽑는다 (행운 상인 곁이 아니어도, 무기는 이야기 1장 뒤). 확률은 gacha.json 의 grand.
 */
public class GrandTicketItem extends Item {
    public GrandTicketItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("GrandTicketItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            if (com.rtshop.gacha.Gacha.useGrand(sp) == null) return InteractionResultHolder.fail(stack);
            if (!sp.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rtshop.gacha_ticket_grand.tip1").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.rtshop.gacha_ticket_grand.tip2").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("item.rtshop.gacha_ticket_grand.tip3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
