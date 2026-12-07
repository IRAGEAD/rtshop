package com.rtshop.client;

import com.rtshop.net.QuestHudPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.monster.Monster;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 서버가 보내 준 진행 중인 퀘스트 목록 (퀘스트 HUD 용). */
public final class ClientQuestHud {
    private ClientQuestHud() {
    }

    public static volatile List<QuestHudPacket.Entry> entries = List.of();
    /** 3.95.0 (FB-1): 서버가 어디서나 보고를 켜 두었는가. */
    public static volatile boolean remote;
    /** 점검용: 화면 점검 동안에는 저절로 열지 않는다 (다른 점검의 화면을 가로채지 않게 — 3.95.0 의 전용 단계에서만 켬). */
    public static volatile boolean suppressForTest;
    /** 점검용: 마지막으로 저절로 보낸 보고 (퀘스트 ID, 없으면 ""). */
    public static volatile String lastReportForTest = "";
    /** 3.95.0 (FB-1): 목표를 막 다 채운 퀘스트 → 다 채운 때 (틱). 조용해지면 그 자리에서 보고 대화를 연다. */
    private static final Map<String, Long> PENDING = new LinkedHashMap<>();
    /** 첫 목록(접속 직전에 이미 다 한 것)은 저절로 열지 않는다. */
    private static boolean primed;
    private static long ticks, lastHurt = -1000, lastOpen = -1000;
    /** 기다리는 틀: 다 채운 뒤 이만큼(틱) 지나서, 다친 뒤 이만큼 조용해야, 한 번 연 뒤 이만큼 쉬고. */
    static final int AFTER_DONE = 40, AFTER_HURT = 60, BETWEEN = 100;
    /** 이 거리 안에 적이 있으면 열지 않는다. */
    static final double MONSTER_RANGE = 12;

    public static void set(List<QuestHudPacket.Entry> list) {
        set(list, remote);
    }

    public static void set(List<QuestHudPacket.Entry> list, boolean remoteOn) {
        Set<String> wasReady = new HashSet<>();
        for (QuestHudPacket.Entry e : entries) if (e.ready()) wasReady.add(e.id());
        entries = List.copyOf(new ArrayList<>(list));
        remote = remoteOn;
        synchronized (PENDING) {
            if (primed && remoteOn) {
                for (QuestHudPacket.Entry e : entries) {
                    // 현상금 받기("_bounty") 같은 HUD 의 다른 줄은 빼고, 퀘스트만
                    if (e.ready() && !e.id().startsWith("_") && !wasReady.contains(e.id())) PENDING.putIfAbsent(e.id(), ticks);
                }
            }
            // 다른 길로 보고했거나 그만둔 것은 뺀다
            PENDING.keySet().removeIf(id -> entries.stream().noneMatch(e -> e.id().equals(id) && e.ready()));
            primed = true;
        }
        try {
            QuestMapMarks.update(entries);   // 3.85 (M-5): 퀘스트 위치를 지도에
        } catch (Throwable ignored) {
        }
    }

    public static void clear() {
        entries = List.of();
        remote = false;
        synchronized (PENDING) {
            PENDING.clear();
            primed = false;
        }
        QuestMapMarks.reset();
    }

    /** 3.95.0 (FB-1): 이 퀘스트의 보고 대화가 조용해지기를 기다리는 중인가 (HUD 의 한 줄). */
    public static boolean isPending(String id) {
        synchronized (PENDING) {
            return remote && ClientConfig.get().remoteAutoOpen && PENDING.containsKey(id);
        }
    }

    /** 3.95.0 (FB-1): 보고를 기다리는 퀘스트 (점검용). */
    public static List<String> pendingForTest() {
        synchronized (PENDING) {
            return new ArrayList<>(PENDING.keySet());
        }
    }

    /** 3.95.0 (FB-1): 점검용 — 시계를 앞으로 돌린다 (기다리는 틀을 건너뛴다). */
    public static void fastForwardForTest(int t) {
        ticks += t;
    }

    /** 지금 조용한가: 열린 창 없음 · 살아 있음 · 날지 않음 · 최근에 다치지 않음 · 가까이에 적 없음. */
    static String quietReason(Minecraft mc) {
        if (mc.player == null || mc.level == null) return "no player";
        if (mc.screen != null) return "screen";
        if (!mc.player.isAlive() || mc.player.isSpectator()) return "dead";
        if (mc.player.isFallFlying()) return "flying";
        if (ticks - lastHurt < AFTER_HURT) return "hurt";
        if (ticks - lastOpen < BETWEEN) return "rest";
        boolean foe = !mc.level.getEntitiesOfClass(Monster.class, mc.player.getBoundingBox().inflate(MONSTER_RANGE), m -> m.isAlive() && !m.isInvisible()).isEmpty();
        return foe ? "monster" : "";
    }

    /** 클라이언트 틱마다 (ClientEvents). */
    public static void tick() {
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (mc.player.hurtTime > 0) lastHurt = ticks;
        String id = null;
        synchronized (PENDING) {
            if (PENDING.isEmpty() || !remote || !ClientConfig.get().remoteAutoOpen || suppressForTest) return;
            for (Map.Entry<String, Long> e : PENDING.entrySet()) {
                if (ticks - e.getValue() >= AFTER_DONE) {
                    id = e.getKey();
                    break;
                }
            }
            if (id == null || !quietReason(mc).isEmpty()) return;
            PENDING.remove(id);
        }
        lastOpen = ticks;
        lastReportForTest = id;
        if (mc.player.connection != null) ClientCmd.send("rtshop quest remote report " + id);
    }
}
