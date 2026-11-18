package com.voidreclaimer.compat.jei;

import com.voidreclaimer.Config;
import com.voidreclaimer.fabricator.Fabricator;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.fabricator.FabricatorRules;
import com.voidreclaimer.fabricator.PayFrom;
import com.voidreclaimer.fabricator.FabricatingRecipe;
import com.voidreclaimer.network.FabricatorActionPayload;
import com.voidreclaimer.registry.ModMenus;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * JEI's "+" on a recipe looked up from the Fabricator's screen queues it there, as a click on its row does: one job, or with shift as many
 * as the queue holds (UI 4.6c, the owner's answer of 2026-11-07). Nothing moves into a grid: the job takes its items from the body. The
 * button greys out, with the server's own reason, when the queue would refuse ({@link Fabricator#predict}); a slot the body is short of
 * shows red.
 *
 * @param <R> a crafting recipe or one of the Fabricator's own
 */
final class FabricatorTransfer<R extends RecipeHolder<?>> implements IRecipeTransferHandler<FabricatorMenu, R> {
    private final RecipeType<R> type;
    private final IRecipeTransferHandlerHelper helper;

    FabricatorTransfer(RecipeType<R> type, IRecipeTransferHandlerHelper helper) {
        this.type = type;
        this.helper = helper;
    }

    @Override
    public Class<? extends FabricatorMenu> getContainerClass() {
        return FabricatorMenu.class;
    }

    @Override
    public Optional<MenuType<FabricatorMenu>> getMenuType() {
        return Optional.of(ModMenus.FABRICATOR.get());
    }

    @Override
    public RecipeType<R> getRecipeType() {
        return type;
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(IRecipeTransferContext<R, FabricatorMenu> context, boolean doTransfer) {
        return transfer(context.getContainer(), context.getRecipe(), context.getRecipeSlots(), context.getPlayer(), context.isMaxTransfer(), doTransfer);
    }

    /** The older way JEI asks; it must still be there, as JEI 19 keeps it abstract. */
    @Override
    @Nullable
    @SuppressWarnings("removal")
    public IRecipeTransferError transferRecipe(FabricatorMenu menu, R recipe, IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        return transfer(menu, recipe, slots, player, maxTransfer, doTransfer);
    }

    /** Null when "+" may queue it (and, on {@code doTransfer}, has); else why not. */
    @Nullable
    private IRecipeTransferError transfer(FabricatorMenu menu, R recipe, IRecipeSlotsView slots, Player player, boolean maxTransfer, boolean doTransfer) {
        // From afar the client level has no block there (or another one): the menu holds what the server sent of it.
        FabricatorBlockEntity fabricator = menu.far() != null ? menu.farBlock()
                : player.level().getBlockEntity(menu.pos()) instanceof FabricatorBlockEntity found ? found : null;
        if (fabricator == null) {
            return helper.createInternalError();
        }
        // A job from afar is paid as a computer's (StorageCrafting): the Fabricator's own Forge Energy and its placer's milestones, which
        // the client can't foresee, so "+" asks and the server says what came of it.
        if (menu.far() != null) {
            if (doTransfer) {
                PacketDistributor.sendToServer(FabricatorActionPayload.queue(menu.pos(), recipe.id(), maxTransfer ? Config.FABRICATOR_QUEUE.get() : 1));
            }
            return null;
        }
        PayFrom pay = fabricator.pay();
        FabricatorRules.Result result = Fabricator.predict(player, holder -> known(player, holder), fabricator.jobs().size(), recipe.id(), menu.storage(), pay);
        if (result != FabricatorRules.Result.QUEUED) {
            return refusal(result, recipe, slots, player, menu, pay);
        }
        if (doTransfer) {
            int count = maxTransfer ? Config.FABRICATOR_QUEUE.get() : 1;
            PacketDistributor.sendToServer(FabricatorActionPayload.queue(menu.pos(), recipe.id(), count));
        }
        return null;
    }

    /** As the server asks it: in a world that limits crafting, only a learned recipe. The client hears the rule with its recipe book. */
    private static boolean known(Player player, RecipeHolder<?> holder) {
        return !(player instanceof LocalPlayer local) || !local.getDoLimitedCrafting() || local.getRecipeBook().contains(holder);
    }

    /** Why "+" is grey: the line the server would put on the action bar, and for missing items the slots the body is short of. */
    private IRecipeTransferError refusal(FabricatorRules.Result result, R recipe, IRecipeSlotsView slots, Player player, FabricatorMenu menu, PayFrom pay) {
        if (result == FabricatorRules.Result.LOCKED && recipe.value() instanceof FabricatingRecipe own && own.milestone().isPresent()) {
            return helper.createUserErrorWithTooltip(Component.translatable("message.void_reclaimer.fabricator.locked_until",
                    com.voidreclaimer.replicator.Milestones.title(player.registryAccess(), own.milestone().get())));
        }
        Component line = Component.translatable("message.void_reclaimer.fabricator." + result.name().toLowerCase(Locale.ROOT));
        if (result != FabricatorRules.Result.MISSING_ITEMS) {
            return helper.createUserErrorWithTooltip(line);
        }
        List<ItemStack> inventory = Fabricator.slots(player.getInventory(), menu.storage(), pay);
        List<Fabricator.Need> needs = recipe.value() instanceof FabricatingRecipe own ? Fabricator.ownNeeds(inventory, own)
                : recipe.value() instanceof CraftingRecipe crafting ? Fabricator.needs(inventory, crafting) : List.of();
        List<IRecipeSlotView> missing = slots.getSlotViews(RecipeIngredientRole.INPUT).stream()
                .filter(slot -> Fabricator.shortOf(needs, slot.getItemStacks().toList())).toList();
        return helper.createUserErrorForMissingSlots(line, missing);
    }
}
