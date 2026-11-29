package com.rtshop.mixin;

import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 3.90.1 (P-17): Nightfall 의 야마토 궁극기가 Nightfall Enhance 가 있을 때 연출 카메라를 틀지 않는 것을 되돌린다 (compat/NightfallUlt).
 * 화면 쪽 — 궁극기를 시작하는 순간(prev)의 카메라 연출. Nightfall 이 없으면 아무것도 하지 않는다.
 */
@Pseudo
@Mixin(targets = "com.hm.efn.util.yamato.DMC_V_JC_Client", remap = false)
public abstract class NightfallJceCameraMixin {
    @Redirect(method = "prev", remap = false, require = 0,
            at = @At(value = "INVOKE", remap = false, target = "Lnet/minecraftforge/fml/ModList;isLoaded(Ljava/lang/String;)Z"))
    private static boolean rtshop$fullUltimateCamera(ModList list, String id) {
        return com.rtshop.compat.NightfallUlt.loaded(list, id);
    }
}
