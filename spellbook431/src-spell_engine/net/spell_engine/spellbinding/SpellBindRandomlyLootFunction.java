/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonDeserializationContext
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonSerializationContext
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Holder$Reference
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.util.GsonHelper
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.Level
 *  net.minecraft.world.level.storage.loot.LootContext
 *  net.minecraft.world.level.storage.loot.Serializer
 *  net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction
 *  net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction$Builder
 *  net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction$Serializer
 *  net.minecraft.world.level.storage.loot.functions.LootItemFunctionType
 *  net.minecraft.world.level.storage.loot.parameters.LootContextParam
 *  net.minecraft.world.level.storage.loot.predicates.LootItemCondition
 *  net.minecraft.world.level.storage.loot.providers.number.NumberProvider
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.spellbinding;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.item.ScrollItem;
import net.spell_engine.item.SpellEngineItems;
import org.jetbrains.annotations.Nullable;

public class SpellBindRandomlyLootFunction
extends LootItemConditionalFunction {
    public static final String NAME = "spell_bind_randomly";
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "spell_bind_randomly");
    public static final LootItemFunctionType TYPE = new LootItemFunctionType((net.minecraft.world.level.storage.loot.Serializer)new Serializer());
    @Nullable
    private final NumberProvider tier;
    @Nullable
    private final String pool;
    @Nullable
    private final NumberProvider count;

    private SpellBindRandomlyLootFunction(LootItemCondition[] conditions, @Nullable String pool, @Nullable NumberProvider tier, @Nullable NumberProvider count) {
        super(conditions);
        this.pool = pool;
        this.tier = tier;
        this.count = count;
    }

    public LootItemFunctionType m_7162_() {
        return TYPE;
    }

    public Set<LootContextParam<?>> m_6231_() {
        return Set.of();
    }

    @Nullable
    TagKey<Spell> getSpellTag() {
        if (this.pool == null || this.pool.isEmpty()) {
            return null;
        }
        ResourceLocation id = this.pool.startsWith("#") ? new ResourceLocation(this.pool.substring(1)) : new ResourceLocation(this.pool);
        return TagKey.m_203882_(SpellRegistry.KEY, (ResourceLocation)id);
    }

    public ItemStack m_7372_(ItemStack stack, LootContext context) {
        TagKey<Spell> spellTag = this.getSpellTag();
        int selectedTier = this.tier != null ? this.tier.m_142683_(context) : -1;
        SpellContainer existingContainer = SpellContainerHelper.containerFromItemStack(stack);
        List alreadyPresentSpells = existingContainer != null ? existingContainer.spell_ids().stream().map(ResourceLocation::new).toList() : List.of();
        List<Holder.Reference> spells = SpellRegistry.stream((Level)context.m_78952_()).filter(entry -> {
            ResourceLocation id = ((ResourceKey)entry.m_203543_().get()).m_135782_();
            return !(selectedTier >= 0 && ((Spell)entry.m_203334_()).tier != selectedTier || spellTag != null && !entry.m_203656_(spellTag) || alreadyPresentSpells.contains(id));
        }).toList();
        ArrayList<Holder.Reference> selectedSpells = new ArrayList<Holder.Reference>();
        if (!spells.isEmpty()) {
            int selectedCount = this.count != null ? this.count.m_142683_(context) : 1;
            int retryAttempts = 3;
            for (int i = 0; i < selectedCount; ++i) {
                Holder.Reference entry2 = spells.get(context.m_230907_().m_188503_(spells.size()));
                while (retryAttempts > 0 && selectedSpells.contains(entry2)) {
                    entry2 = spells.get(context.m_230907_().m_188503_(spells.size()));
                    --retryAttempts;
                }
                selectedSpells.add(entry2);
            }
        }
        if (!selectedSpells.isEmpty()) {
            SpellContainer newContainer = existingContainer != null ? existingContainer : SpellContainer.EMPTY;
            List<String> newSpellIds = selectedSpells.stream().map(entry -> ((ResourceKey)entry.m_203543_().get()).m_135782_().toString()).toList();
            newContainer = newContainer.withAdditionalSpell(newSpellIds);
            List<String> sortedSpellIds = SpellContainerHelper.sortedSpells((Level)context.m_78952_(), newContainer.spell_ids());
            newContainer = newContainer.copyWith(sortedSpellIds);
            SpellItemData.setSpellContainer(stack, newContainer);
            if (stack.m_41720_() == SpellEngineItems.SCROLL.m_13971_()) {
                Holder firstSpell = (Holder)selectedSpells.get(0);
                ScrollItem.onSpellAdded(stack, (Holder<Spell>)firstSpell, ScrollItem.resolveSpellPool((Level)context.m_78952_(), (Holder<Spell>)firstSpell));
            }
        } else if (stack.m_41720_() == SpellEngineItems.SCROLL.m_13971_()) {
            return ItemStack.f_41583_;
        }
        return stack;
    }

    public static LootItemConditionalFunction.Builder<?> builder(String pool, NumberProvider tier, NumberProvider count) {
        return SpellBindRandomlyLootFunction.m_80683_(conditions -> new SpellBindRandomlyLootFunction((LootItemCondition[])conditions, pool, tier, count));
    }

    public static class Serializer
    extends LootItemConditionalFunction.Serializer<SpellBindRandomlyLootFunction> {
        public void toJson(JsonObject json, SpellBindRandomlyLootFunction function, JsonSerializationContext context) {
            super.m_6170_(json, (LootItemConditionalFunction)function, context);
            if (function.pool != null) {
                json.addProperty("pool", function.pool);
            }
            if (function.tier != null) {
                json.add("tier", context.serialize((Object)function.tier));
            }
            if (function.count != null) {
                json.add("count", context.serialize((Object)function.count));
            }
        }

        public SpellBindRandomlyLootFunction fromJson(JsonObject json, JsonDeserializationContext context, LootItemCondition[] conditions) {
            String pool = GsonHelper.m_13851_((JsonObject)json, (String)"pool", null);
            NumberProvider tier = json.has("tier") ? (NumberProvider)GsonHelper.m_13836_((JsonObject)json, (String)"tier", (JsonDeserializationContext)context, NumberProvider.class) : null;
            NumberProvider count = json.has("count") ? (NumberProvider)GsonHelper.m_13836_((JsonObject)json, (String)"count", (JsonDeserializationContext)context, NumberProvider.class) : null;
            return new SpellBindRandomlyLootFunction(conditions, pool, tier, count);
        }
    }
}

