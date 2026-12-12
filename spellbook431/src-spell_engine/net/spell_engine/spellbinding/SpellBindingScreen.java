/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.common.collect.ImmutableList
 *  com.google.common.collect.Lists
 *  com.mojang.blaze3d.platform.Lighting
 *  net.minecraft.ChatFormatting
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.gui.GuiGraphics
 *  net.minecraft.client.gui.components.Button
 *  net.minecraft.client.gui.components.events.GuiEventListener
 *  net.minecraft.client.gui.screens.PopupScreen
 *  net.minecraft.client.gui.screens.PopupScreen$ButtonOption
 *  net.minecraft.client.gui.screens.Screen
 *  net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
 *  net.minecraft.client.gui.screens.inventory.CyclingSlotBackground
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.minecraft.client.player.LocalPlayer
 *  net.minecraft.core.Holder$Reference
 *  net.minecraft.locale.Language
 *  net.minecraft.network.chat.Component
 *  net.minecraft.network.chat.MutableComponent
 *  net.minecraft.network.chat.Style
 *  net.minecraft.resources.ResourceKey
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraft.tags.TagKey
 *  net.minecraft.world.entity.player.Inventory
 *  net.minecraft.world.entity.player.Player
 *  net.minecraft.world.inventory.AbstractContainerMenu
 *  net.minecraft.world.item.ItemStack
 *  net.minecraft.world.level.ItemLike
 *  net.minecraft.world.level.Level
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.spellbinding;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.Lists;
import com.mojang.blaze3d.platform.Lighting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PopupScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CyclingSlotBackground;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.client.gui.CustomButton;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.item.SpellEngineItems;
import net.spell_engine.item.UniversalSpellBookItem;
import net.spell_engine.spellbinding.SpellBinding;
import net.spell_engine.spellbinding.SpellBindingScreenHandler;
import net.spell_engine.spellbinding.SpellBindingWidgets;
import org.jetbrains.annotations.Nullable;

