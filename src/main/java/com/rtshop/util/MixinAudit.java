package com.rtshop.util;

import com.rtshop.RtShop;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * 4.9.4 (사용자 12-12 「지금 발생한 문제들과 같은 오류들이 더 있는지 확인하고, 앞으로 이런 오류들이 절대 발생하지 않도록」):
 * 모드팩 18 의 니코 크래시는 어떤 모드에 든 믹스인이 바닐라 코드와 맞지 않았는데, 그 클래스가 처음 불릴 때(우클릭)에야 드러났다.
 * CI 의 모드팩 시험에서만 (-Drtshop.mixinaudit=true) 시험이 끝난 뒤 모든 믹스인 대상을 하나씩 불러, 숨어 있는 깨진 믹스인을 로그에 드러낸다
 * (CI 가 「[rtshop-audit]」 줄을 모아 logs/mixin-audit.txt 로).
 * <p>
 * 첫 시험에서 Mixin 의 audit() 는 서버에서 처음 걸린 클래스 하나에서 멈췄다 (MixinTransformerError, 어느 클래스인지 남기지 않음) —
 * 그래서 설정마다의 대상 (IMixinConfig.getTargets) 을 하나씩 따로 불러 (초기화는 하지 않음 — 믹스인은 불러올 때 붙는다)
 * 걸린 클래스와 까닭을 모두 남긴다. 이 판에 없는 클래스 (서버의 게임 화면 쪽 클래스 등) 는 세기만 한다.
 */
public final class MixinAudit {
    private MixinAudit() {
    }

    /** 점검용: 마지막으로 본 대상 수 · 걸린 대상 (클래스 이름 → 까닭). */
    public static int targetsForTest, absentForTest;
    public static final List<String> brokenForTest = new ArrayList<>();

    public static void runIfAsked(String side) {
        if (!Boolean.getBoolean("rtshop.mixinaudit")) return;
        long t0 = System.currentTimeMillis();
        RtShop.LOGGER.info("[rtshop-audit] {}: loading every mixin target to find broken injections", side);
        try {
            run(side);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop-audit] {}: the audit stopped: {}", side, t.toString());
            causes(side, t);
        }
        RtShop.LOGGER.info("[rtshop-audit] {}: done in {} ms", side, System.currentTimeMillis() - t0);
    }

    private static void run(String side) {
        TreeSet<String> targets = new TreeSet<>();
        java.util.Map<String, String> owner = new java.util.HashMap<>();
        for (org.spongepowered.asm.mixin.transformer.Config c : org.spongepowered.asm.mixin.Mixins.getConfigs()) {
            try {
                org.spongepowered.asm.mixin.extensibility.IMixinConfig cfg = c.getConfig();
                for (String t : cfg.getTargets()) {
                    String name = t.replace('/', '.');
                    targets.add(name);
                    owner.merge(name, cfg.getName(), (a, b) -> a.contains(b) ? a : a + ", " + b);
                }
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop-audit] {}: could not read the targets of {}: {}", side, c.getName(), t.toString());
            }
        }
        org.spongepowered.asm.service.IClassProvider classes = org.spongepowered.asm.service.MixinService.getService().getClassProvider();
        int absent = 0;
        brokenForTest.clear();
        for (String name : targets) {
            try {
                classes.findClass(name, false);
            } catch (ClassNotFoundException e) {
                absent++;
            } catch (Throwable t) {
                String why = t.toString();
                brokenForTest.add(name + " ← " + why);
                RtShop.LOGGER.warn("[rtshop-audit] {}: BROKEN {} (mixin configs: {}): {}", side, name, owner.get(name), why);
                causes(side, t);
            }
        }
        targetsForTest = targets.size();
        absentForTest = absent;
        RtShop.LOGGER.info("[rtshop-audit] {}: {} targets, {} broken, {} not in this game (other side or a mod that is not here)",
                side, targets.size(), brokenForTest.size(), absent);
    }

    private static void causes(String side, Throwable t) {
        int depth = 0;
        for (Throwable c = t.getCause(); c != null && depth < 8; c = c.getCause(), depth++) {
            RtShop.LOGGER.warn("[rtshop-audit] {}:   caused by {}", side, c.toString());
        }
    }
}
