package com.rtshop.shop;

import com.rtshop.farm.SeedRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 상점 한 개의 전체 데이터(서버가 로드하고, 열 때 클라이언트로 전송). 가격 단위는 Gold(G). */
public final class ShopData {

    public static final String FISH_INFO_TAG = "starcatcher:caught_fish_info";

    public static final class Category {
        public final String id;
        public final String name;
        public final ItemStack icon;

        public Category(String id, String name, ItemStack icon) {
            this.id = id;
            this.name = name;
            this.icon = icon;
        }
    }

    /** 가격의 근거가 된 조리법의 재료 한 가지 (화면에 "이 재료 기준으로 값을 매겼다"를 보여 주는 용도). */
    public static final class Part {
        public final Item item;
        public final float count;

        public Part(Item item, float count) {
            this.item = item;
            this.count = count;
        }
    }

    public static final class Entry {
        public final ItemStack stack;  // 개수 1 기준 견본
        public final int price;        // 1개당 구매 가격(G)
        public final double sellUnit;  // 1개당 기본 매입가(G). 품질 배율 적용 전
        public final String category;
        /** true 면 판매 시 NBT(별 등급, 무게 등)를 무시하고 같은 아이템이면 받는다. 손상·인챈트된 것은 제외. */
        public final boolean looseSell;
        public final boolean buyable;
        public final boolean sellable;
        /** 물고기 품목(무게 정보가 없으면 낮은 배율 적용). */
        public final boolean fish;
        /** 만들 수 있는 품목이면: 매입가를 계산한 조리법의 재료(가장 싼 것 기준)와 1회 생산량. 없으면 빈 목록. */
        public final List<Part> recipe;
        public final float recipeOut;
        /**
         * 0 보다 크면: 자유 조리법(Kaleidoscope Cookery 의 flex 냄비 조리법)으로 만든 요리의 1개당 매입가 (C-6).
         * 자유 조리법은 재료를 한 벌(종류마다 1개)만 넣어도 같은 음식이 나오고, 그렇게 만든 음식에는 품질 꼬리표가 붙는다.
         * 정식 조리법 기준의 매입가(sellUnit)로 사 주면 차액이 그대로 남으므로, 꼬리표가 붙은 요리는 재료 한 벌 값 기준으로 산다.
         * 최상급(Superb)만은 냄비를 거의 채워야 나오므로 정식 조리법과 같은 값(sellUnit)이다.
         */
        public double flexUnit;
        /**
         * 3.94.13 (CK-7 ① 「요리사만 본전」, 서버에만 — 화면으로 보내지 않음): 식당의 조합대 음식 — 매입가(sellUnit)가 재료를 모두 상인에게서 산 값이다.
         * 직업 · 칭호 보너스를 붙이지 않고, 단골 할인을 받는 사람은 그만큼 덜 받는다 (할인받아 산 재료 값과 같게 — ShopServer.sellUnitWith).
         */
        public boolean cookEven;

        public Entry withFlex(double unit) {
            this.flexUnit = unit;
            return this;
        }

        public Entry withCookEven(boolean v) {
            this.cookEven = v;
            return this;
        }

        public Entry(ItemStack stack, int price, double sellUnit, String category, boolean looseSell,
                     boolean buyable, boolean sellable, boolean fish) {
            this(stack, price, sellUnit, category, looseSell, buyable, sellable, fish, List.of(), 1.0F);
        }

        public Entry(ItemStack stack, int price, double sellUnit, String category, boolean looseSell,
                     boolean buyable, boolean sellable, boolean fish, List<Part> recipe, float recipeOut) {
            this.stack = stack;
            this.price = price;
            this.sellUnit = sellUnit;
            this.category = category;
            this.looseSell = looseSell;
            this.buyable = buyable;
            this.sellable = sellable;
            this.fish = fish;
            this.recipe = recipe;
            this.recipeOut = recipeOut;
        }

        public boolean matchesExact(ItemStack s) {
            return !s.isEmpty() && ItemStack.isSameItemSameTags(s, stack);
        }

        public boolean matchesLoose(ItemStack s) {
            return looseSell && !s.isEmpty() && s.is(stack.getItem()) && !s.isDamaged() && !s.isEnchanted()
                    && !SeedRules.isLicensed(s);
        }
    }

