package com.voidreclaimer.blockwear;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import com.voidreclaimer.Config;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.nanite.GhostPrint;
import com.voidreclaimer.nanite.SchematicPrint;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.ship.Ships;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Nanite Swarm refills a ghost aboard a vessel (block wear PR 6c, {@code docs/design/plans.md}, "Block wear and repair"): a plain click
 * with the Swarm on the face of a vessel's block with a ghost in front of it puts the ghost's block back as it stood, whole. The block is
 * paid from the offhand and then the pack, as Swarm printing pays (Create's item requirement, so a double slab takes two), with a block's
 * nanite energy, once it is placed. Only a ghost beside a block of its vessel is filled ({@link Ghosts#fillable}), so a line of holes
 * fills from the hull inward. It is placed as a player places a block: a mod that guards blocks (NeoForge's place event) can refuse it, and
 * nothing is paid then. A creative body pays nothing.
 */
public final class SwarmRefill {
    private SwarmRefill() {}

    public enum Result { FILLED, NO_GHOST, NO_POWER, NO_BLOCK, BLOCKED, REFUSED }

    /**
     * Refills the ghost at {@code pos} for {@code player}, placed against {@code face} (the face of the block clicked). {@link Result#NO_GHOST}
     * when there is none to fill there, and the player is told nothing; any other refusal is told on the action bar.
     */
    public static Result fill(ServerPlayer player, BlockPos pos, Direction face) {
        ServerLevel level = player.serverLevel();
        Optional<BlockState> ghost = Ghosts.fillable(level, pos);
        if (ghost.isEmpty()) {
            return Result.NO_GHOST;
        }
        BlockState want = ghost.get();
        if (!Energy.canPowerSystems(player)) {
            return tell(player, Result.NO_POWER, Component.translatable("message.void_reclaimer.nanite.no_power"));
        }
        ItemRequirement needs = ItemRequirement.of(want, null);
        List<SchematicPrint.Paid> paid = needs.isInvalid() ? null : SchematicPrint.pay(player, needs, true);
        if (paid == null) {
            return tell(player, Result.NO_BLOCK, Component.translatable("message.void_reclaimer.nanite.refill_wants", want.getBlock().getName()));
        }
        if (inTheWay(player, level, pos, want)) {
            return tell(player, Result.BLOCKED, Component.translatable("message.void_reclaimer.nanite.blocked"));
        }
        UUID vessel = Ships.idAt(level, pos);
        BlockSnapshot snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        ItemStack used = paid.isEmpty() ? ItemStack.EMPTY : paid.get(0).stack().copyWithCount(1);
        BlockHelper.placeSchematicBlock(level, want, pos, used, null);
        if (level.getBlockState(pos).isAir()) {
            return tell(player, Result.REFUSED, Component.translatable("message.void_reclaimer.nanite.refill_refused"));
        }
        if (EventHooks.onBlockPlace(player, snapshot, face)) {
            snapshot.restore();
            return tell(player, Result.REFUSED, Component.translatable("message.void_reclaimer.nanite.refill_refused"));
        }
        SchematicPrint.pay(player, needs, false);
        com.voidreclaimer.body.Modules.spend(player, Config.NANITE_ENERGY.get().floatValue());
        Replicator.countBlockPlaced(player);
        Ghosts.fill(level, vessel, pos);
        level.playSound(null, pos, ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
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

    private static Result tell(ServerPlayer player, Result result, Component message) {
        player.displayClientMessage(message.copy().withStyle(ChatFormatting.GRAY), true);
        return result;
    }
}
