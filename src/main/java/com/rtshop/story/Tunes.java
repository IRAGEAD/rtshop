package com.rtshop.story;

/**
 * 4.6.0: 이야기에 되풀이해 나오는 가락 (하프 음높이, 6틱 = 0.3초마다 한 음). 서버 (창 앞의 시든 사람) 와 화면 (장면의 "tune") 이 함께 쓴다.
 * <ul>
 *   <li>window: 1장 「나는 모른다」 뒤 밤마다 숙소 창 앞에 서는 시든 사람이 흘리는 가락 (WindowFigure). 2장 나선의 심연 기억 장면 끝에 주인공에게만 다시 들린다 (설명 없음).</li>
 * </ul>
 */
public final class Tunes {
    private Tunes() {
    }

    public static final float[] WINDOW = {0.84F, 0.94F, 1.06F, 0.94F, 0.79F, 0.84F};

    /** 한 음 사이의 시간 (초). */
    public static final float STEP_SECONDS = 0.3F;

    /** 이름으로 찾는다 (없으면 null). */
    public static float[] of(String name) {
        return "window".equals(name) ? WINDOW : null;
    }
}
