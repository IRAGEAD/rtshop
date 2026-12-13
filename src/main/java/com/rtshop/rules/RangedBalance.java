package com.rtshop.rules;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 3.94.15 (BW-1, 사용자 12-05 03:42 "활들의 밸런스들을 맞춰줘" → 고른 것 「같은 단계끼리 맞춤」): 활 · 쇠뇌의 한 발 피해를 단계마다 같은 성능으로.
 * 성능 = 한 발 피해 ÷ √당기는 초 — 기본 8 · 다음 9 · 네더라이트 10 · 루비 11 · Arsenal 12, 한 발 피해 = 성능 × √당기는 초 (당기는 시간 · 화살 속도는 그대로).
 * 활 무기 API(ranged_weapon_api)의 「원거리 피해」(ranged_weapon:damage) 능력치를 아이템의 능력치 단계에서 바꾼다 — 설명(툴팁)과 실제로 맞힐 때가 같이 바뀐다.
 * config/rtshop/ranged.json 의 damage 에 "아이템": 피해 로 고친다 (지운 활은 모드의 원래 값). 바닐라 활 6 · Air Malachite 활은 그대로.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class RangedBalance {
    private RangedBalance() {
    }

    public static final ResourceLocation DAMAGE = new ResourceLocation("ranged_weapon", "damage");

    /** 고른 값 (12-05 08:4x 「같은 단계끼리 맞춤」). */
    public static final Map<String, Double> DEFAULTS;

    static {
        Map<String, Double> d = new LinkedHashMap<>();
        // 기본 (성능 8)
        d.put("archers:composite_longbow", 9.8);
        d.put("archers:mechanic_shortbow", 7.2);
        d.put("minecraft:crossbow", 8.9);
        d.put("irons_spellbooks:autoloader_crossbow", 8.9);
        d.put("archers:rapid_crossbow", 8.0);
        // 다음 (9)
        d.put("archers:royal_longbow", 11.0);
        d.put("archers:heavy_crossbow", 11.9);
        // 네더라이트 (10)
        d.put("archers:netherite_shortbow", 8.9);
        d.put("archers:netherite_longbow", 12.2);
        d.put("archers:netherite_rapid_crossbow", 10.0);
        d.put("archers:netherite_heavy_crossbow", 13.2);
        // 루비 (11)
        d.put("archers:ruby_rapid_crossbow", 11.0);
        d.put("archers:ruby_heavy_crossbow", 14.6);
        // Arsenal (12)
        for (String v : new String[]{"1", "2", "sw"}) {
            d.put("arsenal:unique_longbow_" + v, 14.7);
            d.put("arsenal:unique_heavy_crossbow_" + v, 15.9);
        }
        DEFAULTS = java.util.Collections.unmodifiableMap(d);
    }

    /**
     * 4.10.3 (사용자 12-14 07:38 「수리 재료는 네 추천대로」): Iron's Spells 의 마법사 갑옷 · 무기는 신비한 천 · 신비한 주괴로 고쳐지는데, 둘 다 신비한 정수 8개가 들고
     * 정수는 이 모드팩에서 보스 3종의 드랍뿐이라 상점에서 파는 39종을 사실상 못 고쳤다 → 장비 상인이 파는 재료로도 (완전 수리 4개 ≈ 상점가의 7 ~ 18%).
     * 마법사 (견습) 한 벌 10,450 ~ 13,550 G → 금 주괴 (300 G) · 다른 마법사 갑옷 21,700 ~ 30,100 G 와 마법사 사냥꾼 60,000 G → 다이아몬드 (1,000 G) ·
     * 비참함 120,000 G → 네더라이트 파편 (3,000 G). 원래 재료로 고치는 길은 그대로.
     */
    public static final Map<String, String> REPAIR_4103;
    /** ranged.json 의 repair 판: 2 = 4.10.3 의 줄을 한 번 더함 (그 판 아래의 파일에만, 운영자가 적은 줄은 그대로). */
    public static final int REPAIR_VERSION = 2;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        String[] sets = {"archevoker", "cryomancer", "cultist", "electromancer", "plagued", "priest", "pyromancer", "shadowwalker"};
        for (String set : sets) {
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) m.put("irons_spellbooks:" + set + "_" + part, "minecraft:diamond");
        }
        for (String part : new String[]{"hat", "helmet", "chestplate", "leggings", "boots"}) m.put("irons_spellbooks:wizard_" + part, "minecraft:gold_ingot");
        m.put("irons_spellbooks:magehunter", "minecraft:diamond");
        m.put("irons_spellbooks:misery", "minecraft:netherite_scrap");
        REPAIR_4103 = java.util.Collections.unmodifiableMap(m);
    }

    /**
     * 3.94.25 (RP-2, 사용자 12-07 14:29 "루비 쇠뇌 2종의 수리 재료를 다른 재료로 바꿔줘."): 모루에서 고칠 때 받는 다른 재료.
     * Archers 의 루비 쇠뇌는 betternether:nether_ruby 로만 고쳐지는데 Better Nether 의 물건은 이 모드팩에서 얻을 길이 없다 → 캐서 얻는 Mining Master 의 화염 루비로.
     */
    public static final Map<String, String> REPAIR_DEFAULTS;

    static {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("archers:ruby_rapid_crossbow", "miningmaster:fire_ruby");
        r.put("archers:ruby_heavy_crossbow", "miningmaster:fire_ruby");
        r.putAll(REPAIR_4103);
        REPAIR_DEFAULTS = java.util.Collections.unmodifiableMap(r);
    }

    /** 옛 판의 repair 목록에 4.10.3 의 줄을 더한다 (이미 있는 줄은 그대로). 더한 줄 수. */
    public static int upgradeRepair(Map<String, String> repair, int fromVersion) {
        int n = 0;
        if (fromVersion < 2) {
            for (Map.Entry<String, String> e : REPAIR_4103.entrySet()) if (repair.putIfAbsent(e.getKey(), e.getValue()) == null) n++;
        }
        return n;
    }

    public static final class Config {
        public boolean enabled = true;
        public final Map<String, Double> damage = new LinkedHashMap<>(DEFAULTS);
        /** 3.94.25 (RP-2): "아이템 ID": "모루 수리 재료 ID" (RepairRules). */
        public final Map<String, String> repair = new LinkedHashMap<>(REPAIR_DEFAULTS);

        JsonObject toJson() {
            JsonObject o = new JsonObject();
            JsonArray help = new JsonArray();
            help.add("3.94.15 (BW-1): 활 · 쇠뇌의 한 발 피해 (활 무기 API 의 '원거리 피해'). 설명과 실제로 맞힐 때가 같이 바뀝니다.");
            help.add("같은 단계끼리 맞춤: 성능 = 한 발 피해 ÷ √당기는 초 — 기본 8 · 다음 9 · 네더라이트 10 · 루비 11 · Arsenal 12. 당기는 시간 · 화살 속도는 그대로");
            help.add("damage: \"아이템 ID\": 피해. 지운 활은 모드의 원래 값. enabled: false = 모두 원래 값. 고친 뒤 /rtshop reload (상점 값도 이 피해로 다시 셉니다)");
            help.add("repair (3.94.25 · 4.10.3 에 Iron's Spells 마법사 장비 39종을 더함): \"아이템 ID\": \"재료 ID\" — 모루에서 그 재료로도 고칩니다 (재료 하나에 내구도 1/4, 바닐라와 같은 셈). 루비 쇠뇌는 원래 재료(네더 루비)를 얻을 길이 없어 화염 루비로. enabled 와 상관없이 적용");
            o.add("_help", help);
            o.addProperty("enabled", enabled);
            JsonObject d = new JsonObject();
            damage.forEach(d::addProperty);
            o.add("damage", d);
            JsonObject r = new JsonObject();
            repair.forEach(r::addProperty);
            o.add("repair", r);
            o.addProperty("repairVersion", REPAIR_VERSION);
            return o;
        }
    }

    private static Config config;
    /** 아이템 → 피해 (이 모드팩에 있는 것만). 설정을 읽을 때마다 다시 만든다. */
    private static volatile Map<Item, Double> byItem;
    private static volatile Attribute attr;
    public static volatile int replaced;

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("ranged.json");
    }

    public static synchronized Config get() {
        if (config == null) config = load();
        return config;
    }

    public static synchronized void reload() {
        config = load();
        byItem = null;
    }

    public static synchronized void setForTest(Config c) {
        config = c;
        byItem = null;
    }

    private static Config load() {
        Config c = new Config();
        Path p = path();
        try {
            if (Files.exists(p)) {
                JsonObject o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                if (o.has("enabled")) c.enabled = o.get("enabled").getAsBoolean();
                if (o.has("damage") && o.get("damage").isJsonObject()) {
                    c.damage.clear();
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("damage").entrySet()) {
                        try {
                            double v = e.getValue().getAsDouble();
                            if (v > 0 && v <= 1000) c.damage.put(e.getKey().trim(), v);
                        } catch (Exception ignored) {
                        }
                    }
                }
                if (o.has("repair") && o.get("repair").isJsonObject()) {
                    c.repair.clear();
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("repair").entrySet()) {
                        try {
                            String v = e.getValue().getAsString().trim();
                            if (!v.isEmpty()) c.repair.put(e.getKey().trim(), v);
                        } catch (Exception ignored) {
                        }
                    }
                    // 4.10.3: 옛 판의 파일에 Iron's Spells 마법사 장비 39종의 수리 재료를 한 번 더한다
                    int ver = o.has("repairVersion") ? o.get("repairVersion").getAsInt() : 1;
                    if (ver < REPAIR_VERSION) {
                        int added = upgradeRepair(c.repair, ver);
                        Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                        RtShop.LOGGER.info("[rtshop] ranged.json: 4.10.3 의 수리 재료 {}줄을 더했습니다 (Iron's Spells 마법사 장비)", added);
                    }
                } else {
                    // 3.94.25 (RP-2): 옛 파일에는 repair 칸이 없다 — 기본값을 적어 둔다 (다른 칸은 읽은 그대로)
                    Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
                }
            } else {
                Files.createDirectories(p.getParent());
                Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(c.toJson()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            RtShop.LOGGER.error("[rtshop] ranged.json 을 읽지 못했습니다 (기본값 사용): {}", e.getMessage());
        }
        return c;
    }

    /** 활 무기 API 의 원거리 피해 능력치 (없으면 null — 찾은 것만 기억한다: 능력치가 등록되기 전에 불려도 나중에 다시 찾게). */
    static Attribute attribute() {
        Attribute a = attr;
        if (a != null) return a;
        try {
            a = ForgeRegistries.ATTRIBUTES.getValue(DAMAGE);
        } catch (Throwable ignored) {
            a = null;
        }
        if (a != null) attr = a;
        return a;
    }

    static Map<Item, Double> byItem() {
        Map<Item, Double> m = byItem;
        if (m != null) return m;
        Config c = get();
        Map<Item, Double> out = new IdentityHashMap<>();
        if (c.enabled) {
            for (Map.Entry<String, Double> e : c.damage.entrySet()) {
                try {
                    ResourceLocation id = new ResourceLocation(e.getKey());
                    if (!ForgeRegistries.ITEMS.containsKey(id)) continue;
                    Item it = ForgeRegistries.ITEMS.getValue(id);
                    if (it != null) out.put(it, e.getValue());
                } catch (Exception ignored) {
                }
            }
        }
        byItem = out;
        return out;
    }

    /** 이 활의 고른 한 발 피해 (없으면 -1). */
    public static double target(Item item) {
        Double v = byItem().get(item);
        return v == null ? -1 : v;
    }

    /**
     * 활 무기 API · Archers 가 단 「원거리 피해」 덧셈 능력치를 고른 값으로 바꾼다 (같은 UUID · 이름이라 손에 바꿔 쥘 때 그대로 빠진다).
     * 다른 모드 · 강화가 더한 것은 그대로 둔다. 가장 나중에 (LOWEST) — 모드가 이 이벤트로 단 능력치까지 본 뒤에.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onModifiers(ItemAttributeModifierEvent event) {
        try {
            onModifiers$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("RangedBalance.onModifiers", rtshop$t);
        }
    }

    private static void onModifiers$safe(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        if (s.isEmpty()) return;
        Map<Item, Double> m = byItem();
        if (m.isEmpty()) return;
        Double want = m.get(s.getItem());
        if (want == null) return;
        Attribute a = attribute();
        if (a == null) return;
        AttributeModifier base = null;
        for (AttributeModifier mod : event.getModifiers().get(a)) {
            if ("rtshop_item_stats".equals(mod.getName())) return;   // 장비 능력치 편집기(/rtshop itemstats)에서 정한 값이 먼저
            if (mod.getOperation() != AttributeModifier.Operation.ADDITION) continue;
            if (base == null || mod.getAmount() > base.getAmount()) base = mod;
        }
        if (base == null || Math.abs(base.getAmount() - want) < 1e-9) return;
        event.removeModifier(a, base);
        event.addModifier(a, new AttributeModifier(base.getId(), base.getName(), want, AttributeModifier.Operation.ADDITION));
        replaced++;
    }

    /** 점검용: 설정에 적힌 활 가운데 이 모드팩에 있는 것. */
    public static List<String> presentForTest() {
        List<String> out = new ArrayList<>();
        for (Item it : byItem().keySet()) out.add(String.valueOf(ForgeRegistries.ITEMS.getKey(it)));
        return out;
    }
}
