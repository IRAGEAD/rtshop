package com.rtshop.rules;

import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.enchanting.EnchantmentLevelSetEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.event.village.WandererTradesEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.94.4 (EN-1, 사용자 12-02 09:30 "인챈트북의 얻는 길에 대해선 다로 진행" — 검토 보고 3-1 의 다: 인챈트 테이블 · 사서 주민의 인챈트 북 거래 · 모루 합치기를 모두 막기).
 * 인챈트 북과 인챈트가 붙은 장비는 이미 야생 상자 · 몹 · 보스 · 낚시 · 물물교환에서 빠졌다 (3.92 ~ 3.94.1). 여기서는 직접 만드는 길을 막는다 — 장비는 강화 모루와 룬으로만 키운다.
 * <ul>
 *   <li>인챈트 테이블: 창이 열리면 닫고 알린다. 다른 길로 열려도 고를 인챈트가 없다 (단계 0).</li>
 *   <li>주민 · 떠돌이 상인: 결과물이 인챈트 북이거나 인챈트가 붙은 거래는 새로 생기지 않고, 이미 있던 것은 말을 걸 때 지운다.</li>
 *   <li>모루: 오른쪽 칸이 인챈트 북이거나 인챈트가 붙은 물건이면 결과가 나오지 않는다 (수리 · 이름 바꾸기는 그대로).</li>
 * </ul>
 * 이미 가진 인챈트 장비는 그대로 쓴다. 끄기: item_policy.json 의 noEnchantTable · noEnchantTrades · noEnchantAnvil.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class EnchantRules {
    private EnchantRules() {
    }

    /** 시험용: 마지막으로 보낸 안내의 번역 키. */
    public static String lastKeyForTest = "";
    private static final Map<UUID, Long> TOLD = new ConcurrentHashMap<>();

    private static ItemPolicy.Config cfg() {
        return ItemPolicy.get();
    }

    private static void tell(ServerPlayer p, String key) {
        lastKeyForTest = key;
        long now = System.currentTimeMillis();
        Long last = TOLD.get(p.getUUID());
        if (last != null && now - last < 3000) return;   // 모루는 칸이 바뀔 때마다 불린다
        TOLD.put(p.getUUID(), now);
        try {
            com.rtshop.notice.Notice.send(p, Component.translatable(key).withStyle(ChatFormatting.RED), true);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 4.10.6: 결과물에 인챈트가 붙어 나오는 조합법 (Bosses'Rise 의 크라켄 삼지창 = 충성 I, The Illusioner 의 인챈트 북 두 가지).
     * 그대로면 r, 인챈트를 뗀 조합법으로 바꿨으면 새 조합법, 막아야 하면 (인챈트 북 · 다시 만들 수 없는 종류) null.
     */
    public static net.minecraft.world.item.crafting.Recipe<?> recipeWithoutEnchant(net.minecraft.world.item.crafting.Recipe<?> r, net.minecraft.core.RegistryAccess reg) {
        try {
            if (!cfg().enabled || !cfg().noEnchantedSources) return r;
            ItemStack out = r.getResultItem(reg);
            if (!enchanted(out) || ItemPolicy.lootKeepsEnchant(out)) return r;
            if (out.is(Items.ENCHANTED_BOOK)) return null;
            ItemStack plain = out.copy();
            LootRules.stripEnchant(plain);
            if (r.getClass() == net.minecraft.world.item.crafting.ShapedRecipe.class) {
                net.minecraft.world.item.crafting.ShapedRecipe sr = (net.minecraft.world.item.crafting.ShapedRecipe) r;
                return new net.minecraft.world.item.crafting.ShapedRecipe(sr.getId(), sr.getGroup(), sr.category(), sr.getWidth(), sr.getHeight(), sr.getIngredients(), plain, sr.showNotification());
            }
            if (r.getClass() == net.minecraft.world.item.crafting.ShapelessRecipe.class) {
                net.minecraft.world.item.crafting.ShapelessRecipe sl = (net.minecraft.world.item.crafting.ShapelessRecipe) r;
                return new net.minecraft.world.item.crafting.ShapelessRecipe(sl.getId(), sl.getGroup(), sl.category(), plain, sl.getIngredients());
            }
            return null;
        } catch (Throwable t) {
            return r;
        }
    }

    /** 인챈트 북이거나 인챈트가 붙은 물건인가. */
    public static boolean enchanted(ItemStack s) {
        return s != null && !s.isEmpty() && (s.is(Items.ENCHANTED_BOOK) || s.isEnchanted());
    }

    // ------------------------------------------------------------------ 인챈트 테이블

    @SubscribeEvent
    public static void onTableLevel(EnchantmentLevelSetEvent event) {
        try {
            onTableLevel$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onTableLevel", rtshop$t);
        }
    }

    private static void onTableLevel$safe(EnchantmentLevelSetEvent event) {
        try {
            if (cfg().enabled && cfg().noEnchantTable) event.setEnchantLevel(0);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 3.94.5: 테이블을 누르는 순간 서버에서 막는다 — 창을 열었다 닫으면 Cinematic Interactions 가 인챈트 장면을 시작했다가 끊기므로, 아예 열리지 않게 한다.
     * (다른 길로 창이 열리면 아래 onOpen 이 닫는다.)
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUseTable(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUseTable$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onUseTable", rtshop$t);
        }
    }

    private static void onUseTable$safe(PlayerInteractEvent.RightClickBlock event) {
        try {
            if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!cfg().enabled || !cfg().noEnchantTable) return;
            if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.EnchantmentTableBlock)) return;
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            tell(sp, "rtshop.enchant.no_table");
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        try {
            onOpen$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onOpen", rtshop$t);
        }
    }

    private static void onOpen$safe(PlayerContainerEvent.Open event) {
        try {
            if (!(event.getContainer() instanceof EnchantmentMenu) || !(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!cfg().enabled || !cfg().noEnchantTable) return;
            tell(sp, "rtshop.enchant.no_table");
            if (sp.server != null) sp.server.execute(() -> {
                if (sp.containerMenu instanceof EnchantmentMenu) sp.closeContainer();
            });
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 모루

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAnvil(AnvilUpdateEvent event) {
        try {
            onAnvil$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onAnvil", rtshop$t);
        }
    }

    private static void onAnvil$safe(AnvilUpdateEvent event) {
        try {
            if (!cfg().enabled || !cfg().noEnchantAnvil || !enchanted(event.getRight())) return;
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer sp) {
                // 취소하면 결과 칸이 앞의 것 그대로 남는다 — 비워 둔다
                if (sp.containerMenu instanceof AnvilMenu menu) menu.getSlot(2).set(ItemStack.EMPTY);
                tell(sp, "rtshop.enchant.no_anvil");
            }
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ 주민 거래

    /** 이 거래 목록에서 인챈트 북 · 인챈트가 붙은 물건을 주는 거래를 지운다. 지운 수. */
    public static int filterOffers(AbstractVillager villager) {
        MerchantOffers offers = villager.getOffers();
        int before = offers.size();
        offers.removeIf(o -> enchanted(o.getResult()));
        return before - offers.size();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        try {
            onVillagerInteract$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onVillagerInteract", rtshop$t);
        }
    }

    private static void onVillagerInteract$safe(PlayerInteractEvent.EntityInteract event) {
        try {
            if (!(event.getTarget() instanceof AbstractVillager villager) || event.getLevel().isClientSide) return;
            if (!cfg().enabled || !cfg().noEnchantTrades) return;
            filterOffers(villager);
        } catch (Throwable ignored) {
        }
    }

    /** 거래를 만들어 내는 틀을 감싼다: 인챈트 북 · 인챈트 물건을 주는 거래는 만들지 않는다 (규칙이 꺼져 있으면 그대로). */
    public static VillagerTrades.ItemListing wrap(VillagerTrades.ItemListing in) {
        if (in == null || in instanceof Guarded) return in;
        return new Guarded(in);
    }

    private record Guarded(VillagerTrades.ItemListing in) implements VillagerTrades.ItemListing {
        @Override
        public MerchantOffer getOffer(net.minecraft.world.entity.Entity trader, net.minecraft.util.RandomSource random) {
            MerchantOffer o;
            try {
                o = in.getOffer(trader, random);
            } catch (Throwable t) {
                // 4.9.4: 어떤 모드의 거래 틀이 오류를 내도 (모드팩 18 의 InjectionError 등) 그 거래만 건너뛴다 — 서버가 꺼지지 않게
                return VillagerSafety.failed(in, t);
            }
            try {
                if (o != null && cfg().enabled && cfg().noEnchantTrades && enchanted(o.getResult())) return null;
                // 4.9.7: 야생 상자에서 나오지 않는 물건 (모드 장비 · 스킬북 · 그 밖의 모드 아이템) 은 주민 · 떠돌이 상인도 팔지 않는다 (item_policy.json tradeLikeChest)
                if (o != null && (ItemPolicy.tradeResultBanned(o.getResult()) || TradeGuard.banned(o))) return null;
            } catch (Throwable ignored) {
            }
            return o;
        }
    }

    /** 4.9.7 점검용: 감싸기 전의 거래 틀 (감싸지 않았으면 그대로). */
    public static VillagerTrades.ItemListing unwrap(VillagerTrades.ItemListing l) {
        return l instanceof Guarded g ? g.in() : l;
    }

    private static void wrapAll(List<VillagerTrades.ItemListing> list) {
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) list.set(i, wrap(list.get(i)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onVillagerTrades(VillagerTradesEvent event) {
        try {
            onVillagerTrades$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onVillagerTrades", rtshop$t);
        }
    }

    private static void onVillagerTrades$safe(VillagerTradesEvent event) {
        try {
            for (List<VillagerTrades.ItemListing> l : event.getTrades().values()) wrapAll(l);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 주민 거래의 인챈트 막기를 걸지 못했습니다: {}", t.toString());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWandererTrades(WandererTradesEvent event) {
        try {
            onWandererTrades$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnchantRules.onWandererTrades", rtshop$t);
        }
    }

    private static void onWandererTrades$safe(WandererTradesEvent event) {
        try {
            wrapAll(event.getGenericTrades());
            wrapAll(event.getRareTrades());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 떠돌이 상인 거래의 인챈트 막기를 걸지 못했습니다: {}", t.toString());
        }
    }
}
