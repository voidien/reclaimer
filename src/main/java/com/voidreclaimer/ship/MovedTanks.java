package com.voidreclaimer.ship;

import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Create's tanks of several blocks, and those TFMG and Create Propulsion make of them, among blocks that Sable moves from one place to another:
 * a docking, a release, a ship made or set down ({@code mixin/ShipMoveTanksMixin}). Each block is saved in the old place and loaded in the new.
 *
 * <p>In a tank of several blocks the one at the lowest corner, the controller, has all the fluid, and each of the others names it by its place.
 * Each also remembers its own place; one that finds itself elsewhere at its first tick leaves its tank and joins again a tick later. Those that
 * joined before all had left made a tank too small for the fluid, and Create pours away what a tank has no room for. So here:
 *
 * <ul>
 * <li>A tank whose blocks all move never notices: each block is saved with its new place and that of its controller, just as if the tank had
 * been built there and its chunk saved. Nothing is taken out, so a save at any moment has the fluid once. A quarter turn puts another block at
 * the lowest corner: that one and the controller change places in what is saved, as in Create's own contraptions.</li>
 * <li>A tank of which only some blocks move is split by Create first: each block then has a share it has room for, and either side joins what is its own again.</li>
 * <li>One that does not hang together, such as one just set down in another place without this (a ship through the portal, {@code earth/ShipPortalTravel}),
 * is left to Create, which takes it apart and joins it: to split it would pour its fluid away here and now.</li>
 * <li>TFMG's Blast Stove is made of Create's tank but is left alone, to come apart and join as it always did: it has four tanks and two fluid
 * handlers of its own, and loading one does not point its other blocks' handlers at the controller's tanks, as joining does.</li>
 * </ul>
 */
public final class MovedTanks {
    /** What the block at one old place is saved as: what {@code from} is, set at {@code at}, of the tank with its lowest corner at {@code corner}. */
    private record Piece(FluidTankBlockEntity from, BlockPos at, BlockPos corner) {}

    private static final ResourceLocation BLAST_STOVE = ResourceLocation.fromNamespaceAndPath("tfmg", "blast_stove");

    private final Map<BlockPos, Piece> pieces = new HashMap<>();
    private final ServerLevel to;

    private MovedTanks(ServerLevel to) {
        this.to = to;
    }

    /** Those among {@code blocks} of {@code from}, about to be moved to where {@code goes} says in {@code to}; null when there are none. */
    @Nullable
    public static MovedTanks among(ServerLevel from, ServerLevel to, Iterable<BlockPos> blocks, UnaryOperator<BlockPos> goes) {
        List<FluidTankBlockEntity> tanks = new ArrayList<>();
        for (BlockPos pos : blocks) {
            if (from.getBlockEntity(pos) instanceof FluidTankBlockEntity tank && !BLAST_STOVE.equals(BlockEntityType.getKey(tank.getType()))) {
                tanks.add(tank);
            }
        }
        if (tanks.isEmpty()) {
            return null;
        }
        Set<BlockPos> moving = new HashSet<>();
        blocks.forEach(pos -> moving.add(pos.immutable()));
        MovedTanks moved = new MovedTanks(to);
        for (FluidTankBlockEntity tank : tanks) {
            FluidTankBlockEntity controller = tank.getControllerBE();
            if (controller == null || moved.pieces.containsKey(tank.getBlockPos())) {
                continue;
            }
            List<FluidTankBlockEntity> whole = whole(from, controller);
            if (whole.stream().anyMatch(part -> !moving.contains(part.getBlockPos()))) {
                ConnectivityHandler.splitMulti(controller);
                whole = tank.isController() ? List.of(tank) : List.of();
            }
            moved.add(whole, goes);
        }
        return moved;
    }

    /** The blocks of {@code controller}'s tank, itself first; none when one is not there or does not name it. */
    private static List<FluidTankBlockEntity> whole(ServerLevel level, FluidTankBlockEntity controller) {
        BlockPos corner = controller.getBlockPos();
        Direction.Axis along = controller.getMainConnectionAxis();
        ToIntFunction<Direction.Axis> reach = axis -> (axis == along ? controller.getHeight() : controller.getWidth()) - 1;
        List<FluidTankBlockEntity> whole = new ArrayList<>();
        for (BlockPos cell : BlockPos.betweenClosed(corner, corner.offset(reach.applyAsInt(Direction.Axis.X), reach.applyAsInt(Direction.Axis.Y), reach.applyAsInt(Direction.Axis.Z)))) {
            if (!(level.getBlockEntity(cell) instanceof FluidTankBlockEntity part) || !part.getController().equals(corner)) {
                return List.of();
            }
            whole.add(part);
        }
        return whole;
    }

    private void add(List<FluidTankBlockEntity> whole, UnaryOperator<BlockPos> goes) {
        if (whole.isEmpty()) {
            return;
        }
        FluidTankBlockEntity controller = whole.getFirst(), corner = controller;
        for (FluidTankBlockEntity part : whole) {
            // No two blocks land in one place, and the lowest corner of a turned box is one of its blocks.
            if (goes.apply(part.getBlockPos()).compareTo(goes.apply(corner.getBlockPos())) < 0) {
                corner = part;
            }
        }
        BlockPos lands = goes.apply(corner.getBlockPos());
        for (FluidTankBlockEntity part : whole) {
            FluidTankBlockEntity as = part == corner ? controller : part == controller ? corner : part;
            pieces.put(part.getBlockPos(), new Piece(as, goes.apply(part.getBlockPos()), lands));
        }
    }

    /** What {@code tank} is to be saved as to be loaded in its new place; {@code save} saves a block entity as it stands. */
    public CompoundTag saved(FluidTankBlockEntity tank, Function<FluidTankBlockEntity, CompoundTag> save) {
        Piece piece = pieces.get(tank.getBlockPos());
        if (piece == null) {
            return save.apply(tank);
        }
        CompoundTag tag = save.apply(piece.from());
        // Create's own keys (FluidTankBlockEntity#write).
        tag.put("LastKnownPos", NbtUtils.writeBlockPos(piece.at()));
        if (!piece.at().equals(piece.corner())) {
            tag.put("Controller", NbtUtils.writeBlockPos(piece.corner()));
        }
        return tag;
    }

    /** All blocks stand in their new places: each tank looks at what is round it, as Create has it do when it joins, for the engines or the distillation controller on it. */
    public void landed() {
        for (Piece piece : pieces.values()) {
            if (piece.at().equals(piece.corner()) && to.getBlockEntity(piece.at()) instanceof FluidTankBlockEntity tank && tank.isController()) {
                tank.updateBoilerState();
            }
        }
    }
}
