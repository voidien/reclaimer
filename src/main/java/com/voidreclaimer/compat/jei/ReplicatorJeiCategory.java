package com.voidreclaimer.compat.jei;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.DustIcons;
import com.voidreclaimer.dust.DustKinds;
import net.minecraft.ChatFormatting;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import com.voidreclaimer.replicator.Milestones;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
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
 * time and unlocking milestone. Its icon is the four dust kinds, as the Replicator is built in and has no item (UI 4.6a).
 */
final class ReplicatorJeiCategory implements IRecipeCategory<RecipeHolder<ReplicatorRecipe>> {
    static final RecipeType<RecipeHolder<ReplicatorRecipe>> TYPE = RecipeType.createFromDeferredVanilla(ModRecipeTypes.REPLICATOR).get();
    private static final int WIDTH = 160;
    /** Three text lines plus one row for the extra parts of a kit. */
    private static final int HEIGHT = 66;
    private static final int KIT_ROW_Y = 48;
    private static final int KIT_COLUMNS = 8;

    /** One dust cost: its icon, a gap, its number; then the gap to the next. */
    private static final int COST_Y = 4;
    private static final int COST_STEP = 30;

    private final IDrawable icon = new DustKindsIcon();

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
        builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 20, 4).addItemStack(results.get(0));
        for (int i = 1; i < results.size(); i++) {
            int index = i - 1;
            builder.addSlot(RecipeIngredientRole.OUTPUT, 1 + (index % KIT_COLUMNS) * 18, KIT_ROW_Y + (index / KIT_COLUMNS) * 18)
                    .addItemStack(results.get(i));
        }
        // What the job takes goes in the same rows, after a kit's parts.
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs = holder.value().inputs();
        for (int i = 0; i < inputs.size(); i++) {
            int index = results.size() - 1 + i;
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + (index % KIT_COLUMNS) * 18, KIT_ROW_Y + (index / KIT_COLUMNS) * 18)
                    .addItemStacks(List.of(inputs.get(i).getItems()));
        }
    }

    @Override
    public void draw(RecipeHolder<ReplicatorRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        ReplicatorRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;
        int x = 0;
        var access = Minecraft.getInstance().level.registryAccess();
        for (ResourceLocation kind : costs(recipe)) {
            DustIcons.draw(graphics, access, kind, x, COST_Y - 1, 1f);
            graphics.drawString(font, Integer.toString(Mth.ceil(recipe.cost().get(kind))), x + DustIcons.SIZE + 1, COST_Y, 0xFF404040, false);
            x += COST_STEP;
        }
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.time", Mth.ceil(recipe.ticks() / 20f)), 0, 20, 0xFF404040, false);
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.unlock", Milestones.title(Minecraft.getInstance().level.registryAccess(), recipe.milestone())), 0, 34, 0xFF606060, false);
    }

    /**
     * Over a dust cost: the kind's name and how much the job needs, then where that dust is found (the owner's answers of 2026-11-07). JEI
     * is for reading up, so it leaves out what you hold, which the Replicator shows where you make the thing.
     */
    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<ReplicatorRecipe> holder, IRecipeSlotsView slots, double mouseX, double mouseY) {
        var player = Minecraft.getInstance().player;
        if (player == null || mouseY < COST_Y - 2 || mouseY >= COST_Y + DustIcons.SIZE + 1 || mouseX < 0) {
            return;
        }
        List<ResourceLocation> kinds = costs(holder.value());
        int index = (int) (mouseX / COST_STEP);
        if (index >= kinds.size()) {
            return;
        }
        ResourceLocation kind = kinds.get(index);
        int needed = Mth.ceil(holder.value().cost().get(kind));
        // Only over the icon and its number, as in the Replicator, not the gap before the next cost.
        if (mouseX - index * COST_STEP < DustIcons.SIZE + 1 + Minecraft.getInstance().font.width(Integer.toString(needed))) {
            Component name = DustKinds.name(player.registryAccess(), kind);
            tooltip.add(Component.translatable("jei.void_reclaimer.cost_tooltip", name, needed));
            int oneIn = DustKinds.oneCloudIn(DustKinds.all(player.registryAccess()), kind);
            tooltip.add((oneIn == 0 ? Component.translatable("jei.void_reclaimer.cost_found.none")
                    : oneIn == 1 ? Component.translatable("jei.void_reclaimer.cost_found.most", name)
                    : Component.translatable("jei.void_reclaimer.cost_found", name, oneIn)).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The kinds the recipe costs, in dust kind order, each drawn {@link #COST_STEP} apart. */
    private static List<ResourceLocation> costs(ReplicatorRecipe recipe) {
        var access = Minecraft.getInstance().level.registryAccess();
        return DustKinds.ordered(access, recipe.cost().amounts().keySet()).stream().filter(kind -> recipe.cost().get(kind) > 0f).toList();
    }

    /** The category's icon: the four dust kinds' icons in a square, the Replicator's whole diet. */
    private static final class DustKindsIcon implements IDrawable {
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
            var level = Minecraft.getInstance().level;
            if (level == null) {
                return;
            }
            List<ResourceLocation> kinds = DustKinds.all(level.registryAccess()).stream().map(DustKinds.Entry::id).toList();
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            // Two icons of nine to a side make eighteen; the square is sixteen.
            graphics.pose().scale(16f / (2 * DustIcons.SIZE), 16f / (2 * DustIcons.SIZE), 1f);
            for (int i = 0; i < Math.min(4, kinds.size()); i++) {
                DustIcons.draw(graphics, level.registryAccess(), kinds.get(i), (i % 2) * DustIcons.SIZE, (i / 2) * DustIcons.SIZE, 1f);
            }
            graphics.pose().popPose();
        }
    }

}
