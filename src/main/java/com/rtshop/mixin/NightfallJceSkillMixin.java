package com.rtshop.mixin;

import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 3.90.1 (P-17): Nightfall 의 야마토 궁극기가 Nightfall Enhance 가 있을 때 1.55 초를 건너뛰고 시작하는 것을 되돌린다 (compat/NightfallUlt).
 * 서버 쪽 — 동작을 처음부터 튼다. Nightfall 이 없으면 아무것도 하지 않는다.
 */
@Pseudo
@Mixin(targets = "com.hm.efn.skill.arts.JudgmentCutEndSkill", remap = false)
public abstract class NightfallJceSkillMixin {
    @Redirect(method = "executeOnServer", remap = false, require = 0,
            at = @At(value = "INVOKE", remap = false, target = "Lnet/minecraftforge/fml/ModList;isLoaded(Ljava/lang/String;)Z"))
    private boolean rtshop$fullUltimate(ModList list, String id) {
        return com.rtshop.compat.NightfallUlt.loaded(list, id);
    }
}
