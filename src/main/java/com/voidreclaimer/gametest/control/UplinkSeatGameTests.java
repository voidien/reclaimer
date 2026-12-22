package com.voidreclaimer.gametest.control;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.SeatCharge;
import com.voidreclaimer.link.SeatReach;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.link.ShellRecovery;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.link.UplinkSeatBlock;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.network.PickShellPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** The Uplink Seat: a link that remembers where it came from. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UplinkSeatGameTests {
    private static final Vec3 AWAY = new Vec3(0.0, 0.0, 4.0);

    private UplinkSeatGameTests() {}

    private static UplinkSeatBlockEntity seat(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
        return (UplinkSeatBlockEntity) level.getBlockEntity(pos);
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos origin) {
        return TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 2, origin.getZ() + 0.5);
    }

    private static BodyHost shell(ServerPlayer player) {
        return BodyHost.spawn(player.serverLevel(), player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
    }

    private static void finish(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos pos) {
        level.removeBlock(pos, false);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aSeatLinksAndALinkKnowsItsSeat(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            UUID id = shell(player).getUUID();
            helper.assertTrue(seat.occupant().isEmpty(), "a new seat is taken");
            seat.connect(player, id);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "the seat made no link"))
                    .thenExecute(() -> {
                        LinkState.Link link = Links.state(player).link().orElseThrow();
                        helper.assertTrue(link.shell().equals(id), "linked to the wrong shell");
                        helper.assertTrue(link.seat().filter(seat.id()::equals).isPresent(), "the link does not know its seat");
                        helper.assertTrue(seat.occupant().filter(player::equals).isPresent(), "the seat does not know its occupant");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        helper.assertTrue(seat.occupant().isEmpty(), "a wake did not free the seat");
                        level.getEntity(id).discard();
                        finish(helper, player, level, pos);
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aSeatWithNoShellChangesNothing(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_200, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            seat(level, pos).showPicker(player);
            helper.runAfterDelay(5, () -> {
                helper.assertFalse(Links.state(player).linked(), "linked to nothing");
                finish(helper, player, level, pos);
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aTakenSeatTurnsASecondPlayerAway(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_400, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer first = player(helper, pos);
            ServerPlayer second = player(helper, pos);
            ServerLevel level = first.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            UUID firstShell = shell(first).getUUID();
            UUID secondShell = shell(second).getUUID();
            seat.connect(first, firstShell);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(first).linked(), "the seat made no link"))
                    .thenExecute(() -> seat.connect(second, secondShell))
                    .thenExecuteAfter(5, () -> {
                        helper.assertFalse(Links.state(second).linked(), "two players in one seat");
                        Links.wake(first);
                        level.getEntity(firstShell).discard();
                        level.getEntity(secondShell).discard();
                        second.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(second);
                        finish(helper, first, level, pos);
                    });
        });
    }

    private static List<BodyHost> mirrors(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(BodyHost.class, new AABB(pos).inflate(3.0), host -> host.role() == HostRole.MIRROR);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatShowsTheMainBodyWhileLinked(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_800, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            Object home = Bodies.chassis(level.registryAccess(), Bodies.data(player));
            UUID id = BodyHost.spawn(level, player.position().add(AWAY), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID()).getUUID();
            seat.connect(player, id);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(level, pos).size() == 1, "no mirror on the seat"))
                    .thenExecute(() -> {
                        BodyHost mirror = mirrors(level, pos).get(0);
                        Object worn = Bodies.chassis(level.registryAccess(), Bodies.data(mirror));
                        helper.assertTrue(worn.equals(home), "the mirror wears " + worn + ", not " + home);
                        helper.assertFalse(worn.equals(Bodies.chassis(level.registryAccess(), Bodies.data(player))), "the test needs two different bodies");
                        helper.assertFalse(mirror.shouldBeSaved(), "a mirror would be saved");
                        helper.assertFalse(mirror.hurt(level.damageSources().generic(), 5f), "a mirror was hurt");
                        mirror.discard();
                    })
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(level, pos).size() == 1, "the seat did not build a new mirror"))
                    .thenExecute(() -> helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake"))
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(level, pos).isEmpty(), "the mirror outstayed the link"))
                    .thenExecute(() -> {
                        level.getEntity(id).discard();
                        finish(helper, player, level, pos);
                    });
        });
    }

    /** An Uplink Seat facing {@code way}. */
    private static BlockState facing(Direction way) {
        return ModBlocks.UPLINK_SEAT.get().defaultBlockState().setValue(UplinkSeatBlock.FACING, way);
    }

    /** One sitter is on the seat at {@code seat}, aboard {@code ship} (in the world when null), and its body and head face {@code yaw}. */
    private static void assertSits(GameTestHelper helper, ServerLevel level, @Nullable ServerSubLevel ship, BlockPos seat, float yaw) {
        Vec3 top = Vec3.atBottomCenterOf(seat.above());
        Vec3 at = ship == null ? top : ship.logicalPose().transformPosition(top);
        List<BodyHost> sitters = level.getEntitiesOfClass(BodyHost.class, new AABB(at, at).inflate(30.0), host -> host.role() == HostRole.MIRROR);
        helper.assertTrue(sitters.size() == 1, sitters.size() + " sitters near the seat");
        BodyHost sitter = sitters.get(0);
        helper.assertTrue(sitter.position().distanceTo(at) < 0.1, "the sitter is at " + sitter.position() + ", the seat's top at " + at);
        for (float each : new float[] {sitter.getYRot(), sitter.yBodyRot, sitter.getYHeadRot()}) {
            helper.assertTrue(Math.abs(Mth.wrapDegrees(each - yaw)) < 1f, "the sitter faces " + each + ", not " + yaw);
        }
    }

    /**
     * A seat faces whoever places it (seat-facing), whichever way they look; the main body left in it sits, waits and wakes facing the way
     * the seat does, not the way it looked when it left; and a seat turned under a sitter turns the sitter.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatFacesWhoeverPlacesItAndSoDoesItsSitter(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_659_000, 120, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            for (Direction look : Direction.Plane.HORIZONTAL) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                player.setYRot(look.toYRot());
                player.setXRot(20f);
                ItemStack stack = new ItemStack(ModItems.UPLINK_SEAT.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, 0.5, 0), Direction.UP, pos.below(), false)));
                helper.assertTrue(level.getBlockState(pos).is(ModBlocks.UPLINK_SEAT.get()), "no seat was placed by a player looking " + look);
                Direction faces = level.getBlockState(pos).getValue(UplinkSeatBlock.FACING);
                helper.assertTrue(faces == look.getOpposite(), "a seat placed by a player looking " + look + " faces " + faces);
            }
            level.setBlock(pos, facing(Direction.EAST), 3);
            player.setYRot(30f);
            player.setYHeadRot(30f);
            UUID id = shell(player).getUUID();
            ((UplinkSeatBlockEntity) level.getBlockEntity(pos)).connect(player, id);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "the seat made no link"))
                    .thenWaitUntil(() -> assertSits(helper, level, null, pos, Direction.EAST.toYRot()))
                    .thenExecute(() -> level.setBlock(pos, facing(Direction.NORTH), 3))
                    .thenWaitUntil(() -> assertSits(helper, level, null, pos, Direction.NORTH.toYRot()))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        float yaw = player.getYRot();
                        level.getEntity(id).discard();
                        level.removeBlock(pos.below(), false);
                        helper.assertTrue(Math.abs(Mth.wrapDegrees(yaw - Direction.EAST.toYRot())) < 1f, "it woke facing " + yaw + ", not east as the seat it was left in did");
                        finish(helper, player, level, pos);
                    });
        });
    }

    /**
     * A structure put down turned or flipped (a blueprint, a schematic) turns its seat with it; and a seat saved before it had a facing is
     * read facing south, the way its sitter always faced.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSeatTurnsWithItsStructureAndAnOldOneFacesSouth(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_659_500, 120, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            for (Direction way : Direction.Plane.HORIZONTAL) {
                level.setBlock(pos, facing(way), 3);
                StructureTemplate template = new StructureTemplate();
                template.fillFromWorld(level, pos, new Vec3i(1, 1, 1), false, null);
                for (Rotation rotation : Rotation.values()) {
                    for (Mirror mirror : Mirror.values()) {
                        BlockPos to = pos.above(2);
                        template.placeInWorld(level, to, to, new StructurePlaceSettings().setRotation(rotation).setMirror(mirror), level.getRandom(), 3);
                        Direction put = level.getBlockState(to).getValue(UplinkSeatBlock.FACING);
                        Direction right = rotation.rotate(mirror.mirror(way));
                        level.removeBlock(to, false);
                        helper.assertTrue(put == right, "a seat facing " + way + " put down " + rotation + ", " + mirror + " faces " + put + ", not " + right);
                    }
                }
            }
            level.removeBlock(pos, false);
            CompoundTag old = new CompoundTag();
            old.putString("Name", "void_reclaimer:uplink_seat");
            Direction inChunk = BlockState.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().getValue(UplinkSeatBlock.FACING);
            Direction inStructure = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK), old).getValue(UplinkSeatBlock.FACING);
            helper.assertTrue(inChunk == Direction.SOUTH && inStructure == Direction.SOUTH, "a seat saved with no facing faces " + inChunk + " and " + inStructure);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenSeatTakesItsMirrorAndLeavesTheLink(GameTestHelper helper) {
        BlockPos pos = new BlockPos(147_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UUID id = shell(player).getUUID();
            seat(level, pos).connect(player, id);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(level, pos).size() == 1, "no mirror on the seat"))
                    .thenExecute(() -> level.removeBlock(pos, false))
                    .thenWaitUntil(() -> helper.assertTrue(mirrors(level, pos).isEmpty(), "a mirror with no seat"))
                    .thenExecute(() -> {
                        helper.assertTrue(Links.state(player).linked(), "a broken seat ended the link");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        level.getEntity(id).discard();
                        finish(helper, player, level, pos);
                    });
        });
    }

    /** Runs a link from a seat for a while with the main body low, and checks what the wake gives it. */
    private static void chargeTest(GameTestHelper helper, BlockPos pos, boolean fromSeat, @Nullable Block station, double rate) {
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            BlockPos core = pos.east(2);
            if (station != null) {
                level.setBlock(core, station.defaultBlockState(), 3);
            }
            UplinkSeatBlockEntity seat = seat(level, pos);
            float capacity = player.getData(ModAttachments.ENERGY).capacity();
            Energy.update(player, new EnergyData(1f, capacity, false), true);
            BodyHost shell = shell(player);
            UUID id = shell.getUUID();
            helper.runAfterDelay(25, () -> {
                if (fromSeat) {
                    seat.connect(player, id);
                } else {
                    Links.link(player, shell);
                }
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                        .thenExecuteAfter(40, () -> {
                            long since = Links.state(player).link().orElseThrow().since();
                            long ticks = level.getServer().overworld().getGameTime() - since;
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                            float energy = player.getData(ModAttachments.ENERGY).energy();
                            float expected = 1f + (float) (rate * ticks / 20.0);
                            helper.assertTrue(Math.abs(energy - expected) < 0.01f, "energy " + energy + ", not " + expected);
                            level.getEntity(id).discard();
                            level.removeBlock(core, false);
                            finish(helper, player, level, pos);
                        });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatChargesTheMainBody(GameTestHelper helper) {
        chargeTest(helper, new BlockPos(147_000, 80, 200), true, null, Config.LINK_SEAT_CHARGE.get());
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatAtAStationChargesFaster(GameTestHelper helper) {
        chargeTest(helper, new BlockPos(147_200, 80, 200), true, ModBlocks.STATION_CORE.get(), Config.LINK_SEAT_CHARGE.get() * Config.LINK_STATION_CHARGE.get());
    }

    /** A Station Anchor gives a quarter of a Core's seat perks (the owner's answer of 2026-11-06): with the defaults, 1.25 times the charge. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeatAtAnAnchorGetsItsShareOfTheBonus(GameTestHelper helper) {
        double rate = Config.LINK_SEAT_CHARGE.get() * StationMath.scaled(Config.LINK_STATION_CHARGE.get(), Config.ANCHOR_SEAT_SHARE.get());
        helper.assertTrue(rate < Config.LINK_SEAT_CHARGE.get() * Config.LINK_STATION_CHARGE.get(), "the Anchor's share is all of the Core's bonus");
        chargeTest(helper, new BlockPos(147_600, 80, 200), true, ModBlocks.STATION_ANCHOR.get(), rate);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkWithNoSeatChargesNothing(GameTestHelper helper) {
        chargeTest(helper, new BlockPos(147_400, 80, 200), false, null, 0.0);
    }

    /** The owner's answer of 2026-11-12 (i116): a seat that is broken charges the main body no more, from the moment it goes. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aBrokenSeatStopsChargingTheMainBody(GameTestHelper helper) {
        seatEndTest(helper, new BlockPos(147_800, 80, 200), false, false, 60);
    }

    /** Another seat built on the spot is not the one that went: it has its own id, so it does not mend the loss. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aNewSeatOnTheSpotDoesNotMendTheLoss(GameTestHelper helper) {
        seatEndTest(helper, new BlockPos(148_400, 80, 200), false, true, 60);
    }

    /** A ship takes a seat along: it goes and comes back with its id, and a charge that went on all the while must not have been cut. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatThatOnlyMovesKeepsChargingTheMainBody(GameTestHelper helper) {
        seatEndTest(helper, new BlockPos(148_000, 80, 200), true, false, 60);
    }

    /**
     * A wake a moment after the seat went says nothing of it yet: a seat a ship takes along is gone that long too, until its next check
     * finds it again (L125). The charge still stops at the loss.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aWakeJustAfterTheSeatWentTellsNothingYet(GameTestHelper helper) {
        seatEndTest(helper, new BlockPos(148_800, 80, 200), false, false, 5);
    }

    /**
     * The link is made at the end of the tick, so a seat broken in the tick its pick came in has no link to tell yet. The link finds out
     * for itself, when it is made.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatBrokenWhileTheLinkWaitsStopsChargingToo(GameTestHelper helper) {
        pendingLossTest(helper, new BlockPos(148_200, 80, 200), false);
    }

    /** The same, with another seat built on the spot in that tick: it is a different seat, so the one that went has still gone. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aSeatReplacedWhileTheLinkWaitsStopsChargingToo(GameTestHelper helper) {
        pendingLossTest(helper, new BlockPos(148_600, 80, 200), true);
    }

    private static void pendingLossTest(GameTestHelper helper, BlockPos pos, boolean replaced) {
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            Energy.update(player, new EnergyData(1f, player.getData(ModAttachments.ENERGY).capacity(), false), true);
            UUID id = shell(player).getUUID();
            helper.runAfterDelay(25, () -> {
                seat.connect(player, id);
                level.removeBlock(pos, false);
                if (replaced) {
                    seat(level, pos);
                }
                helper.assertFalse(Links.state(player).linked(), "the link was made in the same tick, so there is nothing to wait for");
                var chat = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                        .thenExecuteAfter(40, () -> {
                            LinkState.Link link = Links.state(player).link().orElseThrow();
                            helper.assertTrue(link.seatEnd() == link.since(), "the link says the seat was lost at " + link.seatEnd() + ", not at " + link.since());
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                            float energy = player.getData(ModAttachments.ENERGY).energy();
                            helper.assertTrue(Math.abs(energy - 1f) < 0.01f, "energy " + energy + ", not 1: the main body charged from a seat that was not there");
                            helper.assertTrue(seatLostLines(chat) == 1, seatLostLines(chat) + " lines told the seat was lost, not 1");
                            level.getEntity(id).discard();
                            finish(helper, player, level, pos);
                        });
            });
        });
    }

    /** How many of the recorded chat lines tell the player their seat was lost ({@code Links.SEAT_LOST}). */
    private static long seatLostLines(java.util.List<net.minecraft.network.protocol.Packet<?>> chat) {
        return chat.stream().map(packet -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) packet).content().getContents())
                .filter(contents -> contents instanceof net.minecraft.network.chat.contents.TranslatableContents text
                        && text.getKey().equals("message.void_reclaimer.link.seat_lost"))
                .count();
    }

    /**
     * {@code moved}: the seat comes back with its own id, as a ship brings it. {@code replaced}: another seat is built on its spot. The
     * wake is {@code wakeAfter} ticks after the loss, and tells of the loss only when it is old enough not to be a move (L125).
     */
    private static void seatEndTest(GameTestHelper helper, BlockPos pos, boolean moved, boolean replaced, int wakeAfter) {
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            Energy.update(player, new EnergyData(1f, player.getData(ModAttachments.ENERGY).capacity(), false), true);
            UUID id = shell(player).getUUID();
            long[] lostAt = {0L};
            var chat = TestPlayers.recordPackets(player, net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class);
            helper.runAfterDelay(25, () -> {
                seat.connect(player, id);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                        .thenExecuteAfter(40, () -> {
                            CompoundTag saved = seat.saveCustomOnly(level.registryAccess());
                            lostAt[0] = level.getServer().overworld().getGameTime();
                            level.removeBlock(pos, false);
                            long noted = Links.state(player).link().orElseThrow().seatEnd();
                            helper.assertTrue(noted == lostAt[0], "the loss was noted as " + noted + ", not " + lostAt[0]);
                            if (moved) {
                                seat(level, pos).loadCustomOnly(saved, level.registryAccess());
                            } else if (replaced) {
                                seat(level, pos);
                            }
                        })
                        .thenExecuteAfter(wakeAfter, () -> {
                            LinkState.Link link = Links.state(player).link().orElseThrow();
                            helper.assertTrue(link.seatEnd() == (moved ? 0L : lostAt[0]), "the link says the seat was lost at " + link.seatEnd());
                            long now = level.getServer().overworld().getGameTime();
                            long ticks = (moved ? now : lostAt[0]) - link.since();
                            boolean old = now - lostAt[0] >= SeatCharge.MAY_BE_MOVED_TICKS;
                            helper.assertTrue(old == (wakeAfter >= SeatCharge.MAY_BE_MOVED_TICKS),
                                    "the wake came " + (now - lostAt[0]) + " ticks after the loss, not about " + wakeAfter);
                            boolean told = !moved && old;
                            chat.clear();
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                            helper.assertTrue(seatLostLines(chat) == (told ? 1 : 0), seatLostLines(chat) + " lines told the seat was lost "
                                    + (now - lostAt[0]) + " ticks after it went" + (moved ? ", which had only moved" : "") + ", not " + (told ? 1 : 0));
                            float energy = player.getData(ModAttachments.ENERGY).energy();
                            float expected = 1f + (float) (Config.LINK_SEAT_CHARGE.get() * ticks / 20.0);
                            helper.assertTrue(Math.abs(energy - expected) < 0.01f, "energy " + energy + ", not " + expected);
                            level.getEntity(id).discard();
                            finish(helper, player, level, pos);
                        });
            });
        });
    }

    /**
     * {@code link status} says of a link made from a seat that the seat stands, how long it has charged the main body and where the seat
     * is ({@link com.voidreclaimer.debug.SeatLinkReadout}); once the seat is broken, that it was lost and that none with its id is by the
     * main body. Through the command itself, as a player reads it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void linkStatusSaysTheSeatItsChargeAndWhereItIs(GameTestHelper helper) {
        BlockPos pos = new BlockPos(494_000, 230, 12_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            UplinkSeatBlockEntity seat = seat(level, pos);
            UUID id = shell(player).getUUID();
            String name = "Linked from Uplink Seat " + seat.id().toString().substring(0, 8);
            helper.runAfterDelay(25, () -> {
                seat.connect(player, id);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link"))
                        .thenExecuteAfter(40, () -> {
                            List<String> said = linkStatus(player);
                            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith(name + ", which stands: it has charged the main body for ")),
                                    "link status said of the standing seat: " + String.join(" | ", said));
                            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith("  The seat is at " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + ", by the main body")),
                                    "link status did not find the seat: " + String.join(" | ", said));
                            level.removeBlock(pos, false);
                        })
                        .thenExecuteAfter(20, () -> {
                            List<String> said = linkStatus(player);
                            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith(name + ", lost ") && line.contains(" s ago: it charged the main body for ")),
                                    "link status said of the lost seat: " + String.join(" | ", said));
                            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith("  No seat with its id is within 3 blocks of the main body")),
                                    "link status found a seat that was broken: " + String.join(" | ", said));
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                            level.getEntity(id).discard();
                            finish(helper, player, level, pos);
                        });
            });
        });
    }

    /** What {@code link status} says of {@code player}, line by line, run as an operator would. */
    private static List<String> linkStatus(ServerPlayer player) {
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
        try {
            player.server.getCommands().getDispatcher().execute("void_reclaimer link status " + player.getScoreboardName(),
                    player.server.createCommandSourceStack().withSource(sink).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException("link status did not run: " + e.getMessage());
        }
        return said;
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void thePickerListsWhatIsLeftAndSaysWhatCanBeReached(GameTestHelper helper) {
        BlockPos pos = new BlockPos(149_400, 80, 0);
        double beyond = Config.LINK_SEAT_RANGE.get() + 200.0;
        LinkReachGameTests.farShell(helper, pos, new Vec3(pos.getX() + beyond, 80, 0.5), (player, far) -> {
            ServerLevel level = player.serverLevel();
            UUID near = shell(player).getUUID();
            BodyHost wreck = shell(player);
            wreck.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            BodyHost gone = shell(player);
            gone.remove(Entity.RemovalReason.KILLED);
            List<ShellRow> rows = Signal.rows(player);
            helper.assertTrue(rows.size() == 3, "listed " + rows);
            ShellRow first = rows.get(0);
            helper.assertTrue(first.shell().equals(far) && first.number() == 1 && "out_of_range".equals(first.status()) && !first.ready(), "the far shell: " + first);
            ShellRow second = rows.get(1);
            helper.assertTrue(second.shell().equals(near) && second.ready() && second.strength() == 1f, "the near shell: " + second);
            helper.assertTrue(Math.abs(second.distance() - AWAY.length()) < 1.0, "the near shell's distance: " + second);
            ShellRow third = rows.get(2);
            helper.assertTrue(third.shell().equals(wreck.getUUID()) && "wreck".equals(third.status()) && !third.ready(), "the wreck: " + third);
            level.getEntity(near).discard();
            wreck.discard();
            finish(helper, player, level, pos);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPickRunsTheSeatsOwnChecks(GameTestHelper helper) {
        BlockPos pos = new BlockPos(149_600, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 1, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            seat(level, pos);
            UUID id = shell(player).getUUID();
            UUID other = shell(player).getUUID();
            PickShellPayload.apply(player, pos.above(40), id);
            helper.runAfterDelay(5, () -> {
                helper.assertFalse(Links.state(player).linked(), "a pick with no seat there made a link");
                player.teleportTo(pos.getX() + 40.5, pos.getY(), pos.getZ() + 0.5);
                PickShellPayload.apply(player, pos, id);
                helper.runAfterDelay(5, () -> {
                    helper.assertFalse(Links.state(player).linked(), "a pick from out of reach made a link");
                    player.teleportTo(pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
                    PickShellPayload.apply(player, pos, id);
                    helper.startSequence()
                            .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "a good pick made no link"))
                            .thenExecute(() -> {
                                helper.assertTrue(Links.state(player).link().orElseThrow().shell().equals(id), "linked to the wrong shell");
                                helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                                level.getEntity(id).discard();
                                level.getEntity(other).discard();
                                finish(helper, player, level, pos);
                            });
                });
            });
        });
    }

    /**
     * A leviathan's eyes are about 13 blocks above its feet, so a seat clicked there is out of the picker's reach of the feet and well inside
     * it of the body's box. Its order, its recovery and its pick were each refused, saying nothing, until the reach was taken from the box
     * (the owner's idea n1119s-big-body-seat-reach).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aTallBodyOrdersRecoversAndPicksAtASeatBesideItsEyes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(155_000, 80, 0);
        TestAreas.inEntityTickingArea(helper, pos, 16, () -> {
            ServerPlayer player = player(helper, pos);
            ServerLevel level = player.serverLevel();
            BodyHost host = shell(player);
            UUID id = host.getUUID();
            TestBodies.wear(helper, player, TestBodies.LEVIATHAN);
            // A player's box and eyes follow a new scale in its own tick, which a test player does not run: refreshed here, as a real one is.
            player.refreshDimensions();
            helper.runAfterDelay(5, () -> {
                BlockPos seat = BlockPos.containing(player.getEyePosition().add(3.0, 0.0, 0.0));
                seat(level, seat);
                double fromTheFeet = Math.sqrt(player.distanceToSqr(seat.getCenter()));
                helper.assertTrue(fromTheFeet > PickShellPayload.USE_DISTANCE, "the seat is " + fromTheFeet + " blocks from the leviathan's feet: the test proves nothing");
                helper.assertTrue(SeatReach.inReach(player, seat), "the seat is out of reach of the leviathan's box");
                com.voidreclaimer.network.OrderShellPayload.apply(player, new com.voidreclaimer.network.OrderShellPayload(Optional.of(seat), id, ShellOrder.FOLLOW));
                // A recovery needs an old copy on the list; the shell that is not there ends it in a tick or two.
                UUID gone = UUID.randomUUID();
                LinkState.Place place = new LinkState.Place(level.dimension(), host.position(), 0f, 0f);
                player.setData(ModAttachments.LINK, Links.state(player).withKnown(new LinkState.KnownShell(gone, 1L, place, false, false, Optional.of(place), true)));
                com.voidreclaimer.network.RecoverShellPayload.apply(player, seat, gone);
                helper.assertTrue(ShellRecovery.waiting(player), "a recovery from a seat beside the leviathan's eyes was refused");
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(host.order() == ShellOrder.FOLLOW, "an order from a seat beside the leviathan's eyes was refused"))
                        .thenWaitUntil(() -> helper.assertFalse(ShellRecovery.waiting(player), "the recovery did not end"))
                        .thenExecute(() -> {
                            PickShellPayload.apply(player, seat, id);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "a pick from a seat beside the leviathan's eyes made no link"))
                        .thenExecute(() -> {
                            host.discard();
                            finish(helper, player, level, seat);
                        });
            });
        });
    }

    /**
     * A seat on a ship that turns turns the main body linked from it with the ship: after a quarter turn of the deck (and 20 blocks), the
     * link's place is at the seat's spot on the deck and its facing a quarter turned, and waking puts the player there facing so (the known
     * issue "Uplink Seat on a ship: the body carried with the seat keeps only its spot, not its facing", fixed 2026-11-28). The body faces
     * the way the seat does, not the way it looked when it left (seat-facing), and the sitter drawn on the seat rides and turns with the
     * deck. The test removes its deck when it ends.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aSeatOnAShipThatTurnsTurnsTheBodyLinkedFromIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(153_300, 300, 2_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond(),
                    (level, top) -> level.setBlock(top.offset(1, 0, 1), facing(Direction.WEST), 3));
            helper.runAfterDelay(5, () -> {
                UplinkSeatBlockEntity seat = null;
                for (BlockPos at : Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof UplinkSeatBlockEntity found) {
                        seat = found;
                    }
                }
                helper.assertTrue(seat != null, "no Uplink Seat aboard the deck");
                BlockPos seatAt = seat.getBlockPos();
                Vec3 standing = deck.world(deck.local(-1.5, 0.2, -1.5));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, standing.x, standing.y, standing.z);
                player.setYRot(30f);
                player.setYHeadRot(30f);
                UUID id = shell(player).getUUID();
                seat.connect(player, id);
                float[] leftYaw = new float[1];
                Vec3[] left = new Vec3[1];
                float turned = Mth.wrapDegrees(Direction.WEST.toYRot() - 90f);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "the seat aboard made no link"))
                        .thenIdle(3)
                        .thenExecute(() -> {
                            LinkState.Place from = Links.state(player).link().orElseThrow().from();
                            leftYaw[0] = from.yaw();
                            left[0] = from.position();
                            helper.assertTrue(Math.abs(Mth.wrapDegrees(leftYaw[0] - Direction.WEST.toYRot())) < 1f,
                                    "the body was left facing " + leftYaw[0] + ", not west as its seat does");
                        })
                        .thenWaitUntil(() -> assertSits(helper, space, deck.ship(), seatAt, Direction.WEST.toYRot()))
                        // The game's yaw grows clockwise seen from above; the deck turns a quarter counter-clockwise.
                        .thenExecute(() -> RigidBodyHandle.of(deck.ship()).teleport(new Vector3d(deck.ship().logicalPose().position()).add(20.0, 0.0, 0.0),
                                new Quaterniond().rotateY(Math.PI / 2)))
                        .thenWaitUntil(() -> {
                            LinkState.Place from = Links.state(player).link().orElseThrow().from();
                            helper.assertTrue(from.position().distanceTo(left[0]) > 15.0, "the body stayed at " + from.position() + " though the deck moved");
                            helper.assertTrue(Math.abs(Mth.wrapDegrees(from.yaw() - turned)) < 1f,
                                    "the body left facing " + leftYaw[0] + " faces " + from.yaw() + " after the deck's quarter turn, not " + turned);
                            assertSits(helper, space, deck.ship(), seatAt, turned);
                        })
                        .thenExecute(() -> {
                            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "it did not wake");
                            helper.assertTrue(Math.abs(Mth.wrapDegrees(player.getYRot() - turned)) < 1f,
                                    "it woke facing " + player.getYRot() + ", not " + turned + " as the turned deck has it");
                            Entity shell = space.getEntity(id);
                            if (shell != null) {
                                shell.discard();
                            }
                            player.setData(ModAttachments.LINK, LinkState.NONE);
                            TestPlayers.remove(player);
                            // The deck goes too: left loaded, it stayed in deep space for the rest of the run (the 11-30 batch log).
                            deck.remove(space);
                            var still = HeldDecks.shipsNear(space, pos, 40);
                            helper.assertTrue(still.isEmpty(), "the test left " + still.size() + " ships by its deck: "
                                    + still.stream().map(ship -> ship.getName()).toList());
                        })
                        // Sable lets go of the chunks the moved deck held 20 ticks after it last held them: the test waits for that, so
                        // they are not still held when the batch ends.
                        .thenIdle(25)
                        .thenExecute(() -> {
                            int held = HeldDecks.shipHeldChunksNear(space, pos, 4);
                            helper.assertTrue(held == 0, "Sable still holds " + held + " chunks by the removed deck");
                            helper.succeed();
                        });
            });
        });
    }

    /** A seat that lost its id would lose every link that names it. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aSeatKeepsItsIdThroughASave(GameTestHelper helper) {
        BlockPos pos = new BlockPos(146_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            UplinkSeatBlockEntity seat = seat(level, pos);
            CompoundTag saved = seat.saveWithoutMetadata(level.registryAccess());
            UplinkSeatBlockEntity loaded = new UplinkSeatBlockEntity(pos, seat.getBlockState());
            loaded.loadWithComponents(saved, level.registryAccess());
            helper.assertTrue(loaded.id().equals(seat.id()), "the id changed");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }
}
