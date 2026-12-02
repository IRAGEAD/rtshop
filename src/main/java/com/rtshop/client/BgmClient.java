package com.rtshop.client;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.rtshop.RtShop;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * 배경 음악 (3.88, 사용자 11-29 14:20): 오버월드에서 낮에는 「Welcome to Oakhaven」, 밤에는 「Whispers of the Elderwood」가 이어서 흐른다.
 * <ul>
 * <li>곡이 끝나면 3초쯤 쉬었다가 처음부터 다시 흐른다 (곡 파일 끝에 쉼을 넣어 두었다. 처음 1.5초는 천천히 커진다).</li>
 * <li>낮과 밤이 바뀌면(해 질 녘 13000 · 동틀 녘 23000) 흐르던 곡이 8초 동안 잦아들고, 2초 쉰 뒤 다른 곡이 5초 동안 커진다.</li>
 * <li>보스 · 레이드 음악, 다른 모드의 음악, 가까운 주크박스가 울리는 동안에는 잦아들어 쉬었다가, 그것이 끝나면 그 자리부터 다시 커진다 (1분 넘게 쉬면 처음부터).</li>
 * <li>흐르는 동안 게임 본래의 배경 음악(minecraft:music.*)은 틀지 않는다. 배경 음악을 끄면 게임 본래의 음악이 돌아온다.</li>
 * <li>소리 크기 = 게임의 '음악' 소리 크기 × client.json 의 bgmVolume (기본 0.3, 작게). 0 이면 끈다.
 *     게임의 '음악 및 소리' 설정 화면 아래 오른쪽의 「배경 음악 (RT)」 슬라이더, 또는 /bgm (on · off · 0 ~ 100) 으로 바꾼다.</li>
 * </ul>
 * 곡은 소리 rtshop:bgm.day · rtshop:bgm.night (assets/rtshop/sounds/bgm/*.ogg) 이다. 리소스 팩으로 그 소리를 바꾸면 그 곡이 흐른다.
 */
@Mod.EventBusSubscriber(modid = RtShop.MODID, value = Dist.CLIENT)
public final class BgmClient {
    private BgmClient() {
    }

    public static final ResourceLocation DAY = new ResourceLocation(RtShop.MODID, "bgm.day");
    public static final ResourceLocation NIGHT = new ResourceLocation(RtShop.MODID, "bgm.night");
    /** 기본 소리 크기 (게임의 '음악' 소리 크기에 곱한다): 작게. */
    public static final double DEFAULT_VOLUME = 0.3;
    /** 낮밤이 바뀔 때: 잦아드는 틱 · 다음 곡까지 쉬는 틱 · 커지는 틱. */
    static final int FADE_OUT = 160, GAP = 40, FADE_IN = 100;
    /** 다른 음악이 흐를 때 잦아드는 틱 · 그 음악이 끝나고 다시 커지는 틱. */
    static final int HUSH_OUT = 40, HUSH_IN = 80;
    /** 쉬는 동안 이만큼(틱) 지나면 곡을 멈춘다 (다시 흐를 때는 처음부터). */
    static final int HOLD = 1200;
    /** 주크박스가 이 거리(칸) 안에서 울리면 쉰다. */
    static final double RECORD_RANGE = 48;

    /** 이어서 흐르는 곡 하나: 소리 크기를 천천히 바꾼다. */
    static final class Track extends AbstractTickableSoundInstance {
        final ResourceLocation id;
        final long born;
        float target;
        float step = 0.003F;
        boolean leaving;

        Track(ResourceLocation id, long born) {
            super(SoundEvent.createVariableRangeEvent(id), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.id = id;
            this.born = born;
            this.looping = true;   // 긴 곡(stream)은 엔진이 끝에서 처음으로 이어 붙인다
            this.delay = 0;
            this.volume = 0.0005F;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
        }

        /** '음악' 소리 크기가 0 이어도 틀어 둔다 (나중에 올리면 들린다). */
        @Override
        public boolean canStartSilent() {
            return true;
        }

        /** ticks 동안 to 로 바뀌게 한다. */
        void fade(float to, int ticks) {
            target = to;
            step = Math.max(0.0002F, Math.abs(volume - to) / Math.max(1, ticks));
        }

        void leave(int ticks) {
            leaving = true;
            fade(0F, ticks);
        }

        /** 지금 소리 크기 (volume 은 바깥에서 볼 수 없다). */
        float now() {
            return volume;
        }

        @Override
        public void tick() {
            if (volume < target) volume = Math.min(target, volume + step);
            else if (volume > target) volume = Math.max(target, volume - step);
            if (leaving && volume <= 0.0005F) stop();
        }
    }

    /** 다른 모드의 음악 · 주크박스: 흐르는 동안 배경 음악이 쉰다. */
    private record Seen(SoundInstance sound, long born) {
    }

    private static Track current, old;
    private static int gap, held, retry;
    private static long ticks, lastChange = -1;
    private static boolean hushed, dirty;
    /** 지금 흘러야 할 곡 (null = 흐르지 않음). 게임 본래의 음악을 막을지 정한다. */
    private static ResourceLocation wanted;
    private static final List<Seen> OTHER = new ArrayList<>();
    /** 점검용 */
    public static int startsForTest, blockedForTest;

    /** 하루(24000틱) 가운데 밤인가: 해 질 녘(13000)부터 동틀 녘(23000) 전까지. */
    public static boolean isNight(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t >= 13000L && t < 23000L;
    }

    /** 설정의 소리 크기 (꺼져 있으면 0). */
    public static float volumeOf(ClientConfig c) {
        return c.bgmEnabled ? (float) Math.max(0.0, Math.min(1.0, c.bgmVolume)) : 0F;
    }

    /** 점검용: "곡 이름 | 목표 크기 | 쉬는 중" (흐르지 않으면 곡 이름이 비었다). */
    public static String stateForTest() {
        String id = current == null ? "" : current.id.getPath();
        return id + "|" + String.format(Locale.ROOT, "%.2f", current == null ? 0F : current.target) + "|" + hushed + "|" + (wanted == null ? "" : wanted.getPath());
    }

    public static ResourceLocation wantedForTest() {
        return wanted;
    }

    /** 점검용: 이 소리가 들어오면 막는가 / 쉬게 하는가 (0 그대로 · 1 막음 · 2 쉬게 함). */
    public static int classifyForTest(String sound, String source, boolean bgmWanted) {
        return classify(ResourceLocation.tryParse(sound), SoundSource.valueOf(source), bgmWanted);
    }

    static int classify(ResourceLocation loc, SoundSource src, boolean bgmWanted) {
        if (loc == null) return 0;
        if (src == SoundSource.MUSIC) {
            if (loc.getNamespace().equals("minecraft")) return bgmWanted ? 1 : 0;   // 게임 본래의 배경 음악 자리는 우리 곡이 맡는다
            if (loc.getNamespace().equals(RtShop.MODID)) return 0;                  // 우리 보스 음악은 BossMusicClient 로 안다
            return 2;                                                                // 다른 모드의 음악: 그동안 우리 곡이 쉰다
        }
        if (src == SoundSource.RECORDS) {
            String path = loc.getPath();
            // 주크박스의 음반만 (소리 블록 하나하나의 소리로는 쉬지 않는다)
            if (path.contains("note_block")) return 0;
            return path.contains("disc") || path.contains("record") || path.contains("music") ? 2 : 0;
        }
        return 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        try {
            onTick$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BgmClient.onTick", rtshop$t);
        }
    }

    private static void onTick$safe(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        ticks++;
        Minecraft mc = Minecraft.getInstance();
        if (dirty && ticks - lastChange > 20) {
            dirty = false;
            ClientConfig.get().save();
        }
        SoundManager sm = mc.getSoundManager();
        if (mc.level == null || mc.player == null) {
            if (current != null) sm.stop(current);
            if (old != null) sm.stop(old);
            current = old = null;
            wanted = null;
            OTHER.clear();
            gap = held = retry = 0;
            hushed = false;
            return;
        }
        try {
            step(mc, sm);
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] bgm", t);
        }
    }

    static void step(Minecraft mc, SoundManager sm) {
        float vol = volumeOf(ClientConfig.get());
        ResourceLocation want = vol > 0F && mc.level.dimension() == Level.OVERWORLD ? (isNight(mc.level.getDayTime()) ? NIGHT : DAY) : null;
        if (want != null && sm.getSoundEvent(want) == null) want = null;   // 곡이 없으면(리소스 팩이 지웠으면) 틀지 않는다
        wanted = want;
        // 끝난 곡 치우기: 엔진이 멈춘 것(차원 이동 · 리소스 다시 읽기 · 소리 장치 없음)도 여기서 알아챈다
        if (old != null && (old.isStopped() || ticks - old.born > 5 && !sm.isActive(old))) old = null;
        if (current != null && (current.isStopped() || ticks - current.born > 5 && !sm.isActive(current))) {
            current = null;
            retry = 100;   // 잠깐 뒤 다시 튼다
        }
        hushed = hush(mc, sm) && want != null;
        if (current != null && (want == null || !current.id.equals(want))) {
            // 낮밤이 바뀌었거나 꺼졌다: 천천히 잦아들게 하고, 잠깐 쉬었다가 다음 곡
            int out = want == null && vol <= 0F ? 20 : FADE_OUT;
            if (old != null) sm.stop(old);
            old = current;
            current = null;
            old.leave(out);
            gap = out + GAP;
            retry = 0;
        }
        if (want == null) {
            retry = 0;
            return;
        }
        if (current == null) {
            if (gap > 0) {
                gap--;
                return;
            }
            if (retry > 0) {
                retry--;
                return;
            }
            if (hushed) return;
            current = new Track(want, ticks);
            current.fade(vol, FADE_IN);
            held = 0;
            mc.getMusicManager().stopPlaying();   // 흐르던 게임 음악은 멈춘다 (앞으로는 onSound 가 막는다)
            sm.play(current);
            startsForTest++;
            return;
        }
        if (hushed) {
            if (current.target > 0F) current.fade(0F, HUSH_OUT);
            if (++held > HOLD) {   // 오래 쉬었다: 멈추고, 다시 흐를 때는 처음부터
                sm.stop(current);
                current = null;
                held = 0;
            }
        } else {
            held = 0;
            if (Math.abs(current.target - vol) > 1e-4F) current.fade(vol, current.now() < vol * 0.5F ? HUSH_IN : 20);
        }
    }

    /** 보스 · 레이드 음악이나 다른 모드의 음악, 가까운 주크박스가 울리는 중인가. 끝난 것은 치운다. */
    static boolean hush(Minecraft mc, SoundManager sm) {
        boolean any = BossMusicClient.busy();
        for (Iterator<Seen> it = OTHER.iterator(); it.hasNext(); ) {
            Seen o = it.next();
            if (ticks - o.born > 5 && !sm.isActive(o.sound())) {
                it.remove();
                continue;
            }
            SoundInstance s = o.sound();
            if (s.getSource() == SoundSource.RECORDS && !s.isRelative()
                    && mc.player.distanceToSqr(s.getX(), s.getY(), s.getZ()) > RECORD_RANGE * RECORD_RANGE) continue;
            any = true;
        }
        return any;
    }

    /** 게임 본래의 배경 음악은 막고, 다른 모드의 음악 · 주크박스는 기억해 두었다가 그동안 쉰다. (보스 음악 막기가 먼저 정한 뒤에 본다) */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSound(PlaySoundEvent e) {
        try {
            onSound$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BgmClient.onSound", rtshop$t);
        }
    }

    private static void onSound$safe(PlaySoundEvent e) {
        SoundInstance s = e.getSound();
        if (s == null || s instanceof Track) return;
        try {
            int what = classify(s.getLocation(), s.getSource(), wanted != null);
            if (what == 1) {
                e.setSound(null);
                blockedForTest++;
            } else if (what == 2) {
                OTHER.add(new Seen(s, ticks));
                if (OTHER.size() > 64) OTHER.remove(0);
            }
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] bgm sound", t);
        }
    }

    // ------------------------------------------------------------------ 끄고 켜기: '음악 및 소리' 설정 화면의 슬라이더 · /bgm

    /** 게임의 '음악 및 소리' 설정 화면인가 (제목으로 알아본다). */
    static boolean isSoundOptions(Screen s) {
        return s != null && s.getTitle() != null && s.getTitle().getContents() instanceof TranslatableContents tc && "options.sounds.title".equals(tc.getKey());
    }

    /** 아래 오른쪽(완료 단추 옆)에 「배경 음악 (RT)」 슬라이더를 붙인다. 자리가 좁으면 위 오른쪽. */
    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post e) {
        try {
            onScreenInit$safe(e);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BgmClient.onScreenInit", rtshop$t);
        }
    }

    private static void onScreenInit$safe(ScreenEvent.Init.Post e) {
        try {
            Screen s = e.getScreen();
            if (!isSoundOptions(s)) return;
            int w = Math.min(150, s.width / 2 - 108);
            int x, y;
            if (w >= 90) {
                x = s.width / 2 + 104;
                y = s.height - 27;
            } else {
                w = 150;
                x = s.width - w - 4;
                y = 4;
            }
            e.addListener(new Slider(x, y, w));
            sliderAddedForTest++;
        } catch (Throwable t) {
            RtShop.LOGGER.debug("[rtshop] bgm slider", t);
        }
    }

    public static int sliderAddedForTest;

    static Component sliderLabel(double v) {
        int pct = (int) Math.round(v * 100);
        return pct <= 0 ? Component.translatable("rtshop.bgm.slider.off") : Component.translatable("rtshop.bgm.slider", pct);
    }

    /** 0 ~ 100%: 0 이면 꺼짐. 놓은 뒤 잠깐 있다 client.json 에 적는다. */
    static final class Slider extends AbstractSliderButton {
        Slider(int x, int y, int w) {
            super(x, y, w, 20, Component.empty(), volumeOf(ClientConfig.get()));
            updateMessage();
            setTooltip(Tooltip.create(Component.translatable("rtshop.bgm.slider.tip")));
        }

        @Override
        protected void updateMessage() {
            setMessage(sliderLabel(value));
        }

        @Override
        protected void applyValue() {
            setVolume(Math.round(value * 100) / 100.0);
        }
    }

    /** 소리 크기를 바꾼다 (0 = 끔). */
    static void setVolume(double v) {
        ClientConfig c = ClientConfig.get();
        c.bgmVolume = Math.max(0, Math.min(1, v));
        c.bgmEnabled = c.bgmVolume > 0;
        dirty = true;
        lastChange = ticks;
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        try {
            onCommands$safe(event);
        } catch (Throwable rtshop$t) {
            com.rtshop.util.Safe.report("BgmClient.onCommands", rtshop$t);
        }
    }

    private static void onCommands$safe(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bgm")
                .executes(ctx -> status())
                .then(Commands.literal("on").executes(ctx -> {
                    ClientConfig c = ClientConfig.get();
                    setVolume(c.bgmVolume > 0 ? c.bgmVolume : DEFAULT_VOLUME);
                    return status();
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    ClientConfig c = ClientConfig.get();
                    c.bgmEnabled = false;   // 크기는 그대로 둔다 (/bgm on 으로 그 크기로 돌아온다)
                    dirty = true;
                    lastChange = ticks;
                    return status();
                }))
                .then(Commands.argument("volume", IntegerArgumentType.integer(0, 100)).executes(ctx -> {
                    setVolume(IntegerArgumentType.getInteger(ctx, "volume") / 100.0);
                    return status();
                })));
    }

    static int status() {
        Minecraft mc = Minecraft.getInstance();
        ClientConfig c = ClientConfig.get();
        float v = volumeOf(c);
        if (mc.player != null) {
            mc.player.displayClientMessage((v > 0F
                    ? Component.translatable("rtshop.bgm.status.on", Math.round(v * 100))
                    : Component.translatable("rtshop.bgm.status.off")).withStyle(ChatFormatting.GOLD), false);
            mc.player.displayClientMessage(Component.translatable("rtshop.bgm.status.help").withStyle(ChatFormatting.GRAY), false);
        }
        return 1;
    }
}
