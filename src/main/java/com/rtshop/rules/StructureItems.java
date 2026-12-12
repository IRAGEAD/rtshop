package com.rtshop.rules;

import com.rtshop.RtShop;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.9.7 (사용자 12-12 23:10 「내가 전에 말했듯이 상자나 야생에서 모든 방법으로 얻을 수 없도록 막은 조치는 완벽히 된거야?」):
 * 건축물에 처음부터 놓인 물건 — 액자 · 갑옷 거치대에 걸린 것, 전리품 표 없이 미리 채운 보관함 · 수레 상자의 것 — 은 전리품 규칙(LootRules)을 거치지 않는다.
 * 새로 만들어진 땅(처음으로 완성된 청크)에서만, 그 안의 그런 물건 가운데 야생 상자에서 나오지 않는 것(ItemPolicy.structureBanned)을 지운다.
 * <ul>
 * <li>보관함: 전리품 표가 걸린 것은 열 때 규칙이 적용되므로 그대로. 미리 채운 것은 칸마다 (Container · 아이템 손잡이 · 그 밖은 저장 글).</li>
 * <li>액자 · 갑옷 거치대 · 수레 상자 · 떨어진 물건: 땅이 완성될 때 함께 세계에 들어오는 것 (그 땅의 「새 청크」 알림 바로 앞에 들어온다).</li>
 * </ul>
 * 이미 있던 땅 · 사람이 놓은 것은 건드리지 않는다 (새 청크 알림은 처음 완성될 때 한 번뿐, 사람은 아직 그 땅에 손댈 수 없다). 끄기: item_policy.json 의 structureLikeChest.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StructureItems {
    private StructureItems() {
    }

    /** 점검용: 지운 물건 수 (보관함 · 엔티티). */
    public static volatile int removedBlockItemsForTest, removedEntityItemsForTest;
    /** 점검용: 마지막으로 지운 물건 몇 개. */
    public static final List<String> lastRemoved = new ArrayList<>();

    /** 땅이 완성되는 동안 세계에 들어온 엔티티 (그 땅의 새 청크 알림을 기다림). 청크 → 엔티티. 같은 틱 안에서만 쓴다. */
    private static final Map<Long, List<WeakReference<Entity>>> PENDING = new HashMap<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        try {
            onJoin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StructureItems.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent event) {
        if (event.isCanceled() || !event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel)) return;
        Entity e = event.getEntity();
        if (!holdsItems(e)) return;
        synchronized (PENDING) {
            PENDING.computeIfAbsent(e.chunkPosition().toLong(), k -> new ArrayList<>()).add(new WeakReference<>(e));
        }
    }

    /** 건축물이 놓을 수 있는 물건을 가진 엔티티인가. */
    static boolean holdsItems(Entity e) {
        return e instanceof ItemFrame || e instanceof ArmorStand || e instanceof ContainerEntity || e instanceof ItemEntity;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChunkLoad(ChunkEvent.Load event) {
        try {
            onChunkLoad$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StructureItems.onChunkLoad", rtshop$t);
        }
    }

    private static void onChunkLoad$safe(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        List<WeakReference<Entity>> joined;
        synchronized (PENDING) {
            joined = PENDING.remove(chunk.getPos().toLong());
        }
        if (!event.isNewChunk() || !enabled()) return;   // 디스크에서 읽은 땅: 그대로
        sanitizeChunk(chunk, joined);
    }

    /** 새로 완성된 땅: 미리 채운 보관함과 함께 들어온 엔티티의 물건을 정리한다. */
    public static void sanitizeChunk(LevelChunk chunk, List<WeakReference<Entity>> joined) {
        for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values())) {
            try {
                sanitizeBlockEntity(be);
            } catch (Throwable t) {
                RtShop.LOGGER.debug("[rtshop] 건축물 보관함 정리 실패: {}", t.toString());
            }
        }
        if (joined == null) return;
        for (WeakReference<Entity> ref : joined) {
            Entity e = ref.get();
            if (e == null || e.isRemoved()) continue;
            try {
                sanitizeEntity(e);
            } catch (Throwable t) {
                RtShop.LOGGER.debug("[rtshop] 건축물 엔티티 정리 실패: {}", t.toString());
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StructureItems.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        synchronized (PENDING) {
            if (!PENDING.isEmpty()) PENDING.clear();   // 새 청크 알림이 오지 않은 것 (디스크에서 읽은 엔티티) 은 버린다
        }
    }

    static boolean enabled() {
        try {
            ItemPolicy.Config c = ItemPolicy.get();
            return c.enabled && c.structureLikeChest;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean banned(ItemStack s) {
        return s != null && !s.isEmpty() && ItemPolicy.structureBanned(s);
    }

    private static void note(ItemStack s, String where) {
        synchronized (lastRemoved) {
            lastRemoved.add(where + " " + net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()));
            while (lastRemoved.size() > 20) lastRemoved.remove(0);
        }
    }

    /** 미리 채운 보관함 (전리품 표가 걸린 것은 그대로). 지운 수. */
    public static int sanitizeBlockEntity(BlockEntity be) {
        if (be == null) return 0;
        CompoundTag saved = be.saveWithoutMetadata();
        if (saved.contains("LootTable", Tag.TAG_STRING)) return 0;   // 열 때 전리품 규칙이 적용된다
        int n = 0;
        String where = String.valueOf(net.minecraftforge.registries.ForgeRegistries.BLOCK_ENTITY_TYPES.getKey(be.getType()));
        if (be instanceof Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (banned(s)) {
                    note(s, where);
                    c.setItem(i, ItemStack.EMPTY);
                    n++;
                }
            }
        } else {
            IItemHandler h = be.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
            if (h != null) {
                for (int i = 0; i < h.getSlots(); i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (!banned(s)) continue;
                    note(s, where);
                    if (h instanceof IItemHandlerModifiable m) m.setStackInSlot(i, ItemStack.EMPTY);
                    else h.extractItem(i, s.getCount(), false);
                    n++;
                }
            } else {
                // 손잡이도 없는 것 (책상 위의 책 · 주크박스 · 수상한 모래 같은 것): 저장 글의 「진짜 물건」 칸만 (REAL_KEYS) 지우고 다시 읽힌다 —
                // 한 칸짜리는 빈 물건으로 바꿔 옛 값이 남지 않게. 소환기의 몹 설정 · Create 의 주파수/거름망 같은 「모양만 물건」 은 건드리지 않는다
                // (몹이 든 장비는 잡을 때 드랍 규칙으로 빠지고, 주파수를 바꾸면 건축물의 장치가 망가진다).
                int[] cut = {0};
                if (cutReal(saved, cut, where)) {
                    be.load(saved);
                    n += cut[0];
                }
            }
        }
        if (n > 0) {
            be.setChanged();
            removedBlockItemsForTest += n;
        }
        return n;
    }

    /** 블록 엔티티의 저장 글에서 실제로 꺼낼 수 있는 물건이 담기는 칸 (맨 위 칸만 본다). */
    public static final java.util.Set<String> REAL_KEYS = java.util.Set.of("Items", "Item", "item", "Book", "RecordItem", "HeldItem", "Inventory");

    /** 맨 위의 REAL_KEYS 칸에서만 막을 물건을 지운다 — 목록에서는 빼고, 한 칸짜리는 빈 물건으로. 바꿨으면 true. */
    static boolean cutReal(CompoundTag tag, int[] cut, String where) {
        boolean changed = false;
        for (String k : REAL_KEYS) {
            Tag t = tag.get(k);
            if (t instanceof CompoundTag c && isItem(c)) {
                ItemStack s = ItemStack.of(c);
                if (banned(s)) {
                    note(s, where);
                    tag.put(k, ItemStack.EMPTY.save(new CompoundTag()));
                    cut[0]++;
                    changed = true;
                }
            } else if (t instanceof ListTag l && l.getElementType() == Tag.TAG_COMPOUND) {
                for (int i = l.size() - 1; i >= 0; i--) {
                    CompoundTag c = l.getCompound(i);
                    if (!isItem(c)) continue;
                    ItemStack s = ItemStack.of(c);
                    if (banned(s)) {
                        note(s, where);
                        l.remove(i);
                        cut[0]++;
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    /** 저장 글 안의 물건 (id + Count) 가운데 막을 것을 지운다 — 목록에서는 빼고, 한 칸짜리는 빈 물건으로. 바꿨으면 true. (점검 목록용 — 정리에는 cutReal) */
    static boolean cutItems(CompoundTag tag, int[] cut, String where) {
        boolean changed = false;
        for (String k : new ArrayList<>(tag.getAllKeys())) {
            Tag t = tag.get(k);
            if (t instanceof CompoundTag c) {
                if (isItem(c)) {
                    ItemStack s = ItemStack.of(c);
                    if (banned(s)) {
                        note(s, where);
                        tag.put(k, ItemStack.EMPTY.save(new CompoundTag()));
                        cut[0]++;
                        changed = true;
                    }
                } else if (cutItems(c, cut, where)) {
                    changed = true;
                }
            } else if (t instanceof ListTag l && l.getElementType() == Tag.TAG_COMPOUND) {
                for (int i = l.size() - 1; i >= 0; i--) {
                    CompoundTag c = l.getCompound(i);
                    if (isItem(c)) {
                        ItemStack s = ItemStack.of(c);
                        if (banned(s)) {
                            note(s, where);
                            l.remove(i);
                            cut[0]++;
                            changed = true;
                        }
                    } else if (cutItems(c, cut, where)) {
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    /** 물건의 저장 글인가 (id 와 Count). */
    public static boolean isItem(CompoundTag c) {
        return c.contains("id", Tag.TAG_STRING) && c.contains("Count", Tag.TAG_ANY_NUMERIC);
    }

    /** 액자 · 갑옷 거치대 · 전리품 표 없이 미리 채운 수레 상자 · 떨어진 물건. 지운 수. */
    public static int sanitizeEntity(Entity e) {
        int n = 0;
        String where = String.valueOf(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(e.getType()));
        if (e instanceof ItemFrame f) {
            ItemStack s = f.getItem();
            if (banned(s)) {
                note(s, where);
                f.setItem(ItemStack.EMPTY, false);
                n++;
            }
        } else if (e instanceof ArmorStand a) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack s = a.getItemBySlot(slot);
                if (banned(s)) {
                    note(s, where);
                    a.setItemSlot(slot, ItemStack.EMPTY);
                    n++;
                }
            }
        } else if (e instanceof ContainerEntity c) {
            if (c.getLootTable() != null) return 0;   // 열 때 전리품 규칙이 적용된다
            for (int i = 0; i < c.getContainerSize(); i++) {
                ItemStack s = c.getItem(i);
                if (banned(s)) {
                    note(s, where);
                    c.setItem(i, ItemStack.EMPTY);
                    n++;
                }
            }
        } else if (e instanceof ItemEntity it) {
            if (banned(it.getItem())) {
                note(it.getItem(), where);
                it.discard();
                n++;
            }
        }
        if (n > 0) removedEntityItemsForTest += n;
        return n;
    }

    /** 점검용: 이 엔티티가 땅이 완성되는 동안 들어온 것처럼 기다리게 한다. */
    public static void pendForTest(Entity e) {
        synchronized (PENDING) {
            PENDING.computeIfAbsent(e.chunkPosition().toLong(), k -> new ArrayList<>()).add(new WeakReference<>(e));
        }
    }

    /** 점검용: 이 땅의 기다리는 엔티티를 꺼낸다 (새 청크 알림이 온 것처럼). */
    public static List<WeakReference<Entity>> takePendingForTest(ChunkPos pos) {
        synchronized (PENDING) {
            return PENDING.remove(pos.toLong());
        }
    }
}
