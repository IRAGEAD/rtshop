package com.rtshop.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.RtShop;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * config/rtshop/client.json : Gold 표시 박스의 위치와 크기.
 * 값은 화면 크기에 대한 비율(0~1)이라 해상도나 GUI 배율이 달라도 같은 자리에 나온다.
 * 게임 안에서 /rtshop hud (또는 조작 설정의 단축키)로 끌어서 옮길 수 있다.
 */
public final class ClientConfig {
    private static final int CONFIG_VERSION = 2;
    public static final double DEF_X = 1669.0 / 1920.0;
    public static final double DEF_Y = 443.0 / 1004.0;
    public static final double DEF_W = 247.0 / 1920.0;
    public static final double DEF_H = 94.0 / 1004.0;

    public boolean hudEnabled = true;
    public double hudX = DEF_X;
    public double hudY = DEF_Y;
    public double hudWidth = DEF_W;
    public double hudHeight = DEF_H;

    // 퀘스트 HUD (진행 중인 퀘스트와 목표). 위치는 화면 비율, 크기는 글자 배율과 너비 비율.
    public static final double QDEF_W = 0.3;
    public static final double QDEF_X = 1 - QDEF_W - 0.004;
    public static final double QDEF_Y = 0.56;
    public static final double QDEF_SCALE = 0.9;
    public static final int QDEF_MAX = 3;
    public boolean questHudEnabled = true;
    public double questHudX = QDEF_X;
    public double questHudY = QDEF_Y;
    public double questHudWidth = QDEF_W;
    public double questHudScale = QDEF_SCALE;
    /** 한 번에 보일 퀘스트 수 (1~5). */
    public int questHudMax = QDEF_MAX;
    /** HUD 글꼴 ("" = 게임 기본 글꼴, 예: minecraft:uniform). */
    public String hudFont = "";
    public String questHudFont = "";
    /** Gold 표시의 글자 크기 배율 (상자 크기는 그대로, 0.5~1.5). 퀘스트 HUD 의 글자 크기는 questHudScale. */
    public double hudTextScale = 1.0;

    // 강화 정보 패널 (강화 창 옆 / 시네마틱 모루 장면 위). 위치는 화면 비율, -1 = 자동(강화 창 오른쪽 / 화면 오른쪽 가운데).
    public boolean enhPanelEnabled = true;
    public double enhPanelX = -1;
    public double enhPanelY = -1;
    /** 크기 배율 (0.6~1.5). */
    public double enhPanelScale = 1.0;
    /** 가방 창 왼쪽 위에 다른 모드가 붙이는 기능 단추 묶음을 숨긴다. */
    public boolean hideSidebarButtons = true;
    /** 가방 창 왼쪽 위의 Spiral Abyss 일지 단추를 숨긴다 (3.78, 사용자 11-28). 일지는 그 모드의 키로 여전히 열린다. */
    public boolean hideAbyssInventoryButton = true;
    /** Epic Fight 가 빈손을 '전투 선호 아이템'으로 나눠 맨손으로 블록을 칠 수 없게 되는 것을 바로잡는다 (3.91.2 — EfBareHand). */
    public boolean efBareHandMining = true;
    /** 화면보다 긴 설명 창(툴팁)을 줄여 맞추고, 그래도 넘치면 휠로 넘겨 본다 (3.78). */
    public boolean fitLongTooltips = true;
    /** Bosses'Rise 의 구르기 표시(핫바 오른쪽 초록 화살표)를 끄고 그 키를 한 번 풀어 준다 (3.78). */
    public boolean hideBossesRiseRoll = true;
    /** 그 키를 이미 한 번 풀었다 (다시 묶으면 그대로 둔다). */
    public boolean bossesRiseKeyCleared = false;
    /** Spiral Abyss 의 일지 창(` 키로 열리던 창)을 열지 않는다 (3.84, 사용자 11-29 "spiral abyss의 `단축키를 눌렀을 때 나오는 창 기능을 삭제"). */
    public boolean noAbyssJournal = true;
    /** 3.85 (M-5): 퀘스트 HUD 가 가리키는 자리를 지도 모드(Diorama)의 「퀘스트」 폴더에 넣는다. */
    public boolean questMapMarks = true;
    /** 그 키(`)를 이미 한 번 풀었다. */
    public boolean abyssKeyCleared = false;
    /** 바닐라의 튜토리얼 안내(화면 오른쪽 위: 움직이기 · 나무 캐기 · 가방 열기 …)를 띄우지 않는다 (3.84, 사용자 11-29). */
    public boolean hideVanillaTutorial = true;
    /** 보스 등장 때 카메라가 보스 곁에서 움직이는 3D 연출 (3.61). 끄면 화면 위의 2D 연출만 나온다. */
    public boolean bossCamera = true;
    /** RT Shop NPC 를 주민 대신 인물별 사람 모습으로 그린다 (3.61). 끄면 예전의 주민 모습. */
    public boolean npcLooks = true;
    /** 보스 음악이 겹치지 않게 한다 (3.63): 다른 모드의 보스 음악은 한 번에 하나만 흐르고, 그동안 배경 음악은 쉰다. 끄면 다른 모드의 음악에 손대지 않는다. */
    public boolean oneBossMusic = true;
    /** 3.88 배경 음악 (사용자 11-29 14:20): 오버월드에서 낮에는 Welcome to Oakhaven, 밤에는 Whispers of the Elderwood. 끄면 게임 본래의 음악이 흐른다. */
    public boolean bgmEnabled = true;
    /** 배경 음악의 소리 크기 0 ~ 1 (게임의 '음악' 소리 크기에 곱한다). 기본은 작게 0.3. 0 이면 끈다. '음악 및 소리' 설정 화면이나 /bgm 으로 바꾼다. */
    public double bgmVolume = BgmClient.DEFAULT_VOLUME;
    /** RT Shop NPC 의 이름표를 이 거리(칸) 안에서만 그린다 (3.64, 프레임). 0 이면 예전처럼 멀리서도(64칸) 그린다. */
    public int npcNameDistance = 16;
    /** 룬 제단 가운데의 빛나는 구슬의 색 (3.64): ice(달빛 은백, 기본 — 3.64.1 에서 사용자가 고름) · blue(별빛 푸른색) · gold(황금빛) · violet(자수정 보라) · jade(비취 청록) · rose(장미빛). */
    public String altarOrbColor = DEFAULT_ORB;
    public static final String DEFAULT_ORB = "ice";
    /** client.json 에 구슬 색과 함께 적는 판 번호. 이것이 없는 파일의 "blue" 는 3.64.0 이 기본값으로 적은 것이다. */
    private static final int ORB_COLOR_VERSION = 2;

