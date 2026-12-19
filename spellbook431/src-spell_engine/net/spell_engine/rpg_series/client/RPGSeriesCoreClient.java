/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.rpg_series.client;

import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.rpg_series.datagen.WeaponSkills;

public class RPGSeriesCoreClient {
    public static void init() {
        for (WeaponSkills.Entry entry : WeaponSkills.entries) {
            if (entry.mutator() == null) continue;
            SpellTooltip.addDescriptionMutator(entry.id(), entry.mutator());
        }
    }
}

