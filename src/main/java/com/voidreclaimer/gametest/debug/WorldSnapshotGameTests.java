package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.WorldSnapshot;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** {@code debug snapshot save|restore} ({@link WorldSnapshot}): a test spot saved, changed and put back as it was. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorldSnapshotGameTests {
    private static final String SNAPSHOT = "gametest_snapshot";

    /**
     * A stone, a chest holding a diamond, a vessel of two iron blocks and a player moving east are saved through the file; then the stone
     * is broken, glass is set, the chest emptied, the vessel removed, a stray vessel assembled in the cube and the player sent away. The
     * restore takes the stray away, puts the vessel back where it stood, the blocks and the chest as they were and the player where it
     * was, moving as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSavedSpotChangedAndRestoredIsAsItWas(GameTestHelper helper) {
        BlockPos at = new BlockPos(678_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, at, 8, () -> {
            BlockPos chestAt = at.east();
            space.setBlock(at, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            space.setBlock(chestAt, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            ((ChestBlockEntity) space.getBlockEntity(chestAt)).setItem(0, new ItemStack(Items.DIAMOND, 3));
            String name = "vr_test_" + at.getX();
            ServerSubLevel ship = assemble(space, at.above(4), name);
            helper.assertTrue(ship != null, "the vessel was not made");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() - 2.5, at.getY() + 0.5, at.getZ() - 2.5);
            player.setDeltaMovement(new Vec3(0.25, 0, 0));
            WorldSnapshot.Snapshot saved = WorldSnapshot.capture(space, at, 6);
            helper.assertTrue(saved.vessels().size() == 1, "the vessel was not saved: " + saved.vessels().size());
            helper.assertTrue(saved.bodies().stream().anyMatch(body -> body.player().equals(player.getUUID())), "the player was not saved");
            Vector3d corner = new Vector3d(saved.vessels().getFirst().corner());
            WorldSnapshot.Snapshot read;
            try {
                WorldSnapshot.write(space.getServer(), SNAPSHOT, saved);
                read = WorldSnapshot.read(space.getServer(), SNAPSHOT);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            helper.assertTrue(read != null && read.radius() == 6 && read.centre().equals(at), "the file did not keep the snapshot");

            space.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            space.setBlock(at.below(2), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
            ((ChestBlockEntity) space.getBlockEntity(chestAt)).clearContent();
            SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            ServerSubLevel stray = assemble(space, at.below(4), name + "_stray");
            helper.assertTrue(stray != null, "the stray vessel was not made");
            player.teleportTo(space, at.getX() + 30.5, at.getY(), at.getZ(), 0f, 0f);
            player.setDeltaMovement(Vec3.ZERO);

            AtomicReference<WorldSnapshot.Restored> done = new AtomicReference<>();
            WorldSnapshot.restore(space, read, done::set);
            // Checked once, when it has finished: a vessel taken away makes it wait half a second.
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(done.get() != null, "the restore has not finished")).thenExecute(() -> {
                WorldSnapshot.Restored restored = done.get();
                BoundingBox box = WorldSnapshot.box(at, 6);
                List<ServerSubLevel> ships = WorldSnapshot.shipsIn(space, box);
                try {
                    helper.assertTrue(restored.skipped().isEmpty(), "vessels left out: " + restored.skipped());
                    helper.assertTrue(restored.removed() == 1 && stray.isRemoved(), "the stray vessel was not taken away: " + restored.removed());
                    helper.assertTrue(restored.vessels() == 1 && ships.size() == 1 && name.equals(ships.getFirst().getName()),
                            "the vessel did not come back: " + restored.vessels() + ", " + ships.size() + " in the cube");
                    ServerSubLevel back = ships.getFirst();
                    List<BlockPos> blocks = StationAssembly.blocksOf(space, back);
                    helper.assertTrue(blocks.size() == 2, "the vessel came back with " + blocks.size() + " blocks, not 2");
                    BoundingBox local = BoundingBox.encapsulatingPositions(blocks).orElseThrow();
                    Vector3d now = back.logicalPose().transformPosition(new Vector3d(local.minX(), local.minY(), local.minZ()));
                    helper.assertTrue(now.distance(corner) < 0.05, "the vessel came back at " + now + ", not " + corner);
                    helper.assertTrue(space.getBlockState(at).is(Blocks.STONE), "the stone was not put back");
                    helper.assertTrue(space.getBlockState(at.below(2)).isAir(), "the glass set since was not cleared");
                    helper.assertTrue(space.getBlockEntity(chestAt) instanceof ChestBlockEntity chest && chest.getItem(0).is(Items.DIAMOND)
                            && chest.getItem(0).getCount() == 3, "the chest did not get its diamonds back");
                    helper.assertTrue(restored.bodies() == 1 && player.position().distanceTo(new Vec3(at.getX() - 2.5, at.getY() + 0.5, at.getZ() - 2.5)) < 0.01,
                            "the player is at " + player.position());
                    helper.assertTrue(player.getDeltaMovement().distanceTo(new Vec3(0.25, 0, 0)) < 1e-6, "the player moves at " + player.getDeltaMovement());
                } finally {
                    ships.forEach(one -> SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED));
                    TestPlayers.remove(player);
                }
            }).thenSucceed();
        });
    }

    /**
     * A vessel still in the level with its blocks as saved keeps its id through a restore (snapshot-keep-ids): it is moved back from where
     * it drifted, stopped as it was saved, and nothing waits; a vessel whose blocks changed since is taken away and comes back as a new one.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aVesselUnchangedSinceTheSnapshotKeepsItsId(GameTestHelper helper) {
        BlockPos at = new BlockPos(679_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, at, 8, () -> {
            String name = "vr_test_" + at.getX();
            ServerSubLevel ship = assemble(space, at.above(3), name);
            ServerSubLevel other = assemble(space, at.below(3), name + "_b");
            helper.assertTrue(ship != null && other != null, "the vessels were not made");
            WorldSnapshot.Snapshot read;
            try {
                WorldSnapshot.write(space.getServer(), SNAPSHOT + "_ids", WorldSnapshot.capture(space, at, 6));
                read = WorldSnapshot.read(space.getServer(), SNAPSHOT + "_ids");
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            helper.assertTrue(read != null && read.vessels().size() == 2, "the file did not keep both vessels");
            Vector3d corner = new Vector3d(read.vessels().stream().filter(v -> ship.getUniqueId().equals(v.id())).findFirst().orElseThrow().corner());
            // The first drifts off, out of the cube and moving; the second gets a block changed in its own frame.
            dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).teleport(
                    new Vector3d(ship.logicalPose().position()).add(0, 10, 0), new org.joml.Quaterniond(ship.logicalPose().orientation()));
            BlockPos changed = StationAssembly.blocksOf(space, other).getFirst();
            space.setBlock(changed, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            AtomicReference<WorldSnapshot.Restored> done = new AtomicReference<>();
            // A speed given in the tick of a teleport is lost (as in the tick of a joint): it is given a few ticks later.
            helper.startSequence().thenIdle(3).thenExecute(() -> com.voidreclaimer.debug.ShipSpeed.set(ship, new Vec3(0, 3, 0))).thenIdle(3).thenExecute(() -> {
                // It really drifts before the restore, or its stop below would prove nothing.
                double drifting = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d()).length();
                helper.assertTrue(drifting > 1.0, "the drifting vessel moves at " + drifting + " b/s, not 3");
                WorldSnapshot.restore(space, read, done::set);
            }).thenWaitUntil(() -> helper.assertTrue(done.get() != null, "the restore has not finished")).thenIdle(5).thenExecute(() -> {
                WorldSnapshot.Restored restored = done.get();
                List<ServerSubLevel> ships = WorldSnapshot.shipsIn(space, WorldSnapshot.box(at, 6));
                try {
                    helper.assertTrue(restored.kept() == 1 && restored.removed() == 1 && restored.vessels() == 2,
                            "kept " + restored.kept() + ", took away " + restored.removed() + ", put back " + restored.vessels());
                    helper.assertTrue(!ship.isRemoved() && ships.contains(ship), "the unchanged vessel was not kept: its id is gone");
                    helper.assertTrue(other.isRemoved(), "the changed vessel was kept");
                    BoundingBox local = BoundingBox.encapsulatingPositions(StationAssembly.blocksOf(space, ship)).orElseThrow();
                    Vector3d now = ship.logicalPose().transformPosition(new Vector3d(local.minX(), local.minY(), local.minZ()));
                    helper.assertTrue(now.distance(corner) < 0.2, "the kept vessel is at " + now + ", not " + corner);
                    Vector3d speed = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(ship).getLinearVelocity(new Vector3d());
                    helper.assertTrue(speed.length() < 0.05, "the kept vessel still moves at " + speed);
                    helper.assertTrue(ships.stream().anyMatch(one -> (name + "_b").equals(one.getName()) && one != other),
                            "the changed vessel did not come back as a new one");
                } finally {
                    ships.forEach(one -> SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED));
                    if (!ship.isRemoved()) {
                        SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                    }
                }
            }).thenSucceed();
        });
    }


    /**
     * {@code debug experiment} (plan n1207a-physics-tools): a known experiment gives its known numbers. From a snapshot of one still vessel,
     * a push of 2 blocks a second up for 40 ticks moves it about 4 blocks at a top of 2, so "moved 3 to 5" holds and "top 50 to 60" fails;
     * the report also goes to the result file.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aKnownExperimentGivesItsKnownNumbers(GameTestHelper helper) {
        BlockPos at = new BlockPos(677_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, at, 8, () -> {
            String name = "vr_test_" + at.getX();
            ServerSubLevel ship = assemble(space, at, name);
            helper.assertTrue(ship != null, "the vessel was not made");
            String experimentName = "gametest_climb";
            com.google.gson.JsonObject json = com.google.gson.JsonParser.parseString("{\"snapshot\": \"" + SNAPSHOT + "_climb\", \"ticks\": 40,"
                    + " \"push\": [{\"vessel\": \"" + name + "\", \"speed\": [0, 2, 0]}],"
                    + " \"expect\": [{\"vessel\": \"" + name + "\", \"moved\": [3, 5]}, {\"vessel\": \"" + name + "\", \"top\": [50, 60]}]}").getAsJsonObject();
            AtomicReference<List<String>> report = new AtomicReference<>();
            try {
                WorldSnapshot.write(space.getServer(), SNAPSHOT + "_climb", WorldSnapshot.capture(space, at, 6));
                com.voidreclaimer.debug.ExperimentRun.write(space.getServer(), experimentName, json);
                var experiment = com.voidreclaimer.debug.ExperimentRun.read(space.getServer(), experimentName);
                helper.assertTrue(experiment != null, "the experiment file was not read back");
                String refused = com.voidreclaimer.debug.ExperimentRun.run(space.getServer(), experimentName, experiment, report::set);
                helper.assertTrue(refused == null, "it would not start: " + refused);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(report.get() != null, "the experiment has not finished")).thenExecute(() -> {
                List<String> lines = report.get();
                try {
                    String moved = lines.stream().filter(line -> line.startsWith("Expect vessel " + name + " moved")).findFirst().orElse("none");
                    helper.assertTrue(moved.endsWith(": holds"), "a climb at 2 b/s for 40 ticks: " + moved + " (" + lines + ")");
                    String top = lines.stream().filter(line -> line.startsWith("Expect vessel " + name + " top")).findFirst().orElse("none");
                    helper.assertTrue(top.endsWith(": fails"), "the wrong guess was not caught: " + top);
                    helper.assertTrue(lines.getLast().equals("1 of 2 expectations hold"), "the count: " + lines.getLast());
                    helper.assertTrue(java.nio.file.Files.readAllLines(com.voidreclaimer.debug.ExperimentRun.file(space.getServer(), experimentName, ".result.txt")).equals(lines),
                            "the result file does not hold the report");
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                } finally {
                    for (ServerSubLevel one : WorldSnapshot.shipsIn(space, WorldSnapshot.box(at, 10))) {
                        SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED);
                    }
                }
                helper.succeed();
            });
        });
    }
    /**
     * {@code debug experiment new} ({@link com.voidreclaimer.debug.ExperimentTemplate}): a starter written from a snapshot of a named vessel,
     * an unnamed one and a player names each, the vessels with a zero push and every one with an expectation, and reads back as an
     * experiment; a second call with the same name, or one from a snapshot there is not, writes nothing.
     */
    @GameTest(template = "empty")
    public static void aStarterExperimentNamesTheSnapshotsVesselsAndPlayers(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var server = space.getServer();
        ServerPlayer player = TestPlayers.join(helper);
        String playerName = player.getGameProfile().getName();
        java.util.UUID unnamedId = java.util.UUID.randomUUID();
        var vessels = List.of(
                new WorldSnapshot.Vessel(java.util.UUID.randomUUID(), "probe_a", new net.minecraft.nbt.CompoundTag(), new Vector3d(), new org.joml.Quaterniond(), new Vector3d(), new Vector3d()),
                new WorldSnapshot.Vessel(unnamedId, "", new net.minecraft.nbt.CompoundTag(), new Vector3d(), new org.joml.Quaterniond(), new Vector3d(), new Vector3d()));
        var bodies = List.of(new WorldSnapshot.Body(player.getUUID(), Vec3.ZERO, 0, 0, Vec3.ZERO));
        String snapshotName = SNAPSHOT + "_template";
        String experimentName = "gametest_template";
        try {
            WorldSnapshot.write(server, snapshotName, new WorldSnapshot.Snapshot(space.dimension(), BlockPos.ZERO, 4, new net.minecraft.nbt.CompoundTag(), vessels, bodies));
            java.nio.file.Path file = com.voidreclaimer.debug.ExperimentRun.file(server, experimentName, ".json");
            java.nio.file.Files.deleteIfExists(file);
            var written = com.voidreclaimer.debug.ExperimentTemplate.write(server, experimentName, snapshotName);
            helper.assertTrue(written.refused() == null, "it refused: " + written.refused());
            var experiment = com.voidreclaimer.debug.ExperimentRun.read(server, experimentName);
            helper.assertTrue(experiment != null && experiment.snapshot().equals(snapshotName), "the starter does not read back from its snapshot");
            String unnamed = unnamedId.toString().substring(0, 8);
            helper.assertTrue(experiment.pushes().equals(List.of(new com.voidreclaimer.debug.Experiment.Push("probe_a", Vec3.ZERO, null),
                    new com.voidreclaimer.debug.Experiment.Push(unnamed, Vec3.ZERO, null))), "not a zero push for each vessel: " + experiment.pushes());
            List<String> subjects = experiment.expects().stream().map(com.voidreclaimer.debug.Experiment.Expect::subject).toList();
            helper.assertTrue(subjects.equals(List.of("vessel probe_a", "vessel " + unnamed, "player " + playerName)),
                    "not an expectation for each vessel and player: " + subjects);
            String before = java.nio.file.Files.readString(file);
            var again = com.voidreclaimer.debug.ExperimentTemplate.write(server, experimentName, snapshotName + "_none");
            helper.assertTrue(again.refused() != null && again.refused().contains("exists already"), "an existing name was not refused: " + again.refused());
            helper.assertTrue(java.nio.file.Files.readString(file).equals(before), "the existing file was written over");
            java.nio.file.Path other = com.voidreclaimer.debug.ExperimentRun.file(server, experimentName + "_b", ".json");
            java.nio.file.Files.deleteIfExists(other);
            var none = com.voidreclaimer.debug.ExperimentTemplate.write(server, experimentName + "_b", snapshotName + "_none");
            helper.assertTrue(none.refused() != null && none.refused().contains("No snapshot"), "a missing snapshot was not refused: " + none.refused());
            helper.assertTrue(!java.nio.file.Files.exists(other), "a file was written from a missing snapshot");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        } finally {
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** Two iron blocks side by side at {@code seed}, assembled into a vessel named {@code name}. */
    private static ServerSubLevel assemble(ServerLevel space, BlockPos seed, String name) {
        space.setBlock(seed, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        space.setBlock(seed.east(), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(seed, space, 10, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, seed, gathered.blocks(), gathered.boundingBox());
        if (ship != null) {
            ship.setName(name);
        }
        return ship;
    }
}
