package com.voidreclaimer.nanite;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Nanite Swarm printing a ghost: with one in reach, using the Swarm fills its next cells by itself, from the bottom up, from what the body
 * carries. There is nothing to aim. A structure the size of a pylon would otherwise be an hour of careful clicks, with no decisions in it.
 */
public final class GhostPrint {
    /** How many chunks out to look, which the reach and a pylon's width fit inside. */
    private static final int CHUNKS = 2;

    /** What a use of the Swarm did: no ghost to print, a ghost and nothing placed, or some of it printed. Only the last wears the tool. */
    public enum Result { NO_GHOST, NOTHING, PRINTED }

    private static final Class<?>[] USE_WITHOUT_ITEM = {net.minecraft.world.level.block.state.BlockState.class, Level.class, BlockPos.class, Player.class,
            BlockHitResult.class};
    private static final Class<?>[] USE_ITEM_ON = {ItemStack.class, net.minecraft.world.level.block.state.BlockState.class, Level.class, BlockPos.class,
            Player.class, InteractionHand.class, BlockHitResult.class};

    /**
     * Whether a block's class has a use of its own: it, or a class between it and {@link net.minecraft.world.level.block.Block}, overrides
     * {@code useWithoutItem} or {@code useItemOn}. Matched by parameter and return types, so it reads the same under any mappings. Found once a class.
     */
    private static final ClassValue<Boolean> HAS_USE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != net.minecraft.world.level.block.Block.class
                    && c != net.minecraft.world.level.block.state.BlockBehaviour.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Method method : c.getDeclaredMethods()) {
                    if (!method.isBridge() && !method.isSynthetic() && (isUse(method, net.minecraft.world.InteractionResult.class, USE_WITHOUT_ITEM)
                            || isUse(method, net.minecraft.world.ItemInteractionResult.class, USE_ITEM_ON))) {
                        return true;
                    }
                }
            }
            return false;
        }
    };

    private GhostPrint() {}

    private static boolean isUse(java.lang.reflect.Method method, Class<?> result, Class<?>[] parameters) {
        return method.getReturnType() == result && java.util.Arrays.equals(method.getParameterTypes(), parameters);
    }

    /**
     * Whether a right-click on {@code state} at {@code pos}, near {@code ghost}, uses the block rather than printing (i016): a block in
     * {@code #void_reclaimer:used_near_ghosts} always, one in {@code #void_reclaimer:printed_near_ghosts} never; otherwise a block entity (a
     * chest, the Monolith itself), or a block with a use of its own (a lever, a door, a button, the top of a Helm) unless it stands in one of
     * the ghost's own cells, as a stone already printed does, which a click prints on. A block that only takes certain items counts too: a click
     * elsewhere still prints. A menu with neither is {@link #clickPrints}'s.
     */
    public static boolean usedByHand(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @Nullable BlockEntity ghost) {
        if (state.is(ModBlocks.USED_NEAR_GHOSTS)) {
            return true;
        }
        if (state.is(ModBlocks.PRINTED_NEAR_GHOSTS)) {
            return false;
        }
        if (state.hasBlockEntity()) {
            return true;
        }
        if (ghost instanceof Raised raised && Monoliths.shape(level, raised.shapeKey()).holds(pos.subtract(ghost.getBlockPos()))) {
            return false;
        }
        return HAS_USE.get(state.getBlock().getClass());
    }

    /**
     * Whether a right-click with an empty hand on {@code state} at {@code pos} does something of the block's own: it has a use, opens a menu or is
     * named as used, or it has one of Create's filters or value boxes, whose clicks Create hears of before the block does. A block entity alone is
     * not a use here (a Data Core has none), as the Waker asks of the block it is held at. Nor is a click that takes a certain item, for a block in
     * {@code #void_reclaimer:used_with_items_only}.
     */
    public static boolean blockTakesUse(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return state.is(ModBlocks.USED_NEAR_GHOSTS) || !state.is(ModBlocks.USED_WITH_ITEMS_ONLY) && HAS_USE.get(state.getBlock().getClass()) || state.getMenuProvider(level, pos) != null
                || level.getBlockEntity(pos) instanceof SmartBlockEntity smart && smart.getAllBehaviours().stream().anyMatch(ValueSettingsBehaviour.class::isInstance);
    }

    /**
     * Whether an empty-handed right-click on {@code state} at {@code pos}, near {@code ghost}, prints rather than using the block: when
     * {@link #usedByHand} says it isn't used and it opens no menu, or when it is in {@code #void_reclaimer:printed_near_ghosts}, menu or not.
     * The client asks this as it decides where a click goes ({@code ClientNaniteController}).
     */
    public static boolean clickPrints(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @Nullable BlockEntity ghost) {
        if (usedByHand(level, pos, state, ghost)) {
            return false;
        }
        return state.is(ModBlocks.PRINTED_NEAR_GHOSTS) || state.getMenuProvider(level, pos) == null;
    }

    /**
     * The nearest ghost within {@code player}'s reach, or null: in the world around it, or aboard a ship near it, where the reach is measured in
     * the ship's own frame. Both sides ask: the client, so a right-click goes to the Swarm and places nothing by hand.
     */
    @Nullable
    public static BlockEntity near(Player player) {
        Level level = player.level();
        Vec3 eyes = player.getEyePosition();
        Nearest nearest = new Nearest();
        ChunkPos here = player.chunkPosition();
        for (int x = here.x - CHUNKS; x <= here.x + CHUNKS; x++) {
            for (int z = here.z - CHUNKS; z <= here.z + CHUNKS; z++) {
                if (level.hasChunk(x, z)) {
                    nearest.consider(level, level.getChunk(x, z).getBlockEntities().values(), at -> eyes);
                }
            }
        }
        // A ship's blocks are in its plot, far off in the same dimension, so a ghost aboard one is in none of the chunks around the player.
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(new AABB(eyes, eyes).inflate(CHUNKS * 16.0)))) {
            if (access instanceof SubLevel ship && !(ship instanceof ServerSubLevel server && server.isRemoved())) {
                Vec3 aboard = ship.logicalPose().transformPositionInverse(eyes);
                // On the server each ghost is measured as the ship lay in the tick that put the eyes nearest it (click rewind).
                java.util.function.Function<BlockPos, Vec3> eyesAt = ship instanceof ServerSubLevel serverShip
                        ? at -> com.voidreclaimer.ship.motion.ClickRewind.nearestEyes(serverShip, eyes, Vec3.atCenterOf(at)) : at -> aboard;
                for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
                    LevelChunk chunk = holder.getChunk();
                    if (chunk != null) {
                        nearest.consider(level, chunk.getBlockEntities().values(), eyesAt);
                    }
                }
            }
        }
        return nearest.entity;
    }

    /** The nearest unraised ghost in reach so far, measured from the eyes in each block entity's own frame. */
    private static final class Nearest {
        @Nullable
        BlockEntity entity;
        double distance = Double.MAX_VALUE;

        void consider(Level level, Iterable<BlockEntity> entities, java.util.function.Function<BlockPos, Vec3> eyesAt) {
            for (BlockEntity candidate : entities) {
                if (!(candidate instanceof Raised ghost) || ghost.raised()) {
                    continue;
                }
                Vec3 eyes = eyesAt.apply(candidate.getBlockPos());
                if (inReach(eyes, candidate.getBlockPos(), Monoliths.shape(level, ghost.shapeKey()))) {
                    double away = candidate.getBlockPos().distToCenterSqr(eyes);
                    if (away < distance) {
                        entity = candidate;
                        distance = away;
                    }
                }
            }
        }
    }

    private static boolean inReach(Vec3 eyes, BlockPos pos, MonolithShape shape) {
        double reach = Config.PRINT_REACH.get();
        double across = Math.max(0.0, Math.max(Math.abs(eyes.x - pos.getX() - 0.5), Math.abs(eyes.z - pos.getZ() - 0.5)) - shape.half());
        double up = Math.max(0.0, Math.max(pos.getY() - eyes.y, eyes.y - pos.getY() - shape.height()));
        return across * across + up * up <= reach * reach;
    }

    /**
     * {@code player}'s eyes in the frame of the block at {@code pos}: the ship's own when it is aboard one, else the world's. Null for a block
     * in a ship's plot with no ship there.
     */
    @Nullable
    public static Vec3 eyesFor(Player player, BlockPos pos) {
        Level level = player.level();
        SubLevel ship = Ships.shipAt(level, pos);
        if (ship instanceof ServerSubLevel server) {
            // As the ship lay in the tick that put the eyes nearest the ghost (click rewind): a print from off a fast ship.
            return com.voidreclaimer.ship.motion.ClickRewind.nearestEyes(server, player.getEyePosition(), Vec3.atCenterOf(pos));
        }
        if (ship != null) {
            return ship.logicalPose().transformPositionInverse(player.getEyePosition());
        }
        return Ships.inPlots(level, pos) ? null : player.getEyePosition();
    }

    /** The body's boxes in the frame of a ship's block at {@code pos} (each box's bounds, turned into the plot), or as they are in the world. */
    public static List<AABB> bodyFor(ServerPlayer player, BlockPos pos) {
        SubLevel ship = Ships.shipAt(player.level(), pos);
        List<AABB> out = new java.util.ArrayList<>();
        for (BodyBoxes.Box box : BoxCollision.footprint(player)) {
            if (ship == null) {
                out.add(box.bounds());
                continue;
            }
            AABB plot = null;
            for (Vec3 corner : BodyBoxes.corners(box)) {
                Vec3 local = ship.logicalPose().transformPositionInverse(corner);
                plot = plot == null ? new AABB(local, local) : plot.minmax(new AABB(local, local));
            }
            out.add(plot);
        }
        return out;
    }

    /**
     * One use of the Swarm near a ghost, or with none near, on a deployed schematic in reach ({@link SchematicPrint}); or {@link Result#NO_GHOST},
     * when the Swarm should do what it usually does.
     */
    public static Result use(ServerPlayer player) {
        BlockEntity entity = near(player);
        if (!(entity instanceof Raised ghost)) {
            return SchematicPrint.use(player);
        }
        ServerLevel level = player.serverLevel();
        BlockPos origin = entity.getBlockPos();
        if (!(Monoliths.fill(Monoliths.shape(level, ghost.shapeKey())).asItem() instanceof BlockItem item)) {
            return Result.NO_GHOST; // a datapack's block with no item can't be carried, so it can't be printed
        }
        if (!Energy.canPowerSystems(player)) {
            reply(player, "message.void_reclaimer.nanite.no_power");
            return Result.NOTHING;
        }
        Vec3 eyes = eyesFor(player, origin);
        if (eyes == null) {
            return Result.NO_GHOST;
        }
        List<BlockPos> left = Monoliths.left(level, origin, ghost.shapeKey());
        List<AABB> body = bodyFor(player, origin);
        int placed = 0;
        for (BlockPos cell : left) {
            Nanites.Source stone = stone(player, item);
            if (placed >= Config.PRINT_CELLS.get() || stone == null) {
                break;
            }
            BlockPos at = origin.offset(cell);
            if (level.hasChunkAt(at) && inReach(eyes, at) && !overBody(at, body) && place(player, item, stone, at)) {
                com.voidreclaimer.body.Modules.spend(player, Config.NANITE_ENERGY.get().floatValue());
                Replicator.countBlockPlaced(player);
                placed++;
            }
        }
        if (placed > 0) {
            level.playSound(null, player.blockPosition(), ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        if (left.size() > placed && stone(player, item) == null) {
            reply(player, "message.void_reclaimer.nanite.print_wants", new ItemStack(item).getHoverName());
        } else if (placed == 0 && !left.isEmpty()) {
            Monoliths.blocked(level, origin, ghost.shapeKey()).stream().filter(at -> inReach(eyes, at)).min(Comparator.comparingDouble(at -> at.distToCenterSqr(eyes)))
                    .ifPresentOrElse(at -> reply(player, "message.void_reclaimer.nanite.print_blocked", at.getX(), at.getY(), at.getZ()),
                            () -> reply(player, "message.void_reclaimer.nanite.print_far"));
        }
        return placed > 0 ? Result.PRINTED : Result.NOTHING;
    }

    /** Whether the cell at {@code at} is in reach of {@code eyes}, both in the ghost's own frame. */
    public static boolean inReach(Vec3 eyes, BlockPos at) {
        double reach = Config.PRINT_REACH.get();
        return at.distToCenterSqr(eyes) <= reach * reach;
    }

    /** Whether {@code at} is at or above the feet of a {@code body} standing in its column: printing it would close the body in, and it can wait until the body moves. */
    static boolean overBody(BlockPos at, List<AABB> body) {
        for (AABB box : body) {
            if (at.getY() >= Mth.floor(box.minY) && at.getX() >= Mth.floor(box.minX) && at.getX() <= Mth.floor(box.maxX)
                    && at.getZ() >= Mth.floor(box.minZ) && at.getZ() <= Mth.floor(box.maxZ)) {
                return true;
            }
        }
        return false;
    }

    /** Places as a hand would, so a body in the cell stops it. A wrong block in the cell stays. */
    private static boolean place(ServerPlayer player, BlockItem item, Nanites.Source stone, BlockPos at) {
        BlockPlaceContext context = new BlockPlaceContext(player.level(), player, stone.hand(), stone.stack(), new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        return player.level().getBlockState(at).canBeReplaced(context) && item.place(context).consumesAction();
    }

    /** What to print with: the offhand, or else the pack. A creative body has as many as it wants. */
    @Nullable
    private static Nanites.Source stone(ServerPlayer player, BlockItem item) {
        if (player.getOffhandItem().is(item)) {
            return new Nanites.Source(player.getOffhandItem(), InteractionHand.OFF_HAND);
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                return new Nanites.Source(stack, InteractionHand.MAIN_HAND);
            }
        }
        return player.getAbilities().instabuild ? new Nanites.Source(new ItemStack(item), InteractionHand.MAIN_HAND) : null;
    }

    static void reply(ServerPlayer player, String key, Object... values) {
        player.displayClientMessage(Component.translatable(key, values).withStyle(ChatFormatting.GRAY), true);
    }
}
