package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.BunkPeripheral;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.HeldKeys;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.hull.HullBatteryBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.BunkBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** Lying in a Bunk ({@link BunkBlockEntity}): who may, what gets them up, and what charges them. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BunkGameTests {
    private static final float START = 40f;

    private BunkGameTests() {}

    /** A bed with its pillow at {@code head} and its foot to the east. */
    private static void bed(Level level, BlockPos head) {
        BlockState state = ModBlocks.BUNK.get().defaultBlockState().setValue(BunkBlock.FACING, Direction.SOUTH);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            if (BunkBlock.headSide(state.setValue(BunkBlock.FACING, facing)) == Direction.WEST) {
                state = state.setValue(BunkBlock.FACING, facing);
            }
        }
        level.setBlock(head, state.setValue(BunkBlock.HEAD, true), 3);
        level.setBlock(head.east(), state.setValue(BunkBlock.HEAD, false), 3);
    }

    private static BunkBlockEntity bunk(GameTestHelper helper, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BunkBlockEntity bunk)) {
            helper.fail("no Bunk at " + pos + " but " + level.getBlockState(pos));
            throw new IllegalStateException();
        }
        return bunk;
    }

    private static List<String> lines(BunkBlockEntity bunk) {
        List<Component> lines = new ArrayList<>();
        bunk.addMachineLines(lines);
        return lines.stream().map(line -> ((TranslatableContents) line.getContents()).getKey().substring("goggles.void_reclaimer.bunk.".length())).toList();
    }

    private static void click(ServerPlayer player, BlockPos pos) {
        player.serverLevel().getBlockState(pos).useWithoutItem(player.serverLevel(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static boolean lies(ServerPlayer player, BlockPos head) {
        return player.getVehicle() instanceof HelmSeat seat && seat.helmPos().equals(head);
    }

    private static float energy(ServerPlayer player) {
        return player.getData(ModAttachments.ENERGY).energy();
    }

    /** Off a vessel: one to a bed, on either half; a click, a key pressed anew and death get them up; a big body is refused; power gives no charge; it is no bed. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBunkTakesOneAndLetsThemUp(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_927_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            bed(space, pos);
            BunkBlockEntity head = bunk(helper, space, pos);
            BunkBlockEntity foot = bunk(helper, space, pos.east());
            ServerPlayer one = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 1.5);
            ServerPlayer two = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1.5);
            one.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
            foot.energy().receiveEnergy(500, false);
            helper.assertTrue(head.energy().getEnergyStored() == 500, "power given to the foot is not the head's: " + head.energy().getEnergyStored());
            click(one, pos.east());
            helper.assertTrue(lies(one, pos), "a click on the foot put them on " + one.getVehicle());
            helper.assertTrue(lines(foot).equals(List.of("occupant", "not_on_vessel")), "the goggles say " + lines(foot));
            click(two, pos);
            helper.assertTrue(!two.isPassenger() && lies(one, pos), "a second one lay down in a taken Bunk");
            // Their client held a key as they clicked, and the server hears of it only now, a ping later.
            helper.startSequence().thenIdle(5).thenExecute(() -> one.setPlayerInput(0f, 1f, false, false)).thenIdle(40).thenExecute(() -> {
                helper.assertTrue(lies(one, pos), "a key held since before got them up");
                helper.assertTrue(energy(one) == START && !new BunkPeripheral().isCharging(head), "off a vessel it charged them to " + energy(one));
                helper.assertTrue(!one.isSleeping() && one.getRespawnPosition() == null, "it is a bed to sleep in");
                double eyes = one.getEyePosition().y - pos.getY();
                helper.assertTrue(eyes > 0.6 && eyes < 1.0, "their eyes are " + eyes + " over the Bunk's bottom");
                one.setPlayerInput(0f, 0f, false, false);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(lies(one, pos), "letting the keys go got them up");
                one.setPlayerInput(0f, 1f, true, false);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!one.isPassenger(), "a movement key does not get them up");
                helper.assertTrue(one.zza == 0f && !((com.voidreclaimer.mixin.LivingEntityJumpingAccessor) one).void_reclaimer$jumping(),
                        "up, the server still holds the keys they got up with");
                click(one, pos);
                helper.assertTrue(lies(one, pos), "they could not lie down again");
                click(one, pos.east());
                helper.assertTrue(!one.isPassenger(), "a second click does not get them up");
                click(two, pos);
                helper.assertTrue(lies(two, pos), "a Bunk got up from is still taken");
                two.kill();
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(head.occupant() == null, "the dead one still has the Bunk");
                TestBodies.wear(helper, one, TestBodies.FREIGHTER);
                click(one, pos);
                helper.assertTrue(!one.isPassenger(), "a body " + one.getBbHeight() + " blocks tall lay down");
                TestPlayers.remove(one);
                TestPlayers.remove(two);
            }).thenSucceed();
        });
    }

    /** Flying with a key down, they click a Bunk: the key held through the click leaves them lying, and only one pressed anew gets them up, flying on with it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aKeyHeldThroughTheClickLeavesThemInTheBunk(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_942_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            bed(space, pos);
            ServerPlayer one = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 1.5);
            HeldKeys keys = HeldKeys.of(helper, one).press(HeldKeys.FORWARD, HeldKeys.JUMP);
            helper.startSequence().thenIdle(5).thenExecute(() -> {
                helper.assertTrue(thrust(one).equals("1 1"), "flying with two keys down the server has " + thrust(one));
                click(one, pos);
                helper.assertTrue(lies(one, pos), "they could not lie down");
            }).thenIdle(40).thenExecute(() -> {
                helper.assertTrue(lies(one, pos), "a key held through the click got them up");
                helper.assertTrue(one.zza > 0f && thrust(one).equals("0 0"), "lying with the keys down the server has " + one.zza + " and thrust " + thrust(one));
                keys.release(HeldKeys.FORWARD);
            }).thenIdle(5).thenExecute(() -> {
                helper.assertTrue(lies(one, pos), "one of two keys let go got them up");
                keys.release(HeldKeys.JUMP);
            }).thenIdle(5).thenExecute(() -> {
                helper.assertTrue(lies(one, pos), "letting the keys go got them up");
                keys.press(HeldKeys.FORWARD);
            }).thenIdle(8).thenExecute(() -> {
                helper.assertTrue(!one.isPassenger(), "a key pressed anew does not get them up");
                helper.assertTrue(thrust(one).equals("1 0"), "up with the key still down the server has thrust " + thrust(one));
                TestPlayers.remove(one);
            }).thenSucceed();
        });
    }

    /** The thrust the server has of {@code player}: forward, then up. */
    private static String thrust(ServerPlayer player) {
        var input = player.getData(ModAttachments.FLIGHT_INPUT);
        return input.forwardAxis() + " " + input.verticalAxis();
    }

    /** Taken up by a Create contraption, or broken, under the one in it: they are up beside it, and its seat is gone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBunkTakenAwaySetsItsOccupantDown(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_928_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            BlockPos.betweenClosed(pos.offset(-3, -3, -3), pos.offset(3, 3, 3)).forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            BlockPos bearing = pos.below();
            space.setBlock(bearing, com.simibubi.create.AllBlocks.MECHANICAL_BEARING.getDefaultState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, Direction.UP), 3);
            space.setBlock(pos, ModBlocks.BUNK.get().defaultBlockState(), 3);
            ServerPlayer one = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 1.5);
            click(one, pos);
            helper.assertTrue(lies(one, pos), "they could not lie down");
            HelmSeat seat = (HelmSeat) one.getVehicle();
            var contraption = new com.simibubi.create.content.contraptions.bearing.BearingContraption(false, Direction.UP);
            try {
                helper.assertTrue(contraption.assemble(space, bearing), "the bearing took nothing up");
            } catch (com.simibubi.create.content.contraptions.AssemblyException e) {
                helper.fail("the bearing could not take the Bunk up: " + e.getMessage());
            }
            contraption.removeBlocksFromWorld(space, BlockPos.ZERO);
            contraption.getStorage().initialize();
            helper.startSequence().thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!one.isPassenger() && seat.isRemoved(), "a contraption took the Bunk and they still ride " + one.getVehicle());
                helper.assertTrue(one.position().distanceTo(Vec3.atBottomCenterOf(pos)) < 2.5, "they were set down at " + one.position());
                contraption.addBlocksToWorld(space, new com.simibubi.create.content.contraptions.StructureTransform(contraption.anchor, Direction.Axis.Y,
                        net.minecraft.world.level.block.Rotation.CLOCKWISE_90, net.minecraft.world.level.block.Mirror.NONE));
                helper.assertTrue(bunk(helper, space, pos).occupant() == null, "a Bunk set down again has someone in it");
                click(one, pos);
                helper.assertTrue(lies(one, pos), "a Bunk set down again takes nobody");
                BlockState now = space.getBlockState(pos);
                space.setBlock(pos.relative(BunkBlock.headSide(now)), now, 3);
                helper.assertTrue(!space.getBlockState(pos).getValue(BunkBlock.HEAD), "a Bunk set down on its pillow's side did not make it a foot");
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!one.isPassenger(), "their Bunk is another's foot now and they still ride " + one.getVehicle());
                space.setBlock(pos.relative(BunkBlock.headSide(space.getBlockState(pos))), Blocks.AIR.defaultBlockState(), 3);
                click(one, pos);
                helper.assertTrue(lies(one, pos), "a Bunk that is a head again takes nobody");
                space.destroyBlock(pos, false);
            }).thenIdle(3).thenExecute(() -> {
                helper.assertTrue(!one.isPassenger(), "the Bunk is broken and they still ride " + one.getVehicle());
                space.setBlock(bearing, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(one);
            }).thenSucceed();
        });
    }

    /**
     * Aboard a vessel that turns and flies: they go with it, the power beside the foot charges their body as the Helm's does, a full body takes
     * none, a logout and a login find them in it, and someone who took it meanwhile keeps it.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aBunkAboardCarriesAndCharges(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_929_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> {
                bed(level, top);
                level.setBlock(top.east(2), ModBlocks.HULL_BATTERY.get().defaultBlockState(), 3);
                // No sun: a wall and a roof.
                for (int up = 0; up < 4; up++) {
                    level.setBlock(top.offset(-3, up, 0), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
                for (BlockPos roof : BlockPos.betweenClosed(top.offset(-3, 4, -3), top.offset(3, 4, 3))) {
                    level.setBlock(roof, Blocks.IRON_BLOCK.defaultBlockState(), 3);
                }
            });
            PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                BlockPos at = BlockPos.containing(deck.top().add(0, 0.5, 0));
                BunkBlockEntity bunk = bunk(helper, space, at);
                HullBatteryBlockEntity battery = (HullBatteryBlockEntity) space.getBlockEntity(at.east(2));
                ServerPlayer one = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
                ServerPlayer two = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5);
                ServerPlayer[] back = new ServerPlayer[1];
                one.setData(ModAttachments.ENERGY, new EnergyData(START, 100f, false));
                click(one, at);
                helper.assertTrue(lies(one, at), "they could not lie down aboard");
                helper.assertTrue(lines(bunk).equals(List.of("occupant", "no_power")), "with no power the goggles say " + lines(bunk));
                HeldDecks.setMoving(deck, 0.8, new Vec3(0.5, 0.2, 0));
                helper.startSequence().thenIdle(45).thenExecute(() -> {
                    helper.assertTrue(energy(one) == START, "with no power it moved their energy to " + energy(one));
                    battery.energy().receiveEnergy(10_000, false);
                }).thenWaitUntil(() -> helper.assertTrue(energy(one) > START + 7f, "their energy is " + energy(one) + ", the Bunk holds " + bunk.energy().getEnergyStored()))
                .thenExecute(() -> {
                    helper.assertTrue(Math.abs(energy(one) - START - 9f) < 1e-3f, "three looks gave " + (energy(one) - START) + ", wanted the Helm's 9");
                    helper.assertTrue(lines(bunk).equals(List.of("occupant", "charging")), "charging, the goggles say " + lines(bunk));
                    BunkPeripheral cc = new BunkPeripheral();
                    helper.assertTrue(cc.isCharging(bunk) && one.getGameProfile().getName().equals(cc.getOccupant(bunk(helper, space, at.east()))), "a computer at the foot reads "
                            + cc.getOccupant(bunk(helper, space, at.east())) + ", charging " + cc.isCharging(bunk));
                    Vec3 there = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(at));
                    helper.assertTrue(lies(one, at) && one.getVehicle().position().distanceTo(there) < 0.6, "the vessel is at " + there + " and they at " + one.position());
                    helper.assertTrue(there.distanceTo(Vec3.atBottomCenterOf(pos.above())) > 0.5, "the vessel did not move");
                    Vec3 eyes = deck.ship().logicalPose().transformPositionInverse(one.getEyePosition()).subtract(Vec3.atBottomCenterOf(at));
                    helper.assertTrue(Math.abs(eyes.x) < 0.5 && Math.abs(eyes.z) < 0.1 && eyes.y > 0.6 && eyes.y < 1.0, "on a turned vessel their eyes are at " + eyes);
                    one.setData(ModAttachments.ENERGY, new EnergyData(100f, 100f, false));
                }).thenIdle(25).thenExecute(() -> {
                    helper.assertTrue(energy(one) == 100f && !new BunkPeripheral().isCharging(bunk), "a full body is charged");
                    back[0] = TestPlayers.rejoin(helper, one);
                }).thenIdle(5).thenExecute(() -> {
                    helper.assertTrue(lies(back[0], at) && bunk.occupant() == back[0], "back from a logout they ride " + back[0].getVehicle());
                    HeldDecks.setMoving(deck, 0, Vec3.ZERO);
                    var profile = back[0].getGameProfile();
                    TestPlayers.remove(back[0]);
                    helper.assertTrue(bunk.occupant() == null, "one who left still has the Bunk");
                    click(two, at);
                    helper.assertTrue(lies(two, at), "a Bunk whose occupant left takes nobody");
                    back[0] = TestPlayers.joinAs(helper, profile.getId(), profile.getName());
                }).thenIdle(5).thenExecute(() -> {
                    helper.assertTrue(lies(two, at) && bunk.occupant() == two && !back[0].isPassenger(), "two are in one Bunk: " + two.getVehicle() + ", " + back[0].getVehicle());
                    helper.assertTrue(Ships.shipAt(space, back[0].blockPosition()) == null, "the one who came back is in the vessel's plot at " + back[0].position());
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                }).thenIdle(3).thenExecute(() -> {
                    Vec3 there = deck.ship().logicalPose().transformPosition(Vec3.atBottomCenterOf(at));
                    helper.assertTrue(!two.isPassenger() && two.position().distanceTo(there) < 4, "the Bunk broken aboard, they are at " + two.position() + ", riding "
                            + two.getVehicle() + "; it was at " + there);
                    TestPlayers.remove(two);
                    TestPlayers.remove(back[0]);
                    deck.remove(space);
                }).thenSucceed();
            });
        });
    }

    /**
     * Someone lying in it holds the vessel loaded as its pilot does, so it is put away only once they log out: loaded again, its Bunk is free, and
     * they lie in it when they come back.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aVesselPutAwayHasItsSleeperBackAtTheLogin(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(1_930_000, 200, 0);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 2, new Quaterniond(), (level, top) -> bed(level, top));
            PlotTicks.whenAboardTicks(helper, deck::ship, 2, () -> {
                BlockPos at = BlockPos.containing(deck.top().add(0, 0.5, 0));
                ServerPlayer one = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
                var profile = one.getGameProfile();
                ServerPlayer[] back = new ServerPlayer[1];
                click(one, at);
                helper.assertTrue(lies(one, at), "they could not lie down aboard");
                var steps = helper.startSequence().thenIdle(2).thenExecute(() -> TestPlayers.remove(one));
                VesselReloads.Reload reload = VesselReloads.reload(helper, steps, space, deck::ship);
                steps.thenExecute(() -> {
                    helper.assertTrue(bunk(helper, space, at).occupant() == null, "the Bunk came back with someone in it");
                    back[0] = TestPlayers.joinAs(helper, profile.getId(), profile.getName());
                }).thenIdle(5).thenExecute(() -> {
                    boolean lies = lies(back[0], at) && bunk(helper, space, at).occupant() == back[0];
                    String where = "back, they ride " + back[0].getVehicle() + " at " + back[0].position() + ", and the Bunk has " + bunk(helper, space, at).occupant();
                    TestPlayers.remove(back[0]);
                    new HeldDecks.Deck(reload.after(), deck.top()).remove(space);
                    helper.assertTrue(lies, where);
                }).thenSucceed();
            });
        });
    }
}
