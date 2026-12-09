package com.rtshop.job;

import com.rtshop.RtShop;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import java.util.Set;
import java.util.UUID;

/**
 * 3.87 (사용자 11-29 M-24 · M-61, 답 "추천대로"): 요리사 직업을 가진 사람이 만든 음식에 「요리사 OOO 의 요리」 표시를 붙인다.
 * 표시가 붙은 음식은 누가 먹든 배고픔 · 포만감 +15%, 음식 효과 시간 ×1.5 이고, 요리사 패시브(+20%)는 이 음식에만 붙는다 (rules/FoodScale).
 * <ul>
 *   <li>조합대 · 화로 · 훈연기: 제작 · 굽기 이벤트 (QuestActs 가 부른다). 한 번 클릭이면 커서의 것에, Shift+클릭이면 가방에 들어간 만큼 붙인다.</li>
 *   <li>요리 모드(Kaleidoscope Cookery · Farmer's Delight 등)의 기구: 오른쪽 클릭 전후로 가방의 음식 수를 비교해 늘어난 만큼,
 *       그리고 열린 창의 결과 칸(제작 이벤트를 부르지 않는 것)에서 꺼낸 만큼.</li>
 * </ul>
 * 같은 방법으로 퀘스트의 만들기 목표(CRAFT)도 센다 — 요리사가 아니어도 (직업 선행 퀘스트는 직업을 고르기 전에 한다).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class CookMade {
    private CookMade() {
    }

    /** 음식에 붙는 표시: 만든 요리사의 이름. */
    public static final String TAG = "rtshop_chef";
    /** 4.3.1 요리사 장인 「잔칫상」: Lv 30 요리사가 만든 음식 — 효과 시간 두 배 (rules/FoodScale). */
    public static final String FEAST = "rtshop_feast";
    /** 요리 기구를 내는 모드 (그 블록을 오른쪽 클릭하면 앞뒤를 비교한다). */
    public static final Set<String> COOK_MODS = Set.of("kaleidoscope_cookery", "kaleidoscope_tavern", "farmersdelight", "farm_and_charm",
            "handson_delight", "candlelight", "brewinandchewin");

    public static boolean is(ItemStack s) {
        return s != null && !s.isEmpty() && s.hasTag() && s.getTag().contains(TAG, Tag.TAG_STRING);
    }

    /** 만든 요리사의 이름 ("" = 표시 없음). */
    public static String chef(ItemStack s) {
        return is(s) ? s.getTag().getString(TAG) : "";
    }

    /** 표시를 붙일 음식인가 (먹을 수 있는 것). */
    public static boolean food(ItemStack s) {
        return s != null && !s.isEmpty() && s.getItem().isEdible();
    }

    public static boolean enabled() {
        return com.rtshop.rules.FoodRules.get().chefMark;
    }

    public static boolean isCook(ServerPlayer p) {
        String job = com.rtshop.rules.FoodRules.get().chefJob;
        return job != null && !job.isBlank() && Jobs.has(p, job);
    }

    /** 표시를 붙인다 (이미 있으면 그대로). */
    public static void mark(ItemStack s, String chef) {
        if (!food(s) || is(s)) return;
        s.getOrCreateTag().putString(TAG, chef == null ? "" : chef);
    }

    /** 4.3.1: 만든 사람이 요리사 장인 (Lv 30) 이면 「잔칫상」 표시도. */
    private static void mark(ServerPlayer p, ItemStack s, String chef) {
        boolean fresh = food(s) && !is(s);
        mark(s, chef);
        if (fresh && is(s) && com.rtshop.growth.LifeMastery.master(p, "cook")) s.getOrCreateTag().putBoolean(FEAST, true);
    }

    /** 잔칫상 음식인가 (Lv 30 요리사가 만든 것). */
    public static boolean feast(ItemStack s) {
        return is(s) && s.getTag().getBoolean(FEAST);
    }

    // ------------------------------------------------------------------ 조합대 · 화로

    /**
     * 조합대 · 화로에서 꺼냈다 (QuestActs.onCrafted · onSmelted). inHand: 이벤트의 아이템이 커서에 든 그것인가 (한 번 클릭).
     * 아니면(Shift+클릭) 이미 가방에 들어갔으므로 가방에서 표시 없는 그 음식을 그만큼 찾아 붙인다.
     */
    public static void onMade(ServerPlayer p, ItemStack stack, boolean inHand) {
        if (!enabled() || !food(stack) || !isCook(p)) return;
        String name = p.getGameProfile().getName();
        mark(p, stack, name);
        if (!inHand) markInInventory(p, stack.getItem(), stack.getCount(), name);
    }

    /** 가방(커서 포함)에서 표시 없는 그 음식 n 개에 표시를 붙인다 (더미를 나눠서). 붙인 수. */
    public static int markInInventory(ServerPlayer p, Item item, int n, String chef) {
        int left = n;
        AbstractContainerMenu menu = p.containerMenu;
        ItemStack carried = menu == null ? ItemStack.EMPTY : menu.getCarried();
        if (left > 0 && !carried.isEmpty() && carried.is(item) && !is(carried) && food(carried)) {
            left -= splitMark(p, carried, left, chef, true);
        }
        List<ItemStack> items = p.getInventory().items;
        for (int i = 0; i < items.size() && left > 0; i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty() || !s.is(item) || is(s) || !food(s)) continue;
            left -= splitMark(p, s, left, chef, false);
        }
        if (left > 0) {
            for (ItemStack s : p.getInventory().offhand) {
                if (left <= 0) break;
                if (s.isEmpty() || !s.is(item) || is(s) || !food(s)) continue;
                left -= splitMark(p, s, left, chef, false);
            }
        }
        p.getInventory().setChanged();
        return n - left;
    }

    /** 더미 s 에서 k 개(많아야)에 표시를 붙인다: 다 붙이면 그 자리에서, 일부면 떼어 낸 것을 가방에 넣는다 (자리가 없으면 붙이지 않음). */
    private static int splitMark(ServerPlayer p, ItemStack s, int k, String chef, boolean carried) {
        int take = Math.min(k, s.getCount());
        if (take <= 0) return 0;
        if (take == s.getCount()) {
            mark(p, s, chef);
            return take;
        }
        ItemStack part = s.copyWithCount(take);
        mark(p, part, chef);
        if (carried) {
            // 커서의 더미는 나누지 않고 가방에 넣을 수 있을 때만
            if (!p.getInventory().add(part.copy())) return 0;
            s.shrink(take);
            return take;
        }
        s.shrink(take);
        if (!p.getInventory().add(part)) {
            s.grow(take); // 자리가 없으면 되돌린다
            return 0;
        }
        return take;
    }

    // ------------------------------------------------------------------ 요리 모드 기구 (오른쪽 클릭)

    private record Snap(Map<Item, Integer> untagged) {
    }

    private static final Map<UUID, Snap> PENDING = new HashMap<>();

    /** 표시 없는 음식의 수 (아이템마다) — 가방 · 왼손 · 커서. */
    public static Map<Item, Integer> counts(ServerPlayer p) {   // 점검에서도 부른다
        Map<Item, Integer> m = new LinkedHashMap<>();
        for (ItemStack s : p.getInventory().items) add(m, s);
        for (ItemStack s : p.getInventory().offhand) add(m, s);
        if (p.containerMenu != null) add(m, p.containerMenu.getCarried());
        return m;
    }

    private static void add(Map<Item, Integer> m, ItemStack s) {
        if (food(s) && !is(s)) m.merge(s.getItem(), s.getCount(), Integer::sum);
    }

    /** 이 사람의 만든 음식을 살펴볼 까닭이 있는가 (요리사이거나, 만들기 목표가 남았거나). */
    static boolean watching(ServerPlayer p) {
        return isCook(p) || QuestManager.wants(p, QuestDef.Type.CRAFT);   // 4.1.0: 요리사는 표시를 끈 서버에서도 (직업 경험치)
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        try {
            onUseBlock$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("CookMade.onUseBlock", rtshop$t);
        }
    }

    private static void onUseBlock$safe(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || event.getLevel().isClientSide()) return;
        BlockState st = event.getLevel().getBlockState(event.getPos());
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(st.getBlock());
        if (id == null || !COOK_MODS.contains(id.getNamespace())) return;
        if (!watching(sp)) return;
        PENDING.putIfAbsent(sp.getUUID(), new Snap(counts(sp)));
    }

    /** 오른쪽 클릭을 처리한 뒤(다음 서버 틱)에 늘어난 음식을 본다. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("CookMade.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        Map<UUID, Snap> todo = new HashMap<>(PENDING);
        PENDING.clear();
        for (Map.Entry<UUID, Snap> e : todo.entrySet()) {
            ServerPlayer sp = server == null ? null : server.getPlayerList().getPlayer(e.getKey());
            if (sp == null) continue;
            gained(sp, e.getValue().untagged(), counts(sp));
        }
    }

    /** before → now 사이에 늘어난 표시 없는 음식: 요리사면 표시, 퀘스트의 만들기 목표도 센다. */
    public static void gained(ServerPlayer sp, Map<Item, Integer> before, Map<Item, Integer> now) {   // 점검에서도 부른다
        boolean cook = enabled() && isCook(sp);
        String name = sp.getGameProfile().getName();
        for (Map.Entry<Item, Integer> n : now.entrySet()) {
            int d = n.getValue() - before.getOrDefault(n.getKey(), 0);
            if (d <= 0) continue;
            if (cook) markInInventory(sp, n.getKey(), d, name);
            com.rtshop.quest.QuestActs.made(sp, new ItemStack(n.getKey()), d);
            com.rtshop.growth.Growth.made(sp, new ItemStack(n.getKey()), d);   // 4.1.0: 요리사 직업 경험치 (요리 모드의 기구)
        }
    }

    // ------------------------------------------------------------------ 요리 모드의 결과 칸 (창)

    /** 열린 창의 결과 칸 (제작 · 굽기 이벤트를 부르지 않는 모드의 것): 칸 번호 → 지난 틱의 아이템 · 수. */
    private record Out(int menuId, Map<Integer, ItemStack> last) {
    }

    private static final Map<UUID, Out> OUTS = new HashMap<>();

    /** 모드의 결과 칸인가: 이름이 ~ResultSlot 이고, 바닐라 결과 칸(이벤트를 부르는 것)을 이어받지 않은 것. */
    static boolean modResultSlot(Slot s) {
        if (s instanceof ResultSlot || s instanceof FurnaceResultSlot) return false;
        String n = s.getClass().getName();
        return n.endsWith("ResultSlot") && !n.startsWith("net.minecraft.");
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("CookMade.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp)) return;
        AbstractContainerMenu m = sp.containerMenu;
        if (m == null || m == sp.inventoryMenu) {
            OUTS.remove(sp.getUUID());
            return;
        }
        Out o = OUTS.get(sp.getUUID());
        if (o != null && o.menuId() != m.containerId) o = null;
        Map<Integer, ItemStack> now = new HashMap<>();
        for (int i = 0; i < m.slots.size(); i++) {
            Slot s = m.slots.get(i);
            if (modResultSlot(s)) now.put(i, s.getItem().copy());
        }
        if (now.isEmpty()) {
            OUTS.remove(sp.getUUID());
            return;
        }
        if (o != null && watching(sp)) {
            for (Map.Entry<Integer, ItemStack> e : o.last().entrySet()) {
                ItemStack was = e.getValue(), is = now.getOrDefault(e.getKey(), ItemStack.EMPTY);
                if (was.isEmpty() || !food(was)) continue;
                int taken = is.isEmpty() || !ItemStack.isSameItem(is, was) ? was.getCount() : was.getCount() - is.getCount();
                if (taken <= 0) continue;
                if (enabled() && isCook(sp)) markInInventory(sp, was.getItem(), taken, sp.getGameProfile().getName());
                com.rtshop.quest.QuestActs.made(sp, was, taken);
                com.rtshop.growth.Growth.made(sp, was, taken);   // 4.1.0: 요리사 직업 경험치 (요리 모드의 결과 칸)
            }
        }
        OUTS.put(sp.getUUID(), new Out(m.containerId, now));
    }

    // ------------------------------------------------------------------ 설명 (화면)

    /** 음식 설명에 덧붙일 줄 (화면 쪽에서 부른다). */
    public static void tooltip(ItemStack s, List<Component> tip) {
        if (!is(s)) return;
        String who = chef(s);
        double bonus = com.rtshop.rules.FoodScale.clientChefBonus, time = com.rtshop.rules.FoodScale.clientChefTime;
        if (!com.rtshop.rules.FoodScale.clientChefMark) return;
        boolean feast = feast(s);
        if (feast) time = Math.max(time, com.rtshop.growth.LifeMastery.FEAST_TIME);   // 4.3.1 「잔칫상」
        tip.add(Component.translatable("rtshop.chef.made_by", who.isEmpty() ? "?" : who).withStyle(ChatFormatting.GOLD));
        tip.add(Component.translatable("rtshop.chef.bonus", Math.round(bonus * 100), trim(time)).withStyle(ChatFormatting.YELLOW));
        if (feast) tip.add(Component.translatable("rtshop.chef.feast").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.valueOf(Math.round(v * 100) / 100.0);
    }
}
