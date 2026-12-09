package com.rtshop.growth;

import com.rtshop.RtShop;
import com.rtshop.job.JobConfig;
import com.rtshop.quest.QuestDef;
import com.rtshop.quest.QuestManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 4.3.0 파이터 · 가디언 · 헌터 · 소서러 줄의 전직 능력 (plan_promotion_1208.md 8절 「보통」 · 12-09 견주기 「가」로 레인저 연사 −25% → −15%) 과 그 의뢰의 셈.
 * 파이터 「투지」 맞을 때마다 1겹 (6초, 최대 5겹) · 겹마다 공격력 +4% / 버서커 「피의 광기」 체력 반 아래에서 피해 +20% · 준 피해의 10% 흡혈 /
 * 디스트로이어 「대지 가르기」 도끼 · 둔기로 치면 둘레 2칸의 다른 몹에게 그 피해의 40%.
 * 가디언 「굳건한 방패」 막으면 3초 동안 받는 피해 −15% · 밀려나지 않음 / 팔라딘 「수호의 빛」 막을 때 체력 1 (초당 한 번) · 둘레 6칸 파티원 받는 피해 −10% /
 * 센티넬 「강철 성벽」 방패 반사 5% → 20% (Promotion.bonus) · 막는 동안 느려지지 않음 (클라이언트 PromoClient).
 * 헌터 「집중」 끝까지 당긴 채 1초 머물면 그 화살은 반드시 치명 + 피해 +20% / 스나이퍼 「한 발」 거리 보너스 2배 (Promotion.bonus) · 머리에 맞으면 +25% /
 * 레인저 「연사」 당기는 시간 −15% · 화살 아끼기 +15% (Promotion.bonus).
 * 소서러 「마나 순환」 주문으로 몹을 잡으면 최대 마나의 5% (초당 한 번) / 아크메이지 · 세이지 = 주문 위력 · 최대 마나 · 재사용 (Promotion.bonus · Jobs).
 * 의뢰의 셈 (목표 rtshop:…): 방패로 막기 · 다친 채로 막기 · 근접 공격 막기 · 한 번에 둘 이상 맞히기 · 주문 쓰기 (Iron's SpellOnCastEvent).
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class PromoSkills {
    private PromoSkills() {
    }

    public static final int FURY_MAX = 5, FURY_TICKS = 120, STOUT_TICKS = 60, FULL_DRAW = 20, FOCUS_HOLD = 20, HEAL_GAP = 20, MANA_GAP = 20;
    public static final double FURY_STEP = 0.04, STOUT_CUT = 0.15, FOCUS_MUL = 1.20, MANA_BACK = 0.05;
    public static final double BERSERK_LINE = 0.5, BERSERK_MUL = 1.20, BERSERK_LEECH = 0.10, SPLASH = 0.40, SPLASH_RANGE = 2.0;
    public static final float PALADIN_HEAL = 1F;
    public static final double AURA_RANGE = 6.0, AURA_CUT = 0.10, HEADSHOT = 1.25, RANGER_DRAW = 0.15;
    public static final String SHIELD_BLOCK = "rtshop:shield_block", HURT_BLOCK = "rtshop:hurt_block", MELEE_BLOCK = "rtshop:melee_block",
            MULTI_HIT = "rtshop:multi_hit", SPELL_CAST = "rtshop:spell_cast";
    private static final UUID FURY_DMG = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e12"), STOUT_KB = UUID.fromString("6f1d2a40-5b1e-4c7e-9d3a-1a2b3c4d5e13");

    private static final class State {
        int fury;
        long furyUntil = -999, stoutUntil = -999, healAt = -999, multiTick = -999, focusShot = -999, manaAt = -999;
        boolean stoutOn, multiCounted, focused;
        UUID multiFirst;
        int hold;
        double drawAcc;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static boolean splashing;

    private static State st(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    private static long time(Entity p) {
        return p.level().getGameTime();
    }

    public static void forget(UUID id) {
        STATES.remove(id);
    }

    /** 진행 중인 그 의뢰의 셈 하나 (목표 target 인 KILL 을 올림 — 4.2.0 의 이어 때리기와 같은 방식). */
    public static boolean bump(ServerPlayer p, String questId, String target) {
        QuestDef q = QuestManager.loaded().quests.get(questId);
        int[] pg = QuestManager.progressOf(p, questId);
        if (q == null || pg == null) return false;
        for (int i = 0; i < q.objectives.size() && i < pg.length; i++) {
            QuestDef.Objective ob = q.objectives.get(i);
            if (ob.type == QuestDef.Type.KILL && target.equals(ob.target) && pg[i] < ob.count) {
                pg[i]++;
                QuestManager.touched(p, q, pg);
                return true;
            }
        }
        return false;
    }

    private static void bumpIf(ServerPlayer p, String job, String st, String target) {
        String id = Promotion.questId(job, st);
        if (QuestManager.isActive(p, id)) bump(p, id, target);
    }

    // ------------------------------------------------------------------ 틱: 투지 · 굳건한 방패가 끝남

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        try {
            onPlayerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onPlayerTick", rtshop$t);
        }
    }

    private static void onPlayerTick$safe(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        long t = time(p);
        if (s.fury > 0 && (t > s.furyUntil || !Promotion.is(p, "warrior", 1, null))) setFury(p, s, 0);
        if (s.stoutOn && t > s.stoutUntil) setStout(p, s, false);
    }

    private static void setFury(ServerPlayer p, State s, int n) {
        s.fury = n;
        AttributeInstance a = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (a == null) return;
        a.removeModifier(FURY_DMG);
        if (n > 0) a.addTransientModifier(new AttributeModifier(FURY_DMG, "rtshop fighter fury", FURY_STEP * n, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void setStout(ServerPlayer p, State s, boolean on) {
        s.stoutOn = on;
        AttributeInstance a = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (a == null) return;
        a.removeModifier(STOUT_KB);
        if (on) a.addTransientModifier(new AttributeModifier(STOUT_KB, "rtshop guardian stout", 1.0, AttributeModifier.Operation.ADDITION));
    }

    public static int furyForTest(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? 0 : s.fury;
    }

    public static boolean stoutForTest(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.stoutOn && time(p) <= s.stoutUntil;
    }

    // ------------------------------------------------------------------ 맞을 때 · 때릴 때

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        try {
            onHurt$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || event.getAmount() <= 0) return;
        DamageSource src = event.getSource();
        Entity attacker = src.getEntity(), direct = src.getDirectEntity();
        float amount = event.getAmount();
        if (victim instanceof ServerPlayer p) {
            long t = time(p);
            if (attacker instanceof LivingEntity && attacker != p && Promotion.is(p, "warrior", 1, null)) {
                State s = st(p);
                setFury(p, s, Math.min(FURY_MAX, s.fury + 1));
                s.furyUntil = t + FURY_TICKS;
            }
            State s = STATES.get(p.getUUID());
            if (s != null && t <= s.stoutUntil && Promotion.is(p, "tank", 1, null)) amount *= (float) (1.0 - STOUT_CUT);
            if (attacker != null && attacker != p && paladinNear(p)) amount *= (float) (1.0 - AURA_CUT);
            event.setAmount(amount);
            return;
        }
        if (!(attacker instanceof ServerPlayer p)) return;
        if (Promotion.is(p, "warrior", 2, "a") && p.getHealth() < p.getMaxHealth() * BERSERK_LINE) {
            amount *= (float) BERSERK_MUL;
            p.heal((float) (amount * BERSERK_LEECH));
        }
        if (direct instanceof AbstractArrow ar && ar.getOwner() == p && Promotion.is(p, "archer", 2, "a") && ar.getY() >= victim.getEyeY() - 0.3) {
            amount *= (float) HEADSHOT;
            headshotsForTest++;
        }
        event.setAmount(amount);
        if (direct == p && !splashing) {
            if (QuestManager.isActive(p, Promotion.questId("warrior", "2b"))) multi(p, victim);
            if (Promotion.is(p, "warrior", 2, "b") && heavy(p)) splash(p, victim, amount);
        }
    }

    public static int headshotsForTest, splashesForTest;

    private static boolean heavy(ServerPlayer p) {
        try {
            String w = JobConfig.get().baseWeaponType(p.getMainHandItem());
            return "axe".equals(w) || "blunt".equals(w);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 대지 가르기: 둘레 2칸의 다른 몹에게 40%. */
    private static void splash(ServerPlayer p, LivingEntity victim, float amount) {
        splashing = true;
        try {
            for (LivingEntity o : victim.level().getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(SPLASH_RANGE),
                    e -> e != victim && e != p && e instanceof Enemy && e.isAlive())) {
                o.invulnerableTime = 0;
                o.hurt(p.damageSources().playerAttack(p), (float) (amount * SPLASH));
                splashesForTest++;
            }
            if (victim.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY() + 0.5, victim.getZ(), 2, 0.6, 0.1, 0.6, 0.0);
        } finally {
            splashing = false;
        }
    }

    /** 디스트로이어 의뢰: 같은 틱에 서로 다른 몹 둘 이상을 맞히면 하나 (한 틱에 한 번). */
    private static void multi(ServerPlayer p, LivingEntity victim) {
        State s = st(p);
        long t = time(p);
        if (s.multiTick != t) {
            s.multiTick = t;
            s.multiFirst = victim.getUUID();
            s.multiCounted = false;
            return;
        }
        if (!s.multiCounted && !victim.getUUID().equals(s.multiFirst)) {
            s.multiCounted = true;
            bump(p, Promotion.questId("warrior", "2b"), MULTI_HIT);
        }
    }

    /** 팔라딘의 수호의 빛: 둘레 6칸에 팔라딘인 다른 파티원이 있나. */
    static boolean paladinNear(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server == null) return false;
        com.rtshop.party.Party.Group g = com.rtshop.party.Party.of(server, p.getUUID());
        if (g == null) return false;
        java.util.List<ServerPlayer> mates = new java.util.ArrayList<>(com.rtshop.party.Party.online(server, g));
        for (ServerPlayer t : partyForTest) if (g.members.contains(t.getUUID()) && !mates.contains(t)) mates.add(t);   // 점검용 가짜 플레이어 (접속 목록에 없음)
        for (ServerPlayer m : mates) {
            if (m != p && m.level() == p.level() && m.distanceTo(p) <= AURA_RANGE && Promotion.is(m, "tank", 2, "a")) return true;
        }
        return false;
    }

    /** 점검용: 파티원으로 볼 가짜 플레이어. */
    public static final java.util.List<ServerPlayer> partyForTest = new java.util.ArrayList<>();

    // ------------------------------------------------------------------ 방패로 막음

    @SubscribeEvent
    public static void onShieldBlock(ShieldBlockEvent event) {
        try {
            onShieldBlock$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onShieldBlock", rtshop$t);
        }
    }

    private static void onShieldBlock$safe(ShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.isCanceled()) return;
        long t = time(p);
        if (Promotion.is(p, "tank", 1, null)) {
            State s = st(p);
            s.stoutUntil = t + STOUT_TICKS;
            if (!s.stoutOn) setStout(p, s, true);
        }
        if (Promotion.is(p, "tank", 2, "a")) {
            State s = st(p);
            if (t >= s.healAt) {
                p.heal(PALADIN_HEAL);
                s.healAt = t + HEAL_GAP;
                if (p.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 2.0, p.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
            }
        }
        bumpIf(p, "tank", "1", SHIELD_BLOCK);
        if (p.getHealth() < p.getMaxHealth()) bumpIf(p, "tank", "2a", HURT_BLOCK);
        DamageSource src = event.getDamageSource();
        if (src.getDirectEntity() instanceof LivingEntity && !src.is(DamageTypeTags.IS_PROJECTILE) && !src.is(DamageTypeTags.IS_EXPLOSION)) bumpIf(p, "tank", "2b", MELEE_BLOCK);
    }

    // ------------------------------------------------------------------ 활: 집중 · 연사

    @SubscribeEvent
    public static void onUseTick(LivingEntityUseItemEvent.Tick event) {
        try {
            onUseTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onUseTick", rtshop$t);
        }
    }

    private static void onUseTick$safe(LivingEntityUseItemEvent.Tick event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getItem().getItem() instanceof BowItem) || !Promotion.is(p, "archer", 1, null)) return;
        State s = st(p);
        if (Promotion.is(p, "archer", 2, "b")) {
            s.drawAcc += RANGER_DRAW / (1.0 - RANGER_DRAW);   // 시간 × 0.85 = 빠르기 × 1/0.85
            if (s.drawAcc >= 1.0) {
                s.drawAcc -= 1.0;
                event.setDuration(event.getDuration() - 1);
            }
        }
        int drawn = event.getItem().getUseDuration() - event.getDuration();
        if (drawn >= FULL_DRAW) {
            s.hold++;
            if (s.hold >= FOCUS_HOLD && !s.focused) {
                s.focused = true;
                p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.6F);
                if (p.level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getEyeY(), p.getZ(), 6, 0.3, 0.2, 0.3, 0.01);
            }
        } else {
            s.hold = 0;
        }
    }

    @SubscribeEvent
    public static void onUseStop(LivingEntityUseItemEvent.Stop event) {
        try {
            onUseStop$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onUseStop", rtshop$t);
        }
    }

    private static void onUseStop$safe(LivingEntityUseItemEvent.Stop event) {
        try {
            if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getItem().getItem() instanceof BowItem)) return;
            State s = STATES.get(p.getUUID());
            if (s == null) return;
            if (s.focused) s.focusShot = time(p);
            s.focused = false;
            s.hold = 0;
            s.drawAcc = 0;
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onUseStop", rtshop$t);
        }
    }

    /** 점검용: 지금 집중한 채 쏜 것으로 (다음에 이 틱에 들어오는 화살). */
    public static void focusForTest(ServerPlayer p) {
        st(p).focusShot = time(p);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onArrow(EntityJoinLevelEvent event) {
        try {
            onArrow$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onArrow", rtshop$t);
        }
    }

    private static void onArrow$safe(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof AbstractArrow ar) || !(ar.getOwner() instanceof ServerPlayer p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.focusShot != time(p)) return;
        s.focusShot = -999;
        ar.setCritArrow(true);
        ar.setBaseDamage(ar.getBaseDamage() * FOCUS_MUL);
        ar.getPersistentData().putBoolean("rtshop_focus", true);
        focusedForTest++;
    }

    public static int focusedForTest;

    // ------------------------------------------------------------------ 마나 순환

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        try {
            onDeath$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onDeath", rtshop$t);
        }
    }

    private static void onDeath$safe(LivingDeathEvent event) {
        try {
            if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getEntity() == p || !Promotion.is(p, "mage", 1, null)) return;
            if (!com.rtshop.job.WeaponTypes.isMagic(event.getSource())) return;
            State s = st(p);
            long t = time(p);
            if (t - s.manaAt < MANA_GAP) return;
            s.manaAt = t;
            manaBacksForTest++;
            addMana(p, MANA_BACK);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onDeath", rtshop$t);
        }
    }

    public static int manaBacksForTest;

    /** Iron's Spells 의 마나를 최대 마나의 frac 만큼 채운다 (없으면 false). */
    public static boolean addMana(ServerPlayer p, double frac) {
        if (!ModList.get().isLoaded("irons_spellbooks")) return false;
        try {
            Attribute attr = ForgeRegistries.ATTRIBUTES.getValue(new ResourceLocation("irons_spellbooks", "max_mana"));
            if (attr == null) return false;
            double max = p.getAttributeValue(attr);
            Class<?> md = Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");
            Object data = md.getMethod("getPlayerMagicData", LivingEntity.class).invoke(null, p);
            float mana = ((Number) md.getMethod("getMana").invoke(data)).floatValue();
            md.getMethod("setMana", float.class).invoke(data, (float) Math.min(max, mana + max * frac));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ 세이지 의뢰: 주문 쓰기 (Iron's)

    private static boolean hooked;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void hookIrons() {
        if (hooked || !ModList.get().isLoaded("irons_spellbooks")) return;
        try {
            Class cls = Class.forName("io.redspace.ironsspellbooks.api.events.SpellOnCastEvent");
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, cls, (java.util.function.Consumer) e -> {
                try {
                    if (e instanceof net.minecraftforge.event.entity.player.PlayerEvent pe && pe.getEntity() instanceof ServerPlayer p && !((Event) e).isCanceled()) {
                        bumpIf(p, "mage", "2b", SPELL_CAST);
                    }
                } catch (Throwable ignored) {
                }
            });
            hooked = true;
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] Iron's Spells 의 주문 이벤트에 끼어들지 못했습니다 (세이지 의뢰의 「주문 쓰기」를 셀 수 없음): {}", t.toString());
        }
    }

    public static boolean hookedForTest() {
        return hooked;
    }

    @SubscribeEvent
    public static void onStarting(net.minecraftforge.event.server.ServerStartingEvent event) {
        try {
            onStarting$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onStarting", rtshop$t);
        }
    }

    private static void onStarting$safe(net.minecraftforge.event.server.ServerStartingEvent event) {
        try {
            hookIrons();
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("PromoSkills.onStarting", rtshop$t);
        }
    }
}
