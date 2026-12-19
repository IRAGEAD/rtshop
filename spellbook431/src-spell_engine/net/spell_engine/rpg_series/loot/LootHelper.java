/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.core.registries.Registries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Items
 *  net.minecraft.world.level.ItemLike
 *  net.minecraft.world.level.storage.loot.LootPool
 *  net.minecraft.world.level.storage.loot.LootPool$Builder
 *  net.minecraft.world.level.storage.loot.entries.CompositeEntryBase
 *  net.minecraft.world.level.storage.loot.entries.LootItem
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer$Builder
 *  net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer
 *  net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer$Builder
 *  net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction
 *  net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction
 *  net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction$Builder
 *  net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction$Builder
 *  net.minecraft.world.level.storage.loot.functions.LootItemFunction
 *  net.minecraft.world.level.storage.loot.functions.LootItemFunction$Builder
 *  net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition
 *  net.minecraft.world.level.storage.loot.providers.number.BinomialDistributionGenerator
 *  net.minecraft.world.level.storage.loot.providers.number.ConstantValue
 *  net.minecraft.world.level.storage.loot.providers.number.NumberProvider
 *  net.minecraft.world.level.storage.loot.providers.number.UniformGenerator
 *  net.tiny_config.ConfigManager
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.loot;

import java.lang.invoke.CallSite;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.CompositeEntryBase;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.providers.number.BinomialDistributionGenerator;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.spell_engine.mixin.loot.CombinedEntryAccessor;
import net.spell_engine.mixin.loot.ConstantLootNumberProviderAccessor;
import net.spell_engine.mixin.loot.EnchantWithLevelsLootFunctionAccessor;
import net.spell_engine.mixin.loot.ItemEntryAccessor;
import net.spell_engine.mixin.loot.LeafEntryAccessor;
import net.spell_engine.mixin.loot.LootPoolAccessor;
import net.spell_engine.mixin.loot.UniformLootNumberProviderAccessor;
import net.spell_engine.rpg_series.loot.AffiliationGroupEntry;
import net.spell_engine.rpg_series.loot.InlinePoolEntry;
import net.spell_engine.rpg_series.loot.LootConfig;
import net.spell_engine.spellbinding.SpellBindRandomlyLootFunction;
import net.tiny_config.ConfigManager;
import org.jetbrains.annotations.Nullable;

public class LootHelper {
    public static ConfigManager<TagCache> TAG_CACHE = new ConfigManager("tag_cache", (Object)new TagCache()).builder().setDirectory("rpg_series").sanitize(true).build();
    private static final String LOOT_TIER_TAG_PREFIX = "rpg_series:loot_tier/";
    @Nullable
    private static Set<String> rpgTierItems = null;
    public static ConfigManager<FallbackReport> FALLBACK_REPORT = new ConfigManager("loot_fallback_report", (Object)new FallbackReport()).builder().setDirectory("rpg_series").sanitize(true).build();
    private static FallbackReport pendingReport = new FallbackReport();
    private static final int FALLBACK_PART_WEIGHT_SCALE = 1000;
    private static final HashMap<String, Pattern> REGEX_CACHE = new HashMap();

    public static void updateTagCache(LootConfig lootConfig) {
        HashSet<String> updatedTags = new HashSet<String>();
        ArrayList<String> tagsToCache = new ArrayList<String>();
        ArrayList<List<LootConfig.Pool.Entry>> entryLists = new ArrayList<List<LootConfig.Pool.Entry>>();
        lootConfig.injectors.values().forEach(pool -> entryLists.add(pool.entries));
        lootConfig.regex_injectors.values().forEach(pool -> entryLists.add(pool.entries));
        if (lootConfig.fallback != null) {
            for (LootConfig.Fallback.Entry entry : lootConfig.fallback.entries) {
                entryLists.add(entry.items);
                tagsToCache.add(entry.reference);
            }
        }
        for (List list : entryLists) {
            for (LootConfig.Pool.Entry itemInjectorEntry : list) {
                if (itemInjectorEntry.id != null) {
                    tagsToCache.add(itemInjectorEntry.id);
                }
                if (itemInjectorEntry.filters == null) continue;
                tagsToCache.addAll(itemInjectorEntry.filters);
            }
        }
        for (String string : tagsToCache) {
            String tagString;
            String pattern = string.startsWith("!") ? string.substring(1) : string;
            if (!pattern.startsWith("#") || updatedTags.contains(tagString = pattern.substring(1))) continue;
            ResourceLocation tagId = new ResourceLocation(tagString);
            TagKey tag = TagKey.m_203882_((ResourceKey)Registries.f_256913_, (ResourceLocation)tagId);
            ArrayList itemList = new ArrayList();
            BuiltInRegistries.f_257033_.m_206058_(tag).forEach(itemEntry -> {
                ResourceLocation itemId = ((ResourceKey)itemEntry.m_203543_().get()).m_135782_();
                itemList.add(itemId.toString());
            });
            ((TagCache)LootHelper.TAG_CACHE.value).cache.put(tagString, itemList);
            updatedTags.add(tagString);
        }
        TAG_CACHE.save();
        rpgTierItems = null;
    }

