package com.rtshop.test;

import com.rtshop.rules.EnchantRules;
import com.rtshop.rules.VillagerSafety;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * 4.9.4 자체 점검 (서버) — 12-12 오후 「니코와 상호작용 했을 때 크래시」 · 「같은 오류들이 더 있는지 확인하고, 앞으로 절대 발생하지 않도록」:
 * 모드팩 18 에서 어부 마스터의 「마을 종류별 보트」 거래를 만들 때 Fabric API 조각의 깨진 믹스인이 InjectionError 를 냈다 (게임 쪽에서 니코를 우클릭할 때 꺼짐).
 * 게임 쪽 점검은 ClientCamTest (5레벨 어부를 게임 쪽에서 직접 상호작용).
 */
final class Test494 {
    private Test494() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.4 (12-12 afternoon: no crash from villager trades — Nico; the talk camera never buried in a block)");
        ServerPlayer p = server.getPlayerList().getPlayers().isEmpty() ? null : server.getPlayerList().getPlayers().get(0);
        double x = p != null ? p.getX() + 3 : 0.5, y = p != null ? p.getY() : 100, z = p != null ? p.getZ() + 3 : 0.5;
        npcTrades(level, x, y, z);
        plainFisherman(level, x, y, z);
        brokenListing(level, x, y, z);
    }

    private static Villager villager(ServerLevel level, double x, double y, double z, String tag) {
        Villager v = EntityType.VILLAGER.create(level);
        if (v == null) return null;
        v.moveTo(x, y, z, 0F, 0F);
        v.setNoAi(true);
        v.setSilent(true);
        v.setInvulnerable(true);
        v.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.FISHERMAN, 5));
        if (tag != null) v.addTag(tag);
        return v;
    }

    /** RT Shop NPC (5레벨 어부 = 니코 · 수산물 상인 · 오스카) 는 서버에서도 거래 목록을 만들지 않는다 — 상호작용 · 저장 때 모두. */
    private static void npcTrades(ServerLevel level, double x, double y, double z) {
        Villager v = villager(level, x, y, z, "rtshop_quest_test_nico");
        String err = "";
        boolean empty = false, noTag = false;
        int before = VillagerSafety.npcBlockedForTest;
        try {
            if (v != null) {
                empty = v.getOffers().isEmpty();
                CompoundTag tag = new CompoundTag();
                v.saveWithoutId(tag);   // 바닐라는 저장할 때도 getOffers 로 목록을 만든다
                noTag = !tag.contains("Offers");
            }
        } catch (Throwable t) {
            err = t.toString();
        } finally {
            if (v != null) v.discard();
        }
        SelfTest.check("4.9.4 an RT Shop NPC that is a master fisherman (Nico, the fish merchant, Oscar) builds no vanilla trades on the server, neither when talked to nor when saved",
                v != null && empty && noTag && err.isEmpty() && VillagerSafety.npcBlockedForTest > before,
                "villager " + (v != null) + " empty " + empty + " saved without offers " + noTag + " blocked " + (VillagerSafety.npcBlockedForTest - before) + (err.isEmpty() ? "" : " · " + err));
    }

    /** 마을의 진짜 마스터 어부: 「마을 종류별 보트 → 에메랄드」 거래가 같은 내용의 안전한 거래로 바뀌어 그대로 생긴다. */
    private static void plainFisherman(ServerLevel level, double x, double y, double z) {
        VillagerTrades.ItemListing[] master = null;
        try {
            var map = VillagerTrades.TRADES.get(VillagerProfession.FISHERMAN);
            if (map != null) master = map.get(5);
        } catch (Throwable ignored) {
        }
        Villager v = villager(level, x, y, z + 2, null);
        String err = "";
        boolean boat = false;
        int n = 0;
        try {
            if (v != null) {
                MerchantOffers offers = v.getOffers();
                n = offers.size();
                for (MerchantOffer o : offers) {
                    if (o.getBaseCostA().getItem() instanceof BoatItem && o.getResult().is(Items.EMERALD)) boat = true;
                }
            }
        } catch (Throwable t) {
            err = t.toString();
        } finally {
            if (v != null) v.discard();
        }
        // 서버를 켤 때 Forge 가 VillagerTradesEvent 를 보내면 바뀐다 (그 뒤 바닐라 틀이 남아 있지 않아야)
        boolean vanillaLeft = false;
        if (master != null) {
            for (VillagerTrades.ItemListing l : master) {
                if (l != null && l.getClass().getName().endsWith("VillagerTrades$EmeraldsForVillagerTypeItem")) vanillaLeft = true;
            }
        }
        SelfTest.check("4.9.4 a real master fisherman still gets the 'boat of the village's wood for an emerald' trade, made by RT Shop's same-content trade instead of the vanilla one a broken mixin crashed",
                v != null && err.isEmpty() && boat && VillagerSafety.replacedForTest > 0 && !vanillaLeft,
                "offers " + n + " boat " + boat + " replaced " + VillagerSafety.replacedForTest + " vanilla left " + vanillaLeft + (err.isEmpty() ? "" : " · " + err));
        // 같은 내용인지: 평원 주민 → 참나무 보트 1개 · 에메랄드 1개 · 12번 · 경험 30
        MerchantOffer o = null;
        try {
            Villager w = villager(level, x, y, z + 4, null);
            if (w != null) {
                o = new VillagerSafety.TypeItemTrade(java.util.Map.of(VillagerType.PLAINS, Items.OAK_BOAT), 1, 12, 30).getOffer(w, level.random);
                w.discard();
            }
        } catch (Throwable ignored) {
        }
        SelfTest.check("4.9.4 the replacement trade is the same as vanilla's (plains: 1 oak boat → 1 emerald, 12 uses, 30 xp)",
                o != null && o.getBaseCostA().is(Items.OAK_BOAT) && o.getBaseCostA().getCount() == 1 && o.getResult().is(Items.EMERALD) && o.getMaxUses() == 12 && o.getXp() == 30,
                o == null ? "no offer" : o.getBaseCostA() + " → " + o.getResult() + " uses " + o.getMaxUses() + " xp " + o.getXp());
    }

    /** 어떤 모드의 거래 틀이 오류를 내도 (InjectionError 같은 Error 까지) 그 거래만 건너뛰고 서버는 그대로. */
    private static void brokenListing(ServerLevel level, double x, double y, double z) {
        VillagerTrades.ItemListing broken = (trader, random) -> {
            throw new LinkageError("test: a broken mixin in a trade listing");
        };
        VillagerTrades.ItemListing wrapped = EnchantRules.wrap(broken);
        Villager v = villager(level, x, y, z + 6, null);
        int before = VillagerSafety.skippedForTest;
        String err = "";
        MerchantOffer got = null;
        try {
            got = wrapped.getOffer(v, level.random);
        } catch (Throwable t) {
            err = t.toString();
        } finally {
            if (v != null) v.discard();
        }
        SelfTest.check("4.9.4 a trade listing that throws (even an Error like a broken mixin's) is skipped instead of taking the server down",
                err.isEmpty() && got == null && VillagerSafety.skippedForTest == before + 1,
                "skipped " + (VillagerSafety.skippedForTest - before) + (err.isEmpty() ? "" : " · threw " + err));
    }
}
