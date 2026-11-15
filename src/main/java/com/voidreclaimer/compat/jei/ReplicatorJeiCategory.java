package com.voidreclaimer.compat.jei;

import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.codex.BuiltinCodex;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import com.voidreclaimer.replicator.Milestones;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.ReplicatorRecipe;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * JEI category listing Replicator recipes with their dust cost per kind (each kind's own icon, and in its tooltip where that dust is found), build
 * time and unlocking milestone. Its icon is the AI core glyph, the Replicator's own mark, as it is built in and has no item (the owner's
 * answer of 2026-11-07; it was the four dust kinds in a square).
 */
final class ReplicatorJeiCategory implements IRecipeCategory<RecipeHolder<ReplicatorRecipe>> {
    static final RecipeType<RecipeHolder<ReplicatorRecipe>> TYPE = RecipeType.createFromDeferredVanilla(ModRecipeTypes.REPLICATOR).get();
    private static final int WIDTH = 160;
    /** Three text lines plus one row for the extra parts of a kit, and a line more for a recipe with a second price. */
    private static final int HEIGHT = 80;
    private static final int KIT_ROW_Y = 48;
    /** What a second price (dust alone, "or") pushes the lines under the first price down by. */
    private static final int SECOND_PRICE = 14;
    /** The second price starts after its "or". */
    private static final int OR_WIDTH = 14;
    private static final int KIT_COLUMNS = 8;

    private final IDrawable icon = new AiCoreIcon();

    ReplicatorJeiCategory(IGuiHelper guiHelper) {}

    @Override
    public RecipeType<RecipeHolder<ReplicatorRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("replicator.void_reclaimer.title");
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
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ReplicatorRecipe> holder, IFocusGroup focuses) {
        // The first result sits top right; a kit's other parts go in rows below the text.
        List<ItemStack> results = holder.value().results();
        int down = down(holder.value());
        builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 20, 4).addItemStack(results.get(0));
        for (int i = 1; i < results.size(); i++) {
            int index = i - 1;
            builder.addSlot(RecipeIngredientRole.OUTPUT, 1 + (index % KIT_COLUMNS) * 18, KIT_ROW_Y + down + (index / KIT_COLUMNS) * 18)
                    .addItemStack(results.get(i));
        }
        // What the job takes goes in the same rows, after a kit's parts.
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = holder.value().inputs();
        for (int i = 0; i < inputs.size(); i++) {
            int index = results.size() - 1 + i;
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + (index % KIT_COLUMNS) * 18, KIT_ROW_Y + down + (index / KIT_COLUMNS) * 18)
                    .addItemStacks(List.of(inputs.get(i).getItems()));
        }
    }

    @Override
    public void draw(RecipeHolder<ReplicatorRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        ReplicatorRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;
        var access = Minecraft.getInstance().level.registryAccess();
        int down = down(recipe);
        DustCostRow.draw(graphics, access, font, recipe.cost());
        if (recipe.dustOnly().isPresent()) {
            // The second price, under the first: "or" the dust alone, for a body that holds none of the items.
            graphics.drawString(font, Component.translatable("jei.void_reclaimer.or"), 0, DustCostRow.Y + SECOND_PRICE, 0xFF606060, false);
            DustCostRow.draw(graphics, access, font, recipe.dustOnly().get(), OR_WIDTH, DustCostRow.Y + SECOND_PRICE);
        }
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.time", Mth.ceil(recipe.ticks() / 20f)), 0, 20 + down, 0xFF404040, false);
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.unlock", Milestones.title(access, recipe.milestone())), 0, 34 + down, 0xFF606060, false);
    }

    /** Over a dust cost, what it is and where it's found ({@link DustCostRow#tooltip}). */
    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<ReplicatorRecipe> holder, IRecipeSlotsView slots, double mouseX, double mouseY) {
        DustCostRow.tooltip(tooltip, holder.value().cost(), mouseX, mouseY);
        holder.value().dustOnly().ifPresent(plain -> DustCostRow.tooltip(tooltip, plain, mouseX - OR_WIDTH, mouseY, DustCostRow.Y + SECOND_PRICE));
    }

    /** How far down a recipe's lines go: a second price takes a line of its own. */
    private static int down(ReplicatorRecipe recipe) {
        return recipe.dustOnly().isPresent() ? SECOND_PRICE : 0;
    }

    /** The category's icon: the AI core glyph ({@link BuiltinCodex#AI_CORE}), as on the Replicator's Codex page. */
    private static final class AiCoreIcon implements IDrawable {
        @Override
        public int getWidth() {
            return 16;
        }

        @Override
        public int getHeight() {
            return 16;
        }

        @Override
        public void draw(GuiGraphics graphics, int x, int y) {
            // The glyph's corners are transparent.
            RenderSystem.enableBlend();
            graphics.blitSprite(BuiltinCodex.AI_CORE, x, y, 16, 16);
            RenderSystem.disableBlend();
        }
    }

}
