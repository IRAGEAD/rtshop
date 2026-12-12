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
 * 그래서 설정마다의 대상 (IMixinConfig.getTargets — 처리된 설정은 변환기의 MixinProcessor.configs 에서) 을 하나씩 따로 불러 (초기화는 하지 않음 — 믹스인은 불러올 때 붙는다)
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
        List<org.spongepowered.asm.mixin.extensibility.IMixinConfig> configs = configs(side);
        if (configs.isEmpty()) {
            // 처리된 설정을 읽지 못하면 예전처럼 Mixin 의 audit() (첫 오류에서 멈출 수 있다)
            RtShop.LOGGER.warn("[rtshop-audit] {}: could not read the processed mixin configs — falling back to MixinEnvironment.audit()", side);
            org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
            return;
        }
        for (org.spongepowered.asm.mixin.extensibility.IMixinConfig cfg : configs) {
            try {
                for (String t : cfg.getTargets()) {
                    String name = t.replace('/', '.');
                    targets.add(name);
                    owner.merge(name, cfg.getName(), (a, b) -> a.contains(b) ? a : a + ", " + b);
                }
            } catch (Throwable t) {
                RtShop.LOGGER.warn("[rtshop-audit] {}: could not read the targets of {}: {}", side, cfg.getName(), t.toString());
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

    /**
     * 처리가 끝난 믹스인 설정들. Mixins.getConfigs() 는 아직 처리하지 않은 설정만 돌려준다 (처리하면 빠진다) — 그래서
     * 지금 쓰는 변환기 (MixinTransformer) 의 processor (MixinProcessor) 의 configs 를 리플렉션으로 읽는다 (CI 점검에서만 부름).
     */
    @SuppressWarnings("unchecked")
    private static List<org.spongepowered.asm.mixin.extensibility.IMixinConfig> configs(String side) {
        List<org.spongepowered.asm.mixin.extensibility.IMixinConfig> out = new ArrayList<>();
        try {
            Object transformer = org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
            Object processor = field(transformer, "processor");
            for (String name : new String[]{"configs", "pendingConfigs"}) {
                Object list = field(processor, name);
                if (list instanceof java.util.Collection<?> c) {
                    for (Object o : c) {
                        if (o instanceof org.spongepowered.asm.mixin.extensibility.IMixinConfig cfg && !out.contains(cfg)) out.add(cfg);
                    }
                }
            }
            RtShop.LOGGER.info("[rtshop-audit] {}: {} mixin configs (transformer {})", side, out.size(), transformer == null ? "null" : transformer.getClass().getName());
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop-audit] {}: reading the mixin configs failed: {}", side, t.toString());
            causes(side, t);
        }
        return out;
    }

    private static Object field(Object o, String name) throws ReflectiveOperationException {
        if (o == null) throw new NoSuchFieldException(name + " (null)");
        for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
                // 위 클래스에서 찾는다
            }
        }
        throw new NoSuchFieldException(name + " in " + o.getClass().getName());
    }

    private static void causes(String side, Throwable t) {
        int depth = 0;
        for (Throwable c = t.getCause(); c != null && depth < 8; c = c.getCause(), depth++) {
            RtShop.LOGGER.warn("[rtshop-audit] {}:   caused by {}", side, c.toString());
        }
    }
}
