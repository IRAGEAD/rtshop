/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.world.item.ArmorItem
 *  net.minecraft.world.item.Item
 *  net.spell_engine.rpg_series.item.Armor$Entry
 *  net.spell_engine.rpg_series.item.Armor$Set
 *  net.spell_engine.rpg_series.item.Weapon$Entry
 */
package net.wizards.item;

import java.util.HashMap;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.spell_engine.rpg_series.item.Armor;
import net.spell_engine.rpg_series.item.Weapon;
import net.wizards.item.WizardArmors;
import net.wizards.item.WizardWeapons;

public class WizardItems {
    public static final HashMap<String, Item> entries = new HashMap();

    static {
        for (Weapon.Entry weaponEntry : WizardWeapons.entries) {
            entries.put(weaponEntry.id().toString(), weaponEntry.item());
        }
        for (Armor.Entry entry : WizardArmors.entries) {
            Armor.Set set = entry.armorSet();
            for (Object piece : set.pieces()) {
                ArmorItem armorItem = (ArmorItem)piece;
                entries.put(set.idOf(armorItem).toString(), (Item)armorItem);
            }
        }
    }
}

