/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.google.gson.JsonPrimitive
 *  net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance
 *  net.minecraft.advancements.critereon.ContextAwarePredicate
 *  net.minecraft.advancements.critereon.DeserializationContext
 *  net.minecraft.advancements.critereon.SerializationContext
 *  net.minecraft.advancements.critereon.SimpleCriterionTrigger
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.server.level.ServerPlayer
 */
package net.spell_engine.spellbinding;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Optional;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class SpellBookCreationCriteria
extends SimpleCriterionTrigger<Condition> {
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "spell_book_creation");
    public static final SpellBookCreationCriteria INSTANCE = new SpellBookCreationCriteria();

    protected Condition conditionsFromJson(JsonObject obj, ContextAwarePredicate playerPredicate, DeserializationContext predicateDeserializer) {
        Optional<String> spellPool = Optional.empty();
        JsonElement element = obj.get("spell_pool");
        if (element != null && !element.isJsonNull()) {
            spellPool = Optional.of(element.getAsString());
        }
        return new Condition(playerPredicate, spellPool);
    }

    public ResourceLocation m_7295_() {
        return ID;
    }

    public void trigger(ServerPlayer player, ResourceLocation spellPoolId) {
        this.m_66234_(player, condition -> condition.matches(spellPoolId));
    }

    public static class Condition
    extends AbstractCriterionTriggerInstance {
        private final Optional<String> spell_pool;

        public Condition(ContextAwarePredicate player, Optional<String> spell_pool) {
            super(ID, player);
            this.spell_pool = spell_pool;
        }

        public Condition(Optional<String> spell_pool) {
            this(ContextAwarePredicate.f_285567_, spell_pool);
        }

        public boolean matches(ResourceLocation id) {
            boolean poolMatches = true;
            if (this.spell_pool.isPresent()) {
                poolMatches = id != null && this.spell_pool.get().equals(id.toString());
            }
            return poolMatches;
        }

        public Optional<String> spell_pool() {
            return this.spell_pool;
        }

        public JsonObject m_7683_(SerializationContext predicateSerializer) {
            JsonObject jsonObject = super.m_7683_(predicateSerializer);
            this.spell_pool.ifPresent(pool -> jsonObject.add("spell_pool", (JsonElement)new JsonPrimitive(pool)));
            return jsonObject;
        }
    }
}

