package com.rtshop.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 3.94.23 (BN-2): 갑옷 상태의 위더가 플레이어의 투사체를 정해 둔 몫만큼 받게 한다 (rules.WitherArmor 의 설명).
 * Wither: Reincarnated 의 믹스인(기본 순서 1000)보다 먼저 돌아야 해서 priority 900 —
 * hurt 의 처음에서는 그 모드가 결과를 정하기 전에 표시하고, isPowered 의 끝에서는 그 모드가 값을 정하기 전에 false 로 끝낸다.
 * 이 모드는 mixin 이름표(refmap)를 만들지 않으므로 개발 환경의 이름과 실제 게임의 이름을 둘 다 적는다.
 */
@Mixin(value = WitherBoss.class, remap = false, priority = 900)
public abstract class WitherArmorMixin {
    @Inject(method = {"hurt", "m_6469_"}, at = @At("HEAD"), remap = false, require = 0)
    private void rtshop$markProjectile(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        try {
            com.rtshop.rules.WitherArmor.onHurtHead((WitherBoss) (Object) this, source);
        } catch (Throwable ignored) {
            // 표시하지 못하면 그 모드의 판정 그대로 (튕김)
        }
    }

    @Inject(method = {"isPowered", "m_7090_"}, at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void rtshop$openArmorOnce(CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.rtshop.rules.WitherArmor.consumePass((WitherBoss) (Object) this)) cir.setReturnValue(false);
        } catch (Throwable ignored) {
        }
    }
}
