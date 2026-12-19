/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.BlockPos
 *  net.minecraft.core.Holder
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.Level
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.api.spell.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spell_engine.api.event.Event;
import net.spell_engine.api.spell.Spell;
import org.jetbrains.annotations.Nullable;

public class SpellBindingEvents {
    public static final Event<SpellBound> SPELL_BOUND = new Event();

    public static interface SpellBound {
        public void onSpellBound(Args var1);

        public record Args(Player player, Holder<Spell> spell, ItemStack itemStack, @Nullable ResourceLocation poolId, boolean isComplete, Level world, BlockPos pos) {
        }
    }
}