    /**
     * client.json 의 구슬 색을 읽는다 (3.64.1). 3.64.0 은 기본값 blue 를 파일에 적어 두었으므로, 판 번호(altarOrbColorVersion)가 없는 파일의 blue 는
     * 사람이 고른 것이 아니라 옛 기본값이다 → 새 기본값(ice)으로 옮긴다. 판 번호가 있으면(이 판부터 저장한 파일) 적힌 그대로 쓴다.
     */
    public static String orbColorFrom(JsonObject o) {
        if (o == null || !o.has("altarOrbColor")) return DEFAULT_ORB;
        String c = o.get("altarOrbColor").getAsString().trim().toLowerCase(java.util.Locale.ROOT);
        if ("blue".equals(c) && !o.has("altarOrbColorVersion")) return DEFAULT_ORB;
        return c;
    }

    // PvP 상태 표시 (켜짐/꺼짐 + 지금 있는 곳). 위치·크기는 화면 비율.
    public static final double PDEF_W = 247.0 / 1920.0;
    public static final double PDEF_H = 94.0 / 1004.0;
    public static final double PDEF_X = DEF_X;
    public static final double PDEF_Y = DEF_Y - PDEF_H - 0.012;
    public boolean pvpHudEnabled = true;
    /** 파티 표시 (화면 왼쪽). */
    public boolean partyHudEnabled = true;
    /** 3.90 (M-36): 파티 HUD 의 모양 — plate 명패형 · slim 띠형 · medal 원형 문장형. 자리는 화면 비율 (왼쪽 위 모서리). */
    public String partyHudStyle = "plate";
    public double partyHudX = 0.008, partyHudY = 0.25;
    /** 3.90 (M-36): 파티원 윤곽(벽 너머도 보이는 고유 색 테두리) · 핑 보기. */
    public boolean partyOutlines = true, partyPings = true;
    /** 무기 설명에 무기 분류(검·창·총…)를 적는다. */
    public boolean weaponTypeTooltip = true;
    /** Fantasy Mounts 의 퀘스트 대화창이 저절로 뜨는 것 (기본 끔) */
    public boolean fantasyQuestPopups = false;
    /** 대화 상자 글자가 써질 때 나는 작은 소리 (false 면 talkSound 와 상관없이 조용히). */
    public boolean dialogueSound = true;
    /**
     * 3.95.0 (FB-1, 메모 21 · 33 · 사용자 12-07 「글자 소리 없이, 넘길 때만」): 대화의 소리 — page (글자 소리 없이, 넘길 때 부드러운 「톡」) ·
     * soft (낮고 작은 글자 소리) · paper (넘길 때 책장, 써질 때 펜) · classic (예전의 높은 「틱틱」) · off. 대화 상자의 ♪ 단추로 바꾼다.
     */
    public String talkSound = "page";
    /** 3.95.0 (FB-1): 퀘스트의 목표를 다 채우면 주변이 조용할 때 보고 대화를 저절로 연다. */
    public boolean remoteAutoOpen = true;
    /**
     * 3.96.0 (FB-1 2단계 연출): 대화 상자 위쪽의 연출 — auto (멀리서 = 초상 · 여럿이 말하는 장면 = 만화 칸 · 곁의 NPC = 대화 카메라) ·
     * nocam (카메라 없이 초상 · 만화 칸만) · off (연출 없음). 대화 상자의 「연출」 단추로 바꾼다 (TalkStage).
     */
    public String talkStage = "auto";
    /** 미니맵(Diorama)의 몹 아이콘에 RT Shop NPC 를 보일 것인가. /rtshop hud 에서 켜고 끈다. */
    public boolean minimapNpcIcons = true;
    /**
     * 3.70.0: Distant Horizons 가 있으면, 서버에 들어갔을 때 렌더 거리를 서버 시야 거리에 맞춘다 (나가면 되돌림).
     * DH 는 렌더 거리 바깥부터 먼 풍경(LOD)을 그리므로, 렌더 거리가 서버 시야 거리보다 크면 그 사이의 가까운 청크가 비어 보인다.
     */
    public boolean dhMatchServer = true;
    /**
     * 3.70.0: dhcompat 이 꺼 둔 ImmediatelyFast 의 빠른 버퍼 업로드를 dhcompat 이 빠진 뒤 한 번 되돌린다 (FastBufferFix).
     * fastBufferRestored: 이미 한 번 했음 (그 뒤에 플레이어가 끈 것은 그대로 둔다).
     */
    public boolean restoreFastBuffer = true;
    public boolean fastBufferRestored = false;
    /** RT Shop 창 글꼴: sans(고딕) / serif(명조) / pixel(게임 기본) */
    public String uiFont = "sans";
    /** RT Shop 창 글자 크기: 0 작게, 1 보통, 2 크게 */
    public int uiFontSize = 1;
    // 룬 제단(마법 뽑기) 화면: 글꼴 sans(고딕)·serif(명조)·batang(바탕, 예전 모습)·pixel(게임 기본), 창 크기 배율, 글자 그림자,
    // 뽑기 연출(0 보통, 1 짧게, 2 끔), 장면 옆 정보 패널 자리(false 오른쪽, true 왼쪽)
    public String magicFont = "sans";
    /** 강화 정보 창을 전용 글꼴(송명 + Playfair Display)로 그릴까. false 면 게임 글꼴. */
    public boolean enhanceLuxFont = true;
    /**
     * 도감 · 현상금 게시판의 몹 그림을 잰 크기로 맞춰 그린다 (3.78). 그림이 비거나 그래픽 카드가 재기를 못 하면 저절로 예전 방식(크기만 맞춘 3D 모습)으로 돌아간다.
     * false 면 처음부터 예전 방식으로 (3.79, 사용자 11-28 10:51 "몹의 모습이 아니라 스폰 알로").
     */
    public boolean measuredMobPortraits = true;
    public double magicScale = 1.0;
    public boolean magicShadow = false;
    public int magicFx = 0;
    public boolean magicPanelLeft = false;

