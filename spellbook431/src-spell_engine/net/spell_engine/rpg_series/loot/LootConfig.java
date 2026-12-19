/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.loot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import net.spell_engine.api.tags.SpellTags;
import net.spell_engine.item.ScrollItem;
import org.jetbrains.annotations.Nullable;

public class LootConfig {
    @Nullable
    public Behavior behavior = null;
    public LinkedHashMap<String, Pool> injectors = new LinkedHashMap();
    public LinkedHashMap<String, Pool> regex_injectors = new LinkedHashMap();
    @Nullable
    public Fallback fallback = null;

    public static LootConfig constrainValues(LootConfig config, LootConfig defaults) {
        if (defaults.behavior == null) {
            config.behavior = null;
        } else if (config.behavior == null) {
            config.behavior = new Behavior();
        }
        if (config.behavior != null) {
            if (config.behavior.class_affiliation_extra_weight < 0.0f) {
                config.behavior.class_affiliation_extra_weight = 0.0f;
            }
            if (config.behavior.class_affiliation_weight_operation == null) {
                config.behavior.class_affiliation_weight_operation = Behavior.WeightOperation.MULTIPLY;
            }
        }
        if (config.injectors == null) {
            config.injectors = new LinkedHashMap();
        }
        if (config.regex_injectors == null) {
            config.regex_injectors = new LinkedHashMap();
        }
        if (config.fallback == null) {
            config.fallback = defaults.fallback != null ? defaults.fallback : new Fallback();
        }
        Fallback fallback = config.fallback;
        if (fallback.rolls_multiplier < 0.0f) {
            fallback.rolls_multiplier = 0.0f;
        }
        if (fallback.max_rolls < 0.0f) {
            fallback.max_rolls = 0.0f;
        }
        if (fallback.tables == null || fallback.tables.isEmpty()) {
            fallback.tables = "~:chests/";
        }
        if (fallback.blacklist == null) {
            fallback.blacklist = new ArrayList<String>();
        }
        if (fallback.entries == null) {
            fallback.entries = new ArrayList<Fallback.Entry>();
        }
        fallback.entries.removeIf(Objects::isNull);
        for (Fallback.Entry entry : fallback.entries) {
            if (entry.reference == null) {
                entry.reference = "";
            }
            if (entry.rolls < 0.0f) {
                entry.rolls = 0.0f;
            }
            if (entry.bonus_rolls < 0.0f) {
                entry.bonus_rolls = 0.0f;
            }
            if (entry.items == null) {
                entry.items = new ArrayList<Pool.Entry>();
            }
            LootConfig.constrainEntries(entry.items);
        }
        LootConfig.constrainPools(config.injectors.values());
        LootConfig.constrainPools(config.regex_injectors.values());
        return config;
    }

    private static void constrainEntries(List<Pool.Entry> entries) {
        for (Pool.Entry lootEntry : entries) {
            if (lootEntry.weight < 1) {
                lootEntry.weight = 1;
            }
            if (!Boolean.TRUE.equals(lootEntry.filters_lenient)) continue;
            lootEntry.filters_lenient = null;
        }
    }

    private static void constrainPools(Iterable<? extends Pool> pools) {
        for (Pool pool : pools) {
            if (pool.entries == null) {
                pool.entries = new ArrayList<Pool.Entry>();
            }
            LootConfig.constrainEntries(pool.entries);
        }
    }

    public static class Behavior {
        public boolean class_affiliation_enabled = true;
        public float class_affiliation_extra_weight = 3.0f;
        public WeightOperation class_affiliation_weight_operation = WeightOperation.MULTIPLY;
        public boolean class_affiliation_include_team = true;

        public boolean classAffiliationActive() {
            return this.class_affiliation_enabled && this.class_affiliation_extra_weight > 0.0f;
        }

        public static enum WeightOperation {
            MULTIPLY,
            ADD;


            public float apply(float weight, float extra) {
                return this == ADD ? weight + extra : weight * (1.0f + extra);
            }
        }
    }

    public static class Fallback {
        public static final String DEFAULT_TABLES = "~:chests/";
        public float rolls_multiplier = 0.5f;
        public float max_rolls = 1.0f;
        public String tables = "~:chests/";
        public List<String> blacklist = new ArrayList<String>();
        public boolean skip_tables_with_rpg_loot = true;
        public List<Entry> entries = new ArrayList<Entry>();

        public Fallback add(Entry entry) {
            this.entries.add(entry);
            return this;
        }

        public static class Entry {
            public String reference = "";
            @Nullable
            public String tables = null;
            public float rolls = 1.0f;
            public float bonus_rolls = 0.2f;
            public List<Pool.Entry> items = new ArrayList<Pool.Entry>();

