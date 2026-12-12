package com.voidreclaimer.gametest.control;

import com.voidreclaimer.api.control.GridRow;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestGrids;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A far screen opens from a grid row (far-open-grid): the far open's listed gate also takes a block row of the player's own grid. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class FarOpenGridGameTests {
    private FarOpenGridGameTests() {}

    private static final String BATCH = "far_open_grid";
    private static final UUID RELAY = new UUID(791_000L, 1L);

    @AfterBatch(batch = BATCH)
    public static void afterFarOpenGrid(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
        }
    }

    private static String key(Component refusal) {
        return refusal == null ? "nothing (opened)"
                : refusal.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : refusal.getString();
    }

    /** That a far open of {@code place} stopped at {@code gate}, saying {@code why} (under {@code message.void_reclaimer.far_screen.}). */
    private static void refused(GameTestHelper helper, ServerPlayer player, GlobalPos place, int gate, String why, String what) {
        FarMenus.Opened opened = FarMenus.attempt(player, place);
        helper.assertTrue(opened.stoppedAt() == gate, what + " stopped at gate " + opened.stoppedAt() + ", not " + gate + " (\"" + FarMenus.GATES.get(gate) + "\")");
        String want = "message.void_reclaimer.far_screen." + why;
        helper.assertTrue(want.equals(key(opened.refusal())), what + " said " + key(opened.refusal()) + ", want " + want);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, what + " was refused but left a menu open");
    }

    /**
     * Held on a {@link TestGrids} deck, with an empty far screens list: the deck's Gravity Generator (in {@code far_screens}) opens with
     * no relay, the ship being the one the body is aboard (n1211w-idea-cp-reach-aboard), and from afar over one, as controls only, without joining the list; the deck's chest, also a
     * grid row but outside the tag, is not listed, so it loads nothing. A Gravity Generator in the world beside the deck, on no grid and no
     * list, is not listed; once a {@code GridGatherEvent} listener adds a block row for it, it opens through that row when the row names it,
     * and not when the row names another far-screens block or one outside the tag.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aGridsFarScreensMachineOpensFromAfarOffTheListAndNothingElseDoes(GameTestHelper helper) {
        BlockPos pos = new BlockPos(791_000, 230, 33_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            TestGrids.Grid grid = TestGrids.build(space, pos);
            helper.runAfterDelay(5, () -> {
                Vec3 at = grid.deck().world(grid.deck().local(1.0, 0.0, 1.0));
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.x, at.y, at.z);
                Function<Player, SubLevel> sables = Aboard.trackedBy;
                BlockPos loose = pos.offset(0, 6, 0);
                BlockState wasLoose = space.getBlockState(loose);
                try {
                    player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                    Holds.hold(player, grid.deck().ship(), Direction.UP, HeldDecks.PULL);
                    // Sable counts the player on no ship: the hold is the only way onto the grid.
                    Aboard.trackedBy = who -> who == player ? null : sables.apply(who);
                    helper.assertTrue(Grids.of(player) != null && Grids.of(player).ship() == grid.deck().ship(), "the held player has no grid");
                    BlockPos generator = null;
                    BlockPos chest = null;
                    for (BlockEntity entity : Ships.entitiesOf(space, grid.deck().ship())) {
                        if (entity.getBlockState().is(ModBlocks.GRAVITY_GENERATOR.get())) {
                            generator = entity.getBlockPos();
                        } else if (entity.getBlockState().is(Blocks.CHEST)) {
                            chest = entity.getBlockPos();
                        }
                    }
                    helper.assertTrue(generator != null && chest != null, "the deck has no generator or no chest: " + generator + ", " + chest);
                    GlobalPos generatorAt = GlobalPos.of(space.dimension(), generator);
                    // The ship the body is aboard is in reach with no relay (n1211w-idea-cp-reach-aboard).
                    FarMenus.Opened aboard = FarMenus.attempt(player, generatorAt);
                    helper.assertTrue(aboard.refusal() == null && aboard.stoppedAt() == FarMenus.GATES.size(),
                            "the generator of the ship the body is aboard, with no relay, was refused at gate " + aboard.stoppedAt() + ": " + key(aboard.refusal()));
                    player.closeContainer();

                    Relays.note(space, new RelayList.Entry(RELAY, new BlockPos((int) at.x, 80, 900_000), player.position(), true, Optional.empty()));
                    refused(helper, player, GlobalPos.of(space.dimension(), chest), 1, "not_listed", "the grid's chest, outside the tag");
                    FarMenus.Opened opened = FarMenus.attempt(player, generatorAt);
                    helper.assertTrue(opened.refusal() == null && opened.stoppedAt() == FarMenus.GATES.size(),
                            "the grid's generator in reach was refused at gate " + opened.stoppedAt() + ": " + key(opened.refusal()));
                    helper.assertTrue(FarMenus.far(player.containerMenu), "the generator's screen did not open from afar: " + player.containerMenu);
                    player.closeContainer();
                    helper.assertTrue(FarScreenPlaces.checked(player).rows().isEmpty(),
                            "opening a grid row put it on the far list: " + FarScreenPlaces.checked(player).rows());

                    space.setBlock(loose, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
                    GlobalPos looseAt = GlobalPos.of(space.dimension(), loose);
                    refused(helper, player, looseAt, 1, "not_listed", "a generator in the world on no grid and no list");

                    // A listener's block row: naming another far-screens block, or a block outside the tag, opens nothing; naming the
                    // generator that stands there opens it.
                    player.addTag(TestEventListeners.GRID_FAR);
                    TestEventListeners.gridFarRow = new GridRow(looseAt, BuiltInRegistries.BLOCK.getKey(ModBlocks.ARTIFICIAL_MASS.get()), GridRow.BLOCK);
                    refused(helper, player, looseAt, 4, "cannot_open", "a listener's row naming the Artificial Mass where a generator stands");
                    TestEventListeners.gridFarRow = new GridRow(looseAt, BuiltInRegistries.BLOCK.getKey(Blocks.BELL), GridRow.BLOCK);
                    refused(helper, player, looseAt, 1, "not_listed", "a listener's row naming a bell where a generator stands");
                    TestEventListeners.gridFarRow = new GridRow(looseAt, BuiltInRegistries.BLOCK.getKey(ModBlocks.GRAVITY_GENERATOR.get()), GridRow.BLOCK);
                    FarMenus.Opened added = FarMenus.attempt(player, looseAt);
                    helper.assertTrue(added.refusal() == null && FarMenus.far(player.containerMenu),
                            "a listener's row naming the generator there was refused at gate " + added.stoppedAt() + ": " + key(added.refusal()));
                    player.closeContainer();
                    helper.succeed();
                } finally {
                    TestEventListeners.gridFarRow = null;
                    player.removeTag(TestEventListeners.GRID_FAR);
                    space.setBlock(loose, wasLoose, 3);
                    Aboard.trackedBy = sables;
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
                    if (player.containerMenu != player.inventoryMenu) {
                        player.closeContainer();
                    }
                    Holds.release(player);
                    TestPlayers.remove(player);
                    grid.remove(space);
                }
            });
        });
    }
}
