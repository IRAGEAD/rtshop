/*
 * Decompiled with CFR 0.152.
 */
package net.spell_engine.rpg_series.config;

import java.util.LinkedHashMap;
import net.spell_engine.rpg_series.config.ArmorSetConfig;
import net.spell_engine.rpg_series.config.EffectConfig;
import net.spell_engine.rpg_series.config.ShieldConfig;
import net.spell_engine.rpg_series.config.WeaponConfig;

public class ConfigFile {

    public static class Effects {
        public LinkedHashMap<String, EffectConfig> effects = new LinkedHashMap();
    }

    public static class Shields {
        public LinkedHashMap<String, ShieldConfig> shields = new LinkedHashMap();
    }

    public static class Equipment {
        public LinkedHashMap<String, WeaponConfig> weapons = new LinkedHashMap();
        public LinkedHashMap<String, ArmorSetConfig> armor_sets = new LinkedHashMap();
    }
}

