package com.rtshop.arrow;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 4.0.0 최초의 불꽃을 담은 화살 (아이템): 한 사람에 한 발 · 반짝임 · 불에 타지 않음. 쏘면 FirstFlameArrow 가 나가고 10초 동안 다시 쏠 수 없다.
 * 설명: 이야기 한 줄 · 능력 · 묶임 (자세한 것은 FirstFlame).
 */
public class FirstFlameArrowItem extends ArrowItem {
    public FirstFlameArrowItem(Properties props) {
        super(props);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity shooter) {
        FirstFlameArrow a = new FirstFlameArrow(level, shooter, FirstFlame.idOf(stack));
        if (!level.isClientSide() && shooter instanceof Player p) {
            p.getCooldowns().addCooldown(this, FirstFlame.COOLDOWN);
            if (p instanceof ServerPlayer sp) FirstFlame.launched(sp);
        }
        if (!level.isClientSide()) {
            // 4.4.1 (소리 「ㄷ · 태양 폭발」): 쏠 때 「쩍 — 쿵」 (48칸)
            level.playSound(null, shooter.getX(), shooter.getEyeY(), shooter.getZ(), ArrowSounds.FF_SHOT.get(), net.minecraft.sounds.SoundSource.PLAYERS,
                    ArrowSounds.FF_SHOT_VOL, 1.0F);
        }
        return a;
    }

    @Override
    public boolean isInfinite(ItemStack stack, ItemStack bow, Player player) {
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(getDescriptionId(stack)).withStyle(ChatFormatting.GOLD);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.lore1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.lore2").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tip.add(Component.empty());
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.tip1").withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.tip2").withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.tip3").withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.tip4").withStyle(ChatFormatting.YELLOW));
        tip.add(Component.translatable("item.rtshop.first_flame_arrow.tip5").withStyle(ChatFormatting.DARK_GRAY));
    }
}
