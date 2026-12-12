/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Holder$Reference
 *  net.minecraft.core.HolderLookup$RegistryLookup
 *  net.minecraft.core.Registry
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.item.Items
 *  net.minecraft.world.level.Level
 */
package net.spell_engine.spellbinding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.spell_engine.SpellEngineMod;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.api.tags.SpellEngineItemTags;
import net.spell_engine.spellbinding.spellchoice.SpellChoices;

public class SpellBinding {
    public static final ResourceLocation ADVANCEMENT_VISIT_ID = new ResourceLocation("spell_engine", "visit_spell_binding_table");
    public static final String name = "spell_binding";
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "spell_binding");
    private static final float LIBRARY_POWER_BASE = 10.0f;
    private static final float LIBRARY_POWER_MULTIPLIER = 1.5f;
    private static final int LIBRARY_POWER_CAP = 18;
    public static final int BOOK_OFFSET = 1;

    public static List<TagKey<Spell>> availableSpellBookTags(Level world) {
        Optional wrapper = world.m_9598_().m_254861_(SpellRegistry.KEY);
        if (wrapper.isEmpty()) {
            return List.of();
        }
        return ((HolderLookup.RegistryLookup)wrapper.get()).m_214063_().filter(tag -> tag.m_245234_().isPresent() && ((TagKey)tag.m_245234_().get()).f_203868_().m_135815_().startsWith("spell_book/") && tag.m_203632_() > 0).map(tag -> (TagKey)tag.m_245234_().get()).sorted(Comparator.comparing(tag -> tag.f_203868_().m_135827_() + "_" + tag.f_203868_().m_135815_())).toList();
    }

    public static OfferResult offersFor(Level world, boolean creative, ItemStack itemStack, ItemStack consumableStack, int libraryPower) {
        List<Holder<Spell>> spells;
        if (itemStack.m_41720_() == Items.f_42517_) {
            List<TagKey<Spell>> tags = SpellBinding.availableSpellBookTags(world);
            ArrayList<Offer> offers = new ArrayList<Offer>();
            if (SpellEngineMod.config.spell_book_creation_enabled) {
                for (int i = 0; i < tags.size(); ++i) {
                    offers.add(new Offer(i + 1, SpellEngineMod.config.spell_book_creation_cost, SpellEngineMod.config.spell_book_creation_requirement, 0, true));
                }
            }
            return new OfferResult(Mode.BOOK, offers);
        }
        SpellChoice choices = SpellChoices.from(itemStack);
        if (choices != null) {
            return new OfferResult(Mode.SPELL, List.of());
        }
        SpellContainer container = SpellContainerHelper.containerFromItemStack(itemStack);
        if (container == null) {
            return new OfferResult(Mode.SPELL, List.of());
        }
        List<Holder<Spell>> pool = SpellRegistry.entries(world, container.pool());
        if (pool == null || pool.isEmpty()) {
            return new OfferResult(Mode.SPELL, List.of());
        }
        SpellContainer consumableContainer = SpellContainerHelper.containerFromItemStack(consumableStack);
        boolean scrollMode = false;
        if (consumableStack.m_204117_(SpellEngineItemTags.SPELL_BOOK_MERGEABLE) && consumableContainer != null) {
            scrollMode = true;
            Registry<Spell> spellRegistry = SpellRegistry.from(world);
            List<Holder.Reference> consumableSpells = consumableContainer.spell_ids().stream().map(ResourceLocation::new).map(id -> spellRegistry.m_203636_(ResourceKey.m_135785_(SpellRegistry.KEY, (ResourceLocation)id))).filter(Optional::isPresent).map(Optional::get).toList();
            Set availableSpellIds = pool.stream().map(entry -> ((ResourceKey)entry.m_203543_().get()).m_135782_()).collect(Collectors.toSet());
            spells = consumableSpells.stream().filter(entry -> {
                ResourceLocation spellId = ((ResourceKey)entry.m_203543_().get()).m_135782_();
                return availableSpellIds.contains(spellId) || creative;
            }).map(entry -> entry).toList();
        } else {
            spells = pool;
        }
        HashMap spellMap = new HashMap();
        spells.forEach(entry -> {
            Spell spell = (Spell)entry.m_203334_();
            spellMap.put(((ResourceKey)entry.m_203543_().get()).m_135782_(), spell);
        });
        boolean finalScrollMode = scrollMode;
        return new OfferResult(Mode.SPELL, spellMap.entrySet().stream().sorted(SpellContainerHelper.catalogSorter).map(entry -> {
            Spell spell = (Spell)entry.getValue();
            if (finalScrollMode) {
                int cost = spell.tier * SpellEngineMod.config.spell_scroll_level_cost_per_tier + SpellEngineMod.config.spell_scroll_apply_cost_base;
                int levelRequirement = 1;
                return new Offer(SpellBinding.rawSpellId(world, (ResourceLocation)entry.getKey()), cost, levelRequirement, 0, true);
            }
            if (spell.learn != null && spell.tier > 0) {
                int cost = spell.tier * spell.learn.level_cost_per_tier;
                int levelCost = Math.max(SpellEngineMod.config.spell_binding_level_cost_min, cost * SpellEngineMod.config.spell_binding_level_cost_multiplier + SpellEngineMod.config.spell_binding_level_cost_offset);
                int levelRequirementDefault = spell.tier * spell.learn.level_requirement_per_tier;
                int levelRequirement = Math.max(SpellEngineMod.config.spell_binding_level_requirement_min, levelRequirementDefault * SpellEngineMod.config.spell_binding_level_requirement_multiplier + SpellEngineMod.config.spell_binding_level_requirement_offset);
                return new Offer(SpellBinding.rawSpellId(world, (ResourceLocation)entry.getKey()), levelCost, levelRequirement, cost * SpellEngineMod.config.spell_binding_lapis_cost_multiplier, libraryPower >= 18 || 10.0f + (float)libraryPower * 1.5f >= (float)levelRequirement);
            }
            return null;
        }).filter(Objects::nonNull).collect(Collectors.toList()));
    }

    private static int rawSpellId(Level world, ResourceLocation spellId) {
        Registry<Spell> registry = SpellRegistry.from(world);
        Holder.Reference entry = (Holder.Reference)registry.m_203636_(ResourceKey.m_135785_(SpellRegistry.KEY, (ResourceLocation)spellId)).get();
        return registry.m_7447_((Object)((Spell)entry.m_203334_()));
    }

    public record Offer(int id, int levelCost, int levelRequirement, int lapisCost, boolean isPowered) {
    }

    public record OfferResult(Mode mode, List<Offer> offers) {
    }

    public static enum Mode {
        SPELL,
        BOOK;

    }

    public static class State {
        public ApplyState state;
        public Requirements requirements;

        public State(ApplyState state, Requirements requirements) {
            this.state = state;
            this.requirements = requirements;
        }

        public static State of(Level world, int spellId, ItemStack itemStack, int levelCost, int requiredLevel, int lapisCost) {
            Registry<Spell> registry = SpellRegistry.from(world);
            Optional spellEntry = registry.m_203300_(spellId);
            if (spellEntry.isEmpty()) {
                return new State(ApplyState.INVALID, null);
            }
            return State.of(world, ((ResourceKey)((Holder.Reference)spellEntry.get()).m_203543_().get()).m_135782_(), itemStack, levelCost, requiredLevel, lapisCost);
        }

        public static State of(Level world, ResourceLocation spellId, ItemStack itemStack, int levelCost, int requiredLevel, int lapisCost) {
            SpellContainer container = SpellContainerHelper.containerFromItemStack(itemStack);
            Requirements requirements = new Requirements(lapisCost, levelCost, requiredLevel);
            if (container == null) {
                return new State(ApplyState.INVALID, requirements);
            }
            if (container.spell_ids().contains(spellId.toString())) {
                return new State(ApplyState.ALREADY_APPLIED, requirements);
            }
            if (container.max_spell_count() > 0 && container.spell_ids().size() >= container.max_spell_count()) {
                return new State(ApplyState.NO_MORE_SLOT, requirements);
            }
            Registry<Spell> registry = SpellRegistry.from(world);
            Optional spellEntry = registry.m_203636_(ResourceKey.m_135785_(SpellRegistry.KEY, (ResourceLocation)spellId));
            if (spellEntry.isPresent()) {
                int newSpellTier = ((Spell)((Holder.Reference)spellEntry.get()).m_203334_()).tier;
                int otherSpellsInTier = 0;
                for (String existingSpellIdString : container.spell_ids()) {
                    ResourceLocation existingSpellId = new ResourceLocation(existingSpellIdString);
                    Optional existingSpellEntry = registry.m_203636_(ResourceKey.m_135785_(SpellRegistry.KEY, (ResourceLocation)existingSpellId));
                    if (!existingSpellEntry.isPresent() || ((Spell)((Holder.Reference)existingSpellEntry.get()).m_203334_()).tier != newSpellTier) continue;
                    ++otherSpellsInTier;
                }
                if (otherSpellsInTier >= container.binding_mutex_count()) {
                    return new State(ApplyState.TIER_CONFLICT, requirements);
                }
            }
            return new State(ApplyState.APPLICABLE, requirements);
        }

        public boolean readyToApply(Player player, int lapisCount) {
            return this.state == ApplyState.APPLICABLE && this.requirements != null && this.requirements.satisfiedFor(player, lapisCount);
        }

        public static State forBook(int cost, int requiredLevel) {
            Requirements requirements = new Requirements(0, cost, requiredLevel);
            return new State(ApplyState.APPLICABLE, requirements);
        }

        public static enum ApplyState {
            ALREADY_APPLIED,
            NO_MORE_SLOT,
            TIER_CONFLICT,
            APPLICABLE,
            INVALID;

        }

        public record Requirements(int lapisCost, int levelCost, int requiredLevel) {
            public boolean satisfiedFor(Player player, int lapisCount) {
                return player.m_7500_() || this.metRequiredLevel(player) && this.hasEnoughLapis(lapisCount) && this.hasEnoughLevelsToSpend(player);
            }

            public boolean metRequiredLevel(Player player) {
                return player.f_36078_ >= this.requiredLevel;
            }

            public boolean hasEnoughLapis(int lapisCount) {
                return lapisCount >= this.lapisCost;
            }

            public boolean hasEnoughLevelsToSpend(Player player) {
                return player.f_36078_ >= this.levelCost;
            }
        }
    }
}

