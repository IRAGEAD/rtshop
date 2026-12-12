/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.nbt.CompoundTag
 *  net.minecraft.server.level.ServerLevel
 *  net.minecraft.server.level.ServerPlayer
 *  net.minecraft.world.entity.Entity
 *  net.minecraft.world.level.Level
 */
package com.pla.spiral_abyss.encounter;

import com.pla.spiral_abyss.platform.AbyssPlatform;
import com.pla.spiral_abyss.world.AbyssDimension;
import com.pla.spiral_abyss.world.AbyssParties;
import com.pla.spiral_abyss.world.ArenaSession;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public final class PlayerSpellSummons {
    private static final String OWNER = "spiral_abyss_spell_player";
    private static final String VISIT = "spiral_abyss_spell_visit";

    private PlayerSpellSummons() {
    }

    public static void assigned(Entity summon, Entity owner) {
        ServerLevel level;
        Level level2 = summon.m_9236_();
        if (!(level2 instanceof ServerLevel) || !(level = (ServerLevel)level2).m_46472_().equals(AbyssDimension.LEVEL)) {
            return;
        }
        CompoundTag data = AbyssPlatform.data(summon);
        if (owner != null && owner.m_9236_() == level) {
            if (owner instanceof ServerPlayer) {
                ServerPlayer player = (ServerPlayer)owner;
                ArenaSession session = AbyssParties.get(level.m_7654_()).sessionFor(player);
                if (session != null) {
                    data.m_128362_(OWNER, player.m_20148_());
                    data.m_128362_(VISIT, session.summonVisit(player.m_20148_()));
                    return;
                }
            } else if (PlayerSpellSummons.marked(owner) && AbyssPlatform.data(owner).m_128403_(VISIT)) {
                CompoundTag parent = AbyssPlatform.data(owner);
                data.m_128362_(OWNER, parent.m_128342_(OWNER));
                data.m_128362_(VISIT, parent.m_128342_(VISIT));
                return;
            }
        }
        data.m_128473_(OWNER);
        data.m_128473_(VISIT);
    }

    public static boolean marked(Entity entity) {
        return AbyssPlatform.data(entity).m_128403_(OWNER);
    }

    public static boolean stale(Entity entity, AbyssParties parties) {
        if (!PlayerSpellSummons.marked(entity)) {
            return false;
        }
        CompoundTag data = AbyssPlatform.data(entity);
        ServerPlayer owner = entity.m_20194_().m_6846_().m_11259_(data.m_128342_(OWNER));
        ArenaSession session = owner == null ? null : parties.sessionFor(owner);
        return session == null || !data.m_128403_(VISIT) || !session.hasSummonVisit(owner.m_20148_(), data.m_128342_(VISIT));
    }

    public static void discardOwned(ServerLevel level, UUID owner) {
        ArrayList<Entity> remove = new ArrayList<Entity>();
        for (Entity entity : level.m_8583_()) {
            if (!PlayerSpellSummons.marked(entity) || owner != null && !owner.equals(AbyssPlatform.data(entity).m_128342_(OWNER))) continue;
            remove.add(entity);
        }
        remove.forEach(Entity::m_146870_);
    }
}

