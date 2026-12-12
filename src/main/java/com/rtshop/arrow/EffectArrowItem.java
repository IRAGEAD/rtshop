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
        // 4.1.2 (사용자 12-09 「조준한 곳에 맞춰 자동」): 조준점까지의 거리를 재어 그 자리에서 곁 화살이 ±1.5칸 벌어지도록 갈라질 거리를 정함
        if (kind == ArrowKind.SPLIT && !level.isClientSide) a.aim(shooter);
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
        // 4.9.6: 불꽃 · 서리는 1장 중반부터 (희귀 장비와 같이)
        String lock = EffectArrows.lockName(kind);
        if (EffectArrows.MID1.equals(lock)) {
            tip.add(Component.translatable("rtshop.arrow.shop_from_mid").withStyle(ChatFormatting.DARK_GRAY));
        } else if (lock != null) {
            tip.add(Component.translatable("rtshop.arrow.shop_from", kind.chapter).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
