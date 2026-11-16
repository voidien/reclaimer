package com.voidreclaimer.debug.showcase.factory;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Showcase;
import com.voidreclaimer.debug.showcase.ShowcaseBuilder;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Each factory exhibit works once a visitor starts it: built through the real showcase builder, its motors scrolled up as its label
 * says, fed where its label says to feed it (a chest, a Depot, a tank, a Deployer's hand), until it makes what it should. The generated
 * {@code showcase_<id>} tests prove it is built idle and the same every time; these prove the idle machine is one that runs. Run them
 * with {@code tools/gametest.sh main FactoryRun}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
public final class FactoryRunGameTests {
    /** Far from the generated tests' grids, which run along z 0. */
    private static final ShowcaseGrid GRID = new ShowcaseGrid(new BlockPos(400_000, 600, 40_000));
    private static final int BUILD_TICKS = 400;

    private FactoryRunGameTests() {}

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        List<TestFunction> tests = new ArrayList<>();
        for (FactoryRuns.Run run : FactoryRuns.runs()) {
            String name = "factory_run_" + run.id();
            tests.add(new TestFunction(name, name, VoidReclaimer.MOD_ID + ":empty", BUILD_TICKS + run.limit() + 100, 0L, true, helper -> run(helper, run)));
        }
        return tests;
    }

    private static void run(GameTestHelper helper, FactoryRuns.Run run) {
        ServerLevel level = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        Exhibit exhibit = FactoryWing.exhibits().stream().filter(e -> e.id().equals(run.id())).findFirst().orElseThrow();
        Site site = Showcase.site(level.getServer(), exhibit, GRID, null, Set.of());
        BoundingBox box = site.bounds();
        hold(level, box, true);
        AtomicReference<String> built = new AtomicReference<>();
        ShowcaseBuilder.build(site, text -> {
            if (text.startsWith("Built ") || text.startsWith("Could not build ")) {
                built.set(text);
            }
        });
        waitFor(helper, () -> built.get(), BUILD_TICKS, () -> "the build", said -> {
            helper.assertTrue(said.startsWith("Built "), said);
            // A second for belts to find their controller and wheels their gap, as a visitor takes longer than that to get there.
            helper.runAfterDelay(20, () -> {
            // As showcase run starts a built one.
            FactoryRuns.Outcome begun = FactoryRuns.begin(site);
            helper.assertTrue(begun.started(), begun.text());
            boolean[] placed = {begun.placed()};
            waitFor(helper, () -> {
                if (!placed[0]) {
                    placed[0] = run.place().test(site);
                    return null;
                }
                return run.made().apply(site);
            }, run.limit(), () -> run.id() + " making something (" + state(site) + ")", made -> {
                helper.assertTrue(made.isEmpty(), run.id() + ": " + made);
                // Left idle, as it was built: a machine still turning in the run's world would go on working for later tests.
                FactoryRuns.scroll(site, Map.of(), 0);
                hold(level, box, false);
                helper.succeed();
            });
            });
        });
    }

    private static void waitFor(GameTestHelper helper, java.util.function.Supplier<String> result, int left, java.util.function.Supplier<String> what, Consumer<String> then) {
        String said = result.get();
        if (said != null) {
            then.accept(said);
        } else if (left <= 0) {
            helper.fail("gave up waiting for " + what.get());
        } else {
            helper.runAfterDelay(1, () -> waitFor(helper, result, left - 1, what, then));
        }
    }

    /** What the machines in the room are doing, for a failure: each one's speed, and what each block that holds things holds. */
    private static String state(Site site) {
        List<String> seen = new ArrayList<>();
        BoundingBox box = site.bounds();
        BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()).forEach(at -> {
            var entity = level(site).getBlockEntity(at);
            if (entity == null || seen.size() >= 24) {
                return;
            }
            String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level(site).getBlockState(at).getBlock()).getPath() + " "
                    + at.subtract(site.at(FactoryExhibit.CORNER)).toShortString();
            List<String> facts = new ArrayList<>();
            if (entity instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity kinetic) {
                facts.add(kinetic.getSpeed() + " rpm");
            }
            if (entity instanceof com.simibubi.create.content.kinetics.belt.BeltBlockEntity belt && belt.isController()) {
                belt.getInventory().getTransportedItems().forEach(item -> facts.add(item.stack + " at " + item.beltPosition));
            }
            IItemHandler items = level(site).getCapability(Capabilities.ItemHandler.BLOCK, at.immutable(), null);
            if (items != null) {
                for (int slot = 0; slot < items.getSlots(); slot++) {
                    if (!items.getStackInSlot(slot).isEmpty()) {
                        facts.add(items.getStackInSlot(slot).toString());
                    }
                }
            }
            IFluidHandler fluids = level(site).getCapability(Capabilities.FluidHandler.BLOCK, at.immutable(), null);
            if (fluids != null) {
                for (int tank = 0; tank < fluids.getTanks(); tank++) {
                    if (!fluids.getFluidInTank(tank).isEmpty()) {
                        facts.add(fluids.getFluidInTank(tank).getAmount() + " " + fluids.getFluidInTank(tank).getFluid());
                    }
                }
            }
            var state = level(site).getBlockState(at);
            if (state.hasProperty(BlazeBurnerBlock.HEAT_LEVEL)) {
                facts.add("heat " + state.getValue(BlazeBurnerBlock.HEAT_LEVEL));
            }
            if (!facts.isEmpty()) {
                seen.add(name + ": " + String.join(" ", facts));
            }
        });
        level(site).getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, net.minecraft.world.phys.AABB.of(box).inflate(8))
                .forEach(item -> seen.add("loose " + item.getItem() + " at " + item.blockPosition().subtract(site.at(FactoryExhibit.CORNER)).toShortString()));
        BlockPos middle = site.at(FactoryExhibit.CORNER.offset(2, 1, 2));
        seen.add("ticking " + level(site).shouldTickBlocksAt(middle) + ", forced " + level(site).getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(middle))
                + ", time " + level(site).getGameTime());
        return String.join("; ", seen);
    }

    private static void hold(ServerLevel level, BoundingBox box, boolean held) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                level.setChunkForced(x, z, held);
            }
        }
    }

    private static ServerLevel level(Site site) {
        return site.level();
    }
}
