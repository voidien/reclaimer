package com.voidreclaimer.debug.showcase;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.debug.PonderStructures;
import com.voidreclaimer.debug.TestScenes;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * What an exhibit builds, step by step, written by {@link Exhibit#plan}: blocks, Ponder rigs, things placed as a player would, one-off
 * actions and assemblies, spawns and waits. Blocks go down a budget's worth a tick, in order; every action, assembly and spawn ends its
 * tick, so a ship is assembled only once its blocks are down and never in the same tick as another. Places are from the exhibit's anchor.
 */
public final class Plan {
    /** The tag on every entity the showcase spawns: a rebuild discards them. */
    public static final String TAG = "void_reclaimer.showcase";

    private final Site site;
    private final List<BuildQueue.Step> steps = new ArrayList<>();
    private final List<Placed> pending = new ArrayList<>();
    private boolean pendingQuiet;

    Plan(Site site) {
        this.site = site;
    }

    /** The steps written so far. */
    List<BuildQueue.Step> steps() {
        flush();
        return List.copyOf(steps);
    }

    /** Places blocks, with neighbour updates, so machines connect. */
    public Plan blocks(List<Placed> blocks) {
        queue(blocks, false);
        return this;
    }

    public Plan block(BlockPos rel, BlockState state) {
        return blocks(List.of(new Placed(rel, state)));
    }

    public Plan block(int x, int y, int z, BlockState state) {
        return block(new BlockPos(x, y, z), state);
    }

    /** Fills a box, both corners included, without neighbour updates: for floors, walls and frames. */
    public Plan fill(BlockPos from, BlockPos to, BlockState state) {
        List<Placed> blocks = new ArrayList<>();
        BlockPos.betweenClosed(from, to).forEach(at -> blocks.add(new Placed(at.immutable(), state)));
        queue(blocks, true);
        return this;
    }

    /**
     * The showcase's floor under the exhibit at y -1, {@code halfX} and {@code halfZ} out from the anchor: the arena's pale pattern with
     * a lamp every 8 blocks, so dark bodies and machines show.
     */
    public Plan floor(int halfX, int halfZ) {
        List<Placed> blocks = new ArrayList<>();
        for (int x = -halfX; x <= halfX; x++) {
            for (int z = -halfZ; z <= halfZ; z++) {
                blocks.add(new Placed(new BlockPos(x, -1, z), TestScenes.panel(x, z)));
            }
        }
        queue(blocks, true);
        return this;
    }

    /**
     * Places a Ponder structure ({@link PonderStructures}) with its lowest corner at {@code rel}, then stops every creative motor in it:
     * the showcase is built idle (the owner's answer), and a visitor scrolls a motor up to start it.
     */
    public Plan rig(String name, BlockPos rel) {
        List<Placed> blocks = new ArrayList<>();
        BlockPos size = PonderStructures.size(name);
        for (PonderStructures.Part part : PonderStructures.load(site.level(), name)) {
            blocks.add(new Placed(rel.offset(part.at()), part.state()));
        }
        queue(blocks, false);
        return then("stop the motors of " + name, at -> stopMotors(at, rel, rel.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1)));
    }

    /** Sets every creative motor from {@code from} to {@code to} to 0 RPM. */
    public static void stopMotors(Site site, BlockPos from, BlockPos to) {
        BlockPos.betweenClosed(site.at(from), site.at(to)).forEach(at -> {
            if (site.level().getBlockEntity(at) instanceof CreativeMotorBlockEntity motor) {
                motor.generatedSpeed.setValue(0);
            }
        });
    }

    /**
     * Places {@code stack} at {@code rel} as a player would, clicking the face {@code face} of the block beyond it: for a door, a Helm, a
     * hatch, anything a block item puts down in more than one block or turns as it is placed.
     */
    public Plan useItem(BlockPos rel, ItemStack stack, Direction face) {
        return then("place " + stack.getItem(), at -> {
            if (!(stack.getItem() instanceof BlockItem item)) {
                throw new IllegalStateException(stack + " is no block");
            }
            var player = FakePlayerFactory.getMinecraft(at.level());
            BlockPos target = at.at(rel);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            BlockPos against = target.relative(face.getOpposite());
            var hit = new BlockHitResult(Vec3.atCenterOf(target), face, against, false);
            item.place(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack.copy(), hit));
        });
    }

    /** One action, alone in its tick, once every step before it is done. */
    public Plan then(String what, Consumer<Site> action) {
        flush();
        steps.add(new Action(site, what, action));
        return this;
    }

    /**
     * Assembles the blocks touching {@code seed} into a Sable ship named {@code name}, alone in its tick and a tick after its blocks are
     * down. {@code check} gets the ship, to fill its tanks or remember it.
     */
    public Plan assemble(String name, BlockPos seed, int most, @Nullable Consumer<ServerSubLevel> check) {
        waitTicks(1);
        return then("assemble " + name, at -> {
            BlockPos pos = at.at(seed);
            var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, at.level(), most, null);
            ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(at.level(), pos, gathered.blocks(), gathered.boundingBox());
            if (ship == null) {
                throw new IllegalStateException("Sable did not assemble " + name + " at " + pos);
            }
            ship.setName(name);
            if (check != null) {
                check.accept(ship);
            }
        });
    }

    /** Spawns what {@code make} returns, tagged so the next build discards it; it may be null, as a shell that already stands. */
    public Plan spawn(String what, Function<Site, Entity> make) {
        return then("spawn " + what, at -> {
            Entity entity = make.apply(at);
            if (entity != null) {
                entity.addTag(TAG);
                if (!entity.isAddedToLevel()) {
                    at.level().addFreshEntity(entity);
                }
            }
        });
    }

    public Plan waitTicks(int ticks) {
        flush();
        steps.add(BuildQueue.waitTicks(ticks));
        return this;
    }

    /**
     * Waits until {@code done}, calling {@code everySecond} once a second meanwhile, for at most {@code most} ticks; then goes on and
     * says so, as a village that is still growing.
     */
    public Plan until(String what, Predicate<Site> done, Consumer<Site> everySecond, int most) {
        flush();
        steps.add(new Until(what, done, everySecond, most));
        return this;
    }

    private void queue(List<Placed> blocks, boolean quiet) {
        if (!pending.isEmpty() && pendingQuiet != quiet) {
            flush();
        }
        pendingQuiet = quiet;
        pending.addAll(blocks);
    }

    private void flush() {
        if (!pending.isEmpty()) {
            steps.add(new Blocks(site, List.copyOf(pending), pendingQuiet));
            pending.clear();
        }
    }

    /** Places blocks a budget's worth at a time, chunk by chunk. */
    private static final class Blocks implements BuildQueue.Step {
        private final Site site;
        private final List<Placed> blocks;
        private final int flags;
        private int next;

        Blocks(Site site, List<Placed> blocks, boolean quiet) {
            this.site = site;
            // Chunk by chunk, so a tick's work touches as few chunks as it can; the order within a chunk is kept.
            List<Placed> sorted = new ArrayList<>(blocks);
            sorted.sort(Comparator.comparingLong(placed -> chunkKey(site.at(placed.at()))));
            this.blocks = sorted;
            this.flags = quiet ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_ALL;
        }

        private static long chunkKey(BlockPos pos) {
            return net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        }

        @Override
        public BuildQueue.Result run(BuildQueue.Context context) {
            while (next < blocks.size()) {
                if (!context.left()) {
                    return BuildQueue.Result.MORE;
                }
                Placed placed = blocks.get(next++);
                BlockPos at = site.at(placed.at());
                site.level().setBlock(at, placed.state(), flags);
                if (placed.tag() != null) {
                    BlockEntity entity = site.level().getBlockEntity(at);
                    if (entity != null) {
                        entity.loadWithComponents(placed.tag(), site.level().registryAccess());
                        entity.setChanged();
                    }
                }
                context.spend(1);
            }
            return BuildQueue.Result.DONE;
        }

        @Override
        public String name() {
            return "place " + blocks.size() + " blocks";
        }
    }

    private record Action(Site site, String what, Consumer<Site> action) implements BuildQueue.Step {
        @Override
        public BuildQueue.Result run(BuildQueue.Context context) {
            action.accept(site);
            return BuildQueue.Result.END_TICK;
        }

        @Override
        public String name() {
            return what;
        }
    }

    private final class Until implements BuildQueue.Step {
        private final String what;
        private final Predicate<Site> done;
        private final Consumer<Site> everySecond;
        private final int most;
        private long started = Long.MIN_VALUE;

        Until(String what, Predicate<Site> done, Consumer<Site> everySecond, int most) {
            this.what = what;
            this.done = done;
            this.everySecond = everySecond;
            this.most = most;
        }

        @Override
        public BuildQueue.Result run(BuildQueue.Context context) {
            if (started == Long.MIN_VALUE) {
                started = context.gameTime();
            }
            if (done.test(site)) {
                return BuildQueue.Result.DONE;
            }
            long waited = context.gameTime() - started;
            if (waited >= most) {
                ShowcaseBuilder.say(site, site.exhibit().id() + ": gave up waiting for " + what + " after " + waited + " ticks");
                return BuildQueue.Result.DONE;
            }
            if (waited % 20 == 0) {
                everySecond.accept(site);
            }
            return BuildQueue.Result.WAIT;
        }

        @Override
        public String name() {
            return "until " + what;
        }
    }
}
