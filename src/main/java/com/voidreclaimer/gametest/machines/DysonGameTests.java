package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.SatellitesWornEvent;
import com.voidreclaimer.dyson.Dyson;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.dyson.EarthDysonSky;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.io.IOException;
import java.nio.file.Path;

/** Dyson Sphere counters, skybox tiers and their AI log milestones. The counters are world-wide, so each test restores them. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DysonGameTests {
    private DysonGameTests() {}

    /**
     * Ruined Earth keeps a copy of deep space's Dyson numbers for its sky (the owner's answer n1208g-earth-sky-sync): the copy is made the same
     * as deep space's, follows a change there, and is never saved with the Earth level.
     */
    @GameTest(template = "empty")
    public static void ruinedEarthKeepsAnUnsavedCopyOfTheDysonNumbersForItsSky(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel earth = server.getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        helper.assertTrue(earth != null, "no Ruined Earth level");
        DysonSphereData saved = DysonSphereData.of(server);
        try {
            Dyson.set(server, new DysonSphereData(37, 0, 0, 0));
            EarthDysonSky.mirror(server);
            DysonSphereData copy = earth.getData(com.voidreclaimer.registry.ModAttachments.EARTH_DYSON_SKY);
            helper.assertTrue(copy.equals(DysonSphereData.of(server)) && copy.satellites() == 37, "Earth's copy is " + copy + ", deep space's " + DysonSphereData.of(server));
            Dyson.set(server, new DysonSphereData(120, 4, 0, 0));
            helper.assertTrue(EarthDysonSky.mirror(server), "a change in deep space was not copied");
            copy = earth.getData(com.voidreclaimer.registry.ModAttachments.EARTH_DYSON_SKY);
            helper.assertTrue(copy.satellites() == 120 && copy.trusses() == 4 && copy.tier() == DysonSphereData.of(server).tier(), "Earth's copy did not follow: " + copy);
            helper.assertFalse(EarthDysonSky.mirror(server), "a copy already the same was set again (and sent again)");
            CompoundTag written = earth.serializeAttachments(earth.registryAccess());
            helper.assertTrue(written == null || !written.contains(VoidReclaimer.id("earth_dyson_sky").toString()), "Earth's copy is saved: " + written);
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            EarthDysonSky.mirror(server);
        }
    }

    @GameTest(template = "empty")
    public static void launchesRaiseTiersAndUnlockLogEntries(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_000.5, 80, 0.5);
        try {
            Dyson.set(server, new DysonSphereData(0, 0, 0, 0));
            Replicator.checkMilestones(player);
            helper.assertTrue(DysonSphereData.of(server).tier() == 0, "fresh sphere is not tier 0");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_1), "tier 1 log without a launch");

            Dyson.launchSatellites(server, 1);
            helper.assertTrue(DysonSphereData.of(server).tier() == 1, "one satellite is not tier 1");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_1), "tier 1 log not unlocked by the launch");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "tier 2 log too early");

            Dyson.launchSatellites(server, 50);
            helper.assertTrue(DysonSphereData.of(server).tier() == 2, "51 satellites are not tier 2");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "tier 2 log not unlocked");

            Dyson.launchTrusses(server, Config.DYSON_LATTICE_START.get());
            helper.assertTrue(DysonSphereData.of(server).tier() == 3, "first trusses are not tier 3");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_3), "tier 3 log not unlocked");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_4), "tier 4 log too early");

            Dyson.launchTrusses(server, Config.DYSON_SHELL_TOTAL.get());
            helper.assertTrue(DysonSphereData.of(server).tier() == 4, "the full truss count is not tier 4");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_4), "tier 4 log not unlocked");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            TestPlayers.remove(player);
        }
    }

    /**
     * The first truss in orbit is a milestone of its own, with a log that names the Quantum Receiver (the owner's answer of 2026-11-24,
     * n1123o-receiver-card): not before tier 2, not for satellites, and at the launch of one truss, where no tier changes.
     */
    @GameTest(template = "empty")
    public static void theFirstTrussIsAMilestoneAfterTierTwo(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_000.5, 80, 320.5);
        try {
            Dyson.set(server, new DysonSphereData(0, 0, 0, 0));
            Replicator.checkMilestones(player);
            Dyson.launchSatellites(server, 51);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "tier 2 not reached");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.FIRST_TRUSS), "the first truss milestone came with satellites alone");
            int tier = DysonSphereData.of(server).tier();
            Dyson.launchTrusses(server, 1);
            helper.assertTrue(DysonSphereData.of(server).tier() == tier, "one truss changed the tier, so this proves nothing");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.FIRST_TRUSS), "one truss launched after tier 2 did not reach the milestone");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_3), "tier 3 with one truss");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            TestPlayers.remove(player);
        }
    }

    /**
     * The Cargo Relay opens at Dyson tier 2 once the player has set foot on Ruined Earth (relay-unlock, the owner's row
     * n1207b-relay-unlock): its recipe waits on the {@code cargo_relay} milestone, which tier 2 alone does not reach and Earth then does.
     */
    @GameTest(template = "empty")
    public static void theCargoRelayOpensAtTierTwoOnceEarthIsVisited(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        var recipe = (com.voidreclaimer.replicator.ReplicatorRecipe) server.getRecipeManager()
                .byKey(VoidReclaimer.id("replicator/cargo_relay")).orElseThrow().value();
        helper.assertTrue(recipe.milestone().equals(Milestones.CARGO_RELAY), "the Cargo Relay's recipe waits on " + recipe.milestone().location());
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_100.5, 80, 320.5);
        try {
            Dyson.set(server, new DysonSphereData(0, 0, 0, 0));
            Replicator.checkMilestones(player);
            Dyson.launchSatellites(server, 51);
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "tier 2 not reached");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.CARGO_RELAY), "the Cargo Relay opened at tier 2 before Earth");
            Replicator.store(player, Replicator.data(player).withDimensionVisited(com.voidreclaimer.earth.RuinedEarth.DIMENSION.location()));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.EARTHFALL), "Earth was set foot on, but no Earthfall");
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.CARGO_RELAY), "tier 2 and Earth did not open the Cargo Relay");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void everyDimensionSeesTheSameSphere(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        try {
            Dyson.set(server, new DysonSphereData(123, 4, 0, 0));
            DysonSphereData fromOverworld = DysonSphereData.of(server.overworld());
            helper.assertTrue(fromOverworld.satellites() == 123 && fromOverworld.trusses() == 4, "overworld read " + fromOverworld);
            helper.assertTrue(fromOverworld.shellTotal() == Config.DYSON_SHELL_TOTAL.get(), "thresholds not refreshed from the config");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
        }
    }

    @GameTest(template = "empty")
    public static void unchangedTierDoesNotRepeatLogEntries(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 75_000.5, 80, 0.5);
        try {
            // The persistent GameTest world may hold leftover launches from an earlier (failed) run: start from tier 0.
            Dyson.set(server, DysonSphereData.createDefault());
            Dyson.set(server, new DysonSphereData(5, 0, 0, 0));
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_1), "tier 1 log missing");
            // Lock it again by hand; another launch within the same tier must not re-grant it.
            Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.DYSON_TIER_1));
            Dyson.launchSatellites(server, 3);
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_1), "a same-tier launch re-ran the milestone check");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            TestPlayers.remove(player);
        }
    }

    /**
     * Satellites wear out (the owner, 2026-12-06): 51 launched now are dated with the level's game time, wear out a life later, and the
     * live count falls while tier 2 and its unlocks (the Atmospheric Portal's milestone) stay, even for a player who joins after. Addons
     * are told once for each launch that wore, and never twice. The sphere is put back in the same tick, so no other test sees it changed.
     */
    @GameTest(template = "empty")
    public static void wornSatellitesLowerTheCountAndKeepTheTier(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_000.5, 80, 640.5);
        ServerPlayer later = null;
        java.util.List<SatellitesWornEvent> told = new java.util.ArrayList<>();
        java.util.function.Consumer<SatellitesWornEvent> addon = event -> told.add(event);
        NeoForge.EVENT_BUS.addListener(addon);
        try {
            Dyson.set(server, new DysonSphereData(0, 0, 0, 0));
            long life = Config.DYSON_SATELLITE_LIFE_TICKS.get();
            long launchedAt = space.getGameTime();
            Dyson.launchSatellites(server, 51);
            DysonSphereData up = DysonSphereData.of(server);
            helper.assertTrue(up.tier() == 2 && up.launches().size() == 1 && up.launches().getFirst().tick() == launchedAt,
                    "51 satellites were not tier 2, dated with the game time " + launchedAt + ": " + up);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "tier 2 not reached");
            // A later launch, its own minute: it outlives the first.
            long secondAt = launchedAt + 10 * DysonSphereData.MERGE_TICKS;
            Dyson.set(server, DysonSphereData.of(server).withLaunch(10, secondAt));

            DysonSphereData early = Dyson.wearOut(server, launchedAt + life - 1);
            helper.assertTrue(early.satellites() == 61 && told.isEmpty(), "worn before their life: " + early + ", told " + told.size());
            DysonSphereData worn = Dyson.wearOut(server, launchedAt + life);
            helper.assertTrue(worn.satellites() == 10 && worn.worn() == 51 && worn.launched() == 61, "the first launch did not wear out: " + worn);
            helper.assertTrue(worn.tier() == 2 && worn.tierReached() == 2, "wearing out dropped the tier: " + worn);
            helper.assertTrue(told.size() == 1 && told.getFirst().getCount() == 51 && told.getFirst().getLaunchTick() == launchedAt
                    && told.getFirst().getSatellitesLeft() == 10 && told.getFirst().getLevel() == space, "addons were told " + describe(told));
            Dyson.wearOut(server, launchedAt + life + DysonSphereData.MERGE_TICKS);
            helper.assertTrue(told.size() == 1, "a worn launch was told twice: " + describe(told));

            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.DYSON_TIER_2), "the tier 2 unlock was lost with the satellites");
            later = TestPlayers.survivalInDeepSpace(helper, 74_000.5, 80, 680.5);
            Replicator.checkMilestones(later);
            helper.assertTrue(Replicator.data(later).isUnlocked(Milestones.DYSON_TIER_2), "a player joining a worn swarm did not get tier 2");

            DysonSphereData none = Dyson.wearOut(server, secondAt + life);
            helper.assertTrue(none.satellites() == 0 && none.tier() == 2 && told.size() == 2 && told.getLast().getCount() == 10
                    && told.getLast().getSatellitesLeft() == 0, "the second launch: " + none + ", told " + describe(told));
            helper.succeed();
        } finally {
            NeoForge.EVENT_BUS.unregister(addon);
            Dyson.set(server, saved);
            TestPlayers.remove(player);
            if (later != null) {
                TestPlayers.remove(later);
            }
        }
    }

    private static String describe(java.util.List<SatellitesWornEvent> told) {
        return told.stream().map(event -> event.getCount() + " launched at " + event.getLaunchTick() + ", " + event.getSatellitesLeft() + " left").toList().toString();
    }

    /**
     * The tier reached is saved (the owner, 2026-12-06): a sphere that reached tier 3 and whose counts were then set to nothing is still
     * tier 3 after a restart. So is the swarm's mapping share (swarm-mapping-split), set to a quarter here: one pair, as the restart
     * batch runs every main pair's halves on one server and two pairs setting the world-wide sphere would undo each other. The first half ends normally, so the server saves as it stops.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDysonTierReachedOutlivesARestartBeforeRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Dyson.set(server, new DysonSphereData(51, Config.DYSON_LATTICE_START.get(), 0, 0));
        helper.assertTrue(DysonSphereData.of(server).tier() == 3, "51 satellites and the lattice's trusses are not tier 3: " + DysonSphereData.of(server));
        DysonSphereData held = Dyson.set(server, DysonSphereData.of(server).withSatellites(0).withTrusses(0));
        helper.assertTrue(held.tier() == 3 && held.countsTier() == 0, "the tier reached did not hold the tier up: " + held);
        DysonSphereData split = Dyson.setMappingShare(server, 0.25);
        helper.assertTrue(split.mappingShare() == 0.25 && split.tier() == 3, "the mapping share was not set: " + split);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDysonTierReachedOutlivesARestartAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData loaded = DysonSphereData.of(server);
        Dyson.set(server, DysonSphereData.createDefault());
        helper.assertTrue(loaded.satellites() == 0 && loaded.trusses() == 0, "the counts did not come back as saved: " + loaded);
        helper.assertTrue(loaded.tierReached() == 3 && loaded.tier() == 3, "the tier reached was lost over the restart: " + loaded);
        helper.assertTrue(loaded.mappingShare() == 0.25, "the swarm's mapping share was lost over the restart: " + loaded);
        helper.succeed();
    }

    /**
     * A save written before the tier reached and wear were kept loads at the tier its counts give now, with its satellites live and dated
     * at the load: 10 satellites and the lattice's trusses were tier 3 then, when trusses counted whatever the satellites, and load at
     * tier 1, as the counts give now (the owner, 2026-12-08, row n1208e-dyson-old-save-tier: old saves need not keep their tier). The first half writes the deep space level's attachments to disk, takes {@code tier_reached}, {@code launches} and {@code worn} out of the file, and ends the JVM
     * on the spot so nothing writes it again.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anOldDysonSaveLoadsAtItsCountsTierOverACrashBeforeRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        DysonSphereData set = Dyson.set(server, new DysonSphereData(10, Config.DYSON_LATTICE_START.get(), 0, 0));
        helper.assertTrue(set.tier() == 1, "10 satellites and the lattice's trusses are not tier 1 by the counts: " + set);
        space.getDataStorage().save();
        // NeoForge writes saved data on its IO worker: wait for the file before reading it.
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        Path file = net.minecraft.world.level.dimension.DimensionType.getStorageFolder(space.dimension(),
                server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data/neoforge_data_attachments.dat");
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            CompoundTag sphere = root.getCompound("data").getCompound("void_reclaimer:dyson_sphere");
            helper.assertTrue(sphere.getInt("tier_reached") == 1, "the save does not hold the tier reached: " + sphere);
            helper.assertTrue(sphere.contains("launches") && sphere.getLong("satellites") == 10, "the save does not hold the launches: " + sphere);
            sphere.remove("tier_reached");
            // Nor did it date its satellites: they were a bare count, and none had worn.
            sphere.remove("launches");
            sphere.remove("worn");
            NbtIo.writeCompressed(root, file);
        } catch (IOException e) {
            throw new IllegalStateException("could not rewrite " + file, e);
        }
        RestartTests.crash();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void anOldDysonSaveLoadsAtItsCountsTierOverACrashAfterRestart(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData loaded = DysonSphereData.of(server);
        Dyson.set(server, DysonSphereData.createDefault());
        helper.assertTrue(loaded.satellites() == 10 && loaded.trusses() == Config.DYSON_LATTICE_START.get(), "the old save's counts did not load: " + loaded);
        helper.assertTrue(loaded.tier() == 1 && loaded.tierReached() == 1, "the old save did not load at tier 1, the tier its counts give now: " + loaded);
        // Its satellites live as if launched as the world loaded: dated then, and none has worn.
        long now = TestPlayers.deepSpace(helper).getGameTime();
        long life = Config.DYSON_SATELLITE_LIFE_TICKS.get();
        helper.assertTrue(loaded.launches().size() == 1 && loaded.launches().getFirst().dated() && loaded.launches().getFirst().tick() <= now
                && loaded.wornAt(now, life).isEmpty() && loaded.worn() == 0, "the old save's satellites were not dated at the load: " + loaded + " at " + now);
        helper.succeed();
    }

    /**
     * The swarm's logs count satellites launched ever, worn-out ones too (the owner's answer of 2026-12-06, n1206f-swarm-log-count): 99
     * worn and none alive is no log; one launch makes 100 and gives "A Hundred Sails" with a single satellite alive, and not "Upkeep";
     * the log stays when that one wears too; 150 more give "Upkeep", and "Full Swarm" waits for 500. A batch of its own: the sphere is
     * world-wide.
     */
    @GameTest(template = "empty", batch = "swarm_logs")
    public static void theSwarmsLogsCountSatellitesLaunchedEver(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        DysonSphereData saved = DysonSphereData.of(server);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_000.5, 80, 640.5);
        try {
            Dyson.set(server, new DysonSphereData(java.util.List.of(), 99, 0, 0, 0, 2));
            Replicator.checkMilestones(player);
            helper.assertTrue(DysonSphereData.of(server).launched() == 99 && DysonSphereData.of(server).satellites() == 0,
                    "not 99 launched and none alive: " + DysonSphereData.of(server));
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.SWARM_100), "the 100 log came at 99");

            Dyson.launchSatellites(server, 1);
            helper.assertTrue(DysonSphereData.of(server).satellites() == 1, "one launch is not one satellite alive: " + DysonSphereData.of(server));
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.SWARM_100), "100 launched ever, 1 alive, gave no 100 log");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.SWARM_250), "the 250 log came at 100");

            Dyson.set(server, new DysonSphereData(java.util.List.of(), 100, 0, 0, 0, 2));
            Replicator.checkMilestones(player);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.SWARM_100), "the 100 log went when the satellites wore out");

            Dyson.launchSatellites(server, 150);
            helper.assertTrue(Replicator.data(player).isUnlocked(Milestones.SWARM_250), "250 launched ever gave no 250 log");
            helper.assertFalse(Replicator.data(player).isUnlocked(Milestones.SWARM_500), "the 500 log came at 250");
            helper.succeed();
        } finally {
            Dyson.set(server, saved);
            TestPlayers.remove(player);
        }
    }

    /**
     * Past 51 the swarm adds solar and reach, all of it at 500 live (the owner's answers of 2026-12-06, n1206f-swarm-bonus-numbers): a
     * body with a Solar Core charges a quarter more in a tick with 500 satellites up than with 51, both tier 2, and a relay reaches
     * {@code dyson.swarmRangeBonus} (16,384) blocks further. A batch of its own: the sphere is world-wide.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "swarm_bonus")
    public static void pastFiftyOneTheSwarmAddsSolarAndReach(GameTestHelper helper) {
        net.minecraft.core.BlockPos origin = new net.minecraft.core.BlockPos(187_488, 300, 64);
        com.voidreclaimer.gametest.TestAreas.inLoadedArea(helper, origin, 2, () -> {
            MinecraftServer server = helper.getLevel().getServer();
            DysonSphereData saved = DysonSphereData.of(server);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            try {
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.starter());
                var drone = com.voidreclaimer.body.Bodies.view(player);
                var mount = drone.mounts().stream().filter(found -> found.kind() == com.voidreclaimer.api.body.ModuleKind.CORE).findFirst().orElseThrow();
                com.voidreclaimer.body.Bodies.store(player, drone.data().withModule(mount,
                        new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SOLAR_CORE_MK1.get())));

                Dyson.set(server, new DysonSphereData(51, 0, 0, 0));
                double relayAt51 = com.voidreclaimer.link.Signal.relayRange(server);
                float gainAt51 = chargedInATick(player);
                Dyson.set(server, new DysonSphereData(500, 0, 0, 0));
                helper.assertTrue(DysonSphereData.of(server).tier() == 2, "500 satellites are not tier 2: " + DysonSphereData.of(server));
                double relayAt500 = com.voidreclaimer.link.Signal.relayRange(server);
                float gainAt500 = chargedInATick(player);

                // A store of 5 is under the reserve, so each tick also gives the emergency charge, which the swarm does not touch.
                float emergency = com.voidreclaimer.energy.EnergyRules.forBody(com.voidreclaimer.body.Bodies.stats(player), 2).emergencyChargePerTick();
                float sunAt51 = gainAt51 - emergency;
                float sunAt500 = gainAt500 - emergency;
                helper.assertTrue(sunAt51 > 0f, "the Solar Core charged nothing in the sun");
                helper.assertTrue(Math.abs(sunAt500 - sunAt51 * 1.25f) < sunAt51 * 1e-3f,
                        "500 satellites charged " + sunAt500 + " from the sun in a tick against " + sunAt51 + " with 51, not a quarter more");
                helper.assertTrue(Math.abs(relayAt500 - relayAt51 - 16_384.0) < 1e-6,
                        "500 satellites took a relay from " + relayAt51 + " to " + relayAt500 + " blocks, not 16,384 further");
                helper.succeed();
            } finally {
                Dyson.set(server, saved);
                com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.starter());
                TestPlayers.remove(player);
            }
        });
    }

    /** What a body's energy gains in one tick from a store of 5, as {@code UtilityModuleGameTests} reads it. */
    private static float chargedInATick(ServerPlayer player) {
        var energy = player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY);
        com.voidreclaimer.energy.Energy.update(player, new com.voidreclaimer.energy.EnergyData(5f, energy.capacity(), false), true);
        player.doTick();
        return player.getData(com.voidreclaimer.registry.ModAttachments.ENERGY).energy() - 5f;
    }
}
