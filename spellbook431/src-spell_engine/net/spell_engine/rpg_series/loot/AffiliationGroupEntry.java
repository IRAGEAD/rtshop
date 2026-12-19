/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonDeserializationContext
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonSerializationContext
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.util.GsonHelper
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.storage.loot.LootContext
 *  net.minecraft.world.level.storage.loot.Serializer
 *  net.minecraft.world.level.storage.loot.ValidationContext
 *  net.minecraft.world.level.storage.loot.entries.LootItem
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntry
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer$Builder
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer$Serializer
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryType
 *  net.minecraft.world.level.storage.loot.predicates.LootItemCondition
 */
package net.spell_engine.rpg_series.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.spell_engine.mixin.loot.ItemEntryAccessor;
import net.spell_engine.rpg_series.loot.ClassAffiliation;
import net.spell_engine.rpg_series.loot.LootConfig;

public class AffiliationGroupEntry
extends LootPoolEntryContainer {
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "affiliation_group");
    public static final int WEIGHT_SCALE = 100;
    public static final LootPoolEntryType TYPE = new LootPoolEntryType((net.minecraft.world.level.storage.loot.Serializer)new Serializer());
    private final List<LootPoolEntryContainer> children;
    private final float extraWeight;
    private final LootConfig.Behavior.WeightOperation operation;
    private final boolean includeTeam;

    private AffiliationGroupEntry(List<LootPoolEntryContainer> children, float extraWeight, LootConfig.Behavior.WeightOperation operation, boolean includeTeam, LootItemCondition[] conditions) {
        super(conditions);
        this.children = children;
        this.extraWeight = Math.max(extraWeight, 0.0f);
        this.operation = operation;
        this.includeTeam = includeTeam;
    }

    public List<LootPoolEntryContainer> children() {
        return this.children;
    }

    public LootPoolEntryType m_6751_() {
        return TYPE;
    }

    public void m_6165_(ValidationContext reporter) {
        super.m_6165_(reporter);
        if (this.children.isEmpty()) {
            reporter.m_79357_("Empty children list");
        }
        for (int i = 0; i < this.children.size(); ++i) {
            this.children.get(i).m_6165_(reporter.m_79365_(".entry[" + i + "]"));
        }
    }

    public boolean m_6562_(LootContext context, Consumer<LootPoolEntry> choiceConsumer) {
        if (!this.m_79639_(context)) {
            return false;
        }
        Set<TagKey<Item>> affiliation = ClassAffiliation.resolve(context, this.includeTeam);
        if (affiliation.isEmpty()) {
            for (LootPoolEntryContainer child : this.children) {
                child.m_6562_(context, choiceConsumer);
            }
            return true;
        }
        float luck = context.m_78945_();
        ArrayList choices = new ArrayList();
        float plainTotal = 0.0f;
        float shiftedTotal = 0.0f;
        for (LootPoolEntryContainer child : this.children) {
            boolean affiliated = AffiliationGroupEntry.isAffiliated(child, affiliation);
            int start = choices.size();
            child.m_6562_(context, choice -> {
                float weight = choice.m_7067_(luck);
                float shifted = affiliated && weight > 0.0f ? this.operation.apply(weight, this.extraWeight) : weight;
                choices.add(new WeightedChoice((LootPoolEntry)choice, weight, shifted));
            });
            for (int i = start; i < choices.size(); ++i) {
                WeightedChoice choice2 = (WeightedChoice)choices.get(i);
                plainTotal += choice2.plainWeight;
                shiftedTotal += choice2.weight;
            }
        }
        if (shiftedTotal <= 0.0f) {
            return true;
        }
        float normalize = plainTotal / shiftedTotal * 100.0f;
        for (final WeightedChoice choice3 : choices) {
            if (choice3.weight <= 0.0f) continue;
            final int weight = Math.max(1, Math.round(choice3.weight * normalize));
            choiceConsumer.accept(new LootPoolEntry(){

                public int m_7067_(float luck) {
                    return weight;
                }

                public void m_6941_(Consumer<ItemStack> lootConsumer, LootContext context) {
                    choice3.choice.m_6941_(lootConsumer, context);
                }
            });
        }
        return true;
    }

    private static boolean isAffiliated(LootPoolEntryContainer entry, Set<TagKey<Item>> affiliation) {
        if (entry instanceof LootItem) {
            Item item = ((ItemEntryAccessor)entry).spellEngine_getItem();
            for (TagKey<Item> tag : affiliation) {
                if (!item.m_204114_().m_203656_(tag)) continue;
                return true;
            }
        }
        return false;
    }

    public static Builder builder(float extraWeight, LootConfig.Behavior.WeightOperation operation, boolean includeTeam) {
        return new Builder(extraWeight, operation, includeTeam);
    }

    private record WeightedChoice(LootPoolEntry choice, float plainWeight, float weight) {
    }

    public static class Builder
    extends LootPoolEntryContainer.Builder<Builder> {
        private final List<LootPoolEntryContainer> children = new ArrayList<LootPoolEntryContainer>();
        private final float extraWeight;
        private final LootConfig.Behavior.WeightOperation operation;
        private final boolean includeTeam;

        private Builder(float extraWeight, LootConfig.Behavior.WeightOperation operation, boolean includeTeam) {
            this.extraWeight = extraWeight;
            this.operation = operation;
            this.includeTeam = includeTeam;
        }

        public Builder with(LootPoolEntryContainer.Builder<?> child) {
            this.children.add(child.m_7512_());
            return this;
        }

        public boolean isEmpty() {
            return this.children.isEmpty();
        }

        protected Builder getThisBuilder() {
            return this;
        }

        public LootPoolEntryContainer m_7512_() {
            return new AffiliationGroupEntry(List.copyOf(this.children), this.extraWeight, this.operation, this.includeTeam, this.m_79651_());
        }
    }

    public static class Serializer
    extends LootPoolEntryContainer.Serializer<AffiliationGroupEntry> {
        public void addEntryFields(JsonObject json, AffiliationGroupEntry entry, JsonSerializationContext context) {
            json.add("children", context.serialize((Object)entry.children.toArray(new LootPoolEntryContainer[0])));
            json.addProperty("extra_weight", (Number)Float.valueOf(entry.extraWeight));
            json.addProperty("operation", entry.operation.name().toLowerCase(Locale.ROOT));
            json.addProperty("include_team", Boolean.valueOf(entry.includeTeam));
        }

        public AffiliationGroupEntry fromJson(JsonObject json, JsonDeserializationContext context, LootItemCondition[] conditions) {
            List<LootPoolEntryContainer> children = json.has("children") ? List.of((LootPoolEntryContainer[])GsonHelper.m_13836_((JsonObject)json, (String)"children", (JsonDeserializationContext)context, LootPoolEntryContainer[].class)) : List.of();
            float extraWeight = GsonHelper.m_13820_((JsonObject)json, (String)"extra_weight", (float)1.0f);
            LootConfig.Behavior.WeightOperation operation = LootConfig.Behavior.WeightOperation.valueOf(GsonHelper.m_13851_((JsonObject)json, (String)"operation", (String)"multiply").toUpperCase(Locale.ROOT));
            boolean includeTeam = GsonHelper.m_13855_((JsonObject)json, (String)"include_team", (boolean)true);
            return new AffiliationGroupEntry(children, extraWeight, operation, includeTeam, conditions);
        }
    }
}

