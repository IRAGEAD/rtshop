/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.systems.RenderSystem
 *  net.minecraft.client.gui.GuiGraphics
 *  net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.minecraft.client.player.LocalPlayer
 *  net.minecraft.core.Holder$Reference
 *  net.minecraft.network.chat.Component
 *  net.minecraft.network.chat.FormattedText
 *  net.minecraft.network.chat.MutableComponent
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.inventory.AbstractContainerMenu
 *  net.minecraft.world.inventory.ClickType
 *  net.minecraft.world.inventory.Slot
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.Level
 */
package net.spell_engine.spellbinding.spellchoice;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.spellbinding.spellchoice.SpellChoiceScreenHandler;

public class SpellChoiceScreen
extends AbstractContainerScreen<SpellChoiceScreenHandler> {
    private static final int SPELL_ICON_SIZE = 16;
    private static final int ICON_SPACING = 16;
    private List<SpellIconViewModel> spellIcons = new ArrayList<SpellIconViewModel>();

    public SpellChoiceScreen(SpellChoiceScreenHandler handler, Inventory inventory, Component title) {
        super((AbstractContainerMenu)handler, inventory, (Component)Component.m_237119_());
    }

    protected void m_7856_() {
        super.m_7856_();
        this.f_97728_ = (this.f_97726_ - this.f_96547_.m_92852_((FormattedText)this.f_96539_)) / 2;
        this.f_97729_ = 20;
    }

    private List<SpellIconViewModel> createSpellIcons() {
        ArrayList<SpellIconViewModel> icons = new ArrayList<SpellIconViewModel>();
        ClientLevel world = this.f_96541_.f_91073_;
        if (world == null) {
            return icons;
        }
        ArrayList<SpellData> spells = new ArrayList<SpellData>();
        for (int i = 0; i < 32; ++i) {
            Optional spellEntry;
            int rawId = ((SpellChoiceScreenHandler)this.f_97732_).spellId[i];
            if (rawId < 0 || (spellEntry = SpellRegistry.from((Level)world).m_203300_(rawId)).isEmpty()) continue;
            Holder.Reference spell = (Holder.Reference)spellEntry.get();
            ResourceLocation spellId = ((ResourceKey)spell.m_203543_().get()).m_135782_();
            MutableComponent spellName = Component.m_237115_((String)SpellTooltip.spellTranslationKey(spellId));
            ResourceLocation spellIcon = SpellRender.iconTexture(spellId);
            spells.add(new SpellData(i, new SpellViewModel(spellId, spellIcon, (Component)spellName)));
        }
        if (spells.isEmpty()) {
            return icons;
        }
        int iconCount = spells.size();
        int totalIconWidth = iconCount * 16;
        int totalGapWidth = (iconCount - 1) * 16;
        int totalWidth = totalIconWidth + totalGapWidth;
        int startX = (this.f_96543_ - totalWidth) / 2;
        int y = this.f_96544_ / 2 + 16;
        int x = startX;
        for (SpellData spellData : spells) {
            icons.add(new SpellIconViewModel(spellData.index, x, y, 16, spellData.spell));
            x += 32;
        }
        return icons;
    }

    protected void m_6597_(Slot slot, int slotId, int button, ClickType actionType) {
    }

    protected void m_181908_() {
        super.m_181908_();
        this.spellIcons = this.createSpellIcons();
    }

    private void drawSpellIcon(GuiGraphics context, SpellIconViewModel icon, int mouseX, int mouseY) {
        boolean mouseOver = icon.mouseOver(mouseX, mouseY);
        if (mouseOver) {
            context.m_280509_(icon.x - 1, icon.y - 1, icon.x + icon.size + 1, icon.y + icon.size + 1, 0x40FFFFFF);
        }
        context.m_280246_(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.enableBlend();
        if (icon.spell != null && icon.spell.icon != null) {
            context.m_280163_(icon.spell.icon, icon.x, icon.y, 0.0f, 0.0f, icon.size, icon.size, icon.size, icon.size);
        }
        RenderSystem.setShaderColor((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
        RenderSystem.disableBlend();
    }

    public void m_88315_(GuiGraphics context, int mouseX, int mouseY, float delta) {
        this.m_280273_(context);
        super.m_88315_(context, mouseX, mouseY, delta);
        context.m_280653_(this.f_96547_, (Component)Component.m_237110_((String)"gui.spell_engine.choose_for_item", (Object[])new Object[]{((SpellChoiceScreenHandler)this.f_97732_).getChoiceItemStack().m_41786_()}), this.f_96543_ / 2, this.f_96544_ / 2, 0xFFFFFF);
        LocalPlayer player = this.f_96541_.f_91074_;
        ItemStack itemStack = ((SpellChoiceScreenHandler)this.f_97732_).getChoiceItemStack();
        for (SpellIconViewModel icon : this.spellIcons) {
            if (!icon.mouseOver(mouseX, mouseY) || icon.spell == null) continue;
            ArrayList<Component> tooltip = new ArrayList<Component>();
            tooltip.addAll(SpellTooltip.spellEntry(icon.spell.id, (Player)player, itemStack, true, 0));
            context.m_280666_(this.f_96547_, tooltip, mouseX, mouseY);
            break;
        }
    }

    public boolean m_6375_(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (SpellIconViewModel icon : this.spellIcons) {
                if (!icon.mouseOver((int)mouseX, (int)mouseY)) continue;
                if (this.f_96541_.f_91072_ != null) {
                    this.f_96541_.f_91072_.m_105208_(((SpellChoiceScreenHandler)this.f_97732_).f_38840_, icon.index);
                }
                this.m_7379_();
                return true;
            }
        }
        return super.m_6375_(mouseX, mouseY, button);
    }

    protected void m_7286_(GuiGraphics context, float delta, int mouseX, int mouseY) {
        for (SpellIconViewModel icon : this.spellIcons) {
            this.drawSpellIcon(context, icon, mouseX, mouseY);
        }
    }

    protected void m_280003_(GuiGraphics context, int mouseX, int mouseY) {
        context.m_280614_(this.f_96547_, this.f_96539_, this.f_97728_, this.f_97729_, 0x404040, false);
    }

    public boolean m_7043_() {
        return false;
    }

    private record SpellData(int index, SpellViewModel spell) {
    }

    private record SpellViewModel(ResourceLocation id, ResourceLocation icon, Component name) {
    }

    private record SpellIconViewModel(int index, int x, int y, int size, SpellViewModel spell) {
        public boolean mouseOver(int mouseX, int mouseY) {
            return mouseX >= this.x && mouseX < this.x + this.size && mouseY >= this.y && mouseY < this.y + this.size;
        }
    }
}

