package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.quest.LoanGear;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.97.0 대여 장비의 툴팁: 이름 바로 아래에 어느 퀘스트의 대여인지 · 지금 제 힘인지(보스 구역) 철 장비 정도인지 · 묶인 것들.
 * 능력치 줄은 서버가 정한 「약함」 표식대로 ItemAttributeModifierEvent 가 이미 줄여 보여 준다 (LoanGear.weaken).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class LoanTips {
    private LoanTips() {
    }

    public static int linesForTest;

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTooltip(ItemTooltipEvent event) {
        try {
            onTooltip$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("LoanTips.onTooltip", rtshop$t);
        }
    }

    private static void onTooltip$safe(ItemTooltipEvent event) {
        ItemStack s = event.getItemStack();
        if (!LoanGear.is(s)) return;
        List<Component> tips = event.getToolTip();
        List<Component> add = lines(s);
        int at = Math.min(1, tips.size());
        tips.addAll(at, add);
        linesForTest = add.size();
    }

    /** 대여 장비의 설명 줄들. */
    public static List<Component> lines(ItemStack s) {
        List<Component> out = new ArrayList<>();
        String title = LoanGear.titleOf(s);
        out.add(Component.translatable("rtshop.loan.tip_quest", title.isEmpty() ? "?" : title).withStyle(ChatFormatting.GOLD));
        out.add(LoanGear.weak(s)
                ? Component.translatable("rtshop.loan.tip_weak").withStyle(ChatFormatting.RED)
                : Component.translatable("rtshop.loan.tip_strong").withStyle(ChatFormatting.GREEN));
        out.add(Component.translatable("rtshop.loan.tip_bound").withStyle(ChatFormatting.GRAY));
        return out;
    }
}
