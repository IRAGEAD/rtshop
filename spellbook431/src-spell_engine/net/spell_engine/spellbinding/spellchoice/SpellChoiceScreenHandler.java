/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.core.Holder$Reference
 *  net.minecraft.core.Registry
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.sounds.SoundSource
 *  net.minecraft.world.Container
 *  net.minecraft.world.SimpleContainer
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.flag.FeatureFlags
 *  net.minecraft.world.inventory.AbstractContainerMenu
 *  net.minecraft.world.inventory.ContainerLevelAccess
 *  net.minecraft.world.inventory.DataSlot
 *  net.minecraft.world.inventory.MenuType
 *  net.minecraft.world.inventory.Slot
 *  net.minecraft.world.item.ItemStack
 */
package net.spell_engine.spellbinding.spellchoice;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.fx.SpellEngineSounds;
import net.spell_engine.spellbinding.spellchoice.SpellChoices;

public class SpellChoiceScreenHandler
extends AbstractContainerMenu {
    public static final int MAXIMUM_SPELL_COUNT = 32;
    private static final int SPELL_ID_RAW_NONE = -1;
    public static final MenuType<SpellChoiceScreenHandler> HANDLER_TYPE = new MenuType(SpellChoiceScreenHandler::new, FeatureFlags.f_244377_);
    public final int[] spellId = new int[32];
    protected final Container input;
    protected final Slot slot;
    private final ContainerLevelAccess context;

    public SpellChoiceScreenHandler(int syncId, Inventory playerInventory) {
        this(syncId, ItemStack.f_41583_, playerInventory, ContainerLevelAccess.f_39287_);
    }

    public SpellChoiceScreenHandler(int syncId, ItemStack stack, Inventory playerInventory, ContainerLevelAccess context) {
        super(HANDLER_TYPE, syncId);
        this.context = context;
        this.input = new SimpleContainer(1){

            public void m_6596_() {
                super.m_6596_();
                SpellChoiceScreenHandler.this.m_6199_((Container)this);
            }
        };
        this.slot = this.m_38897_(new ReadOnlySlot(this.input, 0, 80, 59));
        for (int i = 0; i < 32; ++i) {
            this.m_38895_(DataSlot.m_39406_((int[])this.spellId, (int)i));
        }
        this.slot.m_269060_(stack);
        this.updateSpellOffers();
    }

    public ItemStack getChoiceItemStack() {
        return this.slot.m_7993_();
    }

    private void updateSpellOffers() {
        for (int i = 0; i < 32; ++i) {
            this.spellId[i] = -1;
        }
        ItemStack itemStack = this.getChoiceItemStack();
        if (itemStack.m_41619_()) {
            return;
        }
        SpellChoice spellChoice = SpellChoices.from(itemStack);
        if (spellChoice == null || spellChoice.pool() == null || spellChoice.pool().isEmpty()) {
            return;
        }
        this.context.m_39292_((world, pos) -> {
            ResourceLocation poolId = new ResourceLocation(spellChoice.pool());
            List<Holder<Spell>> spells = SpellRegistry.entries(world, poolId);
            Registry<Spell> registry = SpellRegistry.from(world);
            for (int i = 0; i < Math.min(spells.size(), 32); ++i) {
                Holder<Spell> spellEntry = spells.get(i);
                this.spellId[i] = registry.m_7447_((Object)((Spell)spellEntry.m_203334_()));
            }
            this.m_38946_();
        });
    }

    public boolean m_6875_(Player player) {
        return true;
    }

    public ItemStack m_7648_(Player player, int index) {
        return ItemStack.f_41583_;
    }

    public boolean m_6366_(Player player, int id) {
        try {
            int rawId = this.spellId[id];
            if (rawId < 0) {
                return false;
            }
            ItemStack itemStack = this.getChoiceItemStack();
            if (itemStack.m_41619_()) {
                return false;
            }
            this.context.m_39292_((world, pos) -> {
                Optional spellEntry = SpellRegistry.from(world).m_203300_(rawId);
                if (spellEntry.isEmpty()) {
                    return;
                }
                ResourceLocation selectedSpellId = ((ResourceKey)((Holder.Reference)spellEntry.get()).m_203543_().get()).m_135782_();
                SpellContainerHelper.addSpell(world, selectedSpellId, itemStack);
                SpellChoices.clear(itemStack);
                this.input.m_6596_();
                this.m_6199_(this.input);
                world.m_5594_(null, pos, SpellEngineSounds.BIND_SPELL.soundEvent(), SoundSource.PLAYERS, 1.0f, world.f_46441_.m_188501_() * 0.1f + 0.9f);
            });
            return true;
        }
        catch (Exception e) {
            System.err.println("Error in SpellChoiceScreenHandler.onButtonClick: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public void m_6199_(Container inventory) {
        super.m_6199_(inventory);
        this.updateSpellOffers();
    }

    public static class ReadOnlySlot
    extends Slot {
        public ReadOnlySlot(Container inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        public boolean m_5857_(ItemStack stack) {
            return false;
        }

        public boolean m_8010_(Player player) {
            return false;
        }

        public boolean canBeHighlighted() {
            return false;
        }
    }
}

