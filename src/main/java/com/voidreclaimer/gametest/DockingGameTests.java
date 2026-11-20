package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A body docked in a frame as its core, with the game's own parts (the Modular Body page, rows {@code n1119k-body-core} and
 * {@code n1119k-body-adds}; modular body PR 2a): its core runs the frame, so the tier and the energy store are its core's and not the
 * frame's; its sensors work; and all of it weighs.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DockingGameTests {
    private DockingGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void aDockedDronesCoreRunsTheMech(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        BodyData drone = Bodies.preset(BuiltinBodies.DRONE, true);
        BodyData.Mount core = drone.modules().keySet().stream().filter(mount -> mount.kind() == ModuleKind.CORE).findFirst().orElseThrow();
        drone = drone.withModule(core, new ItemStack(ModItems.CORE_MK3.get()));
        BodyData mech = Bodies.preset(BuiltinBodies.MECH);
        BodyStats droneStats = Bodies.preview(drone, access).stats();
        BodyStats mechStats = Bodies.preview(mech, access).stats();
        BodyStats docked = Bodies.preview(mech.withDocked(drone), access).stats();

        helper.assertTrue(mechStats.coreTier() == 2 && droneStats.coreTier() == 3, "the presets' cores are not Mk II and Mk III");
        helper.assertTrue(docked.coreTier() == 3, "the docked Drone's Mk III core does not set the tier: " + docked.coreTier());
        helper.assertTrue(docked.energyCapacity() == droneStats.energyCapacity(),
                "the energy store is not the Drone's core's alone: " + docked.energyCapacity() + " for " + droneStats.energyCapacity());
        helper.assertTrue(Math.abs(docked.mass() - (mechStats.mass() + droneStats.mass())) < 1.0E-4,
                "the docked Drone does not weigh what it does: " + docked.mass() + " for " + mechStats.mass() + " + " + droneStats.mass());
        helper.assertTrue(docked.maxHealth() == mechStats.maxHealth(), "the Drone's sections add health: " + docked.maxHealth());
        helper.assertTrue(docked.size().equals(mechStats.size()), "the frame is not a Mech's size");
        helper.assertTrue(!mech.hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.DUST_SENSOR_MODULES))
                        && mech.withDocked(drone).hasInstalled(ModuleKind.SENSOR, stack -> stack.is(ModTags.DUST_SENSOR_MODULES)),
                "the Drone's Dust Sensor does not work docked");
        helper.succeed();
    }
}
