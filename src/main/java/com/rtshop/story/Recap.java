package com.rtshop.story;

import com.rtshop.RtShop;
import com.rtshop.net.RecapPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.quest.QuestData;
import com.rtshop.quest.QuestManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 4.9.5 「다시 쓴 연대기」 (사용자 12-12 14:22 「이미 1장을 진행한 사람들이 나중에 니코나 힐데 등이 나올 때 혼동하지 않도록 요약이나 설명 등으로 변경된 스토리를 알려 주면」 —
 * 시안 나 「화면」): 이야기를 다시 쓰기 (4.5.0 서장 · 1장 ~ 4.9.0 종장) 전에 진행한 캐릭터에게 한 번, 지나온 장의 바뀐 줄거리와 만난 사람을 보여 주는 화면.
 * <ul>
 * <li><b>예전 판으로 지나온 장</b>: 다시 쓸 때 다른 퀘스트에 합쳐져 없어진 퀘스트 (QuestManager.S5 ~ S9_MERGED) 를 끝낸 기록이 있으면 — 새로 시작한 사람은 그 퀘스트를 끝낼 수 없다.</li>
 * <li><b>열리는 장</b>: 그 장의 마지막 퀘스트를 끝낸 장만 (스포일러 없음). 종장은 「천 년 묵은 재」 까지 (곶의 이야기는 4.9.0 에서 새로 생겨 예전 판이 없다).</li>
 * <li>접속하고 5초 뒤, 예전 판으로 지나온 장이 하나라도 있으면 한 번 자동으로 연다 (표식 recap_v1). 언제든 /rtshop recap, 운영자는 /rtshop recap &lt;플레이어&gt;.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class Recap {
    private Recap() {
    }

    /** 이 표식이 있으면 자동으로 한 번 연 뒤다. */
    public static final String SHOWN_FLAG = "recap_v1";
    public static final int LOCKED = 0, PROGRESS = 1, DONE = 2, DONE_OLD = 3;

    /** 장: 이름 · 끝내면 열리는 퀘스트 · 장의 퀘스트 앞자리 · 예전 판의 표시 (다시 쓸 때 합쳐져 없어진 퀘스트). */
    public record Part(String id, String unlock, String prefix, List<String> oldMarks) {
    }

    public static List<Part> parts() {
        List<String> c1 = new ArrayList<>(QuestManager.S5_MERGED);
        return List.of(
                new Part("c1", "story_1_42", "story_1_", c1),
                new Part("c2", "story_2_26", "story_2_", QuestManager.S6_MERGED),
                new Part("c3", "story_3_39", "story_3_", QuestManager.S7_MERGED),
                new Part("c4", "story_4_29", "story_4_", new ArrayList<>(QuestManager.S8_MERGED.keySet())),
                new Part("c5", "story_5_11", "story_5_", new ArrayList<>(QuestManager.S9_MERGED.keySet())));
    }

    /** 장마다의 상태 (LOCKED · PROGRESS · DONE · DONE_OLD). */
    public static int[] states(QuestData.Progress pr) {
        List<Part> ps = parts();
        int[] out = new int[ps.size()];
        for (int i = 0; i < ps.size(); i++) {
            Part p = ps.get(i);
            boolean old = false;
            for (String id : p.oldMarks()) {
                if (pr.completed.contains(id)) {
                    old = true;
                    break;
                }
            }
            if (pr.completed.contains(p.unlock())) {
                out[i] = old ? DONE_OLD : DONE;
                continue;
            }
            boolean started = old || (p.id().equals("c1") && pr.completed.stream().anyMatch(q -> q.startsWith("story_0_")));
            if (!started) {
                for (String q : pr.completed) {
                    if (q.startsWith(p.prefix())) {
                        started = true;
                        break;
                    }
                }
            }
            if (!started) {
                for (String q : pr.active.keySet()) {
                    if (q.startsWith(p.prefix())) {
                        started = true;
                        break;
                    }
                }
            }
            out[i] = started ? PROGRESS : LOCKED;
        }
        return out;
    }

    /** 예전 판으로 지나온 장이 하나라도 있나 (자동으로 열지 정한다). */
    public static boolean playedOld(QuestData.Progress pr) {
        for (Part p : parts()) {
            for (String id : p.oldMarks()) {
                if (pr.completed.contains(id)) return true;
            }
        }
        return false;
    }

    /** 이 사람에게 화면을 연다. */
    public static void open(ServerPlayer p, boolean auto) {
        QuestData.Progress pr = QuestManager.progressOf(p);
        int[] st = states(pr);
        List<String> ids = new ArrayList<>();
        for (Part part : parts()) ids.add(part.id());
        sentForTest++;
        if (p instanceof net.minecraftforge.common.util.FakePlayer || p.connection == null) return;   // 시험용 가짜 플레이어 · 끊긴 사람
        ShopNet.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new RecapPacket(auto, playedOld(pr), ids, st));
    }

    // ------------------------------------------------------------------ 접속 때 한 번

    private static final Map<UUID, Integer> PENDING = new ConcurrentHashMap<>();
    /** 점검용 */
    public static int sentForTest, autoForTest;

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Recap.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        // 이야기 퀘스트의 옮기기 (migrateStory*) 가 끝난 뒤에 보도록 5초 뒤에
        if (event.getEntity() instanceof ServerPlayer p) PENDING.put(p.getUUID(), 100);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        try {
            onServerTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Recap.onServerTick", rtshop$t);
        }
    }

    private static void onServerTick$safe(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING.isEmpty() || event.getServer() == null) return;
        MinecraftServer server = event.getServer();
        for (Map.Entry<UUID, Integer> e : new ArrayList<>(PENDING.entrySet())) {
            int left = e.getValue() - 1;
            if (left > 0) {
                PENDING.put(e.getKey(), left);
                continue;
            }
            PENDING.remove(e.getKey());
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null) maybeAuto(p);
        }
    }

    /** 예전 판으로 지나온 장이 있고 아직 한 번도 열지 않았으면 연다 (알림과 함께). */
    public static boolean maybeAuto(ServerPlayer p) {
        QuestData.Progress pr = QuestManager.progressOf(p);
        if (pr.flags.contains(SHOWN_FLAG)) return false;
        pr.flags.add(SHOWN_FLAG);
        QuestData.get(p.server).dirty();
        if (!playedOld(pr)) return false;
        MutableComponent msg = Component.translatable("rtshop.recap.notice").withStyle(ChatFormatting.GOLD);
        msg.append(Component.literal(" "));
        msg.append(Component.translatable("rtshop.recap.open_link").withStyle(st -> st.withColor(ChatFormatting.YELLOW).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/rtshop recap"))));
        com.rtshop.notice.Notice.send(p, msg);
        open(p, true);
        autoForTest++;
        return true;
    }

    // ------------------------------------------------------------------ 명령어

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("Recap.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rtshop").then(Commands.literal("recap")
                .executes(ctx -> {
                    open(ctx.getSource().getPlayerOrException(), false);
                    return 1;
                })
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer t = EntityArgument.getPlayer(ctx, "player");
                    open(t, false);
                    ctx.getSource().sendSuccess(() -> Component.translatable("rtshop.recap.sent", t.getDisplayName()), true);
                    return 1;
                }))));
    }
}
