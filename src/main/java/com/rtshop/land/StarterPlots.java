package com.rtshop.land;

import com.rtshop.RtShop;
import com.rtshop.job.Jobs;
import com.rtshop.land.LandData.Claim;
import com.rtshop.land.LandData.Land;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 초보 농지: 농부(설정의 starterPlotJob) 선행 퀘스트를 시작했거나 그 직업을 얻은 플레이어에게 "starter" 묶음의 빈 구획 하나를 무료로 준다.
 * 한 사람당 한 번만 받는다. 반환하면 다시 묶음으로 돌아가 다음 초보 농부에게 간다.
 * 3.88 (사용자 11-29 15:50, N-21): 전에는 농부가 되어야 받았다 — 이제 선행 퀘스트를 받는 순간 준다. 퀘스트를 잠시 그만두거나
 * 직업을 내려놓아도 그대로 두고, 다른 생활 직업을 고르면(농부의 길을 떠나면) 회수한다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID)
public final class StarterPlots {
    private StarterPlots() {
    }

    /**
     * 3.88 (N-21): 초보 농지를 가질 수 있는가 — 같은 칸(생활)에 다른 직업이 없고, 농부이거나 농부 선행 퀘스트를 시작했다
     * (받아 둔 단계 · 깬 단계 · 잠시 그만둠 · 끝까지 깨서 직업을 엶 · 농부를 내려놓음 모두 — QuestManager.jobChainTouched).
     */
    public static boolean eligible(ServerPlayer p) {
        LandConfig cfg = LandConfig.get();
        if (cfg.starterPlotJob.isEmpty()) {
            return false;
        }
        return com.rtshop.quest.QuestManager.hasOtherJob(p, cfg.starterPlotJob) == null
                && (Jobs.has(p, cfg.starterPlotJob) || com.rtshop.quest.QuestManager.jobChainTouched(p, cfg.starterPlotJob));
    }

    /** 직업이 바뀐 뒤, 직업 선행 퀘스트를 받은 뒤, 접속할 때 부른다. 줄 것이 있으면 주고, 설정에 따라 회수한다. */
    public static void check(ServerPlayer p) {
        try {
            LandConfig cfg = LandConfig.get();
            if (cfg.starterPlotJob.isEmpty() || cfg.starterPlotGroup.isEmpty()) {
                return;
            }
            LandData data = LandData.get(p.server);
            if (!eligible(p)) {
                if (cfg.starterPlotReturnWhenJobLost) {
                    String other = com.rtshop.quest.QuestManager.hasOtherJob(p, cfg.starterPlotJob);
                    for (Land l : data.landsOf(p.getUUID())) {
                        if (l.plot && cfg.starterPlotGroup.equals(l.group)) {
                            PlotManager.resetToSale(data, l);
                            net.minecraft.network.chat.MutableComponent msg = other == null ? Component.translatable("rtshop.plot.starter_revoked", l.name)
                                    : Component.translatable("rtshop.plot.starter_revoked_other", jobName(p, other), l.name);
                            com.rtshop.notice.Notice.send(p, msg.withStyle(ChatFormatting.YELLOW));
                        }
                    }
                }
                return;
            }
            if (data.starterGiven(p.getUUID())) {
                return;
            }
            Land free = null;
            for (Land l : data.lands()) {
                if (l.forSale() && cfg.starterPlotGroup.equals(l.group) && (free == null || l.id < free.id)) {
                    free = l;
                }
            }
            if (free == null) {
                com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.plot.starter_none").withStyle(ChatFormatting.GOLD));
                for (ServerPlayer op : p.server.getPlayerList().getPlayers()) {
                    if (com.rtshop.util.Perm.op(op) && op != p) {
                        com.rtshop.notice.Notice.send(op, Component.translatable("rtshop.plot.starter_none_op", p.getGameProfile().getName())
                                .withStyle(ChatFormatting.GOLD));
                    }
                }
                return;
            }
            give(data, free, p);
        } catch (Throwable t) {
            RtShop.LOGGER.warn("[rtshop] starter plot check failed", t);
        }
    }

    /** 초보 농지를 준다 (무료, 반환해도 돈은 없음). */
    public static void give(LandData data, Land land, ServerPlayer p) {
        land.owner = p.getUUID();
        land.ownerName = p.getGameProfile().getName();
        land.paid = 0;
        land.defaultPerms = 0;
        land.members.clear();
        data.setStarterGiven(p.getUUID(), true);
        data.touch();
        Claim c = PlotManager.plotClaim(land);
        int x = c == null ? 0 : (c.x0 + c.x1) / 2, z = c == null ? 0 : (c.z0 + c.z1) / 2;
        // 3.88 (N-21): 선행 퀘스트를 시작해서 받았으면 그 말로 (농부가 된 것을 축하하는 말은 농부일 때만)
        boolean farmer = Jobs.has(p, LandConfig.get().starterPlotJob);
        com.rtshop.notice.Notice.send(p, Component.translatable(farmer ? "rtshop.plot.starter_given" : "rtshop.plot.starter_given_quest",
                        land.name, c == null ? 0 : c.area(), x, z)
                .withStyle(ChatFormatting.GREEN));
        com.rtshop.notice.Notice.send(p, Component.translatable("rtshop.plot.starter_hint").withStyle(ChatFormatting.GRAY));
        RtShop.LOGGER.info("[rtshop] {} 에게 초보 농지 '{}' 를 주었습니다", p.getGameProfile().getName(), land.name);
    }

    private static String jobName(ServerPlayer p, String id) {
        com.rtshop.job.JobConfig.JobDef d = com.rtshop.job.JobConfig.get().job(id);
        return d == null ? id : com.rtshop.story.StoryText.t(p, d.name);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("StarterPlots.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            check(sp);
        }
    }
}
