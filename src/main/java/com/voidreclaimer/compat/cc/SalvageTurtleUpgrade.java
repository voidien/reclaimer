package com.voidreclaimer.compat.cc;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.dust.DustSource;
import com.voidreclaimer.api.dust.DustSources;
import com.voidreclaimer.api.relic.SalvagedWhole;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.salvage.Salvage;
import dan200.computercraft.api.turtle.AbstractTurtleUpgrade;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleUpgradeType;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeType;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

/**
 * The Salvage Turtle (CC track, item 3): a turtle that carries the Salvage Tool takes apart what a body's tool does. {@code turtle.dig()} on a
 * block of {@code #void_reclaimer:salvageable} removes it without its own item (what it kept drops as a hand break drops it,
 * {@link Salvage#letsGoOf}) and gives back its dust ({@link Salvage#refundOf}, the refund the player's
 * tool gives) into a Dust Tank that touches the turtle (a turtle has no dust of its own); what the block is whole, a Data Core cut out of a
 * wreck, goes into the turtle's inventory, and into the world beside it when that is full. It costs {@link Config#SALVAGE_TURTLE_FUEL} of the
 * turtle's fuel. A block that is not salvageable is no work for it, so a pickaxe on the other side digs. The module item is listed in the datapack
 * entry {@code computercraft/turtle_upgrade/salvage_tool.json}; its type is registered with CC's own registry of turtle upgrade types
 * ({@link CCCompat#registerUpgradeTypes}).
 */
public final class SalvageTurtleUpgrade extends AbstractTurtleUpgrade {
    public static final UpgradeType<SalvageTurtleUpgrade> TYPE = UpgradeType.simpleWithCustomItem(SalvageTurtleUpgrade::new);

    SalvageTurtleUpgrade(ItemStack stack) {
        super(TurtleUpgradeType.TOOL, "upgrade.void_reclaimer.salvage_tool.adjective", stack);
    }

    @Override
    public UpgradeType<SalvageTurtleUpgrade> getType() {
        return TYPE;
    }

    @Override
    public TurtleCommandResult useTool(ITurtleAccess turtle, TurtleSide side, TurtleVerb verb, Direction direction) {
        return verb == TurtleVerb.DIG ? salvage(turtle, direction) : TurtleCommandResult.failure();
    }

    /**
     * Takes apart the block {@code direction} of the turtle. A failure says why and changes nothing: nothing to salvage there, a protected
     * block (a claim's veto of a player's break), no Dust Tank touching the turtle with room for the whole refund, or a turtle short of fuel.
     */
    static TurtleCommandResult salvage(ITurtleAccess turtle, Direction direction) {
        if (!(turtle.getLevel() instanceof ServerLevel level)) {
            return TurtleCommandResult.failure();
        }
        BlockPos at = turtle.getPosition().relative(direction);
        BlockState state = level.getBlockState(at);
        if (!state.is(ModBlocks.SALVAGEABLE)) {
            return TurtleCommandResult.failure("Nothing to salvage here");
        }
        if (com.voidreclaimer.registry.KeepsUnread.keepsAny(level.getBlockEntity(at))) {
            // Taken apart, what it keeps that no mod can read now would be lost with no item to carry it.
            return TurtleCommandResult.failure("It keeps items no mod can read");
        }
        java.util.List<ItemStack> kept = Salvage.letsGoOf(level, at, state, null);
        if (kept == null) {
            // Its own item carries what it keeps (a filled shulker box): taken apart, that would go into dust with the item.
            return TurtleCommandResult.failure("Its item carries what it keeps");
        }
        BlockEvent.BreakEvent veto = new BlockEvent.BreakEvent(level, at, state, FakePlayerFactory.getMinecraft(level));
        if (NeoForge.EVENT_BUS.post(veto).isCanceled()) {
            return TurtleCommandResult.failure("Unbreakable block detected");
        }
        DustCost refund = Salvage.refundOf(level, state);
        DustSource tank = refund.isFree() ? null : tankFor(level, turtle.getPosition(), direction, refund.amounts());
        if (!refund.isFree() && tank == null) {
            return TurtleCommandResult.failure("No Dust Tank with room for the dust");
        }
        int fuel = turtle.isFuelNeeded() ? Config.SALVAGE_TURTLE_FUEL.get() : 0;
        if (fuel > 0 && turtle.getFuelLevel() < fuel) {
            return TurtleCommandResult.failure("Out of fuel");
        }
        ItemStack whole = state.getBlock() instanceof SalvagedWhole salvaged ? salvaged.salvaged(level.getBlockEntity(at)) : ItemStack.EMPTY;
        level.destroyBlock(at, false);
        // What it kept drops where it stood, tossed as a hand break drops it (a turtle is no body: n1125d's rest is a body's tool's); the
        // turtle takes only the whole.
        kept.forEach(stack -> Block.popResource(level, at, stack));
        if (tank != null) {
            tank.give(refund.amounts(), false);
        }
        if (!whole.isEmpty()) {
            ItemStack left = ItemHandlerHelper.insertItem(new InvWrapper(turtle.getInventory()), whole, false);
            if (!left.isEmpty()) {
                Block.popResource(level, at, left);
            }
        }
        if (fuel > 0) {
            turtle.consumeFuel(fuel);
        }
        return TurtleCommandResult.success();
    }

    /** The first Dust Tank touching the turtle, but for the side it digs, that has room for all of {@code refund}: down, up, north, south, west, east. */
    private static DustSource tankFor(ServerLevel level, BlockPos turtleAt, Direction digging, Map<ResourceLocation, Float> refund) {
        for (Direction side : Direction.values()) {
            if (side == digging) {
                continue;
            }
            DustSource tank = level.getCapability(DustSources.BLOCK, turtleAt.relative(side), side.getOpposite());
            if (tank != null && tank.give(refund, true)) {
                return tank;
            }
        }
        return null;
    }
}
