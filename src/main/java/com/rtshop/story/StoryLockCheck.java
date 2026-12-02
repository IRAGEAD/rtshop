package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.92.1 (R-1, 사용자 12-01 "모든 문제들이 다시는 발생하지 않도록"): 이야기 잠금(단계별 생성 · 결계)이 **조용히** 꺼져 있는 일을 없앤다.
 * 11-30 의 "모든 보스가 진행과 상관없이 나온다" 는 잠금이 걸리지 않았는데 아무도 그 사실을 알 수 없었던 것이 문제를 키웠다.
 * 서버가 켜질 때 로그에, 운영자가 들어올 때 채팅에, `/rtshop staged` 에 — 아래 가운데 하나라도 해당하면 노란 줄로 알린다:
 * ① staged_structures.json 의 enabled 가 false ② seals.json 의 enabled 가 false
 * ③ 풀려 있는데 이 월드의 누구도 거기까지 진행하지 않은 건축물 (unlock all · 진행 기록만 지운 월드) → /rtshop staged relock
 * ④ 보스의 모드는 있는데 표식을 주는 퀘스트가 없어 꺼진 결계 (story.json 이 옛 판이거나 손으로 고친 판)
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StoryLockCheck {
    private StoryLockCheck() {
    }

    /** 문제마다 {한국어, 영어}. 없으면 빈 목록. */
    public static List<String[]> problems(MinecraftServer server) {
        List<String[]> out = new ArrayList<>();
        try {
            boolean story = QuestManager.loaded().quests.containsKey("story_1_01");
            if (!story) return out;   // 이야기를 쓰지 않는 서버는 잠글 것이 없다
            if (!StagedStructures.get().enabled) {
                out.add(new String[]{"이야기 건축물의 단계별 생성이 꺼져 있습니다 (config/rtshop/staged_structures.json 의 enabled 가 false) — 모든 보스 건축물이 처음부터 생깁니다.",
                        "Staged story structures are OFF (enabled is false in config/rtshop/staged_structures.json) — every boss structure generates from the start."});
            } else {
                List<String> free = StagedStructures.unearned(server);
                if (!free.isEmpty()) {
                    String ids = String.join(", ", free.subList(0, Math.min(4, free.size()))) + (free.size() > 4 ? " …" : "");
                    out.add(new String[]{"이야기 건축물 " + free.size() + "곳이 진행과 상관없이 풀려 있습니다 (" + ids + ") — 새 땅에 바로 생깁니다. 다시 잠그려면 /rtshop staged relock",
                            free.size() + " story structures are unlocked although nobody has got that far (" + ids + ") — they generate in new terrain right away. Lock them again with /rtshop staged relock"});
                }
            }
            StorySeals c = StorySeals.get();
            if (!c.enabled) {
                out.add(new String[]{"이야기 결계가 꺼져 있습니다 (config/rtshop/seals.json 의 enabled 가 false) — 누구나 모든 보스와 싸울 수 있습니다.",
                        "Story seals are OFF (enabled is false in config/rtshop/seals.json) — anyone can fight every boss."});
            } else {
                List<String> off = new ArrayList<>();
                for (StorySeals.Seal s : c.seals.values()) {
                    if (s.bosses.isEmpty() || StorySeals.active(s)) continue;
                    String boss = s.bosses.get(0);
                    int i = boss.indexOf(':');
                    if (i > 0 && (boss.startsWith("minecraft:") || ModList.get().isLoaded(boss.substring(0, i)))) off.add(s.id);
                }
                if (!off.isEmpty()) {
                    out.add(new String[]{"결계 " + off.size() + "개가 꺼져 있습니다 (" + String.join(", ", off) + ") — 그 표식을 주는 퀘스트가 없습니다. story.json 이 옛 판이면 /rtshop defaults update all",
                            off.size() + " seals are off (" + String.join(", ", off) + ") — no quest grants their flag. If story.json is an old one: /rtshop defaults update all"});
                }
            }
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] 이야기 잠금 점검을 하지 못했습니다: {}", t.toString());
        }
        return out;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onStarted(ServerStartedEvent event) {
        try {
            onStarted$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StoryLockCheck.onStarted", rtshop$t);
        }
    }

    private static void onStarted$safe(ServerStartedEvent event) {
        for (String[] w : problems(event.getServer())) RtShop.LOGGER.warn("[rtshop] 이야기 잠금: {}", w[0]);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StoryLockCheck.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !com.rtshop.util.Perm.op(p)) return;
        for (String[] w : problems(p.server)) {
            p.sendSystemMessage(Component.literal("[RT Shop] ⚠ " + w[StoryText.en(p) ? 1 : 0]).withStyle(ChatFormatting.YELLOW));
        }
    }
}