    public void resetMagic() {
        magicFont = "sans";
        magicScale = 1.0;
        magicShadow = false;
        magicFx = 0;
        magicPanelLeft = false;
    }

    public double pvpHudX = PDEF_X;
    public double pvpHudY = PDEF_Y;
    public double pvpHudWidth = PDEF_W;
    public double pvpHudHeight = PDEF_H;
    public String pvpHudFont = "";
    public double pvpHudTextScale = 1.0;
    /** HUD·스토리 언어: "" = 게임 언어를 따름, ko_kr, en_us */
    public String questHudLang = "";
    public String pvpHudLang = "";
    public String storyLang = "";

    public void resetPvpHud() {
        pvpHudX = PDEF_X;
        pvpHudY = PDEF_Y;
        pvpHudWidth = PDEF_W;
        pvpHudHeight = PDEF_H;
        pvpHudFont = "";
        pvpHudTextScale = 1.0;
    }

    public void clampPvp() {
        pvpHudTextScale = Math.max(0.5, Math.min(1.5, pvpHudTextScale));
        pvpHudWidth = Math.max(0.05, Math.min(0.6, pvpHudWidth));
        pvpHudHeight = Math.max(0.03, Math.min(0.4, pvpHudHeight));
        pvpHudX = Math.max(0, Math.min(1 - pvpHudWidth, pvpHudX));
        pvpHudY = Math.max(0, Math.min(1 - pvpHudHeight, pvpHudY));
    }