    private static Set<String> rpgTierItems() {
        if (rpgTierItems == null) {
            HashSet<String> items = new HashSet<String>();
            for (Map.Entry<String, List<String>> entry : ((TagCache)LootHelper.TAG_CACHE.value).cache.entrySet()) {
                if (!entry.getKey().startsWith(LOOT_TIER_TAG_PREFIX)) continue;
                items.addAll((Collection<String>)entry.getValue());
            }
            rpgTierItems = items;
        }
        return rpgTierItems;
    }

    public static void saveFallbackReport() {
        LootHelper.FALLBACK_REPORT.value = pendingReport;
        FALLBACK_REPORT.save();
        pendingReport = new FallbackReport();
    }

    public static void configure(ResourceLocation lootTableId, List<LootPool> existingPools, Consumer<LootPool> poolSink, LootConfig config, String configName) {
        boolean isEntityLootTable = lootTableId.m_135815_().startsWith("entities");
        String tableId = lootTableId.toString();
        LootConfig.Pool pool = config.injectors.get(tableId);
        if (pool == null) {
            for (String regex : config.regex_injectors.keySet()) {
                if (!LootHelper.regexMatches(tableId, regex)) continue;
                pool = config.regex_injectors.get(regex);
                break;
            }
        }
        if (pool != null) {
            boolean skipConditions = pool.skip_conditions != null && pool.skip_conditions != false;
            LootPool.Builder lootPool = LootHelper.buildPool(pool.entries, pool.rolls, pool.bonus_rolls, isEntityLootTable && !skipConditions, null, config.behavior);
            if (lootPool != null) {
                poolSink.accept(lootPool.m_79082_());
            }
            return;
        }
        LootHelper.configureFallback(tableId, existingPools, poolSink, config, configName, isEntityLootTable);
    }

    @Deprecated
    public static void configure(ResourceLocation lootTableId, Supplier<List<LootPool>> existingPools, Consumer<LootPool> poolSink, LootConfig config, String configName) {
        LootHelper.configure(lootTableId, existingPools.get(), poolSink, config, configName);
    }

