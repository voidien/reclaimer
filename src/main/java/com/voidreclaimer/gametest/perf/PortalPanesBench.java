package com.voidreclaimer.gametest.perf;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.HeavyShips;
import com.voidreclaimer.earth.PortalPanes;
import com.voidreclaimer.gametest.ships.JumpGoGameTests;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What a big lit portal costs while ships fly elsewhere (2026-12-01, {@code portal-travel-panes-x-ships}): every other tick the ships' look
 * at the portals ({@code earth/ShipPortalTravel}) tested each pane of the level against each ship. Here the level's list of panes holds
 * a portal of {@value #SIDE} x {@value #SIDE} panes {@value #AWAY} blocks from {@value #ROCKS} rough rocks, each a ship of its own, and
 * {@code debug tickcost} times the look over {@link TickCostBench}'s window. The panes are on the list only: no ship comes near them, so
 * the look never reads their blocks. Logged as {@code BENCH <case>:} lines in {@code build/gametest-main.log}. Runs only when named:
 * {@code tools/gametest.sh main aBigPortalAwayFromShipsBench}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortalPanesBench {
    /** Panes along each side of the portal: the largest a frame lights. */
    private static final int SIDE = 32;
    private static final int AWAY = 300;
    private static final int ROCKS = 32;

    private PortalPanesBench() {}

    @GameTest(template = "empty", timeoutTicks = 900, batch = "bench_11_portal_panes")
    public static void aBigPortalAwayFromShipsBench(GameTestHelper helper) {
        String name = "big portal away from ships";
        ServerLevel space = JumpGoGameTests.space(helper);
        BlockPos at = new BlockPos(642_000, 200, 31_000);
        List<ChunkPos> held = ShipCostBench.hold(space, at, 3);
        TickCostBench.untilTicking(helper, space, List.of(at), 0, () -> {
            HeavyShips.removeAll(space);
            ShipCostBench.clear(space, at, 30, 10, 30);
            HeavyShips.rocks(space, at, ROCKS);
            PortalPanes before = space.getData(ModAttachments.PORTAL_PANES);
            List<BlockPos> panes = new ArrayList<>(before.panes());
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    panes.add(at.offset(AWAY + x, y, 0));
                }
            }
            space.setData(ModAttachments.PORTAL_PANES, new PortalPanes(panes));
            Runnable tidy = () -> {
                space.setData(ModAttachments.PORTAL_PANES, before);
                HeavyShips.removeAll(space);
                held.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            };
            helper.runAfterDelay(20, () -> {
                long ships = SubLevelContainer.getContainer(space).getAllSubLevels().stream().filter(ship -> !ship.isRemoved()).count();
                TickCostBench.log(name, String.format(Locale.ROOT, "%d panes on the level's list, %d ships in the level", panes.size(), ships));
                TickCostBench.window(helper, space, name, () -> {
                    tidy.run();
                    helper.succeed();
                });
            });
        });
    }
}
