package com.rtshop.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.rtshop.RtShop;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.world.item.Item;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** 모드 버스 이벤트(클라이언트 전용): Gold HUD 와 단축키 등록. */
@Mod.EventBusSubscriber(modid = RtShop.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {
    }

    // 다른 모드의 단축키와 겹치지 않도록 기본값은 "지정 안 됨". 조작 설정에서 원하는 키를 넣으면 된다.
    public static final KeyMapping HUD_KEY = new KeyMapping("key.rtshop.hud", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    public static final KeyMapping LAND_KEY = new KeyMapping("key.rtshop.land", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");

    public static final KeyMapping JOB_KEY = new KeyMapping("key.rtshop.job", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    public static final KeyMapping QUEST_KEY = new KeyMapping("key.rtshop.quest", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    public static final KeyMapping PVP_KEY = new KeyMapping("key.rtshop.pvp", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    /** 3.71: 보스 등장 연출 건너뛰기 (기본 Enter — 바닐라가 게임 화면에서 쓰지 않는 키). */
    public static final KeyMapping SKIP_KEY = new KeyMapping("key.rtshop.skip_scene", InputConstants.KEY_RETURN, "key.categories.rtshop");
    /** 3.90 (M-36): 파티 화면 (기본 P) · 핑 (기본 마우스 휠 누르기 — 짧게 = 「여기로」, 꾹 = 네 가지에서 고름). 조작 설정에서 바꿀 수 있다. */
    public static final KeyMapping PARTY_KEY = new KeyMapping("key.rtshop.party", InputConstants.KEY_P, "key.categories.rtshop");
    public static final KeyMapping PING_KEY = new KeyMapping("key.rtshop.ping", InputConstants.Type.MOUSE, 2, "key.categories.rtshop");
    /** 4.0.0 (사용자 12-08 15:16 「화살 변경은 화살 바퀴로」): 짧게 = 다음 화살 (Shift = 앞) · 꾹 = 바퀴 (기본 Z — 바닐라가 쓰지 않는 키, 조작 설정에서 바꿈). */
    public static final KeyMapping ARROW_KEY = new KeyMapping("key.rtshop.arrow_wheel", net.minecraftforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, InputConstants.KEY_Z, "key.categories.rtshop");
    /** 4.0.0 (사용자 12-08 16:22 「분열 화살의 가로 세로와 화살 바퀴의 조작키도 변경할 수 있게」): 바퀴 없이 바로 다음 · 앞 화살, 분열 화살 가로/세로 — 처음엔 비워 둠 (조작 설정에서 정함). */
    public static final KeyMapping NEXT_ARROW_KEY = new KeyMapping("key.rtshop.arrow_next", net.minecraftforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    public static final KeyMapping PREV_ARROW_KEY = new KeyMapping("key.rtshop.arrow_prev", net.minecraftforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    public static final KeyMapping SPLIT_KEY = new KeyMapping("key.rtshop.split_dir", net.minecraftforge.client.settings.KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");
    /** 4.1.0: 스킬 트리 화면 (처음엔 비워 둠 — 직업 화면의 [스킬 트리] · /rtshop skills 로도 연다). */
    public static final KeyMapping SKILLS_KEY = new KeyMapping("key.rtshop.skills", InputConstants.UNKNOWN.getValue(), "key.categories.rtshop");

    @SubscribeEvent
    public static void onClientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(FastBufferFix::run);
        event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.register(com.rtshop.enhance.ModEnhance.MENU.get(), EnhanceScreen::new));
        event.enqueueWork(() -> {
            net.minecraft.client.gui.screens.MenuScreens.register(com.rtshop.magic.MagicRegistry.MENU.get(), MagicMenuScreen::new);
            // 공통 설정(구체를 Cinematic 작업대로 등록)이 끝난 뒤에 장면을 붙인다
            if (com.rtshop.magic.MagicRegistry.cinematic) CinematicOrb.register();
        });
    }

    @SubscribeEvent
    public static void onRegisterRenderers(net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(com.rtshop.magic.MagicRegistry.ORB_BE.get(), ArcaneOrbRenderer::new);
        event.registerBlockEntityRenderer(com.rtshop.enhance.ModEnhance.LEADERBOARD_BE.get(), LeaderboardRenderer::new);
        event.registerEntityRenderer(com.rtshop.story.Companions.TYPE.get(), CompanionRenderer::new);
        event.registerEntityRenderer(com.rtshop.arrow.EffectArrows.EFFECT_ARROW.get(), EffectArrowRenderer::new);   // 4.0.0
        event.registerEntityRenderer(com.rtshop.arrow.EffectArrows.FIRST_FLAME_ARROW.get(), FirstFlameRenderer::new);   // 4.0.0 최초의 불꽃
        event.registerEntityRenderer(com.rtshop.arrow.EffectArrows.ARROW_MINE.get(), MineRenderer::new);   // 4.4.0 지뢰
        event.registerEntityRenderer(com.rtshop.arrow.EffectArrows.SCATTER_PELLET.get(), PelletRenderer::new);   // 4.4.0 산탄 한 알
    }

    /** 4.4.2: 시련 공간의 하늘 알갱이 (반딧불이 · 불티 · 별빛). */
    @SubscribeEvent
    public static void onRegisterParticles(net.minecraftforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(com.rtshop.growth.TrialFx.FIREFLY.get(), s -> new AmbientGlowParticle.Provider(s, AmbientGlowParticle.Kind.FIREFLY));
        event.registerSpriteSet(com.rtshop.growth.TrialFx.EMBER.get(), s -> new AmbientGlowParticle.Provider(s, AmbientGlowParticle.Kind.EMBER));
        event.registerSpriteSet(com.rtshop.growth.TrialFx.TWINKLE.get(), s -> new AmbientGlowParticle.Provider(s, AmbientGlowParticle.Kind.TWINKLE));
        event.registerSpriteSet(com.rtshop.growth.TrialFx.DRIP.get(), s -> new AmbientGlowParticle.Provider(s, AmbientGlowParticle.Kind.DRIP));
    }

    /** 4.4.0: 사람 몸에 꽂힌 효과 화살의 색 띠. */
    @SubscribeEvent
    public static void onAddLayers(net.minecraftforge.client.event.EntityRenderersEvent.AddLayers event) {
        ArrowLooks.addLayers(event);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("gold", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                GoldHud.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("quests", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                QuestHud.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("pvp", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                PvpHud.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("party", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                PartyHud.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("party_pings", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                PartyClient.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("cinematic", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                Cinematic.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("notice", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                NoticeHud.renderHud(graphics, screenWidth, screenHeight));
        // 4.0.0: 지금 쏠 화살 (활 · 쇠뇌를 들 때만, 핫바 왼쪽)
        event.registerAbove(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.HOTBAR.id(), "arrow", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                ArrowHud.render(graphics, screenWidth, screenHeight));
        event.registerAboveAll("first_flame", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                FirstFlameFx.render(graphics, screenWidth, screenHeight));
        // 4.2.0: 직업 시련 (시련관 체력 · 튕겨내기 · 좁혀지는 고리)
        event.registerAboveAll("trial", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                TrialHud.render(graphics, screenWidth, screenHeight));
        // 4.5.0: 기습 습격 (무리의 남은 힘 줄 · 순위 · [합류] 쪽지)
        event.registerAboveAll("ambush", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                AmbushHud.render(graphics, screenWidth, screenHeight));
        // 4.5.0: 경매 알림 쪽지 (오른쪽 위)
        event.registerAboveAll("auction_notes", (gui, graphics, partialTick, screenWidth, screenHeight) ->
                AuctionNotes.render(graphics, screenWidth, screenHeight));
    }

    /** 별 등급과 '심기 전용' 표시를 모든 아이템 아이콘 위에 그릴 수 있게 등록한다 (표시할 것이 없으면 아무것도 그리지 않음). */
    @SubscribeEvent
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event) {
        for (Item item : ForgeRegistries.ITEMS) {
            event.register(item, ItemMarks::render);
        }
    }

    @SubscribeEvent
    public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(HUD_KEY);
        event.register(LAND_KEY);
        event.register(QUEST_KEY);
        event.register(JOB_KEY);
        event.register(PVP_KEY);
        event.register(SKIP_KEY);
        event.register(PARTY_KEY);
        event.register(PING_KEY);
        event.register(ARROW_KEY);
        event.register(NEXT_ARROW_KEY);
        event.register(PREV_ARROW_KEY);
        event.register(SPLIT_KEY);
        event.register(SKILLS_KEY);
    }
}
