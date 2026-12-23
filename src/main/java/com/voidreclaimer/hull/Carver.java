package com.voidreclaimer.hull;

import com.voidreclaimer.api.event.CarveEvent;
import com.voidreclaimer.blockwear.BlockWear;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModTags;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Where a Plate Carver's click cuts or fills, worked out alike on the client, which draws its outline, and the server, which does it. A plain
 * block turns into a {@link CarvedBlock} at its first cut, and back into itself once it is whole again. Who pays which pieces is
 * {@link PlateCarverItem}'s.
 */
public final class Carver {
    /** How far into a piece, or out of it, the point clicked on its face is taken to be. */
    private static final double INTO = 1e-3;

    private Carver() {}

    /**
     * The places of one block that a click changes: which way its north stands, how its pieces lie there, the pieces it has ({@code null} for a
     * plain block still uncut, and for an empty place), and which of them the brush takes.
     */
    public record Places(BlockPos pos, Direction facing, Direction.Axis thin, @Nullable Carving had, BitSet places) {}

    /** Whether {@code state} is a whole, solid block with a plain model that holds nothing and opens nothing: one that pieces can be of. Two slabs in one place are two items, not one. */
    public static boolean solid(Level level, BlockPos pos, BlockState state) {
        return !Carving.Material.wearsAnother(state) && !state.hasProperty(BlockStateProperties.SLAB_TYPE) && state.getRenderShape() == RenderShape.MODEL && state.isCollisionShapeFullBlock(level, pos)
                && !state.hasBlockEntity() && state.getMenuProvider(level, pos) == null && state.getBlock().asItem() != Items.AIR;
    }

    /** Whether the plain block at {@code pos} can be cut: a solid one, unworn (its pieces would make a new one), that a hand can break and no tag refuses. */
    public static boolean cuttable(Level level, BlockPos pos, BlockState state) {
        return solid(level, pos, state) && state.getDestroySpeed(level, pos) >= 0 && BlockWear.whole(state) == state && !state.is(ModTags.PLATE_CARVER_REFUSED);
    }

    /** What of a block's state is of the place it stands in, not of its look: a lamp's light, the water in it, how far leaves are from their log. */
    private static final List<Property<?>> OF_ITS_PLACE = List.of(BlockStateProperties.LIT, BlockStateProperties.WATERLOGGED, BlockStateProperties.DISTANCE);

    /** The look of a piece cut from {@code state}, which stands in a world: a lamp is out, leaves are dry and don't wither. */
    static BlockState look(BlockState state) {
        for (Property<?> property : OF_ITS_PLACE) {
            state = asMade(state, property);
        }
        return state.trySetValue(BlockStateProperties.PERSISTENT, true);
    }

    private static <T extends Comparable<T>> BlockState asMade(BlockState state, Property<T> property) {
        return state.hasProperty(property) ? state.setValue(property, state.getBlock().defaultBlockState().getValue(property)) : state;
    }

