package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.economy.Economy;
import com.rtshop.economy.EconomyData;
import com.rtshop.farm.CropData;
import com.rtshop.farm.SeedRules;
import com.rtshop.item.DeedItem;
import com.rtshop.item.ModItems;
import com.rtshop.land.LandData;
import com.rtshop.land.LandManager;
import com.rtshop.net.BankPacket;
import com.rtshop.net.LandActionPacket;
import com.rtshop.net.PinActionPacket;
import com.rtshop.net.SellAllPacket;
import com.rtshop.net.ShopNet;
import com.rtshop.net.TransactionPacket;
import com.rtshop.shop.ShopData;
import com.rtshop.shop.ShopServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 클라이언트 화면 자체 점검. JVM 옵션 -Drtshop.clienttest=true 로 켰을 때만 동작한다 (일반 게임에서는 아무 일도 하지 않음).
 * 싱글플레이 월드에 들어가면 상점·은행·토지·PIN 화면을 차례로 열어 보고 screenshots 폴더에 사진을 남긴 뒤 게임을 끈다.
 * 빌드할 때 가상 화면에서 자동으로 돌려, 화면을 여는 순간 튕기는 문제를 미리 잡기 위한 용도.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ClientSelfTest {
    private ClientSelfTest() {
    }

    private static final boolean ENABLED = Boolean.getBoolean("rtshop.clienttest");
    /** 3.64.2: -Drtshop.clienttest.only=shader 이면 셰이더를 켠 화면의 짧은 점검(ClientShaderTest)만 돌리고 결과를 rtshop-shadertest.txt 에 적는다. */
    static final boolean SHADER_ONLY = "shader".equals(System.getProperty("rtshop.clienttest.only", ""));
    static final List<String> LINES = new ArrayList<>();
    private static int step = 0;
    private static boolean gradeTabStage = false;
    private static int panelTries = 0, grandTries = 0;
    private static boolean questOfferStage = false;
    static int wait = 0;
    /**
     * 4.6.0: 기다림이 시작될 때의 내장 서버 틱 · 바란 틱 수 · 더 기다린 틱. 모드팩 전체에서는 지형 생성으로 내장 서버가 몇 초씩 밀려,
     * 화면 쪽 틱만 세면 서버 쪽 일 (화살의 점화 · 맞음 · 무기 바꿈) 이 덜 돈 채로 확인하게 된다 — 서버 틱도 그만큼 돌 때까지 더 기다린다.
     */
    private static int waitFrom = -1, waitNeed, waitExtra;
    /** 점검용: 서버가 밀려 더 기다린 횟수. */
    static volatile int serverWaitsForTest;
    private static boolean barrierPosted;
    private static volatile boolean barrierDone = true;
    private static long barrierAt;
    private static int idle = 0;
    private static int passed = 0;
    private static int failed = 0;
    private static boolean done = false;
    private static volatile String serverError = null;
    /** 3.95.0: 퀘스트 HUD 점검 앞의 서버 쪽 상태 (떨어졌을 때 까닭을 보려고). */
    private static volatile String setupDiag = "";
    private static volatile BlockPos chestPos = null;
    private static volatile int landId = -1;
    private static volatile int serverPerms = -1;
    private static volatile boolean serverPin = false;
    private static long before = 0;
    private static long expected = 0;
    private static volatile BlockPos cropPos = null;
    private static volatile String harvest = null;
    private static final int LAST = 63;
    private static volatile int jobNpc = -1;
    /** 상인 NPC 를 실제로 우클릭해 보는 단계 (상호작용 때 다른 모드와 부딪혀 튕기는지). */
    private static final String[] NPCS = {"fisher", "farmer", "food", "blacksmith", "general", "land", "bank",
            "attendance", "gacha", "job"};
    /** FX_SHOTS 의 개수 (클래스 초기화 순서 때문에 숫자로 둔다). */
    private static final int FX_COUNT = 22;
    private static final int FX_END = LAST + 18 + 5 + FX_COUNT;
    private static final int NPC_END = FX_END + NPCS.length * 3;
    private static volatile int gachaNpc = -1;
    /** 3.84: 뽑기 점검 전에 1장을 마친 표시가 있었는가 (점검 뒤 되돌림). */
    private static volatile boolean ch1Had384;
    private static volatile int testNpc = -1;
    private static final int EN_STEPS = 6;
    private static final int ENH_STEPS = 16;
    private static final int ENH_END = NPC_END + ENH_STEPS;
    private static final int PLOT_STEPS = 11;
    private static final int PLOT_END = ENH_END + PLOT_STEPS;
    private static final int PS_STEPS = 9;
    private static final int PS_END = PLOT_END + PS_STEPS;
    private static final int RULE_STEPS = 17;
    private static final int RULE_END = PS_END + RULE_STEPS;
    /** 3.19 부터 덧붙인 시험들 (ClientSelfTest2): 단계 수는 그쪽 목록의 길이. */
    private static final int X_END = RULE_END + ClientSelfTest2.count();
    private static volatile BlockPos pshopPos = null;
    private static volatile int pshopClerk = -1;
    private static volatile net.minecraft.world.item.Item pshopWare = null;
    private static volatile int plotNpc = -1;
    private static volatile int boughtLot = -1;
    private static volatile BlockPos anvilPos = null;
    private static volatile String swordWhere = "";

    private static boolean autoMainSet;

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || done || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!autoMainSet) {
            // 예전 시험들은 NPC 를 우클릭하면 상점이 바로 열리기를 기대한다: 대화 상자에서 [상점]을 곧바로 고르게 한다
            autoMainSet = true;
            DialogueScreen.autoMainForTest = true;
            ClientQuestHud.suppressForTest = true;   // 3.95.0: 목표를 채운 퀘스트의 보고 대화가 다른 점검의 화면을 가로채지 않게 (ClientSelfTest2 의 전용 단계에서만 켬)
            ClientEvents.holdScreens = false; // 점검은 연출이 끝나기를 기다리지 않는다 (따로 시험한다)
        }
        if (mc.player == null || mc.level == null || (mc.getSingleplayerServer() == null && !ClientDhTest.ENABLED)) {
            idle++;
            if (ClientDhTest.ENABLED && ClientDhTest.left) {   // DH 시험을 마치고 서버에서 나왔다: 더 할 것이 없다
                if (idle > 60) {
                    finish(mc);
                    mc.stop();
                }
                return;
            }
            try {
                if (!ClientDhTest.ENABLED) autoEnter(mc);   // DH 시험은 런처가 전용 서버로 바로 들어간다
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop-clienttest] could not open the test world", t);
            }
            if (idle > 20 * 600) {
                check("entered a singleplayer world", false, mc.screen == null ? "no screen" : mc.screen.getClass().getName());
                finish(mc);
            }
            return;
        }
        // 다른 모드가 스스로 띄우는 대화창(예: Fantasy Mounts 의 퀘스트 대화)은 점검과 상관없으니 닫는다
        if (mc.screen != null && mc.screen.getClass().getName().startsWith("com.bonfyre.")) {
            RtShop.LOGGER.info("[rtshop-clienttest] closing a popup from another mod: {}", mc.screen.getClass().getName());
            mc.setScreen(null);
        }
        if (wait > 0) {
            IntegratedServer ws = mc.getSingleplayerServer();
            if (waitFrom < 0 && ws != null) {
                waitFrom = ws.getTickCount();
                waitNeed = wait;
            }
            wait--;
            return;
        }
        // 4.6.0: 기다린 틱의 3/4 만큼 서버 틱도 돌았는가 (많아야 20초 더). 멈춤 화면 (서버도 멈춤) 에서는 더 기다리지 않는다.
        if (waitFrom >= 0) {
            IntegratedServer ws = mc.getSingleplayerServer();
            if (ws != null && !mc.isPaused() && ws.getTickCount() - waitFrom < waitNeed * 3 / 4 && waitExtra < 400) {
                if (waitExtra++ == 0) serverWaitsForTest++;
                return;
            }
            waitFrom = -1;
            waitExtra = 0;
        }
        // 다음 단계 전에 내장 서버가 밀린 일을 마쳤는지 확인한다 (모드팩 전체에서는 지형 생성으로 서버가 수십 초 멈출 때가 있다)
        if (ClientDhTest.ENABLED) {   // 전용 서버에 들어가 있다: 기다릴 내장 서버가 없다
            try {
                next(mc);
            } catch (Throwable t) {
                RtShop.LOGGER.error("[rtshop-clienttest] dh step {} failed", step, t);
            }
            step++;
            return;
        }
        if (!barrierPosted) {
            barrierPosted = true;
            barrierDone = false;
            barrierAt = System.currentTimeMillis();
            mc.getSingleplayerServer().execute(() -> barrierDone = true);
            return;
        }
        if (!barrierDone && System.currentTimeMillis() - barrierAt < 90_000) {
            return;
        }
        barrierPosted = false;
        // 서버가 1초 넘게 밀려 있었다면, 밀린 일이 보낸 패킷을 화면 쪽이 받을 시간을 더 주고 한 번 더 확인한다
        if (System.currentTimeMillis() - barrierAt > 1000) {
            wait = 20;
            return;
        }
        try {
            next(mc);
        } catch (Throwable t) {
            check("step " + step + " ran without an exception", false, t);
            RtShop.LOGGER.error("[rtshop-clienttest] step {} failed", step, t);
            mc.setScreen(null);
            wait = 10;
        }
        step++;
    }

    static volatile String storyLangSeen = "";
    private static boolean opening = false;
    private static int previewWaits = 0;

    /**
     * 런처로 실행해 "빠른 시작" 인자가 없을 때: 타이틀 화면에서 시험용 세계(rtshoptest)를 직접 연다.
     * 세계를 여는 도중에 뜨는 확인 화면(실험적 설정 경고, 백업 권유 등)은 진행 버튼을 누른다.
     */
    private static void autoEnter(Minecraft mc) {
        if (idle < 100 || idle % 40 != 0 || mc.level != null) {
            return;
        }
        net.minecraft.client.gui.screens.Screen s = mc.screen;
        if (s == null) {
            return;
        }
        if (s instanceof net.minecraft.client.gui.screens.TitleScreen) {
            if (!opening) {
                opening = true;
                RtShop.LOGGER.info("[rtshop-clienttest] opening the test world from the title screen");
                if (ClientPerfTest.ENABLED) ClientPerfTest.beforeWorld(mc);
                mc.createWorldOpenFlows().loadLevel(s, "rtshoptest");
            }
            return;
        }
        String cls = s.getClass().getName();
        if (idle % 200 == 0) {
            RtShop.LOGGER.info("[rtshop-clienttest] waiting on screen {}", cls);
        }
        boolean confirm = s instanceof net.minecraft.client.gui.screens.ConfirmScreen
                || s instanceof net.minecraft.client.gui.screens.BackupConfirmScreen
                || cls.contains("Confirm") || cls.contains("Warning");
        if (!confirm) {
            // 다른 모드가 띄운 안내 창 (예: Fantasy Mounts 의 단축키 겹침 안내): 닫고 넘어간다
            boolean loading = s instanceof net.minecraft.client.gui.screens.LevelLoadingScreen
                    || s instanceof net.minecraft.client.gui.screens.ProgressScreen
                    || s instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen
                    || s instanceof net.minecraft.client.gui.screens.GenericDirtMessageScreen
                    || cls.contains("Loading") || cls.contains("Progress");
            if (!loading && (cls.contains("Clash") || idle % 400 == 0)) {
                RtShop.LOGGER.info("[rtshop-clienttest] closing {}", cls);
                s.onClose();
                if (mc.screen == s) {
                    mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
                }
            }
            return;
        }
        net.minecraft.client.gui.components.AbstractButton pick = null;
        for (net.minecraft.client.gui.components.events.GuiEventListener child : s.children()) {
            if (!(child instanceof net.minecraft.client.gui.components.AbstractButton b) || !b.active || !b.visible) {
                continue;
            }
            String key = b.getMessage().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc ? tc.getKey() : "";
            if (key.equals("gui.cancel") || key.equals("gui.back") || key.equals("gui.no") || key.equals("selectWorld.backupJoinConfirmButton")) {
                continue;
            }
            if (key.equals("selectWorld.backupJoinSkipButton") || key.equals("gui.proceed") || key.equals("gui.yes") || key.equals("gui.continue")) {
                pick = b;
                break;
            }
            if (pick == null) {
                pick = b;
            }
        }
        if (pick != null) {
            RtShop.LOGGER.info("[rtshop-clienttest] pressing '{}' on {}", pick.getMessage().getString(), cls);
            pick.onPress();
        } else if (cls.contains("ConfirmFixScreen")) {
            // BCLib 의 데이터 수정 확인 창: 단추가 바닐라 위젯이 아니므로 응답 함수(백업 안 함, 수정 적용)를 직접 부른다
            for (Class<?> c = s.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    try {
                        f.setAccessible(true);
                        Object v = f.get(s);
                        if (v == null || v instanceof net.minecraft.client.gui.screens.Screen) continue;
                        java.util.List<java.lang.reflect.Method> ms = new java.util.ArrayList<>();
                        for (Class<?> itf : v.getClass().getInterfaces()) ms.addAll(java.util.Arrays.asList(itf.getMethods()));
                        ms.addAll(java.util.Arrays.asList(v.getClass().getMethods()));
                        for (java.lang.reflect.Method m : ms) {
                            Class<?>[] pt = m.getParameterTypes();
                            if (pt.length == 2 && pt[0] == boolean.class && pt[1] == boolean.class) {
                                RtShop.LOGGER.info("[rtshop-clienttest] answering {} via {}.{}(false, true)", cls, v.getClass().getName(), m.getName());
                                m.setAccessible(true);
                                m.invoke(v, false, true);
                                return;
                            }
                        }
                    } catch (Throwable t) {
                        RtShop.LOGGER.info("[rtshop-clienttest] could not answer {}: {}", cls, t.toString());
                    }
                }
            }
        }
    }

    /** 이번 걸음을 다음 틱에 한 번 더 돈다 (걸음 기계가 끝에 하나 더하므로 미리 하나 뺀다). */
    static void repeatStep() {
        step--;
    }

    static void check(String name, boolean ok) {
        check(name, ok, null);
    }

    static void check(String name, boolean ok, Object detail) {
        if (ok) {
            passed++;
        } else {
            failed++;
        }
        String line = (ok ? "PASS  " : "FAIL  ") + name + (detail == null ? "" : "  [" + detail + "]");
        LINES.add(line);
        RtShop.LOGGER.info("[rtshop-clienttest] {}", line);
    }

    static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> {
        });
    }

    static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        IntegratedServer server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            try {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp != null) {
                    action.accept(sp);
                }
            } catch (Throwable t) {
                serverError = String.valueOf(t);
                RtShop.LOGGER.error("[rtshop-clienttest] server-side action failed", t);
            }
        });
    }

    private static ItemStack starred(Item item, int count, int star) {
        ItemStack s = new ItemStack(item, count);
        if (star > 0) {
            SeedRules.setStar(s, star);
        }
        return s;
    }

    private static ItemStack fish(Item item, int count, float percentile, String rarity) {
        ItemStack s = new ItemStack(item, count);
        CompoundTag info = new CompoundTag();
        info.putFloat("size", 42.0F);
        info.putFloat("weight", 1850.0F);
        info.putFloat("percentile", percentile);
        info.putString("rarity", rarity);
        s.getOrCreateTag().put(ShopData.FISH_INFO_TAG, info);
        return s;
    }

    /** 등급별 뽑기 연출의 장면: {등급, 틱, 사진 이름, 기다릴 틱}. YAMATO 의 깨짐은 실제로 흘려서 화면을 찍어 조각낸다. */
    static final Object[][] FX_SHOTS = {
            {0, 14, "54a_fx_common_reveal", 2}, {1, 16, "54b_fx_uncommon_pulse", 2}, {1, 28, "54c_fx_uncommon_reveal", 2},
            {2, 24, "54d_fx_rare_bells", 2}, {2, 36, "54e_fx_rare_hold", 2}, {2, 46, "54f_fx_rare_reveal", 2},
            {3, 30, "54g_fx_epic_circle", 2}, {3, 52, "54h_fx_epic_lightning", 2}, {3, 74, "54i_fx_epic_reveal", 2},
            {4, 40, "54j_fx_legendary_fake_epic", 2}, {4, 72, "54k_fx_legendary_blackout", 2}, {4, 80, "54l_fx_legendary_pop", 2},
            {4, 112, "54m_fx_legendary_gold", 2}, {4, 156, "54n_fx_legendary_reveal", 2},
            {5, 120, "54o_fx_yamato_as_legendary", 2}, {5, 160, "54o2_fx_yamato_legendary_card", 2},
            {5, com.rtshop.client.GachaFx.YM_START + 12, "54p_fx_yamato_draw", 2}, {5, com.rtshop.client.GachaFx.YM_START + 38, "54q_fx_yamato_slashes", 2},
            {5, com.rtshop.client.GachaFx.YM_BREAK - 3, "54r_fx_yamato_shatter", 7}, {5, com.rtshop.client.GachaFx.YM_BREAK - 3, "54t_fx_yamato_sheathe", 22},
            {5, com.rtshop.client.GachaFx.YM_BREAK - 3, "54u_fx_yamato_boom", 30}, {5, com.rtshop.client.GachaFx.YM_BOOM + 40, "54s_fx_yamato_reveal", 2},
    };

    static {
        if (FX_SHOTS.length != FX_COUNT) throw new IllegalStateException("FX_COUNT");
    }

    private static void fxShot(GachaScreen gs, int i) {
        Object[] f = FX_SHOTS[i];
        if (gs != null) gs.fxForTest((Integer) f[0], (Integer) f[1]);
        wait = (Integer) f[3];
    }

    /** 뽑기 종류별 화면, 티켓 교환, 등급별 연출의 장면들. */
    private static void gachaStep(Minecraft mc, int k) {
        GachaScreen gs = mc.screen instanceof GachaScreen s ? s : null;
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                onServer(mc, sp -> {
                    sp.getInventory().add(new ItemStack(com.rtshop.item.ModItems.SHARD.get(), 64));
                    com.rtshop.gacha.Gacha.open(sp, gachaNpc);
                });
                wait = 20;
            }
            case 1 -> {
                check("the gacha window opens again", gs != null, mc.screen);
                if (gs != null) {
                    gs.showForTest(1, 0, -1);
                }
                wait = 12;
            }
            case 2 -> {
                shot(mc, "51_gacha_pet");
                if (gs != null) {
                    gs.showForTest(2, 0, -1);
                }
                wait = 12;
            }
            case 3 -> {
                shot(mc, "52_gacha_accessory");
                if (gs != null) {
                    gs.showForTest(2, 1, -1);
                }
                wait = 5;
            }
            case 4 -> {
                shot(mc, "53_gacha_ticket_exchange");
                fxShot(gs, 0);
            }
            default -> {
                int i = k - 4;
                Object[] prev = FX_SHOTS[i - 1];
                shot(mc, (String) prev[2]);
                // 서버가 밀려 다음 단계가 늦게 오면 짧은 연출은 이미 끝나 있을 수 있다: 그 장면을 지나 끝까지 간 것도 재생된 것으로 본다
                check("the " + prev[2] + " scene plays", gs != null && (gs.fxActiveForTest() || gs.fxTickForTest() >= (Integer) prev[1]),
                        gs == null ? "no screen" : gs.fxTickForTest());
                if (i == 1 && gs != null) {
                    // 연출 중에는 대화 단추가 없고, ESC 같은 키도 먹지 않는다
                    check("no NPC buttons during the gacha scene", NpcButtons.width(gs) == 0, NpcButtons.width(gs));
                    gs.keyPressed(256, 0, 0);
                    check("keys do nothing during the gacha scene", mc.screen == gs && gs.fxActiveForTest(), mc.screen);
                }
                if (i < FX_SHOTS.length) {
                    fxShot(gs, i);
                } else {
                    wait = 5;
                }
            }
        }
    }


    static ItemStack leveled(Item item, int lv) {
        ItemStack s = new ItemStack(item);
        com.rtshop.enhance.Enhance.setLevel(s, lv);
        return s;
    }

    private static String whereSword(ServerPlayer sp) {
        StringBuilder w = new StringBuilder();
        w.append("carried=").append(sp.containerMenu.getCarried()).append(" menu=").append(sp.containerMenu.getClass().getSimpleName());
        for (int i = 0; i < sp.containerMenu.slots.size(); i++) {
            if (sp.containerMenu.slots.get(i).getItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD)) w.append(" slot").append(i);
        }
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) {
            if (sp.getInventory().getItem(i).is(net.minecraft.world.item.Items.DIAMOND_SWORD)) w.append(" inv").append(i);
        }
        for (net.minecraft.world.entity.item.ItemEntity ie : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                sp.getBoundingBox().inflate(16))) {
            if (ie.getItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD)) w.append(" dropped");
        }
        return w.toString();
    }

    /** 다른 모드가 띄운 대화창(Fantasy 의 안내 대화 등)을 닫는다. Cinematic 장면 화면은 그대로 둔다. */
    private static void closeForeign(Minecraft mc) {
        if (mc.screen != null) {
            String cls = mc.screen.getClass().getName();
            if (cls.contains("bonfyre") || cls.contains("fantasy")) {
                RtShop.LOGGER.info("[rtshop-clienttest] closing {}", cls);
                mc.screen.onClose();
            }
        }
    }

    /** 강화 모루: 우클릭으로 열기(Cinematic 이 있으면 모루 장면), 재료·확률 패널, 성공·방지권 연출. */
    private static void enhanceStep(Minecraft mc, int k) {
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                anvilPos = null;
                onServer(mc, sp -> {
                    // 가방이 가득 차 있으면 강화한 장비가 바닥에 떨어지므로 비우고 시작한다
                    sp.getInventory().clearContent();
                    // 시험 세계에 돌아다니는 다른 모드의 NPC(대화창을 띄움)를 치운다
                    for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntities(sp, sp.getBoundingBox().inflate(16),
                            e -> e instanceof net.minecraft.world.entity.LivingEntity && !(e instanceof net.minecraft.world.entity.player.Player))) {
                        e.discard();
                    }
                    BlockPos at = sp.blockPosition().relative(sp.getDirection(), 2);
                    for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
                        sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    // 모루 둘레와 발밑을 단단한 바닥으로 (Cinematic 장면은 모루 앞까지 걸어갈 바닥이 있어야 시작한다)
                    for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, -1, 3))) {
                        sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    }
                    for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, 0, -3), at.offset(3, 2, 3))) {
                        if (!sp.serverLevel().getBlockState(q).isAir()) sp.serverLevel().setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                    sp.connection.teleport(sp.blockPosition().getX() + 0.5, at.getY(), sp.blockPosition().getZ() + 0.5, sp.getYRot(), sp.getXRot());
                    sp.serverLevel().setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    sp.serverLevel().setBlockAndUpdate(at, com.rtshop.enhance.ModEnhance.ANVIL.get().defaultBlockState());
                    sp.serverLevel().setBlockAndUpdate(at.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    com.rtshop.enhance.EnhanceConfig cfg = com.rtshop.enhance.EnhanceConfig.get();
                    for (int lv : new int[]{5, 6, 7}) {
                        for (com.rtshop.enhance.Enhance.Need n : com.rtshop.enhance.Enhance.needs(cfg, cfg.level(lv), null)) {
                            sp.getInventory().add(new ItemStack(n.items.get(0), n.need * 2));
                        }
                    }
                    sp.getInventory().add(new ItemStack(com.rtshop.item.ModItems.GUARD_DESTROY.get(), 3));
                    com.rtshop.economy.Economy.setWallet(sp, 200000);
                    anvilPos = at;
                });
                wait = 25;
            }
            case 1 -> {
                closeForeign(mc);
                BlockPos at = anvilPos;
                check("the enhance anvil was placed", at != null && mc.level.getBlockState(at).is(com.rtshop.enhance.ModEnhance.ANVIL.get()));
                if (at != null) {
                    net.minecraft.world.phys.BlockHitResult hit = new net.minecraft.world.phys.BlockHitResult(
                            net.minecraft.world.phys.Vec3.atCenterOf(at).add(0, 0.5, 0), net.minecraft.core.Direction.UP, at, false);
                    try {
                        mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                    } catch (Throwable t) {
                        check("right-clicking the enhance anvil does not crash", false, t);
                    }
                }
                wait = net.minecraftforge.fml.ModList.get().isLoaded("cinematic") ? 200 : 20;   // 3.93.2: 120틱으로는 느린 기계에서 장면이 끝나기 전에 다음 걸음이 돌았다 (run 46581449668)
            }
            case 2 -> {
                boolean open = mc.player.containerMenu instanceof com.rtshop.enhance.EnhanceMenu;
                check("right-clicking the enhance anvil opens the enhance menu"
                        + (net.minecraftforge.fml.ModList.get().isLoaded("cinematic") ? " (through the Cinematic anvil scene)" : ""), open,
                        mc.screen == null ? "no screen" : mc.screen.getClass().getName());
                if (!net.minecraftforge.fml.ModList.get().isLoaded("cinematic")) {
                    check("without Cinematic the enhance window is shown", mc.screen instanceof EnhanceScreen, mc.screen);
                    if (mc.screen instanceof EnhanceScreen es) {
                        check("the enhance window fits on the screen", es.fitsForTest());
                    }
                }
                shot(mc, "80_enhance_open");
                onServer(mc, sp -> {
                    if (sp.containerMenu instanceof com.rtshop.enhance.EnhanceMenu m) {
                        m.getSlot(0).set(leveled(net.minecraft.world.item.Items.DIAMOND_SWORD, 4));
                        m.getSlot(1).set(new ItemStack(com.rtshop.item.ModItems.GUARD_DESTROY.get(), 1));   // 3.64.2: 보호권은 장비 옆 칸에 올려서 쓴다
                    }
                    com.rtshop.enhance.Enhance.testRoll = 0.0;
                });
                wait = 15;
            }
            case 3 -> {
                var m = mc.player.containerMenu;
                // 느린 화면(모드팩 전체)에서는 장비가 놓인 뒤의 그림이 아직 한 번도 안 그려졌을 수 있다: 그려질 때까지 조금 더 기다린다
                boolean panelShown = net.minecraftforge.fml.ModList.get().isLoaded("cinematic") || mc.screen instanceof EnhanceScreen;
                if (panelShown && EnhancePanel.lastRunesForTest != 4 && panelTries++ < 15) {
                    wait = 10;
                    step--;
                    return;
                }
                boolean ready = m instanceof com.rtshop.enhance.EnhanceMenu && m.getSlot(2).hasItem() && m.getSlot(2).mayPickup(mc.player);
                check("the +5 preview is ready and affordable", ready);
                check("the new info panel lights one rune per enhancement level (+4 = 4 runes) and shows a slot per material plus the Gold slot",
                        !net.minecraftforge.fml.ModList.get().isLoaded("cinematic") && !(mc.screen instanceof EnhanceScreen)
                                || (EnhancePanel.lastRunesForTest == 4 && EnhancePanel.lastSlotsForTest >= 2),
                        EnhancePanel.lastRunesForTest + " / " + EnhancePanel.lastSlotsForTest);
                if (EnhancePanel.lastRunesForTest > 0) {
                    // 3.78: 켜진 룬은 섞기를 켜고 그린다 (꺼져 있으면 옅은 빛무리가 불투명하게 찍혀 홈 밖으로 번졌다)
                    check("3.78 the lit runes are drawn with blending on, so their light stays inside the engraved letters", EnhancePanel.lastRuneBlendForTest);
                }
                check("standing at the enhance anvil its rune band has begun to light up (found by the client, brightness above 0)",
                        EnhanceAnvilGlow.countForTest() >= 1 && EnhanceAnvilGlow.brightestForTest() > 0F,
                        EnhanceAnvilGlow.countForTest() + " / " + EnhanceAnvilGlow.brightestForTest());
                if (m.getSlot(2).hasItem()) {
                    check("hovering the result in the Cinematic anvil scene no longer pops up its description window",
                            EnhanceClient.sceneTooltipForTest(m.getSlot(2).getItem()) == 0, EnhanceClient.sceneTooltipForTest(m.getSlot(2).getItem()));
                    check("...nor the equipment on the anvil", EnhanceClient.sceneTooltipForTest(m.getSlot(0).getItem()) == 0);
                    check("other items still show their description", EnhanceClient.sceneTooltipForTest(new ItemStack(net.minecraft.world.item.Items.APPLE)) > 0);
                    check("the scene's own way of drawing (text lines only, no item) is blocked too for the equipment and the result, not for other items",
                            EnhanceClient.sceneLinesHiddenForTest(m.getSlot(0).getItem()) && EnhanceClient.sceneLinesHiddenForTest(m.getSlot(2).getItem())
                                    && !EnhanceClient.sceneLinesHiddenForTest(new ItemStack(net.minecraft.world.item.Items.APPLE)));
                    if (net.minecraftforge.fml.ModList.get().isLoaded("cinematic") && dev.dyslexic.cinematic.client.Scene.station != null) {
                        int before = EnhanceClient.sceneTooltipBlocked;
                        List<net.minecraft.network.chat.Component> tip = dev.dyslexic.cinematic.client.Scene.station.tooltip(ItemStack.EMPTY);
                        check("the Cinematic anvil scene hands out no description lines at the enhance anvil",
                                tip == null && EnhanceClient.sceneTooltipBlocked > before, tip + " / " + (EnhanceClient.sceneTooltipBlocked - before));
                    }
                    List<EnhancePanel.Stat> st = EnhancePanel.stats(m.getSlot(0).getItem(), 4, true, com.rtshop.enhance.EnhanceConfig.client());
                    check("the info panel shows the real numbers now -> next (bonus % and attack damage)", st.size() >= 2
                            && st.get(1).next().contains("\u2192") && !st.get(1).now().equals(st.get(1).next().replace(" \u2192 ", "")),
                            st.size() < 2 ? st.size() : st.get(0).now() + st.get(0).next() + " / " + st.get(1).now() + st.get(1).next());
                    com.rtshop.enhance.Enhance.Guard shownGuard = m instanceof com.rtshop.enhance.EnhanceMenu em
                            ? com.rtshop.enhance.Enhance.guardFor(mc.player, em.guardStack()) : com.rtshop.enhance.Enhance.Guard.NONE;
                    check("the guard ticket laid next to the item on the anvil shows on the client (3.64.2: the anvil slot is the only way)",
                            shownGuard == com.rtshop.enhance.Enhance.Guard.DESTROY, shownGuard);
                }
                shot(mc, "81_enhance_ready");
                mc.gameMode.handleInventoryMouseClick(m.containerId, 2, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
                wait = 20; // 서버가 느린 때도 결과가 돌아오도록
            }
            case 4 -> {
                shot(mc, "82_enhance_success");
                check("success: +4 -> +5 with the result banner", EnhanceFx.last.startsWith("SUCCESS:4:5") && EnhanceFx.active(), EnhanceFx.last);
                onServer(mc, sp -> {
                    if (sp.containerMenu instanceof com.rtshop.enhance.EnhanceMenu m) {
                        ItemStack got = m.getCarried();
                        m.setCarried(ItemStack.EMPTY);
                        m.getSlot(0).set(got.isEmpty() ? leveled(net.minecraft.world.item.Items.DIAMOND_SWORD, 5) : got);
                        m.getSlot(1).set(new ItemStack(com.rtshop.item.ModItems.GUARD_DESTROY.get(), 1));   // 앞의 강화에 한 장이 쓰였다: 새로 올린다
                    }
                    com.rtshop.enhance.Enhance.testRoll = 0.99;
                });
                EnhancePanel.setDetailForTest(true);
                wait = 60;
            }
            case 5 -> {
                shot(mc, "81b_enhance_detail");
                check("[Details] shows the item's full description inside the info panel", EnhancePanel.detailForTest() && EnhancePanel.detailLinesForTest() >= 2,
                        EnhancePanel.detailLinesForTest());
                EnhancePanel.setDetailForTest(false);
                var m = mc.player.containerMenu;
                mc.gameMode.handleInventoryMouseClick(m.containerId, 2, 0, net.minecraft.world.inventory.ClickType.PICKUP, mc.player);
                wait = 25; // 결과가 서버에서 돌아올 때까지 (느린 환경에서는 6틱으로 모자랐다)
            }
            case 6 -> {
                swordWhere = "?";
                onServer(mc, sp -> swordWhere = whereSword(sp));
                shot(mc, "83_enhance_guarded");
                check("a destroy roll with a destruction guard only damages the item (+5 -> +4)",
                        EnhanceFx.last.startsWith("DAMAGE:5:4:guarded"), EnhanceFx.last);
                onServer(mc, sp -> {
                    if (sp.containerMenu instanceof com.rtshop.enhance.EnhanceMenu m) {
                        m.getSlot(0).set(leveled(net.minecraft.world.item.Items.NETHERITE_SWORD, 6));
                    }
                    com.rtshop.enhance.Enhance.testRoll = 0.0;
                });
                wait = 15;
            }
            case 7 -> {
                var m = mc.player.containerMenu;
                mc.gameMode.handleInventoryMouseClick(m.containerId, 2, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
                wait = 24;
            }
            case 8 -> {
                // 컴퓨터가 느려 긴장 장면이 이미 지나갔어도, +7 연출이 시작됐으면(시작은 늘 긴장 장면) 통과
                check("a +7 attempt first plays the tense build-up", EnhanceGrandFx.suspense()
                        || EnhanceGrandFx.last.startsWith("SUCCESS:6:7") && EnhanceGrandFx.running(), EnhanceGrandFx.last);
                shot(mc, "84a_enhance_grand_suspense");
                wait = 45;
            }
            case 9 -> {
                // 느린 컴퓨터에서는 긴장 장면이 아직 끝나지 않았을 수 있다: 끝날 때까지 조금 더 기다린다. 이미 다 지나간 것도 통과
                if (EnhanceGrandFx.last.startsWith("SUCCESS:6:7") && EnhanceGrandFx.suspense() && grandTries++ < 30) {
                    wait = 10;
                    step--;
                    return;
                }
                check("+6 -> +7 success: the grand success scene plays", EnhanceGrandFx.last.startsWith("SUCCESS:6:7") && !EnhanceGrandFx.suspense(),
                        EnhanceGrandFx.last + " running " + EnhanceGrandFx.running());
                shot(mc, "84b_enhance_grand_success");
                wait = 20;
            }
            case 10 -> {
                shot(mc, "84c_enhance_grand_after");
                if (mc.screen instanceof EnhanceScreen es) es.showOddsForTest(true);
                else EnhanceOverlay.showTableForTest(true);
                wait = 10;
            }
            case 11 -> {
                check("the odds table can be shown over the enhance window / Cinematic scene", mc.player.containerMenu instanceof com.rtshop.enhance.EnhanceMenu);
                shot(mc, "83b_enhance_odds_table");
                if (mc.screen instanceof EnhanceScreen es) es.showOddsForTest(false);
                EnhanceOverlay.showTableForTest(false);
                onServer(mc, sp -> {
                    com.rtshop.enhance.Enhance.testRoll = null;
                    // 창을 닫으면 손에 든 결과와 모루 위 물건이 가방으로 돌아온다 (바닐라 모루와 같음)
                    sp.closeContainer();
                });
                wait = 60;
            }
            case 12 -> {
                String before = swordWhere;
                onServer(mc, sp -> swordWhere = before + " | later: " + whereSword(sp));
                ItemStack held = ItemStack.EMPTY;
                for (net.minecraft.world.inventory.Slot sl : mc.player.containerMenu.slots) {
                    if (sl.getItem().is(net.minecraft.world.item.Items.DIAMOND_SWORD)) held = sl.getItem();
                }
                for (ItemStack s : mc.player.getInventory().items) {
                    if (s.is(net.minecraft.world.item.Items.DIAMOND_SWORD)) held = s;
                }
                List<net.minecraft.network.chat.Component> tip = held.isEmpty() ? List.of()
                        : net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, held);
                check("an enhanced item shows +N in front of its name", !tip.isEmpty() && tip.get(0).getString().startsWith("+4 "),
                        tip.isEmpty() ? "no sword; server: " + swordWhere : tip.get(0).getString());
                mc.setScreen(null);
                wait = 20;
            }
            case 13 -> {
                mc.setScreen(new EnhanceUiScreen(null));
                wait = 10;
            }
            case 14 -> {
                check("the info-panel settings screen opens", mc.screen instanceof EnhanceUiScreen, mc.screen);
                shot(mc, "83d_enhance_panel_settings");
                mc.setScreen(new EnhanceEditScreen(com.rtshop.enhance.EnhanceConfig.client().toJson().toString()));
                wait = 10;
            }
            default -> {
                check("the OP enhancement editor opens with all 11 levels", mc.screen instanceof EnhanceEditScreen ed
                        && ed.configForTest().getAsJsonArray("levels").size() == 11, mc.screen);
                shot(mc, "83c_enhance_editor");
                RtShop.LOGGER.info("[rtshop-clienttest] enhanced sword (late): {}", swordWhere);
                mc.setScreen(null);
                BlockPos at = anvilPos;
                onServer(mc, sp -> {
                    if (at != null) sp.serverLevel().setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                });
                wait = 10;
            }
        }
    }


    /** 토지 상인의 구획 토지 창: 성 지도, 미리보기(지금/구매 후), 성 안 토지 구매, 초보 농지 탭. */
    private static void plotStep(Minecraft mc, int k) {
        PlotBrowserScreen ps = mc.screen instanceof PlotBrowserScreen s ? s : null;
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                onServer(mc, sp -> {
                    com.rtshop.land.CastlePlots.install(sp.server);
                    com.rtshop.land.ShopLots.install(sp.server);   // 3.79/3.82: 기본 장터 9칸 (남동문 광장 7 + 북쪽 광장 2)
                    net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                    var v = ShopServer.spawnNpc(sp.serverLevel(), sp.position().add(look.x * 2, 0, look.z * 2), sp.getYRot() + 180, "land");
                    plotNpc = v == null ? -1 : v.getId();
                    com.rtshop.economy.Economy.setWallet(sp, 500000);
                    com.rtshop.land.PlotBrowser.handle(sp, com.rtshop.land.PlotBrowser.OPEN, 0);
                });
                wait = 30;
            }
            case 1 -> {
                check("the land merchant's lot window opens", ps != null, mc.screen);
                if (ps != null) {
                    int n = com.rtshop.land.CastlePlots.def().tiles.size();
                    check("castle lots are listed (" + n + ") and the window fits", ps.countForTest("castle") == n && ps.fitsForTest(), ps.countForTest("castle"));
                    shot(mc, "84_plots_castle_map");
                    ps.showForTest(0, 0, 302);
                    ps.zoomForTest(0.25);
                }
                wait = 30;
            }
            case 2 -> {
                shot(mc, "85_plots_castle_selected");
                if (ps != null) ps.showForTest(0, 1, 302);
                wait = 30;
            }
            case 3 -> {
                // 모드팩 전체(멀리 보기 모드 포함)에서는 땅 미리보기를 만드는 데 10초 넘게 걸리기도 한다 → 30초까지 기다린다
                if (ps != null && !ps.previewReadyForTest() && previewWaits++ < 30) {
                    step--;
                    wait = 20;
                    return;
                }
                check("the preview map of the chosen lot arrives", ps != null && ps.previewReadyForTest(), "waited " + previewWaits + "s");
                shot(mc, "86_plots_preview_now");
                if (ps != null) ps.showForTest(0, 2, 302);
                wait = 5;
            }
            case 4 -> {
                shot(mc, "87_plots_preview_after");
                if (ps != null && ps.selectedForTest() != null) {
                    boughtLot = ps.selectedForTest().id();
                    ps.buyForTest(boughtLot);
                }
                wait = 60;
            }
            case 5 -> {
                var e = ps == null ? null : ps.selectedForTest();
                check("buying a castle lot from the window makes it yours", e != null && e.id() == boughtLot && "mine".equals(e.status()),
                        e == null ? "none" : e.status());
                shot(mc, "88_plots_bought");
                if (ps != null) ps.showForTest(2, 1, 0);
                wait = 10;
            }
            case 6 -> {
                if (!SHOP_TAB_379) {
                    // 3.79: [상점 토지] 탭 — 성 지도 위 기존 가판대 (11-28 11:21), 3.82: 남동문 광장 7곳 + 북쪽 광장 2곳
                    shot(mc, "89_plots_starter_tab");
                    SHOP_TAB_379 = true;
                    if (ps != null) {
                        ps.showForTest(3, 0, -1);
                        ps.zoomForTest(2.5);
                    }
                    step--;
                    wait = 20;
                    return;
                }
                var se = ps == null ? null : ps.selectedForTest();
                check("3.79/3.82 the lot window has a [Shop lots] tab with the 9 market stalls (7 of the south-east gate square + 2 of the north square), priced at twice the deed (stall 1, 5×5 = 7,810 G, base rent 15% = 1,172 G)",
                        ps != null && ps.countForTest("shop") == 9 && se != null && "shop".equals(se.kind()) && se.price() == 7810 && se.rent() == 1172,
                        ps == null ? mc.screen : ps.countForTest("shop") + " " + (se == null ? "none" : se.kind() + " " + se.price() + " " + se.rent()));
                shot(mc, "89d_plots_shop_lots");
                if (ps != null) ps.showForTest(1, 1, 0);
                ShopNet.CHANNEL.sendToServer(new com.rtshop.net.PlotActionPacket(com.rtshop.land.PlotBrowser.BACK, 0));
                wait = 20;
            }
            case 7 -> {
                check("[◀ 토지 상점] goes back to the land shop", mc.screen instanceof ShopScreen ss && "land".equals(ss.shopIdForEdit()), mc.screen);
                shot(mc, "89b_land_shop_back");
                ShopNet.CHANNEL.sendToServer(new com.rtshop.net.ShopEditActionPacket(com.rtshop.shop.ShopEditor.OPEN, "land", ""));
                wait = 20;
            }
            case 8 -> {
                check("an OP can edit the merchant's items and prices from the shop window", mc.screen instanceof ShopEditScreen se && se.rowsForTest() > 0,
                        mc.screen);
                check("the shop editor's columns (price, toggles, category, ✕) all fit in the window", mc.screen instanceof ShopEditScreen se2 && se2.fitsForTest(),
                        mc.screen);
                shot(mc, "89c_shop_editor");
                wait = 5;
            }
            case 9 -> {
                mc.setScreen(null);
                wait = 5;
            }
            default -> {
                mc.setScreen(null);
                int id = plotNpc;
                onServer(mc, sp -> {
                    var e = sp.serverLevel().getEntity(id);
                    if (e != null) e.discard();
                    com.rtshop.land.ShopLots.uninstall(sp.server);
                });
                wait = 10;
            }
        }
    }

    private static boolean SHOP_TAB_379;

    /** 플레이어 상점: 주인 화면(가방에서 올리기 + NPC 가격 비교), 진열, 손님 화면, 사기. */
    private static void pshopStep(Minecraft mc, int k) {
        PlayerShopScreen ps = mc.screen instanceof PlayerShopScreen s ? s : null;
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                onServer(mc, sp -> {
                    net.minecraft.world.item.Item ware = null;
                    for (ShopData d : ShopServer.shops().values()) {
                        for (ShopData.Entry e : d.entries) {
                            if (e.buyable && !e.stack.hasTag() && e.stack.getMaxStackSize() == 64 && e.price > 0) {
                                ware = e.stack.getItem();
                                break;
                            }
                        }
                        if (ware != null) break;
                    }
                    pshopWare = ware;
                    net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                    BlockPos pos = BlockPos.containing(sp.getX() + look.x * 2, sp.getY(), sp.getZ() + look.z * 2);
                    sp.serverLevel().setBlock(pos, com.rtshop.enhance.ModEnhance.PSHOP.get().defaultBlockState()
                            .setValue(com.rtshop.pshop.PlayerShopBlock.FACING, sp.getDirection().getOpposite()), 3);
                    if (sp.serverLevel().getBlockEntity(pos) instanceof com.rtshop.pshop.PlayerShopBlockEntity be) {
                        be.owner = sp.getUUID();
                        be.ownerName = sp.getGameProfile().getName();
                    }
                    pshopPos = pos;
                    if (ware != null) sp.getInventory().add(new ItemStack(ware, 48));
                    com.rtshop.economy.Economy.setWallet(sp, 500000);
                    com.rtshop.pshop.PlayerShops.open(sp, pos);
                });
                wait = 30;
            }
            case 1 -> {
                check("the owner's player shop window opens", ps != null && ps.ownerForTest() && ps.fitsForTest(), mc.screen);
                check("the owner window shows the hired clerk", ps != null && !ps.employeeForTest().isEmpty(), ps == null ? "none" : ps.employeeForTest());
                if (ps != null && pshopWare != null) ps.bagSelectForTest(pshopWare);
                wait = 10;
            }
            case 2 -> {
                check("listing from the bag shows the NPC shops that sell it", ps != null && ps.npcCountForTest() > 0, ps == null ? "none" : ps.npcCountForTest());
                shot(mc, "90_pshop_owner_bag");
                if (ps != null) ps.addForTest(3, 32);
                wait = 20;
            }
            case 3 -> {
                check("the owner lists 32 items", ps != null && ps.listingsForTest() == 1 && ps.stockForTest(0) == 32, ps == null ? "none" : ps.stockForTest(0));
                if (ps != null) ps.selectForTest(0);
                wait = 5;
            }
            case 4 -> {
                check("the owner's stand panel: every button and box fits inside the window", ps != null && ps.fitsForTest(), mc.screen);
                shot(mc, "91_pshop_owner_stand");
                mc.setScreen(null);
                BlockPos pos = pshopPos;
                onServer(mc, sp -> {
                    if (sp.serverLevel().getBlockEntity(pos) instanceof com.rtshop.pshop.PlayerShopBlockEntity be) {
                        be.owner = java.util.UUID.nameUUIDFromBytes("rtshop-test-shop-owner".getBytes());
                        be.ownerName = "Merchant_Kim";
                        be.name = "김씨네 잡화";
                        var e = com.rtshop.pshop.Employees.hire(sp.serverLevel(), pos, be);
                        var v = e == null ? null : sp.serverLevel().getEntity(e.entity);
                        pshopClerk = v == null ? -1 : v.getId();
                    }
                });
                wait = 20;
            }
            case 5 -> {
                net.minecraft.world.entity.Entity clerk = pshopClerk >= 0 ? mc.level.getEntity(pshopClerk) : null;
                check("placing the stand hired a clerk who stands by it", clerk != null && clerk.hasCustomName(), pshopClerk);
                if (clerk != null) {
                    mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, clerk.getEyePosition());
                    shot(mc, "91b_pshop_clerk");
                    mc.gameMode.interact(mc.player, clerk, net.minecraft.world.InteractionHand.MAIN_HAND);
                }
                wait = 25;
            }
            case 6 -> {
                check("right-clicking the clerk opens the same shop window", ps != null && !ps.employeeForTest().isEmpty() && ps.workingForTest(),
                        ps == null ? mc.screen : ps.employeeForTest());
                check("another player's shop opens as a buyer", ps != null && !ps.ownerForTest(), mc.screen);
                if (ps != null) {
                    ps.selectForTest(0);
                    shot(mc, "92_pshop_buyer");
                    ps.buyForTest(5);
                }
                wait = 20;
            }
            case 7 -> {
                check("buying 5 lowers the stock to 27", ps != null && ps.stockForTest(0) == 27, ps == null ? "none" : ps.stockForTest(0));
                shot(mc, "93_pshop_bought");
                wait = 5;
            }
            default -> {
                mc.setScreen(null);
                BlockPos pos = pshopPos;
                onServer(mc, sp -> {
                    if (pos != null) {
                        if (sp.serverLevel().getBlockEntity(pos) instanceof com.rtshop.pshop.PlayerShopBlockEntity be) be.listings.clear();
                        sp.serverLevel().removeBlock(pos, false);
                    }
                });
                wait = 10;
            }
        }
    }


    private static volatile String ruleProbe = "";
    private static volatile int RULES_UPD_39414;

    /** 조합법·전리품 편집기 (OP): 조합법 막기·만들기, 상자 확률 보기·바꾸기. */
    private static void rulesStep(Minecraft mc, int k) {
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                onServer(mc, sp -> com.rtshop.rules.RulesEditor.handle(sp, com.rtshop.rules.RulesEditor.RECIPE_OPEN, "", ""));
                wait = 40;
            }
            case 1 -> {
                RecipeEditScreen rs = mc.screen instanceof RecipeEditScreen r ? r : null;
                check("the recipe editor opens with the server's recipes", rs != null && rs.totalForTest() > 500, rs == null ? mc.screen : rs.totalForTest());
                shot(mc, "90_recipes_list");
                if (rs != null) {
                    rs.searchForTest("minecraft:tnt", 0);
                    rs.blockForTest("minecraft:tnt");
                }
                wait = 5;
            }
            case 2 -> {
                RecipeEditScreen rs = mc.screen instanceof RecipeEditScreen r ? r : null;
                check("searching finds TNT and it can be blocked", rs != null && rs.rowsForTest() >= 1 && rs.isBlockedForTest("minecraft:tnt"));
                shot(mc, "91_recipes_block_tnt");
                if (rs != null) {
                    RecipeMakeScreen ms = new RecipeMakeScreen(rs, null, null);
                    mc.setScreen(ms);
                    ms.fillForTest(new String[]{"minecraft:dirt", "minecraft:dirt", "minecraft:dirt", "", "minecraft:stick", "", "", "", ""},
                            "minecraft:bread", 3, true);
                }
                wait = 5;
            }
            case 3 -> {
                shot(mc, "92_recipes_make");
                if (mc.screen instanceof RecipeMakeScreen ms) ms.doneForTest();
                wait = 5;
            }
            case 4 -> {
                RecipeEditScreen rs = mc.screen instanceof RecipeEditScreen r ? r : null;
                check("the new recipe is in the list", rs != null && rs.rowsForTest() >= 1);
                shot(mc, "93_recipes_custom");
                RULES_UPD_39414 = FreezeWatchClient.recipeUpdates;
                if (rs != null) rs.saveForTest();
                wait = 40;
            }
            case 5 -> {
                boolean tntGone = mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("minecraft:tnt")).isEmpty();
                boolean mine = mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("rtshop:custom/minecraft_bread")).isPresent();
                check("after saving, the client's recipes change too (TNT gone, new bread recipe there; JEI sees the same)", tntGone && mine,
                        tntGone + " " + mine);
                check("3.94.14 CR-1 saving the recipe rules sends the recipes to the game once (one JEI restart, not two)",
                        FreezeWatchClient.recipeUpdates - RULES_UPD_39414 == 1, FreezeWatchClient.recipeUpdates - RULES_UPD_39414);
                // 되돌리기
                onServer(mc, sp -> {
                    try {
                        com.rtshop.rules.RecipeRules.save(new com.rtshop.rules.RecipeRules.Rules());
                        com.rtshop.rules.RecipeRules.applyAndSync(sp.server);
                    } catch (Exception e) {
                        RtShop.LOGGER.warn("[rtshop-clienttest] could not reset recipe rules", e);
                    }
                });
                mc.setScreen(null);
                wait = 30;
            }
            case 6 -> {
                check("resetting the rules gives TNT back", mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("minecraft:tnt")).isPresent());
                onServer(mc, sp -> com.rtshop.rules.RulesEditor.handle(sp, com.rtshop.rules.RulesEditor.LOOT_OPEN, "", ""));
                wait = 30;
            }
            case 7 -> {
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                check("the loot editor opens with the chest loot tables", ls != null && ls.tablesForTest() > 10, ls == null ? mc.screen : ls.tablesForTest());
                if (ls != null) ls.selectForTest("minecraft:chests/simple_dungeon");
                wait = 40;
            }
            case 8 -> {
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                check("the dungeon chest odds are measured and shown", ls != null && ls.loadedForTest() && ls.rowsForTest() > 5);
                shot(mc, "94_loot_dungeon");
                if (ls != null) {
                    ls.setForTest("minecraft:saddle", 1, 0, 1, 1);
                    ls.setForTest("minecraft:diamond", 2, 100, 1, 3);
                    ls.saveForTest();
                }
                wait = 40;
            }
            case 9 -> {
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                double d = ls == null ? -1 : ls.afterForTest("minecraft:diamond");
                double s = ls == null ? -1 : ls.afterForTest("minecraft:saddle");
                check("after saving: saddle 0%, diamond 100% in the dungeon chest", d > 0.99 && s <= 0, d + " " + s);
                shot(mc, "95_loot_changed");
                onServer(mc, sp -> {
                    try {
                        com.rtshop.rules.LootRules.save(new com.rtshop.rules.LootRules.Rules());
                    } catch (Exception e) {
                        RtShop.LOGGER.warn("[rtshop-clienttest] could not reset loot rules", e);
                    }
                });
                wait = 10;
            }
            // ---- C-5: 편집 창의 검색과 분류
            case 10 -> {
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                if (ls != null) {
                    int allRows = ls.rowsShownForTest();
                    ls.rowFilterForTest("saddle", "", 0);
                    int saddleRows = ls.rowsShownForTest();
                    ls.rowFilterForTest("", "", 1);
                    int soldRows = ls.rowsShownForTest();
                    ls.rowFilterForTest("", "", 2);
                    int unsoldRows = ls.rowsShownForTest();
                    ls.rowFilterForTest("", "food", 0);
                    int foodRows = ls.rowsShownForTest();
                    check("loot editor: a table's rows can be searched and narrowed by item kind and by 'sold in shops'",
                            allRows > 5 && saddleRows == 1 && soldRows + unsoldRows == allRows && foodRows >= 1 && foodRows < allRows,
                            allRows + " saddle " + saddleRows + " sold " + soldRows + " unsold " + unsoldRows + " food " + foodRows);
                } else {
                    check("loot editor: a table's rows can be searched and narrowed by item kind and by 'sold in shops'", false, mc.screen);
                }
                wait = 8;
            }
            case 11 -> {
                shot(mc, "95b_loot_row_filters");
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                if (ls != null) {
                    ls.rowFilterForTest("", "", 0);
                    int allTables = ls.tablesForTest();
                    ls.tableFilterForTest(1, false);
                    int chestTables = ls.shownTablesForTest();
                    ls.tableFilterForTest(2, false);
                    int mobTables = ls.shownTablesForTest();
                    ls.tableFilterForTest(0, true);
                    int editedTables = ls.shownTablesForTest();
                    check("loot editor: the table list splits into chests and mobs, and 'edited only' hides untouched tables",
                            chestTables > 10 && mobTables > 10 && chestTables + mobTables == allTables && editedTables < allTables,
                            chestTables + " + " + mobTables + " of " + allTables + ", edited " + editedTables);
                    ls.tableFilterForTest(0, false);
                    ls.findItemForTest("saddle");
                }
                wait = 40;
            }
            case 12 -> {
                LootEditScreen ls = mc.screen instanceof LootEditScreen l ? l : null;
                check("loot editor: searching by item lists only the loot tables that contain it (saddle: the dungeon chest is there, most tables are not)",
                        ls != null && ls.foundReadyForTest() && ls.shownHasForTest("minecraft:chests/simple_dungeon")
                                && ls.shownTablesForTest() < ls.tablesForTest(),
                        ls == null ? mc.screen : ls.shownTablesForTest() + " of " + ls.tablesForTest());
                wait = 8;
            }
            case 13 -> {
                shot(mc, "95c_loot_find_by_item");
                mc.setScreen(null);
                onServer(mc, sp -> com.rtshop.rules.RulesEditor.handle(sp, com.rtshop.rules.RulesEditor.RECIPE_OPEN, "", ""));
                wait = 40;
            }
            case 14 -> {
                RecipeEditScreen rs = mc.screen instanceof RecipeEditScreen r ? r : null;
                if (rs != null) {
                    int total = rs.totalForTest();
                    rs.filterForTest("sold", "", "", "");
                    int soldN = rs.rowsForTest();
                    boolean soldOk = rs.rowsAllForTest("", 1);
                    rs.filterForTest("unsold", "", "", "");
                    int unsoldN = rs.rowsForTest();
                    rs.filterForTest("", "weapon", "", "minecraft");
                    int weaponN = rs.rowsForTest();
                    boolean weaponOk = rs.rowsAllForTest("weapon", -1);
                    int sideN = rs.sideCountForTest("kind:weapon");
                    check("recipe editor: 'sold in shops' / 'not in shops' split the whole list, filters combine (vanilla + weapons) and the side counts match",
                            rs.soldKnownForTest() > 20 && soldN > 0 && soldOk && soldN + unsoldN == total && weaponN > 3 && weaponOk && sideN == weaponN,
                            "sold " + soldN + " + " + unsoldN + " of " + total + ", weapons " + weaponN + " side " + sideN + " known " + rs.soldKnownForTest());
                } else {
                    check("recipe editor: 'sold in shops' / 'not in shops' split the whole list, filters combine (vanilla + weapons) and the side counts match", false, mc.screen);
                }
                wait = 8;
            }
            case 15 -> {
                shot(mc, "90b_recipes_filters");
                mc.setScreen(null);
                wait = 10;
            }
            default -> {
                mc.setScreen(null);
                wait = 10;
            }
        }
    }

    /** 영어로 바꿔서 뽑기 화면 글자가 버튼 밖으로 나가지 않는지 본다. */
    private static void englishStep(Minecraft mc, int k) {
        GachaScreen gs = mc.screen instanceof GachaScreen s ? s : null;
        switch (k) {
            case 0 -> {
                mc.setScreen(null);
                mc.options.languageCode = "en_us";
                mc.getLanguageManager().setSelected("en_us");
                mc.reloadResourcePacks();
                wait = 40;
            }
            case 1 -> {
                if (mc.getOverlay() != null) {
                    step--; // 다시 읽는 중
                    wait = 20;
                    return;
                }
                onServer(mc, sp -> com.rtshop.gacha.Gacha.open(sp, gachaNpc));
                wait = 20;
            }
            case 2 -> {
                if (gs != null) {
                    gs.showForTest(2, 0, -1);
                }
                wait = 12;
            }
            case 3 -> {
                shot(mc, "70_gacha_en_accessory");
                if (gs != null) {
                    check("English gacha tabs fit inside their buttons", gs.tabsFitForTest(), gs.tabsReportForTest());
                    gs.showForTest(2, 1, -1);
                }
                wait = 5;
            }
            case 4 -> {
                shot(mc, "71_gacha_en_tickets");
                if (gs != null) {
                    gs.showForTest(0, 2, -1);
                }
                wait = 5;
            }
            default -> {
                shot(mc, "72_gacha_en_dismantle");
                mc.setScreen(null);
                wait = 5;
            }
        }
    }

    private static void npcStep(Minecraft mc, int k) {
        String type = NPCS[k / 3];
        switch (k % 3) {
            case 0 -> {
                mc.setScreen(null);
                testNpc = -1;
                onServer(mc, sp -> {
                    net.minecraft.world.phys.Vec3 look = sp.getLookAngle();
                    net.minecraft.world.phys.Vec3 at = sp.position().add(look.x * 2, 0, look.z * 2);
                    var v = ShopServer.spawnNpc(sp.serverLevel(), at, sp.getYRot() + 180, type);
                    testNpc = v == null ? -2 : v.getId();
                });
                wait = 20;
            }
            case 1 -> {
                net.minecraft.world.entity.Entity e = testNpc >= 0 ? mc.level.getEntity(testNpc) : null;
                if (e == null) {
                    check("the " + type + " NPC can be summoned", false, "id " + testNpc);
                    return;
                }
                try {
                    net.minecraft.world.phys.EntityHitResult hit = new net.minecraft.world.phys.EntityHitResult(e, e.position().add(0, 1, 0));
                    var r = mc.gameMode.interactAt(mc.player, e, hit, net.minecraft.world.InteractionHand.MAIN_HAND);
                    if (!r.consumesAction()) {
                        mc.gameMode.interact(mc.player, e, net.minecraft.world.InteractionHand.MAIN_HAND);
                    }
                } catch (Throwable t) {
                    check("right-clicking the " + type + " NPC does not crash", false, t);
                }
                wait = 30;
            }
            default -> {
                if (testNpc >= 0) {
                    check("right-clicking the " + type + " NPC opens its window", mc.screen != null, mc.screen);
                    if (type.equals("farmer") || type.equals("fisher") || type.equals("food") || type.equals("blacksmith")) {
                        check("the " + type + " merchant (job quests) shows the [Quests] button on its shop window",
                                mc.screen != null && NpcButtons.questButtonForTest(mc.screen), mc.screen);
                    }
                    shot(mc, "60_npc_" + type);
                }
                int id = testNpc;
                onServer(mc, sp -> {
                    var e = sp.serverLevel().getEntity(id);
                    if (e != null) {
                        e.discard();
                    }
                });
                wait = 10;
            }
        }
    }

    private static ShopScreen shop(Minecraft mc) {
        return mc.screen instanceof ShopScreen s ? s : null;
    }

    private static void next(Minecraft mc) {
        if (step == 0) {
            // 4.0.0 (농부 땅): 화면 점검은 들판에 작물을 심고 거둔다 · 구획 규칙(2개 · 값 늘기)은 서버 점검 Test400Land 가 본다
            com.rtshop.farm.Farmland.exemptForTest = true;
            com.rtshop.land.PlotManager.oldRulesForTest = true;
        }
        if (SHADER_ONLY) {
            ClientShaderTest.run(mc, step);
            return;
        }
        if (ClientPerfTest.ENABLED) {
            ClientPerfTest.run(mc, step);
            return;
        }
        if (ClientDhTest.ENABLED) {
            ClientDhTest.run(mc, step);
            return;
        }
        // Fantasy 의 안내 대화창이 화면을 가로채면 닫는다 (강화 모루 장면 중에는 그대로 둠)
        if (step < NPC_END + 3 || step > ENH_END) {
            closeForeign(mc);
        }
        switch (step) {
            case 0 -> wait = 100; // 월드가 다 뜰 때까지
            case 1 -> {
                onServer(mc, sp -> {
                    // 시험 중에 밤이 되어 몬스터에게 죽지 않도록: 낮으로 고정, 몬스터 안 생김, 무적
                    sp.serverLevel().setDayTime(1000);
                    sp.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, sp.server);
                    sp.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, sp.server);
                    sp.getAbilities().invulnerable = true;
                    sp.onUpdateAbilities();
                    for (net.minecraft.world.entity.Entity e : sp.serverLevel().getEntities(sp, sp.getBoundingBox().inflate(64),
                            e -> e instanceof net.minecraft.world.entity.monster.Enemy)) {
                        e.discard();
                    }
                    sp.getInventory().clearContent();
                    Economy.setWallet(sp, 128_450);
                    EconomyData.get(sp.server).setBank(sp.getUUID(), 300_000);
                    Economy.setWallet(sp, 128_450);
                    sp.getInventory().add(starred(Items.WHEAT, 24, 3));
                    sp.getInventory().add(starred(Items.WHEAT, 40, 2));
                    sp.getInventory().add(starred(Items.WHEAT, 64, 1));
                    sp.getInventory().add(starred(Items.WHEAT, 12, 0));
                    sp.getInventory().add(starred(Items.CARROT, 33, 2));
                    sp.getInventory().add(SeedRules.license(new ItemStack(Items.CARROT, 16)));
                    sp.getInventory().add(SeedRules.license(new ItemStack(Items.WHEAT_SEEDS, 32)));
                    sp.getInventory().add(fish(Items.COD, 5, 3.0F, "common"));
                    sp.getInventory().add(fish(Items.COD, 4, 96.0F, "common"));
                    sp.getInventory().add(fish(Items.SALMON, 1, 50.0F, "golden"));
                    sp.getInventory().add(new ItemStack(Items.BREAD, 20));
                    sp.getInventory().add(new ItemStack(Items.IRON_SWORD));
                    sp.getInventory().add(new ItemStack(Items.BUCKET, 3));
                    Economy.issueCheck(sp, 2_500);
                    sp.getInventory().add(new ItemStack(ModItems.LAND_DEED.get(), 2));
                    sp.getInventory().add(new ItemStack(ModItems.LARGE_LAND_DEED.get(), 1));
                    // 퀘스트 HUD 용: 진행 중(처치), 진행 중(대화), 완료 가능(납품) 퀘스트 하나씩
                    com.rtshop.quest.QuestManager.forceComplete(sp, "job_swordsman_1");
                    com.rtshop.quest.QuestManager.forceComplete(sp, "job_swordsman_2");
                    com.rtshop.quest.QuestManager.forceComplete(sp, "job_cook_1");
                    com.rtshop.quest.QuestManager.accept(sp, "job_swordsman_3", null);
                    com.rtshop.quest.QuestManager.accept(sp, "tutorial_1", null); // 직업 선행 퀘스트는 전투·생활 하나씩이라 대화 퀘스트는 튜토리얼로
                    com.rtshop.quest.QuestManager.accept(sp, "job_cook_2", null);
                    // 3.87: 요리사 2단계는 빵을 건네는 대신 직접 만들기 — 다 만든 것으로 (완료 가능)
                    com.rtshop.quest.QuestManager.bump(sp, com.rtshop.quest.QuestDef.Type.CRAFT, o -> o.target.equals("minecraft:bread"), 64);
                    // 3.95.0: 모드팩에서 이 줄들이 떨어졌을 때의 까닭을 보려고 서버 쪽 상태를 적어 둔다
                    com.rtshop.job.JobData.Entry je = com.rtshop.job.Jobs.entry(sp);
                    setupDiag = "cook2 active=" + (com.rtshop.quest.QuestManager.progressOf(sp, "job_cook_2") != null) + " done=" + com.rtshop.quest.QuestManager.isCompleted(sp, "job_cook_2")
                            + " loaded=" + com.rtshop.quest.QuestManager.loaded().quests.containsKey("job_cook_2") + " attendDue=" + com.rtshop.attendance.Attendance.dueToday(sp)
                            + " jobs=" + je.combat + "/" + je.life + " active=" + com.rtshop.quest.QuestManager.progressOf(sp).active.keySet();
                });
                mc.setScreen(null);
                wait = 40;
            }
            case 2 -> {
                check("server-side setup worked", serverError == null, serverError);
                check("the wallet reached the client (minus the 2,500 G check)", ClientEconomy.wallet == 128_450 - 2_500, ClientEconomy.wallet);
                List<com.rtshop.net.QuestHudPacket.Entry> hudAll = ClientQuestHud.entries;
                List<com.rtshop.net.QuestHudPacket.Entry> hud = hudAll.stream().filter(x -> !x.id().startsWith("_")).toList();
                check("the quest HUD reminds of today's attendance until it is taken", hudAll.stream().anyMatch(x -> x.id().equals("_attend")),
                        hudAll.stream().map(com.rtshop.net.QuestHudPacket.Entry::id).toList() + " · " + setupDiag + " · auto report " + ClientQuestHud.lastReportForTest);
                var nextQ = hudAll.stream().filter(x -> x.id().startsWith("_next:")).findFirst().orElse(null);
                check("the quest HUD also tells which NPC has the next quest to take", nextQ != null && !nextQ.turnIn().isEmpty() && !nextQ.title().isEmpty(),
                        nextQ == null ? "none" : nextQ.turnIn() + " / " + nextQ.title());
                // 3.85 (사용자 11-29 M-14 · M-40): 받은 순서가 아니라 우선순위대로 — 처음 안내가 직업 선행 퀘스트보다 먼저, 같은 갈래는 이야기 차례대로
                check("the quest HUD receives the active quests by priority (tutorial before job quests), not in the order they were taken", hud.size() == 3
                        && hud.get(0).id().equals("tutorial_1") && hud.get(1).id().equals("job_swordsman_3") && hud.get(2).id().equals("job_cook_2"),
                        hud.stream().map(com.rtshop.net.QuestHudPacket.Entry::id).toList() + " · " + setupDiag);
                check("the quest HUD shows a finished quest as ready to hand in", hud.size() == 3 && hud.get(2).ready() && !hud.get(0).ready(), setupDiag);
                shot(mc, "01_hud");
                HudEditScreen hudEdit = new HudEditScreen();
                mc.setScreen(hudEdit);
                if (mc.screen instanceof HudEditScreen hs) {
                    ClientConfig cfg = ClientConfig.get();
                    hs.select(HudEditScreen.QUEST);
                    double before = cfg.questHudScale;
                    double beforeW = cfg.questHudWidth;
                    hs.mouseScrolled(0, 0, 1);
                    check("the quest HUD can be resized in the HUD editor", cfg.questHudScale > before && cfg.questHudWidth > beforeW, cfg.questHudScale);
                    cfg.questHudScale = before;
                    cfg.questHudWidth = beforeW;
                    cfg.clampQuest();
                    hs.clickRow2ForTest(1);
                    check("the number of quests to show opens as a list", hs.popupForTest() != null && hs.popupForTest().sizeForTest() == 5);
                    if (hs.popupForTest() != null) {
                        hs.popupForTest().pickForTest("3");
                    }
                    // 글꼴: 기본 + 게임·모드가 가진 글꼴
                    hs.clickRow3ForTest(0);
                    check("the HUD font opens as a list of the fonts in this game", hs.popupForTest() != null
                            && HudFonts.available().contains("minecraft:uniform"), HudFonts.available());
                    if (hs.popupForTest() != null) {
                        hs.popupForTest().pickForTest("minecraft:uniform");
                    }
                    check("picking a font changes the quest HUD font", "minecraft:uniform".equals(cfg.questHudFont), cfg.questHudFont);
                    // 글자 크기: 너비는 그대로
                    double w0 = cfg.questHudWidth;
                    hs.clickRow3ForTest(1);
                    if (hs.popupForTest() != null) {
                        hs.popupForTest().pickForTest("125");
                    }
                    check("picking a text size changes only the text size", Math.abs(cfg.questHudScale - 1.25) < 1e-6 && cfg.questHudWidth == w0,
                            cfg.questHudScale + " " + cfg.questHudWidth);
                    hs.select(HudEditScreen.GOLD);
                    hs.clickRow3ForTest(1);
                    if (hs.popupForTest() != null) {
                        hs.popupForTest().pickForTest("80");
                    }
                    check("the Gold display has its own text size", Math.abs(cfg.hudTextScale - 0.8) < 1e-6, cfg.hudTextScale);
                    cfg.hudTextScale = 1.0;
                    hs.select(HudEditScreen.QUEST);
                    hs.clickRow3ForTest(0);
                }
                wait = 20;
            }
            case 3 -> {
                check("the HUD position editor opens", mc.screen instanceof HudEditScreen);
                shot(mc, "02_hud_edit");
                check("each HUD can use its own language (English / Korean regardless of the game language)",
                        "+ 3 more (quest journal)".equals(HudLang.tr("en_us", "rtshop.qhud.more", 3))
                                && HudLang.tr("ko_kr", "rtshop.qhud.more", 3).startsWith("+ 3개 더"), HudLang.tr("en_us", "rtshop.qhud.more", 3));
                storyLangSeen = "?";
                onServer(mc, sp -> storyLangSeen = com.rtshop.story.StoryText.langOf(sp) + "|" + sp.getPersistentData().getString(com.rtshop.story.StoryText.TAG));
                RtShop.LOGGER.info("[rtshop-clienttest] story language the server knows: {}", storyLangSeen);
                ClientConfig hc = ClientConfig.get();
                hc.questHudFont = "";
                hc.questHudScale = ClientConfig.QDEF_SCALE;
                hc.clampQuest();
                mc.setScreen(null);
                onServer(mc, com.rtshop.quest.QuestManager::reset);
                onServer(mc, sp -> ShopServer.openShop(sp, "farmer", -1));
                wait = 40;
            }
            case 4 -> {
                check("the farmer shop opens", shop(mc) != null, mc.screen);
                shot(mc, "03_farmer_buy_grid");
                if (shop(mc) != null) {
                    shop(mc).debugView(false, false, false);
                }
                wait = 10;
            }
            case 5 -> {
                shot(mc, "04_farmer_buy_list");
                if (shop(mc) != null) {
                    shop(mc).debugView(true, true, false);
                }
                wait = 10;
            }
            case 6 -> {
                shot(mc, "05_farmer_sell_grid");
                if (shop(mc) != null) {
                    shop(mc).debugView(true, false, true);
                }
                wait = 10;
            }
            case 7 -> {
                check("the quantity dialog opens on the sell tab", shop(mc) != null);
                shot(mc, "06_farmer_sell_dialog");
                mc.setScreen(null);
                onServer(mc, sp -> ShopServer.openShop(sp, "food", -1));
                wait = 40;
            }
            case 8 -> {
                check("the food shop opens", shop(mc) != null, mc.screen);
                shot(mc, "07_food_buy_grid");
                if (shop(mc) != null) {
                    shop(mc).debugView(true, false, false);
                }
                wait = 10;
            }
            case 9 -> {
                shot(mc, "08_food_sell_list");
                mc.setScreen(null);
                onServer(mc, sp -> ShopServer.openShop(sp, "fisher", -1));
                wait = 40;
            }
            case 10 -> {
                check("the fisher shop opens", shop(mc) != null, mc.screen);
                if (shop(mc) != null) {
                    shop(mc).debugView(true, false, false);
                }
                wait = 10;
            }
            case 11 -> {
                shot(mc, "09_fisher_sell_list");
                mc.setScreen(null);
                onServer(mc, sp -> ShopServer.openShop(sp, "blacksmith", -1));
                wait = 40;
            }
            case 12 -> {
                check("the blacksmith shop opens", shop(mc) != null, mc.screen);
                shot(mc, "10_blacksmith_buy_grid");
                mc.setScreen(null);
                onServer(mc, sp -> ShopServer.openShop(sp, "land", -1));
                wait = 40;
            }
            case 13 -> {
                check("the land shop opens", shop(mc) != null, mc.screen);
                shot(mc, "11_land_shop");
                mc.setScreen(null);
                onServer(mc, sp -> ShopServer.openBank(sp, -1));
                wait = 40;
            }
            case 14 -> {
                check("the bank opens", mc.screen instanceof BankScreen, mc.screen);
                shot(mc, "12_bank");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    ItemStack deed = new ItemStack(ModItems.LAND_DEED.get(), 1);
                    LandManager.useDeed(sp, deed, DeedItem.Type.NORMAL);
                    LandData.Land land = LandManager.landAt(sp.serverLevel(), sp.blockPosition());
                    landId = land == null ? -1 : land.id;
                    LandManager.openScreen(sp);
                });
                wait = 40;
            }
            case 15 -> {
                check("the land settings screen opens", mc.screen instanceof LandScreen, mc.screen);
                shot(mc, "13_land_settings");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    // 플레이어가 바라보는 방향과 상관없이 항상 토지 안쪽에 상자를 둔다
                    BlockPos pos = sp.blockPosition().relative(sp.getDirection(), 2);
                    LandData.Land land = LandManager.landAt(sp.serverLevel(), sp.blockPosition());
                    if (land != null && !land.claims.isEmpty()) {
                        LandData.Claim c = land.claims.get(0);
                        int cx = Math.max(c.x0 + 1, Math.min(c.x1 - 1, pos.getX()));
                        int cz = Math.max(c.z0 + 1, Math.min(c.z1 - 1, pos.getZ()));
                        pos = new BlockPos(cx, pos.getY(), cz);
                        if (pos.equals(sp.blockPosition())) {
                            pos = pos.offset(cx + 1 < c.x1 ? 1 : -1, 0, 0);
                        }
                    }
                    // 상자 위가 막혀 있으면(나무 기둥 · 바위 속) 바닐라 규칙상 열리지 않는다 — 시험 땅은 무작위 지형이므로 위 칸을 비운다 (팩 15 의 눈 덮인 숲에서 실패)
                    sp.serverLevel().setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
                    sp.serverLevel().setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
                    chestPos = pos;
                    LandManager.openStorage(sp, pos);
                });
                wait = 40;
            }
            case 16 -> {
                check("a chest on my land opens", mc.screen instanceof AbstractContainerScreen, mc.screen);
                check("...and offers the PIN button to the owner", ClientLand.canSetPin && ClientLand.containerPos != null);
                shot(mc, "14_chest_pin_button");
                if (mc.player != null) {
                    mc.player.closeContainer();
                }
                BlockPos pos = chestPos == null ? mc.player.blockPosition() : chestPos;
                mc.setScreen(new PinScreen(pos, PinScreen.Mode.SET, false));
                wait = 10;
            }
            case 17 -> {
                check("the PIN setup screen opens", mc.screen instanceof PinScreen);
                shot(mc, "15_pin_set");
                BlockPos pos = chestPos == null ? mc.player.blockPosition() : chestPos;
                mc.setScreen(new PinScreen(pos, PinScreen.Mode.ENTER, false));
                wait = 10;
            }
            case 18 -> {
                check("the PIN entry screen opens", mc.screen instanceof PinScreen);
                shot(mc, "16_pin_enter");
                mc.setScreen(null);
                wait = 10;
            }
            // ---- 여기부터는 실제 패킷을 보내 서버까지 왕복시켜 본다 (구매, 판매, 입금, 토지 권한, PIN, 명령어)
            case 19 -> {
                onServer(mc, sp -> ShopServer.openShop(sp, "farmer", -1));
                wait = 40;
            }
            case 20 -> {
                ShopScreen screen = shop(mc);
                check("the farmer shop opens again", screen != null);
                if (screen != null) {
                    ShopData d = screen.debugData();
                    int idx = find(d, Items.WHEAT_SEEDS, true);
                    before = ClientEconomy.wallet;
                    expected = idx < 0 ? -1 : before - 3L * d.entries.get(idx).price;
                    if (idx >= 0) {
                        ShopNet.CHANNEL.sendToServer(new TransactionPacket(d.id, d.version, idx, false, 3, 0));
                    }
                }
                wait = 20;
            }
            case 21 -> {
                check("buying through the shop screen charges the listed price", expected >= 0 && ClientEconomy.wallet == expected,
                        ClientEconomy.wallet + " (expected " + expected + ")");
                ShopScreen screen = shop(mc);
                expected = -1;
                if (screen != null && mc.player != null) {
                    ShopData d = screen.debugData();
                    int idx = find(d, Items.WHEAT, false);
                    ItemStack best = ItemStack.EMPTY;
                    for (ItemStack st : mc.player.getInventory().items) {
                        if (st.is(Items.WHEAT) && SeedRules.star(st) == 3) {
                            best = st;
                        }
                    }
                    if (idx >= 0 && !best.isEmpty()) {
                        ShopData.Entry e = d.entries.get(idx);
                        long key = d.variantKey(e, best);
                        before = ClientEconomy.wallet;
                        expected = before + ShopData.revenue(key / 100.0, 2);
                        ShopNet.CHANNEL.sendToServer(new TransactionPacket(d.id, d.version, idx, true, 2, key));
                    }
                }
                wait = 20;
            }
            case 22 -> {
                check("selling 3-star wheat pays the 3-star price", expected >= 0 && ClientEconomy.wallet == expected,
                        ClientEconomy.wallet + " (expected " + expected + ")");
                ShopScreen screen = shop(mc);
                expected = -1;
                if (screen != null && mc.player != null) {
                    ShopData d = screen.debugData();
                    int idx = find(d, Items.WHEAT, false);
                    ItemStack plainWheat = new ItemStack(Items.WHEAT);
                    long owned = 0;
                    for (ItemStack st : mc.player.getInventory().items) {
                        if (st.is(Items.WHEAT) && SeedRules.star(st) == 0) {
                            owned += st.getCount();
                        }
                    }
                    if (idx >= 0 && owned > 0) {
                        ShopData.Entry e = d.entries.get(idx);
                        before = ClientEconomy.wallet;
                        expected = before + ShopData.revenue(d.variantKey(e, plainWheat) / 100.0, owned);
                        ShopNet.CHANNEL.sendToServer(new SellAllPacket(d.id, d.version, new int[]{idx}, new long[]{d.variantKey(e, plainWheat)}));
                    }
                }
                wait = 20;
            }
            case 23 -> {
                check("'sell all' sells the listed rows", expected >= 0 && ClientEconomy.wallet == expected,
                        ClientEconomy.wallet + " (expected " + expected + ")");
                mc.setScreen(null);
                wait = 10; // 화면을 닫았다는 알림이 서버에 먼저 도착하도록 잠시 기다린다
            }
            case 24 -> {
                onServer(mc, sp -> ShopServer.openBank(sp, -1));
                wait = 40;
            }
            case 25 -> {
                check("the bank opens again", mc.screen instanceof BankScreen);
                before = ClientEconomy.bank;
                ShopNet.CHANNEL.sendToServer(new BankPacket(true, 1_000));
                wait = 20;
            }
            case 26 -> {
                check("a deposit moves gold into the bank", ClientEconomy.bank == before + 1_000, ClientEconomy.bank);
                mc.setScreen(null);
                if (mc.player != null) {
                    mc.player.connection.sendCommand("rtshop land");
                }
                wait = 40;
            }
            case 27 -> {
                check("/rtshop land opens the land settings", mc.screen instanceof LandScreen, mc.screen);
                ShopNet.CHANNEL.sendToServer(new LandActionPacket(landId, LandManager.ACT_SET_DEFAULT, "", LandData.CONTAINER | LandData.USE));
                wait = 20;
            }
            case 28 -> {
                onServer(mc, sp -> {
                    LandData.Land land = LandManager.landAt(sp.serverLevel(), sp.blockPosition());
                    serverPerms = land == null ? -2 : land.defaultPerms;
                });
                wait = 10;
            }
            case 29 -> {
                check("changing permissions on the screen reaches the server", serverPerms == (LandData.CONTAINER | LandData.USE), serverPerms);
                shot(mc, "17_land_settings_changed");
                mc.setScreen(null);
                if (chestPos != null) {
                    ShopNet.CHANNEL.sendToServer(new PinActionPacket(chestPos, PinActionPacket.SET, "2468"));
                }
                wait = 20;
            }
            case 30 -> {
                onServer(mc, sp -> serverPin = chestPos != null && LandManager.hasPin(sp.serverLevel(), chestPos));
                wait = 10;
            }
            case 31 -> {
                check("setting a PIN from the client locks the chest on the server", serverPin);
                if (mc.player != null) {
                    mc.player.connection.sendCommand("rtshop hud");
                }
                wait = 20;
            }
            case 32 -> {
                check("/rtshop hud opens the position editor", mc.screen instanceof HudEditScreen, mc.screen);
                mc.setScreen(null);
                before = ClientEconomy.wallet;
                if (mc.player != null) {
                    mc.player.connection.sendCommand("rtshop check 300");
                }
                wait = 20;
            }
            case 33 -> {
                check("/rtshop check turns carried gold into a check", ClientEconomy.wallet == before - 300, ClientEconomy.wallet);
                if (mc.player != null) {
                    mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                }
                wait = 20;
            }
            case 34 -> {
                shot(mc, "18_inventory_marks");
                mc.setScreen(null);
                wait = 10;
            }
            // ---- 실제 클라이언트의 우클릭으로 작물 수확 (클라이언트 예측 -> 서버 처리 -> 다시 심기)
            case 35 -> {
                onServer(mc, sp -> {
                    BlockPos crop = sp.blockPosition().relative(sp.getDirection().getOpposite(), 2);
                    // 모드팩 전체의 세계는 지형이 매번 다르다: 작물 자리가 언덕 속이나 나무 밑(어두운 곳)이면 밀이 버티지 못해
                    // 다시 심은 것이 곧 뽑힌다 ("block after harvest: air"). 그 칸 위를 하늘까지 비워 둔다.
                    int cropSkyTop = sp.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, crop.getX(), crop.getZ());
                    for (int cropSkyY = Math.max(cropSkyTop, crop.getY() + 1); cropSkyY >= crop.getY(); cropSkyY--) {
                        sp.serverLevel().setBlock(new BlockPos(crop.getX(), cropSkyY, crop.getZ()), Blocks.AIR.defaultBlockState(), 3);
                    }
                    sp.serverLevel().setBlock(crop.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), 3);
                    sp.serverLevel().setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7), 3);
                    CropData.get(sp.serverLevel()).mark(CropData.dim(sp.serverLevel()), crop);
                    cropPos = crop;
                });
                wait = 20;
            }
            case 36 -> {
                if (cropPos != null && mc.player != null && mc.gameMode != null) {
                    mc.player.getInventory().selected = 8;
                    mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(cropPos), Direction.UP, cropPos, false));
                }
                wait = 20;
            }
            case 37 -> {
                onServer(mc, sp -> {
                    BlockState st = sp.serverLevel().getBlockState(cropPos);
                    boolean replanted = st.is(Blocks.WHEAT) && st.getValue(CropBlock.AGE) == 0
                            && CropData.get(sp.serverLevel()).isMarked(CropData.dim(sp.serverLevel()), cropPos);
                    harvest = replanted ? "ok" : "block after harvest: " + st;
                });
                wait = 10;
            }
            case 38 -> {
                check("right-clicking a ripe crop from a real client harvests and replants it", "ok".equals(harvest), harvest);
                onServer(mc, sp -> {
                    sp.server.getPlayerList().op(sp.getGameProfile());
                    com.rtshop.quest.QuestEditor.open(sp);
                });
                wait = 20;
            }
            case 39 -> {
                check("the quest editor opens for an operator", mc.screen instanceof QuestEditScreen, mc.screen);
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_4", 0);
                    check("a tutorial quest loads into the editor", s.hasDraftForTest());
                }
                wait = 5;
            }
            case 40 -> {
                shot(mc, "20_qedit_basic");
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_4", 1);
                    s.openKeyPopupForTest();
                    check("the story tab lists every control key to insert", s.popupForTest() != null && s.popupForTest().sizeForTest() > 20);
                    if (s.popupForTest() != null) {
                        s.popupForTest().pickForTest("key.jump");
                    }
                    check("picking a key inserts {key:...} into the story", s.introForTest().contains("{key:key.jump}"), s.introForTest());
                    String shown = QuestText.keys("{key:key.jump}");
                    check("{key:...} shows the player's own key", shown.length() > 2 && !shown.contains("key."), shown);
                    s.openKeyPopupForTest();
                }
                wait = 5;
            }
            case 41 -> {
                shot(mc, "21_qedit_story");
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_3", 2);
                }
                wait = 5;
            }
            case 42 -> {
                shot(mc, "22_qedit_goals");
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_4", 3);
                }
                wait = 5;
            }
            case 43 -> {
                shot(mc, "23_qedit_rewards");
                mc.setScreen(null);
                onServer(mc, sp -> com.rtshop.quest.QuestManager.openDialog(sp, "quest_guide", -1));
                wait = 20;
            }
            case 44 -> {
                if (!questOfferStage) {
                    check("quests are talked through in the dialogue box: the guide's requests appear as choices",
                            mc.screen instanceof QuestTalkScreen qt && qt.viewsForTest() > 0 && qt.fitsForTest(), mc.screen);
                    shot(mc, "24_quest_window");
                    if (mc.screen instanceof QuestTalkScreen qt) {
                        boolean picked = qt.chooseForTest("quest");
                        int pages = qt.pagesForTest();
                        qt.skipForTest();
                        check("picking a request plays the giver's words page by page, then shows the request card with the answers to choose from",
                                picked && pages >= 1 && qt.modeForTest() == 2
                                        && qt.choiceCountForTest("accept") + qt.choiceCountForTest("turnin") + qt.choiceCountForTest("abandon") >= 1 && qt.fitsForTest(),
                                pages + " pages, mode " + qt.modeForTest());
                        questOfferStage = true; // 의뢰서가 그려진 뒤에 한 장 더 찍는다
                        wait = 6;
                        step--;
                        return;
                    }
                } else {
                    shot(mc, "24b_quest_offer");
                }
                mc.setScreen(null);
                onServer(mc, com.rtshop.quest.QuestEditor::open);
                wait = 20;
            }
            case 45 -> {
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_2", 1);
                    shot(mc, "25_qedit_story_after_fix");
                    s.saveTitleForTest("클라이언트에서 고친 제목");
                }
                wait = 30;
            }
            case 46 -> {
                com.rtshop.quest.QuestDef d = com.rtshop.quest.QuestManager.loaded().quests.get("tutorial_2");
                check("saving from the editor screen reaches the server and applies at once",
                        d != null && "클라이언트에서 고친 제목".equals(d.title), d == null ? null : d.title);
                check("after a successful save the editor is no longer marked unsaved",
                        mc.screen instanceof QuestEditScreen s && !s.isDirtyForTest());
                shot(mc, "26_qedit_saved");
                mc.setScreen(null);
                onServer(mc, com.rtshop.quest.QuestEditor::open);
                wait = 20;
            }
            case 47 -> {
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("tutorial_2", 2);
                    s.openTypePopupForTest();
                }
                wait = 3;
            }
            case 48 -> {
                shot(mc, "27_qedit_goal_popup");
                if (mc.screen instanceof QuestEditScreen s) {
                    // 3.87: 해 보는 목표가 더해져 10 → 18 · 4.5.0: 호위 (ESCORT) 는 이야기 자료에서만 쓰고 편집기 목록에는 없음
                    int kinds = (int) java.util.Arrays.stream(com.rtshop.quest.QuestDef.Type.values()).filter(t -> t != com.rtshop.quest.QuestDef.Type.ESCORT).count();
                    check("goal types open as a popup list with all " + kinds + " choices", s.popupForTest() != null && s.popupForTest().sizeForTest() == kinds,
                            s.popupForTest() == null ? "none" : s.popupForTest().sizeForTest());
                    if (s.popupForTest() != null) {
                        s.popupForTest().pickForTest("DELIVER");
                    }
                    check("picking from the popup closes it", s.popupForTest() == null);
                    s.openFirstGoalPickerForTest();
                }
                wait = 5;
            }
            case 49 -> {
                check("the item picker opens from a delivery goal", mc.screen instanceof PickerScreen, mc.screen);
                shot(mc, "28_pick_item");
                if (mc.screen instanceof PickerScreen p) {
                    p.searchForTest("minecraft:bread");
                    check("searching the item picker narrows the list", p.shownForTest() == 1, p.shownForTest());
                    p.pickFirstForTest();
                }
                wait = 5;
            }
            case 50 -> {
                check("picking an item fills the goal and returns to the editor",
                        mc.screen instanceof QuestEditScreen s && "minecraft:bread".equals(s.firstGoalTargetForTest()),
                        mc.screen instanceof QuestEditScreen s2 ? s2.firstGoalTargetForTest() : mc.screen);
                if (mc.screen instanceof QuestEditScreen s) {
                    s.selectForTest("job_mage_6", 2);   // 3.85: 「첫 사냥」의 첫 목표는 이제 장비 상인과 이야기 → 첫 목표가 처치인 퀘스트로
                }
                wait = 3;
            }
            case 51 -> {
                if (mc.screen instanceof QuestEditScreen s) {
                    s.openFirstGoalPickerForTest();
                }
                wait = 5;
            }
            case 52 -> {
                check("the monster picker opens from a kill goal", mc.screen instanceof PickerScreen, mc.screen);
                shot(mc, "29_pick_entity");
                if (mc.screen instanceof PickerScreen p) {
                    check("the monster picker lists many monsters", p.shownForTest() > 10, p.shownForTest());
                    p.searchForTest("minecraft:skeleton");
                }
                wait = 3;
            }
            case 53 -> {
                if (mc.screen instanceof PickerScreen p) {
                    p.pickFirstForTest();
                }
                wait = 5;
            }
            case 54 -> {
                String t = mc.screen instanceof QuestEditScreen s ? s.firstGoalTargetForTest() : null;
                check("picking a monster fills the kill goal", t != null && t.startsWith("minecraft:skeleton"), t);
                shot(mc, "30_qedit_after_pick");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    com.rtshop.job.JobData.get(sp.server).clear(sp.getUUID());
                    for (String id : com.rtshop.job.JobConfig.get().jobs.keySet()) {
                        com.rtshop.quest.QuestManager.setFlag(sp, "unlock_job_" + id, true);
                    }
                    net.minecraft.world.entity.npc.Villager v = com.rtshop.job.Jobs.spawnNpc(sp.serverLevel(),
                            sp.position().add(sp.getLookAngle().scale(2)), 0);
                    jobNpc = v == null ? -1 : v.getId();
                    com.rtshop.job.Jobs.open(sp, jobNpc);
                });
                wait = 20;
            }
            case 55 -> {
                check("the job screen opens at the job guide", mc.screen instanceof JobScreen, mc.screen);
                shot(mc, "31_jobs");
                if (mc.screen instanceof JobScreen s) {
                    s.selectForTest("combat", "warrior");
                }
                wait = 3;
            }
            case 56 -> {
                shot(mc, "32_jobs_warrior");
                if (mc.screen instanceof JobScreen s) {
                    s.pressForTest();
                }
                wait = 20;
            }
            case 57 -> {
                check("choosing a job from the screen works and the screen updates",
                        mc.screen instanceof JobScreen s && "warrior".equals(s.currentForTest("combat")), mc.screen);
                check("the warrior health bonus reaches the client", mc.player != null && Math.abs(mc.player.getMaxHealth() - 22.0F) < 1e-3,
                        mc.player == null ? null : mc.player.getMaxHealth());
                if (mc.screen instanceof JobScreen s) {
                    s.selectForTest("life", "farmer");
                }
                wait = 3;
            }
            case 58 -> {
                shot(mc, "33_jobs_life");
                if (mc.screen instanceof JobScreen s) {
                    s.selectForTest("combat", "mage");
                }
                wait = 3;
            }
            case 59 -> {
                shot(mc, "34_jobs_mage");
                mc.setScreen(null);
                onServer(mc, com.rtshop.job.JobEditor::open);
                wait = 20;
            }
            case 60 -> {
                check("the job editor opens for an operator", mc.screen instanceof JobEditScreen, mc.screen);
                if (mc.screen instanceof JobEditScreen s) {
                    s.showForTest("swordsman", 1);
                }
                wait = 3;
            }
            case 61 -> {
                shot(mc, "35_jedit_weapons");
                if (mc.screen instanceof JobEditScreen s) {
                    s.showForTest("tank", 0);
                }
                wait = 3;
            }
            case 62 -> {
                shot(mc, "36_jedit_params");
                if (mc.screen instanceof JobEditScreen s) {
                    s.showForTest("#types", 0);
                    s.addBySearchForTest("minecraft:netherite_axe", "");
                    check("a weapon that is not in the inventory can be found by search: it joins the list with its automatic type and the type list opens for it",
                            !s.overrideForTest("minecraft:netherite_axe").isEmpty() && s.popupForTest() != null, s.overrideForTest("minecraft:netherite_axe"));
                    PickerScreen ps = PickerScreen.weapons(s, v -> {
                    });
                    ps.init(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    int weaponsOnly = ps.shownForTest();
                    ps.narrowForTest(false);
                    int allItems = ps.shownForTest();
                    check("the weapon search shows weapons first and can widen to every item", weaponsOnly > 20 && weaponsOnly < allItems, weaponsOnly + " / " + allItems);
                    s.openFirstTypePopupForTest();
                    check("weapon types open as a popup list", s.popupForTest() != null && s.popupForTest().sizeForTest() >= 12);
                }
                wait = 3;
            }
            case LAST -> {
                shot(mc, "37_jedit_types");
                if (mc.screen instanceof JobEditScreen s) {
                    s.showCategoriesForTest(1);
                    int before = s.typeCountForTest();
                    s.addTypeForTest();
                    check("the job editor can add a new weapon type (category) that the per-job weapon table then uses",
                            s.typeCountForTest() == before + 1 && s.typeExistsForTest("custom_1") && s.dirtyForTest(), before + " -> " + s.typeCountForTest());
                    s.showCategoriesForTest(2);
                }
                mc.setScreen(null);
                onServer(mc, sp -> {
                    com.rtshop.job.Jobs.force(sp, "combat", "");
                    net.minecraft.world.entity.Entity e = sp.serverLevel().getEntity(jobNpc);
                    if (e != null) {
                        e.discard();
                    }
                    com.rtshop.quest.QuestManager.reset(sp);
                    com.rtshop.quest.QuestManager.openDialog(sp, "job", -1);
                });
                wait = 20;
            }
            case LAST + 1 -> {
                check("the job guide offers the 9 job quest lines", mc.screen instanceof QuestTalkScreen qt && qt.viewsForTest() >= 9,
                        mc.screen instanceof QuestTalkScreen qt2 ? qt2.viewsForTest() : mc.screen);
                shot(mc, "38_job_quests");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    com.rtshop.quest.QuestManager.forceComplete(sp, "job_swordsman_1");
                    com.rtshop.quest.QuestManager.forceComplete(sp, "job_swordsman_2");
                    com.rtshop.quest.QuestManager.openDialog(sp, "quest_sword_master", -1);
                });
                wait = 20;
            }
            case LAST + 2 -> {
                check("the sword master offers the next job quest", mc.screen instanceof QuestTalkScreen, mc.screen);
                boolean ef = net.minecraftforge.fml.ModList.get().isLoaded("epicfight");
                if (mc.screen instanceof QuestTalkScreen s) {
                    String raw = s.currentTextForTest();
                    long tips = QuestText.lines(raw).stream().filter(QuestText.Line::tip).count();
                    check("mod tips appear only when that mod is installed", ef ? tips > 0 : tips == 0, tips + " " + raw);
                    check("key names in the tips turn into the player's keys", !QuestText.lines(raw).toString().contains("{key:"), raw);
                }
                // 3.94.25 (JQ-2): "[모드:say]" 줄은 그 모드가 있을 때만 NPC 가 하는 말 (도움말 머리 없이), 없으면 안 보인다
                List<QuestText.Line> sayLines = QuestText.lines("말\n[rtshop:say] 그 모드가 있을 때만 하는 말 {key:key.jump}\n[rtshop] 도움말\n[no_such_mod_x:say] 안 보임\n[no_such_mod_x] 안 보임");
                check("3.94.25 JQ-2 a \"[mod:say]\" line is the NPC's own speech when that mod is installed (no tip header, keys filled in) and hidden when it is not",
                        sayLines.size() == 3 && !sayLines.get(0).tip() && !sayLines.get(1).tip() && sayLines.get(1).text().startsWith("그 모드가")
                                && !sayLines.get(1).text().contains("{key:") && sayLines.get(2).tip() && "rtshop".equals(sayLines.get(2).mod()), sayLines);
                List<String> missing = new ArrayList<>();
                try (java.io.InputStream in = ClientSelfTest.class.getResourceAsStream("/rtshop_defaults/quests/job_quests.json")) {
                    com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(
                            new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                    for (com.google.gson.JsonElement e : root.getAsJsonArray("quests")) {
                        com.google.gson.JsonObject o = e.getAsJsonObject();
                        for (String f : new String[]{"intro", "progress", "done"}) {
                            if (o.has(f)) {
                                for (String k : QuestText.missingKeys(o.get(f).getAsString())) {
                                    missing.add(o.get("id").getAsString() + ":" + k);
                                }
                            }
                        }
                    }
                } catch (Exception ex) {
                    missing.add("read failed: " + ex);
                }
                check("every key named in the job quest tips exists in this game", missing.isEmpty(), missing);
                shot(mc, "39_quest_mod_tips");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    com.rtshop.attendance.Attendance.reset(sp);
                    net.minecraft.world.entity.npc.Villager v = com.rtshop.shop.ShopServer.spawnNpc(sp.serverLevel(),
                            sp.position().add(sp.getLookAngle().scale(2)), sp.getYRot() + 180, "attendance");
                    com.rtshop.attendance.Attendance.open(sp, v == null ? -1 : v.getId());
                });
                wait = 20;
            }
            case LAST + 3 -> {
                check("talking to the attendance NPC opens the attendance window", mc.screen instanceof AttendanceScreen, mc.screen);
                if (mc.screen instanceof AttendanceScreen s) {
                    check("the attendance window lets you check in at the NPC", s.dataForTest().get("atNpc").getAsBoolean()
                            && !s.dataForTest().get("checkedToday").getAsBoolean() && s.dataForTest().getAsJsonArray("days").size() == 28);
                }
                shot(mc, "40_attendance");
                before = ClientEconomy.wallet;
                if (mc.screen instanceof AttendanceScreen s) {
                    s.clickForTest(com.rtshop.net.AttendanceActionPacket.CHECK_IN);
                }
                wait = 20;
            }
            case LAST + 4 -> {
                if (mc.screen instanceof AttendanceScreen s) {
                    check("checking in from the window works and gives the day-1 Gold", s.dataForTest().get("checkedToday").getAsBoolean()
                            && ClientEconomy.wallet - before == com.rtshop.attendance.AttendanceConfig.get().days.get(0).gold,
                            ClientEconomy.wallet - before);
                    shot(mc, "41_attendance_checked");
                    s.clickForTest(com.rtshop.net.AttendanceActionPacket.EDIT);
                } else {
                    check("the attendance window stays open after checking in", false, mc.screen);
                }
                wait = 20;
            }
            case LAST + 5 -> {
                check("the attendance editor opens for an operator", mc.screen instanceof AttendanceEditScreen, mc.screen);
                if (mc.screen instanceof AttendanceEditScreen s) {
                    s.selectForTest(0, 6);
                }
                wait = 5;
            }
            case LAST + 6 -> {
                shot(mc, "42_attendance_edit");
                if (mc.screen instanceof AttendanceEditScreen s) {
                    s.setGoldForTest("3333");
                    s.saveForTest();
                }
                wait = 20;
            }
            case LAST + 7 -> {
                check("saving in the attendance editor changes the reward table", com.rtshop.attendance.AttendanceConfig.get().days.get(6).gold == 3333,
                        com.rtshop.attendance.AttendanceConfig.get().days.get(6).gold);
                if (mc.screen instanceof AttendanceEditScreen s) {
                    s.selectForTest(1, 1);
                }
                wait = 5;
            }
            case LAST + 8 -> {
                shot(mc, "43_attendance_weekly");
                if (mc.screen instanceof AttendanceEditScreen s) {
                    s.selectForTest(2, 0);
                }
                wait = 5;
            }
            case LAST + 9 -> {
                shot(mc, "44_attendance_settings");
                mc.setScreen(null);
                onServer(mc, sp -> {
                    // 3.84: 무기 뽑기는 1장을 마친 뒤에 열린다 — 이 점검 동안만 마친 것으로 둔다 (LAST + 15 에서 되돌림)
                    ch1Had384 = com.rtshop.quest.QuestManager.hasFlag(sp, "story_ch1_done");
                    com.rtshop.quest.QuestManager.setFlag(sp, "story_ch1_done", true);
                    sp.getInventory().add(new ItemStack(com.rtshop.item.ModItems.TICKET_NORMAL.get(), 10));
                    sp.getInventory().add(new ItemStack(com.rtshop.item.ModItems.TICKET_HIGH.get(), 10));
                    net.minecraft.world.entity.npc.Villager v = com.rtshop.shop.ShopServer.spawnNpc(sp.serverLevel(),
                            sp.position().add(sp.getLookAngle().scale(-2)), sp.getYRot(), "gacha");
                    gachaNpc = v == null ? -1 : v.getId();
                    com.rtshop.gacha.Gacha.open(sp, gachaNpc);
                });
                wait = 20;
            }
            case LAST + 10 -> {
                check("talking to the gacha merchant opens the gacha window", mc.screen instanceof GachaScreen, mc.screen);
                shot(mc, "45_gacha");
                if (mc.screen instanceof GachaScreen s) {
                    check("the gacha window shows the tickets you carry", s.dataForTest().getAsJsonObject("tickets").getAsJsonArray("weapon").get(2).getAsInt() == 10);
                    s.pullForTest(0, 2, 10);
                }
                wait = 20;
            }
            case LAST + 11 -> {
                check("a premium 10-pull from the window shows 10 result cards", mc.screen instanceof GachaScreen s && s.resultsForTest() != null
                        && s.resultsForTest().size() == 10, mc.screen instanceof GachaScreen s2 ? s2.resultsForTest() : mc.screen);
                if (mc.screen instanceof GachaScreen s) {
                    s.revealForTest();
                }
                wait = 5;
            }
            case LAST + 12 -> {
                shot(mc, "46_gacha_result");
                if (mc.screen instanceof GachaScreen s) {
                    s.showForTest(0, 0, 2);
                }
                wait = 5;
            }
            case LAST + 13 -> {
                shot(mc, "47_gacha_odds");
                if (mc.screen instanceof GachaScreen s) {
                    s.showForTest(0, 2, -1);
                }
                wait = 5;
            }
            case LAST + 14 -> {
                shot(mc, "48_gacha_dismantle");
                if (mc.screen instanceof GachaScreen s) {
                    check("the dismantle tab lists the pulled items", s.dataForTest().getAsJsonArray("inventory").size() >= 1);
                    s.clickForTest();
                }
                wait = 20;
            }
            case LAST + 15 -> {
                onServer(mc, sp -> com.rtshop.quest.QuestManager.setFlag(sp, "story_ch1_done", ch1Had384));
                check("the gacha editor opens for an operator", mc.screen instanceof GachaEditScreen, mc.screen);
                if (mc.screen instanceof GachaEditScreen s) {
                    s.selectForTest(0, 0);
                }
                wait = 5;
            }
            case LAST + 16 -> {
                shot(mc, "49_gacha_edit");
                if (mc.screen instanceof GachaEditScreen s) {
                    s.selectForTest(3, 0);
                    s.simulateForTest(0, 2);
                }
                wait = 20;
            }
            case LAST + 17 -> {
                if (mc.screen instanceof GachaEditScreen s) {
                    check("the editor's simulation runs 1,000 pulls on the server", s.simForTest() != null
                            && s.simForTest().get("n").getAsInt() == 1000);
                }
                wait = 3;
            }
            case LAST + 18 -> {
                if (!gradeTabStage) {
                    shot(mc, "50_gacha_odds_edit");
                    if (mc.screen instanceof GachaEditScreen s) {
                        s.showTabForTest(5);
                        int before = s.gradeCountForTest();
                        s.addGradeForTest();
                        check("the gacha editor's [Grades] tab adds a custom grade to the list (a draft until saved)",
                                s.gradeCountForTest() == before + 1 && s.hasGradeForTest("custom_1") && s.dirtyForTest(), before + " -> " + s.gradeCountForTest());
                        gradeTabStage = true; // 등급 탭이 그려진 뒤에 한 장 찍는다
                        wait = 6;
                        step--;
                        return;
                    }
                } else {
                    shot(mc, "50b_gacha_grades");
                    if (mc.screen instanceof GachaEditScreen s) {
                        int with = s.gradeCountForTest();
                        s.removeGradeForTest("custom_1");
                        check("...and deleting it takes it off the list again", !s.hasGradeForTest("custom_1") && s.gradeCountForTest() == with - 1, s.gradeCountForTest());
                    }
                }
                mc.setScreen(null);
                wait = 5;
            }
            default -> {
                if (step > LAST + 18 && step <= FX_END) {
                    gachaStep(mc, step - LAST - 19);
                    return;
                }
                if (step > FX_END && step <= NPC_END) {
                    npcStep(mc, step - FX_END - 1);
                    return;
                }
                if (step > NPC_END && step <= ENH_END) {
                    enhanceStep(mc, step - NPC_END - 1);
                    return;
                }
                if (step > ENH_END && step <= PLOT_END) {
                    plotStep(mc, step - ENH_END - 1);
                    return;
                }
                if (step > PLOT_END && step <= PS_END) {
                    pshopStep(mc, step - PLOT_END - 1);
                    return;
                }
                if (step > PS_END && step <= RULE_END) {
                    rulesStep(mc, step - PS_END - 1);
                    return;
                }
                if (step > RULE_END && step <= X_END) {
                    ClientSelfTest2.run(mc, step - RULE_END - 1);
                    return;
                }
                if (step > X_END && step <= X_END + EN_STEPS) {
                    englishStep(mc, step - X_END - 1);
                    return;
                }
                if (step == X_END + EN_STEPS + 1) {
                    check("no server-side error happened", serverError == null, serverError);
                    finish(mc);
                    return;
                }
                // 사진이 디스크에 다 써질 때까지 조금 기다렸다가 끈다
                if (step > X_END + EN_STEPS + 40) {
                    done = true;
                    mc.stop();
                }
            }
        }
    }

    private static int find(ShopData d, Item item, boolean seed) {
        for (int i = 0; i < d.entries.size(); i++) {
            ShopData.Entry e = d.entries.get(i);
            if (e.stack.is(item) && SeedRules.isLicensed(e.stack) == seed && (seed ? e.buyable : e.sellable)) {
                return i;
            }
        }
        return -1;
    }

    static void finish(Minecraft mc) {
        // 3.94.6 SG-1: 화면 점검이 도는 동안 안전망이 막은 오류가 없어야 한다 (화면 쪽 처리기 · 패킷 처리 · 함께 도는 서버 쪽 모두)
        check("3.94.6 SG-1 no RT Shop event handler or packet task threw during the whole screen test (the safety net caught nothing)",
                com.rtshop.util.Safe.total() == 0, com.rtshop.util.Safe.lines());
        // 3.94.8 (DC-7): 화면 점검 내내 오간 RT Shop 패킷이 바닐라 한도(서버 → 화면 1 MiB · 화면 → 서버 32 KiB)의 75% 안 — 넘으면 그 사람의 연결이 끊긴다
        check("3.94.8 DC-7 every RT Shop packet sent during the screen test stays under 75% of the vanilla size limits (1 MiB to the client, 32 KiB to the server)",
                (SHADER_ONLY || ClientPerfTest.ENABLED || ClientDhTest.ENABLED || !com.rtshop.net.ShopNet.MAX_BYTES.isEmpty()) && com.rtshop.net.ShopNet.oversized().isEmpty(), com.rtshop.net.ShopNet.sizeReport());
        List<String> out = new ArrayList<>();
        out.add(SHADER_ONLY ? "RT Shop client self-test (shader on: " + ClientShaderTest.shaderState() + ")" : "RT Shop client self-test");
        out.addAll(LINES);
        out.add("");
        out.add(failed == 0 ? "RESULT: ALL PASS (" + passed + " checks)" : "RESULT: FAILED (" + failed + " of " + (passed + failed) + " checks)");
        try {
            Files.write(mc.gameDirectory.toPath().resolve(SHADER_ONLY ? "rtshop-shadertest.txt" : ClientPerfTest.ENABLED ? "rtshop-perf-client-checks.txt"
                    : ClientDhTest.ENABLED ? "rtshop-dh-client.txt" : "rtshop-clienttest.txt"), out, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            RtShop.LOGGER.error("[rtshop-clienttest] could not write the result file", t);
        }
        RtShop.LOGGER.info("[rtshop-clienttest] {}", out.get(out.size() - 1));
        if (!SHADER_ONLY) com.rtshop.util.MixinAudit.runIfAsked("client");   // 4.9.4: CI 의 모드팩 시험에서만 — 숨은 깨진 믹스인 찾기
        if (step < LAST) {
            step = LAST; // 월드에 못 들어간 경우에도 종료 절차로 넘어간다
            done = true;
            mc.stop();
        }
    }
}