    private static void configureFallback(String tableId, List<LootPool> existingPools, Consumer<LootPool> poolSink, LootConfig config, String configName, boolean isEntityLootTable) {
        LootConfig.Fallback fallback = config.fallback;
        if (fallback == null || fallback.entries.isEmpty() || fallback.rolls_multiplier <= 0.0f) {
            return;
        }
        for (String string : fallback.blacklist) {
            if (!LootHelper.matchesId(tableId, string)) continue;
            return;
        }
        ArrayList<LootConfig.Fallback.Entry> applicable = new ArrayList<LootConfig.Fallback.Entry>();
        for (LootConfig.Fallback.Entry entry : fallback.entries) {
            Object tables;
            if (entry.reference.isEmpty() || !LootHelper.matchesId(tableId, (String)(tables = entry.tables != null ? entry.tables : fallback.tables))) continue;
            applicable.add(entry);
        }
        if (applicable.isEmpty()) {
            return;
        }
        List<PoolContents> list = LootHelper.inspect(existingPools);
        if (list.isEmpty()) {
            return;
        }
        if (fallback.skip_tables_with_rpg_loot) {
            Set<String> rpgItems = LootHelper.rpgTierItems();
            for (PoolContents poolContents : list) {
                for (String itemId : poolContents.items.keySet()) {
                    if (!rpgItems.contains(itemId)) continue;
                    LootHelper.pendingReport.skipped.put(tableId, "already drops RPG Series loot: " + itemId);
                    return;
                }
            }
        }
        ArrayList<FallbackPart> parts = new ArrayList<FallbackPart>();
        LinkedHashMap<CallSite, String> reportLines = new LinkedHashMap<CallSite, String>();
        for (LootConfig.Fallback.Entry entry : applicable) {
            Object enchantInfo;
            EnchantMix mix;
            LootPool.Builder partPool;
            String reference = entry.reference;
            float share = 0.0f;
            String matchedItem = null;
            int plainWeight = 0;
            int enchantedWeight = 0;
            Float minLevel = null;
            Float maxLevel = null;
            for (PoolContents pool : list) {
                int matchedWeight = 0;
                for (Map.Entry<String, ItemOccurrence> item : pool.items.entrySet()) {
                    if (!LootHelper.matchesItem(item.getKey(), reference)) continue;
                    ItemOccurrence occurrence = item.getValue();
                    matchedWeight += occurrence.weight();
                    plainWeight += occurrence.plainWeight;
                    enchantedWeight += occurrence.enchantedWeight;
                    if (occurrence.minLevel != null) {
                        minLevel = Float.valueOf(minLevel == null ? occurrence.minLevel.floatValue() : Math.min(minLevel.floatValue(), occurrence.minLevel.floatValue()));
                        maxLevel = Float.valueOf(maxLevel == null ? occurrence.maxLevel.floatValue() : Math.max(maxLevel.floatValue(), occurrence.maxLevel.floatValue()));
                    }
                    if (matchedItem != null) continue;
                    matchedItem = item.getKey();
                }
                if (matchedWeight <= 0 || pool.totalWeight <= 0) continue;
                share = Math.max(share, (float)matchedWeight / (float)pool.totalWeight);
            }
            if (share <= 0.0f) continue;
            float scale = share * fallback.rolls_multiplier;
            float rolls = entry.rolls * scale;
            float bonusRolls = entry.bonus_rolls * scale;
            if (rolls <= 0.0f || (partPool = LootHelper.buildPool(entry.items, 1.0f, 0.0f, false, mix = new EnchantMix(plainWeight, enchantedWeight, minLevel, maxLevel), config.behavior)) == null) continue;
            parts.add(new FallbackPart(partPool, rolls, bonusRolls));
            Object object = enchantedWeight == 0 ? "plain" : (enchantInfo = plainWeight == 0 ? "enchanted" : String.format(Locale.ROOT, "%.0f%% enchanted", Float.valueOf(100.0f * (float)enchantedWeight / (float)(plainWeight + enchantedWeight))));
            if (enchantedWeight > 0 && minLevel != null) {
                enchantInfo = (String)enchantInfo + String.format(Locale.ROOT, " (levels %.0f-%.0f)", minLevel, maxLevel);
            }
            reportLines.put((CallSite)((Object)(configName + "/" + (String)reference + " -> " + LootHelper.describe(entry.items))), String.format(Locale.ROOT, "matched %s, share %.2f, rolls %.2f, %s", matchedItem, Float.valueOf(share), Float.valueOf(rolls), enchantInfo));
        }
        if (parts.isEmpty()) {
            return;
        }
        float f = 0.0f;
        float totalBonusRolls = 0.0f;
        for (FallbackPart part : parts) {
            f += part.rolls();
            totalBonusRolls += part.bonusRolls();
        }
        float rolls = fallback.max_rolls > 0.0f ? Math.min(f, fallback.max_rolls) : f;
        float bonusRolls = totalBonusRolls * (rolls / f);
        LootPool.Builder lootPoolBuilder = LootPool.m_79043_();
        if (isEntityLootTable) {
            lootPoolBuilder.m_79080_(LootItemKilledByPlayerCondition.m_81901_());
        }
        LootHelper.applyRolls(lootPoolBuilder, rolls, bonusRolls);
        for (FallbackPart part : parts) {
            int weight = Math.max(1, Math.round(1000.0f * part.rolls() / f));
            lootPoolBuilder.m_79076_((LootPoolEntryContainer.Builder)InlinePoolEntry.builder(part.pool().m_79082_()).m_79707_(weight));
        }
        poolSink.accept(lootPoolBuilder.m_79082_());
        LinkedHashMap tableReport = LootHelper.pendingReport.injected.computeIfAbsent(tableId, k -> new LinkedHashMap());
        tableReport.putAll(reportLines);
        tableReport.put(configName + " (total)", String.format(Locale.ROOT, "rolls %.2f, injected %.2f", Float.valueOf(f), Float.valueOf(rolls)));
    }

