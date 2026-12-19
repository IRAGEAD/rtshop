/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.core.registries.Registries
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.server.level.ServerLevel
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.entity.Entity
 *  net.minecraft.world.entity.EntityType
 *  net.minecraft.world.entity.TraceableEntity
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.level.Level
 *  net.minecraftforge.event.entity.EntityJoinLevelEvent
 *  net.minecraftforge.event.entity.EntityTravelToDimensionEvent
 *  net.minecraftforge.event.entity.player.PlayerEvent$PlayerLoggedOutEvent
 *  net.minecraftforge.event.server.ServerStoppingEvent
 *  net.minecraftforge.eventbus.api.EventPriority
 *  net.minecraftforge.eventbus.api.SubscribeEvent
 *  net.minecraftforge.fml.common.Mod$EventBusSubscriber
 */
package com.pla.spiral_abyss.forge.event;

import com.pla.spiral_abyss.encounter.PlayerSpellSummons;
import com.pla.spiral_abyss.world.AbyssDimension;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="spiral_abyss")
public final class IronPlayerSpells {
    private static final ThreadLocal<ServerPlayer> CASTING = new ThreadLocal();
    private static final TagKey<EntityType<?>> SUMMONS = TagKey.m_203882_((ResourceKey)Registries.f_256939_, (ResourceLocation)new ResourceLocation("irons_spellbooks", "summons"));
    private static final ResourceLocation FROZEN_HUMANOID = new ResourceLocation("irons_spellbooks", "frozen_humanoid");

    private IronPlayerSpells() {
    }

    public static void duringCast(ServerPlayer player, Runnable cast) {
        ServerPlayer previous = CASTING.get();
        CASTING.set(player);
        try {
            cast.run();
        }
        finally {
            if (previous == null) {
                CASTING.remove();
            } else {
                CASTING.set(previous);
            }
        }
    }

    @SubscribeEvent
    public static void summonTravel(EntityTravelToDimensionEvent event) {
        ServerLevel level;
        Entity entity = event.getEntity();
        Level level2 = entity.m_9236_();
        if (level2 instanceof ServerLevel && (level = (ServerLevel)level2).m_46472_().equals(AbyssDimension.LEVEL) && !event.getDimension().equals(AbyssDimension.LEVEL) && PlayerSpellSummons.marked(entity)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        TraceableEntity traceable;
        Entity owner;
        ServerLevel level;
        Level level2 = event.getLevel();
        if (!(level2 instanceof ServerLevel) || !(level = (ServerLevel)level2).m_46472_().equals(AbyssDimension.LEVEL) || event.loadedFromDisk()) {
            return;
        }
        ServerPlayer caster = CASTING.get();
        Entity entity = event.getEntity();
        boolean spellEffect = entity.getClass().getName().startsWith("io.redspace.ironsspellbooks.entity.spells.");
        if (entity instanceof TraceableEntity && (owner = (traceable = (TraceableEntity)entity).m_19749_()) != null) {
            if (owner == caster || spellEffect && owner instanceof ServerPlayer || PlayerSpellSummons.marked(owner)) {
                PlayerSpellSummons.assigned(entity, owner);
            }
            return;
        }
        if (caster != null && caster.m_9236_() == level && (spellEffect || entity.m_6095_().m_204039_(SUMMONS) || FROZEN_HUMANOID.equals((Object)EntityType.m_20613_((EntityType)entity.m_6095_())) || entity.m_6095_() == EntityType.f_20465_)) {
            PlayerSpellSummons.assigned(entity, (Entity)caster);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ServerPlayer player;
        Player player2 = event.getEntity();
        if (player2 instanceof ServerPlayer && (player = (ServerPlayer)player2).m_9236_().m_46472_().equals(AbyssDimension.LEVEL)) {
            PlayerSpellSummons.discardOwned(player.m_284548_(), player.m_20148_());
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        ServerLevel level = event.getServer().m_129880_(AbyssDimension.LEVEL);
        if (level != null) {
            PlayerSpellSummons.discardOwned(level, null);
        }
    }
}