    /** Whether pieces can go where {@code pos} is: air, or what a block placed there would take the place of (not deep snow). */
    private static boolean open(Player player, BlockHitResult hit, BlockPos pos) {
        return player.level().getBlockState(pos).canBeReplaced(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit.withPosition(pos)));
    }

    /** What a cut with {@code brush} at {@code hit} takes; null where nothing can be cut. */
    @Nullable
    public static Places cut(Player player, BlockHitResult hit, CarveBrush brush) {
        Level level = player.level();
        BlockPos pos = hit.getBlockPos();
        Vec3 at = within(hit, pos, -INTO);
        if (level.getBlockEntity(pos) instanceof CarvedBlockEntity carved) {
            return carved.carving() == null ? null : places(pos, level.getBlockState(pos).getValue(CarvedBlock.FACING), carved.carving(), at, brush, hit, player, true);
        }
        return cuttable(level, pos, level.getBlockState(pos)) ? fresh(pos, at, brush, hit, player) : null;
    }

    /** What filling with {@code brush} against the face at {@code hit} takes, in that block or in the place beside it; null where nothing goes. */
    @Nullable
    public static Places fill(Player player, BlockHitResult hit, CarveBrush brush) {
        Level level = player.level();
        BlockPos pos = hit.getBlockPos();
        Direction face = hit.getDirection();
        BlockState clicked = level.getBlockState(pos);
        double beyond = within(hit, pos, INTO).get(face.getAxis());
        boolean inside = clicked.is(ModBlocks.CARVED_BLOCK.get()) && beyond > 0 && beyond < 1;
        if (!inside && !open(player, hit, pos)) {
            pos = pos.relative(face);
        }
        Vec3 at = within(hit, pos, INTO);
        if (level.getBlockEntity(pos) instanceof CarvedBlockEntity carved) {
            return carved.carving() == null ? null : places(pos, level.getBlockState(pos).getValue(CarvedBlock.FACING), carved.carving(), at, brush, hit, player, false);
        }
        return open(player, hit, pos) && !level.isOutsideBuildHeight(pos) ? fresh(pos, at, brush, hit, player) : null;
    }

    /**
     * What stamping {@code pattern} at {@code hit} changes: of the plain block clicked everything the pattern leaves empty, or, {@code filling},
     * all its pieces in an empty place against that face. It stands to the player as the copied one did. Null where it can't.
     */
    @Nullable
    public static Places stamp(Player player, BlockHitResult hit, CarvePattern pattern, boolean filling) {
        Level level = player.level();
        BlockPos pos = hit.getBlockPos();
        if (filling && !open(player, hit, pos)) {
            pos = pos.relative(hit.getDirection());
        }
        boolean fits = filling ? open(player, hit, pos) && !level.isOutsideBuildHeight(pos) : cuttable(level, pos, level.getBlockState(pos));
        BitSet places = new BitSet(Carving.PIECES);
        for (int piece = 0; piece < Carving.PIECES; piece++) {
            places.set(piece, pattern.carving().at(piece) != null == filling);
        }
        return !fits || places.isEmpty() ? null : new Places(pos, pattern.facing(Turns.look(player, hit)), pattern.carving().thin(), null, places);
    }

    /** The carved block at {@code hit}, remembered as {@code player} sees it; null for any other block. */
    @Nullable
    static CarvePattern copy(Player player, BlockHitResult hit) {
        return player.level().getBlockEntity(hit.getBlockPos()) instanceof CarvedBlockEntity carved && carved.carving() != null
                ? new CarvePattern(carved.carving(), player.level().getBlockState(hit.getBlockPos()).getValue(CarvedBlock.FACING), Turns.look(player, hit)) : null;
    }

    /** The point clicked, {@code out} along the face from it, as a point of the block at {@code pos}. */
    private static Vec3 within(BlockHitResult hit, BlockPos pos, double out) {
        return hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()).add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(out));
    }

    /** A block with no pieces of its own yet: they lie thin across the face clicked, so a layer is as thin as can be. */
    private static Places fresh(BlockPos pos, Vec3 at, CarveBrush brush, BlockHitResult hit, Player player) {
        Direction.Axis across = hit.getDirection().getAxis();
        Direction facing = across == Direction.Axis.X ? Direction.EAST : Direction.NORTH;
        Direction.Axis thin = across == Direction.Axis.Y ? Direction.Axis.Y : Direction.Axis.Z;
        Carving grid = Carving.empty(thin);
        return new Places(pos, facing, thin, null, round(grid, facing, at, brush, hit, player));
    }

    @Nullable
    private static Places places(BlockPos pos, Direction facing, Carving carving, Vec3 at, CarveBrush brush, BlockHitResult hit, Player player, boolean full) {
        BitSet places = round(carving, facing, at, brush, hit, player);
        for (int piece = 0; piece < Carving.PIECES; piece++) {
            if (carving.at(piece) != null != full) {
                places.clear(piece);
            }
        }
        return places.isEmpty() ? null : new Places(pos, facing, carving.thin(), carving, places);
    }

    private static BitSet round(Carving grid, Direction facing, Vec3 at, CarveBrush brush, BlockHitResult hit, Player player) {
        Vec3 own = Turns.turn(at, Turns.back(facing));
        Direction face = hit.getDirection();
        // Left to right on the face looked at; on a floor or a ceiling, as the player looks.
        Direction.Axis row = (face.getAxis() == Direction.Axis.Y ? Turns.look(player, hit) : face).getClockWise().getAxis();
        return brush.round(grid, grid.pieceAt(own.x, own.y, own.z), own(face.getAxis(), facing), own(row, facing));
    }

    /** {@code axis} of the world as it lies for pieces that stand facing north: turned a quarter, east and west is north and south. */
    private static Direction.Axis own(Direction.Axis axis, Direction facing) {
        return facing.getAxis() == Direction.Axis.Z || axis == Direction.Axis.Y ? axis : axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    /** Whether the block at {@code of} is still as it was read: a listener of the event may have changed it, and its pieces must not come back. */
    private static boolean still(ServerLevel level, Places of, BlockState stood) {
        return level.getBlockState(of.pos()) == stood && (of.had() == null || level.getBlockEntity(of.pos()) instanceof CarvedBlockEntity carved && of.had().equals(carved.carving()));
    }

    /** How many pieces of which block stand in {@code places}, by block id. */
    static Map<ResourceLocation, Integer> count(Carving carving, BitSet places) {
        Map<ResourceLocation, Integer> pieces = new LinkedHashMap<>();
        places.stream().filter(piece -> carving.at(piece) != null).forEach(piece -> pieces.merge(carving.at(piece).id(), 1, Integer::sum));
        return pieces;
    }

    /** Cuts {@code from}'s places out of its block. Returns what came out, by block id; null when that was refused. */
    @Nullable
    static Map<ResourceLocation, Integer> cut(ServerLevel level, ServerPlayer player, Places from) {
        BlockState stood = level.getBlockState(from.pos());
        Carving had = from.had() != null ? from.had() : Carving.full(from.thin(), look(stood).rotate(Turns.back(from.facing())));
        Map<ResourceLocation, Integer> pieces = count(had, from.places());
        if (NeoForge.EVENT_BUS.post(new CarveEvent(level, from.pos(), player, pieces, false)).isCanceled() || !still(level, from, stood)) {
            return null;
        }
        return set(level, player, from, had.with(from.places()::get, null)) ? pieces : null;
    }

    /** Makes {@code to}'s block {@code now}, with those of its pieces that lie in {@code to}'s places new. Returns whether they went in. */
    static boolean fill(ServerLevel level, ServerPlayer player, Places to, Carving now) {
        BlockState stood = level.getBlockState(to.pos());
        if (NeoForge.EVENT_BUS.post(new CarveEvent(level, to.pos(), player, count(now, to.places()), true)).isCanceled() || !still(level, to, stood)) {
            return false;
        }
        return set(level, player, to, now);
    }

    /** {@code to}'s block with pieces of {@code with}, as it stands in the world, in its places. */
    static Carving filled(Places to, BlockState with) {
        return (to.had() != null ? to.had() : Carving.empty(to.thin())).with(to.places()::get, look(with).rotate(Turns.back(to.facing())));
    }

    /** Whether nothing stands where the block would grow, become {@code now}. */
    static boolean room(Level level, Places to, Carving now) {
        return level.isUnobstructed(state(to.facing(), now), to.pos(), CollisionContext.empty());
    }

    /** What a block of {@code carving} is in the world: the plain block once it is whole. */
    private static BlockState state(Direction facing, Carving carving) {
        return carving.whole().map(whole -> whole.rotate(Turns.to(facing)))
                .orElseGet(() -> CarvedBlock.of(ModBlocks.CARVED_BLOCK.get().defaultBlockState().setValue(CarvedBlock.FACING, facing), carving));
    }

    /** Makes the block at {@code of} one of these pieces; with none left it is gone. */
    private static boolean set(ServerLevel level, ServerPlayer player, Places of, Carving now) {
        BlockPos pos = of.pos();
        if (now.count() == 0) {
            level.removeBlock(pos, false);
            level.gameEvent(player, GameEvent.BLOCK_DESTROY, pos);
            return true;
        }
        BlockState state = state(of.facing(), now);
        if (level.getBlockState(pos) != state && !level.setBlock(pos, state, Block.UPDATE_ALL)) {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof CarvedBlockEntity carved) {
            carved.carve(now);
        }
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, state));
        return true;
    }
}