    private static String describe(List<LootConfig.Pool.Entry> entries) {
        ArrayList<String> ids = new ArrayList<String>();
        for (LootConfig.Pool.Entry entry : entries) {
            if (entry.id == null) continue;
            ids.add(entry.id);
        }
        return String.join((CharSequence)", ", ids);
    }

    private static List<PoolContents> inspect(List<LootPool> pools) {
        ArrayList<PoolContents> result = new ArrayList<PoolContents>(pools.size());
        for (LootPool pool : pools) {
            LinkedHashMap<String, ItemOccurrence> items = new LinkedHashMap<String, ItemOccurrence>();
            int[] total = new int[]{0};
            for (LootPoolEntryContainer entry : ((LootPoolAccessor)pool).spellEngine_getEntries()) {
                LootHelper.collect(entry, items, total);
            }
            if (items.isEmpty()) continue;
            result.add(new PoolContents(items, total[0]));
        }
        return result;
    }

    private static void collect(LootPoolEntryContainer entry, LinkedHashMap<String, ItemOccurrence> items, int[] total) {
        if (entry instanceof CompositeEntryBase) {
            for (LootPoolEntryContainer child : ((CombinedEntryAccessor)entry).spellEngine_getChildren()) {
                LootHelper.collect(child, items, total);
            }
            return;
        }
        if (entry instanceof AffiliationGroupEntry) {
            AffiliationGroupEntry group = (AffiliationGroupEntry)entry;
            for (LootPoolEntryContainer child : group.children()) {
                LootHelper.collect(child, items, total);
            }
            return;
        }
        if (!(entry instanceof LootPoolSingletonContainer)) {
            return;
        }
        LeafEntryAccessor leaf = (LeafEntryAccessor)entry;
        int weight = leaf.spellEngine_getWeight();
        total[0] = total[0] + weight;
        if (entry instanceof LootItem) {
            Item item = ((ItemEntryAccessor)entry).spellEngine_getItem();
            String itemId = BuiltInRegistries.f_257033_.m_7981_((Object)item).toString();
            ItemOccurrence occurrence = items.computeIfAbsent(itemId, k -> new ItemOccurrence());
            boolean enchanted = false;
            for (LootItemFunction function : leaf.spellEngine_getFunctions()) {
                if (function instanceof EnchantWithLevelsFunction) {
                    UniformGenerator uniform;
                    NumberProvider numberProvider;
                    enchanted = true;
                    NumberProvider levels = ((EnchantWithLevelsLootFunctionAccessor)function).spellEngine_getLevels();
                    Float min = null;
                    Float max = null;
                    if (levels instanceof ConstantValue) {
                        ConstantValue constant = (ConstantValue)levels;
                        float value = ((ConstantLootNumberProviderAccessor)constant).spellEngine_getValue();
                        min = Float.valueOf(value);
                        max = Float.valueOf(value);
                    } else if (levels instanceof UniformGenerator && (numberProvider = ((UniformLootNumberProviderAccessor)(uniform = (UniformGenerator)levels)).spellEngine_getMin()) instanceof ConstantValue) {
                        ConstantValue lo = (ConstantValue)numberProvider;
                        numberProvider = ((UniformLootNumberProviderAccessor)uniform).spellEngine_getMax();
                        if (numberProvider instanceof ConstantValue) {
                            ConstantValue hi = (ConstantValue)numberProvider;
                            min = Float.valueOf(((ConstantLootNumberProviderAccessor)lo).spellEngine_getValue());
                            max = Float.valueOf(((ConstantLootNumberProviderAccessor)hi).spellEngine_getValue());
                        }
                    }
                    if (min == null) continue;
                    occurrence.minLevel = Float.valueOf(occurrence.minLevel == null ? min.floatValue() : Math.min(occurrence.minLevel.floatValue(), min.floatValue()));
                    occurrence.maxLevel = Float.valueOf(occurrence.maxLevel == null ? max.floatValue() : Math.max(occurrence.maxLevel.floatValue(), max.floatValue()));
                    continue;
                }
                if (!(function instanceof EnchantRandomlyFunction)) continue;
                enchanted = true;
            }
            if (enchanted) {
                occurrence.enchantedWeight += weight;
            } else {
                occurrence.plainWeight += weight;
            }
        }
    }

