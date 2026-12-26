package com.voidreclaimer.compat.jei;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.DustIcons;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.recycler.RecyclerPages;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** JEI category for the Recycler: an item, the dust one of it gives ({@link RecyclerPages}), and the energy and time that takes. */
final class RecyclingJeiCategory implements IRecipeCategory<RecyclerPages.Entry> {
    static final RecipeType<RecyclerPages.Entry> TYPE = RecipeType.create(VoidReclaimer.MOD_ID, "recycling", RecyclerPages.Entry.class);
    private static final int WIDTH = 160;
    private static final int HEIGHT = 54;
    private static final int TEXT_Y = 44;
    private static final int TEXT = 0xFF404040;

    private final IDrawable icon;
    private final IDrawable arrow;

    RecyclingJeiCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ModItems.RECYCLER.get());
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public RecipeType<RecyclerPages.Entry> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.void_reclaimer.recycling");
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

    /** An id of its own for each item, for JEI's bookmarks. */
    @Override
    public ResourceLocation getRegistryName(RecyclerPages.Entry entry) {
        ResourceLocation item = BuiltInRegistries.ITEM.getKey(entry.item().getItem());
        return VoidReclaimer.id("recycling/" + item.getNamespace() + "/" + item.getPath());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecyclerPages.Entry entry, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 4, 4).addItemStack(entry.item());
    }

    private static List<ResourceLocation> kinds(RegistryAccess access, RecyclerPages.Entry entry) {
        return DustCostRow.kinds(access, entry.dust());
    }

    @Override
    public void draw(RecyclerPages.Entry entry, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        arrow.draw(graphics, 28, 4);
        Font font = Minecraft.getInstance().font;
        RegistryAccess access = Minecraft.getInstance().level.registryAccess();
        List<ResourceLocation> kinds = kinds(access, entry);
        int own = DustGrid.own(kinds.size());
        for (int place = 0; place < own; place++) {
            int x = DustGrid.x(place);
            DustIcons.draw(graphics, access, kinds.get(place), x, DustGrid.y(place) - 1, 1f);
            graphics.drawString(font, DustGrid.amount(entry.dust().get(kinds.get(place))), x + DustIcons.SIZE + 1, DustGrid.y(place), TEXT, false);
        }
        if (own < kinds.size()) {
            graphics.drawString(font, "+" + (kinds.size() - own), DustGrid.x(own), DustGrid.y(own), TEXT, false);
        }
        graphics.drawString(font, Component.translatable("jei.void_reclaimer.recycling.job", Long.toString(RecyclerPages.energy()),
                DustGrid.amount(RecyclerPages.seconds())), 0, TEXT_Y, TEXT, false);
    }

    /** Over a dust, its name and how much comes out; over the last place of an item that gives more kinds than fit, all the others. */
    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecyclerPages.Entry entry, IRecipeSlotsView slots, double mouseX, double mouseY) {
        RegistryAccess access = Minecraft.getInstance().level.registryAccess();
        List<ResourceLocation> kinds = kinds(access, entry);
        int place = DustGrid.placeAt(mouseX, mouseY, kinds.size());
        if (place < 0) {
            return;
        }
        for (ResourceLocation kind : place < DustGrid.own(kinds.size()) ? List.of(kinds.get(place)) : kinds.subList(place, kinds.size())) {
            tooltip.add(Component.translatable("jei.void_reclaimer.recycling.dust", DustKinds.name(access, kind), DustGrid.amount(entry.dust().get(kind))));
        }
        tooltip.add(Component.translatable("jei.void_reclaimer.recycling.worn").withStyle(ChatFormatting.GRAY));
    }
}
