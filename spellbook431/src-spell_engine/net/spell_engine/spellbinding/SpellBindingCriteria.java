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
 *  org.jetbrains.annotations.Nullable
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
import net.spell_engine.spellbinding.SpellBinding;
import org.jetbrains.annotations.Nullable;

public class SpellBindingCriteria
extends SimpleCriterionTrigger<Condition> {
    public static final ResourceLocation ID = SpellBinding.ID;
    public static final SpellBindingCriteria INSTANCE = new SpellBindingCriteria();

    protected Condition conditionsFromJson(JsonObject obj, ContextAwarePredicate playerPredicate, DeserializationContext predicateDeserializer) {
        Optional<String> spellPool = Optional.empty();
        Optional<Boolean> complete = Optional.empty();
        JsonElement element = obj.get("spell_pool");
        if (element != null && !element.isJsonNull()) {
            spellPool = Optional.of(element.getAsString());
        }
        if ((element = obj.get("complete")) != null && !element.isJsonNull()) {
            complete = Optional.of(element.getAsBoolean());
        }
        return new Condition(playerPredicate, spellPool, complete);
    }

    public ResourceLocation m_7295_() {
        return ID;
    }

    public void trigger(ServerPlayer player, @Nullable ResourceLocation spellPoolId, boolean isComplete) {
        this.m_66234_(player, condition -> condition.matches(spellPoolId, isComplete));
    }

    public static class Condition
    extends AbstractCriterionTriggerInstance {
        private final Optional<String> spell_pool;
        private final Optional<Boolean> complete;

        public Condition(ContextAwarePredicate player, Optional<String> spell_pool, Optional<Boolean> complete) {
            super(ID, player);
            this.spell_pool = spell_pool;
            this.complete = complete;
        }

        public Condition(Optional<String> spell_pool, Optional<Boolean> complete) {
            this(ContextAwarePredicate.f_285567_, spell_pool, complete);
        }

        public boolean matches(@Nullable ResourceLocation usedSpellPool, boolean isComplete) {
            boolean poolMatches = true;
            if (this.spell_pool.isPresent()) {
                boolean bl = poolMatches = usedSpellPool != null && this.spell_pool.get().equals(usedSpellPool.toString());
            }
            if (this.complete.isPresent()) {
                poolMatches = poolMatches && this.complete.get() == isComplete;
            }
            return poolMatches;
        }

        public Optional<String> spell_pool() {
            return this.spell_pool;
        }

        public Optional<Boolean> complete() {
            return this.complete;
        }

        public JsonObject m_7683_(SerializationContext predicateSerializer) {
            JsonObject jsonObject = super.m_7683_(predicateSerializer);
            this.spell_pool.ifPresent(pool -> jsonObject.add("spell_pool", (JsonElement)new JsonPrimitive(pool)));
            this.complete.ifPresent(value -> jsonObject.add("complete", (JsonElement)new JsonPrimitive(value)));
            return jsonObject;
        }
    }
}

