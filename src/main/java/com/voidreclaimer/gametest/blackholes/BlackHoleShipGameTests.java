package com.voidreclaimer.gametest.blackholes;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleShips;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.core.CoresGone;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestCommands;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.HoldRule;
import com.voidreclaimer.space.hold.Holds;
import com.voidreclaimer.station.StationCoreBlockEntity;
import com.voidreclaimer.station.Stations;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A black hole's edge takes a vessel that crosses it, blocks and all (black holes Phase 2, {@link BlackHoleShips}), by the black hole
 * nearest spawn. The pull's batch, so the mass test never changes the black hole's edge under these; each test's vessel lies on its own
 * side of the middle, apart from the pull test's and from one another: the falling one on -x, the crewed beam on -z, the spared one on +x, the skipping and
 * jumping ones above, and the one moved on purpose above them on +z; those {@code takeNow} is given lie three edges out on -x and +z, and
 * the one whose speed is read three edges straight above.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlackHoleShipGameTests {
    private BlackHoleShipGameTests() {}

    /**
     * A vessel four blocks outside the edge, still, falls in by the pull and is gone for good: no ship, nothing it held on the floor where it
     * was or in its plot, its Backup Core off its owner's list and its station off the level's.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void aVesselThatFallsInIsGoneWithAllItHolds(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(-(hole.edge() + 4), 0, 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
            platform(space, at);
            space.setBlock(at.above(), Blocks.CHEST.defaultBlockState(), 3);
            ((ChestBlockEntity) space.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.DIAMOND, 5));
            space.setBlock(at.above().east(), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            space.setBlock(at.above().west(), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            BackupCoreBlockEntity placed = (BackupCoreBlockEntity) space.getBlockEntity(at.above().east());
            CompoundTag tag = placed.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", owner.getUUID());
            tag.putString("name", "Edge test");
            placed.loadWithComponents(tag, space.registryAccess());
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_falls");
            helper.assertTrue(centre(ship).distanceTo(hole.centre()) > hole.edge(), "the vessel did not start outside the edge");
            BlockPos chest = null;
            BackupCoreBlockEntity core = null;
            StationCoreBlockEntity heart = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof ChestBlockEntity box && box.getItem(0).is(Items.DIAMOND)) {
                    chest = pos.immutable();
                } else if (space.getBlockEntity(pos) instanceof BackupCoreBlockEntity found) {
                    core = found;
                } else if (space.getBlockEntity(pos) instanceof StationCoreBlockEntity found) {
                    heart = found;
                }
            }
            helper.assertTrue(chest != null && core != null && heart != null, "the chest with its diamonds, the Backup Core or the Station Core is not aboard");
            UUID station = heart.id();
            GlobalPos corePos = GlobalPos.of(space.dimension(), core.getBlockPos());
            owner.setData(ModAttachments.BACKUP_CORES, BackupCores.list(owner).with(new BackupCoreList.Entry(corePos, core.name(), core.charges(), Optional.of(core.id()))));
            helper.assertTrue(BackupCores.isListed(space, core), "the core aboard is not on its owner's list");
            BlockPos chestAt = chest;
            Vec3[] last = {centre(ship)};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        if (!ship.isRemoved()) {
                            last[0] = centre(ship);
                        }
                        helper.assertTrue(ship.isRemoved(), "the vessel is still there, " + last[0].distanceTo(hole.centre()) + " blocks from the middle");
                    })
                    .thenIdle(Stations.REFRESH_TICKS + 1)
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_falls"), "no event told of the vessel at the edge");
                            helper.assertTrue(Stations.hearts(space).stream().noneMatch(found -> found.id().equals(station))
                                    && space.getData(ModAttachments.STATIONS).stations().stream().noneMatch(entry -> entry.id().equals(station)),
                                    "the station the edge took is still listed: " + space.getData(ModAttachments.STATIONS));
                            helper.assertTrue(last[0].distanceTo(hole.centre()) < hole.edge() + 1.0, "the vessel was taken "
                                    + last[0].distanceTo(hole.centre()) + " blocks from the middle, outside the edge of " + hole.edge());
                            helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(last[0], last[0]).inflate(32.0)).isEmpty(), "items fell where the vessel was");
                            helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(chestAt).inflate(16.0)).isEmpty(), "items fell in the vessel's plot");
                            BackupCoreList list = BackupCores.list(owner);
                            helper.assertTrue(list.get(corePos).isEmpty() && list.waiting().stream().noneMatch(entry -> entry.pos().equals(corePos)),
                                    "the core the edge took is still on its owner's list: " + list);
                        } finally {
                            TestPlayers.remove(owner);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * The same fall with the core's owner away (the owner's answer, 2026-11-19, {@code n1118g-core-gone-offline}): the edge writes the core's
     * place down as it takes the vessel, and the owner, back at login, finds it off their list, which {@code BackupCores.refresh} alone
     * could not do (a place in a plot with no ship reads as an unloaded ship, whose core stays). On the +z side of the middle, the one
     * side no other test here uses.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void aVesselThatFallsInTakesItsCoreOffTheListOfAnOwnerWhoWasAway(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(0, 0, hole.edge() + 4));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
            UUID ownerId = owner.getUUID();
            platform(space, at);
            space.setBlock(at.above(), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            BackupCoreBlockEntity placed = (BackupCoreBlockEntity) space.getBlockEntity(at.above());
            CompoundTag tag = placed.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", ownerId);
            tag.putString("name", "Away test");
            placed.loadWithComponents(tag, space.registryAccess());
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_falls_away");
            BackupCoreBlockEntity core = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof BackupCoreBlockEntity found) {
                    core = found;
                }
            }
            helper.assertTrue(core != null, "the Backup Core is not aboard");
            GlobalPos corePos = GlobalPos.of(space.dimension(), core.getBlockPos());
            owner.setData(ModAttachments.BACKUP_CORES, BackupCores.list(owner).with(new BackupCoreList.Entry(corePos, core.name(), core.charges(), Optional.of(core.id()))));
            helper.assertTrue(BackupCores.isListed(space, core), "the core aboard is not on its owner's list");
            // The owner leaves, with the core on their saved list.
            TestPlayers.remove(owner);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "the vessel is still there"))
                    .thenExecute(() -> helper.assertTrue(CoresGone.of(space.getServer(), ownerId).contains(corePos),
                            "the edge did not write the core's place down: " + CoresGone.of(space.getServer(), ownerId)))
                    .thenExecute(() -> {
                        ServerPlayer back = TestPlayers.joinAs(helper, ownerId);
                        try {
                            BackupCoreList list = BackupCores.list(back);
                            helper.assertTrue(list.get(corePos).isEmpty() && list.waiting().stream().noneMatch(entry -> entry.pos().equals(corePos)),
                                    "the core the edge took is still on its owner's list at login: " + list);
                            helper.assertTrue(CoresGone.of(space.getServer(), ownerId).isEmpty(),
                                    "the places stayed written down after the owner came back: " + CoresGone.of(space.getServer(), ownerId));
                        } finally {
                            TestPlayers.remove(back);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * A pilot seated at the Helm, a body held in the vessel's frame and a cow held there too go with the vessel though all are outside the
     * edge: the vessel is a beam whose middle is inside and whose far end, where they are, is not, so only the vessel's crossing can take
     * them. Each is unseated or let go before it is taken as a thing that crossed (so an addon that spares one is told of it already off
     * the ship), which leaves nothing. So does a cow on a Create seat aboard, whose seat stands in the vessel's plot, and a cow held in the
     * vessel's frame far off its side, on a block of the world's, past where the edge looks for those standing on it ({@code BlackHoleShips.NEAR}).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void theCrewGoWithTheVesselTheEdgeTakes(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        int half = 5;
        BlockPos at = BlockPos.containing(hole.centre().add(0, 0, -(hole.edge() - 2.0)));
        BlockPos far = at.offset(0, 0, -half);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(0, 0, -half), at.offset(0, 0, half))) {
                space.setBlock(pos, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            }
            space.setBlock(far.above(), ModBlocks.HELM.get().defaultBlockState(), 3);
            space.setBlock(far.above().east(), AllBlocks.SEATS.get(DyeColor.WHITE).get().defaultBlockState(), 3);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_crewed");
            helper.assertTrue(centre(ship).distanceTo(hole.centre()) < hole.edge(), "the vessel's middle is not inside the edge");
            BlockPos helmPos = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof HelmBlockEntity) {
                    helmPos = pos.immutable();
                }
            }
            helper.assertTrue(helmPos != null, "no Helm aboard");
            // A seat has no block entity to find it by: it stands beside the Helm, in the plot as in the world.
            BlockPos seatPos = helmPos.east();
            helper.assertTrue(space.getBlockState(seatPos).getBlock() instanceof SeatBlock, "no seat aboard beside the Helm: " + space.getBlockState(seatPos));
            Vec3 seat = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(helmPos));
            ServerPlayer pilot = TestPlayers.survivalInDeepSpace(helper, seat.x, seat.y + 1, seat.z);
            Vec3 standing = Vec3.atBottomCenterOf(far.above().south());
            ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
            for (ServerPlayer player : new ServerPlayer[] {pilot, held}) {
                // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
                player.hasChangedDimension();
                player.addTag(TestEventListeners.CREW_CHECK);
            }
            helper.assertTrue(((HelmBlockEntity) space.getBlockEntity(helmPos)).seat(pilot), "the pilot could not sit at the Helm");
            Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
            Vec3 grazing = Vec3.atBottomCenterOf(far.above().south(2));
            Cow cow = EntityType.COW.create(space);
            cow.moveTo(grazing.x, grazing.y, grazing.z, 0, 0);
            cow.addTag(TestEventListeners.CREW_CHECK);
            space.addFreshEntity(cow);
            Holds.hold(cow, ship, Direction.UP, HeldDecks.PULL);
            // A cow held in the frame 40 blocks off the vessel's side, standing on a block of the world's, in a chunk of its own forced.
            BlockPos pasture = far.offset(40, 0, 0);
            ChunkPos pastureChunk = new ChunkPos(pasture);
            space.setChunkForced(pastureChunk.x, pastureChunk.z, true);
            space.setBlock(pasture, Blocks.IRON_BLOCK.defaultBlockState(), 2);
            Vec3 afield = Vec3.atBottomCenterOf(pasture.above());
            Cow stray = EntityType.COW.create(space);
            stray.moveTo(afield.x, afield.y, afield.z, 0, 0);
            stray.addTag(TestEventListeners.CREW_CHECK);
            space.addFreshEntity(stray);
            Holds.hold(stray, ship, Direction.UP, HeldDecks.PULL);
            // A cow on a Create seat aboard: the seat's entity stands in the vessel's plot, and the cow rides it.
            Cow seated = EntityType.COW.create(space);
            Vec3 seatAt = ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(seatPos));
            seated.moveTo(seatAt.x, seatAt.y, seatAt.z, 0, 0);
            seated.addTag(TestEventListeners.CREW_CHECK);
            space.addFreshEntity(seated);
            SeatBlock.sitDown(space, seatPos, seated);
            Entity cushion = seated.getVehicle();
            String seatOf = "seat " + cushion + " tracked " + dev.ryanhcode.sable.Sable.HELPER.getTrackingOrVehicleSubLevel(seated);
            helper.assertTrue(cushion instanceof SeatEntity, "the cow did not sit on the seat: " + cushion);
            // The held ones go only by our own crew count: Sable must not already track them, or the count is not what is tested.
            com.voidreclaimer.gametest.ships.AeronauticsGameTests.assertUntracked(helper, held, "the body held in the vessel's frame");
            com.voidreclaimer.gametest.ships.AeronauticsGameTests.assertUntracked(helper, cow, "the cow held in the vessel's frame");
            helper.assertTrue(pilot.position().distanceTo(hole.centre()) > hole.edge() && held.position().distanceTo(hole.centre()) > hole.edge()
                    && cow.getBoundingBox().getCenter().distanceTo(hole.centre()) > hole.edge() && seatAt.distanceTo(hole.centre()) > hole.edge() + 1,
                    "the crew and the cows did not start outside the edge");
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "the vessel whose middle is inside the edge is still there"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_crewed"), "no event told of the vessel at the edge");
                            helper.assertTrue(pilot.getVehicle() == null, "the pilot is still seated: " + pilot.getVehicle());
                            helper.assertTrue(!Holds.isHeld(held), "the body held aboard is still held");
                            DamageSource cowLast = cow.getLastDamageSource();
                            helper.assertTrue(cow.isDeadOrDying() && cowLast != null && cowLast.is(ModDamageTypes.BLACK_HOLE),
                                    "the cow held aboard was not taken with the vessel: " + (cowLast == null ? "no damage" : cowLast.getMsgId()));
                            helper.assertTrue(!Holds.isHeld(cow) && cow.getTags().contains(TestEventListeners.CREW_FREE), "the cow was still held when the edge took it");
                            DamageSource seatedLast = seated.getLastDamageSource();
                            helper.assertTrue(seated.isDeadOrDying() && seatedLast != null && seatedLast.is(ModDamageTypes.BLACK_HOLE),
                                    "the cow on the seat was not taken with the vessel: " + (seatedLast == null ? "no damage" : seatedLast.getMsgId())
                                    + ", at " + seated.position() + "; " + seatOf + "; the seat removed " + cushion.isRemoved());
                            helper.assertTrue(seated.getVehicle() == null && seated.getTags().contains(TestEventListeners.CREW_FREE), "the cow was still seated when the edge took it");
                            helper.assertTrue(cushion.isRemoved(), "the seat's entity outlived the vessel, at " + cushion.position());
                            DamageSource strayLast = stray.getLastDamageSource();
                            helper.assertTrue(stray.isDeadOrDying() && strayLast != null && strayLast.is(ModDamageTypes.BLACK_HOLE),
                                    "the cow held in the frame far off the vessel's side was not taken with it: "
                                    + (strayLast == null ? "no damage" : strayLast.getMsgId()) + ", at " + stray.position() + ", held " + Holds.isHeld(stray));
                            helper.assertTrue(!Holds.isHeld(stray) && stray.getTags().contains(TestEventListeners.CREW_FREE), "the far cow was still held when the edge took it");
                            for (ServerPlayer player : new ServerPlayer[] {pilot, held}) {
                                String who = player == pilot ? "the pilot" : "the body held aboard";
                                DamageSource last = player.getLastDamageSource();
                                helper.assertTrue(player.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                        who + " was not taken with the vessel: " + (last == null ? "no damage" : last.getMsgId()));
                                helper.assertTrue(TestEventListeners.GONE.remove(player.getUUID()), "no event said " + who + "'s main body is gone");
                                helper.assertTrue(player.getTags().contains(TestEventListeners.CREW_FREE), who + " was still aboard when the edge took it");
                            }
                        } finally {
                            for (ServerPlayer player : new ServerPlayer[] {pilot, held}) {
                                player.setData(ModAttachments.LINK, LinkState.NONE);
                                TestPlayers.remove(player);
                            }
                            stray.discard();
                            space.setBlock(pasture, Blocks.AIR.defaultBlockState(), 2);
                            space.setChunkForced(pastureChunk.x, pastureChunk.z, false);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * An addon that cancels the crossing ({@code ShipCrossedBlackHoleEvent}) keeps the vessel inside the edge, and is asked again each
     * tick; once it no longer cancels, the edge takes the vessel. A body and a cow held aboard, inside the edge too, are kept with it (their
     * own crossing does not count aboard) and go with it; held by the rule, the body's hold says it left ({@code BodyHoldEvent.Leave}).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "black_hole_pull")
    public static void anAddonCanKeepAVesselAtTheEdge(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(hole.edge() / 2.0, 0, 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, TestEventListeners.SPARED_SHIP);
            Vec3 standing = Vec3.atBottomCenterOf(at.above());
            ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
            // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
            held.hasChangedDimension();
            held.addTag(TestEventListeners.CREW_CHECK);
            Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
            Vec3 grazing = Vec3.atBottomCenterOf(at.above().north());
            Cow cow = EntityType.COW.create(space);
            cow.moveTo(grazing.x, grazing.y, grazing.z, 0, 0);
            space.addFreshEntity(cow);
            Holds.hold(cow, ship, Direction.UP, HeldDecks.PULL);
            helper.assertTrue(held.getBoundingBox().getCenter().distanceTo(hole.centre()) < hole.edge()
                    && cow.getBoundingBox().getCenter().distanceTo(hole.centre()) < hole.edge(), "the body and the cow aboard are not inside the edge");
            helper.startSequence()
                    .thenIdle(10)
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove(TestEventListeners.SPARED_SHIP), "no event told of the vessel at the edge");
                            helper.assertTrue(!ship.isRemoved(), "a vessel the event was cancelled for was taken");
                            // A tick of the body's own, inside the edge: aboard, the vessel's crossing decides, and the vessel is kept.
                            held.doTick();
                            helper.assertTrue(!held.isDeadOrDying(), "a body aboard a vessel an addon keeps was taken by its own crossing");
                            helper.assertTrue(!cow.isRemoved() && !cow.isDeadOrDying(), "a cow aboard a vessel an addon keeps was taken by its own crossing");
                            // Let go now, in the tick the edge takes the vessel, a hold of the rule's own says it left.
                            Holds.of(held).byRule = true;
                            held.addTag(TestEventListeners.COUNT_HOLD);
                            ship.setName("vr_test_edge_let_go");
                        } catch (RuntimeException e) {
                            held.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(held);
                            throw e;
                        }
                    })
                    .thenWaitUntil(() -> helper.assertTrue(ship.isRemoved(), "a vessel no addon keeps any more is still there"))
                    .thenExecute(() -> {
                        try {
                            helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_let_go"), "no event told of the vessel let go");
                            DamageSource last = held.getLastDamageSource();
                            helper.assertTrue(held.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                    "the body aboard was not taken with the vessel: " + (last == null ? "no damage" : last.getMsgId()));
                            helper.assertTrue(held.getTags().contains(TestEventListeners.CREW_FREE), "the body aboard was still held when the edge took it");
                            DamageSource cowLast = cow.getLastDamageSource();
                            helper.assertTrue(cow.isDeadOrDying() && cowLast != null && cowLast.is(ModDamageTypes.BLACK_HOLE),
                                    "the cow aboard was not taken with the vessel: " + (cowLast == null ? "no damage" : cowLast.getMsgId()));
                            int leaves = held.getPersistentData().getInt(TestEventListeners.LEAVES);
                            helper.assertTrue(leaves == 1, "the rule's hold said it left " + leaves + " times, not once");
                            helper.assertTrue(TestEventListeners.GONE.remove(held.getUUID()), "no event said the body aboard's main body is gone");
                        } finally {
                            held.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(held);
                        }
                        helper.succeed();
                    });
        });
    }

    /**
     * A vessel that skips over the edge between two ticks is taken: moved in one tick across a chord of the edge, from a point outside it
     * to another outside it, its path passed inside (the bodies' rule). Above the middle, apart from the other tests' vessels. The chord's
     * ends are 2.5 blocks out and it is checked within two ticks of the move: the pull (about 90 blocks a second squared there, by a medium
     * black hole) moves a vessel under a block in the ticks the test waits, so only the path can take it.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aVesselThatSkipsOverTheEdgeInOneTickIsTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        // A 30-block move, under the jump rule's 32 even with a tick's fall added, whose ends are 2.5 blocks out.
        double half = 15.0;
        double height = Math.sqrt((r + 2.5) * (r + 2.5) - half * half);
        helper.assertTrue(height < r - 1.0, "the black hole is too big for a 30-block chord to pass inside its edge");
        Vec3 from = hole.centre().add(-half, height, 0);
        Vec3 to = hole.centre().add(half, height, 0);
        BlockPos at = BlockPos.containing(from);
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(hole.centre().add(0, height, 0)), 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_skips");
            helper.assertTrue(centre(ship).distanceTo(hole.centre()) > r + 2.0 && to.distanceTo(hole.centre()) > r + 2.0, "the chord's ends are not outside the edge");
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(!ship.isRemoved(), "a vessel outside the edge was taken");
                        Vec3 shift = to.subtract(from);
                        Vector3dc now = ship.logicalPose().position();
                        RigidBodyHandle.of(ship).teleport(new Vector3d(now.x() + shift.x, now.y() + shift.y, now.z() + shift.z),
                                new Quaterniond(ship.logicalPose().orientation()));
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(ship.isRemoved(), "a vessel whose path passed inside the edge is still there, "
                                + centre(ship).distanceTo(hole.centre()) + " blocks from the middle");
                        helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_skips"), "no event told of the vessel at the edge");
                        helper.succeed();
                    });
        });
    }

    /**
     * A vessel moved further in one tick than the jump rule's 32 blocks has jumped, as a body that teleports has: only where it lands
     * counts, so one moved across a chord of the edge, 40 blocks from a point 3 blocks outside it to another, is not taken. Above the
     * middle on a chord across the skipping one's, 4 blocks lower; checked within two ticks of the move, before the pull brings it in.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aVesselThatJumpsPastTheEdgeIsNotTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        double half = 20.0;
        double height = Math.sqrt((r + 3.0) * (r + 3.0) - half * half);
        helper.assertTrue(height < r - 1.0, "the black hole is too big for a 40-block chord to pass inside its edge");
        Vec3 from = hole.centre().add(0, height, -half);
        Vec3 to = hole.centre().add(0, height, half);
        BlockPos at = BlockPos.containing(from);
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(hole.centre().add(0, height, 0)), 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_jumps");
            helper.assertTrue(centre(ship).distanceTo(hole.centre()) > r + 2.5 && to.distanceTo(hole.centre()) > r + 2.5, "the chord's ends are not outside the edge");
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(!ship.isRemoved(), "a vessel outside the edge was taken");
                        Vec3 shift = to.subtract(from);
                        Vector3dc now = ship.logicalPose().position();
                        RigidBodyHandle.of(ship).teleport(new Vector3d(now.x() + shift.x, now.y() + shift.y, now.z() + shift.z),
                                new Quaterniond(ship.logicalPose().orientation()));
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(!ship.isRemoved() && !TestEventListeners.SHIPS_AT_EDGE.contains("vr_test_edge_jumps"),
                                "a vessel that jumped past the edge was taken");
                        helper.assertTrue(centre(ship).distanceTo(hole.centre()) > r + 1.0, "the vessel did not land outside the edge: "
                                + centre(ship).distanceTo(hole.centre()) + " blocks from the middle");
                        // Done with: the edge may take it, and its word of it is no test's.
                        SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                        helper.succeed();
                    });
        });
    }

    /**
     * The orbit catch-up's hook (black holes Phase 5): {@code BlackHoleShips.takeNow} takes a vessel far outside the edge as a live crossing
     * takes one. The event is posted, the vessel is gone, a body and a pig held aboard are taken as things that crossed, the diamonds in a
     * chest aboard fall nowhere, and the Backup Core aboard is off its owner's list. Three edges and 20 blocks out on -x, past the falling
     * one; at once, in the tick the vessel is made, so the pull plays no part.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void takeNowTakesAVesselAsACrossingDoes(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(-(3 * hole.edge() + 20), 0, 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, 0, 0, 0);
            platform(space, at);
            space.setBlock(at.above(), Blocks.CHEST.defaultBlockState(), 3);
            ((ChestBlockEntity) space.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.DIAMOND, 5));
            space.setBlock(at.above().east(), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            BackupCoreBlockEntity placed = (BackupCoreBlockEntity) space.getBlockEntity(at.above().east());
            CompoundTag tag = placed.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", owner.getUUID());
            tag.putString("name", "Take now test");
            placed.loadWithComponents(tag, space.registryAccess());
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_taken_now");
            BlockPos chest = null;
            BackupCoreBlockEntity core = null;
            for (BlockPos pos : Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(pos) instanceof ChestBlockEntity box && box.getItem(0).is(Items.DIAMOND)) {
                    chest = pos.immutable();
                } else if (space.getBlockEntity(pos) instanceof BackupCoreBlockEntity found) {
                    core = found;
                }
            }
            helper.assertTrue(chest != null && core != null, "the chest with its diamonds or the Backup Core is not aboard");
            GlobalPos corePos = GlobalPos.of(space.dimension(), core.getBlockPos());
            owner.setData(ModAttachments.BACKUP_CORES, BackupCores.list(owner).with(new BackupCoreList.Entry(corePos, core.name(), core.charges(), Optional.of(core.id()))));
            helper.assertTrue(BackupCores.isListed(space, core), "the core aboard is not on its owner's list");
            Vec3 standing = Vec3.atBottomCenterOf(at.above().north());
            ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
            // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
            held.hasChangedDimension();
            held.addTag(TestEventListeners.CREW_CHECK);
            Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
            Vec3 grazing = Vec3.atBottomCenterOf(at.above().south());
            Pig pig = EntityType.PIG.create(space);
            pig.moveTo(grazing.x, grazing.y, grazing.z, 0, 0);
            pig.addTag(TestEventListeners.CREW_CHECK);
            space.addFreshEntity(pig);
            Holds.hold(pig, ship, Direction.UP, HeldDecks.PULL);
            Vec3 where = centre(ship);
            BlockPos chestAt = chest;
            try {
                helper.assertTrue(BlackHoleShips.takeNow(ship, hole), "takeNow did not take the vessel");
                helper.assertTrue(ship.isRemoved(), "the vessel takeNow took is still there");
                helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_taken_now"), "no event told of the vessel takeNow took");
                DamageSource last = held.getLastDamageSource();
                helper.assertTrue(held.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                        "the body held aboard was not taken with the vessel: " + (last == null ? "no damage" : last.getMsgId()));
                helper.assertTrue(TestEventListeners.GONE.remove(held.getUUID()), "no event said the held body's main body is gone");
                helper.assertTrue(!Holds.isHeld(held) && held.getTags().contains(TestEventListeners.CREW_FREE), "the body was still held when it was taken");
                DamageSource pigLast = pig.getLastDamageSource();
                helper.assertTrue(pig.isDeadOrDying() && pigLast != null && pigLast.is(ModDamageTypes.BLACK_HOLE),
                        "the pig held aboard was not taken with the vessel: " + (pigLast == null ? "no damage" : pigLast.getMsgId()));
                helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(where, where).inflate(32.0)).isEmpty(), "items fell where the vessel was");
                helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(chestAt).inflate(16.0)).isEmpty(), "items fell in the vessel's plot");
                BackupCoreList list = BackupCores.list(owner);
                helper.assertTrue(list.get(corePos).isEmpty() && list.waiting().stream().noneMatch(entry -> entry.pos().equals(corePos)),
                        "the core takeNow took is still on its owner's list: " + list);
            } finally {
                held.setData(ModAttachments.LINK, LinkState.NONE);
                TestPlayers.remove(held);
                TestPlayers.remove(owner);
                // A failed take must not leave its vessel to fall in along -x, through the falling one's spot.
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                if (!pig.isRemoved()) {
                    pig.discard();
                }
            }
            helper.succeed();
        });
    }

    /**
     * {@code BlackHoleShips.takeNow} asks addons first: one that cancels the crossing keeps the vessel, and the body held aboard stays held
     * and whole. Three edges and 20 blocks out on +z, past the vessel whose owner was away.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void takeNowLeavesAVesselAnAddonSpares(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(0, 0, 3 * hole.edge() + 20));
        String name = TestEventListeners.SPARED_SHIP + "_now";
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, name);
            Vec3 standing = Vec3.atBottomCenterOf(at.above());
            ServerPlayer held = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
            held.hasChangedDimension();
            held.addTag(TestEventListeners.CREW_CHECK);
            Holds.hold(held, ship, Direction.UP, HeldDecks.PULL);
            try {
                helper.assertTrue(!BlackHoleShips.takeNow(ship, hole), "takeNow took a vessel an addon spared");
                helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove(name), "no event asked of the vessel takeNow was given");
                helper.assertTrue(!ship.isRemoved(), "the vessel an addon spared is gone");
                helper.assertTrue(!held.isDeadOrDying() && Holds.isHeld(held), "the body held aboard the spared vessel was taken or let go");
            } finally {
                TestPlayers.remove(held);
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
            }
            helper.succeed();
        });
    }

    /**
     * A player held to the world's blocks who stands on a vessel's deck goes with the vessel the edge takes, as one held in its frame does
     * (the owner's answer {@code n1129l-away-world-held-deck}; {@code BlackHoleShips.crewOf} finds such a body through {@code Holds.vesselOf};
     * known issue {@code held-deck-aboard-player-untested} until 2026-11-30, when only a pig had been asked {@code vesselOf}). The player
     * stands on a deck by its client's claims, is aboard it, and {@code BlackHoleShips.takeNow} takes it with the deck as a thing that
     * crossed, let go first. Far from any black hole, among the held decks' tests at 341,000 230 6,000: at three edges out from the
     * hole the player never stood on the deck's top (the first try); {@code takeNow} takes a vessel anywhere.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aPlayerHeldToTheWorldOnTheDeckGoesWithTheVessel(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = new BlockPos(341_000, 230, 6_000);
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 3, new Quaterniond(), (level, top) -> {});
            ServerSubLevel ship = deck.ship();
            ship.setName("vr_test_edge_world_held");
            helper.runAfterDelay(5, () -> {
                // Half a block over the deck, then its client's claims put its feet on it, as the sinking deck's test does: claimed where it
                // already stood, on the deck from the start, it never counted as standing (the first try of this test).
                Vec3 world = deck.world(deck.local(1.0, 0.5, 0.0));
                Vec3 spot = deck.local(1.0, 0.0, 0.0);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, world.x, world.y, world.z);
                // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
                player.hasChangedDimension();
                player.addTag(TestEventListeners.CREW_CHECK);
                player.setData(ModAttachments.FLIGHT_INPUT, com.voidreclaimer.flight.FlightInput.NONE);
                Holds.holdInWorld(player, Direction.UP, HeldDecks.PULL, HoldRule.axis(Direction.UP));
                String[] facts = {"no claim yet"};
                helper.startSequence()
                        .thenWaitUntil(() -> {
                            // Its client's claim: the feet on the deck's spot; the server sees ships through the player's own watch.
                            player.doTick();
                            com.voidreclaimer.body.ShipMotion.watch(player);
                            Hold hold = Holds.of(player);
                            if (hold != null) {
                                Holds.acceptMove(player, new com.voidreclaimer.network.HeldMovePayload(hold.ship, hold.up, ship.logicalPose().transformPosition(spot), Vec3.ZERO));
                            }
                            Hold now = Holds.of(player);
                            var aboard = BlackHoleShips.vesselOf(player);
                            facts[0] = "held " + (now != null) + ", to the world " + (now != null && Holds.isWorld(now.ship)) + ", up "
                                    + (now == null ? "none" : now.up) + ", standing " + (now != null && now.grounded) + ", the player "
                                    + ship.logicalPose().transformPositionInverse(player.position()).subtract(spot) + " off its spot on the deck "
                                    + ship.getUniqueId() + ", aboard " + (aboard == null ? "none" : aboard.getUniqueId());
                            helper.assertTrue(now != null && Holds.isWorld(now.ship) && now.grounded && aboard == ship,
                                    "the player held to the world's blocks never stood aboard the deck: " + facts[0]);
                        })
                        .thenExecute(() -> {
                            try {
                                helper.assertTrue(BlackHoleShips.takeNow(ship, hole), "takeNow did not take the vessel");
                                helper.assertTrue(ship.isRemoved(), "the vessel takeNow took is still there");
                                helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove("vr_test_edge_world_held"), "no event told of the vessel takeNow took");
                                DamageSource last = player.getLastDamageSource();
                                helper.assertTrue(player.isDeadOrDying() && last != null && last.is(ModDamageTypes.BLACK_HOLE),
                                        "the player held to the world's blocks on the deck was not taken with the vessel (" + facts[0] + "): "
                                        + (last == null ? "no damage" : last.getMsgId()));
                                helper.assertTrue(TestEventListeners.GONE.remove(player.getUUID()), "no event said the player's main body is gone");
                                helper.assertTrue(!Holds.isHeld(player) && player.getTags().contains(TestEventListeners.CREW_FREE),
                                        "the player was still held to the world's blocks when it was taken");
                            } finally {
                                player.setData(ModAttachments.LINK, LinkState.NONE);
                                Holds.release(player);
                                TestPlayers.remove(player);
                                // A failed take must not leave its vessel behind.
                                if (!ship.isRemoved()) {
                                    deck.remove(space);
                                }
                            }
                            helper.succeed();
                        });
            });
        });
    }

    /**
     * A vessel moved on purpose ({@code BlackHoleShips.moved}, as the orbit catch-up and a jump do) across a chord of the edge in one
     * tick is not taken: the edge draws its next path from where it was put. The skipping one's chord, moved the same 30 blocks, is the
     * control. Above the middle like it, seven blocks off it on +z, its chord dipping inside the edge as far; below the middle is the loose
     * things' ({@code BlackHoleLooseGameTests}).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aVesselMovedOnPurposeAcrossTheEdgeIsNotTaken(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double r = hole.edge();
        double half = 15.0;
        double aside = 7.0;
        double height = Math.sqrt((r + 2.5) * (r + 2.5) - half * half - aside * aside);
        helper.assertTrue(!Double.isNaN(height) && Math.hypot(height, aside) < r - 1.0,
                "the black hole is too small or too big for a 30-block chord seven blocks aside to pass inside its edge");
        Vec3 from = hole.centre().add(-half, height, aside);
        Vec3 to = hole.centre().add(half, height, aside);
        BlockPos at = BlockPos.containing(from);
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(hole.centre().add(0, height, aside)), 3, () -> {
            platform(space, at);
            ServerSubLevel ship = assemble(helper, space, at, "vr_test_edge_moved");
            helper.assertTrue(centre(ship).distanceTo(hole.centre()) > r + 2.0 && to.distanceTo(hole.centre()) > r + 2.0, "the chord's ends are not outside the edge");
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(!ship.isRemoved(), "a vessel outside the edge was taken");
                        Vec3 shift = to.subtract(from);
                        Vector3dc now = ship.logicalPose().position();
                        RigidBodyHandle.of(ship).teleport(new Vector3d(now.x() + shift.x, now.y() + shift.y, now.z() + shift.z),
                                new Quaterniond(ship.logicalPose().orientation()));
                        BlackHoleShips.moved(ship.getUniqueId(), centre(ship));
                    })
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(!ship.isRemoved() && !TestEventListeners.SHIPS_AT_EDGE.contains("vr_test_edge_moved"),
                                "a vessel moved on purpose across a chord of the edge was taken");
                        helper.assertTrue(centre(ship).distanceTo(hole.centre()) > r + 1.0, "the vessel did not land outside the edge: "
                                + centre(ship).distanceTo(hole.centre()) + " blocks from the middle");
                        SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                        helper.succeed();
                    });
        });
    }

    /**
     * A body reads a vessel the pull speeds up at its speed now, not at its speed half a second before (known issue L154). Three edges out
     * the pull speeds a vessel up by about 0.03 of a block a tick every tick, and {@code body.ShipMotion.speedAt}, the speed a body flies
     * by aboard, was the plain average over 20 ticks: the speed 10 ticks before, about 6 blocks a second slow, so a body floating inside
     * with the dampener on drifted toward a wall at that. Read each tick as a body aboard would, from the deck's first tick to its 22nd,
     * the reading is held within a block a second of Sable's own speed at the same point. What it is off by is mostly the pull growing
     * as the deck falls in (about 0.015 a tick by then), which a vessel on a steady orbit hardly has. Straight above the middle the deck
     * falls within its own chunks, about 10 blocks, far outside the inner band.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void aVesselThePullSpeedsUpIsReadAtItsSpeedNow(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos at = BlockPos.containing(hole.centre().add(0, 3 * hole.edge(), 0));
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            // Cleared 16 blocks round, the way down included, so nothing the world holds there meets the deck as it falls.
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, 14, new Quaterniond(), (level, top) -> {});
            ServerSubLevel ship = deck.ship();
            ship.setName("vr_test_speeding_up");
            long start = space.getGameTime();
            String[] facts = {"not read yet"};
            double[] off = {Double.NaN};
            double[] speedingUp = {0.0};
            double[] growing = {0.0};
            Vec3[] before = {null};
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        Vec3 point = deck.world(deck.local(0.0, 0.0, 0.0));
                        Vec3 lastStep = before[0] == null ? Vec3.ZERO : point.subtract(before[0]);
                        before[0] = point;
                        Vec3 read = com.voidreclaimer.body.ShipMotion.speedAt(space, ship, point);
                        Vec3 sable = com.voidreclaimer.api.ship.ShipMotion.pointVelocity(space, ship.getUniqueId(), point).scale(1.0 / 20.0);
                        double speedingUpNow = com.voidreclaimer.api.ship.ShipMotion.acceleration(space, ship.getUniqueId()).length() / 400.0;
                        growing[0] = speedingUpNow - speedingUp[0];
                        speedingUp[0] = speedingUpNow;
                        off[0] = read.distanceTo(sable);
                        facts[0] = String.format(java.util.Locale.ROOT, "%d ticks in, %.1f blocks from the middle (edge %.1f): read %s a tick, Sable's %s,"
                                + " %.4f off, the deck's last step %s; speeding up by %.4f a tick each tick, and that by %.5f more each tick",
                                space.getGameTime() - start, point.distanceTo(hole.centre()), hole.edge(), read, sable, off[0], lastStep, speedingUp[0],
                                growing[0]);
                        helper.assertTrue(space.getGameTime() - start >= 22, "still falling: " + facts[0]);
                    })
                    .thenExecute(() -> {
                        deck.remove(space);
                        VoidReclaimer.LOGGER.info("BLACK HOLE speeding up: {}", facts[0]);
                        helper.assertTrue(speedingUp[0] > 0.01, "the pull did not speed the deck up enough to test anything: " + facts[0]);
                        helper.assertTrue(off[0] < 0.05, "a body reads the deck's speed more than a block a second off Sable's: " + facts[0]);
                        helper.succeed();
                    });
        });
    }

    /** The black hole nearest spawn: the one these tests fly at. */
    /**
     * {@code debug ship remove-as-edge} (backlog item n1201d-debug-sable-remove) takes a vessel through the edge's own entry: a call with
     * no such vessel, or with no player to look, is refused and leaves it; named, the vessel is asked about as a crossing
     * ({@code ShipCrossedBlackHoleEvent}, by the black hole nearest it), removed as Sable's REMOVED with the chest aboard, and the pig held
     * aboard is taken as a thing that crossed, as {@code takeNow} does. Three edges and 20 blocks out on +x and -z, apart from the others.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "black_hole_pull")
    public static void removeAsEdgeTakesAVesselAsTheEdgeDoes(GameTestHelper helper) {
        BlackHoles.Hole hole = hole(helper);
        ServerLevel space = TestPlayers.deepSpace(helper);
        double out = 3 * hole.edge() + 20;
        BlockPos at = BlockPos.containing(hole.centre().add(out, 0, -out));
        String name = "vr_test_edge_remove_cmd";
        TestAreas.inEntityTickingArea(helper, space, at, 3, () -> {
            platform(space, at);
            space.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(at.above(), Blocks.CHEST.defaultBlockState(), 3);
            ((ChestBlockEntity) space.getBlockEntity(at.above())).setItem(0, new ItemStack(Items.DIAMOND, 5));
            ServerSubLevel ship = assemble(helper, space, at, name);
            Vec3 grazing = Vec3.atBottomCenterOf(at.above().south());
            Pig pig = EntityType.PIG.create(space);
            pig.moveTo(grazing.x, grazing.y, grazing.z, 0, 0);
            pig.addTag(TestEventListeners.CREW_CHECK);
            space.addFreshEntity(pig);
            Holds.hold(pig, ship, Direction.UP, HeldDecks.PULL);
            CommandSourceStack source = space.getServer().createCommandSourceStack().withLevel(space).withPosition(centre(ship))
                    .withPermission(Commands.LEVEL_GAMEMASTERS);
            try {
                List<String> none = TestCommands.run(source, "void_reclaimer debug ship remove-as-edge vr_test_edge_no_such_vessel");
                helper.assertTrue(none.size() == 1 && none.get(0).startsWith("No loaded vessel"), "a call naming no vessel was not refused: " + none);
                List<String> unlooked = TestCommands.run(source, "void_reclaimer debug ship remove-as-edge");
                helper.assertTrue(!unlooked.isEmpty() && unlooked.stream().noneMatch(line -> line.startsWith("Took")),
                        "a call with no player to look took something: " + unlooked);
                helper.assertTrue(!ship.isRemoved() && !TestEventListeners.SHIPS_AT_EDGE.contains(name), "a refused call took the vessel or asked about it");
                List<String> lines = TestCommands.run(source, "void_reclaimer debug ship remove-as-edge " + name);
                helper.assertTrue(ship.isRemoved(), "the vessel the command took is still there: " + lines);
                helper.assertTrue(TestEventListeners.SHIPS_AT_EDGE.remove(name), "no ShipCrossedBlackHoleEvent asked of the vessel the command took");
                helper.assertTrue(lines.size() == 2 && lines.get(0).startsWith("Took Vessel " + name) && lines.get(0).contains("the " + hole.kindId() + " at"),
                        "the command did not say it took the vessel by the black hole nearest it: " + lines);
                String heard = lines.get(1);
                helper.assertTrue(heard.startsWith("Heard: ShipCrossedBlackHoleEvent, ") && heard.contains("Sable removal REMOVED")
                                && heard.contains("BlackHoleCrossedEvent"),
                        "the command did not hear the edge's event, a REMOVED removal and the pig's crossing: " + heard);
                DamageSource pigLast = pig.getLastDamageSource();
                helper.assertTrue(pig.isDeadOrDying() && pigLast != null && pigLast.is(ModDamageTypes.BLACK_HOLE),
                        "the pig held aboard was not taken with the vessel: " + (pigLast == null ? "no damage" : pigLast.getMsgId()));
                helper.assertTrue(space.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(32.0)).isEmpty(), "items fell where the vessel was");
            } finally {
                TestEventListeners.SHIPS_AT_EDGE.remove(name);
                if (!ship.isRemoved()) {
                    SubLevelContainer.getContainer(space).removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
                }
                if (!pig.isRemoved()) {
                    pig.discard();
                }
            }
            helper.succeed();
        });
    }

    private static BlackHoles.Hole hole(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlackHoles.Hole hole = BlackHoles.nearest(space, new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /** A 3 x 3 iron deck centred on {@code pos}. */
    private static void platform(ServerLevel space, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            space.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        }
    }

    /** The blocks joined to {@code pos}, made a still ship named {@code name}. */
    private static ServerSubLevel assemble(GameTestHelper helper, ServerLevel space, BlockPos pos, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(pos, space, 100, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, pos, gathered.blocks(), gathered.boundingBox());
        helper.assertTrue(ship != null, "the vessel at " + pos + " was not made");
        ship.setName(name);
        return ship;
    }

    private static Vec3 centre(ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }
}
