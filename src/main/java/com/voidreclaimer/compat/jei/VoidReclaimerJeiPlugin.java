package com.voidreclaimer.compat.jei;

import com.simibubi.create.AllBlocks;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModRecipeTypes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import com.voidreclaimer.client.screen.FabricatorScreen;
import com.voidreclaimer.client.screen.ReplicatorScreen;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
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
import com.voidreclaimer.client.screen.RecipeViewer;
import com.voidreclaimer.recycler.RecyclerBlockEntity;
import com.voidreclaimer.recycler.RecyclerPages;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.DustWorth;
import com.voidreclaimer.replicator.ReplicatorData;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.List;
import javax.annotation.Nullable;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/** JEI integration; only loaded when JEI is installed (JEI discovers it by annotation). */
@JeiPlugin
public final class VoidReclaimerJeiPlugin implements IModPlugin {
    private static final LockedRecipes<RecipeHolder<ReplicatorRecipe>> LOCKED = new LockedRecipes<>();
    @Nullable
    private static IJeiRuntime runtime;
    private static boolean listening;

    @Override
    public ResourceLocation getPluginUid() {
        return VoidReclaimer.id("jei_plugin");
    }

    /** A Dust Bucket of each kind is an entry of its own. */
    @Override
    public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(com.voidreclaimer.registry.ModItems.DUST_BUCKET.get(),
                new mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter<ItemStack>() {
                    @Override
                    public Object getSubtypeData(ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) {
                        return stack.get(com.voidreclaimer.registry.ModDataComponents.DUST_KIND.get());
                    }

                    @Override
                    public String getLegacyStringSubtypeInfo(ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) {
                        return String.valueOf(getSubtypeData(stack, context));
                    }
                });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ReplicatorJeiCategory(registration.getJeiHelpers().getGuiHelper()),
                new FreezingJeiCategory(registration.getJeiHelpers().getGuiHelper()),
                new FabricatingJeiCategory(registration.getJeiHelpers().getGuiHelper()),
                new RecyclingJeiCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        if (Minecraft.getInstance().level != null) {
            registration.addRecipes(ReplicatorJeiCategory.TYPE,
                    Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()));
            registration.addRecipes(FreezingJeiCategory.TYPE,
                    Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.FREEZING.get()));
            registration.addRecipes(FabricatingJeiCategory.TYPE, com.voidreclaimer.fabricator.Fabricator.ownRecipes(Minecraft.getInstance().level));
            registration.addRecipes(RecyclingJeiCategory.TYPE, recycled(Minecraft.getInstance().level));
        }
        // Create's mixing for the Levitite Blend (a heated Basin) has a trap for anyone who automates it (i095): the page of the fluid says so.
        net.minecraft.world.level.material.Fluid blend = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(ResourceLocation.parse("aeronautics:levitite_blend"));
        if (blend != net.minecraft.world.level.material.Fluids.EMPTY) {
            registration.addIngredientInfo(new net.neoforged.neoforge.fluids.FluidStack(blend, net.neoforged.neoforge.fluids.FluidType.BUCKET_VOLUME),
                    mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK, net.minecraft.network.chat.Component.translatable("jei.void_reclaimer.levitite_blend"));
        }
    }

    /** What the Recycler gives, worked out from the recipes this client has now; nothing where the settings switch the Recycler off. */
    private static List<RecyclerPages.Entry> recycled(net.minecraft.world.level.Level level) {
        if (!com.voidreclaimer.Config.isEnabled("recycler")) {
            return List.of();
        }
        long start = System.nanoTime();
        // A reload gives this client new recipes in the same manager, which the worths kept by manager would not notice.
        DustWorth.forget(level.getRecipeManager());
        List<RecyclerPages.Entry> entries = RecyclerPages.list(level.getRecipeManager(), level.registryAccess(), RecyclerBlockEntity.capacity());
        VoidReclaimer.LOGGER.info("[recycler] {} items for JEI in {} ms", entries.size(), (System.nanoTime() - start) / 1_000_000);
        return entries;
    }

    /**
     * Our screens open recipes through JEI while its runtime runs: the Codex's Recipes button (UI 4.2c). The Replicator's locked recipes
     * are hidden at once, and again on the tick a milestone comes or goes or the game mode changes (UI 4.6b).
     */
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        VoidReclaimerJeiPlugin.runtime = runtime;
        LOCKED.clear();
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> hideLockedIfChanged());
        }
        hideLocked();
        RecipeViewer.set(stack -> runtime.getRecipesGui().show(madeFrom(runtime, stack)), stack -> hasRecipes(runtime, madeFrom(runtime, stack)),
                stack -> runtime.getRecipesGui().show(usedIn(runtime, stack)), stack -> hasRecipes(runtime, usedIn(runtime, stack)));
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        LOCKED.clear();
        RecipeViewer.set(null, null, null, null);
    }

    /** The focus on how {@code stack} is made. */
    private static IFocus<ItemStack> madeFrom(IJeiRuntime runtime, ItemStack stack) {
        return runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack);
    }

    /** The focus on what {@code stack} is used in. */
    private static IFocus<ItemStack> usedIn(IJeiRuntime runtime, ItemStack stack) {
        return runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, stack);
    }

    /** Whether JEI shows any recipe for {@code focus} now; hidden ones don't count. */
    private static boolean hasRecipes(IJeiRuntime runtime, IFocus<ItemStack> focus) {
        IRecipeManager recipes = runtime.getRecipeManager();
        return recipes.createRecipeCategoryLookup().limitFocus(List.of(focus)).get()
                .anyMatch(category -> recipes.createRecipeLookup(category.getRecipeType()).limitFocus(List.of(focus)).get().findAny().isPresent());
    }

    /**
     * At once (the owner's answer of 2026-11-07): a milestone reaches the client in the Replicator's synced data, so each tick compares
     * its milestones and the game mode with the last ones seen, and only a change asks JEI. No packet of its own is needed.
     */
    private static void hideLockedIfChanged() {
        Minecraft minecraft = Minecraft.getInstance();
        if (runtime == null || minecraft.player == null) {
            return;
        }
        if (LOCKED.changed(minecraft.player.getData(ModAttachments.REPLICATOR).unlocked(), minecraft.player.isCreative())) {
            hideLocked();
        }
    }

    /**
     * Hides the Replicator recipes the player has not unlocked, as the Replicator shows them as "???", and shows each again once its
     * milestone is reached. In creative every recipe shows (the owner's answer of 2026-11-07). JEI is told only what changed.
     */
    private static void hideLocked() {
        IJeiRuntime jei = runtime;
        Minecraft minecraft = Minecraft.getInstance();
        if (jei == null || minecraft.player == null || minecraft.level == null) {
            return;
        }
        ReplicatorData data = minecraft.player.getData(ModAttachments.REPLICATOR);
        boolean creative = minecraft.player.isCreative();
        LOCKED.seen(data.unlocked(), creative);
        LockedRecipes.Change<RecipeHolder<ReplicatorRecipe>> change = LOCKED.update(
                minecraft.level.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()),
                holder -> LockedRecipes.hides(creative, data.isUnlocked(holder.value().milestone())));
        if (!change.hide().isEmpty()) {
            jei.getRecipeManager().hideRecipes(ReplicatorJeiCategory.TYPE, change.hide());
        }
        if (!change.unhide().isEmpty()) {
            jei.getRecipeManager().unhideRecipes(ReplicatorJeiCategory.TYPE, change.unhide());
        }
    }

    /** "+" on a crafting recipe, or one of the Fabricator's own, looked up from the Fabricator queues it there ({@link FabricatorTransfer}). */
    @Override
    public void registerRecipeTransferHandlers(mezz.jei.api.registration.IRecipeTransferRegistration registration) {
        var helper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new FabricatorTransfer<>(mezz.jei.api.constants.RecipeTypes.CRAFTING, helper), mezz.jei.api.constants.RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new FabricatorTransfer<>(FabricatingJeiCategory.TYPE, helper), FabricatingJeiCategory.TYPE);
    }

    /** Freezing is done with an Encased Fan, so looking up the fan's uses finds it. */
    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(AllBlocks.ENCASED_FAN.get()), FreezingJeiCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(Items.POWDER_SNOW_BUCKET), FreezingJeiCategory.TYPE);
        // There's no crafting table in space: the Fabricator runs crafting recipes.
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.FABRICATOR.get()), mezz.jei.api.constants.RecipeTypes.CRAFTING);
        // JEI's own "+" works on the counter's grid as it is: the client has a plain crafting table's menu there.
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.GALLEY_COUNTER.get()), mezz.jei.api.constants.RecipeTypes.CRAFTING);
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.FABRICATOR.get()), FabricatingJeiCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.RECYCLER.get()), RecyclingJeiCategory.TYPE);
        // Create's own Pressing category, whose type it makes this way: the Powered Press runs the same recipes.
        registration.addRecipeCatalyst(new ItemStack(com.voidreclaimer.registry.ModItems.POWERED_PRESS.get()), mezz.jei.api.recipe.RecipeType.createRecipeHolderType(com.simibubi.create.Create.asResource("pressing")));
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
                        return screen instanceof com.voidreclaimer.client.screen.Kit.Framed framed ? framed.frameAreas() : java.util.List.of();
                    }
                });
        // The Fabricator's list, Grid and queue draw items that are no slots, so JEI is told which is under the mouse (UI 4.6c).
        registration.addGuiContainerHandler(FabricatorScreen.class, new IGuiContainerHandler<FabricatorScreen>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(IClickableIngredientFactory factory,
                                                                                               FabricatorScreen screen, double mouseX, double mouseY) {
                ReplicatorScreen.ItemHit hit = screen.itemAt(mouseX, mouseY);
                if (hit == null || hit.stack().isEmpty()) {
                    return Optional.empty();
                }
                return factory.createBuilder(hit.stack()).buildWithArea(hit.x(), hit.y(), hit.width(), hit.height());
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
                if (hit == null || hit.stack().isEmpty()) {
                    return Optional.empty();
                }
                return factory.createBuilder(hit.stack()).buildWithArea(hit.x(), hit.y(), hit.width(), hit.height());
            }
        });
    }
}
