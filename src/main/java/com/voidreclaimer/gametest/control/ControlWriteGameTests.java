package com.voidreclaimer.gametest.control;

import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.control.ControlReach;
import com.voidreclaimer.control.Grids;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.network.RenameBlockPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Aboard;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.StationAnchorBlockEntity;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A rename from afar (control-rename-payload, the Control Panel plan's PR 22): {@link RenameBlockPayload#rename}, every refusal and a rename that lands. */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class ControlWriteGameTests {
    private ControlWriteGameTests() {}

    private static final String BATCH = "control_write";
    private static final UUID RELAY = new UUID(793_000L, 1L);

    @AfterBatch(batch = BATCH)
    public static void afterControlWrite(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
        }
    }

    private static ResourceLocation id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block);
    }

    private static String key(Component refusal) {
        return refusal == null ? "nothing (renamed)"
                : refusal.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : refusal.getString();
    }

    /** The name {@code player}'s respawn list gives the core at {@code pos}, or "" when it lists none there. */
    private static String listedAs(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return BackupCores.list(player).cores().stream().filter(entry -> entry.pos().dimension().equals(level.dimension()) && entry.pos().pos().equals(pos))
                .map(BackupCoreList.Entry::name).findFirst().orElse("");
    }

    private static void renamed(GameTestHelper helper, ServerPlayer player, ServerLevel space, BlockPos pos, Block block, String name) {
        Component refusal = RenameBlockPayload.rename(player, new RenameBlockPayload(GlobalPos.of(space.dimension(), pos), id(block), name));
        helper.assertTrue(refusal == null, "the rename of the " + id(block) + " to " + name + " was refused: " + key(refusal));
        String want = name.strip();
        helper.assertTrue(want.equals(BlockNames.name(space.getBlockEntity(pos))), "the " + id(block) + " reads " + BlockNames.name(space.getBlockEntity(pos)) + ", not " + want);
    }

    /** The block's name, read only where its chunk is loaded already: reading it would load a chunk this test checks stays unloaded. */
    private static String nameIfLoaded(ServerLevel space, BlockPos pos) {
        return !space.isLoaded(pos) || space.getBlockEntity(pos) == null ? null : BlockNames.name(space.getBlockEntity(pos));
    }

    private static void refused(GameTestHelper helper, ServerPlayer player, ServerLevel space, BlockPos pos, Block block, String name, String want, String what) {
        String before = nameIfLoaded(space, pos);
        Component refusal = RenameBlockPayload.rename(player, new RenameBlockPayload(GlobalPos.of(space.dimension(), pos), id(block), name));
        helper.assertTrue(want.equals(key(refusal)), what + " said " + key(refusal) + ", want " + want);
        String after = nameIfLoaded(space, pos);
        helper.assertTrue(java.util.Objects.equals(before, after), what + " changed the name from " + before + " to " + after);
    }

    /**
     * Beside a Station Anchor standing in the world (its grid: a chest, a Create depot, a barrel and a Backup Core touching it), over a
     * relay: the chest and the depot rename from afar and read back; the Backup Core renames for its owner and its row on the owner's
     * respawn list follows, while a second player, also in reach, is refused it; a rename a {@code BlockRenameEvent} listener cancels
     * is refused and changes nothing; the barrel, which the GameTest pack puts in
     * {@code #void_reclaimer:control_panel_no_rename}, keeps its name; a name past the cap is refused with the cap. With the relay gone the
     * chest is still in reach, the station's grid being the one the body is in (the owner's answer to {@code n1212b-q-station-reach}), and
     * a place in a chunk no one loaded is refused and stays unloaded.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aListedBlockRenamesFromAfarAndEveryRefusalKeepsItsName(GameTestHelper helper) {
        BlockPos pos = new BlockPos(793_000, 230, 3_000);
        TestAreas.inLoadedArea(helper, pos, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos chest = pos.east();
            BlockPos depot = pos.east(2);
            BlockPos barrel = pos.east(3);
            BlockPos backup = pos.west();
            ServerPlayer owner = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY(), pos.getZ() + 6.5);
            ServerPlayer guest = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 1.5, pos.getY(), pos.getZ() + 6.5);
            Function<Player, SubLevel> sables = Aboard.trackedBy;
            try {
                space.setBlock(pos, ModBlocks.STATION_ANCHOR.get().defaultBlockState(), 3);
                ((StationAnchorBlockEntity) space.getBlockEntity(pos)).setStationName("Wharf");
                space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
                space.setBlock(depot, com.simibubi.create.AllBlocks.DEPOT.get().defaultBlockState(), 3);
                space.setBlock(barrel, Blocks.BARREL.defaultBlockState(), 3);
                BlockNameGameTests.place(owner, backup, new ItemStack(ModBlocks.BACKUP_CORE.get()));
            } catch (RuntimeException e) {
                TestPlayers.remove(owner);
                TestPlayers.remove(guest);
                throw e;
            }
            // The anchor joins the station hearts as the level next ticks its block entities.
            helper.runAfterDelay(2, () -> {
                try {
                    // Sable counts neither player on a ship: the world station is their grid.
                    Aboard.trackedBy = who -> who == owner || who == guest ? null : sables.apply(who);
                    helper.assertTrue(Grids.of(owner) != null && Grids.of(owner).heart() == space.getBlockEntity(pos), "the owner's grid is not the anchor's: " + Grids.of(owner));
                    Relays.note(space, new RelayList.Entry(RELAY, new BlockPos(pos.getX(), 80, 900_000), owner.position(), true, Optional.empty()));

                    renamed(helper, owner, space, chest, Blocks.CHEST, "Ore bin");
                    renamed(helper, owner, space, depot, com.simibubi.create.AllBlocks.DEPOT.get(), "Tray");
                    renamed(helper, owner, space, backup, ModBlocks.BACKUP_CORE.get(), "Lifeboat");
                    helper.assertTrue("Lifeboat".equals(listedAs(owner, space, backup)), "the owner's respawn list names the core " + listedAs(owner, space, backup));
                    refused(helper, guest, space, backup, ModBlocks.BACKUP_CORE.get(), "Pirate", RenameBlockPayload.NOT_OWNER, "the guest's rename of the owner's core");
                    refused(helper, owner, space, barrel, Blocks.BARREL, "Seed", BlockNames.NO_RENAME, "the tagged barrel's rename");
                    // A BlockRenameEvent listener that refuses this player's every rename, as an addon could.
                    owner.addTag(TestEventListeners.REFUSE_RENAME);
                    refused(helper, owner, space, chest, Blocks.CHEST, "Hoard", RenameBlockPayload.REFUSED, "a rename a listener cancels");
                    owner.removeTag(TestEventListeners.REFUSE_RENAME);
                    refused(helper, owner, space, chest, Blocks.CHEST, "x".repeat(BlockNames.MAX_LENGTH + 1), RenameBlockPayload.TOO_LONG, "a name past the cap");
                    Component tooLong = RenameBlockPayload.rename(owner, new RenameBlockPayload(GlobalPos.of(space.dimension(), chest), id(Blocks.CHEST), "x".repeat(BlockNames.MAX_LENGTH + 1)));
                    helper.assertTrue(tooLong.getContents() instanceof TranslatableContents words && words.getArgs().length == 1
                            && Integer.valueOf(BlockNames.MAX_LENGTH).equals(words.getArgs()[0]), "the cap's refusal does not name the cap: " + tooLong);
                    renamed(helper, owner, space, chest, Blocks.CHEST, " " + "y".repeat(BlockNames.MAX_LENGTH) + " ");

                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
                    // In the station's grid, its blocks are in reach with no relay and no Range Module (station-reach).
                    helper.assertTrue(ControlReach.aboard(owner, GlobalPos.of(space.dimension(), chest), id(Blocks.CHEST)::equals),
                            "the station's chest is not counted in the grid the body is in");
                    renamed(helper, owner, space, chest, Blocks.CHEST, "Still here");
                    com.voidreclaimer.network.ControlRowsPayload.Row chestRow = com.voidreclaimer.control.ControlRows.of(owner).sections().get(0).rows().stream()
                            .filter(row -> row.place().equals(GlobalPos.of(space.dimension(), chest))).findFirst().orElse(null);
                    helper.assertTrue(chestRow != null && com.voidreclaimer.link.FarScreenRow.READY.equals(chestRow.status()) && chestRow.strength() == 1f,
                            "the station's chest row, with no relay, is not in reach at full signal: " + chestRow);
                    BlockPos far = pos.offset(640, 0, 640);
                    ChunkPos farChunk = new ChunkPos(far);
                    helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the far chunk was loaded before the rename");
                    refused(helper, owner, space, far, Blocks.CHEST, "Lost", "message.void_reclaimer.control.not_loaded", "a chest in a chunk no one loaded");
                    helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the refused rename loaded the far chunk");
                    helper.succeed();
                } finally {
                    Aboard.trackedBy = sables;
                    space.setData(ModAttachments.RELAYS, Relays.of(space).without(RELAY));
                    TestPlayers.remove(owner);
                    TestPlayers.remove(guest);
                    for (BlockPos at : List.of(backup, pos, chest, depot, barrel)) {
                        space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            });
        });
    }
}
