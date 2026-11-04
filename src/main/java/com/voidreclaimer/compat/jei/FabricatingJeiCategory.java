package com.voidreclaimer.compat.jei;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.Milestones;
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
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * JEI category for the Fabricator's own recipes ({@code void_reclaimer:fabricating}): what each takes, its dust, its energy and time, and
 * the milestone that opens it, if any. Laid out as the Replicator's category is.
 */
final class FabricatingJeiCategory implements IRecipeCategory<RecipeHolder<FabricatingRecipe>> {
    static final RecipeType<RecipeHolder<FabricatingRecipe>> TYPE = RecipeType.createFromDeferredVanilla(ModRecipeTypes.FABRICATING).get();
    private static final int WIDTH = 160;
    private static final int HEIGHT = 66;
    private static final int ROW_Y = 48;
    private static final int COLUMNS = 8;
    private static final int TEXT = 0xFF404040;
    private static final int DIM = 0xFF606060;

    private final IDrawable icon;

    FabricatingJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ModItems.FABRICATOR.get());
    }

    @Override
    public RecipeType<RecipeHolder<FabricatingRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.void_reclaimer.fabricator");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<FabricatingRecipe> holder, IFocusGroup focuses) {
        // The first result sits top right; more results, then the inputs, go in rows below the text.
        List<ItemStack> results = holder.value().results();
        builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 20, 4).addItemStack(results.get(0));
        for (int i = 1; i < results.size(); i++) {
            int index = i - 1;
            builder.addSlot(RecipeIngredientRole.OUTPUT, 1 + (index % COLUMNS) * 18, ROW_Y + (index / COLUMNS) * 18).addItemStack(results.get(i));
        }
        List<SizedIngredient> inputs = holder.value().inputs();
        for (int i = 0; i < inputs.size(); i++) {
            int index = results.size() - 1 + i;
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + (index % COLUMNS) * 18, ROW_Y + (index / COLUMNS) * 18).addItemStacks(List.of(inputs.get(i).getItems()));
        }
    }

    @Override
    public void draw(RecipeHolder<FabricatingRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        FabricatingRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;
        var access = Minecraft.getInstance().level.registryAccess();
        int x = 0;
        for (ResourceLocation kind : DustKinds.ordered(access, recipe.cost().amounts().keySet())) {
            float amount = recipe.cost().get(kind);
            if (amount > 0f) {
                graphics.fill(x, 5, x + 6, 11, 0xFF000000 | DustKinds.color(access, kind));
                graphics.drawString(font, Integer.toString(Mth.ceil(amount)), x + 8, 4, TEXT, false);
                x += 30;
            }
        }
        String energy = recipe.energy() == Math.rint(recipe.energy()) ? Long.toString(Math.round(recipe.energy())) : String.format(java.util.Locale.ROOT, "%.1f", recipe.energy());
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.fabricating.job", energy, Mth.ceil(recipe.ticks() / 20f)), 0, 20, TEXT, false);
        recipe.milestone().ifPresent(milestone -> graphics.drawString(font,
                Component.translatable("jei.void_reclaimer.unlock", Milestones.title(access, milestone)), 0, 34, DIM, false));
    }
}
