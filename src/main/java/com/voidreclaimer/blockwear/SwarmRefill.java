package com.voidreclaimer.blockwear;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.Config;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Nanite Swarm puts back the ghosts of broken blocks aboard a vessel (block wear PR 6c, and 6d for the owner's answer
 * {@code n1118b-refill-which}: "every ghost in reach, two a click, as printing does"; {@code docs/design/plans.md}, "Block wear and
 * repair"). With ghosts within {@code nanite.printReach} of the eyes, measured in each vessel's own frame, a use of the Swarm fills up to
 * {@code nanite.printCells} of them, the nearest first, each as it stood, whole; there is nothing to aim. Each is paid from the offhand and
 * then the pack, as Swarm printing pays (Create's item requirement, so a double slab takes two), with a block's nanite energy, once it is
 * placed. Only a ghost beside a block of its vessel is filled ({@link Ghosts#fillable}), so a line of holes fills from the hull inward, and
 * one filled this use can hold the next. It is placed as a player places a block: a mod that guards blocks (NeoForge's place event) can
 * refuse it, and nothing is paid then. A creative body pays nothing.
 */
public final class SwarmRefill {
    private SwarmRefill() {}

    public enum Result { FILLED, NO_GHOST, NO_POWER, NO_BLOCK, BLOCKED, REFUSED, OUT_OF_REACH }

    /**
     * One use of the Swarm on the ghosts in {@code player}'s reach: {@link Result#FILLED} when it put any back, {@link Result#NO_GHOST} when
     * no ghost is in reach (the Swarm then does what it usually does, and nothing is said), or why it put none back, said on the action bar.
     */
    public static Result use(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<BlockPos> near = inReach(player);
        if (near.isEmpty()) {
            return Result.NO_GHOST;
        }
        if (!Energy.canPowerSystems(player)) {
            return tell(player, Result.NO_POWER, Component.translatable("message.void_reclaimer.nanite.no_power"));
        }
        int most = Config.PRINT_CELLS.get();
        int placed = 0;
        Result first = null;
        BlockState wanted = null;
        // Again while one went in: a ghost beside one just filled can be filled now, this use.
        for (boolean more = true; more && placed < most; ) {
            more = false;
            for (java.util.Iterator<BlockPos> it = near.iterator(); it.hasNext() && placed < most; ) {
                BlockPos at = it.next();
                Optional<BlockState> ghost = Ghosts.fillable(level, at);
                Result result = ghost.isEmpty() ? Result.NO_GHOST : fill(player, at, Direction.UP);
                if (result == Result.FILLED) {
                    it.remove();
                    placed++;
                    more = true;
                } else if (result != Result.NO_GHOST && first == null) {
                    first = result;
                    wanted = ghost.get();
                }
            }
        }
        if (placed > 0) {
            level.playSound(null, player.blockPosition(), ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
            return Result.FILLED;
        }
        if (first == null) {
            // Every ghost in reach hangs on other ghosts, and the one that would hold them is further off.
            return tell(player, Result.OUT_OF_REACH, Component.translatable("message.void_reclaimer.nanite.print_far"));
        }
        return switch (first) {
            case NO_BLOCK -> tell(player, first, Component.translatable("message.void_reclaimer.nanite.refill_wants", wanted.getBlock().getName()));
            case BLOCKED -> tell(player, first, Component.translatable("message.void_reclaimer.nanite.blocked"));
            default -> tell(player, first, Component.translatable("message.void_reclaimer.nanite.refill_refused"));
        };
    }

    /**
     * The empty ghost places within the Swarm's reach of {@code player}'s eyes, aboard every vessel near, nearest first. On the server each is
     * measured as its vessel lay in the tick that put the eyes nearest it (click rewind), as printing measures.
     */
    static List<BlockPos> inReach(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 eyes = player.getEyePosition();
        double reach = Config.PRINT_REACH.get();
        List<BlockPos> near = new ArrayList<>();
        java.util.Map<BlockPos, Double> away = new java.util.HashMap<>();
        // The vessels with ghosts, each found by one of its places, as GhostSync finds them: only a few have any.
        for (UUID vessel : Ghosts.counts(level).keySet()) {
            BlockPos any = Ghosts.anyPlace(level, vessel);
            ServerSubLevel ship = any != null && level.isLoaded(any) ? Ships.shipAt(level, any) : null;
            if (ship == null || !vessel.equals(ship.getUniqueId())) {
                continue;
            }
            Vec3 aboard = ship.logicalPose().transformPositionInverse(eyes);
            double rough = (reach + 4) * (reach + 4); // a vessel on the move: the rewind below can be a few blocks off this
            for (BlockPos place : Ghosts.places(level, ship.getUniqueId())) {
                if (place.distToCenterSqr(aboard) > rough || !level.isLoaded(place) || !level.getBlockState(place).isAir()) {
                    continue;
                }
                Vec3 at = GhostPrint.eyesFor(player, place);
                if (at != null && GhostPrint.inReach(at, place)) {
                    near.add(place);
                    away.put(place, place.distToCenterSqr(at));
                }
            }
        }
        near.sort(Comparator.comparingDouble(away::get));
        return near;
    }

    /**
     * Puts back the ghost at {@code pos} for {@code player}, placed against {@code face}, and says nothing: {@link Result#NO_GHOST} when there
     * is none to fill there now, or why it was not put back.
     */
    public static Result fill(ServerPlayer player, BlockPos pos, Direction face) {
        ServerLevel level = player.serverLevel();
        Optional<BlockState> ghost = Ghosts.fillable(level, pos);
        if (ghost.isEmpty()) {
            return Result.NO_GHOST;
        }
        BlockState want = ghost.get();
        if (!Energy.canPowerSystems(player)) {
            return Result.NO_POWER;
        }
        net.minecraft.nbt.CompoundTag kept = Ghosts.keptData(level, pos, want);
        ItemRequirement needs = Ghosts.needs(level, pos, want, kept);
        List<SchematicPrint.Paid> paid = needs.isInvalid() ? null : SchematicPrint.pay(player, needs, true);
        if (paid == null) {
            return Result.NO_BLOCK;
        }
        if (inTheWay(player, level, pos, want)) {
            return Result.BLOCKED;
        }
        UUID vessel = Ships.idAt(level, pos);
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        ItemStack used = paid.isEmpty() ? ItemStack.EMPTY : paid.get(0).stack().copyWithCount(1);
        BlockHelper.placeSchematicBlock(level, want, pos, used, kept);
        if (level.getBlockState(pos).isAir()) {
            return Result.REFUSED;
        }
        if (EventHooks.onBlockPlace(player, snapshot, face)) {
            SchematicPrint.undo(level, pos, snapshot);
            return Result.REFUSED;
        }
        com.voidreclaimer.registry.SavedStacks.namePrinted(level, pos, used);
        SchematicPrint.pay(player, needs, false);
        com.voidreclaimer.body.Modules.spend(player, Config.NANITE_ENERGY.get().floatValue());
        // The place event above has counted it for the milestones already (Replicator.onBlockPlaced).
        Ghosts.fill(level, vessel, pos);
        return Result.FILLED;
    }

    /** Whether the block would close on {@code player}'s own body, measured in the vessel's frame. */
    private static boolean inTheWay(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState want) {
        VoxelShape shape = want.getCollisionShape(level, pos);
        if (shape.isEmpty()) {
            return false;
        }
        List<AABB> body = GhostPrint.bodyFor(player, pos);
        for (AABB part : shape.move(pos.getX(), pos.getY(), pos.getZ()).toAabbs()) {
            for (AABB box : body) {
                if (part.intersects(box)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Result tell(ServerPlayer player, Result result, @Nullable Component message) {
        if (message != null) {
            player.displayClientMessage(message.copy().withStyle(ChatFormatting.GRAY), true);
        }
        return result;
    }
}