    public final String id;
    public final int version;
    public final String title;
    public final String npcName;
    public final String profession;
    public final List<Category> categories;
    public final List<Entry> entries;
    // 품질 배율 (서버 설정을 클라이언트에 그대로 전달해 같은 가격을 보여 준다)
    public final double[] starMult;
    /** 낚은 물고기(무게 정보가 있는 것)의 기본 배율과 무게에 따른 변동 폭. */
    public final double fishBase;
    public final double fishBonus;
    public final double fishGolden;
    public final double fishNoInfo;
    /** 구매 탭에 살 것이 하나도 없을 때 보여 줄 안내 (lang 키, 빈 값 = 기본 문구). */
    public String emptyNote = "";
    /** 비어 있지 않으면 이 플레이어는 여기에 팔 수 없다: 판매 탭에 이 안내(lang 키)만 보인다. */
    public String sellLockNote = "";
    /** 판매 탭의 아이템 설명에 덧붙일 한 줄 ("lang 키|인수"). */
    public String sellNote = "";
    /**
     * 3.85 (사용자 11-29 M-46 "마법사를 제외한 모든 직업들은 구매하지 못하도록"): 구분 ID → 그 구분을 살 수 있는 직업 (상점 파일 categories 의 "job").
     * 서버만 쓴다 (클라이언트에는 아래 buyLock* 로 보는 사람에 맞춰 보낸다).
     */
    public final Map<String, String> catJobs = new LinkedHashMap<>();
    /** 3.85: 이 사람이 살 수 없는 구분 (직업이 맞지 않는다)과 그 까닭 ("lang 키|인수"). 보는 사람마다 다르다 (ShopServer.openShop). */
    public final List<String> buyLockCats = new ArrayList<>();
    public String buyLockNote = "";
    /**
     * 3.89 (사용자 11-29 16:04, N-23 · N-24): 이 사람이 아직 살 수 없는 품목 (품목 번호 → 까닭 "lang 키|인수|인수") — 장비 상인에게 납품해야 열린다.
     * 보는 사람마다 다르다 (ShopServer.openShop · ShopUnlocks.sendLocks).
     */
    public final Map<Integer, String> entryLocks = new LinkedHashMap<>();

    public ShopData(String id, int version, String title, String npcName, String profession,
                    List<Category> categories, List<Entry> entries,
                    double[] starMult, double fishBase, double fishBonus, double fishGolden, double fishNoInfo) {
        this.id = id;
        this.version = version;
        this.title = title;
        this.npcName = npcName;
        this.profession = profession;
        this.categories = categories;
        this.entries = entries;
        this.starMult = starMult;
        this.fishBase = fishBase;
        this.fishBonus = fishBonus;
        this.fishGolden = fishGolden;
        this.fishNoInfo = fishNoInfo;
    }

    /** 3.85: 보는 사람에 맞춰 고칠 사본 (구분 · 품목은 그대로 함께 쓴다). */
    public ShopData copyView() {
        ShopData v = new ShopData(id, version, title, npcName, profession, categories, entries, starMult, fishBase, fishBonus, fishGolden, fishNoInfo);
        v.emptyNote = emptyNote;
        v.sellLockNote = sellLockNote;
        v.sellNote = sellNote;
        v.catJobs.putAll(catJobs);
        v.buyLockCats.addAll(buyLockCats);
        v.buyLockNote = buyLockNote;
        v.entryLocks.putAll(entryLocks);
        return v;
    }

    /** 3.89: 이 품목이 이 사람에게 잠긴 까닭 (납품해야 열림), 없으면 null. */
    public String entryLock(int index) {
        return entryLocks.get(index);
    }

    /** 3.85: 이 구분은 이 사람에게 잠겨 있는가 (클라이언트: 서버가 보낸 buyLockCats). */
    public boolean buyLocked(String category) {
        return category != null && buyLockCats.contains(category);
    }