            public Entry() {
            }

            public Entry(String reference) {
                this.reference = reference;
            }

            public Entry rolls(double rolls) {
                this.rolls = (float)rolls;
                return this;
            }

            public Entry bonus_rolls(double bonusRolls) {
                this.bonus_rolls = (float)bonusRolls;
                return this;
            }

            public Entry tables(String pattern) {
                this.tables = pattern;
                return this;
            }

            public Entry with(Consumer<Pool> configure) {
                Pool pool = new Pool();
                pool.entries = this.items;
                configure.accept(pool);
                return this;
            }
        }
    }

    public static class Pool {
        public float rolls = 1.0f;
        public float bonus_rolls = 0.2f;
        @Nullable
        Boolean skip_conditions = null;
        public List<Entry> entries = new ArrayList<Entry>();

        public Pool rolls(double rolls) {
            this.rolls = (float)rolls;
            return this;
        }

        public Pool bonus_rolls(double bonus_roll) {
            this.bonus_rolls = (float)bonus_roll;
            return this;
        }

        public Pool skip_conditions() {
            this.skip_conditions = true;
            return this;
        }

        public Pool add(Entry entry) {
            this.entries.add(entry);
            return this;
        }

        public Pool add(String id) {
            return this.add(id, false);
        }

        public Pool add(String id, int weight) {
            return this.add(id, false, weight);
        }

        public Pool add(String id, boolean enchant) {
            return this.add(id, enchant, 0);
        }

        public Pool add(String id, boolean enchant, int weight) {
            Entry entry = new Entry(id);
            if (weight > 0) {
                entry.weight = weight;
            }
            if (enchant) {
                entry.enchant();
            }
            this.entries.add(entry);
            return this;
        }

        public Pool enchant() {
            Entry entry = this.entries.get(this.entries.size() - 1);
            if (entry != null) {
                entry.enchant();
            }
            return this;
        }

        public Pool scroll(int tier) {
            return this.scroll(tier, tier);
        }

        public Pool scroll(int min, int max) {
            Entry entry = new Entry(ScrollItem.ID.toString());
            Entry.SpellBind spell_bind = new Entry.SpellBind();
            spell_bind.pool = SpellTags.TREASURE.f_203868_().toString();
            spell_bind.tier_min = min;
            spell_bind.tier_max = max;
            entry.spell_bind = spell_bind;
            this.entries.add(entry);
            return this;
        }

        public Pool bind(String pool, int count_min, int count_max) {
            Entry entry = this.entries.get(this.entries.size() - 1);
            if (entry != null) {
                Entry.SpellBind spell_bind = new Entry.SpellBind();
                spell_bind.pool = pool;
                spell_bind.count_min = count_min;
                spell_bind.count_max = count_max;
                entry.spell_bind = spell_bind;
            }
            return this;
        }

        public Pool filter(String ... filters) {
            Entry entry = this.entries.get(this.entries.size() - 1);
            entry.filters = List.of(filters);
            return this;
        }

        public Pool filtersAND() {
            Entry entry = this.entries.get(this.entries.size() - 1);
            entry.filters_lenient = false;
            return this;
        }

        public Pool weight(int weight) {
            Entry entry = this.entries.get(this.entries.size() - 1);
            entry.weight = weight;
            return this;
        }

        public Pool modify(Function<Pool, Pool> modifier) {
            return modifier.apply(this);
        }

        public static class Entry {
            public String id;
            @Nullable
            public Boolean filters_lenient = null;
            @Nullable
            public List<String> filters;
            public int weight = 1;
            public Enchant enchant = null;
            public SpellBind spell_bind = null;

            public boolean filtersLenient() {
                return this.filters_lenient == null || this.filters_lenient != false;
            }

            public Entry(String id) {
                this.id = id;
            }

            public Entry enchant() {
                this.enchant = new Enchant();
                return this;
            }

            public Entry enchant(int min, int max) {
                this.enchant = new Enchant(min, max);
                return this;
            }

            public static class Enchant {
                public float min_power = 1.0f;
                public float max_power = 30.0f;
                public boolean allow_treasure = true;

                public Enchant() {
                }

                public Enchant(float min_power, float max_power) {
                    this.min_power = min_power;
                    this.max_power = max_power;
                }

                public boolean isValid() {
                    return this.min_power > 0.0f && this.max_power > this.min_power;
                }
            }

            public static class SpellBind {
                public String pool;
                public Integer tier_min = null;
                public Integer tier_max = null;
                public int count_min = 1;
                public int count_max = 1;

                public boolean isValid() {
                    return true;
                }
            }
        }
    }
}

