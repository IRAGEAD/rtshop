/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.platform.InputConstants
 *  com.mojang.blaze3d.platform.InputConstants$Type
 *  net.minecraft.client.KeyMapping
 */
package net.spell_engine.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.spell_engine.SpellEngineMod;
import net.spell_engine.client.SpellEngineClient;
import net.spell_engine.client.input.GuiKeyBinding;
import net.spell_engine.client.input.WrappedKeybinding;

public class Keybindings {
    public static final ArrayList<KeyMapping> mutableAll = new ArrayList();
    public static KeyMapping tooltip_details = Keybindings.add(new GuiKeyBinding("keybindings.spell_engine.tooltip_details", InputConstants.Type.KEYSYM, InputConstants.f_84822_.m_84873_(), SpellEngineMod.modName()));
    public static KeyMapping bypass_spell_hotbar = Keybindings.add(new KeyMapping("keybindings.spell_engine.bypass_spell_hotbar", InputConstants.Type.KEYSYM, 342, SpellEngineMod.modName()));
    public static KeyMapping spell_hotbar_1 = Keybindings.hotbarKey(1);
    public static KeyMapping spell_hotbar_2 = Keybindings.hotbarKey(2);
    public static KeyMapping spell_hotbar_3 = Keybindings.hotbarKey(3);
    public static KeyMapping spell_hotbar_4 = Keybindings.hotbarKey(4);
    public static KeyMapping spell_hotbar_5 = Keybindings.hotbarKey(5);
    public static KeyMapping spell_hotbar_6 = Keybindings.hotbarKey(6);
    public static KeyMapping spell_hotbar_7 = Keybindings.hotbarKey(7);
    public static KeyMapping spell_hotbar_8 = Keybindings.hotbarKey(8);
    public static KeyMapping spell_hotbar_9 = Keybindings.hotbarKey(9);

    public static final List<KeyMapping> all() {
        return mutableAll;
    }

    private static KeyMapping add(KeyMapping keyBinding) {
        mutableAll.add(keyBinding);
        return keyBinding;
    }

    private static KeyMapping hotbarKey(int number) {
        KeyMapping key = new KeyMapping("keybindings.spell_engine.spell_hotbar_" + number, InputConstants.Type.KEYSYM, InputConstants.f_84822_.m_84873_(), SpellEngineMod.modName());
        Keybindings.add(key);
        return key;
    }

    public static class Wrapped {
        public static List<WrappedKeybinding> all() {
            return List.of(new WrappedKeybinding(spell_hotbar_1, SpellEngineClient.config.spell_hotbar_1_defer), new WrappedKeybinding(spell_hotbar_2, SpellEngineClient.config.spell_hotbar_2_defer), new WrappedKeybinding(spell_hotbar_3, SpellEngineClient.config.spell_hotbar_3_defer), new WrappedKeybinding(spell_hotbar_4, SpellEngineClient.config.spell_hotbar_4_defer), new WrappedKeybinding(spell_hotbar_5, SpellEngineClient.config.spell_hotbar_5_defer), new WrappedKeybinding(spell_hotbar_6, SpellEngineClient.config.spell_hotbar_6_defer), new WrappedKeybinding(spell_hotbar_7, SpellEngineClient.config.spell_hotbar_7_defer), new WrappedKeybinding(spell_hotbar_8, SpellEngineClient.config.spell_hotbar_8_defer), new WrappedKeybinding(spell_hotbar_9, SpellEngineClient.config.spell_hotbar_9_defer));
        }
    }
}

