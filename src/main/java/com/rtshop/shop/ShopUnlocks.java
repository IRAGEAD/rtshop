package com.rtshop.shop;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.rtshop.RtShop;
import com.rtshop.net.ShopLocksPacket;
import com.rtshop.net.ShopNet;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 3.89 (사용자 11-29 16:04, N-23 · N-24): 장비 상인에게 납품해야 살 수 있는 품목 — 사람마다 따로.
 * <ul>
 *   <li>광석류 (광물 · 강화 칸, 업그레이드 형판 · RT 아이템은 뺌): 그 아이템을 한 세트(그 아이템의 한 묶음, 보통 64개) 팔아야 살 수 있다.</li>
 *   <li>장비 (바닐라 장비 · Epic Fight 기본 무기 · RPG 시리즈와 Iron's Spells 의 마법 지팡이): 직접 만든 적이 있고 (게임 통계의 '만든 수' —
 *       조합대 · 대장장이 작업대 모두 셈), 그것 하나를 팔아야 살 수 있다. 만드는 방법이 없는 것(삼지창 · 사슬 갑옷 · 주워야만 나오는 지팡이)은
 *       어떻게 얻었든 하나를 팔면 된다.</li>
 * </ul>
 * 납품 = 그 상인에게 파는 것. 납품으로 치는 몫은 평소 매입가의 25% 만 받는다 (사용자 16:24 "남품은 원래 가격의 25%만 받는 방식으로"),
 * 구매가 열린 뒤에 파는 것은 평소대로. 네더라이트(주괴 · 조각)는 16개 (사용자 16:24). 설정 config/rtshop/shop_unlocks.json, 기록 world/data/rtshop_shop_unlocks.dat.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class ShopUnlocks {
    private ShopUnlocks() {
    }

    public enum Kind { NONE, STACK, CRAFT }

    // ------------------------------------------------------------------ 설정

    /** 2 (3.90): craftExclude 에 Iron's 의 「떠도는 마법사」 방어구 — 이름에 wand 가 들어 있어 지팡이 무늬(*wand*)에 걸렸다. craftRecipesOpen. */
    public static final int FILE_VERSION = 3;
    /** 3.95.0 (EC-2, 사용자 12-07 강화 재료 「처음부터 판매」): 납품 없이 사는 강화 재료 — Mining Master 보석과 Spelunkery 강화 광물. */
    public static final List<String> ENHANCE_FREE = List.of("miningmaster:*", "spelunkery:salt", "spelunkery:raw_magnetite", "spelunkery:cinnabar",
            "spelunkery:sulfur", "spelunkery:rough_emerald", "spelunkery:rough_diamond");
    public static final String NOT_A_WAND = "irons_spellbooks:wandering_*";

    public static final class Config {
        public boolean enabled = true;
        /** 이 규칙을 쓰는 상점 (기본: 장비 상인). */
        public final List<String> shops = new ArrayList<>(List.of("blacksmith"));
        /** 한 세트를 납품해야 하는 구분. */
        public final List<String> stackCategories = new ArrayList<>(List.of("mineral", "enhance"));
        /** 그 구분에서 빼는 것 ("모드:이름", * 는 아무 글자). */
        public final List<String> stackExclude = new ArrayList<>(List.of("*smithing_template*", "rtshop:*", "miningmaster:*", "spelunkery:salt", "spelunkery:raw_magnetite",
                "spelunkery:cinnabar", "spelunkery:sulfur", "spelunkery:rough_emerald", "spelunkery:rough_diamond"));
        /** 납품해야 하는 수 (0 = 그 아이템의 한 묶음, 보통 64개). */
        public int stackAmount = 0;
        /** 아이템마다 따로 정한 납품 수 (사용자 16:24: 네더라이트는 16개). */
        public final Map<String, Integer> stackAmounts = new LinkedHashMap<>(Map.of("minecraft:netherite_ingot", 16, "minecraft:netherite_scrap", 16));
        /** 납품으로 치는 몫에 주는 값: 평소 매입가에 곱하는 수 (사용자 16:24: 25%). */
        public double deliveryPay = 0.25;
        /** 직접 만들어 납품해야 하는 장비의 구분. */
        public final List<String> craftCategories = new ArrayList<>(List.of("weapon", "ranged", "armor", "shield", "tool"));
        /** 그 구분에서 직접 만들어 납품해야 하는 것 ("모드:이름", 뒤에 @구분,구분 을 붙이면 그 구분에서만). */
        public final List<String> craftItems = new ArrayList<>(List.of(
                "minecraft:*",
                "epicfight:*@weapon,ranged",
                "wizards:*staff*", "wizards:*wand*",
                "paladins:*staff*", "paladins:*wand*",
                "irons_spellbooks:*staff*", "irons_spellbooks:*wand*", "irons_spellbooks:*cane*", "irons_spellbooks:lightning_rod"));
        public final List<String> craftExclude = new ArrayList<>(List.of(NOT_A_WAND));
        /**
         * 3.90 (P-8, 사용자 11-29 「가」): 직접 만들어 납품해야 하는 장비는 item_policy 의 조합법 금지(지팡이 · 상점에 오른 장비 · 모드 장비)에서 뺀다 —
         * 모드팩에서는 Epic Fight 기본 무기 · 마법 지팡이의 조합법이 그 규칙으로 막혀 있어, 만들 수도 살 수도 없었다. recipeBan(이름으로 막은 것) · 터무니없이 센 장비는 그대로 막힌다.
         */
        public boolean craftRecipesOpen = true;
    }

    private static Config config;

    public static synchronized Config config() {
        if (config == null) config = load();
        return config;
    }

    public static synchronized void reload() {
        config = null;
        compiled.clear();
    }

    /** 점검용: 이 설정을 쓴다 (null = 파일). */
    public static synchronized void setConfigForTest(Config c) {
        config = c;
        compiled.clear();
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("shop_unlocks.json");
    }

    private static Config load() {
        Config c = new Config();
        Path p = file();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("stackAmount")) c.stackAmount = Math.max(0, o.get("stackAmount").getAsInt());
                if (o.has("deliveryPay")) c.deliveryPay = Math.max(0, Math.min(1, o.get("deliveryPay").getAsDouble()));
                if (o.has("craftRecipesOpen")) c.craftRecipesOpen = o.get("craftRecipesOpen").getAsBoolean();
                if (o.has("stackAmounts") && o.get("stackAmounts").isJsonObject()) {
                    c.stackAmounts.clear();
                    for (Map.Entry<String, JsonElement> en : o.getAsJsonObject("stackAmounts").entrySet()) {
                        c.stackAmounts.put(en.getKey().trim(), Math.max(1, en.getValue().getAsInt()));
                    }
                }
                readList(o, "shops", c.shops);
                readList(o, "stackCategories", c.stackCategories);
                readList(o, "stackExclude", c.stackExclude);
                readList(o, "craftCategories", c.craftCategories);
                readList(o, "craftItems", c.craftItems);
                readList(o, "craftExclude", c.craftExclude);
                int version = o.has("version") ? o.get("version").getAsInt() : 1;
                if (version < 2) {
                    // 3.90: 「떠도는 마법사」(wandering_magician) 방어구는 지팡이가 아니다 — 전처럼 납품 없이 산다
                    if (!c.craftExclude.contains(NOT_A_WAND)) c.craftExclude.add(NOT_A_WAND);
                }
                if (version < 3) {
                    // 3.95.0 (EC-2): 강화 재료는 납품 없이 — 운영자가 적은 목록에도 더한다 ("따로 저장한 값도 새 설정대로")
                    for (String s : ENHANCE_FREE) if (!c.stackExclude.contains(s)) c.stackExclude.add(s);
                }
                if (version < FILE_VERSION) {
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(toJson(c)), StandardCharsets.UTF_8);
                    RtShop.LOGGER.info("[rtshop] shop_unlocks.json 을 {}판으로 올렸습니다 (2: craftExclude 에 {} · 3: 강화 재료는 납품 없이)", FILE_VERSION, NOT_A_WAND);
                }
            } else {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(toJson(c)), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.warn("[rtshop] shop_unlocks.json 을 읽지 못해 기본값을 씁니다: {}", e.toString());
        }
        return c;
    }

    private static void readList(JsonObject o, String key, List<String> target) {
        if (!o.has(key) || !o.get(key).isJsonArray()) return;
        target.clear();
        for (JsonElement e : o.getAsJsonArray(key)) target.add(e.getAsString().trim());
    }

    static JsonObject toJson(Config c) {
        JsonObject o = new JsonObject();
        JsonArray help = new JsonArray();
        help.add("3.89 (N-23 · N-24): shops 의 상인에게 납품(판매)해야 살 수 있는 품목. 사람마다 따로 기록합니다 (world/data/rtshop_shop_unlocks.dat).");
        help.add("stackCategories 의 품목: 그 아이템을 stackAmount 개(0 = 그 아이템의 한 묶음, 보통 64개, stackAmounts 에 적은 아이템은 그 수) 팔면 살 수 있습니다. stackExclude 는 뺄 것.");
        help.add("deliveryPay: 납품으로 치는 몫에 주는 값 (평소 매입가에 곱함, 0.25 = 25%). 구매가 열린 뒤에 파는 것은 평소대로 받습니다.");
        help.add("craftCategories 의 품목 가운데 craftItems 에 맞는 것: 직접 만든 적이 있고(조합대 · 대장장이 작업대, 게임 통계) 그것 하나를 팔면 살 수 있습니다.");
        help.add("  만드는 방법(조합대 · 대장장이 작업대 조합법)이 없는 것은 어떻게 얻었든 하나를 팔면 됩니다. craftExclude 는 뺄 것.");
        help.add("craftRecipesOpen (3.90): true 면 직접 만들어 납품해야 하는 장비의 조합법을 item_policy 의 '지팡이 · 상점에 오른 장비 · 모드 장비는 못 만든다' 규칙에서 빼 줍니다 (만들 수 있어야 납품할 수 있으므로). false 면 그 규칙대로 막힙니다 — 그때는 구한 것 하나를 팔면 열립니다.");
        help.add("이름 형식: \"모드:이름\", * 는 아무 글자. 뒤에 @구분,구분 을 붙이면 그 구분에서만 (예: \"epicfight:*@weapon,ranged\").");
        help.add("enabled: false 면 모두 그냥 살 수 있습니다. OP: /rtshop unlocks <플레이어> (보기 · all · reset · <아이템>)");
        o.add("_help", help);
        o.addProperty("version", FILE_VERSION);
        o.addProperty("enabled", c.enabled);
        o.add("shops", arr(c.shops));
        o.add("stackCategories", arr(c.stackCategories));
        o.add("stackExclude", arr(c.stackExclude));
        o.addProperty("stackAmount", c.stackAmount);
        JsonObject sa = new JsonObject();
        c.stackAmounts.forEach(sa::addProperty);
        o.add("stackAmounts", sa);
        o.addProperty("deliveryPay", c.deliveryPay);
        o.add("craftCategories", arr(c.craftCategories));
        o.add("craftItems", arr(c.craftItems));
        o.add("craftExclude", arr(c.craftExclude));
        o.addProperty("craftRecipesOpen", c.craftRecipesOpen);
        return o;
    }

    private static JsonArray arr(List<String> l) {
        JsonArray a = new JsonArray();
        l.forEach(a::add);
        return a;
    }

    // ------------------------------------------------------------------ 이름 맞추기 ("모드:이름*@구분")

    private record Rule(Pattern id, Set<String> cats) {
    }

    private static final Map<String, Rule> compiled = new LinkedHashMap<>();

    private static synchronized Rule rule(String s) {
        return compiled.computeIfAbsent(s, k -> {
            String id = k, cats = "";
            int at = k.indexOf('@');
            if (at >= 0) {
                id = k.substring(0, at);
                cats = k.substring(at + 1);
            }
            StringBuilder re = new StringBuilder();
            for (char ch : id.trim().toCharArray()) re.append(ch == '*' ? ".*" : Pattern.quote(String.valueOf(ch)));
            Set<String> cs = new HashSet<>();
            for (String c : cats.split(",")) if (!c.isBlank()) cs.add(c.trim());
            return new Rule(Pattern.compile(re.toString()), cs);
        });
    }

    public static boolean matches(List<String> rules, String id, String category) {
        for (String s : rules) {
            Rule r = rule(s);
            if (r.id().matcher(id).matches() && (r.cats().isEmpty() || r.cats().contains(category))) return true;
        }
        return false;
    }

    public static String key(ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id == null ? "" : id.toString();
    }

    // ------------------------------------------------------------------ 어느 규칙인가

    /** 이 상점 품목은 어떻게 열리는가 (NONE = 그냥 살 수 있음). */
    public static Kind kind(ShopData shop, ShopData.Entry e) {
        Config c = config();
        // 상인이 사 주지 않는 품목은 납품할 길이 없으니 그대로 둔다 (영영 잠기지 않게)
        if (!c.enabled || shop == null || e == null || !e.buyable || !e.sellable || e.sellUnit <= 0 || !c.shops.contains(shop.id)) return Kind.NONE;
        String id = key(e.stack);
        if (id.isEmpty()) return Kind.NONE;
        if (c.stackCategories.contains(e.category)) {
            return matches(c.stackExclude, id, e.category) ? Kind.NONE : Kind.STACK;
        }
        if (c.craftCategories.contains(e.category) && matches(c.craftItems, id, e.category) && !matches(c.craftExclude, id, e.category)) {
            return Kind.CRAFT;
        }
        return Kind.NONE;
    }

    /**
     * 3.94.15 (GP-2): kind(...) 가 CRAFT 인가를 상점 파일 단계에서 (값 계산 중이라 ShopData 가 아직 없을 때) — 매입가 > 0 은 아직 모르니 사고팔 수 있는가만 본다.
     * 값 계산이 「납품 해금으로 조합법을 여는 장비」를 만들 수 있는 것으로 보게 한다.
     */
    public static boolean craftKindRaw(String shopId, String category, String itemKey, boolean buyable, boolean sellable) {
        Config c = config();
        if (!c.enabled || !c.craftRecipesOpen || !buyable || !sellable || shopId == null || !c.shops.contains(shopId) || itemKey == null || itemKey.isEmpty()) return false;
        if (c.stackCategories.contains(category)) return false;
        return c.craftCategories.contains(category) && matches(c.craftItems, itemKey, category) && !matches(c.craftExclude, itemKey, category);
    }

    /** 납품해야 하는 수: 아이템마다 정한 수 → 설정의 수 → 그 아이템의 한 묶음 (보통 64개). */
    public static int need(ShopData.Entry e) {
        Config c = config();
        Integer own = c.stackAmounts.get(key(e.stack));
        if (own != null && own > 0) return own;
        int n = c.stackAmount;
        return n > 0 ? n : Math.max(1, e.stack.getMaxStackSize());
    }

    /** 납품하는 몫에 주는 값의 비율 (평소 매입가에 곱함). */
    public static double pay() {
        return config().deliveryPay;
    }

    private static String pct() {
        double v = pay() * 100.0;
        return Math.abs(v - Math.rint(v)) < 1e-9 ? String.valueOf((long) Math.rint(v)) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    /**
     * 이번에 팔 amount 개 가운데 납품으로 치는 수 (그만큼은 평소 매입가의 deliveryPay 만 받는다): 광석류는 남은 수까지, 장비는 열 수 있을 때 하나.
     * 이미 열렸거나 규칙이 없으면 0.
     */
    public static long delivering(ServerPlayer p, ShopData shop, ShopData.Entry e, long amount) {
        Kind k = kind(shop, e);
        if (k == Kind.NONE || amount <= 0) return 0;
        String id = key(e.stack);
        Data.Rec r = data(p.server).peek(p.getUUID());
        if (r != null && r.unlocked.contains(id)) return 0;
        if (k == Kind.STACK) {
            int have = r == null ? 0 : r.delivered.getOrDefault(id, 0);
            return Math.max(0, Math.min(amount, need(e) - have));
        }
        Item item = e.stack.getItem();
        if (noWay(p.server, item)) return 0;
        return !craftable(p.server, item) || crafted(p, item) ? 1 : 0;
    }

    /**
     * 3.90 (P-8): 만들 수도 없고 구할 수도 없는 장비인가 — 조합법이 없고(또는 막혀 있고), 아이템 규칙이 상자 · 몹 전리품에서도 빼는 모드 장비.
     * 그런 것은 납품할 길이 없으니 잠그지 않는다 (영영 잠기지 않게: 모드팩의 Epic Fight 목검 · 우치가타나, Iron's 번개 막대처럼 조합법이 없는 것).
     * 삼지창 · 사슬 갑옷처럼 몹에게서 얻는 것은 전처럼 하나를 구해 팔아야 열린다.
     */
    public static boolean noWay(MinecraftServer server, Item item) {
        if (item == null || craftable(server, item)) return false;
        try {
            return com.rtshop.rules.ItemPolicy.lootBanned(new ItemStack(item), false);
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 만드는 법이 있는가 · 만든 적이 있는가

    private static RecipeManager craftOwner;

    /** 조합법이 바뀌었다 (RecipeRules.apply 가 같은 RecipeManager 의 내용을 갈아 끼움): 만들 수 있는 것을 다시 센다. */
    public static synchronized void recipesChanged() {
        craftOwner = null;
    }

    /** 상점들에서 「직접 만들어 납품」 규칙이 걸린 장비 (조합법 금지에서 뺄 것). 규칙이 꺼져 있으면 비어 있다. */
    public static Set<Item> craftGated(Iterable<ShopData> shops) {
        Set<Item> out = new HashSet<>();
        Config c = config();
        if (!c.enabled || !c.craftRecipesOpen || shops == null) return out;
        for (ShopData shop : shops) {
            if (shop == null || !c.shops.contains(shop.id)) continue;
            for (ShopData.Entry e : shop.entries) {
                if (!e.stack.isEmpty() && kind(shop, e) == Kind.CRAFT) out.add(e.stack.getItem());
            }
        }
        return out;
    }
    private static final Set<Item> CRAFTABLE = new HashSet<>();

    /** 조합대 · 대장장이 작업대 조합법으로 만들 수 있는가 (모드의 조합대 조합법 포함). */
    public static synchronized boolean craftable(MinecraftServer server, Item item) {
        if (server == null) return true;
        RecipeManager rm = server.getRecipeManager();
        if (rm != craftOwner) {
            CRAFTABLE.clear();
            for (Recipe<?> r : rm.getRecipes()) {
                if (r.getType() != RecipeType.CRAFTING && r.getType() != RecipeType.SMITHING) continue;
                try {
                    ItemStack out = r.getResultItem(server.registryAccess());
                    if (out != null && !out.isEmpty()) CRAFTABLE.add(out.getItem());
                } catch (Throwable ignored) {
                }
            }
            craftOwner = rm;
        }
        return CRAFTABLE.contains(item);
    }

    /** 이 사람이 이것을 직접 만든 적이 있는가 (게임 통계 '만든 수' — 조합대 · 대장장이 작업대 · 화로 등에서 꺼낼 때 오른다). */
    public static boolean crafted(ServerPlayer p, Item item) {
        try {
            return p.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 잠김 · 납품

    /** 이 사람에게 이 품목이 잠긴 까닭 ("lang 키|인수|인수"), 열려 있으면 null. */
    public static String lockNote(ServerPlayer p, ShopData shop, ShopData.Entry e) {
        Kind k = kind(shop, e);
        if (k == Kind.NONE) return null;
        String id = key(e.stack);
        Data.Rec r = data(p.server).peek(p.getUUID());
        if (r != null && r.unlocked.contains(id)) return null;
        String npc = ShopServer.shopText(p, shop.npcName == null || shop.npcName.isEmpty() ? "장비 상인" : shop.npcName).replace('|', '/');
        if (k == Kind.STACK) {
            int have = r == null ? 0 : r.delivered.getOrDefault(id, 0);
            return "rtshop.unlock.stack|" + have + "|" + need(e) + "|" + npc + "|" + pct();
        }
        Item item = e.stack.getItem();
        if (noWay(p.server, item)) return null;
        if (!craftable(p.server, item)) return "rtshop.unlock.any|" + npc + "|" + pct();
        return (crafted(p, item) ? "rtshop.unlock.craft_done|" : "rtshop.unlock.craft|") + npc + "|" + pct();
    }

    /** 잠긴 까닭의 글. */
    public static MutableComponent message(String note) {
        String[] n = note.split("\\|");
        Object[] args = new Object[n.length - 1];
        System.arraycopy(n, 1, args, 0, args.length);
        return Component.translatable(n[0], args);
    }

    /** 이 사람에게 잠긴 품목들 (품목 번호 → 까닭). */
    public static Map<Integer, String> locksFor(ServerPlayer p, ShopData shop) {
        Map<Integer, String> out = new LinkedHashMap<>();
        Config c = config();
        if (!c.enabled || shop == null || !c.shops.contains(shop.id)) return out;
        for (int i = 0; i < shop.entries.size(); i++) {
            String n = lockNote(p, shop, shop.entries.get(i));
            if (n != null) out.put(i, n);
        }
        return out;
    }

    /**
     * 팔았다 (ShopServer.sellVariant): 광석류는 판 수를 더해 한 세트가 되면, 장비는 직접 만든 적이 있으면(만드는 법이 없으면 그냥) 연다.
     * 바뀐 것이 있으면 true (열린 상점 창의 잠김을 다시 보낸다).
     */
    public static boolean onSold(ServerPlayer p, ShopData shop, ShopData.Entry e, long amount) {
        Kind k = kind(shop, e);
        if (k == Kind.NONE || amount <= 0) return false;
        String id = key(e.stack);
        Data d = data(p.server);
        Data.Rec r = d.of(p.getUUID());
        if (r.unlocked.contains(id)) return false;
        boolean open;
        if (k == Kind.STACK) {
            long now = Math.min(Integer.MAX_VALUE, (long) r.delivered.getOrDefault(id, 0) + amount);
            open = now >= need(e);
            if (open) r.delivered.remove(id);
            else r.delivered.put(id, (int) now);
        } else {
            Item item = e.stack.getItem();
            if (noWay(p.server, item)) return false;
            open = !craftable(p.server, item) || crafted(p, item);
            if (!open) {
                // 직접 만든 적이 없으면 납품으로 치지 않는다 (한꺼번에 팔 때 알림이 쏟아지지 않게 5초에 한 번)
                long t = System.currentTimeMillis();
                Long last = NOT_CRAFTED_SAID.get(p.getUUID());
                if (last == null || t - last > 5000) {
                    NOT_CRAFTED_SAID.put(p.getUUID(), t);
                    com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.unlock.not_crafted", e.stack.getHoverName()).withStyle(ChatFormatting.YELLOW));
                }
                return false;
            }
        }
        if (open) {
            r.unlocked.add(id);
            com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.unlock.opened", e.stack.getHoverName(), ShopServer.shopText(p, shop.npcName))
                    .withStyle(ChatFormatting.GREEN));
        }
        d.setDirty();
        return true;
    }

    private static final Map<UUID, Long> NOT_CRAFTED_SAID = new java.util.concurrent.ConcurrentHashMap<>();

    /** 열린 상점 창에 잠김을 다시 보낸다. */
    public static void sendLocks(ServerPlayer p, ShopData shop) {
        Map<Integer, String> m = locksFor(p, shop);
        int[] idx = new int[m.size()];
        String[] notes = new String[m.size()];
        int i = 0;
        for (Map.Entry<Integer, String> en : m.entrySet()) {
            idx[i] = en.getKey();
            notes[i++] = en.getValue();
        }
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new ShopLocksPacket(shop.id, shop.version, idx, notes));
    }

    // ------------------------------------------------------------------ 기록

    public static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::load, Data::new, Data.NAME);
    }

    /** world/data/rtshop_shop_unlocks.dat : 사람마다 판 수(광석류)와 열린 품목. */
    public static final class Data extends SavedData {
        public static final String NAME = "rtshop_shop_unlocks";

        public static final class Rec {
            public final Map<String, Integer> delivered = new LinkedHashMap<>();
            public final Set<String> unlocked = new LinkedHashSet<>();
        }

        private final Map<UUID, Rec> players = new LinkedHashMap<>();

        public Rec of(UUID id) {
            return players.computeIfAbsent(id, k -> new Rec());
        }

        public Rec peek(UUID id) {
            return players.get(id);
        }

        public void forget(UUID id) {
            if (players.remove(id) != null) setDirty();
        }

        /** N-25: 모든 사람의 기록을 지운다. */
        public int clearAll() {
            int n = players.size();
            players.clear();
            setDirty();
            return n;
        }

        public static Data load(CompoundTag tag) {
            Data d = new Data();
            ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag c = list.getCompound(i);
                if (!c.hasUUID("id")) continue;
                Rec r = d.of(c.getUUID("id"));
                CompoundTag dv = c.getCompound("delivered");
                for (String k : dv.getAllKeys()) r.delivered.put(k, dv.getInt(k));
                ListTag ul = c.getList("unlocked", Tag.TAG_STRING);
                for (int j = 0; j < ul.size(); j++) r.unlocked.add(ul.getString(j));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            for (Map.Entry<UUID, Rec> en : players.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.putUUID("id", en.getKey());
                CompoundTag dv = new CompoundTag();
                en.getValue().delivered.forEach(dv::putInt);
                c.put("delivered", dv);
                ListTag ul = new ListTag();
                for (String s : en.getValue().unlocked) ul.add(StringTag.valueOf(s));
                c.put("unlocked", ul);
                list.add(c);
            }
            tag.put("players", list);
            return tag;
        }
    }

    // ------------------------------------------------------------------ OP 명령: /rtshop unlocks <플레이어> [all|reset|<아이템>]

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ShopUnlocks.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("unlocks").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            Data.Rec r = data(t.server).peek(t.getUUID());
                            int open = r == null ? 0 : r.unlocked.size(), going = r == null ? 0 : r.delivered.size();
                            ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                                    t.getGameProfile().getName() + ": 납품으로 연 품목 " + open + "개, 납품 중 " + going + "개" + (r == null || r.unlocked.isEmpty() ? "" : " — " + String.join(", ", r.unlocked)),
                                    t.getGameProfile().getName() + ": " + open + " items opened by delivery, " + going + " in progress" + (r == null || r.unlocked.isEmpty() ? "" : " — " + String.join(", ", r.unlocked)))), false);
                            return 1;
                        })
                        .then(Commands.literal("reset").executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            data(t.server).forget(t.getUUID());
                            ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                                    t.getGameProfile().getName() + " 의 납품 기록을 지웠습니다.", "Cleared " + t.getGameProfile().getName() + "'s delivery record.")), true);
                            return 1;
                        }))
                        .then(Commands.literal("all").executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            int n = openAll(t);
                            ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                                    t.getGameProfile().getName() + " 에게 납품 품목 " + n + "개를 모두 열었습니다.", "Opened all " + n + " delivery items for " + t.getGameProfile().getName() + ".")), true);
                            return 1;
                        }))
                        .then(Commands.argument("item", StringArgumentType.greedyString()).executes(ctx -> {
                            ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                            String item = StringArgumentType.getString(ctx, "item").trim();
                            if (!item.contains(":")) item = "minecraft:" + item;
                            data(t.server).of(t.getUUID()).unlocked.add(item);
                            data(t.server).setDirty();
                            String it = item;
                            ctx.getSource().sendSuccess(() -> Component.literal(com.rtshop.story.StoryText.pick(ctx.getSource(),
                                    t.getGameProfile().getName() + " 에게 " + it + " 을(를) 열었습니다.", "Opened " + it + " for " + t.getGameProfile().getName() + ".")), true);
                            return 1;
                        })))));
    }

    /** 규칙이 걸린 품목을 모두 연다 (OP). 연 수. */
    public static int openAll(ServerPlayer p) {
        ShopLoader.Loaded l = ShopServer.loaded();
        if (l == null) return 0;
        Data d = data(p.server);
        Data.Rec r = d.of(p.getUUID());
        int n = 0;
        for (ShopData shop : l.shops.values()) {
            for (ShopData.Entry e : shop.entries) {
                if (kind(shop, e) != Kind.NONE && r.unlocked.add(key(e.stack))) n++;
            }
        }
        r.delivered.clear();
        d.setDirty();
        return n;
    }
}
