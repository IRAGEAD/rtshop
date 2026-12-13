package com.rtshop.test;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.RepairRules;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopLoader;
import com.rtshop.shop.ShopServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.language.IModFileInfo;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * 장비별 모루 수리 재료 목록 (사용자 12-13 22:56 「장비 별 수리 아이템 목록을 알려줘.」) — 점검이 아니라 내보내기만 한다 (export/repair.tsv).
 * 수리 재료는 모드의 코드 (Tier · ArmorMaterial · isValidRepairItem) 에 있어 데이터로는 볼 수 없다 → 내구도 있는 모든 아이템에 모든 아이템을 대어 본다.
 * 줄: 장비 ID · 한국어 이름 (그 모드의 ko_kr, 없으면 빈칸) · 영어 이름 · 내구도 · 장비 여부 · 장비를 파는 상점 · 합치기 가능 · 재료 수 · 재료들 · RT Shop 이 더한 재료 · 살핀 범위.
 * 재료 하나: ID=한국어=영어=구할 길 (상점 이름 값 | 보스 아이템 | 상자 금지 | 블록 드랍 금지 | -).
 */
final class RepairAudit {
    private RepairAudit() {
    }

    /** 모든 아이템을 대어 보는 데 쓰는 시간의 한도 — 넘으면 남은 장비는 「Tier · 갑옷 재료에서 나온 재료들」 만 대어 본다. */
    private static final long BUDGET_MS = 150_000L;

