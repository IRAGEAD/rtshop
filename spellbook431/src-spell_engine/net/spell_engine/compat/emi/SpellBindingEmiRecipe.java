/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  dev.emi.emi.api.recipe.EmiRecipe
 *  dev.emi.emi.api.recipe.EmiRecipeCategory
 *  dev.emi.emi.api.render.EmiTexture
 *  dev.emi.emi.api.stack.EmiIngredient
 *  dev.emi.emi.api.stack.EmiStack
 *  dev.emi.emi.api.widget.WidgetHolder
 *  net.minecraft.resources.ResourceLocation
 *  net.minecraftforge.api.distmarker.Dist
 *  net.minecraftforge.api.distmarker.OnlyIn
 */
package net.spell_engine.compat.emi;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.spell_engine.compat.emi.SpellEngineEmiPlugin;

@OnlyIn(value=Dist.CLIENT)
public class SpellBindingEmiRecipe
implements EmiRecipe {
    private final ResourceLocation id;
    private final EmiStack book;
    private final EmiIngredient consumable;
    private final EmiStack result;

    public SpellBindingEmiRecipe(ResourceLocation id, EmiStack book, EmiIngredient consumable, EmiStack result) {
        this.id = id;
        this.book = book;
        this.consumable = consumable;
        this.result = result;
    }

    public EmiRecipeCategory getCategory() {
        return SpellEngineEmiPlugin.CATEGORY;
    }

    public ResourceLocation getId() {
        return this.id;
    }

    public List<EmiIngredient> getInputs() {
        return List.of(this.book, this.consumable);
    }

    public List<EmiStack> getOutputs() {
        return List.of(this.result);
    }

    public boolean supportsRecipeTree() {
        return false;
    }

    public int getDisplayWidth() {
        return 125;
    }

    public int getDisplayHeight() {
        return 18;
    }

    public void addWidgets(WidgetHolder widgets) {
        widgets.addTexture(EmiTexture.PLUS, 27, 3);
        widgets.addTexture(EmiTexture.EMPTY_ARROW, 75, 1);
        widgets.addSlot((EmiIngredient)this.book, 0, 0);
        widgets.addSlot(this.consumable, 49, 0);
        widgets.addSlot((EmiIngredient)this.result, 107, 0).recipeContext((EmiRecipe)this);
    }
}

