/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.ItemStack
 */
package net.spell_engine.item;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.item.SpellItemData;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerTemplates;

public class UniversalSpellBookItem
extends Item {
    public static final ResourceLocation ID = new ResourceLocation("spell_engine", "spell_book");

    public UniversalSpellBookItem(Item.Properties settings) {
        super(settings);
    }

    public boolean m_8120_(ItemStack stack) {
        return false;
    }

    public static boolean applyFromTag(ItemStack itemStack, TagKey<Spell> tag) {
        String tagPath = tag.f_203868_().m_135815_();
        if (!tagPath.startsWith("spell_book/")) {
            return false;
        }
        ResourceLocation poolId = tag.f_203868_();
        SpellContainerTemplates.Config config = (SpellContainerTemplates.Config)SpellContainerTemplates.config.safeValue();
        SpellContainer baseContainer = config.spell_book != null ? config.spell_book : SpellContainerTemplates.defaults().spell_book;
        SpellContainer container = baseContainer.withBindingPool(poolId);
        SpellItemData.setSpellContainer(itemStack, container);
        UniversalSpellBookItem.onConfigured(itemStack, tag);
        return true;
    }

    private static void onConfigured(ItemStack itemStack, TagKey<Spell> tag) {
        ResourceLocation modelId = UniversalSpellBookItem.modelIdForPool(tag.f_203868_());
        SpellItemData.setItemModel(itemStack, modelId);
        SpellItemData.setItemNameKey(itemStack, UniversalSpellBookItem.translationKeyForPool(tag.f_203868_()));
    }

    public static ResourceLocation modelIdForPool(ResourceLocation tagId) {
        return new ResourceLocation(tagId.m_135827_(), "item/" + tagId.m_135815_());
    }

    public static String translationKeyForPool(ResourceLocation poolId) {
        return "item." + poolId.m_135827_() + "." + poolId.m_135815_();
    }

    public static String descriptionKeyFromStack(ItemStack itemStack) {
        SpellContainer container = SpellItemData.getSpellContainer(itemStack);
        if (container == null || container.pool() == null || container.pool().isEmpty()) {
            return null;
        }
        ResourceLocation poolId = new ResourceLocation(container.pool());
        return UniversalSpellBookItem.translationKeyForPool(poolId) + ".spell_binding.description";
    }
}

