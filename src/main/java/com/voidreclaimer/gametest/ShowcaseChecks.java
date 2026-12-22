package com.voidreclaimer.gametest;

import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/**
 * What every showcase exhibit's GameTest checks, so a new exhibit is tested without anyone writing a test: it builds through the real
 * queue, its label and chest are up, every creative motor in it is stopped (the showcase is built idle), its own {@link Exhibit#check}
 * finds nothing wrong, and built again it is the same, with no second copy of any ship or entity.
 */
public final class ShowcaseChecks {
    /** Where GameTests build exhibits: far from the world's showcase, each test 2048 blocks from the last. */
    public static final int TEST_X = 400_000;
    public static final int TEST_STEP = 2048;

    private ShowcaseChecks() {}

    /** A GameTest for each exhibit {@code chosen} keeps, each in its own batch so one long build can't hold up another's clock. */
    public static List<TestFunction> tests(String structure, java.util.function.Predicate<Exhibit> chosen) {
        List<TestFunction> tests = new ArrayList<>();
        List<Exhibit> all = Showcase.all();
        for (int i = 0; i < all.size(); i++) {
            Exhibit exhibit = all.get(i);
            if (!chosen.test(exhibit)) {
                continue;
            }
            ShowcaseGrid grid = new ShowcaseGrid(new BlockPos(TEST_X + TEST_STEP * i, 600, 0));
            tests.add(new TestFunction("showcase_" + exhibit.id(), "showcase_" + exhibit.id(), structure, Math.min(900, exhibit.testTicks() * 2 + 100), 0L, true,
                    helper -> check(helper, exhibit, grid)));
        }
        return tests;
    }

