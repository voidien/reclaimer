package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.link.FarMenus;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Far list rows follow their machine (far-rows-follow, the owner's answer {@code cp-pin-identity}): a listed Fabricator a ship is
 * assembled round stays on the list at its place in the ship's plot, and opens from afar there; set down, its row follows it back to the
 * world. A row whose machine is gone still drops, and a row whose chunk is not loaded loads nothing and keeps its name. Part of the
 * Aeronautics suite (station assembly).
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class FarRowsFollowGameTests {
    private FarRowsFollowGameTests() {}

    /** The relay row {@link #aListedFabricatorFollowsItsShipAndBack} lights round its body, taken off as it ends. */
    private static final UUID RELAY_ROW = new UUID(880_000L, 1L);

    /**
     * A renamed Fabricator on a station's deck joins the list with its id and name; assembled, its row is at its place in the plot, aboard
     * the ship, with the same id and name, and it opens from afar there; set down, the row is back in the world, with no ship.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aListedFabricatorFollowsItsShipAndBack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(880_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            BlockPos fabricator = pos.offset(0, 1, 2);
            space.setBlock(fabricator, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 3.5, y + 1, z + 2.5);
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            // A lit relay round the body and the deck, its block in a chunk never loaded (a loaded one's row is swept when its block is gone).
            Relays.note(space, new RelayList.Entry(RELAY_ROW, new BlockPos(x, y, 900_000), player.position(), true, Optional.empty()));
            BlockNames.rename(space.getBlockEntity(fabricator), "Ore line", player);
            GlobalPos place = GlobalPos.of(space.dimension(), fabricator);
            FarScreenPlaces.note(player, place);
            Optional<FarScreens.Row> joined = player.getData(ModAttachments.FAR_SCREENS).row(place);
            Optional<UUID> id = BlockIdentity.existing(space.getBlockEntity(fabricator));
            List<String> problems = new ArrayList<>();
            if (joined.isEmpty() || id.isEmpty() || !joined.get().id().equals(id) || !joined.get().name().equals(Optional.of("Ore line"))) {
                problems.add("the Fabricator joined as " + joined + " holding " + id);
            }
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Far Rows Hull");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            helper.runAfterDelay(10, () -> {
                StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Far Rows Hull");
                if (moved == null || moved.ship() == null) {
                    AeronauticsGameTests.clearArea(server, space, pos);
                    end(player);
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY_ROW));
                    helper.fail("no assembled core named Far Rows Hull");
                    return;
                }
                FarScreens aboard = FarScreenPlaces.checked(player);
                FarScreens.Row row = aboard.rows().size() == 1 ? aboard.rows().getFirst() : null;
                if (row == null || !Ships.sameShipAt(space, row.place().pos(), moved.ship().getUniqueId()) || !row.ship().equals(Optional.of(moved.ship().getUniqueId()))
                        || !row.id().equals(id) || !row.name().equals(Optional.of("Ore line")) || row.lastWorld().isEmpty()
                        || row.lastWorld().get().distanceTo(Vec3.atCenterOf(fabricator)) > 1.0) {
                    problems.add("assembled, the list was " + aboard.rows());
                } else {
                    Component refusal = FarMenus.open(player, row.place());
                    if (refusal != null) {
                        problems.add("aboard, it did not open from afar: " + refusal.getString());
                    }
                    player.closeContainer();
                }
                StationAssembly.Result result = StationAssembly.disassemble(moved);
                helper.runAfterDelay(10, () -> {
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        StationGameTests.remove(server, space, pos, "\"Far Rows Hull\"");
                        problems.add("setting down: " + result);
                    } else {
                        FarScreens down = FarScreenPlaces.checked(player);
                        FarScreens.Row back = down.rows().size() == 1 ? down.rows().getFirst() : null;
                        BlockEntity there = back == null ? null : space.getBlockEntity(back.place().pos());
                        if (back == null || Ships.inPlots(space, back.place().pos()) || back.ship().isPresent() || back.lastWorld().isPresent()
                                || !back.id().equals(id) || there == null || !BlockIdentity.existing(there).equals(id)) {
                            problems.add("set down, the list was " + down.rows());
                        }
                    }
                    AeronauticsGameTests.clearArea(server, space, pos);
                    end(player);
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY_ROW));
                    helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                    helper.succeed();
                });
            });
        });
    }

    /** A row with an id whose Fabricator is broken drops once a loaded chunk shows it gone: no id is found anywhere for it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRowWhoseFabricatorIsGoneStillDrops(GameTestHelper helper) {
        BlockPos pos = new BlockPos(881_000, 80, 0);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 3.5, pos.getY(), pos.getZ() + 0.5);
            try {
                GlobalPos place = GlobalPos.of(space.dimension(), pos);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, place);
                helper.assertTrue(player.getData(ModAttachments.FAR_SCREENS).row(place).flatMap(FarScreens.Row::id).isPresent(), "the row took no id");
                helper.assertTrue(FarScreenPlaces.checked(player).has(place), "a standing Fabricator's row dropped");
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(!FarScreenPlaces.checked(player).has(place), "a gone Fabricator's row stayed");
                helper.succeed();
            } finally {
                end(player);
            }
        });
    }

    /**
     * A row with an id, a name and a last world point, whose chunk is not loaded: checking the list keeps it as it is, its name with it,
     * and loads no chunk at its place or round its last world point.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUnloadedRowLoadsNothingAndKeepsItsName(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos far = new BlockPos(882_000, 80, 640_000);
        Vec3 lastWorld = new Vec3(882_040.5, 80.5, 640_200.5);
        BlockPos near = new BlockPos(882_000, 80, 0);
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
        try {
            helper.assertTrue(!LoadedNow.loaded(space, far) && !LoadedNow.loaded(space, BlockPos.containing(lastWorld)), "the far chunks were loaded already");
            GlobalPos place = GlobalPos.of(space.dimension(), far);
            FarScreens.Row row = new FarScreens.Row(place, Optional.of(ModBlocks.FABRICATOR.getId()), Optional.empty(),
                    Optional.of(new UUID(882L, 1L)), Optional.of("Far smelter"), Optional.of(lastWorld));
            FarScreens list = FarScreens.NONE.seen(place, row);
            player.setData(ModAttachments.FAR_SCREENS, list);
            FarScreens checked = FarScreenPlaces.checked(player);
            helper.assertTrue(checked.rows().equals(List.of(row)), "an unloaded row changed: " + checked.rows());
            helper.assertTrue(!LoadedNow.loaded(space, far) && !LoadedNow.loaded(space, BlockPos.containing(lastWorld)), "checking the list loaded a chunk");
            helper.succeed();
        } finally {
            end(player);
        }
    }

    private static void end(ServerPlayer player) {
        player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
        TestPlayers.remove(player);
    }
}
