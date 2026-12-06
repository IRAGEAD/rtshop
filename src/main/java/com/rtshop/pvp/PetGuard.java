package com.rtshop.pvp;

import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 3.86 (사용자 11-29 M-63 "다른 사람의 펫을 공격하지 못하도록(서로 pvp를 허용한 경우 제외), 서로 허용한 경우에도 펫이 죽지는 않도록, 빈사상태로 만들기").
 * <ul>
 * <li>펫 = 주인이 있는 길들인 동물 · 탈것 (OwnableEntity, 몬스터 · 소환수는 아님).</li>
 * <li>플레이어(직접 · 화살 · 마법 · 그 사람의 펫)가 남의 펫을 때리면: 때리는 사람과 펫의 주인이 둘 다 PvP 를 켜고 PvP 가 되는 곳에 있을 때만 맞는다
 *     (주인이 접속해 있지 않으면 맞지 않는다). 주인이 제 펫을 때리는 것은 그대로.</li>
 * <li>그렇게 맞다가 남의 손에 죽을 때: 죽지 않고 체력 1 로 petDownSeconds 초 동안 빈사 상태 — 움직이지 못하고(앉힘 · 구속) 아무것에도 더 맞지 않는다.
 *     그 뒤 일어나 잠깐 재생 효과를 받는다.</li>
 * </ul>
 * 3.94.20 (OP-1, 사용자 12-06 11:54 "내 공격에는 내 말, 펫 등이 데미지를 입지 않도록 해줘."): 주인의 공격(직접 · 화살 · 주문 · 기술 · 그 사람의 펫)은
 * 제 펫 · 말 · 탈것에 들어가지 않는다 ({@link #ownCompanion}). 교배로 내 것이 된 소 · 돼지 같은 가축은 그대로 잡을 수 있다.
 * pvp.json: petGuard · petDownSeconds · ownPetSafe.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PetGuard {
    private PetGuard() {
    }

    /** 빈사 상태가 끝나는 서버 틱 (엔티티의 영구 자료). */
    public static final String DOWN_TAG = "rtshop_downed_until";
    private static final Map<UUID, Long> LAST_WARN = new ConcurrentHashMap<>();
    /** 점검용: 마지막으로 막은 · 쓰러뜨린 횟수. */
    public static volatile int blockedForTest, downedForTest, ownBlockedForTest;

    /**
     * 3.94.20 (OP-1): 주인의 공격에서 지킬 펫 · 탈것인가 — 길들인 동물, 말 종류(교배로 내 것이 된 망아지도), 펫 소환권으로 부른 것(Fantasy Mounts 등),
     * 주인이 적힌 그 밖의 생물(OwnableEntity), 안장을 얹은 탈것(돼지 · 스트라이더). 교배로 내 것이 된 소 · 돼지 · 닭 같은 가축은 아니다 (잡아먹을 수 있게).
     * 주인이 누구인지는 {@link com.rtshop.land.Mounts#ownerOf} 로 따로 본다.
     */
    public static boolean companion(LivingEntity e) {
        if (e == null || e instanceof Player) return false;
        if (e instanceof TamableAnimal t) return t.isTame();
        if (e instanceof net.minecraft.world.entity.animal.horse.AbstractHorse) return true;
        if (e.getTags().contains(com.rtshop.item.PetSummonItem.PET_TAG)) return true;
        try {
            if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) return true;
        } catch (Throwable ignored) {
        }
        return e instanceof net.minecraft.world.entity.Saddleable s && s.isSaddled();
    }

    /** 3.94.20 (OP-1): 이 사람이 제 펫 · 말 · 탈것을 때리는가 (그러면 맞지 않는다). */
    public static boolean ownCompanion(ServerPlayer attacker, LivingEntity victim) {
        if (attacker == null || !PvpConfig.get().ownPetSafe || !companion(victim)) return false;
        try {
            return attacker.getUUID().equals(com.rtshop.land.Mounts.ownerOf(victim));
        } catch (Throwable t) {
            return false;
        }
    }

    /** 주인이 있는 펫인가 (몬스터 · 소환수 · 플레이어는 아니다). */
    public static boolean pet(Entity e) {
        if (!(e instanceof LivingEntity) || e instanceof Player) return false;
        // 3.94.10 (MT-2 검토): 몬스터 종류라도 길들인 것(Quark 의 폭스하운드 — 펫 뽑기에 있음)은 펫이다 (빈사 · 남이 못 때림)
        if (e instanceof Enemy && !tamedEnemy(e)) return false;
        if (!(e instanceof OwnableEntity o)) return false;
        try {
            if (o.getOwnerUUID() == null) return false;
        } catch (Throwable t) {
            return false;
        }
        return !e.getClass().getName().toLowerCase(java.util.Locale.ROOT).contains("summon");
    }

    /** 몬스터 종류(Enemy)지만 길들여 주인이 있는가 (Quark 의 폭스하운드처럼 늑대에서 나온 펫). */
    public static boolean tamedEnemy(Entity e) {
        try {
            return e instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame() && t.getOwnerUUID() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static UUID owner(Entity e) {
        try {
            return e instanceof OwnableEntity o ? o.getOwnerUUID() : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean downed(Entity e) {
        return e != null && e.getPersistentData().getLong(DOWN_TAG) > currentTick(e);
    }

    private static long currentTick(Entity e) {
        MinecraftServer s = e.getServer();
        return s == null ? 0 : s.getTickCount();
    }

    /** 이 사람이 이 펫을 때려도 되는가: 때려도 되면 null, 아니면 까닭의 번역 키. */
    public static String denyReason(ServerPlayer attacker, LivingEntity pet) {
        PvpConfig cfg = PvpConfig.get();
        if (!cfg.enabled || !cfg.petGuard || !pet(pet)) return null;
        UUID ownerId = owner(pet);
        if (ownerId == null || ownerId.equals(attacker.getUUID())) return null;   // 제 펫은 그대로
        if (downed(pet)) return "rtshop.pet.downed_hit";
        ServerPlayer o = attacker.getServer() == null ? null : attacker.getServer().getPlayerList().getPlayer(ownerId);
        if (o == null) return "rtshop.pet.protected";
        // 펫이 선 자리도 PvP 가 되는 곳이어야 한다 (마을 안의 펫은 언제나 안전)
        if (pet.level() instanceof ServerLevel sl && !Pvp.capable(Pvp.area(sl, pet.getX(), pet.getZ()))) return "rtshop.pet.protected";
        return Pvp.denyReason(attacker, o) == null ? null : "rtshop.pet.protected";
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        try {
            onAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetGuard.onAttack", rtshop$t);
        }
    }

    private static void onAttack$safe(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim instanceof Player) return;
        if (downed(victim)) {
            event.setCanceled(true);   // 빈사 상태: 아무것에도 더 맞지 않는다
            return;
        }
        ServerPlayer attacker = Pvp.attackerOf(event.getSource(), victim.getServer());
        if (ownCompanion(attacker, victim)) {   // 3.94.20 (OP-1): 내 공격(칼 · 활 · 주문 · 기술 · 내 펫의 공격)에 내 펫 · 말 · 탈것은 맞지 않는다
            event.setCanceled(true);
            ownBlockedForTest++;
            return;
        }
        if (!pet(victim)) return;
        if (attacker == null || attacker instanceof FakePlayer) return;
        String why = denyReason(attacker, victim);
        if (why == null) return;
        event.setCanceled(true);
        blockedForTest++;
        long now = System.currentTimeMillis();
        Long last = LAST_WARN.get(attacker.getUUID());
        if (last == null || now - last > 1500) {
            LAST_WARN.put(attacker.getUUID(), now);
            com.rtshop.notice.Notice.send(attacker, Component.translatable(why).withStyle(ChatFormatting.RED), true);
        }
    }

    /** 남의 손에 죽으려는 펫: 죽지 않고 빈사 상태로. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetGuard.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent event) {
        LivingEntity pet = event.getEntity();
        if (pet.level().isClientSide() || !pet(pet)) return;
        PvpConfig cfg = PvpConfig.get();
        if (!cfg.enabled || !cfg.petGuard) return;
        ServerPlayer attacker = Pvp.attackerOf(event.getSource(), pet.getServer());
        if (attacker == null) return;
        UUID ownerId = owner(pet);
        if (ownerId == null || ownerId.equals(attacker.getUUID())) return;
        event.setCanceled(true);
        down(pet, cfg.petDownSeconds);
        com.rtshop.notice.Notice.send(attacker, Component.translatable("rtshop.pet.downed_attacker", pet.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
        ServerPlayer o = pet.getServer() == null ? null : pet.getServer().getPlayerList().getPlayer(ownerId);
        if (o != null) {
            com.rtshop.notice.Notice.send(o, Component.translatable("rtshop.pet.downed_owner", pet.getDisplayName(), cfg.petDownSeconds).withStyle(ChatFormatting.RED));
        }
    }

    /** 빈사 상태로: 체력 1, 앉힘 · 구속 · 나약함, petDownSeconds 동안 더 맞지 않는다. */
    public static void down(LivingEntity pet, int seconds) {
        pet.setHealth(1.0F);
        pet.clearFire();
        CompoundTag d = pet.getPersistentData();
        d.putLong(DOWN_TAG, currentTick(pet) + seconds * 20L);
        int t = seconds * 20;
        pet.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, t, 6, false, false, true));
        pet.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, t, 9, false, false, true));
        if (pet instanceof TamableAnimal ta) {
            try {
                ta.setOrderedToSit(true);
                ta.setInSittingPose(true);
            } catch (Throwable ignored) {
            }
        }
        if (pet instanceof net.minecraft.world.entity.Mob m) m.setTarget(null);
        downedForTest++;
    }

    /** 빈사 상태가 끝난 펫을 일으킨다 (1초마다, 플레이어 곁의 것만). */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        try {
            onTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PetGuard.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 20 != 7) return;
        long now = event.getServer().getTickCount();
        try {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                for (ServerPlayer p : level.players()) {
                    for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(64), x -> x.getPersistentData().contains(DOWN_TAG))) {
                        long until = e.getPersistentData().getLong(DOWN_TAG);
                        if (until > now) continue;
                        e.getPersistentData().remove(DOWN_TAG);
                        if (e instanceof LivingEntity le && le.isAlive()) {
                            le.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                            le.removeEffect(MobEffects.WEAKNESS);
                            le.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }
}
