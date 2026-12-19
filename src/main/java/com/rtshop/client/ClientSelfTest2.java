package com.rtshop.client;

import com.rtshop.enhance.Enhance;
import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import com.rtshop.shop.ShopServer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import static com.rtshop.client.ClientSelfTest.check;
import static com.rtshop.client.ClientSelfTest.onServer;
import static com.rtshop.client.ClientSelfTest.shot;

/**
 * 화면 자체 점검의 뒷부분 (3.19 부터 덧붙인 것들). 한 단계 = 목록의 한 칸이고, 각 단계가 다음 단계까지 기다릴 틱 수를 정한다.
 * ClientSelfTest 가 순서대로 부른다.
 */
final class ClientSelfTest2 {
    // 4.10.8 (아래 단계들이 쓰는 것 — 단계 목록보다 먼저 선언해야 한다)
    private static String day41010Before = "";   // 4.10.10
    private static String day41010Fish;
    private static String live450 = "";   // 4.10.11: 서버 경매 화면의 시험 상태
    private static final net.minecraft.world.entity.EquipmentSlot[] GA_SLOTS = {net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
    private static final String[] GA_ITEMS = {"netherite_prior_robe_head", "netherite_prior_robe_chest", "netherite_prior_robe_legs", "netherite_prior_robe_feet"};
    private static final ItemStack[] ga4108Old = new ItemStack[4];
    private static boolean ga4108, ga4108WasFight;
    private static int ga4108Models;

    /** 읽기 화면 점검에서 잠깐 끝낸 것으로 적어 두는 퀘스트 (점검이 끝나면 되돌린다). */
    private static final String[] READ_QUESTS = {"story_1_04", "story_1_30", "story_2_25", "story_3_33", "story_3_36"};
    private static final java.util.Map<String, Boolean> READ_HAD = new java.util.HashMap<>();

    private ClientSelfTest2() {
    }

    interface Step {
        void run(Minecraft mc);
    }

    /** 3.84: 내려놓기 점검에 세운 직업 안내인. */
    private static volatile int RESIGN_NPC_384 = -1;
    /** 3.86: 레이드 그림 점검 동안 바꾼 설정 (art · requireKill · uiTitle). */
    private static volatile String[] RAID_SAVE_386;
    private static final List<Step> STEPS = new ArrayList<>();
    private static final List<String> PORTRAIT_IDS = new ArrayList<>(), PORTRAIT_SHOW = new ArrayList<>(), PORTRAIT_OLD_BLANK = new ArrayList<>(),
            PORTRAIT_OLD_CLIPPED = new ArrayList<>(), PORTRAIT_ICON = new ArrayList<>(), PORTRAIT_ODD = new ArrayList<>(), PORTRAIT_BAD = new ArrayList<>();
    private static int PORTRAIT_I;
    private static long PORTRAIT_T0;
    /** 몹 그림 시험에 쓰는 시간 (모드팩 전체에서는 몹이 수백, 소프트웨어 그리기라 느리다). */
    private static final long PORTRAIT_BUDGET_MS = 150_000L;
    private static boolean TIP_FIT_378;
    private static String TIP_INFO_378 = "";

    /** 시험용: 마우스 자리에 아주 긴 설명 창을 띄우는 화면 (lines 줄). */
    static final class LongTipScreen extends net.minecraft.client.gui.screens.Screen {
        private final java.util.List<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();

        LongTipScreen(int n) {
            super(net.minecraft.network.chat.Component.literal("long tooltip"));
            lines.add(net.minecraft.network.chat.Component.literal("아주 긴 설명의 이름 줄 (Long tooltip title)").withStyle(net.minecraft.ChatFormatting.GOLD));
            for (int i = 1; i < n; i++) {
                lines.add(net.minecraft.network.chat.Component.literal(i + ". 설명 줄 — line " + i).withStyle(i % 2 == 0 ? net.minecraft.ChatFormatting.GRAY : net.minecraft.ChatFormatting.AQUA));
            }
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            g.renderComponentTooltip(font, lines, width / 2 - 60, height / 2);
        }
    }

    private static int EXAMINE_SLOT_378;
    private static ItemStack EXAMINE_KEEP_378 = ItemStack.EMPTY;
    private static boolean EXAMINE_HID_378;
    private static String EXAMINE_INFO_378 = "";

    /** 시험용: 몹 그림을 한 화면에 늘어놓는다 (before = 예전 방식). */
    static final class PortraitGrid extends net.minecraft.client.gui.screens.Screen {
        private final List<String> ids;
        private final boolean before;

        PortraitGrid(List<String> ids, boolean before) {
            super(net.minecraft.network.chat.Component.literal("portraits"));
            this.ids = new ArrayList<>(ids);
            this.before = before;
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, 0xFF2A1A10);
            int box = 40, cols = Math.max(1, (width - 6) / (box + 4));
            for (int i = 0; i < ids.size(); i++) {
                int x = 4 + (i % cols) * (box + 4), y = 4 + (i / cols) * (box + 10);
                if (y + box > height) break;
                g.fill(x, y, x + box, y + box, 0xFF24160C);
                if (before) MobPortrait.drawLegacyForTest(g, ids.get(i), x, y, box, 30F);
                else MobPortrait.draw(g, ids.get(i), x, y, box, 30F);
                String nm = ids.get(i).substring(ids.get(i).indexOf(':') + 1);
                g.pose().pushPose();
                g.pose().translate(x, y + box + 1, 0);
                g.pose().scale(0.5F, 0.5F, 1F);
                g.drawString(font, nm.length() > 18 ? nm.substring(0, 18) : nm, 0, 0, 0xFFFFFFFF, false);
                g.pose().popPose();
            }
            g.drawString(font, before ? "BEFORE (hitbox scale)" : "NOW (measured fit)", width - 130, height - 10, 0xFFFFD866, false);
        }
    }
    private static final java.util.List<Integer> LOOK_IDS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static long ABSENT_377;
    private static int ABSENT_ID_377 = -1;
    private static boolean GONE_377;
    private static String GONE_INFO_377 = "";
    /** 3.71: 점검용 동행 NPC 의 엔티티 번호. */
    static volatile int COMPANION_ID = -1;
    private static volatile net.minecraft.core.BlockPos ANVIL_364;
    private static volatile net.minecraft.core.BlockPos LB_390;
    private static volatile long LB_EYES_3901, LB_SH_3901;
    private static volatile int PARTY_ZOMBIE_391 = -1;
    private static volatile String PARTY_STYLE_391 = "plate";
    private static volatile boolean PARTY_GLOW_BEFORE_391;
    private static volatile net.minecraft.core.Direction LB_FACING_390 = net.minecraft.core.Direction.SOUTH;
    private static volatile float[] LB_ROT_390;
    private static volatile long LB_DRAWN_390, LB_TIME_390 = -1L;
    private static final java.util.List<java.util.UUID> LB_FAKES_390 = new java.util.ArrayList<>();
    private static volatile float[] ANVIL_ROT_364;
    private static long ANVIL_DRAWN_364;
    private static long ANVIL_ADD_375, ANVIL_SH_375;
    private static volatile String LIFE_376;
    private static volatile long LOOK_DRAWN;
    private static volatile int npc = -1;
    static volatile int qnpc = -1;
    static volatile net.minecraft.core.BlockPos orbPos;
    static volatile int magicSkills;
    static volatile double[] magicFail;
    static volatile String magicBefore = "";
    static volatile int prevSel;
    static volatile ItemStack prevSlot8 = ItemStack.EMPTY;
    static final java.util.List<ItemStack> savedInv = new java.util.ArrayList<>();
    private static volatile int landId = -1;
    private static volatile int farmA = -1, farmB = -1;
    private static volatile int dishIdx = -1;
    private static volatile String lifeJob = "";
    static volatile String permResult = "";
    static volatile String stackResult = "";
    static volatile ItemStack stackKeep = ItemStack.EMPTY;
    /** 3.90.1 (P-14): 진홍의 달의 게이지가 무기를 바꿔 들어도 남는가. */
    static volatile String gaugeResult = "";
    static volatile net.minecraft.world.item.Item gaugeItem;
    static volatile int gaugeBefore;
    static volatile float gaugeBack;

    static int count() {
        return STEPS.size();
    }

    static void run(Minecraft mc, int k) {
        STEPS.get(k).run(mc);
    }

    private static int MAP_FIRST = -9;

    private static net.minecraft.world.entity.Entity RADAR_NPC;

    // 3.91.2 (V-3) 맨손 캐기 재현용
    private static final StringBuilder bareLog = new StringBuilder();
    private static final boolean[] bareCancel = new boolean[2], bareSeen = new boolean[2], bareStart = new boolean[2], bareSwing = new boolean[2];
    private static java.util.function.Consumer<net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock> bareLeftListener;
    private static volatile int barePhase;
    private static net.minecraft.world.level.GameType bareGm;
    private static net.minecraft.world.item.ItemStack bareHeld;
    private static double[] bareFrom;
    private static final java.util.Map<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState> bareWall = new java.util.LinkedHashMap<>();
    private static java.util.function.Consumer<net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered> bareListener;
    private static volatile float bareYaw;
    private static volatile net.minecraft.core.BlockPos bareTarget;

    /** 시험 자리의 블록 하나를 바꾼다 (처음 것을 bareWall 에 적어 두었다가 끝에 돌려놓음). */
    private static void bareSet(net.minecraft.server.level.ServerLevel lv, net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        bareWall.putIfAbsent(pos.immutable(), lv.getBlockState(pos));
        lv.setBlockAndUpdate(pos, state);
    }

    /**
     * 4.1.1: 누르기 직전 화면 쪽 시점 — 열린 화면 · 카메라 · 시점 · 방향이 벽을 보게 바로잡고 표적을 다시 고른다.
     * 무엇을 바로잡았는지와 다시 고른 표적을 적는다 (모드팩 화면 시험에서 두 번 잇달아 hit MISS · event none 이었다 — 다음에 까닭을 알 수 있게).
     */
    private static String bareAim(Minecraft mc) {
        StringBuilder b = new StringBuilder();
        net.minecraft.client.player.LocalPlayer pl = mc.player;
        float yaw = net.minecraft.util.Mth.wrapDegrees(pl.getYRot()), want = net.minecraft.util.Mth.wrapDegrees(bareYaw);
        b.append("at ").append(String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", pl.getX(), pl.getY(), pl.getZ())).append(" ground ").append(pl.onGround())
                .append(" yaw ").append(Math.round(yaw)).append("/").append(Math.round(want)).append(" pitch ").append(Math.round(pl.getXRot()));
        java.util.List<String> fixed = new java.util.ArrayList<>();
        if (mc.screen != null) {
            fixed.add("screen " + mc.screen.getClass().getSimpleName());
            mc.setScreen(null);
        }
        if (mc.getCameraEntity() != pl) {
            fixed.add("camera " + (mc.getCameraEntity() == null ? "null" : mc.getCameraEntity().getClass().getSimpleName()));
            mc.setCameraEntity(pl);
        }
        if (mc.options.getCameraType() != net.minecraft.client.CameraType.FIRST_PERSON) {
            fixed.add("view " + mc.options.getCameraType());
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        }
        if (Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - want)) > 1F || Math.abs(pl.getXRot()) > 1F) {
            fixed.add("turn");
            pl.setYRot(want);
            pl.yRotO = want;
            pl.setYHeadRot(want);
            pl.yBodyRot = want;
            pl.setXRot(0F);
            pl.xRotO = 0F;
        }
        try {   // 공격 키를 막는 대기 (Minecraft.missTime — 마우스를 다시 잡을 때 10000 이 됨) · 손이 바쁨
            Integer miss = net.minecraftforge.fml.util.ObfuscationReflectionHelper.getPrivateValue(Minecraft.class, mc, "f_91078_");
            if (miss != null && miss > 0) {
                fixed.add("miss " + miss);
                net.minecraftforge.fml.util.ObfuscationReflectionHelper.setPrivateValue(Minecraft.class, mc, 0, "f_91078_");
            }
        } catch (Throwable e) {
            b.append(" miss ?");
        }
        if (pl.isHandsBusy()) b.append(" busy");
        if (pl.isUsingItem()) b.append(" using");
        net.minecraft.core.BlockPos t = bareTarget;
        if (t != null && mc.level != null) {
            net.minecraft.world.level.block.state.BlockState st = mc.level.getBlockState(t);
            b.append(" wall ").append(st.is(net.minecraft.world.level.block.Blocks.STONE) ? "stone" : st.getBlock().getDescriptionId());
        }
        mc.gameRenderer.pick(1.0F);
        net.minecraft.world.phys.HitResult h = mc.hitResult;
        b.append(" fixed ").append(fixed.isEmpty() ? "-" : String.join("+", fixed)).append(" hit ").append(h == null ? "null" : h.getType());
        if (h instanceof net.minecraft.world.phys.BlockHitResult bh && t != null) b.append(bh.getBlockPos().equals(t) ? " (the wall)" : " (" + bh.getBlockPos().toShortString() + ")");
        return b.toString();
    }

    private static void waitTicks(int n) {
        ClientSelfTest.wait = n;
    }

    private static void add(Step s) {
        STEPS.add(s);
    }

    /** 칸 모양으로 구획을 하나 만든다 (청크를 불러오지 않는다). */
    private static LandData.Land plot(net.minecraft.server.level.ServerPlayer sp, String name, long price, int x0, int z0, int w, int h,
                                      java.util.function.BiPredicate<Integer, Integer> in) {
        LandData data = LandData.get(sp.server);
        LandData.Claim c = new LandData.Claim();
        c.dim = LandManager.dim(sp.level());
        c.type = "plot";
        c.x0 = x0;
        c.z0 = z0;
        c.x1 = x0 + w - 1;
        c.z1 = z0 + h - 1;
        c.y0 = sp.level().getMinBuildHeight();
        c.y1 = sp.level().getMaxBuildHeight() - 1;
        BitSet m = new BitSet(w * h);
        for (int z = 0; z < h; z++) {
            for (int x = 0; x < w; x++) {
                if (in.test(x, z)) m.set(z * w + x);
            }
        }
        c.mask = m;
        LandData.Land l = data.createPlot(name, price);
        data.addClaim(l, c);
        return l;
    }

    /** 시험용 농경지 모양 (PlotBrowser.packMask 형식): 아모노스 맵 동쪽의 실제 밀밭 두 곳. */
    private static final String FIELD_A = "eNpl0sENgzAMhWFXHOihEhNUHSWjhdEySkbgmAOKC7b/iNKePsUP24GKiDxfYr9Vs6OoOqrqbNg0ak2jduIRJQ8dYV1AopQJKyf2WAHSwX5gIjTRaPbNovWJD6U8OjIj08fGa4Rt1kJ2joiN6LHG2ddgWZU7csz2CQP9esFx5RTv8IZ6DY9NfxqOERVsrNFABxoowLPHLRroQP9O2r1UQQMd6N8JkIEd8DjrZKmgXDA1x/u8dJKS7WoH/EMlWf2dJf6bH4d0sINtCVSwDswBmb5vFYrw";
    private static final String FIELD_B = "eNpl0rERAiEQBVAYggvpQFowNaIUS4HAPmyFDmzhSrhMZuRYT9j/dcaLXrCf5dg1Jht8K7VRzUKdEqiIQ5SqVJMFAfETmVpFovYSSQiIHt1FC4+AqlDbR3H2Eo30oTB6qcqUH71UleqUQIXSwHH/SjWVQ0BshhhIDEQGAgOBgYCAxI1qVIfugDyoJ/Wi9n8lHhd4nGMZ73SBribzXyELJQPF34cteBLI4rET5jRmUlGmwrDn4BvKpjzlKK7H3JkTyswit32ujI3mrEvmub1fuTeVp7Qz";

    private record Frame(int target, Enhance.Outcome outcome, long at, String shot) {
    }

    private static final Frame[] FRAMES = {
            new Frame(7, Enhance.Outcome.SUCCESS, 1480, "84d_fx1_forge_strike"),
            new Frame(7, Enhance.Outcome.SUCCESS, 2920, "84e_fx1_forge_hold"),
            new Frame(8, Enhance.Outcome.SUCCESS, 3000 + 520, "84f_fx1_success"),
            new Frame(8, Enhance.Outcome.MAINTAIN, 3000 + 300, "84g_fx1_fail"),
            new Frame(9, Enhance.Outcome.SUCCESS, 1000, "84h_fx2_rune_drawing"),
            new Frame(9, Enhance.Outcome.SUCCESS, 3100, "84i_fx2_rune_sealed"),
            new Frame(9, Enhance.Outcome.SUCCESS, 4000, "84j_fx2_blackout"),
            new Frame(10, Enhance.Outcome.SUCCESS, 4200 + 650, "84k_fx2_success"),
            new Frame(10, Enhance.Outcome.DAMAGE, 4200 + 420, "84l_fx2_shatter"),
            new Frame(11, Enhance.Outcome.SUCCESS, 500, "84m_fx3_closing"),
            new Frame(11, Enhance.Outcome.SUCCESS, 3000, "84n_fx3_stars"),
            new Frame(11, Enhance.Outcome.SUCCESS, 5700, "84o_fx3_eleventh_flicker"),
            new Frame(11, Enhance.Outcome.SUCCESS, 6700, "84p_fx3_collapse"),
            new Frame(11, Enhance.Outcome.SUCCESS, 7600, "84q_fx3_silence"),
            new Frame(11, Enhance.Outcome.SUCCESS, 8200 + 350, "84r_fx3_flash"),
            new Frame(11, Enhance.Outcome.SUCCESS, 8200 + 2600, "84s_fx3_success"),
            new Frame(11, Enhance.Outcome.DESTROY, 8200 + 420, "84t_fx3_destroy"),
            new Frame(11, Enhance.Outcome.MAINTAIN, 8200 + 700, "84u_fx3_maintain"),
    };

    static {
        // ------------------------------------------------------------ 퀘스트 창 → 상인 화면으로 돌아가기
        add(mc -> {
            mc.setScreen(null);
            npc = -1;
            onServer(mc, sp -> {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                var v = ShopServer.spawnNpc(sp.serverLevel(), sp.position().add(look.x * 2, 0, look.z * 2), sp.getYRot() + 180, "farmer");
                npc = v == null ? -2 : v.getId();
            });
            waitTicks(20);
        });
        // 대화 먼저: 우클릭하면 대화 상자가 열리고, [상점] 선택지로 상점에 간다. 일상 이야기는 누를 때마다 바뀐다.
        add(mc -> {
            net.minecraft.world.entity.Entity e = npc >= 0 ? mc.level.getEntity(npc) : null;
            DialogueScreen.autoMainForTest = false;
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(25);
        });
        add(mc -> {
            DialogueScreen ds = mc.screen instanceof DialogueScreen x ? x : null;
            check("right-clicking a merchant opens the dialogue box first, with the shop as a choice", ds != null && ds.hasMainForTest(), mc.screen);
            if (ds != null) {
                ds.skipForTest();
                ds.chatterForTest();
                String first = ds.lastChatForTest();
                ds.chatterForTest();
                String second = ds.lastChatForTest();
                check("small talk changes every time you click it", !first.isEmpty() && !second.isEmpty() && !first.equals(second), first + " / " + second);
                ds.skipForTest();
                shot(mc, "114c_dialogue_first");
                ds.chooseMainForTest();
            }
            waitTicks(25);
        });
        add(mc -> {
            check("choosing [Shop] in the dialogue opens the merchant's shop", mc.screen instanceof ShopScreen, mc.screen);
            mc.setScreen(null);
            DialogueScreen.autoMainForTest = true;
            waitTicks(5);
        });
        add(mc -> {
            net.minecraft.world.entity.Entity e = npc >= 0 ? mc.level.getEntity(npc) : null;
            check("the farmer NPC for the back-button test is there", e != null, npc);
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(25);
        });
        add(mc -> {
            check("the farmer's shop opens with the [Quests] button", mc.screen instanceof ShopScreen && NpcButtons.questButtonForTest(mc.screen), mc.screen);
            if (mc.screen != null) NpcButtons.pressQuestForTest(mc.screen);
            waitTicks(25);
        });
        add(mc -> {
            boolean ok = mc.screen instanceof QuestTalkScreen qs && qs.hasBackForTest();
            check("the quest talk opened from a merchant has a [Back] choice", ok, mc.screen);
            shot(mc, "95_quest_back_button");
            if (mc.screen instanceof QuestTalkScreen qs && qs.hasBackForTest()) qs.goBack();
            waitTicks(25);
        });
        add(mc -> {
            check("[Back] returns to the merchant's shop window", mc.screen instanceof ShopScreen ss && "farmer".equals(ss.shopIdForEdit()), mc.screen);
            check("...and the [Quests] button is there again", mc.screen != null && NpcButtons.questButtonForTest(mc.screen));
            shot(mc, "95b_quest_back_to_shop");
            mc.setScreen(null);
            int id = npc;
            onServer(mc, sp -> {
                var e = sp.serverLevel().getEntity(id);
                if (e != null) e.discard();
            });
            waitTicks(10);
        });

        // ------------------------------------------------------------ 강화 연출 3종: 정해진 시각에서 멈춘 장면
        for (int i = 0; i <= FRAMES.length; i++) {
            final int idx = i;
            add(mc -> {
                if (idx > 0) {
                    Frame prev = FRAMES[idx - 1];
                    check("enhance scene frame renders: " + prev.shot, EnhanceGrandFx.running(), EnhanceGrandFx.last);
                    shot(mc, prev.shot);
                }
                if (idx < FRAMES.length) {
                    Frame f = FRAMES[idx];
                    ItemStack it = ClientSelfTest.leveled(Items.NETHERITE_SWORD, f.target - 1);
                    EnhanceGrandFx.freezeForTest(f.target, f.outcome, f.at, it);
                } else {
                    EnhanceGrandFx.stopForTest();
                }
                waitTicks(4);
            });
        }
        add(mc -> {
            check("each level band has its own scene (7-8 / 9-10 / 11)", Enhance.fxTier(7, 7) == 1 && Enhance.fxTier(8, 7) == 1 && Enhance.fxTier(9, 7) == 2
                    && Enhance.fxTier(10, 7) == 2 && Enhance.fxTier(11, 7) == 3 && Enhance.fxTier(6, 7) == 0);
            EnhanceFx.legend("Merchant_Kim", 11, ClientSelfTest.leveled(Items.NETHERITE_SWORD, 11));
            waitTicks(30);
        });
        add(mc -> {
            check("a +11 success by someone else shows a banner at the top of the screen", EnhanceFx.active() && EnhanceFx.lastLegend.equals("Merchant_Kim:11"),
                    EnhanceFx.lastLegend);
            shot(mc, "84v_fx3_server_banner");
            waitTicks(5);
        });

        // ------------------------------------------------------------ 토지 경계: 스스로 켰을 때만, 땅을 따라가는 낮은 테두리
        add(mc -> {
            landId = -1;
            onServer(mc, sp -> {
                int px = sp.getBlockX(), pz = sp.getBlockZ();
                // 둥근 밭에 한쪽 귀퉁이가 파인 모양
                LandData.Land l = plot(sp, "test wheat field", 30000, px - 9, pz - 9, 19, 19,
                        (x, z) -> (x - 9) * (x - 9) + (z - 9) * (z - 9) <= 81 && !(x > 12 && z > 12));
                landId = l.id;
            });
            waitTicks(40);
        });
        add(mc -> {
            check("standing in a lot for sale does not force the border display on", !BorderRenderer.activeForTest(), BorderRenderer.segmentsForTest());
            com.rtshop.client.ClientCmd.send("rtshop border on");
            waitTicks(30);
        });
        add(mc -> {
            check("/rtshop border on shows the border of the lot you stand in", BorderRenderer.activeForTest() && BorderRenderer.segmentsForTest() > 20,
                    BorderRenderer.segmentsForTest());
            // 시험용 토지는 무작위 지형에 놓인다: 발밑에서 잰 높이는 언덕만큼 커지므로(6.7 ~ 13.7), 기둥이 "그 자리의 땅" 위로 얼마나 솟는지로 본다
            check("the border is a low outline along the ground (no wall into the sky)",
                    BorderRenderer.cornersForTest() > 0 && BorderRenderer.maxRiseAboveGroundForTest() <= 2.0,
                    "above the ground " + BorderRenderer.maxRiseAboveGroundForTest() + " / above the feet " + BorderRenderer.maxRiseForTest()
                            + " / corners " + BorderRenderer.cornersForTest());
            mc.player.setXRot(28);
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "96_border_low_outline");
            mc.player.setXRot(-75);
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "96b_border_sky_is_clean");
            mc.player.setXRot(10);
            com.rtshop.client.ClientCmd.send("border");
            waitTicks(50);
        });
        add(mc -> {
            check("/border (again) turns the border display off", !BorderRenderer.activeForTest());
            int id = landId;
            onServer(mc, sp -> {
                LandData data = LandData.get(sp.server);
                LandData.Land l = data.land(id);
                if (l != null) data.removeLand(l);
            });
            waitTicks(10);
        });

        // ------------------------------------------------------------ 토지 상인 지도: 갈래별로만, 농경지는 실제 모양으로
        add(mc -> {
            farmA = farmB = -1;
            onServer(mc, sp -> {
                // 아모노스 맵의 실제 밀밭 두 곳을 구획 지팡이의 '밭 채우기'로 골랐을 때의 모양 그대로 (밭 + 가운데 빈칸 메우기 + 풀 테두리 한 줄)
                java.util.BitSet ma = com.rtshop.land.PlotBrowser.unpackMask(FIELD_A);
                java.util.BitSet mb = com.rtshop.land.PlotBrowser.unpackMask(FIELD_B);
                farmA = plot(sp, "밀밭 A", 125080, -24176, -5398, 72, 83, (x, z) -> ma.get(z * 72 + x)).id;
                farmB = plot(sp, "밀밭 B", 141240, -24148, -5292, 79, 76, (x, z) -> mb.get(z * 79 + x)).id;
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                var v = ShopServer.spawnNpc(sp.serverLevel(), sp.position().add(look.x * 2, 0, look.z * 2), sp.getYRot() + 180, "land");
                npc = v == null ? -2 : v.getId();
                com.rtshop.land.PlotBrowser.handle(sp, com.rtshop.land.PlotBrowser.OPEN, 0);
            });
            waitTicks(30);
        });
        add(mc -> {
            PlotBrowserScreen ps = mc.screen instanceof PlotBrowserScreen s ? s : null;
            check("the lot window lists the farmland lots under their own tab", ps != null && ps.countForTest("plot") >= 2, ps == null ? mc.screen : ps.countForTest("plot"));
            check("farmland lots arrive with their real shape (not a square)", PlotBrowserScreen.shapesForTest() >= 2, PlotBrowserScreen.shapesForTest());
            int[] sa = PlotBrowserScreen.shapeForTest(farmA), sb = PlotBrowserScreen.shapeForTest(farmB);
            check("the map outline is the lot's own cells: a real field keeps its winding border (every cell, many outline pieces)",
                    sa != null && sb != null && sa[0] == 3127 && sb[0] == 3531 && sa[1] > 60 && sb[1] > 60,
                    sa == null || sb == null ? null : sa[0] + "/" + sa[1] + " " + sb[0] + "/" + sb[1]);
            if (ps != null) {
                ps.showForTest(1, 0, -1);
                ps.zoomForTest(0.45);
            }
            waitTicks(10);
        });
        add(mc -> {
            shot(mc, "97_plots_farmland_shapes");
            PlotBrowserScreen ps = mc.screen instanceof PlotBrowserScreen s ? s : null;
            if (ps != null) ps.showForTest(0, 0, -1);
            waitTicks(10);
        });
        add(mc -> {
            shot(mc, "97b_plots_castle_tab_only");
            mc.setScreen(null);
            int a = farmA, b = farmB, nid = npc;
            onServer(mc, sp -> {
                var ne = sp.serverLevel().getEntity(nid);
                if (ne != null) ne.discard();
                LandData data = LandData.get(sp.server);
                for (int id : new int[]{a, b}) {
                    LandData.Land l = data.land(id);
                    if (l != null) data.removeLand(l);
                }
            });
            waitTicks(10);
        });

        // ------------------------------------------------------------ PvP 표시 (HUD) 와 HUD 편집 화면
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.pvp.PvpConfig.get().outside = true; // 저장하지 않는다 (끝에서 파일을 다시 읽는다)
                com.rtshop.pvp.Pvp.forgetForTest(sp);
                com.rtshop.pvp.Pvp.sync(sp);
                com.rtshop.pvp.Pvp.set(sp, true, false);
            });
            waitTicks(20);
        });
        add(mc -> {
            check("the PvP indicator shows ON after /pvp on in a place where PvP is allowed",
                    PvpHud.systemOn && PvpHud.on && PvpHud.area == com.rtshop.pvp.Pvp.AREA_WILD, PvpHud.on + " " + PvpHud.area);
            shot(mc, "98_pvp_hud_on");
            onServer(mc, sp -> {
                com.rtshop.pvp.PvpConfig.get().outside = false;
                com.rtshop.pvp.Pvp.tick(sp); // PvP 를 할 수 없는 곳이 되었으므로 저절로 꺼진다
            });
            waitTicks(20);
        });
        add(mc -> {
            check("the PvP indicator turns OFF by itself where PvP is not allowed",
                    PvpHud.systemOn && !PvpHud.on && PvpHud.area == com.rtshop.pvp.Pvp.AREA_OFF, PvpHud.on + " " + PvpHud.area);
            shot(mc, "98b_pvp_hud_off");
            HudEditScreen ed = new HudEditScreen();
            mc.setScreen(ed);
            ed.select(HudEditScreen.PVP);
            waitTicks(10);
        });
        add(mc -> {
            check("the HUD editor can select the PvP indicator (third HUD)", mc.screen instanceof HudEditScreen ed && ed.selectedForTest() == HudEditScreen.PVP, mc.screen);
            int[] b = PvpHud.bounds(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            int[] gb = GoldHud.bounds(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            check("by default the PvP indicator sits just above the Gold box without overlapping it", b[1] + b[3] <= gb[1] && b[0] == gb[0], b[1] + "+" + b[3] + " vs " + gb[1]);
            shot(mc, "98c_hud_editor_pvp");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.pvp.PvpConfig.reload();
                com.rtshop.pvp.Pvp.forgetForTest(sp);
                com.rtshop.pvp.Pvp.sync(sp);
            });
            waitTicks(10);
        });

        // ------------------------------------------------------------ 식당 주인: 빈 메뉴 → 요리사가 팔면 메뉴에 오른다
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                // 3.84: 바닐라 음식은 처음부터 메뉴에 있다 — 이 장면은 예전처럼 빈 메뉴에서 시작하려고 잠깐 끈다 (아래 장면 끝에서 되돌림)
                com.rtshop.shop.Restaurant.config().vanillaAlways = false;
                com.rtshop.shop.Restaurant.reset(sp.server);
                com.rtshop.shop.ShopData rest = ShopServer.shops().get(com.rtshop.shop.Restaurant.ID);
                dishIdx = -1;
                if (rest != null) {
                    for (int i = 0; i < rest.entries.size() && dishIdx < 0; i++) {
                        if (rest.entries.get(i).sellUnit >= 2 && rest.entries.get(i).stack.getMaxStackSize() >= 8) dishIdx = i;
                    }
                }
                lifeJob = com.rtshop.job.Jobs.entry(sp).life;
                com.rtshop.job.Jobs.force(sp, com.rtshop.job.JobConfig.LIFE, "");
                if (dishIdx >= 0) {
                    ItemStack give = rest.entries.get(dishIdx).stack.copy();
                    give.setCount(6);
                    if (!sp.getInventory().add(give)) {
                        sp.getInventory().setItem(35, give);
                    }
                }
                ShopServer.openShop(sp, com.rtshop.shop.Restaurant.ID, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("the restaurant opens with an empty menu and explains how dishes are added",
                    s != null && dishIdx >= 0 && s.menuCountForTest() == 0 && s.rowsForTest() == 0, s == null ? mc.screen : s.menuCountForTest() + " idx " + dishIdx);
            shot(mc, "99_restaurant_empty_menu");
            if (s != null) s.debugView(true, true, false);
            waitTicks(5);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("someone who is not a cook sees that only cooks can sell here", s != null && s.sellLockedForTest() && s.rowsForTest() == 0);
            shot(mc, "99b_restaurant_cook_only");
            waitTicks(5);
        });
        add(mc -> {
            mc.setScreen(null); // 창을 닫으면 서버의 거래 세션도 닫힌다. 그 뒤에 다시 연다
            waitTicks(15);
        });
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.job.Jobs.force(sp, com.rtshop.job.JobConfig.LIFE, "cook");
                ShopServer.openShop(sp, com.rtshop.shop.Restaurant.ID, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            if (s != null) s.debugView(true, true, false);
            check("a cook sees the dishes in the inventory on the sell tab", s != null && !s.sellLockedForTest() && s.rowsForTest() >= 1, s == null ? mc.screen : s.rowsForTest());
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "99c_restaurant_cook_sells");
            int idx = dishIdx;
            onServer(mc, sp -> {
                com.rtshop.shop.ShopData rest = ShopServer.shops().get(com.rtshop.shop.Restaurant.ID);
                if (rest == null || idx < 0) return;
                com.rtshop.shop.ShopData.Entry e = rest.entries.get(idx);
                ShopServer.handleTransaction(sp, com.rtshop.shop.Restaurant.ID, rest.version, idx, true, 4, rest.variantKey(e, e.stack));
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("the dish the cook sold is added to the open window's menu right away", s != null && s.menuCountForTest() == 1, s == null ? mc.screen : s.menuCountForTest());
            if (s != null) s.debugView(false, true, false);
            waitTicks(5);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("the buy tab now lists exactly that dish", s != null && s.rowsForTest() == 1, s == null ? mc.screen : s.rowsForTest());
            shot(mc, "99d_restaurant_menu_one");
            waitTicks(5);
        });
        add(mc -> {
            mc.setScreen(null);
            int idx = dishIdx;
            String job = lifeJob;
            onServer(mc, sp -> {
                com.rtshop.shop.ShopData rest = ShopServer.shops().get(com.rtshop.shop.Restaurant.ID);
                if (rest != null && idx >= 0) {
                    net.minecraft.world.item.Item it = rest.entries.get(idx).stack.getItem();
                    sp.getInventory().clearOrCountMatchingItems(st -> st.is(it), -1, sp.inventoryMenu.getCraftSlots());
                }
                com.rtshop.shop.Restaurant.config().vanillaAlways = true;   // 3.84: 위에서 잠깐 끈 것을 되돌린다
                com.rtshop.shop.Restaurant.reset(sp.server);
                com.rtshop.job.Jobs.force(sp, com.rtshop.job.JobConfig.LIFE, job == null ? "" : job);
            });
            waitTicks(10);
        });

        // ------------------------------------------------------------ 주간 레이드: 안내인 대화 → 입장 화면 → 확인, 투표·실패 창, 편집기
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.raid.Raid.open(sp, -1));
            waitTicks(20);
        });
        add(mc -> {
            RaidScreen rs = mc.screen instanceof RaidScreen x ? x : null;
            check("talking to the raid guide starts with a short conversation", rs != null && rs.phaseForTest() == 0, mc.screen);
            if (rs != null) rs.phaseForTest(1, false);
            waitTicks(8);
        });
        add(mc -> {
            shot(mc, "100_raid_dialogue");
            if (mc.screen instanceof RaidScreen rs) rs.phaseForTest(3, false);
            waitTicks(8);
        });
        add(mc -> {
            RaidScreen rs = mc.screen instanceof RaidScreen x ? x : null;
            check("then the boss entry screen lists the conditions and every reward (weekly + drops by grade)", rs != null && rs.rowsForTest() >= 10
                    && !rs.canEnterForTest(), rs == null ? mc.screen : rs.rowsForTest());
            check("the entry screen's illustration is in the mod", mc.getResourceManager().getResource(
                    new net.minecraft.resources.ResourceLocation("rtshop", "textures/gui/raid_lord.png")).isPresent());
            shot(mc, "100b_raid_entry");
            if (rs != null) rs.phaseForTest(3, true);
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "100c_raid_confirm");
            com.rtshop.raid.RaidConfig c = com.rtshop.raid.RaidConfig.fresh();
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("mode", "vote");
            o.addProperty("seconds", 30);
            o.addProperty("agreed", 1);
            o.addProperty("total", 3);
            o.addProperty("voted", false);
            com.google.gson.JsonObject t = new com.google.gson.JsonObject();
            for (String k : c.texts.keySet()) t.addProperty(k, c.text(k));
            o.add("texts", t);
            mc.setScreen(null);
            RaidClient.receive(com.rtshop.net.RaidPacket.PROMPT, o.toString());
            waitTicks(5);
        });
        add(mc -> {
            check("after a kill the 'leave now?' vote opens", mc.screen instanceof RaidPromptScreen ps && ps.voteForTest() && ps.agreedForTest() == 1, mc.screen);
            shot(mc, "100d_raid_vote");
            com.rtshop.raid.RaidConfig c = com.rtshop.raid.RaidConfig.fresh();
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("mode", "fail");
            o.addProperty("seconds", 60);
            o.addProperty("agreed", 0);
            o.addProperty("total", 3);
            o.addProperty("voted", false);
            com.google.gson.JsonObject t = new com.google.gson.JsonObject();
            for (String k : c.texts.keySet()) t.addProperty(k, c.text(k));
            o.add("texts", t);
            mc.setScreen(null);
            RaidClient.receive(com.rtshop.net.RaidPacket.PROMPT, o.toString());
            waitTicks(5);
        });
        add(mc -> {
            check("a failed raid shows the failure and asks before moving", mc.screen instanceof RaidPromptScreen ps && !ps.voteForTest(), mc.screen);
            shot(mc, "100e_raid_fail");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.raid.Raid.openEditor(sp, "raid"));
            waitTicks(20);
        });
        add(mc -> {
            RewardEditScreen es = mc.screen instanceof RewardEditScreen x ? x : null;
            check("the OP raid editor opens with numbers, texts and rewards", es != null && es.fieldsForTest(true) >= 20 && es.fieldsForTest(false) >= 30
                    && es.rewardsForTest() >= 10, es == null ? mc.screen : es.fieldsForTest(true) + "/" + es.fieldsForTest(false) + "/" + es.rewardsForTest());
            shot(mc, "101_raid_editor_numbers");
            if (es != null) es.tabForTest(1, 0);
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "101b_raid_editor_texts");
            if (mc.screen instanceof RewardEditScreen es) es.tabForTest(2, 1);
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "101c_raid_editor_rewards");
            mc.setScreen(null);
            waitTicks(5);
        });

        // ------------------------------------------------------------ 레이드 탈출권: 실제 우클릭으로 쓰면 들어온 자리로 돌아가고 게임이 멈추지 않는다
        final double[] raidFrom = new double[3];
        add(mc -> {
            mc.setScreen(null);
            raidFrom[0] = mc.player.getX();
            raidFrom[1] = mc.player.getY();
            raidFrom[2] = mc.player.getZ();
            onServer(mc, sp -> {
                com.rtshop.raid.Raid.resetForTest(sp.server);
                com.rtshop.raid.Raid.setKills(sp, 5);
                sp.getInventory().add(new net.minecraft.world.item.ItemStack(com.rtshop.item.ModItems.RAID_TICKET.get(), 1));
                com.rtshop.raid.Raid.enter(sp);
            });
            waitTicks(40);
        });
        add(mc -> {
            check("entering the raid moves the player into the arena", com.rtshop.raid.Raid.inArena(mc.player), mc.player.position());
            // 문 같은 블록을 눌러도 열리지 않는다 (구역 보호)
            onServer(mc, sp -> {
                net.minecraft.world.level.GameType gm = sp.gameMode.getGameModeForPlayer();
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                net.minecraft.core.BlockPos d = sp.blockPosition().north(2);
                sp.serverLevel().setBlock(d, net.minecraft.world.level.block.Blocks.OAK_TRAPDOOR.defaultBlockState(), 3);
                sp.gameMode.useItemOn(sp, sp.serverLevel(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(d), net.minecraft.core.Direction.UP, d, false));
                boolean opened = sp.serverLevel().getBlockState(d).getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN);
                sp.serverLevel().removeBlock(d, false);
                sp.setGameMode(gm);
                check("blocks inside the raid arena cannot be used (a trapdoor stays shut)", !opened);
            });
            int slot = -1;
            for (int i = 0; i < 9; i++) {
                if (mc.player.getInventory().getItem(i).is(com.rtshop.item.ModItems.RAID_ESCAPE.get())) slot = i;
            }
            if (slot < 0) {
                for (int i = 0; i < mc.player.getInventory().items.size(); i++) {
                    if (mc.player.getInventory().items.get(i).is(com.rtshop.item.ModItems.RAID_ESCAPE.get())) {
                        final int from = i;
                        onServer(mc, sp -> {
                            net.minecraft.world.item.ItemStack st = sp.getInventory().items.get(from);
                            sp.getInventory().items.set(from, sp.getInventory().items.get(8));
                            sp.getInventory().items.set(8, st);
                            sp.inventoryMenu.broadcastChanges();
                        });
                        slot = 8;
                    }
                }
            }
            check("the escape ticket is handed out on entering", slot >= 0);
            if (slot >= 0) mc.player.getInventory().selected = slot;
            waitTicks(10);
        });
        add(mc -> {
            check("the escape ticket is in hand", mc.player.getMainHandItem().is(com.rtshop.item.ModItems.RAID_ESCAPE.get()), mc.player.getMainHandItem());
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(60);
        });
        add(mc -> {
            long t0 = mc.level.getGameTime();
            check("using the escape ticket (real right-click) brings the player back to where they entered, and the game keeps running",
                    !com.rtshop.raid.Raid.inArena(mc.player) && mc.player.distanceToSqr(raidFrom[0], raidFrom[1], raidFrom[2]) < 4 * 4
                            && !mc.player.getInventory().hasAnyMatching(s -> s.is(com.rtshop.item.ModItems.RAID_ESCAPE.get())), mc.player.position());
            shot(mc, "100f_raid_escaped");
            // 성공 투표 창이 열려 있다가 마을로 돌아오면 닫힌다
            com.rtshop.raid.RaidConfig c = com.rtshop.raid.RaidConfig.fresh();
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("mode", "vote");
            o.addProperty("seconds", 30);
            o.addProperty("agreed", 1);
            o.addProperty("total", 1);
            o.addProperty("voted", true);
            com.google.gson.JsonObject t = new com.google.gson.JsonObject();
            for (String k : c.texts.keySet()) t.addProperty(k, c.text(k));
            o.add("texts", t);
            RaidClient.receive(com.rtshop.net.RaidPacket.PROMPT, o.toString());
            com.google.gson.JsonObject close = new com.google.gson.JsonObject();
            close.addProperty("mode", "close");
            RaidClient.receive(com.rtshop.net.RaidPacket.PROMPT, close.toString());
            check("the 'leave now?' window closes once the player is back in town", !(mc.screen instanceof RaidPromptScreen), mc.screen);
            waitTicks(20);
            raidFrom[0] = t0;
        });
        add(mc -> {
            check("the world is still ticking after the escape", mc.level.getGameTime() > (long) raidFrom[0] + 10, mc.level.getGameTime());
            mc.setScreen(null);
        });

        // ------------------------------------------------------------ Spiral Abyss 주간 보상 창 (층 선택 화면 왼쪽 아래에 그려지는 것)
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.raid.AbyssWeekly.resetPlayer(sp);
                // 주간 보상이 무한 모드에 걸려 있으면 첫 단계(endlessStep 웨이브)를, 아니면 1층 클리어를 흉내 낸다
                if (com.rtshop.raid.AbyssWeekly.config().endless) com.rtshop.raid.AbyssWeekly.endlessCleared(sp, com.rtshop.raid.AbyssWeekly.config().endlessStep);
                else com.rtshop.raid.AbyssWeekly.cleared(sp, 1);
                com.rtshop.raid.AbyssWeekly.sendView(sp);
            });
            waitTicks(20);
        });
        add(mc -> {
            check("the weekly abyss rewards arrive with the floor already cleared marked as received", RaidClient.abyss != null
                    && RaidClient.abyss.get("mask").getAsLong() == 1 && RaidClient.abyss.getAsJsonArray("rewards").size() >= 6, RaidClient.abyss);
            mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("abyss panel")) {
                @Override
                public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float partial) {
                    g.fill(0, 0, this.width, this.height, 0xFF20182C);
                    AbyssPanel.render(g, this.width, this.height, 40, this.height - 60);
                }

                @Override
                public boolean isPauseScreen() {
                    return false;
                }
            });
            waitTicks(8);
        });
        add(mc -> {
            shot(mc, "102_abyss_weekly_panel");
            mc.setScreen(new AbyssRewardScreen(null));
            waitTicks(8);
        });
        add(mc -> {
            check("'details' opens the full weekly abyss reward window", mc.screen instanceof AbyssRewardScreen, mc.screen);
            shot(mc, "102c_abyss_weekly_detail");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.raid.Raid.openEditor(sp, "abyss"));
            waitTicks(20);
        });
        add(mc -> {
            RewardEditScreen es = mc.screen instanceof RewardEditScreen x ? x : null;
            check("the OP abyss reward editor opens (floors as groups, chance per reward)", es != null && es.id().equals("abyss") && es.rewardsForTest() >= 6, mc.screen);
            if (es != null) es.tabForTest(2, 2);
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "102b_abyss_editor_rewards");
            mc.setScreen(null);
            onServer(mc, com.rtshop.raid.AbyssWeekly::resetPlayer);
            waitTicks(5);
        });

        // ------------------------------------------------------------ NPC 대화 상자
        add(mc -> {
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString("{\"npc\":\"quest_order_elder\",\"entity\":-1,\"name\":\"수도회 장로 에르윈\","
                    + "\"mode\":\"talk\",\"greet\":\"불을 지키고, 봉인을 지킨다. …견습이여, 오늘은 무엇을 배우러 왔나.\",\"quests\":1,"
                    + "\"topics\":[{\"id\":\"_chatter\",\"title\":\"요즘 어떠세요?\",\"lines\":[\"이 장갑 말인가? 오래된 화상 자국이 있어서 말일세.\"]},"
                    + "{\"id\":\"order\",\"title\":\"잿불 수도회에 대해\",\"new\":true,\"lines\":[\"잿불 수도회는 불을 지키는 자들이 세운 곳일세.\"]}]}").getAsJsonObject();
            DialogueScreen.open(o);
            waitTicks(30);
        });
        add(mc -> {
            check("the dialogue box opens and writes the greeting", mc.screen instanceof DialogueScreen d && !d.sceneForTest());
            shot(mc, "113_dialogue_greet");
            if (mc.screen instanceof DialogueScreen d) d.skipForTest();
            waitTicks(4);
        });
        add(mc -> {
            check("after the greeting the player picks a topic (chatter, lore, quests, goodbye)", mc.screen instanceof DialogueScreen d && d.choosingForTest());
            shot(mc, "114_dialogue_choices");
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString("{\"npc\":\"quest_order_archivist\",\"entity\":-1,\"name\":\"기록관 이사벨\","
                    + "\"mode\":\"scene\",\"greet\":\"\",\"topics\":[],\"lines\":[\"기록관 이사벨: 아, 장로님이 보내셨군요! 서약서는 여기 있어요.\","
                    + "\"탐험대장 로란: 나도 왔다.\"]}").getAsJsonObject();
            DialogueScreen.open(o);
            waitTicks(40);
        });
        add(mc -> {
            check("a quest scene plays in the dialogue box", mc.screen instanceof DialogueScreen d && d.sceneForTest());
            shot(mc, "115_dialogue_scene");
            mc.setScreen(null);
            // 스토리 대화의 내 대답: 하나뿐이어도 선택지로 직접 누른다
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString("{\"npc\":\"quest_order_archivist\",\"entity\":-1,\"name\":\"기록관 이사벨\","
                    + "\"mode\":\"scene\",\"greet\":\"\",\"topics\":[],\"lines\":[\"기록관 이사벨: 서약은 세 줄이에요. 셋째 줄은 지워져 있네요.\","
                    + "\"▷ 셋째 줄은 왜 지워졌나요?\",\"기록관 이사벨: 어머니가 베껴 쓴 거예요. 장로님께 가져가세요.\",\"▷ 알겠어요. 장로님께 가져갈게요.\"]}").getAsJsonObject();
            DialogueScreen.open(o);
            waitTicks(10);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            if (d != null) d.skipForTest();
            check("in a story scene the player's line waits as a choice to click, even when there is only one", d != null && d.replyingForTest()
                    && mc.screen == d, mc.screen);
            shot(mc, "115b_dialogue_reply");
            if (d != null) d.replyForTest();
            waitTicks(4);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            check("clicking the reply goes on to the next line", d != null && !d.replyingForTest(), mc.screen);
            if (d != null) d.skipForTest();
            check("the last reply is also a click (the scene does not close by itself)", d != null && d.replyingForTest() && mc.screen == d, mc.screen);
            if (d != null) d.replyForTest();
            waitTicks(4);
        });
        add(mc -> {
            check("after the last reply the scene ends", !(mc.screen instanceof DialogueScreen), mc.screen);
            mc.setScreen(null);
            waitTicks(2);
        });
        // ------------------------------------------------------------ 3.95.0 (FB-1): 한 문장씩 · 건너뛰기 · 소리 · 멀리서 · 조용할 때 여는 보고
        add(mc -> {
            net.minecraft.client.gui.Font f = mc.font;
            List<String> three = TalkUi.sentencePages(f, "첫 문장입니다. 둘째 문장도 있습니다. 셋째 문장이에요.", 400, 4);
            List<String> merged = TalkUi.sentencePages(f, "잠깐. 이걸 봐 주세요.", 400, 4);
            List<String> longOne = TalkUi.sentencePages(f, "아주 ".repeat(200) + "긴 문장.", 200, 4);
            boolean fit = true;
            for (String pg : longOne) fit &= f.split(net.minecraft.network.chat.Component.literal(pg), 200).size() <= 4;
            check("3.95.0 FB-1 memo 21 the dialogue box shows one sentence a page (a very short one like \"잠깐.\" rides along with the next; an overlong one is split by lines)",
                    three.size() == 3 && merged.size() == 1 && longOne.size() > 1 && fit, three + " / " + merged + " / " + longOne.size());
            ClientConfig cc = ClientConfig.get();
            String soundBefore = cc.talkSound;
            boolean onBefore = cc.dialogueSound;
            cc.talkSound = "page";
            cc.dialogueSound = true;
            String p0 = TalkUi.preset();
            TalkUi.cycle();
            String p1 = TalkUi.preset();
            for (int i = 0; i < 4; i++) TalkUi.cycle();
            String p5 = TalkUi.preset();
            cc.dialogueSound = false;
            String oldOff = TalkUi.preset();
            cc.talkSound = soundBefore;
            cc.dialogueSound = onBefore;
            cc.save();
            check("3.95.0 FB-1 memo 21 · 33 the dialogue sound starts at the chosen default 'page turn only' (no typing sound); the ♪ button cycles soft → paper → classic → off → page, "
                            + "and a player who had turned the old typing sound off stays silent",
                    "page".equals(new ClientConfig().talkSound) && "page".equals(p0) && "soft".equals(p1) && "page".equals(p5) && "off".equals(oldOff),
                    p0 + " " + p1 + " " + p5 + " " + oldOff);
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString("{\"npc\":\"quest_order_archivist\",\"entity\":-1,\"name\":\"기록관 이사벨\","
                    + "\"mode\":\"scene\",\"remote\":true,\"greet\":\"\",\"topics\":[],\"lines\":[\"기록관 이사벨: 첫 문장입니다. 둘째 문장입니다.\","
                    + "\"탐험대장 로란: 건너뛴 문장입니다.\"]}").getAsJsonObject();
            DialogueScreen.open(o);
            waitTicks(8);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            int pages = d == null ? -1 : d.pagesForTest();
            shot(mc, "395_scene_remote");
            if (d != null) d.skipLines();
            boolean logged = false;
            for (String[] h : TalkHistory.of("quest_order_archivist")) logged |= h[1].contains("건너뛴 문장");
            check("3.95.0 FB-1 memo 21 · 28 a scene line of two sentences becomes two pages, and [Skip] (Tab) ends the scene at once (the skipped words go to the talk history)",
                    pages == 3 && !(mc.screen instanceof DialogueScreen) && logged && d != null && d.skippedForTest(), pages + " " + mc.screen + " " + logged);
            List<com.rtshop.quest.QuestView.ObjView> objs = List.of(new com.rtshop.quest.QuestView.ObjView(com.rtshop.quest.QuestDef.Type.KILL.ordinal(), "minecraft:wither", "위더", 0, 1));
            com.rtshop.quest.QuestView v = new com.rtshop.quest.QuestView("t395_q", "시험 의뢰", "", com.rtshop.quest.QuestView.AVAILABLE,
                    "탐험대장 로란: 첫 문장입니다. 둘째 문장입니다.\n셋째 문장입니다.", objs, 100, List.of(), List.of(), "탐험대장 로란", "", "요약입니다.", "공략 메모 첫 줄입니다.");
            com.rtshop.net.QuestOpenPacket pk = new com.rtshop.net.QuestOpenPacket("quest_captain", "탐험대장 로란", "", false, List.of(v), true,
                    List.<String[]>of(new String[]{"quest_order_elder", "수도회 장로 에르윈"}));
            mc.setScreen(new QuestTalkScreen(pk));
            waitTicks(6);
        });
        add(mc -> {
            QuestTalkScreen qt = mc.screen instanceof QuestTalkScreen x ? x : null;
            List<String[]> ls = qt == null ? List.of() : new ArrayList<>(qt.linesForTest());
            boolean tip = !ls.isEmpty() && "tip".equals(ls.get(ls.size() - 1)[2]) && ls.get(ls.size() - 1)[1].contains("공략 메모");
            check("3.95.0 FB-1 memo 21 · 25 the request is told a sentence a page (3 pages) and a boss quest ends with its boss notes page",
                    qt != null && ls.size() == 4 && tip, ls.size() + " " + tip);
            shot(mc, "395_quest_remote_lines");
            if (qt != null) qt.skip();
            check("3.95.0 FB-1 memo 28 [Skip] jumps to the request card and shows the summary there", qt != null && qt.modeForTest() == 2 && qt.skippedForTest(),
                    qt == null ? mc.screen : qt.modeForTest());
            waitTicks(4);
        });
        add(mc -> {
            QuestTalkScreen qt = mc.screen instanceof QuestTalkScreen x ? x : null;
            shot(mc, "395_quest_remote_summary");
            if (qt != null) qt.chooseForTest("list");
            check("3.95.0 FB-1 a remote talk offers [talk from afar] with the other people who are waiting, and no small talk (that is in person)",
                    qt != null && qt.choiceCountForTest("next") == 1 && qt.choiceCountForTest("talk") == 0, qt == null ? mc.screen : qt.choiceCountForTest("next"));
            shot(mc, "395_quest_remote_list");
            mc.setScreen(null);
            List<com.rtshop.net.QuestHudPacket.Entry> saved = ClientQuestHud.entries;
            boolean savedRemote = ClientQuestHud.remote;
            ClientQuestHud.clear();
            com.rtshop.net.QuestHudPacket.Entry notReady = new com.rtshop.net.QuestHudPacket.Entry("t395_hud", "시험", false, "로란", List.of());
            com.rtshop.net.QuestHudPacket.Entry ready = new com.rtshop.net.QuestHudPacket.Entry("t395_hud", "시험", true, "로란", List.of());
            com.rtshop.net.QuestHudPacket.Entry bounty = new com.rtshop.net.QuestHudPacket.Entry("_bounty", "현상금", true, "게시판지기", List.of());
            ClientQuestHud.set(List.of(ready), true);
            boolean loginQuiet = ClientQuestHud.pendingForTest().isEmpty();
            ClientQuestHud.set(List.of(notReady), true);
            ClientQuestHud.set(List.of(ready, bounty), true);
            List<String> queued = ClientQuestHud.pendingForTest();
            boolean waits = ClientQuestHud.isPending("t395_hud") == ClientConfig.get().remoteAutoOpen;
            ClientQuestHud.set(List.of(), true);
            boolean dropped = ClientQuestHud.pendingForTest().isEmpty();
            ClientQuestHud.set(List.of(notReady), false);
            ClientQuestHud.set(List.of(ready), false);
            boolean offQuiet = ClientQuestHud.pendingForTest().isEmpty();
            ClientQuestHud.clear();
            ClientQuestHud.set(saved, savedRemote);
            check("3.95.0 FB-1 a quest whose objectives just got done waits for a quiet moment to open its report talk (not the ones already done at login, "
                            + "not the bounty line, not when the server turned remote talks off; dropped once reported)",
                    loginQuiet && queued.equals(List.of("t395_hud")) && waits && dropped && offQuiet, loginQuiet + " " + queued + " " + waits + " " + dropped + " " + offQuiet);
            mc.setScreen(new HudEditScreen());
            check("3.95.0 FB-1 the report talk waits while a window is open", "screen".equals(ClientQuestHud.quietReason(mc)), ClientQuestHud.quietReason(mc));
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "395_hud_editor_auto_report");
            mc.setScreen(null);
            // 실제로: 목표를 다 채우면 조용할 때 그 자리에서 멀리서 보고 대화가 열린다 (이 단계에서만 자동 열기를 켬)
            ClientQuestHud.suppressForTest = false;
            ClientQuestHud.lastReportForTest = "";
            onServer(mc, sp -> {
                com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestDef.parse(com.google.gson.JsonParser.parseString("{\"id\":\"t395_auto\",\"title\":\"시험 보고\","
                        + "\"giver\":\"quest_order_archivist\",\"objectives\":[{\"type\":\"KILL\",\"target\":\"minecraft:zombie\",\"count\":1}]}").getAsJsonObject());
                com.rtshop.quest.QuestManager.loaded().quests.put(q.id, q);
                com.rtshop.quest.QuestManager.progressOf(sp).active.put(q.id, new int[]{0});
                com.rtshop.quest.QuestManager.syncHud(sp);
            });
            waitTicks(25);
        });
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                int[] pg = com.rtshop.quest.QuestManager.progressOf(sp, "t395_auto");
                if (pg != null) pg[0] = 1;
                com.rtshop.quest.QuestManager.syncHud(sp);
            });
            waitTicks(140);
        });
        add(mc -> {
            QuestTalkScreen qt = mc.screen instanceof QuestTalkScreen x ? x : null;
            check("3.95.0 FB-1 when a quest's goals are done and it is quiet, its report talk opens right where the player stands (a talk from afar)",
                    qt != null && qt.remoteForTest() && "t395_auto".equals(ClientQuestHud.lastReportForTest),
                    mc.screen + " · sent " + ClientQuestHud.lastReportForTest + " · quiet " + ClientQuestHud.quietReason(mc) + " · pending " + ClientQuestHud.pendingForTest());
            shot(mc, "395_auto_report");
            ClientQuestHud.suppressForTest = true;
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.quest.QuestManager.progressOf(sp).active.remove("t395_auto");
                com.rtshop.quest.QuestManager.loaded().quests.remove("t395_auto");
                com.rtshop.quest.QuestManager.closeSession(sp);
                com.rtshop.quest.QuestManager.syncHud(sp);
            });
            waitTicks(5);
        });
        // ------------------------------------------------------------ 퀘스트 수첩 (어디서나 내용 보기)
        add(mc -> {
            mc.setScreen(null);
            com.rtshop.client.ClientCmd.send("rtshop quest");
            waitTicks(20);
        });
        add(mc -> {
            QuestScreen qs = mc.screen instanceof QuestScreen x ? x : null;
            check("the quest journal opens anywhere (/rtshop quest)", qs != null, mc.screen);
            if (qs != null) qs.tabForTest(1);
            waitTicks(4);
        });
        add(mc -> {
            QuestScreen qs = mc.screen instanceof QuestScreen x ? x : null;
            check("the journal lists quests the player can take now, read-only (go to the giver to accept)", qs != null && qs.shownForTest() > 0,
                    qs == null ? mc.screen : qs.shownForTest());
            shot(mc, "116_journal_available");
            if (qs != null) qs.tabForTest(2);
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "116b_journal_done");
            mc.setScreen(new FontCalibScreen());
            waitTicks(6);
        });
        // ------------------------------------------------------------ 마법 뽑기 (별빛 수정 구체)
        add(mc -> {
            mc.setScreen(null);
            orbPos = null;
            onServer(mc, sp -> {
                net.minecraft.core.BlockPos at = sp.blockPosition().relative(sp.getDirection(), 2);
                for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
                    sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
                for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, -1, 3))) {
                    sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
                for (net.minecraft.core.BlockPos q : net.minecraft.core.BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 2, 3))) {
                    if (!sp.serverLevel().getBlockState(q).isAir()) sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                }
                sp.connection.teleport(sp.blockPosition().getX() + 0.5, at.getY(), sp.blockPosition().getZ() + 0.5, sp.getYRot(), sp.getXRot());
                sp.serverLevel().setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                sp.serverLevel().setBlockAndUpdate(at, com.rtshop.magic.MagicRegistry.ORB.get().defaultBlockState());
                com.rtshop.magic.MagicConfig c = com.rtshop.magic.MagicConfig.get();
                // 결과가 정해져 있어야 하므로 실패 확률을 잠시 0 으로 둔다 (끝나면 되돌린다; 실패는 아래에서 따로 본다)
                magicFail = new double[]{c.selectOdds[0], c.randomOdds[0], c.enchantOdds[0]};
                c.selectOdds[0] = c.randomOdds[0] = c.enchantOdds[0] = 0;
                magicSkills = 0;
                for (String cat : com.rtshop.magic.MagicConfig.CATS) magicSkills += c.pool(cat).size();
                // 가방을 잠시 비워 둔다 (뽑은 스킬북 10권이 들어갈 자리) — 끝나면 되돌린다
                savedInv.clear();
                for (int i = 0; i < sp.getInventory().items.size(); i++) savedInv.add(sp.getInventory().items.get(i).copy());
                sp.getInventory().items.replaceAll(x -> ItemStack.EMPTY);
                sp.getInventory().add(new ItemStack(com.rtshop.magic.MagicRegistry.TICKET_SELECT.get(), 30));
                sp.getInventory().add(new ItemStack(com.rtshop.magic.MagicRegistry.TICKET.get(), 30));
                sp.getInventory().add(new ItemStack(com.rtshop.magic.MagicRegistry.SCROLL.get(), 6));
                ItemStack sword = new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
                sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 2);
                sword.enchant(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING, 1);
                prevSel = sp.getInventory().selected;
                prevSlot8 = sp.getInventory().getItem(8).copy();
                sp.getInventory().selected = 8;
                sp.getInventory().setItem(8, sword);
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(8));
                orbPos = at;
            });
            waitTicks(60); // 앞의 창이 게임을 멈춰 세계를 저장하는 동안 서버가 늦게 깨어난다
        });
        add(mc -> {
            check("the Starlight Crystal Orb was placed and the magic gacha has skill books from this pack", orbPos != null
                    && mc.level.getBlockState(orbPos).is(com.rtshop.magic.MagicRegistry.ORB.get()) && magicSkills > 0, magicSkills);
            if (orbPos != null) {
                mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                        net.minecraft.world.phys.Vec3.atCenterOf(orbPos).add(0, 0.5, 0), net.minecraft.core.Direction.UP, orbPos, false));
            }
            waitTicks(com.rtshop.magic.MagicRegistry.cinematic ? 30 : 4);
        });
        // ---- Cinematic Interactions 가 있으면: 제단은 1인칭 장면으로 열린다 (걸어가 몸을 숙이고, 룬석·소환 문양을 손으로 만진다)
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            check("with Cinematic Interactions the orb starts a first-person scene instead of a window", CinematicOrb.sceneActive(), CinematicOrb.phaseForTest());
            shot(mc, "123_orb_scene_intro");
            waitTicks(130);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            check("the scene becomes active and the altar data has arrived", st != null && "ACTIVE".equals(CinematicOrb.phaseForTest()) && st.readyForTest(),
                    CinematicOrb.phaseForTest());
            double[] g0 = st == null ? null : st.guiOfForTest(0), g3 = st == null ? null : st.guiOfForTest(3), gs = st == null ? null : st.guiOfForTest(-1);
            double[] gi = st == null ? null : st.guiOfItemSpotForTest();
            int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
            boolean in = g0 != null && g3 != null && gs != null && g0[1] > 4 && g0[1] < sh && g3[1] < sh - 4 && gs[1] < sh - 4 && g3[0] > 4 && g3[0] < sw;
            check("the five rune stones and the summoning sigil are inside the view", in,
                    (g0 == null ? "?" : (int) g0[0] + "," + (int) g0[1]) + " " + (g3 == null ? "?" : (int) g3[0] + "," + (int) g3[1]) + " "
                            + (gs == null ? "?" : (int) gs[0] + "," + (int) gs[1]) + " of " + sw + "x" + sh);
            check("the place for gear on the altar is inside the view, and the bag is shown so gear can be picked up",
                    gi != null && gi[0] > 4 && gi[0] < sw - 4 && gi[1] > 4 && gi[1] < sh - 4 && st.inventoryShownForTest(),
                    gi == null ? "?" : (int) gi[0] + "," + (int) gi[1]);
            // 3.64: 가운데의 빛나는 구슬 — 색마다 그림 셋이 있고, 장면 속에서 실제로 그려진다
            StringBuilder orbMissing = new StringBuilder();
            for (String oc : ArcaneOrbRenderer.COLORS) {
                for (String part : new String[]{"", "_rim", "_core"}) {
                    if (mc.getResourceManager().getResource(new net.minecraft.resources.ResourceLocation("rtshop", "textures/entity/orb/" + oc + part + ".png")).isEmpty()) orbMissing.append(oc).append(part).append(' ');
                }
            }
            check("3.64 the rune altar has a glowing orb at its centre: every colour has its pictures, the default is moonlight silver (3.64.1), the scene really draws it, "
                            + "and its glow stays close around the orb, well inside the ring of rune stones (3.64.2); without a shader pack no extra glowing layer is drawn",
                    orbMissing.length() == 0 && ArcaneOrbRenderer.COLORS.size() == 6 && ArcaneOrbRenderer.color().equals("ice") && ArcaneOrbRenderer.sceneOrbDrawnForTest > 0
                            && CinematicOrbStation.sceneRimForTest > 0 && CinematicOrbStation.sceneRimForTest < CinematicOrbStation.ringForTest() * 0.65
                            && (ShaderState.on() || ArcaneOrbRenderer.coreGlowForTest == 0),
                    orbMissing + "scene=" + ArcaneOrbRenderer.sceneOrbDrawnForTest + " block=" + ArcaneOrbRenderer.orbDrawnForTest + " " + ArcaneOrbRenderer.color()
                            + " rim=" + String.format(java.util.Locale.ROOT, "%.3f", CinematicOrbStation.sceneRimForTest) + " ring=" + CinematicOrbStation.ringForTest()
                            + " core=" + ArcaneOrbRenderer.coreGlowForTest + " shader=" + ShaderState.on());
            shot(mc, "123b_orb_scene");
            if (st != null) st.chooseForTest(0);
            waitTicks(14);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            shot(mc, "123c_orb_scene_attack");
            check("touching the summoning sigil starts the ritual (one draw at a time)", st != null && st.pullForTest());
            waitTicks(9);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            shot(mc, "123d_orb_ritual");
            waitTicks(50);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            check("at the ritual's peak the rune summoning card plays over the scene", st != null && (st.fxActiveForTest() || st.shownForTest() == 1),
                    st == null ? "no scene" : st.shownForTest());
            shot(mc, "123e_orb_fx");
            waitTicks(170);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            check("after the card the drawn skill book is shown (scene)", st != null && !st.fxActiveForTest() && st.shownForTest() == 1,
                    st == null ? "no scene" : st.shownForTest());
            shot(mc, "123f_orb_results");
            if (st != null) {
                st.dismissForTest();
                st.chooseForTest(-1);
                st.placeForTest(8); // 가방의 검을 제단 위로
            }
            waitTicks(14);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            check("gear picked from the bag lies on the altar (scene), not in the hand", st != null && st.onAltar().is(net.minecraft.world.item.Items.DIAMOND_SWORD)
                    && mc.player.getInventory().getItem(8).isEmpty(), st == null ? "no scene" : st.onAltar());
            shot(mc, "123g_orb_scene_gear");
            check("touching the blue sigil rerolls the enchantment of the gear on the altar (scene)", st != null && st.rerollForTest());
            waitTicks(90);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            int n = st == null ? -1 : net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(st.onAltar()).size();
            check("the scene reroll leaves exactly one enchantment on the gear", n == 1, n);
            shot(mc, "123h_orb_reroll");
            if (st != null) st.dismissForTest();
            onServer(mc, sp -> com.rtshop.magic.MagicConfig.get().enchantOdds[0] = 1e12); // 이번에는 반드시 실패
            waitTicks(10);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            magicBefore = st == null ? "" : String.valueOf(st.onAltar().getTag());
            check("the blue sigil can be touched again once the first ritual is over", st != null && st.rerollForTest());
            waitTicks(120);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            CinematicOrbStation st = CinematicOrb.station();
            check("a failed reroll shows the fail card and leaves the gear as it was (scene)", st != null && st.shownForTest() == 1
                    && magicBefore.equals(String.valueOf(st.onAltar().getTag()))
                    && mc.player.getInventory().countItem(com.rtshop.magic.MagicRegistry.SCROLL.get()) == 4, st == null ? "no scene" : st.shownForTest());
            shot(mc, "123i_orb_reroll_fail");
            if (st != null) st.dismissForTest();
            onServer(mc, sp -> com.rtshop.magic.MagicConfig.get().enchantOdds[0] = 0);
            CinematicOrb.leaveForTest();
            waitTicks(220);
        });
        add(mc -> {
            if (!com.rtshop.magic.MagicRegistry.cinematic) return;
            check("stepping back ends the scene and the gear left on the altar comes back to the bag", !CinematicOrb.sceneActive()
                    && mc.player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND_SWORD) == 1,
                    CinematicOrb.phaseForTest() + " / " + mc.player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND_SWORD));
        });
        // ---- 창으로 여는 길 (Cinematic 이 없거나 장면을 꺼 둔 경우): 같은 메뉴가 룬 제단 창으로 뜬다
        add(mc -> {
            onServer(mc, sp -> {
                if (orbPos != null) com.rtshop.magic.MagicGacha.open(sp, orbPos);
            });
            waitTicks(20);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            check("the rune altar window opens on its menu (one altar slot + the bag)", ms instanceof MagicMenuScreen
                    && mc.player.containerMenu instanceof com.rtshop.magic.MagicMenu, mc.screen);
            shot(mc, "122b_magic_gacha");
            if (ms != null) {
                ms.tabForTest(0);
                ms.catForTest(0);
                ms.pullForTest();
            }
            waitTicks(30);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            check("a chosen-field draw plays the rune summoning scene", ms != null && ms.fxActiveForTest(), mc.screen);
            shot(mc, "122c_magic_fx");
            waitTicks(40);
        });
        add(mc -> {
            shot(mc, "122d_magic_fx_card");
            waitTicks(120);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            check("after the scene the drawn skill book is shown", ms != null && !ms.fxActiveForTest() && ms.shownForTest() == 1,
                    ms == null ? mc.screen : ms.shownForTest());
            int books = 0;
            for (ItemStack st : mc.player.getInventory().items) if (com.rtshop.gacha.Gacha.marked(st)) books++;
            check("the drawn skill books are in the bag, marked like gacha items (can be dismantled at Lucky)", books > 0, books);
            shot(mc, "122e_magic_results");
            if (ms != null) {
                ms.mouseClicked(5, 5, 0);
                ms.tabForTest(2);
            }
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "122f_magic_reroll_tab");
            int at = -1;
            for (int i = 0; i < 36; i++) if (mc.player.getInventory().getItem(i).is(net.minecraft.world.item.Items.DIAMOND_SWORD)) at = i;
            if (mc.screen instanceof MagicGachaScreen ms && at >= 0) ms.placeForTest(at);
            waitTicks(10);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            check("shift-clicking gear in the bag lays it on the altar slot of the window", ms != null && ms.altarForTest().is(net.minecraft.world.item.Items.DIAMOND_SWORD)
                    && ms.dataForTest().get("heldOk").getAsBoolean(), ms == null ? mc.screen : ms.altarForTest());
            shot(mc, "122f2_magic_reroll_gear");
            if (ms != null) ms.rerollForTest();
            waitTicks(20);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            int n = ms == null ? -1 : net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(ms.altarForTest()).size();
            check("enchant reroll clears the enchantments of the gear on the altar and puts exactly one new one on it", n == 1
                    && !ms.rerollTextForTest().isEmpty(), n);
            waitTicks(100);
        });
        add(mc -> {
            shot(mc, "122g_magic_reroll_result");
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            if (ms != null) {
                ms.mouseClicked(5, 5, 0);
                ms.settingsForTest(true);
            }
            waitTicks(4);
        });
        add(mc -> {
            MagicGachaScreen ms = mc.screen instanceof MagicGachaScreen x ? x : null;
            check("the rune altar has its own display settings (font, size, shadow, animation, panel side)", ms != null && ms.settingsOpenForTest());
            shot(mc, "122g2_magic_settings");
            ClientConfig cfg = ClientConfig.get();
            String f0 = cfg.magicFont;
            double s0 = cfg.magicScale;
            MagicUiPanel.cycle(0);
            MagicUiPanel.cycle(1);
            MagicUiPanel.cycle(2);
            check("pressing a settings row moves it to the next value (sans -> serif, 100% -> 110%, shadow on) and the fonts follow",
                    f0.equals("sans") && cfg.magicFont.equals("serif") && s0 == 1.0 && cfg.magicScale == 1.1 && cfg.magicShadow
                            && MagicUi.body().getPath().equals("ui_serif") && MagicUi.shadow(), cfg.magicFont + " " + cfg.magicScale);
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "122g3_magic_settings_serif");
            ClientConfig.get().resetMagic();
            ClientConfig.get().save();
            check("the defaults are a clean sans font with no text shadow", MagicUi.body().getPath().equals("ui_sans") && !MagicUi.shadow() && MagicUi.scale() == 1F);
            if (mc.screen instanceof MagicGachaScreen ms) ms.settingsForTest(false);
            com.rtshop.net.ShopNet.CHANNEL.sendToServer(new com.rtshop.net.MagicActionPacket(com.rtshop.net.MagicActionPacket.EDIT, ""));
            waitTicks(20);
        });
        add(mc -> {
            MagicEditScreen es = mc.screen instanceof MagicEditScreen x ? x : null;
            check("the OP magic gacha editor opens with the attack-field list", es != null && es.rowsForTest() >= 0, mc.screen);
            shot(mc, "122h_magic_editor");
            if (es != null) es.tabForTest(6);
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "122i_magic_editor_odds");
            mc.setScreen(null);
            // 메뉴로 열리는 길 (Cinematic 은 있지만 장면을 꺼 둔 경우): 같은 룬 제단 창이 떠야 한다
            onServer(mc, sp -> {
                if (orbPos != null) {
                    var st = sp.serverLevel().getBlockState(orbPos);
                    var prov = st.getMenuProvider(sp.serverLevel(), orbPos);
                    if (prov != null) sp.openMenu(prov);
                }
            });
            waitTicks(12);
        });
        add(mc -> {
            check("opened as a menu (scene turned off) the orb shows the same rune altar window", mc.screen instanceof MagicMenuScreen
                    && mc.player.containerMenu instanceof com.rtshop.magic.MagicMenu, mc.screen);
            shot(mc, "122k_magic_menu_window");
            mc.setScreen(new FontCalibScreen());
            onServer(mc, sp -> {
                if (orbPos != null) sp.serverLevel().setBlockAndUpdate(orbPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                for (int i = 0; i < savedInv.size() && i < sp.getInventory().items.size(); i++) sp.getInventory().items.set(i, savedInv.get(i));
                if (magicFail != null) {
                    com.rtshop.magic.MagicConfig mcfg = com.rtshop.magic.MagicConfig.get();
                    mcfg.selectOdds[0] = magicFail[0];
                    mcfg.randomOdds[0] = magicFail[1];
                    mcfg.enchantOdds[0] = magicFail[2];
                }
                sp.getInventory().selected = prevSel;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(prevSel));
            });
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "118_font_calib");
            mc.setScreen(null);
            // 퀘스트 NPC(기록관 이사벨)도 우클릭하면 대화 상자가 먼저 열린다
            qnpc = -1;
            DialogueScreen.autoMainForTest = false;
            onServer(mc, sp -> {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                var v = com.rtshop.quest.QuestManager.spawnNpc(sp.serverLevel(), sp.position().add(look.x * 2, 0, look.z * 2), sp.getYRot() + 180,
                        "order_archivist");
                qnpc = v == null ? -2 : v.getId();
            });
            waitTicks(20);
        });
        add(mc -> {
            net.minecraft.world.entity.Entity e = qnpc >= 0 ? mc.level.getEntity(qnpc) : null;
            check("the archivist quest NPC for the dialogue-first test is there", e != null, qnpc);
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(25);
        });
        add(mc -> {
            DialogueScreen ds = mc.screen instanceof DialogueScreen x ? x : null;
            check("right-clicking a story quest NPC opens the dialogue box first (not the quest window)", ds != null, mc.screen);
            if (ds != null) {
                ds.skipForTest();
                check("the story NPC's dialogue offers [Quests] as a choice", ds.hasQuestChoiceForTest());
                shot(mc, "119_quest_npc_dialogue");
                int lines = ds.openHistoryForTest();
                check("the dialogue can show the conversation history with this NPC", lines > 0, lines);
                int mid = ds.openHistoryMidTalkForTest();
                check("the conversation history also opens with H while talking, and the last line stays whole above the choices", mid > 0 && ds.lastLineRowsForTest() >= 1, mid);
            }
            // 연출 중에는 이 모드의 창이 그 위로 열리지 않고, 끝난 뒤에 열린다. 창을 닫은 직후 1초는 공격을 받지 않는다.
            ClientEvents.holdScreens = true;
            mc.setScreen(null);
            Cinematic.timeForTest = -1;
            Cinematic.play("{\"kind\":\"line\",\"speaker\":\"t\",\"text\":\"t\",\"closeScreen\":true,\"seconds\":1.2}");
            mc.setScreen(new FontCalibScreen());
            boolean held = mc.screen == null && ClientEvents.hasDeferredScreenForTest() && Cinematic.holdsScreens();
            check("while a quest's opening scene plays, windows wait instead of covering it", held, mc.screen);
            waitTicks(40);
        });
        add(mc -> {
            check("the waiting window opens once the scene is over, and for a second after a window closes attacks are ignored",
                    mc.screen instanceof FontCalibScreen && !ClientEvents.hasDeferredScreenForTest() && ClientEvents.attackGuard(), mc.screen);
            ClientEvents.holdScreens = false;
            mc.setScreen(null);
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "119b_dialogue_history");
            mc.setScreen(null);
            DialogueScreen.autoMainForTest = true;
            onServer(mc, sp -> {
                net.minecraft.world.entity.Entity e = qnpc >= 0 ? sp.serverLevel().getEntity(qnpc) : null;
                if (e != null) e.discard();
            });
            com.rtshop.client.ClientCmd.send("rtshop itemstats edit minecraft:diamond_sword");
            waitTicks(20);
        });
        // 장비 능력치 편집기
        add(mc -> {
            ItemStatsScreen is = mc.screen instanceof ItemStatsScreen x ? x : null;
            check("the equipment stats editor opens for a diamond sword", is != null && "minecraft:diamond_sword".equals(is.itemForTest()), mc.screen);
            if (is != null) {
                Double orig = is.originalForTest().get("minecraft:generic.attack_damage");
                check("the editor shows the sword's original damage (7) and speed (1.6)", orig != null && Math.abs(orig - 7) < 1e-6
                        && is.originalForTest().get("minecraft:generic.attack_speed") != null
                        && Math.abs(is.originalForTest().get("minecraft:generic.attack_speed") - 1.6) < 1e-6, is.originalForTest());
                shot(mc, "120_item_stats");
                is.setAndSaveForTest("minecraft:generic.attack_damage", "9");
            }
            waitTicks(25);
        });
        add(mc -> {
            var m = com.rtshop.stats.ItemStats.table(true).get("minecraft:diamond_sword");
            double dmg = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD)
                    .getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                    .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).stream().mapToDouble(x -> x.getAmount()).sum() + 1;
            check("saving in the editor reaches the client too (the tooltip shows damage 9)", m != null && Math.abs(dmg - 9) < 1e-6, dmg);
            shot(mc, "120b_item_stats_saved");
            onServer(mc, sp -> {
                com.rtshop.stats.ItemStats.put("minecraft:diamond_sword", null);
                com.rtshop.stats.ItemStats.save();
                com.rtshop.stats.ItemStats.syncAll(sp.server);
            });
            mc.setScreen(null);
            waitTicks(10);
        });
        // 알림 상자: 채팅 대신 핫바 위에, 창 글꼴로, 화면 밖으로 넘치지 않게
        add(mc -> {
            NoticeHud.clearForTest();
            com.rtshop.client.ClientCmd.send("rtshop balance");
            waitTicks(15);
        });
        add(mc -> {
            check("a server notice (/rtshop balance) shows in the notice box, not in chat", NoticeHud.activeForTest() > 0
                    && !NoticeHud.historyForTest().isEmpty(), NoticeHud.historyForTest());
            NoticeHud.push(net.minecraft.network.chat.Component.literal("「습격의 징조」 퀘스트를 받았습니다. 「조사대원」에게 가 보세요.")
                    .withStyle(net.minecraft.ChatFormatting.GOLD));
            NoticeHud.push(net.minecraft.network.chat.Component.literal("이 땅은 성 영역입니다. 산 토지 밖에서는 블록을 부수거나 놓을 수 없습니다. "
                    + "아주 긴 알림도 화면 폭에 맞춰 줄을 바꾸고, 세 줄이 넘으면 끝을 줄임표로 줄입니다. 글자가 깨지거나 화면 밖으로 나가지 않아야 합니다. "
                    + "WWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWWW").withStyle(net.minecraft.ChatFormatting.RED));
            NoticeHud.push(net.minecraft.network.chat.Component.literal("같은 알림은 묶어서 보여 줍니다"));
            NoticeHud.push(net.minecraft.network.chat.Component.literal("같은 알림은 묶어서 보여 줍니다"));
            waitTicks(12);
        });
        add(mc -> {
            check("notices stay inside the screen and long ones wrap to at most 2 lines each", NoticeHud.lastInsideForTest
                    && NoticeHud.lastLinesForTest > 0 && NoticeHud.lastLinesForTest <= NoticeHud.MAX_LINES * NoticeHud.MAX_VISIBLE, NoticeHud.lastLinesForTest);
            check("notices are thin strips at the top centre of the screen (under any boss bars), newest below, at most three at a time",
                    NoticeHud.lastTopForTest >= 4 && NoticeHud.lastTopForTest < mc.getWindow().getGuiScaledHeight() / 3
                            && NoticeHud.lastCountForTest >= 1 && NoticeHud.lastCountForTest <= 3, NoticeHud.lastTopForTest + " / " + NoticeHud.lastCountForTest);
            check("a notice takes its dot colour from the message (green success, red failure, gold otherwise)",
                    NoticeHud.tone(net.minecraft.network.chat.Component.literal("ok").withStyle(net.minecraft.ChatFormatting.GREEN)) == 0x55FF55
                            && NoticeHud.tone(net.minecraft.network.chat.Component.literal("plain")) == 0xE8B84A
                            && NoticeHud.tone(net.minecraft.network.chat.Component.literal("white").withStyle(net.minecraft.ChatFormatting.WHITE)) == 0xE8B84A);
            shot(mc, "121_notices");
            com.rtshop.client.ClientCmd.send("rtshop quest");
            waitTicks(25);
        });
        add(mc -> {
            NoticeHud.push(net.minecraft.network.chat.Component.literal("창이 열려 있어도 알림은 화면 아래에 보입니다").withStyle(net.minecraft.ChatFormatting.GREEN));
            waitTicks(10);
        });
        add(mc -> {
            check("with a window open the notice draws on top of it, still inside the screen", mc.screen != null && NoticeHud.lastInsideForTest, mc.screen);
            shot(mc, "121b_notice_over_window");
            mc.setScreen(null);
            NoticeHud.clearForTest();
            waitTicks(5);
        });
        // 무기를 바꿔도 특수기의 스택이 남는다: 검을 들었다가 다른 것을 들고, 다시 검을 들면 기억해 둔 스택이 돌아온다
        add(mc -> {
            stackResult = "";
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) return;
            onServer(mc, sp -> {
                stackKeep = sp.getMainHandItem().copy();
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            });
            waitTicks(12);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) return;
            onServer(mc, sp -> {
                String first = com.rtshop.compat.EfStacks.probe(sp);
                stackResult = first;
                String id = first.contains("|") ? first.substring(0, first.indexOf('|')) : "";
                if (!id.isEmpty()) com.rtshop.compat.EfStacks.rememberForTest(sp, id, 1);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
            });
            waitTicks(12);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) return;
            onServer(mc, sp -> {
                String id = stackResult.contains("|") ? stackResult.substring(0, stackResult.indexOf('|')) : "";
                if (!id.isEmpty()) com.rtshop.compat.EfStacks.rememberForTest(sp, id, 1);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            });
            waitTicks(12);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) return;
            onServer(mc, sp -> {
                stackResult = stackResult + " -> " + com.rtshop.compat.EfStacks.probe(sp);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stackKeep);
            });
            waitTicks(6);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight")) return;
            String[] parts = stackResult.split(" -> ");
            boolean had = parts.length == 2 && parts[0].contains("|") && !parts[0].startsWith("|");
            boolean back = had && parts[1].startsWith(parts[0].substring(0, parts[0].indexOf('|')) + "|1|");
            check("switching weapons keeps the innate skill's stack: back on the sword, the remembered stack returns", had && back, stackResult);
        });
        // 3.90.1 (P-17): Nightfall 의 야마토 궁극기 — 연출 카메라를 Nightfall Enhance 가 있어도 튼다 (화면 쪽의 그 물음이 우리 답으로 바뀌어 있는가)
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("efn")) return;
            boolean hooked = false;
            String err = "";
            try {
                for (java.lang.reflect.Method m : Class.forName("com.hm.efn.util.yamato.DMC_V_JC_Client").getDeclaredMethods()) {
                    if (m.getName().contains("rtshop$fullUltimateCamera")) hooked = true;
                }
            } catch (Throwable t) {
                err = t.toString();
            }
            check("3.90.1 P-17 Nightfall's Yamato ultimate plays its cinematic camera even with Nightfall Enhance installed (the 'is efn_enhance loaded?' question "
                            + "at the start of the ultimate is answered by RT Shop)",
                    hooked && !com.rtshop.compat.NightfallUlt.loaded(net.minecraftforge.fml.ModList.get(), "efn_enhance"),
                    "hooked " + hooked + " enhance " + net.minecraftforge.fml.ModList.get().isLoaded("efn_enhance") + " " + err);
        });
        // 3.90.1 (P-14): 진홍의 달(Nightfall) — 피의 힘(%)을 채워 두고 다른 것을 들었다가 다시 들면 그대로 남아 있다
        add(mc -> {
            gaugeResult = "";
            gaugeItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("efn", "crimson_moon"));
            if (gaugeItem == null || gaugeItem == net.minecraft.world.item.Items.AIR) {
                gaugeItem = null;
                return;
            }
            onServer(mc, sp -> {
                stackKeep = sp.getMainHandItem().copy();
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(gaugeItem));
            });
            waitTicks(14);
        });
        add(mc -> {
            if (gaugeItem == null) return;
            onServer(mc, sp -> {
                boolean set = com.rtshop.compat.EfStacks.setDataForTest(sp, "efn:scythe_blood_power", 37F);
                gaugeResult = "held " + com.rtshop.compat.EfStacks.probe(sp) + " set " + set;
            });
            waitTicks(6);
        });
        add(mc -> {
            if (gaugeItem == null) return;
            onServer(mc, sp -> {
                gaugeResult += " | filled " + com.rtshop.compat.EfStacks.probeData(sp, false);
                gaugeBefore = com.rtshop.compat.EfStacks.restoredDataForTest;
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
            });
            waitTicks(14);
        });
        add(mc -> {
            if (gaugeItem == null) return;
            onServer(mc, sp -> {
                gaugeResult += " | away " + com.rtshop.compat.EfStacks.probeData(sp, false);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(gaugeItem));
            });
            waitTicks(14);
        });
        // 4.6.0: 모드팩에서 서버가 밀리면 다시 든 무기의 특수기 칸이 14틱 안에 되살아나지 않을 때가 있음 — 되살릴 때까지 10틱씩 더 (많아야 80틱)
        for (int i = 0; i < 8; i++) add(mc -> waitTicks(gaugeItem == null || com.rtshop.compat.EfStacks.restoredDataForTest > gaugeBefore ? 0 : 10));
        add(mc -> {
            if (gaugeItem == null) return;
            onServer(mc, sp -> {
                String back = com.rtshop.compat.EfStacks.probeData(sp, false);
                gaugeResult += " | back " + back + " restored " + (com.rtshop.compat.EfStacks.restoredDataForTest - gaugeBefore) + " " + com.rtshop.compat.EfStacks.dataFailure;
                float v = 0;
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("efn:scythe_blood_power=([0-9.]+)").matcher(back);
                if (m.find()) v = Float.parseFloat(m.group(1));
                gaugeBack = v;
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stackKeep);
            });
            waitTicks(6);
        });
        add(mc -> {
            if (gaugeItem == null) return;
            check("3.90.1 P-14 Crimson Moon keeps its blood power when you hold something else and take it up again (the gauge the skill keeps in its own slot is remembered and put back)",
                    gaugeBack > 1F && com.rtshop.compat.EfStacks.restoredDataForTest > gaugeBefore, gaugeResult);
        });
        // 운영자 기능은 크리에이티브일 때만: 서바이벌의 OP 는 OP 전용 명령어도 편집 창도 쓸 수 없다 (/gamemode 는 남는다)
        add(mc -> {
            permResult = "";
            onServer(mc, sp -> {
                com.rtshop.util.Perm.enforceForTest = true;
                try {
                    net.minecraft.world.level.GameType was = sp.gameMode.getGameModeForPlayer();
                    sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    boolean locked = com.rtshop.util.Perm.lockedOp(sp) && !com.rtshop.util.Perm.op(sp);
                    boolean timeOnly = com.rtshop.util.Perm.opOnly(sp, "time set day"), balanceFree = !com.rtshop.util.Perm.opOnly(sp, "rtshop balance");
                    sp.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    boolean open = com.rtshop.util.Perm.op(sp) && !com.rtshop.util.Perm.lockedOp(sp);
                    sp.setGameMode(was);
                    permResult = sp.hasPermissions(2) ? locked + "/" + timeOnly + "/" + balanceFree + "/" + open : "not-op";
                } finally {
                    com.rtshop.util.Perm.enforceForTest = false;
                }
            });
            waitTicks(10);
        });
        add(mc -> {
            check("an operator in survival is locked out of operator features (operator-only commands are told apart from ordinary ones), in creative they are back",
                    permResult.equals("true/true/true/true") || permResult.equals("not-op"), permResult);
            waitTicks(2);
        });
        // 직업 딱지: 가방 창 왼쪽의 [직업] 에 마우스를 올리면 전투·생활 직업의 패시브가 보인다
        add(mc -> {
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            waitTicks(10);
        });
        add(mc -> {
            java.util.List<net.minecraft.network.chat.Component> jl = JobBadge.lines();
            boolean named = com.rtshop.job.ClientJobCache.combat.isEmpty() || jl.get(0).getString().contains(com.rtshop.job.ClientJobCache.combat);
            if (net.minecraftforge.fml.ModList.get().isLoaded("ftblibrary")) {
                boolean left = false;
                StringBuilder kinds = new StringBuilder();
                for (net.minecraft.client.gui.components.events.GuiEventListener l : mc.screen.children()) {
                    left |= ClientEvents.sidebarButton(l);
                    kinds.append(l.getClass().getName()).append(' ');
                }
                check("the function buttons other mods put at the top-left of the inventory (FTB sidebar) are gone (at least one was removed)",
                        !left && ClientEvents.sidebarRemovedForTest >= 1, ClientEvents.sidebarRemovedForTest + " | " + kinds);
            }
            if (net.minecraftforge.fml.ModList.get().isLoaded("spiral_abyss")) {
                // 3.78 (사용자 11-28): Spiral Abyss 의 일지 단추(왼쪽 위)도 숨긴다
                boolean abyssLeft = false;
                StringBuilder kinds378 = new StringBuilder();
                for (net.minecraft.client.gui.components.events.GuiEventListener l : mc.screen.children()) {
                    abyssLeft |= ClientEvents.abyssButton(l);
                    kinds378.append(l.getClass().getName()).append(' ');
                }
                check("3.78 the Spiral Abyss journal button at the top-left of the inventory is gone (one was removed, none left to draw)",
                        !abyssLeft && ClientEvents.abyssRemovedForTest >= 1, ClientEvents.abyssRemovedForTest + " | " + kinds378);
            }
            check("the job badge lists the combat and life job with their passives (no job = 'none', never empty)",
                    mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen && jl.size() >= 4 && named
                            && !jl.get(0).getString().isBlank(), jl.size() + " / " + jl.get(0).getString());
            shot(mc, "122_job_badge");
            mc.setScreen(null);
            waitTicks(5);
        });
        // 보스 음악: 곡 파일이 아직 없으면 조용히 아무것도 틀지 않는다 (오류 없이)
        add(mc -> {
            com.google.gson.JsonObject mo = new com.google.gson.JsonObject();
            mo.addProperty("track", "no_such_track_for_test");
            mo.addProperty("entity", -1);
            BossMusicClient.receive(mo);
            waitTicks(5);
        });
        add(mc -> {
            check("boss music: a track with no sound file plays nothing and breaks nothing",
                    BossMusicClient.playingForTest().isEmpty() && !BossMusicClient.has("no_such_track_for_test"), BossMusicClient.playingForTest());
            // 3.63: 음악이 겹치지 않게 — 0 그대로 틀기 · 1 틀지 않기 · 2 틀고 먼저 흐르던 배경 음악 멈추기
            String m363 = "" + BossMusicClient.decideForTest("cataclysm:ignis_music", "MUSIC", false, false, false, true)      // 첫 보스 음악: 틀고 배경은 멈춤
                    + BossMusicClient.decideForTest("mowziesmobs:music.frostmaw_theme", "MUSIC", false, false, true, true)        // 보스 음악이 이미 흐름: 둘째는 틀지 않음
                    + BossMusicClient.decideForTest("somemod:ambient_music.cave", "MUSIC", true, false, true, true)              // 보스 음악 중의 배경 음악: 틀지 않음
                    + BossMusicClient.decideForTest("somemod:ambient_music.cave", "MUSIC", true, false, false, true)             // 평소의 배경 음악: 틀고 앞의 배경은 멈춤
                    + BossMusicClient.decideForTest("cataclysm:ignis_music", "MUSIC", false, true, false, true)                  // 우리 곡이 흐름: 틀지 않음
                    + BossMusicClient.decideForTest("cataclysm:ignis_music", "MUSIC", false, false, true, false)                 // 설정을 끔: 손대지 않음
                    + BossMusicClient.decideForTest("cataclysm:music_disc_x", "RECORDS", true, false, true, true)                // 주크박스: 손대지 않음
                    + BossMusicClient.decideForTest("minecraft:music.game", "MUSIC", true, false, true, true)                    // 게임 본래의 음악: 여기서는 손대지 않음 (음악 관리자를 쉬게 한다)
                    + BossMusicClient.decideForTest("cataclysm:ignis_roar", "HOSTILE", false, false, true, true);                // 음악이 아닌 소리
            check("3.63 boss music never overlaps: one boss theme at a time (the first one keeps playing), background music gives way to it, jukeboxes and ordinary sounds are left alone, and client.json can switch it off",
                    m363.equals("211210000") && ClientConfig.get().oneBossMusic, m363);
            com.google.gson.JsonObject mo = new com.google.gson.JsonObject();
            mo.addProperty("track", "");
            BossMusicClient.receive(mo);
            waitTicks(2);
        });
        // 무기 설명서: 펼치면 그 무기의 연속 공격과 특수기가 나온다
        add(mc -> {
            ClientHooks.openWeaponManual(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            waitTicks(10);
        });
        add(mc -> {
            boolean ef = net.minecraftforge.fml.ModList.get().isLoaded("epicfight");
            if (mc.screen instanceof WeaponManualScreen w) {
                check("the weapon manual opens and has text", w.linesForTest() >= 1, w.linesForTest());
                if (ef) {
                    check("the iron sword's manual names its type, its combo and its special skill (read from Epic Fight)",
                            w.categoryForTest().equals("sword") && !w.skillForTest().isEmpty() && w.comboForTest() >= 1 && w.linesForTest() >= 10,
                            w.categoryForTest() + " / " + w.skillForTest() + " / " + w.comboForTest() + " / " + w.linesForTest());
                }
            } else {
                check("the weapon manual opens and has text", false, mc.screen);
            }
            shot(mc, "123_weapon_manual");
            mc.setScreen(null);
            waitTicks(5);
        });
        // 3.94.18 (WC-1): 검 동작을 빌린 메이스의 설명서는 「둔기」라고 적는다 (모드팩에 Paladins 가 있을 때)
        add(mc -> {
            net.minecraft.world.item.Item mace = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("paladins", "iron_mace"));
            if (mace != null && mace != net.minecraft.world.item.Items.AIR) {
                ClientHooks.openWeaponManual(new ItemStack(mace));
                waitTicks(10);
            }
        });
        add(mc -> {
            net.minecraft.world.item.Item mace = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("paladins", "iron_mace"));
            if (mace == null || mace == net.minecraft.world.item.Items.AIR) return;
            if (mc.screen instanceof WeaponManualScreen w) {
                String want = com.rtshop.story.StoryText.tl(HudLang.storyCode(), com.rtshop.job.JobConfig.get().typeName("blunt"));
                check("3.94.18 WC-1 the iron mace's manual says its kind is blunt (" + want + "), not sword, even if Epic Fight lends it a sword's moves",
                        w.kindForTest().equals(want), w.categoryForTest() + " → " + w.kindForTest());
                shot(mc, "123b_weapon_manual_mace");
            } else {
                check("3.94.18 WC-1 the iron mace's manual opens", false, mc.screen);
            }
            mc.setScreen(null);
            waitTicks(5);
        });
        // 이야기 물건 읽기: 연대기 페이지를 펼치면 기록관이 적은 이름들이 쪽마다 나온다
        add(mc -> {
            onServer(mc, sp -> {
                for (String q : READ_QUESTS) READ_HAD.put(q, com.rtshop.quest.QuestManager.setCompletedForTest(sp, q, true));
                com.rtshop.story.Readables.open(sp, new ItemStack(com.rtshop.item.ModItems.CHRONICLE_PAGE.get()));
            });
            waitTicks(15);
        });
        add(mc -> {
            if (mc.screen instanceof ReadScreen r) {
                boolean fits = true;
                int n = r.pagesForTest();
                for (int i = 0; i < n; i++) {
                    fits &= r.fitsForTest();
                    r.turnForTest(1);
                }
                boolean end = r.pageForTest() == n - 1;
                for (int i = 0; i < n; i++) r.turnForTest(-1);
                boolean start = r.pageForTest() == 0;
                r.turnForTest(1);
                check("a chronicle page opens as a sheet to read: one page per name written, every page fits, pages turn", n >= 3 && r.headingForTest().contains("연대기") && fits && end && start, n + " / " + fits + " / " + end + " / " + r.headingForTest());
            } else {
                check("a chronicle page opens as a sheet to read: one page per name written, every page fits, pages turn", false, mc.screen);
            }
            shot(mc, "126a_read_chronicle");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.story.Readables.open(sp, new ItemStack(com.rtshop.item.ModItems.FROZEN_LOGBOOK.get())));
            waitTicks(15);
        });
        add(mc -> {
            if (mc.screen instanceof ReadScreen r) {
                boolean fits = true;
                int n = r.pagesForTest();
                for (int i = 0; i < n; i++) {
                    fits &= r.fitsForTest();
                    r.turnForTest(1);
                }
                boolean end = r.pageForTest() == n - 1;
                for (int i = 0; i < n; i++) r.turnForTest(-1);
                boolean start = r.pageForTest() == 0;
                r.turnForTest(1);
                check("the thawed logbook reads over several pages and each fits the sheet", n >= 4 && fits && end && start, n + " / " + fits + " / " + end + " / " + r.headingForTest());
            } else {
                check("the thawed logbook reads over several pages and each fits the sheet", false, mc.screen);
            }
            shot(mc, "126b_read_logbook");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.story.Readables.open(sp, new ItemStack(com.rtshop.item.ModItems.OATH_SCROLL.get())));
            waitTicks(15);
        });
        add(mc -> {
            check("the oath scroll opens to read", mc.screen instanceof ReadScreen r && r.pagesForTest() == 1 && r.fitsForTest(), mc.screen);
            shot(mc, "126c_read_oath");
            mc.setScreen(null);
            onServer(mc, sp -> {
                for (String q : READ_QUESTS) com.rtshop.quest.QuestManager.setCompletedForTest(sp, q, Boolean.TRUE.equals(READ_HAD.get(q)));
            });
            waitTicks(5);
        });
        // 도감: 마주친 몹·잡은 몹·지닌 장비가 적힌다
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.story.Codex.resetForTest(sp);
                net.minecraft.server.level.ServerLevel lv = sp.serverLevel();
                for (net.minecraft.world.entity.EntityType<?> t : java.util.List.of(net.minecraft.world.entity.EntityType.ZOMBIE, net.minecraft.world.entity.EntityType.SKELETON,
                        net.minecraft.world.entity.EntityType.CREEPER, net.minecraft.world.entity.EntityType.COW, net.minecraft.world.entity.EntityType.WITHER)) {
                    if (t.create(lv) instanceof net.minecraft.world.entity.LivingEntity le) {
                        com.rtshop.story.Codex.meet(sp, le);
                        if (t != net.minecraft.world.entity.EntityType.CREEPER) com.rtshop.story.Codex.onKill(sp, le);
                    }
                }
                sp.getInventory().add(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                com.rtshop.story.Codex.open(sp);
            });
            waitTicks(20);
        });
        add(mc -> {
            if (mc.screen instanceof CodexScreen c) {
                boolean picked = c.selectForTest("minecraft:zombie");
                check("the codex opens with every mob, boss and piece of gear listed; what was met or slain is known and the rest is locked",
                        c.totalForTest(0) >= 30 && c.totalForTest(1) >= 2 && c.totalForTest(2) >= 50 && c.knownForTest(0) >= 4 && c.knownForTest(1) >= 1
                                && c.knownForTest(2) >= 1 && c.stateForTest("minecraft:creeper") == 1 && c.stateForTest("minecraft:zombie") == 2
                                && c.stateForTest("minecraft:spider") == 0 && picked,
                        c.totalForTest(0) + "/" + c.totalForTest(1) + "/" + c.totalForTest(2) + " known " + c.knownForTest(0) + "/" + c.knownForTest(1) + "/" + c.knownForTest(2));
            } else {
                check("the codex opens with every mob, boss and piece of gear listed; what was met or slain is known and the rest is locked", false, mc.screen);
            }
            waitTicks(20);
        });
        add(mc -> {
            check("picking a slain mob shows its stats and drops", CodexScreen.hasDetailForTest("minecraft:zombie"));
            shot(mc, "128a_codex_mob");
            if (mc.screen instanceof CodexScreen c) {
                c.knownOnlyForTest(true);
                int knownShown = c.shownForTest();
                c.searchForTest("zzzz-no-such-name");
                int none = c.shownForTest();
                c.searchForTest("");
                c.knownOnlyForTest(false);
                c.tabForTest(2);
                boolean sword = c.selectForTest("minecraft:iron_sword");
                check("the codex can show only what is known, search by name and list gear", knownShown >= 4 && knownShown < c.totalForTest(0) && none == 0 && sword && c.modsForTest() >= 1,
                        knownShown + " / " + none + " / " + sword);
            }
            waitTicks(10);
        });
        add(mc -> {
            shot(mc, "128b_codex_gear");
            if (mc.screen instanceof CodexScreen c) {
                c.tabForTest(1);
                c.selectForTest("minecraft:wither");
            }
            waitTicks(20);
        });
        add(mc -> {
            shot(mc, "128c_codex_boss");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.story.Codex.resetForTest(sp));
            waitTicks(5);
        });
        // 3.78 (사용자 "도감에서 몹들의 3D 모습이 일부 보이지 않는 문제"): 도감의 모든 몹을 화면 밖에서 그려 보고, 칸 안에 보이는지 잰다
        add(mc -> {
            if (PORTRAIT_IDS.isEmpty()) {
                // 모드 몹을 먼저 (바닐라 몹은 빌드 시험에서 모두 본다). 모드팩 전체에서는 몹이 수백이라 시간 안에 되는 만큼만 잰다
                for (String id : com.rtshop.story.Codex.mobs().keySet()) if (!id.startsWith("minecraft:")) PORTRAIT_IDS.add(id);
                for (String id : com.rtshop.story.Codex.mobs().keySet()) if (id.startsWith("minecraft:")) PORTRAIT_IDS.add(id);
                PORTRAIT_I = 0;
                PORTRAIT_T0 = System.currentTimeMillis();
            }
            long t0 = System.nanoTime();
            boolean outOfTime = System.currentTimeMillis() - PORTRAIT_T0 > PORTRAIT_BUDGET_MS;
            while (!outOfTime && PORTRAIT_I < PORTRAIT_IDS.size() && System.nanoTime() - t0 < 400_000_000L) {
                String id = PORTRAIT_IDS.get(PORTRAIT_I++);
                try {
                    int[] old;
                    try {
                        // 예전 방식과의 비교는 앞의 80마리만 (시간)
                        old = PORTRAIT_I <= 80 ? MobPortrait.boxCheckForTest(id, 64, true) : new int[]{1, 0};
                    } catch (Throwable t) {
                        old = new int[]{0, 0}; // 예전 방식으로는 그리다 오류: 빈칸이었던 것과 같다
                    }
                    MobPortrait.Fit f = MobPortrait.fitNowForTest(id);
                    if (f == null) {
                        PORTRAIT_BAD.add(id + " (no fit: " + MobPortrait.pipelineInfo + ")");
                        continue;
                    }
                    boolean oldBlank = old[0] == 0, oldClipped = old[1] > 8;
                    if (oldBlank) PORTRAIT_OLD_BLANK.add(id);
                    else if (oldClipped) PORTRAIT_OLD_CLIPPED.add(id + "(" + old[1] + ")");
                    if (f.isIcon()) {
                        PORTRAIT_ICON.add(id + " [" + f.why + "]");
                        if (PORTRAIT_SHOW.size() < 72) PORTRAIT_SHOW.add(id);
                        continue;
                    }
                    int[] neu = MobPortrait.boxCheckForTest(id, 64, false);
                    if (neu[0] <= 0 || neu[1] > 3) PORTRAIT_BAD.add(id + " in " + neu[0] + " over " + neu[1] + " " + f.why);
                    if (!f.why.equals("ok")) PORTRAIT_ODD.add(id + " " + f.why);
                    if ((oldBlank || oldClipped || !f.why.equals("ok")) && PORTRAIT_SHOW.size() < 72) PORTRAIT_SHOW.add(id);
                } catch (Throwable t) {
                    PORTRAIT_BAD.add(id + " threw " + t);
                }
            }
            if (PORTRAIT_I < PORTRAIT_IDS.size() && System.currentTimeMillis() - PORTRAIT_T0 <= PORTRAIT_BUDGET_MS) {
                ClientSelfTest.repeatStep();
                return;
            }
            int n = PORTRAIT_I;   // 잰 수 (시간이 다 되면 그때까지)
            ClientSelfTest.LINES.add("  codex portraits measured " + n + " of " + PORTRAIT_IDS.size() + " in " + (System.currentTimeMillis() - PORTRAIT_T0) / 1000 + " s");
            ClientSelfTest.LINES.add("  codex portraits: mobs " + n + ", before: blank " + PORTRAIT_OLD_BLANK.size() + " clipped " + PORTRAIT_OLD_CLIPPED.size()
                    + ", now: egg " + PORTRAIT_ICON.size() + " odd " + PORTRAIT_ODD.size() + " bad " + PORTRAIT_BAD.size() + " (" + MobPortrait.pipelineInfo + ")");
            ClientSelfTest.LINES.add("  codex portraits blank before: " + PORTRAIT_OLD_BLANK);
            ClientSelfTest.LINES.add("  codex portraits clipped before: " + PORTRAIT_OLD_CLIPPED);
            ClientSelfTest.LINES.add("  codex portraits as eggs now: " + PORTRAIT_ICON);
            ClientSelfTest.LINES.add("  codex portraits re-measured (far/shown/big/stand-in): " + PORTRAIT_ODD);
            check("3.78 every codex mob shows inside its box: the 3D model is measured off-screen and fitted; a mob whose model draws nothing is shown as the vanilla mob it is built on, else its spawn egg",
                    MobPortrait.pipelineOkForTest() && PORTRAIT_BAD.isEmpty() && n >= Math.min(30, PORTRAIT_IDS.size()) && PORTRAIT_ICON.size() <= Math.max(3, n / 7),
                    "mobs " + n + " egg " + PORTRAIT_ICON.size() + " bad " + PORTRAIT_BAD);
            if (PORTRAIT_SHOW.isEmpty()) PORTRAIT_SHOW.addAll(PORTRAIT_IDS.subList(0, Math.min(36, n)));
            mc.setScreen(new PortraitGrid(PORTRAIT_SHOW, false));
            waitTicks(15);
        });
        add(mc -> {
            shot(mc, "128d_codex_portraits_now");
            mc.setScreen(new PortraitGrid(PORTRAIT_SHOW, true));
            waitTicks(15);
        });
        add(mc -> {
            shot(mc, "128e_codex_portraits_before");
            mc.setScreen(null);
            waitTicks(5);
        });
        // 3.79 (사용자 11-28 10:51 "도감과 현상금 게시판의 몹은 몹의 모습이 아니라 스폰 알로"): 화면 밖 그림이 (처음 돼지는 되다가) 비게 나오는 컴퓨터 —
        // 알 대신 예전 방식(3D 를 히트박스로 칸에 맞춤)으로 돌아가야 한다. 바닐라 몹이 빌 때와 모드 몹이 빌 때(대신 그릴 몹 · 돼지 · 좀비도 빔) 둘 다
        add(mc -> {
            String modded = null;
            for (String id : com.rtshop.story.Codex.mobs().keySet()) {
                if (!id.startsWith("minecraft:") && MobPortrait.model(id) != null) {
                    modded = id;
                    break;
                }
            }
            MobPortrait.resetForTest();
            MobPortrait.Fit pig = MobPortrait.fitNowForTest("minecraft:pig");
            MobPortrait.blankForTest = true;
            MobPortrait.Fit zombie = MobPortrait.fitNowForTest("minecraft:zombie");
            boolean vanillaBack = pig != null && !pig.isIcon() && zombie == null && !MobPortrait.pipelineOkForTest()
                    && MobPortrait.pipelineInfo.startsWith("gave up") && MobPortrait.fitNowForTest("minecraft:pig") == null;
            String info1 = MobPortrait.pipelineInfo;
            MobPortrait.resetForTest();
            MobPortrait.fitNowForTest("minecraft:pig");
            MobPortrait.blankForTest = true;
            MobPortrait.Fit mod = modded == null ? null : MobPortrait.fitNowForTest(modded);
            boolean moddedBack = modded == null || mod == null && !MobPortrait.pipelineOkForTest() && MobPortrait.pipelineInfo.startsWith("gave up");
            String info2 = MobPortrait.pipelineInfo;
            MobPortrait.resetForTest();
            ClientConfig.get().measuredMobPortraits = false;
            boolean offBack = MobPortrait.fitNowForTest("minecraft:zombie") == null;
            ClientConfig.get().measuredMobPortraits = true;
            MobPortrait.Fit again = MobPortrait.fitNowForTest("minecraft:zombie");
            MobPortrait.resetForTest();   // 앞에서 잰 좀비가 남아 있으면 다시 그리지 않으므로 처음부터
            int look0 = MobPortrait.vanillaLookForTest;
            MobPortrait.Fit zf = MobPortrait.fitNowForTest("minecraft:zombie");
            boolean lookUsed = MobPortrait.vanillaLookForTest > look0;
            check("3.79 where the off-screen picture comes out blank (and the pig and cow drawn again come out blank too), portraits go back to the old 3D drawing, not spawn eggs; client.json measuredMobPortraits=false does the same",
                    vanillaBack && moddedBack && offBack && again != null && !again.isIcon(),
                    info1 + " | " + modded + ": " + info2 + " | off " + offBack + " | again " + (again == null ? "null" : again.why));
            check("3.79 portraits are drawn with the mob's own model: other mods (Epic Fight's skeleton models) cannot swap it while a portrait is drawn",
                    lookUsed && zf != null && !zf.isIcon(), MobPortrait.vanillaLookForTest - look0 + " " + (zf == null ? "null" : zf.why));
            // 그렇게 돌아간 모습 (화면 밖 그림이 비는 채로 격자를 그린다)
            MobPortrait.resetForTest();
            MobPortrait.blankForTest = true;
            mc.setScreen(new PortraitGrid(PORTRAIT_SHOW.isEmpty() ? List.of("minecraft:zombie", "minecraft:pig") : PORTRAIT_SHOW, false));
            waitTicks(15);
        });
        add(mc -> {
            shot(mc, "128f_codex_portraits_fallback");
            MobPortrait.resetForTest();
            mc.setScreen(null);
            waitTicks(5);
        });
        // 안내서(가이드북): 갈래별 쪽, 그림과 글, 낱말로 찾기
        add(mc -> {
            onServer(mc, sp -> com.rtshop.story.Guide.open(sp));
            waitTicks(15);
        });
        add(mc -> {
            if (mc.screen instanceof GuideScreen gs) {
                int all = gs.pagesForTest();
                boolean bank = gs.selectForTest("Gold 와 은행");
                gs.searchForTest("귀환권");
                int found = gs.rowsForTest();
                gs.searchForTest("zzzz-no-such-word");
                int none = gs.rowsForTest();
                gs.searchForTest("");
                gs.selectForTest("장비 강화");
                check("the guidebook opens with its pages by topic, the titles fit the list, and a word search narrows the pages",
                        all >= 20 && bank && found >= 1 && found < all && none == 0 && gs.rowsForTest() == all && gs.fitsForTest(),
                        all + " / " + found + " / " + none + " / " + gs.fitsForTest());
            } else {
                check("the guidebook opens with its pages by topic, the titles fit the list, and a word search narrows the pages", false, mc.screen);
            }
            waitTicks(10);
        });
        add(mc -> {
            shot(mc, "129a_guide_enhance");
            if (mc.screen instanceof GuideScreen gs) gs.selectForTest("조사대의 도구");
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "129b_guide_tools");
            mc.setScreen(null);
            waitTicks(5);
        });
        // 지도 표시 (3.54): 서버가 알려 준 NPC·장소가 지도 모드(Diorama)의 웨이포인트로 들어간다. 지도 모드가 없으면 아무 일도 없다.
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.story.MapMarks.forgetAll(sp);
                com.rtshop.story.MapMarks.mark(sp, "test:mark", "RT 점검 표시", sp.level().dimension().location().toString(),
                        sp.blockPosition().getX() + 5, sp.blockPosition().getY(), sp.blockPosition().getZ(), 0xFFE8C56A);
            });
            waitTicks(70);
        });
        add(mc -> {
            String folder = com.rtshop.story.MapMarks.get().folder;
            int first = MapMarkClient.countForTest(folder, "RT 점검 표시");
            MAP_FIRST = first;
            // 같은 표시를 다시 받아도 늘지 않고, 자리가 바뀌면 있던 것을 고친다
            onServer(mc, sp -> {
                com.rtshop.story.MapMarks.sendAll(sp, false);
                com.rtshop.story.MapMarks.mark(sp, "test:mark", "RT 점검 표시", sp.level().dimension().location().toString(),
                        sp.blockPosition().getX() + 40, sp.blockPosition().getY(), sp.blockPosition().getZ(), 0xFFE8C56A);
            });
            waitTicks(50);
        });
        add(mc -> {
            String folder = com.rtshop.story.MapMarks.get().folder;
            boolean has = net.minecraftforge.fml.ModList.get().isLoaded("diorama");
            int second = MapMarkClient.countForTest(folder, "RT 점검 표시");
            if (has) {
                check("map marks land in the map mod's waypoint list (folder " + folder + "): added once, not doubled when sent again, moved in place",
                        MAP_FIRST == 1 && second == 1 && MapMarkClient.addedForTest >= 1 && MapMarkClient.movedForTest >= 1 && MapMarkClient.errorForTest.isEmpty(),
                        MAP_FIRST + " " + second + " added " + MapMarkClient.addedForTest + " moved " + MapMarkClient.movedForTest + " " + MapMarkClient.errorForTest);
                // C-8: 이 폴더의 표시는 세계 안에는 그리지 않는다 (M 지도에서만). Diorama 의 세계 안 표시가 우리 것을 건너뛴 횟수로 확인한다
                check("the town's map marks are left out of the map mod's in-world display (they show on the M map only)",
                        MapMarkClient.hiddenInWorldForTest > 0 && !MapMarkClient.hideInWorld("다른 폴더") && MapMarkClient.hideInWorld(folder),
                        MapMarkClient.hiddenInWorldForTest);
            } else {
                check("without the map mod, map marks are ignored quietly", !MapMarkClient.available() && second == -1 && MapMarkClient.addedForTest == 0);
            }
            // 점검용 표시를 지도에서 다시 뺀다
            onServer(mc, sp -> {
                com.rtshop.story.MapMarks.Config c = com.rtshop.story.MapMarks.get();
                com.rtshop.story.MapMarks.forgetAll(sp);
                try {
                    com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp), new com.rtshop.net.StoryPacket(
                            com.rtshop.net.StoryPacket.MAP_MARKS, "{\"folder\":\"" + c.folder + "\",\"marks\":[],\"gone\":[\"test:mark\"],\"notify\":false,\"force\":false}"));
                } catch (Throwable ignored) {
                }
            });
            waitTicks(40);
        });
        add(mc -> {
            if (net.minecraftforge.fml.ModList.get().isLoaded("diorama")) {
                int left = MapMarkClient.countForTest(com.rtshop.story.MapMarks.get().folder, "RT 점검 표시");
                check("a mark the server reports as gone is taken off the map again", left == 0 && MapMarkClient.removedForTest >= 1, left + " removed " + MapMarkClient.removedForTest);
            }
            waitTicks(5);
        });
        // 3.70.0: dhcompat 이 꺼 둔 ImmediatelyFast 빠른 버퍼 업로드를 dhcompat 이 없으면 한 번 되돌린다 (다른 값은 그대로)
        add(mc -> {
            String r1 = "", r2 = "", kept = "";
            try {
                java.nio.file.Path tmp = mc.gameDirectory.toPath().resolve("rtshop-if-test.json");
                java.nio.file.Files.writeString(tmp, "{\n  \"fast_buffer_upload\": false,\n  \"regular_buffer_size\": 4096,\n  \"hud_batching\": true\n}");
                r1 = FastBufferFix.restore(tmp);
                r2 = FastBufferFix.restore(tmp);
                com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(tmp)).getAsJsonObject();
                kept = o.get("fast_buffer_upload").getAsBoolean() + " " + o.get("regular_buffer_size").getAsInt() + " " + o.get("hud_batching").getAsBoolean();
                java.nio.file.Files.deleteIfExists(tmp);
            } catch (Throwable t) {
                kept = t.toString();
            }
            check("3.70.0 ImmediatelyFast's fast buffer upload that dhcompat switched off is turned back on once dhcompat is gone (other settings kept)",
                    "restored".equals(r1) && "already on".equals(r2) && "true 4096 true".equals(kept) && !FastBufferFix.lastForTest.startsWith("error"),
                    r1 + " / " + r2 + " / " + kept + " / at start: " + FastBufferFix.lastForTest + " · dhcompat " + FastBufferFix.dhcompatLoaded());
            waitTicks(2);
        });
        // K-1 (3.69.0): NPC 표시는 큰 지도에서 이름 대신 직업 상징 그림 (Diorama 는 그림이 있는 웨이포인트의 이름을 마우스를 올릴 때만 보인다)
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.story.MapMarks.forgetAll(sp);
                String dim = sp.level().dimension().location().toString();
                int px = sp.blockPosition().getX(), py = sp.blockPosition().getY(), pz = sp.blockPosition().getZ();
                String[][] d = {{"anvil", "RT 아이콘 대장장이", "24", "0"}, {"fish", "RT 아이콘 어부", "-24", "0"}, {"book", "RT 아이콘 기록관", "0", "24"},
                        {"sword", "RT 아이콘 검술", "0", "-24"}, {"coin", "RT 아이콘 은행", "17", "17"}, {"wheat", "RT 아이콘 농부", "-17", "17"}};
                for (String[] e : d) {
                    com.rtshop.story.MapMarks.mark(sp, "test:icon_" + e[0], e[1], dim, px + Integer.parseInt(e[2]), py, pz + Integer.parseInt(e[3]),
                            com.rtshop.story.MapMarks.C_SHOP, "rtshop:" + e[0]);
                }
                com.rtshop.story.MapMarks.mark(sp, "test:icon_old", "RT 아이콘 옛 표시", dim, px - 17, py, pz - 17, 0xFFE8C56A);   // 3.68 까지의 표시 (그림 없음)
            });
            waitTicks(60);
        });
        add(mc -> {
            onServer(mc, sp -> com.rtshop.story.MapMarks.mark(sp, "test:icon_old", "RT 아이콘 옛 표시", sp.level().dimension().location().toString(),
                    sp.blockPosition().getX() - 17, sp.blockPosition().getY(), sp.blockPosition().getZ() - 17, com.rtshop.story.MapMarks.C_TOWN, "rtshop:clover"));
            waitTicks(40);
        });
        add(mc -> {
            if (net.minecraftforge.fml.ModList.get().isLoaded("diorama")) {
                String folder = com.rtshop.story.MapMarks.get().folder;
                String anvil = MapMarkClient.iconForTest(folder, "RT 아이콘 대장장이"), old = MapMarkClient.iconForTest(folder, "RT 아이콘 옛 표시");
                int oldCount = MapMarkClient.countForTest(folder, "RT 아이콘 옛 표시");
                boolean loads = false, listed = false;
                try {
                    Class<?> wi = Class.forName("dev.diorama.render.WaypointIcons");
                    loads = wi.getMethod("image", String.class).invoke(null, "rtshop:anvil") != null
                            && wi.getMethod("image", String.class).invoke(null, "rtshop:clover") != null;
                    listed = ((java.util.List<?>) wi.getMethod("all").invoke(null)).contains("rtshop:anvil");
                } catch (Throwable t) {
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] waypoint icons: {}", t.toString());
                }
                check("K-1 NPC marks carry a picture of what the NPC does (Diorama shows it instead of the name on the big map, the name on hover); an older mark gets its picture in place",
                        "rtshop:anvil".equals(anvil) && "rtshop:clover".equals(old) && oldCount == 1 && loads && listed && MapMarkClient.iconsForTest >= 7,
                        anvil + " " + old + " x" + oldCount + " loads " + loads + " listed " + listed + " icons " + MapMarkClient.iconsForTest + " " + MapMarkClient.errorForTest);
                // 큰 지도를 열어 그림을 찍는다 (열 수 없으면 사진만 건너뛴다)
                try {
                    Class<?> ms = Class.forName("dev.diorama.MapScreen");
                    for (java.lang.reflect.Constructor<?> k : ms.getDeclaredConstructors()) {
                        Class<?>[] ps = k.getParameterTypes();
                        Object[] args = new Object[ps.length];
                        boolean ok = true;
                        for (int i = 0; i < ps.length; i++) {
                            if (ps[i] == boolean.class) args[i] = false;
                            else if (ps[i] == int.class) args[i] = 0;
                            else if (ps[i] == double.class) args[i] = 0D;
                            else if (ps[i] == float.class) args[i] = 0F;
                            else if (ps[i].isPrimitive()) ok = false;
                        }
                        if (!ok) continue;
                        try {
                            k.setAccessible(true);
                            mc.setScreen((net.minecraft.client.gui.screens.Screen) k.newInstance(args));
                            break;
                        } catch (Throwable t) {
                            com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] map screen {}: {}", java.util.Arrays.toString(ps), t.toString());
                        }
                    }
                } catch (Throwable t) {
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] map screen: {}", t.toString());
                }
            }
            waitTicks(60);
        });
        add(mc -> {
            if (mc.screen != null && mc.screen.getClass().getName().startsWith("dev.diorama")) shot(mc, "134_map_npc_icons");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.story.MapMarks.Config c = com.rtshop.story.MapMarks.get();
                com.rtshop.story.MapMarks.forgetAll(sp);
                try {
                    com.rtshop.net.ShopNet.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(() -> sp), new com.rtshop.net.StoryPacket(
                            com.rtshop.net.StoryPacket.MAP_MARKS, "{\"folder\":\"" + c.folder + "\",\"marks\":[],\"gone\":[\"test:icon_anvil\",\"test:icon_fish\",\"test:icon_book\","
                            + "\"test:icon_sword\",\"test:icon_coin\",\"test:icon_wheat\",\"test:icon_old\"],\"notify\":false,\"force\":false}"));
                } catch (Throwable ignored) {
                }
            });
            waitTicks(20);
        });
        // 미니맵의 NPC 아이콘 (3.58): 말을 걸어 본 NPC 만 뜨고, 설정으로 모두 끈다
        add(mc -> {
            net.minecraft.world.entity.npc.Villager rv = net.minecraft.world.entity.EntityType.VILLAGER.create(mc.level);
            net.minecraft.world.entity.npc.Villager wild = net.minecraft.world.entity.EntityType.VILLAGER.create(mc.level);
            if (rv != null && wild != null) {
                rv.setNoAi(true);
                rv.setCustomName(net.minecraft.network.chat.Component.literal("RT radar test"));
                MapMarkClient.learnForTest("{\"radar\":false,\"marks\":[],\"gone\":[]}");
                boolean before = MapMarkClient.hideOnRadar(rv);          // 서버가 "말을 걸어 본 NPC 만" 을 켜지 않았으면 가리지 않는다
                MapMarkClient.learnForTest("{\"radar\":true,\"marks\":[],\"gone\":[]}");
                boolean unmet = MapMarkClient.hideOnRadar(rv);
                MapMarkClient.learnForTest("{\"radar\":true,\"marks\":[{\"id\":\"npc:" + rv.getUUID() + "\"}],\"gone\":[]}");
                boolean met = !MapMarkClient.hideOnRadar(rv);
                ClientConfig.get().minimapNpcIcons = false;
                boolean off = MapMarkClient.hideOnRadar(rv);
                ClientConfig.get().minimapNpcIcons = true;
                boolean others = !MapMarkClient.hideOnRadar(wild) && !MapMarkClient.hideOnRadar(mc.player);
                // 3.78: 이야기에서 자리를 비운 NPC 는 말을 걸어 본 사이여도 미니맵 아이콘이 없다
                String lookBefore = NpcLookClient.lookOfForTest(rv.getId());
                NpcLookClient.receive("{\"looks\":{\"" + rv.getId() + "\":\"" + NpcLookClient.ABSENT + "\"}}");
                boolean absentHidden = MapMarkClient.hideOnRadar(rv);
                NpcLookClient.receive("{\"looks\":{\"" + rv.getId() + "\":\"" + lookBefore + "\"}}");
                boolean backShown = !MapMarkClient.hideOnRadar(rv);
                check("3.78 an NPC that is away in the story has no minimap icon (it comes back with the NPC)", absentHidden && backShown, absentHidden + " " + backShown);
                MapMarkClient.learnForTest("{\"radar\":true,\"marks\":[],\"gone\":[\"npc:" + rv.getUUID() + "\"]}");
                check("minimap icons: an RT Shop NPC shows only after it has been talked to, the setting hides them all, and ordinary villagers and players are never hidden",
                        !before && unmet && met && off && others && MapMarkClient.hideOnRadar(rv), before + " " + unmet + " " + met + " " + off + " " + others);
                // 지도 모드가 있으면: 말을 걸지 않은 NPC 를 곁에 세워 두고, 미니맵이 그 아이콘을 그리려 할 때 우리에게 묻는지 본다
                if (net.minecraftforge.fml.ModList.get().isLoaded("diorama") && mc.player != null) {
                    rv.setPos(mc.player.getX() + 3, mc.player.getY(), mc.player.getZ());
                    mc.level.putNonPlayerEntity(rv.getId(), rv);
                    RADAR_NPC = rv;
                    MapMarkClient.hiddenOnRadarForTest = 0;
                }
            }
            waitTicks(40);
        });
        add(mc -> {
            if (RADAR_NPC != null) {
                // 지도 모드의 설정(미니맵·몹 표시)이 꺼져 있으면 0 일 수 있어, 횟수만 적어 둔다
                check("info: the map mod's minimap asked RT Shop about an NPC icon this many times while an unmet NPC stood near", true, MapMarkClient.hiddenOnRadarForTest);
                mc.level.removeEntity(RADAR_NPC.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                RADAR_NPC = null;
            }
            MapMarkClient.learnForTest("{\"radar\":false,\"marks\":[],\"gone\":[]}");
            waitTicks(2);
        });
        // 칭호: 쌓은 기록만큼 열리고, 힘 쓰는 칭호와 내거는 칭호를 고른다
        add(mc -> {
            com.rtshop.rank.Ranks.testAnywhere = true;
            onServer(mc, sp -> {
                com.rtshop.rank.Ranks.resetForTest(sp);
                com.rtshop.rank.Ranks.add(sp, com.rtshop.rank.Ranks.KILLS, 120);
                com.rtshop.rank.Ranks.add(sp, com.rtshop.rank.Ranks.BOSSES, 3);
                com.rtshop.rank.Ranks.earned(sp, 34500);
                com.rtshop.rank.Ranks.spent(sp, 12000);
                com.rtshop.rank.Ranks.add(sp, com.rtshop.rank.Ranks.QUESTS, 12);
                com.rtshop.rank.Ranks.openTitles(sp);
            });
            waitTicks(15);
        });
        add(mc -> {
            if (mc.screen instanceof TitleScreen t) {
                check("the title keeper's screen lists every category, shows the titles earned so far as open and nothing is cut off",
                        t.catsForTest() == com.rtshop.rank.Ranks.CATS.length && t.openForTest() >= 6 && t.fitsForTest() && t.effectsForTest() == 0,
                        t.catsForTest() + " / " + t.openForTest() + " / " + t.fitsForTest());
                t.selectForTest("kills");
                t.effectForTest("kills_2");
                t.showForTest("bosses_1");
            } else {
                check("the title keeper's screen lists every category, shows the titles earned so far as open and nothing is cut off", false, mc.screen);
            }
            waitTicks(15);
        });
        add(mc -> {
            check("a title can be put to use and another one shown in front of the name from the screen",
                    mc.screen instanceof TitleScreen t && t.effectsForTest() == 1 && t.shownForTest().equals("bosses_1"), mc.screen);
            shot(mc, "127a_titles");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.rank.Ranks.openRanks(sp));
            waitTicks(40);   // 3.93.2: 15틱으로는 느린 기계에서 창이 뜨기 전에 다음 걸음이 돌았다 (run 46575401450)
        });
        add(mc -> {
            if (mc.screen instanceof RankScreen r) {
                r.selectForTest("kills");
                check("the ranking clerk's screen lists every category with this week's ranking and nothing is cut off",
                        r.catsForTest() == com.rtshop.rank.Ranks.CATS.length && r.rowsForTest() >= 1 && r.fitsForTest() && r.pendingForTest() == 0,
                        r.catsForTest() + " / " + r.rowsForTest() + " / " + r.fitsForTest());
            } else {
                check("the ranking clerk's screen lists every category with this week's ranking and nothing is cut off", false, mc.screen);
            }
            shot(mc, "127b_ranks");
            onServer(mc, sp -> {
                // 3.79: 경쟁자가 있어야 보상이 나간다 → 아래 자리에 한 사람을 둔다 (처치 1)
                java.util.UUID rivalId = java.util.UUID.nameUUIDFromBytes("rtshop_rival".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                com.rtshop.rank.Ranks.Rec rival = new com.rtshop.rank.Ranks.Rec();
                rival.name = "rtshop_rival";
                rival.week.put(com.rtshop.rank.Ranks.KILLS, 1L);
                com.rtshop.rank.Ranks.data(sp.server).recs.put(rivalId, rival);
                com.rtshop.rank.Ranks.settle(sp.server);
                com.rtshop.rank.Ranks.data(sp.server).recs.remove(rivalId);
                com.rtshop.rank.Ranks.openRanks(sp);
            });
            waitTicks(15);
        });
        add(mc -> {
            if (mc.screen instanceof RankScreen r) {
                r.selectForTest("kills");
                r.lastWeekForTest(true);
                check("after the week closes the clerk shows last week's ranking and holds a reward to collect",
                        r.rowsForTest() >= 1 && r.pendingForTest() > 0, r.rowsForTest() + " / " + r.pendingForTest());
                shot(mc, "127c_ranks_last_week");
                r.claimForTest();
            } else {
                check("after the week closes the clerk shows last week's ranking and holds a reward to collect", false, mc.screen);
            }
            waitTicks(15);
        });
        add(mc -> {
            check("the weekly reward is collected from the clerk", mc.screen instanceof RankScreen r && r.pendingForTest() == 0, mc.screen);
            // 3.75.0 (사용자 W-6): OP 는 순위 창에서 보상(1 · 2 · 3위 Gold)을 고친다
            boolean opened375 = mc.screen instanceof RankScreen r375 && r375.editRewardsForTest(30000, 15000, 7000, false);
            check("3.75 an operator gets reward boxes in the ranking window", opened375, mc.screen);
            waitTicks(15);
        });
        add(mc -> {
            boolean changed375 = mc.screen instanceof RankScreen r && r.rewardForTest(0) == 30000 && r.rewardForTest(1) == 15000 && r.rewardForTest(2) == 7000
                    && java.util.Arrays.equals(com.rtshop.rank.Ranks.get().categoryRewards.get("kills"), new long[]{30000, 15000, 7000});
            check("3.75 the ranking rewards changed in the window are saved for that category (ranks.json) and shown at once", changed375,
                    mc.screen instanceof RankScreen r2 ? r2.rewardForTest(0) + " " + r2.rewardForTest(2) : String.valueOf(mc.screen));
            shot(mc, "127d_rank_rewards_edit");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.rank.Ranks.setRewards("all", com.rtshop.rank.Ranks.REWARDS[0], com.rtshop.rank.Ranks.REWARDS[1], com.rtshop.rank.Ranks.REWARDS[2]);   // 3.96.0 기본값으로 되돌림
                com.rtshop.rank.Ranks.resetForTest(sp);
            });
            com.rtshop.rank.Ranks.testAnywhere = false;
            waitTicks(5);
        });
        add(mc -> {
            com.rtshop.story.Hunts.testMode = true;
            onServer(mc, sp -> {
                com.rtshop.story.Hunts.clearForTest(sp);
                com.rtshop.story.Hunts.openBoard(sp, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            BountyScreen bs = mc.screen instanceof BountyScreen x ? x : null;
            check("the bounty board opens with bounties to pick from", bs != null && bs.rowsForTest() > 0 && bs.takenForTest() == 0, mc.screen);
            if (bs != null) bs.takeFirstForTest();
            waitTicks(20);
        });
        add(mc -> {
            BountyScreen bs = mc.screen instanceof BountyScreen x ? x : null;
            check("taking a bounty on the board marks it as taken", bs != null && bs.takenForTest() == 1, bs == null ? mc.screen : bs.takenForTest());
            shot(mc, "117_bounty_board");
            check("RT Shop windows use the chosen window font (Noto Sans by default), not the game's pixel font",
                    bs != null && UiFont.get() != mc.font && bs.getFontForTest() == UiFont.get() && UiFont.get().width("가나다") > 0,
                    UiFont.id());
            ClientConfig.get().uiFont = "serif";
            ClientConfig.get().uiFontSize = 2;
            UiFont.changed();
            waitTicks(6);
        });
        add(mc -> {
            BountyScreen bs = mc.screen instanceof BountyScreen x ? x : null;
            check("switching to the serif font in large size rebuilds the open window with it",
                    bs != null && bs.getFontForTest() == UiFont.get() && "rtshop:ui_serif_l".equals(String.valueOf(UiFont.id())), UiFont.id());
            shot(mc, "117b_bounty_serif_large");
            ClientConfig.get().uiFont = "sans";
            ClientConfig.get().uiFontSize = 1;
            UiFont.changed();
            mc.setScreen(null);
            com.rtshop.story.Hunts.testMode = false;
            onServer(mc, com.rtshop.story.Hunts::clearForTest);
            waitTicks(2);
        });
        // ------------------------------------------------------------ Nightfall 무기를 든 모습 (풀팩에서만): 폐허 대검과 비교용 다른 대검
        if (net.minecraftforge.fml.ModList.get().isLoaded("efn")) {
            String[][] held = {{"efn:ruinsgreatsword", "119_efn_ruinsgreatsword"}, {"minecraft:diamond_sword", "119b_diamond_sword"}, {"efn:yamato_dmc", "119c_efn_yamato"}, {"efn:kusabimaru", "119d_efn_kusabimaru"}, {"efn:broadblade", "119e_efn_broadblade"}, {"efn:ruinsgreatsword", "119f_efn_ruinsgreatsword_zoom"}, {"efn:meen_spear", "119g_efn_duskfire"}};
            for (String[] h : held) {
                add(mc -> {
                    mc.setScreen(null);
                    onServer(mc, sp -> {
                        var it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(h[0]));
                        if (it != null) sp.getInventory().setItem(sp.getInventory().selected, new net.minecraft.world.item.ItemStack(it));
                        sp.setYRot(180);
                        sp.setXRot(10);
                    });
                    mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                    // 마지막 사진은 가까이서 (시야각을 좁혀 확대)
                    mc.options.fov().set(h[1].endsWith("_zoom") ? 30 : 70);
                    RenderProbe.reset();
                    waitTicks(30);
                });
                add(mc -> {
                    shot(mc, h[1]);
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] held {}: {}", h[0], mc.player == null ? "-" : mc.player.getMainHandItem());
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] EF renderer for {}: {}", h[0], efRendererInfo(mc.player == null ? null : mc.player.getMainHandItem()));
                    String calls = RenderProbe.dump();
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] EF renderer calls while holding {}: {}", h[0], calls);
                    if (h[1].equals("119_efn_ruinsgreatsword") || h[1].equals("119g_efn_duskfire")) {
                        check("Nightfall's " + h[0] + " is drawn as Epic Fight's 3D model, not Better Combat's flat item",
                                calls.contains("ef:RenderMeshItem") || calls.contains("ef:RenderAnimationItem") ? !calls.contains("vanilla-layer:PlayerItemInHandLayer:" + h[0]) : false, calls);
                    }
                    waitTicks(2);
                });
            }
            add(mc -> {
                mc.options.fov().set(70);
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                onServer(mc, sp -> sp.getInventory().setItem(sp.getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY));
                waitTicks(5);
            });
        }
        if (net.minecraftforge.fml.ModList.get().isLoaded("efn")) {
            add(mc -> {
                for (String id : new String[]{"efn:ruinsgreatsword", "efn:yamato_dmc", "efn:kusabimaru", "efn:hf_murasama", "efn:broadblade", "wom:moonless", "epicfight:diamond_greatsword"}) {
                    var it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
                    com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] EF renderer for {}: {}", id,
                            it == null || it == net.minecraft.world.item.Items.AIR ? "(no item)" : efRendererInfo(new net.minecraft.world.item.ItemStack(it)));
                }
                waitTicks(1);
            });
        }
        // ------------------------------------------------------------ 이야기로 열리는 장비 진열대
        add(mc -> {
            check("the server tells the client which gear tiers wait for which chapter (rare: middle of chapter 1, epic: chapter 1)",
                    "1장 중반".equals(StoryClient.GATE_RARE) && "1장".equals(StoryClient.GATE_EPIC), StoryClient.GATE_RARE + "/" + StoryClient.GATE_EPIC);
            net.minecraft.world.item.ItemStack sw = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
            sw.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 1);
            boolean creative = mc.player.isCreative();
            check("a rare sword shows as locked until chapter 1 (plain gear is open)",
                    creative || "1장 중반".equals(StoryClient.lockedChapter(sw)) && StoryClient.lockedChapter(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD)) == null,
                    creative + " " + StoryClient.lockedChapter(sw));
        });
        // ------------------------------------------------------------ 이야기 연출: 장 제목, 보스 등장(테마별), 환영
        add(mc -> {
            mc.setScreen(null);
            Cinematic.play("{\"kind\":\"title\",\"chapter\":\"제 1 장\",\"title\":\"잿불의 서약\",\"subtitle\":\"베스탈리아, 수도회의 마지막 거점\",\"color\":\"FF7A20\",\"theme\":\"ember\"}");
            Cinematic.timeForTest = 2.4F;
            waitTicks(6);
        });
        add(mc -> {
            check("a chapter title card plays", Cinematic.active() && "title".equals(Cinematic.kindForTest()));
            shot(mc, "110_story_chapter_title");
            com.rtshop.story.StoryConfig.Intro in = com.rtshop.story.StoryConfig.defaults().get("cataclysm:ignis");
            Cinematic.play(com.rtshop.story.BossIntros.cinema(in).toString());
            Cinematic.timeForTest = 2.6F;
            waitTicks(6);
        });
        add(mc -> {
            check("a boss entrance plays with the boss's name and epithet", Cinematic.active() && "boss".equals(Cinematic.kindForTest()));
            shot(mc, "111_boss_intro_ignis");
            Cinematic.play(com.rtshop.story.BossIntros.cinema(com.rtshop.story.StoryConfig.defaults().get("mowziesmobs:frostmaw")).toString());
            Cinematic.timeForTest = 2.2F;
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "111b_boss_intro_frostmaw");
            Cinematic.play(com.rtshop.story.BossIntros.cinema(com.rtshop.story.StoryConfig.defaults().get("cataclysm:the_leviathan")).toString());
            Cinematic.timeForTest = 2.2F;
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "111c_boss_intro_leviathan");
            Cinematic.play(com.rtshop.story.BossIntros.cinema(com.rtshop.story.StoryConfig.defaults().get("cataclysm:ender_guardian")).toString());
            Cinematic.timeForTest = 2.2F;
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "111d_boss_intro_ender_guardian");
            Cinematic.play("{\"kind\":\"vision\",\"speaker\":\"꿈속의 기사\",\"text\":\"또 왔구나, 견습이여.\\n이 불씨를 쥐어라. 언젠가 네가 지켜야 할 것이다.\",\"color\":\"FF7A20\"}");
            Cinematic.timeForTest = 3.2F;
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "112_story_vision");
            Cinematic.play("{\"kind\":\"names\",\"title\":\"베스탈리아 연대기 · 잠든 이름\",\"speaker\":\"기록관 이사벨\",\"text\":\"헬바르, 서약을 거절한 기사\\n하르겐 · 이졸데 · 메르윈\\n그리고 이름을 내어 준 여덟째 왕\"}");
            Cinematic.timeForTest = 4.3F;
            waitTicks(6);
        });
        add(mc -> {
            check("the name-writing scene plays (names are penned line by line)", Cinematic.active() && "names".equals(Cinematic.kindForTest()));
            shot(mc, "112b_story_names");
            Cinematic.timeForTest = -1;
            Cinematic.play("{\"kind\":\"line\",\"seconds\":0.01}");
            waitTicks(4);
        });
        // ------------------------------------------------------------ 장소 조사 · 동행
        add(mc -> {
            mc.setScreen(null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            mc.options.fov().set(70);
            onServer(mc, sp -> {
                com.rtshop.quest.QuestManager.NpcDef n = new com.rtshop.quest.QuestManager.NpcDef();
                n.id = "t_comp";
                n.name = "기록관 이사벨";
                com.rtshop.quest.QuestManager.loaded().npcs.put(n.id, n);
                com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestDef.parse(com.google.gson.JsonParser.parseString(
                        "{\"id\":\"t_inspect\",\"giver\":\"quest_guide\",\"objectives\":[{\"type\":\"INSPECT\",\"target\":\"t_circle\",\"shape\":\"circle\","
                                + "\"text\":\"그을린 마법진\",\"lines\":[\"바닥에 원이 그을려 있다. 누군가 여기서 무언가를 불렀다.\",\"원 한가운데에 지워진 글자가 하나 있다.\"]}],"
                                + "\"companion\":{\"npc\":\"t_comp\",\"style\":\"melee\",\"lines\":{\"arrive\":[\"여기예요. 발밑을 조심해요.\"],\"spot\":[\"저기, 바닥에 뭔가 있어요.\"]}}}").getAsJsonObject());
                com.rtshop.quest.QuestManager.loaded().quests.put(q.id, q);
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0F, 14F);
                boolean ok = com.rtshop.quest.QuestManager.accept(sp, "t_inspect", null);
                com.rtshop.RtShop.LOGGER.info("[rtshop-clienttest] inspect quest accepted: {}", ok);
                com.rtshop.story.Spots.placeForTest(sp, "t_circle", sp.blockPosition().offset(0, 0, 3));
                com.rtshop.story.Spots.update(sp);
            });
            waitTicks(50);
        });
        add(mc -> {
            check("the trace to look at is shown in the world and can be aimed at", SpotClient.countForTest() == 1 && "t_circle".equals(SpotClient.aimedForTest()),
                    SpotClient.countForTest() + " / " + SpotClient.aimedForTest());
            check("3.75 a twinkling star hangs over the trace (seen from up to 192 blocks, only by the one on the quest)", SpotClient.starsForTest >= 1 && SpotClient.STAR_RANGE >= 128,
                    SpotClient.starsForTest);
            boolean comp = false;
            for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof com.rtshop.story.CompanionEntity) comp = true;
            }
            check("the companion walks beside the player once the quest place is reached", comp);
            shot(mc, "124_spot_marker");
            onServer(mc, sp -> sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 150F, 5F));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            waitTicks(25);
        });
        add(mc -> {
            shot(mc, "124b_companion");
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            onServer(mc, sp -> sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), 0F, 14F));
            waitTicks(10);
        });
        add(mc -> {
            SpotClient.look("t_circle");
            waitTicks(20);
        });
        add(mc -> {
            check("looking closer opens what is written there", mc.screen instanceof DialogueScreen, mc.screen);
            shot(mc, "124c_spot_text");
            if (mc.player != null) com.rtshop.client.ClientCmd.send("rtshop spot done t_circle");
            mc.setScreen(null);
            waitTicks(30);
        });
        add(mc -> {
            check("after the look is finished the trace is gone", SpotClient.countForTest() == 0, SpotClient.countForTest());
            if (mc.player != null) com.rtshop.client.ClientCmd.send("rtshop notebook");
            waitTicks(15);
        });
        add(mc -> {
            check("the field notebook opens with the trace just examined", mc.screen instanceof NotebookScreen n && n.countForTest() == 1, mc.screen);
            shot(mc, "124d_notebook");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.quest.QuestManager.abandon(sp, "t_inspect");
                com.rtshop.quest.QuestManager.loaded().quests.remove("t_inspect");
                com.rtshop.quest.QuestManager.loaded().npcs.remove("t_comp");
            });
            waitTicks(30);
        });
        // 3.64.1: 룬 제단 구슬의 기본 색은 달빛 은백. 3.64.0 이 기본값으로 적어 둔 blue 는 옮기고, 이 판부터 저장한(고른) 색은 그대로 둔다
        add(mc -> {
            com.google.gson.JsonObject old641 = com.google.gson.JsonParser.parseString("{\"altarOrbColor\":\"blue\"}").getAsJsonObject();
            com.google.gson.JsonObject chosen641 = com.google.gson.JsonParser.parseString("{\"altarOrbColor\":\"blue\",\"altarOrbColorVersion\":2}").getAsJsonObject();
            com.google.gson.JsonObject gold641 = com.google.gson.JsonParser.parseString("{\"altarOrbColor\":\"Gold \"}").getAsJsonObject();
            String r641 = ClientConfig.orbColorFrom(old641) + " " + ClientConfig.orbColorFrom(chosen641) + " " + ClientConfig.orbColorFrom(gold641) + " "
                    + ClientConfig.orbColorFrom(new com.google.gson.JsonObject()) + " " + ClientConfig.get().altarOrbColor + " " + ArcaneOrbRenderer.color();
            check("3.64.1 the rune altar orb is moonlight silver by default: a 3.64.0 file that only holds the old default (blue) moves to silver, a colour saved from now on stays as it is",
                    r641.equals("ice blue gold ice ice ice"), r641);
        });
        // 3.64: 강화 모루의 빛 — 다가가 서 있으면 받침의 룬 띠와 옆면의 보석이 켜진다 (그림으로 확인: 130_anvil_glow)
        add(mc -> {
            onServer(mc, sp -> {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                double fx = look.x, fz = look.z, len = Math.max(0.01, Math.sqrt(fx * fx + fz * fz));
                net.minecraft.core.BlockPos at364 = net.minecraft.core.BlockPos.containing(sp.getX() + fx / len * 2.6, sp.getY(), sp.getZ() + fz / len * 2.6);
                for (int dy364 = 0; dy364 <= 2; dy364++) sp.serverLevel().setBlockAndUpdate(at364.above(dy364), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                sp.serverLevel().setBlockAndUpdate(at364, com.rtshop.enhance.ModEnhance.ANVIL.get().defaultBlockState());
                ANVIL_364 = at364;
                ANVIL_ROT_364 = new float[]{sp.getYRot(), sp.getXRot()};
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 32F);
            });
            ANVIL_DRAWN_364 = EnhanceAnvilGlow.drawnForTest;
            ANVIL_ADD_375 = EnhanceAnvilGlow.addDrawnForTest;
            ANVIL_SH_375 = EnhanceAnvilGlow.shaderDrawnForTest;
            waitTicks(70);
        });
        add(mc -> {
            float lv364 = ANVIL_364 == null ? -1F : EnhanceAnvilGlow.levelForTest(ANVIL_364);
            check("3.64 the enhance anvil lights up when someone stands near it: its glow is fully on and is really being drawn (rune band and gem, two layers)",
                    lv364 > 0.95F && EnhanceAnvilGlow.drawnForTest > ANVIL_DRAWN_364, lv364 + " drawn=" + (EnhanceAnvilGlow.drawnForTest - ANVIL_DRAWN_364));
            shot(mc, "130_anvil_glow");
            // 3.75 (W-16): 셰이더가 없으면 지금까지와 같은 두 겹, 셰이더용 그림은 쓰지 않는다
            boolean sh375 = ShaderState.on();
            check("3.75 without a shader the enhance anvil keeps its two layers (soft glow layer drawn, the shader-only picture not used)",
                    sh375 || (EnhanceAnvilGlow.addDrawnForTest > ANVIL_ADD_375 && EnhanceAnvilGlow.shaderDrawnForTest == ANVIL_SH_375),
                    "shader=" + sh375 + " add=" + (EnhanceAnvilGlow.addDrawnForTest - ANVIL_ADD_375) + " sh=" + (EnhanceAnvilGlow.shaderDrawnForTest - ANVIL_SH_375));
            // 셰이더에서 켜지고 꺼지는 모습: 드러나는 빛 = 켜진 정도 (작은 걸음마다 매끈하게), 투명도는 셰이더가 버리는 0.1 아래로 내려가지 않는다
            StringBuilder bad375 = new StringBuilder();
            float prev375 = -1F;
            int minA375 = 255;
            for (int i375 = 1; i375 <= 1000; i375++) {
                float g375 = i375 / 1000F;
                float shown375 = EnhanceAnvilGlow.shaderShownForTest(g375);
                minA375 = Math.min(minA375, EnhanceAnvilGlow.shaderColor(g375)[0]);
                if (Math.abs(shown375 - g375) > 0.02F || shown375 + 0.004F < prev375) bad375.append(g375).append('=').append(shown375).append(' ');
                prev375 = shown375;
            }
            check("3.75 with a shader the anvil glow fades in and out smoothly: the light shown follows the glow level step by step, and its opacity never drops under the 0.1 the shader throws away",
                    bad375.length() == 0 && minA375 >= 26 && EnhanceAnvilGlow.shaderShownForTest(0.004F) < 0.01F,
                    "minAlpha=" + minA375 + " off=" + EnhanceAnvilGlow.shaderShownForTest(0.004F) + " " + (bad375.length() > 200 ? bad375.substring(0, 200) : bad375));
            onServer(mc, sp -> {
                if (ANVIL_364 != null) sp.serverLevel().setBlockAndUpdate(ANVIL_364, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                if (ANVIL_ROT_364 != null) sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), ANVIL_ROT_364[0], ANVIL_ROT_364[1]);
            });
            waitTicks(15);
        });
        // 3.90 (M-22): 리더보드 「불씨의 비석」 — 앞에 세우고 낮 · 종목이 바뀌는 순간 · 밤을 그림으로 확인 (390_leaderboard · 390b · 390c)
        add(mc -> {
            onServer(mc, sp -> {
                net.minecraft.core.Direction ahead390 = sp.getDirection();
                net.minecraft.core.Direction facing390 = ahead390.getOpposite();
                net.minecraft.core.Direction right390 = com.rtshop.rank.LeaderboardBlock.right(facing390);
                net.minecraft.core.BlockPos main390 = sp.blockPosition().relative(ahead390, 4);
                for (int d390 = 1; d390 <= 6; d390++) {
                    for (int w390 = -2; w390 <= 3; w390++) {
                        for (int h390 = 0; h390 <= 5; h390++) {
                            sp.serverLevel().setBlockAndUpdate(sp.blockPosition().relative(ahead390, d390).relative(right390, w390).above(h390), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                        }
                        sp.serverLevel().setBlockAndUpdate(sp.blockPosition().relative(ahead390, d390).relative(right390, w390).below(), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                    }
                }
                String[] names390 = {"Steve", "Alex", "하늘빛", "Kai_07", "모리"};
                long[][] vals390 = {{1_284_500L, 2_980L, 29L}, {1_107_320L, 1_977L, 38L}, {962_040L, 1_530L, 41L}, {815_900L, 3_412L, 12L}, {640_210L, 2_451L, 17L}};
                LB_FAKES_390.clear();
                for (int i390 = 0; i390 < names390.length; i390++) {
                    com.rtshop.rank.Ranks.Rec rec390 = new com.rtshop.rank.Ranks.Rec();
                    rec390.name = names390[i390];
                    rec390.week.put(com.rtshop.rank.Ranks.EARNED, vals390[i390][0] * 10L);   // 시험 세계의 다른 기록보다 위에 오도록 크게
                    rec390.week.put(com.rtshop.rank.Ranks.KILLS, vals390[i390][1] * 10L);
                    rec390.week.put(com.rtshop.rank.Ranks.BOSSES, vals390[i390][2] * 10L);
                    java.util.UUID id390 = new java.util.UUID(390L, i390);
                    com.rtshop.rank.Ranks.data(sp.server).recs.put(id390, rec390);
                    LB_FAKES_390.add(id390);
                }
                com.rtshop.rank.LeaderboardBlock.place(sp.serverLevel(), main390, facing390, com.rtshop.enhance.ModEnhance.LEADERBOARD.get().defaultBlockState());
                LB_390 = main390;
                LB_FACING_390 = facing390;
                LB_ROT_390 = new float[]{sp.getYRot(), sp.getXRot()};
                LB_TIME_390 = sp.serverLevel().getDayTime();
                sp.serverLevel().setDayTime(6000L);
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), ahead390.toYRot(), -12F);
                sp.serverLevel().setWeatherParameters(12000, 0, false, false);
            });
            LB_DRAWN_390 = LeaderboardRenderer.drawnForTest;
            LeaderboardRenderer.phaseForTest = new float[]{0F, 1F, 0F, -1F};
            waitTicks(60);
        });
        add(mc -> {
            boolean placed390 = LB_390 != null && mc.level.getBlockEntity(LB_390) instanceof com.rtshop.rank.LeaderboardBlockEntity;
            int cats390 = placed390 ? ((com.rtshop.rank.LeaderboardBlockEntity) mc.level.getBlockEntity(LB_390)).cats.size() : -1;
            check("3.90 M-22 the Ember Stone leaderboard is drawn in the world: this week's title, five burning names with their records, three event dots",
                    placed390 && cats390 == 3 && LeaderboardRenderer.drawnForTest > LB_DRAWN_390 && LeaderboardRenderer.rowsForTest == 5 && !LeaderboardRenderer.titleForTest.isEmpty(),
                    "placed=" + placed390 + " cats=" + cats390 + " drawn=" + (LeaderboardRenderer.drawnForTest - LB_DRAWN_390) + " rows=" + LeaderboardRenderer.rowsForTest + " title=" + LeaderboardRenderer.titleForTest);
            float[] mid390 = LeaderboardRenderer.phase(100L, 0F, 10, 3), out390 = LeaderboardRenderer.phase(195L, 0F, 10, 3), in390 = LeaderboardRenderer.phase(203L, 0F, 10, 3),
                    one390 = LeaderboardRenderer.phase(199L, 0F, 10, 1);
            check("3.90 M-22 the leaderboard changes its event every 10 seconds: the names fade into sparks at the end of a turn and the next event's names flare up; with one event nothing changes",
                    mid390[0] == 0F && mid390[1] == 1F && mid390[3] < 0F && out390[0] == 0F && out390[1] < 0.5F && out390[3] > 0F
                            && in390[0] == 1F && in390[1] < 1F && in390[2] > 0F && in390[3] > 0.5F && one390[1] == 1F && one390[3] < 0F,
                    java.util.Arrays.toString(mid390) + java.util.Arrays.toString(out390) + java.util.Arrays.toString(in390) + java.util.Arrays.toString(one390));
            check("3.90 M-22 records read as the mock: Gold events end in G, counts are plain numbers",
                    LeaderboardRenderer.value("earned", 1284500L).equals("1,284,500 G") && LeaderboardRenderer.value("kills", 3412L).equals("3,412"),
                    LeaderboardRenderer.value("earned", 1284500L) + " / " + LeaderboardRenderer.value("kills", 3412L));
            shot(mc, "390_leaderboard");
            LeaderboardRenderer.phaseForTest = new float[]{0F, 0.45F, 0F, 0.33F};
            waitTicks(8);
        });
        add(mc -> {
            shot(mc, "390b_leaderboard_change");
            LeaderboardRenderer.phaseForTest = new float[]{1F, 1F, 0F, -1F};
            onServer(mc, sp -> sp.serverLevel().setDayTime(18000L));
            waitTicks(40);
        });
        add(mc -> {
            shot(mc, "390c_leaderboard_night");
            // 3.90.1: 셰이더가 켜진 것으로 치고 한낮에 다시 — 빛을 반투명 단계(바탕이 투명한 그림)로 그려도 금 상감 · 문장 · 메달이 그대로 보여야 한다
            LB_EYES_3901 = LeaderboardRenderer.eyesGlowForTest;
            LB_SH_3901 = LeaderboardRenderer.shaderGlowForTest;
            ShaderState.forceForTest = Boolean.TRUE;
            onServer(mc, sp -> sp.serverLevel().setDayTime(6000L));
            waitTicks(40);
        });
        add(mc -> {
            long eyes3901 = LeaderboardRenderer.eyesGlowForTest - LB_EYES_3901, sh3901 = LeaderboardRenderer.shaderGlowForTest - LB_SH_3901;
            boolean keyed3901 = true;
            StringBuilder tex3901 = new StringBuilder();
            for (net.minecraft.resources.ResourceLocation rl3901 : new net.minecraft.resources.ResourceLocation[]{LeaderboardRenderer.FACE_GLOW_SH, LeaderboardRenderer.BACK_GLOW_SH,
                    LeaderboardRenderer.BASE_GLOW_SH, LeaderboardRenderer.SPARK_SH}) {
                // 셰이더용 그림: 검은 바탕이 투명해야 한다 (대부분의 점이 투명도 0)
                try (java.io.InputStream in3901 = mc.getResourceManager().open(rl3901); com.mojang.blaze3d.platform.NativeImage img3901 = com.mojang.blaze3d.platform.NativeImage.read(in3901)) {
                    int clear3901 = 0, all3901 = img3901.getWidth() * img3901.getHeight(), faint3901 = 0;
                    for (int y3901 = 0; y3901 < img3901.getHeight(); y3901++) {
                        for (int x3901 = 0; x3901 < img3901.getWidth(); x3901++) {
                            int a3901 = img3901.getPixelRGBA(x3901, y3901) >>> 24;
                            if (a3901 == 0) clear3901++;
                            else if (a3901 < 30) faint3901++;
                        }
                    }
                    boolean ok3901 = clear3901 > all3901 / 2 && clear3901 < all3901 && faint3901 == 0;
                    keyed3901 &= ok3901;
                    tex3901.append(rl3901.getPath().substring(rl3901.getPath().lastIndexOf('/') + 1)).append('=').append(clear3901 * 100 / all3901).append("% ");
                } catch (Exception ex3901) {
                    keyed3901 = false;
                    tex3901.append(ex3901);
                }
            }
            check("3.90.1 with a shader pack on, the Ember Stone's glow is drawn in the see-through stage from pictures whose black ground is clear (never the self-lit 'eyes' way, "
                            + "which shaders paint as solid black over the gold inlay, crest and medals); without a shader it is drawn as before",
                    sh3901 > 0 && eyes3901 == 0 && LB_EYES_3901 > 0 && keyed3901, "shader-way=" + sh3901 + " eyes-way=" + eyes3901 + " before=" + LB_EYES_3901 + " clear " + tex3901
                            + "outline hidden=" + LeaderboardClient.hiddenForTest);
            shot(mc, "390d_leaderboard_shader_way");
            ShaderState.forceForTest = null;
            LeaderboardRenderer.phaseForTest = null;
            onServer(mc, sp -> {
                if (LB_TIME_390 >= 0) sp.serverLevel().setDayTime(LB_TIME_390);
                for (java.util.UUID id390 : LB_FAKES_390) com.rtshop.rank.Ranks.data(sp.server).recs.remove(id390);
                LB_FAKES_390.clear();
                if (LB_390 != null) sp.serverLevel().setBlockAndUpdate(LB_390, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                if (LB_ROT_390 != null) sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), LB_ROT_390[0], LB_ROT_390[1]);
            });
            waitTicks(15);
        });
        // 3.90 (M-36): 파티 HUD 세 모양 · 파티 화면 · 핑과 바퀴 · 윤곽 — 그림으로 확인 (391_party_*)
        add(mc -> {
            PARTY_STYLE_391 = ClientConfig.get().partyHudStyle;
            PartyHud.holdForTest = true;
            ClientConfig.get().partyHudStyle = "plate";
            PartyClient.accept(partySample391(mc, false));
            waitTicks(16);   // 모드팩 화면 시험은 한 장을 그리는 데 여러 틱이 걸린다 (3틱으로는 HUD 가 아직 안 그려진 적이 있었다)
        });
        add(mc -> {
            check("3.90 M-36 party display, nameplate style: the four other members are listed (face, name, health, direction and distance)",
                    PartyHud.rowsForTest == 4 && PartyHud.styleForTest.equals("plate") && PartyClient.members.size() == 5, PartyHud.rowsForTest + " " + PartyHud.styleForTest);
            shot(mc, "391_party_hud_plate");
            ClientConfig.get().partyHudStyle = "slim";
            waitTicks(16);   // 모드팩 화면 시험은 한 장을 그리는 데 여러 틱이 걸린다 (3틱으로는 HUD 가 아직 안 그려진 적이 있었다)
        });
        add(mc -> {
            check("3.90 M-36 party display, slim style", PartyHud.rowsForTest == 4 && PartyHud.styleForTest.equals("slim"), PartyHud.styleForTest);
            shot(mc, "391b_party_hud_slim");
            ClientConfig.get().partyHudStyle = "medal";
            waitTicks(16);   // 모드팩 화면 시험은 한 장을 그리는 데 여러 틱이 걸린다 (3틱으로는 HUD 가 아직 안 그려진 적이 있었다)
        });
        add(mc -> {
            check("3.90 M-36 party display, medallion style; with 7 or more others the nameplate style narrows itself to slim",
                    PartyHud.rowsForTest == 4 && PartyHud.styleForTest.equals("medal") && PartyHud.size("plate", 4)[1] > PartyHud.size("slim", 4)[1], PartyHud.styleForTest);
            shot(mc, "391c_party_hud_medal");
            ClientConfig.get().partyHudStyle = PARTY_STYLE_391;
            PartyClient.accept(partySample391(mc, true));
            mc.setScreen(new PartyScreen());
            waitTicks(16);
        });
        add(mc -> {
            check("3.90 M-36 the party window opens with the roster on the left and the invite panel on the right (people to invite, the invitation I got), with buttons for all of it",
                    mc.screen instanceof PartyScreen ps391 && PartyScreen.membersShownForTest == 5 && PartyScreen.onlineShownForTest == 3 && PartyScreen.inviteShownForTest && ps391.hitsForTest() >= 10,
                    mc.screen + " members=" + PartyScreen.membersShownForTest + " online=" + PartyScreen.onlineShownForTest + " invite=" + PartyScreen.inviteShownForTest);
            shot(mc, "391d_party_screen");
            mc.setScreen(null);
            onServer(mc, sp -> {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                double fx = look.x, fz = look.z, len = Math.max(0.01, Math.sqrt(fx * fx + fz * fz));
                net.minecraft.world.entity.monster.Zombie z391 = net.minecraft.world.entity.EntityType.ZOMBIE.create(sp.serverLevel());
                if (z391 != null) {
                    z391.setNoAi(true);
                    z391.setSilent(true);
                    z391.setPersistenceRequired();
                    z391.moveTo(sp.getX() + fx / len * 5, sp.getY(), sp.getZ() + fz / len * 5, sp.getYRot() + 180F, 0F);
                    sp.serverLevel().addFreshEntity(z391);
                    PARTY_ZOMBIE_391 = z391.getId();
                }
            });
            waitTicks(20);
        });
        add(mc -> {
            net.minecraft.world.entity.Entity z391 = PARTY_ZOMBIE_391 < 0 ? null : mc.level.getEntity(PARTY_ZOMBIE_391);
            PARTY_GLOW_BEFORE_391 = z391 != null && mc.shouldEntityAppearGlowing(z391);
            String dim391 = mc.level.dimension().location().toString();
            long now391 = System.currentTimeMillis();
            String[] kinds391 = {"danger", "go", "loot"};
            for (int i391 = 0; i391 < 3; i391++) {
                PartyClient.Ping p391 = new PartyClient.Ping();
                p391.from = new String[]{"Rowan", "도토리묵", "Aria_K"}[i391];
                p391.kind = kinds391[i391];
                p391.color = i391 + 1;
                p391.dim = dim391;
                p391.born = now391 - 600L;
                p391.until = now391 + 60_000L;
                net.minecraft.world.phys.Vec3 look391 = mc.player.getLookAngle();
                double fx391 = look391.x, fz391 = look391.z, len391 = Math.max(0.01, Math.sqrt(fx391 * fx391 + fz391 * fz391));
                if (i391 == 0 && z391 != null) {
                    p391.entity = z391.getId();
                } else {
                    double side391 = i391 == 1 ? -4 : 4;
                    p391.x = mc.player.getX() + fx391 / len391 * 9 - fz391 / len391 * side391;
                    p391.y = mc.player.getY() + 0.2;
                    p391.z = mc.player.getZ() + fz391 / len391 * 9 + fx391 / len391 * side391;
                }
                PartyClient.addPing(p391, false);
            }
            PartyClient.wheelForTest(true, 1);
            PartyClient.lastOutlinedId = -1;
            PartyClient.PROBE_CALLERS.clear();
            PartyClient.probeId = PARTY_ZOMBIE_391;
            waitTicks(16);
        });
        add(mc -> {
            net.minecraft.world.entity.Entity z391 = PARTY_ZOMBIE_391 < 0 ? null : mc.level.getEntity(PARTY_ZOMBIE_391);
            // 화면을 그리는 동안 연결(mixin)이 이 좀비에 핑의 색을 답했는가 (게임이 실제로 묻는 길)
            boolean hooked391 = z391 != null && PartyClient.lastOutlinedId == z391.getId() && PartyClient.lastOutlinedColor == 0xFF5040
                    && System.currentTimeMillis() - PartyClient.lastOutlinedAt < 3000L;
            String callers391 = String.join(" | ", PartyClient.PROBE_CALLERS);
            PartyClient.probeId = -1;
            PartyClient.lastAskedId = -1;
            boolean glow391 = z391 != null && mc.shouldEntityAppearGlowing(z391);
            int askedDirect391 = PartyClient.lastAskedId;
            int col391 = PartyClient.pendingOutline;
            int asked391 = PartyClient.outlineAskedForTest;
            int direct391 = z391 == null ? -2 : PartyClient.outlineColor(z391);   // 연결(mixin)을 거치지 않고 물어본 색
            StringBuilder names391 = new StringBuilder();
            if (!glow391) {   // 윤곽 연결이 붙지 않았을 때: 그 꼴의 메서드 이름을 남긴다
                for (java.lang.reflect.Method m391 : net.minecraft.client.Minecraft.class.getDeclaredMethods()) {
                    if (m391.getReturnType() == boolean.class && m391.getParameterCount() == 1 && m391.getParameterTypes()[0] == net.minecraft.world.entity.Entity.class) names391.append(m391.getName()).append(' ');
                }
            }
            check("3.90 M-36 a creature with a ping on it (and so a party member) gets an outline in the ping's colour, only on this screen; pings show as markers with the name and distance",
                    z391 != null && glow391 && hooked391 && direct391 == 0xFF5040 && PartyClient.pingsShownForTest == 3 && PartyClient.outlineColor(mc.player) < 0,
                    "zombie=" + (z391 != null) + " before=" + PARTY_GLOW_BEFORE_391 + " (another mod may already outline what you aim at) glow=" + glow391 + " colour=" + Integer.toHexString(col391)
                            + " hooked=" + hooked391 + " askedDirect=" + (z391 != null && askedDirect391 == z391.getId()) + " callers=[" + callers391 + "]"
                            + " direct=" + Integer.toHexString(direct391) + " asked=" + asked391 + " pings=" + PartyClient.PINGS.size() + " tag=" + (z391 != null && z391.isCurrentlyGlowing()) + " shown=" + PartyClient.pingsShownForTest + " " + names391);
            shot(mc, "391e_party_pings");
            PartyClient.wheelForTest(false, -1);
            PartyClient.clear();
            PartyHud.holdForTest = false;
            int id391 = PARTY_ZOMBIE_391;
            onServer(mc, sp -> {
                net.minecraft.world.entity.Entity e391 = sp.serverLevel().getEntity(id391);
                if (e391 != null) e391.discard();
            });
            waitTicks(10);
        });
        // 3.61: NPC 외형(사람 모습) · 보스 등장의 3D 카메라 · 민원 창
        add(mc -> {
            LOOK_IDS.clear();
            onServer(mc, sp -> {
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                double fx = look.x, fz = look.z, len = Math.max(0.01, Math.sqrt(fx * fx + fz * fz));
                fx /= len;
                fz /= len;
                net.minecraft.world.phys.Vec3 front = sp.position().add(fx * 3.2, 0, fz * 3.2);
                String[] who = {"order_archivist", "felix", "order_elder"};   // 3.83: 브람은 상점 NPC(장비 상인 브람)가 그 사람이라 따로 세우지 않는다
                for (int i361 = 0; i361 < who.length; i361++) {
                    double side = (i361 - 1) * 1.6;
                    var v361 = com.rtshop.quest.QuestManager.spawnNpc(sp.serverLevel(), front.add(-fz * side, 0, fx * side), sp.getYRot() + 180, who[i361]);
                    if (v361 != null) LOOK_IDS.add(v361.getId());
                }
            });
            waitTicks(60);
        });
        add(mc -> {
            LOOK_DRAWN = NpcLookClient.drawnForTest;
            check("3.61 npc looks: the server tells the screen which NPC wears which look, and the look files load",
                    LOOK_IDS.size() == 3 && NpcLookClient.knownForTest() >= 3 && NpcLookClient.quadsForTest("isabel") > 100 && NpcLookClient.quadsForTest("isabel") < 600 && NpcLookClient.quadsForTest("no_such_look") == -1,
                    LOOK_IDS + " known=" + NpcLookClient.knownForTest() + " isabel=" + NpcLookClient.quadsForTest("isabel"));
            waitTicks(10);
        });
        add(mc -> {
            check("3.61 npc looks: those NPCs are drawn as people instead of villagers", NpcLookClient.drawnForTest > LOOK_DRAWN, NpcLookClient.drawnForTest - LOOK_DRAWN);
            check("3.63 npc looks are cheap to draw: a figure sends at most a few hundred quads, and the faces turned away from the camera are skipped",
                    NpcLookClient.lastQuadsForTest > 20 && NpcLookClient.lastQuadsForTest < 400 && NpcLookClient.lastCulledForTest > 20,
                    NpcLookClient.lastQuadsForTest + " sent / " + NpcLookClient.lastCulledForTest + " skipped");
            check("3.64 npc name tags are drawn only up close: within the set distance yes, beyond it no (0 = as far as before, never past 64 blocks), and the NPCs standing right here have theirs",
                    NpcLookClient.nameShownAt(4.0 * 4.0, 16) && NpcLookClient.nameShownAt(16.0 * 16.0, 16) && !NpcLookClient.nameShownAt(17.0 * 17.0, 16)
                            && NpcLookClient.nameShownAt(40.0 * 40.0, 0) && !NpcLookClient.nameShownAt(70.0 * 70.0, 0) && !NpcLookClient.nameShownAt(70.0 * 70.0, 64)
                            && ClientConfig.get().npcNameDistance == 16 && NpcLookClient.namesDrawnForTest > 0,
                    ClientConfig.get().npcNameDistance + " drawn=" + NpcLookClient.namesDrawnForTest + " skipped=" + NpcLookClient.namesSkippedForTest);
            shot(mc, "131_npc_looks");
            int cam361 = LOOK_IDS.isEmpty() ? -1 : LOOK_IDS.get(LOOK_IDS.size() - 1);
            Cinematic.play("{\"kind\":\"boss\",\"name\":\"카메라 점검\",\"epithet\":\"3D 등장 연출\",\"color\":\"FF7A20\",\"shake\":0,\"seconds\":4,\"cam\":\"spiral\",\"entity\":" + cam361 + "}");
            waitTicks(30);
        });
        add(mc -> {
            check("3.61 boss camera: during a boss entrance the camera leaves the player's eyes and stands near the boss",
                    BossCam.active() && mc.getCameraEntity() != mc.player && BossCam.startsForTest > 0 && BossCam.styleForTest().equals("spiral")
                            && BossCam.STYLES.contains(com.rtshop.story.BossIntros.camOf("cataclysm:the_harbinger")), BossCam.active() + " " + BossCam.styleForTest() + " " + BossCam.lastForTest);
            shot(mc, "132_boss_cam");
            waitTicks(75);
        });
        add(mc -> {
            check("3.61 boss camera: when the entrance ends the camera is back in the player's eyes", !BossCam.active() && mc.getCameraEntity() == mc.player, mc.getCameraEntity());
            // 3.71: 보스 등장 건너뛰기 — 안내 글이 보이고, 건너뛰면 곧바로 끝나 카메라가 돌아온다
            int cam371 = LOOK_IDS.isEmpty() ? -1 : LOOK_IDS.get(LOOK_IDS.size() - 1);
            Cinematic.play("{\"kind\":\"boss\",\"name\":\"건너뛰기 점검\",\"epithet\":\"Enter\",\"color\":\"5AA0FF\",\"shake\":0,\"seconds\":6,\"cam\":\"orbit\",\"entity\":" + cam371 + "}");
            waitTicks(30);
        });
        add(mc -> {
            boolean before371 = Cinematic.skippable() && BossCam.active();
            shot(mc, "132b_boss_skip_hint");
            int n371 = Cinematic.skipsForTest;
            Cinematic.skip();
            check("3.71 boss entrance can be skipped (key 'skip scene', Enter by default): it was skippable, the skip took", before371 && Cinematic.skipsForTest == n371 + 1 && !BossCam.active(),
                    before371 + " skips " + Cinematic.skipsForTest + " cam " + BossCam.active() + " key " + ClientModEvents.SKIP_KEY.getTranslatedKeyMessage().getString());
            // 3.71 NPC 외형: 동행(이사벨)도 그 인물의 모습으로, 걸을 때 팔다리가 움직인다
            onServer(mc, sp -> {
                com.rtshop.story.CompanionEntity c371 = com.rtshop.story.CompanionEntity.forTest(sp.serverLevel(), "order_archivist", sp);
                COMPANION_ID = c371 == null ? -1 : c371.getId();
            });
            waitTicks(50);
        });
        add(mc -> {
            // 동행은 플레이어 기준 고정 자리(동 2.5 · 남 1.5)에 서므로 무작위 지형 · 방향에서는 시야 밖(뒤 · 나무 뒤)일 수 있다 — 바라본 뒤 그려졌는지 본다
            // (팩 15 시험에서 한 번 drawn 0)
            net.minecraft.world.entity.Entity look371 = mc.level == null ? null : mc.level.getEntity(COMPANION_ID);
            if (look371 != null && mc.player != null) {
                mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, look371.getEyePosition());
            }
            // 3.90.5: 모드팩 시험은 초당 2장쯤만 그려서 20틱(1초)으로는 동행이 한 번도 그려지지 않을 때가 있었다 (run 46343592771 · 46347845974 연속 drawn 0) → 넉넉히 기다린다
            waitTicks(100);
        });
        add(mc -> {
            int[] isa = NpcLookClient.partsForTest("isabel"), leon = NpcLookClient.partsForTest("leon");
            float[] walkLegs = NpcLookClient.pose(1.2F, 1F, 10F, true), walkSkirt = NpcLookClient.pose(1.2F, 1F, 10F, false), idle = NpcLookClient.pose(0F, 0F, 10F, true);
            boolean poses = Math.abs(walkLegs[3]) > 0.1F && walkLegs[3] == -walkLegs[4] && Math.abs(walkLegs[0] - walkLegs[1]) > 0.1F
                    && walkSkirt[3] == 0F && walkSkirt[5] > 0F && idle[3] == 0F && idle[2] > 0F && Math.abs(idle[0]) < 0.06F;
            check("3.71 npc looks move: arms and legs are their own parts (a skirt or long coat keeps the legs still), walking swings arms against legs, standing sways the arms a little",
                    isa.length == 6 && isa[2] > 0 && isa[3] > 0 && isa[4] == 0 && leon.length == 6 && leon[4] > 0 && leon[5] > 0 && poses,
                    java.util.Arrays.toString(isa) + " " + java.util.Arrays.toString(leon) + " legs " + java.util.Arrays.toString(walkLegs) + " skirt " + java.util.Arrays.toString(walkSkirt));
            check("3.71 a companion (Isabel) wears her own look instead of a villager's",
                    COMPANION_ID > 0 && NpcLookClient.lookOfForTest(COMPANION_ID).equals("isabel") && NpcLookClient.companionsDrawnForTest > 0,
                    COMPANION_ID + " look '" + NpcLookClient.lookOfForTest(COMPANION_ID) + "' drawn " + NpcLookClient.companionsDrawnForTest);
            // 3.75 (W-2): 동행은 모습을 엔티티에 싣고 온다 — 서버의 모습 목록(1초마다)을 기다리지 않는다
            net.minecraft.world.entity.Entity ce375 = mc.level == null ? null : mc.level.getEntity(COMPANION_ID);
            String synced375 = ce375 instanceof com.rtshop.story.CompanionEntity cc375 ? cc375.look() : "?";
            check("3.75 a companion carries its look with it, so it wears that look from the moment it appears (no villager look while the server's look list is on its way)",
                    "isabel".equals(synced375), synced375);
            shot(mc, "131b_companion_look");
            onServer(mc, sp -> {
                net.minecraft.world.entity.Entity c = sp.serverLevel().getEntity(COMPANION_ID);
                if (c != null) c.discard();
            });
            waitTicks(5);
        });
        add(mc -> {
            check("3.71 a skipped boss entrance is over within a moment and the camera is back in the player's eyes", !Cinematic.active() && mc.getCameraEntity() == mc.player,
                    Cinematic.active() + " " + mc.getCameraEntity());
            onServer(mc, sp -> {
                for (int id361 : LOOK_IDS) {
                    net.minecraft.world.entity.Entity e361 = sp.serverLevel().getEntity(id361);
                    if (e361 != null) e361.discard();
                }
                com.rtshop.petition.Petitions.forTestReset(sp.server);
                int first361 = com.rtshop.petition.Petitions.file(sp, "bug", "상점 창을 닫았다 열면 검색어가 남아 있어요.");
                com.rtshop.petition.Petitions.answer(sp.server, first361, "운영자", "확인했습니다. 다음 판에서 고치겠습니다.");
                com.rtshop.petition.Petitions.forTestNoCooldown();
                com.rtshop.petition.Petitions.file(sp, "land", "옆 토지와 경계가 한 칸 겹칩니다.");
                com.rtshop.petition.Petitions.open(sp, "", false);
            });
            waitTicks(20);
        });
        add(mc -> {
            check("3.61 reports: the clerk's window opens with the categories and a place to write", mc.screen instanceof PetitionScreen ps361 && ps361.rowsForTest() >= 5, mc.screen);
            // 3.74.0 (사용자 W-14): 한도보다 긴 글은 한도에서 잘리고, 글자 수는 창이 한 번만 그린다 (바닐라의 그림자 있는 글자 수 없음)
            int[] typed374 = mc.screen instanceof PetitionScreen pw374 ? pw374.typeForTest("가".repeat(1200)) : null;
            check("3.74 reports: text longer than the limit is cut at the limit (the letter count is drawn once, by the window)",
                    typed374 != null && typed374[0] == typed374[1] && typed374[1] > 0, typed374 == null ? "no box" : typed374[0] + "/" + typed374[1]);
            if (mc.screen instanceof PetitionScreen pv374) pv374.typeForTest("상점 창을 닫았다 열면 검색어가 남아 있어요.");
            shot(mc, "133_petition_new");
            if (mc.screen instanceof PetitionScreen pt361) pt361.tabForTest(1);
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "133b_petition_mine");
            mc.setScreen(null);
            // 3.71: 운영 탭 — 다른 사람이 낸 것처럼 몇 건을 더 두고 /rtshop report admin 으로 연다
            onServer(mc, sp -> {
                com.rtshop.petition.Petitions.forTestNoCooldown();
                com.rtshop.petition.Petitions.file(sp, "player", "광장에서 누가 계속 길을 막아요.");
                com.rtshop.petition.Petitions.forTestNoCooldown();
                com.rtshop.petition.Petitions.file(sp, "idea", "다음 축제 때 낚시 대회를 열어 주세요.");
                sp.server.getCommands().performPrefixedCommand(sp.createCommandSourceStack(), "rtshop report admin");
            });
            waitTicks(20);
        });
        add(mc -> {
            boolean on371 = mc.screen instanceof PetitionScreen pa371 && pa371.opForTest() && pa371.tabNowForTest() == 2 && pa371.allForTest() >= 4;
            check("3.71 reports: an operator gets the admin tab with every report (filter by state and category, answer · close · go · delete)", on371,
                    mc.screen instanceof PetitionScreen pb371 ? pb371.opForTest() + " tab " + pb371.tabNowForTest() + " all " + pb371.allForTest() : String.valueOf(mc.screen));
            if (mc.screen instanceof PetitionScreen pc371) pc371.filterForTest(3, -1);
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "133c_petition_admin");
            if (mc.screen instanceof PetitionScreen pd371) {
                pd371.filterForTest(0, -1);
                int idAns = 0;
                for (com.rtshop.petition.Petitions.Entry e371 : com.rtshop.petition.Petitions.data(mc.getSingleplayerServer()).list) if (e371.state == 0) idAns = e371.id;
                pd371.answerForTest(idAns, "광장에 안내판을 세웠습니다. 다시 그러면 알려 주세요.");
            }
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "133d_petition_answer");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.petition.Petitions.forTestReset(sp.server));
            // 3.72: 조합 증서 — 며칠 치 시세 · 소식을 만들어 두고 증권 창구(은행원)를 연 것처럼 연다
            onServer(mc, sp -> {
                com.rtshop.stock.Stocks.testAnywhere = true;
                com.rtshop.stock.Stocks.testing = true;
                com.rtshop.stock.Stocks.resetForTest(sp.server);
                java.util.Random r372 = new java.util.Random(7);
                for (int d = 0; d < 12; d++) {
                    for (String u : new String[]{"farm", "fish", "smith", "food", "land", "survey"}) {
                        com.rtshop.stock.Stocks.activity(sp.server, sp.getUUID(), u, 2000 + r372.nextInt(16000));
                    }
                    if (d == 9) com.rtshop.stock.Stocks.onQuestDone(sp, "story_3_38");
                    com.rtshop.stock.Stocks.advance(sp.server, 1, true);
                }
                com.rtshop.economy.Economy.addWallet(sp, 200_000);
                com.rtshop.stock.Stocks.buy(sp, "fish", 10);
                com.rtshop.stock.Stocks.buy(sp, "fish", 25);
                com.rtshop.stock.Stocks.open(sp, true, null, null, true);
            });
            waitTicks(20);
        });
        add(mc -> {
            boolean on372 = mc.screen instanceof StockScreen s372 && s372.tradeForTest() && s372.unionsForTest() == 6 && s372.mineForTest() == 2 && s372.fitsForTest();
            check("3.72 stocks: the exchange window opens with six unions, 14 days of prices, my certificates and the news; names fit", on372,
                    mc.screen instanceof StockScreen s2 ? s2.tradeForTest() + " " + s2.unionsForTest() + " " + s2.mineForTest() + " fits " + s2.fitsForTest() : String.valueOf(mc.screen));
            if (mc.screen instanceof StockScreen s3) s3.selectForTest("fish");
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "134_stock_exchange");
            // 시세판 블록처럼 보기만 (사고팔기 단추 없음)
            onServer(mc, sp -> com.rtshop.stock.Stocks.open(sp, false, null, null, true));
            waitTicks(10);
        });
        add(mc -> {
            check("3.72 stocks: the price board (block, command, certificate) only shows prices", mc.screen instanceof StockScreen s4 && !s4.tradeForTest(), mc.screen);
            if (mc.screen instanceof StockScreen s5) s5.selectForTest("survey");
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "134b_stock_board");
            mc.setScreen(null);
            // 3.73: /fpscheck — 화면 스레드를 몇 초 찍어 결과 파일을 남긴다
            FpsCheckClient.lastReportForTest = List.of();
            FpsCheckClient.lastFileForTest = null;
            FpsCheckClient.start(5);
            onServer(mc, sp -> {
                com.rtshop.stock.Stocks.testAnywhere = false;
                com.rtshop.stock.Stocks.testing = false;
                com.rtshop.stock.Stocks.resetForTest(sp.server);
                for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                    if (sp.getInventory().getItem(i).is(com.rtshop.item.ModItems.STOCK_CERTIFICATE.get())) sp.getInventory().setItem(i, ItemStack.EMPTY);
                }
            });
            waitTicks(180);
        });
        add(mc -> {
            String rep373 = String.join("\n", FpsCheckClient.lastReportForTest);
            boolean ok373 = !rep373.isEmpty() && rep373.contains("GPU:") && rep373.contains("FPS") && FpsCheckClient.lastFileForTest != null
                    && java.nio.file.Files.exists(FpsCheckClient.lastFileForTest);
            check("3.73 /fpscheck samples the render thread for a few seconds and writes a report (FPS, GPU wait, time by mod) into the game folder", ok373,
                    FpsCheckClient.lastReportForTest.size() + " lines · " + FpsCheckClient.lastFileForTest + " · " + (rep373.length() > 300 ? rep373.substring(0, 300) : rep373));
            // 3.76 ④: 위조 증서 한 장(판명 안 됨)과 판명된 한 장을 들고 증권 창구를 연다 — 가짜는 진짜와 똑같은 줄, 판명된 것은 붉은 줄, 줄마다 [확인]
            onServer(mc, sp -> {
                com.rtshop.stock.Stocks.testAnywhere = true;
                com.rtshop.stock.Stocks.testing = true;
                com.rtshop.stock.Stocks.resetForTest(sp.server);
                com.rtshop.stock.Stocks.advance(sp.server, 1, true);
                com.rtshop.economy.Economy.addWallet(sp, 200_000);
                com.rtshop.stock.Stocks.buy(sp, "fish", 10);
                LIFE_376 = com.rtshop.job.JobData.get(sp.server).of(sp.getUUID()).life;
                com.rtshop.job.JobData.get(sp.server).of(sp.getUUID()).life = "forger";
                sp.getInventory().add(new ItemStack(net.minecraft.world.item.Items.PAPER, 2));
                sp.getInventory().add(new ItemStack(net.minecraft.world.item.Items.GLOW_INK_SAC, 2));
                sp.getInventory().add(new ItemStack(net.minecraft.world.item.Items.HONEYCOMB, 2));
                ItemStack real376 = ItemStack.EMPTY;
                for (ItemStack st : sp.getInventory().items) if (st.is(com.rtshop.item.ModItems.STOCK_CERTIFICATE.get())) real376 = st;
                com.rtshop.stock.Forgery.forge(sp, real376);
                com.rtshop.stock.Forgery.forge(sp, real376);
                com.rtshop.stock.StockData sd376 = com.rtshop.stock.StockData.get(sp.server);
                for (ItemStack st : sp.getInventory().items) {
                    java.util.UUID id376 = com.rtshop.item.StockCertificateItem.id(st);
                    if (id376 != null && sd376.forged.containsKey(id376)) {
                        com.rtshop.stock.Forgery.expose(sp.server, sd376, id376, sd376.forged.get(id376), st, null);
                        break;
                    }
                }
                com.rtshop.stock.Stocks.open(sp, true, null, null, true);
            });
            waitTicks(15);
        });
        add(mc -> {
            int[] rows376 = mc.screen instanceof StockScreen s376 ? s376.rowsForTest() : new int[]{-1, -1};
            boolean chk376 = mc.screen instanceof StockScreen s376b && s376b.checkingForTest() && s376b.tradeForTest();
            if (mc.screen instanceof StockScreen s376c) s376c.selectForTest("fish");
            check("3.76 the exchange window shows a forged certificate exactly like a real one (two clean rows), the exposed one in red, and a [Check] button for the seal check",
                    rows376[0] == 2 && rows376[1] == 1 && chk376, java.util.Arrays.toString(rows376) + " check " + chk376);
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "134c_stock_forgery");
            mc.setScreen(null);
            ItemStack exp376 = ItemStack.EMPTY;
            for (ItemStack st : mc.player.getInventory().items) if (com.rtshop.item.StockCertificateItem.exposed(st) != null) exp376 = st;
            java.util.List<net.minecraft.network.chat.Component> tip376 = exp376.isEmpty() ? java.util.List.of()
                    : exp376.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            String tips376 = tip376.stream().map(net.minecraft.network.chat.Component::getString).reduce("", (x, y) -> x + " | " + y);
            check("3.76 an exposed forgery says so in its name and tooltip (others show nothing)", !exp376.isEmpty() && tips376.contains(net.minecraft.client.resources.language.I18n.get("item.rtshop.stock_certificate.exposed_exchange")),
                    tips376);
            onServer(mc, sp -> {
                com.rtshop.job.JobData.get(sp.server).of(sp.getUUID()).life = LIFE_376 == null ? "" : LIFE_376;
                com.rtshop.job.JobData.get(sp.server).setDirty();
                com.rtshop.stock.Stocks.testAnywhere = false;
                com.rtshop.stock.Stocks.testing = false;
                com.rtshop.stock.Stocks.resetForTest(sp.server);
                for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                    ItemStack st = sp.getInventory().getItem(i);
                    if (st.is(com.rtshop.item.ModItems.STOCK_CERTIFICATE.get()) || st.is(net.minecraft.world.item.Items.PAPER) || st.is(net.minecraft.world.item.Items.GLOW_INK_SAC)
                            || st.is(net.minecraft.world.item.Items.HONEYCOMB)) sp.getInventory().setItem(i, ItemStack.EMPTY);
                }
            });
            waitTicks(5);
        });
        // 3.77.0: 이야기 속에서 끌려간 이사벨은 그 사람의 화면에 그려지지 않는다 (로란의 「남은 불씨」 뒤 ~ 이그니스가 잠들 때까지)
        add(mc -> {
            ABSENT_377 = NpcLookClient.absentSkippedForTest;
            onServer(mc, sp -> {
                // 앞선 점검들이 사람을 옮겨 다니므로, 바로 앞에 이사벨을 새로 세운다 (끝나면 치움) — 고개는 수평으로
                sp.connection.teleport(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 0F);
                net.minecraft.world.phys.Vec3 lk = net.minecraft.world.phys.Vec3.directionFromRotation(0F, sp.getYRot());
                double len = Math.max(0.01, Math.sqrt(lk.x * lk.x + lk.z * lk.z));
                var v377 = com.rtshop.quest.QuestManager.spawnNpc(sp.serverLevel(), sp.position().add(lk.x / len * 3.0, 0, lk.z / len * 3.0), sp.getYRot() + 180, "order_archivist");
                ABSENT_ID_377 = v377 == null ? -1 : v377.getId();
                com.rtshop.quest.QuestData.Progress pr = com.rtshop.quest.QuestManager.progressOf(sp);
                pr.completed.remove("story_5_08");
                pr.completed.add("story_5_03");
                com.rtshop.quest.QuestData.get(sp.server).dirty();
            });
            waitTicks(50);
        });
        add(mc -> {
            int isa = ABSENT_ID_377;
            GONE_377 = isa > 0 && NpcLookClient.absent(isa) && NpcLookClient.absentSkippedForTest > ABSENT_377;
            GONE_INFO_377 = isa + " look '" + NpcLookClient.lookOfForTest(isa) + "' skipped " + (NpcLookClient.absentSkippedForTest - ABSENT_377);
            shot(mc, "131c_isabel_taken");
            onServer(mc, sp -> {
                com.rtshop.quest.QuestManager.progressOf(sp).completed.add("story_5_08");
                com.rtshop.quest.QuestData.get(sp.server).dirty();
            });
            waitTicks(50);
        });
        add(mc -> {
            int isa = ABSENT_ID_377;
            boolean back = isa > 0 && "isabel".equals(NpcLookClient.lookOfForTest(isa)) && !NpcLookClient.absent(isa);
            check("3.77 while Isabel is taken in the story she is not drawn on that player's screen (no figure, no name), and she is back once Ignis sleeps",
                    GONE_377 && back, GONE_INFO_377 + " → back '" + NpcLookClient.lookOfForTest(isa) + "'");
            onServer(mc, sp -> {
                com.rtshop.quest.QuestData.Progress pr = com.rtshop.quest.QuestManager.progressOf(sp);
                pr.completed.remove("story_5_03");
                pr.completed.remove("story_5_08");
                com.rtshop.quest.QuestData.get(sp.server).dirty();
                net.minecraft.world.entity.Entity v = sp.serverLevel().getEntity(ABSENT_ID_377);
                if (v != null) v.discard();
            });
            waitTicks(5);
        });
        // 3.78 (사용자 "툴팁 내용이 너무 많아서 잘려 보이는 문제"): 화면보다 긴 설명 창은 줄여서 위(이름)부터 보이고, 그래도 넘치면 휠로 넘긴다
        add(mc -> {
            TooltipFit.resetForTest();
            mc.setScreen(new LongTipScreen(mc.getWindow().getGuiScaledHeight() / 10 + 3));   // 화면보다 조금 길다: 줄이면 들어온다
            waitTicks(8);
        });
        add(mc -> {
            int sh = mc.getWindow().getGuiScaledHeight();
            TIP_FIT_378 = TooltipFit.fittedForTest > 0 && TooltipFit.lastScaleForTest < 1F && TooltipFit.lastScaleForTest >= TooltipFit.MIN_SCALE
                    && TooltipFit.lastTopForTest >= 0 && TooltipFit.lastBottomForTest <= sh;
            TIP_INFO_378 = "fit " + TooltipFit.fittedForTest + " scale " + TooltipFit.lastScaleForTest + " top " + TooltipFit.lastTopForTest + " bottom " + TooltipFit.lastBottomForTest + " / " + sh;
            shot(mc, "136a_tooltip_fit");
            TooltipFit.resetForTest();
            mc.setScreen(new LongTipScreen(mc.getWindow().getGuiScaledHeight() / 10 * 2 + 12));   // 아주 길다: 줄여도 넘쳐 휠로 넘긴다
            waitTicks(8);
        });
        add(mc -> {
            int top0 = TooltipFit.lastTopForTest, max = TooltipFit.lastScrollMaxForTest;
            TooltipFit.scrollForTest(-1);
            TooltipFit.scrollForTest(-1);
            int moved = TooltipFit.scrollForTest();
            boolean scrolls = TooltipFit.fittedForTest > 0 && Math.abs(TooltipFit.lastScaleForTest - TooltipFit.MIN_SCALE) < 1e-3 && max > 0 && top0 >= 0 && moved == 24;
            TIP_INFO_378 += " | long: scale " + TooltipFit.lastScaleForTest + " top " + top0 + " scrollMax " + max + " moved " + moved;
            shot(mc, "136b_tooltip_scroll_top");
            check("3.78 a tooltip taller than the screen is shrunk to fit with its name on screen; a very long one stops at a readable size and scrolls with the wheel",
                    TIP_FIT_378 && scrolls, TIP_INFO_378);
            if (com.rtshop.compat.BossesRiseRollOff.loaded()) {
                // 3.78: Bosses'Rise 의 구르기 표시(핫바 오른쪽 초록 화살표)는 꺼지고 Z 키는 풀렸다
                String st378 = BossesRiseRollClient.stateForTest();
                check("3.78 Bosses'Rise's dodge-roll marker next to the hotbar is off and its Z key is free", "gui=false bound=false".equals(st378),
                        st378 + " | " + BossesRiseRollClient.lastForTest);
            }
            waitTicks(6);
        });
        add(mc -> {
            shot(mc, "136c_tooltip_scrolled");
            mc.setScreen(null);
            waitTicks(4);
        });
        // 3.78 (W-13 살펴보기): 처음 얻은 이야기 물건은 이름 · 설명이 감춰지고 「?」 — 들고 우클릭하면 2초 뒤에 보인다
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.story.Examine.resetForTest(sp, true);
                EXAMINE_SLOT_378 = sp.getInventory().selected;
                EXAMINE_KEEP_378 = sp.getInventory().getItem(8).copy();
                sp.getInventory().setItem(8, new ItemStack(com.rtshop.item.ModItems.UNDYING_EMBER.get()));
                sp.getInventory().selected = 8;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(8));
                sp.inventoryMenu.broadcastChanges();
            });
            waitTicks(15);
        });
        add(mc -> {
            ItemStack held = mc.player.getMainHandItem();
            String unk = net.minecraft.client.resources.language.I18n.get("rtshop.examine.unknown_name");
            java.util.List<net.minecraft.network.chat.Component> tip = held.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            String tips = tip.stream().map(net.minecraft.network.chat.Component::getString).reduce("", (x, y) -> x + " | " + y);
            String hint = net.minecraft.client.resources.language.I18n.get("rtshop.examine.hint", "2");
            String guide = net.minecraft.client.resources.language.I18n.get("item.rtshop.undying_ember.guide");
            EXAMINE_HID_378 = held.is(com.rtshop.item.ModItems.UNDYING_EMBER.get()) && com.rtshop.story.Examine.clientUnknown(held)
                    && held.getHoverName().getString().equals(unk) && tips.contains(unk) && tips.contains(hint) && !tips.contains(guide);
            EXAMINE_INFO_378 = held.getHoverName().getString() + " :: " + tips;
            mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            waitTicks(8);
        });
        add(mc -> {
            shot(mc, "135a_examine_unknown");
            mc.setScreen(null);
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);   // 진짜 우클릭
            waitTicks(70);
        });
        add(mc -> {
            ItemStack held = mc.player.getMainHandItem();
            String real = net.minecraft.client.resources.language.I18n.get("item.rtshop.undying_ember");
            java.util.List<net.minecraft.network.chat.Component> tip = held.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            String tips = tip.stream().map(net.minecraft.network.chat.Component::getString).reduce("", (x, y) -> x + " | " + y);
            boolean known = !com.rtshop.story.Examine.clientUnknown(held) && held.getHoverName().getString().equals(real)
                    && tips.contains(net.minecraft.client.resources.language.I18n.get("item.rtshop.undying_ember.guide"));
            check("3.78 a story item first shows as an unidentified item (name and lore hidden, how to examine shown); holding it and right-clicking examines it, then its name and lore show",
                    EXAMINE_HID_378 && known, EXAMINE_INFO_378 + " → " + held.getHoverName().getString() + " :: " + tips);
            onServer(mc, sp -> {
                sp.getInventory().setItem(8, EXAMINE_KEEP_378);
                sp.getInventory().selected = EXAMINE_SLOT_378;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(EXAMINE_SLOT_378));
                sp.inventoryMenu.broadcastChanges();
            });
            waitTicks(5);
        });
        add(mc -> {
            // 3.74.0 (사용자 W-20): 대화 상자의 선택지 · 안내 글은 대사와 같은 이야기 언어로
            ClientConfig cfg374 = ClientConfig.get();
            String keep374 = cfg374.storyLang;
            cfg374.storyLang = "ko_kr";
            String ko374 = DialogueScreen.tl("rtshop.talk.bye"), koQ374 = DialogueScreen.tl("rtshop.talk.quests", 2);
            cfg374.storyLang = "en_us";
            String en374 = DialogueScreen.tl("rtshop.talk.bye");
            cfg374.storyLang = keep374;
            check("3.74 the dialogue box's choices and hints follow the story language (a Korean story shows Korean choices even in an English game)",
                    "작별 인사".equals(ko374) && "퀘스트 이야기 (2)".equals(koQ374) && "Goodbye".equals(en374), ko374 + " / " + koQ374 + " / " + en374);
            // W-9: 퀘스트 HUD 의 자리 — 바로 위 · 아래면 그 높이를, 멀면 (x, y, z) 를
            String dim374 = mc.player.level().dimension().location().toString();
            int px374 = mc.player.getBlockX(), py374 = mc.player.getBlockY(), pz374 = mc.player.getBlockZ();
            String below374 = QuestHud.whereText(dim374 + ";" + px374 + ";" + (py374 - 12) + ";" + pz374, "ko_kr");
            String above374 = QuestHud.whereText(dim374 + ";" + px374 + ";" + (py374 + 9) + ";" + pz374, "en_us");
            String far374 = QuestHud.whereText(dim374 + ";" + (px374 + 40) + ";" + (py374 + 3) + ";" + pz374, "ko_kr");
            String here374 = QuestHud.whereText(dim374 + ";" + px374 + ";" + (py374 + 1) + ";" + pz374, "ko_kr");
            check("3.74 the quest HUD place tells the height: right below / above when close, and (x, y, z) when far",
                    below374.contains("아래") && below374.contains(String.valueOf(py374 - 12)) && above374.contains("above") && above374.contains(String.valueOf(py374 + 9))
                            && far374.contains(", " + (py374 + 3) + ", ") && here374.equals(HudLang.tr("ko_kr", "rtshop.qhud.where_here")),
                    below374 + " | " + above374 + " | " + far374 + " | " + here374);
            // W-29: 크리에이티브의 RT Shop 탭
            net.minecraft.world.item.CreativeModeTab tab374 = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.get(new net.minecraft.resources.ResourceLocation("rtshop", "main"));
            int shown374 = -1;
            String tabErr374 = "";
            try {
                if (tab374 != null) {
                    tab374.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(mc.player.connection.enabledFeatures(), true, mc.level.registryAccess()));
                    shown374 = tab374.getDisplayItems().size();
                }
            } catch (Throwable t) {
                tabErr374 = t.toString();
            }
            check("3.74 creative mode has an RT Shop tab holding every RT Shop item", tab374 != null && shown374 == com.rtshop.item.ModTabs.countForTest() && shown374 > 20,
                    shown374 + " / " + com.rtshop.item.ModTabs.countForTest() + " " + tabErr374);
            onServer(mc, sp -> ShopServer.openShop(sp, "farmer", -1));
            waitTicks(25);
        });
        add(mc -> {
            // W-23: 상점의 아이템 툴팁은 상인 단추를 그린 다음 그 위에 / W-30: 「1장 이후」 같은 잠금 글은 칸에 맞게 줄인다
            ShopScreen ss374 = mc.screen instanceof ShopScreen x ? x : null;
            boolean[] late374 = null;
            String lateErr374 = "";
            if (ss374 != null) {
                try {
                    net.minecraft.client.gui.GuiGraphics g374 = new net.minecraft.client.gui.GuiGraphics(mc, mc.renderBuffers().bufferSource());
                    late374 = ss374.tooltipLaterForTest(g374);
                    g374.flush();
                } catch (Throwable t) {
                    lateErr374 = t.toString();
                }
            }
            check("3.74 shop item tooltips wait until the merchant's buttons are drawn and then go on top", late374 != null && late374[0] && late374[1],
                    ss374 == null ? String.valueOf(mc.screen) : late374 == null ? "no first cell " + lateErr374 : late374[0] + " " + late374[1]);
            check("3.74 lock labels such as '1장 이후' are shrunk to fit inside the cell", ss374 != null && ss374.lockLabelFitsForTest("1장 이후") && ss374.lockLabelFitsForTest("Chapter 1 and later"),
                    mc.screen);
            mc.setScreen(null);
            waitTicks(5);
        });
        // ---- 3.84 (11-29 요청 목록)
        add(mc -> {
            // M-28 · M-39: 바닐라 튜토리얼 안내(이동 · 나무 캐기 · 소셜 상호작용) 끔, Spiral Abyss 일지 키는 한 번 풀어 둔다
            boolean abyssBound = false;
            for (net.minecraft.client.KeyMapping km : mc.options.keyMappings) {
                if (QuietClient.ABYSS_KEY.equals(km.getName()) && !km.isUnbound()) abyssBound = true;
            }
            check("3.84 vanilla tutorial hints are off (tutorial step none, first-server social toast seen) and the Spiral Abyss journal key is not bound",
                    mc.options.tutorialStep == net.minecraft.client.tutorial.TutorialSteps.NONE && mc.options.joinedFirstServer && !abyssBound
                            && ("unbound".equals(QuietClient.keyForTest) || "already".equals(QuietClient.keyForTest) || "absent".equals(QuietClient.keyForTest)),
                    mc.options.tutorialStep + " " + mc.options.joinedFirstServer + " key " + QuietClient.keyForTest + " bound " + abyssBound);
            // 3.91.2 (V-3): Epic Fight 가 빈손을 '전투 선호'로 나누면 맨손으로 블록을 칠 수 없다 → 빈손은 채굴 선호로
            String bareJudge = EfBareHand.judgeAirForTest(), bareSizes = EfBareHand.sizesForTest();
            boolean bareBefore = EfBareHand.airIsCombat();
            String bareFix = EfBareHand.fix();
            boolean efIn = net.minecraftforge.fml.ModList.get().isLoaded("epicfight");
            check("3.91.2 bare hands can break blocks: Epic Fight's combat-preferred items never hold the empty hand (it is moved to the mining side; without Epic Fight nothing is touched)",
                    !EfBareHand.airIsCombat() && (efIn ? ("moved".equals(bareFix) || "clean".equals(bareFix) || "not-loaded".equals(bareFix)) : "no-ef".equals(bareFix)),
                    "ef " + efIn + " judge(air) " + bareJudge + " sizes " + bareSizes + " before " + bareBefore + " seenCombat " + EfBareHand.wasCombatForTest + " fix " + bareFix);
            // M-34 · M-37: 아이템 설명 — 바닐라 무기는 "직업 보정 없음", 지팡이는 지팡이 · 직업 규칙
            com.rtshop.job.JobConfig jc = com.rtshop.job.JobConfig.get();
            List<net.minecraft.network.chat.Component> sword = new ItemStack(Items.IRON_SWORD).getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.NORMAL);
            String vanillaLine = net.minecraft.network.chat.Component.translatable("rtshop.job.weapon_type_vanilla",
                    com.rtshop.story.StoryText.tl(HudLang.storyCode(), jc.typeName("sword"))).getString();
            boolean swordOk = sword.stream().anyMatch(c -> c.getString().equals(vanillaLine));
            String stickWas = jc.weaponOverrides.get("minecraft:stick");
            int lines = -1;
            List<net.minecraft.network.chat.Component> tip = new ArrayList<>();
            try {
                jc.weaponOverrides.put("minecraft:stick", "staff");
                jc.clearWeaponCache();
                lines = ClientEvents.spellLines(new ItemStack(Items.STICK), tip, 0);
            } finally {
                if (stickWas == null) jc.weaponOverrides.remove("minecraft:stick");
                else jc.weaponOverrides.put("minecraft:stick", stickWas);
                jc.clearWeaponCache();
            }
            String staffLine = net.minecraft.network.chat.Component.translatable("rtshop.spell.tip_staff",
                    com.rtshop.job.SpellItems.pct(com.rtshop.job.ClientJobCache.noStaffPower)).getString();
            check("3.84 a vanilla sword's tooltip says it gets no job modifiers, and a staff's tooltip tells the staff rule and what this job does to spells",
                    swordOk && lines == 2 && tip.get(0).getString().equals(staffLine) && ClientEvents.spellLines(new ItemStack(Items.DIRT), new ArrayList<>(), 0) == 0,
                    swordOk + " " + lines + " " + tip.stream().map(net.minecraft.network.chat.Component::getString).toList());
            // M-66: 직업 안내인의 화면에서 지금 직업의 단추가 [내려놓기]
            onServer(mc, sp -> {
                for (String id : com.rtshop.job.JobConfig.get().jobs.keySet()) com.rtshop.quest.QuestManager.setFlag(sp, "unlock_job_" + id, true);
                com.rtshop.job.Jobs.force(sp, "combat", "warrior");
                net.minecraft.world.entity.npc.Villager v = com.rtshop.job.Jobs.spawnNpc(sp.serverLevel(), sp.position().add(sp.getLookAngle().scale(2)), 0);
                RESIGN_NPC_384 = v == null ? -1 : v.getId();
                com.rtshop.job.Jobs.open(sp, RESIGN_NPC_384);
            });
            waitTicks(20);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            String label = "";
            if (js != null) {
                js.selectForTest("combat", "warrior");
                label = js.buttonLabelForTest();
            }
            check("3.84 at the job guide the current job's button reads [Resign]", js != null
                            && label.equals(net.minecraft.network.chat.Component.translatable("rtshop.job.btn_resign").getString()),
                    js == null ? String.valueOf(mc.screen) : label);
            shot(mc, "384_job_resign");
            if (js != null) js.resignForTest();
            waitTicks(20);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            check("3.84 pressing [Resign] lays the job down and the screen shows no combat job", js != null && js.currentForTest("combat").isEmpty()
                            && mc.player != null && Math.abs(mc.player.getMaxHealth() - 20.0F) < 1e-3,
                    js == null ? String.valueOf(mc.screen) : js.currentForTest("combat") + " hp " + (mc.player == null ? null : mc.player.getMaxHealth()));
            mc.setScreen(null);
            onServer(mc, sp -> {
                net.minecraft.world.entity.Entity v = RESIGN_NPC_384 < 0 ? null : sp.serverLevel().getEntity(RESIGN_NPC_384);
                if (v != null) v.discard();
                com.rtshop.job.Jobs.force(sp, "combat", "");
            });
            mc.setScreen(null);
            waitTicks(5);
        });
        // ---- 3.85 (11-29 요청: 퀘스트 쪽 · 엘리스의 마법 상점)
        add(mc -> {
            // M-5: 퀘스트 HUD 가 가리키는 자리를 지도 모드의 「퀘스트」 폴더에 (출석 알림 같은 것은 빼고, 바뀐 것만 보내고, 끝나면 뺀다)
            List<com.rtshop.net.QuestHudPacket.Entry> real = ClientQuestHud.entries;
            List<com.rtshop.net.QuestHudPacket.Entry> one = List.of(
                    new com.rtshop.net.QuestHudPacket.Entry("t385_q", "시험 퀘스트", false, "", List.of(), "minecraft:overworld;10;64;20"),
                    new com.rtshop.net.QuestHudPacket.Entry(com.rtshop.quest.QuestManager.ATTEND_ID, "출석", false, "", List.of(), "minecraft:overworld;1;64;1"));
            boolean was = ClientConfig.get().questMapMarks;
            int m1, s1, s2, g3, off;
            String folder;
            try {
                ClientConfig.get().questMapMarks = true;
                QuestMapMarks.reset();
                QuestMapMarks.update(one);
                m1 = QuestMapMarks.lastMarksForTest;
                s1 = QuestMapMarks.lastSentForTest;
                folder = QuestMapMarks.lastFolderForTest;
                QuestMapMarks.update(one);
                s2 = QuestMapMarks.lastSentForTest;
                QuestMapMarks.update(List.of());
                g3 = QuestMapMarks.lastGoneForTest;
                ClientConfig.get().questMapMarks = false;
                QuestMapMarks.update(one);
                off = QuestMapMarks.lastMarksForTest;
            } finally {
                ClientConfig.get().questMapMarks = was;
                QuestMapMarks.update(List.of());
                QuestMapMarks.reset();
                QuestMapMarks.update(real);
            }
            check("3.85 M-5 quest places go to the map's Quests folder: one mark per quest (not for the attendance notice), sent once, taken away when the quest is gone, none when turned off",
                    m1 == 1 && s1 == 1 && s2 == 0 && g3 == 1 && off == 0
                            && folder.equals(net.minecraft.network.chat.Component.translatable("rtshop.mapmark.quest_folder").getString())
                            && folder.equals(MapMarkClient.questFolder),
                    m1 + " " + s1 + " " + s2 + " " + g3 + " " + off + " " + folder);
            if (!net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
                waitTicks(2);
                return;
            }
            // M-46 · M-48: 엘리스의 마법 상점 — 마법사가 아니면 마법서 · 주문서 칸이 잠겨 보인다
            onServer(mc, sp -> {
                com.rtshop.job.Jobs.force(sp, "combat", "");
                com.rtshop.shop.ShopServer.openShop(sp, com.rtshop.shop.MagicShop.ID, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
                waitTicks(1);
                return;
            }
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("3.85 M-46 the magic shop opens, and for a non-mage its spell books and scrolls are shown locked (inks are not)",
                    s != null && s.jobLockedRowsForTest() > 0 && s.rowsForTest() > s.jobLockedRowsForTest(),
                    s == null ? String.valueOf(mc.screen) : s.jobLockedRowsForTest() + " locked of " + s.rowsForTest());
            shot(mc, "385_magic_shop_locked");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.job.Jobs.force(sp, "combat", "mage");
                com.rtshop.shop.ShopServer.openShop(sp, com.rtshop.shop.MagicShop.ID, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
                waitTicks(1);
                return;
            }
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            check("3.85 M-46 for a mage nothing in the magic shop is locked", s != null && s.jobLockedRowsForTest() == 0 && s.rowsForTest() > 10,
                    s == null ? String.valueOf(mc.screen) : s.jobLockedRowsForTest() + " locked of " + s.rowsForTest());
            shot(mc, "385_magic_shop_mage");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.job.Jobs.force(sp, "combat", ""));
            waitTicks(5);
        });
        // ---- 3.86 (11-29 요청: 상점 · 레이드 안내 그림)
        add(mc -> {
            // M-31: 가이드북의 레이드 그림 — 보스가 그려지지 않은 예시 (소환 제단 그림 · 이름 대신 「주간 레이드 보스」 · 처치 조건 없음)
            onServer(mc, sp -> {
                com.rtshop.raid.RaidConfig c = com.rtshop.raid.RaidConfig.get();
                RAID_SAVE_386 = new String[]{c.art, c.requireKill, c.texts.get("uiTitle")};
                c.art = com.rtshop.raid.RaidConfig.ART_ALTAR;
                c.requireKill = "";
                c.texts.put("uiTitle", "주간 레이드 보스");
                com.rtshop.raid.Raid.open(sp, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            if (mc.screen instanceof RaidScreen rs) rs.phaseForTest(3, false);
            waitTicks(10);
        });
        add(mc -> {
            RaidScreen rs = mc.screen instanceof RaidScreen x ? x : null;
            check("3.86 M-31 the raid entry screen can show the boss-free altar picture (for the guidebook example) and the picture is in the mod",
                    rs != null && rs.artForTest().endsWith("raid_altar.png") && mc.getResourceManager().getResource(
                            new net.minecraft.resources.ResourceLocation("rtshop", "textures/gui/raid_altar.png")).isPresent(),
                    rs == null ? String.valueOf(mc.screen) : rs.artForTest());
            shot(mc, "100g_raid_entry_guide");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.raid.RaidConfig c = com.rtshop.raid.RaidConfig.get();
                if (RAID_SAVE_386 != null) {
                    c.art = RAID_SAVE_386[0];
                    c.requireKill = RAID_SAVE_386[1];
                    if (RAID_SAVE_386[2] == null) c.texts.remove("uiTitle");
                    else c.texts.put("uiTitle", RAID_SAVE_386[2]);
                }
                // M-53: 장비 상점 — 이야기를 더 해야 열리는 장비는 그림자와 ? 로
                ShopServer.openShop(sp, "blacksmith", -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            boolean creative = mc.player != null && mc.player.isCreative();
            int locked = s == null ? -1 : s.storyLockedEntriesForTest();
            check("3.86 M-53 items that open later in the story show as a dark shape with a ? (not their name or picture)",
                    s != null && (creative || s.mysteryRowsForTest() == locked), s == null ? String.valueOf(mc.screen)
                            : creative + " " + s.mysteryRowsForTest() + " of " + s.rowsForTest() + " rows, " + locked + " locked");
            // 스크린샷에 ? 칸이 보이도록 첫 ? 줄까지 내린다 (없으면 그대로)
            if (s != null) s.scrollToMysteryForTest();
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "386_shop_mystery");
            mc.setScreen(null);
            waitTicks(5);
        });
        // ---------------------------------------------------------------- 3.87: 요리사의 물약 · 요리사가 만든 음식 · 해 보는 직업 퀘스트
        add(mc -> {
            ItemStack bread = new ItemStack(net.minecraft.world.item.Items.BREAD);
            String me = mc.player == null ? "?" : mc.player.getGameProfile().getName();
            com.rtshop.job.CookMade.mark(bread, me);
            List<ItemStack> items = new ArrayList<>();
            for (var ro : com.rtshop.job.CookPotions.all()) items.add(new ItemStack(ro.get()));
            items.add(bread);
            List<net.minecraft.network.chat.Component> tips = bread.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            String made = net.minecraft.client.resources.language.I18n.get("rtshop.chef.made_by", me);
            boolean has = tips.stream().anyMatch(c -> c.getString().equals(made));
            ItemStack tonic = items.get(0);
            List<net.minecraft.network.chat.Component> ttips = tonic.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL);
            boolean tonicTip = ttips.stream().anyMatch(c -> c.getString().equals(net.minecraft.client.resources.language.I18n.get("item.rtshop.cook_potion.health.now")));
            check("3.87 M-24 cook-made food says who made it and its bonus in the description; the tonics say what they do",
                    has && tonicTip, tips.stream().map(net.minecraft.network.chat.Component::getString).toList() + " / " + ttips.size());
            mc.setScreen(new ItemTipScreen(items, bread));
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "387_cook_items");
            mc.setScreen(null);
            onServer(mc, sp -> {
                // 요리사가 회복 물약을 판 것으로 — 식당 메뉴의 「물약」
                com.rtshop.shop.Restaurant.unlock(sp.server, new ItemStack(com.rtshop.job.CookPotions.HEALTH.get()), "테스트", null);
                com.rtshop.shop.ShopServer.openShop(sp, com.rtshop.shop.Restaurant.ID, -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            boolean sel = s != null && s.selectCategoryForTest("potion");
            check("3.87 M-23 · M-65 the restaurant has a Tonics section, and a tonic a cook sold is on its menu", sel && s.rowsForTest() >= 1,
                    s == null ? String.valueOf(mc.screen) : sel + " rows " + s.rowsForTest());
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "387_restaurant_tonics");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.shop.Restaurant.lock(sp.server, new ItemStack(com.rtshop.job.CookPotions.HEALTH.get()));
                // 요리사 선행 퀘스트 5단계 (식당 주인에게 팔기) 를 받은 수첩
                for (int i = 1; i <= 4; i++) com.rtshop.quest.QuestManager.forceComplete(sp, "job_cook_" + i);
                COOK5_387 = com.rtshop.quest.QuestManager.accept(sp, "job_cook_5", null);
                com.rtshop.quest.QuestManager.openJournal(sp);
            });
            waitTicks(20);
        });
        add(mc -> {
            QuestScreen q = mc.screen instanceof QuestScreen x ? x : null;
            boolean sel = q != null && q.selectForTest("job_cook_5");
            List<String> lines = q == null ? List.of() : q.goalLinesForTest();
            check("3.87 M-44 · M-27 the journal shows the cook quest's goal as selling dishes to the restaurant owner",
                    ClientSelfTest2.COOK5_387 && sel && lines.size() == 1 && lines.get(0).contains("(") && lines.get(0).contains(")"), ClientSelfTest2.COOK5_387 + " " + sel + " " + lines);
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "387_quest_goals");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.quest.QuestManager.abandon(sp, "job_cook_5"));
            waitTicks(5);
        });
        add(mc -> {
            // 3.87 N-5 (사용자 11-29 09:51): RPG 시리즈 주문 물건의 설명에 "룬 대신 Iron's Spells 마나" 줄 (그 모드가 있을 때만)
            ItemStack found = ItemStack.EMPTY;
            for (var e : net.minecraftforge.registries.ForgeRegistries.ITEMS.getEntries()) {
                if (!ClientEvents.RPG_SPELL_MODS.contains(e.getKey().location().getNamespace())) continue;
                ItemStack st = new ItemStack(e.getValue());
                if (com.rtshop.job.SpellItems.kind(st) != null) {
                    found = st;
                    break;
                }
            }
            if (!found.isEmpty() && net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
                List<net.minecraft.network.chat.Component> tips = new ArrayList<>();
                ClientEvents.spellLines(found, tips, 0);
                String want = net.minecraft.client.resources.language.I18n.get("rtshop.spell.tip_rpg_mana");
                check("3.87 N-5 an RPG Series spell item says it needs no runes and uses Iron's Spells mana",
                        tips.stream().anyMatch(c -> c.getString().equals(want)),
                        found + " " + tips.stream().map(net.minecraft.network.chat.Component::getString).toList());
            }
            waitTicks(1);
        });
        // ---------------------------------------------------------------- 3.88: 배경 음악 (낮 Welcome to Oakhaven · 밤 Whispers of the Elderwood)
        add(mc -> {
            // 0 그대로 · 1 막음 · 2 그동안 쉼
            String c388 = "" + BgmClient.classifyForTest("minecraft:music.game", "MUSIC", true)          // 게임 본래의 배경 음악: 우리 곡이 흐를 때는 막는다
                    + BgmClient.classifyForTest("minecraft:music.game", "MUSIC", false)                  // 배경 음악을 껐으면 그대로
                    + BgmClient.classifyForTest("cataclysm:ignis_music", "MUSIC", true)                  // 다른 모드의 음악: 그동안 쉰다
                    + BgmClient.classifyForTest("rtshop:music.raid", "MUSIC", true)                      // 우리 보스 음악은 BossMusicClient 로 안다
                    + BgmClient.classifyForTest("minecraft:music_disc.cat", "RECORDS", true)             // 주크박스: 그동안 쉰다
                    + BgmClient.classifyForTest("minecraft:block.note_block.harp", "RECORDS", true)      // 소리 블록 하나로는 쉬지 않는다
                    + BgmClient.classifyForTest("minecraft:entity.zombie.ambient", "HOSTILE", true);     // 음악이 아닌 소리
            boolean nights = !BgmClient.isNight(1000) && BgmClient.isNight(13000) && BgmClient.isNight(22999) && !BgmClient.isNight(23000)
                    && BgmClient.isNight(24000 + 14000) && !BgmClient.isNight(-1000);
            boolean sounds = mc.getSoundManager().getSoundEvent(BgmClient.DAY) != null && mc.getSoundManager().getSoundEvent(BgmClient.NIGHT) != null
                    && BossMusicClient.has("dragon_1") && BossMusicClient.has("dragon_2") && BossMusicClient.has("dragon_3");   // 3.88 N-20: 용 싸움 세 곡
            ClientConfig cc = ClientConfig.get();
            long t = mc.level == null ? 0 : mc.level.getDayTime();
            net.minecraft.resources.ResourceLocation want = BgmClient.wantedForTest();
            boolean over = mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD;
            boolean live = !over || want != null && want.equals(BgmClient.isNight(t) ? BgmClient.NIGHT : BgmClient.DAY);
            check("3.88 N-18 background music: 'Welcome to Oakhaven' by day and 'Whispers of the Elderwood' by night in the overworld, quiet by default (30% of Music), "
                            + "the game's own music gives way to it, other music and nearby jukeboxes make it rest (and N-20: the three dragon fight tracks are in)",
                    c388.equals("1020200") && nights && sounds && cc.bgmEnabled && Math.abs(cc.bgmVolume - BgmClient.DEFAULT_VOLUME) < 1e-6 && live,
                    c388 + " nights=" + nights + " sounds=" + sounds + " cfg=" + cc.bgmEnabled + "/" + cc.bgmVolume + " time=" + t + " over=" + over + " state=" + BgmClient.stateForTest());
            openSoundOptions388(mc);
            waitTicks(6);
        });
        add(mc -> {
            BgmClient.Slider sl = slider388(mc);
            ClientSelfTest2.BGM_FOUND_388 = sl != null && BgmClient.isSoundOptions(mc.screen) && BgmClient.sliderAddedForTest > 0;
            ClientSelfTest2.BGM_MSG_388 = sl == null ? "" : sl.getMessage().getString();
            shot(mc, "388_bgm_slider");
            if (sl != null) sl.onClick(sl.getX() + 2, sl.getY() + 5);   // 맨 왼쪽 → 꺼짐
            ClientSelfTest2.BGM_OFF_388 = !ClientConfig.get().bgmEnabled && BgmClient.volumeOf(ClientConfig.get()) == 0F && sl != null
                    && sl.getMessage().getString().equals(net.minecraft.client.resources.language.I18n.get("rtshop.bgm.slider.off"));
            waitTicks(3);
        });
        add(mc -> {
            boolean vanillaBack = BgmClient.wantedForTest() == null;   // 끄면 게임 본래의 음악이 돌아온다
            BgmClient.Slider sl = slider388(mc);
            if (sl != null) sl.onClick(sl.getX() + 4 + 0.3 * (sl.getWidth() - 8), sl.getY() + 5);   // 다시 30%
            double v = ClientConfig.get().bgmVolume;
            check("3.88 N-18 the Music & Sounds settings have a 'Background Music (RT)' slider (30% by default); all the way left turns it off and lets the game's own music back, and it turns on again",
                    ClientSelfTest2.BGM_FOUND_388 && ClientSelfTest2.BGM_MSG_388.contains("30") && ClientSelfTest2.BGM_OFF_388 && vanillaBack && ClientConfig.get().bgmEnabled && Math.abs(v - 0.3) < 0.02,
                    ClientSelfTest2.BGM_FOUND_388 + " '" + ClientSelfTest2.BGM_MSG_388 + "' off=" + ClientSelfTest2.BGM_OFF_388 + " back=" + vanillaBack + " v=" + v + " screen=" + (mc.screen == null ? "-" : mc.screen.getClass().getName()));
            mc.setScreen(null);
            waitTicks(3);
        });
        // ---------------------------------------------------------------- 3.89 (N-23 · N-24): 장비 상인에게 납품해야 열리는 품목
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.shop.ShopUnlocks.data(sp.server).forget(sp.getUUID());
                ShopServer.openShop(sp, "blacksmith", -1);
            });
            waitTicks(20);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            boolean sel = s != null && s.selectCategoryForTest("mineral");
            ClientSelfTest2.LOCKED_389 = s == null ? -1 : s.deliveryLockedRowsForTest();
            check("3.89 N-23 in the Equipment Merchant's minerals tab, ores and ingots are shown locked until a full stack of each is delivered (sold) to the merchant",
                    sel && ClientSelfTest2.LOCKED_389 > 3 && s.rowsForTest() >= ClientSelfTest2.LOCKED_389,
                    s == null ? String.valueOf(mc.screen) : ClientSelfTest2.LOCKED_389 + " locked of " + s.rowsForTest());
            shot(mc, "389_blacksmith_minerals_locked");
            // 서버에서 철 주괴 한 세트를 납품한 것으로 → 창이 닫히지 않고 그 줄만 열린다
            onServer(mc, sp -> {
                com.rtshop.shop.ShopData d = ShopServer.loaded().shops.get("blacksmith");
                if (d == null) return;
                for (com.rtshop.shop.ShopData.Entry e : d.entries) {
                    if (e.buyable && e.stack.is(Items.IRON_INGOT)) {
                        com.rtshop.shop.ShopUnlocks.onSold(sp, d, e, 64);
                        break;
                    }
                }
                com.rtshop.shop.ShopUnlocks.sendLocks(sp, d);
            });
            waitTicks(10);
        });
        add(mc -> {
            ShopScreen s = mc.screen instanceof ShopScreen x ? x : null;
            int now = s == null ? -1 : s.deliveryLockedRowsForTest();
            check("3.89 N-23 after delivering a stack of iron ingots the window updates at once and iron ingots can be bought (one row fewer locked)",
                    s != null && now == ClientSelfTest2.LOCKED_389 - 1, ClientSelfTest2.LOCKED_389 + " -> " + now);
            boolean gear = s != null && s.selectCategoryForTest("weapon");
            int lockedGear = s == null ? -1 : s.deliveryLockedRowsForTest();
            check("3.89 N-24 vanilla weapons are shown locked until one you crafted yourself is delivered",
                    gear && lockedGear > 0, lockedGear + " locked of " + (s == null ? -1 : s.rowsForTest()));
            shot(mc, "389_blacksmith_weapons_locked");
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.shop.ShopUnlocks.data(sp.server).forget(sp.getUUID()));
            waitTicks(3);
        });
        // 3.91.2 (V-3) 재현: 서바이벌 · 빈손으로 눈앞의 돌을 좌클릭(진짜 공격 키) — 캐기가 시작되는가. 곡괭이를 든 경우와 견준다.
        add(mc -> {
            bareLog.setLength(0);
            bareCancel[0] = bareCancel[1] = bareSeen[0] = bareSeen[1] = bareStart[0] = bareStart[1] = bareSwing[0] = bareSwing[1] = false;
            onServer(mc, sp -> {
                bareGm = sp.gameMode.getGameModeForPlayer();
                bareHeld = sp.getMainHandItem().copy();
                bareFrom = new double[]{sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), sp.getXRot()};
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                sp.getInventory().items.set(sp.getInventory().selected, net.minecraft.world.item.ItemStack.EMPTY);
                sp.inventoryMenu.broadcastChanges();
                net.minecraft.core.Direction d = sp.getDirection();
                net.minecraft.server.level.ServerLevel lv = sp.serverLevel();
                net.minecraft.core.BlockPos feet = sp.blockPosition();
                // 4.1.1: 모드팩 화면 시험에서 두 번 잇달아 「hit MISS」 — 누르기 전에 플레이어가 벽을 보고 있지 않았다 (땅 · 둘레 · 떨어짐 · 다른 모드에 흔들림).
                // 하늘 높이(발 위 24칸)에 바닥 · 벽만 있는 작은 자리를 만들어 그곳에서 시험한다 (끝나면 블록 · 자리를 그대로 돌려놓음).
                net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(feet.getX(), Math.min(feet.getY() + 24, lv.getMaxBuildHeight() - 8), feet.getZ());
                net.minecraft.world.level.block.state.BlockState stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                        air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                bareWall.clear();
                for (int f = -1; f <= 2; f++) {
                    for (int side = -1; side <= 1; side++) {
                        net.minecraft.core.BlockPos col = at.relative(d, f).relative(d.getClockWise(), side);
                        bareSet(lv, col.below(), stone);                                     // 바닥
                        for (int up = 0; up <= 2; up++) bareSet(lv, col.above(up), f == 2 ? stone : air);   // 두 칸 앞의 벽 · 그 사이는 비움
                    }
                }
                bareYaw = d.toYRot();
                bareTarget = at.relative(d, 2).above(1);
                sp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                sp.fallDistance = 0F;
                sp.teleportTo(lv, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, d.toYRot(), 0F);
            });
            mc.setScreen(null);
            waitTicks(80);
        });
        add(mc -> {
            bareListener = e -> {
                if (!e.isAttack()) return;
                int k = barePhase;
                bareSeen[k] = true;
                bareCancel[k] = e.isCanceled();
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, true,
                    net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered.class, bareListener);
            // 캐기가 시작되면 화면 쪽에서 LeftClickBlock 이 난다 (키를 누르고 있지 않으면 같은 틱에 멈추므로 isDestroying 으로는 볼 수 없다)
            bareLeftListener = e -> {
                if (e.getLevel().isClientSide()) bareStart[barePhase] = true;
            };
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.LOWEST, true,
                    net.minecraftforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.class, bareLeftListener);
            barePhase = 0;
            bareLog.append(bareAim(mc)).append(" hand ").append(mc.player.getMainHandItem().isEmpty() ? "empty" : mc.player.getMainHandItem().getItem())
                    .append(" gm ").append(mc.gameMode.getPlayerMode()).append(" guard ").append(ClientEvents.attackGuard());
            net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            waitTicks(2);
        });
        add(mc -> {
            bareSwing[0] = mc.player.swinging || mc.player.swingTime > 0;
            waitTicks(8);
        });
        add(mc -> {
            bareLog.append(" | bare: event ").append(bareSeen[0] ? (bareCancel[0] ? "CANCELED" : "ok") : "none").append(" started ").append(bareStart[0]).append(" swing ").append(bareSwing[0]);
            mc.gameMode.stopDestroyBlock();
            onServer(mc, sp -> {
                sp.getInventory().items.set(sp.getInventory().selected, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE));
                sp.inventoryMenu.broadcastChanges();
            });
            waitTicks(40);
        });
        add(mc -> {
            barePhase = 1;
            bareLog.append(" | hand ").append(mc.player.getMainHandItem().getItem()).append(" ").append(bareAim(mc));
            net.minecraft.client.KeyMapping.click(mc.options.keyAttack.getKey());
            waitTicks(2);
        });
        add(mc -> {
            bareSwing[1] = mc.player.swinging || mc.player.swingTime > 0;
            waitTicks(8);
        });
        add(mc -> {
            bareLog.append(" | pickaxe: event ").append(bareSeen[1] ? (bareCancel[1] ? "CANCELED" : "ok") : "none").append(" started ").append(bareStart[1]).append(" swing ").append(bareSwing[1]);
            mc.gameMode.stopDestroyBlock();
            try {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(bareListener);
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(bareLeftListener);
            } catch (Throwable ignored) {
            }
            onServer(mc, sp -> {
                bareWall.forEach((b, st) -> sp.serverLevel().setBlockAndUpdate(b, st));
                sp.getInventory().items.set(sp.getInventory().selected, bareHeld == null ? net.minecraft.world.item.ItemStack.EMPTY : bareHeld);
                sp.inventoryMenu.broadcastChanges();
                if (bareGm != null) sp.setGameMode(bareGm);
                if (bareFrom != null) sp.teleportTo(sp.serverLevel(), bareFrom[0], bareFrom[1], bareFrom[2], (float) bareFrom[3], (float) bareFrom[4]);
            });
            check("3.91.2 V-3 in survival a left click with an empty hand on a stone block starts breaking it, just as with a pickaxe (no mod swallows the bare-hand click)",
                    bareSeen[0] && !bareCancel[0] && bareStart[0], bareLog.toString());
            waitTicks(10);
        });
        // 3.94.12 (CR-1): 게임 화면 멈춤 기록기 — 화면 스레드를 3.2초 붙잡으면(기준을 1.5초로 낮춤) 기록이 남고, 풀리면 한 줄 더
        add(mc -> {
            ClientSelfTest2.FREEZE_BEFORE_39412 = com.rtshop.stats.FreezeWatch.REPORTS_FOR_TEST.size();
            com.rtshop.stats.FreezeWatch.lastResolvedForTest = "";
            com.rtshop.stats.FreezeWatch.setThresholdForTest(1500);
            com.rtshop.stats.FreezeWatch.stallForTest(3200);
            waitTicks(20);
        });
        add(mc -> {
            java.util.List<String> got = com.rtshop.stats.FreezeWatch.REPORTS_FOR_TEST;
            String rep = got.size() > ClientSelfTest2.FREEZE_BEFORE_39412 ? got.get(got.size() - 1) : "";
            String res = com.rtshop.stats.FreezeWatch.lastResolvedForTest;
            com.rtshop.stats.FreezeWatch.setThresholdForTest(com.rtshop.stats.FreezeWatch.DEFAULT_MS);
            String file = "";
            try {
                file = java.nio.file.Files.readString(com.rtshop.stats.FreezeWatch.fileForTest(), java.nio.charset.StandardCharsets.UTF_8);
            } catch (Throwable ignored) {
            }
            boolean stackOk = rep.contains("FreezeWatch.stallForTest"), memOk = rep.contains("자바 메모리") && rep.contains("PC: RAM 남음"),
                    stateOk = rep.contains("멈추기 전 게임") && rep.contains("화면 스레드"), resOk = res.contains("풀림"),
                    fileOk = file.contains("멈춤 기록기 켜짐") && !rep.isEmpty() && file.contains(rep.substring(0, Math.min(60, rep.length()))) && file.contains(res.trim());
            String pcLine = "";
            for (String l : rep.split("\n")) if (l.contains("PC: RAM")) pcLine = l.trim();
            check("3.94.12 CR-1 when the game screen stops for longer than the limit, logs/rtshop-freeze.log gets where the render thread stopped (its stack), "
                            + "memory, the PC's free RAM, the game state and the graphics card, and one more line when it moves again",
                    stackOk && memOk && stateOk && resOk && fileOk,
                    "stack " + stackOk + " memory " + memOk + " state " + stateOk + " resolved " + resOk + " file " + fileOk + " · " + pcLine + " · " + res.trim());
            waitTicks(5);
        });
        // 3.94.14 (CR-1, 사용자 12-04 23:21 기록): 상점 저장 · /rtshop reload 가 조합법을 두 번 다시 보내 모든 게임이 JEI 를 두 번 다시 켰다 (11~15초 멈춤).
        // 이제 조합법이 그대로면 보내지 않고, 바뀌었으면 한 번 보낸다 — 게임 쪽에서 받은 횟수(RecipesUpdatedEvent)로 본다.
        add(mc -> {
            ClientSelfTest2.RECIPE_UPD_39414 = FreezeWatchClient.recipeUpdates;
            ClientSelfTest2.SYNC_39414 = syncCounts39414();
            onServer(mc, sp -> ShopServer.reload(sp.server));
            waitTicks(40);
        });
        add(mc -> {
            int upd = FreezeWatchClient.recipeUpdates - ClientSelfTest2.RECIPE_UPD_39414;
            int[] d = syncDelta39414();
            check("3.94.14 CR-1 reloading the shops (shop editor save · /rtshop reload) with no recipe change sends no recipes to the game "
                            + "(before: twice, and every game restarted JEI twice — 11–15 s frozen)",
                    upd == 0 && d[0] == 1 && d[1] == 0 && d[2] == 0,
                    "game got recipes " + upd + " times · skipped " + d[0] + " changed " + d[1] + " sent " + d[2] + " · " + com.rtshop.rules.RecipeRules.lastSyncReason);
            ClientSelfTest2.TARGET_39414 = null;
            for (String id : new String[]{"minecraft:tnt", "minecraft:crafting_table", "minecraft:stick", "minecraft:torch"}) {
                if (mc.level != null && mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(id)).isPresent()) {
                    ClientSelfTest2.TARGET_39414 = id;
                    break;
                }
            }
            ClientSelfTest2.RECIPE_UPD_39414 = FreezeWatchClient.recipeUpdates;
            ClientSelfTest2.SYNC_39414 = syncCounts39414();
            String target = ClientSelfTest2.TARGET_39414;
            onServer(mc, sp -> {
                if (target == null) return;
                try {
                    ClientSelfTest2.RULES_39414 = com.rtshop.rules.RecipeRules.Rules.fromJson(com.rtshop.rules.RecipeRules.get().toJson());
                    com.rtshop.rules.RecipeRules.Rules off = com.rtshop.rules.RecipeRules.Rules.fromJson(com.rtshop.rules.RecipeRules.get().toJson());
                    off.disabled.add(target);
                    com.rtshop.rules.RecipeRules.save(off);
                    ShopServer.reload(sp.server);
                } catch (Exception e) {
                    com.rtshop.RtShop.LOGGER.warn("[rtshop-clienttest] 3.94.14 could not block {}", target, e);
                }
            });
            waitTicks(40);
        });
        add(mc -> {
            int upd = FreezeWatchClient.recipeUpdates - ClientSelfTest2.RECIPE_UPD_39414;
            int[] d = syncDelta39414();
            String target = ClientSelfTest2.TARGET_39414;
            boolean gone = target != null && mc.level != null && mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(target)).isEmpty();
            check("3.94.14 CR-1 when a recipe did change (" + target + " blocked), the shops' reload sends the recipes once — one JEI restart — and the game gets the change",
                    upd == 1 && d[1] == 1 && d[2] == 1 && gone,
                    "game got recipes " + upd + " times · changed " + d[1] + " sent " + d[2] + " · gone " + gone + " · " + com.rtshop.rules.RecipeRules.lastSyncReason);
            ClientSelfTest2.RECIPE_UPD_39414 = FreezeWatchClient.recipeUpdates;
            onServer(mc, sp -> {
                try {
                    if (ClientSelfTest2.RULES_39414 != null) com.rtshop.rules.RecipeRules.save(ClientSelfTest2.RULES_39414);
                    ShopServer.reload(sp.server);
                } catch (Exception e) {
                    com.rtshop.RtShop.LOGGER.warn("[rtshop-clienttest] 3.94.14 could not restore the recipe rules", e);
                }
            });
            waitTicks(40);
        });
        add(mc -> {
            int upd = FreezeWatchClient.recipeUpdates - ClientSelfTest2.RECIPE_UPD_39414;
            String target = ClientSelfTest2.TARGET_39414;
            boolean back = target != null && mc.level != null && mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(target)).isPresent();
            check("3.94.14 CR-1 putting the recipe rules back sends once more and " + target + " can be made again", upd == 1 && back, "game got recipes " + upd + " times · back " + back);
            String st = FreezeWatchClient.describe(mc);
            check("3.94.14 CR-1 the freeze log's game line tells how many times the server sent the recipes and when (to tie a freeze to a resend)",
                    st.contains("조합법 받음 ") && st.contains("번 (마지막 "), st);
            waitTicks(5);
        });
    }

    private static volatile int RECIPE_UPD_39414;
    private static volatile int[] SYNC_39414 = new int[3];
    private static volatile String TARGET_39414;
    private static volatile com.rtshop.rules.RecipeRules.Rules RULES_39414;

    private static int[] syncCounts39414() {
        return new int[]{com.rtshop.rules.RecipeRules.syncSkipped, com.rtshop.rules.RecipeRules.syncChanged, com.rtshop.rules.RecipeRules.syncSent};
    }

    private static int[] syncDelta39414() {
        int[] now = syncCounts39414();
        return new int[]{now[0] - SYNC_39414[0], now[1] - SYNC_39414[1], now[2] - SYNC_39414[2]};
    }

    private static volatile int FREEZE_BEFORE_39412;

    private static volatile int LOCKED_389 = -9;

    private static boolean BGM_FOUND_388, BGM_OFF_388;
    private static String BGM_MSG_388 = "";

    /** 3.88 시험용: 게임의 '음악 및 소리' 설정 화면을 연다 (판마다 자리가 달라 이름으로 찾는다). */
    static void openSoundOptions388(Minecraft mc) {
        for (String n : new String[]{"net.minecraft.client.gui.screens.SoundOptionsScreen", "net.minecraft.client.gui.screens.options.SoundOptionsScreen"}) {
            try {
                Class<?> c = Class.forName(n);
                mc.setScreen((net.minecraft.client.gui.screens.Screen) c.getConstructor(net.minecraft.client.gui.screens.Screen.class, net.minecraft.client.Options.class)
                        .newInstance(null, mc.options));
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    static BgmClient.Slider slider388(Minecraft mc) {
        if (mc.screen == null) return null;
        for (net.minecraft.client.gui.components.events.GuiEventListener l : mc.screen.children()) {
            if (l instanceof BgmClient.Slider s) return s;
        }
        return null;
    }

    private static boolean COOK5_387;

    /** 3.87 시험용: 물건을 한 줄로 늘어놓고, 하나의 설명 창을 화면 가운데에 띄운다. */
    static final class ItemTipScreen extends net.minecraft.client.gui.screens.Screen {
        private final List<ItemStack> items;
        private final ItemStack tip;

        ItemTipScreen(List<ItemStack> items, ItemStack tip) {
            super(net.minecraft.network.chat.Component.literal("items"));
            this.items = items;
            this.tip = tip;
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            int x0 = width / 2 - items.size() * 12;
            for (int i = 0; i < items.size(); i++) {
                g.pose().pushPose();
                g.pose().translate(x0 + i * 24, 24, 0);
                g.pose().scale(1.25F, 1.25F, 1F);
                g.renderItem(items.get(i), 0, 0);
                g.pose().popPose();
            }
            g.renderTooltip(font, tip, width / 2 - 70, height / 2 - 10);
        }
    }


    /** 3.90 점검용 본보기 파티: 나 + 넷 (파티장 · 멀리 있는 사람 · 체력이 낮은 사람 · 쓰러진 사람 · 접속 안 한 사람). screen = 파티 화면의 자료도 함께. */
    static String partySample391(Minecraft mc, boolean screen) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        com.google.gson.JsonArray arr = new com.google.gson.JsonArray();
        String dim = mc.level.dimension().location().toString();
        Object[][] rows = {{"Aria_K", 14F, 20F, true, false, 12.0, "마법사 · 요리사"}, {mc.player.getGameProfile().getName(), mc.player.getHealth(), mc.player.getMaxHealth(), true, false, 0.0, "검사 · 농부"},
                {"도토리묵", 26F, 28F, true, false, 48.0, "탱커 · 광부"}, {"Rowan", 4F, 20F, true, false, 7.0, "궁수 · 어부"}, {"민트초코", 0F, 20F, true, true, 23.0, "검사 · 농부"}, {"Haneul", 20F, 20F, false, false, 0.0, "전사"}};
        int i = 0;
        for (Object[] r : rows) {
            if (i == 5 && !screen) {
                // HUD 는 다섯 명 (나 포함) + 접속 안 한 한 명까지 보여 주면 줄이 넷을 넘으므로, HUD 그림에는 쓰러진 사람까지만
            }
            com.google.gson.JsonObject m = new com.google.gson.JsonObject();
            boolean me = i == 1;
            m.addProperty("name", (String) r[0]);
            m.addProperty("id", me ? mc.player.getUUID().toString() : new java.util.UUID(391L, i).toString());
            m.addProperty("leader", i == 0);
            m.addProperty("online", (Boolean) r[3]);
            m.addProperty("hp", (Float) r[1]);
            m.addProperty("max", (Float) r[2]);
            m.addProperty("dim", (Boolean) r[3] ? dim : "");
            m.addProperty("color", i);
            m.addProperty("down", (Boolean) r[4]);
            m.addProperty("jobs", (String) r[6]);
            if ((Boolean) r[3]) {
                double d = (Double) r[5], ang = i * 1.3;
                m.addProperty("x", mc.player.getX() + Math.cos(ang) * d);
                m.addProperty("y", mc.player.getY());
                m.addProperty("z", mc.player.getZ() + Math.sin(ang) * d);
            }
            if (i < 5) arr.add(m);
            i++;
        }
        o.add("members", arr);
        o.addProperty("max", 12);
        o.addProperty("outlines", true);
        o.addProperty("pings", true);
        if (screen) {
            o.addProperty("screen", true);
            o.addProperty("mine", true);
            o.addProperty("leading", false);
            com.google.gson.JsonArray on = new com.google.gson.JsonArray();
            Object[][] people = {{"Sora_", 4, false, false}, {"김철수", 9, false, false}, {"Kai", 30, false, true}};
            int k = 0;
            for (Object[] q : people) {
                com.google.gson.JsonObject j = new com.google.gson.JsonObject();
                j.addProperty("name", (String) q[0]);
                j.addProperty("id", new java.util.UUID(392L, k++).toString());
                j.addProperty("dist", (Integer) q[1]);
                j.addProperty("dim", dim);
                j.addProperty("busy", (Boolean) q[2]);
                j.addProperty("invited", (Boolean) q[3]);
                if ((Boolean) q[3]) j.addProperty("left", 42);
                on.add(j);
            }
            o.add("online", on);
            com.google.gson.JsonObject inv = new com.google.gson.JsonObject();
            inv.addProperty("from", "Dev");
            inv.addProperty("size", 3);
            inv.addProperty("left", 50);
            o.add("invite", inv);
        }
        return o.toString();
    }

    /** Epic Fight 가 이 아이템에 쓰는 렌더러 (Avalon mesh_item 이면 메쉬가 실제로 읽혔는지도). */
    static String efRendererInfo(net.minecraft.world.item.ItemStack st) {
        if (st == null || st.isEmpty()) return "(empty)";
        try {
            Class<?> ce = Class.forName("yesman.epicfight.client.ClientEngine");
            Object engine = ce.getMethod("getInstance").invoke(null);
            Object re = ce.getField("renderEngine").get(engine);
            Object r = re.getClass().getMethod("getItemRenderer", net.minecraft.world.item.ItemStack.class).invoke(re, st);
            StringBuilder b = new StringBuilder(r == null ? "null" : r.getClass().getName());
            if (r != null) {
                for (Class<?> c = r.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                    for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                        if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                        f.setAccessible(true);
                        Object v = f.get(r);
                        String vs;
                        if (v != null && v.getClass().getName().contains("Accessor")) {
                            Object got;
                            try {
                                got = v.getClass().getMethod("get").invoke(v);
                            } catch (Throwable t) {
                                got = "ERR " + (t.getCause() != null ? t.getCause() : t);
                            }
                            vs = v + " -> " + (got == null ? "null" : got.getClass().getSimpleName());
                        } else {
                            vs = String.valueOf(v);
                        }
                        if (vs.length() > 120) vs = vs.substring(0, 120);
                        b.append(" ").append(f.getName()).append("=").append(vs);
                    }
                }
            }
            return b.toString();
        } catch (Throwable t) {
            return "ERR " + t;
        }
    }

    // 3.96.0 (SH-1 · SH-2): 낮은 방에서 카메라가 옮겨 가는 순간의 하늘빛 프레임 (대화 카메라 · 보스 등장 · 작업대 장면) · 초상 · 만화 칸 — 셰이더 없이.
    // 위의 걸음들 다음에 붙는다 (정적 초기화는 적힌 차례로 돈다).
    static {
        for (java.util.function.Consumer<Minecraft> c : ClientCamTest.steps("plain")) add(c::accept);
    }

    // 3.97.0 (EC-4): 대여 장비의 툴팁 · 보스 구역 밖에서 줄어든 능력치 (화면 쪽도 장비의 「약함」 표식으로 같은 값을 보인다)
    static {
        add(mc -> {
            net.minecraft.world.item.ItemStack s = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD);
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            t.putString("q", "story_1_21");
            t.putString("t", "검은 별");
            t.putBoolean("w", true);
            s.getOrCreateTag().put(com.rtshop.quest.LoanGear.TAG, t);
            LoanTips.linesForTest = 0;
            StringBuilder all = new StringBuilder();
            for (net.minecraft.network.chat.Component c : s.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.NORMAL)) all.append(c.getString()).append(" | ");
            double dmg = 0;
            for (net.minecraft.world.entity.ai.attributes.AttributeModifier m : s.getAttributeModifiers(net.minecraft.world.entity.EquipmentSlot.MAINHAND)
                    .get(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) dmg += m.getAmount();
            check("3.97.0 EC-4 a loaned weapon's tooltip names its quest and its strength now, and outside the boss zone the attack line shows the lowered value",
                    all.indexOf("검은 별") >= 0 && LoanTips.linesForTest == 3 && dmg <= 5.0 + 1e-6, dmg + " · " + all);
        });
    }

    // 3.98.0 (EC-4): 장비 의뢰 — 대장장이 브람의 대화 상자에 [장비 의뢰] 가 보이고, 누르면 서버가 보낸 진열대가 열린다.
    // [이것으로] 를 누르면 서버가 장비를 주고 수수료를 받은 뒤 진열대를 새로 보낸다 (시험 세계에는 묶음의 모드 장비가 없어 바닐라 갈래를 잠깐 더한다).
    private static com.rtshop.shop.Commissions.Group commissionGroup;
    private static boolean commissionAuto, commissionPressed;
    private static long commissionWallet;

    static {
        add(mc -> {
            mc.setScreen(null);
            npc = -1;
            commissionAuto = DialogueScreen.autoMainForTest;
            DialogueScreen.autoMainForTest = false;
            onServer(mc, sp -> {
                com.rtshop.shop.Commissions.Bundle b = com.rtshop.shop.Commissions.bundle("ch4");
                if (b == null) return;
                com.rtshop.shop.Commissions.Group g = new com.rtshop.shop.Commissions.Group();
                g.name.ko = "시험 장비";
                g.name.en = "Test gear";
                g.items = new ArrayList<>(List.of("minecraft:iron_sword", "minecraft:iron_chestplate", "minecraft:bow"));
                b.groups.add(g);
                commissionGroup = g;
                com.rtshop.shop.Commissions.clearForTest(sp);
                com.rtshop.quest.QuestManager.setCompletedForTest(sp, "story_4_01", true);
                com.rtshop.shop.Commissions.orderDone(sp, "commission_ch4_1");
                com.rtshop.economy.Economy.addWallet(sp, 100_000);
                commissionWallet = com.rtshop.economy.Economy.wallet(sp);
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                var v = ShopServer.spawnNpc(sp.serverLevel(), sp.position().add(look.x * 2, 0, look.z * 2), sp.getYRot() + 180, "blacksmith");
                npc = v == null ? -2 : v.getId();
            });
            waitTicks(20);
        });
        add(mc -> {
            net.minecraft.world.entity.Entity e = npc >= 0 ? mc.level.getEntity(npc) : null;
            if (e != null) mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(25);
        });
        add(mc -> {
            DialogueScreen ds = mc.screen instanceof DialogueScreen x ? x : null;
            check("3.98.0 EC-4 once Chapter 4 has begun, Bram the blacksmith's dialogue offers [Gear commissions]", ds != null && ds.hasChoiceForTest("commission"),
                    mc.screen + " · npc " + npc);
            CommissionScreen.rendersForTest = 0;
            CommissionScreen.slotsDrawnForTest = 0;
            CommissionScreen.lastViewForTest = null;
            if (ds != null) {
                ds.skipForTest();
                ds.chooseForTest("commission");
            }
            waitTicks(25);
        });
        add(mc -> {
            CommissionScreen cs = mc.screen instanceof CommissionScreen x ? x : null;
            check("3.98.0 EC-4 choosing it opens Bram's shelf with the chapter's gear (sent by the server) and the [This one] button ready for the waiting pick",
                    cs != null && CommissionScreen.rendersForTest > 0 && CommissionScreen.slotsDrawnForTest >= 3 && "pick".equals(cs.actionForTest())
                            && !cs.selectedForTest().isEmpty(),
                    mc.screen + " · renders " + CommissionScreen.rendersForTest + " · slots " + CommissionScreen.slotsDrawnForTest
                            + " · " + (cs == null ? "-" : cs.selectedForTest() + "/" + cs.actionForTest()));
            shot(mc, "398_commission_detail");   // 처음 고른 장비 (모드팩이면 묶음의 첫 무기와 브람의 말)
            if (cs != null) cs.selectForTest("minecraft:bow");
            waitTicks(5);
        });
        add(mc -> {
            shot(mc, "398_commission_shelf");
            CommissionScreen cs = mc.screen instanceof CommissionScreen x ? x : null;
            CommissionScreen.lastCommandForTest = "";
            commissionPressed = cs != null && "minecraft:bow".equals(cs.selectedForTest()) && cs.pressActionForTest();
            waitTicks(25);
        });
        add(mc -> {
            CommissionScreen cs = mc.screen instanceof CommissionScreen x ? x : null;
            com.google.gson.JsonObject v = CommissionScreen.lastViewForTest;
            boolean got = false;
            long fee = -1, wallet = -1;
            if (v != null) {
                wallet = v.get("wallet").getAsLong();
                for (com.google.gson.JsonElement b : v.getAsJsonArray("bundles")) {
                    for (com.google.gson.JsonElement g : b.getAsJsonObject().getAsJsonArray("groups")) {
                        for (com.google.gson.JsonElement e : g.getAsJsonObject().getAsJsonArray("items")) {
                            com.google.gson.JsonObject it = e.getAsJsonObject();
                            if (it.get("id").getAsString().equals("minecraft:bow")) {
                                got = it.get("got").getAsBoolean();
                                fee = it.get("fee").getAsLong();
                            }
                        }
                    }
                }
            }
            int bows = mc.player.getInventory().countItem(Items.BOW);
            check("3.98.0 EC-4 [This one] asks the server, which gives the gear and takes the fee, and the shelf refreshes in place (✓ on it, no pick left)",
                    commissionPressed && "rtshop commission pick ch4 minecraft:bow".equals(CommissionScreen.lastCommandForTest) && cs != null && got && bows == 1
                            && fee > 0 && wallet == commissionWallet - fee && !"pick".equals(cs.actionForTest()),
                    "pressed " + commissionPressed + " · " + CommissionScreen.lastCommandForTest + " · got " + got + " · bows " + bows + " · fee " + fee
                            + " · wallet " + wallet + " (was " + commissionWallet + ")");
            shot(mc, "398_commission_after");
            mc.setScreen(null);
            DialogueScreen.autoMainForTest = commissionAuto;
            int id = npc;
            onServer(mc, sp -> {
                var e = sp.serverLevel().getEntity(id);
                if (e != null) e.discard();
                com.rtshop.shop.Commissions.Bundle b = com.rtshop.shop.Commissions.bundle("ch4");
                if (b != null && commissionGroup != null) b.groups.remove(commissionGroup);
                com.rtshop.shop.Commissions.clearForTest(sp);
                com.rtshop.quest.QuestManager.setCompletedForTest(sp, "story_4_01", false);
                sp.getInventory().clearOrCountMatchingItems(s -> s.is(Items.BOW), -1, sp.inventoryMenu.getCraftSlots());
            });
            waitTicks(10);
        });
    }

    // 3.99.1: 대여 장비 고르기 — 퀘스트를 받으면 서버가 「대여 진열대」를 보내 열리고, 다른 장비를 고르면 서버가 바꿔 주고 창이 닫힌다.
    // 다른 창이 열려 있을 때 온 진열대는 그 창이 닫힌 뒤에 열린다 (퀘스트를 받는 대화가 끝난 뒤).
    private static volatile String loanQuest = "story_1_21";
    private static volatile String loanPick = "", loanFirst = "";
    private static volatile int loanDeferred0;
    private static volatile boolean loanWaited;

    private static int loanCount(Minecraft mc, String id) {
        int n = 0;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack s = mc.player.getInventory().getItem(i);
            if (com.rtshop.quest.LoanGear.is(s) && loanQuest.equals(com.rtshop.quest.LoanGear.questOf(s))
                    && (id == null || id.equals(String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()))))) n++;
        }
        return n;
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            LoanScreen.rendersForTest = 0;
            LoanScreen.slotsDrawnForTest = 0;
            LoanScreen.lastViewForTest = null;
            onServer(mc, sp -> {
                com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestManager.loaded().quests.get(loanQuest);
                if (q == null) return;
                com.rtshop.quest.LoanGear.clearForTest(sp);
                com.rtshop.quest.QuestManager.setCompletedForTest(sp, loanQuest, false);
                com.rtshop.quest.QuestManager.progressOf(sp).active.put(loanQuest, new int[Math.max(1, q.objectives.size())]);
                com.rtshop.quest.LoanGear.questStarted(sp, q);
            });
            waitTicks(25);
        });
        add(mc -> {
            LoanScreen ls = mc.screen instanceof LoanScreen x ? x : null;
            List<String> ids = ls == null ? List.of() : ls.idsForTest();
            String now = LoanScreen.lastViewForTest == null ? "" : LoanScreen.lastViewForTest.get("now").getAsString();
            check("3.99.1 taking a loan quest opens the loaned-gear shelf (design A) with the candidates, the lent piece selected",
                    ls != null && LoanScreen.rendersForTest > 0 && ids.size() >= 3 && LoanScreen.slotsDrawnForTest >= ids.size() && now.equals(ls.selectedForTest()) && loanCount(mc, now) == 1,
                    mc.screen + " · " + ids + " · now " + now);
            waitTicks(3);
        });
        add(mc -> {
            shot(mc, "3991_loan_shelf");
            LoanScreen ls = mc.screen instanceof LoanScreen x ? x : null;
            String now = LoanScreen.lastViewForTest == null ? "" : LoanScreen.lastViewForTest.get("now").getAsString();
            String pick = "";
            if (ls != null) for (String id : ls.idsForTest()) if (!id.equals(now)) {
                pick = id;
                break;
            }
            loanPick = pick;
            loanFirst = now;
            if (ls != null && !pick.isEmpty()) ls.chooseForTest(pick);
            waitTicks(25);
        });
        add(mc -> {
            check("3.99.1 choosing another piece asks the server, which swaps the loan (one loan, the new piece) and closes the shelf",
                    !(mc.screen instanceof LoanScreen) && !loanPick.isEmpty() && loanCount(mc, loanPick) == 1 && loanCount(mc, loanFirst) == 0
                            && ("rtshop loan choose " + loanQuest + " " + loanPick).equals(LoanScreen.lastCommandForTest),
                    mc.screen + " · " + loanFirst + " → " + loanPick + " · " + LoanScreen.lastCommandForTest);
            // 다른 창이 열려 있을 때: 마을에서 [대여 장비 바꾸기] → 창이 닫힌 뒤에 열린다
            mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
            loanDeferred0 = LoanScreen.deferredForTest;
            onServer(mc, sp -> {
                com.rtshop.quest.LoanGear.townForTest = true;
                com.rtshop.quest.LoanGear.change(sp, loanQuest);
                com.rtshop.quest.LoanGear.townForTest = null;
            });
            waitTicks(20);
        });
        add(mc -> {
            loanWaited = LoanScreen.pendingForTest() && mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen;
            mc.setScreen(null);
            waitTicks(10);
        });
        add(mc -> {
            check("3.99.1 a shelf that arrives while another window is open waits and opens once that window closes",
                    loanWaited && LoanScreen.deferredForTest == loanDeferred0 + 1 && mc.screen instanceof LoanScreen, mc.screen + " · waited " + loanWaited);
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.quest.LoanGear.questEnded(sp, loanQuest, false);
                com.rtshop.quest.QuestManager.progressOf(sp).active.remove(loanQuest);
                com.rtshop.quest.LoanGear.clearForTest(sp);
            });
            waitTicks(10);
        });
    }


    // 4.0.0: 효과 화살 — 핫바의 아이템 그림 아홉과 날아가는 화살 셋 (머리가 앞으로 가는지, 종류가 클라이언트로 오는지) 사진
    private static volatile int arrowsSeen;
    private static volatile String arrowKindsSeen = "";

    static {
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                sp.getInventory().clearContent();
                com.rtshop.arrow.ArrowKind[] ks = {com.rtshop.arrow.ArrowKind.GUST, com.rtshop.arrow.ArrowKind.DOUSE, com.rtshop.arrow.ArrowKind.SMOKE,
                        com.rtshop.arrow.ArrowKind.VENOM, com.rtshop.arrow.ArrowKind.LEECH, com.rtshop.arrow.ArrowKind.VOLLEY, com.rtshop.arrow.ArrowKind.SPLIT,
                        com.rtshop.arrow.ArrowKind.BLAST, com.rtshop.arrow.ArrowKind.STORM};   // 15:25 에 더한 여섯 가지 먼저
                for (int i = 0; i < 9; i++) sp.getInventory().setItem(i, new ItemStack(com.rtshop.arrow.EffectArrows.item(ks[i]), 16));
                sp.getInventory().selected = 0;
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
                net.minecraft.world.phys.Vec3 right = new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x);
                net.minecraft.world.phys.Vec3 base = sp.getEyePosition().add(flat.scale(2.6));
                com.rtshop.arrow.ArrowKind[] show = {com.rtshop.arrow.ArrowKind.FIRE, com.rtshop.arrow.ArrowKind.FROST, com.rtshop.arrow.ArrowKind.STORM};
                for (int i = 0; i < show.length; i++) {
                    com.rtshop.arrow.EffectArrow a = new com.rtshop.arrow.EffectArrow(sp.serverLevel(), sp, show[i]);
                    net.minecraft.world.phys.Vec3 at = base.add(right.scale(-0.4)).add(0, 0.35 - i * 0.35, 0);
                    a.setPos(at.x, at.y, at.z);
                    a.setNoGravity(true);
                    a.setDeltaMovement(right.scale(0.004));   // 오른쪽으로 아주 천천히: 옆모습 (머리가 오른쪽)
                    a.getPersistentData().putBoolean("rtshop_test_arrow", true);
                    sp.serverLevel().addFreshEntity(a);
                }
            });
            waitTicks(12);
        });
        add(mc -> {
            int n = 0;
            StringBuilder kinds = new StringBuilder();
            for (com.rtshop.arrow.EffectArrow a : mc.level.getEntitiesOfClass(com.rtshop.arrow.EffectArrow.class, mc.player.getBoundingBox().inflate(6))) {
                n++;
                kinds.append(a.kind().id).append(' ');
            }
            arrowsSeen = n;
            arrowKindsSeen = kinds.toString();
            shot(mc, "400_effect_arrows");
            waitTicks(2);
        });
        add(mc -> {
            check("4.0.0 effect arrows reach the client with their kind (fire · frost · storm flying beside the player) and the nine arrow items show in the hotbar",
                    arrowsSeen >= 3 && arrowKindsSeen.contains("fire") && arrowKindsSeen.contains("frost") && arrowKindsSeen.contains("storm")
                            && mc.player.getInventory().getItem(8).is(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.STORM)),
                    arrowsSeen + " · " + arrowKindsSeen);
            onServer(mc, sp -> {
                for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntitiesOfClass(com.rtshop.arrow.EffectArrow.class, sp.getBoundingBox().inflate(16),
                        x -> x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
                sp.getInventory().clearContent();
            });
            waitTicks(5);
        });
    }

    // 4.0.0: 화살 바퀴 (15:07 · 15:16) · 지금 쏠 화살 표시 (15:23 · 15:41, 시안 q3)
    private static volatile String arrowServerKey = "";
    private static volatile boolean arrowServerVertical;
    private static volatile int arrowWheelSize = -1;
    private static volatile String arrowWheelOrder = "";

    private static String arrowKeys(java.util.List<com.rtshop.arrow.ArrowPick.Choice> list) {
        StringBuilder b = new StringBuilder();
        for (com.rtshop.arrow.ArrowPick.Choice c : list) b.append(c.key()).append(' ');
        return b.toString().trim();
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                sp.getInventory().clearContent();
                sp.getInventory().setItem(0, new ItemStack(Items.BOW));
                sp.getInventory().setItem(1, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.FIRE), 32));
                sp.getInventory().setItem(2, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.FROST), 24));
                sp.getInventory().setItem(3, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.SPLIT), 12));
                sp.getInventory().setItem(9, new ItemStack(Items.ARROW, 64));
                sp.getInventory().setItem(10, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.VENOM), 6));
                sp.getInventory().setItem(11, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.VOLLEY), 3));
                sp.getInventory().setItem(12, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.GUST), 16));
                sp.getInventory().setItem(13, net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.TIPPED_ARROW, 8),
                        net.minecraft.world.item.alchemy.Potions.POISON));
                sp.getInventory().selected = 0;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));   // 손에 든 칸은 화면 쪽이 정하므로 알려 준다
                com.rtshop.arrow.ArrowPick.set(sp, "rtshop:fire_arrow");
            });
            mc.player.getInventory().selected = 0;
            waitTicks(10);
        });
        add(mc -> {
            String synced = com.rtshop.arrow.ArrowPick.clientKey;
            ArrowWheelScreen w = ArrowWheel.openForTest();
            arrowWheelSize = w == null ? -1 : w.sizeForTest();
            arrowWheelOrder = arrowKeys(com.rtshop.arrow.ArrowPick.choices(mc.player, mc.player.getMainHandItem()));
            check("4.0.0 the chosen arrow comes back from the server (kept with the player) and holding the arrow-wheel key opens the wheel with one slot per kind "
                            + "(plain · tipped · effect arrows in order, the split arrow twice)",
                    "rtshop:fire_arrow".equals(synced) && arrowWheelSize == 9
                            && arrowWheelOrder.equals("minecraft:arrow minecraft:tipped_arrow#poison rtshop:gust_arrow rtshop:fire_arrow rtshop:frost_arrow "
                            + "rtshop:venom_arrow rtshop:split_arrow rtshop:split_arrow|v rtshop:volley_arrow"),
                    synced + " · " + arrowWheelSize + " · " + arrowWheelOrder);
            if (w != null) w.hoverForTest(w.hoverOf("rtshop:frost_arrow"));
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "400_arrow_wheel");
            waitTicks(2);
        });
        add(mc -> {
            if (mc.screen instanceof ArrowWheelScreen w) w.commitForTest();
            waitTicks(8);
        });
        add(mc -> {
            shot(mc, "400_arrow_hud_switch");
            onServer(mc, sp -> arrowServerKey = com.rtshop.arrow.ArrowPick.keyFor(sp));
            waitTicks(3);
        });
        add(mc -> {
            ItemStack next = mc.player.getProjectile(mc.player.getMainHandItem());
            check("4.0.0 choosing in the wheel (point and release) switches the arrow: the server shoots frost arrows next, the bow on screen draws them, and the indicator shows the name",
                    mc.screen == null && "rtshop:frost_arrow".equals(arrowServerKey) && "rtshop:frost_arrow".equals(com.rtshop.arrow.ArrowPick.clientKey)
                            && next.is(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.FROST)) && ArrowHud.lastDrawnForTest.startsWith("rtshop:frost_arrow×24"),
                    mc.screen + " · " + arrowServerKey + " · " + next + " · " + ArrowHud.lastDrawnForTest);
            ArrowWheel.tapForTest(1);   // 서리 → 독구름
            ArrowWheel.tapForTest(1);   // → 분열 · 가로
            ArrowWheel.tapForTest(1);   // → 분열 · 세로
            waitTicks(8);
        });
        add(mc -> {
            onServer(mc, sp -> {
                arrowServerKey = com.rtshop.arrow.ArrowPick.keyFor(sp);
                arrowServerVertical = com.rtshop.arrow.ArrowPick.verticalSplit(sp);
            });
            waitTicks(3);
        });
        add(mc -> {
            check("4.0.0 a short tap of the key goes to the next arrow (three taps: venom → split sideways → split up/down) and the server spreads split arrows vertically",
                    "rtshop:split_arrow|v".equals(arrowServerKey) && arrowServerVertical && ArrowHud.lastDrawnForTest.contains("|v"),
                    arrowServerKey + " · " + arrowServerVertical + " · " + ArrowHud.lastDrawnForTest);
            ArrowWheel.tapForTest(-1);   // Shift + 톡: 앞 화살 (분열 · 가로)
            waitTicks(44);
        });
        add(mc -> {
            shot(mc, "400_arrow_hud_idle");
            String d = ArrowHud.lastDrawnForTest;
            int a = -1;
            try {
                a = Integer.parseInt(d.substring(d.lastIndexOf(" a") + 2));
            } catch (RuntimeException ignored) {
            }
            check("4.0.0 Shift+tap goes back (split sideways) and two seconds later the indicator settles to its idle opacity (70%) with the sideways mark",
                    "rtshop:split_arrow".equals(com.rtshop.arrow.ArrowPick.clientKey) && d.contains("|h") && a >= 66 && a <= 76, d);
            HudEditScreen ed = new HudEditScreen();
            mc.setScreen(ed);
            ed.select(HudEditScreen.ARROW);
            ed.clickRow2ForTest(1);   // 평소 진하기 70 → 100
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "400_arrow_hud_edit");
            ClientConfig cfg = ClientConfig.get();
            int[] b = ArrowHud.bounds(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
            int hotbarLeft = mc.getWindow().getGuiScaledWidth() / 2 - 91 - 29;
            int firstBtn = mc.screen instanceof HudEditScreen hs0 ? hs0.btnXForTest(0) : -1;
            check("4.0.0 the HUD editor has the arrow indicator (Tab order Gold → Quests → PvP → Arrows): its idle opacity cycles 40 / 70 / 100 %, "
                            + "its first place is left of the hotbar, outside the off-hand slot, and the editor's bottom buttons step aside so they don't cover it",
                    mc.screen instanceof HudEditScreen hs && hs.selectedForTest() == HudEditScreen.ARROW && cfg.arrowHudAlpha == 100
                            && b[0] + b[2] <= hotbarLeft - 4 && b[1] + b[3] <= mc.getWindow().getGuiScaledHeight() && firstBtn >= b[0] + b[2] + 4,
                    cfg.arrowHudAlpha + " · " + java.util.Arrays.toString(b) + " · hotbar left " + hotbarLeft + " · first button x " + firstBtn);
            // 16:22 「분열 화살의 가로 세로와 화살 바퀴의 조작키도 변경할 수 있게」
            java.util.List<net.minecraft.client.KeyMapping> all = java.util.Arrays.asList(mc.options.keyMappings);
            boolean registered = all.contains(ClientModEvents.ARROW_KEY) && all.contains(ClientModEvents.NEXT_ARROW_KEY) && all.contains(ClientModEvents.PREV_ARROW_KEY)
                    && all.contains(ClientModEvents.SPLIT_KEY) && "key.categories.rtshop".equals(ClientModEvents.SPLIT_KEY.getCategory());
            ArrowWheel.toggleSplitForTest();   // 분열 · 가로 → 세로
            String toV = com.rtshop.arrow.ArrowPick.clientKey;
            ArrowWheel.toggleSplitForTest();   // → 가로
            String toH = com.rtshop.arrow.ArrowPick.clientKey;
            if (mc.screen instanceof HudEditScreen hs2) hs2.clickRow2ForTest(2);
            boolean keysScreen = mc.screen instanceof net.minecraft.client.gui.screens.controls.KeyBindsScreen;
            check("4.0.0 (16:22) the arrow keys can be changed: wheel · next · previous · split wide/tall are in Controls (RT Shop), the split key flips sideways ↔ up/down, "
                            + "and the HUD editor's [Arrow keys…] opens the key settings",
                    registered && "rtshop:split_arrow|v".equals(toV) && "rtshop:split_arrow".equals(toH) && keysScreen, registered + " · " + toV + " → " + toH + " · " + mc.screen);
            cfg.resetArrowHud();
            cfg.save();
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.arrow.ArrowPick.set(sp, "");
                sp.getInventory().clearContent();
            });
            waitTicks(5);
        });
    }

    // 4.0.0: 최초의 불꽃 — 맞은 자리의 불기둥 · 고리 · 화면 가장자리 금빛, 표시의 금빛 테 (재사용 대기)
    private static volatile int flamePig = -1;
    private static volatile int flameFlashBefore;

    /** 4.6.0: 최초의 불꽃이 맞고 (돼지가 다침) 화면 가장자리가 번쩍이고 가방으로 돌아왔는가. */
    private static boolean flameSettled(Minecraft mc) {
        if (FirstFlameFx.flashesForTest <= flameFlashBefore || mc.player == null || mc.level == null) return false;
        net.minecraft.world.entity.Entity pig = mc.level.getEntity(flamePig);
        if (!(pig instanceof net.minecraft.world.entity.LivingEntity le) || le.getHealth() >= le.getMaxHealth()) return false;
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) if (com.rtshop.arrow.FirstFlame.is(mc.player.getInventory().getItem(i))) return true;
        return false;
    }
    private static volatile boolean flameGiven;
    /** 4.9.2: 모드팩 화면 시험에서 내 둘레의 개체가 한동안 한 틱도 돌지 않은 판이 있었음 (쏜 로켓 넷이 서버에서 심지조차 붙지 않음 · 최초의 불꽃이 날아가지 않음 —
     *  화면은 그 화살들을 받았으니 서버는 살아 있었음). 화살 시험 동안 내 둘레 3×3 청크를 붙잡아 (forced) 개체가 늘 돌게 하고, 끝나면 놓는다 (원래 붙잡혀 있던 청크는 그대로). */
    private static final List<long[]> HELD492 = new ArrayList<>();
    private static net.minecraft.server.level.ServerLevel heldLevel492;
    static void holdChunks492(net.minecraft.server.level.ServerPlayer sp) {
        net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
        if (heldLevel492 != null && heldLevel492 != sl) releaseChunks492();
        heldLevel492 = sl;
        net.minecraft.world.level.ChunkPos c = sp.chunkPosition();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = c.x + dx, z = c.z + dz;
                if (!sl.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(x, z)) && sl.setChunkForced(x, z, true)) HELD492.add(new long[]{x, z});
            }
        }
    }
    static void releaseChunks492() {
        if (heldLevel492 != null) for (long[] xz : HELD492) heldLevel492.setChunkForced((int) xz[0], (int) xz[1], false);
        HELD492.clear();
        heldLevel492 = null;
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            mc.player.getInventory().selected = 0;
            flameFlashBefore = FirstFlameFx.flashesForTest;
            onServer(mc, sp -> {
                sp.getInventory().clearContent();
                sp.getInventory().setItem(0, new ItemStack(Items.BOW));
                sp.getInventory().setItem(9, new ItemStack(Items.ARROW, 32));
                sp.getInventory().selected = 0;
                sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
                com.rtshop.quest.QuestManager.setFlag(sp, com.rtshop.arrow.FirstFlame.FLAG, true);
                flameGiven = com.rtshop.arrow.FirstFlame.check(sp);
                holdChunks492(sp);
                com.rtshop.arrow.ArrowPick.set(sp, com.rtshop.arrow.FirstFlame.ITEM_ID);
                net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
                net.minecraft.world.phys.Vec3 at = sp.position().add(flat.scale(6));
                // 4.10.9: 화면 시험의 세계는 돌릴 때마다 다르다 — 서 있는 곳 앞이 나뭇잎 · 돌벽이면 화살이 돼지에 닿기 전에 블록에 맞았다
                // (run 50280898192 · 50280923770 에서 연달아 「hurt false」, 사진 400_first_flame_impact). 쏘는 길 (앞 8칸 · 너비 3 · 높이 3) 을 비운다.
                net.minecraft.world.phys.Vec3 side = new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x);
                for (int step = 0; step <= 8; step++) {
                    for (int w = -1; w <= 1; w++) {
                        for (int h = 0; h <= 2; h++) {
                            net.minecraft.core.BlockPos lane = net.minecraft.core.BlockPos.containing(sp.getX() + flat.x * step + side.x * w, sp.getY() + h + 0.01, sp.getZ() + flat.z * step + side.z * w);
                            if (!sp.serverLevel().getBlockState(lane).isAir()) sp.serverLevel().setBlock(lane, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        }
                    }
                }
                net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(sp.serverLevel());
                if (pig != null) {
                    pig.moveTo(at.x, sp.getY(), at.z, 0, 0);
                    pig.setNoAi(true);
                    pig.setSilent(true);
                    pig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    pig.setHealth(200);
                    pig.getPersistentData().putBoolean("rtshop_test_arrow", true);
                    sp.serverLevel().addFreshEntity(pig);
                    flamePig = pig.getId();
                    com.rtshop.arrow.FirstFlameArrow a = new com.rtshop.arrow.FirstFlameArrow(sp.serverLevel(), sp, com.rtshop.arrow.FirstFlame.currentId(sp));
                    net.minecraft.world.phys.Vec3 from = sp.getEyePosition().add(flat.scale(1.5)).add(0, -0.6, 0);
                    net.minecraft.world.phys.Vec3 to = pig.position().add(0, 0.5, 0);
                    a.setPos(from.x, from.y, from.z);
                    a.setDeltaMovement(to.subtract(from).normalize().scale(1.6));
                    for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
                        if (com.rtshop.arrow.FirstFlame.is(sp.getInventory().getItem(i))) sp.getInventory().setItem(i, ItemStack.EMPTY);   // 쏘아서 빠진 것처럼
                    }
                    sp.serverLevel().addFreshEntity(a);
                }
            });
            waitTicks(7);
        });
        add(mc -> {
            shot(mc, "400_first_flame_impact");
            waitTicks(2);
        });
        // 4.6.0: 모드팩 화면 시험에서 서버가 밀리면 9틱 안에 맞지 않음 — 맞고 번쩍이고 가방으로 돌아올 때까지 10틱씩 더 (많아야 80틱)
        for (int i = 0; i < 8; i++) add(mc -> waitTicks(flameSettled(mc) ? 0 : 10));
        add(mc -> {
            boolean flashed = FirstFlameFx.flashesForTest > flameFlashBefore;
            net.minecraft.world.entity.Entity pig = mc.level.getEntity(flamePig);
            boolean hurt = pig instanceof net.minecraft.world.entity.LivingEntity le && le.getHealth() < le.getMaxHealth();
            int back = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) if (com.rtshop.arrow.FirstFlame.is(mc.player.getInventory().getItem(i))) back++;
            check("4.0.0 First Flame: given with the story's last mark, it strikes (the target is hurt), the screen edge flashes gold nearby, and it comes back to the bag",
                    flameGiven && flashed && hurt && back == 1, flameGiven + " · flash " + flashed + " · hurt " + hurt + " · back " + back);
            onServer(mc, sp -> sp.getCooldowns().addCooldown(com.rtshop.arrow.EffectArrows.FIRST_FLAME.get(), 200));
            waitTicks(30);
        });
        add(mc -> {
            shot(mc, "400_first_flame_hud");
            check("4.0.0 First Flame chosen and returning: the arrow display shows it with a filling golden rim (cooldown) and the bow meanwhile draws plain arrows",
                    ArrowHud.lastDrawnForTest.startsWith("rtshop:first_flame_arrow") && ArrowHud.lastDrawnForTest.contains("cool")
                            && mc.player.getProjectile(mc.player.getMainHandItem()).is(Items.ARROW), ArrowHud.lastDrawnForTest);
            onServer(mc, sp -> {
                for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(16),
                        x -> x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
                sp.getCooldowns().removeCooldown(com.rtshop.arrow.EffectArrows.FIRST_FLAME.get());
                releaseChunks492();
                com.rtshop.quest.QuestManager.setFlag(sp, com.rtshop.arrow.FirstFlame.FLAG, false);
                com.rtshop.arrow.FirstFlame.resetForTest(sp);
                com.rtshop.arrow.ArrowPick.set(sp, "");
                sp.getInventory().clearContent();
            });
            waitTicks(5);
        });
    }

    // 4.1.0: 스킬 트리 화면 (사용자 12-08 답 C 「가 · 나무 그림」, 시안 g1_1) · 직업 화면의 [스킬 트리] · 생활 직업 레벨
    private static volatile String[] growthJobsBefore = {"", ""};
    private static volatile boolean took410;

    private static void job410(net.minecraft.server.level.ServerPlayer sp, String slot, String job) {
        com.rtshop.job.JobData d = com.rtshop.job.JobData.get(sp.server);
        d.of(sp.getUUID()).set(slot, job, 0);
        d.setDirty();
        com.rtshop.job.Jobs.applyAttributes(sp);
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(sp);
                growthJobsBefore = new String[]{e.combat, e.life};
                job410(sp, "combat", "swordsman");
                job410(sp, "life", "farmer");
                com.rtshop.growth.GrowthData d = com.rtshop.growth.GrowthData.get(sp.server);
                d.remove(sp.getUUID());
                com.rtshop.growth.Growth.setLevel(sp, "farmer", 12);
                d.of(sp.getUUID()).points = 9;
                d.setDirty();
                for (String n : new String[]{"a1", "a2", "b1", "c1"}) com.rtshop.growth.Growth.take(sp, "swordsman", n);   // 1 + 1 + 1 + 1
                for (String n : new String[]{"a1", "b1", "b2"}) com.rtshop.growth.Growth.take(sp, "farmer", n);              // 1 + 1 + 1 → 남은 2
                com.rtshop.growth.Growth.addXp(sp, "farmer", 300, false);
                com.rtshop.growth.Growth.setXpPoints(sp, 2000);
                com.rtshop.growth.Growth.open(sp, "swordsman");
            });
            waitTicks(15);
        });
        // 4.6.0: 모드팩에서 화면이 늦게 열릴 때가 있음 — 열릴 때까지 10틱씩 더 (많아야 80틱)
        for (int i = 0; i < 8; i++) add(mc -> waitTicks(SkillTreeScreen.current() != null ? 0 : 10));
        add(mc -> {
            SkillTreeScreen s = SkillTreeScreen.current();
            boolean ok = s != null && "swordsman".equals(s.jobForTest()) && s.pointsForTest() == 2 && s.takenForTest("swordsman", "a2")
                    && !s.takenForTest("swordsman", "a3") && s.stateForTest("a3") == 1 && s.stateForTest("a4") == 2 && s.stateForTest("cap") == 2;
            check("4.1.0 /rtshop skills opens the skill tree (tree picture) on the current combat job: learned nodes filled, the next one ready, the rest locked",
                    ok, s == null ? String.valueOf(mc.screen) : s.jobForTest() + " pts " + s.pointsForTest() + " a3 " + s.stateForTest("a3") + " a4 " + s.stateForTest("a4"));
            // 4.1.1 (12-08 19:12 「글자나 아이콘을 픽셀 모양이 아닌 깔끔한 선으로」): 매끈한 글꼴이 실제로 읽혔고 (게임 글꼴과 폭이 다름) 이 GUI 크기의 정의 · 선 아이콘이 있다
            boolean fontOk = CleanFont.loadedForTest(mc.font);
            boolean defs = mc.getResourceManager().getResource(new net.minecraft.resources.ResourceLocation("rtshop", "font/clean/body_r_" + CleanFont.scale() + ".json")).isPresent()
                    && mc.getResourceManager().getResource(Smooth.jobIcon("archer")).isPresent();
            check("4.1.1 the skill tree draws its letters with the smooth font made for this GUI scale and its job icons as line icons (not the pixel font or item pictures)",
                    fontOk && defs, "font " + fontOk + " defs " + defs + " scale " + CleanFont.scale()
                            + " widths " + CleanFont.width(mc.font, "스킬 트리 · 치명 피해 +6%", CleanFont.Size.BODY, false) + " / " + mc.font.width("스킬 트리 · 치명 피해 +6%"));
            if (s != null) s.selectForTest("swordsman", "a3");
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "410_skill_tree");
            // 4.1.1: 매끈한 모양이 실제로 찍혔나 (12-08 첫 화면 시험: 삼각형이 뒷면으로 버려져 찍은 칸의 속과 선이 비었다) — 화면 픽셀을 읽어 본다
            SkillTreeScreen s = SkillTreeScreen.current();
            boolean filled = false, lined = false;
            String px = "no screen";
            if (s != null) {
                try (com.mojang.blaze3d.platform.NativeImage img = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                    double k = mc.getWindow().getGuiScale();
                    int[] a1 = s.nodePosForTest("a1"), a2 = s.nodePosForTest("a2");
                    int c1 = img.getPixelRGBA((int) Math.round(a1[0] * k), (int) Math.round(a1[1] * k));
                    int cm = img.getPixelRGBA((int) Math.round(a1[0] * k), (int) Math.round((a1[1] + a2[1]) / 2.0 * k));
                    filled = (c1 & 255) > 200 && ((c1 >> 8) & 255) < 170;   // 날 갈래 색 0xEC7860 (빨강 크고 초록 작음)
                    lined = (cm & 255) > 180 && ((cm >> 8) & 255) < 170;
                    px = String.format("node %08X line %08X", c1, cm);
                } catch (Exception e) {
                    px = String.valueOf(e);
                }
            }
            check("4.1.1 the smooth shapes really show: a learned node is filled with its branch colour and the line between two learned nodes is drawn", filled && lined, px);
            waitTicks(2);
        });
        add(mc -> {
            SkillTreeScreen s = SkillTreeScreen.current();
            took410 = s != null && s.takeForTest();
            waitTicks(15);
        });
        add(mc -> {
            SkillTreeScreen s = SkillTreeScreen.current();
            check("4.1.0 pressing [Learn] learns the node on the server and the open screen refreshes (points 2 → 0)",
                    took410 && s != null && s.takenForTest("swordsman", "a3") && s.pointsForTest() == 0,
                    took410 + " · " + (s == null ? String.valueOf(mc.screen) : s.takenForTest("swordsman", "a3") + " pts " + s.pointsForTest()));
            if (s != null) s.selectForTest("farmer", "b3");
            waitTicks(4);
        });
        add(mc -> {
            SkillTreeScreen s = SkillTreeScreen.current();
            check("4.1.0 the farmer tree marks what is missing: Hands 3 and Soil 2 wait only for points (Lv 12 is past Lv 10 · Lv 5), Soil 3 waits for Soil 2, the capstone for all branches",
                    s != null && s.stateForTest("b3") == 3 && s.stateForTest("a2") == 3 && s.stateForTest("a3") == 2 && s.stateForTest("cap") == 2,
                    s == null ? String.valueOf(mc.screen) : "b3 " + s.stateForTest("b3") + " a2 " + s.stateForTest("a2") + " a3 " + s.stateForTest("a3"));
            shot(mc, "410_skill_tree_farmer");
            waitTicks(2);
        });
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.job.Jobs.open(sp, -1));
            waitTicks(15);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            if (js != null) js.selectForTest("life", "farmer");
            check("4.1.0 the job window has [Skill Tree] and shows the life job level (farmer Lv 12 with its XP bar)",
                    js != null && ClientGrowth.known("farmer") && ClientGrowth.level("farmer")[0] == 12 && ClientGrowth.level("farmer")[1] == 300,
                    js == null ? String.valueOf(mc.screen) : java.util.Arrays.toString(ClientGrowth.level("farmer")));
            waitTicks(3);
        });
        add(mc -> {
            shot(mc, "410_job_skills");
            waitTicks(2);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            if (js != null) js.skillsForTest();
            waitTicks(15);
        });
        add(mc -> {
            SkillTreeScreen s = SkillTreeScreen.current();
            check("4.1.0 [Skill Tree] in the job window opens the tree of the tab's job (life tab → farmer)", s != null && "farmer".equals(s.jobForTest()),
                    s == null ? String.valueOf(mc.screen) : s.jobForTest());
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.growth.GrowthData.get(sp.server).remove(sp.getUUID());
                job410(sp, "combat", growthJobsBefore[0]);
                job410(sp, "life", growthJobsBefore[1]);
                sp.setExperienceLevels(0);
                sp.setExperiencePoints(0);
                com.rtshop.growth.Growth.sync(sp);
            });
            waitTicks(5);
        });
    }

    // 4.2.0: 직업 화면의 [전직] → 전직 카드 (사용자 12-09 답 J 「두 장의 카드」) → 의뢰 → 옛 수련장 시련 (시련 화면 · 00:46 「블레이드 시련의 방은 옛 수련장」) →
    // 이기고 돌아와 [전직하기] → 축하 → 4장 뒤 2차 갈래 두 장
    private static volatile String[] promoJobsBefore = {"", ""};
    private static volatile boolean promoCh2Before, promoCh4Before;
    private static volatile String promoDimBefore = "";
    private static volatile String promoServer = "";

    private static void clearPromo420(net.minecraft.server.level.ServerPlayer sp) {
        com.rtshop.quest.QuestData.Progress pr = com.rtshop.quest.QuestManager.progressOf(sp);
        pr.flags.removeIf(f -> f.startsWith("promo"));
        for (String st : new String[]{"1", "2a", "2b"}) {
            pr.active.remove(com.rtshop.growth.Promotion.questId("swordsman", st));
            pr.completed.remove(com.rtshop.growth.Promotion.questId("swordsman", st));
        }
        com.rtshop.quest.QuestData.get(sp.server).setDirty();
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            promoDimBefore = mc.level.dimension().location().toString();
            onServer(mc, sp -> {
                com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(sp);
                promoJobsBefore = new String[]{e.combat, e.life};
                promoCh2Before = com.rtshop.quest.QuestManager.hasFlag(sp, "story_ch2_done");
                promoCh4Before = com.rtshop.quest.QuestManager.hasFlag(sp, "story_ch4_done");
                job410(sp, "combat", "swordsman");
                clearPromo420(sp);
                com.rtshop.growth.GrowthData.get(sp.server).remove(sp.getUUID());
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", true);
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch4_done", false);
                com.rtshop.growth.Promotion.trialAnywhereForTest = true;   // 직업 안내인 앞이 아니어도
                com.rtshop.job.Jobs.applyAttributes(sp);
                com.rtshop.growth.Growth.sync(sp);
                com.rtshop.job.Jobs.open(sp, -1);
            });
            waitTicks(15);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            boolean pressed = js != null && js.promoForTest();
            check("4.2.0 the job window has [Promotion] for a combat job and it opens the promotion cards", pressed, String.valueOf(mc.screen));
            waitTicks(15);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            boolean offer = ps != null && ps.cardsForTest() == 1 && "1".equals(ps.idForTest(0)) && "offer".equals(ps.stateForTest(0));
            check("4.2.0 after Chapter 2 a swordsman sees one card, Blade, offering its commission", offer, ps == null ? String.valueOf(mc.screen) : ps.stateForTest(0));
            shot(mc, "420_promo_offer");
            if (ps != null) ps.clickForTest(0);
            waitTicks(15);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            check("4.2.0 [Accept] takes the commission and the card shows its goals", ps != null && "active".equals(ps.stateForTest(0)), ps == null ? String.valueOf(mc.screen) : ps.stateForTest(0));
            onServer(mc, sp -> {
                int[] pg = com.rtshop.quest.QuestManager.progressOf(sp, com.rtshop.growth.Promotion.questId("swordsman", "1"));
                if (pg != null) pg[0] = 50;
                net.minecraft.world.item.Item mat = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                        new net.minecraft.resources.ResourceLocation(com.rtshop.growth.Promotion.materials(1).get(0)));
                sp.getInventory().add(new ItemStack(mat, 1));
                com.rtshop.growth.Promotion.open(sp, "");
            });
            waitTicks(15);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            boolean trial = ps != null && "trial".equals(ps.stateForTest(0));
            boolean clicked = ps != null && ps.clickForTest(0);
            check("4.2.0 after 50 sword kills, with a Chapter 2 boss material in the bag, the card opens the [Trial Gate]", trial && clicked,
                    ps == null ? String.valueOf(mc.screen) : ps.stateForTest(0) + " clicked " + clicked);
            waitTicks(60);
        });
        add(mc -> {
            String dim = mc.level.dimension().location().toString();
            boolean inDojo = dim.equals("rtshop:memory") && TrialHud.on();
            check("4.2.0 the Trial Gate takes the swordsman into the Old Dojo inside the memory world, with the trial display (master health, parries)", inDojo,
                    dim + " · hud " + TrialHud.on());
            onServer(mc, sp -> {
                com.rtshop.growth.TrialRoom.Session s = com.rtshop.growth.TrialRoom.of(sp);
                net.minecraft.world.entity.LivingEntity m = s == null ? null : com.rtshop.growth.TrialRoom.masterForTest(sp.server, s);
                if (m instanceof net.minecraft.world.entity.Mob mob) mob.setNoAi(true);   // 사진을 찍는 동안 서 있게
                promoServer = s == null ? "no session" : "stage " + s.stage + " · master " + (m == null ? "-" : m.getMaxHealth() + " " + m.getMainHandItem().getItem())
                        + " · sword " + sp.getMainHandItem().getItem();
            });
            TrialHud.showForTest(1, 4, 1);   // 큰 공격 예고 중 · 튕겨내기 틈 (「지금!」)
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "420_trial_dojo");
            check("4.2.0 the trial gives iron trial gear and a 200-health master (server side)", promoServer.contains("stage 1") && promoServer.contains("200.0")
                    && promoServer.contains("iron_sword"), promoServer);
            TrialHud.hideForTest();
            onServer(mc, sp -> {
                com.rtshop.growth.TrialRoom.Session s = com.rtshop.growth.TrialRoom.of(sp);
                net.minecraft.world.entity.LivingEntity m = s == null ? null : com.rtshop.growth.TrialRoom.masterForTest(sp.server, s);
                if (s != null && m != null) {
                    s.parries = com.rtshop.growth.TrialRoom.NEED_PARRIES;
                    m.kill();
                }
            });
            waitTicks(60);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            String dim = mc.level.dimension().location().toString();
            boolean back = dim.equals(promoDimBefore) && !TrialHud.on() && ps != null && "ready".equals(ps.stateForTest(0));
            check("4.2.0 winning the trial brings the swordsman back (bag returned) and the card offers [Promote]", back,
                    dim + " (was " + promoDimBefore + ") · hud " + TrialHud.on() + " · " + (ps == null ? String.valueOf(mc.screen) : ps.stateForTest(0)));
            if (ps != null) ps.clickForTest(0);
            waitTicks(15);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            boolean ceremony = ps != null && ps.ceremonyForTest() && "done".equals(ps.stateForTest(0));
            check("4.2.0 [Promote] finishes the commission and shows the ceremony (Blade)", ceremony, ps == null ? String.valueOf(mc.screen) : ps.stateForTest(0));
            check("4.2.1 the bag's job badge now names the combat job with its promotion (Blade (Swordsman))", com.rtshop.job.ClientJobCache.combat.contains(" ("),
                    com.rtshop.job.ClientJobCache.combat);
            shot(mc, "420_promo_ceremony");
            onServer(mc, sp -> {
                promoServer = "stage " + com.rtshop.growth.Promotion.stage(sp, "swordsman") + " points " + com.rtshop.growth.GrowthData.get(sp.server).of(sp.getUUID()).points;
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch4_done", true);
            });
            waitTicks(5);
        });
        add(mc -> {
            check("4.2.0 the promotion is kept on the server: Blade (stage 1) with 3 skill points", promoServer.equals("stage 1 points 3"), promoServer);
            mc.setScreen(null);
            onServer(mc, sp -> com.rtshop.growth.Promotion.open(sp, ""));
            waitTicks(15);
        });
        add(mc -> {
            PromotionScreen ps = PromotionScreen.current();
            boolean two = ps != null && ps.cardsForTest() == 2 && "2a".equals(ps.idForTest(0)) && "2b".equals(ps.idForTest(1))
                    && "offer".equals(ps.stateForTest(0)) && "offer".equals(ps.stateForTest(1));
            check("4.2.0 after Chapter 4 a Blade chooses between two cards: Sword Master and Duelist", two,
                    ps == null ? String.valueOf(mc.screen) : ps.cardsForTest() + " " + ps.idForTest(0) + ps.stateForTest(0) + " " + ps.idForTest(1) + ps.stateForTest(1));
            shot(mc, "420_promo_cards");
            waitTicks(3);
        });
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                clearPromo420(sp);
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", promoCh2Before);
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch4_done", promoCh4Before);
                com.rtshop.growth.Promotion.trialAnywhereForTest = false;
                com.rtshop.growth.GrowthData.get(sp.server).remove(sp.getUUID());
                job410(sp, "combat", promoJobsBefore[0]);
                job410(sp, "life", promoJobsBefore[1]);
                com.rtshop.growth.Growth.sync(sp);
            });
            waitTicks(5);
        });
    }

    // 4.3.0: 파이터 · 가디언 · 헌터 · 소서러의 시련 (공허의 원형 투기장 — 사용자 12-09 낮 L · M · N · O) — 들어가면 그 시련의 표시 (갑옷 깨기 · 막기 · 맞히기 · 보호막 깨기),
    // 사진 넷, 문으로 나오기 · 센티넬은 방패를 든 채 느려지지 않음
    private static volatile String trial430 = "";
    private static volatile String[] jobs430Before = {"", ""};
    private static volatile boolean ch2Before430;
    private static volatile String dim430Before = "";
    private static volatile ItemStack off430Before = ItemStack.EMPTY;
    private static final String[][] TRIALS_430 = {
            {"warrior", "rtshop.trial.hud.breaks"}, {"tank", "rtshop.trial.hud.blocks"}, {"archer", "rtshop.trial.hud.hits"}, {"mage", "rtshop.trial.hud.shields"}};

    private static void clearPromo430(net.minecraft.server.level.ServerPlayer sp) {
        com.rtshop.quest.QuestData.Progress pr = com.rtshop.quest.QuestManager.progressOf(sp);
        pr.flags.removeIf(f -> f.startsWith("promo"));
        for (String j : com.rtshop.growth.Promotion.COMBAT) {
            for (String st : new String[]{"1", "2a", "2b"}) {
                pr.active.remove(com.rtshop.growth.Promotion.questId(j, st));
                pr.completed.remove(com.rtshop.growth.Promotion.questId(j, st));
            }
        }
        com.rtshop.quest.QuestData.get(sp.server).setDirty();
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            dim430Before = mc.level.dimension().location().toString();
            onServer(mc, sp -> {
                com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(sp);
                jobs430Before = new String[]{e.combat, e.life};
                ch2Before430 = com.rtshop.quest.QuestManager.hasFlag(sp, "story_ch2_done");
                com.rtshop.growth.Promotion.trialAnywhereForTest = true;
            });
            waitTicks(5);
        });
        for (String[] t : TRIALS_430) {
            String job = t[0], label = t[1];
            add(mc -> {
                onServer(mc, sp -> {
                    job410(sp, "combat", job);
                    clearPromo430(sp);
                    com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", true);
                    com.rtshop.growth.Promotion.Result took = com.rtshop.growth.Promotion.take(sp, job, "1");
                    String id = com.rtshop.growth.Promotion.questId(job, "1");
                    int[] pg = com.rtshop.quest.QuestManager.progressOf(sp, id);
                    com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestManager.loaded().quests.get(id);
                    if (pg != null && q != null) pg[0] = q.objectives.get(0).count;
                    net.minecraft.world.item.Item mat = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                            new net.minecraft.resources.ResourceLocation(com.rtshop.growth.Promotion.materials(1).get(0)));
                    sp.getInventory().add(new ItemStack(mat, 1));
                    com.rtshop.growth.Promotion.Result in = com.rtshop.growth.Promotion.trial(sp, job);
                    trial430 = took.code() + " / " + in.code();
                });
                waitTicks(60);
            });
            add(mc -> {
                String dim = mc.level.dimension().location().toString();
                boolean in = dim.equals("rtshop:memory") && TrialHud.on() && label.equals(TrialHud.labelForTest());
                check("4.3.0 the " + job + "'s Trial Gate opens the Void Arena in the memory world, and the trial display counts its own skill (" + label + ")", in,
                        dim + " · hud " + TrialHud.on() + " " + TrialHud.labelForTest() + " · " + trial430);
                onServer(mc, sp -> {
                    com.rtshop.growth.TrialRoom.Session s = com.rtshop.growth.TrialRoom.of(sp);
                    net.minecraft.world.entity.LivingEntity m = s == null ? null : com.rtshop.growth.TrialRoom.masterForTest(sp.server, s);
                    if (s != null) s.phaseEnd = com.rtshop.growth.TrialRoom.nowForTest() + 400;   // 사진을 찍는 동안 큰 행동 없이
                    trial430 = s == null ? "no session" : "stage " + s.stage + " · master " + (m == null ? "-" : m.getType().getDescriptionId() + " " + m.getMaxHealth())
                            + " · hand " + sp.getMainHandItem().getItem();
                });
                switch (job) {
                    case "warrior" -> TrialHud.showKindForTest(job, label, 0, 0, 1, 4, -1F, -1F, -1);
                    case "tank" -> TrialHud.showKindForTest(job, label, 1, 7, 1, -1, -1F, -1F, 1);
                    case "archer" -> TrialHud.showKindForTest(job, label, 1, 9, 2, -1, -1F, -1F, -1);
                    default -> TrialHud.showKindForTest(job, label, 0, 0, 1, -1, 0.55F, 0.42F, -1);
                }
                waitTicks(4);
            });
            add(mc -> {
                shot(mc, "430_trial_" + job);
                check("4.3.0 the " + job + " trial stands on the server with its master and trial gear", trial430.startsWith("stage 1") && !trial430.contains("master -"), trial430);
                TrialHud.hideForTest();
                onServer(mc, sp -> com.rtshop.growth.TrialRoom.leave(sp));
                waitTicks(40);
            });
            add(mc -> {
                String dim = mc.level.dimension().location().toString();
                check("4.3.0 leaving the " + job + " trial brings the player back (display off)", dim.equals(dim430Before) && !TrialHud.on(), dim + " (was " + dim430Before + ") · hud " + TrialHud.on());
                waitTicks(3);
            });
        }
        // 센티넬 「강철 성벽」: 방패를 든 채 걸어도 느려지지 않음 (클라이언트가 입력을 5배로 — 바닐라가 뒤에 0.2배), 가디언은 그대로
        add(mc -> {
            onServer(mc, sp -> {
                off430Before = sp.getOffhandItem().copy();
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            });
            waitTicks(5);
        });
        add(mc -> {
            String was = ClientGrowth.promo;
            // 왼손의 방패: 서버가 넣은 것이 아직 오지 않았으면 (모드팩은 느림 — 첫 판) 화면 쪽에도 넣는다 (나중에 서버가 다시 맞춤)
            if (!mc.player.getOffhandItem().is(Items.SHIELD)) mc.player.getInventory().offhand.set(0, new ItemStack(Items.SHIELD));
            boolean shield = mc.player.getOffhandItem().is(Items.SHIELD);
            mc.player.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            ClientGrowth.promo = PromoClient.SENTINEL;
            int s0 = PromoClient.steadyForTest;
            net.minecraft.client.player.Input a = new net.minecraft.client.player.Input();
            a.forwardImpulse = 1F;
            a.leftImpulse = 0.5F;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.MovementInputUpdateEvent(mc.player, a));
            ClientGrowth.promo = "tank.1";
            net.minecraft.client.player.Input b = new net.minecraft.client.player.Input();
            b.forwardImpulse = 1F;
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.MovementInputUpdateEvent(mc.player, b));
            mc.player.stopUsingItem();
            ClientGrowth.promo = was;
            check("4.3.0 a Sentinel keeps full walking speed with a raised shield (the client lifts the input to undo the vanilla slowdown); a Guardian slows as usual",
                    shield && PromoClient.steadyForTest == s0 + 1 && Math.abs(a.forwardImpulse - 5F) < 1e-4 && Math.abs(a.leftImpulse - 2.5F) < 1e-4 && Math.abs(b.forwardImpulse - 1F) < 1e-4,
                    "shield " + shield + " · steady " + (PromoClient.steadyForTest - s0) + " · sentinel " + a.forwardImpulse + "/" + a.leftImpulse + " · guardian " + b.forwardImpulse);
            onServer(mc, sp -> {
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, off430Before);
                clearPromo430(sp);
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", ch2Before430);
                com.rtshop.growth.Promotion.trialAnywhereForTest = false;
                job410(sp, "combat", jobs430Before[0]);
                job410(sp, "life", jobs430Before[1]);
                com.rtshop.growth.Growth.sync(sp);
            });
            waitTicks(5);
        });
    }

    // 4.3.1: 생활 직업 Lv 30 「장인」 — 직업 화면 · 가방의 직업 딱지에 「장인 농부」 와 끝 솜씨 「풍년의 낫」
    private static volatile String[] jobs431Before = {"", ""};
    private static volatile int farmer431Before = 1;

    static {
        add(mc -> {
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(sp);
                jobs431Before = new String[]{e.combat, e.life};
                farmer431Before = com.rtshop.growth.Growth.level(sp, "farmer");
                job410(sp, "life", "farmer");
                com.rtshop.growth.Growth.setLevel(sp, "farmer", com.rtshop.growth.Growth.MAX_LEVEL);
                com.rtshop.growth.Growth.sync(sp);
                com.rtshop.job.Jobs.open(sp, -1);
            });
            waitTicks(15);
        });
        add(mc -> {
            JobScreen js = mc.screen instanceof JobScreen x ? x : null;
            if (js != null) js.selectForTest("life", "farmer");
            String life = com.rtshop.job.ClientJobCache.life;
            check("4.3.1 a Lv 30 farmer is a Master: the bag's job badge names the life job 'Master' (장인 농부)", life.contains("장인") || life.contains("Master"), life);
            waitTicks(3);
        });
        add(mc -> {
            shot(mc, "431_master_farmer");
            mc.setScreen(null);
            onServer(mc, sp -> {
                com.rtshop.growth.Growth.setLevel(sp, "farmer", farmer431Before);
                job410(sp, "combat", jobs431Before[0]);
                job410(sp, "life", jobs431Before[1]);
                com.rtshop.growth.Growth.sync(sp);
            });
            waitTicks(5);
        });
    }
    // ------------------------------------------------------------------ 4.4.0 화살의 모습 · 로켓 · 지뢰 · 꽂힌 화살 · 최초의 불꽃 1인칭 당김

    private static volatile int ffFp440, burns440, bands440, tip441, drawSnd441, loops441, sun441, cap443, efBands443, drip444, efRuns444, vanRuns444;
    private static volatile int seen451, armed451, ign451, fiz451;
    private static volatile boolean retry451;
    private static volatile String diag451 = "";
    private static volatile int retries492;
    private static volatile String clearWay492 = "-";
    private static volatile net.minecraft.client.CameraType cam440;

    private static void hold440(net.minecraft.server.level.ServerPlayer sp, ItemStack main) {
        sp.getInventory().clearContent();
        sp.getInventory().setItem(0, main);
        sp.getInventory().selected = 0;
        sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(0));
    }

    static {
        // ① 쇠뇌에 장전한 로켓 화살이 쇠뇌 그림에 보임 · 덧그림 80 (화살 스물 × 활 당김 셋 + 쇠뇌)
        add(mc -> {
            mc.setScreen(null);
            cam440 = mc.options.getCameraType();
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            onServer(mc, sp -> {
                ItemStack cb = new ItemStack(Items.CROSSBOW);
                net.minecraft.nbt.CompoundTag tag = cb.getOrCreateTag();
                tag.putBoolean("Charged", true);
                net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
                list.add(new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.ROCKET)).save(new net.minecraft.nbt.CompoundTag()));
                tag.put("ChargedProjectiles", list);
                hold440(sp, cb);
            });
            waitTicks(6);
        });
        add(mc -> {
            ItemStack cb = mc.player.getMainHandItem();
            net.minecraft.client.resources.model.BakedModel m = mc.getItemRenderer().getModel(cb, mc.level, mc.player, 0);
            boolean loaded = cb.is(Items.CROSSBOW) && BowArrowModels.overlaidForTest(m);
            check("4.4.0 bows and crossbows get an overlay picture for every effect arrow (20 arrows × the bow's three pulls and the crossbow = 80), "
                    + "and a crossbow loaded with a rocket arrow shows it", BowArrowModels.wrappedForTest == 80 && loaded,
                    BowArrowModels.wrappedForTest + " · " + cb + " · " + m.getClass().getSimpleName());
            shot(mc, "440_crossbow_rocket");
            onServer(mc, sp -> {
                hold440(sp, new ItemStack(Items.BOW));
                sp.getInventory().setItem(9, new ItemStack(com.rtshop.arrow.EffectArrows.item(com.rtshop.arrow.ArrowKind.ROCKET), 16));
                com.rtshop.arrow.ArrowPick.set(sp, "rtshop:" + com.rtshop.arrow.ArrowKind.ROCKET.itemId());
            });
            waitTicks(6);
        });
        // ② 활을 끝까지 당기면 그 화살 (로켓) 이 활에 그려짐
        add(mc -> {
            mc.options.keyUse.setDown(true);   // 쓰기 단추를 누른 채로 (놓으면 바닐라가 곧바로 쏨)
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(22);
        });
        add(mc -> {
            ItemStack bow = mc.player.getUseItem();
            net.minecraft.client.resources.model.BakedModel m = mc.getItemRenderer().getModel(bow, mc.level, mc.player, 0);
            boolean drawn = mc.player.isUsingItem() && bow.is(Items.BOW) && BowArrowModels.overlaidForTest(m);
            check("4.4.0 drawing a bow with a rocket arrow shows the rocket arrow on the bow (first person)", drawn,
                    mc.player.isUsingItem() + " · " + bow + " · " + m.getClass().getSimpleName());
            shot(mc, "440_bow_rocket_draw");
            mc.options.keyUse.setDown(false);
            mc.player.stopUsingItem();
            onServer(mc, sp -> {
                sp.stopUsingItem();
                hold440(sp, new ItemStack(Items.BOW));
                com.rtshop.quest.QuestManager.setFlag(sp, com.rtshop.arrow.FirstFlame.FLAG, true);
                com.rtshop.arrow.FirstFlame.check(sp);
                com.rtshop.arrow.ArrowPick.set(sp, com.rtshop.arrow.FirstFlame.ITEM_ID);
            });
            waitTicks(6);
        });
        // ③ 최초의 불꽃을 1인칭으로 당기면 불티가 활 쪽 화면 아래 가장자리에 (조준점 앞은 비움 — 사용자 12-09 18:05)
        add(mc -> {
            ffFp440 = FirstFlameFx.firstPersonFxForTest;
            tip441 = FirstFlameFx.tipDrawnForTest;
            drawSnd441 = FirstFlameFx.drawSoundsForTest;
            cap443 = FirstFlameFx.capturedForTest;
            drip444 = AmbientGlowParticle.CREATED[AmbientGlowParticle.Kind.DRIP.ordinal()];
            mc.options.keyUse.setDown(true);   // 쓰기 단추를 누른 채로 (놓으면 바닐라가 곧바로 쏨)
            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
            waitTicks(24);
        });
        add(mc -> {
            net.minecraft.world.phys.Vec3 tip = FirstFlameFx.lastTipForTest;
            net.minecraft.world.phys.Vec3 look = mc.player.getViewVector(1F);
            net.minecraft.world.phys.Vec3 side = new net.minecraft.world.phys.Vec3(-look.z, 0, look.x).normalize();
            net.minecraft.world.phys.Vec3 up = side.cross(look).normalize();
            double ang = tip.lengthSqr() < 1e-6 ? 0 : Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, tip.normalize().dot(look)))));
            boolean right = mc.options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            boolean corner = (right ? tip.dot(side) > 0 : tip.dot(side) < 0) && tip.dot(up) < 0;
            // 4.4.1 (사용자 12-09 18:5x 답 「라 · 빛나는 화살촉」): 1인칭에서는 화살촉만 흰 금빛으로 달아오르고 (조준점 오른쪽 아래의 작은 빛) 불티가 흘러내림
            // 4.4.3 (사용자 12-10 06:25 「진행」): 그 자리는 실제로 그려진 활 그림의 화살촉에서 잼 — 바닐라 1인칭이면 화면 시험으로 맞춘 자리와 같아야 하고,
            // 에픽 파이트가 1인칭 몸 (팔과 활) 을 그리면 그 활의 화살촉 (화면 안)
            boolean ef443 = net.minecraftforge.fml.ModList.get().isLoaded("epicfight");
            boolean captured443 = FirstFlameFx.capturedForTest > cap443;
            double calX443 = FirstFlameFx.tipFracX(mc.getWindow().getHeight() > 0 ? mc.getWindow().getWidth() / (double) mc.getWindow().getHeight() : 16.0 / 9.0, 2),
                    calY443 = -FirstFlameFx.TIP_VY / Math.tan(Math.toRadians(35.0));
            double[] at443 = FirstFlameFx.capturedAtForTest();
            boolean placed443 = ef443 ? Math.abs(at443[0]) <= 1.0 && Math.abs(at443[1]) <= 1.0
                    : Math.abs(at443[0] - (right ? calX443 : -calX443)) < 0.2 && Math.abs(at443[1] - calY443) < 0.2;
            check("4.4.1 drawing the First Flame in first person lights only the arrowhead (a small glow on the bow's arrowhead, right of the crosshair, a four-point flare at full draw) "
                            + "with sparks dripping from it, and the solar draw sound plays; 4.4.3 the glow sits on the arrowhead of the bow actually drawn "
                            + (ef443 ? "(Epic Fight draws the first-person arm and bow — measured from that bow, on screen)" : "(vanilla first person — the measured spot matches the screen-tested one)"),
                    FirstFlameFx.firstPersonFxForTest > ffFp440 && (ef443 || ang > 15 && ang < 45 && corner) && FirstFlameFx.tipDrawnForTest > tip441
                            && FirstFlameFx.drawSoundsForTest > drawSnd441 && captured443 && placed443,
                    (FirstFlameFx.firstPersonFxForTest - ffFp440) + String.format(" · %.1f° off the crosshair", ang) + " · corner " + corner + " · tip drawn "
                            + (FirstFlameFx.tipDrawnForTest - tip441) + " · draw sound " + (FirstFlameFx.drawSoundsForTest - drawSnd441)
                            + " · measured " + (FirstFlameFx.capturedForTest - cap443) + " " + FirstFlameFx.capturedWhereForTest
                            + String.format(" · vanilla spot (%.3f, %.3f)", right ? calX443 : -calX443, calY443) + (ef443 ? " · epic fight" : "")
                            + " · dripping sparks " + (AmbientGlowParticle.CREATED[AmbientGlowParticle.Kind.DRIP.ordinal()] - drip444));
            shot(mc, "441_first_flame_tip");
            mc.options.keyUse.setDown(false);
            mc.player.stopUsingItem();
            // 로켓은 화면 가운데로 하늘을 향해 (30° 위) 쏨 — 모드팩 시험에서 앞이 언덕 · 바위이거나, 화면 밖 · 블록 뒤의 개체는 그리지도 움직이지도 않는
            // 모드 (Entity Culling) 때문에 점화를 보지 못했음. 화면이 바라보는 쪽을 그대로 서버에 넘김 (서버는 고개 돌림을 한 틱 늦게 앎)
            mc.player.setXRot(-30F);
            mc.player.xRotO = -30F;
            final net.minecraft.world.phys.Vec3 aim440 = mc.player.getViewVector(1F);
            onServer(mc, sp -> {
                sp.stopUsingItem();
                com.rtshop.quest.QuestManager.setFlag(sp, com.rtshop.arrow.FirstFlame.FLAG, false);
                com.rtshop.arrow.FirstFlame.resetForTest(sp);
                com.rtshop.arrow.ArrowPick.set(sp, "");
                hold440(sp, ItemStack.EMPTY);
                holdChunks492(sp);
                // ④ 끝까지 당겨 쏜 로켓이 앞으로 날아감 · 앞 땅에 내 지뢰
                net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                net.minecraft.world.phys.Vec3 eyeLook = sp.getLookAngle();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(eyeLook.x, 0, eyeLook.z).normalize();
                net.minecraft.world.phys.Vec3 from = sp.getEyePosition().add(aim440.scale(2.0));
                net.minecraft.world.phys.Vec3 dir = aim440;
                com.rtshop.arrow.EffectArrow a = new com.rtshop.arrow.EffectArrow(sl, sp, com.rtshop.arrow.ArrowKind.ROCKET);
                a.setPos(from.x, from.y, from.z);
                a.setDeltaMovement(dir.scale(3.0));
                a.setCritArrow(true);
                a.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.CREATIVE_ONLY;
                a.getPersistentData().putBoolean("rtshop_test_arrow", true);
                sl.addFreshEntity(a);
                net.minecraft.world.phys.Vec3 at = sp.position().add(flat.scale(3.5)).add(new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x).scale(-1.2));
                int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
                com.rtshop.arrow.ArrowMine mine = new com.rtshop.arrow.ArrowMine(sl, new net.minecraft.world.phys.Vec3(at.x, gy, at.z), sp);
                mine.getPersistentData().putBoolean("rtshop_test_arrow", true);
                sl.addFreshEntity(mine);
            });
            burns440 = RocketClient.burnsForTest;
            seen451 = RocketClient.seenForTest;
            armed451 = RocketClient.armedSeenForTest;
            ign451 = com.rtshop.arrow.EffectArrow.ignitedForTest;
            fiz451 = com.rtshop.arrow.EffectArrow.fizzledForTest;
            retry451 = false;
            retries492 = 0;
            waitTicks(24);
        });
        // 모드팩처럼 서버 · 화면이 느리면 점화 소식이 늦게 닿음 — 닿을 때까지 10틱씩 더 기다림 (많아야 80틱)
        for (int i = 0; i < 8; i++) add(mc -> waitTicks(RocketClient.burnsForTest > burns440 ? 0 : 10));
        // 4.5.1: 모드팩 화면 시험에서 세 번 이어 점화를 못 봄 (4.5.0 · 4.5.1 다듬기) — 시험 세계는 보이는 거리 2 청크라, 30° 위로 쏜 로켓이 점화 (10틱 · 약 28칸 앞)
        // 전에 내가 보는 청크 밖으로 나가면 화면이 그 화살을 놓침 (서 있는 자리 · 방향에 따라). 그때의 서버 · 화면 셈을 적고, 못 봤으면 곧장 위로 한 발 더 (청크 밖으로 안 나감)
        // 4.9.2: 그래도 모드팩 화면 시험에서 걸림 (cd504e5b 두 번 · e3f443c8 한 번 — 로켓 코드는 그대로). 점검 수로 보면 ① 곧장 위가 막혀 점화 (10틱) 전에 꽂힘
        // ② 보이는 거리 2 청크에서는 화면이 개체를 가로 16칸 안에서만 받음 — 비스듬히 날면 점화 전후에 금세 벗어남 ③ 느린 화면이 몇 초씩 멈추면 불붙은 짧은 때를 놓침.
        // → 다시 쏘는 한 발은 가로로 거의 움직이지 않는 쪽 (곧장 위 → 아주 조금 비스듬히 넷 · 42칸이 막히지 않은 쪽) 으로 느리게 (0.8 — 약 10칸 위에서 점화, 3초 동안 타며 내 머리 위에 머묾),
        //   그래도 못 봤으면 두 번까지 더 쏨.
        for (int k = 0; k < 3; k++) {
            final int round = k;
            add(mc -> {
                if (round == 0) diag451 = "seen " + (RocketClient.seenForTest - seen451) + " · armed seen " + (RocketClient.armedSeenForTest - armed451)
                        + " · server ignited " + (com.rtshop.arrow.EffectArrow.ignitedForTest - ign451) + " · fizzled " + (com.rtshop.arrow.EffectArrow.fizzledForTest - fiz451);
                if (RocketClient.burnsForTest > burns440) return;
                retry451 = true;
                retries492++;
                onServer(mc, sp -> {
                    net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                    net.minecraft.world.phys.Vec3 eye = sp.getEyePosition(), up = null;
                    for (net.minecraft.world.phys.Vec3 d : List.of(new net.minecraft.world.phys.Vec3(0, 1, 0), new net.minecraft.world.phys.Vec3(0.12, 1, 0),
                            new net.minecraft.world.phys.Vec3(-0.12, 1, 0), new net.minecraft.world.phys.Vec3(0, 1, 0.12), new net.minecraft.world.phys.Vec3(0, 1, -0.12))) {
                        net.minecraft.world.phys.Vec3 u = d.normalize();
                        net.minecraft.world.phys.HitResult hit = sl.clip(new net.minecraft.world.level.ClipContext(eye.add(u.scale(1.5)), eye.add(u.scale(42.0)),
                                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, sp));
                        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                            up = u;
                            break;
                        }
                    }
                    if (up == null) up = new net.minecraft.world.phys.Vec3(0, 1, 0);
                    clearWay492 = up.y > 0.999 ? "up" : "slant";
                    net.minecraft.world.phys.Vec3 from = eye.add(up.scale(1.5));
                    com.rtshop.arrow.EffectArrow a = new com.rtshop.arrow.EffectArrow(sl, sp, com.rtshop.arrow.ArrowKind.ROCKET);
                    a.setPos(from.x, from.y, from.z);
                    a.setDeltaMovement(up.scale(0.8));
                    a.setCritArrow(true);
                    a.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.CREATIVE_ONLY;
                    a.getPersistentData().putBoolean("rtshop_test_arrow", true);
                    sl.addFreshEntity(a);
                });
                waitTicks(24);
            });
            for (int i = 0; i < 8; i++) add(mc -> waitTicks(!retry451 || RocketClient.burnsForTest > burns440 ? 0 : 10));
        }
        add(mc -> {
            check("4.4.0 a fully drawn rocket arrow ignites on the screen too (its flight sound and trail start)", RocketClient.burnsForTest > burns440,
                    (RocketClient.burnsForTest - burns440) + " · " + diag451 + (retry451 ? " · then again ×" + retries492 + " (" + clearWay492 + ", slow): seen " + (RocketClient.seenForTest - seen451)
                            + " · server ignited " + (com.rtshop.arrow.EffectArrow.ignitedForTest - ign451) + " · fizzled " + (com.rtshop.arrow.EffectArrow.fizzledForTest - fiz451) : ""));
            shot(mc, "440_rocket_mine");
            onServer(mc, sp -> {   // 4.9.2: 위로 쏜 시험 로켓이 다 탄 뒤 떨어져 사람을 맞히지 않게 (머리 위 높이까지 찾아 치움 — 지뢰는 둠)
                for (com.rtshop.arrow.EffectArrow e : sp.serverLevel().getEntitiesOfClass(com.rtshop.arrow.EffectArrow.class,
                        sp.getBoundingBox().inflate(48).expandTowards(0, 420, 0),
                        x -> x.kind() == com.rtshop.arrow.ArrowKind.ROCKET && x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
                releaseChunks492();
            });
            mc.player.setXRot(0F);
            mc.player.xRotO = 0F;
            // ⑤ 사람 몸에 꽂힌 효과 화살마다 그 화살 색 띠 (3인칭 앞에서)
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            onServer(mc, sp -> {
                sp.setArrowCount(0);
                com.rtshop.arrow.StuckArrows.reconcileForTest(sp);
                for (com.rtshop.arrow.ArrowKind k : new com.rtshop.arrow.ArrowKind[]{com.rtshop.arrow.ArrowKind.ROCKET, com.rtshop.arrow.ArrowKind.MINE,
                        com.rtshop.arrow.ArrowKind.SCATTER}) {
                    sp.setArrowCount(sp.getArrowCount() + 1);
                    com.rtshop.arrow.StuckArrows.hitForTest(sp, k);
                    com.rtshop.arrow.StuckArrows.reconcileForTest(sp);
                }
            });
            bands440 = ArrowLooks.bandsForTest;
            efBands443 = ArrowLooks.efBandsForTest;
            efRuns444 = ArrowLooks.efLayerRunsForTest;
            vanRuns444 = ArrowLooks.vanillaLayerRunsForTest;
            waitTicks(8);
        });
        // 모드팩처럼 화면이 느리면 (그림 한 장에 0.2초 넘게) 8틱 안에 띠를 그린 그림이 한 장도 없을 수 있음 (4.4.3 시험은 한 장 · 4.4.4 는 0장) — 그릴 때까지 10틱씩 (많아야 60틱 더)
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(ArrowLooks.bandsForTest > bands440 ? 0 : 10));
        add(mc -> {
            int[] k = ArrowLooks.stuckForTest(mc.player.getId());
            // 4.4.3 (사용자 12-10 06:25 「진행」): 에픽 파이트가 사람 몸을 그리면 꽂힌 화살도 그 모델의 뼈대를 따라 그 모드가 그림 — 그 화살마다 같은 색 띠를 두름.
            // 그 모드 설정의 「꽂힌 화살 최대 수」 가 0 이면 꽂힌 화살 자체를 그리지 않으므로 띠도 없음 (그때는 자료가 닿는지만 봄)
            boolean ef440 = net.minecraftforge.fml.ModList.get().isLoaded("epicfight"), drawn440 = ArrowLooks.bandsForTest > bands440;
            int efMax443 = ArrowLooks.efMaxStuckForTest(), efDrawn443 = ArrowLooks.efBandsForTest - efBands443;
            boolean efShows443 = ef440 && efMax443 > 0;
            check(ef440 ? "4.4.0 arrows stuck in a player wear a band in their effect arrow's color; 4.4.3 with Epic Fight drawing the body, the bands follow the arrows Epic Fight draws on it "
                            + (efShows443 ? "(rocket · mine · scatter, seen from the front)" : "(its setting draws no stuck arrows here, so only the band data is checked)")
                            : "4.4.0 arrows stuck in a player wear a band in their effect arrow's color (here rocket · mine · scatter, seen from the front)",
                    k != null && k.length == 3 && (ef440 ? !efShows443 || efDrawn443 > 0 : drawn440),
                    (k == null ? "none" : java.util.Arrays.toString(k)) + " · drawn " + (ArrowLooks.bandsForTest - bands440)
                            + (ef440 ? " · epic fight bands " + efDrawn443 + " · its max stuck arrows " + efMax443 + " · arrows " + mc.player.getArrowCount() : "")
                            + " · layer runs: epic fight " + (ArrowLooks.efLayerRunsForTest - efRuns444) + " · vanilla " + (ArrowLooks.vanillaLayerRunsForTest - vanRuns444)
                            + " · camera " + mc.options.getCameraType());
            shot(mc, "440_stuck_bands");
            mc.options.setCameraType(cam440 == null ? net.minecraft.client.CameraType.FIRST_PERSON : cam440);
            onServer(mc, sp -> {
                sp.setArrowCount(0);
                com.rtshop.arrow.StuckArrows.reconcileForTest(sp);
                for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(200),
                        x -> x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
            });
            waitTicks(5);
        });
    }
    // ------------------------------------------------------------------ 4.4.1 최초의 불꽃 (태양): 날아갈 때 작은 해 · 나선 · 소리, 맞을 때 충격파 고리, 낙인의 작은 해

    static {
        add(mc -> {
            mc.setScreen(null);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            loops441 = FirstFlameClient.loopsForTest;
            sun441 = FirstFlameRenderer.sunDrawnForTest;
            // 하늘을 배경으로 (20° 위) — 블록 뒤에 가려지면 그리지 않는 모드 (Entity Culling) 가 있어도 보이게. 바라보는 쪽은 화면에서 넘김
            mc.player.setXRot(-20F);
            mc.player.xRotO = -20F;
            final net.minecraft.world.phys.Vec3 look441 = mc.player.getViewVector(1F);
            onServer(mc, sp -> {
                net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look441.x, 0, look441.z).normalize();
                net.minecraft.world.phys.Vec3 right = new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x);
                net.minecraft.world.phys.Vec3 from = sp.getEyePosition().add(look441.scale(7)).add(right.scale(-3));
                com.rtshop.arrow.FirstFlameArrow a = new com.rtshop.arrow.FirstFlameArrow(sl, sp, "test-441");
                a.setPos(from.x, from.y, from.z);
                a.setDeltaMovement(right.scale(0.35));
                a.setNoGravity(true);   // 느린 화면 (모드팩) 에서도 몇 장은 그려지게 — 떨어져 땅에 닿으면 곧 손으로 돌아가 사라짐
                a.getPersistentData().putBoolean("rtshop_test_arrow", true);
                sl.addFreshEntity(a);
            });
            waitTicks(12);
        });
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(FirstFlameRenderer.sunDrawnForTest > sun441 && FirstFlameClient.loopsForTest > loops441 ? 0 : 10));
        // 4.7.0: 모드팩의 세계에서는 앞쪽 하늘에 나무 · 구조물이 있어 날자마자 막혀 손으로 돌아갈 때가 있음 (모드팩 화면 시험에서 두 번) —
        //        그때는 위를 올려다보고, 지나갈 길이 비어 있는 높이를 찾아 한 번 더 날린다
        add(mc -> {
            if (FirstFlameRenderer.sunDrawnForTest > sun441 && FirstFlameClient.loopsForTest > loops441) return;
            mc.player.setXRot(-65F);
            mc.player.xRotO = -65F;
            final net.minecraft.world.phys.Vec3 look = mc.player.getViewVector(1F);
            onServer(mc, sp -> {
                net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0, look.z).normalize();
                net.minecraft.world.phys.Vec3 right = new net.minecraft.world.phys.Vec3(-flat.z, 0, flat.x);
                net.minecraft.world.phys.Vec3 base = sp.getEyePosition().add(look.scale(8)).add(right.scale(-3));
                net.minecraft.world.phys.Vec3 from = base.add(0, 24, 0);
                for (int dy = 0; dy <= 24; dy += 2) {
                    boolean clear = true;
                    for (int k = 0; k <= 8 && clear; k++) clear = sl.getBlockState(net.minecraft.core.BlockPos.containing(base.add(0, dy, 0).add(right.scale(k)))).isAir();
                    if (clear) {
                        from = base.add(0, dy, 0);
                        break;
                    }
                }
                com.rtshop.arrow.FirstFlameArrow a = new com.rtshop.arrow.FirstFlameArrow(sl, sp, "test-441b");
                a.setPos(from.x, from.y, from.z);
                a.setDeltaMovement(right.scale(0.25));
                a.setNoGravity(true);
                a.getPersistentData().putBoolean("rtshop_test_arrow", true);
                sl.addFreshEntity(a);
            });
            waitTicks(12);
        });
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(FirstFlameRenderer.sunDrawnForTest > sun441 && FirstFlameClient.loopsForTest > loops441 ? 0 : 10));
        add(mc -> {
            check("4.4.1 a flying First Flame is drawn wrapped in a small sun with golden sparks spiralling around it, and its roaring flight sound follows it",
                    FirstFlameClient.loopsForTest > loops441 && FirstFlameRenderer.sunDrawnForTest > sun441,
                    "loops " + (FirstFlameClient.loopsForTest - loops441) + " · sun drawn " + (FirstFlameRenderer.sunDrawnForTest - sun441));
            shot(mc, "441_first_flame_flight");
            mc.player.setXRot(0F);
            mc.player.xRotO = 0F;
            onServer(mc, sp -> {
                for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntitiesOfClass(com.rtshop.arrow.FirstFlameArrow.class, sp.getBoundingBox().inflate(64),
                        x -> x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
                net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                net.minecraft.world.phys.Vec3 eyeLook = sp.getLookAngle();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(eyeLook.x, 0, eyeLook.z).normalize();
                net.minecraft.world.phys.Vec3 at = sp.position().add(flat.scale(9));
                int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
                com.rtshop.arrow.FirstFlame.impactFx(sl, new net.minecraft.world.phys.Vec3(at.x, gy, at.z));
            });
            waitTicks(4);
        });
        add(mc -> {
            shot(mc, "441_first_flame_impact");
            onServer(mc, sp -> {
                net.minecraft.server.level.ServerLevel sl = sp.serverLevel();
                net.minecraft.world.phys.Vec3 eyeLook = sp.getLookAngle();
                net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(eyeLook.x, 0, eyeLook.z).normalize();
                net.minecraft.world.phys.Vec3 at = sp.position().add(flat.scale(5));
                net.minecraft.world.entity.animal.Pig pig = net.minecraft.world.entity.EntityType.PIG.create(sl);
                if (pig != null) {
                    int gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z));
                    pig.moveTo(at.x, gy, at.z, sp.getYRot() + 180, 0);
                    pig.setNoAi(true);
                    pig.setSilent(true);
                    pig.setInvulnerable(true);
                    pig.getPersistentData().putBoolean("rtshop_test_arrow", true);
                    sl.addFreshEntity(pig);
                    com.rtshop.arrow.FirstFlame.brand(pig, sp, pig, 0F);
                }
            });
            waitTicks(10);
        });
        add(mc -> {
            shot(mc, "441_first_flame_brand");
            onServer(mc, sp -> {
                com.rtshop.arrow.FirstFlame.clearForTest();
                for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, sp.getBoundingBox().inflate(64),
                        x -> x.getPersistentData().getBoolean("rtshop_test_arrow"))) e.discard();
            });
            waitTicks(3);
        });
    }

    // 4.4.2: 직업마다 어울리는 시련 공간 (사용자 12-09 17:32 — 파이터 「거인의 대장간」 · 가디언 「성문 앞 마당」 · 헌터 「숲속 빈터」 · 소서러 「별 관측탑」) —
    // 시련에 들어가 화면 표시를 숨기고 남쪽 (시련관 쪽) · 북쪽 (문 쪽) 사진, 하늘 알갱이 (불티 · 반딧불이 · 별빛) 가 화면에 생기는지
    private static volatile String trial442 = "";
    private static volatile String[] jobs442Before = {"", ""};
    private static volatile boolean ch2Before442;
    private static volatile int glow442Before;
    private static volatile boolean gui442Before;
    /** 직업 · 테마 · 화면 알갱이 (AmbientGlowParticle.Kind 의 순번, -1 = 없음). */
    private static final String[][] TRIALS_442 = {{"warrior", "forge", "1"}, {"tank", "gate", "-1"}, {"archer", "forest", "0"}, {"mage", "observatory", "2"}};

    private static void look442(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.yRotO = yaw;
        mc.player.setYHeadRot(yaw);
        mc.player.yHeadRotO = yaw;
        mc.player.setXRot(pitch);
        mc.player.xRotO = pitch;
    }

    static {
        add(mc -> {
            mc.setScreen(null);
            gui442Before = mc.options.hideGui;
            onServer(mc, sp -> {
                com.rtshop.job.JobData.Entry e = com.rtshop.job.Jobs.entry(sp);
                jobs442Before = new String[]{e.combat, e.life};
                ch2Before442 = com.rtshop.quest.QuestManager.hasFlag(sp, "story_ch2_done");
                com.rtshop.growth.Promotion.trialAnywhereForTest = true;
            });
            waitTicks(5);
        });
        for (String[] t : TRIALS_442) {
            String job = t[0], theme = t[1];
            int glow = Integer.parseInt(t[2]);
            add(mc -> {
                onServer(mc, sp -> {
                    job410(sp, "combat", job);
                    clearPromo430(sp);
                    com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", true);
                    com.rtshop.growth.Promotion.Result took = com.rtshop.growth.Promotion.take(sp, job, "1");
                    String id = com.rtshop.growth.Promotion.questId(job, "1");
                    int[] pg = com.rtshop.quest.QuestManager.progressOf(sp, id);
                    com.rtshop.quest.QuestDef q = com.rtshop.quest.QuestManager.loaded().quests.get(id);
                    if (pg != null && q != null) pg[0] = q.objectives.get(0).count;
                    net.minecraft.world.item.Item mat = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                            new net.minecraft.resources.ResourceLocation(com.rtshop.growth.Promotion.materials(1).get(0)));
                    sp.getInventory().add(new ItemStack(mat, 1));
                    com.rtshop.growth.Promotion.Result in = com.rtshop.growth.Promotion.trial(sp, job);
                    trial442 = took.code() + " / " + in.code();
                    com.rtshop.growth.TrialRoom.Session s = com.rtshop.growth.TrialRoom.of(sp);
                    if (s != null) s.phaseEnd = com.rtshop.growth.TrialRoom.nowForTest() + 600;   // 사진을 찍는 동안 큰 행동 없이
                });
                glow442Before = glow < 0 ? 0 : AmbientGlowParticle.CREATED[glow];
                waitTicks(90);
            });
            add(mc -> {
                // 사진은 들어선 자리에서 (시련관에게 밀려났을 수 있음) — 시련관은 남쪽 끝으로
                onServer(mc, sp -> {
                    com.rtshop.growth.TrialRoom.Session s = com.rtshop.growth.TrialRoom.of(sp);
                    if (s == null) return;
                    net.minecraft.core.BlockPos c = com.rtshop.growth.TrialRoom.center(sp.server, s.slot);
                    sp.teleportTo(c.getX() + 0.5, c.getY() + 1, c.getZ() - 6.5);
                    net.minecraft.world.entity.LivingEntity m = com.rtshop.growth.TrialRoom.masterForTest(sp.server, s);
                    if (m != null) m.teleportTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 9.5);
                });
                mc.options.hideGui = true;
                look442(mc, 0F, -10F);
                waitTicks(4);
            });
            add(mc -> {
                shot(mc, "442_" + theme + "_south");
                look442(mc, 180F, -10F);
                waitTicks(3);
            });
            add(mc -> {
                shot(mc, "442_" + theme + "_north");
                mc.options.hideGui = gui442Before;
                String dim = mc.level.dimension().location().toString();
                int made = glow < 0 ? 0 : AmbientGlowParticle.CREATED[glow] - glow442Before;
                check("4.4.2 the " + job + "'s trial opens its own space (" + theme + ") in the memory world"
                                + (glow < 0 ? " (a quiet night watch — no sky glow)" : " and its sky glow appears on screen (" + AmbientGlowParticle.Kind.values()[glow].name().toLowerCase() + ")"),
                        dim.equals("rtshop:memory") && TrialHud.on() && (glow < 0 || made >= 5), dim + " · hud " + TrialHud.on() + " · glow " + made + " · " + trial442);
                onServer(mc, sp -> com.rtshop.growth.TrialRoom.leave(sp));
                waitTicks(40);
            });
        }
        add(mc -> {
            onServer(mc, sp -> {
                clearPromo430(sp);
                com.rtshop.quest.QuestManager.setFlag(sp, "story_ch2_done", ch2Before442);
                com.rtshop.growth.Promotion.trialAnywhereForTest = false;
                job410(sp, "combat", jobs442Before[0]);
                job410(sp, "life", jobs442Before[1]);
                com.rtshop.growth.Growth.sync(sp);
            });
            waitTicks(5);
        });
    }

    // ------------------------------------------------------------------ 4.5.0 5단계 이야기 (사용자 12-10 13:21 「추천대로」): 기억 고르기 · 이어지는 장면 · 창 앞의 시든 사람
    private static volatile int wrong450, chained450, options450;
    private static volatile boolean reacted450;
    private static volatile String reply450 = "";
    private static volatile boolean ch106Before450, shown450;
    private static volatile long time450 = -1;
    private static volatile float[] look450;
    private static volatile int figureId493 = -1;   // 4.9.3: 창밖의 사람 (갑옷 거치대) 의 엔티티 번호

    static {
        add(mc -> {
            mc.setScreen(null);
            DialogueScreen.autoMainForTest = false;
            wrong450 = DialogueScreen.wrongRepliesForTest;
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString("{\"npc\":\"quest_order_archivist\",\"entity\":-1,\"name\":\"기록관 이사벨\","
                    + "\"mode\":\"scene\",\"greet\":\"\",\"topics\":[],\"lines\":[\"기록관 이사벨: 둘째. 니코 씨는 어디서 왔어요?\","
                    + "\"▷ ✗폭풍 속에서 작은 배에 실려 온 아이⇒니코: 그건 네 얘기잖아. 나는 문 앞. 배는 너. ‖ 소금 곶 고아원 문 앞에 놓여 있던 아이 ‖ "
                    + "✗베스탈리아에서 태어나 바다를 건너간 아이⇒기록관 이사벨: (펜이 멈춘다. 한참.) …아니에요. 잉크가 안 붙어요.\","
                    + "\"기록관 이사벨: …붙었어요. (잉크가 종이에 스며든다.)\",\"▷ (웃는다.)\"]}").getAsJsonObject();
            DialogueScreen.open(o);
            waitTicks(10);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            if (d != null) d.skipForTest();
            options450 = d == null ? -1 : d.replyCountForTest();
            waitTicks(4);   // 4.5.1: 고르기 화면이 그려진 뒤에 찍음
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            shot(mc, "450a_memory_choice");
            boolean picked = d != null && d.replyingForTest() && d.replyWrongForTest();
            check("4.5.0 a memory question offers its answers as choices to click (three here, two of them false)", options450 == 3 && picked, options450 + " " + picked);
            waitTicks(4);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            String[] cur = d == null ? null : d.currentLineForTest();
            reacted450 = cur != null && cur[0].equals("니코") && cur[1].startsWith("그건 네 얘기");
            reply450 = cur == null ? "null" : cur[0] + ": " + cur[1];
            if (d != null) d.skipForTest();
            options450 = d == null ? -1 : d.replyCountForTest();
            waitTicks(4);   // 니코의 말이 다 나오고 남은 둘을 고르는 화면
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            shot(mc, "450b_memory_wrong");
            check("4.5.0 picking a false memory: the person it is about answers back (Nico here), then the same question comes again without that answer",
                    DialogueScreen.wrongRepliesForTest == wrong450 + 1 && reacted450 && d != null && d.replyingForTest() && options450 == 2,
                    reply450 + " · left " + options450);
            if (d != null) d.replyForTest();
            waitTicks(4);
        });
        add(mc -> {
            DialogueScreen d = mc.screen instanceof DialogueScreen x ? x : null;
            String[] cur = d == null ? null : d.currentLineForTest();
            check("4.5.0 the true memory moves the scene on", cur != null && cur[1].startsWith("…붙었어요"), cur == null ? mc.screen : cur[1]);
            if (d != null) {
                d.skipForTest();
                d.replyForTest();
            }
            waitTicks(4);
        });
        add(mc -> {
            check("4.5.0 the memory scene ends after its last reply", !(mc.screen instanceof DialogueScreen), mc.screen);
            mc.setScreen(null);
            DialogueScreen.autoMainForTest = true;
            // 이어지는 장면: 서장 제목 뒤에 「폭풍의 눈」 갑판 장면 (창은 둘 다 끝날 때까지 기다림)
            chained450 = Cinematic.chainedForTest;
            Cinematic.timeForTest = -1;
            Cinematic.play("{\"kind\":\"title\",\"chapter\":\"서장\",\"title\":\"폭풍 뒤의 부두\",\"subtitle\":\"폭풍 조사대, 베스탈리아에 닿다\",\"color\":\"E8C878\","
                    + "\"seconds\":0.6,\"closeScreen\":true,\"then\":{\"kind\":\"vision\",\"speaker\":\"폭풍의 눈 · 조사대 배 위에서\",\"color\":\"8FB8D8\",\"seconds\":30,"
                    + "\"text\":\"갑판이 크게 기운다. 폭풍의 눈이 배를 한 바퀴 돈다. 들여다보듯이, 천천히.\\n난간에 매달린 니코가 소리친다. \\\"Dev! 저기 봐, 폭풍이 우리를 보고 있어!\\\"\\n"
                    + "돛줄을 감아쥔 힐데는 대답하지 않는다. 폭풍이 아니라 당신을 보고 있다.\\n목에 건 나무 패가… 잠깐, 따뜻하다.\"}}");
            waitTicks(40);
        });
        add(mc -> {
            check("4.5.0 a scene chains into the next one (the prologue title, then the deck in the eye of the storm), and windows keep waiting through both",
                    Cinematic.chainedForTest == chained450 + 1 && "vision".equals(Cinematic.kindForTest()) && Cinematic.holdsScreens(),
                    Cinematic.chainedForTest - chained450 + " " + Cinematic.kindForTest());
            shot(mc, "450c_storm_eye");
            Cinematic.stopForTest();
            waitTicks(2);
        });
        // 창 앞의 시든 사람: 밤, 마을 — 서 있는 모습을 한 장 (자리를 못 찾으면 건너뜀)
        add(mc -> {
            look450 = null;
            shown450 = false;
            figureId493 = -1;
            onServer(mc, sp -> {
                ch106Before450 = com.rtshop.quest.QuestManager.isCompleted(sp, "story_1_06");
                time450 = sp.serverLevel().getDayTime();
                sp.serverLevel().setDayTime(18000);
                com.rtshop.quest.QuestManager.forceComplete(sp, "story_1_06");
                com.rtshop.story.WindowFigure.clearForTest(sp);
                shown450 = com.rtshop.story.WindowFigure.show(sp);
                net.minecraft.world.entity.Entity e = com.rtshop.story.WindowFigure.liveForTest(sp);
                figureId493 = e == null ? -1 : e.getId();
                if (e != null) {
                    double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ(), dy = e.getY() + 1.4 - sp.getEyeY();
                    float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
                    float pitch = (float) (-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180 / Math.PI);
                    look450 = new float[]{yaw, pitch};
                }
                sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 400, 0, false, false));
            });
            waitTicks(10);
        });
        add(mc -> {
            float[] l = look450;
            if (l != null) look442(mc, l[0], l[1]);
            waitTicks(8);
        });
        add(mc -> {
            if (look450 != null) shot(mc, "450d_window_figure");
            check("4.5.0 (picture) at night in town the withered figure stands by the lodging window, facing you (skipped when no ground was found)",
                    !shown450 || look450 != null, shown450 + " " + java.util.Arrays.toString(look450));
            String figLook = figureId493 < 0 ? null : NpcLookClient.lookOfForTest(figureId493);
            int[] figParts = NpcLookClient.partsForTest("window_mother");
            check("4.9.3 the figure at the window now wears the window person's own look (the mother from the finale, not a zombie head), drawn over the invisible stand",
                    !shown450 || ("window_mother".equals(figLook) && figParts.length == 6 && figParts[1] > 30 && NpcLookClient.GHOST_LOOKS.contains("window_mother")),
                    shown450 + " · " + figLook + " · " + java.util.Arrays.toString(figParts));
            onServer(mc, sp -> {
                com.rtshop.story.WindowFigure.clearForTest(sp);
                if (time450 >= 0) sp.serverLevel().setDayTime(time450);
                if (!ch106Before450) com.rtshop.quest.QuestManager.progressOf(sp).completed.remove("story_1_06");
                sp.removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);
            });
            waitTicks(4);
        });
    }

    // ------------------------------------------------------------------ 4.5.0 기습 습격: 보스 줄형 화면 · [합류] · 시상대 · 실제 들판 기습 한 장
    private static volatile int hud450, join450, ambushShown450;
    private static volatile boolean ambushStarted450;

    static {
        add(mc -> {
            mc.setScreen(null);
            hud450 = AmbushHud.rendersForTest;
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("on", true);
            o.addProperty("bar", true);
            o.addProperty("card", true);
            o.addProperty("kind", "field");
            o.addProperty("phase", "wave");
            o.addProperty("wave", 2);
            o.addProperty("left", 0.46);
            o.addProperty("secs", 192);
            o.addProperty("dim", mc.player.level().dimension().location().toString());
            o.addProperty("x", mc.player.getX() + 170);
            o.addProperty("z", mc.player.getZ() - 170);
            o.addProperty("place", 6);
            o.addProperty("target", "Rowan");
            o.addProperty("rank", 2);
            o.addProperty("me", 0.23);
            o.addProperty("top", "Aria_K");
            o.addProperty("topPct", 0.30);
            AmbushHud.showForTest(o);
            waitTicks(4);
        });
        // 4.5.1: 모드팩처럼 화면이 느리면 몇 틱 동안 한 장도 안 그려질 수 있음 (4.5.0 모드팩 시험에서 한 번) — 두 장 그려질 때까지 10틱씩 (많아야 60틱)
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(AmbushHud.rendersForTest > hud450 + 1 ? 0 : 10));
        add(mc -> {
            int[] btn = AmbushHud.joinButtonForTest();
            check("4.5.0 the ambush shows as a boss bar at the top (the horde's strength · wave · time left · my share and rank · 1st), with the alert card "
                    + "below it (where, how far, which way + [Join])", AmbushHud.rendersForTest > hud450 && btn != null, java.util.Arrays.toString(btn));
            shot(mc, "450e_ambush_hud");
            join450 = AmbushHud.joinsForTest;
            mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
            waitTicks(3);
        });
        add(mc -> {
            int[] btn = AmbushHud.joinButtonForTest();
            if (btn != null && mc.screen != null) mc.screen.mouseClicked(btn[0], btn[1], 0);
            boolean viaEvent = AmbushHud.joinsForTest > join450;
            if (!viaEvent && btn != null) AmbushHud.click(btn[0], btn[1]);
            check("4.5.0 with the chat open, [Join] on the alert card can be clicked (sends /rtshop ambush join)", AmbushHud.joinsForTest > join450,
                    (btn == null ? "no button" : btn[0] + "," + btn[1]) + " via event " + viaEvent);
            mc.setScreen(null);
            AmbushHud.hideForTest();
            // 시상대: 1 · 2 · 3위 + 아래 줄
            com.google.gson.JsonObject r = com.google.gson.JsonParser.parseString("{\"won\":true,\"kind\":\"field\",\"chapter\":2,\"pool\":12750,\"secs\":214,\"why\":\"\",\"rows\":["
                    + "{\"name\":\"Aria_K\",\"id\":\"" + java.util.UUID.nameUUIDFromBytes("aria".getBytes()) + "\",\"pct\":0.30,\"gold\":4510,\"chests\":2},"
                    + "{\"name\":\"" + mc.player.getGameProfile().getName() + "\",\"id\":\"" + mc.player.getUUID() + "\",\"pct\":0.23,\"gold\":3490,\"chests\":1},"
                    + "{\"name\":\"Rowan\",\"id\":\"" + java.util.UUID.nameUUIDFromBytes("rowan".getBytes()) + "\",\"pct\":0.19,\"gold\":2970,\"chests\":1},"
                    + "{\"name\":\"도토리묵\",\"id\":\"" + java.util.UUID.nameUUIDFromBytes("d".getBytes()) + "\",\"pct\":0.15,\"gold\":2310,\"chests\":0},"
                    + "{\"name\":\"민트초코\",\"id\":\"" + java.util.UUID.nameUUIDFromBytes("m".getBytes()) + "\",\"pct\":0.10,\"gold\":1600,\"chests\":0},"
                    + "{\"name\":\"Jiwoo\",\"id\":\"" + java.util.UUID.nameUUIDFromBytes("j".getBytes()) + "\",\"pct\":0.03,\"gold\":390,\"chests\":0}]}").getAsJsonObject();
            AmbushResultScreen.open(r);
            waitTicks(6);
        });
        // 4.6.0: 느린 화면에서는 6틱 안에 한 번도 그리지 못할 때가 있음 — 시상대의 모습 · 얼굴이 그려질 때까지 10틱씩 더 (많아야 80틱)
        for (int i = 0; i < 8; i++) add(mc -> waitTicks(AmbushResultScreen.figuresForTest + AmbushResultScreen.facesForTest > 0 ? 0 : 10));
        add(mc -> {
            check("4.5.0 the result is a podium: 1st in the middle, 2nd left, 3rd right (their figure, or their face when not nearby), share · Gold · chests, "
                            + "the rest in rows below", mc.screen instanceof AmbushResultScreen s && s.rowsForTest() == 6
                            && AmbushResultScreen.figuresForTest + AmbushResultScreen.facesForTest > 0,
                    mc.screen + " figures " + AmbushResultScreen.figuresForTest + " faces " + AmbushResultScreen.facesForTest);
            shot(mc, "450f_ambush_result");
            mc.setScreen(null);
            // 실제 들판 기습: 이 세계에서 한 번 (알림 1초 → 첫 파) — 모습만 찍고 바로 멈춤
            ambushStarted450 = false;
            onServer(mc, sp -> {
                com.rtshop.world.AmbushConfig c = com.rtshop.world.AmbushConfig.fresh();
                c.fieldWarnSeconds = 1;
                com.rtshop.world.AmbushConfig.setForTest(c);
                com.rtshop.world.Ambush.stop(sp.server);
                ambushStarted450 = com.rtshop.world.Ambush.start(sp.server, com.rtshop.world.Ambush.Kind.FIELD, sp) != null;
            });
            waitTicks(45);
        });
        add(mc -> {
            onServer(mc, sp -> {
                com.rtshop.world.Ambush.Horde ev = com.rtshop.world.Ambush.current();
                ambushShown450 = ev == null ? -1 : ev.mobs.size();
            });
            waitTicks(4);
        });
        add(mc -> {
            check("4.5.0 (picture) a real field ambush in this world: the horde rings the player and the boss bar shows its strength",
                    ambushStarted450 && ambushShown450 > 0 && AmbushHud.on(), ambushStarted450 + " · mobs " + ambushShown450 + " · hud " + AmbushHud.on());
            shot(mc, "450g_ambush_field");
            onServer(mc, sp -> {
                com.rtshop.world.Ambush.stop(sp.server);
                com.rtshop.world.AmbushConfig.setForTest(com.rtshop.world.AmbushConfig.fresh());
            });
            waitTicks(20);
        });
        add(mc -> {
            if (mc.screen instanceof AmbushResultScreen) mc.setScreen(null);
            waitTicks(2);
        });
    }

    // ------------------------------------------------------------------ 4.5.0 경매: 목록형 경매장 · 입찰 판 · 올리기 · 낙찰함 · 알림 쪽지 · 서버 경매 (경매대형)
    private static String lot450(long id, String item, int count, String seller, boolean mine, long start, long buyout, long price, int bids, long endsIn, String cat) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("id", id);
        o.addProperty("item", "{id:\"" + item + "\",Count:" + count + "b}");
        o.addProperty("seller", seller);
        o.addProperty("mine", mine);
        o.addProperty("top", false);
        o.addProperty("start", start);
        o.addProperty("buyout", buyout);
        o.addProperty("price", price);
        o.addProperty("bids", bids);
        o.addProperty("bidder", bids > 0 ? "Rowan" : "");
        o.addProperty("ends", 1_000_000_000_000L + endsIn);
        o.addProperty("next", price > 0 ? price + Math.max(10, (long) Math.ceil(price * 0.05)) : start);
        o.addProperty("cat", cat);
        return o.toString();
    }

    private static com.google.gson.JsonObject auctionView450() {
        String lots = String.join(",",
                lot450(1, "minecraft:diamond_sword", 1, "Rowan", false, 150000, 240000, 182000, 6, 2 * 3600_000L + 600_000L, "weapon"),
                lot450(2, "rtshop:enhance_guard_damage", 1, "도토리묵", false, 9000, 0, 12600, 9, 24 * 60_000L, "material"),
                lot450(3, "minecraft:diamond", 8, "Jiwoo", false, 8000, 14000, 9800, 2, 5 * 3600_000L, "material"),
                lot450(4, "rtshop:gacha_ticket_high", 1, "Aria_K", false, 30000, 0, 41000, 14, 100_000L, "material"),
                lot450(5, "minecraft:netherite_ingot", 2, "민트초코", false, 50000, 90000, 66000, 3, 18 * 3600_000L, "material"),
                lot450(6, "minecraft:netherite_helmet", 1, "나", true, 30000, 0, 38000, 1, 3 * 3600_000L, "armor"),
                lot450(7, "minecraft:nether_star", 1, "Rowan", false, 20000, 30000, 25500, 5, 40 * 60_000L, "material"));
        String box = "{\"i\":0,\"kind\":\"won\",\"item\":\"{id:\\\"rtshop:gacha_ticket_high\\\",Count:1b}\",\"gold\":0,\"price\":41500,\"at\":0},"
                + "{\"i\":1,\"kind\":\"sold\",\"ref\":\"{id:\\\"minecraft:diamond\\\",Count:8b}\",\"gold\":13300,\"price\":14000,\"at\":0},"
                + "{\"i\":2,\"kind\":\"expired\",\"item\":\"{id:\\\"minecraft:netherite_helmet\\\",Count:1b}\",\"gold\":0,\"price\":0,\"at\":0}";
        return com.google.gson.JsonParser.parseString("{\"tab\":\"all\",\"focus\":0,\"wallet\":58200,\"now\":1000000000000,"
                + "\"cfg\":{\"feePct\":1,\"minFee\":50,\"salePct\":5,\"max\":5,\"durations\":[1,6,24],\"buyoutMul\":1.2,\"raisePct\":5,\"minRaise\":10,\"snipe\":120,\"minStart\":10},"
                + "\"lots\":[" + lots + "],\"mineCount\":1,\"box\":[" + box + "]}").getAsJsonObject();
    }

    private static volatile int notes450;

    static {
        add(mc -> {
            mc.setScreen(null);
            AuctionScreen.receive(auctionView450().toString());
            waitTicks(4);
        });
        add(mc -> {
            AuctionScreen s = mc.screen instanceof AuctionScreen x ? x : null;
            int all = s == null ? -1 : s.rowsForTest();
            if (s != null) s.tabForTest("weapon");
            int weapons = s == null ? -1 : s.rowsForTest();
            if (s != null) s.tabForTest("mine");
            int mine = s == null ? -1 : s.rowsForTest();
            if (s != null) s.tabForTest("box");
            int box = s == null ? -1 : s.rowsForTest();
            if (s != null) s.tabForTest("all");
            check("4.5.0 the auction house is a list (item · seller · price · buyout · time left · bids) with tabs all · weapons · armor · materials · my lots · claim box",
                    s != null && all == 7 && weapons == 1 && mine == 1 && box == 3, all + "/" + weapons + "/" + mine + "/" + box);
            shot(mc, "450h_auction_list");
            if (s != null) s.selectForTest(2);
            waitTicks(3);
        });
        add(mc -> {
            AuctionScreen s = mc.screen instanceof AuctionScreen x ? x : null;
            check("4.5.0 picking a lot opens its bid panel with the least next bid filled in (current + 5%)", s != null && "13230".equals(s.bidValueForTest()),
                    s == null ? mc.screen : s.bidValueForTest());
            shot(mc, "450i_auction_bid");
            if (s != null) s.postingForTest(9);
            waitTicks(3);
        });
        add(mc -> {
            shot(mc, "450j_auction_post");
            AuctionScreen s = mc.screen instanceof AuctionScreen x ? x : null;
            if (s != null) s.tabForTest("box");
            waitTicks(3);
        });
        add(mc -> {
            shot(mc, "450k_auction_box");
            mc.setScreen(null);
            AuctionNotes.clearForTest();
            notes450 = AuctionNotes.receivedForTest;
            String[] kinds = {"outbid", "won", "sold", "expired"};
            String[] items = {"rtshop:enhance_guard_damage", "rtshop:gacha_ticket_high", "minecraft:diamond", "minecraft:netherite_helmet"};
            long[] prices = {13300, 41500, 14000, 0};
            for (int i = 3; i >= 0; i--) {
                com.google.gson.JsonObject n = new com.google.gson.JsonObject();
                n.addProperty("kind", kinds[i]);
                n.addProperty("item", "{id:\"" + items[i] + "\",Count:" + (i == 2 ? 8 : 1) + "b}");
                n.addProperty("count", i == 2 ? 8 : 1);
                n.addProperty("price", prices[i]);
                n.addProperty("other", "Rowan");
                n.addProperty("net", i == 2 ? 13300 : 0);
                n.addProperty("lot", i == 0 ? 2 : -1);
                n.addProperty("fee", 5);
                AuctionNotes.receive(n.toString());
            }
            AuctionNotes.frozenForTest = true;
            waitTicks(4);
        });
        add(mc -> {
            check("4.5.0 auction notes: outbid ([Bid again]) · won ([Claim box]) · sold (after the fee) · unsold — cards at the top right",
                    AuctionNotes.receivedForTest == notes450 + 4 && AuctionNotes.countForTest() == 4, AuctionNotes.countForTest());
            shot(mc, "450l_auction_notes");
            AuctionNotes.clearForTest();
            com.google.gson.JsonObject live = com.google.gson.JsonParser.parseString("{\"on\":true,\"idx\":3,\"total\":5,\"item\":\"{id:\\\"minecraft:nether_star\\\",Count:1b}\","
                    + "\"start\":10000,\"price\":48000,\"top\":\"Rowan\",\"topMe\":false,\"left\":18.0,\"lotSecs\":30,\"min\":50400,\"wallet\":58200,"
                    + "\"next\":[\"{id:\\\"minecraft:netherite_ingot\\\",Count:2b}\",\"{id:\\\"rtshop:gacha_ticket_high\\\",Count:1b}\"],"
                    + "\"log\":[[\"Rowan\",48000],[\"Aria_K\",47000],[\"" + mc.player.getGameProfile().getName() + "\",45000]]}").getAsJsonObject();
            mc.setScreen(null);
            AuctionStageScreen.forgetCloseForTest();
            live450 = live.toString();
            AuctionStageScreen.receive(live450);
            waitTicks(4);
        });
        add(mc -> {
            AuctionStageScreen st = mc.screen instanceof AuctionStageScreen x ? x : null;
            if (st != null) st.plusForTest();
            check("4.5.0 the server auction stage: curtain, auctioneer, the lot on its stand, price and top bidder, the countdown ring, [+1,000] [+5,000] [Custom], "
                    + "next lots and the bid log ([+1,000] never bids under the least next bid)", st != null && AuctionStageScreen.lastCommandForTest.equals("rtshop auction livebid 50400"), AuctionStageScreen.lastCommandForTest);
            shot(mc, "450m_server_auction");
            // 4.10.11 (사용자 12-19 21:02 「서버 경매 창을 중간에 닫을 수 있게 해줘.」): 닫으면 서버에 알리고, 오고 있던 상태로 다시 열리지 않는다
            int opens = AuctionStageScreen.opensForTest;
            if (st != null) st.onClose();
            boolean closed = !(mc.screen instanceof AuctionStageScreen);
            boolean told = AuctionStageScreen.lastCommandForTest.equals("rtshop auction leave");
            AuctionStageScreen.receive(live450);          // 닫은 직후에 온 상태
            boolean stays = !(mc.screen instanceof AuctionStageScreen) && AuctionStageScreen.opensForTest == opens;
            AuctionStageScreen.forgetCloseForTest();
            mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen(""));
            AuctionStageScreen.receive(live450);          // 다른 화면을 보는 중
            boolean polite = mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen;
            mc.setScreen(null);
            AuctionStageScreen.receive(live450);          // 다시 보기 (서버가 다시 보내 줌)
            boolean reopens = mc.screen instanceof AuctionStageScreen;
            // 서버가 경매를 끝내 닫을 때는 「나간다」 를 보내지 않는다
            AuctionStageScreen.lastCommandForTest = "";
            AuctionStageScreen.receive("{\"on\":false}");
            boolean ended = !(mc.screen instanceof AuctionStageScreen) && AuctionStageScreen.lastCommandForTest.isEmpty();
            check("4.10.11 the server auction window can be closed (Esc or the x): the client tells the server it left, an update already on its way does not reopen it, "
                            + "it never replaces another open screen, [Watch again] opens it again, and the server ending the auction closes it without a leave message",
                    st != null && closed && told && stays && polite && reopens && ended,
                    "closed " + closed + " · told " + told + " · stays " + stays + " · polite " + polite + " · reopens " + reopens + " · ended " + ended);
            AuctionStageScreen.forgetCloseForTest();
            mc.setScreen(null);
            waitTicks(3);
        });
    }

    // ------------------------------------------------------------------ 4.5.2 경매의 보스 재료 가려 보이기 (사용자 12-10 20:51 「가」)
    private static volatile int masked452;

    static {
        add(mc -> {
            mc.setScreen(null);
            masked452 = AuctionScreen.maskedDrawnForTest;
            // 서버가 모르는 보스의 재료를 보내는 꼴 그대로: 표를 단 종이 (개수는 그대로)
            net.minecraft.world.item.ItemStack paper = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER, 2);
            paper.setHoverName(net.minecraft.network.chat.Component.literal("??? 알 수 없는 보스의 재료"));
            paper.getOrCreateTag().putBoolean(com.rtshop.auction.AuctionSpoil.TAG, true);
            com.google.gson.JsonObject v = auctionView450();
            com.google.gson.JsonObject m = com.google.gson.JsonParser.parseString(lot450(8, "minecraft:paper", 2, "Rowan", false, 8000, 0, 0, 0, 3600_000L, "material")).getAsJsonObject();
            m.addProperty("item", paper.save(new net.minecraft.nbt.CompoundTag()).toString());
            v.getAsJsonArray("lots").add(m);
            AuctionScreen.receive(v.toString());
            waitTicks(4);
        });
        add(mc -> {
            AuctionScreen s = mc.screen instanceof AuctionScreen x ? x : null;
            if (s != null) s.selectForTest(8);
            waitTicks(2);
        });
        // 모드팩처럼 화면이 느리면 몇 틱 동안 한 장도 안 그려질 수 있음 — 물음표가 몇 번 그려질 때까지 10틱씩 (많아야 60틱)
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(AuctionScreen.maskedDrawnForTest > masked452 + 2 ? 0 : 10));
        add(mc -> {
            int drawn = AuctionScreen.maskedDrawnForTest - masked452;
            check("4.5.2 a boss material the player has not fought or beaten comes as '??? An unknown boss's material' and is drawn as a question mark "
                    + "in the auction list and in its bid panel (never the real icon)", mc.screen instanceof AuctionScreen && drawn >= 2, drawn + " question marks drawn");
            shot(mc, "452a_auction_masked");
            mc.setScreen(null);
            waitTicks(2);
        });
    }

    // ------------------------------------------------------------------ 4.5.1 경매 알림을 작게 · 설정 (사용자 12-10 16:40): HUD 편집 창의 「경매 알림」
    private static volatile Object[] keep451;
    private static volatile int previews451;

    static {
        add(mc -> {
            ClientConfig c = ClientConfig.get();
            keep451 = new Object[]{c.auctionNotesEnabled, c.auctionNotesX, c.auctionNotesY, c.auctionNotesSize, c.auctionNotesSeconds};
            c.resetAuctionNotes();
            AuctionNotes.clearForTest();
            HudEditScreen s = new HudEditScreen();
            mc.setScreen(s);
            s.select(HudEditScreen.AUCTION);
            previews451 = AuctionNotes.previewsForTest;
            waitTicks(4);
        });
        for (int i = 0; i < 6; i++) add(mc -> waitTicks(AuctionNotes.previewsForTest > previews451 + 1 ? 0 : 10));
        add(mc -> {
            ClientConfig c = ClientConfig.get();
            HudEditScreen s = mc.screen instanceof HudEditScreen x ? x : null;
            shot(mc, "451a_auction_notes_edit");
            int w = mc.getWindow().getGuiScaledWidth();
            int[] small = s == null ? null : s.auctionBoundsForTest();
            boolean drawn = AuctionNotes.previewsForTest > previews451;
            if (s != null) {
                s.scaleForTest(1.1);     // 크게 한 칸: 작게 → 보통
                s.clickRow2ForTest(1);   // 보이는 시간 6 → 10초
            }
            int[] mid = s == null ? null : s.auctionBoundsForTest();
            boolean sized = small != null && mid != null && mid[2] > small[2] && mid[3] > small[3] && c.auctionNotesSize == 1 && c.auctionNotesSeconds == 10;
            boolean corner = small != null && small[0] + small[2] <= w - 4 && small[1] <= 8 && small[2] <= 170 && small[3] <= 30;
            if (s != null) s.clickRow2ForTest(0);   // 숨김
            boolean hidden = !c.auctionNotesEnabled;
            int before = AuctionNotes.countForTest(), got = AuctionNotes.receivedForTest;
            AuctionNotes.receive("{\"kind\":\"won\",\"item\":\"{id:\\\"minecraft:diamond\\\",Count:1b}\",\"count\":1,\"price\":100,\"other\":\"Rowan\",\"net\":0,\"lot\":-1,\"fee\":5}");
            boolean chatOnly = AuctionNotes.receivedForTest == got + 1 && AuctionNotes.countForTest() == before;
            check("4.5.1 auction notes are small one-line cards (top right by default) and the HUD editor has them: shown / hidden (hidden = the chat line only), "
                            + "three sizes, drag to move, shown for 3 · 6 · 10 · 20 s",
                    s != null && drawn && sized && corner && hidden && chatOnly,
                    java.util.Arrays.toString(small) + " → " + java.util.Arrays.toString(mid) + " · size " + c.auctionNotesSize + " · " + c.auctionNotesSeconds + " s · hidden "
                            + hidden + " · chat only " + chatOnly + " · preview " + drawn);
            Object[] k = keep451;
            if (k != null) {
                c.auctionNotesEnabled = (Boolean) k[0];
                c.auctionNotesX = (Double) k[1];
                c.auctionNotesY = (Double) k[2];
                c.auctionNotesSize = (Integer) k[3];
                c.auctionNotesSeconds = (Integer) k[4];
                c.clampAuctionNotes();
            }
            mc.setScreen(null);
            AuctionNotes.clearForTest();
            waitTicks(3);
        });
    }

    // ------------------------------------------------------------------ 4.6.0 2장 다시 쓰기: 심연의 기억 장면 끝에 울리는 창가 그림자의 가락 (그 사람의 화면에서만)
    static {
        add(mc -> {
            Cinematic.stopForTest();
            int n0 = Cinematic.tuneNotesForTest;
            Cinematic.timeForTest = 0F;
            Cinematic.play("{\"kind\":\"vision\",\"text\":\"t\",\"seconds\":8.5,\"tune\":\"window\",\"tuneAt\":3.6}");
            Cinematic.tuneTickForTest();
            int early = Cinematic.tuneNotesForTest - n0;    // 3.6초 전에는 조용히
            Cinematic.timeForTest = 3.7F;
            Cinematic.tuneTickForTest();
            int first = Cinematic.tuneNotesForTest - n0;    // 첫 음
            Cinematic.timeForTest = 6.0F;
            Cinematic.tuneTickForTest();
            int all = Cinematic.tuneNotesForTest - n0;      // 여섯 음 모두 (0.3초마다)
            Cinematic.timeForTest = 7.5F;
            Cinematic.tuneTickForTest();
            int after = Cinematic.tuneNotesForTest - n0;    // 한 번만
            Cinematic.play("{\"kind\":\"vision\",\"text\":\"t\",\"seconds\":4}");
            Cinematic.timeForTest = 3.9F;
            Cinematic.tuneTickForTest();
            int plain = Cinematic.tuneNotesForTest - n0;    // 가락이 없는 장면은 그대로
            Cinematic.stopForTest();
            Cinematic.timeForTest = -1;
            int len = com.rtshop.story.Tunes.WINDOW.length;
            check("4.6.0 the Abyss's memory ends on the window figure's tune: six harp notes, one every 0.3 s from the scene's 'tuneAt' second, played once "
                            + "and only on that player's screen; scenes without a tune stay silent",
                    early == 0 && first == 1 && all == len && after == len && plain == len && len == 6,
                    early + "/" + first + "/" + all + "/" + after + "/" + plain + " of " + len);
        });
    }

    // ------------------------------------------------------------------ 4.9.0 · 4.9.1 종장 「마중」: 폭풍의 눈 (그 사람의 화면에서만 비 · 천둥 → 고요, 끝나면 날씨를 돌려놓음) · 끝음을 올린 가락 (일곱 음)
    static {
        add(mc -> {
            Cinematic.stopForTest();
            net.minecraft.client.multiplayer.ClientLevel lv = mc.level;
            float rain0 = lv == null ? -1F : lv.getRainLevel(1F), thunder0 = lv == null ? -1F : lv.getThunderLevel(1F);
            int f0 = Cinematic.stormFlashesForTest, r0 = Cinematic.weatherRestoredForTest, n0 = Cinematic.tuneNotesForTest;
            Cinematic.timeForTest = 0F;
            Cinematic.play("{\"kind\":\"vision\",\"text\":\"t\",\"seconds\":13,\"weather\":\"storm_eye\",\"tune\":\"window_full\",\"tuneAt\":7.5}");
            boolean on = Cinematic.weatherOnForTest();
            Cinematic.timeForTest = 2.5F;
            Cinematic.weatherTickForTest();
            float stormRain = lv == null ? -1F : lv.getRainLevel(1F), stormThunder = lv == null ? -1F : lv.getThunderLevel(1F);
            int early = Cinematic.stormFlashesForTest - f0;            // 몰려오는 동안 번개 (0.9 · 2.3 초)
            Cinematic.timeForTest = 13F * 0.45F + 1.6F;
            Cinematic.weatherTickForTest();
            float eyeRain = lv == null ? -1F : lv.getRainLevel(1F), eyeThunder = lv == null ? -1F : lv.getThunderLevel(1F);
            int flashes = Cinematic.stormFlashesForTest - f0;          // 눈 안에서는 더 치지 않음 (넷 모두 눈 앞)
            Cinematic.timeForTest = 10F;
            Cinematic.tuneTickForTest();
            int notes = Cinematic.tuneNotesForTest - n0;               // 일곱 음 모두
            Cinematic.timeForTest = 13.5F;
            Cinematic.weatherTickForTest();                            // 장면이 끝나면 날씨를 돌려놓는다
            boolean off = !Cinematic.weatherOnForTest();
            float rain1 = lv == null ? -2F : lv.getRainLevel(1F), thunder1 = lv == null ? -2F : lv.getThunderLevel(1F);
            int restored = Cinematic.weatherRestoredForTest - r0;
            Cinematic.play("{\"kind\":\"vision\",\"text\":\"t\",\"seconds\":4}");
            boolean plain = !Cinematic.weatherOnForTest();             // 날씨가 없는 장면은 그대로
            Cinematic.stopForTest();
            Cinematic.timeForTest = -1;
            check("4.9.0 the eye of the storm on the cape: rain and thunder roll in on that player's screen only, the sky flashes, then it falls calm inside the eye; "
                            + "when the scene ends the weather is put back exactly; the tune plays its six notes and the raised seventh",
                    lv != null && on && stormRain > 0.9F && stormThunder > 0.9F && early >= 1 && eyeRain < 0.05F && eyeThunder < 0.05F && flashes == 4
                            && notes == 7 && off && restored >= 1 && Math.abs(rain1 - rain0) < 0.001F && Math.abs(thunder1 - thunder0) < 0.001F && plain,
                    on + " storm " + stormRain + "/" + stormThunder + " flash " + early + "/" + flashes + " eye " + eyeRain + "/" + eyeThunder + " notes " + notes
                            + " restored " + off + "/" + restored + " " + rain0 + ">" + rain1 + " " + thunder0 + ">" + thunder1 + " plain " + plain);
        });
    }

    // ------------------------------------------------------------------ 4.9.2 니코 · 힐데 새 모습 (12-11 저녁 「새로 추천해줘」 → 니코 2 조사대 막내 · 힐데 1 전령 기사의 외투)
    static {
        add(mc -> {
            int[] nico = NpcLookClient.partsForTest("nico"), lea = NpcLookClient.partsForTest("lea");
            int nq = NpcLookClient.quadsForTest("nico"), lq = NpcLookClient.quadsForTest("lea");
            check("4.9.2 Nico and Lea load their new looks on the client: head, both arms and both legs are their own parts (both walk with moving legs now), "
                            + "and each stays under 400 pieces",
                    nico.length == 6 && lea.length == 6 && nico[1] > 30 && lea[1] > 30 && nico[2] > 0 && nico[3] > 0 && lea[2] > 0 && lea[3] > 0
                            && nico[4] > 0 && nico[5] > 0 && lea[4] > 0 && lea[5] > 0 && nq > 150 && nq < 400 && lq > 150 && lq < 400,
                    "nico " + java.util.Arrays.toString(nico) + "=" + nq + " lea " + java.util.Arrays.toString(lea) + "=" + lq);
        });
    }

    // ------------------------------------------------------------------ 4.9.5 「다시 쓴 연대기」 (12-12 14:22 「변경된 스토리를 알려 주면」 — 시안 나 화면) · 대화 띠 (14:50 시안 나)
    private static int recapDraws, recapPortraits;

    static {
        add(mc -> {
            recapDraws = RecapScreen.drawsForTest;
            recapPortraits = RecapScreen.portraitsForTest;
            RecapScreen.open(false, true, java.util.List.of("c1", "c2", "c3", "c4", "c5"), new int[]{3, 2, 1, 0, 0});
            waitTicks(12);
        });
        add(mc -> {
            boolean shown = mc.screen instanceof RecapScreen rs && rs.selectedForTest() == 0;
            int draws = RecapScreen.drawsForTest - recapDraws, portraits = RecapScreen.portraitsForTest - recapPortraits;
            check("4.9.5 \"The Chronicle, Rewritten\" opens on the first chapter played in the old version, with its rewritten story and Nico's and Hilde's faces on the cards",
                    shown && draws > 0 && portraits > 0, "shown=" + shown + " draws " + draws + " portraits " + portraits);
            shot(mc, "495_recap");
            mc.setScreen(null);
            // 자동으로 열 때 다른 창이 열려 있으면 그 창이 닫힌 뒤에 연다
            if (mc.player != null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            RecapScreen.open(true, true, java.util.List.of("c1", "c2", "c3", "c4", "c5"), new int[]{3, 0, 0, 0, 0});
            waitTicks(5);
        });
        add(mc -> {
            boolean waited = !(mc.screen instanceof RecapScreen);
            mc.setScreen(null);
            check("(info) 4.9.5 the automatic chronicle waits while another window is open", true, "waited=" + waited);
            waitTicks(5);
        });
        add(mc -> {
            boolean opened = mc.screen instanceof RecapScreen;
            check("4.9.5 the automatic chronicle waits while another window is open and opens once it is closed", opened, "opened=" + opened);
            mc.setScreen(null);
            waitTicks(5);
        });
    }

    // ------------------------------------------------------------------ 4.10.0 방패 막기와 가드 · 패링의 키 나누기 (사용자 12-13 12:18)
    // Epic Fight 는 방패를 들면 가드 요청을 보내지 않는다 → 가드 키가 「사용」 과 다른 키일 때만 RT Shop 이 그 제한을 푼다 (GuardSplit · EfGuardShieldMixin).
    private static ItemStack gsMain = ItemStack.EMPTY, gsOff = ItemStack.EMPTY;
    private static Object gsOldServerSkill, gsOldClientSkill;
    private static com.mojang.blaze3d.platform.InputConstants.Key gsOldKey;
    private static int gsAllowed0, gsBlocked0;
    private static boolean gsReady, gsLifted, gsGuarding, gsShieldDown, gsServerGuard, gsModeOk;
    private static String gsNote = "";

    /** Epic Fight 의 그 사람 것 (서버 · 화면 어느 쪽이든) 가드 칸. 없으면 null. */
    private static Object gsContainer(net.minecraft.world.entity.Entity player, String patchClass) throws Exception {
        Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
        Object patch = caps.getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class).invoke(null, player, Class.forName(patchClass));
        if (patch == null) return null;
        Class<?> slot = Class.forName("yesman.epicfight.skill.SkillSlot");
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object guard = Enum.valueOf((Class<Enum>) Class.forName("yesman.epicfight.skill.SkillSlots"), "GUARD");
        return patch.getClass().getMethod("getSkill", slot).invoke(patch, guard);
    }

    private static Object gsPatch(net.minecraft.world.entity.Entity player, String patchClass) throws Exception {
        Class<?> caps = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
        return caps.getMethod("getEntityPatch", net.minecraft.world.entity.Entity.class, Class.class).invoke(null, player, Class.forName(patchClass));
    }

    private static Object gsSetSkill(Object container, Object skill) throws Exception {
        Object old = container.getClass().getMethod("getSkill").invoke(container);
        container.getClass().getMethod("setSkill", Class.forName("yesman.epicfight.skill.Skill")).invoke(container, skill);
        return old;
    }

    private static boolean gsActivated(Object container) {
        try {
            return container != null && (Boolean) container.getClass().getMethod("isActivated").invoke(container);
        } catch (Throwable t) {
            return false;
        }
    }

    static {
        add(mc -> {
            gsReady = false;
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            if (mc.screen != null) mc.setScreen(null);
            onServer(mc, sp -> {
                gsMain = sp.getMainHandItem().copy();
                gsOff = sp.getOffhandItem().copy();
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                sp.inventoryMenu.broadcastChanges();
                try {
                    Object c = gsContainer(sp, "yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                    Object guard = Class.forName("yesman.epicfight.gameasset.EpicFightSkills").getField("GUARD").get(null);
                    if (c != null && guard != null) gsOldServerSkill = gsSetSkill(c, guard);
                } catch (Throwable t) {
                    gsNote += " server skill: " + t;
                }
            });
            waitTicks(20);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            try {
                // 화면 쪽에도 손에 든 것 · 가드 스킬을 맞춘다 (모드팩은 서버의 것이 늦게 올 수 있다)
                if (!mc.player.getMainHandItem().is(Items.IRON_SWORD)) mc.player.getInventory().items.set(mc.player.getInventory().selected, new ItemStack(Items.IRON_SWORD));
                if (!mc.player.getOffhandItem().is(Items.SHIELD)) mc.player.getInventory().offhand.set(0, new ItemStack(Items.SHIELD));
                Object c = gsContainer(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                Object guard = Class.forName("yesman.epicfight.gameasset.EpicFightSkills").getField("GUARD").get(null);
                if (c != null && guard != null) gsOldClientSkill = gsSetSkill(c, guard);
                Object patch = gsPatch(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                patch.getClass().getMethod("toEpicFightMode", boolean.class).invoke(patch, true);
                gsModeOk = (Boolean) patch.getClass().getMethod("isEpicFightMode").invoke(patch);
                // 가드 키를 G 로 (「사용」 = 오른쪽 클릭과 다른 키)
                net.minecraft.client.KeyMapping g = GuardSplit.guardKey();
                gsOldKey = g.getKey();
                g.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(org.lwjgl.glfw.GLFW.GLFW_KEY_G));
                net.minecraft.client.KeyMapping.resetMapping();
                gsAllowed0 = GuardSplit.allowedForTest;
                gsReady = c != null && guard != null;
                g.setDown(true);
            } catch (Throwable t) {
                gsNote += " client setup: " + t;
            }
            waitTicks(8);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            try {
                gsLifted = GuardSplit.allowedForTest > gsAllowed0;
                Object c = gsContainer(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                Object patch = gsPatch(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                boolean holding = (Boolean) patch.getClass().getMethod("isHoldingAny").invoke(patch);
                gsGuarding = holding || gsActivated(c);
                gsShieldDown = !mc.player.isUsingItem();   // 가드 키만으로는 방패를 들지 않는다
                onServer(mc, sp -> {
                    try {
                        Object sc = gsContainer(sp, "yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                        Object spatch = gsPatch(sp, "yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                        gsServerGuard = gsActivated(sc) || (Boolean) spatch.getClass().getMethod("isHoldingAny").invoke(spatch);
                    } catch (Throwable t) {
                        gsNote += " server read: " + t;
                    }
                });
            } catch (Throwable t) {
                gsNote += " client read: " + t;
            }
            waitTicks(6);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            GuardSplit.guardKey().setDown(false);
            check("4.10.0 with the Epic Fight guard key moved off the Use key, holding a shield no longer stops the weapon guard: the guard key alone starts the guard "
                            + "(RT Shop lifts Epic Fight's shield check) and does not raise the shield",
                    gsModeOk && gsLifted && gsShieldDown && (!gsReady || gsGuarding),
                    "battle mode " + gsModeOk + " · lifted " + gsLifted + " · guarding client " + gsGuarding + " server " + gsServerGuard + " · shield stays down " + gsShieldDown
                            + " · skill set " + gsReady + gsNote);
            // 「사용」 키만: 방패 막기 (바닐라) — Epic Fight 가드는 아님
            mc.options.keyUse.setDown(true);
            waitTicks(8);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            boolean blocking = mc.player.isUsingItem() && mc.player.getUseItem().is(Items.SHIELD);
            mc.options.keyUse.setDown(false);
            check("(info) 4.10.0 the Use key alone still raises the shield (vanilla block) while the guard key is elsewhere", true, "blocking " + blocking);
            // 두 키가 같으면 (기본: 둘 다 오른쪽 클릭) Epic Fight 그대로 — 방패를 들면 가드를 보내지 않는다
            net.minecraft.client.KeyMapping g = GuardSplit.guardKey();
            if (gsOldKey != null) g.setKey(gsOldKey);
            g.setKey(mc.options.keyUse.getKey());
            net.minecraft.client.KeyMapping.resetMapping();
            gsAllowed0 = GuardSplit.allowedForTest;
            gsBlocked0 = GuardSplit.blockedForTest;
            g.setDown(true);
            waitTicks(6);
        });
        add(mc -> {
            if (!net.minecraftforge.fml.ModList.get().isLoaded("epicfight") || GuardSplit.guardKey() == null) return;
            net.minecraft.client.KeyMapping g = GuardSplit.guardKey();
            g.setDown(false);
            boolean same = GuardSplit.allowedForTest == gsAllowed0 && GuardSplit.blockedForTest > gsBlocked0;
            check("4.10.0 with the guard key on the same key as Use (the default) nothing changes: Epic Fight still leaves a held shield to the vanilla block",
                    same, "lifted " + (GuardSplit.allowedForTest - gsAllowed0) + " · left to the shield " + (GuardSplit.blockedForTest - gsBlocked0));
            if (gsOldKey != null) g.setKey(gsOldKey);
            net.minecraft.client.KeyMapping.resetMapping();
            try {
                Object c = gsContainer(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                if (c != null) gsSetSkill(c, gsOldClientSkill);
            } catch (Throwable ignored) {
            }
            onServer(mc, sp -> {
                try {
                    Object sc = gsContainer(sp, "yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch");
                    if (sc != null) gsSetSkill(sc, gsOldServerSkill);
                } catch (Throwable ignored) {
                }
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, gsMain);
                sp.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, gsOff);
                sp.inventoryMenu.broadcastChanges();
            });
            waitTicks(10);
        });
        // ------------------------------------------------------------------ 4.10.8 Armor Model API 의 갑옷 (RPG Series) 을 Epic Fight 전투 모드에서
        // 사용자 12-18 19:56 「모드 갑옷의 텍스처가 깨져서 보라색/검은색 사각형으로 보이는 문제를 해결해줘.」
        add(mc -> {
            ga4108 = geoArmorReady();
            if (!ga4108) return;
            ga4108Models = GeoArmorBridge.modelsGiven;
            onServer(mc, sp -> {
                for (int i = 0; i < 4; i++) {
                    net.minecraft.world.entity.EquipmentSlot slot = GA_SLOTS[i];
                    ga4108Old[i] = sp.getItemBySlot(slot).copy();
                    sp.setItemSlot(slot, new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("paladins", GA_ITEMS[i]))));
                }
                sp.inventoryMenu.broadcastChanges();
            });
            try {
                Object patch = gsPatch(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                if (patch != null) {
                    ga4108WasFight = (Boolean) patch.getClass().getMethod("isEpicFightMode").invoke(patch);
                    patch.getClass().getMethod("toEpicFightMode", boolean.class).invoke(patch, true);
                }
            } catch (Throwable t) {
                com.rtshop.RtShop.LOGGER.warn("[rtshop-clienttest] 4.10.8 Epic Fight mode: {}", t.toString());
            }
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            waitTicks(60);
        });
        add(mc -> {
            if (!ga4108) return;
            shot(mc, "4108_geo_armor_epic_fight");
            ItemStack chest = mc.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
            String model = "?", texture = "?", mesh = "?";
            boolean modelOk = false, textureOk = false, baked = false, noVanillaPath = false;
            try {
                net.minecraft.client.model.HumanoidModel<net.minecraft.world.entity.LivingEntity> plain =
                        new net.minecraft.client.model.HumanoidModel<>(mc.getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_INNER_ARMOR));
                Object m = net.minecraftforge.client.ForgeHooksClient.getArmorModel(mc.player, chest, net.minecraft.world.entity.EquipmentSlot.CHEST, plain);
                model = m == null ? "null" : m.getClass().getSimpleName();
                modelOk = m != null && m != plain && model.equals("GeoArmorModel");
                texture = net.minecraftforge.client.ForgeHooksClient.getArmorTexture(mc.player, chest, "paladins:textures/models/armor/netherite_prior_robe_layer_1.png",
                        net.minecraft.world.entity.EquipmentSlot.CHEST, null);
                textureOk = texture != null && texture.startsWith("paladins:textures/armor/")
                        && mc.getResourceManager().getResource(new net.minecraft.resources.ResourceLocation(texture)).isPresent();
                // Epic Fight 가 이 갑옷을 제 뼈대의 모형으로 구워 두었는가 (전투 모드로 그리는 동안)
                Object cached = Class.forName("yesman.epicfight.client.renderer.patched.layer.WearableItemLayer").getMethod("getCachedModel", net.minecraft.world.item.Item.class)
                        .invoke(null, chest.getItem());
                mesh = cached == null ? "none" : cached.getClass().getSimpleName();
                baked = cached != null;
                // 없는 그림 (바닐라 모양의 자리) 을 아무도 찾지 않았다
                noVanillaPath = mc.getTextureManager().getTexture(new net.minecraft.resources.ResourceLocation("paladins", "textures/models/armor/netherite_prior_robe_layer_1.png"), null) == null;
            } catch (Throwable t) {
                mesh = t.toString();
            }
            int asked = GeoArmorBridge.modelsGiven - ga4108Models;
            check("4.10.8 an RPG Series robe (Armor Model API) worn in Epic Fight's battle mode is drawn from its own 3D model and texture: Forge's armor hooks answer with the robe's model and "
                            + "texture, Epic Fight bakes it for its skeleton, and the missing vanilla-style texture is never asked for",
                    modelOk && textureOk && baked && asked > 0 && noVanillaPath,
                    "model " + model + " · texture " + texture + " · Epic Fight mesh " + mesh + " · asked " + asked + " · vanilla path untouched " + noVanillaPath);
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            try {
                Object patch = gsPatch(mc.player, "yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch");
                if (patch != null && !ga4108WasFight) patch.getClass().getMethod("toVanillaMode", boolean.class).invoke(patch, true);
            } catch (Throwable ignored) {
            }
            onServer(mc, sp -> {
                for (int i = 0; i < 4; i++) sp.setItemSlot(GA_SLOTS[i], ga4108Old[i] == null ? ItemStack.EMPTY : ga4108Old[i]);
                sp.inventoryMenu.broadcastChanges();
            });
            waitTicks(10);
        });
        // ------------------------------------------------------------------ 4.10.10 물고기 설명의 「상점 매입가」 (G)
        // 사용자 12-19 18:45 「starcatcher 물고기의 가격을 에메랄드뿐만 아니라 G로도 표시되도록 해줘.」
        add(mc -> {
            String id = FishPriceTips.countForTest() > 0 ? (net.minecraftforge.fml.ModList.get().isLoaded("starcatcher") ? fishOf("starcatcher") : null) : null;
            if (id == null) id = FishPriceTips.countForTest() > 0 ? "minecraft:cod" : null;
            net.minecraft.world.item.Item item = id == null ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
            if (item == null || item == net.minecraft.world.item.Items.AIR) {
                check("4.10.10 a fish's tooltip shows what the shop pays for it in G", false, "no fish price table arrived (" + FishPriceTips.countForTest() + ")");
                return;
            }
            ItemStack plain = new ItemStack(item);
            ItemStack gold = new ItemStack(item, 3);
            net.minecraft.nbt.CompoundTag info = new net.minecraft.nbt.CompoundTag();
            info.putFloat("percentile", 50f);
            info.putString("rarity", "golden");
            gold.getOrCreateTag().put(com.rtshop.shop.ShopData.FISH_INFO_TAG, info);
            double uPlain = FishPriceTips.unit(plain), uGold = FishPriceTips.unit(gold);
            String wantPlain = net.minecraft.network.chat.Component.translatable("rtshop.tip.fish_shop_price", Ui.num(uPlain)).getString();
            String wantGold = net.minecraft.network.chat.Component.translatable("rtshop.tip.fish_shop_price_stack", Ui.num(uGold), 3, Ui.num(com.rtshop.shop.ShopData.revenue(uGold, 3))).getString();
            boolean hasPlain = false, hasGold = false, stoneClean = true;
            for (net.minecraft.network.chat.Component c : plain.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)) if (c.getString().equals(wantPlain)) hasPlain = true;
            for (net.minecraft.network.chat.Component c : gold.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)) if (c.getString().equals(wantGold)) hasGold = true;
            for (net.minecraft.network.chat.Component c : new ItemStack(net.minecraft.world.item.Items.STONE).getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)) {
                if (c.getString().contains(" G") && c.getString().startsWith(wantPlain.substring(0, Math.min(4, wantPlain.length())))) stoneClean = false;
            }
            // 오늘의 물고기 (사용자 12-19 19:00, 고른 「2배」): 낚은 것만 두 배, 설명에 그 줄이 붙는다
            double uDay, uDayPlain;
            boolean dayLine = false;
            String wantDay = net.minecraft.network.chat.Component.translatable("rtshop.tip.fish_day", Ui.num(com.rtshop.shop.ShopData.fishDay)).getString();
            try {
                com.rtshop.compat.FishDay.forTest = new net.minecraft.resources.ResourceLocation(id);
                uDay = FishPriceTips.unit(gold);
                uDayPlain = FishPriceTips.unit(plain);
                for (net.minecraft.network.chat.Component c : gold.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)) if (c.getString().equals(wantDay)) dayLine = true;
            } finally {
                com.rtshop.compat.FishDay.forTest = null;
            }
            check("4.10.10 a caught fish of the day shows twice the shop price and a line saying so; one without catch info does not",
                    com.rtshop.shop.ShopData.fishDay == 2.0 && Math.abs(uDay - uGold * 2.0) < 1.0e-6 && Math.abs(uDayPlain - uPlain) < 1.0e-9 && dayLine,
                    id + " · golden " + uGold + " -> " + uDay + " · plain " + uPlain + " -> " + uDayPlain + " · \"" + wantDay + "\" " + dayLine + " · multiplier " + com.rtshop.shop.ShopData.fishDay);
            check("4.10.10 a fish's tooltip shows what the shop pays for it in G — a plain one, and a stack of three golden ones with the total — and other items do not get the line",
                    uPlain > 0 && uGold > uPlain && hasPlain && hasGold && stoneClean && FishPriceTips.unit(new ItemStack(net.minecraft.world.item.Items.STONE)) < 0,
                    id + " · \"" + wantPlain + "\" " + hasPlain + " · \"" + wantGold + "\" " + hasGold + " · table " + FishPriceTips.countForTest());
        });
        // 진짜 Starcatcher 로: 서버에서 오늘의 물고기를 한 종으로 정하면 화면 쪽도 그 종을 알아보고 설명의 값이 두 배가 된다
        add(mc -> {
            day41010Fish = com.rtshop.compat.FishDay.available() ? fishOf("starcatcher") : null;
            if (day41010Fish == null) return;
            day41010Before = com.rtshop.compat.FishDay.key();
            day41010Fish = null;
            onServer(mc, sp -> {
                try {
                    // 물고기의 등록 이름이 아이템 ID 와 다른 종도 있다 (그런 이름으로 정하면 Starcatcher 가 곧 다시 뽑는다) — 정한 뒤 서버가 그 아이템을 오늘의 물고기로 알아보는 종을 고른다
                    Class<?> fotd = Class.forName("com.wdiscute.starcatcher.fish.FishOfTheDay");
                    java.lang.reflect.Method set = fotd.getMethod("set", net.minecraft.server.level.ServerLevel.class, net.minecraft.resources.ResourceLocation.class);
                    java.lang.reflect.Method is = fotd.getMethod("is", net.minecraft.world.level.Level.class, ItemStack.class);
                    for (net.minecraft.world.item.Item it : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
                        net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it);
                        if (rl == null || !rl.getNamespace().equals("starcatcher") || FishPriceTips.unit(new ItemStack(it)) <= 0) continue;
                        set.invoke(null, sp.server.overworld(), rl);
                        if (Boolean.TRUE.equals(is.invoke(null, sp.server.overworld(), new ItemStack(it)))) {
                            day41010Fish = rl.toString();
                            break;
                        }
                    }
                } catch (Throwable t) {
                    com.rtshop.RtShop.LOGGER.warn("[rtshop-clienttest] 4.10.10 fish of the day: {}", String.valueOf(t.getCause() == null ? t : t.getCause()));
                }
            });
            waitTicks(20);
        });
        add(mc -> {
            if (!com.rtshop.compat.FishDay.available()) return;
            if (day41010Fish == null) {
                check("4.10.10 with Starcatcher 5: once the server names a fish of the day, the client knows it too — the caught fish's tooltip shows the doubled shop price and the fish-of-the-day line",
                        false, "no Starcatcher fish could be set as the fish of the day");
                return;
            }
            net.minecraft.world.item.Item item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(day41010Fish));
            ItemStack caught = new ItemStack(item);
            net.minecraft.nbt.CompoundTag info = new net.minecraft.nbt.CompoundTag();
            info.putFloat("percentile", 50f);
            info.putString("rarity", "common");
            caught.getOrCreateTag().put(com.rtshop.shop.ShopData.FISH_INFO_TAG, info);
            boolean is = com.rtshop.compat.FishDay.is(caught);
            double u = FishPriceTips.unit(caught);
            String wantDay = net.minecraft.network.chat.Component.translatable("rtshop.tip.fish_day", Ui.num(com.rtshop.shop.ShopData.fishDay)).getString();
            String wantPrice = net.minecraft.network.chat.Component.translatable("rtshop.tip.fish_shop_price", Ui.num(u)).getString();
            boolean dayLine = false, priceLine = false;
            for (net.minecraft.network.chat.Component c : caught.getTooltipLines(mc.player, net.minecraft.world.item.TooltipFlag.Default.NORMAL)) {
                if (c.getString().equals(wantDay)) dayLine = true;
                if (c.getString().equals(wantPrice)) priceLine = true;
            }
            String today = com.rtshop.compat.FishDay.key();
            check("4.10.10 with Starcatcher 5: once the server names a fish of the day, the client knows it too — the caught fish's tooltip shows the doubled shop price and the fish-of-the-day line",
                    is && dayLine && priceLine && day41010Fish.equals(today),
                    day41010Fish + " · today " + today + " · is " + is + " · \"" + wantPrice + "\" " + priceLine + " · \"" + wantDay + "\" " + dayLine);
            shot(mc, "41010_fish_of_the_day_tooltip_data");
            if (!day41010Before.isEmpty()) {
                onServer(mc, sp -> {
                    try {
                        Class.forName("com.wdiscute.starcatcher.fish.FishOfTheDay").getMethod("set", net.minecraft.server.level.ServerLevel.class, net.minecraft.resources.ResourceLocation.class)
                                .invoke(null, sp.server.overworld(), new net.minecraft.resources.ResourceLocation(day41010Before));
                    } catch (Throwable ignored) {
                    }
                });
            }
            waitTicks(5);
        });
    }

    /** 4.10.10: 물고기 값 표에 있는 그 모드의 물고기 하나 (없으면 null). */
    private static String fishOf(String mod) {
        for (net.minecraft.world.item.Item it : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            net.minecraft.resources.ResourceLocation rl = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it);
            if (rl != null && rl.getNamespace().equals(mod) && FishPriceTips.unit(new ItemStack(it)) > 0) return rl.toString();
        }
        return null;
    }

    /** Armor Model API · Paladins · Epic Fight 가 모두 있고 그 로브가 등록되어 있는가. */
    private static boolean geoArmorReady() {
        net.minecraftforge.fml.ModList mods = net.minecraftforge.fml.ModList.get();
        if (!mods.isLoaded("armor_model_api") || !mods.isLoaded("paladins") || !mods.isLoaded("epicfight")) return false;
        for (String id : GA_ITEMS) {
            if (!net.minecraftforge.registries.ForgeRegistries.ITEMS.containsKey(new net.minecraft.resources.ResourceLocation("paladins", id))) return false;
        }
        return true;
    }
}
