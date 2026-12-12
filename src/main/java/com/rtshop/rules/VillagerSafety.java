package com.rtshop.rules;

import com.rtshop.RtShop;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.9.4 (사용자 12-12 「니코와 상호작용 했을 때 크래시」 · 「같은 오류들이 앞으로 절대 발생하지 않도록」): 주민의 거래 목록 때문에 게임 · 서버가 꺼지지 않게.
 * <ol>
 * <li><b>게임 쪽 주민은 거래 목록을 만들지 않는다</b> ({@link com.rtshop.mixin.VillagerOffersMixin}). 우클릭 때 Epic Fight 등이 게임 쪽 상호작용을 직접 부르면
 *     바닐라는 게임 쪽에서 혼자 거래 목록을 만드는데, 거래 창의 목록은 서버가 보내 주므로 쓰이지 않는다.</li>
 * <li><b>RT Shop NPC 는 서버에서도 거래 목록을 만들지 않는다</b> — RT Shop 의 창을 쓰고 바닐라 거래 창을 열지 않는다. 바닐라는 저장할 때도 목록을 만든다.</li>
 * <li><b>「마을 종류별 보트」 거래(마스터 어부)를 내용이 같은 RT Shop 의 거래로 바꾼다</b>. 모드팩 18 에 든 Fabric API 조각의 믹스인이 바닐라의 그 거래와 맞지 않아
 *     그 거래를 만드는 순간 InjectionError 가 났다 — 마을의 진짜 마스터 어부도 서버를 끄지 않게.</li>
 * <li><b>어떤 모드의 거래 틀이 오류를 내도 그 거래만 건너뛴다</b> (EnchantRules 의 거래 감싸기에서 받는다) — 게임 · 서버는 그대로.</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class VillagerSafety {
    private VillagerSafety() {
    }

    static final String TYPE_ITEM = "net.minecraft.world.entity.npc.VillagerTrades$EmeraldsForVillagerTypeItem";
    /** 점검용: 바꾼 보트 거래 수 · 건너뛴 거래 수 · 게임 쪽에서 막은 수 · RT Shop NPC 에서 막은 수. */
    public static volatile int replacedForTest, skippedForTest, clientBlockedForTest, npcBlockedForTest;
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** 이 주민이 거래 목록을 만들지 않아야 하면 대신 쓸 빈 목록, 아니면 null (바닐라 그대로). */
    public static MerchantOffers offersInstead(AbstractVillager v) {
        if (v == null) return null;
        if (v.level().isClientSide) {
            clientBlockedForTest++;
            return new MerchantOffers();
        }
        if (com.rtshop.shop.NpcGuard.isNpc(v)) {
            npcBlockedForTest++;
            return new MerchantOffers();
        }
        return null;
    }

    /** 거래 틀이 오류를 냈다: 그 거래만 건너뛴다 (틀의 종류마다 한 번만 적는다). */
    public static MerchantOffer failed(VillagerTrades.ItemListing listing, Throwable t) {
        skippedForTest++;
        String k = listing == null ? "?" : listing.getClass().getName();
        if (WARNED.add(k)) RtShop.LOGGER.warn("[rtshop] 주민 거래 하나를 만들다 오류가 나 그 거래만 건너뜁니다 ({}): {}", k, t.toString());
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onVillagerTrades(VillagerTradesEvent event) {
        try {
            onVillagerTrades$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("VillagerSafety.onVillagerTrades", rtshop$t);
        }
    }

    private static void onVillagerTrades$safe(VillagerTradesEvent event) {
        try {
            int n = 0;
            for (List<VillagerTrades.ItemListing> list : event.getTrades().values()) {
                if (list == null) continue;
                for (int i = 0; i < list.size(); i++) {
                    VillagerTrades.ItemListing in = list.get(i), out = safe(in);
                    if (out != in) {
                        list.set(i, out);
                        n++;
                    }
                }
            }
            if (n > 0) {
                replacedForTest += n;
                RtShop.LOGGER.info("[rtshop] 주민 거래 {}개 (마을 종류별 보트) 를 같은 내용의 안전한 거래로 바꿨습니다", n);
            }
        } catch (Throwable t) {
            com.rtshop.util.Safe.report("VillagerSafety.onVillagerTrades", t);
        }
    }

    /** 바닐라의 「마을 종류별 물건 → 에메랄드」 거래면 같은 내용의 RT Shop 거래로, 아니면 그대로. */
    @SuppressWarnings("unchecked")
    public static VillagerTrades.ItemListing safe(VillagerTrades.ItemListing in) {
        if (in == null || !TYPE_ITEM.equals(in.getClass().getName())) return in;
        try {
            Map<VillagerType, Item> map = null;
            List<Integer> ints = new ArrayList<>();
            for (Field f : in.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(in);
                if (v instanceof Map<?, ?> m) map = (Map<VillagerType, Item>) m;
                else if (f.getType() == int.class) ints.add(f.getInt(in));
            }
            if (map == null || map.isEmpty()) return in;
            // 바닐라 차례: cost · maxUses · villagerXp (마스터 어부 1 · 12 · 30). 이상하면 바닐라 값
            int cost = 1, uses = 12, xp = 30;
            if (ints.size() == 3 && ints.get(0) >= 1 && ints.get(0) <= 64 && ints.get(1) >= 1 && ints.get(1) <= 10000 && ints.get(2) >= 0 && ints.get(2) <= 10000) {
                cost = ints.get(0);
                uses = ints.get(1);
                xp = ints.get(2);
            }
            return new TypeItemTrade(new HashMap<>(map), cost, uses, xp);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 마을 종류별 보트 거래를 바꾸지 못해 그대로 둡니다: {}", t.toString());
            return in;
        }
    }

    /** 바닐라 EmeraldsForVillagerTypeItem 과 같은 거래: 주민의 마을 종류에 맞는 물건 cost 개 → 에메랄드 1개. */
    public record TypeItemTrade(Map<VillagerType, Item> trades, int cost, int maxUses, int villagerXp) implements VillagerTrades.ItemListing {
        @Override
        public MerchantOffer getOffer(Entity trader, RandomSource random) {
            if (!(trader instanceof VillagerDataHolder h)) return null;
            Item it = trades.get(h.getVillagerData().getType());
            if (it == null) return null;
            return new MerchantOffer(new ItemStack(it, cost), new ItemStack(Items.EMERALD), maxUses, villagerXp, 0.05F);
        }
    }
}
