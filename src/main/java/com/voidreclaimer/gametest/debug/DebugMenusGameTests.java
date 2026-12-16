package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugMenus;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.link.UplinkSeatBlockEntity;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code debug screen} (i072): the real block, made-up contents and a real menu, so the buttons and slots work. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DebugMenusGameTests {
    private DebugMenusGameTests() {}

    /** The spot's chunk is loaded and ticking before the body runs; far from every other test, and in a batch of its own. */
    private static final BlockPos SPOT = new BlockPos(140_000, 230, 0);

    /**
     * Every name opens a menu the server counts (an id from 1 to 100, still valid) on its own block, which stands where it was told. The
     * Fabricator's queue, output, Grid and energy are the made-up ones, and taking a stack from the screen's output slot empties the real
     * output: a click reaches the block, which a client-built picture's never does. The gravity blocks are left with no energy, so
     * their fields never move whoever tests them. A taken place places nothing, and an unknown name says so. The Shell Picker opens no
     * menu, and has a test of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "debug_screen")
    public static void debugScreenPlacesTheRealBlockAndOpensItsRealMenu(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, SPOT, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, SPOT.getX() + 0.5, SPOT.getY() + 1, SPOT.getZ() + 0.5);
            helper.runAfterDelay(5, () -> {
                StringBuilder problems = new StringBuilder();
                var source = player.createCommandSourceStack();
                int listed = DebugMenus.command(source, player, null, null);
                if (listed != DebugMenus.ENTRIES.size()) {
                    problems.append("listed ").append(listed).append("; ");
                }
                int at = 0;
                for (DebugMenus.Entry entry : DebugMenus.ENTRIES) {
                    if (!entry.opensMenu()) {
                        continue;
                    }
                    BlockPos pos = SPOT.offset(-6 + at * 2, 2, 2);
                    at++;
                    int result = DebugMenus.command(source, player, entry.name(), pos);
                    boolean block = space.getBlockState(pos).is(entry.block().get());
                    var menu = player.containerMenu;
                    boolean opened = menu != null && menu != player.inventoryMenu && menu.containerId >= 1 && menu.containerId <= 100 && menu.stillValid(player);
                    if (result != 1 || !block || !opened) {
                        problems.append(entry.name()).append(" (result ").append(result).append(", block ").append(block).append(", menu ")
                                .append(menu == null ? "none" : menu.getClass().getSimpleName() + " " + menu.containerId).append("); ");
                    }
                    if (entry.name().equals("fabricator")) {
                        problems.append(fabricator(space, player, pos));
                    }
                    problems.append(contents(space, pos));
                    if (entry.name().startsWith("gravity") && space.getBlockEntity(pos) instanceof GravityGeneratorBlockEntity generator
                            && generator.storedEnergy() != 0) {
                        problems.append(entry.name()).append(" has energy; ");
                    }
                    player.closeContainer();
                }
                // A taken place: nothing changes, and the stone stays.
                BlockPos taken = SPOT.offset(2, 3, 0);
                space.setBlock(taken, Blocks.STONE.defaultBlockState(), 3);
                if (DebugMenus.command(source, player, "fabricator", taken) != 0 || !space.getBlockState(taken).is(Blocks.STONE)) {
                    problems.append("a taken place was built over; ");
                }
                if (DebugMenus.command(source, player, "no_such_screen", SPOT.offset(2, 5, 0)) != 0) {
                    problems.append("an unknown name opened something; ");
                }
                BlockPos.betweenClosed(SPOT.offset(-12, -12, -12), SPOT.offset(12, 12, 12)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
                if (problems.length() > 0) {
                    helper.fail(problems.toString());
                } else {
                    helper.succeed();
                }
            });
        });
    }

    /** What is wrong with the made-up contents of the Probe Launcher, the Station Core and the Station Anchor, or nothing. */
    private static String contents(ServerLevel space, BlockPos pos) {
        var entity = space.getBlockEntity(pos);
        if (entity instanceof ProbeLauncherBlockEntity launcher) {
            return launcher.coilCount() == ProbeLauncherBlockEntity.COIL_SLOTS && !launcher.payload().getStackInSlot(0).isEmpty()
                    && !launcher.casings().getStackInSlot(0).isEmpty() && launcher.storedEnergy() == launcher.energyCapacity()
                    && pos.offset(3_000, 0, 2_000).equals(launcher.target()) ? "" : "the launcher is not the made-up one; ";
        }
        if (entity instanceof StationCoreBlockEntity core) {
            return !core.getItem(0).isEmpty() && core.getItem(DebugMenus.FAR_SLOT).is(Items.GOLD_INGOT) && core.stationName().startsWith("Hadar")
                    ? "" : "the Core is not the made-up one; ";
        }
        if (entity instanceof StationAnchorBlockEntity anchor) {
            return !anchor.chest().getStackInSlot(0).isEmpty() && anchor.chest().getStackInSlot(DebugMenus.FAR_SLOT).is(Items.GOLD_INGOT)
                    && anchor.storedEnergy() == anchor.energyCapacity() ? "" : "the Anchor is not the made-up one; ";
        }
        return "";
    }

    /** What is wrong with the placed Fabricator and its menu, or nothing. */
    private static String fabricator(ServerLevel space, ServerPlayer player, BlockPos pos) {
        StringBuilder wrong = new StringBuilder();
        if (!(space.getBlockEntity(pos) instanceof FabricatorBlockEntity fabricator)) {
            return "no Fabricator; ";
        }
        if (fabricator.jobs().isEmpty() || fabricator.jobs().get(0).progress() != 36) {
            wrong.append("the front job is not 60% done; ");
        }
        if (!fabricator.output().getStackInSlot(0).is(Items.IRON_PICKAXE) || !fabricator.pattern().get(0).is(Items.IRON_INGOT)
                || fabricator.storedEnergy() != fabricator.energyCapacity()) {
            wrong.append("output, Grid or energy is not the made-up one; ");
        }
        if (player.containerMenu instanceof FabricatorMenu menu) {
            // The bread, slot 1: shift-click takes it into the player's inventory, and the block's output is the one that loses it.
            menu.clicked(1, 0, ClickType.QUICK_MOVE, player);
            if (!fabricator.output().getStackInSlot(1).isEmpty() || player.getInventory().countItem(Items.BREAD) != 64) {
                wrong.append("a shift-click did not take the output into the inventory; ");
            }
        } else {
            wrong.append("the menu is not the Fabricator's; ");
        }
        return wrong.toString();
    }

    /** A second far spot, 64 blocks from the first, so the two tests of the batch share no chunk. */
    private static final BlockPos CLEAR_SPOT = new BlockPos(140_064, 230, 0);

    /**
     * {@code debug screen clear} (n1113t-debug-screen) takes away the newest block {@code debug screen} placed for the player that still
     * stands, newest first, and nothing else. The block entity goes first, so a Fabricator's made-up output is not spilled as items; a
     * place built over meanwhile keeps what was built, and the next block back goes instead; another player's blocks are not touched;
     * only the last 16 are remembered; and with none left it says so and does nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "debug_screen")
    public static void debugScreenClearTakesAwayTheNewestBlockThatStillStands(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, CLEAR_SPOT, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, CLEAR_SPOT.getX() + 0.5, CLEAR_SPOT.getY() + 1, CLEAR_SPOT.getZ() + 0.5);
            ServerPlayer other = TestPlayers.survivalInDeepSpace(helper, CLEAR_SPOT.getX() + 0.5, CLEAR_SPOT.getY() + 1, CLEAR_SPOT.getZ() + 3.5);
            helper.runAfterDelay(5, () -> {
                StringBuilder problems = new StringBuilder();
                var source = player.createCommandSourceStack();
                var otherSource = other.createCommandSourceStack();
                if (DebugMenus.clear(source, player) != 0) {
                    problems.append("a clear with nothing placed did something; ");
                }
                BlockPos core = CLEAR_SPOT.offset(-4, 2, 2);
                BlockPos sphere = CLEAR_SPOT.offset(0, 2, 2);
                BlockPos fabricator = CLEAR_SPOT.offset(4, 2, 2);
                DebugMenus.command(source, player, "station_core", core);
                DebugMenus.command(source, player, "gravity_sphere", sphere);
                DebugMenus.command(source, player, "fabricator", fabricator);
                player.closeContainer();
                if (DebugMenus.clear(otherSource, other) != 0 || space.getBlockState(fabricator).isAir()) {
                    problems.append("another player's clear took this player's block; ");
                }
                // The newest, the Fabricator: gone, and its made-up output is not spilled.
                int newest = DebugMenus.clear(source, player);
                if (newest != 1 || !space.getBlockState(fabricator).isAir() || space.getBlockState(sphere).isAir() || space.getBlockState(core).isAir()) {
                    problems.append("the newest block was not the one taken away (result ").append(newest).append("); ");
                }
                if (!space.getEntitiesOfClass(ItemEntity.class, new AABB(fabricator).inflate(4)).isEmpty()) {
                    problems.append("a cleared Fabricator spilled its output; ");
                }
                // The sphere is built over: it stays what it now is, and the Station Core, the next back, goes.
                space.setBlock(sphere, Blocks.STONE.defaultBlockState(), 3);
                int passed = DebugMenus.clear(source, player);
                if (passed != 1 || !space.getBlockState(core).isAir() || !space.getBlockState(sphere).is(Blocks.STONE)) {
                    problems.append("a place built over was taken away, or the block behind it was not (result ").append(passed).append("); ");
                }
                if (DebugMenus.clear(source, player) != 0 || !space.getBlockState(sphere).is(Blocks.STONE)) {
                    problems.append("a clear with none left did something; ");
                }
                // Only the last 16 are remembered: of 17 placed, the first stays.
                BlockPos row = CLEAR_SPOT.offset(-8, 5, -6);
                for (int i = 0; i < 17; i++) {
                    DebugMenus.command(source, player, "artificial_mass", row.offset(i, 0, 0));
                }
                player.closeContainer();
                int cleared = 0;
                while (DebugMenus.clear(source, player) == 1) {
                    cleared++;
                }
                if (cleared != 16 || space.getBlockState(row).isAir() || !space.getBlockState(row.offset(1, 0, 0)).isAir()) {
                    problems.append("17 placed and ").append(cleared).append(" cleared (16 are remembered, so the first stays); ");
                }
                BlockPos.betweenClosed(CLEAR_SPOT.offset(-12, -12, -12), CLEAR_SPOT.offset(12, 12, 12)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
                TestPlayers.remove(player);
                TestPlayers.remove(other);
                if (problems.length() > 0) {
                    helper.fail(problems.toString());
                } else {
                    helper.succeed();
                }
            });
        });
    }

    /** A third far spot, 64 blocks on, so it shares no chunk with the other two. */
    private static final BlockPos PICKER_SPOT = new BlockPos(140_128, 230, 0);

    /**
     * {@code debug screen shell_picker} (i072) puts a real Uplink Seat down with {@link DebugMenus#PICKER_SHELLS} new shells of the player's
     * beside it, more than the picker's page holds (n1114y-picker-which-shells), all on the player's list and in reach, and opens no menu: the
     * picker is the seat's list, sent to the client, once, with every row ready. A pick
     * from the list sent links the player from that seat for real. While they are linked, {@code debug screen clear} leaves the seat be
     * (taken away without its break, it could not tell the link it went); after a wake it takes the seat away.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "debug_screen")
    public static void debugScreenShellPickerLinksForReal(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, PICKER_SPOT, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, PICKER_SPOT.getX() + 0.5, PICKER_SPOT.getY() + 1, PICKER_SPOT.getZ() + 0.5);
            BlockPos pos = PICKER_SPOT.offset(0, 2, 2);
            helper.runAfterDelay(5, () -> {
                var source = player.createCommandSourceStack();
                TestPlayers.Recorder sent = TestPlayers.record(player, ShellListPayload.TYPE);
                int result = DebugMenus.command(source, player, "shell_picker", pos);
                // What the client is sent is the picker: one list, from this seat, of more shells than a page holds, every one of which can be picked.
                List<ShellRow> rows = sent.count(ShellListPayload.class) == 1 && sent.lastSent(ShellListPayload.class) instanceof ShellListPayload list && list.seat().filter(pos::equals).isPresent()
                        ? list.rows() : List.of();
                if (result != 1 || !(space.getBlockEntity(pos) instanceof UplinkSeatBlockEntity seat) || player.containerMenu != player.inventoryMenu
                        || rows.size() != DebugMenus.PICKER_SHELLS || rows.size() <= ShellRow.ON_A_PAGE || !rows.stream().allMatch(ShellRow::ready)) {
                    String rowsSaid = Signal.rows(player).stream().map(ShellRow::status).toList().toString();
                    String menu = player.containerMenu.getClass().getSimpleName();
                    int lists = sent.count(ShellListPayload.class);
                    pickerCleanUp(space, player);
                    helper.fail("result " + result + ", lists sent " + lists + ", rows " + rowsSaid + ", menu " + menu);
                    return;
                }
                UUID picked = rows.get(0).shell();
                seat.connect(player, picked);
                helper.startSequence()
                        .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "a pick from the debug seat made no link"))
                        .thenExecute(() -> {
                            boolean occupied = seat.occupant().filter(player::equals).isPresent();
                            int whileLinked = DebugMenus.clear(source, player);
                            boolean kept = space.getBlockState(pos).is(ModBlocks.UPLINK_SEAT.get());
                            boolean woken = Links.wake(player) == Links.Result.WOKEN;
                            int afterWake = DebugMenus.clear(source, player);
                            boolean taken = space.getBlockState(pos).isAir();
                            pickerCleanUp(space, player);
                            helper.assertTrue(occupied, "the seat does not know its occupant");
                            helper.assertTrue(whileLinked == 0 && kept, "clear took away a seat someone is linked from");
                            helper.assertTrue(woken, "no wake");
                            helper.assertTrue(afterWake == 1 && taken, "clear left the seat after the wake");
                            helper.succeed();
                        });
            });
        });
    }

    /** A fourth far spot, 64 blocks past the third. */
    private static final BlockPos TALL_PICKER_SPOT = new BlockPos(140_192, 230, 0);

    /**
     * {@code debug screen shell_picker} for a Titan's tall body (the owner's idea n1119o-picker-big-body; a Shuttle's eyes, about 3.2 blocks up, keep the usual spot in reach): three blocks along the gaze from
     * its eyes is past the picker's reach of its feet, so the seat goes just past its side, level with its feet, where its picker stays open
     * and a pick is taken; a body of the usual height still gets the seat three blocks along its gaze.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "debug_screen")
    public static void debugScreenShellPickerForATallBodyPutsTheSeatInReach(GameTestHelper helper) {
        TestAreas.inEntityTickingArea(helper, TALL_PICKER_SPOT, 12, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, TALL_PICKER_SPOT.getX() + 0.5, TALL_PICKER_SPOT.getY() + 1, TALL_PICKER_SPOT.getZ() + 0.5);
            var entry = DebugMenus.find("shell_picker").orElseThrow();
            boolean usual = DebugMenus.defaultPos(player, entry).equals(DebugMenus.defaultPos(player));
            com.voidreclaimer.body.Bodies.store(player, com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.TITAN));
            // A player's eyes and box follow a new scale in its own tick, which a test player does not run: refreshed here, as a real one is.
            player.refreshDimensions();
            helper.runAfterDelay(5, () -> {
                double reach = com.voidreclaimer.network.PickShellPayload.USE_DISTANCE;
                BlockPos gaze = DebugMenus.defaultPos(player);
                boolean gazeOut = player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(gaze)) > reach * reach;
                TestPlayers.Recorder sent = TestPlayers.record(player, ShellListPayload.TYPE);
                int result = DebugMenus.command(player.createCommandSourceStack(), player, "shell_picker", null);
                BlockPos seat = sent.count(ShellListPayload.class) == 1 && sent.lastSent(ShellListPayload.class) instanceof ShellListPayload list ? list.seat().orElse(null) : null;
                double away = seat == null ? Double.NaN : Math.sqrt(player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(seat)));
                boolean placed = seat != null && space.getBlockEntity(seat) instanceof UplinkSeatBlockEntity;
                boolean outside = seat != null && !player.getBoundingBox().intersects(new AABB(seat));
                pickerCleanUp(space, player, TALL_PICKER_SPOT);
                helper.assertTrue(usual, "a body of the usual height did not get the seat three blocks along its gaze");
                helper.assertTrue(gazeOut, "the Titan's eyes are not so high that the usual spot is out of the picker's reach: the test proves nothing");
                helper.assertTrue(result == 1 && placed, "no seat was placed and its list sent (result " + result + ", lists " + sent.count(ShellListPayload.class) + ")");
                helper.assertTrue(away <= reach && outside, "the seat is " + away + " blocks from the feet, " + (outside ? "outside" : "inside") + " the body");
                helper.succeed();
            });
        });
    }

    /** The shells, the seat's mirror and the seat go, the player's list is emptied, and the player leaves. */
    private static void pickerCleanUp(ServerLevel space, ServerPlayer player) {
        pickerCleanUp(space, player, PICKER_SPOT);
    }

    private static void pickerCleanUp(ServerLevel space, ServerPlayer player, BlockPos spot) {
        space.getEntitiesOfClass(BodyHost.class, new AABB(spot).inflate(24.0)).forEach(BodyHost::discard);
        BlockPos.betweenClosed(spot.offset(-8, -8, -8), spot.offset(8, 8, 8)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
    }
}