    /** Builds {@code exhibit} on {@code grid}, checks it, builds it again and checks it is the same. */
    public static void check(GameTestHelper helper, Exhibit exhibit, ShowcaseGrid grid) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Site site = Showcase.site(space.getServer(), exhibit, grid, null, Set.of());
        helper.assertTrue(site != null, "no level for " + exhibit.id());
        build(helper, site, first -> {
            List<String> problems = problems(site);
            helper.assertTrue(problems.isEmpty(), exhibit.id() + " built wrong: " + problems);
            String once = census(site);
            java.util.Map<BlockPos, String> firstBlocks = blocks(site);
            build(helper, site, second -> {
                String twice = census(site);
                // Its ships go before the last check, failed or not: left loaded, they stayed listed after the batch (VR_LEFT_SHIPS).
                removeShips(site);
                helper.assertTrue(twice.equals(once), exhibit.id() + " built again is not the same:\n" + once + "\n" + twice + "\n" + differences(firstBlocks, blocks(site)));
                helper.succeed();
            });
        });
    }

    /** Builds {@code site}'s exhibit through the real queue and calls {@code then} with what the builder said once it is done. */
    public static void build(GameTestHelper helper, Site site, Consumer<String> then) {
        // The site's chunks, and the ring that lets them tick entities, are loaded here and now, on this thread. Left to the builder's
        // wait they load off-thread in wall time while the GameTest server runs its ticks back to back: on the GitHub runner two exhibits
        // spent their whole 400 ticks (147 and 333 ms) waiting (showcase_blocks_machines, showcase_shell_titan as it was, run 48378847356).
        net.minecraft.world.level.levelgen.structure.BoundingBox box = site.bounds();
        int ring = site.exhibit().needsEntities() ? 2 : 0;
        for (int x = (box.minX() >> 4) - ring; x <= (box.maxX() >> 4) + ring; x++) {
            for (int z = (box.minZ() >> 4) - ring; z <= (box.maxZ() >> 4) + ring; z++) {
                site.level().getChunk(x, z);
            }
        }
        AtomicReference<String> result = new AtomicReference<>();
        ShowcaseBuilder.build(site, text -> {
            if (text.startsWith("Built ") || text.startsWith("Could not build ")) {
                result.set(text);
            }
        });
        wait(helper, result, site.exhibit().testTicks(), then);
    }

    private static void wait(GameTestHelper helper, AtomicReference<String> result, int left, Consumer<String> then) {
        String said = result.get();
        if (said != null) {
            helper.assertTrue(said.startsWith("Built "), said);
            then.accept(said);
        } else if (left <= 0) {
            helper.fail("the showcase never finished building: still on " + ShowcaseBuilder.queue().working());
        } else {
            helper.runAfterDelay(1, () -> wait(helper, result, left - 1, then));
        }
    }

    /** What is wrong with a built exhibit. */
    public static List<String> problems(Site site) {
        Exhibit exhibit = site.exhibit();
        List<String> problems = new ArrayList<>(exhibit.check(site));
        ServerLevel level = site.level();
        if (!exhibit.label().isEmpty()) {
            if (!(level.getBlockEntity(site.labelPos().above()) instanceof HoloProjectorBlockEntity holo) || holo.display().lines().isEmpty()) {
                problems.add("no label at " + site.labelPos().above());
            }
        }
        List<ItemStack> supplies = exhibit.supplies(level).stream().filter(stack -> !stack.isEmpty()).toList();
        if (!supplies.isEmpty()) {
            if (!(level.getBlockEntity(site.chestPos().above()) instanceof ChestBlockEntity chest) || !ItemStack.isSameItem(chest.getItem(0), supplies.get(0))) {
                problems.add("no supply chest with " + supplies.get(0) + " at " + site.chestPos().above());
            }
        }
        BlockPos.betweenClosed(corner(site.bounds(), true), corner(site.bounds(), false)).forEach(at -> {
            if (level.getBlockEntity(at) instanceof CreativeMotorBlockEntity motor && motor.generatedSpeed.getValue() != 0) {
                problems.add("a creative motor runs at " + at.toShortString() + ": the showcase is built idle");
            }
        });
        return problems;
    }

    /** Removes the ships {@code site}'s exhibit built (named with its id after {@link ShowcaseBuilder#SHIP_PREFIX}), so none is left loaded after its batch. */
    public static void removeShips(Site site) {
        SubLevelContainer container = SubLevelContainer.getContainer(site.level());
        if (container == null) {
            return;
        }
        for (Object any : new ArrayList<>(container.getAllSubLevels())) {
            if (any instanceof ServerSubLevel ship && !ship.isRemoved() && ship.getName() != null
                    && ship.getName().startsWith(ShowcaseBuilder.SHIP_PREFIX + site.exhibit().id())) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
    }

    /** What an exhibit left in the world: its blocks, its tagged entities by kind, its ships. */
    public static String census(Site site) {
        ServerLevel level = site.level();
        BoundingBox box = site.bounds();
        long blocks = BlockPos.betweenClosedStream(corner(box, true), corner(box, false)).filter(at -> !level.getBlockState(at).isAir()).count();
        List<String> entities = level.getEntitiesOfClass(Entity.class, AABB.of(box).inflate(2), e -> e.getTags().contains(Plan.TAG)).stream()
                .map(e -> e.getType().toShortString()).sorted().toList();
        List<String> ships = new ArrayList<>();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (Object any : container.getAllSubLevels()) {
                if (any instanceof ServerSubLevel ship && !ship.isRemoved() && ship.getName() != null
                        && ship.getName().startsWith(ShowcaseBuilder.SHIP_PREFIX + site.exhibit().id())) {
                    ships.add(ship.getName());
                }
            }
        }
        ships.sort(String::compareTo);
        return "blocks " + blocks + ", entities " + entities + ", ships " + ships;
    }

    /** Every block in the exhibit's bounds that is not air, by place: so a rebuild that differs can say where and how. */
    static java.util.Map<BlockPos, String> blocks(Site site) {
        ServerLevel level = site.level();
        BoundingBox box = site.bounds();
        java.util.Map<BlockPos, String> out = new java.util.HashMap<>();
        BlockPos.betweenClosedStream(corner(box, true), corner(box, false)).forEach(at -> {
            var state = level.getBlockState(at);
            if (!state.isAir()) {
                out.put(at.immutable(), state.toString());
            }
        });
        return out;
    }

    /** The first few places where two builds' blocks differ. */
    static String differences(java.util.Map<BlockPos, String> first, java.util.Map<BlockPos, String> second) {
        List<String> out = new ArrayList<>();
        java.util.Set<BlockPos> places = new java.util.TreeSet<>(java.util.Comparator.comparingLong(BlockPos::asLong));
        places.addAll(first.keySet());
        places.addAll(second.keySet());
        for (BlockPos at : places) {
            String was = first.getOrDefault(at, "air");
            String now = second.getOrDefault(at, "air");
            if (!was.equals(now)) {
                out.add(at.toShortString() + ": " + was + " then " + now);
                if (out.size() >= 6) {
                    break;
                }
            }
        }
        return "differences: " + out;
    }

    private static BlockPos corner(BoundingBox box, boolean min) {
        return min ? new BlockPos(box.minX(), box.minY(), box.minZ()) : new BlockPos(box.maxX(), box.maxY(), box.maxZ());
    }
}
