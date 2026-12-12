/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.platform.InputConstants$Type
 *  net.minecraft.client.KeyMapping
 */
package net.spell_engine.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

public class GuiKeyBinding
extends KeyMapping {
    public GuiKeyBinding(String translationKey, InputConstants.Type type, int code, String category) {
        super(translationKey, type, code, category);
    }
}

