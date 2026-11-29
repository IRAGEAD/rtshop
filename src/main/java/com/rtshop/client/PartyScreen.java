package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.rtshop.net.PartyActionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 파티 화면 (3.90, M-36 「나 · 두 장」 — 시안 tools/gen_party_mock.py): 왼쪽 명부(직업 · 체력 · 있는 곳, ⋯ = 파티장 넘기기 · 내보내기),
 * 오른쪽 초대(접속자 찾기 · 초대 · 받은 초대 수락/거절). 아래 줄에서 윤곽 · 핑 · HUD 를 켜고 끄고, HUD 모양(명패형 · 띠형 · 원형 문장형)과 자리를 고른다.
 * 명령어 없이 쓰는 창이다 (/party 로도 열린다). 1초마다 서버에 새로 묻는다.
 */
public class PartyScreen extends Screen {
    private static final int LW = 172, RW = 118, GAP = 4, H = 200, ROW = 24, ROWS = 5, IROW = 20, IROWS = 5;
    private static final int INK = 0xFF22170F, INK2 = 0xFF34251A, INK3 = 0xFF2C1F14, GOLD = 0xFFD6AC54, GOLD_LO = 0xFF785824, GOLD_HI = 0xFFF6DC96,
            CREAM = 0xFFF2E6C8, DIM = 0xFFA8987C, RED = 0xFFE24A3A;

    private record Hit(int x, int y, int w, int h, Runnable run) {
    }

    private final List<Hit> hits = new ArrayList<>();
    private EditBox search;
    private int scroll, inviteScroll, ticks;
    /** ⋯ 를 누른 파티원 (이름). */
    private String menuFor = "";
    private int menuX, menuY;
    /** HUD 자리 옮기기: 미리 보기가 마우스를 따라다니고, 누르면 그 자리에 놓인다. */
    private boolean moving;
    /** 점검용. */
    public static volatile int membersShownForTest, onlineShownForTest;
    public static volatile boolean inviteShownForTest;

    public PartyScreen() {
        super(Component.literal("Party"));
    }

    private static String L(String ko, String en) {
        return PartyClient.L(ko, en);
    }

    @Override
    protected void init() {
        int x0 = (width - LW - GAP - RW) / 2, y0 = (height - H) / 2, x2 = x0 + LW + GAP;
        search = new EditBox(font, x2 + 10, y0 + 30, RW - 20, 10, Component.literal(""));
        search.setBordered(false);
        search.setMaxLength(24);
        search.setTextColor(0xF2E6C8);
        addRenderableWidget(search);
    }