    @Nullable
    private static LootPool.Builder buildPool(List<LootConfig.Pool.Entry> entries, float rolls, float bonusRolls, boolean killedByPlayerOnly, @Nullable EnchantMix mix, @Nullable LootConfig.Behavior behavior) {
        LootPool.Builder lootPoolBuilder = LootPool.m_79043_();
        boolean classAffiliation = behavior != null && behavior.classAffiliationActive();
        int[] entryCount = new int[]{0};
        if (killedByPlayerOnly) {
            lootPoolBuilder.m_79080_(LootItemKilledByPlayerCondition.m_81901_());
        }
        LootHelper.applyRolls(lootPoolBuilder, rolls, bonusRolls);
        for (LootConfig.Pool.Entry entry : entries) {
            List<Object> filters;
            String entryId = entry.id;
            int weight = entry.weight;
            LootConfig.Pool.Entry.Enchant enchant = entry.enchant;
            LootConfig.Pool.Entry.SpellBind spellBind = entry.spell_bind;
            if (entryId == null || entryId.isEmpty()) continue;
            List<String> itemList = entryId.startsWith("#") ? ((TagCache)LootHelper.TAG_CACHE.value).cache.get(entryId.substring(1)) : List.of(entryId);
            List<Object> list = filters = entry.filters != null ? entry.filters : List.of();
            if (itemList == null) {
                System.err.println("RPG Series loot config: failed to resolve itemList for: " + entryId + " (Probably just needs a game restart)");
                continue;
            }
            AffiliationGroupEntry.Builder group = classAffiliation ? AffiliationGroupEntry.builder(behavior.class_affiliation_extra_weight, behavior.class_affiliation_weight_operation, behavior.class_affiliation_include_team) : null;
            Consumer<LootPoolEntryContainer.Builder> entrySink = lootEntry -> {
                if (group != null) {
                    group.with((LootPoolEntryContainer.Builder<?>)lootEntry);
                } else {
                    lootPoolBuilder.m_79076_(lootEntry);
                }
                entryCount[0] = entryCount[0] + 1;
            };
            for (String itemId : itemList) {
                Item item = (Item)BuiltInRegistries.f_257033_.m_7745_(new ResourceLocation(itemId));
                if (item == null || item == Items.f_41852_) continue;
                LootPoolSingletonContainer.Builder lootEntry2 = LootItem.m_79579_((ItemLike)item).m_79707_(weight);
                boolean lenient = entry.filtersLenient();
                boolean filtersMatch = lenient ? filters.isEmpty() : true;
                for (String string : filters) {
                    List<String> tag;
                    if (!string.startsWith("#") || (tag = ((TagCache)LootHelper.TAG_CACHE.value).cache.get(string.substring(1))) == null) continue;
                    boolean contains = tag.contains(itemId);
                    if (lenient) {
                        filtersMatch = filtersMatch || contains;
                        continue;
                    }
                    filtersMatch = filtersMatch && contains;
                }
                if (!filtersMatch) continue;
                if (mix != null && spellBind == null) {
                    if (mix.plainWeight() > 0) {
                        entrySink.accept((LootPoolEntryContainer.Builder)LootItem.m_79579_((ItemLike)item).m_79707_(weight * mix.plainWeight()));
                    }
                    if (mix.enchantedWeight() <= 0) continue;
                    LootConfig.Pool.Entry.Enchant levels = mix.levels(enchant);
                    entrySink.accept((LootPoolEntryContainer.Builder)LootItem.m_79579_((ItemLike)item).m_79707_(weight * mix.enchantedWeight()).m_79078_((LootItemFunction.Builder)EnchantWithLevelsFunction.m_165196_((NumberProvider)LootHelper.numberProvider(levels.min_power, levels.max_power)).m_80499_()));
                    continue;
                }
                if (enchant != null && enchant.isValid()) {
                    EnchantWithLevelsFunction.Builder enchantFunction = EnchantWithLevelsFunction.m_165196_((NumberProvider)LootHelper.numberProvider(enchant.min_power, enchant.max_power)).m_80499_();
                    lootEntry2.m_79078_((LootItemFunction.Builder)enchantFunction);
                }
                if (spellBind != null && spellBind.isValid()) {
                    LootItemConditionalFunction.Builder<?> function = SpellBindRandomlyLootFunction.builder(spellBind.pool, LootHelper.numberProvider(LootHelper.tierBound(spellBind.tier_min), LootHelper.tierBound(spellBind.tier_max)), LootHelper.numberProvider(spellBind.count_min, spellBind.count_max));
                    lootEntry2.m_79078_(function);
                }
                entrySink.accept((LootPoolEntryContainer.Builder)lootEntry2);
            }
            if (group == null || group.isEmpty()) continue;
            lootPoolBuilder.m_79076_((LootPoolEntryContainer.Builder)group);
        }
        return entryCount[0] > 0 ? lootPoolBuilder : null;
    }

