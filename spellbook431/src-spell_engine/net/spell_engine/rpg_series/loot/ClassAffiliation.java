/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.server.MinecraftServer
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.item.Item
 *  net.minecraft.world.level.storage.loot.LootContext
 *  net.minecraft.world.level.storage.loot.parameters.LootContextParams
 *  net.minecraft.world.scores.Team
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.loot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.scores.Team;
import net.spell_engine.internals.container.SpellContainerSource;
import net.spell_engine.rpg_series.tags.RPGSeriesItemTags;
import org.jetbrains.annotations.Nullable;

public class ClassAffiliation {
    public static final Resolver SPELL_BOOK_RESOLVER;
    public static Resolver resolver;
    private static final Map<LootContext, Set<TagKey<Item>>> CACHE_SELF;
    private static final Map<LootContext, Set<TagKey<Item>>> CACHE_TEAM;

    public static Set<TagKey<Item>> resolve(LootContext context, boolean includeTeam) {
        Map<LootContext, Set<TagKey<Item>>> cache = includeTeam ? CACHE_TEAM : CACHE_SELF;
        Set<TagKey<Item>> cached = cache.get(context);
        if (cached != null) {
            return cached;
        }
        Player looter = ClassAffiliation.looter(context);
        Set<TagKey<Item>> result = looter != null ? ClassAffiliation.of(looter, includeTeam) : Set.of();
        cache.put(context, result);
        return result;
    }

    @Nullable
    private static Player looter(LootContext context) {
        Object object = context.m_78953_(LootContextParams.f_81455_);
        if (object instanceof Player) {
            Player player = (Player)object;
            return player;
        }
        Player killer = (Player)context.m_78953_(LootContextParams.f_81456_);
        if (killer != null) {
            return killer;
        }
        Object object2 = context.m_78953_(LootContextParams.f_81458_);
        if (object2 instanceof Player) {
            Player player = (Player)object2;
            return player;
        }
        return null;
    }

    public static Set<TagKey<Item>> of(Player player, boolean includeTeam) {
        LinkedHashSet<TagKey<Item>> tags = new LinkedHashSet<TagKey<Item>>();
        ClassAffiliation.collect(player, tags);
        Team team = includeTeam ? player.m_5647_() : null;
        MinecraftServer server = player.m_20194_();
        if (team != null && server != null) {
            for (String name : team.m_6809_()) {
                ServerPlayer member = server.m_6846_().m_11255_(name);
                if (member == null || member == player) continue;
                ClassAffiliation.collect((Player)member, tags);
            }
        }
        return tags;
    }

    private static void collect(Player player, Set<TagKey<Item>> tags) {
        Collection<TagKey<Item>> resolved = resolver.resolve(player);
        if (resolved != null) {
            tags.addAll(resolved);
        }
    }

    private static Collection<TagKey<Item>> fromSpellBooks(Player player) {
        ArrayList<TagKey<Item>> tags = new ArrayList<TagKey<Item>>();
        for (SpellContainerSource.SourcedContainer source : SpellContainerSource.getSpellsOf(player).sources()) {
            TagKey<Item> tag;
            ResourceLocation poolId;
            String pool = source.container().pool();
            if (pool == null || pool.isEmpty() || (poolId = ResourceLocation.m_135820_((String)(pool.startsWith("#") ? pool.substring(1) : pool))) == null || (tag = RPGSeriesItemTags.LootAffiliation.get(poolId)) == null) continue;
            tags.add(tag);
        }
        return tags;
    }

    static {
        resolver = SPELL_BOOK_RESOLVER = ClassAffiliation::fromSpellBooks;
        CACHE_SELF = Collections.synchronizedMap(new WeakHashMap());
        CACHE_TEAM = Collections.synchronizedMap(new WeakHashMap());
    }

    @FunctionalInterface
    public static interface Resolver {
        public Collection<TagKey<Item>> resolve(Player var1);
    }
}

