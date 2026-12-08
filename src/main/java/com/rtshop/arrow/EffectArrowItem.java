package com.rtshop.arrow;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** 4.0.0 효과 화살 아이템: 활 · 쇠뇌가 쏘면 그 종류의 EffectArrow 가 나간다 (minecraft:arrows 태그에 들어 있어 탄으로 쓰인다). */
public class EffectArrowItem extends ArrowItem {
    public final ArrowKind kind;

    public EffectArrowItem(ArrowKind kind, Properties props) {
        super(props);
        this.kind = kind;
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack stack, LivingEntity shooter) {
        EffectArrow a = new EffectArrow(level, shooter, kind);
        // 분열 화살: 바퀴에서 「분열 · 세로」를 골라 두었으면 위아래로 퍼짐 (아니면 가로)
        if (kind == ArrowKind.SPLIT && shooter instanceof Player p && ArrowPick.verticalSplit(p)) a.setVertical(true);
        return a;
    }

    /** 무한 인챈트로 줄지 않는 것은 바닐라 화살뿐 — 효과 화살은 쏠 때마다 든다. */
    @Override
    public boolean isInfinite(ItemStack stack, ItemStack bow, Player player) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.rtshop." + kind.itemId() + ".tip").withStyle(ChatFormatting.GRAY));
        if (kind.chapter > 1) {
            tip.add(Component.translatable("rtshop.arrow.shop_from", kind.chapter).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
