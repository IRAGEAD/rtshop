package com.rtshop.arrow;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingGetProjectileEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * 4.0.0 화살 바꿔 쏘기 (사용자 12-08 15:07 「화살을 바꿔가면서 쏠 수 있는 시스템」 · 15:16 「화살 바퀴」 · 「분열 화살 가로/세로」).
 * 사람마다 고른 화살(열쇠)을 기억하고, 활 · 쇠뇌가 탄을 찾을 때(LivingGetProjectileEvent) 가방 어디에 있든 그 화살부터 쏜다 —
 * 왼손에 든 화살보다도 먼저. 고른 화살이 없으면 바닐라대로 (왼손 → 가방 앞 칸부터).
 * 열쇠: 아이템 ID (물약 화살은 "#물약"), 분열 화살을 위아래로 퍼뜨릴 때는 끝에 "|v". 서버는 Forge 의 PlayerPersisted 에, 화면 쪽은 clientKey.
 * 화면 쪽 바퀴(client/ArrowWheel)가 바꾸면 /rtshop arrow pick <열쇠> 를 (UiCommandPacket 으로) 보내고, 접속할 때 서버가 저장된 것을 돌려준다 (StoryPacket ARROW).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class ArrowPick {
    private ArrowPick() {
    }

    public static final String VERTICAL = "|v";
    private static final String DATA = "rtshop_arrow_pick";
    /** 화면 쪽에서 고른 것 (같은 JVM 의 내장 서버와 섞이지 않게 화면 쪽 플레이어에게만 쓴다). */
    public static volatile String clientKey = "";

    // ------------------------------------------------------------------ 열쇠

    /** 이 화살의 열쇠 (분열의 방향은 붙이지 않음). 빈 것이면 "". */
    public static String keyOf(ItemStack s) {
        if (s == null || s.isEmpty()) return "";
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (rl == null) return "";
        if (s.is(Items.TIPPED_ARROW)) {
            ResourceLocation pot = ForgeRegistries.POTIONS.getKey(PotionUtils.getPotion(s));
            if (pot != null && PotionUtils.getPotion(s) != Potions.EMPTY) return rl + "#" + pot.getPath();
        }
        return rl.toString();
    }

    public static String base(String key) {
        return key == null ? "" : key.endsWith(VERTICAL) ? key.substring(0, key.length() - VERTICAL.length()) : key;
    }

    public static boolean vertical(String key) {
        return key != null && key.endsWith(VERTICAL);
    }

    public static boolean matches(ItemStack s, String key) {
        return !s.isEmpty() && !key.isEmpty() && keyOf(s).equals(base(key));
    }

    /** 이 사람이 지금 고른 열쇠 ("" = 고르지 않음). */
    public static String keyFor(Player p) {
        if (p == null) return "";
        if (p.level().isClientSide()) return clientKey == null ? "" : clientKey;
        CompoundTag per = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return per.getString(DATA);
    }

    /** 분열 화살을 위아래로 퍼뜨리는가 (이 사람이 「분열 · 세로」를 골라 두었는가). */
    public static boolean verticalSplit(Player p) {
        String k = keyFor(p);
        return vertical(k) && base(k).equals(RtShop.MODID + ":" + ArrowKind.SPLIT.itemId());
    }

    /** 서버: 고른 것을 기억하고 화면 쪽에 알림. */
    public static void set(ServerPlayer p, String key) {
        String k = key == null ? "" : key.trim();
        if (k.length() > 128) k = k.substring(0, 128);
        CompoundTag root = p.getPersistentData();
        CompoundTag per = root.getCompound(Player.PERSISTED_NBT_TAG);
        if (k.isEmpty()) per.remove(DATA);
        else per.putString(DATA, k);
        root.put(Player.PERSISTED_NBT_TAG, per);
        sync(p);
    }

    public static void sync(ServerPlayer p) {
        if (p instanceof net.minecraftforge.common.util.FakePlayer || p.connection == null) return;
        com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> p),
                new com.rtshop.net.StoryPacket(com.rtshop.net.StoryPacket.ARROW, keyFor(p)));
    }

    /** 가방(왼손 → 손 → 가방 앞 칸부터)에서 이 열쇠의 화살 칸 (있는 그 칸 그대로 — 활이 이 칸에서 하나를 쓴다). 없으면 빈 것. */
    public static ItemStack find(Player p, String key, Predicate<ItemStack> ammo) {
        if (key.isEmpty()) return ItemStack.EMPTY;
        ItemStack off = p.getOffhandItem();
        if (ammo.test(off) && matches(off, key)) return off;
        for (int i = 0; i < p.getInventory().items.size(); i++) {
            ItemStack s = p.getInventory().items.get(i);
            if (ammo.test(s) && matches(s, key)) return s;
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ 바퀴에 오르는 것

    /** 바퀴 · 넘기기에 오르는 칸 하나: 열쇠, 그 화살 하나(그림), 가방에 있는 수. */
    public record Choice(String key, ItemStack icon, int count) {
    }

    /** 이 무기로 쏠 수 있는 탄을 종류마다 한 칸씩 (분열 화살은 가로 · 세로 두 칸). 차례 = 바닐라 화살 · 분광 · 물약 화살 · 효과 화살(장 차례) · 그 밖. */
    public static List<Choice> choices(Player p, ItemStack weapon) {
        List<Choice> out = new ArrayList<>();
        if (p == null || !(weapon.getItem() instanceof ProjectileWeaponItem pw)) return out;
        Predicate<ItemStack> ammo = pw.getAllSupportedProjectiles();
        Map<String, int[]> counts = new LinkedHashMap<>();
        Map<String, ItemStack> icons = new LinkedHashMap<>();
        List<ItemStack> all = new ArrayList<>();
        all.add(p.getOffhandItem());
        all.addAll(p.getInventory().items);
        for (ItemStack s : all) {
            if (s.isEmpty() || !ammo.test(s)) continue;
            if (FirstFlame.is(s) && (!(weapon.getItem() instanceof net.minecraft.world.item.BowItem) || !p.getUUID().equals(FirstFlame.ownerOf(s)))) continue;
            String k = keyOf(s);
            if (k.isEmpty()) continue;
            counts.computeIfAbsent(k, x -> new int[1])[0] += s.getCount();
            icons.putIfAbsent(k, s.copyWithCount(1));
        }
        List<String> keys = new ArrayList<>(counts.keySet());
        keys.sort(Comparator.comparingInt(ArrowPick::rank).thenComparing(k -> k));
        String split = RtShop.MODID + ":" + ArrowKind.SPLIT.itemId();
        for (String k : keys) {
            out.add(new Choice(k, icons.get(k), counts.get(k)[0]));
            if (k.equals(split)) out.add(new Choice(k + VERTICAL, icons.get(k), counts.get(k)[0]));
        }
        return out;
    }

    private static int rank(String key) {
        if (key.equals("minecraft:arrow")) return 0;
        if (key.equals("minecraft:spectral_arrow")) return 1;
        if (key.startsWith("minecraft:tipped_arrow")) return 2;
        for (ArrowKind k : ArrowKind.values()) {
            if (key.equals(RtShop.MODID + ":" + k.itemId())) return 10 + k.ordinal();
        }
        if (key.equals(FirstFlame.ITEM_ID)) return 70;   // 최초의 불꽃은 화살들 맨 끝
        if (key.equals("minecraft:firework_rocket")) return 90;
        return 80;
    }

    /** 지금 것에서 dir(+1 다음 · −1 앞)만큼 넘긴 열쇠 (지금 것이 목록에 없으면 첫 칸). 목록이 비면 "". */
    public static String cycle(List<Choice> list, String now, int dir) {
        if (list.isEmpty()) return "";
        int at = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).key().equals(now)) at = i;
        if (at < 0) return list.get(dir >= 0 ? 0 : list.size() - 1).key();
        return list.get(Math.floorMod(at + dir, list.size())).key();
    }

    // ------------------------------------------------------------------ 이벤트

    /** 활 · 쇠뇌가 탄을 찾을 때: 고른 화살이 가방에 있으면 그것부터 (서버 · 화면 쪽 모두 — 화면 쪽은 당기는 모습 · 쇠뇌에 걸린 탄). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onGetProjectile(LivingGetProjectileEvent event) {
        try {
            onGetProjectile$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowPick.onGetProjectile", rtshop$t);
        }
    }

    private static void onGetProjectile$safe(LivingGetProjectileEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        ItemStack weapon = event.getProjectileWeaponItemStack();
        if (!(weapon.getItem() instanceof ProjectileWeaponItem pw)) return;
        String key = keyFor(p);
        ItemStack found = key.isEmpty() ? ItemStack.EMPTY : find(p, key, pw.getAllSupportedProjectiles());
        // 최초의 불꽃: 내 것 · 활 · 재사용 대기 아님 · 골랐거나 왼손에 들었을 때만 (아니면 다른 화살로)
        if (FirstFlame.is(found) && !FirstFlame.usable(p, found, weapon)) found = ItemStack.EMPTY;
        if (!found.isEmpty()) {
            event.setProjectileItemStack(found);
            return;
        }
        ItemStack now = event.getProjectileItemStack();
        if (FirstFlame.is(now) && !FirstFlame.usable(p, now, weapon)) event.setProjectileItemStack(FirstFlame.fallback(p, pw));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowPick.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sync(sp);
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ArrowPick.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("arrow")
                .then(Commands.literal("pick")
                        .executes(ctx -> {
                            set(ctx.getSource().getPlayerOrException(), "");
                            return 1;
                        })
                        .then(Commands.argument("key", StringArgumentType.greedyString()).executes(ctx -> {
                            set(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "key"));
                            return 1;
                        })))));
    }

    /** 시험용: 이 아이템의 열쇠. */
    public static String keyOfForTest(Item item) {
        return keyOf(new ItemStack(item));
    }
}
