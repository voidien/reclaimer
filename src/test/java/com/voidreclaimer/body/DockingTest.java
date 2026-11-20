package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.SectionStats;
import com.voidreclaimer.api.body.SizeClass;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What works in a frame with a smaller body docked as its core (the Modular Body page, rows {@code n1119k-body-core} and
 * {@code n1119k-body-adds}): the docked body's core runs it and the frame's own cores idle; the docked body adds its sensors and utility
 * modules, and its thrusters, tools and storage do nothing; in a chain the innermost core runs them all. Vanilla items stand in for parts:
 * which works goes by the mount's kind, not the item.
 */
class DockingTest {
    private static BodyData DRONE;
    private static BodyData MECH;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        DRONE = body(Items.IRON_INGOT, Items.IRON_NUGGET, Items.IRON_BLOCK, Items.IRON_BARS, Items.IRON_DOOR, Items.IRON_HOE);
        MECH = body(Items.GOLD_INGOT, Items.GOLD_NUGGET, Items.GOLD_BLOCK, Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.GOLDEN_HOE);
    }

    /** One of each kind that matters on the "core" socket: a core, a thruster, storage, a sensor, a utility module and a tool. */
    private static BodyData body(Item core, Item thruster, Item storage, Item sensor, Item utility, Item tool) {
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        modules.put(mount(ModuleKind.CORE), new ItemStack(core));
        modules.put(mount(ModuleKind.THRUSTER), new ItemStack(thruster));
        modules.put(mount(ModuleKind.STORAGE), new ItemStack(storage));
        modules.put(mount(ModuleKind.SENSOR), new ItemStack(sensor));
        modules.put(mount(ModuleKind.UTILITY), new ItemStack(utility));
        modules.put(mount(ModuleKind.TOOL), new ItemStack(tool));
        return new BodyData("core", Map.of("core", new ItemStack(Items.STONE)), modules, 0, Cosmetics.DEFAULT, List.of());
    }

    private static BodyData.Mount mount(ModuleKind kind) {
        return new BodyData.Mount("core", kind, 0);
    }

    private static Set<Item> working(BodyData body) {
        return Docking.working(body).stream().map(fitted -> fitted.stack().getItem()).collect(Collectors.toSet());
    }

    @Test
    void withNothingDockedEveryModuleWorks() {
        assertEquals(DRONE.modules().size(), Docking.working(DRONE).size());
        assertTrue(Docking.working(DRONE).stream().allMatch(fitted -> fitted.owner() == DRONE), "a module's owner is another body");
        assertSame(DRONE, Docking.innermost(DRONE));
    }

    @Test
    void theDockedCoreRunsTheFrameAndAddsItsSensorsAndUtilityModules() {
        BodyData docked = MECH.withDocked(DRONE);
        assertEquals(Set.of(Items.GOLD_NUGGET, Items.GOLD_BLOCK, Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.GOLDEN_HOE,
                Items.IRON_INGOT, Items.IRON_BARS, Items.IRON_DOOR), working(docked),
                "not the frame's thrusters, storage, sensor, utility module and tool with the Drone's core, sensor and utility module");
        for (Docking.Fitted fitted : Docking.working(docked)) {
            boolean drones = fitted.stack().is(Items.IRON_INGOT) || fitted.stack().is(Items.IRON_BARS) || fitted.stack().is(Items.IRON_DOOR);
            assertSame(drones ? docked.docked() : docked, fitted.owner(), "a module's wear is read from another body: " + fitted.stack());
        }
        assertSame(DRONE, Docking.innermost(docked));

        assertTrue(docked.hasInstalled(ModuleKind.SENSOR, stack -> stack.is(Items.IRON_BARS)), "the Drone's sensor does not work docked");
        assertTrue(docked.hasInstalled(ModuleKind.CORE, stack -> stack.is(Items.IRON_INGOT)), "the Drone's core does not run the frame");
        assertFalse(docked.hasInstalled(ModuleKind.CORE, stack -> stack.is(Items.GOLD_INGOT)), "the frame's own core is not idle");
        assertFalse(docked.hasInstalled(ModuleKind.THRUSTER, stack -> stack.is(Items.IRON_NUGGET)), "the Drone's thruster works docked");
        assertFalse(docked.hasInstalled(ModuleKind.TOOL, stack -> stack.is(Items.IRON_HOE)), "the Drone's tool works docked");
        assertFalse(MECH.hasInstalled(ModuleKind.SENSOR, stack -> stack.is(Items.IRON_BARS)));
        assertTrue(MECH.hasInstalled(ModuleKind.CORE, stack -> stack.is(Items.GOLD_INGOT)), "the frame's core is idle with nothing docked");
    }

    @Test
    void inAChainTheInnermostCoreRunsThemAll() {
        BodyData frigate = body(Items.DIAMOND, Items.DIAMOND_BLOCK, Items.DIAMOND_ORE, Items.DIAMOND_AXE, Items.DIAMOND_SWORD, Items.DIAMOND_HOE)
                .withDocked(MECH.withDocked(DRONE));
        Set<Item> works = working(frigate);
        assertEquals(Set.of(Items.DIAMOND_BLOCK, Items.DIAMOND_ORE, Items.DIAMOND_AXE, Items.DIAMOND_SWORD, Items.DIAMOND_HOE,
                Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.IRON_INGOT, Items.IRON_BARS, Items.IRON_DOOR), works,
                "not the Frigate's own parts but its core, the Mech's sensor and utility module, and the Drone's core, sensor and utility module");
        assertSame(DRONE, Docking.innermost(frigate));
    }

    /** What a docked body adds to its frame's mass only: it is carried, so it weighs, and nothing else of it counts. */
    @Test
    void carriedMassWeighsAndAddsNothingElse() {
        SizeClass size = BuiltinBodies.SIZE_CLASSES.get(BuiltinBodies.DRONE_SIZE);
        List<BodyStatsMath.Installed<SectionStats>> sections = List.of(new BodyStatsMath.Installed<>(
                new SectionStats(ResourceLocation.fromNamespaceAndPath("test", "part"), 1, 0.2f, 1.6f, 12f, 0f, 1f, 1, 0f, 0f, 0f,
                        Map.of(ModuleKind.CORE, 1), Optional.empty()), 1f));
        List<BodyStatsMath.Installed<ModuleStats>> modules = List.of(new BodyStatsMath.Installed<>(
                ModuleStats.core(1, 0.2f, new ModuleStats.Core(100f, 1.0f)), 1f));
        BodyStats bare = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, size, sections, modules);
        BodyStats carrying = BodyStatsMath.computeWorn(BuiltinBodies.DRONE_SIZE, size, sections, modules, 0.6f);
        assertEquals(bare.mass() + 0.6f, carrying.mass(), 1e-6);
        assertEquals(bare.energyCapacity(), carrying.energyCapacity());
        assertEquals(bare.maxHealth(), carrying.maxHealth());
        assertEquals(bare.coreTier(), carrying.coreTier());
        assertTrue(carrying.flight().thrust() <= bare.flight().thrust(), "carrying more handles better");
    }
}
