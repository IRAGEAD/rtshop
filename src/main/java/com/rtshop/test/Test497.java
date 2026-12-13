package com.rtshop.test;

import com.rtshop.rules.EnchantRules;
import com.rtshop.rules.ItemPolicy;
import com.rtshop.rules.StructureItems;
import com.rtshop.rules.TradeGuard;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.rtshop.test.SelfTest.check;

/**
 * 4.9.7 자체 점검 (서버) — 사용자 12-12 23:10 「내가 전에 말했듯이 상자나 야생에서 모든 방법으로 얻을 수 없도록 막은 조치는 완벽히 된거야?」:
 * ① 주민 · 떠돌이 상인이 파는 것도 야생 상자와 같은 규칙 ② 건축물에 처음부터 놓인 물건 (액자 · 갑옷 거치대 · 미리 채운 보관함) 도.
 * 모드팩 전체 시험에서는 모든 주민 직업 · 떠돌이 상인의 거래와 모든 건축물 설계도 안의 물건을 실제로 뽑아 export/trades.txt · export/structure_items.txt 로 남긴다.
 */
final class Test497 {
    private Test497() {
    }

    private static final int X = 3620, Y = 200, Z = 3620;

    static void run(MinecraftServer server, ServerLevel level) {
        SelfTest.section("4.9.7 (12-12 23:10: nothing banned from wild chests can be had from traders or from items a structure places)");
        Test389.step("4.9.7 trade rule", () -> tradeRule(level));
        Test389.step("4.9.7 structure items", () -> structureItems(level));
        Test389.step("4.9.7 trades audit", () -> tradesAudit(level));
        Test389.step("4.9.7 structures audit", () -> structuresAudit(server));
    }

    /** 이 팩에서 야생 상자 규칙이 막는 모드 장비 하나 (없으면 null — 기본 게임). */
    private static Item modGear() {
        for (Item it : ForgeRegistries.ITEMS) {
            ResourceLocation id = ForgeRegistries.ITEMS.getKey(it);
            if (id == null || id.getNamespace().equals("minecraft") || id.getNamespace().startsWith("rtshop")) continue;
            ItemStack s = new ItemStack(it);
            if (ItemPolicy.gear(it) && ItemPolicy.chestBanned(s) && !ItemPolicy.tradeBanned(s)) return it;   // tradeBan (spmovesets) 에 걸리지 않는 것
        }
        return null;
    }

    private static ItemStack enchantedSword() {
        ItemStack s = new ItemStack(Items.IRON_SWORD);
        s.enchant(Enchantments.SHARPNESS, 2);
        return s;
    }

    // ------------------------------------------------------------------ ① 거래

