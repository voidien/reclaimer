package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.FlightSettings;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModSounds;
import java.util.List;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** Phase 1 energy and Phase 2 flight, driven through real player ticks. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FlightGameTests {
    private static final int TICKS = 20;

    private FlightGameTests() {}

    /**
     * A body leaving a moving ship carries on at the ship's speed, as momentum. Sable keeps that speed apart from the body's own and fades it only
     * in vanilla travel, so left there it would push the body on for good, with the HUD at zero and the dampener out of reach.
     */
    @GameTest(template = "empty")
    public static void aShipsSpeedBecomesMomentumTheDampenerCanStop(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 22_500.5, 80, 0.5);
        try {
            setEnergy(player, 100f);
            Vector3d inherited = ((LivingEntityMovementExtension) player).sable$getInheritedVelocity();
            inherited.set(0.0, 0.0, 0.2);
            ThrusterFlight.travel(player);
            helper.assertTrue(inherited.lengthSquared() == 0.0, "the ship's speed stayed where the dampener cannot reach it: " + inherited);
            helper.assertTrue(player.getDeltaMovement().z > 0.1, "the ship's speed was lost, not kept: " + player.getDeltaMovement());
            for (int i = 0; i < 100; i++) {
                ThrusterFlight.travel(player);
            }
            helper.assertTrue(player.getDeltaMovement().length() < 0.001, "the dampener did not stop the body: " + player.getDeltaMovement());
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** {@code debug still} stops a player, remembers it is held, and lets it go again; with no word it flips. The hold itself is the client's. */
    @GameTest(template = "empty")
    public static void debugStillStopsAndHoldsAPlayer(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 199_500.5, 80, 0.5);
        try {
            var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
            player.setDeltaMovement(0.3, 0.0, 0.2);
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug still");
            helper.assertTrue(com.voidreclaimer.debug.DebugStill.isStill(player), "debug still did not hold the player");
            helper.assertTrue(player.getDeltaMovement().lengthSqr() == 0.0, "debug still left the player moving: " + player.getDeltaMovement());
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug still on");
            helper.assertTrue(com.voidreclaimer.debug.DebugStill.isStill(player), "debug still on let a held player go");
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug still");
            helper.assertTrue(!com.voidreclaimer.debug.DebugStill.isStill(player), "a second debug still did not let the player go");
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug still off");
            helper.assertTrue(!com.voidreclaimer.debug.DebugStill.isStill(player), "debug still off held the player");
            helper.succeed();
        } finally {
            com.voidreclaimer.debug.DebugStill.set(player, false);
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void sunlightChargesInOpenSpace(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 20_000.5, 80, 0.5);
        try {
            setEnergy(player, 50f);
            tick(player, TICKS);
            // Net +0.8/s in deep space: sun 1.5 x 2/3 minus idle drain 0.2.
            float energy = energy(player);
            helper.assertTrue(Math.abs(energy - 50.8f) < 0.05f, "expected ~50.8 after 1 s of sunlight, got " + energy);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void darknessDrainsAndThrustCostsEnergy(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos center = new BlockPos(21_000, 80, 0);
        // Forced: a chunk with no ticket can unload during the wait for the light, and the box with it.
        space.setChunkForced(center.getX() >> 4, center.getZ() >> 4, true);
        BlockPos.betweenClosed(center.offset(-2, -2, -2), center.offset(2, 3, 2))
                .forEach(pos -> space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3));
        BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 2, 1))
                .forEach(pos -> space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3));

        // Let the light engine catch up with the sealed box before measuring.
        helper.runAfterDelay(20, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
            try {
                setEnergy(player, 50f);
                tick(player, TICKS);
                float idle = 50f - energy(player);
                helper.assertTrue(Math.abs(idle - 0.2f) < 0.02f, "expected 0.2 idle drain in darkness, got " + idle);

                setEnergy(player, 50f);
                player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
                tick(player, TICKS);
                float thrusting = 50f - energy(player);
                helper.assertTrue(Math.abs(thrusting - 2.2f) < 0.05f, "expected 2.2 drain while thrusting, got " + thrusting);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
                space.setChunkForced(center.getX() >> 4, center.getZ() >> 4, false);
            }
        });
    }

    /**
     * Rolled, a body thrusts along the axes its screen shows (held bodies, plan step 2.10): rolled 90 degrees right, Space pushes toward the
     * body's old right and the strafe-right key toward its old down, through the real step.
     */
    @GameTest(template = "empty")
    public static void aRolledBodyThrustsAlongItsRolledAxes(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 66_500.5, 80, 0.5);
        try {
            player.setYRot(0f);
            player.setXRot(0f);
            FlightInput up = FlightInput.of(false, false, false, false, true, false);
            FlightInput right = FlightInput.of(false, false, false, true, false, false);
            Vec3 level = ThrusterFlight.step(player, Vec3.ZERO, up);
            helper.assertTrue(level.y > 0.0 && Math.abs(level.x) < 1.0e-6, "level, Space pushed " + level);
            // Looking south (+Z), the body's right is -X.
            player.setData(ModAttachments.FLIGHT_ROLL, 90f);
            Vec3 rolledUp = ThrusterFlight.step(player, Vec3.ZERO, up);
            Vec3 rolledRight = ThrusterFlight.step(player, Vec3.ZERO, right);
            helper.assertTrue(rolledUp.x < 0.0 && Math.abs(rolledUp.y) < 1.0e-6 && Math.abs(rolledUp.z) < 1.0e-6,
                    "rolled right, Space pushed " + rolledUp);
            helper.assertTrue(rolledRight.y < 0.0 && Math.abs(rolledRight.x) < 1.0e-6 && Math.abs(rolledRight.z) < 1.0e-6,
                    "rolled right, strafe right pushed " + rolledRight);
            helper.assertTrue(Math.abs(rolledUp.length() - level.length()) < 1.0e-6, "the roll changed the thrust's size: " + level + " to " + rolledUp);
            VoidReclaimer.LOGGER.info("ROLL thrust: level up {}, rolled up {}, rolled right {}", level, rolledUp, rolledRight);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Keys held before a dimension change may be let go during the load, and the client would never say so. */
    @GameTest(template = "empty")
    public static void aDimensionChangeForgetsTheKeysHeldBeforeIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 66_000.5, 80, 0.5);
        try {
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
            ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
            player.teleportTo(earth, 66_000.5, 200, 0.5, 0f, 0f);
            ServerPlayer now = helper.getLevel().getServer().getPlayerList().getPlayer(player.getUUID());
            helper.assertTrue(now != null && now.level() == earth, "the player did not arrive on Earth");
            helper.assertTrue(now.getData(ModAttachments.FLIGHT_INPUT).equals(FlightInput.NONE),
                    "the server still thinks keys are held: " + now.getData(ModAttachments.FLIGHT_INPUT));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void zeroEnergyEntersLowPower(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 22_000.5, 80, 0.5);
        try {
            setEnergy(player, 0.05f);
            List<Packet<?>> sounds = TestPlayers.recordPackets(player, ClientboundSoundPacket.class);
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false));
            tick(player, 2);
            EnergyData data = player.getData(ModAttachments.ENERGY);
            helper.assertTrue(data.lowPower(), "thrusting to zero did not enter low power: " + data);
            // A short warning as it goes in, once: staying in low power is quiet.
            tick(player, 20);
            long warnings = sounds.stream().filter(packet -> ((ClientboundSoundPacket) packet).getSound().value() == ModSounds.LOW_POWER.get()).count();
            helper.assertTrue(warnings == 1, "the low-power warning sounded " + warnings + " times");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Through a real body: with a key held the dampener takes the drift off the nose, and with it off the drift stays. */
    @GameTest(template = "empty")
    public static void aHeldKeyBrakesTheDriftOffTheNose(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 23_500.5, 80, 0.5);
        try {
            setEnergy(player, 50f);
            player.setYRot(0f);
            player.setXRot(0f);
            FlightInput forward = FlightInput.of(true, false, false, false, false, false);
            FlightStats stats = Handling.of(player);
            Vec3 drift = new Vec3(stats.maxSpeed() / 2.0, 0.0, 0.0);
            Vec3 trimmed = ThrusterFlight.step(player, drift, forward);
            FlightSettings settings = player.getData(ModAttachments.FLIGHT_SETTINGS);
            player.setData(ModAttachments.FLIGHT_SETTINGS, settings.withDampener(false));
            Vec3 free = ThrusterFlight.step(player, drift, forward);
            helper.assertTrue(free.x - trimmed.x > stats.brakeDeceleration() / 2.0, "the drift was not braked: " + trimmed + " and " + free);
            helper.assertTrue(trimmed.z > 0.0 && free.z > 0.0, "the thrust went: " + trimmed + " and " + free);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** {@code debug thrusters on|off} sets the thruster switch as X does, with no key: a Mech stops flying and flies again. */
    @GameTest(template = "empty")
    public static void debugThrustersSetsTheSwitch(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 24_700.5, 80, 0.5);
        try {
            setEnergy(player, 50f);
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
            var source = player.createCommandSourceStack().withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS).withSuppressedOutput();
            helper.assertTrue(ThrusterFlight.isActive(player), "a Mech in zero-G does not fly");
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug thrusters off");
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff() && !ThrusterFlight.isActive(player), "debug thrusters off left the Mech flying");
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug thrusters off");
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff(), "debug thrusters off twice switched them on: it sets, it does not toggle");
            player.server.getCommands().performPrefixedCommand(source, "void_reclaimer debug thrusters on");
            helper.assertTrue(!player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff() && ThrusterFlight.isActive(player), "debug thrusters on left the Mech walking");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * Adrift (the owner's ask of 2026-12-13, the view turned upright as the thrusters went off with no gravity to turn it): a body with
     * its thrusters switched off in zero-G keeps its own attitude, roll and all, as on thrusters; riding something, or switched off where
     * there is gravity (ruined Earth), it does not. Adrift, the walk keys push it nowhere; on Earth they still walk.
     */
    @GameTest(template = "empty")
    public static void aBodyAdriftWithItsThrustersOffKeepsItsAttitude(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 24_300.5, 80, 0.5);
        ServerPlayer earthling = TestPlayers.survivalOnRuinedEarth(helper, 24_300.5, 120, 0.5);
        net.minecraft.world.entity.vehicle.Boat boat = null;
        try {
            setEnergy(player, 50f);
            helper.assertTrue(ThrusterFlight.keepsAttitude(player) && !ThrusterFlight.adrift(player), "a body on thrusters does not keep its attitude, or counts as adrift");
            net.minecraft.world.phys.Vec3 keys = new net.minecraft.world.phys.Vec3(1, 0, 1);
            player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
            helper.assertTrue(!ThrusterFlight.isActive(player) && ThrusterFlight.adrift(player) && ThrusterFlight.keepsAttitude(player),
                    "a body with its thrusters off in zero-G is not adrift keeping its attitude");
            // Nor can it push itself about: vanilla's air control is not a thruster (the owner's question of 2026-12-13).
            helper.assertTrue(com.voidreclaimer.space.hold.Drift.ownPush(player, keys).equals(net.minecraft.world.phys.Vec3.ZERO),
                    "the walk keys push a body adrift by " + com.voidreclaimer.space.hold.Drift.ownPush(player, keys));
            boat = net.minecraft.world.entity.EntityType.BOAT.create(player.serverLevel());
            boat.moveTo(player.getX(), player.getY(), player.getZ());
            player.serverLevel().addFreshEntity(boat);
            helper.assertTrue(player.startRiding(boat, true), "the body would not get in the boat");
            helper.assertTrue(!ThrusterFlight.adrift(player) && !ThrusterFlight.keepsAttitude(player), "a body riding something counts as adrift");
            player.stopRiding();
            earthling.setData(ModAttachments.FLIGHT_SETTINGS, earthling.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
            helper.assertTrue(!ThrusterFlight.adrift(earthling) && !ThrusterFlight.keepsAttitude(earthling), "a body switched off on ruined Earth counts as adrift");
            helper.assertTrue(com.voidreclaimer.space.hold.Drift.ownPush(earthling, keys).equals(keys), "the walk keys no longer move a body on ruined Earth");
            helper.succeed();
        } finally {
            if (boat != null) {
                boat.discard();
            }
            TestPlayers.remove(player);
            TestPlayers.remove(earthling);
        }
    }

    /**
     * X on foot (the thruster switch, held bodies plan step 4.1): a Mech that switched its thrusters off does not fly in zero-G and cannot
     * engage them, and on again it flies; and so does a Drone, which then only drifts (every body has the switch, the owner's answer of
     * 2026-11-11).
     */
    @GameTest(template = "empty")
    public static void aMechAndADroneSwitchTheirThrustersOff(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 24_500.5, 80, 0.5);
        try {
            setEnergy(player, 50f);
            var toggle = new com.voidreclaimer.network.ToggleFlightSettingPayload(com.voidreclaimer.network.ToggleFlightSettingPayload.Setting.THRUSTERS);
            helper.assertTrue(ThrusterFlight.isActive(player), "a Drone in zero-G does not fly");
            com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff() && ThrusterFlight.switchedOff(player),
                    "X did not switch a Drone's thrusters off");
            helper.assertTrue(!ThrusterFlight.isActive(player), "a Drone with its thrusters off still flies");
            com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
            helper.assertTrue(ThrusterFlight.isActive(player), "a Drone with its thrusters back on does not fly");

            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH, true));
            helper.assertTrue(ThrusterFlight.isActive(player) && ThrusterFlight.engagedNext(player, false), "a Mech in zero-G does not fly");
            com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
            helper.assertTrue(player.getData(ModAttachments.FLIGHT_SETTINGS).thrustersOff(), "X did not switch the Mech's thrusters off");
            helper.assertTrue(!ThrusterFlight.isActive(player), "a Mech with its thrusters off still flies");
            helper.assertTrue(!ThrusterFlight.canEngage(player) && !ThrusterFlight.engagedNext(player, true), "Space engages thrusters that are switched off");
            com.voidreclaimer.network.ToggleFlightSettingPayload.toggle(player, toggle);
            helper.assertTrue(ThrusterFlight.isActive(player) && ThrusterFlight.engagedNext(player, false), "a Mech with its thrusters back on does not fly");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void legalFlightIsNeverCorrected(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 23_000.5, 80, 0.5);
        try {
            double step = Handling.of(player).maxSpeed();
            double x = player.getX();
            for (int i = 0; i < 100; i++) {
                x += step;
                player.setPos(x, player.getY(), player.getZ());
                player.doTick();
                helper.assertTrue(Math.abs(player.getX() - x) < 1.0E-6, "legal movement was corrected at tick " + i);
            }
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void speedHackIsPulledBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 24_000.5, 80, 0.5);
        try {
            // Twice the top speed for long enough to exceed the 1.5x tolerance over the 1 s window.
            double step = Handling.of(player).maxSpeed() * 2.0;
            double startX = player.getX();
            double x = startX;
            int correctedAt = -1;
            for (int i = 0; i < 60 && correctedAt < 0; i++) {
                x += step;
                player.setPos(x, player.getY(), player.getZ());
                player.doTick();
                if (Math.abs(player.getX() - x) > 1.0E-6) {
                    correctedAt = i;
                }
            }
            helper.assertTrue(correctedAt >= 0, "speed hack was never corrected");
            helper.assertTrue(player.getX() < x - 10, "player was not pulled back: x=" + player.getX() + " hack x=" + x);
            helper.assertTrue(player.getDeltaMovement().lengthSqr() == 0.0, "velocity not zeroed after correction");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * {@code debug speedcheck} (i111): legal flight at top speed is counted check after check and never pulled back, and the closest pass comes at the share of
     * the distance allowed that the formula gives; the command says the same.
     */
    @GameTest(template = "empty")
    public static void theSpeedCheckCountsLegalFlight(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 25_000.5, 80, 0.5);
        try {
            double top = Handling.of(player).maxSpeed();
            double x = player.getX();
            for (int i = 0; i < 100; i++) {
                x += top;
                player.setPos(x, player.getY(), player.getZ());
                player.doTick();
            }
            var stats = player.getData(ModAttachments.FLIGHT_TRACKER).stats();
            double allowed = com.voidreclaimer.flight.FlightPhysics.allowedDistance(20, top, com.voidreclaimer.Config.SPEED_CHECK_TOLERANCE.get(), 1.0);
            helper.assertTrue(stats.checks() >= 70 && stats.pullBacks() == 0, "checks " + stats.checks() + ", pull backs " + stats.pullBacks());
            helper.assertTrue(stats.closest() != null && Math.abs(stats.closest().share() - 20 * top / allowed) < 1.0E-6,
                    "the closest pass " + stats.closest() + ", the formula says " + 20 * top / allowed);
            List<String> said = say(player, "void_reclaimer debug speedcheck");
            helper.assertTrue(said.size() == 5 && said.get(0).contains(stats.checks() + " checks, 0 pulled back") && said.get(1).contains("closest pass: ")
                    && said.get(2).endsWith("last pull back: none") && said.get(3).endsWith("vanilla pull backs: none")
                    && said.get(4).endsWith("carried by: nothing (judged in the world)"), "debug speedcheck said " + said);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * {@code debug speedcheck}: a speed hack is one check that ends in a pull back, which the stats keep after the tracker forgets its window, and the command says
     * so for a player named by a selector.
     */
    @GameTest(template = "empty")
    public static void theSpeedCheckCountsAPullBack(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 26_000.5, 80, 0.5);
        try {
            double top = Handling.of(player).maxSpeed();
            double x = player.getX();
            int pulledAt = -1;
            for (int i = 0; i < 60 && pulledAt < 0; i++) {
                x += top * 2.0;
                player.setPos(x, player.getY(), player.getZ());
                player.doTick();
                if (Math.abs(player.getX() - x) > 1.0E-6) {
                    pulledAt = i;
                }
            }
            var stats = player.getData(ModAttachments.FLIGHT_TRACKER).stats();
            helper.assertTrue(pulledAt >= 0, "the speed hack was never pulled back");
            helper.assertTrue(stats.checks() == 1 && stats.pullBacks() == 1 && stats.closest() == null, "checks " + stats.checks() + ", pull backs " + stats.pullBacks()
                    + ", closest " + stats.closest());
            helper.assertTrue(stats.lastPullBack() != null && stats.lastPullBack().share() > 1.0 && Math.abs(stats.lastPullBack().moved() - 40 * top) < 1.0E-6,
                    "the last pull back " + stats.lastPullBack());
            List<String> said = say(player, "void_reclaimer debug speedcheck @s");
            helper.assertTrue(said.size() == 5 && said.get(0).contains("1 check, 1 pulled back") && said.get(1).contains("none yet") && said.get(2).contains("last pull back: moved ")
                    && said.get(4).endsWith("carried by: nothing (judged in the world)"),
                    "debug speedcheck said " + said);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * {@code debug speedcheck} counts vanilla's own pull backs (speedcheck-pullbacks): a move packet 12 blocks off is pulled back as "moved too quickly" with
     * its gap, and one into a wall half a block away as "moved wrongly"; the player was never held or let go, and the command says so.
     */
    @GameTest(template = "empty")
    public static void theSpeedCheckCountsVanillasOwnPullBacks(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 947_000.5, 80, 0.5);
        net.minecraft.server.level.ServerLevel space = player.serverLevel();
        net.minecraft.core.BlockPos wall = net.minecraft.core.BlockPos.containing(player.getX() + 1.0, player.getY(), player.getZ());
        try {
            player.connection.tick();
            TestPlayers.acceptTeleports(player);
            net.minecraft.world.phys.Vec3 at = player.position();
            player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(at.x, at.y, at.z - 12.0, false));
            boolean fastPulled = TestPlayers.pulledBack(player);
            TestPlayers.acceptTeleports(player);
            var stats = player.getData(ModAttachments.FLIGHT_TRACKER).stats();
            long quickAfter = stats.tooQuick();
            var quick = stats.lastVanilla();
            // A wall just ahead: the server's own move stops at it, short of where the packet says the player is.
            for (int up = 0; up < 3; up++) {
                space.setBlock(wall.above(up), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
            player.connection.tick();
            TestPlayers.acceptTeleports(player);
            at = player.position();
            player.connection.handleMovePlayer(new net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos(at.x + 1.0, at.y, at.z, false));
            boolean wrongPulled = TestPlayers.pulledBack(player);
            TestPlayers.acceptTeleports(player);
            var wrong = stats.lastVanilla();
            List<String> said = say(player, "void_reclaimer debug speedcheck");
            String facts = "too quick pulled back " + fastPulled + ", wrongly pulled back " + wrongPulled + "; stats " + quick + " then " + wrong + "; said " + said;
            helper.assertTrue(fastPulled && quickAfter == 1 && quick != null && quick.tooQuick() && Math.abs(quick.gap() - 12.0) < 1.0E-6 && !quick.held()
                    && quick.sinceLetGo() == -1, "the too-quick pull back: " + facts);
            helper.assertTrue(wrongPulled && stats.wrongly() == 1 && stats.tooQuick() == 1 && wrong != null && !wrong.tooQuick() && wrong.gap() > 0.25
                    && wrong.gap() < 1.0 && !wrong.held(), "the moved-wrongly pull back: " + facts);
            helper.assertTrue(said.size() == 6 && said.get(3).contains("vanilla pull backs: 2 (1 moved too quickly, 1 moved wrongly; 0 held, 0 within")
                    && said.get(4).contains("last vanilla pull back: moved wrongly, ") && said.get(4).contains("never let go") && said.get(5).endsWith("carried by: nothing (judged in the world)"), "debug speedcheck: " + facts);
            helper.succeed();
        } finally {
            for (int up = 0; up < 3; up++) {
                space.removeBlock(wall.above(up), false);
            }
            TestPlayers.remove(player);
        }
    }

    /** What a command says when {@code player} runs it, a line for each message. */
    private static List<String> say(ServerPlayer player, String command) {
        List<String> said = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource sink = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                said.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        player.server.getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withSource(sink).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS), command);
        return said;
    }

    private static void tick(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            player.doTick();
        }
    }

    private static void setEnergy(ServerPlayer player, float energy) {
        EnergyData old = player.getData(ModAttachments.ENERGY);
        player.setData(ModAttachments.ENERGY, new EnergyData(energy, old.capacity(), false));
    }

    private static float energy(ServerPlayer player) {
        return player.getData(ModAttachments.ENERGY).energy();
    }
}
