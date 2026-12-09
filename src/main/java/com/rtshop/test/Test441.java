package com.rtshop.test;

import com.rtshop.arrow.ArrowSounds;
import com.rtshop.arrow.EffectArrows;
import com.rtshop.arrow.FirstFlame;
import com.rtshop.arrow.FirstFlameArrow;
import com.rtshop.quest.QuestManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 4.4.1 자체 점검 — 최초의 불꽃의 새 모습과 소리 (사용자 12-09 18:4x 답: 그림 「나 · 태양」 · 소리 「ㄷ · 태양 폭발」 · 1인칭 「라 · 빛나는 화살촉」).
 * 서버 쪽: 소리 일곱 (파일 · 자막 · 들리는 거리) · 맞으면 작은 해가 터지고 충격파 고리 셋 · 낙인은 머리 위 작은 해와 1초마다 「치익」 · 돌아올 때 금빛 혜성.
 * 화면 쪽 (작은 해 그림 · 나선 · 날아가는 소리 · 1인칭 화살촉의 빛) 은 ClientSelfTest2.
 */
final class Test441 {
    private Test441() {
    }

    /** 서버에서 난 소리 (이름 @ 크기). */
    private static final List<String> HEARD = new CopyOnWriteArrayList<>();
    private static final Consumer<PlayLevelSoundEvent.AtPosition> EAR = e -> {
        if (e.getSound() != null) HEARD.add(e.getSound().value().getLocation() + "@" + e.getNewVolume());
    };

