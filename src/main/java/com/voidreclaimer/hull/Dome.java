package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.PlotRoom;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A whole dome in the world, as the {@link DomeBuilderItem} would put it up: on the block looked at, rising from the face looked at, or the one a dome
 * block looked at belongs to, to fill its holes. All of it or nothing, and never in another block's place: one that stands in part is mended round it.
 *
 * @param origin  the middle block of its foot
 * @param missing the blocks of it that are not there yet, and what each is
 * @param blocked where something else stands
 * @param tint    the tint the rest of it has
 * @param adrift  whether it would touch no block of the ship it is aboard: it would part from it as the ship is next loaded
 */
public record Dome(BlockPos origin, Direction up, int width, Map<BlockPos, DomePiece> missing, List<BlockPos> blocked, GlassTint tint, boolean adrift) {
    /** The dome {@code width} wide a click at {@code hit} would put up, or the one it would mend. */
    public static Dome at(Level level, BlockHitResult hit, int width) {
        BlockPos pos = hit.getBlockPos();
        DomePiece piece = DomeBlock.at(level, pos);
        return piece != null ? of(level, piece.origin(pos), piece.up(), piece.width())
                : of(level, pos.relative(hit.getDirection()), hit.getDirection(), width);
    }

    private static Dome of(Level level, BlockPos origin, Direction up, int width) {
        GlassTint tint = GlassTint.CLEAR;
        Map<BlockPos, DomePiece> missing = new LinkedHashMap<>();
        List<BlockPos> blocked = new ArrayList<>();
        for (Vec3i cell : DomeShape.of(width).cells().keySet()) {
            Vec3i at = DomeShape.turn(cell, up);
            BlockPos pos = origin.offset(at);
            DomePiece piece = new DomePiece(width, up, at);
            if (piece.equals(DomeBlock.at(level, pos))) {
                tint = ((DomeBlockEntity) level.getBlockEntity(pos)).tint();
                continue;
            }
            if (level.isOutsideBuildHeight(pos) || !PlotRoom.isOpen(level, pos) || !level.getBlockState(pos).isAir()) {
                blocked.add(pos);
            } else {
                missing.put(pos, piece);
            }
        }
        boolean fresh = missing.size() + blocked.size() == DomeShape.of(width).cells().size();
        return new Dome(origin, up, width, missing, blocked, tint, fresh && Ships.shipAt(level, origin) != null && !touches(level, origin, up, width));
    }

    /** Whether a block that is none of its own is at a face or an edge of any of its places: what holds the blocks of a ship together. */
    private static boolean touches(Level level, BlockPos origin, Direction up, int width) {
        Set<BlockPos> own = new HashSet<>();
        DomeShape.of(width).cells().keySet().forEach(cell -> own.add(origin.offset(DomeShape.turn(cell, up))));
        return own.stream().anyMatch(pos -> BlockPos.betweenClosedStream(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))
                .anyMatch(beside -> beside.distManhattan(pos) <= 2 && !own.contains(beside) && !level.getBlockState(beside).isAir()));
    }

    /** Whether something else stands in its way: anything for a new one, and for one that stands in part only when that is all it lacks. */
    public boolean stopped() {
        boolean fresh = missing.size() + blocked.size() == DomeShape.of(width).cells().size();
        return !blocked.isEmpty() && (fresh || missing.isEmpty());
    }

    /** How many Viewports what is missing takes. */
    public int glassMissing() {
        return missing.values().stream().mapToInt(piece -> piece.cell().glass()).sum();
    }

    /** Whether nobody and nothing that moves is where a block of it would go. */
    boolean clear(Level level) {
        return missing.entrySet().stream().allMatch(each -> level.isUnobstructed(null, each.getValue().shape().move(each.getKey().getX(), each.getKey().getY(), each.getKey().getZ())));
    }

    /** Puts up what is missing, all of it, or nothing when {@code player} may not build there or a mod refuses it. Returns whether it stands. */
    boolean build(ServerPlayer player) {
        Level level = player.level();
        if (!missing.keySet().stream().allMatch(pos -> MayBuild.at(player, level, pos))) {
            return false;
        }
        List<BlockSnapshot> before = new ArrayList<>();
        boolean whole = PlotRoom.fill(missing, (pos, piece) -> {
            BlockSnapshot was = BlockSnapshot.create(level.dimension(), level, pos);
            if (!level.setBlock(pos, DomeBlockEntity.state(piece), Block.UPDATE_ALL)) {
                return false;
            }
            before.add(was);
            if (level.getBlockEntity(pos) instanceof DomeBlockEntity dome) {
                dome.be(piece, tint);
            }
            return true;
        }).isEmpty();
        if (!whole || EventHooks.onMultiBlockPlace(player, before, up)) {
            for (int i = before.size() - 1; i >= 0; i--) {
                before.get(i).restore();
            }
            return false;
        }
        level.gameEvent(player, GameEvent.BLOCK_PLACE, origin);
        return true;
    }

    /** A click with a dye on the piece at {@code pos}: all the blocks of its dome that stand take the colour, for one dye. Any other click goes on. */
    static ItemInteractionResult dye(ItemStack stack, Level level, BlockPos pos, Player player) {
        DomePiece piece = DomeBlock.at(level, pos);
        GlassTint tint = piece == null ? null : GlassTint.next(stack, ((DomeBlockEntity) level.getBlockEntity(pos)).tint());
        if (tint == null || !MayBuild.at(player, level, pos)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) {
            for (Vec3i cell : DomeShape.of(piece.width()).cells().keySet()) {
                Vec3i at = DomeShape.turn(cell, piece.up());
                BlockPos other = piece.origin(pos).offset(at);
                DomePiece each = new DomePiece(piece.width(), piece.up(), at);
                if (level.isLoaded(other) && each.equals(DomeBlock.at(level, other)) && MayBuild.at(player, level, other)) {
                    ((DomeBlockEntity) level.getBlockEntity(other)).tint(tint);
                }
            }
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            stack.consume(1, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    /** What a dome is made of. */
    static ItemStack glass() {
        return new ItemStack(ModBlocks.VIEWPORT.get());
    }
}
