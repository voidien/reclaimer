package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockIdentity;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.control.SetDowns;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.marks.HudPins;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * HUD pins and far-list rows of a player who was away (nothing resolves them) while their ship flew far off and was set down
 * ({@link SetDowns}, pin-set-down). Part of the Aeronautics suite.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class PinSetDownGameTests {
    /** How far the station goes, in blocks: the reported case. */
    private static final int FAR = 200;

    private PinSetDownGameTests() {}

    private static HudMarks.Pin pin(ServerLevel level, BlockPos pos, UUID id, Vec3 world) {
        return new HudMarks.Pin(GlobalPos.of(level.dimension(), pos), Optional.of(id), Optional.of(world), Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.CHEST)));
    }

    private static void setPins(ServerPlayer player, HudMarks.Pin... pins) {
        player.setData(ModAttachments.HUD_MARKS, new HudMarks(List.of(pins), List.of(), com.voidreclaimer.marks.Waypoints.NONE));
    }

    /**
     * A chest pinned and a Fabricator listed aboard a station, which goes 200 blocks off and is set down there with neither read again.
     * By the old spot stands a copy of the chest that holds the same id. The next read finds the pinned chest and the Fabricator where the
     * station was set down, not the copy.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aPinNotReadWhileItsStationFlewOffAndWasSetDownFindsItsChest(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_809_000, 200, 3_000);
        BlockPos far = pos.offset(FAR, 0, 0);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        for (BlockPos end : List.of(pos, far)) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    space.setChunkForced((end.getX() >> 4) + dx, (end.getZ() >> 4) + dz, true);
                }
            }
        }
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            AeronauticsGameTests.clearArea(server, space, far);
            space.setBlock(pos, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            for (int dz = 1; dz <= 3; dz++) {
                space.setBlock(pos.offset(0, 0, dz), Blocks.STONE.defaultBlockState(), 3);
            }
            BlockPos chest = pos.offset(0, 1, 2);
            BlockPos fabricator = pos.offset(0, 1, 3);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            space.setBlock(fabricator, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            UUID id = BlockIdentity.idOf(space.getBlockEntity(chest)).orElseThrow();
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            setPins(player, pin(space, chest, id, Vec3.atCenterOf(chest)));
            player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
            FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), fabricator));
            UUID machine = BlockIdentity.existing(space.getBlockEntity(fabricator)).orElseThrow();
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Pin Away");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            List<String> problems = new ArrayList<>();
            Runnable end = () -> {
                StationGameTests.remove(server, space, pos, "\"Pin Away\"");
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
                AeronauticsGameTests.clearArea(server, space, pos);
                AeronauticsGameTests.clearArea(server, space, far);
                helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                helper.succeed();
            };
            helper.runAfterDelay(10, () -> {
                StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Pin Away");
                if (moved == null || moved.ship() == null) {
                    problems.add("no assembled core named Pin Away");
                    end.run();
                    return;
                }
                // The last read before the player goes: both aboard, at the old spot.
                HudPins.resolve(player);
                FarScreenPlaces.checked(player);
                BlockPos plot = player.getData(ModAttachments.HUD_MARKS).pins().getFirst().place().pos();
                if (Ships.shipAt(space, plot) != moved.ship()) {
                    problems.add("assembled, the pin is at " + plot);
                }
                space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
                space.getBlockEntity(chest).setData(ModAttachments.BLOCK_ID.get(), id);
                var pose = moved.ship().logicalPose();
                RigidBodyHandle.of(moved.ship()).teleport(new Vector3d(pose.position()).add(FAR, 0, 0), new Quaterniond(pose.orientation()));
                helper.runAfterDelay(5, () -> {
                    StationAssembly.Result result = StationAssembly.disassemble(moved);
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        problems.add("setting down: " + result);
                    }
                    helper.runAfterDelay(10, () -> {
                        HudPins.resolve(player);
                        List<HudMarks.Pin> pins = player.getData(ModAttachments.HUD_MARKS).pins();
                        BlockPos now = pins.size() == 1 ? pins.getFirst().place().pos() : null;
                        if (now == null || now.distManhattan(chest.offset(FAR, 0, 0)) > 3 || !(space.getBlockEntity(now) instanceof ChestBlockEntity)
                                || !pins.getFirst().lastWorld().equals(Optional.of(Vec3.atCenterOf(now)))) {
                            problems.add("set down " + FAR + " blocks off, the pin reads " + pins);
                        }
                        List<FarScreens.Row> rows = FarScreenPlaces.checked(player).rows();
                        BlockPos listed = rows.size() == 1 ? rows.getFirst().place().pos() : null;
                        if (listed == null || listed.distManhattan(fabricator.offset(FAR, 0, 0)) > 3 || rows.getFirst().ship().isPresent()
                                || !(space.getBlockEntity(listed) instanceof BlockEntity there && BlockIdentity.holds(there, machine))) {
                            problems.add("set down " + FAR + " blocks off, the far list reads " + rows);
                        }
                        end.run();
                    });
                });
            });
        });
    }

    /**
     * A move noted for a pinned chest aboard a deck, to a place whose chunk is not loaded. While the chest stands aboard, and while its ship
     * is only unloaded, the pin stays as it is. A pin whose ship was removed goes to that place and is kept there, no chunk loaded for it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPinGoesToAnUnloadedLandingOnlyOnceItsShipIsGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_809_000, 80, 23_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos landing = new BlockPos(1_809_000, 80, 640_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            WaitSpots.waitsOn(helper, space, landing, "a landing not loaded");
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 20.5);
            HeldDecks.Deck first = HeldDecks.build(space, pos, 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
            HeldDecks.Deck second = null;
            boolean unloaded = false;
            boolean removed = false;
            try {
                HudMarks.Pin aboard = pinAboard(space, first);
                SetDowns.note(space, aboard.id().orElseThrow(), aboard.place().pos(), landing);
                setPins(player, aboard);
                HudPins.resolve(player);
                helper.assertTrue(player.getData(ModAttachments.HUD_MARKS).pins().equals(List.of(aboard)),
                        "a chest that stands aboard lost its pin to an old move: " + player.getData(ModAttachments.HUD_MARKS).pins());
                SubLevelContainer.getContainer(space).removeSubLevel(first.ship(), SubLevelRemovalReason.UNLOADED);
                unloaded = true;
                HudPins.resolve(player);
                helper.assertTrue(player.getData(ModAttachments.HUD_MARKS).pins().equals(List.of(aboard)),
                        "a pin aboard an unloaded ship went to an old move: " + player.getData(ModAttachments.HUD_MARKS).pins());

                second = HeldDecks.build(space, pos.above(20), 1, new Quaterniond(), (level, top) -> level.setBlock(top, Blocks.CHEST.defaultBlockState(), 3));
                HudMarks.Pin other = pinAboard(space, second);
                SetDowns.note(space, other.id().orElseThrow(), other.place().pos(), landing);
                setPins(player, other);
                second.remove(space);
                removed = true;
                for (int time = 0; time < 2; time++) {
                    HudPins.resolve(player);
                    helper.assertTrue(player.getData(ModAttachments.HUD_MARKS).pins().equals(List.of(pin(space, landing, other.id().get(), Vec3.atCenterOf(landing)))),
                            "a pin whose ship was set down where nothing is loaded: " + player.getData(ModAttachments.HUD_MARKS).pins());
                }
                helper.assertTrue(!LoadedNow.loaded(space, landing), "reading the pin loaded the landing's chunk");
                helper.succeed();
            } finally {
                if (!unloaded) {
                    first.remove(space);
                }
                if (second != null && !removed) {
                    second.remove(space);
                }
                TestPlayers.remove(player);
            }
        });
    }

    /** A pin of the chest aboard {@code deck}, as a read of it now leaves it. */
    private static HudMarks.Pin pinAboard(ServerLevel space, HeldDecks.Deck deck) {
        BlockEntity chest = Ships.entitiesOf(space, deck.ship()).stream().filter(ChestBlockEntity.class::isInstance).findFirst().orElseThrow();
        return pin(space, chest.getBlockPos(), BlockIdentity.idOf(chest).orElseThrow(), Ships.worldCentre(space, chest.getBlockPos()));
    }
}
