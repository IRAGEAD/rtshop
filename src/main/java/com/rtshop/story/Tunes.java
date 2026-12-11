package com.rtshop.story;

/**
 * 4.6.0: 이야기에 되풀이해 나오는 가락 (하프 음높이, 6틱 = 0.3초마다 한 음). 서버 (창 앞의 시든 사람) 와 화면 (장면의 "tune") 이 함께 쓴다.
 * <ul>
 *   <li>window: 1장 「나는 모른다」 뒤 밤마다 숙소 창 앞에 서는 시든 사람이 흘리는 가락 (WindowFigure). 2장 나선의 심연 기억 장면 끝에 주인공에게만 다시 들린다 (설명 없음).</li>
 *   <li>window_full: 4.9.0 종장 — 같은 가락에 끝음을 올린 곶의 노래 (마중 · 빈 줄 · 부두 끝).</li>
 * </ul>
 */
public final class Tunes {
    private Tunes() {
    }

    public static final float[] WINDOW = {0.84F, 0.94F, 1.06F, 0.94F, 0.79F, 0.84F};
    /**
     * 4.9.0 (종장 · 마중): 같은 여섯 음 끝에 곶의 사투리대로 올린 끝음 하나를 더한 가락 (4장 여덟 마디에서 주인공이 올린 그 끝음).
     * 「끝을 올리면 배가 돌아온다」 — 곶 끝 집 창 앞에서 아라가 부르고 주인공이 받는 대목 · 이름을 찾은 뒤의 장면에서만 울린다.
     */
    public static final float[] WINDOW_FULL = {0.84F, 0.94F, 1.06F, 0.94F, 0.79F, 0.84F, 1.26F};

    /** 한 음 사이의 시간 (초). */
    public static final float STEP_SECONDS = 0.3F;

    /** 이름으로 찾는다 (없으면 null). */
    public static float[] of(String name) {
        if ("window".equals(name)) return WINDOW;
        return "window_full".equals(name) ? WINDOW_FULL : null;
    }
}
