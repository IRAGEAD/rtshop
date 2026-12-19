package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.rtshop.shop.ShopData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.10.10 (사용자 12-19 18:45 「starcatcher 물고기의 가격을 에메랄드뿐만 아니라 G로도 표시되도록 해줘.」):
 * Selling Bin 모드가 물고기의 설명에 에메랄드 값을 그려 넣는다 (이름 바로 아래). 그 아래에 수산물 상인이 사 주는 값 (G) 을 한 줄 적는다 —
 * 무게 (백분위) · 황금 배율까지 셈한, 상점의 판매 화면이 보여 주는 「매입가: 1개당」 과 같은 값이다 (직업 · 칭호의 판매 보너스는 빼고).
 * 값 표는 서버가 아이템 쓰임새 꾸러미에 함께 보낸다 (rules/ItemNotes.fishPrices) — 상점이 사 주는 물고기 (fish: true 인 품목) 모두.
 */
public final class FishPriceTips {
    private FishPriceTips() {
    }

    private static volatile Map<String, Double> units = Map.of();
    private static volatile double base = 1.0, bonus = 0.0, golden = 1.0, noInfo = 1.0;

    /** 서버가 보낸 표: 첫 줄 = ["@", 기본 배율, 무게 폭, 황금 배율, 정보 없음 배율], 그 뒤 = [아이템 ID, 1개당 기본 매입가]. null 이면 비운다. */
    public static void receive(JsonArray rows) {
        Map<String, Double> m = new HashMap<>();
        if (rows != null) {
            try {
                for (JsonElement le : rows) {
                    JsonArray a = le.getAsJsonArray();
                    if (a.size() < 2) continue;
                    String key = a.get(0).getAsString();
                    if (key.equals("@")) {
                        if (a.size() >= 5) {
                            base = Double.parseDouble(a.get(1).getAsString());
                            bonus = Double.parseDouble(a.get(2).getAsString());
                            golden = Double.parseDouble(a.get(3).getAsString());
                            noInfo = Double.parseDouble(a.get(4).getAsString());
                        }
                        // 오늘의 물고기 배율 (상점 화면의 셈도 이 값을 쓴다)
                        if (a.size() >= 6) ShopData.fishDay = Double.parseDouble(a.get(5).getAsString());
                    } else {
                        m.put(key, Double.parseDouble(a.get(1).getAsString()));
                    }
                }
            } catch (Throwable t) {
                m.clear();
            }
        }
        units = m;
    }

    public static int countForTest() {
        return units.size();
    }

    /** 점검용: 표에 있는 아이템 ID 하나 (없으면 null). */
    public static String anyForTest() {
        for (String k : units.keySet()) return k;
        return null;
    }

    /** 이 물고기 1개를 상점이 사 주는 값 (G). 상점이 사 주는 물고기가 아니면 -1. */
    public static double unit(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(stack.getItem());
        Double u = rl == null ? null : units.get(rl.toString());
        if (u == null) return -1;
        double q = ShopData.fishQuality(stack, base, bonus, golden);
        return u * (q >= 0 ? q * ShopData.fishDayFactor(stack) : noInfo);
    }

    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        double u = unit(stack);
        if (u < 0) return;
        if (Minecraft.getInstance().screen instanceof ShopScreen) return;   // 상점 화면은 제 줄 (매입가: 1개당) 을 따로 적는다
        List<Component> tips = event.getToolTip();
        int at = Math.min(1, tips.size());
        int n = stack.getCount();
        Component line = n > 1
                ? Component.translatable("rtshop.tip.fish_shop_price_stack", Ui.num(u), n, Ui.num(ShopData.revenue(u, n)))
                : Component.translatable("rtshop.tip.fish_shop_price", Ui.num(u));
        tips.add(at, line.copy().withStyle(ChatFormatting.GOLD));
        double day = ShopData.fishDayFactor(stack);
        if (day > 1.0) tips.add(at + 1, Component.translatable("rtshop.tip.fish_day", Ui.num(day)).withStyle(ChatFormatting.YELLOW));
    }
}
