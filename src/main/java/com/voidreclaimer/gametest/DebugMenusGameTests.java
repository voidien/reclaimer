package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.DebugMenus;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.FabricatorMenu;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import com.voidreclaimer.station.StationCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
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
     * their fields never move whoever tests them. A taken place places nothing, and an unknown name says so.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "debug_screen")
    public static void debugScreenPlacesTheRealBlockAndOpensItsRealMenu(GameTestHelper helper) {
        NaniteGameTests.inEntityTickingArea(helper, SPOT, 12, () -> {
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
}
