package com.rtshop.shop;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 3.94.8 (EC-1, 사용자 12-03 08:11 "고대 잔해의 가격도 맞춰주고, 양동이의 보증금은 그대로 해줘. 이러한 문제가 다시는 발생하지 않도록 조합법과 상점가, 판매가 등을 확실하게 점검해줘."):
 * 돈이 불어나는 길을 한꺼번에 찾는 경제 점검. 모든 상점의 구매가 · 매입가 · 품질 배율, 직업 · 칭호 보너스의 가장 큰 값, 게임에 있는 모든 조합법(작업대 · 화로 · 모드 기계 …),
 * 주민 거래, Selling Bin 모드를 함께 본다. /rtshop export 가 export/economy_audit.txt 로 쓰고, 시험은 허용 목록 밖의 길이 하나라도 있으면 떨어진다.
 * <ul>
 * <li>A 바로 되팔기 — 어느 상점에서 사서(가장 큰 단골 할인) 어느 상점에 팔면(가장 큰 직업 · 칭호 보너스) 남는가. 쓰고 나서 돌려받는 그릇(물 양동이 → 빈 양동이)도.</li>
 * <li>B 사서 만들어 팔기 — 재료를 모두 상점에서 사서 게임의 조합법으로 만들어 팔면 남는가. 요리사의 조리 도구 요리는 수고비가 설계라 허용 (조합대 · 화로 음식은 안 됨).</li>
 * <li>C 가공해서 더 받기 — 재료를 그냥 팔 때보다 가공해서 팔 때 더 받는가 (「재료 값과 같게」). 음식은 조합대 음식만 본다 (「음식은 그대로」). 빈 양동이 보증금은 허용.</li>
 * <li>H 주민 거래 — 상점에서 산 물건을 주민에게 에메랄드로 바꿔 팔면 남는가 (치료 할인으로 1 개까지 내려간 경우까지).</li>
 * <li>S 판매함 — Selling Bin 모드의 값 표가 켜져 있으면, 상점에서 산 물건을 판매함에 넣어 받은 화폐를 NPC 에게 팔면 남는가.</li>
 * </ul>
 */
public final class EconomyAudit {
    private EconomyAudit() {
    }

    private static final double INF = RecipeSolver.INFINITE;
    /** 사람 손 없이 돌릴 수 있는(또는 수고가 거의 없는) 굽기: 음식이라도 사서 만들어 팔아 남으면 안 된다. */
    static final Set<String> AUTO_TYPES = Set.of("minecraft:smelting", "minecraft:smoking", "minecraft:blasting", "minecraft:campfire_cooking");
    /** 허용 목록: 재료보다 비싸게 사 주어도 되는 것 (까닭). */
    public static final Map<String, String> ALLOW = Map.of(
            "minecraft:bucket", "빈 양동이 보증금 450 G (사용자 12-03 08:11 「양동이의 보증금은 그대로」)");

    /** 점검에 쓰는 효과의 가장 큰 값. */
    public static final class Effects {
        public double discountPct;
        public double titleSellPct;
        public double fishSell;
        public double oreSell;
        public double dishSell;

