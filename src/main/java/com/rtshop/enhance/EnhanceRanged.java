package com.rtshop.enhance;

import com.rtshop.RtShop;
import com.rtshop.job.WeaponTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 원거리 · 마법 무기의 강화 (3.65.0). 근접 무기는 공격력 속성이 오르지만, 활 · 쇠뇌 · 총은 쏜 것의 피해가, 지팡이 · 완드는 주문 피해가 오른다.
 * 오르는 비율은 근접 무기와 같은 표(enhance.json 의 weaponBonus, +7 = 28%, +11 = 62%).
 * <ul>
 *   <li>쏜 것(화살 · 총알 등)이 세상에 나올 때, 쏜 사람이 든 원거리 무기의 강화 단계를 그것에 적어 둔다 (나중에 무기를 바꿔 들어도 그 단계).</li>
 *   <li>맞힐 때: 주문 피해면 든 지팡이 · 완드의 단계, 아니면 맞힌 것에 적힌 단계만큼 피해를 키운다. 주문에는 활의 단계를 쓰지 않는다.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class EnhanceRanged {
    private EnhanceRanged() {
    }

    /** 쏜 것에 적는 강화 단계. */
    public static final String TAG = "rtshop_enh_lv";

    /** 손에 든 (주 손 먼저) 그 종류 무기의 강화 단계. 없으면 0. */
    public static int heldLevel(Player p, Enhance.Kind kind) {
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) {
            if (!s.isEmpty() && Enhance.kind(s) == kind) {
                return Enhance.level(s);
            }
        }
        return 0;
    }

    public static double multiplier(int lv) {
        if (lv <= 0) {
            return 1.0;
        }
        return 1.0 + Enhance.bonusPct(EnhanceConfig.get(), Enhance.Kind.RANGED, lv) / 100.0;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        try {
            onJoin$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceRanged.onJoin", rtshop$t);
        }
    }

    private static void onJoin$safe(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || e.loadedFromDisk() || !(e.getEntity() instanceof Projectile pr) || pr instanceof ThrownTrident) {
            return;
        }
        if (!(pr.getOwner() instanceof ServerPlayer sp)) {
            return;
        }
        int lv = heldLevel(sp, Enhance.Kind.RANGED);
        if (lv > 0) {
            pr.getPersistentData().putInt(TAG, lv);
        }
    }

    /** 이 피해에 붙는 원거리 · 마법 강화 단계 (점검에서도 쓴다). */
    public static int levelFor(ServerPlayer attacker, DamageSource source) {
        if (WeaponTypes.isMagic(source)) {
            return heldLevel(attacker, Enhance.Kind.MAGIC);
        }
        Entity direct = source.getDirectEntity();
        if (direct != null && direct != attacker && direct.getPersistentData().contains(TAG)) {
            return direct.getPersistentData().getInt(TAG);
        }
        return 0;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent e) {
        try {
            onHurt$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceRanged.onHurt", rtshop$t);
        }
    }

    private static void onHurt$safe(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide() || !(e.getSource().getEntity() instanceof ServerPlayer sp) || sp == e.getEntity()) {
            return;
        }
        int lv = levelFor(sp, e.getSource());
        if (lv > 0) {
            e.setAmount((float) (e.getAmount() * multiplier(lv)));
        }
    }

    // ------------------------------------------------------------------ 3.66.0 방어구의 받는 피해 감소

    /** 입은 강화 방어구가 줄여 주는 받는 피해의 합(%, 최대 MAX_REDUCE). */
    public static final double MAX_REDUCE = 40;

    public static double armorReducePct(EnhanceConfig cfg, net.minecraft.world.entity.LivingEntity e) {
        double sum = 0;
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
            net.minecraft.world.item.ItemStack s = e.getItemBySlot(slot);
            int lv = s.isEmpty() ? 0 : Enhance.level(s);
            if (lv <= 0 || cfg.armorReduce.length == 0 || Enhance.kind(s) != Enhance.Kind.ARMOR) continue;
            sum += cfg.armorReduce[Math.min(lv, cfg.armorReduce.length - 1)];
        }
        return Math.max(0, Math.min(MAX_REDUCE, sum));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurtArmor(LivingHurtEvent e) {
        try {
            onHurtArmor$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("EnhanceRanged.onHurtArmor", rtshop$t);
        }
    }

    private static void onHurtArmor$safe(LivingHurtEvent e) {
        if (e.getEntity().level().isClientSide || e.getAmount() <= 0) return;
        if (e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;   // 공허 · /kill
        EnhanceConfig cfg = EnhanceConfig.get();
        double pct = armorReducePct(cfg, e.getEntity());
        double shield = shieldReducePct(cfg, e.getEntity());   // 4.10.5
        double over = e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) ? 0 : armorOverflowPct(cfg, e.getEntity());   // 4.10.5
        double mul = (1.0 - pct / 100.0) * (1.0 - shield / 100.0) * (1.0 - over / 100.0);
        if (mul < 1.0) e.setAmount((float) (e.getAmount() * mul));
    }

    // ------------------------------------------------------------------ 4.10.5 방패 강화 · 방어 한도 넘은 몫

    /** 강화한 방패가 줄여 주는 받는 피해 (%): 보조 손의 방패 (게제츠처럼 막기도 하는 무기 포함), 주 손은 방패만인 것. 두 손이면 큰 쪽. */
    public static double shieldReducePct(EnhanceConfig cfg, net.minecraft.world.entity.LivingEntity e) {
        if (cfg.shieldReduce.length == 0) return 0;
        double best = 0;
        net.minecraft.world.item.ItemStack off = e.getOffhandItem(), main = e.getMainHandItem();
        if (Enhance.isShield(off) && !com.rtshop.quest.LoanGear.is(off)) best = Math.max(best, shieldAt(cfg, Enhance.level(off)));
        if (Enhance.kind(main) == Enhance.Kind.SHIELD && !com.rtshop.quest.LoanGear.is(main)) best = Math.max(best, shieldAt(cfg, Enhance.level(main)));
        return Math.max(0, Math.min(50, best));
    }

    public static double shieldAt(EnhanceConfig cfg, int lv) {
        return lv <= 0 || cfg.shieldReduce.length == 0 ? 0 : cfg.shieldReduce[Math.min(lv, cfg.shieldReduce.length - 1)];
    }

    /** 방어의 한도(30)를 넘은 몫이 줄여 주는 받는 피해 (%). 플레이어만 (몹 · 보스는 그대로). */
    public static double armorOverflowPct(EnhanceConfig cfg, net.minecraft.world.entity.LivingEntity e) {
        if (!(e instanceof net.minecraft.world.entity.player.Player) || cfg.armorOverflowPerPoint <= 0 || cfg.armorOverflowMax <= 0) return 0;
        double over = rawArmor(e) - ARMOR_CAP;
        return over <= 0 ? 0 : Math.min(cfg.armorOverflowMax, over * cfg.armorOverflowPerPoint);
    }

    /** 마인크래프트의 방어 한도. */
    public static final double ARMOR_CAP = 30.0;

    /** 한도에 잘리기 전의 방어 (속성의 기본값 + 더하기 → 기본에 곱하기 → 전체에 곱하기, 마인크래프트와 같은 차례). */
    public static double rawArmor(net.minecraft.world.entity.LivingEntity e) {
        net.minecraft.world.entity.ai.attributes.AttributeInstance ai = e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        if (ai == null) return 0;
        double base = ai.getBaseValue();
        for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : ai.getModifiers()) {
            if (m.getOperation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADDITION) base += m.getAmount();
        }
        double v = base;
        for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : ai.getModifiers()) {
            if (m.getOperation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_BASE) v += base * m.getAmount();
        }
        for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : ai.getModifiers()) {
            if (m.getOperation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL) v *= 1.0 + m.getAmount();
        }
        return Math.max(0, v);
    }
}
