package com.rtshop.job;

import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 3.88 (사용자 11-29 12:27 N-13 "포션들의 요리 방법을 kaleidoscope cookery 모드의 방식대로"): 육수 냄비에서 유리병으로 뜬 요리사의 물약.
 * <ul>
 *   <li>오른쪽 클릭 앞뒤로 가방의 물약 수를 비교해 늘어난 만큼을 본다 (CookMade 와 같은 방법 — 그 모드는 제작 이벤트를 부르지 않는다).</li>
 *   <li>요리사(또는 그 물약을 만들라는 퀘스트 목표가 남은 사람)면 퀘스트의 만들기 목표를 센다.</li>
 *   <li>그 밖의 사람이 뜬 물약은 이상한 물약(바닐라)이 된다 — 물약은 요리사만 제대로 끓인다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PotionBrew {
    private PotionBrew() {
    }

    private static final Map<UUID, Map<Item, Integer>> PENDING = new HashMap<>();
    /** 점검용: 이상한 물약이 된 수. */
    public static int spoiledForTest;

    /** 물약을 끓이는 블록: Kaleidoscope Cookery 의 육수 냄비. */
    public static boolean brewBlock(BlockState st) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        return id != null && id.getNamespace().equals("kaleidoscope_cookery") && id.getPath().contains("stockpot");
    }

    /** 요리사의 물약 수 (아이템마다) — 가방 · 왼손 · 커서. */
    public static Map<Item, Integer> counts(ServerPlayer p) {
        Map<Item, Integer> m = new LinkedHashMap<>();
        for (ItemStack s : p.getInventory().items) add(m, s);
        for (ItemStack s : p.getInventory().offhand) add(m, s);
        if (p.containerMenu != null) add(m, p.containerMenu.getCarried());
        return m;
    }

    private static void add(Map<Item, Integer> m, ItemStack s) {
        if (CookPotions.is(s)) m.merge(s.getItem(), s.getCount(), Integer::sum);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUseBlock$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PotionBrew.onUseBlock", rtshop$t);
        }
    }

    private static void onUseBlock$safe(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getLevel().isClientSide()) return;
        if (!brewBlock(event.getLevel().getBlockState(event.getPos()))) return;
        PENDING.putIfAbsent(sp.getUUID(), counts(sp));
    }

    /** 오른쪽 클릭을 처리한 뒤(다음 서버 틱)에 늘어난 물약을 본다. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PotionBrew.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Map<UUID, Map<Item, Integer>> todo = new HashMap<>(PENDING);
        PENDING.clear();
        for (Map.Entry<UUID, Map<Item, Integer>> e : todo.entrySet()) {
            ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(e.getKey());
            if (sp == null) continue;
            try {
                brewed(sp, e.getValue(), counts(sp));
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 물약 확인 실패", t);
            }
        }
    }

    /** before → now 사이에 늘어난 물약: 요리사(또는 퀘스트)면 만들기 목표를 세고, 아니면 이상한 물약으로 바꾼다. */
    public static void brewed(ServerPlayer sp, Map<Item, Integer> before, Map<Item, Integer> now) {   // 점검에서도 부른다
        int spoiled = 0;
        for (Map.Entry<Item, Integer> n : now.entrySet()) {
            int d = n.getValue() - before.getOrDefault(n.getKey(), 0);
            if (d <= 0) continue;
            ItemStack one = new ItemStack(n.getKey());
            if (CookPotions.allowed(sp, "cook", one)) {
                com.rtshop.quest.QuestActs.made(sp, one, d);
                continue;
            }
            spoiled += spoil(sp, n.getKey(), d);
        }
        if (spoiled > 0) {
            spoiledForTest += spoiled;
            sp.displayClientMessage(Component.translatable("rtshop.cook.potion_spoiled").withStyle(ChatFormatting.RED), false);
        }
    }

    /** 가방(커서 · 왼손 포함)에서 그 물약 n 개를 이상한 물약으로 바꾼다. 바꾼 수. */
    static int spoil(ServerPlayer p, Item item, int n) {
        int left = n;
        AbstractContainerMenu menu = p.containerMenu;
        if (menu != null) left -= take(menu.getCarried(), item, left);
        List<ItemStack> items = p.getInventory().items;
        for (int i = 0; i < items.size() && left > 0; i++) left -= take(items.get(i), item, left);
        for (int i = 0; i < p.getInventory().offhand.size() && left > 0; i++) left -= take(p.getInventory().offhand.get(i), item, left);
        int done = n - left;
        for (int i = 0; i < done; i++) {
            ItemStack awkward = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD);
            if (!p.getInventory().add(awkward)) p.drop(awkward, false);
        }
        p.getInventory().setChanged();
        if (menu != null) menu.broadcastChanges();
        return done;
    }

    private static int take(ItemStack s, Item item, int k) {
        if (k <= 0 || s.isEmpty() || !s.is(item)) return 0;
        int t = Math.min(k, s.getCount());
        s.shrink(t);
        return t;
    }
}