        public static Effects max() {
            Effects fx = new Effects();
            try {
                com.rtshop.rank.Ranks.Config rc = com.rtshop.rank.Ranks.get();
                if (rc.enabled) {
                    for (com.rtshop.rank.Ranks.TitleDef t : rc.titles) {
                        if ("buy_discount".equals(t.effect)) fx.discountPct = Math.max(fx.discountPct, t.value);
                        if ("sell_bonus".equals(t.effect)) fx.titleSellPct = Math.max(fx.titleSellPct, t.value);
                    }
                }
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop] 경제 점검: 칭호 설정을 읽지 못했습니다", t);
            }
            fx.fishSell = jobMax("fishSell");
            fx.oreSell = jobMax("oreSell");
            fx.dishSell = jobMax("dishSell");
            return fx;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "칭호 단골 할인 %.1f%% · 장사 수완 +%.1f%% · 어부 +%.0f%% · 광부 +%.0f%% · 요리사 +%.0f%% (한 개 %.0f G 까지)",
                    discountPct, titleSellPct, fishSell * 100, oreSell * 100, dishSell * 100, PricingConfig.get().dishBonusCap);
        }
    }

    /** 직업 보너스의 가장 큰 값: 전투 · 생활 직업 칸마다 가장 큰 값의 합 (Jobs.stat 과 같은 셈). */
    static double jobMax(String key) {
        Map<String, Double> best = new LinkedHashMap<>();
        try {
            for (com.rtshop.job.JobConfig.JobDef j : com.rtshop.job.JobConfig.get().jobs.values()) {
                best.merge(String.valueOf(j.slot), Math.max(0, j.param(key, 0)), Math::max);
            }
        } catch (Throwable t) {
            return 0;
        }
        double v = 0;
        for (double b : best.values()) v += b;
        return v;
    }

    public static final class Finding {
        public final String kind;
        public final String item;
        public final double gain;
        public final String detail;
        /** null = 고쳐야 할 길, 아니면 허용한 까닭. */
        public final String allowed;

        Finding(String kind, String item, double gain, String detail, String allowed) {
            this.kind = kind;
            this.item = item;
            this.gain = gain;
            this.detail = detail;
            this.allowed = allowed;
        }

        public String line() {
            return String.format(Locale.ROOT, "%s %s +%.2f G | %s%s", kind, item, gain, detail, allowed == null ? "" : " | 허용: " + allowed);
        }
    }

    public static final class Report {
        public final List<Finding> findings = new ArrayList<>();
        public final List<String> info = new ArrayList<>();
        public final Map<String, Integer> counts = new LinkedHashMap<>();
        public Effects fx;
        public long millis;

        public List<Finding> violations() {
            List<Finding> v = new ArrayList<>();
            for (Finding f : findings) if (f.allowed == null) v.add(f);
            return v;
        }

        public List<String> violationLines() {
            List<String> v = new ArrayList<>();
            for (Finding f : violations()) v.add(f.line());
            return v;
        }

        public int allowedCount() {
            return findings.size() - violations().size();
        }
    }

    /** 마지막 점검 결과 (시험 · 내보내기가 읽는다). */
    public static volatile Report last;

    // ------------------------------------------------------------------ 상점 값

    /** 이 품목을 (가장 큰 효과로) 살 때 1개 값: 단골 할인 · 한 개씩 살 때의 반올림까지. */
    static double buyEff(ShopLoader.Loaded l, Effects fx, ShopData.Entry e) {
        if (e.price <= 0) return 0;
        long one = ShopServer.discounted(l, e.stack, e.price, fx.discountPct);
        double exact = ShopServer.noDiscount(l, e.stack) || fx.discountPct <= 0 ? e.price : e.price * (1.0 - Math.min(100, fx.discountPct) / 100.0);
        return Math.min(one, exact);
    }

    /** 이 품목에 이 아이템을 (가장 큰 효과로) 팔 때 1개 값. */
    static double sellEff(ShopLoader.Loaded l, Effects fx, ShopData d, ShopData.Entry e, ItemStack s) {
        return ShopServer.sellUnitWith(l, e, d.sellUnitFor(e, s), fx.fishSell, fx.oreSell, fx.dishSell, fx.titleSellPct, fx.discountPct);
    }

    /** 3.94.13 (CK-7 ①): 요리사 본전 값을 받는 조합대 음식인가 (식당에서 재료를 산 값만큼). */
    static boolean cookEvenItem(ShopLoader.Loaded l, String id) {
        ShopLoader.Price p = l == null || id == null ? null : l.prices.get(id);
        return p != null && p.cookEven > 0;
    }

    /** 이 아이템(꼬리표 포함 그대로)을 어느 상점에 팔 때 가장 많이 받는 1개 값 (가장 큰 효과). 팔 곳이 없으면 0. where[0] = 상점. */
    static double bestSell(ShopLoader.Loaded l, Effects fx, ItemStack s, String[] where) {
        double best = 0;
        if (l == null) return 0;
        for (ShopData d : l.shops.values()) {
            int idx = d.findSellEntry(s);
            if (idx < 0) continue;
            ShopData.Entry e = d.entries.get(idx);
            if (!e.sellable) continue;
            double v = sellEff(l, fx, d, e, s);
            if (v > best) {
                best = v;
                if (where != null) where[0] = d.id;
            }
        }
        return best;
    }

    /** 이 아이템(꼬리표 그대로)을 어느 상점에서 가장 싸게 사는 1개 값 (가장 큰 할인). 살 곳이 없으면 INF. */
    static double bestBuy(ShopLoader.Loaded l, Effects fx, ItemStack s, String[] where) {
        double best = INF;
        if (l == null) return best;
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (!e.buyable || e.price <= 0 || !ItemStack.isSameItemSameTags(e.stack, s)) continue;
                double v = buyEff(l, fx, e);
                if (v < best) {
                    best = v;
                    if (where != null) where[0] = d.id + " " + e.price + " G";
                }
            }
        }
        return best;
    }

    /** 지금 가격표 · 가장 큰 효과로: 에메랄드 1 개를 NPC 에게 파는 값 (주민 거래 하한용). */
    public static double emeraldValueNow() {
        return bestSell(ShopServer.loaded(), Effects.max(), new ItemStack(Items.EMERALD), null);
    }

    /** 지금 가격표 · 가장 큰 할인으로: 이 아이템 1 개를 NPC 상점에서 사는 값 (살 수 없으면 INF). */
    public static double buyNow(ItemStack s) {
        ItemStack one = s.copy();
        one.setCount(1);
        return bestBuy(ShopServer.loaded(), Effects.max(), one, null);
    }

    // ------------------------------------------------------------------ 점검

    public static Report run(ShopLoader.Loaded l, MinecraftServer server) {
        long t0 = System.currentTimeMillis();
        Report rep = new Report();
        Effects fx = Effects.max();
        rep.fx = fx;
        if (l == null) {
            rep.info.add("가격표가 없습니다");
            last = rep;
            return rep;
        }
        Object[] typical = RecipeSolver.typicalForTest();
        try {
            RecipeSolver.setTypical(null, Set.of());   // 점검은 가장 싼 길로 (보통 재료 기준은 값을 정할 때만)
            direct(l, fx, rep);
            containers(l, fx, rep);
            recipes(l, fx, rep, server);
            if (server != null) {
                villagers(l, fx, rep, server);
                sellingBin(l, fx, rep, server);
            }
            consistency(l, rep);
            rep.counts.put("본전 품목 — 단골 할인 없음", l.noDiscount.size());
            rep.counts.put("본전 품목 — 장사 수완 · 직업 보너스 없음", l.noSellBonus.size());
            rep.info.add("본전 품목, 단골 할인 없음: " + new java.util.TreeSet<>(l.noDiscount));
            rep.info.add("본전 품목, 장사 수완 · 직업 판매 보너스 없음: " + new java.util.TreeSet<>(l.noSellBonus));
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop] 경제 점검 실패", t);
            rep.findings.add(new Finding("!", "-", 0, "점검 중 오류: " + t, null));
        } finally {
            RecipeSolver.restoreTypicalForTest(typical);
            RecipeSolver.setRefunds(ShopLoader.refunds(l.prices, PricingConfig.get()));
        }
        rep.millis = System.currentTimeMillis() - t0;
        last = rep;
        return rep;
    }

    /** A: 같은 물건을 사서 그대로 되팔기 (상점 사이 차익 · 품질 배율 · 칩 환전 포함). */
    private static void direct(ShopLoader.Loaded l, Effects fx, Report rep) {
        int pairs = 0;
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (!e.buyable || e.price <= 0 || e.stack.isEmpty()) continue;
                double b = buyEff(l, fx, e);
                for (ShopData d2 : l.shops.values()) {
                    int idx = d2.findSellEntry(e.stack);
                    if (idx < 0) continue;
                    ShopData.Entry e2 = d2.entries.get(idx);
                    if (!e2.sellable) continue;
                    pairs++;
                    double s = sellEff(l, fx, d2, e2, e.stack);
                    if (s > b + 1.0e-6) {
                        String id = ShopLoader.itemId(e.stack) + (ShopLoader.isPlain(e.stack) ? "" : " " + e.stack.getTag());
                        rep.findings.add(new Finding("A 바로 되팔기", id, s - b, String.format(Locale.ROOT, "%s 에서 %d G (할인 뒤 %.2f) → %s 에 %.2f G (기본 %.2f)",
                                d.id, e.price, b, d2.id, s, d2.sellUnitFor(e2, e.stack)), ALLOW.get(ShopLoader.itemId(e.stack))));
                    }
                }
            }
        }
        rep.counts.put("A 사고팔기 쌍", pairs);
    }

    /** A: 사서 쓰고 돌려받는 그릇을 되팔기 (물 양동이 → 빈 양동이, 꿀병 → 유리병 …). */
    private static void containers(ShopLoader.Loaded l, Effects fx, Report rep) {
        int n = 0;
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (!e.buyable || e.price <= 0 || e.stack.isEmpty()) continue;
                ItemStack rem = e.stack.hasCraftingRemainingItem() ? e.stack.getCraftingRemainingItem() : ItemStack.EMPTY;
                if (rem.isEmpty() || rem.is(e.stack.getItem())) continue;
                n++;
                String[] at = {null};
                double s = bestSell(l, fx, rem, at) * rem.getCount();
                double b = buyEff(l, fx, e);
                if (s > b + 1.0e-6) {
                    rep.findings.add(new Finding("A 그릇 되팔기", ShopLoader.itemId(e.stack), s - b, String.format(Locale.ROOT,
                            "%s 에서 %d G (할인 뒤 %.2f) → 쓰고 남은 %s 를 %s 에 %.2f G", d.id, e.price, b, ShopLoader.itemId(rem), at[0], s), null));
                }
            }
        }
        rep.counts.put("A 그릇", n);
    }

    /** 점검에 쓰는 조합법: 값 계산이 읽은 조합법 가운데 게임에 실제로 있는 것 + 파일 없이 게임에만 있는 조합법(KubeJS · 코드로 더한 것). */
    static List<RecipeSolver.Recipe> usable(ShopLoader.Loaded l, MinecraftServer server, Report rep) {
        List<RecipeSolver.Recipe> out = new ArrayList<>();
        Set<String> blocked = Set.of();
        try {
            blocked = com.rtshop.rules.RecipeRules.get().disabled;
        } catch (Throwable ignored) {
        }
        net.minecraft.world.item.crafting.RecipeManager rm = server == null ? null : server.getRecipeManager();
        Set<String> ids = new HashSet<>();
        int notInGame = 0;
        int noMachine = 0;
        for (RecipeSolver.Recipe r : ShopLoader.inGameRecipes(l.scan)) {
            if (ShopLoader.isFlexRecipe(r) || ShopLoader.blockedByOperator(r, blocked)) continue;
            if (machineBanned(r.type)) {
                noMachine++;   // 조합법을 통째로 막은 모드의 기계(Create 의 분쇄기 등)로만 하는 가공: 기계를 만들 수 없다
                continue;
            }
            ids.add(r.id);
            if (rm != null) {
                ResourceLocation rid = ResourceLocation.tryParse(r.id);
                if (rid == null || rm.byKey(rid).isEmpty()) {
                    notInGame++;
                    continue;
                }
            }
            out.add(r);
        }
        int extra = 0;
        int shownOnly = 0;
        if (rm != null) {
            for (Recipe<?> rec : rm.getRecipes()) {
                try {
                    String id = rec.getId().toString();
                    if (ids.contains(id) || rec.isSpecial()) continue;
                    ItemStack res = rec.getResultItem(server.registryAccess());
                    if (res == null || res.isEmpty()) continue;
                    if (rec instanceof net.minecraft.world.item.crafting.CraftingRecipe cr && displayOnly(cr, res, server)) {
                        shownOnly++;   // 4.10.9: 보이는 결과는 안내용이고 실제로는 넣은 것을 돌려주는 조합법 (Starcatcher 5 의 낚시 상자 보트 염색)
                        if (shownOnly <= 20) rep.info.add("G= 보이는 결과와 실제 결과가 다른 조합법 (넣은 것을 그대로 돌려줌 — 점검에서 뺌): " + id + " (보이는 결과 " + ShopLoader.itemId(res) + ")");
                        continue;
                    }
                    RecipeSolver.Recipe r = new RecipeSolver.Recipe();
                    r.id = id;
                    ResourceLocation type = ForgeRegistries.RECIPE_TYPES.getKey(rec.getType());
                    r.type = type == null ? "?" : type.toString();
                    ResourceLocation rid = ForgeRegistries.ITEMS.getKey(res.getItem());
                    if (rid == null) continue;
                    r.outputs.add(new RecipeSolver.Out(rid.toString(), res.getCount()));
                    for (Ingredient ing : rec.getIngredients()) {
                        if (ing == null || ing.isEmpty()) continue;
                        RecipeSolver.Ing in = new RecipeSolver.Ing();
                        for (ItemStack st : ing.getItems()) {
                            ResourceLocation k = ForgeRegistries.ITEMS.getKey(st.getItem());
                            if (k != null && !in.alts.contains(k.toString())) in.alts.add(k.toString());
                            if (in.alts.size() >= 64) break;
                        }
                        if (!in.alts.isEmpty()) r.ingredients.add(in);
                    }
                    if (r.ingredients.isEmpty() || ShopLoader.blockedByOperator(r, blocked) || !ShopLoader.inGame(r) || machineBanned(r.type)) continue;
                    out.add(r);
                    extra++;
                    // 3.94.10 (MT-2 검토): 파일 해석이 읽지 않아 게임에서 다시 읽은 조합법 — 게임의 재료 목록에는 액체 · 그릇이 빠질 수 있다 (B&C 우유 담기: 빈 양동이 450 → 우유 양동이 451 G)
                    if (extra <= 40) {
                        StringBuilder ins = new StringBuilder();
                        for (RecipeSolver.Ing in : r.ingredients) {
                            if (ins.length() > 0) ins.append(", ");
                            ins.append(in.alts.get(0)).append(in.alts.size() > 1 ? " 외 " + (in.alts.size() - 1) : "");
                        }
                        rep.info.add(String.format(Locale.ROOT, "G? 게임에서만 읽은 조합법 (재료가 다 들었는지 확인 — 액체 · 그릇이 빠지면 돈 불리기로 보임): %s [%s] %s → %s",
                                r.id, r.type, ins, r.outputs.get(0).item));
                    }
                } catch (Throwable ignored) {
                    // 결과를 읽을 수 없는 조합법은 건너뜀
                }
            }
        }
        rep.counts.put("조합법 (값 계산이 읽은 것 가운데 게임에 있는 것)", out.size() - extra);
        rep.counts.put("조합법 (게임에만 있는 것 — KubeJS · 코드)", extra);
        rep.counts.put("조합법 파일은 있으나 게임에 없는 것", notInGame);
        rep.counts.put("조합법 (보이는 결과가 안내용 — 넣은 것을 돌려줌)", shownOnly);
        rep.counts.put("기계를 만들 수 없는 조합법 (item_policy recipeBanMods 의 종류)", noMachine);
        return out;
    }

    /**
     * 4.10.9 (사용자 12-18 19:56 「starcatcher 모드를 업데이트하는 것이 아예 안되는 건지 알아봐 주고, 문제되는 부분을 알려주거나 해결해줘.」):
     * 조합법이 보여 주는 결과가 안내용일 뿐이고 실제로는 넣은 물건을 돌려주는가. Starcatcher 5 의 낚시 상자 보트 염색 (starcatcher:tackle_box_dye) 은
     * 어떤 나무의 보트를 넣든 「참나무 보트」 를 결과로 보여 주지만 실제로는 넣은 보트에 색만 입혀 돌려준다 — 보이는 결과로 셈하면 가문비 보트 + 염료 (607 G) 로
     * 참나무 보트 (615 G) 를 만드는 돈 불리기로 보인다 (모드팩 시험 50280923770 의 16건).
     * 보이는 결과가 재료 칸에도 들어갈 수 있는 조합법만, 그 결과가 아닌 다른 재료를 넣어 실제로 만들어 본다. 만들어진 것이 보이는 결과와 다르면 true.
     */
    public static boolean displayOnly(net.minecraft.world.item.crafting.CraftingRecipe cr, ItemStack shown, MinecraftServer server) {
        try {
            List<Ingredient> ings = new ArrayList<>();
            for (Ingredient ing : cr.getIngredients()) if (ing != null && !ing.isEmpty()) ings.add(ing);
            if (ings.isEmpty() || ings.size() > 9) return false;
            boolean among = false;
            for (Ingredient ing : ings) {
                for (ItemStack st : ing.getItems()) {
                    if (st.is(shown.getItem())) {
                        among = true;
                        break;
                    }
                }
                if (among) break;
            }
            if (!among) return false;
            net.minecraft.world.inventory.AbstractContainerMenu menu = new net.minecraft.world.inventory.AbstractContainerMenu(null, -1) {
                @Override
                public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) {
                    return ItemStack.EMPTY;
                }

                @Override
                public boolean stillValid(net.minecraft.world.entity.player.Player player) {
                    return false;
                }
            };
            net.minecraft.world.inventory.TransientCraftingContainer grid = new net.minecraft.world.inventory.TransientCraftingContainer(menu, 3, 3);
            int i = 0;
            for (Ingredient ing : ings) {
                ItemStack pick = null;
                for (ItemStack st : ing.getItems()) {
                    if (!st.is(shown.getItem())) {
                        pick = st;
                        break;
                    }
                }
                if (pick == null) pick = ing.getItems()[0];
                grid.setItem(i++, pick.copyWithCount(1));
            }
            if (!cr.matches(grid, server.overworld())) return false;
            ItemStack made = cr.assemble(grid, server.registryAccess());
            return made != null && !made.isEmpty() && !made.is(shown.getItem());
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean machineBanned(String type) {
        return ShopLoader.machineBanned(type);
    }

    static boolean food(ShopLoader.Loaded l, String id) {
        ShopLoader.Price p = l.prices.get(id);
        if (p != null && (p.dynamicFood || p.stack.isEdible())) return true;
        if (l.solved != null && l.solved.processed.contains(id)) return true;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        Item it = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
        return it != null && it != Items.AIR && it.isEdible();
    }

    /** 고른 재료 가운데 상점에서 바로 사지 않고 다른 조합법으로 만든 것(손질한 재료)이 있는가. */
    static boolean prepared(RecipeSolver.Flow f, Map<String, Double> pcost, Map<String, Double> buyMin) {
        for (RecipeSolver.Pick p : f.picks) {
            Double c = pcost.get(p.item);
            Double b = buyMin.get(p.item);
            if (c != null && (b == null || c < b - 1.0e-9)) return true;
        }
        return false;
    }

    static boolean crafting(RecipeSolver.Recipe r) {
        return r.type != null && r.type.startsWith("minecraft:crafting");
    }

    private static String picks(RecipeSolver.Flow f) {
        StringBuilder sb = new StringBuilder();
        for (RecipeSolver.Pick p : f.picks) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(p.count == Math.rint(p.count) ? String.valueOf((long) p.count) : String.format(Locale.ROOT, "%.2f", p.count)).append(' ').append(p.item);
        }
        return sb.toString();
    }

    /** 재료 값이 어디서 왔는지: NPC 매입가가 아니라 다른 조합법으로 셈한 재료는 「← 그 조합법」 (점검 보고서에서 원인을 찾으려고). */
    private static String origins(RecipeSolver.Flow f, Map<String, Double> sup, Map<String, Double> values, List<RecipeSolver.Recipe> usable, RecipeSolver.Env env) {
        StringBuilder sb = new StringBuilder();
        for (RecipeSolver.Pick p : f.picks) {
            Double own = sup.get(p.item);
            Double v = values.get(p.item);
            if (v == null || (own != null && own <= v + 1.0e-9)) continue;
            String by = null;
            double best = INF;
            for (RecipeSolver.Recipe r : usable) {
                boolean makes = false;
                for (RecipeSolver.Out o : r.outputs) makes |= o.item.equals(p.item);
                if (!makes) continue;
                RecipeSolver.Flow g = RecipeSolver.flow(r, values, env);
                double n = 0;
                for (RecipeSolver.Out o : g.outs) if (o.item.equals(p.item)) n += o.count;
                if (g.in < INF && n > 0 && g.in / n < best) {
                    best = g.in / n;
                    by = r.id + " [" + r.type + "] " + picks(g);
                }
            }
            sb.append(" · ").append(p.item).append(String.format(Locale.ROOT, " %.3f", v)).append(by == null ? "" : " ← " + by);
        }
        return sb.toString();
    }

    private static String outs(RecipeSolver.Flow f) {
        StringBuilder sb = new StringBuilder();
        for (RecipeSolver.Out o : f.outs) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(o.count == Math.rint(o.count) ? String.valueOf((long) o.count) : String.format(Locale.ROOT, "%.2f", o.count)).append(' ').append(o.item);
        }
        return sb.toString();
    }

    /** B · C: 모든 조합법. */
    private static void recipes(ShopLoader.Loaded l, Effects fx, Report rep, MinecraftServer server) {
        if (l.scan == null || l.scan.env == null) {
            rep.info.add("조합법을 읽지 않은 가격표라 조합법 점검을 건너뜁니다");
            return;
        }
        PricingConfig pc = PricingConfig.get();
        double ratio = pc.sellRatio > 0 ? pc.sellRatio : 0.5;
        List<RecipeSolver.Recipe> usable = usable(l, server, rep);
        // 일반 아이템마다: 가장 싸게 사는 값(할인) · 가장 많이 받는 값(보너스) · 기본 매입가
        Map<String, Double> buyMin = new HashMap<>();
        Map<String, Double> sellMax = new HashMap<>();
        Map<String, String> sellAt = new HashMap<>();
        Map<String, Double> sellBase = new HashMap<>();
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (e.stack.isEmpty() || !ShopLoader.isPlain(e.stack)) continue;
                String id = ShopLoader.itemId(e.stack);
                if (e.buyable && e.price > 0) buyMin.merge(id, buyEff(l, fx, e), Math::min);
                if (!e.sellable) continue;
                ItemStack plain = new ItemStack(e.stack.getItem());
                int idx = d.findSellEntry(plain);
                if (idx < 0) continue;
                ShopData.Entry se = d.entries.get(idx);
                double v = sellEff(l, fx, d, se, plain);
                if (v > sellMax.getOrDefault(id, 0.0)) {
                    sellMax.put(id, v);
                    sellAt.put(id, d.id);
                }
                // 3.94.13 (CK-7 ①): C(내 재료를 가공해서 팔기)는 요리사가 아닌 사람의 값으로 — 요리사 본전 값은 '재료를 산 값'이라 재료를 그냥 판 값보다 크다 (고른 설계)
                if (!se.cookEven) sellBase.merge(id, d.sellUnitFor(se, plain), Math::max);
            }
        }
        RecipeSolver.Config cfg0 = new RecipeSolver.Config();
        // ---- B: 재료를 모두 사서 만들어 팔기
        RecipeSolver.setRefunds(sellMax);   // 돌려받는 그릇은 가장 많이 받는 값에 판다고 본다
        Map<String, Double> pcostBuy = RecipeSolver.purchaseCosts(buyMin, usable, l.scan.env, cfg0);
        int bChecked = 0;
        int bFood = 0;
        for (RecipeSolver.Recipe r : usable) {
            RecipeSolver.Flow f = RecipeSolver.flow(r, pcostBuy, l.scan.env);
            if (f.in >= INF || f.outs.isEmpty()) continue;
            double out = 0;
            double foodV = 0;
            String main = null;
            double mainV = -1;
            for (RecipeSolver.Out o : f.outs) {
                Double s = sellMax.get(o.item);
                if (s == null || s <= 0) continue;
                out += s * o.count;
                if (food(l, o.item)) foodV += s * o.count;
                if (s * o.count > mainV) {
                    mainV = s * o.count;
                    main = o.item;
                }
            }
            if (main == null) continue;
            boolean allFood = foodV >= 0.9 * out;   // 음식 길: 결과 값의 90% 넘게가 음식 (닭 손질 → 닭고기 조각 + 뼛가루)
            bChecked++;
            double gain = out - f.in;
            if (gain <= 1.0e-4) continue;
            if (f.in <= 0.005) {
                rep.info.add(String.format(Locale.ROOT, "B? 재료 값이 0 으로 셈해진 조합법 (재료가 그대로 돌아옴 — 해석 확인): %s [%s] → %s %.2f G", r.id, r.type, outs(f), out));
                continue;
            }
            String allowed = null;   // 허용 목록(보증금)은 C 에만: 상점에서 사서 만들어 팔아 남는 것은 보증금이어도 안 된다
            if (allFood && !crafting(r) && !AUTO_TYPES.contains(r.type)) {
                allowed = "요리사 조리 도구 요리 — 수고비 · 마진이 설계 (CK-5)";
                bFood++;
            }
            if (allowed != null && allowed.startsWith("요리사") && rep.findings.stream().filter(x -> x.kind.startsWith("B") && x.allowed != null).count() >= 40) {
                continue;   // 허용한 요리는 40 줄까지만 적는다
            }
            if (allowed == null && allFood && AUTO_TYPES.contains(r.type) && prepared(f, pcostBuy, buyMin)
                    && gain <= f.in * (Math.max(0, PricingConfig.get().bakeMargin) + 0.05) + 1.0e-6) {   // 설계 몫 10% + 칭호 효과
                allowed = "손질한 재료를 굽는 음식 — 굽기로 끝나는 요리는 본전보다 bakeMargin 만큼 (3.87 M-67 가)";
            }
            // 3.94.13 (CK-7 ①): 요리사 본전 값은 재료를 산 값 그대로 — 남는 것은 그릇을 되팔 때의 칭호 효과 · 반올림 차이뿐 (재료 값의 2% + 0.05 G 까지)
            if (allowed == null && allFood && cookEvenItem(l, main) && gain <= f.in * 0.02 + 0.05) {
                allowed = "요리사 본전 (CK-7 ①) — 재료를 산 값 그대로, 남는 것은 그릇 · 칭호 효과의 반올림 차이";
            }
            rep.findings.add(new Finding("B 사서 만들어 팔기", main, gain, String.format(Locale.ROOT, "%s [%s] 재료를 사는 값 %.2f (%s) → %s 을 %s 에 %.2f G",
                    r.id, r.type, f.in, picks(f), outs(f), sellAt.get(main), out), allowed));
        }
        rep.counts.put("B 사서 만들 수 있는 조합법", bChecked);
        rep.counts.put("B 그 가운데 남는 요리사 요리 (허용)", bFood);
        // ---- C: 내 재료를 가공해서 팔면 더 받는가 (재료 값 = 그냥 팔 때 받는 값, NPC 가 사 주지 않는 재료는 상점가 × sellRatio — CP-1 과 같은 셈)
        RecipeSolver.setRefunds(ShopLoader.refunds(l.prices, pc));
        Map<String, Double> sup = ShopLoader.sellSupply(l.prices, ratio);
        Map<String, Double> pcostSell = RecipeSolver.purchaseCosts(sup, usable, l.scan.env, cfg0);
        int cChecked = 0;
        int cFood = 0;
        List<Object[]> unknown = new ArrayList<>();
        for (RecipeSolver.Recipe r : usable) {
            RecipeSolver.Flow f = RecipeSolver.flow(r, pcostSell, l.scan.env);
            double out = 0;
            double foodV = 0;
            String main = null;
            double mainV = -1;
            for (RecipeSolver.Out o : f.outs) {
                Double s = sellBase.get(o.item);
                if (s == null || s <= 0) continue;
                out += s * o.count;
                if (food(l, o.item)) foodV += s * o.count;
                if (s * o.count > mainV) {
                    mainV = s * o.count;
                    main = o.item;
                }
            }
            if (main == null) continue;
            boolean allFood = foodV >= 0.9 * out;
            if (f.in >= INF) {
                unknown.add(new Object[]{out, r});
                continue;
            }
            cChecked++;
            double gain = out - f.in;
            if (gain <= 0.01 + 0.001 * f.in) continue;
            String allowed = ALLOW.get(main);
            if (allowed == null && allFood && !crafting(r)) {
                cFood++;
                continue;   // 「음식은 그대로」: 조리 도구 · 화로 음식은 가공하면 더 받는 것이 설계 (조합대 음식만 GA-5 로 본다)
            }
            if (f.in <= 0.005) {
                rep.info.add(String.format(Locale.ROOT, "C? 재료 값이 0 으로 셈해진 조합법 (해석 확인): %s [%s] → %s %.2f G", r.id, r.type, outs(f), out));
                continue;
            }
            rep.findings.add(new Finding("C 가공해서 더 받기", main, gain, String.format(Locale.ROOT, "%s [%s] 재료를 그냥 팔면 %.2f (%s%s) → 만들어 팔면 %.2f (%s)",
                    r.id, r.type, f.in, picks(f), origins(f, sup, pcostSell, usable, l.scan.env), out, outs(f)), allowed));
        }
        rep.counts.put("C 값을 아는 재료로 만드는 조합법", cChecked);
        rep.counts.put("C 음식 (「음식은 그대로」로 건너뜀)", cFood);
        rep.counts.put("C 값을 모르는 재료가 든 조합법", unknown.size());
        unknown.sort((a, b) -> Double.compare((double) b[0], (double) a[0]));
        for (int i = 0; i < Math.min(30, unknown.size()); i++) {
            RecipeSolver.Recipe r = (RecipeSolver.Recipe) unknown.get(i)[1];
            StringBuilder ins = new StringBuilder();
            for (RecipeSolver.Ing ing : r.ingredients) {
                if (ins.length() > 0) ins.append(", ");
                ins.append(ing.count == Math.rint(ing.count) ? String.valueOf((long) ing.count) : String.valueOf(ing.count)).append(' ')
                        .append(ing.alts.size() > 2 ? ing.alts.subList(0, 2) + "…" : ing.alts);
            }
            rep.info.add(String.format(Locale.ROOT, "C? 값을 모르는 재료: %s [%s] → %.2f G | 재료 %s", r.id, r.type, (double) unknown.get(i)[0], ins));
        }
    }

    /** H: 주민 거래 — 상점에서 산 물건을 에메랄드로 바꿔 팔기. TradeGuard 가 거래 창을 열 때 거는 개수 하한(EconomyGuards.emeraldFloor)까지 셈한다. */
    private static void villagers(ShopLoader.Loaded l, Effects fx, Report rep, MinecraftServer server) {
        String mode = "filtered";
        try {
            mode = com.rtshop.economy.EconomyConfig.get().villagerTrading;
        } catch (Throwable ignored) {
        }
        if (mode.equals("block")) {
            rep.info.add("H 주민 거래: 막혀 있음 (economy.json villagerTrading = block)");
            return;
        }
        double emerald = bestSell(l, fx, new ItemStack(Items.EMERALD), null);
        rep.info.add(String.format(Locale.ROOT, "H 에메랄드 1 개를 NPC 에게 파는 값 (가장 큰 보너스): %.2f G · 주민 거래 %s", emerald, mode));
        net.minecraft.server.level.ServerLevel level = server.overworld();
        Villager v = new Villager(EntityType.VILLAGER, level);
        RandomSource rnd = RandomSource.create(20261203L);
        int offers = 0;
        int skipped = 0;
        long start = System.currentTimeMillis();
        Set<String> seen = new HashSet<>();
        for (Map.Entry<VillagerProfession, it.unimi.dsi.fastutil.ints.Int2ObjectMap<VillagerTrades.ItemListing[]>> pe : VillagerTrades.TRADES.entrySet()) {
            for (it.unimi.dsi.fastutil.ints.Int2ObjectMap.Entry<VillagerTrades.ItemListing[]> le : pe.getValue().int2ObjectEntrySet()) {
                try {
                    v.setVillagerData(v.getVillagerData().setProfession(pe.getKey()).setLevel(Math.max(1, Math.min(5, le.getIntKey()))));
                } catch (Throwable ignored) {
                }
                for (VillagerTrades.ItemListing listing : le.getValue()) {
                    if (listing == null) continue;
                    String cn = listing.getClass().getName().toLowerCase(Locale.ROOT);
                    if (cn.contains("map") || cn.contains("treasure")) {
                        skipped++;   // 지도 거래는 구조물을 찾느라 오래 걸린다 (결과도 팔 수 없는 지도)
                        continue;
                    }
                    if (System.currentTimeMillis() - start > 30_000) {
                        skipped++;   // 전체 30 초를 넘으면 나머지는 건너뛴다 (구조물을 찾는 모드 거래 등)
                        continue;
                    }
                    for (int i = 0; i < 4; i++) {
                        MerchantOffer o;
                        long t1 = System.currentTimeMillis();
                        try {
                            o = listing.getOffer(v, rnd);
                        } catch (Throwable t) {
                            skipped++;
                            break;
                        }
                        if (System.currentTimeMillis() - t1 > 1_000) {
                            skipped++;
                            rep.info.add("H 오래 걸린 거래 (건너뜀): " + listing.getClass().getName());
                            break;
                        }
                        if (o == null) continue;
                        offers++;
                        villagerOffer(l, fx, rep, o, emerald, pe.getKey().name(), mode, seen);
                    }
                }
            }
        }
        rep.counts.put("H 주민 거래 (뽑아 본 것)", offers);
        rep.counts.put("H 건너뛴 거래 (지도 · 오류)", skipped);
    }

    private static void villagerOffer(ShopLoader.Loaded l, Effects fx, Report rep, MerchantOffer o, double emerald, String prof, String mode, Set<String> seen) {
        ItemStack res = o.getResult();
        ItemStack a = o.getBaseCostA();
        ItemStack b = o.getCostB();
        if (res.isEmpty() || a.isEmpty()) return;
        boolean filtered = mode.equals("filtered");
        if (filtered && (com.rtshop.economy.EconomyGuards.removes(o) || com.rtshop.rules.TradeGuard.banned(o))) return;
        if (!res.is(Items.EMERALD)) {
            // 에메랄드로 사는 거래: 결과를 NPC 가 사 주면 (거르지 않는 설정에서) 에메랄드 값과 견준다
            double s = bestSell(l, fx, res, null) * res.getCount();
            if (s <= 0) return;
            String key = prof + "|" + ShopLoader.itemId(res);
            if (!seen.add(key)) return;
            double cost = a.is(Items.EMERALD) ? 1 * cheapestEmerald(l, fx) : INF;
            if (s > cost + 1.0e-6) {
                rep.findings.add(new Finding("H 주민 거래", ShopLoader.itemId(res), s - cost, String.format(Locale.ROOT,
                        "%s: 에메랄드 1 개(할인 최대)로 %d 개 → NPC 에 %.2f G", prof, res.getCount(), s), null));
            }
            return;
        }
        double unitA = cheapestCost(l, fx, a);
        if (unitA >= INF) return;   // 상점에서 마련할 수 없는 물건 (기르거나 잡은 것) — 돈이 불어나는 길이 아니다
        double bCost = b.isEmpty() ? 0 : cheapestCost(l, fx, b) * b.getCount();
        if (bCost >= INF) bCost = 0;
        int floor = filtered ? com.rtshop.economy.EconomyGuards.emeraldFloor(o) : 0;
        int n = Math.max(1, Math.min(floor, a.getMaxStackSize()));
        if (filtered && floor > a.getMaxStackSize()) return;   // 하한이 한 묶음보다 크면 거래를 지운다
        double gain = emerald * res.getCount() - (n * unitA + bCost);
        String key = prof + "|" + ShopLoader.itemId(a);
        if (gain > 1.0e-6 && seen.add(key)) {
            rep.findings.add(new Finding("H 주민 거래", ShopLoader.itemId(a), gain, String.format(Locale.ROOT,
                    "%s: %s %d 개(치료 할인으로 %d 개까지) 를 산 값 %.2f → 에메랄드 %d 개 %.2f G", prof, ShopLoader.itemId(a), a.getCount(), n, n * unitA + bCost,
                    res.getCount(), emerald * res.getCount()), null));
        }
    }

    /** 이 아이템 1 개를 NPC 상점에서 사거나(할인) 산 재료로 만들어 마련하는 가장 싼 값. */
    static double cheapestCost(ShopLoader.Loaded l, Effects fx, ItemStack s) {
        double direct = bestBuy(l, fx, single(s), null);
        Map<String, Double> m = l == null ? null : l.buyCosts;
        if (m != null && ShopLoader.isPlain(s)) {
            Double c = m.get(ShopLoader.itemId(s));
            if (c != null) direct = Math.min(direct, c);
        }
        return direct;
    }

    /** 지금 가격표 · 가장 큰 할인으로: 이 아이템 1 개를 상점에서 사거나 산 재료로 만들어 마련하는 가장 싼 값 (마련할 수 없으면 INF). */
    public static double costNow(ItemStack s) {
        return cheapestCost(ShopServer.loaded(), Effects.max(), s);
    }

    /** 일반 아이템마다: 가장 싸게 사는 값 · 가장 많이 받는 값 (이 효과로). */
    private static void maps(ShopLoader.Loaded l, Effects fx, Map<String, Double> buy, Map<String, Double> sell) {
        for (ShopData d : l.shops.values()) {
            for (ShopData.Entry e : d.entries) {
                if (e.stack.isEmpty() || !ShopLoader.isPlain(e.stack)) continue;
                String id = ShopLoader.itemId(e.stack);
                if (e.buyable && e.price > 0) buy.merge(id, buyEff(l, fx, e), Math::min);
                if (!e.sellable) continue;
                ItemStack plain = new ItemStack(e.stack.getItem());
                int idx = d.findSellEntry(plain);
                if (idx < 0) continue;
                sell.merge(id, sellEff(l, fx, d, d.entries.get(idx), plain), Math::max);
            }
        }
    }

    /**
     * 3.94.8 (EC-1, 사용자 12-03 09:40 고른 것 「그 품목엔 칭호 효과 없음」): 효과 없이는 본전이거나 손해인데 칭호 · 직업 효과의 가장 큰 값을 받으면 남는 길
     * (사서 되팔기 · 사서 쓰고 그릇 되팔기 · 사서 만들어 팔기 — 생소고기 → 스테이크, 철 주괴 3 → 빈 양동이 보증금)의 재료(사는 쪽)와 결과(파는 쪽)를 모아
     * 그 품목에는 효과를 붙이지 않는다 (ShopServer.noDiscount · noSellBonus). 값은 하나도 바꾸지 않는다. 효과를 빼면 다른 길이 드러날 수 있어 몇 번 되풀이한다.
     * 요리사 조리 도구 요리처럼 이익이 설계인 길, 효과 없이도 남는 길(경제 점검이 따로 알린다)은 건드리지 않는다.
     */
    public static void computeEffectExclusions(ShopLoader.Loaded l, MinecraftServer server) {
        if (l == null) return;
        Set<String> noD = new HashSet<>();
        Set<String> noS = new HashSet<>();
        l.noDiscount = noD;
        l.noSellBonus = noS;
        Effects fx = Effects.max();
        if (fx.discountPct <= 0 && fx.titleSellPct <= 0 && fx.fishSell <= 0 && fx.oreSell <= 0 && fx.dishSell <= 0) return;
        Effects none = new Effects();
        boolean recipes = l.scan != null && l.scan.env != null;
        List<RecipeSolver.Recipe> usable = recipes ? usable(l, server, new Report()) : List.of();
        Map<String, List<RecipeSolver.Recipe>> makers = new HashMap<>();
        for (RecipeSolver.Recipe r : usable) {
            for (RecipeSolver.Out o : r.outputs) makers.computeIfAbsent(o.item, k -> new ArrayList<>()).add(r);
        }
        Object[] typical = RecipeSolver.typicalForTest();
        RecipeSolver.Config cfg0 = new RecipeSolver.Config();
        try {
            RecipeSolver.setTypical(null, Set.of());
            for (int pass = 0; pass < 4; pass++) {
                int before = noD.size() + noS.size();
                Map<String, Double> buyE = new HashMap<>(), sellE = new HashMap<>(), buyB = new HashMap<>(), sellB = new HashMap<>();
                maps(l, fx, buyE, sellE);
                maps(l, none, buyB, sellB);
                // 사서 그대로 되팔기
                for (Map.Entry<String, Double> e : sellE.entrySet()) {
                    Double be = buyE.get(e.getKey()), bb = buyB.get(e.getKey());
                    if (be != null && bb != null && e.getValue() > be + 1.0e-6 && sellB.getOrDefault(e.getKey(), 0.0) <= bb + 1.0e-6) {
                        noD.add(e.getKey());
                        noS.add(e.getKey());
                    }
                }
                // 사서 쓰고 돌려받는 그릇 되팔기
                for (ShopData d : l.shops.values()) {
                    for (ShopData.Entry e : d.entries) {
                        if (!e.buyable || e.price <= 0 || e.stack.isEmpty() || !ShopLoader.isPlain(e.stack) || !e.stack.hasCraftingRemainingItem()) continue;
                        ItemStack rem = e.stack.getCraftingRemainingItem();
                        if (rem.isEmpty() || rem.is(e.stack.getItem())) continue;
                        String x = ShopLoader.itemId(e.stack), r = ShopLoader.itemId(rem);
                        double se = sellE.getOrDefault(r, 0.0) * rem.getCount(), sb = sellB.getOrDefault(r, 0.0) * rem.getCount();
                        Double be = buyE.get(x), bb = buyB.get(x);
                        if (be != null && bb != null && se > be + 1.0e-6 && sb <= bb + 1.0e-6) {
                            noD.add(x);
                            noS.add(r);
                        }
                    }
                }
                // 사서 만들어 팔기
                if (recipes) {
                    RecipeSolver.setRefunds(sellB);
                    Map<String, Double> pcB = RecipeSolver.purchaseCosts(buyB, usable, l.scan.env, cfg0);
                    RecipeSolver.setRefunds(sellE);
                    Map<String, Double> pcE = RecipeSolver.purchaseCosts(buyE, usable, l.scan.env, cfg0);
                    for (RecipeSolver.Recipe r : usable) {
                        RecipeSolver.Flow fE = RecipeSolver.flow(r, pcE, l.scan.env);
                        if (fE.in >= INF || fE.outs.isEmpty()) continue;
                        double outE = 0;
                        double foodE = 0;
                        boolean any = false;
                        for (RecipeSolver.Out o : fE.outs) {
                            Double v = sellE.get(o.item);
                            if (v == null || v <= 0) continue;
                            any = true;
                            outE += v * o.count;
                            if (food(l, o.item)) foodE += v * o.count;
                        }
                        boolean allFood = foodE >= 0.9 * outE;
                        if (!any || outE <= fE.in + 1.0e-4 || fE.in <= 0.005) continue;
                        if (allFood && !crafting(r) && !AUTO_TYPES.contains(r.type)) continue;   // 요리사 조리 도구 요리: 이익이 설계
                        boolean even = false;
                        for (RecipeSolver.Out o : fE.outs) even |= cookEvenItem(l, o.item);
                        if (allFood && even) continue;   // 3.94.13 (CK-7 ①): 요리사 본전 — 할인 몫은 파는 값에서 이미 뺐다 (재료의 칭호 할인을 없애지 않는다)
                        RecipeSolver.setRefunds(sellB);
                        RecipeSolver.Flow fB = RecipeSolver.flow(r, pcB, l.scan.env);
                        RecipeSolver.setRefunds(sellE);
                        double outB = 0;
                        for (RecipeSolver.Out o : fB.outs) outB += sellB.getOrDefault(o.item, 0.0) * o.count;
                        if (fB.in >= INF || outB > fB.in + 1.0e-4) continue;   // 효과 없이도 남는 길 — 효과를 빼서 감출 일이 아니다 (경제 점검이 알린다)
                        for (RecipeSolver.Out o : fE.outs) {
                            if (sellE.containsKey(o.item)) noS.add(o.item);
                        }
                        for (RecipeSolver.Pick p : fE.picks) leaves(p.item, pcE, buyE, makers, l.scan.env, noD, 0);
                    }
                }
                if (noD.size() + noS.size() == before) break;
            }
        } finally {
            RecipeSolver.restoreTypicalForTest(typical);
            RecipeSolver.setRefunds(ShopLoader.refunds(l.prices, PricingConfig.get()));
        }
    }

    /** 이 재료를 마련하는 가장 싼 길에서 상점에서 바로 사는 것들 (만들어 쓰는 재료는 그 재료의 재료로 내려간다). */
    private static void leaves(String item, Map<String, Double> pc, Map<String, Double> buy, Map<String, List<RecipeSolver.Recipe>> makers,
                               RecipeSolver.Env env, Set<String> out, int depth) {
        Double b = buy.get(item);
        Double c = pc.get(item);
        if (b != null && (c == null || c >= b - 1.0e-9)) {
            out.add(item);
            return;
        }
        if (depth >= 4) return;
        RecipeSolver.Flow best = null;
        double bestV = INF;
        for (RecipeSolver.Recipe r : makers.getOrDefault(item, List.of())) {
            RecipeSolver.Flow f = RecipeSolver.flow(r, pc, env);
            double n = 0;
            for (RecipeSolver.Out o : f.outs) if (o.item.equals(item)) n += o.count;
            if (f.in >= INF || n <= 0) continue;
            if (f.in / n < bestV) {
                bestV = f.in / n;
                best = f;
            }
        }
        if (best != null) {
            for (RecipeSolver.Pick p : best.picks) leaves(p.item, pc, buy, makers, env, out, depth + 1);
        }
    }

    /**
     * 가격표를 읽을 때 한 번: 일반 아이템마다 상점에서 사거나(가장 큰 단골 할인) 산 재료로 게임의 조합법으로 만들어 마련하는 가장 싼 값.
     * 돌려받는 그릇은 가장 많이 받는 값에 판다고 본다. 값 계산의 '보통 재료 기준'은 끄고 셈한다 (가장 싼 길).
     */
    public static Map<String, Double> computeBuyCosts(ShopLoader.Loaded l, MinecraftServer server) {
        if (l == null || l.scan == null || l.scan.env == null) return Map.of();
        Effects fx = Effects.max();
        Object[] typical = RecipeSolver.typicalForTest();
        try {
            RecipeSolver.setTypical(null, Set.of());
            Map<String, Double> buyMin = new HashMap<>();
            Map<String, Double> sellMax = new HashMap<>();
            maps(l, fx, buyMin, sellMax);
            RecipeSolver.setRefunds(sellMax);
            return RecipeSolver.purchaseCosts(buyMin, usable(l, server, new Report()), l.scan.env, new RecipeSolver.Config());
        } finally {
            RecipeSolver.restoreTypicalForTest(typical);
            RecipeSolver.setRefunds(ShopLoader.refunds(l.prices, PricingConfig.get()));
        }
    }

    /** 에메랄드 1 개를 주민에게서 받는 가장 싼 길 (상점에서 산 물건 1 개, 치료 할인 최대) — 거르지 않는 설정에서 에메랄드로 사는 거래를 셀 때. */
    private static double cheapestEmerald(ShopLoader.Loaded l, Effects fx) {
        return 1.0;   // 가장 싼 상점 물건이 1 G 이므로 보수적으로 1 G
    }

    private static ItemStack single(ItemStack s) {
        ItemStack c = s.copy();
        c.setCount(1);
        return c;
    }

    /** S: Selling Bin 모드 (값 표 · 화폐 표가 켜져 있을 때만). */
    private static void sellingBin(ShopLoader.Loaded l, Effects fx, Report rep, MinecraftServer server) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("selling_bin")) {
            return;
        }
        Map<String, JsonElement> values = dataMap(server, "selling_bin_value");
        Map<String, JsonElement> currencies = dataMap(server, "selling_bin_currencies");
        if (values.isEmpty() || currencies.isEmpty()) {
            rep.info.add("S 판매함(Selling Bin): 값 표 " + values.size() + "개 · 화폐 " + currencies.size() + "개 — 켜진 데이터팩이 없어 아무것도 사지 않습니다");
            return;
        }
        // 화폐 한 단위를 NPC 에게 파는 가장 좋은 값
        double perUnit = 0;
        String best = null;
        for (Map.Entry<String, JsonElement> c : currencies.entrySet()) {
            try {
                double units = c.getValue().isJsonObject() ? c.getValue().getAsJsonObject().get("value").getAsDouble() : c.getValue().getAsDouble();
                Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(c.getKey()));
                if (it == null || units <= 0) continue;
                double g = bestSell(l, fx, new ItemStack(it), null) / units;
                if (g > perUnit) {
                    perUnit = g;
                    best = c.getKey();
                }
            } catch (Throwable ignored) {
            }
        }
        rep.info.add(String.format(Locale.ROOT, "S 판매함: 값 표 %d개 · 화폐 %d개 (한 단위 %.4f G, %s)", values.size(), currencies.size(), perUnit, best));
        if (perUnit <= 0) return;
        int checked = 0;
        for (Map.Entry<String, JsonElement> v : values.entrySet()) {
            try {
                JsonObject o = v.getValue().getAsJsonObject();
                double base = o.has("base_value") ? o.get("base_value").getAsDouble() : 0;
                boolean processed = o.has("processors") && o.get("processors").isJsonArray() && o.getAsJsonArray("processors").size() > 0;
                Collection<Item> items = new ArrayList<>();
                if (v.getKey().startsWith("#")) {
                    var tag = net.minecraft.tags.ItemTags.create(new ResourceLocation(v.getKey().substring(1)));
                    BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(h -> items.add(h.value()));
                } else {
                    Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(v.getKey()));
                    if (it != null && it != Items.AIR) items.add(it);
                }
                for (Item it : items) {
                    double buy = bestBuy(l, fx, new ItemStack(it), null);
                    if (buy >= INF) continue;
                    checked++;
                    double g = base * perUnit;
                    if (g > buy + 1.0e-6) {
                        rep.findings.add(new Finding("S 판매함", ShopLoader.itemId(new ItemStack(it)), g - buy, String.format(Locale.ROOT,
                                "상점에서 %.2f G 에 사서 판매함에 넣으면 %.0f 단위%s → %.2f G", buy, base, processed ? " (보정 전)" : "", g), null));
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        rep.counts.put("S 판매함에 넣을 수 있는 상점 물건", checked);
    }

    /** 켜진 모든 데이터팩의 data/selling_bin/data_maps/item/{name}.json 의 values 를 합친다 (뒤의 팩이 덮어씀). */
    private static Map<String, JsonElement> dataMap(MinecraftServer server, String name) {
        Map<String, JsonElement> out = new LinkedHashMap<>();
        try {
            ResourceLocation rl = new ResourceLocation("selling_bin", "data_maps/item/" + name + ".json");
            for (Resource r : server.getResourceManager().getResourceStack(rl)) {
                try (Reader reader = r.openAsReader()) {
                    JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                    if (o.has("replace") && o.get("replace").getAsBoolean()) out.clear();
                    if (o.has("values") && o.get("values").isJsonObject()) {
                        for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("values").entrySet()) out.put(e.getKey(), e.getValue());
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 참고: 같은 물건인데 상점마다 사는 값 · 파는 값이 다른 것 (돈이 불어나지는 않지만 헷갈림). */
    private static void consistency(ShopLoader.Loaded l, Report rep) {
        Map<String, Set<Integer>> buys = new LinkedHashMap<>();
        Map<String, Set<Long>> sells = new LinkedHashMap<>();
        for (ShopData d : l.shops.values()) {
            if (Restaurant.is(d)) continue;   // 식당은 덧값이 붙는 것이 설계
            for (ShopData.Entry e : d.entries) {
                if (e.stack.isEmpty() || !ShopLoader.isPlain(e.stack)) continue;
                String id = ShopLoader.itemId(e.stack);
                if (e.buyable && e.price > 0) buys.computeIfAbsent(id, k -> new java.util.TreeSet<>()).add(e.price);
                if (e.sellable) sells.computeIfAbsent(id, k -> new java.util.TreeSet<>()).add(Math.round(e.sellUnit * 100));
            }
        }
        int n = 0;
        for (Map.Entry<String, Set<Integer>> e : buys.entrySet()) {
            if (e.getValue().size() > 1 && n < 40) {
                rep.info.add("상점마다 다른 구매가: " + e.getKey() + " " + e.getValue());
                n++;
            }
        }
        int m = 0;
        for (Map.Entry<String, Set<Long>> e : sells.entrySet()) {
            if (e.getValue().size() > 1 && m < 40) {
                List<String> vs = new ArrayList<>();
                for (long x : e.getValue()) vs.add(String.format(Locale.ROOT, "%.2f", x / 100.0));
                rep.info.add("상점마다 다른 매입가: " + e.getKey() + " " + vs);
                m++;
            }
        }
        rep.counts.put("상점마다 구매가가 다른 물건", (int) buys.values().stream().filter(s -> s.size() > 1).count());
        rep.counts.put("상점마다 매입가가 다른 물건", (int) sells.values().stream().filter(s -> s.size() > 1).count());
    }

    // ------------------------------------------------------------------ 보고서

    public static List<String> lines(Report rep) {
        List<String> out = new ArrayList<>();
        List<Finding> bad = rep.violations();
        out.add("# RT Shop 경제 점검 (3.94.8 EC-1) — 돈이 불어나는 길");
        out.add("# 고칠 것 " + bad.size() + "개 · 허용한 것 " + rep.allowedCount() + "개 · " + rep.millis + " ms");
        out.add("# 셈한 효과의 가장 큰 값: " + (rep.fx == null ? "-" : rep.fx.toString()));
        out.add("# A 바로 되팔기 · A 그릇 되팔기 · B 사서 만들어 팔기 · C 가공해서 더 받기(「재료 값과 같게」) · H 주민 거래 · S 판매함");
        out.add("# 허용 목록: " + ALLOW + " · 요리사 조리 도구 요리(B) · 조합대가 아닌 음식(C, 「음식은 그대로」)");
        for (Map.Entry<String, Integer> c : rep.counts.entrySet()) {
            out.add("- " + c.getKey() + ": " + c.getValue());
        }
        out.add("");
        out.add("== 고칠 것 (" + bad.size() + ")");
        List<Finding> sorted = new ArrayList<>(bad);
        sorted.sort((a, b) -> a.kind.equals(b.kind) ? Double.compare(b.gain, a.gain) : a.kind.compareTo(b.kind));
        for (Finding f : sorted) out.add(f.line());
        out.add("");
        out.add("== 허용한 것 (" + rep.allowedCount() + ")");
        for (Finding f : rep.findings) if (f.allowed != null) out.add(f.line());
        out.add("");
        out.add("== 참고");
        out.addAll(rep.info);
        return out;
    }

    public static void write(Path dir, Report rep) throws java.io.IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("economy_audit.txt"), String.join("\n", lines(rep)) + "\n", StandardCharsets.UTF_8);
    }
}
