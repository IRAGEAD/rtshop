package com.rtshop.item;

import com.rtshop.story.BossRetry;
import com.rtshop.story.StoryArena;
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
 * 보스 재도전권 (3.90): 이야기 보스와 싸우다 쓰러진 뒤 정해진 시간(기본 10분) 안에 우클릭하면 그 보스 구역으로 돌아간다 (story/BossRetry).
 * 잡화점에서 15,000 G. 죽어도 잃지 않도록 따로 지키지는 않는다 (가방의 다른 물건과 같다).
 */
public class BossRetryItem extends Item {
    public BossRetryItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        try {
            return use$safe(level, player, hand);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BossRetryItem.use", rtshop$t);
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
    }

    private InteractionResultHolder<ItemStack> use$safe(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        int r = BossRetry.use(sp);
        if (r == BossRetry.FAILED) return InteractionResultHolder.fail(stack);
        if (r == BossRetry.USED && !sp.getAbilities().instabuild) stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rtshop.boss_retry_ticket.tip1", StoryArena.retryMinutes).withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.rtshop.boss_retry_ticket.tip2").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.rtshop.boss_retry_ticket.tip3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
