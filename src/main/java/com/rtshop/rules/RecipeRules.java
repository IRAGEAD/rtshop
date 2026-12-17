package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 서버 조합법 규칙 (config/rtshop/recipes.json).
 *  - disabled: 막을 조합법. 조합법 ID, "item:아이템ID"(그 아이템을 만드는 모든 조합법), "mod:모드ID"(그 모드의 모든 조합법).
 *  - custom: 직접 만든 조합법 (바닐라 데이터팩 형식). 기존 조합법과 ID 가 같으면 그것을 바꾼다(조절).
 * 데이터팩을 읽을 때(/reload 포함)마다 다시 적용하고, 막힌 조합법은 클라이언트(JEI 등)에서도 사라진다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class RecipeRules {
    private RecipeRules() {
    }

    public static final class Rules {
        public final Set<String> disabled = new LinkedHashSet<>();
        /** 이미 한 번 덧붙인 기본 금지 묶음의 이름 (운영자가 그 뒤에 푼 것을 다시 막지 않으려고). */
        public final Set<String> applied = new LinkedHashSet<>();
        /** id -> 조합법 JSON. */
        public final Map<String, JsonObject> custom = new LinkedHashMap<>();

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            JsonArray help = new JsonArray();
            help.add("서버 조합법 규칙. 게임 안에서 /rtshop recipes (OP) 로도 고칠 수 있습니다.");
            help.add("disabled: 막을 조합법. 조합법 ID(예: minecraft:tnt), item:아이템ID(그 아이템을 만드는 조합법 전부), mod:모드ID(그 모드의 조합법 전부)");
            help.add("custom: 직접 만든 조합법. {id, recipe: 데이터팩 형식}. 기존 조합법과 ID 가 같으면 그 조합법을 바꿉니다");
            help.add("고친 뒤 /rtshop reload 또는 /reload");
            o.add("_help", help);
            JsonArray d = new JsonArray();
            disabled.forEach(d::add);
            o.add("disabled", d);
            JsonArray c = new JsonArray();
            for (Map.Entry<String, JsonObject> e : custom.entrySet()) {
                JsonObject x = new JsonObject();
                x.addProperty("id", e.getKey());
                x.add("recipe", e.getValue());
                c.add(x);
            }
            o.add("custom", c);
            JsonArray ap = new JsonArray();
            applied.forEach(ap::add);
            o.add("_applied", ap);
            return o;
        }

        public static Rules fromJson(JsonObject o) {
            Rules r = new Rules();
            if (o.has("disabled")) {
                for (JsonElement e : o.getAsJsonArray("disabled")) {
                    String s = e.getAsString().trim();
                    if (!s.isEmpty()) r.disabled.add(s);
                }
            }
            if (o.has("_applied")) {
                for (JsonElement e : o.getAsJsonArray("_applied")) r.applied.add(e.getAsString().trim());
            }
            if (o.has("custom")) {
                for (JsonElement e : o.getAsJsonArray("custom")) {
                    JsonObject x = e.getAsJsonObject();
                    r.custom.put(x.get("id").getAsString().trim(), x.getAsJsonObject("recipe"));
                }
            }
            return r;
        }
    }

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("recipes.json");
    }

    private static Rules rules;

    public static synchronized Rules get() {
        if (rules == null) rules = load();
        return rules;
    }

    /** 3.58 (C-6): 같은 음식을 훨씬 싸게 만드는 조리법 — 모드의 조리법이라 그 모드가 없으면 아무 일도 없다. */
    public static final List<String> COOK_GAPS = List.of("create:smelting/bread", "create:smoking/bread", "create:campfire_cooking/bread",
            "farmersdelight:pumpkin_pie_from_pie_crust", "create:crafting/curiosities/cake", "kaleidoscope_cookery:chopping_board/sashimi_from_tropical_fish");
    /** 바닐라 조합법: Farmer's Delight 의 냄비 조리법이 남을 때만 막는다 (그 모드가 없으면 만들 길이 없어지므로). */
    public static final List<String> COOK_GAPS_FD = List.of("minecraft:beetroot_soup", "minecraft:rabbit_stew_from_brown_mushroom", "minecraft:rabbit_stew_from_red_mushroom");

    /** 기본 금지 묶음을 한 번만 덧붙인다 (깔린 서버의 recipes.json 은 운영자 것: 뒤에 푼 것은 다시 막지 않는다). 덧붙였으면 true. */
    public static boolean addDefaults(Rules r, boolean farmersDelight) {
        boolean changed = false;
        if (r.applied.add("cook_gaps@1")) {
            r.disabled.addAll(COOK_GAPS);
            changed = true;
        }
        if (farmersDelight && r.applied.add("cook_gaps_fd@1")) {
            r.disabled.addAll(COOK_GAPS_FD);
            changed = true;
        }
        return changed;
    }

    private static Rules load() {
        Path p = path();
        try {
            boolean fd = net.minecraftforge.fml.ModList.get().isLoaded("farmersdelight");
            if (Files.exists(p)) {
                Rules old = Rules.fromJson(JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject());
                if (addDefaults(old, fd)) save(old);
                return old;
            }
            Rules r = new Rules();
            addDefaults(r, fd);
            save(r);
            return r;
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] recipes.json 을 읽지 못했습니다: {}", e.getMessage());
            return new Rules();
        }
    }

    public static synchronized void save(Rules r) throws Exception {
        if (r.applied.isEmpty() && rules != null && rules != r) r.applied.addAll(rules.applied);   // 편집 화면에서 온 규칙에는 이 기록이 없다
        Files.createDirectories(path().getParent());
        Files.writeString(path(), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(r.toJson()), StandardCharsets.UTF_8);
        rules = r;
    }

    public static synchronized void reload() {
        rules = load();
    }

    // ------------------------------------------------------------------ 적용

    /** 데이터팩이 읽은 원래 조합법 (규칙을 바꿔도 여기서 다시 계산). */
    private static WeakReference<RecipeManager> lastManager = new WeakReference<>(null);
    private static Map<ResourceLocation, Recipe<?>> original = new LinkedHashMap<>();
    public static int lastDisabled, lastCustom;
    public static final List<String> lastErrors = new ArrayList<>();

    public static ResourceLocation outputId(Recipe<?> r, MinecraftServer server) {
        try {
            ItemStack out = r.getResultItem(server.registryAccess());
            return out.isEmpty() ? null : ForgeRegistries.ITEMS.getKey(out.getItem());
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * 결과를 getResultItem 으로 알려 주지 않는 조합법의 결과 아이템을 필드에서 찾는다 (ItemStack 필드 중 비어 있지 않은 것, 이름에 result · output 이 든 것 먼저).
     * 터무니없는 장비를 막는 데만 쓴다 (3.65.0).
     */
    public static ResourceLocation hiddenOutput(Recipe<?> r) {
        net.minecraft.world.item.Item best = null;
        try {
            for (Class<?> k = r.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                for (java.lang.reflect.Field f : k.getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                    net.minecraft.world.item.Item it = null;
                    if (f.getType() == ItemStack.class) {
                        f.setAccessible(true);
                        if (f.get(r) instanceof ItemStack st && !st.isEmpty()) it = st.getItem();
                    } else if (net.minecraft.world.item.Item.class.isAssignableFrom(f.getType())) {
                        f.setAccessible(true);
                        if (f.get(r) instanceof net.minecraft.world.item.Item i && i != net.minecraft.world.item.Items.AIR) it = i;
                    }
                    if (it == null) continue;
                    String n = f.getName().toLowerCase(java.util.Locale.ROOT);
                    if (n.contains("result") || n.contains("output")) return ForgeRegistries.ITEMS.getKey(it);
                    if (best == null) best = it;
                }
            }
        } catch (Throwable ignored) {
        }
        return best == null ? null : ForgeRegistries.ITEMS.getKey(best);
    }

    public static boolean disabled(Rules rules, ResourceLocation id, ResourceLocation output) {
        if (rules.disabled.contains(id.toString())) return true;
        if (rules.disabled.contains("mod:" + id.getNamespace())) return true;
        if (WorldRules.recipeBlocked(id, output)) return true; // 월드 규칙: 이 서버에서는 만들 수 없는 것
        if (output != null && com.rtshop.story.StorySeals.recipeLocked(output.toString())) return true; // 이야기: 퀘스트 보상으로만
        return output != null && rules.disabled.contains("item:" + output);
    }

    /** 데이터팩이 읽은 원래 조합법 (아직 적어 두지 않았으면 지금 적는다). */
    public static synchronized java.util.Collection<Recipe<?>> originals(MinecraftServer server) {
        RecipeManager rm = server.getRecipeManager();
        if (lastManager.get() != rm) {
            original = new LinkedHashMap<>();
            for (Recipe<?> r : rm.getRecipes()) original.put(r.getId(), r);
            lastManager = new WeakReference<>(rm);
        }
        return new ArrayList<>(original.values());
    }

    /** 4.10.6 점검용: 지난 적용에서 결과물의 인챈트를 뗀 조합법 수. */
    public static volatile int lastEnchantStripped;

    /** 원래 조합법(데이터팩)에서 규칙을 적용한 결과로 바꾼다. */
    public static synchronized void apply(MinecraftServer server, Rules rules) {
        RecipeManager rm = server.getRecipeManager();
        if (lastManager.get() != rm) {
            original = new LinkedHashMap<>();
            for (Recipe<?> r : rm.getRecipes()) original.put(r.getId(), r);
            lastManager = new WeakReference<>(rm);
        }
        List<Recipe<?>> out = new ArrayList<>();
        int off = 0, enchantStripped = 0;
        ItemPolicy.beginRecipes();
        for (Recipe<?> r : original.values()) {
            if (rules.custom.containsKey(r.getId().toString())) continue;
            ResourceLocation made = outputId(r, server);
            if (disabled(rules, r.getId(), made)) {
                off++;
                continue;
            }
            // 아이템 규칙: 총·지팡이·상점과 뽑기에 오른 장비·모드 장비는 만들 수 없다
            String why = ItemPolicy.recipeReason(r.getId(), made);
            if (why != null) {
                ItemPolicy.noteRecipe(why, r.getId(), made);
                off++;
                continue;
            }
            // 3.65.0: 결과를 알려 주지 않는 모드 전용 조합법(Arcane Vortex 의 작업대 등)도, 안에 든 결과 아이템이 터무니없이 센 장비면 막는다
            if (made == null) {
                ResourceLocation hidden = hiddenOutput(r);
                if (hidden != null && ItemPolicy.extreme(new ItemStack(ForgeRegistries.ITEMS.getValue(hidden)))) {
                    ItemPolicy.noteRecipe("extreme", r.getId(), hidden);
                    off++;
                    continue;
                }
            }
            // 4.10.6: 결과물에 인챈트가 붙어 나오는 조합법 — 인챈트 없이 나오게 바꾸고, 인챈트 북이면 막는다
            Recipe<?> plain = EnchantRules.recipeWithoutEnchant(r, server.registryAccess());
            if (plain == null) {
                ItemPolicy.noteRecipe("enchanted", r.getId(), made);
                off++;
                continue;
            }
            if (plain != r) enchantStripped++;
            out.add(plain);
        }
        lastEnchantStripped = enchantStripped;
        lastErrors.clear();
        int made = 0;
        for (Map.Entry<String, JsonObject> e : rules.custom.entrySet()) {
            try {
                ResourceLocation id = new ResourceLocation(e.getKey());
                Recipe<?> r = RecipeManager.fromJson(id, e.getValue(), ICondition.IContext.EMPTY);
                if (rules.disabled.contains(id.toString())) {
                    off++;
                    continue;
                }
                out.add(r);
                made++;
            } catch (Exception ex) {
                lastErrors.add(e.getKey() + ": " + ex.getMessage());
                RtShop.LOGGER.warn("[rtshop] 직접 만든 조합법 {} 을 읽지 못했습니다: {}", e.getKey(), ex.getMessage());
            }
        }
        rm.replaceRecipes(out);
        com.rtshop.shop.ShopUnlocks.recipesChanged();
        lastDisabled = off;
        lastCustom = made;
        RtShop.LOGGER.info("[rtshop] 조합법 규칙 적용: 막음 {}, 직접 만든 것 {}", off, made);
    }

    /** 규칙을 바꾼 뒤: 적용하고, 조합법이 실제로 바뀌었으면 접속한 사람들에게 한 번 다시 보낸다. */
    public static void applyAndSync(MinecraftServer server) {
        Map<ResourceLocation, Recipe<?>> before = snapshot(server);
        apply(server, get());
        syncIfChanged(server, before, "조합법 규칙 편집");
    }

    // ------------------------------------------------------------------ 3.94.14 CR-1: 바뀐 때만 한 번 보내기

    /**
     * 3.94.14 (CR-1): 조합법을 접속한 사람들에게 다시 보내는 것(PlayerList.reloadResources)은 모든 게임이 데이터팩 동기화를 통째로 다시 받게 한다
     * (JEI 를 처음부터 다시 켬 3.5~7초 · TaCZ 총 팩 · 다른 모드 자료). 상점 저장마다 이것을 두 번 해서 접속한 모든 게임이 11~15초 멈췄다.
     * 이제 조합법이 실제로 바뀐 때만, 한 번만 보낸다.
     */
    public static int syncSent, syncSkipped, syncChanged;
    public static String lastSyncReason = "";

    /** 지금 서버의 조합법 (ID → 객체). 접속한 게임들이 가진 것과 같다 (바꿀 때마다 syncIfChanged 로 보내므로). */
    public static Map<ResourceLocation, Recipe<?>> snapshot(MinecraftServer server) {
        Map<ResourceLocation, Recipe<?>> m = new java.util.HashMap<>();
        if (server == null || server.getRecipeManager() == null) return m;
        for (Recipe<?> r : server.getRecipeManager().getRecipes()) m.put(r.getId(), r);
        return m;
    }

    /** 두 조합법 목록이 손님 게임에 보내는 내용으로 같은가. 다르면 첫 차이를 글로, 같으면 null. */
    public static String difference(Map<ResourceLocation, Recipe<?>> before, Map<ResourceLocation, Recipe<?>> after) {
        if (before.size() != after.size()) return "개수 " + before.size() + " → " + after.size();
        for (Map.Entry<ResourceLocation, Recipe<?>> e : after.entrySet()) {
            Recipe<?> a = before.get(e.getKey());
            if (a == null) return "새로 생김 " + e.getKey();
            if (!sameOnWire(a, e.getValue())) return "내용이 바뀜 " + e.getKey();
        }
        return null;
    }

    /** 같은 객체이거나, 게임에 보낼 때의 내용(직렬화한 바이트)이 같으면 같다. 직접 만든 조합법은 적용할 때마다 새 객체라 내용으로 비교한다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static boolean sameOnWire(Recipe<?> a, Recipe<?> b) {
        if (a == b) return true;
        if (a.getClass() != b.getClass() || a.getSerializer() != b.getSerializer() || a.getType() != b.getType()) return false;
        io.netty.buffer.ByteBuf ra = io.netty.buffer.Unpooled.buffer(), rb = io.netty.buffer.Unpooled.buffer();
        try {
            net.minecraft.network.FriendlyByteBuf fa = new net.minecraft.network.FriendlyByteBuf(ra), fb = new net.minecraft.network.FriendlyByteBuf(rb);
            ((net.minecraft.world.item.crafting.RecipeSerializer) a.getSerializer()).toNetwork(fa, a);
            ((net.minecraft.world.item.crafting.RecipeSerializer) b.getSerializer()).toNetwork(fb, b);
            return io.netty.buffer.ByteBufUtil.equals(ra, rb);
        } catch (Throwable t) {
            return false; // 비교하지 못하면 바뀐 것으로 (보내는 쪽이 안전)
        } finally {
            ra.release();
            rb.release();
        }
    }

    /** before 와 지금 서버의 조합법이 다를 때만 접속한 사람들에게 한 번 보낸다. 보냈으면 true. */
    public static boolean syncIfChanged(MinecraftServer server, Map<ResourceLocation, Recipe<?>> before, String why) {
        if (server == null || server.getPlayerList() == null || before == null) return false;
        String diff;
        try {
            diff = difference(before, snapshot(server));
        } catch (Throwable t) {
            diff = "비교 실패 " + t;
        }
        if (diff == null) {
            syncSkipped++;
            lastSyncReason = why + ": 그대로";
            RtShop.LOGGER.info("[rtshop] {}: 조합법이 그대로라 접속한 사람들에게 다시 보내지 않습니다", why);
            return false;
        }
        syncChanged++;
        lastSyncReason = why + ": " + diff;
        if (server.getPlayerList().getPlayers().isEmpty()) return false;
        server.getPlayerList().reloadResources();
        syncSent++;
        RtShop.LOGGER.info("[rtshop] {}: 조합법이 바뀌어({}) 접속한 사람들에게 한 번 다시 보냈습니다", why, diff);
        return true;
    }

    public static Map<ResourceLocation, Recipe<?>> originalRecipes() {
        return original;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onTags(TagsUpdatedEvent event) {
        try {
            onTags$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("RecipeRules.onTags", rtshop$t);
        }
    }

    private static void onTags$safe(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.getRecipeManager() != null) {
            reload();
            apply(server, get());
        }
    }

    @SubscribeEvent
    public static void onStarting(ServerStartingEvent event) {
        try {
            onStarting$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("RecipeRules.onStarting", rtshop$t);
        }
    }

    private static void onStarting$safe(ServerStartingEvent event) {
        reload();
        apply(event.getServer(), get());
    }

    /** 편집기에 보낼 조합법 목록 (원래 조합법 + 직접 만든 것). */
    public static JsonObject listJson(MinecraftServer server) {
        apply(server, get());
        Rules r = get();
        JsonArray arr = new JsonArray();
        Set<String> seen = new LinkedHashSet<>();
        for (Recipe<?> rec : original.values()) {
            JsonObject o = new JsonObject();
            String id = rec.getId().toString();
            seen.add(id);
            o.addProperty("id", id);
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(rec.getType());
            o.addProperty("type", type == null ? "?" : type.getPath());
            ResourceLocation out = outputId(rec, server);
            o.addProperty("out", out == null ? "" : out.toString());
            int count = 1;
            try {
                count = rec.getResultItem(server.registryAccess()).getCount();
            } catch (Throwable ignored) {
            }
            o.addProperty("count", count);
            arr.add(o);
        }
        for (Map.Entry<String, JsonObject> e : r.custom.entrySet()) {
            if (seen.contains(e.getKey())) continue;
            JsonObject o = new JsonObject();
            o.addProperty("id", e.getKey());
            o.addProperty("type", "custom");
            JsonObject res = e.getValue().has("result") && e.getValue().get("result").isJsonObject() ? e.getValue().getAsJsonObject("result") : null;
            o.addProperty("out", res != null && res.has("item") ? res.get("item").getAsString() : "");
            o.addProperty("count", res != null && res.has("count") ? res.get("count").getAsInt() : 1);
            arr.add(o);
        }
        JsonObject o = new JsonObject();
        o.add("recipes", arr);
        o.add("rules", r.toJson());
        JsonArray err = new JsonArray();
        lastErrors.forEach(err::add);
        o.add("errors", err);
        return o;
    }
}
