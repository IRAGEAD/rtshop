package com.rtshop.land;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * 3.94.7 (TP-1 · TP-2, 사용자 12-03 02:33 "마을 내에서도 kaleidoscope tavern의 쉐이커나 병 등을 설치하여 이용할 수 있도록" ·
 * 02:40 "마을 내에서 starcatcher 모드의 tackle box도 설치할 수 있도록"): 마을(성 영역, 산 토지 밖)에 OP 가 아닌 사람이 놓은 블록
 * (land.json castleZonePlaceable)의 자리와 놓은 사람. 놓은 사람은 그 블록을 다시 부술(집을) 수 있고, 보관함이라도 열 수 있다.
 * 남은 쓰기만 castleZoneUsable(Storage) 대로 (Tavern 은 누구나, 태클 박스는 놓은 사람만). 파일: world/data/rtshop_zone_placed.dat
 */
public final class ZonePlaced extends SavedData {
    private static final String NAME = "rtshop_zone_placed";

    /** "차원|x|y|z" → 놓은 사람. */
    private final Map<String, UUID> placed = new HashMap<>();

    public static ZonePlaced get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(ZonePlaced::load, ZonePlaced::new, NAME);
    }

    static String key(ServerLevel level, BlockPos p) {
        return level.dimension().location() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ();
    }

    /** 이 자리에 블록을 놓은 사람 (적어 둔 것이 없으면 null). */
    public UUID owner(ServerLevel level, BlockPos p) {
        return placed.get(key(level, p));
    }

    public boolean ownedBy(ServerLevel level, BlockPos p, UUID who) {
        return who != null && who.equals(owner(level, p));
    }

    public void put(ServerLevel level, BlockPos p, UUID who) {
        placed.put(key(level, p), who);
        setDirty();
    }

    public void forget(ServerLevel level, BlockPos p) {
        if (placed.remove(key(level, p)) != null) setDirty();
    }

    /**
     * 이 사람이 마을에 놓아 둔 수. 불러와져 있는 자리의 블록이 이제 놓을 수 있는 블록이 아니면(손으로 집었거나 다른 블록이 됨) 그 기록은 지운다.
     */
    public int count(MinecraftServer server, UUID who) {
        int n = 0;
        Iterator<Map.Entry<String, UUID>> it = placed.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, UUID> e = it.next();
            if (!who.equals(e.getValue())) continue;
            if (stale(server, e.getKey())) {
                it.remove();
                setDirty();
                continue;
            }
            n++;
        }
        return n;
    }

    private static boolean stale(MinecraftServer server, String key) {
        try {
            String[] s = key.split("\\|");
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(s[0]);
            if (rl == null) return true;
            ServerLevel level = server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, rl));
            if (level == null) return true;
            BlockPos p = new BlockPos(Integer.parseInt(s[1]), Integer.parseInt(s[2]), Integer.parseInt(s[3]));
            if (!level.isLoaded(p)) return false;
            return !LandEvents.zonePlaceBlock(level.getBlockState(p));
        } catch (Throwable t) {
            return true;
        }
    }

    /** 점검용: 모든 기록의 수. */
    public int size() {
        return placed.size();
    }

    public static ZonePlaced load(CompoundTag tag) {
        ZonePlaced d = new ZonePlaced();
        ListTag list = tag.getList("placed", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            if (!c.hasUUID("o") || !c.contains("k")) continue;
            d.placed.put(c.getString("k"), c.getUUID("o"));
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<String, UUID> e : placed.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("k", e.getKey());
            c.putUUID("o", e.getValue());
            list.add(c);
        }
        tag.put("placed", list);
        return tag;
    }
}
