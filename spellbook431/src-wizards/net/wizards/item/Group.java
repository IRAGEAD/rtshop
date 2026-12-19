/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.registries.BuiltInRegistries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.item.CreativeModeTab
 */
package net.wizards.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

public class Group {
    public static ResourceLocation ID = new ResourceLocation("wizards", "generic");
    public static ResourceKey<CreativeModeTab> KEY = ResourceKey.m_135785_((ResourceKey)BuiltInRegistries.f_279662_.m_123023_(), (ResourceLocation)ID);
    public static CreativeModeTab WIZARDS;
}