    static void run(MinecraftServer server) {
        long t0 = System.currentTimeMillis();
        try {
            Map<String, String> ko = koreanNames();
            Map<String, String> sold = soldIndex();
            List<Item> items = new ArrayList<>();
            for (Item it : ForgeRegistries.ITEMS) items.add(it);
            List<ItemStack> all = new ArrayList<>(items.size());
            for (Item it : items) all.add(new ItemStack(it));
            // Tier · 갑옷 재료의 수리 재료에 드는 아이템 (시간이 모자랄 때 쓰는 좁은 범위)
            Set<Item> pool = new LinkedHashSet<>();
            List<Item> gears = new ArrayList<>();
            for (Item it : items) {
                ItemStack s = new ItemStack(it);
                boolean dmg;
                try {
                    dmg = s.isDamageableItem();
                } catch (Throwable t) {
                    dmg = false;
                }
                if (!dmg) continue;
                gears.add(it);
                try {
                    Ingredient ing = it instanceof TieredItem ti ? ti.getTier().getRepairIngredient()
                            : it instanceof ArmorItem ai ? ai.getMaterial().getRepairIngredient() : null;
                    if (ing != null) for (ItemStack m : ing.getItems()) pool.add(m.getItem());
                } catch (Throwable ignored) {
                }
            }
            List<ItemStack> poolStacks = new ArrayList<>();
            for (Item it : pool) poolStacks.add(new ItemStack(it));

            StringBuilder out = new StringBuilder();
            out.append("id\tko\ten\tdurability\tgear\tgear_shop\tcombinable\tmaterial_count\tmaterials\trtshop_alt\tscope\n");
            int full = 0, narrow = 0, none = 0;
            for (Item g : gears) {
                ItemStack gs = new ItemStack(g);
                ResourceLocation gid = ForgeRegistries.ITEMS.getKey(g);
                if (gid == null) continue;
                boolean wide = System.currentTimeMillis() - t0 < BUDGET_MS;
                List<Item> mats = new ArrayList<>();
                for (ItemStack c : wide ? all : poolStacks) {
                    if (c.getItem() == g) continue;
                    try {
                        if (g.isValidRepairItem(gs, c)) mats.add(c.getItem());
                    } catch (Throwable ignored) {
                    }
                }
                if (wide) full++;
                else narrow++;
                if (mats.isEmpty()) none++;
                StringBuilder ms = new StringBuilder();
                int shown = 0;
                for (Item m : mats) {
                    if (shown == 10) {
                        ms.append(" ; +").append(mats.size() - shown);
                        break;
                    }
                    if (shown > 0) ms.append(" ; ");
                    ms.append(describe(m, ko, sold));
                    shown++;
                }
                String alt = "";
                try {
                    Item a = RepairRules.materialFor(gs);
                    if (a != null) alt = describe(a, ko, sold);
                } catch (Throwable ignored) {
                }
                boolean combinable;
                try {
                    combinable = gs.isRepairable();
                } catch (Throwable t) {
                    combinable = false;
                }
                boolean gear;
                try {
                    gear = ItemPolicy.gear(g);
                } catch (Throwable t) {
                    gear = false;
                }
                out.append(gid).append('\t').append(clean(ko.getOrDefault(gs.getDescriptionId(), ""))).append('\t').append(clean(name(gs))).append('\t')
                        .append(gs.getMaxDamage()).append('\t').append(gear ? "gear" : "-").append('\t').append(sold.getOrDefault(gid.toString(), "-")).append('\t')
                        .append(combinable ? "yes" : "no").append('\t').append(mats.size()).append('\t').append(ms).append('\t').append(alt).append('\t')
                        .append(wide ? "all" : "pool").append('\n');
            }
            Path dir = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export");
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("repair.tsv"), out.toString(), StandardCharsets.UTF_8);
            RtShop.LOGGER.info("[rtshop-selftest] repair audit: {} damageable items ({} checked against all {} items, {} against {} tier materials), {} without a material, {} Korean names, {} ms",
                    gears.size(), full, all.size(), narrow, poolStacks.size(), none, ko.size(), System.currentTimeMillis() - t0);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop-selftest] repair audit failed", t);
        }
    }

    private static String name(ItemStack s) {
        try {
            return s.getHoverName().getString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String clean(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace(';', ',').replace('=', '-');
    }

    /** 재료 하나: ID=한국어=영어=구할 길. */
    private static String describe(Item m, Map<String, String> ko, Map<String, String> sold) {
        ItemStack s = new ItemStack(m);
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(m);
        String key = id == null ? "?" : id.toString();
        String how = sold.get(key);
        if (how == null) {
            List<String> flags = new ArrayList<>();
            try {
                if (ItemPolicy.bossItem(m)) flags.add("boss");
                if (ItemPolicy.chestBanned(s)) flags.add("no-chest");
                if (ItemPolicy.blockDropBanned(s)) flags.add("no-blockdrop");
                if (ItemPolicy.shopBanned(s)) flags.add("no-shop");
            } catch (Throwable ignored) {
            }
            how = flags.isEmpty() ? "-" : String.join("|", flags);
        }
        return key + "=" + clean(ko.getOrDefault(s.getDescriptionId(), "")) + "=" + clean(name(s)) + "=" + clean(how);
    }

    /** 살 수 있는 품목: 아이템 ID → "상점 값" (가장 싼 것). */
    private static Map<String, String> soldIndex() {
        Map<String, String> m = new HashMap<>();
        Map<String, Integer> best = new HashMap<>();
        try {
            ShopLoader.Loaded loaded = ShopServer.loaded();
            if (loaded == null) return m;
            for (Map.Entry<String, ShopData> sh : loaded.shops.entrySet()) {
                for (ShopData.Entry e : sh.getValue().entries) {
                    if (!e.buyable || e.price <= 0 || e.stack.isEmpty()) continue;
                    ResourceLocation id = ForgeRegistries.ITEMS.getKey(e.stack.getItem());
                    if (id == null) continue;
                    Integer b = best.get(id.toString());
                    if (b == null || e.price < b) {
                        best.put(id.toString(), e.price);
                        m.put(id.toString(), sh.getKey() + " " + e.price);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return m;
    }

    /** 모드 파일마다 assets/<이름>/lang/ko_kr.json 을 읽는다 (서버에는 영어만 올라와 있다). 바닐라 아이템의 한국어 이름은 서버 파일에 없다. */
    private static Map<String, String> koreanNames() {
        Map<String, String> ko = new LinkedHashMap<>();
        for (IModFileInfo info : ModList.get().getModFiles()) {
            try {
                Path assets = info.getFile().findResource("assets");
                if (assets == null || !Files.isDirectory(assets)) continue;
                List<Path> spaces;
                try (Stream<Path> st = Files.list(assets)) {
                    spaces = st.toList();
                }
                for (Path ns : spaces) {
                    Path f = ns.resolve("lang").resolve("ko_kr.json");
                    if (!Files.isRegularFile(f)) continue;
                    try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                        JsonElement el = JsonParser.parseReader(r);
                        if (!el.isJsonObject()) continue;
                        JsonObject o = el.getAsJsonObject();
                        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                            if (e.getValue().isJsonPrimitive()) ko.putIfAbsent(e.getKey(), e.getValue().getAsString());
                        }
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return ko;
    }
}
