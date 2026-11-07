package com.voidreclaimer.compat.jei;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModRecipeTypes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import com.voidreclaimer.client.screen.ReplicatorScreen;
import java.util.Optional;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiProperties;
import mezz.jei.api.gui.handlers.IScreenHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.gui.screens.Screen;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** JEI integration; only loaded when JEI is installed (JEI discovers it by annotation). */
@JeiPlugin
public final class VoidReclaimerJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return VoidReclaimer.id("jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ReplicatorJeiCategory(registration.getJeiHelpers().getGuiHelper()),
                new FreezingJeiCategory(registration.getJeiHelpers().getGuiHelper()),
                new FabricatingJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (Minecraft.getInstance().level != null) {
            registration.addRecipes(ReplicatorJeiCategory.TYPE,
                    Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()));
            registration.addRecipes(FreezingJeiCategory.TYPE,
                    Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.FREEZING.get()));
            registration.addRecipes(FabricatingJeiCategory.TYPE, com.voidreclaimer.fabricator.Fabricator.ownRecipes(Minecraft.getInstance().level));
        }
    }

    /** Our screens open recipes through JEI while its runtime runs: the Codex's Recipes button (UI 4.2c). */
    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        com.voidreclaimer.client.screen.RecipeViewer.set(stack -> runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                .createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, stack)));
    }

    @Override
    public void onRuntimeUnavailable() {
        com.voidreclaimer.client.screen.RecipeViewer.set(null);
    }

    /** Freezing is done with an Encased Fan, so looking up the fan's uses finds it. */
    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(AllBlocks.ENCASED_FAN.get()), FreezingJeiCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.POWDER_SNOW_BUCKET), FreezingJeiCategory.TYPE);
        // There's no crafting table in space: the Fabricator runs crafting recipes.
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.FABRICATOR.get()), mezz.jei.api.constants.RecipeTypes.CRAFTING);
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.FABRICATOR.get()), FabricatingJeiCategory.TYPE);
    }

    /**
     * The Replicator screen is not a container screen, so JEI is told its bounds (to keep its lists beside the panel) and which
     * item is under the mouse, which makes JEI's recipe and uses keys work on results, queued jobs and output items.
     */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // The kit's frame reaches outside a container screen's slots area, so JEI is told where it ends.
        registration.addGenericGuiContainerHandler(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>>() {
                    @Override
                    public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen) {
                        return screen instanceof com.voidreclaimer.client.screen.Kit.Framed framed ? java.util.List.of(framed.frameArea()) : java.util.List.of();
                    }
                });
        registration.addGuiScreenHandler(ReplicatorScreen.class, new IScreenHandler<ReplicatorScreen>() {
            @Override
            public IGuiProperties apply(ReplicatorScreen screen) {
                // JEI can ask before the screen has been sized, when it is about to open.
                if (screen.width == 0) {
                    return null;
                }
                return new IGuiProperties() {
                    @Override
                    public Class<? extends Screen> screenClass() {
                        return ReplicatorScreen.class;
                    }

                    @Override
                    public int guiLeft() {
                        return screen.guiLeft();
                    }

                    @Override
                    public int guiTop() {
                        return screen.guiTop();
                    }

                    @Override
                    public int guiXSize() {
                        return screen.guiWidth();
                    }

                    @Override
                    public int guiYSize() {
                        return screen.guiHeight();
                    }

                    @Override
                    public int screenWidth() {
                        return screen.width;
                    }

                    @Override
                    public int screenHeight() {
                        return screen.height;
                    }
                };
            }

            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory,
                                                                                               ReplicatorScreen screen, double mouseX, double mouseY) {
                ReplicatorScreen.ItemHit hit = screen.itemAt(mouseX, mouseY);
                if (hit == null) {
                    return Optional.empty();
                }
                return factory.createBuilder(hit.stack()).buildWithArea(hit.x(), hit.y(), hit.width(), hit.height());
            }
        });
    }
}
