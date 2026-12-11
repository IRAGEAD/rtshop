package com.rtshop.test;

import com.rtshop.npc.NpcLooks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.io.InputStream;

/**
 * 4.9.2 자체 점검 — 12-11 저녁 「니코와 레아의 모습은 새로 추천해줘」 → 12-12 01:02 「니코는 2로 변경해줘」 (tools/mock/npc_mock_s5_v2.py 의 새 시안):
 * 니코 = 2 조사대 막내 (조사대 상의 · 붉은 완장 · 분필 셈 줄 · 셈 매듭 끈), 레아 = 1 전령 기사의 외투 (문장을 뗀 자리 · 등의 봉한 편지통).
 * 둘 다 걸을 때 다리가 따로 움직이고 (예전 레아는 긴 외투라 다리가 멈춤), 머리카락은 머리와 함께 돌며, 네모 수가 알맞다.
 */
final class Test492 {
    private Test492() {
    }

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.2 (12-11 evening 'recommend new looks for Nico and Lea' — Nico look 2 (12-12 01:02), Lea look 1)");
        int[] nico = parts("nico"), lea = parts("lea");
        int nq = NpcLooks.quadsOf("nico"), lq = NpcLooks.quadsOf("lea");
        boolean tex = has("/assets/rtshop/textures/npc_looks/nico.png") && has("/assets/rtshop/textures/npc_looks/lea.png");
        SelfTest.check("4.9.2 Nico and Lea wear their new looks: both walk with their own legs (Lea's long coat used to keep hers still), have a head and two arms, "
                        + "and stay light enough to draw (under 400 pieces, like the other people of the story)",
                nico.length == 6 && lea.length == 6 && nico[1] > 30 && lea[1] > 30 && nico[2] > 0 && nico[3] > 0 && lea[2] > 0 && lea[3] > 0
                        && nico[4] > 0 && nico[5] > 0 && lea[4] > 0 && lea[5] > 0 && nq > 150 && nq < 400 && lq > 150 && lq < 400 && tex
                        && nq != 205 && lq != 213,
                "nico " + java.util.Arrays.toString(nico) + "=" + nq + " lea " + java.util.Arrays.toString(lea) + "=" + lq + " tex " + tex);
        SelfTest.check("4.9.2 the quest NPCs, companions and talk portraits still find the same looks (quest_nico -> nico, quest_lea -> lea)",
                "nico".equals(NpcLooks.lookOf("quest_nico")) && "lea".equals(NpcLooks.lookOf("quest_lea")) && NpcLooks.ALL.contains("nico") && NpcLooks.ALL.contains("lea"),
                NpcLooks.lookOf("quest_nico") + " / " + NpcLooks.lookOf("quest_lea"));
    }

    /** 모습 파일의 부위별 네모 수: [몸, 머리, 팔(+x), 팔(-x), 다리(+x), 다리(-x)] (tools/gen_npc_looks.py 의 파일 형식 2판). 없으면 빈 배열. */
    static int[] parts(String look) {
        try (InputStream in = NpcLooks.class.getResourceAsStream("/assets/rtshop/npc_looks/" + look + ".bin")) {
            if (in == null) return new int[0];
            byte[] b = in.readAllBytes();
            if (b.length < 13 || b[0] != 'R' || b[1] != 'T' || b[2] != 'N' || b[3] != 'L' || b[4] != 2) return new int[0];
            int n = ((b[5] & 0xFF) << 24) | ((b[6] & 0xFF) << 16) | ((b[7] & 0xFF) << 8) | (b[8] & 0xFF);
            int[] out = new int[6];
            for (int i = 0; i < n; i++) {
                int at = 13 + i * 11;
                if (at >= b.length) return new int[0];
                int part = b[at] & 0xFF;
                if (part < 6) out[part]++;
            }
            return out;
        } catch (Exception ex) {
            return new int[0];
        }
    }

    private static boolean has(String path) {
        try (InputStream in = NpcLooks.class.getResourceAsStream(path)) {
            return in != null && in.read() >= 0;
        } catch (Exception ex) {
            return false;
        }
    }
}
