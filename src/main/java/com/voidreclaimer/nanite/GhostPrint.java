package com.voidreclaimer.nanite;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.monolith.MonolithShape;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.monolith.Raised;
import com.voidreclaimer.registry.ModSounds;
import com.voidreclaimer.replicator.Replicator;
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
     * Whether a right-click on {@code state} at {@code pos}, near {@code ghost}, uses the block rather than printing (i016): a block entity (a
     * chest, the Monolith itself), or a block with a use of its own (a lever, a door, a button, the top of a Helm) unless it stands in one of
     * the ghost's own cells, as a stone already printed does, which a click prints on. A block that only takes certain items counts too: a click
     * elsewhere still prints. A menu with neither is the client's own check ({@code ClientNaniteController}).
     */
    public static boolean usedByHand(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state, @Nullable BlockEntity ghost) {
        if (state.hasBlockEntity()) {
            return true;
        }
        if (ghost instanceof Raised raised && Monoliths.shape(level, raised.shapeKey()).holds(pos.subtract(ghost.getBlockPos()))) {
            return false;
        }
        return HAS_USE.get(state.getBlock().getClass());
    }

    /** The nearest ghost within {@code player}'s reach, or null. Both sides ask: the client, so a right-click goes to the Swarm and places nothing by hand. */
    @Nullable
    public static BlockEntity near(Player player) {
        Level level = player.level();
        ChunkPos here = player.chunkPosition();
        BlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int x = here.x - CHUNKS; x <= here.x + CHUNKS; x++) {
            for (int z = here.z - CHUNKS; z <= here.z + CHUNKS; z++) {
                if (level.hasChunk(x, z)) {
                    for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values()) {
                        if (entity instanceof Raised ghost && !ghost.raised() && inReach(player, entity.getBlockPos(), Monoliths.shape(level, ghost.shapeKey()))) {
                            double distance = entity.getBlockPos().distToCenterSqr(player.getEyePosition());
                            if (distance < nearestDistance) {
                                nearest = entity;
                                nearestDistance = distance;
                            }
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean inReach(Player player, BlockPos pos, MonolithShape shape) {
        double reach = Config.PRINT_REACH.get();
        Vec3 eyes = player.getEyePosition();
        double across = Math.max(0.0, Math.max(Math.abs(eyes.x - pos.getX() - 0.5), Math.abs(eyes.z - pos.getZ() - 0.5)) - shape.half());
        double up = Math.max(0.0, Math.max(pos.getY() - eyes.y, eyes.y - pos.getY() - shape.height()));
        return across * across + up * up <= reach * reach;
    }

    /** One use of the Swarm near a ghost, or {@link Result#NO_GHOST}, when the Swarm should do what it usually does. */
    public static Result use(ServerPlayer player) {
        BlockEntity entity = near(player);
        if (!(entity instanceof Raised ghost)) {
            return Result.NO_GHOST;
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
        List<BlockPos> left = Monoliths.left(level, origin, ghost.shapeKey());
        List<AABB> body = BoxCollision.footprint(player).stream().map(BodyBoxes.Box::bounds).toList();
        int placed = 0;
        for (BlockPos cell : left) {
            Nanites.Source stone = stone(player, item);
            if (placed >= Config.PRINT_CELLS.get() || stone == null) {
                break;
            }
            BlockPos at = origin.offset(cell);
            if (level.hasChunkAt(at) && inReach(player, at) && !overBody(at, body) && place(player, item, stone, at)) {
                com.voidreclaimer.body.Modules.spend(player, Config.NANITE_ENERGY.get().floatValue());
                Replicator.countBlockPlaced(player);
                placed++;
            }
        }
        if (placed > 0) {
            level.playSound(null, player.blockPosition(), ModSounds.NANITE_BUILD.get(), SoundSource.PLAYERS, 0.6f, 1.2f);
        }
        if (left.size() > placed && stone(player, item) == null) {
            reply(player, "message.void_reclaimer.nanite.print_empty");
        } else if (placed == 0 && !left.isEmpty()) {
            Vec3 eyes = player.getEyePosition();
            Monoliths.blocked(level, origin, ghost.shapeKey()).stream().filter(at -> inReach(player, at)).min(Comparator.comparingDouble(at -> at.distToCenterSqr(eyes)))
                    .ifPresentOrElse(at -> reply(player, "message.void_reclaimer.nanite.print_blocked", at.getX(), at.getY(), at.getZ()),
                            () -> reply(player, "message.void_reclaimer.nanite.print_far"));
        }
        return placed > 0 ? Result.PRINTED : Result.NOTHING;
    }

    private static boolean inReach(ServerPlayer player, BlockPos at) {
        double reach = Config.PRINT_REACH.get();
        return at.distToCenterSqr(player.getEyePosition()) <= reach * reach;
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

    private static void reply(ServerPlayer player, String key, Object... values) {
        player.displayClientMessage(Component.translatable(key, values).withStyle(ChatFormatting.GRAY), true);
    }
}