    private static boolean heard(String id, float vol) {
        for (String h : HEARD) {
            int at = h.lastIndexOf('@');
            if (h.substring(0, at).equals(id) && Math.abs(Float.parseFloat(h.substring(at + 1)) - vol) < 1e-3) return true;
        }
        return false;
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.4.1 (12-09: the First Flame as a small sun — sun burst · shockwave rings · brand sun · golden comet · solar-blast sounds)");
        BlockPos sp = level.getSharedSpawnPos();
        int y = Math.min(level.getMaxBuildHeight() - 30, 290);
        Vec3 base = new Vec3(sp.getX() - 40.5, y + 0.5, sp.getZ() + 60.5);
        FakePlayer p = Test398.fresh(level, "t441_flame");
        List<Entity> spawned = new ArrayList<>();
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayLevelSoundEvent.AtPosition.class, EAR);
        try {
            Test389.step("4.4.1 First Flame sounds", Test441::sounds);
            Test389.step("4.4.1 First Flame sun", () -> sun(level, p, base, spawned));
        } finally {
            MinecraftForge.EVENT_BUS.unregister(EAR);
            for (Entity e : spawned) if (!e.isRemoved()) e.discard();
            FirstFlame.clearForTest();
            QuestManager.setFlag(p, FirstFlame.FLAG, false);
            FirstFlame.resetForTest(p);
            p.getInventory().clearContent();
            p.getCooldowns().removeCooldown(EffectArrows.FIRST_FLAME.get());
        }
    }

    private static void sounds() throws Exception {
        String json;
        try (InputStream in = Test441.class.getResourceAsStream("/assets/rtshop/sounds.json")) {
            json = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String[] ev = {"draw", "full", "shot", "flight", "impact", "brand", "return"};
        int files = 0;
        StringBuilder miss = new StringBuilder();
        for (String e : ev) {
            if (!json.contains("\"first_flame." + e + "\"") || !json.contains("rtshop.subtitle.first_flame_" + e)) miss.append(e).append(' ');
        }
        for (String f : new String[]{"draw", "full", "shot_1", "shot_2", "flight", "impact_1", "impact_2", "impact_3", "brand_1", "brand_2", "brand_3", "return"}) {
            try (InputStream in = Test441.class.getResourceAsStream("/assets/rtshop/sounds/first_flame/" + f + ".ogg")) {
                if (in != null && in.readAllBytes().length > 2000) files++;
                else miss.append(f).append(".ogg ");
            }
        }
        boolean reg = ArrowSounds.FF_DRAW.get() != null && ArrowSounds.FF_IMPACT.get() != null && ArrowSounds.FF_RETURN.get() != null;
        SelfTest.check("4.4.1 the First Flame has seven sounds of its own (draw · full · shot · flight · impact · brand · return — twelve files, with subtitles), "
                        + "heard 48 / 64 / 96 / 24 / 16 blocks away",
                reg && miss.length() == 0 && files == 12 && ArrowSounds.FF_SHOT_VOL == 3.0F && ArrowSounds.FF_FLIGHT_HEAR == 64 && ArrowSounds.FF_IMPACT_VOL == 6.0F
                        && ArrowSounds.FF_BRAND_VOL == 1.5F && ArrowSounds.FF_RETURN_VOL == 1.0F,
                "files " + files + " · missing " + miss);
    }

    private static void sun(ServerLevel level, FakePlayer p, Vec3 at, List<Entity> spawned) {
        p.moveTo(at.x - 6, at.y, at.z);
        QuestManager.setFlag(p, FirstFlame.FLAG, true);
        FirstFlame.check(p);
        String id = FirstFlame.currentId(p);
        // 쏘면 「쩍 — 쿵」 (48칸)
        HEARD.clear();
        int slot = -1;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (FirstFlame.is(p.getInventory().getItem(i))) slot = i;
        ItemStack ff = slot < 0 ? new ItemStack(EffectArrows.FIRST_FLAME.get()) : p.getInventory().getItem(slot);
        Entity made = ((ArrowItem) ff.getItem()).createArrow(level, ff, p);
        boolean shot = made instanceof FirstFlameArrow && heard("rtshop:first_flame.shot", ArrowSounds.FF_SHOT_VOL);
        p.getCooldowns().removeCooldown(EffectArrows.FIRST_FLAME.get());
        // 맞힘: 작은 해가 터지며 빛살 · 땅에 충격파 고리 셋 (2틱 사이로) · 아주 큰 폭음 (96칸)
        HEARD.clear();
        int imp = FirstFlame.impactsForTest, rings = FirstFlame.ringsForTest;
        FirstFlame.impactFx(level, at);
        int ringsNow = FirstFlame.ringsForTest - rings;
        FirstFlame.laterForTest(6);
        boolean impact = FirstFlame.impactsForTest == imp + 1 && ringsNow == 1 && FirstFlame.ringsForTest - rings == 3
                && heard("rtshop:first_flame.impact", ArrowSounds.FF_IMPACT_VOL) && FirstFlame.SUN_RAYS == 24;
        SelfTest.check("4.4.1 the First Flame bursts like a small sun where it hits (flash · 24 rays · a blast heard 96 blocks away) and three shockwave rings run "
                        + "out over the ground one after another (1 · 2 · 3 blocks — the ripple's reach); loosing it booms 48 blocks around",
                shot && impact, "shot " + shot + " · impact " + (FirstFlame.impactsForTest - imp) + " · rings " + ringsNow + " → " + (FirstFlame.ringsForTest - rings)
                        + " · heard " + HEARD);
        // 낙인: 머리 위의 작은 해 (4틱마다) · 1초마다 「치익」 (24칸)
        Mob pig = EntityType.PIG.create(level);
        pig.moveTo(at.x + 3, at.y, at.z, 0, 0);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setSilent(true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        pig.setHealth(500);
        level.addFreshEntity(pig);
        spawned.add(pig);
        HEARD.clear();
        int suns = FirstFlame.brandSunsForTest;
        FirstFlame.brand(pig, p, made, 3F);
        FirstFlame.tickForTest(20);
        boolean brand = FirstFlame.brandSunsForTest - suns == 5 && heard("rtshop:first_flame.brand", ArrowSounds.FF_BRAND_VOL) && pig.getHealth() < 500;
        FirstFlame.tickForTest(100);
        // 돌아옴: 금빛 혜성이 8틱에 걸쳐 주인 손으로 · 「쿵」
        HEARD.clear();
        int steps = FirstFlame.cometStepsForTest;
        FirstFlame.comeBack(level, at.add(10, 0, 0), p, id);
        FirstFlame.laterForTest(FirstFlame.COMET_TICKS + 2);
        boolean comet = FirstFlame.cometStepsForTest - steps == FirstFlame.COMET_TICKS && heard("rtshop:first_flame.return", ArrowSounds.FF_RETURN_VOL);
        SelfTest.check("4.4.1 the First Flame's brand shows a small sun over the target that flares with a hiss every second, and the spark flies home as a golden comet "
                        + "over 8 ticks with a thud at the hand",
                brand && comet, "brand suns " + (FirstFlame.brandSunsForTest - suns) + " · hp " + pig.getHealth() + " · comet " + (FirstFlame.cometStepsForTest - steps)
                        + " · heard " + HEARD);
        if (made instanceof FirstFlameArrow fa && !fa.isRemoved()) fa.discard();
    }
}
