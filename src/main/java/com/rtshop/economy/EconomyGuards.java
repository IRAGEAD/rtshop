package com.rtshop.economy;

import com.rtshop.RtShop;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 경제를 무너뜨리는 대표적인 바닐라 꼼수 두 가지를 막는다 (config/rtshop/economy.json 에서 끌 수 있다).
 *  1) 철 골렘·좀비화 피글린·가디언 자동 농장: 플레이어가 직접 잡지 않으면 전리품이 나오지 않는다.
 *  2) 주민 거래: 에메랄드로 빵·철 갑옷 등을 받아 상인 NPC 에게 되파는 것을 막기 위해, NPC 가 매입하는 물건을 파는 거래를 없앤다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class EconomyGuards {
    private EconomyGuards() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        try {
            onDrops$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EconomyGuards.onDrops", rtshop$t);
        }
    }

    private static void onDrops$safe(LivingDropsEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || event.isRecentlyHit()) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id != null && EconomyConfig.get().playerKillOnlyDrops.contains(id.toString())) {
            event.setCanceled(true);
        }
    }

    /** 이 물건을 받아 주는 상인 NPC 가 있는가. */
    public static boolean npcBuys(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (ShopData d : ShopServer.shops().values()) {
            if (d.findSellEntry(stack) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** 주민의 거래 목록에서 "상인 NPC 가 매입하는 물건을 파는 거래"를 지운다. 지운 개수를 돌려준다. */
    public static int filterOffers(AbstractVillager villager) {
        MerchantOffers offers = villager.getOffers();
        int before = offers.size();
        offers.removeIf(EconomyGuards::removes);
        return before - offers.size();
    }

    /** filtered 설정에서 지우는 거래인가: 상인 NPC 가 매입하는 물건을 (에메랄드가 아닌 것으로) 파는 거래 (경제 점검 EconomyAudit 도 같은 판단을 쓴다). */
    public static boolean removes(net.minecraft.world.item.trading.MerchantOffer o) {
        return !o.getResult().is(Items.EMERALD) && npcBuys(o.getResult());
    }

    /**
     * 3.94.8 (EC-1, 사용자 12-03 08:11 "이러한 문제가 다시는 발생하지 않도록"): '물건 → 에메랄드' 거래의 물건 개수 하한.
     * 주민을 치료하면 할인으로 실 20 개 → 1 개까지 내려가, 상점에서 1 G 에 산 실 하나로 에메랄드(NPC 매입 3 G, 광부 · 칭호 보너스로 3.67 G)를 받아 되팔면 남았다.
     * 그 물건 n 개를 NPC 상점에서 (가장 큰 할인으로) 사는 값이 받는 에메랄드를 (가장 큰 보너스로) 파는 값보다 작지 않게 하는 가장 작은 n. 0 = 하한 없음
     * (상점에서 살 수 없는 물건 · 에메랄드를 팔 수 없음). 거래 창이 열릴 때(TradeGuard) 할인 뒤 개수가 이보다 작으면 올린다.
     */
    public static int emeraldFloor(net.minecraft.world.item.trading.MerchantOffer o) {
        try {
            ItemStack res = o.getResult();
            ItemStack a = o.getBaseCostA();
            if (res.isEmpty() || !res.is(Items.EMERALD) || a.isEmpty() || a.is(Items.EMERALD)) {
                return 0;
            }
            double value = com.rtshop.shop.EconomyAudit.emeraldValueNow() * res.getCount();
            if (value <= 0) {
                return 0;
            }
            double unit = com.rtshop.shop.EconomyAudit.costNow(a);   // 상점에서 사거나 산 재료로 만드는 가장 싼 값 (유리판 = 유리 6 → 16 장)
            if (!(unit > 0) || unit >= Double.MAX_VALUE / 2) {
                return 0;
            }
            ItemStack b = o.getCostB();
            if (!b.isEmpty()) {
                double ub = com.rtshop.shop.EconomyAudit.costNow(b);
                if (ub > 0 && ub < Double.MAX_VALUE / 2) {
                    value -= ub * b.getCount();
                }
            }
            return value <= 0 ? 0 : (int) Math.ceil(value / unit - 1.0e-9);
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 거래 창이 열릴 때: 할인(치료 · 마을의 영웅) 뒤 '물건 → 에메랄드' 거래의 개수가 하한보다 작으면 올리고, 한 묶음으로도 못 맞추면 지운다. 바꾼 거래 수. */
    public static int applyEmeraldFloors(AbstractVillager villager) {
        if (villager == null || villager.level().isClientSide() || !"filtered".equals(EconomyConfig.get().villagerTrading)) {
            return 0;
        }
        MerchantOffers offers = villager.getOffers();
        int changed = 0;
        java.util.Iterator<net.minecraft.world.item.trading.MerchantOffer> it = offers.iterator();
        while (it.hasNext()) {
            net.minecraft.world.item.trading.MerchantOffer o = it.next();
            int floor = emeraldFloor(o);
            if (floor <= 0) {
                continue;
            }
            int max = o.getBaseCostA().getMaxStackSize();
            if (floor > max) {
                it.remove();
                changed++;
                continue;
            }
            int now = o.getCostA().getCount();
            if (now < floor) {
                o.setSpecialPriceDiff(o.getSpecialPriceDiff() + (floor - now));
                changed++;
            }
        }
        emeraldFloorsForTest += changed;
        return changed;
    }

    /** 점검용: 지금까지 개수를 올리거나 지운 '물건 → 에메랄드' 거래 수. */
    public static volatile int emeraldFloorsForTest;

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onVillagerInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EconomyGuards.onVillagerInteract", rtshop$t);
        }
    }

    private static void onVillagerInteract$safe(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractVillager villager) || event.getLevel().isClientSide
                || !(event.getEntity() instanceof ServerPlayer player) || ShopServer.isNpc(villager)) {
            return;
        }
        String mode = EconomyConfig.get().villagerTrading;
        if (mode.equals("allow")) {
            return;
        }
        if (mode.equals("block")) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            com.rtshop.notice.Notice.send(player, Component.translatable("rtshop.msg.villager_blocked").withStyle(ChatFormatting.RED), true);
            return;
        }
        try {
            filterOffers(villager);
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] 주민 거래 목록을 정리하지 못했습니다", t);
        }
    }
}
