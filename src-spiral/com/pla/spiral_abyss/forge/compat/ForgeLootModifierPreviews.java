/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.mojang.serialization.DynamicOps
 *  com.mojang.serialization.JsonOps
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.server.packs.resources.Resource
 *  net.minecraft.server.packs.resources.ResourceManager
 *  net.minecraft.util.GsonHelper
 *  net.minecraftforge.common.loot.IGlobalLootModifier
 *  net.minecraftforge.registries.ForgeRegistries
 *  net.minecraftforge.registries.IForgeRegistry
 */
package com.pla.spiral_abyss.forge.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

public final class ForgeLootModifierPreviews {
    private static final ResourceLocation GLOBAL_MODIFIERS = ResourceLocation.fromNamespaceAndPath((String)"forge", (String)"loot_modifiers/global_loot_modifiers.json");
    private static final ResourceLocation RITUAL_FLINT_AND_STEEL = ResourceLocation.fromNamespaceAndPath((String)"herobrine_vessels", (String)"ritual_flint_and_steel");
    private static final Map<ResourceLocation, ResourceLocation> OUTPUTS = Map.of(RITUAL_FLINT_AND_STEEL, RITUAL_FLINT_AND_STEEL, ResourceLocation.fromNamespaceAndPath((String)"annoyinglib", (String)"end_city_totem"), ResourceLocation.fromNamespaceAndPath((String)"annoyinglib", (String)"enchanted_totem_of_undying"));

    private ForgeLootModifierPreviews() {
    }

    public static Map<ResourceLocation, List<ResourceLocation>> itemsByTable(ResourceManager resources) {
        IForgeRegistry serializers = (IForgeRegistry)ForgeRegistries.GLOBAL_LOOT_MODIFIER_SERIALIZERS.get();
        if (OUTPUTS.keySet().stream().noneMatch(arg_0 -> ((IForgeRegistry)serializers).containsKey(arg_0))) {
            return Map.of();
        }
        Set<ResourceLocation> enabled = ForgeLootModifierPreviews.enabledModifiers(resources);
        HashMap<ResourceLocation, List<ResourceLocation>> items = new HashMap<ResourceLocation, List<ResourceLocation>>();
        for (Map.Entry<ResourceLocation, ResourceLocation> output : OUTPUTS.entrySet()) {
            ResourceLocation source;
            Optional resource;
            ResourceLocation id = output.getKey();
            if (!enabled.contains(id) || !serializers.containsKey(id) || (resource = resources.m_213713_(source = ResourceLocation.fromNamespaceAndPath((String)id.m_135827_(), (String)("loot_modifiers/" + id.m_135815_() + ".json")))).isEmpty()) continue;
            try {
                BufferedReader reader = ((Resource)resource.get()).m_215508_();
                try {
                    ResourceLocation table;
                    JsonObject definition = GsonHelper.m_13859_((Reader)reader);
                    if (!id.toString().equals(GsonHelper.m_13906_((JsonObject)definition, (String)"type")) || (table = ForgeLootModifierPreviews.table(definition)) == null || !IGlobalLootModifier.DIRECT_CODEC.parse((DynamicOps)JsonOps.INSTANCE, (Object)definition).result().isPresent()) continue;
                    items.computeIfAbsent(table, key -> new ArrayList()).add(output.getValue());
                }
                finally {
                    if (reader == null) continue;
                    reader.close();
                }
            }
            catch (IOException | LinkageError | RuntimeException throwable) {}
        }
        return items;
    }

    private static Set<ResourceLocation> enabledModifiers(ResourceManager resources) {
        HashSet<ResourceLocation> enabled = new HashSet<ResourceLocation>();
        for (Resource resource : resources.m_213829_(GLOBAL_MODIFIERS)) {
            try {
                BufferedReader reader = resource.m_215508_();
                try {
                    JsonObject definition = GsonHelper.m_13859_((Reader)reader);
                    if (GsonHelper.m_13912_((JsonObject)definition, (String)"replace")) {
                        enabled.clear();
                    }
                    for (JsonElement entry : GsonHelper.m_13933_((JsonObject)definition, (String)"entries")) {
                        enabled.add(ResourceLocation.parse((String)entry.getAsString()));
                    }
                }
                finally {
                    if (reader == null) continue;
                    reader.close();
                }
            }
            catch (IOException | RuntimeException exception) {}
        }
        return enabled;
    }

    private static ResourceLocation table(JsonObject definition) {
        ResourceLocation table = null;
        block8: for (JsonElement entry : GsonHelper.m_13933_((JsonObject)definition, (String)"conditions")) {
            JsonObject condition = entry.getAsJsonObject();
            switch (ResourceLocation.parse((String)GsonHelper.m_13906_((JsonObject)condition, (String)"condition")).toString()) {
                case "forge:loot_table_id": {
                    ResourceLocation target = ResourceLocation.parse((String)GsonHelper.m_13906_((JsonObject)condition, (String)"loot_table_id"));
                    if (table != null && !table.equals((Object)target)) {
                        return null;
                    }
                    table = target;
                    continue block8;
                }
                case "minecraft:random_chance": {
                    if (GsonHelper.m_13915_((JsonObject)condition, (String)"chance") > 0.0f) continue block8;
                    return null;
                }
            }
            return null;
        }
        return table;
    }
}