    @Override
    public void tick() {
        if (search != null) search.tick();
        if (++ticks % 20 == 0) PartyClient.send(PartyActionPacket.OPEN, "");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void panel(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, GOLD);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, INK);
        g.fill(x0 + 2, y0 + 2, x1 - 2, y0 + 3, 0x40785824);
    }

    /** 단추: kind 0 보통 · 1 강조(금) · 2 위험(붉음) · 3 꺼짐. */
    private void button(GuiGraphics g, int x, int y, int w, int h, String label, int kind, int mx, int my, Runnable run) {
        boolean hover = kind != 3 && Ui.inside(mx, my, x, y, w, h);
        int fill = switch (kind) {
            case 1 -> hover ? 0xFF86602A : 0xFF705022;
            case 2 -> hover ? 0xFF74302A : 0xFF60241E;
            case 3 -> 0xFF2C241E;
            default -> hover ? 0xFF52391F : 0xFF402E1E;
        };
        g.fill(x, y, x + w, y + h, kind == 3 ? GOLD_LO : hover ? GOLD_HI : GOLD);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        int tw = RaidText.w(font, label, RaidText.SANS);
        RaidText.draw(g, font, label, RaidText.SANS, x + (w - tw) / 2, y + (h - 8) / 2 + 2, kind == 3 ? DIM : CREAM);
        if (kind != 3 && run != null) hits.add(new Hit(x, y, w, h, run));
    }

    private void toggle(GuiGraphics g, int x, int y, boolean on, String label, Runnable run) {
        g.fill(x, y, x + 13, y + 7, on ? 0xFF589654 : 0xFF463C34);
        g.fill(x + (on ? 7 : 1), y + 1, x + (on ? 12 : 6), y + 6, CREAM);
        RaidText.draw(g, font, label, RaidText.SANS, x + 16, y - 1, CREAM);
        hits.add(new Hit(x - 1, y - 2, 18 + RaidText.w(font, label, RaidText.SANS), 11, run));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        hits.clear();
        if (moving) {
            g.fill(0, 0, width, height, 0x60000000);
            RaidText.center(g, font, L("놓을 자리를 누르세요 (Esc: 그만두기)", "Click where the party display should go (Esc: cancel)"), RaidText.SANS, width / 2, 12, GOLD_HI);
            PartyHud.draw(g, mx, my, width, height, PartyHud.style(), sample());
            return;
        }
        renderBackground(g);
        JsonObject data = PartyClient.screen;
        boolean mine = data.has("mine") && data.get("mine").getAsBoolean(), leading = data.has("leading") && data.get("leading").getAsBoolean();
        int x0 = (width - LW - GAP - RW) / 2, y0 = (height - H) / 2, x2 = x0 + LW + GAP;
        ClientConfig cfg = ClientConfig.get();
        Minecraft mc = Minecraft.getInstance();
        // ---------------- 왼쪽: 명부
        panel(g, x0, y0, x0 + LW, y0 + H);
        g.drawString(font, RaidText.c(L("파티", "Party"), RaidText.SERIF), x0 + 8, y0 + 7, GOLD_HI, false);
        String count = (mine ? PartyClient.members.size() : 0) + " / " + PartyClient.maxMembers;
        RaidText.right(g, font, count, RaidText.SANS, x0 + LW - 8, y0 + 9, DIM);
        g.fill(x0 + 8, y0 + 23, x0 + LW - 8, y0 + 24, GOLD_LO);
        List<PartyClient.Member> ms = mine ? PartyClient.members : List.of();
        scroll = Math.max(0, Math.min(Math.max(0, ms.size() - ROWS), scroll));
        if (!mine) {
            RaidText.center(g, font, L("파티가 없습니다.", "You are not in a party."), RaidText.SANS, x0 + LW / 2, y0 + 60, CREAM);
            RaidText.center(g, font, L("파티를 만들거나 초대를 받으세요.", "Create one or accept an invitation."), RaidText.SANS, x0 + LW / 2, y0 + 72, DIM);
            button(g, x0 + LW / 2 - 40, y0 + 92, 80, 17, L("파티 만들기", "Create party"), 1, mx, my, () -> PartyClient.send(PartyActionPacket.CREATE, ""));
        }
        String myId = mc.player == null ? "" : mc.player.getUUID().toString();
        for (int i = 0; i < ROWS && scroll + i < ms.size(); i++) {
            PartyClient.Member m = ms.get(scroll + i);
            int rx = x0 + 8, ry = y0 + 28 + i * ROW, rw = LW - 16;
            boolean dim = !m.online;
            g.fill(rx, ry, rx + rw, ry + ROW - 2, (scroll + i) % 2 == 0 ? INK2 : INK3);
            g.fill(rx, ry, rx + 2, ry + ROW - 2, dim ? 0xFF5A544C : 0xFF000000 | PartyClient.color(m.color));
            g.fill(rx + 5, ry + 2, rx + 23, ry + 20, GOLD_LO);
            PartyHud.face(g, m, rx + 6, ry + 3, 16, dim);
            if (m.leader) PartyHud.star(g, rx + 3, ry);
            RaidText.draw(g, font, RaidText.clip(font, m.name, RaidText.SANS, 54), RaidText.SANS, rx + 27, ry + 2, dim ? DIM : CREAM);
            Ui.scaledText(g, font, Ui.clip(font, dim ? L("접속 안 함", "Offline") : m.jobs, 70), rx + 27, ry + 12.5F, 0.75F, DIM, false);
            if (!dim) {
                int bx = rx + 84;
                if (m.down) {
                    RaidText.draw(g, font, L("쓰러짐", "Down"), RaidText.SANS, bx, ry + 2, RED);
                } else {
                    float f = Math.max(0, Math.min(1, m.hp / m.max));
                    g.fill(bx, ry + 5, bx + 38, ry + 9, 0xFF3C1410);
                    g.fill(bx, ry + 5, bx + Math.round(38 * f), ry + 9, PartyHud.hpColor(f));
                    Ui.scaledText(g, font, String.valueOf(Math.round(m.hp)), bx + 41, ry + 4, 0.75F, CREAM, false);
                }
                Ui.scaledText(g, font, m.id.toString().equals(myId) ? L("나", "me") : PartyHud.where(m), bx, ry + 12.5F, 0.75F, DIM, false);
            }
            if (leading && !m.id.toString().equals(myId)) {
                int bx = rx + rw - 15, by = ry + 5;
                button(g, bx, by, 12, 12, "⋯", 0, mx, my, () -> {
                    menuFor = menuFor.equals(m.name) ? "" : m.name;
                    menuX = bx - 60;
                    menuY = by + 13;
                });
            }
        }
        membersShownForTest = Math.min(ROWS, ms.size());
        g.fill(x0 + 8, y0 + 150, x0 + LW - 8, y0 + 151, GOLD_LO);
        toggle(g, x0 + 10, y0 + 156, cfg.partyOutlines, L("윤곽", "Outline"), () -> {
            cfg.partyOutlines = !cfg.partyOutlines;
            cfg.save();
        });
        toggle(g, x0 + 62, y0 + 156, cfg.partyPings, L("핑", "Pings"), () -> {
            cfg.partyPings = !cfg.partyPings;
            cfg.save();
        });
        toggle(g, x0 + 106, y0 + 156, cfg.partyHudEnabled, "HUD", () -> {
            cfg.partyHudEnabled = !cfg.partyHudEnabled;
            cfg.save();
        });
        button(g, x0 + 8, y0 + 167, 100, 13, L("HUD 모양: ", "Display: ") + PartyHud.styleName(PartyHud.style()), 0, mx, my, () -> {
            cfg.partyHudStyle = PartyHud.STYLES.get((PartyHud.STYLES.indexOf(PartyHud.style()) + 1) % PartyHud.STYLES.size());
            cfg.save();
        });
        button(g, x0 + 111, y0 + 167, LW - 119, 13, L("HUD 자리", "Move"), 0, mx, my, () -> moving = true);
        button(g, x0 + 8, y0 + 183, 74, 13, L("파티 대화", "Party chat"), mine ? 0 : 3, mx, my, () -> mc.setScreen(new ChatScreen("/pc ")));
        button(g, x0 + LW - 82, y0 + 183, 74, 13, L("파티 나가기", "Leave party"), mine ? 2 : 3, mx, my, () -> PartyClient.send(PartyActionPacket.LEAVE, ""));
        // ---------------- 오른쪽: 초대
        panel(g, x2, y0, x2 + RW, y0 + H);
        g.drawString(font, RaidText.c(L("초대", "Invite"), RaidText.SERIF), x2 + 8, y0 + 7, GOLD_HI, false);
        g.fill(x2 + 8, y0 + 23, x2 + RW - 8, y0 + 24, GOLD_LO);
        g.fill(x2 + 8, y0 + 27, x2 + RW - 8, y0 + 41, GOLD_LO);
        g.fill(x2 + 9, y0 + 28, x2 + RW - 9, y0 + 40, 0xFF160F0A);
        if (search.getValue().isEmpty() && !search.isFocused()) RaidText.draw(g, font, L("이름 찾기…", "Find a name…"), RaidText.SANS, x2 + 11, y0 + 30, DIM);
        String needle = search.getValue().trim().toLowerCase(Locale.ROOT);
        List<JsonObject> on = new ArrayList<>();
        if (data.has("online")) {
            JsonArray arr = data.getAsJsonArray("online");
            for (JsonElement e : arr) {
                JsonObject o = e.getAsJsonObject();
                if (needle.isEmpty() || o.get("name").getAsString().toLowerCase(Locale.ROOT).contains(needle)) on.add(o);
            }
        }
        inviteScroll = Math.max(0, Math.min(Math.max(0, on.size() - IROWS), inviteScroll));
        boolean canInvite = !mine || leading;
        for (int i = 0; i < IROWS && inviteScroll + i < on.size(); i++) {
            JsonObject o = on.get(inviteScroll + i);
            String name = o.get("name").getAsString();
            int rx = x2 + 8, ry = y0 + 45 + i * IROW, rw = RW - 16;
            g.fill(rx, ry, rx + rw, ry + IROW - 2, (inviteScroll + i) % 2 == 0 ? INK2 : INK3);
            PartyClient.Member fake = new PartyClient.Member();
            try {
                fake.id = java.util.UUID.fromString(o.get("id").getAsString());
                g.fill(rx + 2, ry + 2, rx + 16, ry + 16, GOLD_LO);
                PartyHud.face(g, fake, rx + 3, ry + 3, 12, false);
            } catch (Exception ignored) {
            }
            RaidText.draw(g, font, RaidText.clip(font, name, RaidText.SANS, 50), RaidText.SANS, rx + 19, ry + 1, CREAM);
            int dist = o.get("dist").getAsInt();
            boolean busy = o.get("busy").getAsBoolean(), invited = o.get("invited").getAsBoolean();
            String sub = invited ? L("초대 보냄 · ", "Invited · ") + (o.has("left") ? o.get("left").getAsInt() : 0) + L("초", "s")
                    : busy ? L("다른 파티", "In a party") : dist >= 0 ? L("가까이 ", "") + dist + L("칸", "m away") : dimName(o.get("dim").getAsString());
            Ui.scaledText(g, font, sub, rx + 19, ry + 10.5F, 0.7F, DIM, false);
            if (invited) button(g, rx + rw - 25, ry + 3, 23, 12, L("취소", "Undo"), 0, mx, my, () -> PartyClient.send(PartyActionPacket.CANCEL, name));
            else button(g, rx + rw - 25, ry + 3, 23, 12, L("초대", "Invite"), busy || !canInvite ? 3 : 1, mx, my, () -> PartyClient.send(PartyActionPacket.INVITE, name));
        }
        onlineShownForTest = Math.min(IROWS, on.size());
        if (on.isEmpty()) RaidText.center(g, font, L("초대할 사람이 없습니다.", "Nobody to invite."), RaidText.SANS, x2 + RW / 2, y0 + 80, DIM);
        RaidText.draw(g, font, L("받은 초대", "Invitation"), RaidText.SANS, x2 + 8, y0 + 150, GOLD_HI);
        g.fill(x2 + 8, y0 + 161, x2 + RW - 8, y0 + 196, INK2);
        inviteShownForTest = data.has("invite");
        if (data.has("invite")) {
            JsonObject inv = data.getAsJsonObject("invite");
            String from = inv.get("from").getAsString();
            RaidText.draw(g, font, RaidText.clip(font, L(from + " 의 파티 (" + inv.get("size").getAsInt() + "명)", from + "'s party (" + inv.get("size").getAsInt() + ")"), RaidText.SANS, RW - 24),
                    RaidText.SANS, x2 + 12, y0 + 164, CREAM);
            button(g, x2 + 12, y0 + 178, 44, 14, L("수락", "Accept"), 1, mx, my, () -> PartyClient.send(PartyActionPacket.ACCEPT, ""));
            button(g, x2 + 60, y0 + 178, 44, 14, L("거절", "Decline"), 0, mx, my, () -> PartyClient.send(PartyActionPacket.DECLINE, ""));
        } else {
            RaidText.draw(g, font, L("없음", "None"), RaidText.SANS, x2 + 12, y0 + 174, DIM);
        }
        super.render(g, mx, my, pt);
        // ---------------- ⋯ 메뉴 (맨 위에)
        if (!menuFor.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(menuX - 1, menuY - 1, menuX + 75, menuY + 32, GOLD);
            g.fill(menuX, menuY, menuX + 74, menuY + 31, INK);
            String who = menuFor;
            List<Hit> keep = new ArrayList<>(hits);
            hits.clear();   // 메뉴가 떠 있는 동안에는 메뉴의 단추만 눌린다
            button(g, menuX + 2, menuY + 2, 70, 13, L("파티장 넘기기", "Make leader"), 0, mx, my, () -> {
                PartyClient.send(PartyActionPacket.PROMOTE, who);
                menuFor = "";
            });
            button(g, menuX + 2, menuY + 16, 70, 13, L("내보내기", "Remove"), 2, mx, my, () -> {
                PartyClient.send(PartyActionPacket.KICK, who);
                menuFor = "";
            });
            if (hits.isEmpty()) hits.addAll(keep);
            g.pose().popPose();
        }
    }

    private static String dimName(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> L("오버월드", "Overworld");
            case "minecraft:the_nether" -> L("지옥", "Nether");
            case "minecraft:the_end" -> L("엔드", "The End");
            default -> L("다른 세계", "Elsewhere");
        };
    }

    /** HUD 자리 미리 보기에 쓸 사람들 (파티가 없으면 본보기 셋). */
    private static List<PartyClient.Member> sample() {
        List<PartyClient.Member> l = PartyHud.others();
        if (!l.isEmpty()) return l;
        List<PartyClient.Member> out = new ArrayList<>();
        String[] names = {"Aria_K", "Rowan", "Haneul"};
        for (int i = 0; i < 3; i++) {
            PartyClient.Member m = new PartyClient.Member();
            m.id = new java.util.UUID(0L, i + 1);
            m.name = names[i];
            m.online = i < 2;
            m.leader = i == 0;
            m.hp = i == 0 ? 14 : 5;
            m.color = i + 1;
            out.add(m);
        }
        return out;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (moving) {
            ClientConfig cfg = ClientConfig.get();
            cfg.partyHudX = Math.max(0, Math.min(0.95, mx / Math.max(1, width)));
            cfg.partyHudY = Math.max(0, Math.min(0.95, my / Math.max(1, height)));
            cfg.save();
            moving = false;
            return true;
        }
        for (Hit h : new ArrayList<>(hits)) {
            if (Ui.inside(mx, my, h.x, h.y, h.w, h.h)) {
                Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                h.run.run();
                return true;
            }
        }
        if (!menuFor.isEmpty()) {
            menuFor = "";
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        int x0 = (width - LW - GAP - RW) / 2;
        if (mx < x0 + LW + GAP / 2.0) scroll -= (int) Math.signum(delta);
        else inviteScroll -= (int) Math.signum(delta);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (moving && key == 256) {
            moving = false;
            return true;
        }
        if (search != null && search.isFocused() && key != 256) return search.keyPressed(key, scan, mods) || true;
        if (ClientModEvents.PARTY_KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** 점검용: 단추의 수. */
    public int hitsForTest() {
        return hits.size();
    }
}
