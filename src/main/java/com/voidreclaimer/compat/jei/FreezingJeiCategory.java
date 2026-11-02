package com.voidreclaimer.compat.jei;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.machine.FreezingRecipe;
import com.voidreclaimer.registry.ModRecipeTypes;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** JEI category listing fan freezing: what goes in, and what comes out, the leftovers too. */
final class FreezingJeiCategory implements IRecipeCategory<RecipeHolder<FreezingRecipe>> {
    static final RecipeType<RecipeHolder<FreezingRecipe>> TYPE = RecipeType.createFromDeferredVanilla(ModRecipeTypes.FREEZING).get();
    private static final int WIDTH = 160;
    private static final int HEIGHT = 40;
    private static final int SLOT_SIZE = 18;
    private static final int RESULTS_X = 70;
    private static final int ROW_Y = 4;
    private static final int TEXT_Y = 28;

    private final IDrawable icon;
    private final IDrawable arrow;

    FreezingJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(AllBlocks.ENCASED_FAN.get());
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public RecipeType<RecipeHolder<FreezingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.void_reclaimer.freezing");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<FreezingRecipe> holder, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 4, ROW_Y).addIngredients(holder.value().ingredient());
        List<ItemStack> results = holder.value().results();
        for (int i = 0; i < results.size(); i++) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, RESULTS_X + i * SLOT_SIZE, ROW_Y).addItemStack(results.get(i));
        }
    }

    @Override
    public void draw(RecipeHolder<FreezingRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, 30, ROW_Y);
        graphics.drawString(Minecraft.getInstance().font, Component.translatable("jei.void_reclaimer.freezing.how"), 0, TEXT_Y, 0xFF404040, false);
    }
}
