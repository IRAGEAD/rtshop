package com.rtshop.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.95.0 (FB-1): 대화 상자 둘(QuestTalkScreen · DialogueScreen)이 함께 쓰는 것 —
 * <ul>
 * <li>한 문장씩 (메모 21 "직접 진짜 대화하는 것 처럼 한문장 한문장 단위로 끊어서"): 문장마다 한 쪽, 아주 짧은 문장만 다음 문장과 붙인다</li>
 * <li>소리 (메모 21 · 33, 사용자가 고른 기본 「글자 소리 없이, 넘길 때만」): 프리셋을 대화 상자의 ♪ 단추로 바꾼다</li>
 * </ul>
 */
public final class TalkUi {
    private TalkUi() {
    }

    public static final String[] PRESETS = {"page", "soft", "paper", "classic", "off"};

    public static String normPreset(String s) {
        if (s == null) return "page";
        for (String p : PRESETS) if (p.equalsIgnoreCase(s.trim())) return p;
        return "page";
    }

    public static String preset() {
        ClientConfig c = ClientConfig.get();
        return !c.dialogueSound ? "off" : normPreset(c.talkSound);
    }

    /** ♪ 단추를 눌렀다: 다음 프리셋으로 (저장). 고른 소리를 한 번 들려준다. */
    public static void cycle() {
        ClientConfig c = ClientConfig.get();
        String now = preset();
        int i = 0;
        for (int k = 0; k < PRESETS.length; k++) if (PRESETS[k].equals(now)) i = k;
        String next = PRESETS[(i + 1) % PRESETS.length];
        c.talkSound = next;
        c.dialogueSound = true;   // 예전의 끄기 칸은 켜 두고, 끄기는 talkSound "off" 로
        c.save();
        advance();
    }

    /** 단추에 쓸 이름 (게임 언어로). */
    public static String label() {
        return Component.translatable(labelKey()).getString();
    }

    /** 단추에 쓸 이름의 번역 키 (DialogueScreen 은 이야기 언어로 옮긴다). */
    public static String labelKey() {
        return "rtshop.talk.sound." + preset();
    }

    private static void play(net.minecraft.sounds.SoundEvent ev, float pitch, float vol) {
        try {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, vol));
        } catch (Throwable ignored) {
        }
    }

    /** 글자가 써지는 동안 (한 틱에 한 번 부른다). 써지는 소리가 없는 프리셋은 조용하다. */
    public static void typing(int[] counter) {
        String p = preset();
        switch (p) {
            case "soft" -> {
                if (++counter[0] >= 4) {
                    counter[0] = 0;
                    play(SoundEvents.NOTE_BLOCK_HAT.value(), 0.7F + (float) Math.random() * 0.1F, 0.06F);
                }
            }
            case "paper" -> {
                if (++counter[0] >= 6) {
                    counter[0] = 0;
                    play(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1.6F + (float) Math.random() * 0.2F, 0.05F);
                }
            }
            case "classic" -> {
                if (++counter[0] >= 3) {
                    counter[0] = 0;
                    play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.6F + (float) Math.random() * 0.2F, 0.12F);
                }
            }
            default -> counter[0] = 0;
        }
    }

    /** 다음 쪽으로 넘길 때. */
    public static void advance() {
        switch (preset()) {
            case "page", "soft" -> play(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.35F, 0.22F);
            case "paper" -> play(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.5F);
            default -> {
            }
        }
    }

    /** 이보다 짧은 문장(괄호 · 따옴표를 뺀 글자 수)은 다음 문장과 한 쪽에 둔다 ("잠깐." · "…그래요?" 처럼 한마디만). */
    public static final int SHORT = 6;

    /**
     * 한 문단을 쪽으로 나눈다: 한 쪽 = 한 문장. 아주 짧은 문장은 다음 문장과 붙이고(두 줄 안에서),
     * 한 문장이 maxLines 줄을 넘으면 그 안에서 다시 나눈다 (예전처럼 네 줄씩).
     */
    public static List<String> sentencePages(Font f, String text, int width, int maxLines) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        String t = text.trim();
        if (t.isEmpty()) return out;
        String[] sentences = t.split("(?<=[.!?…。])\\s+");
        StringBuilder page = new StringBuilder();
        for (String raw : sentences) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            if (page.length() > 0) {
                String joined = page + " " + s;
                boolean shortPage = visible(page.toString()) < SHORT;
                if (shortPage && (f == null || f.split(Component.literal(joined), width).size() <= 2)) {
                    page = new StringBuilder(joined);
                    continue;
                }
                out.addAll(fit(f, page.toString(), width, maxLines));
                page = new StringBuilder();
            }
            page.append(s);
        }
        if (page.length() > 0) out.addAll(fit(f, page.toString(), width, maxLines));
        return out;
    }

    /** 괄호 · 따옴표를 뺀 글자 수. */
    static int visible(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!Character.isWhitespace(c) && "()[]\"'“”‘’「」『』…·".indexOf(c) < 0) n++;
        }
        return n;
    }

    /** 한 쪽이 maxLines 줄을 넘으면 낱말 사이에서 나눈다. */
    private static List<String> fit(Font f, String s, int width, int maxLines) {
        List<String> out = new ArrayList<>();
        if (f == null || f.split(Component.literal(s), width).size() <= maxLines) {
            out.add(s);
            return out;
        }
        String[] words = s.split(" ");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String next = cur.length() == 0 ? w : cur + " " + w;
            if (cur.length() > 0 && f.split(Component.literal(next), width).size() > maxLines) {
                out.add(cur.toString());
                cur = new StringBuilder(w);
            } else {
                cur = new StringBuilder(next);
            }
        }
        if (cur.length() > 0) out.add(cur.toString());
        return out;
    }
}