    /**
     * 4.0.0 (사용자 12-08 15:23 「조준점 아래 표시를 거슬리지 않는 다른 디자인 · 위치 설정」 · 15:41 「나를 바탕으로 · 핫바 오른쪽은 피하기」):
     * 지금 쏠 화살 표시. 자리는 화면 비율(왼쪽 위 모서리), -1 = 처음 자리(핫바 왼쪽, 왼손 칸보다 더 바깥). 크기 배율 · 평소 진하기(40 / 70 / 100 %).
     */
    public boolean arrowHudEnabled = true;
    public double arrowHudX = -1, arrowHudY = -1;
    public double arrowHudScale = 1.0;
    public int arrowHudAlpha = 70;
    /** 분열 화살의 마지막 방향 (가로/세로 키가 분열 화살로 바꿀 때 씀). */
    public boolean arrowSplitVertical = false;

    public void resetArrowHud() {
        arrowHudEnabled = true;
        arrowHudX = -1;
        arrowHudY = -1;
        arrowHudScale = 1.0;
        arrowHudAlpha = 70;
    }

    public void clampArrow() {
        arrowHudScale = Math.max(0.6, Math.min(2.0, arrowHudScale));
        if (arrowHudAlpha != 40 && arrowHudAlpha != 70 && arrowHudAlpha != 100) arrowHudAlpha = arrowHudAlpha < 55 ? 40 : arrowHudAlpha < 85 ? 70 : 100;
        if (arrowHudX >= 0 || arrowHudY >= 0) {
            arrowHudX = Math.max(0, Math.min(0.98, arrowHudX));
            arrowHudY = Math.max(0, Math.min(0.98, arrowHudY));
        }
    }

    /**
     * 4.5.1 (사용자 12-10 16:40 「경매 알림을 작게 해주고, 설정할 수 있게」): 경매 알림 쪽지 (더 높은 입찰 · 낙찰 · 팔림 · 유찰).
     * 한 줄짜리 작은 쪽지. 자리는 화면 비율 (왼쪽 위 모서리), -1 = 처음 자리 (오른쪽 위). 크기 0 작게 · 1 보통 · 2 크게 (글꼴 크기) · 보이는 초 (3 · 6 · 10 · 20).
     * 끄면 쪽지 대신 채팅에 한 줄.
     */
    public boolean auctionNotesEnabled = true;
    public double auctionNotesX = -1, auctionNotesY = -1;
    /**
     * 4.9.6 (사용자 12-12 「셰이더와 충돌하는 연출 … 문제가 절대 발생하지 않게」): 셰이더 (Oculus + Photon 등) 에서 화면이 하늘빛 · 남색으로 덮이지 않게
     * 프레임 끝에 화면의 불투명도(알파)만 채운다 (색은 그대로 — ScreenAlpha). true = 세계가 있는 동안 매 프레임, false = RT Shop 의 연출 · 창이 있을 때만.
     */
    public boolean screenAlphaEveryFrame = true;
    /**
     * 4.10.0 (사용자 12-13 「방패로 막기와 가드/패링의 조작키를 분리할 수 있도록 해줘」): Epic Fight 의 가드 키를 「사용」 (오른쪽 클릭) 과 다른 키로 바꿔 두면
     * 방패를 든 채로도 그 키로 무기 가드 · 패링이 된다 (오른쪽 클릭은 방패 막기 그대로 — GuardSplit). false = Epic Fight 그대로 (방패를 들면 가드 불가).
     */
    public boolean guardWithShield = true;
    public int auctionNotesSize = 0;
    public int auctionNotesSeconds = 6;

    public void resetAuctionNotes() {
        auctionNotesEnabled = true;
        auctionNotesX = -1;
        auctionNotesY = -1;
        auctionNotesSize = 0;
        auctionNotesSeconds = 6;
    }

    public void clampAuctionNotes() {
        auctionNotesSize = Math.max(0, Math.min(2, auctionNotesSize));
        if (auctionNotesSeconds != 3 && auctionNotesSeconds != 6 && auctionNotesSeconds != 10 && auctionNotesSeconds != 20) {
            auctionNotesSeconds = auctionNotesSeconds < 5 ? 3 : auctionNotesSeconds < 8 ? 6 : auctionNotesSeconds < 15 ? 10 : 20;
        }
        if (auctionNotesX >= 0 || auctionNotesY >= 0) {
            auctionNotesX = Math.max(0, Math.min(0.98, auctionNotesX));
            auctionNotesY = Math.max(0, Math.min(0.98, auctionNotesY));
        }
    }

    public void resetEnhPanel() {
        enhPanelEnabled = true;
        enhPanelX = -1;
        enhPanelY = -1;
        enhPanelScale = 1.0;
    }

    private static ClientConfig instance;

