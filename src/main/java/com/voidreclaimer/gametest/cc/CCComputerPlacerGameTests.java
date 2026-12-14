package com.voidreclaimer.gametest.cc;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.ComputerPlacers;
import com.voidreclaimer.compat.cc.StationAnchorPeripheral;
import com.voidreclaimer.compat.cc.StationPeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests.TestComputer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Who placed the computer that changes a station's shared-marker list ({@code compat/cc/ComputerPlacers}, the owner's answers
 * {@code n1214e-q-cc-share-who} and {@code n1214e-q-cc-placer-kinds}): one its builder or an operator placed may, any other may only read
 * it. Computers are placed as a player places them, through the hand and NeoForge's place event, and found as CC passes them to a
 * peripheral, by their id in CC's own registry of running computers; so a CC update that changes those internal classes fails here.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCComputerPlacerGameTests {
    private static final String REFUSED = "Only a computer the station's builder or an operator placed can change who sees its marker";

    private CCComputerPlacerGameTests() {}

    /**
     * A computer its builder placed shares the station's marker and takes it back, at a Core and at an Anchor; one a stranger placed, one
     * set by no player (as every computer placed before this was), and one a fake player placed under the builder's own id are refused,
     * with the plain sentence, and still read the list.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void onlyAComputerItsBuilderPlacedChangesWhoSeesAStation(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_200, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_builder".getBytes()), "vr_placer_builder");
            ServerPlayer stranger = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_stranger".getBytes()), "vr_placer_stranger");
            StationCoreBlockEntity core = station(level, at, builder.getUUID());
            StationAnchorBlockEntity anchor = anchor(level, at.east(2), builder.getUUID());
            String found;
            try {
                TestComputer builders = computer(placeAs(helper, builder, level, at.south(2), "computer_normal"));
                TestComputer strangers = computer(placeAs(helper, stranger, level, at.south(4), "computer_normal"));
                TestComputer nobodys = computer(set(level, at.south(6)));
                TestComputer fakes = computer(placeAsFake(helper, level, at.south(8), builder.getUUID()));
                var coreLua = new StationPeripheral();
                var anchorLua = new StationAnchorPeripheral();
                boolean recorded = ComputerPlacers.placer(level.getBlockEntity(at.south(2).above())).equals(Optional.of(builder.getUUID()))
                        && ComputerPlacers.placer(level.getBlockEntity(at.south(4).above())).equals(Optional.of(stranger.getUUID()));
                boolean shared = coreLua.share(core, builders, "vr_placer_stranger")
                        && core.sharedWith().equals(List.of(stranger.getUUID()));
                String strangerShare = refusal(() -> coreLua.share(core, strangers, "vr_placer_builder"));
                String strangerUnshare = refusal(() -> coreLua.unshare(core, strangers, "vr_placer_stranger"));
                String nobodyShare = refusal(() -> coreLua.unshare(core, nobodys, "vr_placer_stranger"));
                String fakeShare = refusal(() -> coreLua.unshare(core, fakes, "vr_placer_stranger"));
                boolean strangerReads = coreLua.sharedWith(core).equals(List.of("vr_placer_stranger"));
                String strangerAnchor = refusal(() -> anchorLua.share(anchor, strangers, "vr_placer_stranger"));
                boolean anchorShared = anchorLua.share(anchor, builders, "vr_placer_stranger") && anchorLua.unshare(anchor, builders, "vr_placer_stranger")
                        && anchor.sharedWith().isEmpty();
                boolean unshared = coreLua.unshare(core, builders, "vr_placer_stranger") && core.sharedWith().isEmpty();
                found = !recorded ? "the placers recorded: " + ComputerPlacers.placer(level.getBlockEntity(at.south(2).above())) + ", "
                        + ComputerPlacers.placer(level.getBlockEntity(at.south(4).above()))
                        : !shared ? "the builder's computer did not share: " + core.sharedWith()
                        : !REFUSED.equals(strangerShare) ? "a stranger's computer shared at the Core: " + strangerShare
                        : !REFUSED.equals(strangerUnshare) ? "a stranger's computer unshared at the Core: " + strangerUnshare
                        : !REFUSED.equals(nobodyShare) ? "a computer no player placed unshared: " + nobodyShare
                        : !REFUSED.equals(fakeShare) ? "a computer a fake player placed counted as its builder: " + fakeShare
                        : !strangerReads ? "a stranger's computer could not read the list: " + coreLua.sharedWith(core)
                        : !REFUSED.equals(strangerAnchor) ? "a stranger's computer shared at the Anchor: " + strangerAnchor
                        : !anchorShared ? "the builder's computer at the Anchor: " + anchor.sharedWith()
                        : !unshared ? "the builder's computer did not unshare: " + core.sharedWith() : null;
            } catch (LuaException e) {
                found = "refused: " + e.getMessage();
            }
            clear(level, at, 10);
            TestPlayers.remove(builder);
            TestPlayers.remove(stranger);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    /**
     * An operator's computer (permission level 2, by the server's list) changes a builder's list; once the operator is taken off the list,
     * the same computer is refused: the rule is read when the computer calls.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOperatorsComputerChangesAStationsList(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_300, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer operator = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_op".getBytes()), "vr_placer_op");
            UUID builder = UUID.nameUUIDFromBytes("vr_placer_op_builder".getBytes());
            StationCoreBlockEntity core = station(level, at, builder);
            var lua = new StationPeripheral();
            String found;
            var ops = operator.server.getPlayerList().getOps();
            try {
                TestComputer computer = computer(placeAs(helper, operator, level, at.south(2), "computer_normal"));
                String before = refusal(() -> lua.share(core, computer, "vr_placer_op"));
                ops.add(new net.minecraft.server.players.ServerOpListEntry(operator.getGameProfile(), 2, false));
                boolean shared = lua.share(core, computer, "vr_placer_op") && core.sharedWith().equals(List.of(operator.getUUID()));
                ops.remove(operator.getGameProfile());
                String after = refusal(() -> lua.unshare(core, computer, "vr_placer_op"));
                found = !REFUSED.equals(before) ? "a player's computer shared before they were an operator: " + before
                        : !shared ? "an operator's computer did not share: " + core.sharedWith()
                        : !REFUSED.equals(after) ? "the computer still changed the list once its placer was no operator: " + after : null;
            } catch (LuaException e) {
                found = "refused: " + e.getMessage();
            }
            ops.remove(operator.getGameProfile());
            clear(level, at, 4);
            TestPlayers.remove(operator);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    /** A turtle counts as whoever CC recorded as placing it: the builder's shares, a stranger's is refused. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTurtleCountsAsWhoPlacedIt(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_400, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_t_builder".getBytes()), "vr_placer_t_builder");
            ServerPlayer stranger = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_t_stranger".getBytes()), "vr_placer_t_stranger");
            StationCoreBlockEntity core = station(level, at, builder.getUUID());
            var lua = new StationPeripheral();
            String found;
            try {
                TestComputer builders = computer(placeAs(helper, builder, level, at.south(2), "turtle_normal"));
                TestComputer strangers = computer(placeAs(helper, stranger, level, at.south(4), "turtle_normal"));
                boolean shared = lua.share(core, builders, "vr_placer_t_stranger") && core.sharedWith().equals(List.of(stranger.getUUID()));
                String refused = refusal(() -> lua.unshare(core, strangers, "vr_placer_t_stranger"));
                found = !shared ? "the builder's turtle did not share: " + core.sharedWith()
                        : !REFUSED.equals(refused) ? "a stranger's turtle unshared: " + refused : null;
            } catch (LuaException e) {
                found = "refused: " + e.getMessage();
            }
            clear(level, at, 6);
            TestPlayers.remove(builder);
            TestPlayers.remove(stranger);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    /**
     * A turtle a machine placed is nobody's, even though CC records the machine's player as its owner (a fake player under the builder's
     * own id here, as Create's Deployer carries its placer's id): its share is refused. Broken and placed again by the builder's hand, the
     * same turtle (its computer id) shares, and still does after it moves, which makes it a new block entity; broken and placed by the
     * machine again, it is nobody's once more.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aTurtleAMachinePlacedIsNobodysUntilPlacedByHand(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_800, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_m_builder".getBytes()), "vr_placer_m_builder");
            ServerPlayer friend = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_m_friend".getBytes()), "vr_placer_m_friend");
            StationCoreBlockEntity core = station(level, at, builder.getUUID());
            var lua = new StationPeripheral();
            BlockPos turtleAt = at.south(2).above();
            String found;
            TestComputer[] held = new TestComputer[1];
            try {
                TestComputer computer = computer(placeAsFake(helper, level, at.south(2), builder.getUUID(), "turtle_normal"));
                held[0] = computer;
                String byMachine = refusal(() -> lua.share(core, computer, "vr_placer_m_friend"));
                level.setBlock(turtleAt, Blocks.AIR.defaultBlockState(), 3);
                BlockEntity again = placeAs(helper, builder, level, at.south(2), withId("turtle_normal", computer.getID()));
                int sameId = start(again);
                boolean shared = sameId == computer.getID() && lua.share(core, computer, "vr_placer_m_friend")
                        && core.sharedWith().equals(List.of(friend.getUUID()));
                found = !REFUSED.equals(byMachine) ? "a turtle a fake player under the builder's id placed shared: " + byMachine
                        : sameId != computer.getID() ? "the turtle placed again has another id: " + sameId + ", not " + computer.getID()
                        : !shared ? "the builder's turtle placed by hand did not share: " + core.sharedWith() : null;
                if (found == null) {
                    var turtle = (dan200.computercraft.api.turtle.ITurtleAccess) again.getClass().getMethod("getAccess").invoke(again);
                    found = turtle.teleportTo(level, turtleAt.east()) ? null : "the turtle could not move";
                }
            } catch (LuaException | ReflectiveOperationException e) {
                found = "refused: " + e.getMessage();
            }
            String before = found;
            TestComputer moved = held[0];
            helper.runAfterDelay(5, () -> {
                String result = before;
                if (result == null) {
                    String unshared = refusal(() -> {
                        if (!lua.unshare(core, moved, "vr_placer_m_friend")) {
                            throw new LuaException("the friend was not on the list");
                        }
                    });
                    result = unshared == null ? null : "the turtle that moved could not unshare: " + unshared;
                }
                if (result == null) {
                    // Broken and fed to a machine under the builder's id: nobody's again, though the builder had placed it by hand.
                    level.setBlock(turtleAt.east(), Blocks.AIR.defaultBlockState(), 3);
                    TestComputer fed = computer(placeAsFake(helper, level, at.south(4), builder.getUUID(), withId("turtle_normal", moved.getID())));
                    String byMachine = refusal(() -> lua.share(core, fed, "vr_placer_m_friend"));
                    result = fed.getID() != moved.getID() ? "the turtle fed to a machine has another id: " + fed.getID()
                            : !REFUSED.equals(byMachine) ? "the builder's turtle a machine placed again shared: " + byMachine : null;
                }
                clear(level, at, 4);
                TestPlayers.remove(builder);
                TestPlayers.remove(friend);
                helper.assertTrue(result == null, result);
                helper.succeed();
            });
        });
    }

    /**
     * A pocket computer counts as the player holding it, as it moves from pack to pack: the builder's shares, the same computer in a
     * stranger's pack is refused. (A pocket computer cannot reach a station's peripheral in plain CC, having no wired modem; the rule is
     * the same for it all the same.)
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPocketComputerCountsAsItsHolder(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_500, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_p_builder".getBytes()), "vr_placer_p_builder");
            ServerPlayer stranger = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_p_stranger".getBytes()), "vr_placer_p_stranger");
            for (ServerPlayer player : List.of(builder, stranger)) {
                player.teleportTo(level, at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5, 0f, 0f);
            }
            StationCoreBlockEntity core = station(level, at, builder.getUUID());
            var lua = new StationPeripheral();
            ItemStack pocket = pocket(POCKET_ID);
            String found;
            try {
                builder.getInventory().setItem(0, pocket);
                pocket.getItem().inventoryTick(pocket, level, builder, 0, false);
                Optional<UUID> held = ComputerPlacers.of(level.getServer(), POCKET_ID);
                TestComputer computer = computer(POCKET_ID);
                boolean shared = lua.share(core, computer, "vr_placer_p_stranger") && core.sharedWith().equals(List.of(stranger.getUUID()));
                builder.getInventory().setItem(0, ItemStack.EMPTY);
                stranger.getInventory().setItem(0, pocket);
                pocket.getItem().inventoryTick(pocket, level, stranger, 0, false);
                Optional<UUID> moved = ComputerPlacers.of(level.getServer(), POCKET_ID);
                String refused = refusal(() -> lua.unshare(core, computer, "vr_placer_p_stranger"));
                found = !held.equals(Optional.of(builder.getUUID())) ? "the pocket computer in the builder's pack counted as " + held
                        : !shared ? "the builder's pocket computer did not share: " + core.sharedWith()
                        : !moved.equals(Optional.of(stranger.getUUID())) ? "the pocket computer in a stranger's pack counted as " + moved
                        : !REFUSED.equals(refused) ? "the pocket computer in a stranger's pack unshared: " + refused : null;
            } catch (LuaException e) {
                found = "refused: " + e.getMessage();
            }
            builder.getInventory().setItem(0, ItemStack.EMPTY);
            stranger.getInventory().setItem(0, ItemStack.EMPTY);
            clear(level, at, 2);
            TestPlayers.remove(builder);
            TestPlayers.remove(stranger);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    /** The id of the pocket computer {@link #aPocketComputerCountsAsItsHolder} carries, its own. */
    private static final int POCKET_ID = 963_500;

    /**
     * Two running computers with one id (a copy) count as someone only when both have the same placer: two the builder placed share, a
     * third of that id a stranger placed makes all three refused.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void copiesOfAComputerCountOnlyWhenTheyAgree(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_600, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_c_builder".getBytes()), "vr_placer_c_builder");
            ServerPlayer stranger = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_c_stranger".getBytes()), "vr_placer_c_stranger");
            StationCoreBlockEntity core = station(level, at, builder.getUUID());
            var lua = new StationPeripheral();
            String found;
            try {
                BlockEntity first = placeAs(helper, builder, level, at.south(2), "computer_normal");
                BlockEntity copy = placeAs(helper, builder, level, at.south(4), "computer_normal");
                TestComputer computer = computer(first);
                setId(copy, computer.getID());
                start(copy);
                boolean shared = lua.share(core, computer, "vr_placer_c_stranger") && core.sharedWith().equals(List.of(stranger.getUUID()));
                BlockEntity strangers = placeAs(helper, stranger, level, at.south(6), "computer_normal");
                setId(strangers, computer.getID());
                start(strangers);
                String refused = refusal(() -> lua.unshare(core, computer, "vr_placer_c_stranger"));
                // Read straight too: CC keeps its running computers in a map of no fixed order, so a rule where one copy decides would
                // pass the refusal above whenever the stranger's came first; it never counts as nobody.
                Optional<UUID> together = ComputerPlacers.of(level.getServer(), computer.getID());
                found = !shared ? "two copies the builder placed did not share: " + core.sharedWith()
                        : !REFUSED.equals(refused) ? "copies with a stranger's among them unshared: " + refused
                        : together.isPresent() ? "copies that disagree counted as " + together : null;
            } catch (LuaException e) {
                found = "refused: " + e.getMessage();
            }
            clear(level, at, 8);
            TestPlayers.remove(builder);
            TestPlayers.remove(stranger);
            helper.assertTrue(found == null, found);
            helper.succeed();
        });
    }

    /** {@code getBuilder()} names a station's builder, online by their name and gone by the name last seen; nil with no builder. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aComputerReadsAStationsBuilder(GameTestHelper helper) {
        BlockPos at = new BlockPos(63_700, 80, 9_000);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer builder = TestPlayers.joinAs(helper, UUID.nameUUIDFromBytes("vr_placer_b_builder".getBytes()), "vr_placer_b_builder");
            StationCoreBlockEntity core = station(level, at, null);
            StationAnchorBlockEntity anchor = anchor(level, at.east(2), null);
            var coreLua = new StationPeripheral();
            var anchorLua = new StationAnchorPeripheral();
            String none = coreLua.getBuilder(core);
            String noneAnchor = anchorLua.getBuilder(anchor);
            core.setOwner(builder.getUUID());
            anchor.setOwner(builder.getUUID());
            String named = coreLua.getBuilder(core);
            String namedAnchor = anchorLua.getBuilder(anchor);
            clear(level, at, 2);
            TestPlayers.remove(builder);
            helper.assertTrue(none == null && noneAnchor == null, "a station with no builder read " + none + " and " + noneAnchor);
            helper.assertTrue("vr_placer_b_builder".equals(named) && "vr_placer_b_builder".equals(namedAnchor),
                    "the builder read as " + named + " and " + namedAnchor);
            helper.succeed();
        });
    }

    /** Starts the computer block's own computer, as its first tick would, and hands back a stand-in that calls with its id, as CC's does. */
    private static TestComputer computer(BlockEntity block) {
        return computer(start(block));
    }

    /**
     * Starts a computer block's own computer ({@code AbstractComputerBlockEntity.createServerComputer}, as its first tick does) and gives
     * its id. CC's internal class, reached by name as {@code ComputerPlacers} reaches it: the API we compile against has no such call.
     */
    static int start(BlockEntity block) {
        try {
            Object running = block.getClass().getMethod("createServerComputer").invoke(block);
            return (int) running.getClass().getMethod("getID").invoke(running);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CC: Tweaked's computer block entity changed", e);
        }
    }

    /** Gives a computer block the id {@code id} before it starts, as a copy of another computer carries it. */
    private static void setId(BlockEntity block, int id) {
        try {
            block.getClass().getMethod("setComputerID", int.class).invoke(block, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CC: Tweaked's computer block entity changed", e);
        }
    }

    private static TestComputer computer(int id) {
        return new TestComputer("computer_" + id, id);
    }

    /** {@code player} places CC's block {@code item} on top of a stone at {@code under}, by hand; the block entity placed. */
    private static BlockEntity placeAs(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos under, String item) {
        return placeAs(helper, player, level, under, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("computercraft", item))));
    }

    private static BlockEntity placeAs(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos under, ItemStack stack) {
        String item = stack.getItem().toString();
        level.setBlock(under.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(under, Blocks.STONE.defaultBlockState(), 3);
        player.teleportTo(level, under.getX() + 0.5, under.getY() + 3, under.getZ() + 0.5, 0f, 90f);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, hit(under));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockEntity placed = level.getBlockEntity(under.above());
        helper.assertTrue(placed != null && placed.getClass().getName().startsWith("dan200.computercraft."), item + " was not placed by " + player.getGameProfile().getName() + ": "
                + level.getBlockState(under.above()));
        return placed;
    }

    /** A fake player under {@code id} (as a machine acting for a player) places a computer on top of a stone at {@code under}. */
    private static BlockEntity placeAsFake(GameTestHelper helper, ServerLevel level, BlockPos under, UUID id) {
        return placeAsFake(helper, level, under, id, "computer_normal");
    }

    private static BlockEntity placeAsFake(GameTestHelper helper, ServerLevel level, BlockPos under, UUID id, String item) {
        return placeAsFake(helper, level, under, id, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("computercraft", item))));
    }

    private static BlockEntity placeAsFake(GameTestHelper helper, ServerLevel level, BlockPos under, UUID id, ItemStack stack) {
        String item = stack.getItem().toString();
        level.setBlock(under.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(under, Blocks.STONE.defaultBlockState(), 3);
        var fake = FakePlayerFactory.get(level, new GameProfile(id, "vr_placer_fake"));
        fake.setPos(under.getX() + 0.5, under.getY() + 3, under.getZ() + 0.5);
        fake.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(fake, InteractionHand.MAIN_HAND, hit(under)));
        fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockEntity placed = level.getBlockEntity(under.above());
        helper.assertTrue(placed != null && placed.getClass().getName().startsWith("dan200.computercraft."), "the fake player placed no " + item + ": " + level.getBlockState(under.above()));
        return placed;
    }

    /** A computer set at {@code pos} with no player placing it, as every computer placed before placers were recorded stands. */
    private static BlockEntity set(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal")).defaultBlockState(), 3);
        return level.getBlockEntity(pos);
    }

    private static BlockHitResult hit(BlockPos under) {
        return new BlockHitResult(Vec3.atCenterOf(under).add(0, 0.5, 0), Direction.UP, under, false);
    }

    private static StationCoreBlockEntity station(ServerLevel level, BlockPos pos, UUID builder) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
        StationCoreBlockEntity core = (StationCoreBlockEntity) level.getBlockEntity(pos);
        if (builder != null) {
            core.setOwner(builder);
        }
        return core;
    }

    private static StationAnchorBlockEntity anchor(ServerLevel level, BlockPos pos, UUID builder) {
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
        StationAnchorBlockEntity anchor = (StationAnchorBlockEntity) level.getBlockEntity(pos);
        if (builder != null) {
            anchor.setOwner(builder);
        }
        return anchor;
    }

    /** CC's plain Pocket Computer with its own id. */
    private static ItemStack pocket(int id) {
        return withId("pocket_computer_normal", id);
    }

    /** CC's item {@code item} carrying the computer id {@code id}, as a computer, turtle or pocket computer broken or picked up carries it. */
    @SuppressWarnings("unchecked")
    private static ItemStack withId(String item, int id) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("computercraft", item)));
        DataComponentType<Object> computerId = (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.fromNamespaceAndPath("computercraft", "computer_id"));
        stack.set(computerId, computerId.codecOrThrow().parse(NbtOps.INSTANCE, IntTag.valueOf(id)).getOrThrow());
        return stack;
    }

    /** Clears the blocks this class sets round {@code at}: the heart, an Anchor two east, and computers on stones to {@code south} south. */
    private static void clear(ServerLevel level, BlockPos at, int south) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(0, 0, 0), at.offset(2, 1, south))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    /** The message of the Lua error a call throws, or null when it throws none. */
    private static String refusal(LuaCall call) {
        try {
            call.run();
            return null;
        } catch (LuaException e) {
            return e.getMessage();
        }
    }

    private interface LuaCall {
        void run() throws LuaException;
    }
}
