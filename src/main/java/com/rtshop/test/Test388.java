package com.rtshop.test;

import com.rtshop.economy.EconomyConfig;
import com.rtshop.rules.DeathPenalty;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

import static com.rtshop.test.SelfTest.check;

/**
 * 3.88 자체 점검 (사용자 11-29 14:20: 데스 페널티 「다」 + 부활 회복약, 경제 A 가 · B 나 · C 가 · D, 물약 개편, 배경 음악).
 */
final class Test388 {
    private Test388() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a, FakePlayer b, int gx, int y, int gz) {
        SelfTest.section("3.88 (11-29 14:20 requests: death penalty and revival remedy, economy A-D, potions)");
        step("death penalty", () -> deathPenalty(level));
    }

    static void step(String name, Test386.Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            check("3.88 " + name + " ran without an error", false, t.toString());
            com.rtshop.RtShop.LOGGER.error("[rtshop-selftest] 3.88 {} crashed", name, t);
        }
    }

    // ------------------------------------------------------------------ N-17 데스 페널티 「다」

    private static void deathPenalty(ServerLevel level) {
        FakePlayer p = Test386.fresh(level, "t388_dead");
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        double hp0 = p.getMaxHealth(), sp0 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // 쓰러질 때 적어 둔 표시가 있으면, 다시 일어날 때 후유증 (엔드에서 돌아오는 것은 죽음이 아니다)
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.putBoolean("rtshopReviveSick", true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        DeathPenalty.onRespawn(new PlayerEvent.PlayerRespawnEvent(p, true));
        boolean endSkip = !p.hasEffect(DeathPenalty.SICKNESS.get());
        DeathPenalty.onRespawn(new PlayerEvent.PlayerRespawnEvent(p, false));
        MobEffectInstance in = p.getEffect(DeathPenalty.SICKNESS.get());
        double hp1 = p.getMaxHealth(), sp1 = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        boolean flagGone = !p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean("rtshopReviveSick");
        check("3.88 N-17 after falling you rise with 5 minutes of Revival Sickness: max health −30%, speed −20%, health no higher than the new max (not when coming back from the End)",
                endSkip && in != null && in.getDuration() == 300 * 20 && Math.abs(hp1 - hp0 * 0.7) < 1e-6 && Math.abs(sp1 - sp0 * 0.8) < 1e-6
                        && p.getHealth() <= hp1 + 1e-6 && flagGone && EconomyConfig.get().revivalSickness && EconomyConfig.get().revivalSicknessSeconds == 300,
                "endSkip=" + endSkip + " effect=" + in + " hp " + hp0 + "→" + hp1 + " (" + p.getHealth() + ") speed " + sp0 + "→" + sp1 + " flagGone=" + flagGone);
        // 우유로는 낫지 않는다
        boolean milkProof = in != null && in.getCurativeItems().isEmpty();
        // 부활 회복약: 마시면 낫고 빈 병이 남는다
        ItemStack rem = new ItemStack(DeathPenalty.REMEDY.get(), 2);
        int bottles0 = Test386.count(p, s -> s.is(Items.GLASS_BOTTLE));
        rem.getItem().finishUsingItem(rem, level, p);
        boolean cured = !p.hasEffect(DeathPenalty.SICKNESS.get()) && Math.abs(p.getMaxHealth() - hp0) < 1e-6
                && Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - sp0) < 1e-6 && rem.getCount() == 1
                && Test386.count(p, s -> s.is(Items.GLASS_BOTTLE)) == bottles0 + 1;
        // 후유증이 없으면 마셔지지 않는다
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DeathPenalty.REMEDY.get()));
        InteractionResult res = DeathPenalty.REMEDY.get().use(level, p, InteractionHand.MAIN_HAND).getResult();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        // 설정으로 끈다
        EconomyConfig c = EconomyConfig.get();
        boolean counts = DeathPenalty.counts(p);
        c.revivalSickness = false;
        boolean off = !DeathPenalty.counts(p);
        c.revivalSickness = true;
        check("3.88 N-17 milk does not cure it; the Revival Remedy does (leaving an empty bottle) and cannot be drunk without the sickness; economy.json can turn the penalty off",
                milkProof && cured && res == InteractionResult.FAIL && counts && off,
                "milk=" + milkProof + " cured=" + cured + " use=" + res + " counts=" + counts + " off=" + off);
        // 잡화점: 5,000 G, 되사지 않음
        ShopData general = ShopServer.shops().get("general");
        long price = -1;
        boolean sellable = true;
        if (general != null) for (ShopData.Entry e : general.entries) {
            if (e.stack.is(DeathPenalty.REMEDY.get())) {
                price = e.price;
                sellable = e.sellable;
            }
        }
        check("3.88 N-17 the general store sells the Revival Remedy for 5,000 G (the same as the home ticket and castle pass) and does not buy it back",
                price == 5000 && !sellable, price + " sellable=" + sellable);
    }
}
