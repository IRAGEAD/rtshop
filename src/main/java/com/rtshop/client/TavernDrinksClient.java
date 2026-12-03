package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.compat.TavernDrinks;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 3.94.12 (CT-1): 섞어 만든 칵테일(시그니처)의 설명에 마실 때 실제로 받는 시간을 보여 준다. 모드가 그리는 효과 줄(병에 적힌 값)을 찾아
 * RT Shop 이 줄인 값(덤 빼기 · 효과마다 최대 시간)으로 같은 모양의 줄로 바꿔 끼운다. 찾지 못하면 손대지 않는다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class TavernDrinksClient {
    private TavernDrinksClient() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTooltip(ItemTooltipEvent event) {
        try {
            onTooltip$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("TavernDrinksClient.onTooltip", rtshop$t);
        }
    }

    private static void onTooltip$safe(ItemTooltipEvent event) {
        if (!TavernDrinks.isSignature(event.getItemStack())) return;
        List<TavernDrinks.Fx> orig = TavernDrinks.signatureEffects(event.getItemStack(), false), adj = TavernDrinks.signatureEffects(event.getItemStack(), true);
        if (orig.isEmpty() || orig.equals(adj)) return;
        replaceLines(event.getToolTip(), lines(orig), lines(adj));
    }

    /** 툴팁에서 a 줄 묶음을 찾아 b 로 바꾼다 (바꿨으면 true). */
    public static boolean replaceLines(List<Component> tip, List<Component> a, List<Component> b) {
        if (a.isEmpty()) return false;
        int at = Collections.indexOfSubList(tip, a);
        if (at < 0) return false;
        for (int i = 0; i < a.size(); i++) tip.remove(at);
        tip.addAll(at, b);
        return true;
    }

    /** 모드와 같은 방법으로 그린 효과 줄 (확률 100% 인 것만). */
    public static List<Component> lines(List<TavernDrinks.Fx> fx) {
        List<MobEffectInstance> l = new ArrayList<>();
        for (TavernDrinks.Fx f : fx) {
            if (f.probability() < 1.0F) continue;
            MobEffect e = ForgeRegistries.MOB_EFFECTS.getValue(f.effect());
            if (e != null) l.add(new MobEffectInstance(e, f.seconds() * 20, f.amplifier()));
        }
        List<Component> out = new ArrayList<>();
        if (!l.isEmpty()) PotionUtils.addPotionTooltip(l, out, 1.0F);
        return out;
    }
}