    private static void applyRolls(LootPool.Builder lootPoolBuilder, float rolls, float bonusRolls) {
        rolls = rolls > 0.0f ? rolls : 1.0f;
        double attempts = Math.ceil(rolls);
        double chance = (double)rolls / attempts;
        lootPoolBuilder.m_165133_((NumberProvider)BinomialDistributionGenerator.m_165659_((int)((int)attempts), (float)((float)chance)));
        lootPoolBuilder.m_165135_((NumberProvider)ConstantValue.m_165692_((float)bonusRolls));
    }

    private static boolean regexMatches(String subject, String regex) {
        Pattern pattern = REGEX_CACHE.computeIfAbsent(regex, r -> Pattern.compile(r, 2));
        return pattern.matcher(subject).find();
    }

    private static boolean matchesId(String id, @Nullable String pattern) {
        if (pattern == null || pattern.isEmpty() || pattern.equals("*")) {
            return true;
        }
        if (pattern.startsWith("!")) {
            return !LootHelper.matchesId(id, pattern.substring(1));
        }
        if (pattern.startsWith("~")) {
            return LootHelper.regexMatches(id, pattern.substring(1));
        }
        if (pattern.startsWith("#")) {
            return false;
        }
        return id.equals(pattern);
    }

    private static boolean matchesItem(String itemId, @Nullable String pattern) {
        if (pattern == null || pattern.isEmpty() || pattern.equals("*")) {
            return true;
        }
        if (pattern.startsWith("!")) {
            return !LootHelper.matchesItem(itemId, pattern.substring(1));
        }
        if (pattern.startsWith("#")) {
            List<String> items = ((TagCache)LootHelper.TAG_CACHE.value).cache.get(pattern.substring(1));
            return items != null && items.contains(itemId);
        }
        if (pattern.startsWith("~")) {
            return LootHelper.regexMatches(itemId, pattern.substring(1));
        }
        return itemId.equals(pattern);
    }

    private static float tierBound(Integer tier) {
        return tier == null || tier < 0 ? -1.0f : (float)tier.intValue();
    }

    private static NumberProvider numberProvider(float min, float max) {
        if (max <= min) {
            return ConstantValue.m_165692_((float)min);
        }
        return UniformGenerator.m_165780_((float)min, (float)max);
    }

    public static class TagCache {
        public HashMap<String, List<String>> cache = new HashMap();
    }

    public static class FallbackReport {
        public String info = "Generated by the loot fallback injector, edits have no effect. Key: loot table id -> (config/reference -> decision)";
        public LinkedHashMap<String, LinkedHashMap<String, String>> injected = new LinkedHashMap();
        public LinkedHashMap<String, String> skipped = new LinkedHashMap();
    }

    private record EnchantMix(int plainWeight, int enchantedWeight, @Nullable Float minLevel, @Nullable Float maxLevel) {
        LootConfig.Pool.Entry.Enchant levels(@Nullable LootConfig.Pool.Entry.Enchant configured) {
            if (configured != null && configured.isValid()) {
                return configured;
            }
            LootConfig.Pool.Entry.Enchant mirrored = new LootConfig.Pool.Entry.Enchant();
            if (this.minLevel != null && this.maxLevel != null && this.maxLevel.floatValue() > this.minLevel.floatValue() && this.minLevel.floatValue() > 0.0f) {
                mirrored.min_power = this.minLevel.floatValue();
                mirrored.max_power = this.maxLevel.floatValue();
            }
            return mirrored;
        }
    }

    private record PoolContents(LinkedHashMap<String, ItemOccurrence> items, int totalWeight) {
    }

    private static class ItemOccurrence {
        int plainWeight = 0;
        int enchantedWeight = 0;
        @Nullable
        Float minLevel = null;
        @Nullable
        Float maxLevel = null;

        private ItemOccurrence() {
        }

        int weight() {
            return this.plainWeight + this.enchantedWeight;
        }
    }

    private record FallbackPart(LootPool.Builder pool, float rolls, float bonusRolls) {
    }
}

