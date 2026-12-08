package com.rtshop.growth;

import com.rtshop.RtShop;
import com.rtshop.job.JobConfig;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 4.2.0 검사 줄의 전직 능력 (고른 세기 「보통」 · 12-09 견주기 「가」로 소드마스터 연쇄 치명 2초 → 1.5초):
 * 블레이드 「튕겨내기」 — 근접 공격을 맞기 0.25초 안에 검을 휘둘렀으면 그 피해 −60%, 그 몹은 1초 비틀거리고 다음 한 번은 +40% (휘두름 하나가 여는 틈은 1초에 한 번 —
 * 계속 누르기만 해서는 늘 막지 못함) · 소드마스터 「일섬」 — 치명 피해 +25% (Promotion.bonus) · 치명타 뒤 1.5초 안의 다음 공격도 치명 (그것은 다시 잇지 않음) ·
 * 듀얼리스트 「연격」 — 검으로 같은 몹을 3초 안에 다시 맞힐 때마다 공격 속도 +5% (최대 5겹, 3초 쉬면 사라짐).
 * 의뢰를 위한 셈: 치명타로 잡기 (QuestActs.withOk "crit") · 이어 때리기 (2b 의뢰의 목표 rtshop:combo_hit 를 여기서 올림).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PromoAbilities {
    private PromoAbilities() {
    }

    public static final int PARRY_TICKS = 5, PARRY_GAP = 20, COUNTER_TICKS = 60, DAZE_TICKS = 20;
    public static final double PARRY_CUT = 0.60, COUNTER_MUL = 1.40;
    public static final int CHAIN_TICKS = 30;
    public static final int COMBO_TICKS = 60, COMBO_MAX = 5;
    public static final double COMBO_SPEED = 0.05;
    public static final String COMBO_TARGET = "rtshop:combo_hit";
    private static final UUID DUELIST_SPEED = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e10");
    private static final String NBT_COUNTER = "rtshop_parried_by", NBT_COUNTER_UNTIL = "rtshop_parried_until";

    private static final class State {
        long window = -999, lastWindowStart = -999;
        boolean wasSwinging;
        int lastSwingTime;
        long critAt = -999, chainUntil = -999;
        boolean chainUsed = true;
        UUID comboTarget;
        long comboAt = -999;
        int stacks;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private static State st(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    private static long time(ServerPlayer p) {
        return p.level().getGameTime();
    }

    /** 검을 들었는가 — 무기의 종류만 본다 (바닐라 · 뽑기 고급 검도 검: 능력은 칼의 쓰임새, 수치 보정은 직업 무기만인 것과 따로 — 시련 장비도 바닐라 검). */
    private static boolean holdsSword(ServerPlayer p) {
        try {
            return "sword".equals(JobConfig.get().baseWeaponType(p.getMainHandItem()));
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 휘두름 (튕겨내기의 틈) · 연격이 사라짐

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoAbilities.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        if (!Promotion.is(p, "swordsman", 1, null)) {
            State s = STATES.get(p.getUUID());
            if (s != null && s.stacks > 0) setStacks(p, s, 0);
            return;
        }
        State s = st(p);
        long t = time(p);
        // 새 휘두름: 휘두르기 시작했거나 휘두르는 중에 다시 휘둘러 swingTime 이 처음으로 돌아갔다
        boolean fresh = p.swinging && (!s.wasSwinging || p.swingTime < s.lastSwingTime);
        s.wasSwinging = p.swinging;
        s.lastSwingTime = p.swingTime;
        if (fresh && t - s.lastWindowStart >= PARRY_GAP) {
            s.window = t;
            s.lastWindowStart = t;
        }
        if (s.stacks > 0 && t - s.comboAt > COMBO_TICKS) setStacks(p, s, 0);
    }

    /** 점검용: 지금 막 휘둘렀다 (튕겨내기의 틈을 연다). */
    public static void swingForTest(ServerPlayer p) {
        State s = st(p);
        long t = time(p);
        s.window = t;
        s.lastWindowStart = t;
    }

    public static boolean windowOpen(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && time(p) - s.window <= PARRY_TICKS;
    }

    // ------------------------------------------------------------------ 맞을 때 (튕겨내기) · 때릴 때 (반격 · 연격 · 이어 때리기)

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoAbilities.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getAmount() <= 0) return;
        Entity attacker = event.getSource().getEntity();
        Entity direct = event.getSource().getDirectEntity();
        // 블레이드: 근접 공격(때린 몹이 바로 때림)을 휘두른 틈에 맞으면 튕겨냄
        if (victim instanceof ServerPlayer p && attacker instanceof Mob mob && direct == mob && holdsSword(p) && Promotion.is(p, "swordsman", 1, null) && windowOpen(p)) {
            event.setAmount((float) (event.getAmount() * (1.0 - PARRY_CUT)));
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, DAZE_TICKS, 3, false, true));
            mob.getPersistentData().putUUID(NBT_COUNTER, p.getUUID());
            mob.getPersistentData().putLong(NBT_COUNTER_UNTIL, time(p) + COUNTER_TICKS);
            State s = st(p);
            s.window = -999;   // 한 틈으로 한 번
            ServerLevel level = p.serverLevel();
            level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.5F);
            level.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + mob.getBbHeight() * 0.7, mob.getZ(), 8, 0.3, 0.3, 0.3, 0.1);
            parriesForTest++;
            return;
        }
        if (!(attacker instanceof ServerPlayer p) || direct != p) return;
        // 반격: 튕겨낸 몹의 다음 한 번
        if (victim.getPersistentData().hasUUID(NBT_COUNTER) && p.getUUID().equals(victim.getPersistentData().getUUID(NBT_COUNTER))) {
            if (time(p) <= victim.getPersistentData().getLong(NBT_COUNTER_UNTIL)) event.setAmount((float) (event.getAmount() * COUNTER_MUL));
            victim.getPersistentData().remove(NBT_COUNTER);
            victim.getPersistentData().remove(NBT_COUNTER_UNTIL);
        }
        // 이어 때리기: 검으로 같은 몹을 3초 안에 다시 (듀얼리스트 연격 · 2b 의뢰의 셈)
        boolean duelist = Promotion.is(p, "swordsman", 2, "b");
        boolean counting = QuestManager.isActive(p, Promotion.questId("swordsman", "2b"));
        if (!duelist && !counting || !holdsSword(p)) return;
        State s = st(p);
        long t = time(p);
        boolean combo = victim.getUUID().equals(s.comboTarget) && t - s.comboAt <= COMBO_TICKS;
        s.comboTarget = victim.getUUID();
        s.comboAt = t;
        if (duelist) setStacks(p, s, combo ? Math.min(COMBO_MAX, s.stacks + 1) : 0);
        if (combo && counting) comboHit(p);
    }

    /** 2b 의뢰의 「이어 때리기」 목표를 하나 올린다. */
    private static void comboHit(ServerPlayer p) {
        String id = Promotion.questId("swordsman", "2b");
        QuestDef q = QuestManager.loaded().quests.get(id);
        int[] pg = QuestManager.progressOf(p, id);
        if (q == null || pg == null) return;
        for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            if (ob.type == QuestDef.Type.KILL && COMBO_TARGET.equals(ob.target) && pg[i] < ob.count) {
                pg[i]++;
                QuestManager.touched(p, q, pg);
                return;
            }
        }
    }

    private static void setStacks(ServerPlayer p, State s, int n) {
        if (s.stacks == n) return;
        s.stacks = n;
        AttributeInstance a = p.getAttribute(Attributes.ATTACK_SPEED);
        if (a == null) return;
        a.removeModifier(DUELIST_SPEED);
        if (n > 0) a.addTransientModifier(new AttributeModifier(DUELIST_SPEED, "rtshop duelist combo", COMBO_SPEED * n, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    public static int stacksForTest(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? 0 : s.stacks;
    }

    public static int parriesForTest;

    // ------------------------------------------------------------------ 치명타 (일섬 · 치명타로 잡기)

    /** 소드마스터: 치명타 뒤 1.5초 안의 다음 공격을 치명으로 (JobPassives.onCrit 의 치명 피해 % 보다 먼저). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCrit(CriticalHitEvent event) {
        try {
            onCrit$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoAbilities.onCrit", rtshop$t);
        }
    }

    private static void onCrit$safe(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !Promotion.is(p, "swordsman", 2, "a") || !holdsSword(p)) return;
        State s = st(p);
        boolean natural = event.isVanillaCritical() && event.getResult() != Event.Result.DENY;
        if (!natural && !s.chainUsed && time(p) <= s.chainUntil) {
            event.setResult(Event.Result.ALLOW);
            event.setDamageModifier(Math.max(event.getDamageModifier(), 1.5F));
            s.chainUsed = true;
            chainsForTest++;
        } else if (natural) {
            s.chainUntil = time(p) + CHAIN_TICKS;
            s.chainUsed = false;
        }
    }

    public static int chainsForTest;

    /** 치명타가 났는가를 적는다 (모든 사람 — 「치명타로 잡기」 셈). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onCritDone(CriticalHitEvent event) {
        try {
            onCritDone$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoAbilities.onCritDone", rtshop$t);
        }
    }

    private static void onCritDone$safe(CriticalHitEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        boolean crit = event.getResult() == Event.Result.ALLOW || event.isVanillaCritical() && event.getResult() != Event.Result.DENY;
        if (crit) st(p).critAt = time(p);
    }

    /** 이번 틱에 (또는 바로 전 틱에) 치명타를 냈는가 — QuestActs.withOk "crit". */
    public static boolean critNow(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && time(p) - s.critAt <= 1;
    }

    public static void critForTest(ServerPlayer p) {
        st(p).critAt = time(p);
    }

    public static void forget(UUID id) {
        STATES.remove(id);
    }
}
