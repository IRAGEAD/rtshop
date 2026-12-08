package com.rtshop.farm;

import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.0.0 (사용자 12-08 14:35 농부 땅 「구획 2개까지 + 씨앗은 농경지에만」): 작물은 농경지에만 심는다.
 * 농경지 = 구획 토지 (초보 농지 · 성 안 구획 · 운영자가 만든 구획), 상점 토지는 빼고. 들판 · 토지 문서 땅 · 마을에는 심을 수 없다 —
 * 그래야 구획 수를 막은 것이 뜻이 있다 (전에는 들판 어디에나 밭을 만들 수 있었다).
 * 막는 곳: 씨앗을 놓을 때(FarmEvents.onPlaceFarmland, 가장 먼저) · 오른쪽 클릭 수확 뒤 다시 심기(FarmEvents.harvestOne). 이미 심긴 작물은 그대로 자란다.
 */
public final class Farmland {
    private Farmland() {
    }

    /** 점검용: 앞선 점검들(가짜 플레이어 · 화면 시험의 실제 플레이어)은 들판에 작물을 심는다. Test400Land 는 끄고 본다. */
    public static volatile boolean exemptForTest;
    private static final Map<UUID, Long> LAST_MSG = new ConcurrentHashMap<>();

    /** 이 사람에게 규칙이 걸리는가 (설정이 켜져 있고, 창작 모드가 아님). */
    public static boolean applies(Player p) {
        return p != null && !p.isCreative() && !p.isSpectator() && !exemptForTest && FarmConfig.get().seedsOnlyOnFarmland;
    }

    /** 이 자리가 농경지(상점 토지가 아닌 구획 토지) 안인가. */
    public static boolean isFarmland(ServerLevel level, BlockPos pos) {
        LandData.Land l = LandData.get(level.getServer()).landAt(LandManager.dim(level), pos);
        return l != null && l.plot && !l.shopLot;
    }

    /** 이 사람이 이 자리에 작물을 심을 수 있는가 (규칙이 걸리지 않으면 언제나). */
    public static boolean canPlant(Player p, ServerLevel level, BlockPos pos) {
        return !applies(p) || isFarmland(level, pos);
    }

    /** 막았음을 알린다 (2초에 한 번). */
    public static void tell(ServerPlayer p, String key) {
        long now = p.level().getGameTime();
        Long last = LAST_MSG.get(p.getUUID());
        if (last != null && now - last < 40 && now >= last) return;
        LAST_MSG.put(p.getUUID(), now);
        com.rtshop.notice.Notice.send(p, Component.translatable(key).withStyle(ChatFormatting.RED), true);
    }
}
