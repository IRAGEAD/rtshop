package com.rtshop.test;

import com.mojang.authlib.GameProfile;
import com.rtshop.enhance.Enhance;
import com.rtshop.enhance.EnhanceConfig;
import com.rtshop.enhance.EnhanceRanged;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 4.10.5 자체 점검 (서버) — 사용자 12-17 23:10 「바꾸기」 · 「방어의 한도도 검토해줘.」 (고른 안: 방패는 「받는 피해 감소 %」, 한도는 「30 넘는 방어를 감소로」).
 * 전: 게제츠 +2 는 「무기」로 강화되어 보조 손에서 아무 효과가 없었고, 루비 연 방패처럼 공격력이 없는 방패는 강화할 수도 없었다. 방어는 30 에서 잘려 넘는 몫이 버려졌다.
 */
final class Test4105 {
    private Test4105() {
    }

    static void run(ServerLevel level) {
        SelfTest.section("4.10.5 (12-17: an enhanced shield lowers damage taken in the off hand, and armor past the cap of 30 lowers damage taken)");
        Test389.step("4.10.5 shield enhancement", () -> shield(level));
        Test389.step("4.10.5 armor past 30", () -> overflow(level));
    }

    private static FakePlayer fake(ServerLevel level, String name) {
        return FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
    }

    private static void shield(ServerLevel level) {
        EnhanceConfig cfg = EnhanceConfig.get();
        FakePlayer p = fake(level, "rtshop_t4105_shield");
        try {
            ItemStack sh = new ItemStack(Items.SHIELD);
            boolean kind = Enhance.kind(sh) == Enhance.Kind.SHIELD && Enhance.isShield(sh) && Enhance.kind(new ItemStack(Items.NETHERITE_SWORD)) == Enhance.Kind.WEAPON
                    && !Enhance.isShield(new ItemStack(Items.NETHERITE_SWORD));
            Enhance.setLevel(sh, 4);
            p.setItemInHand(InteractionHand.OFF_HAND, sh);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            double off = EnhanceRanged.shieldReducePct(cfg, p);
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.MAIN_HAND, sh.copy());
            double main = EnhanceRanged.shieldReducePct(cfg, p);
            ItemStack sh2 = new ItemStack(Items.SHIELD);
            Enhance.setLevel(sh2, 2);
            p.setItemInHand(InteractionHand.OFF_HAND, sh2);
            double both = EnhanceRanged.shieldReducePct(cfg, p);   // 두 손: 큰 쪽 (+4) 만
            // 강화하지 않은 방패는 그대로, 강화한 칼을 보조 손에 들어도 그대로
            ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
            Enhance.setLevel(sword, 4);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.OFF_HAND, sword);
            double swordOff = EnhanceRanged.shieldReducePct(cfg, p);
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            double plain = EnhanceRanged.shieldReducePct(cfg, p);
            // 받는 피해: +4 방패를 보조 손에 들면 10 → 9.8
            p.setItemInHand(InteractionHand.OFF_HAND, sh.copy());
            LivingHurtEvent ev = new LivingHurtEvent(p, level.damageSources().generic(), 10F);
            EnhanceRanged.onHurtArmor(ev);
            boolean hurt = Math.abs(ev.getAmount() - 10F * (1 - cfg.shieldReduce[4] / 100.0)) < 0.01;
            boolean table = cfg.shieldReduce.length == 12 && cfg.shieldReduce[4] == 2.0 && cfg.shieldReduce[11] == 5.5 && Enhance.bonusPct(cfg, Enhance.Kind.SHIELD, 4) == 2.0;
            SelfTest.check("4.10.5 an enhanced shield lowers damage taken by 0.5% a level (+4 = -2%) in the off hand (a shield-only item also in the main hand, two shields do not stack), and a shield with no attack can now be enhanced",
                    kind && table && off == 2.0 && main == 2.0 && both == 2.0 && swordOff == 0 && plain == 0 && hurt && Enhance.enhanceable(new ItemStack(Items.SHIELD)),
                    "kind=" + kind + " table=" + table + " off=" + off + " main=" + main + " both=" + both + " swordOff=" + swordOff + " plain=" + plain + " hurt=" + ev.getAmount());
        } finally {
            p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    private static final UUID EXTRA = UUID.nameUUIDFromBytes("rtshop_t4105_armor".getBytes(StandardCharsets.UTF_8));

    private static void overflow(ServerLevel level) {
        EnhanceConfig cfg = EnhanceConfig.get();
        FakePlayer p = fake(level, "rtshop_t4105_armor");
        var ai = p.getAttribute(Attributes.ARMOR);
        try {
            for (EquipmentSlot s : EquipmentSlot.values()) p.setItemSlot(s, ItemStack.EMPTY);
            ai.removeModifier(EXTRA);
            ai.addTransientModifier(new AttributeModifier(EXTRA, "t4105", 26, AttributeModifier.Operation.ADDITION));
            double at26 = EnhanceRanged.armorOverflowPct(cfg, p);
            ai.removeModifier(EXTRA);
            ai.addTransientModifier(new AttributeModifier(EXTRA, "t4105", 34.5, AttributeModifier.Operation.ADDITION));
            double at345 = EnhanceRanged.armorOverflowPct(cfg, p);
            boolean clamped = p.getAttributeValue(Attributes.ARMOR) <= 30.0 && EnhanceRanged.rawArmor(p) >= 34.4;
            ai.removeModifier(EXTRA);
            ai.addTransientModifier(new AttributeModifier(EXTRA, "t4105", 60, AttributeModifier.Operation.ADDITION));
            double at60 = EnhanceRanged.armorOverflowPct(cfg, p);
            // 「generic」 은 마인크래프트에서 방어를 무시하는 피해라 선인장 (방어가 막는 피해) 으로
            LivingHurtEvent ev = new LivingHurtEvent(p, level.damageSources().cactus(), 10F);
            EnhanceRanged.onHurtArmor(ev);
            boolean hurt = Math.abs(ev.getAmount() - 9.0F) < 0.01;
            LivingHurtEvent bypass = new LivingHurtEvent(p, level.damageSources().magic(), 10F);   // 방어를 무시하는 피해는 그대로
            EnhanceRanged.onHurtArmor(bypass);
            boolean bypassSame = Math.abs(bypass.getAmount() - 10F) < 0.01;
            SelfTest.check("4.10.5 armor past the cap of 30 lowers damage taken by 1% a point up to 10% (34.5 armor = -4.5%, 60 armor = -10%), not under 30 and not for damage that ignores armor",
                    at26 == 0 && Math.abs(at345 - 4.5) < 0.001 && at60 == 10.0 && clamped && hurt && bypassSame,
                    "26=" + at26 + " 34.5=" + at345 + " 60=" + at60 + " clamped=" + clamped + " hurt=" + ev.getAmount() + " bypass=" + bypass.getAmount());
        } finally {
            ai.removeModifier(EXTRA);
        }
    }
}
