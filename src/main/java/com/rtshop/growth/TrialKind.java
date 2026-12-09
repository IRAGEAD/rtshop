package com.rtshop.growth;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * 4.3.0 직업 시련 하나의 짜임 (파이터 · 가디언 · 헌터 · 소서러 — 블레이드는 TrialRoom 에 그대로).
 * 사용자 12-09 낮 답: L 파이터 「맞으며 몰아치기」 · M 가디언 「밀려나지 않기」 · N 헌터 「드러나는 과녁」 · O 소서러 「보호막 깨기」, 수치 모두 「보통」,
 * 방은 넷 모두 「공허의 원형 투기장」 (TrialArena) — 4.4.2 부터 직업마다 다른 공간 (theme). 공통: 배운 솜씨를 세 번 해내기 (Session.parries) + 쓰러뜨리기 — 세 번 전에는 시련관 체력이 1 아래로 안 내려감 (TrialRoom).
 */
interface TrialKind {
    /** 4.4.2 시련 공간의 테마 (TrialArena — 파이터 대장간 · 가디언 성문 앞 마당 · 헌터 숲속 빈터 · 소서러 별 관측탑). */
    TrialArena.Theme theme();

    default void build(ServerLevel level, BlockPos c) {
        TrialArena.build(level, c, theme());
    }

    default Vec3 start(BlockPos c) {
        return TrialArena.start(c);
    }

    default BlockPos door(BlockPos c) {
        return TrialArena.door(c);
    }

    /** 시련관 (체력 · 장비 · NoAi 까지 — 표식 · 이름 · 저장은 TrialRoom 이 붙인다). */
    Mob create(ServerLevel level, BlockPos c, int stage);

    /** 시련 장비 (TrialRoom.mark 를 붙여서). */
    void gear(ServerPlayer p, int stage);

    default void begin(TrialRoom.Session s, ServerPlayer p) {
    }

    void tick(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, ServerLevel level, long now);

    /** 시련관이 그 사람에게 맞으려 한다 (LivingAttackEvent) — true 면 막는다. */
    default boolean masterAttacked(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, long now) {
        return false;
    }

    /** 시련관이 받는 피해 (LivingHurtEvent) — 비틀거리는 동안은 두 배. */
    default float masterHurt(MinecraftServer server, TrialRoom.Session s, ServerPlayer p, Mob m, DamageSource src, float amount, long now) {
        return s.phase == TrialRoom.DAZED ? amount * TrialRoom.STAGGER_MUL : amount;
    }

    /** 시련 안의 무엇(시련관 · 그 화살 · 정령)이 그 사람을 때리려 한다 — true 면 막는다. */
    default boolean playerAttacked(TrialRoom.Session s, ServerPlayer p, DamageSource src) {
        return false;
    }

    /** 그 사람이 받는 피해 (LivingHurtEvent). */
    default float playerHurt(TrialRoom.Session s, ServerPlayer p, DamageSource src, float amount) {
        return amount;
    }

    /** 그 사람이 피해를 받았다 (LivingDamageEvent, 쓰러지지 않을 때). */
    default void playerDamaged(TrialRoom.Session s, ServerPlayer p, DamageSource src, float amount, long now) {
    }

    /** 시련이 부른 다른 몹 (정령)이 쓰러졌다. */
    default void addDied(TrialRoom.Session s, ServerPlayer p, LivingEntity e, DamageSource src) {
    }

    /** 시련 화면 표시에 덧붙임 (셈의 이름 · 겹 · 줄). */
    default void hud(TrialRoom.Session s, JsonObject o) {
    }

    /** 끝날 때 치울 것. */
    default void cleanup(ServerLevel level, TrialRoom.Session s) {
    }
}
