package com.rtshop.client;

import com.rtshop.RtShop;
import com.rtshop.farm.FarmConfig;
import com.rtshop.farm.SeedRules;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** 클라이언트 전용 게임 이벤트: 보관함의 PIN 버튼, 아이템 설명(별 등급·씨앗), 단축키. */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    // ------------------------------------------------------------------ 보관함 PIN 버튼

    /**
     * 보관함 화면 위쪽에 붙는 "PIN 설정" 버튼.
     * 서버가 "이 보관함은 네 토지 안에 있다"고 알려 준 경우에만 보이고 눌린다.
     */
    private static final class PinButton extends AbstractWidget {
        private static final int BW = 62;
        private static final int BH = 14;
        private final AbstractContainerScreen<?> screen;

        PinButton(AbstractContainerScreen<?> screen) {
            super(0, 0, BW, BH, Component.empty());
            this.screen = screen;
        }

        private boolean shown() {
            return ClientLand.canSetPin && ClientLand.containerPos != null && ClientLand.containerId >= 0
                    && screen.getMenu() != null && screen.getMenu().containerId == ClientLand.containerId;
        }

        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float partial) {
            if (!shown()) {
                return;
            }
            int x = screen.getGuiLeft() + screen.getXSize() - BW;
            int y = Math.max(0, screen.getGuiTop() - BH - 2);
            this.setX(x);
            this.setY(y);
            boolean hover = Ui.inside(mx, my, x, y, BW, BH);
            String label = Component.translatable(ClientLand.hasPin ? "rtshop.pin.button_change" : "rtshop.pin.button_set").getString();
            int fill = hover ? Ui.C_WOOD_HI : Ui.C_WOOD;
            Ui.bevel(g, x, y, BW, BH, fill, ClientLand.hasPin ? Ui.C_GOLD : Ui.C_WOOD_HI, Ui.C_SHADOW);
            Minecraft mc = Minecraft.getInstance();
            String s = Ui.clip(UiFont.get(), label, BW - 4);
            g.drawString(UiFont.get(), s, x + (BW - UiFont.get().width(s)) / 2, y + 3, ClientLand.hasPin ? Ui.C_GOLD : Ui.C_CREAM, false);
        }

        @Override
        protected boolean clicked(double mx, double my) {
            return shown() && super.clicked(mx, my);
        }

        @Override
        public boolean isMouseOver(double mx, double my) {
            return shown() && super.isMouseOver(mx, my);
        }

        @Override
        public void onClick(double mx, double my) {
            BlockPos pos = ClientLand.containerPos;
            boolean has = ClientLand.hasPin;
            Minecraft mc = Minecraft.getInstance();
            if (pos == null || mc.player == null) {
                return;
            }
            mc.player.closeContainer();
            ClientLand.clear();
            mc.setScreen(new PinScreen(pos, PinScreen.Mode.SET, has));
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
        }
    }

    /** Spiral Abyss 층 선택 화면: 열릴 때 주간 보상 정보를 받아 오고, 화면 왼쪽 아래에 그린다. */
    @SubscribeEvent
    public static void onAbyssScreenInit(ScreenEvent.Init.Post event) {
        try {
            onAbyssScreenInit$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onAbyssScreenInit", rtshop$t);
        }
    }

    private static void onAbyssScreenInit$safe(ScreenEvent.Init.Post event) {
        if (AbyssPanel.isFloorScreen(event.getScreen())) {
            try {
                AbyssPanel.request();
            } catch (Throwable ignored) {
            }
        }
    }

    /** 층 선택 화면의 주간 보상 카드에서 [자세히 보기] 를 누르면 상세 창을 연다. */
    @SubscribeEvent
    public static void onAbyssScreenClick(ScreenEvent.MouseButtonPressed.Pre event) {
        try {
            onAbyssScreenClick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onAbyssScreenClick", rtshop$t);
        }
    }

    private static void onAbyssScreenClick$safe(ScreenEvent.MouseButtonPressed.Pre event) {
        if (AbyssPanel.isFloorScreen(event.getScreen()) && event.getButton() == 0) {
            try {
                if (AbyssPanel.click(event.getScreen(), event.getMouseX(), event.getMouseY())) event.setCanceled(true);
            } catch (Throwable ignored) {
            }
        }
    }

    @SubscribeEvent
    public static void onAbyssScreenRender(ScreenEvent.Render.Post event) {
        try {
            onAbyssScreenRender$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onAbyssScreenRender", rtshop$t);
        }
    }

    private static void onAbyssScreenRender$safe(ScreenEvent.Render.Post event) {
        if (AbyssPanel.isFloorScreen(event.getScreen())) {
            try {
                AbyssPanel.render(event.getGuiGraphics(), event.getScreen().width, event.getScreen().height, event.getMouseX(), event.getMouseY());
            } catch (Throwable ignored) {
            }
        }
    }

    /** Fantasy Mounts 퀘스트 대화창이 저절로 뜨지 않게 한다 (탈것을 처음 볼 때마다 뜨던 것). 설정에서 켤 수 있다. */
    @SubscribeEvent
    public static void onFantasyQuestPopup(ScreenEvent.Opening event) {
        try {
            onFantasyQuestPopup$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onFantasyQuestPopup", rtshop$t);
        }
    }

    private static void onFantasyQuestPopup$safe(ScreenEvent.Opening event) {
        if (event.getNewScreen() != null && !ClientConfig.get().fantasyQuestPopups
                && event.getNewScreen().getClass().getName().equals("com.bonfyre.fantasy.client.gui.QuestDialogueScreen")) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        try {
            onScreenInit$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onScreenInit", rtshop$t);
        }
    }

    private static void onScreenInit$safe(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof AbstractContainerScreen<?> acs) {
            event.addListener(new PinButton(acs));
        }
        // 인벤토리 위의 [퀘스트 수첩]: 어디서든 퀘스트 내용을 본다 (받기·완료·포기는 NPC 앞에서)
        if (event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen inv) {
            String label = net.minecraft.network.chat.Component.translatable("rtshop.quest.journal_button").getString();
            // 바닐라 단추는 게임 기본 글꼴로 그린다: 폭도 그 글꼴로 잰다 (창 글꼴로 재면 글자가 잘렸다)
            int w = Minecraft.getInstance().font.width(label) + 10;
            event.addListener(net.minecraft.client.gui.components.Button.builder(net.minecraft.network.chat.Component.literal(label), b -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    com.rtshop.client.ClientCmd.send("rtshop quest");
                }
            }).bounds(inv.getGuiLeft() + inv.getXSize() - w, inv.getGuiTop() - 16, w, 14).build());
        }
    }

    /**
     * 가방 창(크리에이티브 포함)의 왼쪽 위에 다른 모드가 붙이는 기능 단추 묶음(FTB Library 의 옆줄 단추: 팀·지도·날씨·시간 등)을 없앤다 (3.50).
     * 그 기능들은 저마다의 키로 여전히 쓸 수 있다. client.json 의 hideSidebarButtons 로 끌 수 있다.
     * 3.78 (사용자 11-28): Spiral Abyss 의 일지 단추(왼쪽 위의 나무 문장)도 숨긴다 — hideAbyssInventoryButton. 일지는 그 모드의 키로 열린다.
     */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onScreenInitLast(ScreenEvent.Init.Post event) {
        try {
            onScreenInitLast$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onScreenInitLast", rtshop$t);
        }
    }

    private static void onScreenInitLast$safe(ScreenEvent.Init.Post event) {
        try {
            if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen<?>)) return;
            ClientConfig cc = ClientConfig.get();
            int removed = 0, abyss = 0;
            for (net.minecraft.client.gui.components.events.GuiEventListener l : new java.util.ArrayList<>(event.getListenersList())) {
                if (cc.hideSidebarButtons && sidebarButton(l)) {
                    event.removeListener(l);
                    removed++;
                } else if (cc.hideAbyssInventoryButton && abyssButton(l)) {
                    event.removeListener(l);
                    abyss++;
                }
            }
            sidebarRemovedForTest = removed;
            abyssRemovedForTest = abyss;
        } catch (Throwable ignored) {
        }
    }

    public static int sidebarRemovedForTest = -1;
    public static int abyssRemovedForTest = -1;

    /** Spiral Abyss 가 가방 창에 붙이는 단추 (JournalNavigation.icon 이 만드는 이름 없는 Button). */
    static boolean abyssButton(Object widget) {
        String n = widget.getClass().getName();
        return n.startsWith("com.pla.spiral_abyss.");
    }

    static boolean sidebarButton(Object widget) {
        String n = widget.getClass().getName();
        return n.startsWith("dev.ftb.mods.ftblibrary.sidebar.");
    }

    /** 접속하면 내 스토리 언어를 서버에 알린다. */
    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        try {
            onLogin$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onLogin", rtshop$t);
        }
    }

    private static void onLogin$safe(ClientPlayerNetworkEvent.LoggingIn event) {
        HudLang.sendStoryLang();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        try {
            onLogout$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onLogout", rtshop$t);
        }
    }

    private static void onLogout$safe(ClientPlayerNetworkEvent.LoggingOut event) {
        com.rtshop.story.Examine.clientClear();
        ClientLand.clear();
        ClientQuestHud.clear();
        SpotClient.clear();
        PvpHud.clear();
        PartyClient.clear();
        RaidClient.abyss = null;
        ClientEconomy.wallet = 0;
        ClientEconomy.bank = 0;
    }

    // ------------------------------------------------------------------ 상호작용 뒤 1초: 공격하지 않는다 / 연출 중에는 창을 미룬다

    /** 이 모드의 창이나 연출이 마지막으로 떠 있던 때. */
    private static long uiSeenAt;
    /** 연출이 도는 동안 열리려던 창 (연출이 끝나면 연다). */
    private static net.minecraft.client.gui.screens.Screen deferredScreen;
    /** 점검용: 끄면 연출 중에도 창이 바로 열린다. */
    public static boolean holdScreens = true;

    private static boolean ours(net.minecraft.client.gui.screens.Screen s) {
        return s != null && s.getClass().getName().startsWith("com.rtshop.client.");
    }

    /** 상호작용 창을 닫은 지 1초가 안 됐는가 (창을 닫는 누름이 그대로 공격이 되어 NPC 나 옆 사람을 때리지 않게). */
    public static boolean attackGuard() {
        return System.currentTimeMillis() - uiSeenAt < 1000L;
    }

    public static boolean hasDeferredScreenForTest() {
        return deferredScreen != null;
    }

    @SubscribeEvent
    public static void onGuardTick(TickEvent.ClientTickEvent event) {
        try {
            onGuardTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onGuardTick", rtshop$t);
        }
    }

    private static void onGuardTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (ours(mc.screen) || hideHud()) uiSeenAt = System.currentTimeMillis();
        if (mc.screen == null && mc.player != null && attackGuard()) {
            while (mc.options.keyAttack.consumeClick()) {
            }
            mc.options.keyAttack.setDown(false);
        }
        if (deferredScreen != null && !Cinematic.holdsScreens()) {
            net.minecraft.client.gui.screens.Screen sc = deferredScreen;
            deferredScreen = null;
            if (mc.screen == null && mc.player != null) mc.setScreen(sc);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onGuardMouse(net.minecraftforge.client.event.InputEvent.MouseButton.Pre event) {
        try {
            onGuardMouse$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onGuardMouse", rtshop$t);
        }
    }

    private static void onGuardMouse$safe(net.minecraftforge.client.event.InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && event.getButton() == 0 && event.getAction() == 1 && attackGuard()) event.setCanceled(true);
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onGuardAttack(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        try {
            onGuardAttack$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onGuardAttack", rtshop$t);
        }
    }

    private static void onGuardAttack$safe(net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isAttack() && attackGuard()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onGuardOpening(ScreenEvent.Opening event) {
        try {
            onGuardOpening$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onGuardOpening", rtshop$t);
        }
    }

    private static void onGuardOpening$safe(ScreenEvent.Opening event) {
        if (!holdScreens || !Cinematic.holdsScreens() || !ours(event.getNewScreen())) return;
        deferredScreen = event.getNewScreen();
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------ 이야기 연출: 화면 흔들림, 보스 아이템 이야기

    /** 연출이 도는 동안에는 채팅·체력·핫바 같은 화면 요소를 숨긴다 (영화처럼). */
    /** 연출 중(이야기 장면·뽑기·강화 대성공 장면)에는 화면의 모든 표시(퀘스트 HUD, 다른 모드 표시 포함)를 잠시 끈다. */
    public static boolean hideHud() {
        Minecraft mc = Minecraft.getInstance();
        return Cinematic.active() || EnhanceGrandFx.running()
                || (mc.screen instanceof GachaScreen gs && gs.fxActiveForTest())
                || (mc.screen instanceof MagicGachaScreen ms && ms.fxActiveForTest()) || MagicClient.approachingForTest();
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onGuiPre(net.minecraftforge.client.event.RenderGuiEvent.Pre event) {
        try {
            onGuiPre$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onGuiPre", rtshop$t);
        }
    }

    private static void onGuiPre$safe(net.minecraftforge.client.event.RenderGuiEvent.Pre event) {
        // 3.96.0 (FB-1 2단계 「다 · 대화 카메라」): 카메라가 NPC 를 비추는 동안에는 핫바 · 체력 같은 표시도 숨긴다 (영화처럼 — 알림은 대화 창 위에 그대로)
        if (!hideHud() && !TalkCam.active()) return;
        // 화면 표시 전체를 건너뛰되, 이야기 장면만은 직접 그린다
        int sw = event.getWindow().getGuiScaledWidth(), sh = event.getWindow().getGuiScaledHeight();
        if (Cinematic.active()) Cinematic.render(event.getGuiGraphics(), sw, sh);
        if (EnhanceFx.active() && Minecraft.getInstance().screen == null) EnhanceFx.render(event.getGuiGraphics(), sw, sh);
        // 4.9.6: HUD 를 끄면 바닐라 비네트도 빠져 셰이더에서 화면 알파가 빈 칸이 하늘빛 · 남색으로 보였다 — 이 프레임 끝에 알파를 채운다 (ScreenAlpha)
        ScreenAlpha.hudHidden = true;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlayPre(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) {
        try {
            onOverlayPre$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onOverlayPre", rtshop$t);
        }
    }

    private static void onOverlayPre$safe(net.minecraftforge.client.event.RenderGuiOverlayEvent.Pre event) {
        if (!Cinematic.active()) return;
        net.minecraft.resources.ResourceLocation id = event.getOverlay().id();
        if (id.getNamespace().equals("rtshop") && id.getPath().equals("cinematic")) return;
        if (id.getPath().equals("vignette") || id.getPath().equals("frostbite") || id.getPath().equals("helmet")) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderHand(net.minecraftforge.client.event.RenderHandEvent event) {
        try {
            onRenderHand$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onRenderHand", rtshop$t);
        }
    }

    private static void onRenderHand$safe(net.minecraftforge.client.event.RenderHandEvent event) {
        if (Cinematic.active() || TalkCam.active()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onCameraAngles(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        try {
            onCameraAngles$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onCameraAngles", rtshop$t);
        }
    }

    private static void onCameraAngles$safe(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        float[] s = Cinematic.shake();
        if (s[0] != 0 || s[1] != 0) {
            event.setYaw(event.getYaw() + s[0]);
            event.setPitch(event.getPitch() + s[1]);
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOW)
    public static void onLoreTooltip(ItemTooltipEvent event) {
        try {
            onLoreTooltip$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onLoreTooltip", rtshop$t);
        }
    }

    private static void onLoreTooltip$safe(ItemTooltipEvent event) {
        try {
            // 무기 분류 (전투 직업의 무기 상성 기준)
            if (ClientConfig.get().weaponTypeTooltip) {
                com.rtshop.job.JobConfig jc = com.rtshop.job.JobConfig.get();
                String type = jc.weaponType(event.getItemStack());
                List<Component> tips = event.getToolTip();
                int at = Math.min(1, tips.size());
                if (com.rtshop.job.WeaponTypes.VANILLA.equals(type)) {
                    // 3.84 (M-37): 바닐라 무기 — 원래 종류와 함께 "직업 보정 없음"
                    String base = jc.baseWeaponType(event.getItemStack());
                    tips.add(at++, Component.translatable("rtshop.job.weapon_type_vanilla", com.rtshop.story.StoryText.tl(HudLang.storyCode(), jc.typeName(base)))
                            .withStyle(ChatFormatting.DARK_AQUA));
                } else if (!type.equals(com.rtshop.job.WeaponTypes.NONE) && !type.equals(com.rtshop.job.WeaponTypes.FIST)) {
                    tips.add(at++, Component.translatable("rtshop.job.weapon_type_line", com.rtshop.story.StoryText.tl(HudLang.storyCode(), jc.typeName(type)))
                            .withStyle(ChatFormatting.DARK_AQUA));
                }
                // 3.84 (M-34 · M-47 · M-64): 주문 물건(지팡이 · 주문서 · 두루마리)에는 직업 · 지팡이 규칙을 알린다
                spellLines(event.getItemStack(), tips, at);
            }
        } catch (Throwable ignored) {
        }
        try {
            // 3.87 (M-24 · M-61): 요리사가 만든 음식 — 누가 만들었는지와 보너스
            com.rtshop.job.CookMade.tooltip(event.getItemStack(), event.getToolTip());
        } catch (Throwable ignored) {
        }
        try {
            StoryClient.onTooltip(event);
        } catch (Throwable ignored) {
        }
        try {
            ItemNoteTips.onTooltip(event);
        } catch (Throwable ignored) {
        }
        try {
            FishPriceTips.onTooltip(event);   // 4.10.10: 물고기의 상점 매입가 (G)
        } catch (Throwable ignored) {
        }
    }

    /** 주문 물건의 설명 줄 (지팡이 · 주문서 · 두루마리): 지팡이의 위력 규칙과 지금 직업으로 쓰면 어떤지. 넣은 줄 수를 돌려준다. */
    /** 3.87: RPG 시리즈(Spell Engine) 주문을 내는 모드 — 그 주문은 룬 대신 Iron's Spells 마나를 쓴다 (compat/SpellMana · SpellEngineTweaks). */
    static final java.util.Set<String> RPG_SPELL_MODS = java.util.Set.of("wizards", "paladins", "spell_engine", "arsenal", "spellbladenext");

    public static int spellLines(ItemStack stack, List<Component> tips, int at) {
        String kind = com.rtshop.job.SpellItems.kind(stack);
        if (kind == null) return 0;
        int n = 0;
        at = Math.max(0, Math.min(at, tips.size()));
        String noStaff = com.rtshop.job.SpellItems.pct(com.rtshop.job.ClientJobCache.noStaffPower);
        if (com.rtshop.job.SpellItems.STAFF.equals(kind)) {
            tips.add(at + n++, Component.translatable("rtshop.spell.tip_staff", noStaff).withStyle(ChatFormatting.AQUA));
        } else if (com.rtshop.job.ClientJobCache.noStaffPower < 1) {
            tips.add(at + n++, Component.translatable("rtshop.spell.tip_no_staff", noStaff).withStyle(ChatFormatting.GRAY));
        }
        // 3.87 (사용자 11-29 09:51 "Rpg series의 마법을 시전할 때 룬 대신 iron's spells의 마나를 소모하게"): RPG 시리즈(Spell Engine) 주문 물건에는 룬 대신 마나라고
        try {
            net.minecraft.resources.ResourceLocation rid = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (rid != null && RPG_SPELL_MODS.contains(rid.getNamespace()) && net.minecraftforge.fml.ModList.get().isLoaded("irons_spellbooks")) {
                tips.add(at + n++, Component.translatable("rtshop.spell.tip_rpg_mana").withStyle(ChatFormatting.BLUE));
            }
        } catch (Throwable ignored) {
        }
        String power = com.rtshop.job.SpellItems.pct(com.rtshop.job.ClientJobCache.nonMagePower);
        String slow = com.rtshop.job.SpellItems.times(com.rtshop.job.ClientJobCache.nonMageCastTime);
        if (com.rtshop.job.ClientJobCache.spellLocked) {
            tips.add(at + n++, Component.translatable("rtshop.spell.tip_locked").withStyle(ChatFormatting.RED));
        } else if (!com.rtshop.job.ClientJobCache.mage) {
            tips.add(at + n++, Component.translatable("rtshop.spell.tip_non_mage", power, slow).withStyle(ChatFormatting.GOLD));
        } else {
            tips.add(at + n++, Component.translatable("rtshop.spell.tip_mage", power, slow).withStyle(ChatFormatting.DARK_GRAY));
        }
        return n;
    }

    // ------------------------------------------------------------------ 아이템 설명

    /**
     * 살펴보기 (3.78, W-13): 아직 살펴보지 않은 이야기 · 히든 물건은 이름과 설명을 모두 감추고 「처음 보는 물건」과 살펴보는 법만 보인다.
     * 다른 모드가 붙인 줄까지 감추도록 맨 나중에 (LOWEST).
     */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void onExamineTooltip(ItemTooltipEvent event) {
        try {
            onExamineTooltip$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onExamineTooltip", rtshop$t);
        }
    }

    private static void onExamineTooltip$safe(ItemTooltipEvent event) {
        try {
            if (!com.rtshop.story.Examine.clientUnknown(event.getItemStack())) return;
            List<Component> tips = event.getToolTip();
            tips.clear();
            tips.add(com.rtshop.story.Examine.unknownName());
            tips.add(Component.translatable("rtshop.examine.unknown_desc").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            String sec = com.rtshop.story.Examine.clientSeconds() == Math.rint(com.rtshop.story.Examine.clientSeconds())
                    ? String.valueOf((int) com.rtshop.story.Examine.clientSeconds()) : String.valueOf(com.rtshop.story.Examine.clientSeconds());
            tips.add(Component.translatable("rtshop.examine.hint", sec).withStyle(ChatFormatting.YELLOW));
        } catch (Throwable ignored) {
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        try {
            onTooltip$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onTooltip", rtshop$t);
        }
    }

    private static void onTooltip$safe(ItemTooltipEvent event) {
        try {
            ItemStack s = event.getItemStack();
            if (s.isEmpty()) {
                return;
            }
            List<Component> tips = event.getToolTip();
            int at = Math.min(1, tips.size());
            if (com.rtshop.gacha.Gacha.marked(s)) {
                String g = com.rtshop.gacha.Gacha.gradeOf(s);
                tips.add(at++, Component.translatable("rtshop.gacha.tip_mark", Component.literal(GachaColors.name(g)))
                        .withStyle(st -> st.withColor(GachaColors.of(g))));
                tips.add(at++, Component.translatable("rtshop.gacha.tip_nosell").withStyle(ChatFormatting.DARK_GRAY));
            }
            int star = SeedRules.star(s);
            if (star > 0) {
                tips.add(at++, Component.translatable("rtshop.tip.star", SeedRules.starText(star)).withStyle(ChatFormatting.YELLOW));
            }
            if (SeedRules.isLicensed(s)) {
                tips.add(at, Component.translatable(SeedRules.isDual(s) ? "rtshop.tip.seed_dual" : "rtshop.tip.seed")
                        .withStyle(ChatFormatting.GREEN));
            } else if (FarmConfig.get().requireShopSeeds && SeedRules.isPlantable(s)) {
                tips.add(at, Component.translatable(SeedRules.isDual(s) ? "rtshop.tip.not_seed_dual" : "rtshop.tip.not_seed")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        } catch (Throwable ignored) {
            // 설명 한 줄 때문에 게임이 멈추면 안 된다
        }
    }

    // ------------------------------------------------------------------ 단축키

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        try {
            onRenderTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onRenderTick", rtshop$t);
        }
    }

    private static void onRenderTick$safe(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) MagicClient.frame(event.renderTickTime);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        try {
            onClientTick$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("ClientEvents.onClientTick", rtshop$t);
        }
    }

    private static void onClientTick$safe(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) MagicClient.tick();
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ClientQuestHud.tick();   // 3.95.0 (FB-1): 목표를 다 채운 퀘스트 — 조용해지면 그 자리에서 보고 대화
        Minecraft mc = Minecraft.getInstance();
        while (ClientModEvents.HUD_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                mc.setScreen(new HudEditScreen());
            }
        }
        while (ClientModEvents.LAND_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.connection != null) {
                com.rtshop.client.ClientCmd.send("rtshop land");
            }
        }
        while (ClientModEvents.JOB_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.connection != null) {
                com.rtshop.client.ClientCmd.send("rtshop job");
            }
        }
        while (ClientModEvents.SKILLS_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.connection != null) {
                com.rtshop.client.ClientCmd.send("rtshop skills");
            }
        }
        while (ClientModEvents.PVP_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.connection != null) {
                com.rtshop.client.ClientCmd.send("pvp");
            }
        }
        while (ClientModEvents.QUEST_KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null && mc.player.connection != null) {
                com.rtshop.client.ClientCmd.send("rtshop quest");
            }
        }
    }
}