    /** 이 아이템을 팔 수 있는 품목의 번호. 없으면 -1. NBT 가 정확히 같은 품목이 우선. */
    public int findSellEntry(ItemStack s) {
        if (s.isEmpty() || com.rtshop.gacha.Gacha.marked(s)) {
            return -1; // 뽑기로 얻은 물건은 상점에 팔 수 없다 (Gold → 뽑기 → 판매 로 돈이 불어나지 않게)
        }
        if (com.rtshop.quest.LoanGear.is(s)) {
            return -1; // 3.97.0: 대여 장비는 팔 수 없다
        }
        int loose = -1;
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (!e.sellable || !s.is(e.stack.getItem())) {
                continue;
            }
            if (e.matchesExact(s)) {
                return i;
            }
            if (loose < 0 && e.matchesLoose(s)) {
                loose = i;
            }
        }
        return loose;
    }

    /** 품질 배율(기준 매입가에 곱하는 값): 작물 별 등급, 물고기 무게. 품질 정보가 없으면 1.0. */
    public double qualityMultiplier(Entry e, ItemStack s) {
        int star = SeedRules.star(s);
        if (star > 0) {
            return starMult[Math.min(2, star - 1)];
        }
        double q = fishQuality(s, fishBase, fishBonus, fishGolden);
        if (q >= 0) return e.fish ? q * fishDayFactor(s) : q;
        return e.fish ? fishNoInfo : 1.0;
    }

    /**
     * 4.10.10 (사용자 12-19 19:00 「starcatcher의 오늘의 물고기 시스템을 상점가에도 적용해줘.」 · 고른 「2배」): 「오늘의 물고기」 를 팔 때 매입가에 곱하는 수.
     * 서버는 pricing.json 의 fishOfTheDayMultiplier 를 읽을 때, 클라이언트는 서버가 보낸 물고기 값 표의 첫 줄에서 받는다.
     */
    public static volatile double fishDay = 1.0;

    /** 이 물고기에 곱할 오늘의 물고기 배율: 직접 낚은 것 (무게 정보가 있는 것) 이고 오늘의 물고기일 때만 fishDay, 아니면 1. */
    public static double fishDayFactor(ItemStack s) {
        double m = fishDay;
        if (m <= 1.0 || s == null || s.isEmpty()) return 1.0;
        CompoundTag tag = s.getTag();
        if (tag == null || !tag.contains(FISH_INFO_TAG, 10)) return 1.0;   // 상점에서 산 것 · 몹이 떨어뜨린 것에는 곱하지 않는다 (사서 되팔기)
        return com.rtshop.compat.FishDay.is(s) ? m : 1.0;
    }

    /**
     * 직접 낚은 물고기 (Starcatcher 의 무게 정보가 있는 것) 의 품질 배율: 황금이면 golden, 아니면 base × (1 ± bonus) — 백분위 0 이 가장 무겁다. 정보가 없으면 -1.
     * 4.10.10: 아이템 설명의 「상점 매입가」 줄 (client/FishPriceTips) 도 같은 셈을 쓴다.
     */
    public static double fishQuality(ItemStack s, double base, double bonus, double golden) {
        CompoundTag tag = s == null ? null : s.getTag();
        if (tag == null || !tag.contains(FISH_INFO_TAG, 10)) return -1;
        CompoundTag info = tag.getCompound(FISH_INFO_TAG);
        if ("golden".equals(info.getString("rarity"))) {
            return golden;
        }
        double p = Math.max(0, Math.min(100, info.getFloat("percentile")));
        return base * (1.0 + bonus * (50.0 - p) / 50.0); // 백분위 0 = 가장 무거움
    }

    /** Kaleidoscope Cookery 가 자유 조리법으로 만든 요리에 붙이는 품질 꼬리표 (정수: 0 최상급 · 1 우수 · 2 보통 · 3 미흡). */
    public static final String CUISINE_QUALITY_TAG = "kaleidoscope_cookery:quality";

    /** 요리의 품질 꼬리표. 없으면 -1 (정식 조리법으로 만든 것). */
    public static int cuisineQuality(ItemStack s) {
        CompoundTag t = s.getTag();
        return t != null && t.contains(CUISINE_QUALITY_TAG, 99) ? t.getInt(CUISINE_QUALITY_TAG) : -1;
    }

    /** 이 아이템 1개의 매입가. */
    public double sellUnitFor(Entry e, ItemStack s) {
        if (e.flexUnit > 0 && e.flexUnit < e.sellUnit && cuisineQuality(s) > 0) {
            return e.flexUnit;   // 자유 조리법으로 만든 요리 (최상급 = 0 은 제값)
        }
        return e.sellUnit * qualityMultiplier(e, s);
    }

    /** 판매 목록에서 같은 줄로 묶는 기준(1/100 G 단위 매입가). */
    public long variantKey(Entry e, ItemStack s) {
        return Math.round(sellUnitFor(e, s) * 100.0);
    }

    public static long revenue(double unit, long amount) {
        return (long) Math.floor(unit * amount + 1.0e-6);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(id);
        buf.writeVarInt(version);
        buf.writeUtf(title);
        for (int i = 0; i < 3; i++) {
            buf.writeDouble(starMult[i]);
        }
        buf.writeDouble(fishBase);
        buf.writeDouble(fishBonus);
        buf.writeDouble(fishGolden);
        buf.writeDouble(fishNoInfo);
        buf.writeVarInt(categories.size());
        for (Category c : categories) {
            buf.writeUtf(c.id);
            buf.writeUtf(c.name);
            buf.writeItem(c.icon);
        }
        buf.writeVarInt(entries.size());
        for (Entry e : entries) {
            buf.writeItem(e.stack);
            buf.writeVarInt(e.price);
            buf.writeDouble(e.sellUnit);
            buf.writeUtf(e.category);
            int flags = (e.looseSell ? 1 : 0) | (e.buyable ? 2 : 0) | (e.sellable ? 4 : 0) | (e.fish ? 8 : 0) | (e.flexUnit > 0 ? 16 : 0);
            buf.writeByte(flags);
            if (e.flexUnit > 0) {
                buf.writeDouble(e.flexUnit);
            }
            int parts = Math.min(e.recipe.size(), 12);
            buf.writeVarInt(parts);
            if (parts > 0) {
                buf.writeFloat(e.recipeOut);
                for (int i = 0; i < parts; i++) {
                    Part part = e.recipe.get(i);
                    buf.writeVarInt(Item.getId(part.item));
                    buf.writeFloat(part.count);
                }
            }
        }
        buf.writeUtf(emptyNote);
        buf.writeUtf(sellLockNote);
        buf.writeUtf(sellNote);
        buf.writeUtf(buyLockNote);
        buf.writeVarInt(buyLockCats.size());
        for (String c : buyLockCats) buf.writeUtf(c);
        buf.writeVarInt(entryLocks.size());
        for (Map.Entry<Integer, String> en : entryLocks.entrySet()) {
            buf.writeVarInt(en.getKey());
            buf.writeUtf(en.getValue());
        }
    }

    public static ShopData read(FriendlyByteBuf buf) {
        String id = buf.readUtf();
        int version = buf.readVarInt();
        String title = buf.readUtf();
        double[] star = new double[3];
        for (int i = 0; i < 3; i++) {
            star[i] = buf.readDouble();
        }
        double fishBase = buf.readDouble();
        double fishBonus = buf.readDouble();
        double fishGolden = buf.readDouble();
        double fishNoInfo = buf.readDouble();
        int cn = buf.readVarInt();
        List<Category> cats = new ArrayList<>(cn);
        for (int i = 0; i < cn; i++) {
            String cid = buf.readUtf();
            String name = buf.readUtf();
            ItemStack icon = buf.readItem();
            cats.add(new Category(cid, name, icon));
        }
        int en = buf.readVarInt();
        List<Entry> ents = new ArrayList<>(en);
        for (int i = 0; i < en; i++) {
            ItemStack st = buf.readItem();
            int price = buf.readVarInt();
            double sellUnit = buf.readDouble();
            String cat = buf.readUtf();
            int flags = buf.readByte();
            double flexUnit = (flags & 16) != 0 ? buf.readDouble() : 0;
            int parts = buf.readVarInt();
            List<Part> recipe = List.of();
            float recipeOut = 1.0F;
            if (parts > 0) {
                recipeOut = buf.readFloat();
                recipe = new ArrayList<>(parts);
                for (int k = 0; k < parts; k++) {
                    Item item = Item.byId(buf.readVarInt());
                    float count = buf.readFloat();
                    if (item != Items.AIR) {
                        recipe.add(new Part(item, count));
                    }
                }
            }
            ents.add(new Entry(st, price, sellUnit, cat, (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0, (flags & 8) != 0,
                    recipe, recipeOut).withFlex(flexUnit));
        }
        ShopData d = new ShopData(id, version, title, "", "", cats, ents, star, fishBase, fishBonus, fishGolden, fishNoInfo);
        d.emptyNote = buf.readUtf();
        d.sellLockNote = buf.readUtf();
        d.sellNote = buf.readUtf();
        d.buyLockNote = buf.readUtf();
        int ln = buf.readVarInt();
        for (int i = 0; i < ln; i++) d.buyLockCats.add(buf.readUtf());
        int el = buf.readVarInt();
        for (int i = 0; i < el; i++) {
            int idx = buf.readVarInt();
            d.entryLocks.put(idx, buf.readUtf());
        }
        return d;
    }
}
