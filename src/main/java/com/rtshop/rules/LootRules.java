package com.rtshop.rules;

import com.google.common.base.Suppliers;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.rtshop.RtShop;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * 상자 등 전리품 규칙 (config/rtshop/loot.json).
 *  tables: { "전리품표 ID 또는 끝이 * 인 묶음": { clear, remove:[아이템], add:[{item, chance(0~1), min, max}] } }
 *  - clear: 원래 나오던 것을 모두 지움 · remove: 이 아이템들은 나오지 않음 · add: 확률대로 추가.
 *  - 원래 나오던 아이템의 확률을 바꾸려면 remove 와 add 에 함께 넣는다 (편집기가 그렇게 저장함).
 */
public class LootRules extends LootModifier {
    public static final Supplier<Codec<LootRules>> CODEC = Suppliers.memoize(
            () -> RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, LootRules::new)));

    static {
        com.rtshop.farm.FarmLootModifier.SERIALIZERS.register("loot_rules", CODEC);
    }

    /** 클래스를 일찍 읽어서 위 등록이 돌게 한다. */
    public static void init() {
    }

    public LootRules(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }

    public static final class Add {
        public String item;
        public double chance;
        public int min, max;
    }

    public static final class Table {
        public boolean clear;
        public final Set<String> remove = new LinkedHashSet<>();
        public final List<Add> add = new ArrayList<>();

        public boolean empty() {
            return !clear && remove.isEmpty() && add.isEmpty();
        }

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            if (clear) o.addProperty("clear", true);
            JsonArray r = new JsonArray();
            remove.forEach(r::add);
            o.add("remove", r);
            JsonArray a = new JsonArray();
            for (Add x : add) {
                JsonObject e = new JsonObject();
                e.addProperty("item", x.item);
                e.addProperty("chance", x.chance);
                e.addProperty("min", x.min);
                e.addProperty("max", x.max);
                a.add(e);
            }
            o.add("add", a);
            return o;
        }

        public static Table fromJson(JsonObject o) {
            Table t = new Table();
            t.clear = o.has("clear") && o.get("clear").getAsBoolean();
            if (o.has("remove")) for (JsonElement e : o.getAsJsonArray("remove")) t.remove.add(e.getAsString().trim());
            if (o.has("add")) {
                for (JsonElement e : o.getAsJsonArray("add")) {
                    JsonObject x = e.getAsJsonObject();
                    Add a = new Add();
                    a.item = x.get("item").getAsString().trim();
                    a.chance = Math.max(0, Math.min(1, x.has("chance") ? x.get("chance").getAsDouble() : 1));
                    a.min = Math.max(1, x.has("min") ? x.get("min").getAsInt() : 1);
                    a.max = Math.max(a.min, x.has("max") ? x.get("max").getAsInt() : a.min);
                    t.add.add(a);
                }
            }
            return t;
        }
    }

    public static final class Rules {
        public final Map<String, Table> tables = new TreeMap<>();

        public JsonObject toJson() {
            JsonObject o = new JsonObject();
            JsonArray help = new JsonArray();
            help.add("상자 등 전리품 규칙. 게임 안에서 /rtshop loot (OP) 로 확률을 보며 고칠 수 있습니다.");
            help.add("tables 의 키: 전리품표 ID (예: minecraft:chests/simple_dungeon) 또는 끝이 * 인 묶음 (예: minecraft:chests/*)");
            help.add("clear: true 면 원래 나오던 것을 모두 지움 · remove: 나오지 않게 할 아이템 · add: {item, chance(0~1), min, max} 확률대로 추가");
            help.add("원래 나오던 아이템의 확률을 바꾸려면 remove 와 add 에 함께 넣습니다");
            o.add("_help", help);
            JsonObject t = new JsonObject();
            for (Map.Entry<String, Table> e : tables.entrySet()) {
                if (!e.getValue().empty()) t.add(e.getKey(), e.getValue().toJson());
            }
            o.add("tables", t);
            return o;
        }

        public static Rules fromJson(JsonObject o) {
            Rules r = new Rules();
            if (o.has("tables")) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("tables").entrySet()) {
                    r.tables.put(e.getKey().trim(), Table.fromJson(e.getValue().getAsJsonObject()));
                }
            }
            return r;
        }

        /** 이 전리품표에 맞는 규칙들 (묶음 먼저, 정확한 ID 나중). */
        public List<Table> matching(String id) {
            List<Table> out = new ArrayList<>();
            for (Map.Entry<String, Table> e : tables.entrySet()) {
                String k = e.getKey();
                if (k.endsWith("*") && id.startsWith(k.substring(0, k.length() - 1))) out.add(e.getValue());
            }
            Table exact = tables.get(id);
            if (exact != null) out.add(exact);
            return out;
        }
    }

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("loot.json");
    }

    private static Rules rules;

    public static synchronized Rules get() {
        if (rules == null) rules = load();
        return rules;
    }

    private static Rules load() {
        try {
            if (Files.exists(path())) {
                return Rules.fromJson(JsonParser.parseString(Files.readString(path(), StandardCharsets.UTF_8)).getAsJsonObject());
            }
            Rules r = new Rules();
            save(r);
            return r;
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] loot.json 을 읽지 못했습니다: {}", e.getMessage());
            return new Rules();
        }
    }

    public static synchronized void save(Rules r) throws Exception {
        Files.createDirectories(path().getParent());
        Files.writeString(path(), new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(r.toJson()), StandardCharsets.UTF_8);
        rules = r;
    }

    public static synchronized void reload() {
        rules = load();
    }

    /** 시험용: 파일을 건드리지 않고 규칙을 바꾼다. */
    public static synchronized void setForTest(Rules r) {
        rules = r;
    }

    static Item item(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null || !ForgeRegistries.ITEMS.containsKey(rl) ? null : ForgeRegistries.ITEMS.getValue(rl);
    }

    static String idOf(ItemStack s) {
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(s.getItem());
        return rl == null ? "" : rl.toString();
    }

    public static void applyRules(List<Table> ts, ObjectArrayList<ItemStack> loot, net.minecraft.util.RandomSource rnd) {
        for (Table t : ts) {
            if (t.clear) loot.clear();
            if (!t.remove.isEmpty()) loot.removeIf(s -> t.remove.contains(idOf(s)));
            for (Add a : t.add) {
                Item it = item(a.item);
                if (it == null || rnd.nextDouble() >= a.chance) continue;
                int n = a.min + (a.max > a.min ? rnd.nextInt(a.max - a.min + 1) : 0);
                while (n > 0) {
                    int k = Math.min(n, it.getMaxStackSize());
                    loot.add(new ItemStack(it, k));
                    n -= k;
                }
            }
        }
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        try {
            // 월드 규칙: 막아 둔 모드의 물건은 상자·몹 전리품에서 뺀다 (블록을 캤을 때 나오는 것은 건드리지 않는다)
            if (!ctx.getQueriedLootTableId().getPath().startsWith("blocks/")) {
                loot.removeIf(WorldRules::lootBlocked);
                // 아이템 규칙: 금지한 모드의 물건과 모드 장비는 전리품에서 뺀다 (보스의 전리품은 금지 목록만 본다)
                boolean bossTable = false;
                try {
                    bossTable = ctx.hasParam(LootContextParams.THIS_ENTITY) && MobRules.boss(ctx.getParam(LootContextParams.THIS_ENTITY));
                } catch (Throwable ignored) {
                }
                final boolean bt = bossTable;
                loot.removeIf(s -> ItemPolicy.lootBanned(s, bt));
                if (bt) loot.removeIf(MobRules::bossBook);   // 3.93.0: 보스의 전리품표에서도 인챈트 북 · 스킬북은 뺀다
                if (wildContainer(ctx)) {   // 3.92.0 (L-1): 야생의 상자에서는 모드 장비 · 인챈트 북 · 스킬북이 나오지 않는다
                    int before = loot.size();
                    loot.removeIf(ItemPolicy::chestBanned);
                    chestRemovedForTest += before - loot.size();
                } else if (!gatherOff && gathered(ctx)) {   // 3.94.1 (FL-1): 낚시 · 물물교환 · 선물 · 고고학 — 인챈트 북 · 스킬북 · 모드 장비, 낚시에서는 관계없는 모드 아이템도
                    final boolean fishing = fishingRoll(ctx);
                    int before = loot.size();
                    loot.removeIf(s -> ItemPolicy.gatherBanned(s, fishing));
                    gatherRemovedForTest += before - loot.size();
                }
            } else {
                loot.removeIf(ItemPolicy::blockDropBanned);   // 캐서 얻는 길도 막아 둔 것 (Create)
            }
            try {
                enchantPass(ctx.getQueriedLootTableId(), loot, ctx);   // 4.10.6: 우리 차례가 마지막일 때 · 믹스인이 붙지 않았을 때도
            } catch (Throwable ignored) {
            }
            try {
                com.rtshop.story.SherdPity.apply(loot, ctx);   // 3.85 (M-52): 도기 조각 퀘스트 중이면 고고학 털기가 늦어도 넷째에는 도기 조각
            } catch (Throwable ignored) {
            }
            Rules r = get();
            if (r.tables.isEmpty()) return loot;
            List<Table> ts = r.matching(ctx.getQueriedLootTableId().toString());
            if (!ts.isEmpty()) applyRules(ts, loot, ctx.getRandom());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 전리품 규칙 적용 실패: {}", t.toString());
        }
        return loot;
    }

    /** 점검용: 야생의 상자 규칙으로 뺀 수. */
    public static int chestRemovedForTest;

    // ------------------------------------------------------------------ 4.10.6 마지막 손질: 인챈트가 붙은 것은 어디서도 나오지 않는다

    /** 점검용: 마지막 손질이 뺀 수 · 인챈트만 뗀 수 · 모든 전리품 변경 뒤에 불린 횟수 (믹스인이 붙었는지). */
    public static volatile int enchantRemovedForTest, enchantStrippedForTest, finalHookCalls;

    /**
     * 4.10.6 (사용자 12-18 00:56 「고대 도시나 항아리 등에서 아직도 인챈트가 적용된 장비들이 스폰돼. 나오지 않게 제대로 모든 곳을 막아줘.」):
     * Forge 가 모든 전역 전리품 변경(GLM)을 끝낸 바로 뒤에 불린다 (mixin/LootFinalPassMixin) — 우리 규칙 뒤에 다른 모드가 더한 것까지 본다.
     */
    public static void finalHook(ResourceLocation id, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        finalHookCalls++;
        enchantPass(id, loot, ctx);
    }

    /**
     * 어떤 전리품 표에서든 인챈트 북 · 인챈트가 붙은 물건을 뺀다. 그동안 빠져 있던 길:
     * 블록을 깨서 나오는 표 (blocks/… — Supplementaries 의 항아리가 인챈트된 철 투구 · 장화를 줬다), 보스의 표 (선장 코넬리아의 인챈트된 투구), 이름에 reward · gift 가 든 표,
     * 다른 모드가 우리 규칙 뒤에 더한 것.
     * <ul>
     * <li>보스의 것 (보스의 전리품표 · bossLootTables): 물건은 그대로 두고 인챈트만 뗀다. 인챈트 북은 뺀다.</li>
     * <li>블록의 표: 표가 (따라가는 표까지) 인챈트를 붙이는 표일 때만 — 사람이 넣어 둔 물건이 표를 거쳐 나오는 블록은 건드리지 않는다.</li>
     * <li>RT Shop 의 표 · RT Shop 의 물건 · lootAllow 는 그대로. 끄기: item_policy.json 의 noEnchantedSources.</li>
     * </ul>
     */
    public static void enchantPass(ResourceLocation id, ObjectArrayList<ItemStack> loot, LootContext ctx) {
        if (loot == null || loot.isEmpty() || id == null || ctx == null || gatherOff) return;
        boolean any = false;
        for (ItemStack s : loot) {
            if (EnchantRules.enchanted(s)) {
                any = true;
                break;
            }
        }
        if (!any) return;
        ItemPolicy.Config c = ItemPolicy.get();
        if (!c.enabled || !c.noEnchantedSources || id.getNamespace().startsWith(RtShop.MODID)) return;
        if (id.getPath().startsWith("blocks/") && !enchantingTable(ctx.getLevel().getServer(), id)) return;
        boolean boss = c.bossLootTables.contains(id.toString());
        if (!boss) {
            try {
                boss = ctx.hasParam(LootContextParams.THIS_ENTITY) && MobRules.boss(ctx.getParam(LootContextParams.THIS_ENTITY));
            } catch (Throwable ignored) {
            }
        }
        for (int i = loot.size() - 1; i >= 0; i--) {
            ItemStack s = loot.get(i);
            if (!EnchantRules.enchanted(s) || ItemPolicy.lootKeepsEnchant(s)) continue;
            if (boss && !(s.getItem() instanceof net.minecraft.world.item.EnchantedBookItem)) {
                stripEnchant(s);
                enchantStrippedForTest++;
            } else {
                loot.remove(i);
                enchantRemovedForTest++;
            }
        }
    }

    /** 인챈트만 뗀다 (물건은 그대로). */
    public static void stripEnchant(ItemStack s) {
        s.removeTagKey("Enchantments");
        s.removeTagKey("RepairCost");
    }

    private static final java.util.regex.Pattern ENCHANT_FN = java.util.regex.Pattern.compile(
            "enchant_with_levels|enchant_randomly|set_enchantments|Enchantments:\\[|\\{Enchantments|StoredEnchantments|minecraft:enchanted_book");
    private static final Map<ResourceLocation, Boolean> ENCHANTING = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Object enchantingFor;

    /** 이 표 (또는 이 표가 따라가는 표) 가 인챈트를 붙이는가 — 표의 JSON 을 본다 (도구의 인챈트를 묻는 조건은 치지 않는다). 다시 읽으면 새로 셈한다. */
    public static boolean enchantingTable(MinecraftServer server, ResourceLocation id) {
        if (server == null) return false;
        Object key = server.getLootData();
        if (enchantingFor != key) {
            ENCHANTING.clear();
            enchantingFor = key;
        }
        Boolean known = ENCHANTING.get(id);
        if (known != null) return known;
        boolean hit = false;
        try {
            java.util.Set<ResourceLocation> reached = new java.util.HashSet<>();
            possibleItems(server, id, reached);
            reached.add(id);
            for (ResourceLocation t : reached) {
                JsonElement j = tableJson(server, t);
                if (j != null && ENCHANT_FN.matcher(j.toString()).find()) {
                    hit = true;
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
        ENCHANTING.put(id, hit);
        return hit;
    }

    /**
     * 3.92.0 (L-1): 야생의 상자(건축물의 보관함 · 통 · 수레 상자 …)의 전리품인가. 몹 · 보스의 드롭(피해 정보가 있다), 낚시 · 고고학 · 블록(도구가 있다),
     * 물물교환 · 선물 같은 gameplay 표, 발전 과제의 보상 표, RT Shop 과 나선 비경의 보상 상자(야생의 것이 아니다)는 아니다.
     */
    /** 이름만 보고: 야생의 상자일 수 있는 표인가 (wildContainer 의 앞 절반 — 목록을 뽑을 때도 쓴다). */
    public static boolean wildPath(ResourceLocation id) {
        String path = id.getPath();
        if (path.startsWith("blocks/") || path.startsWith("entities/") || path.startsWith("gameplay/") || path.contains("archaeology")) return false;
        // 발전 과제의 보상 · 시작 꾸러미 같은 '주는' 표는 상자와 같은 모양(ORIGIN + 사람)이라 이름으로 가린다 (모드의 안내서 등이 사라지지 않게)
        if (path.contains("reward") || path.contains("advancement") || path.contains("gift") || path.contains("starter") || path.contains("grant")) return false;
        // RT Shop 의 표(rtshop · 층 상자 보상 rtshop_abyss …)와 나선 비경의 표는 운영자가 정한 보상이다
        return !id.getNamespace().startsWith(RtShop.MODID) && !id.getNamespace().equals("spiral_abyss");
    }

    /** 점검용: 채집 표 규칙으로 뺀 수. */
    public static int gatherRemovedForTest;
    /** 목록을 뽑을 때만: 채집 표 규칙을 잠깐 끈다 (이 규칙이 무엇을 뺐는지 견주어 보려고). */
    public static volatile boolean gatherOff;

    /** 이름만 보고: 채집 표인가 — 낚시 · 물물교환 · 선물 · 스니퍼(gameplay/…), 모드의 낚시 표, 고고학. RT Shop 과 나선 비경의 표는 아니다. */
    public static boolean gatherPath(ResourceLocation id) {
        if (id.getNamespace().startsWith(RtShop.MODID) || id.getNamespace().equals("spiral_abyss")) return false;
        String path = id.getPath();
        if (path.startsWith("blocks/") || path.startsWith("entities/")) return false;
        return path.startsWith("gameplay/") || path.contains("fishing") || path.contains("archaeology");
    }

    /**
     * 3.94.1 (FL-1, 사용자 12-01 22:48 "낚시 등의 방법에서 낚시와 관련이 없는 아이템(인챈트 북, 스킬북 등)이 나오지 않도록"):
     * 상자도 몹도 블록도 아닌 전리품인가 — 채집 표(gatherPath), 또는 어느 표든 낚싯대를 든 사람이 낚시 조건으로 여는 것 (fishingRoll).
     * Starcatcher 는 낚시의 보물을 데이터 팩이 가리키는 아무 표(바닐라의 낚시 보물, 상자 표 …)에서 낚시 조건(도구 + 낚는 사람)으로 뽑는다.
     */
    public static boolean gathered(LootContext ctx) {
        try {
            ResourceLocation id = ctx.getQueriedLootTableId();
            if (id.getNamespace().startsWith(RtShop.MODID) || id.getNamespace().equals("spiral_abyss")) return false;
            String path = id.getPath();
            if (path.startsWith("blocks/") || path.startsWith("entities/")) return false;
            if (ctx.hasParam(LootContextParams.DAMAGE_SOURCE) || ctx.hasParam(LootContextParams.BLOCK_STATE)) return false;
            return gatherPath(id) || fishingRoll(ctx);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * 낚시로 뽑는 것인가: 낚시 표, 낚시찌가 여는 표, 낚싯대를 든(또는 낚시 중인) 사람이 도구 조건으로 여는 표 (Starcatcher 의 보물 — 도구 칸에는 다른 손의 물건이 들어갈 수 있어
     * 도구가 아니라 사람의 손을 본다). 도구만 있다고 낚시로 보지 않는다 — Spelunkery 의 숫돌 갈기 · 사금 채취 같은 모드의 표도 도구를 넣어 연다.
     */
    public static boolean fishingRoll(LootContext ctx) {
        try {
            if (ctx.getQueriedLootTableId().getPath().contains("fishing")) return true;
            if (ctx.hasParam(LootContextParams.DAMAGE_SOURCE) || ctx.hasParam(LootContextParams.BLOCK_STATE) || !ctx.hasParam(LootContextParams.THIS_ENTITY)) return false;
            net.minecraft.world.entity.Entity e = ctx.getParam(LootContextParams.THIS_ENTITY);
            if (e instanceof net.minecraft.world.entity.projectile.FishingHook) return true;
            return ctx.hasParam(LootContextParams.TOOL) && e instanceof net.minecraft.world.entity.player.Player p
                    && (p.fishing != null || rod(p.getMainHandItem()) || rod(p.getOffhandItem()));
        } catch (Throwable t) {
            return false;
        }
    }

    /** 낚싯대인가 (바닐라 · 모드의 낚싯대, Starcatcher 의 낚싯대). */
    public static boolean rod(ItemStack s) {
        if (s == null || s.isEmpty()) return false;
        if (s.getItem() instanceof net.minecraft.world.item.FishingRodItem) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && (id.getPath().contains("fishing_rod") || (id.getNamespace().equals("starcatcher") && id.getPath().contains("rod")));
    }

    /** 채집 표를 n번 열어 본 결과 (규칙 적용 뒤). fishing = 낚싯대를 들고 여는 것처럼(Starcatcher 의 보물), 아니면 선물 · 물물교환처럼 도구 없이. */
    public static Map<String, Stat> sampleGather(ServerLevel level, ResourceLocation table, int n, boolean fishing) {
        Map<String, Stat> out = new LinkedHashMap<>();
        LootTable lt = level.getServer().getLootData().getLootTable(table);
        net.minecraftforge.common.util.FakePlayer who = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        LootParams.Builder b = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, who.position()).withParameter(LootContextParams.THIS_ENTITY, who);
        ItemStack rod = new ItemStack(net.minecraft.world.item.Items.FISHING_ROD);
        if (fishing) b.withParameter(LootContextParams.TOOL, rod);
        LootParams params = b.create(fishing ? LootContextParamSets.FISHING : LootContextParamSets.GIFT);
        ItemStack held = who.getMainHandItem();
        if (fishing) who.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, rod);   // 낚싯대를 든 사람이 여는 것처럼
        try {
            for (int i = 0; i < n; i++) {
                List<ItemStack> got;
                try {
                    got = lt.getRandomItems(params);
                } catch (Throwable t) {
                    break;
                }
                Map<String, Integer> once = new LinkedHashMap<>();
                for (ItemStack st : got) if (!st.isEmpty()) once.merge(idOf(st), st.getCount(), Integer::sum);
                for (Map.Entry<String, Integer> e : once.entrySet()) {
                    Stat st = out.computeIfAbsent(e.getKey(), k -> new Stat());
                    st.hits++;
                    st.total += e.getValue();
                }
            }
        } finally {
            if (fishing) who.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
        }
        return out;
    }

    /**
     * Starcatcher 가 낚시의 보물로 쓰는 것 (데이터 팩의 data_maps/…/treasures.json): {전리품 표들, 표 없이 바로 주는 아이템들}.
     * 바로 주는 아이템은 전리품이 아니라서 이 규칙이 닿지 않는다 — 목록에 적어 운영자가 볼 수 있게 한다.
     */
    public static List<Set<String>> starcatcherTreasure(MinecraftServer server) {
        Set<String> tables = new java.util.TreeSet<>(), stacks = new java.util.TreeSet<>();
        try {
            for (Map.Entry<ResourceLocation, List<net.minecraft.server.packs.resources.Resource>> e
                    : server.getResourceManager().listResourceStacks("data_maps", r -> r.getPath().endsWith("treasures.json")).entrySet()) {
                for (net.minecraft.server.packs.resources.Resource res : e.getValue()) {
                    try (java.io.Reader in = res.openAsReader()) {
                        collectTreasure(JsonParser.parseReader(in), null, tables, stacks);
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return List.of(tables, stacks);
    }

    private static void collectTreasure(JsonElement el, String key, Set<String> tables, Set<String> stacks) {
        if (el == null) return;
        if (el.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
                if (e.getKey().equals("blacklist")) continue;
                if (e.getKey().equals("stacks")) {
                    collectStacks(e.getValue(), stacks);
                    continue;
                }
                collectTreasure(e.getValue(), e.getKey(), tables, stacks);
            }
        } else if (el.isJsonArray()) {
            for (JsonElement x : el.getAsJsonArray()) collectTreasure(x, key, tables, stacks);
        } else if ("loot_table".equals(key) && el.isJsonPrimitive()) {
            tables.add(el.getAsString());
        }
    }

    private static void collectStacks(JsonElement el, Set<String> stacks) {
        if (el == null) return;
        if (el.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
                if ((e.getKey().equals("id") || e.getKey().equals("item")) && e.getValue().isJsonPrimitive()) stacks.add(e.getValue().getAsString());
                else collectStacks(e.getValue(), stacks);
            }
        } else if (el.isJsonArray()) {
            for (JsonElement x : el.getAsJsonArray()) collectStacks(x, stacks);
        }
    }

    public static boolean wildContainer(LootContext ctx) {
        try {
            ResourceLocation id = ctx.getQueriedLootTableId();
            if (!wildPath(id)) return false;
            if (ctx.hasParam(LootContextParams.DAMAGE_SOURCE) || ctx.hasParam(LootContextParams.TOOL) || ctx.hasParam(LootContextParams.BLOCK_STATE)) return false;
            return ctx.hasParam(LootContextParams.ORIGIN);
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 확률 보기 (표본 뽑기)

    /** 편집기에 보일 전리품표: 상자(야생 보관함) + 몹 처치 전리품. */
    public static List<String> editableTables(MinecraftServer server) {
        List<String> out = chestTables(server);
        List<String> mobs = new ArrayList<>();
        for (ResourceLocation id : server.getLootData().getKeys(LootDataType.TABLE)) {
            if (!id.getPath().startsWith("entities/")) continue;
            String e = id.getNamespace() + ":" + id.getPath().substring("entities/".length());
            if (ForgeRegistries.ENTITY_TYPES.containsKey(ResourceLocation.tryParse(e))) mobs.add(id.toString());
        }
        mobs.sort(String::compareTo);
        out.addAll(mobs);
        return out;
    }

    /** 상자 전리품표 목록. */
    public static List<String> chestTables(MinecraftServer server) {
        List<String> out = new ArrayList<>();
        for (ResourceLocation id : server.getLootData().getKeys(LootDataType.TABLE)) {
            if (id.getPath().startsWith("chests/") || id.getPath().contains("/chests/")) out.add(id.toString());
        }
        out.sort(String::compareTo);
        return out;
    }

    public static final class Stat {
        public int hits;
        public long total;
        public int min = Integer.MAX_VALUE, max;
    }

    // ------------------------------------------------------------------ 3.94.11: 전리품표가 낼 수 있는 것 전부 (구조로 읽기)

    /**
     * 3.94.11 (MT-2 검토의 남은 것): 전리품표가 낼 수 있는 아이템 ID 전부 — 표본(몇 번 굴려 보기)이 아니라 표의 구조를 따라가므로 늘 같다.
     * 불러온 표(다른 모드가 LootTableLoadEvent 로 더한 칸 포함)를 Gson 으로 JSON 으로 바꾸고, 안 되면 데이터 팩의 JSON 파일을 읽어
     * minecraft:item(이름) · minecraft:loot_table(그 표를 따라감) · minecraft:tag(그 태그의 아이템)를 모은다. 전역 전리품 변경(GLM)은 넣지 않는다 (표본 raw 와 같음).
     * 표를 못 읽으면 null.
     */
    public static Set<String> possibleItems(MinecraftServer server, ResourceLocation table) {
        return possibleItems(server, table, null);
    }

    /** reached 를 주면 따라간 표(자기 자신 포함)를 거기에 넣는다 — 보스 표가 가리키는 보상 표를 '다른 상자'로 치지 않으려고. */
    public static Set<String> possibleItems(MinecraftServer server, ResourceLocation table, java.util.Set<ResourceLocation> reached) {
        Set<String> out = new LinkedHashSet<>();
        java.util.Set<ResourceLocation> seen = new java.util.HashSet<>();
        seen.add(table);
        boolean ok = walkTable(server, table, out, seen, 0);
        if (reached != null) reached.addAll(seen);
        return ok ? out : null;
    }

    /** 시험용: 표의 JSON 에 나오는 항목 종류(type)들 — 구조로 못 읽는 모드 항목이 있는지 보려고. */
    public static Set<String> entryTypesForTest(MinecraftServer server, ResourceLocation table) {
        Set<String> out = new java.util.TreeSet<>();
        JsonElement j = tableJson(server, table);
        collectTypes(j, out);
        return out;
    }

    private static void collectTypes(JsonElement el, Set<String> out) {
        if (el == null) return;
        if (el.isJsonArray()) {
            for (JsonElement c : el.getAsJsonArray()) collectTypes(c, out);
        } else if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            if (o.has("type") && o.get("type").isJsonPrimitive()) out.add(o.get("type").getAsString() + (o.has("name") && o.get("name").isJsonPrimitive() ? "=" + o.get("name").getAsString() : ""));
            if (o.has("function") && o.get("function").isJsonPrimitive()) out.add("fn " + o.get("function").getAsString());
            for (Map.Entry<String, JsonElement> e : o.entrySet()) collectTypes(e.getValue(), out);
        }
    }

    private static boolean walkTable(MinecraftServer server, ResourceLocation table, Set<String> out, java.util.Set<ResourceLocation> seen, int depth) {
        JsonElement json = tableJson(server, table);
        if (json == null) return false;
        walkLoot(server, json, out, seen, depth);
        return true;
    }

    /** 표의 JSON: 불러온 표를 Gson 으로 바꾼 것, 안 되면 데이터 팩의 파일. 둘 다 안 되면 null. */
    static JsonElement tableJson(MinecraftServer server, ResourceLocation table) {
        try {
            LootTable lt = server.getLootData().getLootTable(table);
            if (lt != null && lt != LootTable.EMPTY) {
                JsonElement j = net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create().toJsonTree(lt);
                if (j != null && j.isJsonObject()) return j;
            }
        } catch (Throwable ignored) {
            // 모드의 항목 · 함수가 JSON 으로 바뀌지 않으면 파일로
        }
        try {
            ResourceLocation file = new ResourceLocation(table.getNamespace(), "loot_tables/" + table.getPath() + ".json");
            java.util.Optional<net.minecraft.server.packs.resources.Resource> r = server.getResourceManager().getResource(file);
            if (r.isEmpty()) return null;
            try (java.io.Reader rd = r.get().openAsReader()) {
                return JsonParser.parseReader(rd);
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static void walkLoot(MinecraftServer server, JsonElement el, Set<String> out, java.util.Set<ResourceLocation> seen, int depth) {
        if (el == null || depth > 8) return;
        if (el.isJsonArray()) {
            for (JsonElement c : el.getAsJsonArray()) walkLoot(server, c, out, seen, depth);
            return;
        }
        if (!el.isJsonObject()) return;
        JsonObject o = el.getAsJsonObject();
        String type = o.has("type") && o.get("type").isJsonPrimitive() ? o.get("type").getAsString() : "";
        if (!type.isEmpty() && type.indexOf(':') < 0) type = "minecraft:" + type;
        String name = o.has("name") && o.get("name").isJsonPrimitive() ? o.get("name").getAsString() : null;
        if (name != null) {
            switch (type) {
                case "minecraft:item" -> {
                    ResourceLocation id = ResourceLocation.tryParse(name);
                    if (id != null) out.add(id.toString());
                }
                case "minecraft:loot_table" -> {
                    ResourceLocation id = ResourceLocation.tryParse(name);
                    if (id != null && seen.add(id)) walkTable(server, id, out, seen, depth + 1);
                }
                case "minecraft:tag" -> {
                    try {
                        ResourceLocation tag = ResourceLocation.tryParse(name);
                        var tags = ForgeRegistries.ITEMS.tags();
                        if (tag != null && tags != null) {
                            for (Item it : tags.getTag(net.minecraft.tags.ItemTags.create(tag))) {
                                ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
                                if (id != null) out.add(id.toString());
                            }
                        }
                    } catch (Throwable ignored) {
                    }
                }
                default -> {
                }
            }
        }
        // 칸 안의 칸(풀 · 항목 · 묶음 항목의 children)을 따라간다. 조건(conditions)과 함수(functions)는 떨어뜨리는 물건이 아니다
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            String k = e.getKey();
            if (k.equals("conditions") || k.equals("functions") || k.equals("predicate") || k.equals("term") || k.equals("terms")) continue;
            JsonElement v = e.getValue();
            if (v.isJsonArray() || v.isJsonObject()) walkLoot(server, v, out, seen, depth);
        }
    }

    /** 전리품표를 n번 열어 본 결과: 아이템 -> 나온 횟수·개수. raw = 규칙 적용 전(원래), 아니면 적용 후(다른 모드 규칙 포함). */
    public static Map<String, Stat> sample(ServerLevel level, ResourceLocation table, int n, boolean raw) {
        return sample(level, table, n, raw, null);
    }

    /** keep 을 주면 그 조건에 맞는 것만 센다 (몹이 죽을 때 한 번 더 거르는 규칙을 흉내 낼 때). */
    public static Map<String, Stat> sample(ServerLevel level, ResourceLocation table, int n, boolean raw, java.util.function.Predicate<ItemStack> keep) {
        Map<String, Stat> out = new LinkedHashMap<>();
        LootTable lt = level.getServer().getLootData().getLootTable(table);
        // 몹 전리품표: 그 몹을 (세계에 넣지 않고) 하나 만들어 플레이어가 잡은 것처럼 연다
        net.minecraft.world.entity.Entity victim = null;
        net.minecraftforge.common.util.FakePlayer killer = null;
        if (table.getPath().startsWith("entities/")) {
            ResourceLocation eid = new ResourceLocation(table.getNamespace(), table.getPath().substring("entities/".length()));
            net.minecraft.world.entity.EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(eid);
            try {
                victim = type == null ? null : type.create(level);
            } catch (Throwable t) {
                victim = null;
            }
            if (victim == null) return out;
            killer = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        }
        for (int i = 0; i < n; i++) {
            LootParams params = victim != null
                    ? new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, victim)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(killer))
                    .withOptionalParameter(LootContextParams.KILLER_ENTITY, killer)
                    .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, killer)
                    .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer).create(LootContextParamSets.ENTITY)
                    : new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
            List<ItemStack> got = new ArrayList<>();
            try {
                if (raw) {
                    LootContext ctx = new LootContext.Builder(params).create(null);
                    lt.getRandomItemsRaw(ctx, got::add);
                } else {
                    got.addAll(lt.getRandomItems(params));
                }
            } catch (Throwable t) {
                break;
            }
            Map<String, Integer> once = new LinkedHashMap<>();
            for (ItemStack s : got) {
                if (!s.isEmpty() && (keep == null || keep.test(s))) once.merge(idOf(s), s.getCount(), Integer::sum);
            }
            for (Map.Entry<String, Integer> e : once.entrySet()) {
                Stat st = out.computeIfAbsent(e.getKey(), k -> new Stat());
                st.hits++;
                st.total += e.getValue();
                st.min = Math.min(st.min, e.getValue());
                st.max = Math.max(st.max, e.getValue());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ 3.92.1 (D-1): 상자 · 몹 드랍으로 실제로 나오는 아이템 목록

    private static String nameOf(String itemId) {
        try {
            net.minecraft.world.item.Item it = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(itemId));
            return it == null ? "" : new ItemStack(it).getHoverName().getString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static void section(List<String> out, String title, Map<String, java.util.Set<String>> items, String unit) {
        Map<String, List<String>> byMod = new java.util.TreeMap<>();
        for (String id : items.keySet()) byMod.computeIfAbsent(id.contains(":") ? id.substring(0, id.indexOf(':')) : "?", k -> new ArrayList<>()).add(id);
        out.add("");
        out.add("## " + title + " — 아이템 " + items.size() + "종");
        List<String> mods = new ArrayList<>(byMod.keySet());
        mods.sort((x, y) -> x.equals("minecraft") ? -1 : y.equals("minecraft") ? 1 : x.compareTo(y));
        for (String mod : mods) {
            List<String> ids = byMod.get(mod);
            ids.sort(String::compareTo);
            out.add("");
            out.add("### " + mod + " (" + ids.size() + "종)");
            for (String id : ids) {
                java.util.Set<String> from = items.get(id);
                out.add(id + " — " + nameOf(id) + " — " + unit + " " + from.size() + "개 (예: " + from.iterator().next() + ")");
            }
        }
    }

    /**
     * 3.92.1 (D-1, 사용자 12-01 06:48 "상자와 몹 드랍으로 나오는 아이템의 항목들을 알려주는 것"): 규칙을 모두 적용한 뒤 실제로 나오는 아이템을
     * 표마다 n번 열어 보아 모은다 → config/rtshop/export/loot_items.txt. 야생 상자 / 보통 몹 / 보스로 나눈다. 드문 것은 빠질 수 있다.
     * {상자 아이템 수, 몹 아이템 수, 보스 아이템 수}.
     */
    public static int[] exportItems(ServerLevel level, int n) throws java.io.IOException {
        MinecraftServer server = level.getServer();
        Map<String, java.util.Set<String>> chest = new java.util.TreeMap<>(), mob = new java.util.TreeMap<>(), boss = new java.util.TreeMap<>();
        int chestTables = 0, mobTables = 0, bossTables = 0;
        List<ResourceLocation> ids = new ArrayList<>(server.getLootData().getKeys(LootDataType.TABLE));
        ids.sort(java.util.Comparator.comparing(ResourceLocation::toString));
        for (ResourceLocation id : ids) {
            try {
                if (id.getPath().startsWith("entities/")) {
                    ResourceLocation eid = new ResourceLocation(id.getNamespace(), id.getPath().substring("entities/".length()));
                    net.minecraft.world.entity.EntityType<?> type = ForgeRegistries.ENTITY_TYPES.containsKey(eid) ? ForgeRegistries.ENTITY_TYPES.getValue(eid) : null;
                    if (type == null) continue;
                    net.minecraft.world.entity.Entity probe = type.create(level);
                    if (!(probe instanceof net.minecraft.world.entity.LivingEntity)) continue;
                    boolean isBoss = MobRules.boss(probe);
                    probe.discard();
                    // 몹이 죽을 때 한 번 더 거르는 규칙(MobRules.dropsCleanup)까지: 보스가 아니면 dropAllowed, 모두에게 extreme · lootListed
                    Map<String, Stat> got = sample(level, id, n, false, st -> !ItemPolicy.extreme(st) && !ItemPolicy.lootListed(st) && (isBoss ? !MobRules.bossBook(st) : MobRules.dropAllowed(st)));
                    if (isBoss) bossTables++;
                    else mobTables++;
                    for (String item : got.keySet()) (isBoss ? boss : mob).computeIfAbsent(item, k -> new java.util.TreeSet<>()).add(eid.toString());
                } else if (wildPath(id)) {
                    Map<String, Stat> got = sample(level, id, n, false);
                    if (got.isEmpty()) continue;
                    chestTables++;
                    for (String item : got.keySet()) chest.computeIfAbsent(item, k -> new java.util.TreeSet<>()).add(id.toString());
                }
            } catch (Throwable ignored) {
            }
        }
        // 3.94.1 (FL-1): 낚시 · 물물교환 · 선물 · 고고학 — 규칙을 켠 채와 끈 채로 열어 보아, 나오는 것과 이 규칙이 뺀 것을 함께 적는다
        Map<String, java.util.Set<String>> gather = new java.util.TreeMap<>(), gone = new java.util.TreeMap<>();
        int gatherTables = 0;
        List<Set<String>> sc = starcatcherTreasure(server);
        Set<String> fishTables = new java.util.TreeSet<>(sc.get(0));
        for (ResourceLocation id : ids) if (gatherPath(id)) fishTables.add(id.toString());
        for (String t : fishTables) {
            ResourceLocation id = ResourceLocation.tryParse(t);
            if (id == null || !server.getLootData().getKeys(LootDataType.TABLE).contains(id)) continue;
            boolean fishing = id.getPath().contains("fishing") || sc.get(0).contains(t);
            try {
                Map<String, Stat> got = sampleGather(level, id, n * 2, fishing);
                Map<String, Stat> raw;
                gatherOff = true;
                try {
                    raw = sampleGather(level, id, n * 2, fishing);
                } finally {
                    gatherOff = false;
                }
                if (got.isEmpty() && raw.isEmpty()) continue;
                gatherTables++;
                for (String item : got.keySet()) gather.computeIfAbsent(item, k -> new java.util.TreeSet<>()).add(t);
                for (String item : raw.keySet()) {
                    ResourceLocation iid = ResourceLocation.tryParse(item);
                    Item it = iid == null ? null : ForgeRegistries.ITEMS.getValue(iid);
                    if (it != null && ItemPolicy.gatherBanned(new ItemStack(it), fishing)) gone.computeIfAbsent(item, k -> new java.util.TreeSet<>()).add(t);
                }
            } catch (Throwable ignored) {
            } finally {
                gatherOff = false;
            }
        }
        List<String> out = new ArrayList<>();
        out.add("# 상자와 몹 드랍으로 나오는 아이템 (RT Shop 의 규칙을 모두 적용한 뒤)");
        out.add("# 전리품 표마다 " + n + "번씩 열어 본 결과입니다 — 아주 드물게 나오는 것은 빠졌을 수 있습니다.");
        out.add("# 줄의 모양: 아이템 ID — 이름(영어) — 나오는 곳의 수 (예: 그 가운데 하나)");
        out.add("# 여기 없는 길: 블록을 캐서 나오는 것 · 퀘스트/뽑기/상점 · 나선 비경의 층 상자 · Starcatcher 가 낚시 놀이로 바로 주는 물고기. 주문 쓰는 몹은 낮은 확률로 낮은 등급 주문서를 따로 떨어뜨립니다.");
        section(out, "1. 야생 상자 (건축물의 보관함 — 전리품 표 " + chestTables + "개)", chest, "상자 표");
        section(out, "2. 보통 몹의 드랍 (몹 " + mobTables + "종)", mob, "몹");
        section(out, "3. 보스의 드랍 (보스 " + bossTables + "종 — 보스는 제 아이템을 그대로 떨어뜨립니다. 인챈트 북 · 스킬북은 3.93 부터 빠집니다)", boss, "보스");
        section(out, "4. 낚시 · 물물교환 · 선물 · 고고학 (채집 표 " + gatherTables + "개 — 3.94.1 부터 인챈트 북 · 스킬북 · 모드 장비가 빠지고, 낚시에서는 낚시와 관계없는 모드 아이템도 빠집니다)", gather, "표");
        section(out, "5. 4번의 표에서 3.94.1 의 규칙이 뺀 것 (item_policy.json 의 gatherBan · gatherNoModGear · fishingOnlyRelated)", gone, "표");
        out.add("");
        out.add("## Starcatcher 의 낚시 보물");
        out.add("보물을 뽑는 전리품 표: " + (sc.get(0).isEmpty() ? "(데이터를 찾지 못함)" : String.join(", ", sc.get(0))));
        out.add("표 없이 바로 주는 아이템 (전리품 규칙이 닿지 않음): " + (sc.get(1).isEmpty() ? "없음" : String.join(", ", sc.get(1))));
        java.nio.file.Path file = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export").resolve("loot_items.txt");
        java.nio.file.Files.createDirectories(file.getParent());
        java.nio.file.Files.write(file, out, java.nio.charset.StandardCharsets.UTF_8);
        return new int[]{chest.size(), mob.size(), boss.size(), gather.size(), gone.size()};
    }
}
