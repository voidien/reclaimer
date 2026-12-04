package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.link.Signal;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.probe.ProbeMenu;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.weather.WeatherState;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The far screens list (`link/FarScreenPlaces`): who joins it, and what a loaded chunk can take off it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FarScreensGameTests {
    private FarScreensGameTests() {
    }

    /**
     * A machine placed straight after a use that changed a block and did not succeed still joins: NeoForge tells that use's change in
     * front of the placing, as one event of several blocks that names the stale one. The change is left behind here the way such a use
     * leaves it, so the test needs no other test to run before it (it was found by a shuffled batch order, seed 6).
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "far_screens_stale_place")
    public static void aMachinePlacedAfterAUseThatLeftAChangeBehindStillJoins(GameTestHelper helper) {
        BlockPos placed = new BlockPos(179_300, 80, 0);
        BlockPos stale = placed.east(5);
        TestAreas.inLoadedArea(helper, placed, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, placed.getX() + 0.5, placed.getY() + 2, placed.getZ() + 1.5);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(placed.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(stale, Blocks.STONE.defaultBlockState(), 3);
            // What a use that changes a block and then fails leaves in the level: the change, recorded and never told.
            level.capturedBlockSnapshots.clear();
            level.captureBlockSnapshots = true;
            level.setBlock(stale, Blocks.AIR.defaultBlockState(), 3);
            level.captureBlockSnapshots = false;
            int left = level.capturedBlockSnapshots.size();

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.FABRICATOR.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(placed.below()).add(0, 0.5, 0), Direction.UP, placed.below(), false));
            FarScreens list = player.getData(ModAttachments.FAR_SCREENS);
            boolean set = level.getBlockState(placed).is(ModBlocks.FAR_SCREENS);
            GlobalPos placedAt = GlobalPos.of(level.dimension(), placed);
            level.capturedBlockSnapshots.clear();
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(left == 1, "the stale change was not left behind, so the test shows nothing: " + left + " recorded");
            helper.assertTrue(set, "the Fabricator was not placed");
            helper.assertTrue(list.has(placedAt), "a machine placed after a use that left a change behind did not join: " + list);
            helper.assertTrue(list.kind(placedAt).equals(Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.FABRICATOR.get()))), "its row says " + list.kind(placedAt));
            helper.assertTrue(!list.has(GlobalPos.of(level.dimension(), stale)), "the stale change joined the list: " + list);
            helper.succeed();
        });
    }

    /**
     * Placed by the player joins; set by a command does not until a hand opens it; broken in a loaded chunk leaves, unloaded stays. Each
     * row knows what its machine is, and a loaded chunk tells it again when the machine is swapped for another.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMachineJoinsTheFarScreensListWhenPlacedOrOpenedByHand(GameTestHelper helper) {
        BlockPos placed = new BlockPos(178_900, 80, 0);
        BlockPos opened = placed.east(3);
        TestAreas.inLoadedArea(helper, placed, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, placed.getX() + 0.5, placed.getY() + 2, placed.getZ() + 1.5);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(placed.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(opened, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(opened, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.FABRICATOR.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(placed.below()).add(0, 0.5, 0), Direction.UP, placed.below(), false));
            helper.assertTrue(level.getBlockState(placed).is(ModBlocks.FAR_SCREENS), "the Fabricator was not placed: " + level.getBlockState(placed));
            GlobalPos placedAt = GlobalPos.of(level.dimension(), placed);
            GlobalPos openedAt = GlobalPos.of(level.dimension(), opened);
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).has(placedAt), "a placed machine did not join: " + player.getData(ModAttachments.FAR_SCREENS));
            Optional<ResourceLocation> fabricator = Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.FABRICATOR.get()));
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).kind(placedAt).equals(fabricator), "a placed machine's row says " + player.getData(ModAttachments.FAR_SCREENS).kind(placedAt));
            helper.assertTrue(!player.getData(ModAttachments.FAR_SCREENS).has(openedAt), "a machine nobody placed or opened joined");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(opened), Direction.UP, opened, false));
            player.closeContainer();
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).has(openedAt), "a machine opened by hand did not join");
            helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).kind(openedAt).equals(fabricator), "a machine opened by hand's row says " + player.getData(ModAttachments.FAR_SCREENS).kind(openedAt));

            GlobalPos unloaded = GlobalPos.of(level.dimension(), new BlockPos(178_900, 80, 900_000));
            FarScreenPlaces.note(player, unloaded);
            level.setBlock(placed, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(opened, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            FarScreens checked = FarScreenPlaces.checked(player);
            level.setBlock(opened, Blocks.AIR.defaultBlockState(), 3);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(!checked.has(placedAt), "a machine broken in a loaded chunk stayed: " + checked);
            helper.assertTrue(checked.has(openedAt), "a machine still standing left: " + checked);
            helper.assertTrue(checked.kind(openedAt).equals(Optional.of(BuiltInRegistries.BLOCK.getKey(ModBlocks.PROBE_LAUNCHER.get()))),
                    "a machine swapped for another still says " + checked.kind(openedAt));
            helper.assertTrue(checked.has(unloaded) && checked.kind(unloaded).isEmpty(), "a machine in a chunk that is not loaded left, or got a kind: " + checked);
            helper.succeed();
        });
    }

    private static final String OPEN_BATCH = "far_screens_open";
    private static final UUID NEAR_ROW = new UUID(178_600L, 1L);
    private static final UUID FAR_ROW = new UUID(178_600L, 2L);
    /** Past one network read of an open far screen ({@code FarMenus.EVERY_TICKS}), in ticks. */
    private static final int AFTER_A_READ = 25;

    /** Even after a failure: no storm left in deep space, and no row left to chain another relay test through. */
    @AfterBatch(batch = OPEN_BATCH)
    public static void afterOpen(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            forget(space);
        }
    }

    private static void forget(ServerLevel space) {
        space.setData(ModAttachments.WEATHER, WeatherState.NONE);
        space.setData(ModAttachments.RELAYS, Relays.of(space).without(NEAR_ROW).without(FAR_ROW));
    }

    /**
     * A listed Probe Launcher opens from afar where the relays reach the body, and only there (far machine screens, PR 2). Opened so it is
     * controls only: no body slots, and no click, key or shift-click moves an item, while a button still works. It closes when a relay on
     * the chain goes dark or the block goes, and a storm takes a weak hop down as it does a link. By hand it still has the body's slots.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = OPEN_BATCH)
    public static void aListedLauncherOpensFromAfarOverTheRelaysAsControlsOnly(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            forget(level);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(pos).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_600, 80, 900_000);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            var launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(pos);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            GlobalPos place = GlobalPos.of(level.dimension(), pos);

            player.openMenu(launcher);
            helper.assertTrue(player.containerMenu instanceof ProbeMenu hand && hand.far() == null
                    && hand.slots.size() == 2 + ProbeLauncherBlockEntity.COIL_SLOTS + 36, "by hand the launcher's screen is " + player.containerMenu.slots.size() + " slots");
            roundTrip(helper, level, launcher, player, false);
            player.closeContainer();
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            refused(helper, player, place, "not_listed");
            FarScreenPlaces.note(player, place);
            refused(helper, player, place, "out_of_reach");

            // The seat the shell is linked from counts too: half its range from the machine, the body as far again, and no relay.
            var seat = new LinkState.Place(level.dimension(), Vec3.atCenterOf(pos).add(0, 0, -0.45 * Signal.range(level.getServer(),
                    new LinkState.Place(level.dimension(), Vec3.atCenterOf(pos), 0f, 0f))), 0f, 0f);
            double seatRange = Signal.range(level.getServer(), seat);
            player.teleportTo(body.x, body.y, pos.getZ() + 0.5 - 0.9 * seatRange);
            player.setData(ModAttachments.LINK, new LinkState(Optional.of(new LinkState.Link(new UUID(178_600L, 3L), 0L, new CompoundTag(), seat,
                    Optional.of(new UUID(178_600L, 4L)), 0L, false, 0L)), List.of(), List.of(), List.of()));
            Component bySeat = FarMenus.open(player, place);
            boolean seatOpened = player.containerMenu instanceof ProbeMenu;
            player.closeContainer();
            player.setData(ModAttachments.LINK, LinkState.NONE);
            Component noSeat = FarMenus.open(player, place);
            player.closeContainer();
            player.teleportTo(body.x, body.y, body.z);
            helper.assertTrue(bySeat == null && seatOpened, "the linked seat's reach did not open it: " + key(bySeat));
            helper.assertTrue(noSeat != null, "it opened past the seat's reach with no seat");

            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            Component refusal = FarMenus.open(player, place);
            helper.assertTrue(refusal == null, "a chain of relays from the body did not open it: " + key(refusal));
            helper.assertTrue(player.containerMenu instanceof ProbeMenu, "no launcher screen opened: " + player.containerMenu);
            ProbeMenu menu = (ProbeMenu) player.containerMenu;
            helper.assertTrue(menu.far() != null && menu.launcher() == launcher, "the screen was not opened from afar on this launcher");
            helper.assertTrue(menu.slots.size() == 2 + ProbeLauncherBlockEntity.COIL_SLOTS, "a far screen has " + menu.slots.size() + " slots, the body's among them");
            roundTrip(helper, level, launcher, player, true);

            launcher.payload().setStackInSlot(0, new ItemStack(ModItems.DRONE_SHELL.get()));
            player.getInventory().setItem(0, new ItemStack(Items.STONE));
            menu.clicked(ProbeMenu.PAYLOAD_SLOT, 0, ClickType.PICKUP, player);
            menu.clicked(ProbeMenu.PAYLOAD_SLOT, 0, ClickType.SWAP, player);
            menu.clicked(ProbeMenu.PAYLOAD_SLOT, 0, ClickType.QUICK_MOVE, player);
            ItemStack shifted = menu.quickMoveStack(player, ProbeMenu.PAYLOAD_SLOT);
            helper.assertTrue(launcher.payload().getStackInSlot(0).is(ModItems.DRONE_SHELL.get()) && menu.getCarried().isEmpty()
                    && shifted.isEmpty() && player.getInventory().getItem(0).is(Items.STONE)
                    && player.getInventory().countItem(ModItems.DRONE_SHELL.get()) == 0,
                    "an item moved from afar: payload " + launcher.payload().getStackInSlot(0) + ", carried " + menu.getCarried() + ", hotbar " + player.getInventory().getItem(0));
            boolean blind = launcher.blind();
            helper.assertTrue(menu.clickMenuButton(player, ProbeMenu.TOGGLE_BLIND) && launcher.blind() != blind, "a button did nothing from afar");
            helper.assertTrue(menu.stillValid(player), "the far screen closed at once");

            Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), false, Optional.empty()));
            helper.startSequence()
                    .thenExecuteAfter(AFTER_A_READ, () -> {
                        helper.assertTrue(!menu.stillValid(player), "the far screen stayed open with the relay by the body dark");
                        player.closeContainer();
                        Relays.note(level, new RelayList.Entry(NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
                        helper.assertTrue(FarMenus.open(player, place) == null && player.containerMenu instanceof ProbeMenu, "it did not open again with the relay lit");
                        ProbeMenu again = (ProbeMenu) player.containerMenu;
                        helper.assertTrue(again.stillValid(player), "the far screen closed with the chain lit");
                        level.removeBlock(pos, false);
                        helper.assertTrue(!again.stillValid(player), "the far screen stayed open with its launcher gone");
                        player.closeContainer();

                        // One hop at the edge of a relay's reach, which a storm takes down.
                        level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
                        Relays.note(level, new RelayList.Entry(FAR_ROW, unloaded.east(), body.add(0, 0, 1.37 * r), true, Optional.empty()));
                        Component clear = FarMenus.open(player, place);
                        helper.assertTrue(clear == null, "a weak hop with no storm did not open it: " + key(clear));
                        player.closeContainer();
                        level.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
                        refused(helper, player, place, "out_of_reach");
                        forget(level);
                        level.removeBlock(pos, false);
                        player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    private static final String DEBUG_BATCH = "far_screens_debug";
    private static final UUID DEBUG_NEAR_ROW = new UUID(179_100L, 1L);
    private static final UUID DEBUG_FAR_ROW = new UUID(179_100L, 2L);

    /** Even after a failure: no relay of this test's left to reach another's machine. */
    @AfterBatch(batch = DEBUG_BATCH)
    public static void afterDebug(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(DEBUG_NEAR_ROW).without(DEBUG_FAR_ROW));
        }
    }

    /**
     * {@code debug far} and {@code debug far N} (the owner's ideas n1117i-debug-far and n1117a-debug-farscreen), run as the command: an
     * empty list says so; a listed launcher with no relay is stopped at the network, after the gates before it, with the reading from
     * the body; with relays it opens from afar for real past every gate; and a row that is not there says how many there are.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = DEBUG_BATCH)
    public static void debugFarWalksEachGateAndOpensARowFromAfar(GameTestHelper helper) {
        BlockPos pos = new BlockPos(179_100, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setData(ModAttachments.WEATHER, WeatherState.NONE);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(pos).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(179_100, 80, 900_000);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            String name = player.getGameProfile().getName();
            GlobalPos place = GlobalPos.of(level.dimension(), pos);
            try {
                List<String> empty = debugFar(player, "");
                helper.assertTrue(empty.equals(List.of("No machine on " + name + "'s far screens list.")), "an empty list read " + empty);

                FarScreenPlaces.note(player, place);
                List<String> dark = debugFar(player, " 1");
                helper.assertTrue(dark.size() == 6 && dark.get(0).startsWith("Row 1: void_reclaimer:probe_launcher at void_reclaimer:deep_space 179100 80 0: ")
                        && dark.get(1).startsWith("  the network from the body: does not reach it, strength ") && dark.get(1).endsWith(" on the chain; no storm")
                        && dark.get(2).equals("  passed: " + FarMenus.GATES.get(0)) && dark.get(4).equals("  passed: " + FarMenus.GATES.get(2))
                        && dark.get(5).startsWith("  stopped at: the network reaches it from the body (the player is told \""),
                        "with no relay, debug far 1 read " + dark);
                helper.assertFalse(player.containerMenu instanceof ProbeMenu, "a screen opened with no relay");

                Vec3 near = body.add(0, 0, 0.4 * r);
                Relays.note(level, new RelayList.Entry(DEBUG_NEAR_ROW, unloaded, near, true, Optional.empty()));
                Relays.note(level, new RelayList.Entry(DEBUG_FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
                List<String> listed = debugFar(player, "");
                helper.assertTrue(listed.size() == 2 && listed.get(0).equals(name + "'s far screens: 1 (debug far N opens row N)")
                        && listed.get(1).startsWith("  1. void_reclaimer:probe_launcher at void_reclaimer:deep_space 179100 80 0: ")
                        && listed.get(1).contains(", ready, signal "), "the list read " + listed);
                List<String> lit = debugFar(player, " 1");
                helper.assertTrue(lit.size() == 3 + FarMenus.GATES.size() && lit.get(1).startsWith("  the network from the body: reaches it, strength ")
                        && lit.get(1).endsWith(String.format(Locale.ROOT, " on the chain; the body heard by the node at %.1f %.1f %.1f (range %.0f); no storm",
                                near.x, near.y, near.z, r)) && lit.get(lit.size() - 2).equals("  passed: " + FarMenus.GATES.get(FarMenus.GATES.size() - 1))
                        && lit.get(lit.size() - 1).equals("  opened from afar: ProbeMenu"), "with the relays lit, debug far 1 read " + lit);
                helper.assertTrue(player.containerMenu instanceof ProbeMenu menu && menu.far() != null, "debug far 1 opened no far launcher screen: " + player.containerMenu);
                player.closeContainer();

                // A storm where the launcher is: the reading says what it took, and how strong the chain was before.
                level.setData(ModAttachments.WEATHER, new WeatherState(Optional.of(VoidReclaimer.id("ion_storm")), 0, 100, 1f, -1));
                Signal.BodyChain chain = Signal.chainFromBody(player, level.dimension(), Vec3.atCenterOf(pos));
                List<String> stormy = debugFar(player, " 1");
                helper.assertTrue(chain.stormLoss() > 0.0 && chain.clear().reachable() && chain.clear().strength() > chain.reading().strength()
                        && stormy.get(1).endsWith(String.format(Locale.ROOT, "; a storm takes %.2f of it, strength %.2f before", chain.stormLoss(),
                        chain.clear().strength())), "in a storm, debug far 1 read " + stormy + " (loss " + chain.stormLoss() + ", " + chain.clear() + " then "
                        + chain.reading() + ")");
                player.closeContainer();
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);

                List<String> none = debugFar(player, " 2");
                helper.assertTrue(none.equals(List.of("No row 2: " + name + "'s far screens list has 1.")), "a row not there read " + none);
                helper.succeed();
            } finally {
                player.closeContainer();
                level.setData(ModAttachments.WEATHER, WeatherState.NONE);
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(DEBUG_NEAR_ROW).without(DEBUG_FAR_ROW));
                level.removeBlock(pos, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    /** Runs {@code debug far} with {@code args} as the player, and returns its plain lines. */
    private static List<String> debugFar(ServerPlayer player, String args) {
        List<String> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                if (message.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents line) {
                    lines.add(line.text());
                }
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
        var source = player.createCommandSourceStack().withSource(capture).withPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS);
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer debug far" + args);
        return lines;
    }

    /** What the server writes for the client's menu, read as the client reads it: the same slots, and every byte read. */
    private static void roundTrip(GameTestHelper helper, ServerLevel level, ProbeLauncherBlockEntity launcher, ServerPlayer player, boolean far) {
        var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
        launcher.writeClientSideData(player.containerMenu, written);
        ProbeMenu client = new ProbeMenu(player.containerMenu.containerId, player.getInventory(), written);
        helper.assertTrue(client.slots.size() == player.containerMenu.slots.size() && written.readableBytes() == 0 && (client.far() != null) == far,
                "the client's menu has " + client.slots.size() + " slots against the server's " + player.containerMenu.slots.size() + ", "
                        + written.readableBytes() + " bytes unread, far " + (client.far() != null) + ", want " + far);
    }

    private static final String SHIP_BATCH = "far_screens_ship";
    private static final UUID SHIP_ROW = new UUID(178_300L, 1L);

    @AfterBatch(batch = SHIP_BATCH)
    public static void afterShip(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(SHIP_ROW));
        }
    }

    /**
     * A launcher aboard a ship opens from afar while the ship is there, and its screen closes, with nothing thrown, the moment the ship is
     * removed (a black hole takes it): the plot lingers with the block entity in place, which has no world place to read the network at,
     * and a button's block update there would be refused by Sable (the review of 2026-11-17). Its place is then refused as not loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = SHIP_BATCH)
    public static void aFarScreenAboardARemovedShipClosesWithoutAThrow(GameTestHelper helper) {
        BlockPos pos = new BlockPos(178_300, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new org.joml.Quaterniond(), (level, top) -> level.setBlock(top, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3));
            boolean removed = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            try {
                ProbeLauncherBlockEntity aboard = null;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof ProbeLauncherBlockEntity found) {
                        aboard = found;
                    }
                }
                helper.assertTrue(aboard != null, "no launcher aboard the deck");
                BlockPos plot = aboard.getBlockPos();
                GlobalPos place = GlobalPos.of(space.dimension(), plot);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, place);
                Relays.note(space, new RelayList.Entry(SHIP_ROW, new BlockPos(178_300, 80, 900_000), Vec3.atCenterOf(pos), true, Optional.empty()));
                Component refusal = FarMenus.open(player, place);
                helper.assertTrue(refusal == null && player.containerMenu instanceof ProbeMenu, "a launcher aboard a ship did not open from afar: " + key(refusal));
                ProbeMenu menu = (ProbeMenu) player.containerMenu;
                helper.assertTrue(menu.far() != null && menu.stillValid(player), "the far screen aboard closed at once");
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(com.voidreclaimer.ship.Ships.lingering(space, plot), "the removed deck's plot is not lingering at " + plot);
                boolean valid;
                try {
                    valid = menu.stillValid(player);
                } catch (RuntimeException e) {
                    helper.fail("a far screen aboard a removed ship threw: " + e);
                    return;
                }
                helper.assertTrue(!valid, "a far screen stayed open aboard a removed ship");
                player.closeContainer();
                Component gone = FarMenus.open(player, place);
                helper.assertTrue("message.void_reclaimer.far_screen.not_loaded".equals(key(gone)), "a removed ship's launcher said " + key(gone));
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                space.setData(ModAttachments.RELAYS, Relays.of(space).without(SHIP_ROW));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    private static final String CHEST_BATCH = "far_screens_chests";
    private static final UUID CHEST_NEAR_ROW = new UUID(178_000L, 1L);
    private static final UUID CHEST_FAR_ROW = new UUID(178_000L, 2L);

    @AfterBatch(batch = CHEST_BATCH)
    public static void afterChests(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(CHEST_NEAR_ROW).without(CHEST_FAR_ROW));
        }
    }

    /**
     * The paged chests, the Station Core's and the Station Anchor's, open from afar as a view and its controls (far screens PR 2b): a page
     * of the chest and no body slots, the client's menu read from the same bytes, no click, key or shift-click moving an item, the page
     * buttons and the Anchor's hold switch working, and closed when the block goes. By hand they keep the body's slots.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = CHEST_BATCH)
    public static void thePagedChestsOpenFromAfarAsAViewAndTheirControls(GameTestHelper helper) {
        BlockPos core = new BlockPos(178_000, 80, 0);
        BlockPos anchor = core.east(3);
        TestAreas.inLoadedArea(helper, core, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            double r = Signal.relayRange(level.getServer());
            Vec3 body = Vec3.atCenterOf(core).add(0, 0, -1.5 * r);
            BlockPos unloaded = new BlockPos(178_000, 80, 900_000);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, body.x, body.y, body.z);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            Relays.note(level, new RelayList.Entry(CHEST_NEAR_ROW, unloaded, body.add(0, 0, 0.4 * r), true, Optional.empty()));
            Relays.note(level, new RelayList.Entry(CHEST_FAR_ROW, unloaded.east(), body.add(0, 0, 1.1 * r), true, Optional.empty()));
            try {
                for (BlockPos pos : List.of(core, anchor)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    level.setBlock(pos, (pos == core ? ModBlocks.STATION_CORE : ModBlocks.STATION_ANCHOR).get().defaultBlockState(), 3);
                    var host = (com.voidreclaimer.station.PagedChestMenu.Host) level.getBlockEntity(pos);
                    var provider = (net.minecraft.world.MenuProvider) host;
                    String what = pos == core ? "the Station Core" : "the Station Anchor";

                    player.openMenu(provider);
                    helper.assertTrue(player.containerMenu instanceof com.voidreclaimer.station.PagedChestMenu hand && hand.far() == null
                            && hand.slots.size() == com.voidreclaimer.station.PagedChestMenu.PAGE_SLOTS + 36, what + " by hand has " + player.containerMenu.slots.size() + " slots");
                    player.closeContainer();

                    GlobalPos place = GlobalPos.of(level.dimension(), pos);
                    FarScreenPlaces.note(player, place);
                    Component refusal = FarMenus.open(player, place);
                    helper.assertTrue(refusal == null && player.containerMenu instanceof com.voidreclaimer.station.PagedChestMenu, what + " did not open from afar: " + key(refusal));
                    var menu = (com.voidreclaimer.station.PagedChestMenu) player.containerMenu;
                    helper.assertTrue(menu.far() != null && menu.slots.size() == com.voidreclaimer.station.PagedChestMenu.PAGE_SLOTS,
                            what + " from afar has " + menu.slots.size() + " slots, the body's among them");
                    var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                    provider.writeClientSideData(menu, written);
                    net.minecraft.world.inventory.AbstractContainerMenu client = pos == core
                            ? new com.voidreclaimer.station.StationCoreMenu(menu.containerId, player.getInventory(), written)
                            : new com.voidreclaimer.station.StationAnchorMenu(menu.containerId, player.getInventory(), written);
                    helper.assertTrue(client.slots.size() == menu.slots.size() && written.readableBytes() == 0 && ((com.voidreclaimer.api.link.FarScreenMenu) client).far() != null,
                            what + "'s client menu has " + client.slots.size() + " slots, " + written.readableBytes() + " bytes unread");

                    host.chest().setStackInSlot(0, new ItemStack(Items.STONE, 5));
                    host.chest().setStackInSlot(40, new ItemStack(Items.STONE, 1));
                    player.getInventory().setItem(0, new ItemStack(Items.DIRT));
                    menu.clicked(0, 0, ClickType.PICKUP, player);
                    menu.clicked(0, 0, ClickType.SWAP, player);
                    ItemStack shifted = menu.quickMoveStack(player, 0);
                    helper.assertTrue(host.chest().getStackInSlot(0).getCount() == 5 && menu.getCarried().isEmpty() && shifted.isEmpty()
                            && player.getInventory().getItem(0).is(Items.DIRT) && player.getInventory().countItem(Items.STONE) == 0,
                            "an item moved from afar in " + what + ": chest " + host.chest().getStackInSlot(0) + ", carried " + menu.getCarried());
                    helper.assertTrue(menu.clickMenuButton(player, com.voidreclaimer.station.PagedChestMenu.NEXT) && menu.page() == 1,
                            what + "'s next page did nothing from afar: page " + menu.page() + " of " + menu.pages());
                    if (pos == anchor) {
                        var found = (com.voidreclaimer.station.StationAnchorBlockEntity) host;
                        boolean hold = found.holdSwitch();
                        helper.assertTrue(menu.clickMenuButton(player, com.voidreclaimer.station.StationAnchorMenu.HOLD) && found.holdSwitch() != hold,
                                "the Anchor's hold switch did nothing from afar");
                    }
                    helper.assertTrue(menu.stillValid(player), what + "'s far screen closed at once");
                    host.chest().setStackInSlot(0, ItemStack.EMPTY);
                    host.chest().setStackInSlot(40, ItemStack.EMPTY);
                    level.removeBlock(pos, false);
                    helper.assertTrue(!menu.stillValid(player), what + "'s far screen stayed open with it gone");
                    player.closeContainer();
                    player.getInventory().setItem(0, ItemStack.EMPTY);
                }
                helper.succeed();
            } finally {
                level.setData(ModAttachments.RELAYS, Relays.of(level).without(CHEST_NEAR_ROW).without(CHEST_FAR_ROW));
                level.removeBlock(core, false);
                level.removeBlock(anchor, false);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    private static void refused(GameTestHelper helper, ServerPlayer player, GlobalPos place, String why) {
        Component refusal = FarMenus.open(player, place);
        String want = "message.void_reclaimer.far_screen." + why;
        helper.assertTrue(want.equals(key(refusal)), "the far open said " + key(refusal) + ", want " + want);
        helper.assertTrue(!(player.containerMenu instanceof ProbeMenu), "a refused far open left a screen open");
    }

    private static String key(Component component) {
        return component == null ? "nothing (it opened)" : component.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : component.getString();
    }
}
