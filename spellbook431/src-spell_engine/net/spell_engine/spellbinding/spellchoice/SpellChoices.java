/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.item.ItemStack
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.spellbinding.spellchoice;

import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.container.SpellChoice;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import org.jetbrains.annotations.Nullable;

public class SpellChoices {
    @Nullable
    public static SpellChoice from(ItemStack stack) {
        SpellChoice choice = SpellContainerHelper.choiceFromItemStack(stack);
        return choice != null && !choice.isEmpty() ? choice : null;
    }

    public static void clear(ItemStack stack) {
        SpellItemData.setSpellChoice(stack, SpellChoice.EMPTY);
    }
}