    public static synchronized ClientConfig get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("client.json");
    }

    public void resetHud() {
        hudFont = "";
        hudTextScale = 1.0;
        hudX = DEF_X;
        hudY = DEF_Y;
        hudWidth = DEF_W;
        hudHeight = DEF_H;
    }

    public void resetQuestHud() {
        questHudX = QDEF_X;
        questHudY = QDEF_Y;
        questHudWidth = QDEF_W;
        questHudScale = QDEF_SCALE;
        questHudMax = QDEF_MAX;
        questHudFont = "";
    }

    public void clampQuest() {
        questHudScale = Math.max(0.5, Math.min(2.5, questHudScale));
        questHudWidth = Math.max(0.08, Math.min(0.6, questHudWidth));
        questHudMax = Math.max(1, Math.min(5, questHudMax));
        questHudX = Math.max(0, Math.min(1 - questHudWidth, questHudX));
        questHudY = Math.max(0, Math.min(0.98, questHudY));
    }

    public void clamp() {
        hudTextScale = Math.max(0.5, Math.min(1.5, hudTextScale));
        hudWidth = Math.max(0.05, Math.min(0.6, hudWidth));
        hudHeight = Math.max(0.03, Math.min(0.4, hudHeight));
        hudX = Math.max(0, Math.min(1 - hudWidth, hudX));
        hudY = Math.max(0, Math.min(1 - hudHeight, hudY));
    }

    public synchronized void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("_설명", "Gold 표시 박스·퀘스트 HUD·PvP 표시(pvpHud*)의 위치와 크기(화면 크기에 대한 비율 0~1). 게임 안에서 /rtshop hud 로 끌어서 옮길 수 있습니다. questHudScale 은 글자 배율, questHudMax 는 한 번에 보일 퀘스트 수, hudFont/questHudFont 는 글꼴(빈 값 = 기본), hudTextScale 은 Gold 글자 크기입니다. altarOrbColor 는 룬 제단 가운데 구슬의 색(ice 달빛 은백 · blue 별빛 푸른색 · gold 황금빛 · violet 자수정 보라 · jade 비취 청록 · rose 장미빛), 고친 뒤 게임을 다시 켜면 적용됩니다. bgmEnabled · bgmVolume 은 배경 음악(낮 · 밤)을 켜고 끄기와 소리 크기(0 ~ 1, 게임의 '음악' 소리 크기에 곱함)입니다 — 게임의 '음악 및 소리' 설정 화면이나 /bgm 으로도 바꿉니다.");
            o.addProperty("configVersion", CONFIG_VERSION);
            o.addProperty("hudEnabled", hudEnabled);
            o.addProperty("screenAlphaEveryFrame", screenAlphaEveryFrame);
            o.addProperty("guardWithShield", guardWithShield);
            o.addProperty("hudX", hudX);
            o.addProperty("hudY", hudY);
            o.addProperty("hudWidth", hudWidth);
            o.addProperty("hudHeight", hudHeight);
            o.addProperty("questHudEnabled", questHudEnabled);
            o.addProperty("questHudX", questHudX);
            o.addProperty("questHudY", questHudY);
            o.addProperty("questHudWidth", questHudWidth);
            o.addProperty("questHudScale", questHudScale);
            o.addProperty("questHudMax", questHudMax);
            o.addProperty("hudFont", hudFont);
            o.addProperty("hudTextScale", hudTextScale);
            o.addProperty("questHudFont", questHudFont);
            o.addProperty("pvpHudEnabled", pvpHudEnabled);
            o.addProperty("partyHudEnabled", partyHudEnabled);
            o.addProperty("partyHudStyle", partyHudStyle);
            o.addProperty("partyHudX", partyHudX);
            o.addProperty("partyHudY", partyHudY);
            o.addProperty("partyOutlines", partyOutlines);
            o.addProperty("partyPings", partyPings);
            o.addProperty("weaponTypeTooltip", weaponTypeTooltip);
            o.addProperty("fantasyQuestPopups", fantasyQuestPopups);
            o.addProperty("dialogueSound", dialogueSound);
            o.addProperty("talkSound", talkSound);
            o.addProperty("remoteAutoOpen", remoteAutoOpen);
            o.addProperty("talkStage", talkStage);
            o.addProperty("minimapNpcIcons", minimapNpcIcons);
            o.addProperty("dhMatchServer", dhMatchServer);
            o.addProperty("restoreFastBuffer", restoreFastBuffer);
            o.addProperty("fastBufferRestored", fastBufferRestored);
            o.addProperty("uiFont", uiFont);
            o.addProperty("uiFontSize", uiFontSize);
            o.addProperty("pvpHudX", pvpHudX);
            o.addProperty("pvpHudY", pvpHudY);
            o.addProperty("pvpHudWidth", pvpHudWidth);
            o.addProperty("pvpHudHeight", pvpHudHeight);
            o.addProperty("pvpHudFont", pvpHudFont);
            o.addProperty("pvpHudTextScale", pvpHudTextScale);
            o.addProperty("questHudLang", questHudLang);
            o.addProperty("pvpHudLang", pvpHudLang);
            o.addProperty("storyLang", storyLang);
            o.addProperty("enhPanelEnabled", enhPanelEnabled);
            o.addProperty("enhPanelX", enhPanelX);
            o.addProperty("enhPanelY", enhPanelY);
            o.addProperty("enhPanelScale", enhPanelScale);
            o.addProperty("hideSidebarButtons", hideSidebarButtons);
            o.addProperty("hideAbyssInventoryButton", hideAbyssInventoryButton);
            o.addProperty("efBareHandMining", efBareHandMining);
            o.addProperty("fitLongTooltips", fitLongTooltips);
            o.addProperty("hideBossesRiseRoll", hideBossesRiseRoll);
            o.addProperty("bossesRiseKeyCleared", bossesRiseKeyCleared);
            o.addProperty("noAbyssJournal", noAbyssJournal);
            o.addProperty("questMapMarks", questMapMarks);
            o.addProperty("abyssKeyCleared", abyssKeyCleared);
            o.addProperty("hideVanillaTutorial", hideVanillaTutorial);
            o.addProperty("bossCamera", bossCamera);
            o.addProperty("npcLooks", npcLooks);
            o.addProperty("oneBossMusic", oneBossMusic);
            o.addProperty("bgmEnabled", bgmEnabled);
            o.addProperty("bgmVolume", bgmVolume);
            o.addProperty("npcNameDistance", npcNameDistance);
            o.addProperty("altarOrbColor", altarOrbColor);
            o.addProperty("altarOrbColorVersion", ORB_COLOR_VERSION);
            o.addProperty("magicFont", magicFont);
            o.addProperty("enhanceLuxFont", enhanceLuxFont);
            o.addProperty("measuredMobPortraits", measuredMobPortraits);
            o.addProperty("magicScale", magicScale);
            o.addProperty("magicShadow", magicShadow);
            o.addProperty("magicFx", magicFx);
            o.addProperty("magicPanelLeft", magicPanelLeft);
            o.addProperty("arrowHudEnabled", arrowHudEnabled);
            o.addProperty("arrowHudX", arrowHudX);
            o.addProperty("arrowHudY", arrowHudY);
            o.addProperty("arrowHudScale", arrowHudScale);
            o.addProperty("arrowHudAlpha", arrowHudAlpha);
            o.addProperty("arrowSplitVertical", arrowSplitVertical);
            o.addProperty("auctionNotesEnabled", auctionNotesEnabled);
            o.addProperty("auctionNotesX", auctionNotesX);
            o.addProperty("auctionNotesY", auctionNotesY);
            o.addProperty("auctionNotesSize", auctionNotesSize);
            o.addProperty("auctionNotesSeconds", auctionNotesSeconds);
            Path p = path();
            Files.createDirectories(p.getParent());
            Files.writeString(p, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(o), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            RtShop.LOGGER.error("[rtshop] client.json 을 저장하지 못했습니다.", ex);
        }
    }

    private static ClientConfig load() {
        ClientConfig c = new ClientConfig();
        Path p = path();
        try {
            JsonObject o = null;
            if (Files.exists(p)) {
                o = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                // 예전 버전이 만든 파일이면 새 기본 크기로 다시 만든다
                if (!o.has("configVersion") || o.get("configVersion").getAsInt() < CONFIG_VERSION) {
                    if (o.has("hudEnabled")) c.hudEnabled = o.get("hudEnabled").getAsBoolean();
                    o = null;
                }
            }
            if (o != null) {
                if (o.has("hudEnabled")) c.hudEnabled = o.get("hudEnabled").getAsBoolean();
                if (o.has("hudX")) c.hudX = o.get("hudX").getAsDouble();
                if (o.has("hudY")) c.hudY = o.get("hudY").getAsDouble();
                if (o.has("hudWidth")) c.hudWidth = o.get("hudWidth").getAsDouble();
                if (o.has("hudHeight")) c.hudHeight = o.get("hudHeight").getAsDouble();
                c.clamp();
                if (o.has("screenAlphaEveryFrame")) c.screenAlphaEveryFrame = o.get("screenAlphaEveryFrame").getAsBoolean();
                if (o.has("guardWithShield")) c.guardWithShield = o.get("guardWithShield").getAsBoolean();
                if (o.has("questHudEnabled")) c.questHudEnabled = o.get("questHudEnabled").getAsBoolean();
                if (o.has("questHudX")) c.questHudX = o.get("questHudX").getAsDouble();
                if (o.has("questHudY")) c.questHudY = o.get("questHudY").getAsDouble();
                if (o.has("questHudWidth")) c.questHudWidth = o.get("questHudWidth").getAsDouble();
                if (o.has("questHudScale")) c.questHudScale = o.get("questHudScale").getAsDouble();
                if (o.has("questHudMax")) c.questHudMax = o.get("questHudMax").getAsInt();
                if (o.has("hudFont")) c.hudFont = o.get("hudFont").getAsString();
                if (o.has("hudTextScale")) c.hudTextScale = o.get("hudTextScale").getAsDouble();
                if (o.has("questHudFont")) c.questHudFont = o.get("questHudFont").getAsString();
                if (o.has("pvpHudEnabled")) c.pvpHudEnabled = o.get("pvpHudEnabled").getAsBoolean();
                if (o.has("partyHudEnabled")) c.partyHudEnabled = o.get("partyHudEnabled").getAsBoolean();
                if (o.has("partyHudStyle")) c.partyHudStyle = o.get("partyHudStyle").getAsString();
                if (o.has("partyHudX")) c.partyHudX = Math.max(0, Math.min(0.95, o.get("partyHudX").getAsDouble()));
                if (o.has("partyHudY")) c.partyHudY = Math.max(0, Math.min(0.95, o.get("partyHudY").getAsDouble()));
                if (o.has("partyOutlines")) c.partyOutlines = o.get("partyOutlines").getAsBoolean();
                if (o.has("partyPings")) c.partyPings = o.get("partyPings").getAsBoolean();
                if (o.has("weaponTypeTooltip")) c.weaponTypeTooltip = o.get("weaponTypeTooltip").getAsBoolean();
                if (o.has("fantasyQuestPopups")) c.fantasyQuestPopups = o.get("fantasyQuestPopups").getAsBoolean();
                if (o.has("dialogueSound")) c.dialogueSound = o.get("dialogueSound").getAsBoolean();
                if (o.has("talkSound")) c.talkSound = TalkUi.normPreset(o.get("talkSound").getAsString());
                if (o.has("remoteAutoOpen")) c.remoteAutoOpen = o.get("remoteAutoOpen").getAsBoolean();
                if (o.has("talkStage")) c.talkStage = o.get("talkStage").getAsString();
                if (o.has("minimapNpcIcons")) c.minimapNpcIcons = o.get("minimapNpcIcons").getAsBoolean();
                if (o.has("dhMatchServer")) c.dhMatchServer = o.get("dhMatchServer").getAsBoolean();
                if (o.has("restoreFastBuffer")) c.restoreFastBuffer = o.get("restoreFastBuffer").getAsBoolean();
                if (o.has("fastBufferRestored")) c.fastBufferRestored = o.get("fastBufferRestored").getAsBoolean();
                if (o.has("uiFont")) c.uiFont = o.get("uiFont").getAsString();
                if (o.has("uiFontSize")) c.uiFontSize = Math.max(0, Math.min(2, o.get("uiFontSize").getAsInt()));
                if (o.has("pvpHudX")) c.pvpHudX = o.get("pvpHudX").getAsDouble();
                if (o.has("pvpHudY")) c.pvpHudY = o.get("pvpHudY").getAsDouble();
                if (o.has("pvpHudWidth")) c.pvpHudWidth = o.get("pvpHudWidth").getAsDouble();
                if (o.has("pvpHudHeight")) c.pvpHudHeight = o.get("pvpHudHeight").getAsDouble();
                if (o.has("pvpHudFont")) c.pvpHudFont = o.get("pvpHudFont").getAsString();
                if (o.has("pvpHudTextScale")) c.pvpHudTextScale = o.get("pvpHudTextScale").getAsDouble();
                if (o.has("questHudLang")) c.questHudLang = HudLang.normalize(o.get("questHudLang").getAsString());
                if (o.has("pvpHudLang")) c.pvpHudLang = HudLang.normalize(o.get("pvpHudLang").getAsString());
                if (o.has("storyLang")) c.storyLang = HudLang.normalize(o.get("storyLang").getAsString());
                c.clampPvp();
                if (o.has("enhPanelEnabled")) c.enhPanelEnabled = o.get("enhPanelEnabled").getAsBoolean();
                if (o.has("enhPanelX")) c.enhPanelX = o.get("enhPanelX").getAsDouble();
                if (o.has("enhPanelY")) c.enhPanelY = o.get("enhPanelY").getAsDouble();
                if (o.has("hideSidebarButtons")) c.hideSidebarButtons = o.get("hideSidebarButtons").getAsBoolean();
                if (o.has("hideAbyssInventoryButton")) c.hideAbyssInventoryButton = o.get("hideAbyssInventoryButton").getAsBoolean();
                if (o.has("efBareHandMining")) c.efBareHandMining = o.get("efBareHandMining").getAsBoolean();
                if (o.has("fitLongTooltips")) c.fitLongTooltips = o.get("fitLongTooltips").getAsBoolean();
                if (o.has("hideBossesRiseRoll")) c.hideBossesRiseRoll = o.get("hideBossesRiseRoll").getAsBoolean();
                if (o.has("bossesRiseKeyCleared")) c.bossesRiseKeyCleared = o.get("bossesRiseKeyCleared").getAsBoolean();
                if (o.has("noAbyssJournal")) c.noAbyssJournal = o.get("noAbyssJournal").getAsBoolean();
                if (o.has("questMapMarks")) c.questMapMarks = o.get("questMapMarks").getAsBoolean();
                if (o.has("abyssKeyCleared")) c.abyssKeyCleared = o.get("abyssKeyCleared").getAsBoolean();
                if (o.has("hideVanillaTutorial")) c.hideVanillaTutorial = o.get("hideVanillaTutorial").getAsBoolean();
                if (o.has("bossCamera")) c.bossCamera = o.get("bossCamera").getAsBoolean();
                if (o.has("npcLooks")) c.npcLooks = o.get("npcLooks").getAsBoolean();
                if (o.has("oneBossMusic")) c.oneBossMusic = o.get("oneBossMusic").getAsBoolean();
                if (o.has("bgmEnabled")) c.bgmEnabled = o.get("bgmEnabled").getAsBoolean();
                if (o.has("bgmVolume")) c.bgmVolume = Math.max(0, Math.min(1, o.get("bgmVolume").getAsDouble()));
                c.altarOrbColor = orbColorFrom(o);
                boolean orbMoved = o.has("altarOrbColor") && !o.has("altarOrbColorVersion");   // 옛 파일: 판 번호를 적어 두어 다음부터는 적힌 그대로 읽게 한다
                if (o.has("npcNameDistance")) c.npcNameDistance = Math.max(0, Math.min(64, o.get("npcNameDistance").getAsInt()));
                if (o.has("enhPanelScale")) c.enhPanelScale = Math.max(0.6, Math.min(1.5, o.get("enhPanelScale").getAsDouble()));
                if (o.has("magicFont")) c.magicFont = o.get("magicFont").getAsString();
                if (o.has("enhanceLuxFont")) c.enhanceLuxFont = o.get("enhanceLuxFont").getAsBoolean();
                if (o.has("measuredMobPortraits")) c.measuredMobPortraits = o.get("measuredMobPortraits").getAsBoolean();
                if (o.has("magicScale")) c.magicScale = Math.max(0.7, Math.min(1.3, o.get("magicScale").getAsDouble()));
                if (o.has("magicShadow")) c.magicShadow = o.get("magicShadow").getAsBoolean();
                if (o.has("magicFx")) c.magicFx = Math.max(0, Math.min(2, o.get("magicFx").getAsInt()));
                if (o.has("magicPanelLeft")) c.magicPanelLeft = o.get("magicPanelLeft").getAsBoolean();
                if (o.has("arrowHudEnabled")) c.arrowHudEnabled = o.get("arrowHudEnabled").getAsBoolean();
                if (o.has("arrowHudX")) c.arrowHudX = o.get("arrowHudX").getAsDouble();
                if (o.has("arrowHudY")) c.arrowHudY = o.get("arrowHudY").getAsDouble();
                if (o.has("arrowHudScale")) c.arrowHudScale = o.get("arrowHudScale").getAsDouble();
                if (o.has("arrowHudAlpha")) c.arrowHudAlpha = o.get("arrowHudAlpha").getAsInt();
                if (o.has("arrowSplitVertical")) c.arrowSplitVertical = o.get("arrowSplitVertical").getAsBoolean();
                if (o.has("auctionNotesEnabled")) c.auctionNotesEnabled = o.get("auctionNotesEnabled").getAsBoolean();
                if (o.has("auctionNotesX")) c.auctionNotesX = o.get("auctionNotesX").getAsDouble();
                if (o.has("auctionNotesY")) c.auctionNotesY = o.get("auctionNotesY").getAsDouble();
                if (o.has("auctionNotesSize")) c.auctionNotesSize = o.get("auctionNotesSize").getAsInt();
                if (o.has("auctionNotesSeconds")) c.auctionNotesSeconds = o.get("auctionNotesSeconds").getAsInt();
                c.clampAuctionNotes();
                c.clampArrow();
                c.clamp();
                c.clampQuest();
                if (!o.has("questHudEnabled") || orbMoved || !o.has("measuredMobPortraits") || !o.has("bgmVolume") || !o.has("arrowHudEnabled") || !o.has("auctionNotesEnabled")) {   // 4.5.1: 경매 알림   // 4.0.0: 화살 표시   // 3.79: 새 설정을 파일에 적어 둔다 (3.88: 배경 음악)
                    c.save();
                }
            } else {
                c.save();
            }
        } catch (Exception ex) {
            RtShop.LOGGER.error("[rtshop] client.json 을 읽지 못해 기본값을 사용합니다.", ex);
        }
        return c;
    }
}
