package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.body.ModuleKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * What a core swap leaves of the old body ({@link BodyRules#leftParts}, the Mech step's old Drone shell, row n1207a-drone-after): every
 * part of the old body is either kept by the new one or left behind where it was, never both and never neither. Vanilla items stand in
 * for parts: {@code leftParts} reads only the stacks.
 */
class OldDronePartsTest {
    private static final BodyData.Mount HULL_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 0);
    private static final BodyData.Mount TORSO_CORE = new BodyData.Mount("torso", ModuleKind.CORE, 0);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static BodyData body(String core, Map<String, ItemStack> sections, Map<BodyData.Mount, ItemStack> modules) {
        return new BodyData(core, sections, modules, 0, Cosmetics.DEFAULT, List.of());
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    /** A Drone: a hull with a core module, four arms with a thruster each, and a dome with a sensor. */
    private static BodyData drone() {
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        sections.put("hull", stack(Items.DIAMOND, 1));
        modules.put(HULL_CORE, stack(Items.GOLD_INGOT, 1));
        for (int i = 1; i <= 4; i++) {
            sections.put("arm_" + i, stack(Items.STICK, i));
            modules.put(new BodyData.Mount("arm_" + i, ModuleKind.THRUSTER, 0), stack(Items.FEATHER, i));
        }
        sections.put("dome", stack(Items.GLASS, 1));
        modules.put(new BodyData.Mount("dome", ModuleKind.SENSOR, 0), stack(Items.COMPASS, 1));
        return body("hull", sections, modules);
    }

    /** Counts {@code body}'s parts by item and count, so a part can be told apart from another of the same item. */
    private static Map<String, Integer> parts(BodyData body) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        body.sections().values().forEach(stack -> counts.merge(stack.toString(), 1, Integer::sum));
        body.modules().values().forEach(stack -> counts.merge(stack.toString(), 1, Integer::sum));
        return counts;
    }

    /** Every part of {@code old} is in exactly one of {@code next} and {@code left}; the new core section is {@code next}'s alone. */
    private static void assertConserved(BodyData old, BodyData next, BodyData left, ItemStack newCore) {
        Map<String, Integer> both = parts(next);
        both.merge(newCore.toString(), -1, Integer::sum);
        parts(left).forEach((part, n) -> both.merge(part, n, Integer::sum));
        both.values().removeIf(n -> n == 0);
        assertEquals(parts(old), both, "the old body's parts are not the new body's and the left-behind ones, once each");
    }

    @Test
    void theMechStepLeavesEveryDronePartButTheCoreModuleTheMechKeeps() {
        BodyData old = drone();
        ItemStack torso = stack(Items.IRON_BLOCK, 1);
        BodyData next = body("torso", Map.of("torso", torso), Map.of(TORSO_CORE, stack(Items.GOLD_INGOT, 1)));
        BodyData left = BodyRules.leftParts(old, next);
        assertEquals("hull", left.coreSocket(), "the left body's core socket");
        assertEquals(old.sections().keySet(), left.sections().keySet(), "the old Drone's sections should all stay together");
        old.sections().forEach((socket, stack) -> assertTrue(ItemStack.matches(stack, left.section(socket)), socket + " is not where it was"));
        assertTrue(left.module(HULL_CORE).isEmpty(), "the core module the Mech kept is also left behind");
        assertEquals(old.modules().size() - 1, left.modules().size(), "the left modules: " + left.modules());
        old.modules().forEach((mount, stack) -> assertTrue(mount.equals(HULL_CORE) || ItemStack.matches(stack, left.module(mount)),
                mount + " is not where it was"));
        assertConserved(old, next, left, torso);
    }

    @Test
    void aCoreModuleTheNewCoreDidNotTakeStaysOnTheOldHull() {
        BodyData old = drone();
        ItemStack torso = stack(Items.IRON_BLOCK, 1);
        BodyData next = body("torso", Map.of("torso", torso), Map.of());
        BodyData left = BodyRules.leftParts(old, next);
        assertTrue(ItemStack.matches(old.module(HULL_CORE), left.module(HULL_CORE)), "the core module the new core didn't take is lost");
        assertConserved(old, next, left, torso);
    }

    @Test
    void aSectionAndModuleTheNewBodyKeptAreNotLeftBehind() {
        BodyData old = drone();
        ItemStack torso = stack(Items.IRON_BLOCK, 1);
        BodyData.Mount thruster = new BodyData.Mount("arm_2", ModuleKind.THRUSTER, 0);
        BodyData next = body("torso", Map.of("torso", torso, "arm_2", stack(Items.STICK, 2)),
                Map.of(TORSO_CORE, stack(Items.GOLD_INGOT, 1), thruster, stack(Items.FEATHER, 2)));
        BodyData left = BodyRules.leftParts(old, next);
        assertTrue(left.section("arm_2").isEmpty() && left.module(thruster).isEmpty(), "a kept arm is also left behind: " + left.sections());
        assertConserved(old, next, left, torso);
    }

    /**
     * The new core goes on a socket the old body had a section on, and the old core's thruster, the same as that section's, moves onto it:
     * the displaced section's own thruster still leaves with it, though the new body holds a thruster just like it on that mount.
     */
    @Test
    void aDisplacedSectionTakesItsModulesThoughTheNewCoreHoldsTheSame() {
        BodyData.Mount hullThruster = new BodyData.Mount("hull", ModuleKind.THRUSTER, 0);
        BodyData.Mount torsoThruster = new BodyData.Mount("torso", ModuleKind.THRUSTER, 0);
        Map<String, ItemStack> sections = new LinkedHashMap<>();
        sections.put("hull", stack(Items.DIAMOND, 1));
        sections.put("torso", stack(Items.STICK, 1));
        Map<BodyData.Mount, ItemStack> modules = new LinkedHashMap<>();
        modules.put(hullThruster, stack(Items.FEATHER, 1));
        modules.put(torsoThruster, stack(Items.FEATHER, 1));
        BodyData old = body("hull", sections, modules);
        ItemStack torso = stack(Items.IRON_BLOCK, 1);
        BodyData next = body("torso", Map.of("torso", torso), Map.of(torsoThruster, stack(Items.FEATHER, 1)));
        BodyData left = BodyRules.leftParts(old, next);
        assertTrue(left.module(hullThruster).isEmpty(), "the thruster the new core took is also left behind");
        assertTrue(ItemStack.matches(stack(Items.FEATHER, 1), left.module(torsoThruster)), "the displaced section's thruster is lost");
        assertConserved(old, next, left, torso);
    }
}
