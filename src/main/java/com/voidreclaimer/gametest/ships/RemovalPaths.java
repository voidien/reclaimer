package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.station.StationAssembly;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One call that takes a block holding items through every way it can go (the owner's Build it, n1212c-idea-removal-paths-helper, from the
 * shields-on-remove review): a body's break, a world break, an explosion, {@code removeBlock}, salvage, and a trip aboard a station and down
 * again. After each, every item it was filled with is counted wherever it ended up (item entities near it, a player's inventory, the block
 * again, block items carrying it), and must be there exactly once; what a body broke or salvage took apart in zero-G must lie at rest
 * where the block stood (the owner's row n1125d). Each block's tests covered a few of these by hand.
 *
 * <p>A path that does not apply to a block is skipped by name with a reason ({@link Subject#skip}), never silently: skipping salvage of a
 * salvageable block, or running it on one that is not, fails; so does running the explosion on a block it cannot break. A toss the
 * at-rest check would fail, already a known issue, is named with its slug ({@link Subject#tossed}); the count still holds there.
 *
 * <p>Aeronautics suite only (the ship trip assembles a station). Call {@link #run} once the chunk at {@code pos} is loaded (inside
 * {@code TestAreas.inLoadedArea}); it passes the test when every path is done. The ship trip builds a Station Anchor one block below and
 * north of {@code pos} ({@code StationRigs.anchorStation}, which empties the cube of 10 blocks each way round it), so give the test its own X.
 */
public final class RemovalPaths {
    private RemovalPaths() {}

    /** The ways a block goes, run in this order. */
    public enum Path {
        /** {@code level.removeBlock}: another mod's or a command's removal, with no loot. */
        REMOVE_BLOCK,
        /** {@code level.destroyBlock(pos, true)}: a world break with loot and no breaker. */
        WORLD_BREAK,
        /** An explosion of power 4 (TNT) at the block's middle. */
        EXPLOSION,
        /** A survival body with the Matter Harvester active and the hand empty breaks it (in zero-G: its drops at rest). */
        PLAYER_BREAK,
        /** A survival body with the Salvage Tool active and the hand empty takes it apart (in zero-G: what it let go of at rest). */
        SALVAGE,
        /** Built onto a station's deck, assembled, then set down again: its items stay in it, none drop. */
        SHIP_TRIP
    }

    /**
     * A block to take through the paths: its name for messages, its state, and how to fill its block entity once placed. What the fill puts
     * there is read back from the block entity's saved data (every item stack in it), so the count needs no slot layout.
     */
    public static final class Subject {
        private final String name;
        private final Supplier<BlockState> state;
        private final Consumer<BlockEntity> fill;
        private final Map<Path, String> skipped = new EnumMap<>(Path.class);
        private final Map<Path, String> tossed = new EnumMap<>(Path.class);

        private Subject(String name, Supplier<BlockState> state, Consumer<BlockEntity> fill) {
            this.name = name;
            this.state = state;
            this.fill = fill;
        }

        public static Subject of(String name, Supplier<BlockState> state, Consumer<BlockEntity> fill) {
            return new Subject(name, state, fill);
        }

        /** Leaves {@code path} out, saying why; the run's log line names it. */
        public Subject skip(Path path, String why) {
            skipped.put(path, why);
            return this;
        }

        /**
         * Expects {@code path}'s drops tossed, for the known issue {@code slug}: they are still counted, and a run where all lie at rest
         * fails, so the fix drops this. A body's break or salvage only.
         */
        public Subject tossed(Path path, String slug) {
            if (path != Path.PLAYER_BREAK && path != Path.SALVAGE) {
                throw new IllegalArgumentException(path + " is not checked for a toss");
            }
            tossed.put(path, slug);
            return this;
        }
    }

    /** How far round the block (and round the plot, on the trip) item entities are counted. */
    private static final double AROUND = 12.0;

    /** Takes {@code subject} at {@code pos} in deep space through every path it does not skip, then passes the test. */
    public static void run(GameTestHelper helper, BlockPos pos, Subject subject) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        for (Path path : Path.values()) {
            if (path == Path.SHIP_TRIP) {
                break;
            }
            if (subject.skipped.containsKey(path)) {
                checkSkip(helper, subject, path);
                continue;
            }
            removed(helper, level, pos, subject, path);
        }
        if (subject.skipped.containsKey(Path.SHIP_TRIP)) {
            finish(helper, level, pos, subject);
        } else {
            shipTrip(helper, level, pos, subject);
        }
    }

    private static void checkSkip(GameTestHelper helper, Subject subject, Path path) {
        if (path == Path.SALVAGE) {
            helper.assertTrue(!subject.state.get().is(ModBlocks.SALVAGEABLE),
                    subject.name + ": salvage is skipped (" + subject.skipped.get(path) + "), but the block is salvageable: run it");
        }
    }

    /** One path that ends at once: fill the block, remove it that way, count. */
    private static void removed(GameTestHelper helper, ServerLevel level, BlockPos pos, Subject subject, Path path) {
        Map<String, Integer> expected = placeAndFill(helper, level, pos, subject);
        ServerPlayer player = null;
        try {
            switch (path) {
                case REMOVE_BLOCK -> level.removeBlock(pos, false);
                case WORLD_BREAK -> level.destroyBlock(pos, true);
                case EXPLOSION -> {
                    Vec3 middle = Vec3.atCenterOf(pos);
                    level.explode(null, middle.x, middle.y, middle.z, 4.0f, Level.ExplosionInteraction.TNT);
                    helper.assertTrue(!level.getBlockState(pos).is(subject.state.get().getBlock()),
                            subject.name + ": an explosion of power 4 did not break it: skip EXPLOSION by name");
                }
                case PLAYER_BREAK, SALVAGE -> {
                    boolean salvage = path == Path.SALVAGE;
                    helper.assertTrue(!salvage || subject.state.get().is(ModBlocks.SALVAGEABLE),
                            subject.name + ": not salvageable, so salvage takes nothing apart: skip SALVAGE by name");
                    player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
                    player.getInventory().clearContent();
                    TestPlayers.installModule(player, ModuleKind.TOOL, 0,
                            new ItemStack(salvage ? ModItems.SALVAGE_TOOL.get() : ModItems.MATTER_HARVESTER.get()));
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    // Salvage cancels the break it takes over, so destroyBlock can answer false: what counts is that the block is gone.
                    player.gameMode.destroyBlock(pos);
                }
                default -> throw new IllegalStateException(path.toString());
            }
            helper.assertTrue(!level.getBlockState(pos).is(subject.state.get().getBlock()), subject.name + ", " + path + ": the block is still there");
            Map<String, Map<String, Integer>> where = new LinkedHashMap<>();
            where.put("on the ground", tally(groundAround(level, pos), level.registryAccess(), expected));
            if (player != null) {
                List<ItemStack> held = new ArrayList<>();
                player.getInventory().items.forEach(held::add);
                where.put("in the inventory", tally(held, level.registryAccess(), expected));
            }
            if (level.getBlockEntity(pos) != null) {
                where.put("in the block", tally(level.getBlockEntity(pos), level.registryAccess(), expected));
            }
            assertOnce(helper, subject, path.toString(), expected, where);
            if (path == Path.PLAYER_BREAK || path == Path.SALVAGE) {
                Vec3 middle = Vec3.atCenterOf(pos);
                List<String> moving = new ArrayList<>();
                for (ItemEntity item : carrying(groundAround(level, pos), level.registryAccess(), expected)) {
                    if (item.getDeltaMovement().lengthSqr() > 1.0E-12 || item.getBoundingBox().getCenter().distanceTo(middle) > 0.5) {
                        moving.add(item.getItem() + " moving " + item.getDeltaMovement() + " at " + item.position());
                    }
                }
                String slug = subject.tossed.get(path);
                if (slug == null) {
                    helper.assertTrue(moving.isEmpty(), subject.name + ", " + path + ": in zero-G what it let go of was tossed, not left at rest where it stood: " + moving);
                } else {
                    // A known toss that is gone fails too, so the fix drops the tossed() and the known issue with it.
                    helper.assertTrue(!moving.isEmpty(), subject.name + ", " + path + ": everything lies at rest, so known issue " + slug
                            + " looks fixed here: drop its tossed()");
                }
            }
        } finally {
            groundAround(level, pos).forEach(Entity::discard);
            if (player != null) {
                TestPlayers.remove(player);
            }
        }
    }

    /** Built onto a station's deck, lifted, set down: the items stay in the block, once, and none drop. */
    private static void shipTrip(GameTestHelper helper, ServerLevel level, BlockPos pos, Subject subject) {
        MinecraftServer server = level.getServer();
        String name = "Removal " + pos.getX();
        BlockPos anchor = pos.below().north();
        List<Map<String, Integer>> expectedBox = new ArrayList<>();
        StationAssembly.Result result = StationRigs.anchorStation(server, level, anchor, name, StationRigs.DECK, (space, deck) -> {
            groundAround(space, pos).forEach(Entity::discard);
            expectedBox.add(placeAndFill(helper, space, deck.above(), subject));
        });
        helper.assertTrue(result == StationAssembly.Result.ASSEMBLED, subject.name + ", SHIP_TRIP: assembly said " + result);
        Map<String, Integer> expected = expectedBox.get(0);
        helper.runAfterDelay(5, () -> {
            List<BlockPos> aboard = new ArrayList<>();
            for (var ship : dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level).getAllSubLevels()) {
                if (!ship.isRemoved() && name.equals(ship.getName())) {
                    com.voidreclaimer.ship.Ships.blocksOf(level, ship).forEach(p -> aboard.add(p.immutable()));
                }
            }
            if (aboard.isEmpty()) {
                throw new net.minecraft.gametest.framework.GameTestAssertException(subject.name + ", SHIP_TRIP: no station named " + name);
            }
            BlockPos plot = aboard.get(0);
            Map<String, Map<String, Integer>> lifted = new LinkedHashMap<>();
            lifted.put("aboard", tallyBlocks(level, aboard, expected));
            lifted.put("on the ground", tally(groundAround(level, pos), level.registryAccess(), expected));
            lifted.put("by the plot", tally(groundAround(level, plot), level.registryAccess(), expected));
            boolean liftedOk = lifted.get("aboard").equals(expected);
            StationAssembly.Result down = liftedOk ? StationAssembly.disassemble(StationRigs.anchorOf(level, name)) : null;
            if (!liftedOk || down != StationAssembly.Result.DISASSEMBLED) {
                StationRigs.remove(server, level, anchor, name);
            }
            assertOnce(helper, subject, "SHIP_TRIP, aboard", expected, lifted);
            helper.assertTrue(lifted.get("aboard").equals(expected), subject.name + ", SHIP_TRIP: aboard, not all of it is in the blocks: " + lifted);
            helper.assertTrue(down == StationAssembly.Result.DISASSEMBLED, subject.name + ", SHIP_TRIP: setting down said " + down);
            helper.runAfterDelay(5, () -> {
                List<BlockPos> around = new ArrayList<>();
                BlockPos.betweenClosed(anchor.offset(-10, -10, -10), anchor.offset(10, 10, 10)).forEach(p -> around.add(p.immutable()));
                Map<String, Map<String, Integer>> setDown = new LinkedHashMap<>();
                setDown.put("in the blocks", tallyBlocks(level, around, expected));
                setDown.put("on the ground", tally(groundAround(level, pos), level.registryAccess(), expected));
                setDown.put("by the plot", tally(groundAround(level, plot), level.registryAccess(), expected));
                boolean back = around.stream().anyMatch(p -> level.getBlockState(p).is(subject.state.get().getBlock()));
                for (BlockPos p : around) {
                    if (level.getBlockEntity(p) instanceof Clearable clearable) {
                        clearable.clearContent();
                    }
                }
                AeronauticsGameTests.clearArea(server, level, anchor);
                groundAround(level, pos).forEach(Entity::discard);
                helper.assertTrue(back, subject.name + ", SHIP_TRIP: set down, the block is not back");
                assertOnce(helper, subject, "SHIP_TRIP, set down", expected, setDown);
                helper.assertTrue(setDown.get("in the blocks").equals(expected), subject.name + ", SHIP_TRIP: set down, not all of it is in the blocks: " + setDown);
                finish(helper, level, pos, subject);
            });
        });
    }

    private static void finish(GameTestHelper helper, ServerLevel level, BlockPos pos, Subject subject) {
        if (level.getBlockEntity(pos) instanceof Clearable clearable) {
            clearable.clearContent();
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        groundAround(level, pos).forEach(Entity::discard);
        if (!subject.skipped.isEmpty()) {
            VoidReclaimer.LOGGER.info("[removal paths] {}: skipped {}", subject.name, subject.skipped);
        }
        if (!subject.tossed.isEmpty()) {
            VoidReclaimer.LOGGER.info("[removal paths] {}: tossed, known issues {}", subject.name, subject.tossed);
        }
        helper.succeed();
    }

    /** Sets the block afresh at {@code pos} (air first, so no old contents stay), fills it, and reads back what it holds. */
    private static Map<String, Integer> placeAndFill(GameTestHelper helper, ServerLevel level, BlockPos pos, Subject subject) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        groundAround(level, pos).forEach(Entity::discard);
        level.setBlock(pos, subject.state.get(), 3);
        BlockEntity entity = level.getBlockEntity(pos);
        helper.assertTrue(entity != null, subject.name + ": no block entity at " + pos.toShortString());
        subject.fill.accept(entity);
        Map<String, Integer> held = new TreeMap<>();
        stacksIn(entity.saveWithoutMetadata(level.registryAccess()), held, null);
        helper.assertTrue(!held.isEmpty(), subject.name + ": the fill put nothing in it");
        return held;
    }

    private static void assertOnce(GameTestHelper helper, Subject subject, String path, Map<String, Integer> expected,
            Map<String, Map<String, Integer>> where) {
        Map<String, Integer> total = new TreeMap<>();
        expected.keySet().forEach(id -> total.put(id, 0));
        where.values().forEach(found -> found.forEach((id, count) -> total.merge(id, count, Integer::sum)));
        helper.assertTrue(total.equals(expected), subject.name + ", " + path + ": it held " + expected + ", found " + total + " (" + where + ")");
    }

    private static List<ItemEntity> groundAround(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(AROUND));
    }

    private static List<ItemEntity> carrying(List<ItemEntity> items, HolderLookup.Provider registries, Map<String, Integer> expected) {
        return items.stream().filter(item -> !tally(List.of(item.getItem()), registries, expected).values().stream().allMatch(c -> c == 0)).toList();
    }

    /** How many of each of {@code expected}'s items the item entities hold, inside the stacks they carry too. */
    private static Map<String, Integer> tally(List<ItemEntity> items, HolderLookup.Provider registries, Map<String, Integer> expected) {
        List<ItemStack> stacks = new ArrayList<>();
        items.forEach(item -> stacks.add(item.getItem()));
        return tally(stacks, registries, expected);
    }

    private static Map<String, Integer> tally(Iterable<ItemStack> stacks, HolderLookup.Provider registries, Map<String, Integer> expected) {
        Map<String, Integer> found = new TreeMap<>();
        expected.keySet().forEach(id -> found.put(id, 0));
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                stacksIn(stack.save(registries), found, expected);
            }
        }
        return found;
    }

    private static Map<String, Integer> tally(BlockEntity entity, HolderLookup.Provider registries, Map<String, Integer> expected) {
        Map<String, Integer> found = new TreeMap<>();
        expected.keySet().forEach(id -> found.put(id, 0));
        stacksIn(entity.saveWithoutMetadata(registries), found, expected);
        return found;
    }

    private static Map<String, Integer> tallyBlocks(ServerLevel level, List<BlockPos> places, Map<String, Integer> expected) {
        Map<String, Integer> found = new TreeMap<>();
        expected.keySet().forEach(id -> found.put(id, 0));
        for (BlockPos p : places) {
            BlockEntity entity = level.getBlockEntity(p);
            if (entity != null) {
                tally(entity, level.registryAccess(), expected).forEach((id, count) -> found.merge(id, count, Integer::sum));
            }
        }
        return found;
    }

    /**
     * Adds every item stack saved anywhere in {@code tag} (a compound with a string {@code id} and a number {@code count}) to {@code into},
     * nested ones too (a stack's components can carry stacks); only the ids in {@code only}, when given.
     */
    private static void stacksIn(Tag tag, Map<String, Integer> into, Map<String, Integer> only) {
        if (tag instanceof CompoundTag compound) {
            if (compound.contains("id", Tag.TAG_STRING) && compound.contains("count", Tag.TAG_ANY_NUMERIC)) {
                String id = compound.getString("id");
                if (only == null || only.containsKey(id)) {
                    into.merge(id, compound.getInt("count"), Integer::sum);
                }
            }
            for (String key : compound.getAllKeys()) {
                stacksIn(compound.get(key), into, only);
            }
        } else if (tag instanceof ListTag list) {
            list.forEach(element -> stacksIn(element, into, only));
        }
    }
}
