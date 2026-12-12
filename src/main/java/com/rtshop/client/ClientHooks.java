package com.rtshop.client;

import com.rtshop.net.LandInfoPacket;
import com.rtshop.net.JobEditorPacket;
import com.rtshop.net.JobOpenPacket;
import com.rtshop.net.QuestEditorPacket;
import com.rtshop.net.QuestOpenPacket;
import com.rtshop.shop.ShopData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

/** 클라이언트 전용 진입점 (패킷 핸들러가 DistExecutor 로만 호출). */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void setBalance(long wallet, long bank) {
        ClientEconomy.wallet = wallet;
        ClientEconomy.bank = bank;
    }

    public static void openShop(ShopData data) {
        Minecraft.getInstance().setScreen(new ShopScreen(data));
    }

    /** 열려 있는 상점(식당)의 메뉴가 늘었다. */
    public static void shopMenu(String shopId, int version, int[] buyable) {
        if (Minecraft.getInstance().screen instanceof ShopScreen screen) {
            screen.setMenu(shopId, version, buyable);
        }
    }

    /** 3.89 (N-23 · N-24): 열린 상점의 납품 잠김을 새로 받았다. */
    public static void shopLocks(String shopId, int version, int[] index, String[] notes) {
        if (Minecraft.getInstance().screen instanceof ShopScreen screen) {
            screen.setLocks(shopId, version, index, notes);
        }
    }

    public static void openBank(double lossMin, double lossMax) {
        Minecraft.getInstance().setScreen(new BankScreen(lossMin, lossMax));
    }

    public static void onResult(Component message, boolean success) {
        Minecraft mc = Minecraft.getInstance();
        if (MagicClient.sceneResult(message, success)) return;
        if (mc.screen instanceof ShopScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof BankScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof QuestEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof JobScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof SkillTreeScreen screen) {
            screen.showResult(message, success);   // 4.1.0
        } else if (mc.screen instanceof JobEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof JobEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof QuestEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof GachaScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof MagicGachaScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof MagicEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof GachaEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof GachaEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof AttendanceScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof AttendanceEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof AttendanceEditScreen screen) {
            screen.showResult(message, success);
        } else if (mc.player != null) {
            NoticeHud.push(message);
        }
    }

    /** 퀘스트 창을 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openQuest(QuestOpenPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (packet.journal) {
            // 수첩: 어디서나 내용만 본다 (/rtshop quest)
            if (mc.screen instanceof QuestScreen screen) {
                screen.update(packet);
            } else {
                mc.setScreen(new QuestScreen(packet));
            }
            return;
        }
        // NPC 와의 퀘스트 이야기: 받기·보고·그만두기를 대화 상자에서 한다
        if (mc.screen instanceof QuestTalkScreen screen) {
            screen.update(packet);
        } else if (!(mc.screen instanceof QuestScreen)) {
            mc.setScreen(new QuestTalkScreen(packet));
        }
    }

    /** 퀘스트 편집기를 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openQuestEditor(QuestEditorPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof QuestEditScreen screen) {
            screen.update(packet);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof QuestEditScreen screen) {
            screen.update(packet);
        } else {
            mc.setScreen(new QuestEditScreen(packet));
        }
    }

    /** 직업 화면을 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openJobs(JobOpenPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof JobScreen screen) {
            screen.update(packet);
        } else {
            mc.setScreen(new JobScreen(packet));
        }
    }

    /** 직업 편집기를 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openJobEditor(JobEditorPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof JobEditScreen screen) {
            screen.update(packet.json);
        } else if (mc.screen instanceof PickerScreen p && p.parent instanceof JobEditScreen screen) {
            screen.update(packet.json);
        } else {
            mc.setScreen(new JobEditScreen(packet.json));
        }
    }

    /** 출석 창 / 출석 편집기를 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openAttendance(com.rtshop.net.AttendancePacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (packet.mode == com.rtshop.net.AttendancePacket.EDITOR) {
            if (mc.screen instanceof AttendanceEditScreen screen) {
                screen.update(packet.json);
            } else if (mc.screen instanceof PickerScreen p && p.parent instanceof AttendanceEditScreen screen) {
                screen.update(packet.json);
            } else {
                mc.setScreen(new AttendanceEditScreen(packet.json));
            }
            return;
        }
        if (mc.screen instanceof AttendanceScreen screen) {
            screen.update(packet.json);
        } else {
            mc.setScreen(new AttendanceScreen(packet.json));
        }
    }

    /** 뽑기 창 / 결과 / 편집기 / 자동 분류 / 모의 뽑기. */
    public static void openGacha(com.rtshop.net.GachaPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        GachaEditScreen editor = mc.screen instanceof GachaEditScreen ge ? ge
                : (mc.screen instanceof PickerScreen p && p.parent instanceof GachaEditScreen ge2 ? ge2 : null);
        switch (packet.mode) {
            case com.rtshop.net.GachaPacket.EDITOR -> {
                if (editor != null) {
                    editor.update(packet.json);
                } else {
                    mc.setScreen(new GachaEditScreen(packet.json));
                }
            }
            case com.rtshop.net.GachaPacket.AUTOFILL -> {
                if (editor != null) {
                    editor.autofill(packet.json);
                }
            }
            case com.rtshop.net.GachaPacket.SIM -> {
                if (editor != null) {
                    editor.simulated(packet.json);
                }
            }
            default -> {
                boolean result = packet.mode == com.rtshop.net.GachaPacket.RESULT;
                if (mc.screen instanceof GachaScreen screen) {
                    screen.update(packet.json, result);
                } else {
                    mc.setScreen(new GachaScreen(packet.json));
                    if (result && mc.screen instanceof GachaScreen screen) {
                        screen.update(packet.json, true);
                    }
                }
            }
        }
    }

    /** 무기 설명서를 펼친다. */
    public static void openWeaponManual(net.minecraft.world.item.ItemStack weapon) {
        Minecraft.getInstance().setScreen(new WeaponManualScreen(weapon));
    }

    public static void openHudEditor() {
        Minecraft.getInstance().setScreen(new HudEditScreen());
    }

    /** 4.9.5: 「다시 쓴 연대기」. 자동으로 열 때는 다른 창이 열려 있으면 그 창을 닫은 뒤로 미룬다. */
    public static void openRecap(boolean auto, boolean old, java.util.List<String> ids, int[] states) {
        RecapScreen.open(auto, old, ids, states);
    }

    /** 토지 설정 화면을 열거나, 이미 열려 있으면 내용만 새로 고친다. */
    public static void openLand(List<LandInfoPacket.View> views, int currentId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof LandScreen screen) {
            screen.update(views, currentId);
        } else {
            mc.setScreen(new LandScreen(views, currentId));
        }
    }

    /** 방금 연 보관함이 토지 안에 있다는 서버의 알림 (PIN 버튼 표시용). */
    public static void containerInfo(int containerId, BlockPos pos, boolean canSet, boolean hasPin) {
        ClientLand.containerId = containerId;
        ClientLand.containerPos = pos;
        ClientLand.canSetPin = canSet;
        ClientLand.hasPin = hasPin;
    }

    /** PIN 으로 잠긴 보관함을 열려고 했을 때: PIN 입력 화면. */
    public static void openPinEntry(BlockPos pos) {
        Minecraft.getInstance().setScreen(new PinScreen(pos, PinScreen.Mode.ENTER, false));
    }
}
