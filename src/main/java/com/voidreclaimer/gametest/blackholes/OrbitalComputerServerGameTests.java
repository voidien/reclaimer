package com.voidreclaimer.gametest.blackholes;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.Gravimeter;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.GravimeterPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.OrbitPlot;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Orbital Computer's server side (the Orbital Computer PR 2): its energy, drawn only while its readout shows, and the ridden vessel's
 * orbit in the Gravimeter's payload, only with the computer fitted.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OrbitalComputerServerGameTests {
    private OrbitalComputerServerGameTests() {}

    private static ItemStack carrying(ItemStack stack) {
        stack.set(ModDataComponents.ORBITAL_COMPUTER.get(), Unit.INSTANCE);
        return stack;
    }

    /** What one second of {@code player}'s Gravimeter drains. */
    private static float drained(ServerPlayer player) {
        float before = player.getData(ModAttachments.ENERGY).energy();
        Gravimeter.second(player);
        return before - player.getData(ModAttachments.ENERGY).energy();
    }

    /** The first big rock near the origin whose field is its own a block inside and outside its edge, east of it; null when none. */
    private static AsteroidBody bigRock(ServerLevel space) {
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        for (int r = 0; r < 8; r++) {
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    for (int cy = -1; cy <= 0; cy++) {
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            Vec3 edge = body.center().add(body.maxExtent() * rules.reach(), 0.0, 0.0);
                            if (body.size() == AsteroidBody.Size.LARGE && NaturalGravity.at(edge.add(-1.0, 0.0, 0.0), cells).size() == 1
                                    && NaturalGravity.at(edge.add(1.0, 0.0, 0.0), cells).isEmpty()) {
                                return body;
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    /** {@code rock}'s field's edge, east of it. */
    private static Vec3 edgeOf(AsteroidBody rock) {
        return rock.center().add(rock.maxExtent() * NaturalFields.rules().reach(), 0.0, 0.0);
    }

    /**
     * A body in a black hole's reach with a plain Gravimeter pays the Gravimeter's drain alone; with one carrying the Orbital Computer it
     * pays {@code orbitalComputerEnergy} more, its readout showing, but in low power the Gravimeter's alone; carried by a Dust Sensor with
     * no Gravimeter, the computer's alone; past the reach, the readout gone, the Gravimeter's alone again. Aboard nothing, it is sent no
     * vessel's orbit.
     */
    @GameTest(template = "empty")
    public static void theOrbitalComputerDrawsOnlyWhileItsReadoutShows(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 41);
        helper.assertTrue(hole != null, "no black hole forty-one regions east of spawn");
        Vec3 in = hole.centre().add(hole.reach() - 20.0, 0.0, 0.0);
        Vec3 out = hole.centre().add(hole.reach() + 20.0, 0.0, 0.0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, in.x, in.y, in.z);
        float meter = Config.GRAVIMETER_ENERGY.get().floatValue();
        float computer = Config.ORBITAL_COMPUTER_ENERGY.get().floatValue();
        try {
            helper.assertTrue(computer > 0.01f, "the Orbital Computer's energy is " + computer + ", too little to tell apart");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, new ItemStack(ModItems.GRAVIMETER.get()));
            float plain = drained(player);
            helper.assertTrue(Math.abs(plain - meter) < 0.01f, "a plain Gravimeter in the reach drained " + plain + ", not " + meter);

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
            helper.assertTrue(OrbitalComputer.fitted(player), "the Gravimeter carrying it did not count");
            GravimeterPayload[] told = new GravimeterPayload[1];
            float before = player.getData(ModAttachments.ENERGY).energy();
            told[0] = Gravimeter.second(player);
            float shown = before - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(shown - (meter + computer)) < 0.01f,
                    "the Orbital Computer in the reach drained " + shown + " with its Gravimeter, not " + (meter + computer));
            helper.assertTrue(told[0].vessel().isEmpty(), "a body aboard nothing was sent a vessel's orbit: " + told[0]);

            EnergyData full = player.getData(ModAttachments.ENERGY);
            player.setData(ModAttachments.ENERGY, new EnergyData(10f, full.capacity(), true));
            float low = drained(player);
            player.setData(ModAttachments.ENERGY, full);
            helper.assertTrue(Math.abs(low - meter) < 0.01f, "in low power the Orbital Computer drained " + low + " with its Gravimeter, not " + meter);

            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.DUST_SENSOR.get())));
            helper.assertTrue(!Gravimeter.has(player) && OrbitalComputer.fitted(player), "the Dust Sensor carrying it did not count alone");
            float alone = drained(player);
            helper.assertTrue(Math.abs(alone - computer) < 0.01f, "the Orbital Computer on a Dust Sensor with no Gravimeter drained " + alone + ", not " + computer);
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));

            player.teleportTo(out.x, out.y, out.z);
            float past = drained(player);
            helper.assertTrue(Math.abs(past - meter) < 0.01f, "the Orbital Computer past the reach drained " + past + " with its Gravimeter, not " + meter);
            helper.succeed();
        } finally {
            BlackHoles.forget(space, hole.spot());
            TestPlayers.remove(player);
        }
    }

    /**
     * Out of every black hole's reach, a body in a big rock's natural gravity pays the Orbital Computer's energy with its Gravimeter's, the
     * readout showing round the rock (the plan's PR 7); a block past the field, its Gravimeter's alone. Natural gravity runs only in its
     * own batches on the test server ({@link NaturalFields#pause}).
     */
    @GameTest(template = "empty", batch = "natural_gravity_orbital_computer")
    public static void theOrbitalComputerDrawsInABigRocksGravity(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody big = bigRock(space);
        helper.assertTrue(big != null, "no big rock with a field of its own near the origin");
        Vec3 edge = edgeOf(big);
        Vec3 in = edge.add(-1.0, 0.0, 0.0);
        Vec3 out = edge.add(1.0, 0.0, 0.0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, in.x, in.y, in.z);
        float meter = Config.GRAVIMETER_ENERGY.get().floatValue();
        float computer = Config.ORBITAL_COMPUTER_ENERGY.get().floatValue();
        NaturalFields.pause(false);
        try {
            double half = player.getBbHeight() / 2.0;
            player.teleportTo(in.x, in.y - half, in.z);
            helper.assertTrue(!OrbitalComputer.inReach(space, in), "the big rock at " + big.center() + " lies in a black hole's reach");
            helper.assertTrue(OrbitalComputer.rockHolds(NaturalFields.at(space, player.getBoundingBox().getCenter())),
                    "the body's centre " + player.getBoundingBox().getCenter() + " is not in the rock's field");
            TestPlayers.installModule(player, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
            float held = drained(player);
            helper.assertTrue(Math.abs(held - (meter + computer)) < 0.01f,
                    "the Orbital Computer in a big rock's gravity drained " + held + " with its Gravimeter, not " + (meter + computer));
            player.teleportTo(out.x, out.y - half, out.z);
            float past = drained(player);
            helper.assertTrue(Math.abs(past - meter) < 0.01f, "the Orbital Computer past the rock's field drained " + past + " with its Gravimeter, not " + meter);
            helper.succeed();
        } finally {
            NaturalFields.pause(true);
            TestPlayers.remove(player);
        }
    }

    /**
     * A pilot seated at a Helm standing in the world (no vessel, so no vessel's orbit is sent) in a big rock's natural gravity, out of every
     * black hole's reach, pays its Gravimeter's drain alone: at a Helm the client shows no body's readout, so the computer draws nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "natural_gravity_orbital_computer")
    public static void aPilotAtAHelmPaysForNoBodyReadout(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody big = bigRock(space);
        helper.assertTrue(big != null, "no big rock with a field of its own near the origin");
        BlockPos pos = BlockPos.containing(edgeOf(big).add(-6.0, 0.0, 0.0));
        float meter = Config.GRAVIMETER_ENERGY.get().floatValue();
        TestAreas.inEntityTickingArea(helper, space, pos, 1, () -> {
            space.setBlock(pos, ModBlocks.HELM.get().defaultBlockState(), 3);
            ServerPlayer made = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
            ServerPlayer current = space.getServer().getPlayerList().getPlayer(made.getUUID());
            ServerPlayer pilot = current != null ? current : made;
            NaturalFields.pause(false);
            try {
                helper.assertTrue(space.getBlockEntity(pos) instanceof HelmBlockEntity helm && helm.seat(pilot), "the pilot could not sit at the Helm at " + pos);
                Vec3 centre = pilot.getBoundingBox().getCenter();
                helper.assertTrue(!OrbitalComputer.inReach(space, centre) && OrbitalComputer.rockHolds(NaturalFields.at(space, centre)),
                        "the seated pilot's centre " + centre + " is not in the rock's field alone");
                TestPlayers.installModule(pilot, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
                float seated = drained(pilot);
                helper.assertTrue(Math.abs(seated - meter) < 0.01f, "a pilot at a Helm in a big rock's gravity drained " + seated + ", not its Gravimeter's " + meter);
                helper.succeed();
            } finally {
                NaturalFields.pause(true);
                pilot.stopRiding();
                TestPlayers.remove(pilot);
                space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * A pilot seated at the Helm of a station its charged Anchor holds in a black hole's reach is sent the station's orbit, as its last
     * judged look saw it, while a Gravimeter carrying the Orbital Computer is fitted: that black hole, the station's middle and its speed,
     * still. With a plain Gravimeter fitted in its place, none.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "orbital_computer_ride")
    public static void aPilotIsSentItsVesselsOrbitOnlyWithTheOrbitalComputerFitted(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        BlockPos pos = BlockPos.containing(hole.centre().add(0, 0, -8 * hole.edge()));
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                level.setBlock(top.east(2), ModBlocks.HELM.get().defaultBlockState(), 3);
            });
            helper.runAfterDelay(20, () -> {
                StationAnchorBlockEntity anchor = null;
                HelmBlockEntity helm = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof StationAnchorBlockEntity found) {
                        anchor = found;
                    } else if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                if (anchor == null || helm == null) {
                    deck.remove(space);
                    helper.fail("no Station Anchor and Helm aboard the deck: " + anchor + ", " + helm);
                    return;
                }
                StationAssembly.mark(deck.ship(), anchor);
                anchor.energy().receiveEnergy(anchor.energyCapacity(), false);
                Vec3 chair = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer made = TestPlayers.survivalInDeepSpace(helper, chair.x, chair.y + 1, chair.z);
                // A cross-dimension teleport can hand the server a fresh ServerPlayer for the same player (AeronauticsGameTests.pilot).
                ServerPlayer current = space.getServer().getPlayerList().getPlayer(made.getUUID());
                ServerPlayer pilot = current != null ? current : made;
                if (!helm.seat(pilot)) {
                    TestPlayers.remove(pilot);
                    deck.remove(space);
                    helper.fail("the pilot could not sit at the Helm at " + helm.getBlockPos());
                    return;
                }
                boolean[] once = new boolean[1];
                // Past two looks: the station has been judged at least once.
                helper.runAfterDelay(60, () -> {
                    // Scheduled from inside a scheduled step, a step can be run twice (the gametest skill, "Writing GameTests"): once is enough.
                    if (once[0]) {
                        return;
                    }
                    once[0] = true;
                    try {
                        TestPlayers.installModule(pilot, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
                        GravimeterPayload fitted = Gravimeter.second(pilot);
                        var middle = deck.ship().logicalPose().position();
                        Vec3 at = new Vec3(middle.x(), middle.y(), middle.z());
                        GravimeterPayload.Vessel vessel = fitted.vessel().orElse(null);
                        helper.assertTrue(vessel != null && vessel.hole().centre().equals(hole.centre()) && vessel.hole().gm() == hole.strength()
                                        && vessel.hole().edge() == hole.edge() && vessel.hole().reach() == hole.reach()
                                        && vessel.at().distanceTo(at) < 1.0 && vessel.velocity().length() < 0.5,
                                "with the Orbital Computer the pilot was sent " + fitted.vessel() + ", the station being at " + at + " round " + hole.centre());

                        TestPlayers.installModule(pilot, ModuleKind.SENSOR, 0, new ItemStack(ModItems.GRAVIMETER.get()));
                        GravimeterPayload plain = Gravimeter.second(pilot);
                        helper.assertTrue(plain.vessel().isEmpty(), "with a plain Gravimeter the pilot was sent " + plain.vessel());
                        helper.assertTrue(plain.reading().isPresent(), "a plain Gravimeter beside the black hole read nothing");
                        helper.succeed();
                    } finally {
                        TestPlayers.remove(pilot);
                        deck.remove(space);
                    }
                });
            });
        });
    }

    /**
     * A pilot seated at the Helm of a deck in a big rock's natural gravity, out of every black hole's reach, with a running Artificial
     * Mass aboard, is sent the deck's orbit round that rock with the Orbital Computer fitted: the rock as a body there reads it, its pull
     * times what the mass block weighs over the deck's weight (a field pulls a vessel only at its mass blocks). With the mass set to
     * nothing, the deck is pulled by nothing and is sent no orbit (ship-orbit-rock).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "natural_gravity_orbital_computer")
    public static void aPilotIsSentItsVesselsOrbitRoundABigRockOnlyWhileItsMassRuns(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody big = bigRock(space);
        helper.assertTrue(big != null, "no big rock with a field of its own near the origin");
        BlockPos pos = BlockPos.containing(edgeOf(big).add(-6.0, 0.0, 0.0));
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> {
                level.setBlock(top.east(2), ModBlocks.HELM.get().defaultBlockState(), 3);
                level.setBlock(top.west(2), ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
                if (level.getBlockEntity(top.west(2)) instanceof ArtificialMassBlockEntity mass) {
                    mass.energy().receiveEnergy(mass.energyCapacity(), false);
                }
            });
            helper.runAfterDelay(20, () -> {
                ArtificialMassBlockEntity mass = null;
                HelmBlockEntity helm = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof ArtificialMassBlockEntity found) {
                        mass = found;
                    } else if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                if (mass == null || helm == null) {
                    deck.remove(space);
                    helper.fail("no Artificial Mass and Helm aboard the deck: " + mass + ", " + helm);
                    return;
                }
                mass.energy().receiveEnergy(mass.energyCapacity(), false);
                Vec3 chair = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
                ServerPlayer made = TestPlayers.survivalInDeepSpace(helper, chair.x, chair.y + 1, chair.z);
                ServerPlayer current = space.getServer().getPlayerList().getPlayer(made.getUUID());
                ServerPlayer pilot = current != null ? current : made;
                NaturalFields.pause(false);
                try {
                    helper.assertTrue(helm.seat(pilot), "the pilot could not sit at the Helm at " + helm.getBlockPos());
                    TestPlayers.installModule(pilot, ModuleKind.SENSOR, 0, carrying(new ItemStack(ModItems.GRAVIMETER.get())));
                    var middle = deck.ship().logicalPose().position();
                    Vec3 at = new Vec3(middle.x(), middle.y(), middle.z());
                    helper.assertTrue(!OrbitalComputer.inReach(space, at), "the deck at " + at + " lies in a black hole's reach");
                    OrbitPlot.Rock whole = OrbitPlot.nearestRock(NaturalFields.at(space, at), at, NaturalFields.rules().reach());
                    helper.assertTrue(whole != null && whole.centre().distanceTo(big.center()) < 1.0,
                            "the deck's middle " + at + " is not in the rock's field round " + big.center() + ": " + whole);
                    double share = mass.pulledMass() * Config.MASS_KILOGRAMS.get() / deck.ship().getMassTracker().getMass();
                    GravimeterPayload running = Gravimeter.second(pilot);
                    GravimeterPayload.Vessel vessel = running.vessel().orElse(null);
                    helper.assertTrue(vessel != null && vessel.hole() == null && vessel.rock() != null
                                    && vessel.rock().centre().equals(whole.centre()) && vessel.rock().radius() == whole.radius()
                                    && Math.abs(vessel.rock().acceleration() - whole.acceleration() * share) < 1e-6 * whole.acceleration()
                                    && share > 0.0 && vessel.at().distanceTo(at) < 1.0,
                            "with its mass running the pilot was sent " + running.vessel() + ", the deck being at " + at + " round " + whole
                                    + " pulled at a share of " + share);

                    mass.setMass(0.0);
                    GravimeterPayload still = Gravimeter.second(pilot);
                    helper.assertTrue(still.vessel().isEmpty(), "with its mass set to nothing the pilot was sent " + still.vessel());
                    helper.succeed();
                } finally {
                    NaturalFields.pause(true);
                    pilot.stopRiding();
                    TestPlayers.remove(pilot);
                    deck.remove(space);
                }
            });
        });
    }
}
