package com.rtshop.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.rtshop.net.StoryPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 이야기 연출 받기, 아이템 이야기(보스가 떨어뜨린 물건의 설명) 붙이기. */
public final class StoryClient {
    private StoryClient() {
    }

    /** 아이템 ID → 이야기 줄들. */
    public static final Map<String, List<String>> LORE = new HashMap<>();

    public static void receive(int kind, String json) {
        if (kind == StoryPacket.CINEMA) {
            // 대화창이 열려 있으면 닫고 연출을 보여 준다 (장 제목·환영은 화면 전체를 쓴다)
            try {
                JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
                if (o.has("closeScreen") && o.get("closeScreen").getAsBoolean() && mc.screen != null) mc.setScreen(null);
            } catch (Exception ignored) {
            }
            Cinematic.play(json);
        } else if (kind == StoryPacket.GRADES) {
            // 서버의 뽑기 등급 목록 (이름·색·연출): 화면과 아이템 설명이 이 목록으로 그린다
            try {
                com.rtshop.gacha.GachaGrades.apply(com.rtshop.gacha.GachaGrades.parse(json));
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.MUSIC) {
            try {
                BossMusicClient.receive(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.MAP_MARKS) {
            try {
                MapMarkClient.receive(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.ITEM_NOTES) {
            try {
                ItemNoteTips.receive(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.ARROW) {
            com.rtshop.arrow.ArrowPick.clientKey = json == null ? "" : json;   // 4.0.0: 서버에 저장된 고른 화살 (접속할 때)
        } else if (kind == StoryPacket.STUCK || kind == StoryPacket.DRAW) {
            try {
                ArrowLooks.receive(kind, json);   // 4.4.0: 사람 몸에 꽂힌 화살 · 남이 당기는 활의 화살
            } catch (Exception e) {
                com.rtshop.util.Safe.report("ArrowLooks.receive", e);
            }
        } else if (kind == StoryPacket.PROMO) {
            try {
                PromotionScreen.receive(json);   // 4.2.0: 전직 화면 (두 장의 카드)
            } catch (Exception e) {
                com.rtshop.util.Safe.report("PromotionScreen.receive", e);
            }
        } else if (kind == StoryPacket.TRIAL) {
            try {
                TrialHud.receive(json);   // 4.2.0: 직업 시련 화면 표시
            } catch (Exception e) {
                com.rtshop.util.Safe.report("TrialHud.receive", e);
            }
        } else if (kind == StoryPacket.SKILLS) {
            try {
                SkillTreeScreen.receive(json);   // 4.1.0: 스킬 트리 · 생활 직업 레벨
            } catch (Exception e) {
                com.rtshop.util.Safe.report("SkillTreeScreen.receive", e);
            }
        } else if (kind == StoryPacket.AMBUSH) {
            AmbushHud.receive(json);   // 4.5.0 기습 습격: 위의 줄 · 쪽지
        } else if (kind == StoryPacket.AMBUSH_RESULT) {
            AmbushResultScreen.receive(json);   // 4.5.0 기습 습격: 시상대
        } else if (kind == StoryPacket.AUCTION) {
            AuctionScreen.receive(json);   // 4.5.0 경매장 (목록형)
        } else if (kind == StoryPacket.AUCTION_NOTE) {
            AuctionNotes.receive(json);   // 4.5.0 경매 알림 쪽지
        } else if (kind == StoryPacket.AUCTION_LIVE) {
            AuctionStageScreen.receive(json);   // 4.5.0 서버 경매 (경매대형)
        } else if (kind == StoryPacket.FLAME) {
            try {
                FirstFlameFx.flash(Float.parseFloat(json));   // 4.0.0: 최초의 불꽃이 맞은 자리 둘레 — 화면 가장자리에 금빛
            } catch (RuntimeException ignored) {
            }
        } else if (kind == StoryPacket.LOAN) {
            try {
                LoanScreen.open(JsonParser.parseString(json).getAsJsonObject());   // 3.99.1: 대여 장비 고르기
            } catch (Exception e) {
                com.rtshop.util.Safe.report("LoanScreen.open", e);
            }
        } else if (kind == StoryPacket.COMMISSION) {
            try {
                CommissionScreen.open(JsonParser.parseString(json).getAsJsonObject());   // 3.98.0: 장비 의뢰
            } catch (Exception e) {
                com.rtshop.util.Safe.report("CommissionScreen.open", e);
            }
        } else if (kind == StoryPacket.GUIDE) {
            try {
                net.minecraft.client.Minecraft.getInstance().setScreen(new GuideScreen(JsonParser.parseString(json).getAsJsonObject()));
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.CODEX) {
            try {
                CodexScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.CODEX_MOB) {
            try {
                CodexScreen.detail(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.NPC_LOOKS) {
            NpcLookClient.receive(json);
        } else if (kind == StoryPacket.EXAMINE) {
            try {
                com.rtshop.story.Examine.clientReceive(json);
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.STOCKS) {
            try {
                StockScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.PETITIONS) {
            try {
                PetitionScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.RANKS) {
            try {
                RankScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.TITLES) {
            try {
                TitleScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.READ) {
            // 이야기 물건(서약서·연대기 페이지·일지)을 펼쳐 읽는다
            try {
                net.minecraft.client.Minecraft.getInstance().setScreen(new ReadScreen(JsonParser.parseString(json).getAsJsonObject()));
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.NOTEBOOK) {
            try {
                net.minecraft.client.Minecraft.getInstance().setScreen(new NotebookScreen(JsonParser.parseString(json).getAsJsonObject()));
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.SPOTS) {
            try {
                SpotClient.receive(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.BOUNTY) {
            try {
                BountyScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.DIALOGUE) {
            try {
                DialogueScreen.open(JsonParser.parseString(json).getAsJsonObject());
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.GATE) {
            try {
                JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                GATE_RARE = o.has("rare") ? o.get("rare").getAsString() : "";
                GATE_EPIC = o.has("epic") ? o.get("epic").getAsString() : "";
                GATE_WEAPON_GACHA = o.has("weaponGacha") ? o.get("weaponGacha").getAsString() : "";
                GATE_ITEMS.clear();
                if (o.has("items")) {
                    for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("items").entrySet()) GATE_ITEMS.put(e.getKey(), e.getValue().getAsString());
                }
            } catch (Exception ignored) {
            }
        } else if (kind == StoryPacket.LORE) {
            try {
                JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                LORE.clear();
                for (Map.Entry<String, JsonElement> e : o.entrySet()) {
                    List<String> lines = new ArrayList<>();
                    if (e.getValue().isJsonArray()) {
                        for (JsonElement l : e.getValue().getAsJsonArray()) lines.add(l.getAsString());
                    }
                    LORE.put(e.getKey(), lines);
                }
            } catch (Exception ignored) {
            }
        }
    }

    /** 서버가 알려 준 장비 잠금: 희귀/서사 장비를 사려면 마쳐야 하는 장 ("" = 열림). */
    public static String GATE_RARE = "", GATE_EPIC = "";
    /** 3.84: 무기 뽑기(티켓)가 닫혀 있으면 "1장". */
    public static String GATE_WEAPON_GACHA = "";
    /** 4.0.0: 장으로 잠근 화살 (EffectArrows.gateKey → "1장" 같은 잠금 이름, "" = 열림). */
    public static final Map<String, String> GATE_ITEMS = new java.util.concurrent.ConcurrentHashMap<>();

    /** 상점에서 이 장비가 잠겨 있으면 "1장" 같은 장 이름, 아니면 null (서버 StoryGates 와 같은 규칙). */
    public static String lockedChapter(net.minecraft.world.item.ItemStack s) {
        if (s.isEmpty()) return null;
        net.minecraft.world.entity.player.Player p = net.minecraft.client.Minecraft.getInstance().player;
        if (p != null && p.isCreative()) return null;
        // 3.84: 무기 뽑기 티켓은 1장을 마친 뒤에 (서버가 보낸 epic 잠금 = 1장)
        if (com.rtshop.gacha.Gacha.weaponTicket(s)) return GATE_WEAPON_GACHA.isEmpty() ? null : GATE_WEAPON_GACHA;
        String arrowKey = com.rtshop.arrow.EffectArrows.gateKey(s);
        if (arrowKey != null) {
            String lock = GATE_ITEMS.get(arrowKey);
            return lock == null || lock.isEmpty() ? null : lock;
        }
        if (!(s.isDamageableItem() || s.getItem() instanceof net.minecraft.world.item.ArmorItem)) return null;
        net.minecraft.world.item.Rarity r = s.getRarity();
        if (r == net.minecraft.world.item.Rarity.EPIC && !GATE_EPIC.isEmpty()) return GATE_EPIC;
        if ((r == net.minecraft.world.item.Rarity.RARE || r == net.minecraft.world.item.Rarity.EPIC) && !GATE_RARE.isEmpty()) return GATE_RARE;
        return null;
    }

    public static void onTooltip(ItemTooltipEvent event) {
        if (LORE.isEmpty() || event.getItemStack().isEmpty()) return;
        String boss = event.getItemStack().hasTag() ? event.getItemStack().getTag().getString("rtshop_lore") : "";
        List<String> lines = boss.isEmpty() ? null : LORE.get("boss:" + boss);
        if (lines == null) {
            ResourceLocation rl = ForgeRegistries.ITEMS.getKey(event.getItemStack().getItem());
            if (rl == null) return;
            lines = LORE.get(rl.toString());
        }
        if (lines == null || lines.isEmpty()) return;
        event.getToolTip().add(Component.empty());
        for (String l : lines) event.getToolTip().add(Component.literal(l).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