    private static void tradeRule(ServerLevel level) {
        Item gear = modGear();   // 진짜 규칙으로 고른다
        // 모드가 없는 시험에서는 나침반을 「야생 상자에서 나오지 않는 것」으로 적어 대신 본다
        ItemPolicy.Config tp = ItemPolicy.Config.defaults();
        tp.chestBan.add("minecraft:compass");
        ItemPolicy.setForTest(tp);
        try {
            ItemStack compass = new ItemStack(Items.COMPASS);
            boolean rule = ItemPolicy.tradeResultBanned(compass) && !ItemPolicy.tradeResultBanned(new ItemStack(Items.BREAD))
                    && !ItemPolicy.tradeResultBanned(new ItemStack(Items.IRON_SWORD)) && !ItemPolicy.tradeResultBanned(enchantedSword())
                    && !ItemPolicy.tradeResultBanned(new ItemStack(Items.ENCHANTED_BOOK))   // 인챈트는 noEnchantTrades 가 맡는다
                    && (gear == null || ItemPolicy.tradeResultBanned(new ItemStack(gear)));
            // 거래 틀을 감싸면: 막을 물건을 주는 거래는 만들어지지 않는다
            ItemStack sold = gear == null ? compass : new ItemStack(gear);
            VillagerTrades.ItemListing bad = (trader, random) -> new MerchantOffer(new ItemStack(Items.EMERALD, 5), sold.copy(), 4, 5, 0.05F);
            VillagerTrades.ItemListing good = (trader, random) -> new MerchantOffer(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.BREAD, 6), 16, 1, 0.05F);
            Villager v = new Villager(EntityType.VILLAGER, level);
            MerchantOffer badOffer = EnchantRules.wrap(bad).getOffer(v, level.random);
            MerchantOffer goodOffer = EnchantRules.wrap(good).getOffer(v, level.random);
            // 이미 있던 거래 (업데이트 전에 만들어진 주민): 말을 걸거나 창을 열 때 빠진다
            MerchantOffers offers = new MerchantOffers();
            offers.add(bad.getOffer(v, level.random));
            offers.add(good.getOffer(v, level.random));
            v.setOffers(offers);
            int stripped = TradeGuard.strip(v);
            boolean left = v.getOffers().size() == 1 && v.getOffers().get(0).getResult().is(Items.BREAD);
            // 4.9.8: tradeAllow 에 적으면 야생 상자 규칙에 걸려도 계속 판다 (적혀 있지 않은 다른 물건은 그대로 막힘)
            tp.chestBan.add("minecraft:clock");
            tp.tradeAllow.add("minecraft:compass");
            ItemPolicy.setForTest(tp);
            boolean allow = !ItemPolicy.tradeResultBanned(compass) && ItemPolicy.tradeResultBanned(new ItemStack(Items.CLOCK))
                    && ItemPolicy.chestBanned(compass)   // 야생 상자에서는 여전히 나오지 않는다
                    && (gear != null || EnchantRules.wrap(bad).getOffer(v, level.random) != null);
            ItemPolicy.Config d = ItemPolicy.Config.defaults();
            boolean defaults = d.tradeAllow.size() == 12 && d.tradeAllow.contains("roulettecasino:croupier_hiring_card") && d.tradeAllow.contains("kaleidoscope_cookery:recipe_item")
                    && !d.tradeAllow.contains("farm_and_charm:pitchfork") && !d.tradeAllow.contains("farm_and_charm:dungarees") && !d.tradeAllow.contains("quark:ancient_tome");
            check("4.9.8 tradeAllow: an item written there is sold by traders again although wild chests still don't give it, other banned items stay banned; "
                            + "the default list is the 12 harmless items (crops · compost · fertilizer · kitchen tools · recipe · ash brick · antique ink · croupier hiring card), "
                            + "not the pitchfork · dungarees · ancient tome",
                    allow && defaults, "allow " + allow + " · defaults " + defaults + " " + d.tradeAllow.size());
            tp.tradeAllow.clear();
            // 끄면 (tradeLikeChest = false) 예전처럼 판다
            tp.tradeLikeChest = false;
            ItemPolicy.setForTest(tp);
            boolean off = !ItemPolicy.tradeResultBanned(compass) && EnchantRules.wrap(bad).getOffer(v, level.random) != null;
            check("4.9.7 villagers and wandering traders don't sell what wild chests don't give (" + (gear == null ? "a compass written into chestBan" : ForgeRegistries.ITEMS.getKey(gear)) + "): "
                            + "such a trade is never made, one made before the update is taken off when the trader is used, bread · a plain iron sword stay, "
                            + "enchanted books and enchantments are left to noEnchantTrades, and tradeLikeChest switches it off",
                    rule && badOffer == null && goodOffer != null && stripped == 1 && left && off,
                    "rule " + rule + " · new trade " + (badOffer == null ? "not made" : "made") + " / bread " + (goodOffer != null) + " · stripped " + stripped + " left " + left + " · off " + off);
        } finally {
            ItemPolicy.reload();
        }
    }

    // ------------------------------------------------------------------ ② 건축물의 물건

    private static void structureItems(ServerLevel level) {
        BlockPos c = new BlockPos(X, Y, Z);
        level.getChunk(c);
        BlockState was = level.getBlockState(c), was2 = level.getBlockState(c.east()), was4 = level.getBlockState(c.above(4));
        List<Entity> made = new ArrayList<>();
        try {
            // 미리 채운 상자: 인챈트 북 (막음) · 빵 (남김)
            level.setBlock(c, Blocks.CHEST.defaultBlockState(), 2);
            ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(c);
            chest.setItem(0, new ItemStack(Items.ENCHANTED_BOOK));
            chest.setItem(1, new ItemStack(Items.BREAD, 3));
            chest.setItem(2, enchantedSword());
            int cut = StructureItems.sanitizeBlockEntity(chest);
            boolean chestOk = cut == 2 && chest.getItem(0).isEmpty() && chest.getItem(1).is(Items.BREAD) && chest.getItem(2).isEmpty();
            // 전리품 표가 걸린 상자는 그대로 (열 때 전리품 규칙이 적용된다)
            level.setBlock(c.east(), Blocks.CHEST.defaultBlockState(), 2);
            ChestBlockEntity loot = (ChestBlockEntity) level.getBlockEntity(c.east());
            loot.setLootTable(new ResourceLocation("minecraft", "chests/simple_dungeon"), 1L);
            int lootCut = StructureItems.sanitizeBlockEntity(loot);
            // 소환기의 몹 설정 (든 장비) 은 그대로 — 잡을 때 드랍 규칙으로 빠지고, 지우면 그 건축물의 싸움이 바뀐다
            level.setBlock(c.above(4), Blocks.SPAWNER.defaultBlockState(), 2);
            net.minecraft.world.level.block.entity.BlockEntity sp = level.getBlockEntity(c.above(4));
            CompoundTag st = sp.saveWithoutMetadata();
            CompoundTag ent = new CompoundTag();
            ent.putString("id", "minecraft:zombie");
            ListTag hands = new ListTag();
            hands.add(enchantedSword().save(new CompoundTag()));
            hands.add(new CompoundTag());
            ent.put("HandItems", hands);
            CompoundTag sd = new CompoundTag();
            sd.put("entity", ent);
            st.put("SpawnData", sd);
            sp.load(st);
            int spawnerCut = StructureItems.sanitizeBlockEntity(sp);
            boolean spawnerKept = spawnerCut == 0 && sp.saveWithoutMetadata().getCompound("SpawnData").getCompound("entity").getList("HandItems", Tag.TAG_COMPOUND)
                    .getCompound(0).getString("id").equals("minecraft:iron_sword");
            // 액자 · 갑옷 거치대: 땅이 완성되는 동안 들어온 것처럼 기다렸다가 새 청크 알림 때 정리
            ItemFrame frame = new ItemFrame(level, c.above(2), net.minecraft.core.Direction.NORTH);
            frame.setItem(new ItemStack(Items.ENCHANTED_BOOK), false);
            ItemFrame breadFrame = new ItemFrame(level, c.above(2).east(), net.minecraft.core.Direction.NORTH);
            breadFrame.setItem(new ItemStack(Items.BREAD), false);
            ArmorStand stand = new ArmorStand(level, X + 0.5, Y + 1, Z + 2.5);
            stand.setItemSlot(EquipmentSlot.MAINHAND, enchantedSword());
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            Item gear = modGear();
            if (gear != null) stand.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(gear));
            for (Entity e : List.of(frame, breadFrame, stand)) {
                made.add(e);
                StructureItems.pendForTest(e);
            }
            LevelChunk chunk = level.getChunkAt(c);
            List<WeakReference<Entity>> pending = StructureItems.takePendingForTest(chunk.getPos());
            StructureItems.sanitizeChunk(chunk, pending);
            boolean entOk = frame.getItem().isEmpty() && breadFrame.getItem().is(Items.BREAD) && stand.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()
                    && stand.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET) && stand.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty();
            check("4.9.7 items a structure places itself are cleaned when the land is first made: a pre-filled chest loses the enchanted book and the enchanted sword (bread stays), "
                            + "a chest with a loot table is left for the loot rules, a spawner's mob keeps its gear (its drops are cleaned when killed), "
                            + "an item frame · armor stand lose the banned items (bread, a plain iron helmet stay)",
                    chestOk && lootCut == 0 && entOk && spawnerKept,
                    "chest cut " + cut + " ok " + chestOk + " · loot chest " + lootCut + " · spawner kept " + spawnerKept + " · frame " + frame.getItem() + " · bread frame " + breadFrame.getItem()
                            + " · stand " + stand.getItemBySlot(EquipmentSlot.MAINHAND) + " / " + stand.getItemBySlot(EquipmentSlot.HEAD) + " / " + stand.getItemBySlot(EquipmentSlot.OFFHAND)
                            + " · pending " + (pending == null ? 0 : pending.size()));
            // 디스크에서 읽은 땅 (새 청크가 아님): 기다리던 것을 버리고 손대지 않는다 — 사람이 놓은 액자는 그대로
            ItemFrame mine = new ItemFrame(level, c.above(3), net.minecraft.core.Direction.NORTH);
            mine.setItem(new ItemStack(Items.ENCHANTED_BOOK), false);
            made.add(mine);
            StructureItems.pendForTest(mine);
            net.minecraftforge.event.level.ChunkEvent.Load old = new net.minecraftforge.event.level.ChunkEvent.Load(chunk, false);
            StructureItems.onChunkLoad(old);
            boolean kept = mine.getItem().is(Items.ENCHANTED_BOOK) && StructureItems.takePendingForTest(chunk.getPos()) == null;
            check("4.9.7 land read back from disk is not touched (a frame someone put up keeps its enchanted book)", kept, mine.getItem());
        } finally {
            for (Entity e : made) e.discard();
            level.removeBlockEntity(c);
            level.removeBlockEntity(c.east());
            level.removeBlockEntity(c.above(4));
            level.setBlock(c, was, 2);
            level.setBlock(c.east(), was2, 2);
            level.setBlock(c.above(4), was4, 2);
        }
    }

    // ------------------------------------------------------------------ 점검 목록: 거래

    private static boolean skipListing(VillagerTrades.ItemListing l) {
        String n = l.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        return n.contains("map") || n.contains("explor");   // 지도 거래: 구조물을 찾느라 세계를 오래 뒤진다
    }

    private static String tag(MerchantOffer o) {
        if (EnchantRules.enchanted(o.getResult())) return "인챈트 (3.94.4 부터 뺌)";
        if (ItemPolicy.tradeBanned(o.getResult()) || ItemPolicy.tradeBanned(o.getBaseCostA()) || ItemPolicy.tradeBanned(o.getCostB())) return "tradeBan (뺌)";
        if (ItemPolicy.tradeResultBanned(o.getResult())) return "4.9.7 부터 뺌";
        return "남음";
    }

    private static void tradesAudit(ServerLevel level) throws Exception {
        RandomSource r = RandomSource.create(4970L);
        StringBuilder out = new StringBuilder();
        out.append("# 주민 · 떠돌이 상인의 거래 (RT Shop 4.9.7 점검) — 거래 틀마다 6번씩 만들어 본 결과\n");
        out.append("# 「남음」 = 지금 판에서 그대로 파는 것 · 「… 뺌」 = 그 규칙으로 만들어지지 않거나 이미 있던 것도 빠짐. 지도 거래는 세계를 뒤져서 건너뜀.\n\n");
        Map<String, Integer> removedByMod = new TreeMap<>();
        int professions = 0, listings = 0, kept = 0, cut = 0, leak = 0, outside = 0;
        java.util.Set<String> allowSold = new java.util.TreeSet<>(), allowLost = new java.util.TreeSet<>();   // 4.9.8: tradeAllow 의 물건 — 파는 것 · 그래도 빠진 것
        StringBuilder leaks = new StringBuilder();
        for (VillagerProfession prof : ForgeRegistries.VILLAGER_PROFESSIONS) {
            if (prof == VillagerProfession.NONE || prof == VillagerProfession.NITWIT) continue;
            Int2ObjectMap<VillagerTrades.ItemListing[]> m = VillagerTrades.TRADES.get(prof);
            if (m == null || m.isEmpty()) continue;
            professions++;
            out.append("## ").append(ForgeRegistries.VILLAGER_PROFESSIONS.getKey(prof)).append('\n');
            Villager v = new Villager(EntityType.VILLAGER, level);
            for (int lv = 1; lv <= 5; lv++) {
                VillagerTrades.ItemListing[] ls = m.get(lv);
                if (ls == null) continue;
                v.setVillagerData(v.getVillagerData().setProfession(prof).setLevel(lv));
                Map<String, String> seen = new LinkedHashMap<>();
                for (VillagerTrades.ItemListing wrapped : ls) {
                    if (wrapped == null) continue;
                    VillagerTrades.ItemListing raw = EnchantRules.unwrap(wrapped);
                    if (skipListing(raw)) {
                        seen.put("(지도 거래 " + raw.getClass().getSimpleName() + ")", "건너뜀");
                        continue;
                    }
                    listings++;
                    for (int i = 0; i < 6; i++) {
                        MerchantOffer o, w;
                        try {
                            o = raw.getOffer(v, r);
                            w = wrapped.getOffer(v, r);
                        } catch (Throwable t) {
                            seen.put("(오류 " + raw.getClass().getSimpleName() + ": " + t + ")", "");
                            break;
                        }
                        if (w != null && (ItemPolicy.tradeResultBanned(w.getResult()) || EnchantRules.enchanted(w.getResult()) || TradeGuard.banned(w))) {
                            if (raw == wrapped) outside++;   // 거래 행사 밖에서 더해진 틀: 만들어지기는 하지만 말을 걸 때 · 창을 열 때 빠진다
                            else {
                                leak++;
                                if (leaks.length() < 400) leaks.append(ForgeRegistries.VILLAGER_PROFESSIONS.getKey(prof)).append(' ').append(ForgeRegistries.ITEMS.getKey(w.getResult().getItem())).append(", ");
                            }
                        }
                        if (o == null) continue;
                        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(o.getResult().getItem()));
                        String t = tag(o);
                        if (ItemPolicy.Config.TRADE_ALLOW_498.contains(id)) {
                            if (w != null && t.equals("남음")) allowSold.add(id);
                            else if (!EnchantRules.enchanted(o.getResult())) allowLost.add(id);
                        }
                        if (seen.put(id + (o.getResult().isEnchanted() ? " (인챈트)" : ""), t) == null) {
                            if (t.equals("남음")) kept++;
                            else {
                                cut++;
                                if (t.startsWith("4.9.7")) removedByMod.merge(id.substring(0, id.indexOf(':')), 1, Integer::sum);
                            }
                        }
                    }
                }
                if (!seen.isEmpty()) {
                    out.append("- ").append(lv).append("단계: ");
                    List<String> parts = new ArrayList<>();
                    for (Map.Entry<String, String> e : seen.entrySet()) parts.add(e.getKey() + (e.getValue().isEmpty() ? "" : " [" + e.getValue() + "]"));
                    out.append(String.join(", ", parts)).append('\n');
                }
            }
            out.append('\n');
        }
        // 떠돌이 상인
        out.append("## 떠돌이 상인\n");
        WanderingTrader wt = new WanderingTrader(EntityType.WANDERING_TRADER, level);
        for (int k = 1; k <= 2; k++) {
            VillagerTrades.ItemListing[] ls = VillagerTrades.WANDERING_TRADER_TRADES.get(k);
            if (ls == null) continue;
            Map<String, String> seen = new LinkedHashMap<>();
            for (VillagerTrades.ItemListing wrapped : ls) {
                if (wrapped == null) continue;
                VillagerTrades.ItemListing raw = EnchantRules.unwrap(wrapped);
                if (skipListing(raw)) continue;
                listings++;
                for (int i = 0; i < 4; i++) {
                    MerchantOffer o, w;
                    try {
                        o = raw.getOffer(wt, r);
                        w = wrapped.getOffer(wt, r);
                    } catch (Throwable t) {
                        break;
                    }
                    if (w != null && (ItemPolicy.tradeResultBanned(w.getResult()) || EnchantRules.enchanted(w.getResult()) || TradeGuard.banned(w))) {
                        if (raw == wrapped) outside++;
                        else {
                            leak++;
                            if (leaks.length() < 400) leaks.append("wandering ").append(ForgeRegistries.ITEMS.getKey(w.getResult().getItem())).append(", ");
                        }
                    }
                    if (o == null) continue;
                    String id = String.valueOf(ForgeRegistries.ITEMS.getKey(o.getResult().getItem()));
                    String t = tag(o);
                    if (seen.put(id, t) == null) {
                        if (t.equals("남음")) kept++;
                        else {
                            cut++;
                            if (t.startsWith("4.9.7")) removedByMod.merge(id.substring(0, id.indexOf(':')), 1, Integer::sum);
                        }
                    }
                }
            }
            out.append("- ").append(k == 1 ? "보통" : "드문").append(" 거래: ");
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, String> e : seen.entrySet()) parts.add(e.getKey() + (e.getValue().equals("남음") ? "" : " [" + e.getValue() + "]"));
            out.append(String.join(", ", parts)).append('\n');
        }
        out.insert(0, "# 직업 " + professions + " · 거래 틀 " + listings + " · 파는 물건 (단계마다 다른 것) 남음 " + kept + " · 뺌 " + cut + " — 4.9.7 이 새로 빼는 모드: " + removedByMod + "\n");
        write("trades.txt", out.toString());
        SelfTest.info("4.9.7 trades in this pack: " + professions + " professions · " + listings + " trade templates · kept " + kept + " · removed " + cut + " (4.9.7 removes " + removedByMod
                + ") · banned trades from templates added outside the trade event (made, then taken off when the trader is used) " + outside);
        allowLost.removeAll(allowSold);
        int installed = 0;
        boolean gearStays = true;
        for (String id : ItemPolicy.Config.TRADE_ALLOW_498) if (ForgeRegistries.ITEMS.containsKey(new ResourceLocation(id))) installed++;
        for (String id : List.of("farm_and_charm:pitchfork", "farm_and_charm:dungarees", "quark:ancient_tome")) {
            Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
            if (it != null && it != Items.AIR && ForgeRegistries.ITEMS.containsKey(new ResourceLocation(id)) && !ItemPolicy.tradeResultBanned(new ItemStack(it))) gearStays = false;
        }
        SelfTest.info("4.9.8 harmless trades kept (tradeAllow): installed here " + installed + " of 12 · sold by a trader " + allowSold + " · still removed " + allowLost);
        check("4.9.8 every harmless item of tradeAllow that a trader of this pack sells is sold again (none still removed), and the pitchfork · dungarees · ancient tome stay off the trades",
                allowLost.isEmpty() && gearStays && (installed == 0 || !allowSold.isEmpty()), "sold " + allowSold + " · lost " + allowLost + " · gear stays " + gearStays + " · installed " + installed);
        check("4.9.7 no trade template of any villager profession or the wandering trader that went through the trade event makes a trade selling something wild chests don't give, "
                + "an enchanted item or a trade-banned item", leak == 0, "leaks " + leak + " " + leaks);
    }

    // ------------------------------------------------------------------ 점검 목록: 건축물 설계도

    /** 엔티티 종류마다: 건축물 정리가 손대는 종류인가 (액자 · 갑옷 거치대 · 수레 상자 · 떨어진 물건). 만들어 보고 안다. */
    private static final Map<String, Boolean> HANDLED = new java.util.HashMap<>();

    private static boolean handledEntity(ServerLevel level, String id) {
        return HANDLED.computeIfAbsent(id, k -> {
            try {
                Entity e = EntityType.byString(k).map(t -> t.create(level)).orElse(null);
                if (e == null) return false;
                boolean h = e instanceof ItemFrame || e instanceof ArmorStand || e instanceof net.minecraft.world.entity.vehicle.ContainerEntity
                        || e instanceof net.minecraft.world.entity.item.ItemEntity;
                e.discard();
                return h;
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static void structuresAudit(MinecraftServer server) throws Exception {
        ServerLevel level = server.overworld();
        Map<ResourceLocation, net.minecraft.server.packs.resources.Resource> files = server.getResourceManager().listResources("structures", rl -> rl.getPath().endsWith(".nbt"));
        int templates = 0, withItems = 0, lootContainers = 0, unreadable = 0, removedHits = 0, mobHits = 0;
        Map<String, Integer> removedByItem = new TreeMap<>(), keptByItem = new TreeMap<>(), mobByItem = new TreeMap<>(), removedWhere = new TreeMap<>();
        StringBuilder perTemplate = new StringBuilder();
        for (Map.Entry<ResourceLocation, net.minecraft.server.packs.resources.Resource> f : files.entrySet()) {
            templates++;
            CompoundTag tag;
            try (InputStream in = f.getValue().open()) {
                tag = NbtIo.readCompressed(in);
            } catch (Throwable t) {
                unreadable++;
                continue;
            }
            List<String> hits = new ArrayList<>();
            int[] found = {0};
            ListTag blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
            for (int i = 0; i < blocks.size(); i++) {
                CompoundTag b = blocks.getCompound(i);
                if (!b.contains("nbt", Tag.TAG_COMPOUND)) continue;
                CompoundTag nbt = b.getCompound("nbt");
                if (nbt.contains("LootTable", Tag.TAG_STRING)) {
                    lootContainers++;
                    continue;
                }
                String where = "block " + nbt.getString("id");
                for (String k : nbt.getAllKeys()) {
                    boolean real = StructureItems.REAL_KEYS.contains(k);
                    CompoundTag one = new CompoundTag();
                    one.put(k, nbt.get(k).copy());
                    // 진짜 물건 칸은 지우고, 그 밖 (소환기의 몹 설정 · 장치의 거름망 · 주파수) 은 그대로
                    scan(one, where, real ? hits : null, found, real ? removedByItem : mobByItem, keptByItem, removedWhere);
                }
            }
            ListTag ents = tag.getList("entities", Tag.TAG_COMPOUND);
            for (int i = 0; i < ents.size(); i++) {
                CompoundTag e = ents.getCompound(i).getCompound("nbt");
                if (e.contains("LootTable", Tag.TAG_STRING)) {
                    lootContainers++;
                    continue;
                }
                String id = e.getString("id");
                boolean handled = handledEntity(level, id);
                scan(e, "entity " + id, handled ? hits : null, found, handled ? removedByItem : mobByItem, keptByItem, removedWhere);
            }
            if (found[0] > 0) withItems++;
            if (!hits.isEmpty()) {
                removedHits += hits.size();
                String id = f.getKey().getNamespace() + ":" + f.getKey().getPath().substring("structures/".length(), f.getKey().getPath().length() - 4);
                perTemplate.append("- ").append(id).append(": ").append(String.join(", ", hits)).append('\n');
            }
        }
        for (int n : mobByItem.values()) mobHits += n;
        StringBuilder out = new StringBuilder();
        out.append("# 건축물 설계도 안에 처음부터 놓인 물건 (RT Shop 4.9.7 점검)\n");
        out.append("# 설계도 ").append(templates).append("개 (읽지 못함 ").append(unreadable).append(") · 물건이 놓인 설계도 ").append(withItems)
                .append(" · 전리품 표가 걸린 보관함 ").append(lootContainers).append("개 (열 때 전리품 규칙이 적용됨)\n");
        out.append("# 4.9.7 부터 새 땅이 만들어질 때 지우는 것 (야생 상자 규칙 — 미리 채운 보관함 · 액자 · 갑옷 거치대 · 수레 상자): ").append(removedHits).append("곳\n");
        out.append("# 그대로 두는 것 — 몹이 든 장비 · 소환기의 몹 설정 · 장치의 거름망: ").append(mobHits).append("곳 (몹을 잡으면 드랍 규칙으로 빠지고, 장치의 것은 꺼낼 수 없는 표시)\n\n");
        out.append("## 지우는 물건 (아이템 → 곳 수)\n");
        removedByItem.forEach((k, n) -> out.append("- ").append(k).append(" × ").append(n).append('\n'));
        out.append("\n## 어디에 놓였나 (블록 · 엔티티 → 곳 수)\n");
        removedWhere.forEach((k, n) -> out.append("- ").append(k).append(" × ").append(n).append('\n'));
        out.append("\n## 그대로 두는 것: 몹 · 소환기 · 장치 (아이템 → 곳 수)\n");
        mobByItem.forEach((k, n) -> out.append("- ").append(k).append(" × ").append(n).append('\n'));
        out.append("\n## 설계도마다 (지우는 것)\n").append(perTemplate);
        out.append("\n## 남는 물건 (아이템 → 곳 수 — 바닐라 · 해가 없는 모드 아이템)\n");
        keptByItem.forEach((k, n) -> out.append("- ").append(k).append(" × ").append(n).append('\n'));
        write("structure_items.txt", out.toString());
        SelfTest.info("4.9.7 structure templates in this pack: " + templates + " · with items placed in them " + withItems + " · loot containers " + lootContainers
                + " · banned items a new land cleans " + removedHits + " · left to mobs / spawners / device filters " + mobHits + " " + removedByItem.size() + " kinds");
        check("4.9.7 the structure templates can be read for the audit", templates == 0 || unreadable < templates, templates + " / unreadable " + unreadable);
    }

    /** 저장 글 안의 물건을 찾는다 (id + Count). 막을 것은 hits 에 (hits 가 null 이면 「그대로 두는 것」 으로 센다). */
    private static void scan(CompoundTag tag, String where, List<String> hits, int[] found, Map<String, Integer> bannedByItem, Map<String, Integer> keptByItem,
                             Map<String, Integer> removedWhere) {
        for (String k : tag.getAllKeys()) {
            Tag t = tag.get(k);
            if (t instanceof CompoundTag c) {
                if (StructureItems.isItem(c)) item(c, where, hits, found, bannedByItem, keptByItem, removedWhere);
                else scan(c, where, hits, found, bannedByItem, keptByItem, removedWhere);
            } else if (t instanceof ListTag l && l.getElementType() == Tag.TAG_COMPOUND) {
                for (int i = 0; i < l.size(); i++) {
                    CompoundTag c = l.getCompound(i);
                    if (StructureItems.isItem(c)) item(c, where, hits, found, bannedByItem, keptByItem, removedWhere);
                    else scan(c, where, hits, found, bannedByItem, keptByItem, removedWhere);
                }
            }
        }
    }

    private static void item(CompoundTag c, String where, List<String> hits, int[] found, Map<String, Integer> bannedByItem, Map<String, Integer> keptByItem,
                             Map<String, Integer> removedWhere) {
        ItemStack s = ItemStack.of(c);
        if (s.isEmpty()) return;
        found[0]++;
        String id = String.valueOf(ForgeRegistries.ITEMS.getKey(s.getItem())) + (s.isEnchanted() ? " (인챈트)" : "");
        if (ItemPolicy.structureBanned(s)) {
            bannedByItem.merge(id, 1, Integer::sum);
            if (hits != null) {
                hits.add(id + " @" + where);
                removedWhere.merge(where, 1, Integer::sum);
            }
        } else {
            keptByItem.merge(id, 1, Integer::sum);
        }
    }

    private static void write(String name, String text) throws java.io.IOException {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("rtshop").resolve("export");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name), text, StandardCharsets.UTF_8);
    }
}
