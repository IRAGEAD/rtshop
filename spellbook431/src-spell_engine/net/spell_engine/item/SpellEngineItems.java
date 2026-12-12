/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.Holder
 *  net.minecraft.core.HolderLookup$RegistryLookup
 *  net.minecraft.core.HolderSet$Named
 *  net.minecraft.core.Registry
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.network.chat.Component
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.util.LazyLoadedValue
 *  net.minecraft.world.item.CreativeModeTab
 *  net.minecraft.world.item.CreativeModeTab$Builder
 *  net.minecraft.world.item.CreativeModeTab$Row
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.item.Item$Properties
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.ItemLike
 */
package net.spell_engine.item;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.LazyLoadedValue;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.spell_engine.Platform;
import net.spell_engine.PlatformEvents;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.compat.SlotModCompat;
import net.spell_engine.item.ScrollItem;
import net.spell_engine.item.UniversalSpellBookItem;
import net.spell_engine.spellbinding.SpellBinding;
import net.spell_engine.spellbinding.SpellBindingBlock;

public class SpellEngineItems {
    public static final LazyLoadedValue<Item> SCROLL = new LazyLoadedValue(() -> {
        Platform.util().awakeSlotModCompat();
        Item.Properties settings = new Item.Properties().m_41487_(1);
        SlotModCompat.SpellScrollArs args = new SlotModCompat.SpellScrollArs(settings);
        Function<SlotModCompat.SpellScrollArs, Item> factory = SlotModCompat.spellScrollFactory;
        return factory != null ? factory.apply(args) : new ScrollItem(args.settings());
    });
    public static final LazyLoadedValue<Item> SPELL_BOOK = new LazyLoadedValue(() -> {
        Platform.util().awakeSlotModCompat();
        Item.Properties settings = new Item.Properties().m_41487_(1);
        SlotModCompat.SpellBookArgs args = new SlotModCompat.SpellBookArgs(settings);
        Function<SlotModCompat.SpellBookArgs, Item> factory = SlotModCompat.spellBookFactory;
        return factory != null ? factory.apply(args) : new UniversalSpellBookItem(args.settings());
    });

    public static void register() {
        SpellEngineItems.registerItemGroup();
        SpellEngineItems.itemsToRegister().forEach((id, item) -> Registry.m_122965_((Registry)BuiltInRegistries.f_257033_, (ResourceLocation)id, (Object)item));
    }

    public static void registerItemGroup() {
        if (BuiltInRegistries.f_279662_.m_7804_(Group.ID)) {
            return;
        }
        Registry.m_194579_((Registry)BuiltInRegistries.f_279662_, Group.KEY, (Object)Group.SPELLS);
    }

    public static Map<ResourceLocation, Item> itemsToRegister() {
        LinkedHashMap<ResourceLocation, Item> items = new LinkedHashMap<ResourceLocation, Item>();
        items.put(SpellBinding.ID, (Item)SpellBindingBlock.ITEM);
        items.put(ScrollItem.ID, (Item)SCROLL.m_13971_());
        items.put(UniversalSpellBookItem.ID, (Item)SPELL_BOOK.m_13971_());
        PlatformEvents.onItemGroupModify(Group.KEY, (content, context) -> {
            content.m_246326_((ItemLike)SpellBindingBlock.ITEM);
            HolderLookup.RegistryLookup registryWrapper = context.f_268485_().m_255025_(SpellRegistry.KEY);
            List<HolderSet.Named> spellBookTags = registryWrapper.m_214063_().filter(tag -> tag.m_245234_().isPresent() && ((TagKey)tag.m_245234_().get()).f_203868_().m_135815_().startsWith("spell_book/")).sorted(Comparator.comparing(tag -> ((TagKey)tag.m_245234_().get()).f_203868_().m_135827_() + "_" + ((TagKey)tag.m_245234_().get()).f_203868_().m_135815_())).toList();
            for (HolderSet.Named spellBookTag : spellBookTags) {
                TagKey tagKey = (TagKey)spellBookTag.m_245234_().get();
                ItemStack spellBook = new ItemStack((ItemLike)SPELL_BOOK.m_13971_());
                if (!UniversalSpellBookItem.applyFromTag(spellBook, (TagKey<Spell>)tagKey)) continue;
                content.m_246342_(spellBook);
            }
            List<HolderSet.Named> scrollTags = registryWrapper.m_214063_().filter(tag -> tag.m_245234_().isPresent() && ((TagKey)tag.m_245234_().get()).f_203868_().m_135815_().startsWith("spell_scroll/")).sorted(Comparator.comparing(tag -> ((TagKey)tag.m_245234_().get()).f_203868_().m_135827_() + "_" + ((TagKey)tag.m_245234_().get()).f_203868_().m_135815_())).toList();
            for (HolderSet.Named scrollTag : scrollTags) {
                scrollTag.m_203614_().sorted(SpellContainerHelper.catalogEntrySorter).forEach(entry -> {
                    ItemStack scroll = new ItemStack((ItemLike)SCROLL.m_13971_());
                    ScrollItem.applySpell(scroll, (Holder<Spell>)entry, (TagKey<Spell>)scrollTag.m_205839_());
                    content.m_246342_(scroll);
                });
            }
        });
        return items;
    }

    public static class Group {
        public static ResourceLocation ID = new ResourceLocation("spell_engine", "generic");
        public static ResourceKey<CreativeModeTab> KEY = ResourceKey.m_135785_((ResourceKey)BuiltInRegistries.f_279662_.m_123023_(), (ResourceLocation)ID);
        public static CreativeModeTab SPELLS = new CreativeModeTab.Builder(CreativeModeTab.Row.TOP, 0).m_257737_(() -> new ItemStack((ItemLike)SpellBindingBlock.ITEM)).m_257941_((Component)Component.m_237115_((String)"itemGroup.spell_engine.general")).m_257652_();
    }
}

