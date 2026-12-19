/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonDeserializationContext
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonSerializationContext
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.util.GsonHelper
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.storage.loot.LootContext
 *  net.minecraft.world.level.storage.loot.LootPool
 *  net.minecraft.world.level.storage.loot.Serializer
 *  net.minecraft.world.level.storage.loot.ValidationContext
 *  net.minecraft.world.level.storage.loot.entries.LootPoolEntryType
 *  net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer
 *  net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer$Builder
 *  net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer$Serializer
 *  net.minecraft.world.level.storage.loot.functions.LootItemFunction
 *  net.minecraft.world.level.storage.loot.predicates.LootItemCondition
 */
package net.spell_engine.rpg_series.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class InlinePoolEntry
extends LootPoolSingletonContainer {
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "inline_pool");
    public static final LootPoolEntryType TYPE = new LootPoolEntryType((net.minecraft.world.level.storage.loot.Serializer)new Serializer());
    private final LootPool pool;

    private InlinePoolEntry(LootPool pool, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
        super(weight, quality, conditions, functions);
        this.pool = pool;
    }

    public LootPoolEntryType m_6751_() {
        return TYPE;
    }

    protected void m_6948_(Consumer<ItemStack> lootConsumer, LootContext context) {
        this.pool.m_79053_(lootConsumer, context);
    }

    public void m_6165_(ValidationContext reporter) {
        super.m_6165_(reporter);
        this.pool.m_79051_(reporter.m_79365_(".pool"));
    }

    public static LootPoolSingletonContainer.Builder<?> builder(LootPool pool) {
        return InlinePoolEntry.m_79687_((weight, quality, conditions, functions) -> new InlinePoolEntry(pool, weight, quality, conditions, functions));
    }

    public static class Serializer
    extends LootPoolSingletonContainer.Serializer<InlinePoolEntry> {
        public void addEntryFields(JsonObject json, InlinePoolEntry entry, JsonSerializationContext context) {
            super.m_7219_(json, (LootPoolSingletonContainer)entry, context);
            json.add("pool", context.serialize((Object)entry.pool));
        }

        protected InlinePoolEntry fromJson(JsonObject json, JsonDeserializationContext context, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
            LootPool pool = (LootPool)GsonHelper.m_13836_((JsonObject)json, (String)"pool", (JsonDeserializationContext)context, LootPool.class);
            return new InlinePoolEntry(pool, weight, quality, conditions, functions);
        }
    }
}

