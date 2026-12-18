package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.debug.WallPinsReadout;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.shipcam.WallPinning;
import com.voidreclaimer.shipcam.WallPins;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A Feed Card's wall panel pinned aboard a vessel ({@code cam-card-wall}, ship cameras PR 10): it keeps the vessel's id and its plot's
 * place, stays while the vessel only unloads, and is dropped at the next look once the vessel is removed; a panel in the world beside it
 * stays. Part of the Aeronautics suite, as every test that makes a ship.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class WallPinShipGameTests {
    private WallPinShipGameTests() {}

    /** A pin aboard a deck names the deck; the deck removed, the next look drops it and keeps the world's. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPanelPinnedAboardARemovedVesselIsDropped(GameTestHelper helper) {
        BlockPos pos = new BlockPos(948_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            boolean removed = false;
            ServerPlayer player = WallPinGameTests.withMk2(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            BlockPos world = pos.offset(0, 0, 12);
            space.setBlock(world, Blocks.STONE.defaultBlockState(), 3);
            try {
                // The chest is the one block aboard with a block entity, which is what Ships.blocksOf lists.
                BlockPos plot = Ships.blocksOf(space, deck.ship()).iterator().next().immutable();
                WallPinning.pin(player, 7, space, plot, Direction.UP);
                WallPinning.pin(player, 8, space, world, Direction.NORTH);
                WallPins.Pin aboard = pins(player).at(GlobalPos.of(space.dimension(), plot), Direction.UP);
                helper.assertTrue(aboard != null && aboard.vessel().equals(Optional.of(deck.ship().getUniqueId())),
                        "the pin aboard names " + (aboard == null ? "nothing" : aboard.vessel()) + ", not the deck " + deck.ship().getUniqueId());
                WallPinning.dropGone(player);
                helper.assertTrue(pins(player).pins().size() == 2, "with the deck here a pin was dropped: " + pins(player).pins());
                helper.assertTrue(WallPinsReadout.lines(player).get(1).endsWith("its vessel is here: stays"), "debug wallpins says " + WallPinsReadout.lines(player));
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(WallPinsReadout.lines(player).get(1).endsWith("its vessel was removed: would drop"),
                        "debug wallpins says " + WallPinsReadout.lines(player));
                WallPinning.dropGone(player);
                List<WallPins.Pin> left = pins(player).pins();
                helper.assertTrue(left.size() == 1 && left.get(0).camera() == 8 && left.get(0).vessel().isEmpty(),
                        "after the deck was removed the pins are " + left);
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                space.setBlock(world, Blocks.AIR.defaultBlockState(), 3);
                TestPlayers.remove(player);
            }
        });
    }

    /** A pin aboard a deck that only unloads (Sable empties its plot slot as for a removed one) is kept as it was. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPanelPinnedAboardAnUnloadedVesselStays(GameTestHelper helper) {
        BlockPos pos = new BlockPos(949_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            boolean unloaded = false;
            ServerPlayer player = WallPinGameTests.withMk2(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            try {
                // The chest is the one block aboard with a block entity, which is what Ships.blocksOf lists.
                BlockPos plot = Ships.blocksOf(space, deck.ship()).iterator().next().immutable();
                WallPinning.pin(player, 7, space, plot, Direction.EAST);
                WallPins before = pins(player);
                helper.assertTrue(before.pins().size() == 1 && before.pins().get(0).vessel().isPresent(), "the pin aboard: " + before.pins());
                dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(space).removeSubLevel(deck.ship(),
                        dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.UNLOADED);
                unloaded = true;
                helper.assertTrue(Ships.lingering(space, plot) && !Ships.removedPlot(space, plot),
                        "the unloaded deck's plot reads lingering " + Ships.lingering(space, plot) + ", removed " + Ships.removedPlot(space, plot));
                WallPinning.dropGone(player);
                helper.assertTrue(pins(player).equals(before), "a pin aboard an unloaded deck changed: " + pins(player).pins());
                helper.succeed();
            } finally {
                if (!unloaded) {
                    deck.remove(space);
                }
                TestPlayers.remove(player);
            }
        });
    }

    private static WallPins pins(ServerPlayer player) {
        return player.getData(ModAttachments.WALL_PINS);
    }
}
