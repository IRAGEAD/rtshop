package com.rtshop.test;

import com.rtshop.compat.EfWeapons;
import com.rtshop.job.JobConfig;
import com.rtshop.job.WeaponTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

/**
 * 3.94.18 자체 점검:
 * WC-1 (사용자 12-05 21:58 "너클, 메이스와 같은 무기들의 카테고리가 검으로 표시되는 문제를 해결해줘"):
 * 무기 설명서의 「무기 종류」는 Epic Fight 분류가 직업 무기 분류와 다른 갈래면 직업 무기 분류로, 무기 분류에서 검(SwordItem) 클래스 규칙은 이름 규칙 뒤에.
 */
final class Test39418 {
    private Test39418() {
    }

    static void run(MinecraftServer server, ServerLevel level, FakePlayer a) {
        SelfTest.section("3.94.18 (12-05 21:58 WC-1: knuckles and maces are not shown as swords)");
        Test389.step("weapon kind", Test39418::kind);
        Test389.step("weapon kind in the pack", Test39418::pack);
    }

    private static WeaponTypes.Type t(String id, String cls, String... names) {
        WeaponTypes.Type t = new WeaponTypes.Type();
        t.id = id;
        t.name = id;
        if (cls != null) t.classes.add(cls);
        t.nameHas.addAll(List.of(names));
        return t;
    }

    private static void kind() {
        String k = EfWeapons.kind("sword", "blunt") + " " + EfWeapons.kind("sword", "fist") + " " + EfWeapons.kind("sword", "sword") + " "
                + EfWeapons.kind("greatsword", "sword") + " " + EfWeapons.kind("fist", "fist") + " " + EfWeapons.kind("pickaxe", "tool") + " "
                + EfWeapons.kind("sword", "none") + " " + EfWeapons.kind("wom:greataxe", "axe") + " " + EfWeapons.kind("spear", "spear") + " " + EfWeapons.kind("sword", "vanilla");
        SelfTest.check("3.94.18 WC-1 the weapon manual names the kind by the weapon itself when Epic Fight only lends it a sword's moves "
                        + "(mace → blunt, knuckles → fist), and keeps Epic Fight's finer name when they agree (greatsword, fists, pickaxe)",
                k.equals("job:blunt job:fist ef:sword ef:greatsword ef:fist ef:pickaxe ef:sword job:axe ef:spear ef:sword"), k);
        // 설정에서 검 종류가 맨 위에 있어도 (예전 설정 · 직접 고친 설정) 이름 규칙이 먼저
        List<WeaponTypes.Type> types = new ArrayList<>();
        types.add(t("sword", "sword", "sword"));
        types.add(t("blunt", null, "mace", "hammer"));
        types.add(t("fist", null, "knuckle"));
        String mace = WeaponTypes.classifyPath(Items.IRON_SWORD, "iron_mace", types);
        String knuckle = WeaponTypes.classifyPath(Items.IRON_SWORD, "gold_knuckles", types);
        String sword = WeaponTypes.classifyPath(Items.IRON_SWORD, "iron_sword", types);
        String plain = WeaponTypes.classifyPath(Items.IRON_SWORD, "hellrazor", types);
        SelfTest.check("3.94.18 WC-1 the sword class rule (SwordItem) comes after every name rule: a SwordItem named mace is blunt and one named knuckles is fist "
                        + "even when the sword kind is listed first; an unnamed SwordItem is still a sword",
                mace.equals("blunt") && knuckle.equals("fist") && sword.equals("sword") && plain.equals("sword"), mace + " " + knuckle + " " + sword + " " + plain);
    }

    private static void pack() {
        Item knuckles = ForgeRegistries.ITEMS.getValue(new ResourceLocation("ef_weapon_extended", "iron_knuckles"));
        Item mace = ForgeRegistries.ITEMS.getValue(new ResourceLocation("paladins", "iron_mace"));
        if (knuckles == null || knuckles == Items.AIR || mace == null || mace == Items.AIR) {
            SelfTest.info("3.94.18 WC-1 Epic Fight Weapon Extended · Paladins are not in this pack — the real knuckles and mace are checked in the full pack");
            return;
        }
        JobConfig jc = JobConfig.get();
        ItemStack ks = new ItemStack(knuckles), ms = new ItemStack(mace);
        EfWeapons.Info ki = EfWeapons.info(null, ks), mi = EfWeapons.info(null, ms);
        String kc = ki == null ? "" : ki.category(), mc = mi == null ? "" : mi.category();
        String kk = EfWeapons.kind(kc, jc.baseWeaponType(ks)), mk = EfWeapons.kind(mc, jc.baseWeaponType(ms));
        SelfTest.check("3.94.18 WC-1 in the pack the iron knuckles and the iron mace are not swords — job kind fist / blunt, and the manual shows them so "
                        + "(Epic Fight's own category is reported)",
                "fist".equals(jc.baseWeaponType(ks)) && "blunt".equals(jc.baseWeaponType(ms)) && !kk.equals("ef:sword") && !mk.equals("ef:sword"),
                "knuckles ef=" + kc + " → " + kk + " · mace ef=" + mc + " → " + mk);
    }
}
