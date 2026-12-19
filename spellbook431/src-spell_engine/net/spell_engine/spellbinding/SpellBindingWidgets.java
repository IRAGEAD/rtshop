/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  net.minecraft.client.gui.Font
 *  net.minecraft.client.gui.GuiGraphics
 *  net.minecraft.network.chat.Component
 *  net.minecraft.network.chat.FormattedText
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.util.FormattedCharSequence
 *  net.minecraft.world.item.ItemStack
 */
package net.spell_engine.spellbinding;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.spellbinding.SpellBinding;

public class SpellBindingWidgets {
    private static final ResourceLocation Pl = new ResourceLocation("spell_engine", "textures/gui/spell_binding.png");
    private static final int BUTTON_TEXTURE_U = 0;
    private static final int BUTTON_TEXTURE_V = 184;
    private static final int BUTTON_WIDTH = 108;
    private static final int BUTTON_HEIGHT = 24;
    static final int SPELL_ICON_SIZE = 16;
    static final int SPELL_ICON_INDENT = (int)Math.ceil(4.0);
    private static final int ORB_INDENT = 1;
    private static final int ORB_ICON_SIZE = 13;
    private static final int ORB_TEXTURE_U = 242;
    private static final int ORB_TEXTURE_V = 242;
    private static final int BOTTOM_TEXT_OFFSET = 10;
    private static final int COLOR_GOOD = 3604224;
    private static final int COLOR_BAD = 0xFC5C5C;
    private static final int COLOR_GOOD_BUT_DISABLED = 4753678;
    static final int TIER_ROW_HEIGHT = 24;
    static final int TIER_ROW_ICON_Y_OFFSET = 4;
    static final int TIER_ROW_WIDTH = 108;
    static final int SELECTION_INDICATOR_SIZE = 24;
    static final int SELECTION_INDICATOR_U = 224;
    static final int SELECTION_INDICATOR_V = 0;

    public static void drawSpellIcon(GuiGraphics context, SpellIconViewModel icon, int mouseX, int mouseY) {
        float alpha;
        boolean mouseOver = icon.mouseOver(mouseX, mouseY);
        boolean alreadyApplied = icon.binding.state == SpellBinding.State.ApplyState.ALREADY_APPLIED;
        float f = alpha = icon.isEnabled || alreadyApplied ? 1.0f : 0.5f;
        if (mouseOver && icon.isEnabled) {
            context.m_280509_(icon.x - 1, icon.y - 1, icon.x + icon.size + 1, icon.y + icon.size + 1, 0x40FFFFFF);
        }
        context.m_280246_(1.0f, 1.0f, 1.0f, alpha);
        RenderSystem.enableBlend();
        if (icon.spell != null && icon.spell.icon != null) {
            context.m_280163_(icon.spell.icon, icon.x, icon.y, 0.0f, 0.0f, icon.size, icon.size, icon.size, icon.size);
        }
        RenderSystem.setShaderColor((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
        RenderSystem.disableBlend();
    }

    public static void drawSpellIconIndicator(GuiGraphics context, SpellIconViewModel icon) {
        boolean alreadyApplied;
        boolean bl = alreadyApplied = icon.binding.state == SpellBinding.State.ApplyState.ALREADY_APPLIED;
        if (alreadyApplied) {
            RenderSystem.enableBlend();
            int indicatorOffset = 4;
            context.m_280218_(Pl, icon.x - indicatorOffset, icon.y - indicatorOffset, 224, 0, 24, 24);
            RenderSystem.disableBlend();
        }
    }

    public static void drawSpellBook(GuiGraphics context, Font textRenderer, SpellBookViewModel book, int mouseX, int mouseY) {
        if (!book.shown) {
            return;
        }
        boolean mouseOver = book.mouseOver(mouseX, mouseY);
        boolean isUnlocked = book.isEnabled;
        int vOffset = book.isEnabled ? (mouseOver ? 48 : 0) : 24;
        context.m_280218_(Pl, book.x, book.y, 0, 184 + vOffset, 108, 24);
        int iconX = book.x + SPELL_ICON_INDENT;
        int iconY = book.y + 4;
        context.m_280246_(1.0f, 1.0f, 1.0f, isUnlocked ? 1.0f : 0.5f);
        RenderSystem.enableBlend();
        context.m_280480_(book.itemStack, iconX, iconY);
        RenderSystem.setShaderColor((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
        RenderSystem.disableBlend();
        Component bookName = book.itemStack.m_41786_();
        int textX = iconX + 16 + 4;
        int textWidth = 88;
        if (textWidth < textRenderer.m_92852_((FormattedText)bookName)) {
            int textY = book.y + 3;
            SpellBindingWidgets.drawTextWrapped(context, textRenderer, (FormattedText)bookName, textX, textY, textWidth, isUnlocked ? 0xFFFFFF : 0x808080);
        } else {
            int n = book.y;
            Objects.requireNonNull(textRenderer);
            int textY = n + (24 - 9) / 2;
            context.m_280430_(textRenderer, bookName, textX, textY, isUnlocked ? 0xFFFFFF : 0x808080);
        }
    }

    public static void drawTextWrapped(GuiGraphics context, Font textRenderer, FormattedText text, int x, int y, int width, int color) {
        for (FormattedCharSequence orderedText : textRenderer.m_92923_(text, width)) {
            context.m_280649_(textRenderer, orderedText, x, y, color, true);
            Objects.requireNonNull(textRenderer);
            y += 9;
        }
    }

    public record SpellIconViewModel(int originalIndex, int x, int y, int size, boolean isEnabled, boolean isDetailsPublic, SpellViewModel spell, SpellBinding.State binding) {
        public boolean mouseOver(int mouseX, int mouseY) {
            return mouseX >= this.x && mouseX < this.x + this.size && mouseY >= this.y && mouseY < this.y + this.size;
        }
    }

    record SpellViewModel(ResourceLocation id, ResourceLocation icon, Component name) {
    }

    public record SpellBookViewModel(int originalIndex, boolean shown, int x, int y, int width, int height, boolean isEnabled, ItemStack itemStack, SpellBinding.State binding) {
        public boolean mouseOver(int mouseX, int mouseY) {
            if (!this.shown) {
                return false;
            }
            return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
        }

        public boolean isMouseOverIcon(int mouseX, int mouseY) {
            int iconX = this.x + SPELL_ICON_INDENT;
            int iconY = this.y + 4;
            return mouseX >= iconX && mouseX < iconX + 16 && mouseY >= iconY && mouseY < iconY + 16;
        }
    }

    record TierRowViewModel(int tier, boolean shown, int x, int y, int width, int height, List<SpellIconViewModel> spellIcons) {
        public boolean mouseOver(int mouseX, int mouseY) {
            if (!this.shown) {
                return false;
            }
            return mouseX > this.x && mouseX < this.x + this.width && mouseY > this.y && mouseY < this.y + this.height;
        }
    }
}