public class SpellBindingScreen
extends AbstractContainerScreen<SpellBindingScreenHandler> {
    private static final ResourceLocation Pl = new ResourceLocation("spell_engine", "textures/gui/spell_binding.png");
    private static final ResourceLocation PLACEHOLDER_SPELL_BOOK = new ResourceLocation("spell_engine", "item/placeholder/spell_book");
    private static final ResourceLocation PLACEHOLDER_LAPIS = new ResourceLocation("spell_engine", "item/placeholder/lapis");
    private static final ResourceLocation PLACEHOLDER_SCROLL = new ResourceLocation("spell_engine", "item/placeholder/scroll");
    private final CyclingSlotBackground mainSlotIcon = new CyclingSlotBackground(0);
    private final CyclingSlotBackground consumableSlotIcon = new CyclingSlotBackground(1);
    private static final int BACKGROUND_STANDARD_HEIGHT = 166;
    private static final int BACKGROUND_EXTRA_HEIGHT = 18;
    private static final int BACKGROUND_HEIGHT = 184;
    private ItemStack stack;
    private int pageOffset = 0;
    private Button upButton;
    private Button downButton;
    private static final SubTexture PLACEHOLDER_BOOK = new SubTexture(240, 0, 16, 16);
    private static final int PAGE_SIZE = 3;
    private List<SpellBindingWidgets.TierRowViewModel> tierRowViewModels = List.of();
    private List<SpellBindingWidgets.SpellBookViewModel> bookViewModels = List.of();
    private static final int BUTTONS_ORIGIN_X = 60;
    private static final int BUTTONS_ORIGIN_Y = -1;
    private static final ResourceLocation RUNES_FONT_ID = new ResourceLocation("minecraft", "alt");
    private static final Style RUNE_STYLE = Style.f_131099_.m_131150_(RUNES_FONT_ID);

    public SpellBindingScreen(SpellBindingScreenHandler handler, Inventory inventory, Component title) {
        super((AbstractContainerMenu)handler, inventory, title);
        this.stack = ItemStack.f_41583_;
    }

    protected void m_7856_() {
        super.m_7856_();
        this.f_97727_ = 184;
        this.f_97735_ = (this.f_96543_ - this.f_97726_) / 2;
        this.f_97736_ = (this.f_96544_ - this.f_97727_) / 2;
        this.f_97729_ = -10;
        int originX = (this.f_96543_ - this.f_97726_) / 2;
        int originY = (this.f_96544_ - this.f_97727_) / 2;
        int x = originX + 156;
        int y = originY - 10;
        int width = 16;
        int height = 10;
        this.upButton = new CustomButton(x, y, CustomButton.Type.SMALL_UP, button -> this.pageUp());
        this.upButton.f_93624_ = false;
        this.downButton = new CustomButton(x, y + 72 + height + 1, CustomButton.Type.SMALL_DOWN, button -> this.pageDown());
        this.downButton.f_93624_ = false;
        this.m_142416_((GuiEventListener)this.upButton);
        this.m_142416_((GuiEventListener)this.downButton);
        this.f_96541_.f_91072_.m_105208_(((SpellBindingScreenHandler)this.f_97732_).f_38840_, 14999);
    }

    public void m_181908_() {
        super.m_181908_();
        this.mainSlotIcon.m_266287_(List.of(PLACEHOLDER_SPELL_BOOK));
        this.consumableSlotIcon.m_266287_(List.of(PLACEHOLDER_LAPIS, PLACEHOLDER_SCROLL));
    }

    public boolean m_6375_(double mouseX, double mouseY, int button) {
        try {
            SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
            if (mode == SpellBinding.Mode.BOOK) {
                for (SpellBindingWidgets.SpellBookViewModel book : this.bookViewModels) {
                    if (!book.mouseOver((int)mouseX, (int)mouseY)) continue;
                    this.f_96541_.f_91072_.m_105208_(((SpellBindingScreenHandler)this.f_97732_).f_38840_, book.originalIndex());
                    return true;
                }
            } else {
                for (SpellBindingWidgets.TierRowViewModel tierRow : this.tierRowViewModels) {
                    if (!tierRow.shown() || !tierRow.mouseOver((int)mouseX, (int)mouseY)) continue;
                    for (SpellBindingWidgets.SpellIconViewModel icon : tierRow.spellIcons()) {
                        if (!icon.mouseOver((int)mouseX, (int)mouseY)) continue;
                        if (((SpellBindingScreenHandler)this.f_97732_).allowUnbinding() && icon.binding().state == SpellBinding.State.ApplyState.ALREADY_APPLIED) {
                            this.unbindDialog(icon);
                            return true;
                        }
                        this.f_96541_.f_91072_.m_105208_(((SpellBindingScreenHandler)this.f_97732_).f_38840_, icon.originalIndex());
                        return true;
                    }
                }
            }
        }
        catch (Exception e) {
            System.err.println(e.getMessage());
            e.printStackTrace();
        }
        return super.m_6375_(mouseX, mouseY, button);
    }

    private void unbindDialog(SpellBindingWidgets.SpellIconViewModel icon) {
        MutableComponent title = Component.m_237110_((String)"gui.spell_engine.spell_binding.unbind_dialog.title", (Object[])new Object[]{icon.spell().name().getString()});
        this.f_96541_.m_91152_((Screen)new UnbindDialog((Component)title, (ImmutableList<PopupScreen.ButtonOption>)ImmutableList.of((Object)new PopupScreen.ButtonOption((Component)Component.m_237115_((String)"gui.spell_engine.spell_binding.unbind_dialog.confirm").m_130940_(ChatFormatting.RED), button -> {
            this.f_96541_.f_91072_.m_105208_(((SpellBindingScreenHandler)this.f_97732_).f_38840_, icon.originalIndex());
            this.f_96541_.m_91152_((Screen)this);
        }), (Object)new PopupScreen.ButtonOption((Component)Component.m_237115_((String)"gui.spell_engine.spell_binding.unbind_dialog.cancel"), button -> this.f_96541_.m_91152_((Screen)this)))));
    }

    public boolean m_6050_(double mouseX, double mouseY, double verticalAmount) {
        if (!this.isPagingEnabled()) {
            return false;
        }
        int i = 0;
        while ((double)i < Math.abs(verticalAmount)) {
            if (verticalAmount > 0.0) {
                this.pageUp();
            } else {
                this.pageDown();
            }
            ++i;
        }
        return true;
    }

    public void m_88315_(GuiGraphics context, int mouseX, int mouseY, float delta) {
        this.m_280273_(context);
        super.m_88315_(context, mouseX, mouseY, delta);
        this.m_280072_(context, mouseX, mouseY);
        LocalPlayer player = Minecraft.m_91087_().f_91074_;
        int lapisCount = ((SpellBindingScreenHandler)this.f_97732_).getLapisCount();
        ItemStack itemStack = (ItemStack)((SpellBindingScreenHandler)this.f_97732_).m_38927_().get(0);
        SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
        if (mode == SpellBinding.Mode.BOOK) {
            for (SpellBindingWidgets.SpellBookViewModel book : this.bookViewModels) {
                String key;
                if (!book.mouseOver(mouseX, mouseY)) continue;
                ArrayList tooltip = Lists.newArrayList();
                switch (book.binding().state) {
                    case APPLICABLE: {
                        int levelCost;
                        if (book.binding().readyToApply((Player)player, 0)) break;
                        if (book.binding().requirements.requiredLevel() > 0) {
                            boolean hasRequiredLevels = book.binding().requirements.metRequiredLevel((Player)player);
                            tooltip.add(Component.m_237110_((String)"gui.spell_engine.spell_binding.level_req_fail", (Object[])new Object[]{book.binding().requirements.requiredLevel()}).m_130940_(hasRequiredLevels ? ChatFormatting.GRAY : ChatFormatting.RED));
                        }
                        if ((levelCost = book.binding().requirements.levelCost()) <= 0) break;
                        boolean hasEnoughLevels = book.binding().requirements.hasEnoughLevelsToSpend((Player)player);
                        MutableComponent levels = levelCost == 1 ? Component.m_237115_((String)"container.enchant.level.one") : Component.m_237110_((String)"container.enchant.level.many", (Object[])new Object[]{levelCost});
                        tooltip.add(levels.m_130940_(hasEnoughLevels ? ChatFormatting.GRAY : ChatFormatting.RED));
                        break;
                    }
                }
                if (book.isMouseOverIcon(mouseX, mouseY) && (key = UniversalSpellBookItem.descriptionKeyFromStack(book.itemStack())) != null && Language.m_128107_().m_6722_(key)) {
                    if (!tooltip.isEmpty()) {
                        tooltip.add(Component.m_237113_((String)" "));
                    }
                    String rawDescription = Language.m_128107_().m_6834_(key);
                    for (MutableComponent line : rawDescription.split(System.lineSeparator())) {
                        tooltip.add(Component.m_237113_((String)line).m_130940_(ChatFormatting.GRAY));
                    }
                }
                if (!tooltip.isEmpty()) {
                    context.m_280666_(this.f_96547_, (List)tooltip, mouseX, mouseY);
                }
                return;
            }
        } else {
            for (SpellBindingWidgets.TierRowViewModel tierRow : this.tierRowViewModels) {
                if (!tierRow.shown()) continue;
                block13: for (SpellBindingWidgets.SpellIconViewModel icon : tierRow.spellIcons()) {
                    if (!icon.mouseOver(mouseX, mouseY)) continue;
                    if (icon.spell() != null) {
                        ArrayList tooltip = Lists.newArrayList();
                        boolean showSpellDetails = true;
                        switch (icon.binding().state) {
                            case ALREADY_APPLIED: {
                                tooltip.add(Component.m_237115_((String)"gui.spell_engine.spell_binding.already_bound").m_130940_(ChatFormatting.GRAY));
                                break;
                            }
                            case NO_MORE_SLOT: {
                                tooltip.add(Component.m_237115_((String)"gui.spell_engine.spell_binding.no_more_slots").m_130940_(ChatFormatting.GRAY));
                                showSpellDetails = false;
                                break;
                            }
                            case TIER_CONFLICT: {
                                tooltip.add(Component.m_237115_((String)"gui.spell_engine.spell_binding.tier_conflict").m_130940_(ChatFormatting.GRAY));
                                showSpellDetails = false;
                                break;
                            }
                            case APPLICABLE: {
                                int levelCost;
                                int lapisCost;
                                if (icon.binding().readyToApply((Player)player, lapisCount)) {
                                    tooltip.add(Component.m_237115_((String)"gui.spell_engine.spell_binding.available").m_130940_(ChatFormatting.GREEN));
                                }
                                boolean hasRequiredLevels = icon.binding().requirements.metRequiredLevel((Player)player);
                                if (icon.binding().requirements.requiredLevel() > 0) {
                                    tooltip.add(Component.m_237110_((String)"gui.spell_engine.spell_binding.level_req_fail", (Object[])new Object[]{icon.binding().requirements.requiredLevel()}).m_130940_(hasRequiredLevels ? ChatFormatting.GRAY : ChatFormatting.RED));
                                }
                                if ((lapisCost = icon.binding().requirements.lapisCost()) > 0) {
                                    boolean hasEnoughLapis = icon.binding().requirements.hasEnoughLapis(lapisCount);
                                    MutableComponent lapis = lapisCost == 1 ? Component.m_237115_((String)"container.enchant.lapis.one") : Component.m_237110_((String)"container.enchant.lapis.many", (Object[])new Object[]{lapisCost});
                                    tooltip.add(lapis.m_130940_(hasEnoughLapis ? ChatFormatting.GRAY : ChatFormatting.RED));
                                }
                                if ((levelCost = icon.binding().requirements.levelCost()) > 0) {
                                    boolean hasEnoughLevels = icon.binding().requirements.hasEnoughLevelsToSpend((Player)player);
                                    MutableComponent levels = levelCost == 1 ? Component.m_237115_((String)"container.enchant.level.one") : Component.m_237110_((String)"container.enchant.level.many", (Object[])new Object[]{levelCost});
                                    tooltip.add(levels.m_130940_(hasEnoughLevels ? ChatFormatting.GRAY : ChatFormatting.RED));
                                }
                                showSpellDetails = icon.isDetailsPublic();
                                break;
                            }
                            case INVALID: {
                                continue block13;
                            }
                        }
                        if (showSpellDetails) {
                            tooltip.add(Component.m_237113_((String)" "));
                            tooltip.addAll(SpellTooltip.spellEntry(icon.spell().id(), (Player)player, itemStack, true, 0));
                        } else {
                            tooltip.add(icon.spell().name());
                        }
                        context.m_280666_(this.f_96547_, (List)tooltip, mouseX, mouseY);
                    }
                    return;
                }
            }
        }
    }

    protected void m_7286_(GuiGraphics context, float delta, int mouseX, int mouseY) {
        Lighting.m_84930_();
        int originX = (this.f_96543_ - this.f_97726_) / 2;
        int originY = (this.f_96544_ - this.f_97727_) / 2;
        context.m_280218_(Pl, originX, originY - 18, 0, 0, this.f_97726_, this.f_97727_);
        this.mainSlotIcon.m_266270_(this.f_97732_, context, delta, this.f_97735_, this.f_97736_);
        this.consumableSlotIcon.m_266270_(this.f_97732_, context, delta, this.f_97735_, this.f_97736_);
        Lighting.m_84931_();
        this.updatePageControls();
        this.updateButtons(originX, originY);
        this.drawTierRows(context, mouseX, mouseY);
    }

    private boolean isPagingEnabled() {
        SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
        if (mode == SpellBinding.Mode.BOOK) {
            return this.bookViewModels.size() > 3;
        }
        return this.tierRowViewModels.size() > 3;
    }

    private int maximalPageOffset() {
        SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
        if (mode == SpellBinding.Mode.BOOK) {
            return this.bookViewModels.size() - 3;
        }
        return this.tierRowViewModels.size() - 3;
    }

    private boolean hasPageUp() {
        return this.pageOffset > 0;
    }

    private boolean hasPageDown() {
        return this.pageOffset < this.maximalPageOffset();
    }

    private void pageUp() {
        if (this.hasPageUp()) {
            --this.pageOffset;
        }
    }

    private void pageDown() {
        if (this.hasPageDown()) {
            ++this.pageOffset;
        }
    }

    private void restartPaging() {
        this.pageOffset = 0;
    }

    private void updatePageControls() {
        boolean isPaging;
        this.upButton.f_93624_ = isPaging = this.isPagingEnabled();
        this.upButton.f_93623_ = this.hasPageUp();
        this.downButton.f_93624_ = isPaging;
        this.downButton.f_93623_ = this.hasPageDown();
    }

    private void updateButtons(int originX, int originY) {
        int newSize;
        ArrayList<SpellBindingWidgets.TierRowViewModel> tiers = new ArrayList<SpellBindingWidgets.TierRowViewModel>();
        LocalPlayer player = Minecraft.m_91087_().f_91074_;
        ItemStack itemStack = (ItemStack)((SpellBindingScreenHandler)this.f_97732_).m_38927_().get(0);
        int lapisCount = ((SpellBindingScreenHandler)this.f_97732_).getLapisCount();
        SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
        ClientLevel world = Minecraft.m_91087_().f_91073_;
        int oldSize = mode == SpellBinding.Mode.BOOK ? this.bookViewModels.size() : this.tierRowViewModels.size();
        try {
            LinkedHashMap<Integer, List> spellsByTier = new LinkedHashMap<Integer, List>();
            block6: for (int i = 0; i < 32; ++i) {
                int rawId = ((SpellBindingScreenHandler)this.f_97732_).spellId[i];
                if (rawId < 0) continue;
                int levelCost = ((SpellBindingScreenHandler)this.f_97732_).spellLevelCost[i];
                int requirement = ((SpellBindingScreenHandler)this.f_97732_).spellLevelRequirement[i];
                int lapisCost = ((SpellBindingScreenHandler)this.f_97732_).spellLapisCost[i];
                boolean powered = ((SpellBindingScreenHandler)this.f_97732_).spellPoweredByLib[i] == 1;
                switch (mode) {
                    case SPELL: {
                        Optional spellEntry = SpellRegistry.from((Level)world).m_203300_(rawId);
                        if (spellEntry.isEmpty()) continue block6;
                        ResourceLocation id = ((ResourceKey)((Holder.Reference)spellEntry.get()).m_203543_().get()).m_135782_();
                        Spell spell = (Spell)((Holder.Reference)spellEntry.get()).m_203334_();
                        int tier = spell.tier;
                        SpellBinding.State bindingState = SpellBinding.State.of((Level)world, id, itemStack, levelCost, requirement, lapisCost);
                        boolean isDetailsPublic = powered || bindingState.state == SpellBinding.State.ApplyState.ALREADY_APPLIED;
                        boolean isEnabled = powered && bindingState.readyToApply((Player)player, lapisCount);
                        MutableComponent text = Component.m_237115_((String)SpellTooltip.spellTranslationKey(id)).m_130940_(ChatFormatting.GRAY);
                        if (!powered) {
                            text = text.m_130940_(ChatFormatting.OBFUSCATED).m_130948_(RUNE_STYLE);
                        }
                        SpellBindingWidgets.SpellViewModel spellViewModel = new SpellBindingWidgets.SpellViewModel(id, SpellRender.iconTexture(id), (Component)text);
                        spellsByTier.computeIfAbsent(tier, k -> new ArrayList()).add(new SpellData(i, spellViewModel, isEnabled, isDetailsPublic, bindingState));
                        continue block6;
                    }
                    case BOOK: {
                        List<TagKey<Spell>> tags;
                        int tagIndex;
                        if (rawId < 1 || (tagIndex = rawId - 1) >= (tags = SpellBinding.availableSpellBookTags((Level)world)).size()) continue block6;
                        TagKey<Spell> tag = tags.get(tagIndex);
                        ItemStack displayStack = new ItemStack((ItemLike)SpellEngineItems.SPELL_BOOK.m_13971_());
                        UniversalSpellBookItem.applyFromTag(displayStack, tag);
                        SpellBinding.State bindingState = SpellBinding.State.forBook(levelCost, requirement);
                        boolean isEnabled = bindingState.readyToApply((Player)player, lapisCount);
                        SpellBindingWidgets.SpellViewModel spellViewModel = new SpellBindingWidgets.SpellViewModel(null, null, displayStack.m_41786_());
                        spellsByTier.computeIfAbsent(0, k -> new ArrayList()).add(new SpellData(i, spellViewModel, isEnabled, true, bindingState, displayStack));
                    }
                }
            }
            if (mode == SpellBinding.Mode.BOOK) {
                ArrayList<SpellBindingWidgets.SpellBookViewModel> books = new ArrayList<SpellBindingWidgets.SpellBookViewModel>();
                int rowIndex = 0;
                for (Map.Entry entry : spellsByTier.entrySet()) {
                    List bookList = (List)entry.getValue();
                    for (SpellData bookData : bookList) {
                        boolean shown = rowIndex >= this.pageOffset && rowIndex < this.pageOffset + 3;
                        int rowY = originY + -1 + (rowIndex - this.pageOffset) * 24;
                        SpellBindingWidgets.SpellBookViewModel book = new SpellBindingWidgets.SpellBookViewModel(bookData.originalIndex, shown, originX + 60, rowY, 108, 24, bookData.isEnabled, bookData.itemStack, bookData.binding);
                        books.add(book);
                        ++rowIndex;
                    }
                }
                this.bookViewModels = books;
                this.tierRowViewModels = List.of();
            } else {
                int rowIndex = 0;
                for (Map.Entry entry : spellsByTier.entrySet()) {
                    int tier = (Integer)entry.getKey();
                    List spells = (List)entry.getValue();
                    if (spells.isEmpty()) continue;
                    boolean shown = rowIndex >= this.pageOffset && rowIndex < this.pageOffset + 3;
                    int rowY = originY + -1 + (rowIndex - this.pageOffset) * 24;
                    ArrayList<SpellBindingWidgets.SpellIconViewModel> icons = new ArrayList<SpellBindingWidgets.SpellIconViewModel>();
                    int iconCount = spells.size();
                    int totalIconWidth = iconCount * 16;
                    int remainingSpace = 108 - totalIconWidth;
                    int gapCount = iconCount + 1;
                    int spacing = remainingSpace / gapCount;
                    int tierRowX = originX + 60 + 2;
                    int iconX = tierRowX + spacing;
                    for (SpellData spellData : spells) {
                        SpellBindingWidgets.SpellIconViewModel icon = new SpellBindingWidgets.SpellIconViewModel(spellData.originalIndex, iconX, rowY + 4, 16, spellData.isEnabled, spellData.isDetailsPublic, spellData.spell, spellData.binding);
                        icons.add(icon);
                        iconX += spacing + 16;
                    }
                    SpellBindingWidgets.TierRowViewModel tierRow = new SpellBindingWidgets.TierRowViewModel(tier, shown, originX + 60, rowY, 108, 24, icons);
                    tiers.add(tierRow);
                    ++rowIndex;
                }
                this.tierRowViewModels = tiers;
                this.bookViewModels = List.of();
            }
        }
        catch (Exception e) {
            System.err.println("Error when updating Spell Binding Screen UI");
            System.err.println(e.getMessage());
        }
        int n = newSize = mode == SpellBinding.Mode.BOOK ? this.bookViewModels.size() : this.tierRowViewModels.size();
        if (newSize != oldSize) {
            this.restartPaging();
        }
    }

    private void drawTierRows(GuiGraphics context, int mouseX, int mouseY) {
        SpellBinding.Mode mode = ((SpellBindingScreenHandler)this.f_97732_).getMode();
        if (mode == SpellBinding.Mode.BOOK) {
            for (SpellBindingWidgets.SpellBookViewModel book : this.bookViewModels) {
                SpellBindingWidgets.drawSpellBook(context, this.f_96547_, book, mouseX, mouseY);
            }
        } else {
            for (SpellBindingWidgets.TierRowViewModel tierRow : this.tierRowViewModels) {
                if (!tierRow.shown()) continue;
                for (SpellBindingWidgets.SpellIconViewModel icon : tierRow.spellIcons()) {
                    SpellBindingWidgets.drawSpellIcon(context, icon, mouseX, mouseY);
                }
                for (SpellBindingWidgets.SpellIconViewModel icon : tierRow.spellIcons()) {
                    SpellBindingWidgets.drawSpellIconIndicator(context, icon);
                }
            }
        }
    }

    public static class UnbindDialog
    extends PopupScreen {
        protected UnbindDialog(Component title, ImmutableList<PopupScreen.ButtonOption> choiceButtons) {
            super(title, List.of(Component.m_237115_((String)"gui.spell_engine.spell_binding.unbind_dialog.subtitle")), choiceButtons);
        }
    }

    private record SpellData(int originalIndex, SpellBindingWidgets.SpellViewModel spell, boolean isEnabled, boolean isDetailsPublic, SpellBinding.State binding, @Nullable ItemStack itemStack) {
        public SpellData(int originalIndex, SpellBindingWidgets.SpellViewModel spell, boolean isEnabled, boolean isDetailsPublic, SpellBinding.State binding) {
            this(originalIndex, spell, isEnabled, isDetailsPublic, binding, null);
        }
    }

    private record SubTexture(int u, int v, int width, int height) {
    }
}

