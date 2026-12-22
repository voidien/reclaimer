package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.SavedPattern;
import com.voidreclaimer.fabricator.StockOrder;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.api.KeptItemsGameTests;
import com.voidreclaimer.gametest.RestartTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.blackholes.BlackHoleAwayGameTests;
import com.voidreclaimer.gametest.blackholes.BlackHoleKnownGameTests;
import com.voidreclaimer.gametest.cc.CCPeripheralGameTests;
import com.voidreclaimer.gametest.held.AnchorHoldGameTests;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.BodySnapshot;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.ShellReach;
import com.voidreclaimer.link.ShellRecovery;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Keeps {@link RestartTests#crash} honest: a crash has to cost what was not saved, or a crash test proves nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RestartGameTests {
    private static final BlockPos PROBE_TARGET = new BlockPos(211_000, 300, 8);
    private static final java.util.UUID PROBE_OWNER = new java.util.UUID(70L, 71L);
    private static final int PROBE_TICKS = 100_000;
    private static final BlockPos CATCH_SPOT = new BlockPos(213_000, 300, 8);
    private static final BlockPos ONCE_SPOT = new BlockPos(213_400, 300, 8);
    private static final BlockPos SPILL_SPOT = new BlockPos(213_800, 300, 8);
    private static final BlockPos DOWN_SPOT = new BlockPos(213_600, 300, 8);
    private static final BlockPos BESIDE_SPOT = new BlockPos(213_300, 300, 8);
    private static final BlockPos FULL_SPOT = new BlockPos(213_900, 300, 8);
    private static final BlockPos RAILGUN_SPOT = new BlockPos(212_600, 300, 8);
    private static final BlockPos RAILGUN_TARGET = RAILGUN_SPOT.south(100);
    private static final BlockPos RELAYED_GUN_SPOT = new BlockPos(226_800, 300, 8);
    private static final BlockPos RELAYED_CATCHER_SPOT = new BlockPos(226_800, 120, 8);
    private static final BlockPos LOST_GUN_SPOT = new BlockPos(227_600, 300, 8);
    private static final BlockPos LOST_CATCHER_SPOT = new BlockPos(227_600, 120, 8);
    private static final BlockPos SHOT_SPOT = new BlockPos(211_400, 300, 8);
    private static final BlockPos SHOT_TARGET = SHOT_SPOT.south(100);
    private static final BlockPos DOUBLED_TARGET = new BlockPos(211_800, 300, 8);
    private static final BlockPos LOST_TARGET = new BlockPos(212_200, 300, 8);
    private static final java.util.UUID LANDED_OWNER = new java.util.UUID(72L, 73L);
    /** Long enough for an outbox's look at the place. */
    private static final int LOOK_TICKS = 60;

    private static final BlockPos SPOT = new BlockPos(75_000, 80, 0);

    private RestartGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrashKeepsOnlyWhatWasSavedBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, SPOT, 1, () -> {
            space.setBlock(SPOT, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            space.getChunkSource().save(true);
            space.setBlock(SPOT, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrashKeepsOnlyWhatWasSavedAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var found = space.getChunk(SPOT).getBlockState(SPOT);
        helper.assertTrue(found.is(Blocks.DIAMOND_BLOCK), "the crash should have cost the gold and kept the diamond: " + found);
        helper.succeed();
    }

    private static final BlockPos UNLOAD_SPOT = new BlockPos(75_000, 80, 4_000);
    private static final UUID UNLOAD_STAND = new UUID(75_000L, 4_000L);
    private static final String UNLOAD_MARK = "void_reclaimer_test_unload_mark";

    /** A level's saved data that says only that it was written, for {@code anUnloadWritesItsChunkAndNotTheLevelData}. */
    private static final class UnloadMark extends net.minecraft.world.level.saveddata.SavedData {
        static final Factory<UnloadMark> FACTORY = new Factory<>(UnloadMark::new, (tag, registries) -> new UnloadMark(), null);

        @Override
        public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
            tag.putBoolean("written", true);
            return tag;
        }
    }

    /**
     * Keeps {@link RestartTests#unloadOnly} honest: a block and an entity in the chunk come back, and the level's saved data, changed in the
     * same tick, does not, as after a real unload and a crash before the next save.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void anUnloadWritesItsChunkAndNotTheLevelDataBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, UNLOAD_SPOT, 3, () -> {
            space.setBlock(UNLOAD_SPOT, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
            var stand = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(space);
            stand.setUUID(UNLOAD_STAND);
            stand.setNoGravity(true);
            stand.moveTo(Vec3.atBottomCenterOf(UNLOAD_SPOT.above(2)));
            helper.assertTrue(space.addFreshEntity(stand), "the armor stand wasn't added");
            space.getDataStorage().computeIfAbsent(UnloadMark.FACTORY, UNLOAD_MARK).setDirty();
            RestartTests.unloadOnly(helper, helper.startSequence(), space, new ChunkPos(UNLOAD_SPOT)).thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUnloadWritesItsChunkAndNotTheLevelDataAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        helper.assertTrue(space.getDataStorage().get(UnloadMark.FACTORY, UNLOAD_MARK) == null, "the unload wrote the level's saved data too");
        var found = space.getChunk(UNLOAD_SPOT).getBlockState(UNLOAD_SPOT);
        helper.assertTrue(found.is(Blocks.DIAMOND_BLOCK), "the unload didn't write the chunk: " + found);
        ChunkPos chunk = new ChunkPos(UNLOAD_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(UNLOAD_STAND) != null, "the unload didn't write the chunk's entities"))
                .thenExecute(() -> {
                    space.getEntity(UNLOAD_STAND).discard();
                    space.setBlock(UNLOAD_SPOT, Blocks.AIR.defaultBlockState(), 3);
                    space.setChunkForced(chunk.x, chunk.z, false);
                })
                .thenSucceed();
    }

    private static final BlockPos RELAY_SPOT = new BlockPos(75_200, 80, 0);
    private static final UUID FAR_RELAY = new UUID(75_200L, 1L);
    private static final BlockPos FAR_RELAY_SPOT = new BlockPos(75_200, 80, 900_000);
    private static final int RELAY_CHARGE = 1500;
    private static final BlockPos SHIP_RELAY_SPOT = new BlockPos(75_204, 90, 4);

    /** The list is on the level and the relay's id and energy are in its chunk: all of it has to come back, and agree. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayListOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RELAY_SPOT, 1, () -> {
            space.setBlock(RELAY_SPOT, com.voidreclaimer.registry.ModBlocks.RELAY.get().defaultBlockState(), 3);
            var relay = (com.voidreclaimer.link.RelayBlockEntity) space.getBlockEntity(RELAY_SPOT);
            com.voidreclaimer.link.Relays.note(space, new com.voidreclaimer.link.RelayList.Entry(FAR_RELAY, FAR_RELAY_SPOT, Vec3.atCenterOf(FAR_RELAY_SPOT), true, java.util.Optional.empty()));
            var server = space.getServer();
            AeronauticsGameTests.command(server, space, SHIP_RELAY_SPOT, "setblock " + SHIP_RELAY_SPOT.getX() + " " + (SHIP_RELAY_SPOT.getY() - 1) + " " + SHIP_RELAY_SPOT.getZ() + " minecraft:iron_block");
            space.setBlock(SHIP_RELAY_SPOT, com.voidreclaimer.registry.ModBlocks.RELAY.get().defaultBlockState(), 3);
            var aboard = (com.voidreclaimer.link.RelayBlockEntity) space.getBlockEntity(SHIP_RELAY_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.link.Relays.of(space).find(aboard.id()).isPresent(), "the relay meant for the ship never reached the list"))
                    .thenExecute(() -> AeronauticsGameTests.command(server, space, SHIP_RELAY_SPOT, "sable assemble connected " + SHIP_RELAY_SPOT.getX() + " " + (SHIP_RELAY_SPOT.getY() - 1) + " " + SHIP_RELAY_SPOT.getZ()))
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.link.Relays.of(space).find(aboard.id()).filter(entry -> entry.ship().isPresent()).isPresent(), "the relay never went aboard"))
                    // Charged last: its 75 ticks of running must not go on the ship's plot starting to tick, which a slow machine takes its time over.
                    .thenExecute(() -> relay.energy().receiveEnergy(RELAY_CHARGE, false))
                    .thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.link.Relays.of(space).find(relay.id()).filter(com.voidreclaimer.link.RelayList.Entry::lit).isPresent(), "the relay never reached the list"))
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayListOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var list = com.voidreclaimer.link.Relays.of(space);
        helper.assertTrue(list.find(FAR_RELAY).filter(entry -> entry.lit() && entry.block().equals(FAR_RELAY_SPOT)).isPresent(), "the list lost a relay it could not check: " + list);
        helper.assertTrue(list.relays().stream().anyMatch(entry -> entry.ship().isPresent()), "a relay aboard a ship left the list when the server stopped: " + list);
        var saved = list.relays().stream().filter(entry -> entry.block().equals(RELAY_SPOT)).findFirst();
        helper.assertTrue(saved.isPresent(), "the list lost the relay at " + RELAY_SPOT + ": " + list);
        var relay = (com.voidreclaimer.link.RelayBlockEntity) space.getChunk(RELAY_SPOT).getBlockEntity(RELAY_SPOT);
        helper.assertTrue(relay != null, "the relay's block did not come back");
        helper.assertTrue(relay.id().equals(saved.get().id()), "the relay came back as " + relay.id() + ", the list says " + saved.get().id());
        helper.assertTrue(relay.storedEnergy() > 0 && relay.storedEnergy() < RELAY_CHARGE, "the relay came back with " + relay.storedEnergy() + " FE");
        helper.succeed();
    }

    private static final UUID LINKED_PLAYER = new UUID(7L, 7L);
    private static final BlockPos LINK_SPOT = new BlockPos(75_500, 80, 0);

    /** A move ends by saving the player file: a crash right after it must find the link, not a main body the shell has left. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, LINK_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, LINKED_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, LINK_SPOT.getX() + 0.5, LINK_SPOT.getY(), LINK_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLinkOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.joinAs(helper, LINKED_PLAYER);
        LinkState state = Links.state(player);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        TestPlayers.remove(player);
        helper.assertTrue(state.linked(), "the player file does not know about the link");
        helper.succeed();
    }

    private static final UUID FREED_PLAYER = new UUID(0x7E57L, 0xA2C4L);
    private static final UUID FREED_SHELL = new UUID(0x7E57L, 0xA2C5L);
    private static final BlockPos FREED_SPOT = new BlockPos(83_400, 80, 0);

    /**
     * A broken anchor frees a loaded shell and a docked frame clipped to it, and the main body's saved tag while the player is linked; all
     * are saved, the shell with its chunk and the dock and the home tag with the player file, so a stop and start must bring them back
     * freed (the owner's answers of 2026-11-28, {@code n1128p-anchor-removed-offline}, and the known issue {@code anchor-removed-saved-copies}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenAnchorsFreedClipsOutliveARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, FREED_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, FREED_PLAYER);
            player.teleportTo(space, FREED_SPOT.getX() + 0.5, FREED_SPOT.getY() + 1, FREED_SPOT.getZ() + 2.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            space.setBlock(FREED_SPOT, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            com.voidreclaimer.tether.TetherData clipped = com.voidreclaimer.tether.TetherData.NONE
                    .withClip(net.minecraft.core.GlobalPos.of(space.dimension(), FREED_SPOT));
            BodyHost shell = BodyHost.spawnWithId(space, net.minecraft.world.phys.Vec3.atCenterOf(FREED_SPOT.south(4)), HostRole.SHELL,
                    Bodies.preset(BuiltinBodies.DRONE), player.getUUID(), FREED_SHELL);
            shell.setData(ModAttachments.TETHER, clipped);
            // The player's own body, clipped here too, waits as the link's saved copy (its home tag) while it flies a second shell.
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.setData(ModAttachments.TETHER, clipped);
            BodyHost flown = BodyHost.spawn(space, player.position().add(0.0, 0.0, -4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, flown) == Links.Result.LINKED, "no link");
            player.setData(ModAttachments.LINK, Links.state(player).withDock(new LinkState.Dock(FREED_SHELL, 1L, 10f, 0f, clipped, List.of())));
            helper.assertTrue(homeTether(Links.state(player)) != null && homeTether(Links.state(player)).clipped(), "the home tag was not clipped to begin with");
            space.setBlock(FREED_SPOT, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.assertFalse(shell.getData(ModAttachments.TETHER).clipped(), "the shell was not freed");
            helper.assertTrue(homeTether(Links.state(player)) != null && !homeTether(Links.state(player)).clipped(), "the home tag was not freed");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBrokenAnchorsFreedClipsOutliveARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, FREED_PLAYER);
        LinkState state = Links.state(player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(FREED_SHELL) instanceof BodyHost, "the shell is lost"))
                .thenExecute(() -> {
                    BodyHost shell = (BodyHost) space.getEntity(FREED_SHELL);
                    com.voidreclaimer.tether.TetherData shellTether = shell.getData(ModAttachments.TETHER);
                    shell.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(!shellTether.clipped() && shellTether.anchor().isEmpty(), "the shell came back clipped: " + shellTether);
                    helper.assertTrue(state.docks().size() == 1 && !state.docks().get(0).frameTether().clipped()
                            && state.docks().get(0).frameTether().anchor().isEmpty(), "the dock came back clipped: " + state.docks());
                    helper.assertTrue(state.linked(), "the link did not come back");
                    com.voidreclaimer.tether.TetherData home = homeTether(state);
                    helper.assertTrue(home != null, "the home tag came back with no tether it can read: " + state.link().map(LinkState.Link::home));
                    helper.assertTrue(!home.clipped() && home.anchor().isEmpty(), "the home tag came back clipped: " + home);
                    helper.succeed();
                });
    }

    /** The tether the link's home tag keeps, as saved, or null with no link, no tether in it, or one it can't read. */
    @javax.annotation.Nullable
    private static com.voidreclaimer.tether.TetherData homeTether(LinkState state) {
        return state.link().map(link -> link.home().get("tether")).flatMap(tag -> com.voidreclaimer.tether.TetherData.CODEC
                .parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result()).orElse(null);
    }

    private static final UUID UNREAD_EFFECT_PLAYER = new UUID(0x7E57L, 0xEFFEL);
    private static final BlockPos UNREAD_EFFECT_SPOT = new BlockPos(80_600, 80, 0);

    /**
     * A link's move ends by saving the player file: an effect no mod can read, put on with the shell's body, waits on the player as saved
     * ({@code ModAttachments.UNREAD_EFFECTS}), so a crash right after must find it there (the owner's answer of 2026-11-28,
     * {@code n1128p-snapshot-unread-effects}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEffectItCantReadOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, UNREAD_EFFECT_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, UNREAD_EFFECT_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.removeData(ModAttachments.UNREAD_EFFECTS);
            player.teleportTo(space, UNREAD_EFFECT_SPOT.getX() + 0.5, UNREAD_EFFECT_SPOT.getY(), UNREAD_EFFECT_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            net.minecraft.nbt.ListTag effects = new net.minecraft.nbt.ListTag();
            effects.add(LinkGameTests.goneEffect());
            shell.setEffects(effects);
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            helper.assertTrue(List.of(LinkGameTests.goneEffect()).equals(player.getExistingDataOrNull(ModAttachments.UNREAD_EFFECTS)),
                    "the link did not keep the effect it can't read: " + player.getExistingDataOrNull(ModAttachments.UNREAD_EFFECTS));
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anEffectItCantReadOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.joinAs(helper, UNREAD_EFFECT_PLAYER);
        List<net.minecraft.nbt.CompoundTag> kept = player.getExistingDataOrNull(ModAttachments.UNREAD_EFFECTS);
        boolean linked = Links.state(player).linked();
        player.setData(ModAttachments.LINK, LinkState.NONE);
        player.removeData(ModAttachments.UNREAD_EFFECTS);
        TestPlayers.remove(player);
        helper.assertTrue(linked, "the player file does not know about the link");
        helper.assertTrue(List.of(LinkGameTests.goneEffect()).equals(kept), "the crash lost the effect it can't read: " + kept);
        helper.succeed();
    }

    private static final BlockPos NAMED_SPOT = new BlockPos(780_000, 80, 0);

    /**
     * Block names (cp-names-kept) through a real stop and start: a Gravity Generator keeps the name its item gave it in its block entity's
     * components, and the Station Core, Station Anchor and Backup Core in their own saved fields; after the restart each still goes by
     * it, and broken, its item carries it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aNamedBlockKeepsItsNameOverARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, NAMED_SPOT.east(3), 4, () -> {
            String[] names = {"Ballast", "Harbour", "Moor", "Lifeboat"};
            net.minecraft.world.level.block.Block[] blocks = namedBlocks();
            for (int i = 0; i < blocks.length; i++) {
                BlockPos at = NAMED_SPOT.east(2 * i);
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(at, blocks[i].defaultBlockState(), 3);
                var be = space.getBlockEntity(at);
                be.applyComponentsFromItemStack(BlockNameGameTests.named(blocks[i].asItem(), names[i]));
                be.setChanged();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aNamedBlockKeepsItsNameOverARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new ChunkPos(NAMED_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        String[] names = {"Ballast", "Harbour", "Moor", "Lifeboat"};
        net.minecraft.world.level.block.Block[] blocks = namedBlocks();
        List<String> problems = new java.util.ArrayList<>();
        for (int i = 0; i < blocks.length; i++) {
            BlockPos at = NAMED_SPOT.east(2 * i);
            var be = space.getChunk(at).getBlockEntity(at);
            String own = switch (be) {
                case com.voidreclaimer.station.StationCoreBlockEntity core -> core.stationName();
                case com.voidreclaimer.station.StationAnchorBlockEntity anchor -> anchor.stationName();
                case com.voidreclaimer.core.BackupCoreBlockEntity core -> core.name();
                case null -> "no block entity";
                default -> String.valueOf(be.components().get(net.minecraft.core.component.DataComponents.CUSTOM_NAME));
            };
            String dropped = be == null ? "nothing" : BlockNameGameTests.ownDrop(space, at, blocks[i]).getHoverName().getString();
            if (!own.contains(names[i]) || !names[i].equals(dropped)) {
                problems.add(blocks[i] + " came back named " + own + ", its item " + dropped);
            }
        }
        for (int i = 0; i < blocks.length; i++) {
            space.setBlock(NAMED_SPOT.east(2 * i), Blocks.AIR.defaultBlockState(), 3);
        }
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static final BlockPos RENAMED_SPOT = new BlockPos(784_000, 80, 0);

    /**
     * Other mods' blocks renamed through {@code BlockNames} (block-names-api) through a real stop and start: a vanilla bell, which does not
     * consume {@code custom_name} and keeps it among its components, and a vanilla chest holding items, which does; each still goes by
     * its name after the restart, and the chest keeps its items.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRenamedOtherModsBlockKeepsItsNameOverARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RENAMED_SPOT, 3, () -> {
            BlockPos bell = RENAMED_SPOT;
            BlockPos chest = RENAMED_SPOT.east(2);
            space.setBlock(bell, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(bell, Blocks.BELL.defaultBlockState(), 3);
            space.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
            ((net.minecraft.world.level.block.entity.ChestBlockEntity) space.getBlockEntity(chest)).setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 4));
            helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(space.getBlockEntity(bell), "Chime", null), "the bell's rename was refused");
            helper.assertTrue(com.voidreclaimer.control.BlockNames.rename(space.getBlockEntity(chest), "Vault", null), "the chest's rename was refused");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRenamedOtherModsBlockKeepsItsNameOverARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new ChunkPos(RENAMED_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        BlockPos bell = RENAMED_SPOT;
        BlockPos chest = RENAMED_SPOT.east(2);
        var bellEntity = space.getChunk(bell).getBlockEntity(bell);
        var chestEntity = space.getChunk(chest).getBlockEntity(chest);
        String bellName = bellEntity == null ? "no block entity" : com.voidreclaimer.control.BlockNames.name(bellEntity);
        String chestName = chestEntity instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box ? box.getDisplayName().getString() : "no chest";
        String chestItems = chestEntity instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box ? box.getItem(3).toString() : "none";
        if (chestEntity instanceof net.minecraft.world.Clearable clearable) {
            clearable.clearContent();
        }
        space.setBlock(bell, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(chest, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue("Chime".equals(bellName) && "Vault".equals(chestName) && chestItems.startsWith("4 "),
                "came back: the bell named " + bellName + ", the chest " + chestName + " holding " + chestItems);
        helper.succeed();
    }

    private static net.minecraft.world.level.block.Block[] namedBlocks() {
        return new net.minecraft.world.level.block.Block[] {ModBlocks.GRAVITY_GENERATOR.get(), ModBlocks.STATION_CORE.get(),
                ModBlocks.STATION_ANCHOR.get(), ModBlocks.BACKUP_CORE.get()};
    }

    private static final BlockPos WORN_SPOT = new BlockPos(77_400, 80, 0);

    /**
     * Block wear lives in the block's state (block wear PR 1): a damaged hull stairs facing east and a failing gondola hull must come back
     * from the disk as they were saved, through a real stop and start, not only a state codec round trip. (A vessel's blocks are saved by
     * Sable with their states the same way; that is not tested here.)
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWornHullOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, WORN_SPOT, 1, () -> {
            ModBlocks.HullSet hull = ModBlocks.HULL.values().iterator().next();
            space.setBlock(WORN_SPOT, hull.stairs().get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.EAST), 3);
            space.setBlock(WORN_SPOT.east(), ModBlocks.GONDOLA_HULL.get().defaultBlockState(), 3);
            helper.assertTrue(com.voidreclaimer.api.blockwear.BlockWearStage.wear(space, WORN_SPOT, 2, com.voidreclaimer.api.blockwear.BlockWearStage.COMMAND)
                    == com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED, "the stairs did not wear to damaged");
            helper.assertTrue(com.voidreclaimer.api.blockwear.BlockWearStage.wear(space, WORN_SPOT.east(), 3, com.voidreclaimer.api.blockwear.BlockWearStage.COMMAND)
                    == com.voidreclaimer.api.blockwear.BlockWearStage.FAILING, "the gondola hull did not wear to failing");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWornHullOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ModBlocks.HullSet hull = ModBlocks.HULL.values().iterator().next();
        var stairs = space.getChunk(WORN_SPOT).getBlockState(WORN_SPOT);
        var gondola = space.getChunk(WORN_SPOT.east()).getBlockState(WORN_SPOT.east());
        helper.assertTrue(stairs.is(hull.stairs().get()) && stairs.getValue(net.minecraft.world.level.block.StairBlock.FACING) == net.minecraft.core.Direction.EAST
                && com.voidreclaimer.api.blockwear.BlockWearStage.of(stairs) == com.voidreclaimer.api.blockwear.BlockWearStage.DAMAGED,
                "the damaged hull stairs came back as " + stairs);
        helper.assertTrue(gondola.is(ModBlocks.GONDOLA_HULL.get())
                && com.voidreclaimer.api.blockwear.BlockWearStage.of(gondola) == com.voidreclaimer.api.blockwear.BlockWearStage.FAILING,
                "the failing gondola hull came back as " + gondola);
        space.setBlock(WORN_SPOT, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(WORN_SPOT.east(), Blocks.AIR.defaultBlockState(), 3);
        helper.succeed();
    }

    private static final BlockPos KEPT_SPOT = new BlockPos(232_000, 80, 8);
    private static final List<String> KEPT_ITEMS = List.of("minecraft:stick", "minecraft:diamond", "gone_mod:part", "minecraft:iron_pickaxe");

    /**
     * The blocks that keep a stack they can't read (an item from a gone mod, a known item with a gone mod's component) keep it as saved
     * through a real stop and start, not only a {@code saveCustomOnly} round trip ({@code KeptItemsGameTests}): the disk is read by the
     * chunk's own save and load, and a stack written there in some other shape would be dropped without a word. Six holders, one chunk.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aKeptItemThatCantBeReadOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, KEPT_SPOT.east(5), 5, () -> {
            var registries = space.registryAccess();
            var core = KeptItemsGameTests.plainSaved(registries);
            var far = new net.minecraft.nbt.ListTag();
            far.add(KeptItemsGameTests.moreEntry(300, KeptItemsGameTests.gone("gone_mod:far")));
            core.put("more_items", far);
            keep(space, KEPT_SPOT, ModBlocks.STATION_CORE.get(), core.copy());
            keep(space, KEPT_SPOT.east(2), ModBlocks.RELIC_LOCKER.get(), KeptItemsGameTests.plainSaved(registries));
            keep(space, KEPT_SPOT.east(4), ModBlocks.CARGO_RAILGUN.get(), KeptItemsGameTests.plainSaved(registries));
            var relay = new net.minecraft.nbt.CompoundTag();
            relay.put("ion_shield", new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND).save(registries));
            var shields = new net.minecraft.nbt.ListTag();
            shields.add(KeptItemsGameTests.goneComponent("minecraft:iron_ingot"));
            relay.put("kept_ion_shields", shields);
            keep(space, KEPT_SPOT.east(6), ModBlocks.RELAY.get(), relay);
            var printer = new net.minecraft.nbt.CompoundTag();
            printer.put("schematic", KeptItemsGameTests.goneComponent("create:schematic"));
            keep(space, KEPT_SPOT.east(8), ModBlocks.BLUEPRINT_PRINTER.get(), printer);
            var cells = new net.minecraft.nbt.ListTag();
            cells.add(KeptItemsGameTests.slotted(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS).save(registries), 1));
            cells.add(KeptItemsGameTests.slotted(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS).save(registries), 4));
            cells.add(KeptItemsGameTests.slotted(KeptItemsGameTests.gone("gone_mod:ghost"), 7));
            var pattern = new net.minecraft.nbt.CompoundTag();
            pattern.put("Items", cells);
            var fabricator = new net.minecraft.nbt.CompoundTag();
            fabricator.put("pattern", pattern);
            keep(space, KEPT_SPOT.east(10), ModBlocks.FABRICATOR.get(), fabricator);
            // L134: a broken core's and locker's own items carry what they could not read, here in a chest, and a core set down from one keeps it.
            var coreItem = brokenItem(space, KEPT_ITEM_CHEST, ModBlocks.STATION_CORE.get(), core);
            var lockerItem = brokenItem(space, KEPT_ITEM_CHEST, ModBlocks.RELIC_LOCKER.get(), KeptItemsGameTests.plainSaved(registries));
            space.setBlock(KEPT_ITEM_CHEST, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(KEPT_ITEM_CHEST, Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) space.getBlockEntity(KEPT_ITEM_CHEST);
            chest.setItem(0, coreItem.copy());
            chest.setItem(1, lockerItem);
            chest.setChanged();
            var at = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(KEPT_SET_DOWN), net.minecraft.core.Direction.UP, KEPT_SET_DOWN, false);
            space.setBlock(KEPT_SET_DOWN, Blocks.AIR.defaultBlockState(), 3);
            ((net.minecraft.world.item.BlockItem) coreItem.getItem()).place(new net.minecraft.world.item.context.BlockPlaceContext(space, null,
                    net.minecraft.world.InteractionHand.MAIN_HAND, coreItem.copy(), at));
            space.getBlockEntity(KEPT_SET_DOWN).setChanged();
            helper.succeed();
        });
    }

    private static final BlockPos KEPT_ITEM_CHEST = KEPT_SPOT.east(12);
    private static final BlockPos KEPT_SET_DOWN = KEPT_SPOT.east(14);

    /** {@code block} loaded from {@code saved} at {@code at} and broken by the world: its own item, the rest of its drops gone. */
    private static net.minecraft.world.item.ItemStack brokenItem(ServerLevel space, BlockPos at, net.minecraft.world.level.block.Block block, net.minecraft.nbt.CompoundTag saved) {
        keep(space, at, block, saved.copy());
        space.destroyBlock(at, true);
        var drops = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(3.0));
        var own = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack -> stack.is(block.asItem())).findFirst()
                .orElse(net.minecraft.world.item.ItemStack.EMPTY).copy();
        drops.forEach(net.minecraft.world.entity.Entity::discard);
        return own;
    }

    private static void keep(ServerLevel space, BlockPos at, net.minecraft.world.level.block.Block block, net.minecraft.nbt.CompoundTag saved) {
        space.setBlock(at, block.defaultBlockState(), 3);
        var be = space.getBlockEntity(at);
        be.loadCustomOnly(saved, space.registryAccess());
        be.setChanged();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aKeptItemThatCantBeReadOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new ChunkPos(KEPT_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        var registries = space.registryAccess();
        var tag = net.minecraft.nbt.Tag.TAG_COMPOUND;
        List<String> problems = new java.util.ArrayList<>();
        String[] holders = {"Station Core", "Relic Locker", "Cargo Railgun"};
        for (int i = 0; i < holders.length; i++) {
            BlockPos at = KEPT_SPOT.east(2 * i);
            var be = space.getChunk(at).getBlockEntity(at);
            var items = be == null ? new net.minecraft.nbt.ListTag() : be.saveCustomOnly(registries).getList("Items", tag);
            if (!KeptItemsGameTests.ids(items, entry -> entry).equals(KEPT_ITEMS) || !items.getCompound(3).getCompound("components").contains("gone_mod:affix")
                    || items.getCompound(2).getByte("Slot") != 1) {
                problems.add(holders[i] + " came back holding " + items);
            }
        }
        var core = space.getChunk(KEPT_SPOT).getBlockEntity(KEPT_SPOT);
        var far = core == null ? new net.minecraft.nbt.ListTag() : core.saveCustomOnly(registries).getList("more_items", tag);
        if (!KeptItemsGameTests.ids(far, entry -> entry.getCompound("item")).equals(List.of("gone_mod:far")) || far.getCompound(0).getInt("slot") != 300) {
            problems.add("the Station Core's far slots came back as " + far);
        }
        var relay = space.getChunk(KEPT_SPOT.east(6)).getBlockEntity(KEPT_SPOT.east(6));
        var relaySaved = relay == null ? new net.minecraft.nbt.CompoundTag() : relay.saveCustomOnly(registries);
        var shields = relaySaved.getList("kept_ion_shields", tag);
        if (!relaySaved.getCompound("ion_shield").getString("id").equals("minecraft:diamond")
                || !KeptItemsGameTests.ids(shields, entry -> entry).equals(List.of("minecraft:iron_ingot"))
                || !shields.getCompound(0).getCompound("components").contains("gone_mod:affix")) {
            problems.add("the Link Relay came back with " + relaySaved);
        }
        var printer = space.getChunk(KEPT_SPOT.east(8)).getBlockEntity(KEPT_SPOT.east(8));
        var schematic = printer == null ? new net.minecraft.nbt.CompoundTag() : printer.saveCustomOnly(registries).getCompound("schematic");
        if (!schematic.getString("id").equals("create:schematic") || !schematic.getCompound("components").contains("gone_mod:affix")) {
            problems.add("the Blueprint Printer came back with " + schematic);
        }
        var fabricator = space.getChunk(KEPT_SPOT.east(10)).getBlockEntity(KEPT_SPOT.east(10));
        var cells = fabricator == null ? new net.minecraft.nbt.ListTag()
                : fabricator.saveCustomOnly(registries).getCompound("pattern").getList("Items", tag);
        if (!KeptItemsGameTests.ids(cells, entry -> entry).equals(List.of("minecraft:oak_planks", "minecraft:oak_planks", "gone_mod:ghost"))
                || cells.getCompound(2).getByte("Slot") != 7) {
            problems.add("the Fabricator's pattern came back as " + cells);
        }
        var chest = space.getChunk(KEPT_ITEM_CHEST).getBlockEntity(KEPT_ITEM_CHEST) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box ? box : null;
        int coreCarries = chest == null ? -1 : com.voidreclaimer.registry.SavedStacks.carriedUnread(chest.getItem(0));
        int lockerCarries = chest == null ? -1 : com.voidreclaimer.registry.SavedStacks.carriedUnread(chest.getItem(1));
        if (coreCarries != 3 || lockerCarries != 2) {
            problems.add("in the chest, the broken Station Core's item carries " + coreCarries + " of 3 and the Relic Locker's " + lockerCarries + " of 2");
        }
        var setDown = space.getChunk(KEPT_SET_DOWN).getBlockEntity(KEPT_SET_DOWN);
        var setDownSaved = setDown == null ? new net.minecraft.nbt.CompoundTag() : setDown.saveCustomOnly(registries);
        if (!KeptItemsGameTests.ids(setDownSaved.getList("Items", tag), entry -> entry).equals(List.of("gone_mod:part", "minecraft:iron_pickaxe"))
                || !KeptItemsGameTests.ids(setDownSaved.getList("more_items", tag), entry -> entry.getCompound("item")).equals(List.of("gone_mod:far"))) {
            problems.add("the Station Core set down from a broken one's item came back with " + setDownSaved);
        }
        if (chest != null) {
            chest.clearContent();
        }
        for (int at = 0; at <= 14; at += 2) {
            space.setBlock(KEPT_SPOT.east(at), Blocks.AIR.defaultBlockState(), 3);
        }
        space.setChunkForced(chunk.x, chunk.z, false);
        helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
        helper.succeed();
    }

    private static final UUID GHOST_VESSEL = new UUID(0x6405L, 0x7E55E1L);
    private static final BlockPos GHOST_SPOT = new BlockPos(185_600, 90, 400);

    /**
     * Ghosts (block wear PR 6a) are the level's saved data: one left before a real stop is there after it, with its place and block. It
     * is read as saved, with no look that would drop it (it has no vessel here).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGhostOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.blockwear.Ghosts.forget(space, GHOST_VESSEL);
        com.voidreclaimer.blockwear.Ghosts.leave(space, GHOST_VESSEL, GHOST_SPOT, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
        helper.assertTrue(com.voidreclaimer.blockwear.Ghosts.counts(space).get(GHOST_VESSEL) == 1, "the ghost was not kept");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGhostOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var kept = com.voidreclaimer.blockwear.Ghosts.raw(space, GHOST_VESSEL);
        com.voidreclaimer.blockwear.Ghosts.forget(space, GHOST_VESSEL);
        helper.assertTrue(kept.size() == 1 && kept.containsKey(GHOST_SPOT) && kept.get(GHOST_SPOT).getString("Name").equals("minecraft:glass"),
                "after the restart the vessel's ghosts are " + kept);
        helper.succeed();
    }

    private static final UUID FAR_SCREENS_PLAYER = new UUID(0xFA2L, 0x5C2EL);
    private static final BlockPos FAR_SCREEN_SPOT = new BlockPos(75_800, 80, 0);

    /**
     * A machine joins the far screens list with a save of the player file, so a crash right after must still find it there, and what it
     * is with it.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFarScreenListOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, FAR_SCREENS_PLAYER);
        player.setData(ModAttachments.FAR_SCREENS, com.voidreclaimer.link.FarScreens.NONE);
        space.getChunkAt(FAR_SCREEN_SPOT);
        space.setBlock(FAR_SCREEN_SPOT, ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
        com.voidreclaimer.link.FarScreenPlaces.note(player, net.minecraft.core.GlobalPos.of(space.dimension(), FAR_SCREEN_SPOT));
        RestartTests.crash();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFarScreenListOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, FAR_SCREENS_PLAYER);
        var list = player.getData(ModAttachments.FAR_SCREENS);
        player.setData(ModAttachments.FAR_SCREENS, com.voidreclaimer.link.FarScreens.NONE);
        TestPlayers.remove(player);
        var place = net.minecraft.core.GlobalPos.of(space.dimension(), FAR_SCREEN_SPOT);
        helper.assertTrue(list.has(place), "the crash lost the far screen place: " + list);
        helper.assertTrue(list.kind(place).equals(java.util.Optional.of(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(ModBlocks.STATION_CORE.get()))),
                "the crash lost what the far screen machine is: " + list.kind(place));
        helper.succeed();
    }

    private static final UUID FAR_ROW_PLAYER = new UUID(0xFA2L, 0x1D5L);
    private static final BlockPos FAR_ROW_SPOT = new BlockPos(75_950, 80, 0);

    /**
     * A far list row keeps its machine's stable id and its name (far-rows-follow): a stop and start brings both back, so the row still
     * follows its machine into a ship and a list can name it while its chunk is not loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFarRowsIdAndNameOutliveARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, FAR_ROW_PLAYER);
        player.setData(ModAttachments.FAR_SCREENS, com.voidreclaimer.link.FarScreens.NONE);
        space.getChunkAt(FAR_ROW_SPOT);
        space.setBlock(FAR_ROW_SPOT, Blocks.AIR.defaultBlockState(), 3);
        space.setBlock(FAR_ROW_SPOT, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
        com.voidreclaimer.control.BlockNames.rename(space.getBlockEntity(FAR_ROW_SPOT), "Kept line", player);
        var place = net.minecraft.core.GlobalPos.of(space.dimension(), FAR_ROW_SPOT);
        com.voidreclaimer.link.FarScreenPlaces.note(player, place);
        var row = player.getData(ModAttachments.FAR_SCREENS).row(place);
        helper.assertTrue(row.flatMap(com.voidreclaimer.link.FarScreens.Row::id).isPresent()
                && row.flatMap(com.voidreclaimer.link.FarScreens.Row::name).equals(java.util.Optional.of("Kept line")), "the row joined as " + row);
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFarRowsIdAndNameOutliveARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, FAR_ROW_PLAYER);
        var list = player.getData(ModAttachments.FAR_SCREENS);
        player.setData(ModAttachments.FAR_SCREENS, com.voidreclaimer.link.FarScreens.NONE);
        TestPlayers.remove(player);
        var row = list.row(net.minecraft.core.GlobalPos.of(space.dimension(), FAR_ROW_SPOT));
        space.getChunkAt(FAR_ROW_SPOT);
        var held = space.getBlockEntity(FAR_ROW_SPOT) == null ? java.util.Optional.<UUID>empty()
                : com.voidreclaimer.control.BlockIdentity.existing(space.getBlockEntity(FAR_ROW_SPOT));
        space.setBlock(FAR_ROW_SPOT, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(row.isPresent(), "the restart lost the far row: " + list.rows());
        helper.assertTrue(held.isPresent() && row.get().id().equals(held), "the restart lost the row's id: " + row.get().id() + " for the block's " + held);
        helper.assertTrue(row.get().name().equals(java.util.Optional.of("Kept line")), "the restart lost the row's name: " + row.get().name());
        helper.succeed();
    }

    private static final UUID PINS_PLAYER = new UUID(0x7E57L, 0x9195L);
    private static final BlockPos PINS_SPOT = new BlockPos(76_100, 80, 0);

    /** A player's "show on HUD" pins are saved with the player file: a stop and start brings back every one, every field of it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPinListOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.joinAs(helper, PINS_PLAYER);
        player.setData(ModAttachments.HUD_MARKS, HudMarksGameTests.twoPins(helper, PINS_SPOT));
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aPinListOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.joinAs(helper, PINS_PLAYER);
        var marks = player.getData(ModAttachments.HUD_MARKS);
        player.setData(ModAttachments.HUD_MARKS, com.voidreclaimer.marks.HudMarks.NONE);
        TestPlayers.remove(player);
        var expected = HudMarksGameTests.twoPins(helper, PINS_SPOT);
        helper.assertTrue(marks.equals(expected), "a restart left " + marks + " of " + expected);
        helper.succeed();
    }

    private static final UUID HOP_PLAYER = new UUID(0x7E57L, 0x4097L);
    private static final BlockPos HOP_SPOT = new BlockPos(389_400, 80, 0);

    /**
     * A hop ends by saving the player file, and a crash comes before either shell's chunk is saved again: the player must come back in
     * the new shell, linked from the seat, the shell left must come back from the outbox, and the copy of the new one that was on the
     * disk from before the hop must go.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHopOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, HOP_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, HOP_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, HOP_SPOT.getX() + 0.5, HOP_SPOT.getY() + 2, HOP_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            space.setBlock(HOP_SPOT.east(2), ModBlocks.STATION_CORE.get().defaultBlockState(), 3);
            space.setBlock(HOP_SPOT, ModBlocks.UPLINK_SEAT.get().defaultBlockState(), 3);
            var seat = (com.voidreclaimer.link.UplinkSeatBlockEntity) space.getBlockEntity(HOP_SPOT);
            BodyHost first = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            BodyHost next = BodyHost.spawn(space, player.position().add(0.0, 0.0, -4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.MECH), player.getUUID());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.getData(ModAttachments.STATIONS).seatShare(player.position(), com.voidreclaimer.Config.STATION_RANGE.get()) > 0.0,
                            "the Station Core was never listed"))
                    .thenExecute(() -> {
                        // Both shells reach the disk as they stand, so the one hopped to has a copy there from before the hop.
                        space.save(null, true, false);
                        seat.connect(player, first.getUUID());
                    })
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).linked(), "no link from the seat"))
                    .thenExecute(() -> {
                        // What the Drone carries must come back in it from the outbox, and must not come along into the Mech.
                        player.getInventory().clearContent();
                        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
                        helper.assertTrue(Links.hop(player, next) == Links.Result.LINKED, "no hop");
                        RestartTests.crash();
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHopOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, HOP_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.linked(), "the player file does not know about the hop's link");
        LinkState.Link link = state.link().orElseThrow();
        helper.assertTrue(link.seat().isPresent(), "the link lost its seat");
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " outboxes");
        LinkState.Outbox outbox = state.outboxes().get(0);
        UUID left = outbox.shell();
        UUID worn = link.shell();
        helper.assertFalse(left.equals(worn), "the outbox holds the shell worn");
        helper.assertTrue(state.known(worn).filter(known -> known.epoch() == link.epoch()).isPresent(), "the list is behind the link");
        // Waits for the chunk's entities to load, and then past each shell's own check, which runs once a second.
        TestAreas.inEntityTickingArea(helper, HOP_SPOT, 1, () -> helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(left) instanceof BodyHost shell && shell.epoch() == outbox.epoch(), "the shell left is lost"))
                .thenExecuteAfter(60, () -> {
                    boolean oldCopy = space.getEntity(worn) != null;
                    BodyHost shell = (BodyHost) space.getEntity(left);
                    HostRole role = shell.role();
                    var registries = space.registryAccess();
                    boolean leftIsDrone = Bodies.chassis(registries, Bodies.data(shell)).equals(Bodies.chassis(registries, Bodies.preset(BuiltinBodies.DRONE)));
                    int leftIngots = LinkHopGameTests.ingots(shell);
                    boolean wearsMech = Bodies.chassis(registries, Bodies.data(player)).equals(Bodies.chassis(registries, Bodies.preset(BuiltinBodies.MECH)));
                    boolean ingotsCame = player.getInventory().contains(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
                    shell.discard();
                    space.removeBlock(HOP_SPOT, false);
                    space.removeBlock(HOP_SPOT.east(2), false);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertFalse(oldCopy, "the old copy of the shell worn came back");
                    helper.assertTrue(role == HostRole.SHELL, "the shell left came back as a " + role);
                    helper.assertTrue(leftIsDrone && leftIngots == 3, "the shell left came back as " + (leftIsDrone ? "the Drone" : "another body") + " with " + leftIngots + " of 3 ingots");
                    helper.assertTrue(wearsMech && !ingotsCame, "the player came back " + (wearsMech ? "in the Mech" : "not in the Mech") + (ingotsCame ? ", with the Drone's ingots" : ""));
                    helper.succeed();
                }));
    }

    private static final UUID WOKEN_PLAYER = new UUID(0x7E57L, 0xB0B2L);
    private static final BlockPos WOKEN_SPOT = new BlockPos(75_700, 80, 0);

    /** A shell put back in the world reaches the disk with its chunk: a crash first must not cost the player that body. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWokenShellOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, WOKEN_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, WOKEN_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, WOKEN_SPOT.getX() + 0.5, WOKEN_SPOT.getY(), WOKEN_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWokenShellOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, WOKEN_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " outboxes");
        UUID id = state.outboxes().get(0).shell();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof BodyHost, "the shell is lost"))
                .thenExecute(() -> {
                    space.getEntity(id).discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.succeed();
                });
    }

    private static final UUID QUEUE_PLAYER = new UUID(0x7E57L, 0xB0B3L);
    private static final BlockPos QUEUE_SPOT = new BlockPos(76_100, 80, 0);
    private static final net.minecraft.resources.ResourceLocation ITEMS_TOO =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "replicator/items_too");

    private static final BlockPos HALF_SPOT = new BlockPos(77_000, 80, 0);
    private static final UUID HALF_PLAYER = UUID.nameUUIDFromBytes("vr_half_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** A crash right after a body comes apart leaves the half in one place, and the rest of the body in another. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSeparatedHalfOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, HALF_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, HALF_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, HALF_SPOT.getX() + 0.5, HALF_SPOT.getY(), HALF_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            player.hasChangedDimension();
            helper.assertTrue(Links.separate(player) == Links.Result.SEPARATED, "it did not separate");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSeparatedHalfOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, HALF_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.shells().size() == 1, "the player knows " + state.shells().size() + " shells");
        helper.assertTrue(Bodies.data(player).section("neck").isEmpty(), "the player kept the half as well as the shell");
        UUID id = state.shells().get(0).shell();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof BodyHost, "the half is lost"))
                .thenExecute(() -> {
                    BodyHost half = (BodyHost) space.getEntity(id);
                    helper.assertTrue(!Bodies.data(half).section("neck").isEmpty(), "the half has no neck");
                    helper.assertTrue(space.getEntitiesOfClass(BodyHost.class, half.getBoundingBox().inflate(64.0)).size() == 1, "more than one half");
                })
                .thenSucceed();
    }

    /** A crash right after a join, with the half's old copy on disk: the old copy gives way, so nothing it carried comes twice. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aJoinedHalfStaysGoneAfterACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, HALF_SPOT.offset(400, 0, 0), 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, JOIN_PLAYER);
            BlockPos at = HALF_SPOT.offset(400, 0, 0);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            Bodies.store(player, Bodies.preset(BuiltinBodies.TITAN));
            player.hasChangedDimension();
            helper.assertTrue(Links.separate(player) == Links.Result.SEPARATED, "it did not separate");
            player.server.saveEverything(true, true, true);
            helper.assertTrue(Links.separate(player) == Links.Result.REJOINED, "it did not join");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aJoinedHalfStaysGoneAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, JOIN_PLAYER);
        BlockPos at = HALF_SPOT.offset(400, 0, 0);
        helper.assertTrue(!Bodies.data(player).section("neck").isEmpty(), "the player lost the half");
        TestAreas.inEntityTickingArea(helper, at, 2, () -> helper.runAfterDelay(60, () -> {
            helper.assertTrue(space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(at).inflate(32.0)).isEmpty(), "the old copy of the half is still here");
            helper.succeed();
        }));
    }


    /**
     * Makes {@code body} a wreck with 7 diamonds and 3 ingots in it, takes the first stack out, and crashes, after {@code saves} saves of the
     * level in between. Items leave in a player file that is saved at once, and the wreck's chunk may hold it from any time before.
     */
    private static void salvageAndCrash(GameTestHelper helper, BlockPos spot, UUID id, net.minecraft.resources.ResourceKey<com.voidreclaimer.api.body.Chassis> body, int saves) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, spot, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, id);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(body), player.getUUID());
            UUID wreckId = shell.getUUID();
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            player.getInventory().clearContent();
            BodyHost back = (BodyHost) space.getEntity(wreckId);
            player.setShiftKeyDown(true);
            back.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertTrue(back.role() == HostRole.WRECK, "it did not become a wreck");
            for (int save = 0; save < saves; save++) {
                space.save(null, true, false);
            }
            // Room for one stack only, so the wreck is left with the rest.
            for (int slot = 1; slot < 36; slot++) {
                player.getInventory().setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 64));
            }
            back.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(back.items().size() > 0 && !back.isRemoved(), "the wreck is empty");
            helper.assertTrue(player.getInventory().getItem(0).is(net.minecraft.world.item.Items.DIAMOND), "the first stack was " + player.getInventory().getItem(0));
            RestartTests.crash();
        });
    }

    /** Each item once, in the player or the wreck, and the wreck still the size it was. */
    private static void onlyOnce(GameTestHelper helper, UUID id, int sections) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, id);
        LinkState state = Links.state(player);
        helper.assertTrue(state.shells().size() == 1, "the player knows " + state.shells().size() + " shells");
        UUID wreckId = state.shells().get(0).shell();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(wreckId) instanceof BodyHost host && host.items().size() > 0 && host.role() == HostRole.WRECK, "the wreck is lost"))
                .thenIdle(40)
                .thenExecute(() -> {
                    BodyHost wreck = (BodyHost) space.getEntity(wreckId);
                    int diamonds = player.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND);
                    int ingots = player.getInventory().countItem(net.minecraft.world.item.Items.IRON_INGOT);
                    int parts = 0;
                    for (int i = 0; i < wreck.items().size(); i++) {
                        var stack = net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
                        diamonds += stack.is(net.minecraft.world.item.Items.DIAMOND) ? stack.getCount() : 0;
                        ingots += stack.is(net.minecraft.world.item.Items.IRON_INGOT) ? stack.getCount() : 0;
                        parts += com.voidreclaimer.body.Parts.section(stack) != null ? 1 : 0;
                    }
                    helper.assertTrue(diamonds == 7, diamonds + " diamonds, not 7");
                    helper.assertTrue(ingots == 3, ingots + " ingots, not 3");
                    helper.assertTrue(parts == sections, parts + " sections in the wreck's items, not " + sections + ": making it again counts them twice");
                    helper.assertTrue(Bodies.data(wreck).sections().size() == sections, "the wreck lost its body: " + Bodies.data(wreck).sections().size() + " sections, not " + sections);
                    helper.assertTrue(wreck.role() == HostRole.WRECK, "it came back as a " + wreck.role());
                })
                .thenSucceed();
    }

    private static final BlockPos SALVAGE_SPOT = new BlockPos(77_800, 80, 0);
    private static final UUID SALVAGE_PLAYER = UUID.nameUUIDFromBytes("vr_salvage_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos SAVED_SPOT = new BlockPos(78_200, 80, 0);
    private static final UUID SAVED_PLAYER = UUID.nameUUIDFromBytes("vr_salvage_saved".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos TWICE_SPOT = new BlockPos(78_600, 80, 0);
    private static final UUID TWICE_PLAYER = UUID.nameUUIDFromBytes("vr_salvage_twice".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** A Colossus's wreck salvaged in part before its chunk has ever been saved. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedWreckIsNotDoubledByACrashBeforeRestart(GameTestHelper helper) {
        salvageAndCrash(helper, SALVAGE_SPOT, SALVAGE_PLAYER, BuiltinBodies.COLOSSUS, 0);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedWreckIsNotDoubledByACrashAfterRestart(GameTestHelper helper) {
        onlyOnce(helper, SALVAGE_PLAYER, Bodies.preset(BuiltinBodies.COLOSSUS).sections().size());
    }

    /** The same with the chunk saved once: the outbox is still there, and the chunk's copy is as new. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedSavedWreckIsNotDoubledBeforeRestart(GameTestHelper helper) {
        salvageAndCrash(helper, SAVED_SPOT, SAVED_PLAYER, BuiltinBodies.DRONE, 1);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedSavedWreckIsNotDoubledAfterRestart(GameTestHelper helper) {
        onlyOnce(helper, SAVED_PLAYER, Bodies.preset(BuiltinBodies.DRONE).sections().size());
    }

    /** The same with the chunk saved twice: the outbox has gone, as it does in any wreck more than a few minutes old. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedOldWreckIsNotDoubledBeforeRestart(GameTestHelper helper) {
        salvageAndCrash(helper, TWICE_SPOT, TWICE_PLAYER, BuiltinBodies.DRONE, 2);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSalvagedOldWreckIsNotDoubledAfterRestart(GameTestHelper helper) {
        onlyOnce(helper, TWICE_PLAYER, Bodies.preset(BuiltinBodies.DRONE).sections().size());
    }

    private static final BlockPos SCRAP_SPOT = new BlockPos(79_400, 80, 0);
    private static final UUID SCRAP_PLAYER = UUID.nameUUIDFromBytes("vr_scrap_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos KILLED_SPOT = new BlockPos(79_800, 80, 0);
    private static final UUID KILLED_PLAYER = UUID.nameUUIDFromBytes("vr_killed_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /**
     * A shell old enough that its chunk holds it and no outbox does becomes a wreck, the list is saved, and the server dies before the chunk is
     * saved again. The list says wreck, so the wreck has to come back, not the chunk's shell.
     */
    private static void wreckAndCrash(GameTestHelper helper, BlockPos spot, UUID id, java.util.function.BiConsumer<ServerPlayer, BodyHost> wreck) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, spot, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, id);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            space.save(null, true, false);
            space.save(null, true, false);
            helper.assertTrue(Links.state(player).outbox(shell.getUUID()).isEmpty(), "the shell has an outbox before it is wrecked");
            wreck.accept(player, shell);
            helper.assertTrue(shell.role() == HostRole.WRECK, "it did not become a wreck");
            RestartTests.crash();
        });
    }

    /** First the chunk's copy alone, which has to be the old shell, or the rest proves nothing; then its owner comes, and it has to be the wreck. */
    private static void stillAWreck(GameTestHelper helper, BlockPos spot, UUID id) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int sections = Bodies.preset(BuiltinBodies.DRONE).sections().size();
        ServerPlayer[] owner = new ServerPlayer[1];
        UUID[] wreckId = new UUID[1];
        force(space, spot, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(spot).inflate(12.0)).isEmpty(), "the shell's chunk did not load"))
                .thenExecute(() -> {
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(spot).inflate(12.0));
                    helper.assertTrue(copies.size() == 1 && copies.get(0).role() == HostRole.SHELL, "the chunk did not hold the one old shell: " + copies.size());
                    long old = copies.get(0).epoch();
                    ServerPlayer player = TestPlayers.joinAs(helper, id);
                    owner[0] = player;
                    LinkState state = Links.state(player);
                    helper.assertTrue(state.shells().size() == 1 && state.shells().get(0).wrecked(), "the list does not hold one wreck: " + state.shells());
                    wreckId[0] = state.shells().get(0).shell();
                    helper.assertTrue(state.outbox(wreckId[0]).filter(outbox -> outbox.epoch() > old).isPresent(), "no newer copy of the wreck is in the outbox");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ServerPlayer player = owner[0];
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(spot).inflate(48.0));
                    helper.assertTrue(copies.size() == 1, copies.size() + " copies after the owner came");
                    helper.assertTrue(space.getEntity(wreckId[0]) instanceof BodyHost, "the wreck is lost");
                    BodyHost wreck = (BodyHost) space.getEntity(wreckId[0]);
                    helper.assertTrue(wreck.role() == HostRole.WRECK, "the list says wreck and it came back as a " + wreck.role());
                    // The shell's wreck stood still, so the one rebuilt from the outbox does too (L124).
                    helper.assertTrue(wreck.driftSpeed().lengthSqr() == 0.0, "the wreck came back drifting at " + wreck.driftSpeed() + ", though the shell's wreck stood still");
                    int parts = 0;
                    for (int i = 0; i < wreck.items().size(); i++) {
                        var stack = net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
                        parts += com.voidreclaimer.body.Parts.section(stack) != null ? 1 : 0;
                    }
                    helper.assertTrue(parts == sections, parts + " sections in the wreck's items, not " + sections);
                    helper.assertTrue(Links.state(player).known(wreckId[0]).filter(LinkState.KnownShell::wrecked).isPresent(), "the list stopped saying wreck");
                    wreck.discard();
                    force(space, spot, false);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                })
                .thenSucceed();
    }

    /** Scrapped by its owner: the scrap saves the list itself. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScrappedShellStaysAWreckAfterACrashBeforeRestart(GameTestHelper helper) {
        wreckAndCrash(helper, SCRAP_SPOT, SCRAP_PLAYER, (player, shell) -> {
            player.setShiftKeyDown(true);
            shell.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aScrappedShellStaysAWreckAfterACrashAfterRestart(GameTestHelper helper) {
        stillAWreck(helper, SCRAP_SPOT, SCRAP_PLAYER);
    }

    /** Killed by a command: nothing is saved then, but the next link, wake or salvage anywhere saves the whole list. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aKilledShellStaysAWreckAfterACrashBeforeRestart(GameTestHelper helper) {
        wreckAndCrash(helper, KILLED_SPOT, KILLED_PLAYER, (player, shell) -> {
            shell.hurt(shell.damageSources().genericKill(), Float.MAX_VALUE);
            // What Links.saveNow does on a server that is not singleplayer.
            player.server.getPlayerList().saveAll();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aKilledShellStaysAWreckAfterACrashAfterRestart(GameTestHelper helper) {
        stillAWreck(helper, KILLED_SPOT, KILLED_PLAYER);
    }

    private static final BlockPos DRIFT_SPOT = new BlockPos(83_800, 80, 0);
    private static final UUID DRIFT_PLAYER = UUID.nameUUIDFromBytes("vr_drift_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /**
     * A main body's wreck drifts. Its chunk is saved with it, then it is salvaged in part, which puts it in the outbox as made, and the server
     * dies before its chunk is saved again. Rebuilt from the outbox, it drifts on the way the chunk's copy did, and does not stop or turn.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMainBodysWreckSalvagedInPartDriftsOnAfterACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, DRIFT_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, DRIFT_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, DRIFT_SPOT.getX() + 0.5, DRIFT_SPOT.getY(), DRIFT_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.hasChangedDimension();
            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            LinkState died = Links.state(player);
            helper.assertTrue(died.outboxes().size() == 1, "the death left " + died.outboxes().size() + " outboxes, not the wreck's one");
            UUID id = died.outboxes().get(0).shell();
            helper.assertTrue(space.getEntity(id) instanceof BodyHost host && host.role() == HostRole.WRECK && host.driftSpeed().lengthSqr() > 0.0,
                    "the main body left no drifting wreck");
            BodyHost wreck = (BodyHost) space.getEntity(id);
            space.save(null, true, false);
            ServerPlayer back = space.getServer().getPlayerList().respawn(player, false, net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            back.teleportTo(space, DRIFT_SPOT.getX() + 0.5, DRIFT_SPOT.getY(), DRIFT_SPOT.getZ() + 0.5, 0f, 0f);
            back.hasChangedDimension();
            // Room for one stack only, so the wreck is left with the rest.
            back.getInventory().clearContent();
            for (int slot = 1; slot < 36; slot++) {
                back.getInventory().setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 64));
            }
            wreck.interact(back, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(!back.getInventory().getItem(0).isEmpty() && !wreck.isRemoved() && wreck.items().size() > 0, "the wreck was not salvaged in part");
            helper.assertTrue(Links.state(back).outbox(id).filter(LinkState.Outbox::made).isPresent(), "the salvage left no made copy in the outbox");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMainBodysWreckSalvagedInPartDriftsOnAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        UUID[] wreckId = new UUID[1];
        Vec3[] saved = new Vec3[1];
        force(space, DRIFT_SPOT, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(DRIFT_SPOT).inflate(12.0)).isEmpty(), "the wreck's chunk did not load"))
                .thenExecute(() -> {
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(DRIFT_SPOT).inflate(12.0));
                    helper.assertTrue(copies.size() == 1 && copies.get(0).role() == HostRole.WRECK && copies.get(0).driftSpeed().lengthSqr() > 0.0,
                            "the chunk did not hold the one drifting wreck: " + copies.size());
                    saved[0] = copies.get(0).driftSpeed();
                    long old = copies.get(0).epoch();
                    ServerPlayer player = TestPlayers.joinAs(helper, DRIFT_PLAYER);
                    owner[0] = player;
                    LinkState state = Links.state(player);
                    helper.assertTrue(state.shells().size() == 1 && state.shells().get(0).wrecked(), "the list does not hold one wreck: " + state.shells());
                    wreckId[0] = state.shells().get(0).shell();
                    helper.assertTrue(state.outbox(wreckId[0]).filter(outbox -> outbox.made() && outbox.epoch() > old).isPresent(), "no newer made copy of the wreck is in the outbox");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ServerPlayer player = owner[0];
                    int copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(DRIFT_SPOT).inflate(48.0)).size();
                    BodyHost wreck = space.getEntity(wreckId[0]) instanceof BodyHost host ? host : null;
                    String role = wreck == null ? "nothing" : String.valueOf(wreck.role());
                    Vec3 drift = wreck == null ? Vec3.ZERO : wreck.driftSpeed();
                    long epoch = wreck == null ? -1 : wreck.epoch();
                    long outboxEpoch = Links.state(player).outbox(wreckId[0]).map(LinkState.Outbox::epoch).orElse(-1L);
                    if (wreck != null) {
                        wreck.discard();
                    }
                    force(space, DRIFT_SPOT, false);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(copies == 1, copies + " copies after the owner came");
                    helper.assertTrue(role.equals(String.valueOf(HostRole.WRECK)), "the list says wreck and it came back as " + role);
                    helper.assertTrue(epoch == outboxEpoch, "the wreck is link number " + epoch + ", not the outbox's " + outboxEpoch + ": it was not rebuilt");
                    helper.assertTrue(drift.distanceToSqr(saved[0]) < 1.0e-12, "the rebuilt wreck drifts at " + drift + ", not on as its saved copy did at " + saved[0]);
                })
                .thenSucceed();
    }

    private static final BlockPos FRESH_SCRAP_SPOT = new BlockPos(82_800, 80, 0);
    private static final UUID FRESH_SCRAP_PLAYER = UUID.nameUUIDFromBytes("vr_fresh_scrap_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** The parts a shell built as a starter body carries, every one issued: what its wreck has to give back. */
    private static int starterParts() {
        com.voidreclaimer.body.BodyData starter = Bodies.starter();
        return starter.sections().size() + starter.modules().size();
    }

    private static int issuedIn(ServerPlayer player, BodyHost wreck) {
        int issued = 0;
        for (int i = 0; i < wreck.items().size(); i++) {
            var stack = net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
            issued += com.voidreclaimer.body.IssuedParts.issued(stack) ? 1 : 0;
        }
        return issued;
    }

    /**
     * A shell scrapped while its wake's copy is still in the outbox, before any save has seen it there: its chunk never held it, so after a
     * crash the outbox alone brings it back. The scrap puts the wreck in the outbox, marked as made, so it comes back as the wreck it was,
     * with the parts its starter body was issued; the wake's own copy would come back made a wreck again as a main body's is, and leave
     * them out ({@code Outboxes.rebuild}).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellScrappedBeforeAnySaveKeepsItsIssuedPartsAfterACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, FRESH_SCRAP_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, FRESH_SCRAP_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, FRESH_SCRAP_SPOT.getX() + 0.5, FRESH_SCRAP_SPOT.getY(), FRESH_SCRAP_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            player.getInventory().clearContent();
            BodyHost linked = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.starter(), player.getUUID());
            helper.assertTrue(Links.link(player, linked) == Links.Result.LINKED, "no link");
            helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
            LinkState woken = Links.state(player);
            helper.assertTrue(woken.outboxes().size() == 1 && !woken.outboxes().get(0).made(), "the wake left no unmade copy in the outbox: " + woken.outboxes());
            UUID id = woken.outboxes().get(0).shell();
            helper.assertTrue(space.getEntity(id) instanceof BodyHost, "the woken shell is not in the world");
            BodyHost shell = (BodyHost) space.getEntity(id);
            player.setShiftKeyDown(true);
            shell.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
            helper.assertTrue(shell.role() == HostRole.WRECK, "it did not become a wreck");
            int issued = issuedIn(player, shell);
            helper.assertTrue(issued == starterParts(), "the scrapped shell's wreck holds " + issued + " issued parts, not its starter body's " + starterParts());
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellScrappedBeforeAnySaveKeepsItsIssuedPartsAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        UUID[] wreckId = new UUID[1];
        String[] outbox = new String[1];
        force(space, FRESH_SCRAP_SPOT, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.areEntitiesLoaded(chunk(FRESH_SCRAP_SPOT)), "the shell's chunk did not load"))
                .thenIdle(5)
                .thenExecute(() -> {
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(FRESH_SCRAP_SPOT).inflate(48.0));
                    helper.assertTrue(copies.isEmpty(), "the chunk held " + copies.size() + " copies before the owner came, so the outbox had nothing to bring back");
                    ServerPlayer player = TestPlayers.joinAs(helper, FRESH_SCRAP_PLAYER);
                    owner[0] = player;
                    LinkState state = Links.state(player);
                    var wrecks = state.shells().stream().filter(LinkState.KnownShell::wrecked).toList();
                    helper.assertTrue(state.shells().size() == 1 && wrecks.size() == 1, "the list does not hold one wreck: " + state.shells());
                    wreckId[0] = wrecks.get(0).shell();
                    outbox[0] = state.outbox(wreckId[0]).map(copy -> "link number " + copy.epoch() + (copy.made() ? ", made" : ", not made")).orElse("none");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    ServerPlayer player = owner[0];
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(FRESH_SCRAP_SPOT).inflate(48.0));
                    helper.assertTrue(copies.size() == 1, copies.size() + " copies after the owner came");
                    helper.assertTrue(space.getEntity(wreckId[0]) instanceof BodyHost, "the wreck is lost");
                    BodyHost wreck = (BodyHost) space.getEntity(wreckId[0]);
                    String role = String.valueOf(wreck.role());
                    int issued = issuedIn(player, wreck);
                    boolean stillWreck = Links.state(player).known(wreckId[0]).filter(LinkState.KnownShell::wrecked).isPresent();
                    wreck.discard();
                    force(space, FRESH_SCRAP_SPOT, false);
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.assertTrue(role.equals(String.valueOf(HostRole.WRECK)), "the list says wreck and it came back as a " + role);
                    helper.assertTrue(issued == starterParts(), "the wreck came back from the outbox (" + outbox[0] + ") with " + issued
                            + " issued parts, not the " + starterParts() + " its starter body was given");
                    helper.assertTrue(stillWreck, "the list stopped saying wreck");
                })
                .thenSucceed();
    }

    private static final BlockPos GONE_SPOT = new BlockPos(80_200, 80, 0);
    private static final UUID GONE_PLAYER = UUID.nameUUIDFromBytes("vr_gone_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /**
     * A parked shell old enough that its chunk holds it whole is taken by a black hole's edge, and the server dies while its death plays
     * out, before the chunk is saved again. The list was saved as it died and says gone, so the chunk's shell must not come back.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellTheEdgeTookStaysGoneAfterACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, GONE_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, GONE_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, GONE_SPOT.getX() + 0.5, GONE_SPOT.getY(), GONE_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.hasChangedDimension();
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            space.save(null, true, false);
            space.save(null, true, false);
            // An autosave since it was parked: the disk's list knows the shell, as it would.
            player.server.getPlayerList().saveAll();
            helper.assertTrue(Links.state(player).known(shell.getUUID()).isPresent(), "the list does not know the shell");
            shell.hurt(space.damageSources().source(com.voidreclaimer.registry.ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            helper.assertTrue(shell.isDeadOrDying() && !shell.isRemoved(), "the shell is not dying");
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellTheEdgeTookStaysGoneAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer[] owner = new ServerPlayer[1];
        force(space, GONE_SPOT, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertFalse(space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(GONE_SPOT).inflate(12.0)).isEmpty(), "the shell's chunk did not load"))
                .thenExecute(() -> {
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(GONE_SPOT).inflate(12.0));
                    helper.assertTrue(copies.size() == 1 && copies.get(0).role() == HostRole.SHELL && !copies.get(0).isDeadOrDying(),
                            "the chunk did not hold the one whole shell: " + copies.size());
                    UUID id = copies.get(0).getUUID();
                    ServerPlayer player = TestPlayers.joinAs(helper, GONE_PLAYER);
                    owner[0] = player;
                    LinkState state = Links.state(player);
                    helper.assertTrue(state.known(id).filter(LinkState.KnownShell::gone).isPresent(), "the list on disk does not say the shell is gone: " + state.known(id));
                    helper.assertTrue(state.outbox(id).isEmpty(), "an outbox would bring the shell back");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    var copies = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(GONE_SPOT).inflate(48.0));
                    helper.assertTrue(copies.isEmpty(), "the shell the edge took came back: " + copies.size());
                    force(space, GONE_SPOT, false);
                    owner[0].setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(owner[0]);
                })
                .thenSucceed();
    }

    private static final UUID JOIN_PLAYER = UUID.nameUUIDFromBytes("vr_join_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final BlockPos WRECK_SPOT = new BlockPos(76_500, 80, 0);
    private static final UUID WRECK_PLAYER = UUID.nameUUIDFromBytes("vr_wreck_crash".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** A main body dies with a job running, and the server dies before the wreck reaches the disk: all of it must be somewhere, once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMainBodyWreckOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, WRECK_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, WRECK_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, WRECK_SPOT.getX() + 0.5, WRECK_SPOT.getY(), WRECK_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.getInventory().clearContent();
            Bodies.store(player, Bodies.preset(BuiltinBodies.COLOSSUS));
            var replicator = com.voidreclaimer.replicator.ReplicatorData.EMPTY.withUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING);
            com.voidreclaimer.replicator.Replicator.store(player, replicator);
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            player.getInventory().setItem(2, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, ITEMS_TOO) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED, "not queued");
            player.hasChangedDimension();
            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(player.isDeadOrDying(), "still alive"))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aMainBodyWreckOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, WRECK_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " outboxes");
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.data(player).jobs().isEmpty(), "the job is in the queue as well as the wreck");
        helper.assertTrue(player.getInventory().isEmpty(), "the player has the items as well as the wreck");
        helper.assertTrue(Bodies.data(player).equals(Bodies.starter(com.voidreclaimer.body.IssuedParts.current(player))), "the player kept the body as well as the wreck");
        UUID id = state.outboxes().get(0).shell();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof BodyHost, "the wreck is lost"))
                .thenExecute(() -> {
                    BodyHost wreck = (BodyHost) space.getEntity(id);
                    helper.assertTrue(wreck.role() == HostRole.WRECK, "it came back as a " + wreck.role());
                    int ingots = 0;
                    int planks = 0;
                    int diamonds = 0;
                    for (int i = 0; i < wreck.items().size(); i++) {
                        var stack = net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), wreck.items().getCompound(i));
                        ingots += stack.is(net.minecraft.world.item.Items.IRON_INGOT) ? stack.getCount() : 0;
                        planks += stack.is(net.minecraft.world.item.Items.OAK_PLANKS) ? stack.getCount() : 0;
                        diamonds += stack.is(net.minecraft.world.item.Items.DIAMOND) ? stack.getCount() : 0;
                    }
                    helper.assertTrue(ingots == 3 && planks == 1, ingots + " ingots and " + planks + " planks, not 3 and 1");
                    helper.assertTrue(diamonds == 7, diamonds + " diamonds, not 7");
                    helper.assertTrue(wreck.items().size() > Bodies.data(wreck).sections().size(), "the sections are not in the wreck");
                    helper.succeed();
                });
    }

    private static com.voidreclaimer.railgun.RailgunFlight flightTo(ServerLevel space, BlockPos catcher) {
        return com.voidreclaimer.railgun.RailgunFlights.of(space).stream().filter(each -> each.link().catcher().pos().equals(catcher)).findFirst().orElse(null);
    }

    private static com.voidreclaimer.railgun.RailgunCatcherBlockEntity charged(ServerLevel space, BlockPos at) {
        space.setBlock(at, com.voidreclaimer.registry.ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
        var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getBlockEntity(at);
        catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
        return catcher;
    }

    private static void sendCrate(ServerLevel space, BlockPos catcher) {
        var stack = (net.minecraft.nbt.CompoundTag) new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9).save(space.registryAccess());
        var link = new com.voidreclaimer.railgun.SensorLink(net.minecraft.core.GlobalPos.of(space.dimension(), catcher), Vec3.atCenterOf(catcher));
        com.voidreclaimer.railgun.RailgunFlights.launch(space, java.util.List.of(stack), link, null, Vec3.ZERO, 1);
    }

    /** A level save right after a catch must not let the flight go: the Catcher's chunk can still be unwritten, and then the crate would be nowhere. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCaughtCrateOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, CATCH_SPOT, 1, () -> {
            charged(space, CATCH_SPOT);
            space.getChunkSource().save(true);
            sendCrate(space, CATCH_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, CATCH_SPOT) != null && flightTo(space, CATCH_SPOT).done(), "it hasn't arrived"))
                    .thenExecute(() -> {
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.LevelEvent.Save(space));
                        com.voidreclaimer.link.Links.saveLevelDataNow(space);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCaughtCrateOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(CATCH_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.succeedWhen(() -> {
            var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getChunk(CATCH_SPOT).getBlockEntity(CATCH_SPOT);
            helper.assertTrue(catcher != null && catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) == 9, "the Catcher came back with " + (catcher == null ? "nothing" : catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) + " diamonds"));
            space.setChunkForced(chunk.x, chunk.z, false);
        });
    }

    /** With the Catcher's chunk on the disk and the flight still on the list, the crate arrives again and must add nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCaughtCrateIsNotDoubledByACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, ONCE_SPOT, 1, () -> {
            charged(space, ONCE_SPOT);
            sendCrate(space, ONCE_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, ONCE_SPOT) != null && flightTo(space, ONCE_SPOT).done(), "it hasn't arrived"))
                    .thenExecute(() -> {
                        space.getChunkSource().save(true);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCaughtCrateIsNotDoubledByACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(ONCE_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flightTo(space, ONCE_SPOT) != null && flightTo(space, ONCE_SPOT).done(), "it hasn't arrived again"))
                .thenExecute(() -> {
                    var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getChunk(ONCE_SPOT).getBlockEntity(ONCE_SPOT);
                    helper.assertTrue(catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) == 9, "it holds " + catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) + " diamonds");
                    space.setChunkForced(chunk.x, chunk.z, false);
                })
                .thenSucceed();
    }

    /**
     * A crate that came down with no Catcher to take it arrives again after a save within its settling time, as every flight read back from the
     * disk does. A Catcher placed or powered since must not take it as well: the crate is there.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCameDownIsNotCaughtAgainBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, DOWN_SPOT, 1, () -> {
            space.setBlock(DOWN_SPOT, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            sendCrate(space, DOWN_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, DOWN_SPOT) != null && flightTo(space, DOWN_SPOT).done(), "it hasn't come down"))
                    .thenExecute(() -> {
                        var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(DOWN_SPOT).inflate(4.0));
                        helper.assertTrue(crates.size() == 1, "it came down as " + crates.size() + " crates");
                        // A powered Catcher there now, then everything on the disk: the flight's row reads back as on its way, so it arrives again.
                        charged(space, DOWN_SPOT);
                        space.save(null, true, false);
                        com.voidreclaimer.link.Links.saveLevelDataNow(space);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCameDownIsNotCaughtAgainAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(DOWN_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flightTo(space, DOWN_SPOT) != null && flightTo(space, DOWN_SPOT).done(), "it hasn't arrived again"))
                .thenExecute(() -> {
                    var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getChunk(DOWN_SPOT).getBlockEntity(DOWN_SPOT);
                    var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(DOWN_SPOT).inflate(4.0));
                    int caught = catcher == null ? -1 : catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND);
                    crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
                    space.setChunkForced(chunk.x, chunk.z, false);
                    helper.assertTrue(catcher != null, "the Catcher didn't come back");
                    helper.assertTrue(crates.size() == 1 && crates.get(0).load() == 1, "after the crash there are " + crates.size() + " crates");
                    helper.assertTrue(caught == 0, "the Catcher took it as well: " + caught + " diamonds");
                })
                .thenSucceed();
    }

    /**
     * A crate that came down beside a Catcher with too little charge (the Catcher is there, so it is no empty spot as above) is read back from the
     * disk as on its way, and the Catcher, charged since, must not take it as well: the crate is already there.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsChargedBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, BESIDE_SPOT, 1, () -> {
            space.setBlock(BESIDE_SPOT, com.voidreclaimer.registry.ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getBlockEntity(BESIDE_SPOT);
            helper.assertTrue(catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) == 0, "the Catcher is not empty to begin with");
            sendCrate(space, BESIDE_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, BESIDE_SPOT) != null && flightTo(space, BESIDE_SPOT).done(), "it hasn't come down"))
                    .thenExecute(() -> {
                        var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(BESIDE_SPOT).inflate(4.0));
                        helper.assertTrue(crates.size() == 1, "it came down as " + crates.size() + " crates");
                        helper.assertTrue(catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) == 0, "the Catcher with no charge took it");
                        // Charged now, then everything on the disk: the flight's row reads back as on its way, so it arrives again.
                        catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
                        space.save(null, true, false);
                        com.voidreclaimer.link.Links.saveLevelDataNow(space);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsChargedAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(BESIDE_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flightTo(space, BESIDE_SPOT) != null && flightTo(space, BESIDE_SPOT).done(), "it hasn't arrived again"))
                .thenExecute(() -> {
                    var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getChunk(BESIDE_SPOT).getBlockEntity(BESIDE_SPOT);
                    var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(BESIDE_SPOT).inflate(4.0));
                    int caught = catcher == null ? -1 : catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND);
                    boolean charged = catcher != null && catcher.energy().getEnergyStored() >= com.voidreclaimer.Config.RAILGUN_CATCH_FE.get();
                    crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
                    space.setChunkForced(chunk.x, chunk.z, false);
                    helper.assertTrue(catcher != null, "the Catcher didn't come back");
                    helper.assertTrue(charged, "the Catcher came back without its charge, so it could not have taken the crate anyway");
                    helper.assertTrue(crates.size() == 1 && crates.get(0).load() == 1, "after the crash there are " + crates.size() + " crates");
                    helper.assertTrue(caught == 0, "the Catcher took it as well: " + caught + " diamonds");
                })
                .thenSucceed();
    }

    /**
     * The same with a Catcher that is charged but full, the other way a Catcher cannot take a crate (its {@code fits} is false, where the pair
     * above has too little charge): the crate comes down beside it, and the Catcher, given room since, must not take it as well when a crash
     * brings the flight back.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCrashedBesideAFullCatcherIsNotCaughtOnceItHasRoomBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, FULL_SPOT, 1, () -> {
            var catcher = charged(space, FULL_SPOT);
            for (int slot = 0; slot < catcher.crate().getContainerSize(); slot++) {
                catcher.crate().setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
            }
            sendCrate(space, FULL_SPOT);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(flightTo(space, FULL_SPOT) != null && flightTo(space, FULL_SPOT).done(), "it hasn't come down"))
                    .thenExecute(() -> {
                        var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(FULL_SPOT).inflate(4.0));
                        helper.assertTrue(crates.size() == 1, "it came down as " + crates.size() + " crates");
                        helper.assertTrue(catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND) == 0, "the full Catcher took it");
                        // Room now, then everything on the disk: the flight's row reads back as on its way, so it arrives again.
                        catcher.crate().clearContent();
                        space.save(null, true, false);
                        com.voidreclaimer.link.Links.saveLevelDataNow(space);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThatCrashedBesideAFullCatcherIsNotCaughtOnceItHasRoomAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(FULL_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flightTo(space, FULL_SPOT) != null && flightTo(space, FULL_SPOT).done(), "it hasn't arrived again"))
                .thenExecute(() -> {
                    var catcher = (com.voidreclaimer.railgun.RailgunCatcherBlockEntity) space.getChunk(FULL_SPOT).getBlockEntity(FULL_SPOT);
                    var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(FULL_SPOT).inflate(4.0));
                    int caught = catcher == null ? -1 : catcher.crate().countItem(net.minecraft.world.item.Items.DIAMOND);
                    boolean charged = catcher != null && catcher.energy().getEnergyStored() >= com.voidreclaimer.Config.RAILGUN_CATCH_FE.get();
                    boolean room = catcher != null && catcher.crate().countItem(net.minecraft.world.item.Items.COBBLESTONE) == 0;
                    crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
                    space.setChunkForced(chunk.x, chunk.z, false);
                    helper.assertTrue(catcher != null, "the Catcher didn't come back");
                    helper.assertTrue(charged, "the Catcher came back without its charge, so it could not have taken the crate anyway");
                    helper.assertTrue(room, "the Catcher came back still full, so it could not have taken the crate anyway");
                    helper.assertTrue(crates.size() == 1 && crates.get(0).load() == 1, "after the crash there are " + crates.size() + " crates");
                    helper.assertTrue(caught == 0, "the Catcher took it as well: " + caught + " diamonds");
                })
                .thenSucceed();
    }

    /** Taking an end away empties the chunk at once, and a crate reaches the disk only at a save: the flight has to carry it until then. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSpilledCrateOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, SPILL_SPOT, 1, () -> {
            var catcher = charged(space, SPILL_SPOT);
            catcher.crate().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9));
            space.destroyBlock(SPILL_SPOT, false);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(SPILL_SPOT).inflate(4.0)).isEmpty(), "no crate"))
                    .thenExecute(() -> {
                        space.getChunkSource().save(true);
                        RestartTests.crash();
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSpilledCrateOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(SPILL_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.succeedWhen(() -> {
            var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(SPILL_SPOT).inflate(4.0));
            helper.assertTrue(crates.size() == 1 && crates.get(0).load() == 1, "after the crash there are " + crates.size() + " crates");
            crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
            space.setChunkForced(chunk.x, chunk.z, false);
        });
    }

    /** A crate leaves the railgun's chunk for the level's list, and that chunk can reach the disk first: the flight has to be there before it. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateInFlightOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RAILGUN_SPOT, 1, () -> {
            space.setBlock(RAILGUN_SPOT, com.voidreclaimer.registry.ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) space.getBlockEntity(RAILGUN_SPOT);
            gun.crate().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 9));
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.setTarget(new com.voidreclaimer.railgun.SensorLink(net.minecraft.core.GlobalPos.of(space.dimension(), RAILGUN_TARGET), Vec3.atCenterOf(RAILGUN_TARGET)), PROBE_OWNER);
            RestartTests.saveLevelData(space);
            String answer = gun.fire();
            helper.assertTrue(answer == null, "it answered " + answer);
            space.getChunkSource().save(true);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCrateInFlightOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) space.getChunk(RAILGUN_SPOT).getBlockEntity(RAILGUN_SPOT);
        helper.assertTrue(gun != null && gun.load() == 0, "the railgun's chunk wasn't the one that saved: " + gun);
        var flights = com.voidreclaimer.railgun.RailgunFlights.of(space).stream().filter(each -> each.link().catcher().pos().equals(RAILGUN_TARGET)).toList();
        helper.assertTrue(flights.size() == 1 && flights.get(0).stacks().size() == 1, "the crate came back as " + flights);
        com.voidreclaimer.railgun.RailgunFlights.forget(space, flights.get(0).id());
        helper.succeed();
    }

    /** The launcher's chunk can reach the disk by unloading long before an autosave writes the level's list: the flight must be there first. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShotOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, SHOT_SPOT, 1, () -> {
            space.setBlock(SHOT_SPOT, com.voidreclaimer.registry.ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            var launcher = (com.voidreclaimer.probe.ProbeLauncherBlockEntity) space.getBlockEntity(SHOT_SPOT);
            launcher.payload().setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()));
            launcher.casings().setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.PROBE_CASING.get()));
            launcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            launcher.setSpeed(com.voidreclaimer.Config.PROBE_MIN_RPM.get());
            launcher.setTarget(SHOT_TARGET);
            RestartTests.saveLevelData(space);
            String answer = launcher.fire(PROBE_OWNER);
            helper.assertTrue(answer == null, "it answered " + answer);
            space.getChunkSource().save(true);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aShotOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var launcher = (com.voidreclaimer.probe.ProbeLauncherBlockEntity) space.getChunk(SHOT_SPOT).getBlockEntity(SHOT_SPOT);
        helper.assertTrue(launcher != null && launcher.payload().getStackInSlot(0).isEmpty(), "the launcher's chunk wasn't the one that saved: " + launcher);
        var flights = com.voidreclaimer.probe.ProbeFlights.of(space).stream().filter(each -> each.target().equals(SHOT_TARGET)).toList();
        helper.assertTrue(flights.size() == 1 && !flights.get(0).delivered(), "the shot came back as " + flights);
        com.voidreclaimer.probe.ProbeFlights.forget(space, SHOT_TARGET);
        helper.succeed();
    }

    private static final BlockPos RELAY_LAUNCH_SPOT = new BlockPos(215_000, 300, 8);
    private static final net.minecraft.core.GlobalPos RELAY_RAILGUN = net.minecraft.core.GlobalPos.of(com.voidreclaimer.space.ModDimensions.DEEP_SPACE, new BlockPos(215_000, 300, 40));
    private static final net.minecraft.core.GlobalPos RELAY_CATCHER = net.minecraft.core.GlobalPos.of(com.voidreclaimer.earth.RuinedEarth.DIMENSION, new BlockPos(215_000, 70, 8));

    /**
     * A Launch Complex's chunk can reach the disk long before an autosave writes the level's data: a Cargo Relay that has left the
     * controller must be in the list by then, or it is lost for good.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCargoRelayOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RELAY_LAUNCH_SPOT, 2, () -> {
            var facing = net.minecraft.core.Direction.SOUTH;
            for (BlockPos cell : com.voidreclaimer.launch.LaunchPad.interior(RELAY_LAUNCH_SPOT, facing)) {
                space.setBlock(cell, Blocks.AIR.defaultBlockState(), 3);
            }
            for (BlockPos cell : com.voidreclaimer.launch.LaunchPad.ring(RELAY_LAUNCH_SPOT, facing)) {
                space.setBlock(cell, ModBlocks.SCAFFOLD.get().defaultBlockState(), 3);
            }
            space.setBlock(RELAY_LAUNCH_SPOT, ModBlocks.LAUNCH_CONTROLLER.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing), 3);
            var controller = (com.voidreclaimer.launch.LaunchControllerBlockEntity) space.getBlockEntity(RELAY_LAUNCH_SPOT);
            helper.assertTrue(com.voidreclaimer.launch.LaunchComplex.assemble(controller) == com.voidreclaimer.launch.LaunchComplex.Result.ASSEMBLED, "the complex didn't assemble");
            com.voidreclaimer.railgun.CargoRelays.of(space.getServer()).stream().filter(row -> row.links(RELAY_RAILGUN, RELAY_CATCHER))
                    .forEach(row -> com.voidreclaimer.railgun.CargoRelays.forget(space.getServer(), row.id()));
            var relay = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CARGO_RELAY.get());
            relay.set(com.voidreclaimer.registry.ModDataComponents.CARGO_RELAY_LINK.get(), com.voidreclaimer.railgun.CargoRelayLink.NONE.withRailgun(RELAY_RAILGUN).withCatcher(RELAY_CATCHER));
            helper.assertTrue(controller.items().insertItem(0, relay, false).isEmpty(), "the relay was refused");
            RestartTests.saveLevelData(space);
            for (int tick = 0; tick < com.voidreclaimer.Config.MASS_DRIVER_FAST_TICKS.get() + 20 && controller.launches() == 0; tick++) {
                controller.setSpeed(com.voidreclaimer.Config.MASS_DRIVER_FAST_RPM.get());
                controller.tick();
            }
            helper.assertTrue(controller.launches() == 1, "the relay never launched");
            space.getChunkSource().save(true);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCargoRelayOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var controller = (com.voidreclaimer.launch.LaunchControllerBlockEntity) space.getChunk(RELAY_LAUNCH_SPOT).getBlockEntity(RELAY_LAUNCH_SPOT);
        helper.assertTrue(controller != null && controller.firstPayloadSlot() < 0 && controller.launches() == 1, "the controller's chunk wasn't the one that saved: " + controller);
        var rows = com.voidreclaimer.railgun.CargoRelays.of(space.getServer()).stream().filter(row -> row.links(RELAY_RAILGUN, RELAY_CATCHER)).toList();
        helper.assertTrue(rows.size() == 1, "the relay came back as " + rows);
        helper.assertTrue(rows.get(0).lifeLeft() == com.voidreclaimer.railgun.CargoRelay.lifeAtLaunch(com.voidreclaimer.Config.RAILGUN_RELAY_LIFE_TICKS.get())
                // Not against the game time now: a crash takes the clock back to level.dat's last save, so it can stand before the launch.
                && rows.get(0).launchedAt() > 0L, "it came back as " + rows.get(0));
        com.voidreclaimer.railgun.CargoRelays.forget(space.getServer(), rows.get(0).id());
        com.voidreclaimer.launch.LaunchComplex.disassemble(controller);
        helper.succeed();
    }

    /**
     * A crate fired through a Cargo Relay leaves the railgun's chunk for the list of the Catcher's world, the other world, and the gun's chunk
     * can reach the disk first: the flight has to be in that list, on the disk, before it (railgun-cross-dimension).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateThroughARelayOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RELAYED_GUN_SPOT, 1, () -> {
            var server = space.getServer();
            var gunPos = net.minecraft.core.GlobalPos.of(space.dimension(), RELAYED_GUN_SPOT);
            var catcherPos = net.minecraft.core.GlobalPos.of(com.voidreclaimer.earth.RuinedEarth.DIMENSION, RELAYED_CATCHER_SPOT);
            com.voidreclaimer.railgun.CargoRelays.of(server).stream().filter(row -> row.links(gunPos, catcherPos))
                    .forEach(row -> com.voidreclaimer.railgun.CargoRelays.forget(server, row.id()));
            com.voidreclaimer.railgun.CargoRelays.launch(server, gunPos, catcherPos).orElseThrow();
            space.setBlock(RELAYED_GUN_SPOT, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) space.getBlockEntity(RELAYED_GUN_SPOT);
            gun.crate().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 7));
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.setTarget(new com.voidreclaimer.railgun.SensorLink(catcherPos, Vec3.atCenterOf(RELAYED_CATCHER_SPOT)), PROBE_OWNER);
            RestartTests.saveLevelData(server.getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION));
            String answer = gun.fire();
            helper.assertTrue(answer == null, "it answered " + answer);
            space.getChunkSource().save(true);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aCrateThroughARelayOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = space.getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        var gun = (com.voidreclaimer.railgun.CargoRailgunBlockEntity) space.getChunk(RELAYED_GUN_SPOT).getBlockEntity(RELAYED_GUN_SPOT);
        helper.assertTrue(gun != null && gun.load() == 0, "the railgun's chunk wasn't the one that saved: " + gun);
        var relay = gun.relay().orElse(null);
        var flights = com.voidreclaimer.railgun.RailgunFlights.of(earth).stream().filter(each -> each.link().catcher().pos().equals(RELAYED_CATCHER_SPOT)).toList();
        helper.assertTrue(relay != null && flights.size() == 1 && flights.get(0).stacks().size() == 1 && flights.get(0).relay().equals(java.util.Optional.of(relay.id())),
                "the crate came back as " + flights + " through " + relay);
        com.voidreclaimer.railgun.RailgunFlights.forget(earth, flights.get(0).id());
        com.voidreclaimer.railgun.CargoRelays.forget(space.getServer(), relay.id());
        space.setBlock(RELAYED_GUN_SPOT, Blocks.AIR.defaultBlockState(), 3);
        helper.succeed();
    }

    /**
     * A crate whose relay failed comes out in deep space while its flight is in Earth's list. The relay wears out as it does in play
     * ({@code CargoRelays.wear}), and only the crate's chunk reaches the disk, by unloading, before the crash: Earth's list, which ended the
     * flight, is not written, so the flight comes back on its way. It must find the relay failed, and the crate already there, not make a
     * second; a relay read back as live would let it arrive on Earth as well (the review of relay-wear).
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void aCrateLostWithItsRelayIsNotDoubledByACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = space.getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(LOST_GUN_SPOT);
        TestAreas.inEntityTickingArea(helper, LOST_GUN_SPOT, 1, () -> {
            var server = space.getServer();
            var gunPos = net.minecraft.core.GlobalPos.of(space.dimension(), LOST_GUN_SPOT);
            var catcherPos = net.minecraft.core.GlobalPos.of(earth.dimension(), LOST_CATCHER_SPOT);
            var relay = com.voidreclaimer.railgun.CargoRelays.launch(server, gunPos, catcherPos).orElseThrow();
            var stack = (net.minecraft.nbt.CompoundTag) new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 11).save(space.registryAccess());
            com.voidreclaimer.railgun.RailgunFlights.launch(earth, java.util.List.of(stack), new com.voidreclaimer.railgun.SensorLink(catcherPos, Vec3.atCenterOf(LOST_CATCHER_SPOT)),
                    null, Vec3.atCenterOf(LOST_GUN_SPOT), 600, relay.id());
            helper.assertTrue(relay.lifeLeft() > 0L, "the relay was launched with no life to wear: " + relay);
            com.voidreclaimer.railgun.CargoRelays.wear(server, relay.lifeLeft());
            // Then let the crate's chunk go, as when the player is on Earth: the unload writes the crate, and nothing else is saved.
            RestartTests.unloadOnly(helper, helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(lostTo(earth) != null && lostTo(earth).done(), "it hasn't come out")), space, chunk)
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateLostWithItsRelayIsNotDoubledByACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = space.getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        var server = space.getServer();
        var gunPos = net.minecraft.core.GlobalPos.of(space.dimension(), LOST_GUN_SPOT);
        var catcherPos = net.minecraft.core.GlobalPos.of(earth.dimension(), LOST_CATCHER_SPOT);
        var relays = com.voidreclaimer.railgun.CargoRelays.of(server).stream().filter(row -> row.links(gunPos, catcherPos)).toList();
        relays.forEach(row -> com.voidreclaimer.railgun.CargoRelays.forget(server, row.id()));
        helper.assertTrue(relays.size() == 1 && !relays.get(0).live(), "the relay came back as " + relays + ": its failure wasn't on the disk with the crate");
        // It may already have ended again by now: the server ticks before the test starts.
        helper.assertTrue(lostTo(earth) != null, "the flight didn't come back");
        UUID id = lostTo(earth).id();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(lostTo(earth) != null && lostTo(earth).done(), "it hasn't come out again"))
                .thenExecute(() -> {
                    var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(LOST_GUN_SPOT).inflate(40.0));
                    helper.assertTrue(crates.size() == 1 && crates.get(0).getUUID().equals(id), "deep space holds " + crates);
                    crates.forEach(com.voidreclaimer.railgun.CargoCrate::discard);
                    com.voidreclaimer.railgun.RailgunFlights.forget(earth, id);
                })
                .thenSucceed();
    }

    @javax.annotation.Nullable
    private static com.voidreclaimer.railgun.RailgunFlight lostTo(ServerLevel earth) {
        return com.voidreclaimer.railgun.RailgunFlights.of(earth).stream().filter(each -> each.link().catcher().pos().equals(LOST_CATCHER_SPOT)).findFirst().orElse(null);
    }

    private static void landAShell(GameTestHelper helper, BlockPos target, java.util.function.Consumer<net.minecraft.gametest.framework.GameTestSequence> then) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, LANDED_OWNER);
        player.setData(ModAttachments.LINK, LinkState.NONE);
        com.voidreclaimer.probe.ProbeFlights.forget(space, target);
        com.voidreclaimer.probe.ProbeFlights.launch(space, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()), target, LANDED_OWNER, 1);
        var steps = helper.startSequence();
        steps.thenWaitUntil(() -> helper.assertTrue(com.voidreclaimer.probe.ProbeFlights.of(space).stream().anyMatch(each -> each.target().equals(target) && each.delivered()), "it hasn't landed"));
        then.accept(steps);
    }

    /** After a crash there is one shell where it landed, whichever copy came back. */
    private static void oneShellAt(GameTestHelper helper, BlockPos target) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, LANDED_OWNER);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(target);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.isPositionEntityTicking(target), "its chunk isn't up"))
                .thenExecuteAfter(LOOK_TICKS, () -> {
                    var shells = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(target).inflate(12.0));
                    helper.assertTrue(shells.size() == 1, "after the crash there are " + shells.size() + " shells");
                    helper.assertTrue(com.voidreclaimer.probe.ProbeFlights.of(space).stream().noneMatch(each -> each.target().equals(target) && !each.delivered()), "it would land again");
                    shells.forEach(BodyHost::discard);
                    com.voidreclaimer.probe.ProbeFlights.forget(space, target);
                    space.setChunkForced(chunk.x, chunk.z, false);
                    TestPlayers.remove(player);
                })
                .thenSucceed();
    }

    /** The shell's chunk unloads a minute after it lands, well before an autosave: if the flight stayed as it was on the disk it would land a second shell. */
    @GameTest(template = "empty", timeoutTicks = 800)
    public static void aLandedShellIsNotDoubledByACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(DOUBLED_TARGET);
        landAShell(helper, DOUBLED_TARGET, steps -> steps
                .thenExecute(() -> com.voidreclaimer.probe.ProbeFlights.hurry(space))
                .thenWaitUntil(() -> helper.assertFalse(space.getChunkSource().hasChunk(chunk.x, chunk.z), "its chunk is still loaded"))
                .thenIdle(40)
                .thenExecute(RestartTests::crash)
                .thenSucceed());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLandedShellIsNotDoubledByACrashAfterRestart(GameTestHelper helper) {
        oneShellAt(helper, DOUBLED_TARGET);
    }

    /** Crashed before its chunk reached the disk, a landed shell lives only in its outbox, and comes back from there. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aLandedShellOutlivesACrashBeforeRestart(GameTestHelper helper) {
        landAShell(helper, LOST_TARGET, steps -> steps.thenExecute(RestartTests::crash).thenSucceed());
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aLandedShellOutlivesACrashAfterRestart(GameTestHelper helper) {
        oneShellAt(helper, LOST_TARGET);
    }

    /** A probe in flight is saved with its level, and carries on where it was after a restart. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aProbeOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.probe.ProbeFlights.forget(space, PROBE_TARGET);
        com.voidreclaimer.probe.ProbeFlights.launch(space, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()), PROBE_TARGET, PROBE_OWNER, PROBE_TICKS);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aProbeOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var flight = com.voidreclaimer.probe.ProbeFlights.of(space).stream().filter(each -> each.target().equals(PROBE_TARGET)).findFirst().orElse(null);
        helper.assertTrue(flight != null, "the flight is gone");
        helper.assertTrue(flight.payload().is(com.voidreclaimer.registry.ModItems.DRONE_SHELL.get()) && flight.owner().filter(PROBE_OWNER::equals).isPresent(), "it came back as " + flight);
        helper.assertTrue(flight.landsAt() > space.getGameTime(), "it lands at " + flight.landsAt() + ", now " + space.getGameTime());
        com.voidreclaimer.probe.ProbeFlights.hurry(space);
        helper.succeedWhen(() -> {
            var shells = space.getEntitiesOfClass(BodyHost.class, new net.minecraft.world.phys.AABB(PROBE_TARGET).inflate(8.0));
            helper.assertFalse(shells.isEmpty(), "no shell landed");
            helper.assertTrue(PROBE_OWNER.equals(shells.get(0).owner()), "it landed for " + shells.get(0).owner());
            shells.get(0).discard();
            com.voidreclaimer.probe.ProbeFlights.forget(space, PROBE_TARGET);
        });
    }

    /** A shell dies with a job running, and the server dies before the wreck reaches the disk: the items must be somewhere, once. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellsQueuedItemsOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, QUEUE_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, QUEUE_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, QUEUE_SPOT.getX() + 0.5, QUEUE_SPOT.getY(), QUEUE_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
            player.getInventory().clearContent();
            var replicator = com.voidreclaimer.replicator.ReplicatorData.EMPTY.withUnlocked(com.voidreclaimer.replicator.Milestones.AWAKENING);
            com.voidreclaimer.replicator.Replicator.store(player, replicator);
            player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.of(10, 0, 0, 0));
            player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 3));
            player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 1));
            helper.assertTrue(com.voidreclaimer.replicator.Replicator.queue(player, ITEMS_TOO) == com.voidreclaimer.replicator.ReplicatorLogic.QueueResult.QUEUED, "not queued");
            // Vanilla leaves a player invulnerable until the client says it has changed dimension, and a test player never says so.
            player.hasChangedDimension();
            player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertFalse(Links.state(player).linked(), "still in the shell"))
                    .thenExecute(RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aShellsQueuedItemsOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, QUEUE_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.outboxes().size() == 1, "the player file holds " + state.outboxes().size() + " outboxes");
        helper.assertTrue(com.voidreclaimer.replicator.Replicator.data(player).jobs().isEmpty(), "the job is in the queue as well as the shell");
        UUID id = state.outboxes().get(0).shell();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getEntity(id) instanceof BodyHost, "the shell is lost"))
                .thenExecute(() -> {
                    BodyHost shell = (BodyHost) space.getEntity(id);
                    helper.assertTrue(shell.role() == HostRole.WRECK, "it came back as a " + shell.role());
                    int ingots = 0;
                    for (int i = 0; i < shell.items().size(); i++) {
                        var stack = net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), shell.items().getCompound(i));
                        ingots += stack.is(net.minecraft.world.item.Items.IRON_INGOT) ? stack.getCount() : 0;
                    }
                    helper.assertTrue(ingots == 3, "the wreck holds " + ingots + " of 3 ingots");
                    shell.discard();
                    player.setData(ModAttachments.LINK, LinkState.NONE);
                    TestPlayers.remove(player);
                    helper.succeed();
                });
    }

    private static final UUID CLASH_SHELL = new UUID(0x7E57L, 0xC1A5L);
    private static final BlockPos CLASH_OLD = new BlockPos(262_000, 80, 0);
    private static final BlockPos CLASH_NEW = new BlockPos(262_400, 80, 0);

    private static long chunk(BlockPos pos) {
        return ChunkPos.asLong(pos);
    }

    private static void force(ServerLevel level, BlockPos pos, boolean forced) {
        level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, forced);
    }

    private static String found(ServerLevel level) {
        return level.getEntity(CLASH_SHELL) instanceof BodyHost shell ? "link number " + shell.epoch() + " at " + shell.blockPosition() : "nothing";
    }

    private static LinkState.Place place(ServerLevel level, BlockPos pos) {
        return new LinkState.Place(level.dimension(), Vec3.atCenterOf(pos), 0f, 0f);
    }

    /**
     * Two real copies on disk in two chunks, as a crash leaves them: link number 4 is written, its chunk unloads, and link number 5
     * goes into another chunk. The owner stays away, so only the clash itself can decide.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aNewerShellWinsAClashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, CLASH_OLD, 1, () -> {
            force(space, CLASH_NEW, true);
            BodyHost pattern = BodyHost.spawn(space, Vec3.atCenterOf(CLASH_OLD), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), null);
            BodySnapshot body = BodySnapshot.of(pattern);
            pattern.discard();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(space.areEntitiesLoaded(chunk(CLASH_NEW)), "the new copy's chunk has not loaded"))
                    .thenExecute(() -> {
                        // A failed run leaves a copy behind, and the fix under test would let it push out the one written here.
                        BodyHost.restore(space, place(space, CLASH_OLD), CLASH_SHELL, 4L, body, null).orElseThrow();
                        space.save(null, true, false);
                        force(space, CLASH_OLD, false);
                    })
                    .thenWaitUntil(() -> helper.assertFalse(space.areEntitiesLoaded(chunk(CLASH_OLD)), "the old copy's chunk has not unloaded"))
                    .thenExecute(() -> {
                        BodyHost.restore(space, place(space, CLASH_NEW), CLASH_SHELL, 5L, body, null).orElseThrow();
                        // Forced chunks are saved too, and the second server has to choose which copy loads first.
                        force(space, CLASH_NEW, false);
                        space.save(null, true, false);
                        helper.succeed();
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void aNewerShellWinsAClashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        force(space, CLASH_OLD, true);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.areEntitiesLoaded(chunk(CLASH_OLD)), "the old copy's chunk has not loaded"))
                .thenExecute(() -> {
                    helper.assertTrue(space.getEntity(CLASH_SHELL) instanceof BodyHost old && old.epoch() == 4L, "expected link number 4 to clash with, found " + found(space));
                    force(space, CLASH_NEW, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(space.areEntitiesLoaded(chunk(CLASH_NEW)), "the new copy's chunk has not loaded"))
                .thenExecute(() -> {
                    helper.assertTrue(space.getEntity(CLASH_SHELL) instanceof BodyHost shell && shell.epoch() == 5L, "the newer copy was refused, found " + found(space));
                    space.getEntity(CLASH_SHELL).discard();
                    force(space, CLASH_OLD, false);
                    force(space, CLASH_NEW, false);
                    helper.succeed();
                });
    }

    private static final UUID RECOVERY_PLAYER = new UUID(0x7E57L, 0xB0B4L);
    private static final UUID RECOVERY_SHELL = new UUID(0x7E57L, 0xC1A6L);
    private static final BlockPos RECOVERY_SPOT = new BlockPos(262_800, 80, 0);
    private static final BlockPos RECOVERY_NEWER = new BlockPos(263_200, 80, 0);

    /** What a crash leaves, on disk for real: a copy with link number 4, and a list that says 5 at a place where nothing stands. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void anOldCopyIsRecoveredBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, RECOVERY_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, RECOVERY_PLAYER);
            BodyHost pattern = BodyHost.spawn(space, Vec3.atCenterOf(RECOVERY_SPOT), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), null);
            BodySnapshot body = BodySnapshot.of(pattern);
            pattern.discard();
            BodyHost.restore(space, place(space, RECOVERY_SPOT), RECOVERY_SHELL, 4L, body, player.getUUID()).orElseThrow();
            player.setData(ModAttachments.LINK, LinkState.NONE.withKnown(new LinkState.KnownShell(RECOVERY_SHELL, 5L, place(space, RECOVERY_NEWER), false, false)));
            space.save(null, true, false);
            player.server.getPlayerList().saveAll();
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void anOldCopyIsRecoveredAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, RECOVERY_PLAYER);
        TestAreas.inEntityTickingArea(helper, RECOVERY_SPOT, 1, () -> {
            AtomicReference<ShellRecovery.Result> ended = new AtomicReference<>();
            AtomicReference<Links.Result> picked = new AtomicReference<>();
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).known(RECOVERY_SHELL).orElseThrow().oldCopy().isPresent(), "the old copy did not report in"))
                    .thenExecute(() -> ShellReach.request(player, RECOVERY_SHELL, 200, picked::set))
                    .thenWaitUntil(() -> helper.assertTrue(picked.get() != null, "the pick did not end"))
                    .thenExecute(() -> helper.assertTrue(picked.get() == Links.Result.NOT_FOUND, "the pick ended " + picked.get()))
                    .thenWaitUntil(() -> helper.assertTrue(Links.state(player).known(RECOVERY_SHELL).orElseThrow().recoverable(), "the picker would not offer it"))
                    .thenExecute(() -> ShellRecovery.request(player, RECOVERY_SHELL, ended::set))
                    .thenWaitUntil(() -> helper.assertTrue(ended.get() != null, "no answer"))
                    .thenExecute(() -> {
                        helper.assertTrue(ended.get() == ShellRecovery.Result.RECOVERED, "ended " + ended.get());
                        helper.assertTrue(space.getEntity(RECOVERY_SHELL) instanceof BodyHost shell && shell.epoch() == 6L, "the copy is not the shell");
                        helper.assertTrue(Links.link(player, (BodyHost) space.getEntity(RECOVERY_SHELL)) == Links.Result.LINKED, "no link to the recovered shell");
                        helper.assertTrue(Links.wake(player) == Links.Result.WOKEN, "no wake");
                        space.getEntity(RECOVERY_SHELL).discard();
                        player.setData(ModAttachments.LINK, LinkState.NONE);
                        TestPlayers.remove(player);
                        helper.succeed();
                    });
        });
    }

    private static final UUID STALE_PLAYER = new UUID(0x7E57L, 0xB0B3L);
    private static final BlockPos STALE_SPOT = new BlockPos(75_900, 80, 0);

    /** The chunk reaches the disk with the shell in it, and the crash comes after the link: that copy must not walk again. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOldShellGoesAfterACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, STALE_SPOT, 1, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, STALE_PLAYER);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            player.teleportTo(space, STALE_SPOT.getX() + 0.5, STALE_SPOT.getY(), STALE_SPOT.getZ() + 0.5, 0f, 0f);
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            BodyHost shell = BodyHost.spawn(space, player.position().add(0.0, 0.0, 4.0), HostRole.SHELL, Bodies.preset(BuiltinBodies.DRONE), player.getUUID());
            helper.runAfterDelay(5, () -> {
                space.save(null, true, false);
                helper.assertTrue(Links.link(player, shell) == Links.Result.LINKED, "no link");
                RestartTests.crash();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anOldShellGoesAfterACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerPlayer player = TestPlayers.joinAs(helper, STALE_PLAYER);
        LinkState state = Links.state(player);
        helper.assertTrue(state.linked(), "the player file does not know about the link");
        UUID id = state.link().orElseThrow().shell();
        // Waits for the chunk's entities to load and then past the shell's own check, which runs once a second.
        TestAreas.inEntityTickingArea(helper, STALE_SPOT, 1, () -> helper.runAfterDelay(60, () -> {
            helper.assertTrue(space.getEntity(id) == null, "the old copy of the shell came back");
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        }));
    }

    private static final BlockPos FABRICATOR_SPOT = new BlockPos(214_200, 300, 8);
    private static final UUID FABRICATOR_PLAYER = new UUID(0xFAB1L, 0xCA7EL);

    /**
     * A Fabricator job's payment, through a crash, beside a vanilla chest given its items the same way: the planks leave the body into
     * the job and the chest; the chunk is saved (as when the player flies off and it unloads) but the player isn't, and the game
     * crashes. Then both copies come back, for the chest as for the Fabricator: the game's own window, which the owner accepted as the
     * Fabricator's (2026-11-04, "your best calls"). What this guards: a payment is never lost, and the Fabricator is never worse than a
     * chest.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorJobSurvivesACrashLikeAChestBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, FABRICATOR_SPOT, 1, () -> {
            space.setBlock(FABRICATOR_SPOT, com.voidreclaimer.registry.ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            var fabricator = (com.voidreclaimer.fabricator.FabricatorBlockEntity) space.getBlockEntity(FABRICATOR_SPOT);
            ServerPlayer player = TestPlayers.joinAs(helper, FABRICATOR_PLAYER);
            player.teleportTo(space, FABRICATOR_SPOT.getX() + 0.5, FABRICATOR_SPOT.getY() + 2, FABRICATOR_SPOT.getZ() + 0.5, 0f, 0f);
            player.getInventory().clearContent();
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 2));
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BIRCH_PLANKS, 2));
            player.server.getPlayerList().saveAll();
            var result = com.voidreclaimer.fabricator.Fabricator.queue(player, fabricator, net.minecraft.resources.ResourceLocation.withDefaultNamespace("stick"));
            helper.assertTrue(result == com.voidreclaimer.fabricator.FabricatorRules.Result.QUEUED, "the job: " + result);
            // Beside it, a vanilla chest the birch planks go into the same way, to compare: the game's own containers share the window.
            space.setBlock(FABRICATOR_SPOT.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 3);
            var chest = (net.minecraft.world.Container) space.getBlockEntity(FABRICATOR_SPOT.east());
            int birch = player.getInventory().findSlotMatchingItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BIRCH_PLANKS));
            chest.setItem(0, player.getInventory().removeItemNoUpdate(birch));
            space.getChunkSource().save(true);
            RestartTests.crash();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorJobSurvivesACrashLikeAChestAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var chunk = new net.minecraft.world.level.ChunkPos(FABRICATOR_SPOT);
        space.setChunkForced(chunk.x, chunk.z, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.joinAs(helper, FABRICATOR_PLAYER);
            int carried = player.getInventory().countItem(net.minecraft.world.item.Items.OAK_PLANKS);
            int queued = space.getBlockEntity(FABRICATOR_SPOT) instanceof com.voidreclaimer.fabricator.FabricatorBlockEntity fabricator
                    ? fabricator.jobs().stream().flatMap(job -> job.paid().stream()).filter(stack -> stack.is(net.minecraft.world.item.Items.OAK_PLANKS))
                            .mapToInt(net.minecraft.world.item.ItemStack::getCount).sum() : -1;
            int birchCarried = player.getInventory().countItem(net.minecraft.world.item.Items.BIRCH_PLANKS);
            int birchChest = space.getBlockEntity(FABRICATOR_SPOT.east()) instanceof net.minecraft.world.Container chest ? chest.countItem(net.minecraft.world.item.Items.BIRCH_PLANKS) : -1;
            TestPlayers.remove(player);
            space.setChunkForced(chunk.x, chunk.z, false);
            String seen = "after the crash: " + carried + " planks carried and " + queued + " in the job; a chest beside it: " + birchCarried
                    + " carried and " + birchChest + " in the chest";
            helper.assertTrue(carried + queued >= 2, "a crash lost a Fabricator payment, " + seen);
            helper.assertTrue(carried + queued == birchCarried + birchChest, "the Fabricator came back unlike a chest, " + seen);
            helper.succeed();
        });
    }

    /**
     * A found black hole is saved with its level (black holes Phase 3): found before a restart, it is found after it, and every player of
     * the level is told of it. Its row is written and saved first, as one met before Phase 3 was, so the finding alone must mark the data
     * to be saved again. A black hole eleven regions east of spawn, which no other test uses.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFoundBlackHoleOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 11);
        helper.assertTrue(hole != null, "no black hole eleven regions east of spawn");
        com.voidreclaimer.blackhole.BlackHoles.forget(space, hole.spot());
        com.voidreclaimer.blackhole.BlackHoles.remember(space, hole);
        // Written to disk, so nothing is waiting to be saved but what the finding marks.
        RestartTests.saveLevelData(space);
        helper.assertTrue(com.voidreclaimer.blackhole.BlackHoles.find(space, hole, com.voidreclaimer.api.event.BlackHoleFoundEvent.COMMAND, null), "it was found already");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aFoundBlackHoleOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = BlackHoleKnownGameTests.eastOfSpawn(space, 11);
        helper.assertTrue(hole != null, "no black hole eleven regions east of spawn");
        boolean found = com.voidreclaimer.blackhole.BlackHoles.found(space, hole.spot());
        boolean told = BlackHoleKnownGameTests.has(com.voidreclaimer.blackhole.BlackHoleWatch.known(space), hole);
        com.voidreclaimer.blackhole.BlackHoles.forget(space, hole.spot());
        helper.assertTrue(found, "the black hole found before the restart is not found after it");
        helper.assertTrue(told, "the level's players are not told of the black hole found before the restart");
        helper.succeed();
    }

    private static final UUID AWAY_LOST_PLAYER = new UUID(0xA11A1L, 0xA11A1L);
    private static final UUID AWAY_GUEST = new UUID(0xA11A2L, 0xA11A2L);
    private static final BlockPos AWAY_GUEST_SPOT = new BlockPos(520_000, 200, 0);
    private static final String AWAY_GUEST_VESSEL = "vr_test_away_restart";

    /** The black hole nearest spawn, which the lost line below names. */
    private static com.voidreclaimer.blackhole.BlackHoles.Hole awayHole(GameTestHelper helper, ServerLevel space) {
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHoles.nearest(space,
                new Vec3(com.voidreclaimer.Config.SPAWN_X.get() + 0.5, com.voidreclaimer.Config.SPAWN_Y.get(), com.voidreclaimer.Config.SPAWN_Z.get() + 0.5), 3);
        helper.assertTrue(hole != null, "no black hole within three regions of spawn");
        return hole;
    }

    /**
     * The LAN guests' ledger (black holes Phase 5, {@code blackhole/CrewAway}) is saved with the overworld: a player who logged out aboard
     * a vessel a black hole then took, whose line is marked lost before a clean stop, is taken at their first login after the restart, by
     * that black hole, and the line ends. The player logs out first, so the restart finds their file; the vessel is a made-up id, so it is
     * never loaded after all.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aVesselLostWhileItsCrewWasAwayOutlivesARestartBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.server.MinecraftServer server = space.getServer();
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = awayHole(helper, space);
        ServerPlayer player = TestPlayers.joinAs(helper, AWAY_LOST_PLAYER, "vr_test_away_lost");
        // Into deep space first, where black holes are: the take outside it only ends the line.
        player.teleportTo(space, AWAY_GUEST_SPOT.getX() + 500.5, AWAY_GUEST_SPOT.getY(), AWAY_GUEST_SPOT.getZ() + 0.5, 0f, 0f);
        player.hasChangedDimension();
        // Survival, as the take leaves a creative body alone; the mode is saved with the player.
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        helper.assertTrue(player.level() == space, "the player is not in deep space before the logout");
        TestPlayers.remove(player);
        long now = server.overworld().getGameTime();
        com.voidreclaimer.blackhole.CrewAway.write(server, AWAY_LOST_PLAYER, new com.voidreclaimer.blackhole.CrewAway.Aboard(space.dimension(),
                new UUID(0xA11A1L, 0x5E55E1L), java.util.Optional.of("vr_test_away_lost_vessel"), now,
                java.util.Optional.of(com.voidreclaimer.blackhole.CrewAway.Lost.of(hole, now))));
        helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_LOST_PLAYER).flatMap(com.voidreclaimer.blackhole.CrewAway.Aboard::lost).isPresent(),
                "the lost line was not written");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aVesselLostWhileItsCrewWasAwayOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.server.MinecraftServer server = space.getServer();
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = awayHole(helper, space);
        java.util.Optional<com.voidreclaimer.blackhole.CrewAway.Aboard> line = com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_LOST_PLAYER);
        helper.assertTrue(line.flatMap(com.voidreclaimer.blackhole.CrewAway.Aboard::lost).isPresent(), "the lost line did not outlive the restart: " + line);
        helper.assertTrue(line.get().lost().get().kind().equals(hole.kindId()), "the line names another black hole after the restart: " + line);
        ServerPlayer back = TestPlayers.joinAs(helper, AWAY_LOST_PLAYER, "vr_test_away_lost");
        helper.assertTrue(!back.isCreative() && !back.isSpectator(), "the player came back in a mode the take leaves alone");
        // A real client acknowledges any move the login makes; until then the black hole's damage cannot reach them.
        helper.onEachTick(back::hasChangedDimension);
        back.doTick();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(back.isDeadOrDying(), "the player was not taken at their first login after the restart (in "
                        + back.level().dimension().location() + ", line " + com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_LOST_PLAYER) + ")"))
                .thenExecute(() -> {
                    try {
                        net.minecraft.world.damagesource.DamageSource last = back.getLastDamageSource();
                        helper.assertTrue(last != null && last.is(com.voidreclaimer.registry.ModDamageTypes.BLACK_HOLE),
                                "the player died of something else: " + (last == null ? "no damage" : last.getMsgId()));
                        helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_LOST_PLAYER).isEmpty(),
                                "the line outlived the take: " + com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_LOST_PLAYER));
                    } finally {
                        TestPlayers.remove(back);
                        com.voidreclaimer.blackhole.CrewAway.take(server, AWAY_LOST_PLAYER);
                    }
                })
                .thenSucceed();
    }

    /**
     * A LAN guest still online when the server stops may never log out, so the stop writes them down (black holes Phase 5,
     * {@code CrewAway.onServerStopping}): a body held in a vessel's frame and left online at a clean stop has a line naming that vessel
     * after the restart. Far from every black hole, so nothing takes the vessel meanwhile.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGuestOnlineAtTheStopIsWrittenDownBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.server.MinecraftServer server = space.getServer();
        com.voidreclaimer.blackhole.CrewAway.take(server, AWAY_GUEST);
        TestAreas.inEntityTickingArea(helper, space, AWAY_GUEST_SPOT, 3, () -> {
            BlackHoleAwayGameTests.farFromBlackHoles(helper, space, AWAY_GUEST_SPOT);
            BlackHoleAwayGameTests.platform(space, AWAY_GUEST_SPOT);
            dev.ryanhcode.sable.sublevel.ServerSubLevel ship = BlackHoleAwayGameTests.assemble(helper, space, AWAY_GUEST_SPOT, AWAY_GUEST_VESSEL);
            Vec3 standing = Vec3.atBottomCenterOf(AWAY_GUEST_SPOT.above().west());
            ServerPlayer guest = TestPlayers.joinAs(helper, AWAY_GUEST, "vr_test_away_guest");
            guest.teleportTo(space, standing.x, standing.y, standing.z, 0f, 0f);
            guest.hasChangedDimension();
            guest.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            com.voidreclaimer.space.hold.Holds.hold(guest, ship, net.minecraft.core.Direction.UP, HeldDecks.PULL);
            helper.assertTrue(com.voidreclaimer.blackhole.BlackHoleShips.vesselOf(guest) == ship, "the guest is not aboard before the stop");
            helper.assertTrue(com.voidreclaimer.blackhole.CrewAway.of(server, AWAY_GUEST).isEmpty(), "the guest has a line before the stop");
            // Left online, and the vessel left where it is, for the stop to write down.
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aGuestOnlineAtTheStopIsWrittenDownAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        net.minecraft.server.MinecraftServer server = space.getServer();
        java.util.Optional<com.voidreclaimer.blackhole.CrewAway.Aboard> line = com.voidreclaimer.blackhole.CrewAway.take(server, AWAY_GUEST);
        helper.assertTrue(line.isPresent(), "the guest online at the stop was not written down");
        helper.assertTrue(line.get().level().equals(space.dimension()) && line.get().name().equals(java.util.Optional.of(AWAY_GUEST_VESSEL))
                && line.get().lost().isEmpty(), "the guest's line names another vessel, or is lost: " + line);
        helper.succeed();
    }

    private static final BlockPos DUST_SPILL_SPOT = new BlockPos(76_300, 80, 0);
    private static final BlockPos GATHERED_SPILL_SPOT = DUST_SPILL_SPOT.east(20);
    private static final BlockPos SAVED_SPILL_SPOT = DUST_SPILL_SPOT.west(20);
    private static final UUID SPILL_GATHERER = new UUID(0x5B111L, 0x5B111L);

    /**
     * A tank's spill reaches the disk by the level's next tick edge: a crash two ticks after must find it. Dust a player gathered from a
     * spill whose file has not been saved since stays in the spill on the disk, so a crash then costs it neither place. And once the
     * player's file alone is saved (as a link's save does), the level's data follows, so a crash then does not find the dust in both.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSpillOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, DUST_SPILL_SPOT, 2, () -> {
            Vec3 gathered = Vec3.atCenterOf(GATHERED_SPILL_SPOT);
            Vec3 saved = Vec3.atCenterOf(SAVED_SPILL_SPOT);
            com.voidreclaimer.dust.DustSpills.spill(space, GATHERED_SPILL_SPOT, gathered,
                    new com.voidreclaimer.dust.DustData(java.util.Map.of(com.voidreclaimer.dust.DustKinds.ICE, 50f)));
            com.voidreclaimer.dust.DustSpills.spill(space, SAVED_SPILL_SPOT, saved,
                    new com.voidreclaimer.dust.DustData(java.util.Map.of(com.voidreclaimer.dust.DustKinds.SILICATE, 50f)));
            space.setBlock(DUST_SPILL_SPOT, com.voidreclaimer.registry.ModBlocks.DUST_TANK.get().defaultBlockState(), 3);
            var tank = (com.voidreclaimer.dust.DustTankBlockEntity) space.getBlockEntity(DUST_SPILL_SPOT);
            helper.assertTrue(tank.dustSource().give(java.util.Map.of(com.voidreclaimer.dust.DustKinds.METALLIC, 80f), false), "the tank took no dust");
            space.destroyBlock(DUST_SPILL_SPOT, false);
            // The level's data saves at its next tick edge, with the three spills. Then the player gathers from one and is saved alone, and
            // gathers from the other and is not.
            helper.runAfterDelay(2, () -> {
                ServerPlayer player = TestPlayers.joinAs(helper, SPILL_GATHERER);
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                player.addTag(TestEventListeners.NO_DUST);
                player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.EMPTY);
                gatherAt(player, space, saved);
                helper.assertTrue(player.getData(ModAttachments.DUST).get(com.voidreclaimer.dust.DustKinds.SILICATE) > 0f, "the player gathered nothing from the spill");
                space.getServer().getPlayerList().saveAll();
                gatherAt(player, space, gathered);
                helper.assertTrue(player.getData(ModAttachments.DUST).get(com.voidreclaimer.dust.DustKinds.ICE) > 0f, "the player gathered nothing from the spill");
                helper.runAfterDelay(2, RestartTests::crash);
            });
        });
    }

    private static void gatherAt(ServerPlayer player, ServerLevel space, Vec3 at) {
        player.teleportTo(space, at.x, at.y, at.z, 0f, 0f);
        player.setPos(at.x, at.y - player.getBbHeight() / 2.0, at.z);
        for (int i = 0; i < 4; i++) {
            player.doTick();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSpillOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 broken = Vec3.atCenterOf(DUST_SPILL_SPOT);
        Vec3 gathered = Vec3.atCenterOf(GATHERED_SPILL_SPOT);
        Vec3 saved = Vec3.atCenterOf(SAVED_SPILL_SPOT);
        var spills = com.voidreclaimer.dust.DustSpills.of(space);
        var tank = spills.stream().filter(spill -> spill.holds(broken, 0.01)).findFirst();
        var full = spills.stream().filter(spill -> spill.holds(gathered, 0.01)).findFirst();
        var less = spills.stream().filter(spill -> spill.holds(saved, 0.01)).findFirst();
        com.voidreclaimer.dust.DustSpills.forget(space, broken);
        com.voidreclaimer.dust.DustSpills.forget(space, gathered);
        com.voidreclaimer.dust.DustSpills.forget(space, saved);
        ServerPlayer player = TestPlayers.joinAs(helper, SPILL_GATHERER);
        var dust = player.getData(ModAttachments.DUST);
        player.setData(ModAttachments.DUST, com.voidreclaimer.dust.DustData.EMPTY);
        TestPlayers.remove(player);
        helper.assertTrue(tank.isPresent() && tank.get().dust().get(com.voidreclaimer.dust.DustKinds.METALLIC) == 80f,
                "the broken tank's spill did not reach the disk: " + spills);
        helper.assertTrue(full.isPresent() && full.get().dust().get(com.voidreclaimer.dust.DustKinds.ICE) == 50f
                && dust.get(com.voidreclaimer.dust.DustKinds.ICE) == 0f,
                "the spill on the disk lacks dust the player's file never got: " + spills + ", the player has " + dust.amounts());
        float silicate = dust.get(com.voidreclaimer.dust.DustKinds.SILICATE);
        helper.assertTrue(less.isPresent() && silicate > 0f
                && Math.abs(less.get().dust().get(com.voidreclaimer.dust.DustKinds.SILICATE) + silicate - 50f) < 1.0E-3f,
                "the spill on the disk and the player's file, saved alone, do not hold the spill's 50 Silicate between them: " + spills
                        + ", the player has " + dust.amounts());
        helper.succeed();
    }

    private static final BlockPos HELM_SPOT = new BlockPos(75_800, 80, 0);
    /** Set to coast on a lost script, and parked. */
    private static final BlockPos COASTING_HELM = HELM_SPOT;
    /** Flown by a script when the save is made. */
    private static final BlockPos FLOWN_HELM = HELM_SPOT.east(3);
    /** Untouched. */
    private static final BlockPos PLAIN_HELM = HELM_SPOT.east(6);

    /**
     * The Helm's saved settings (CC item 2, PR C, the restart test its plan asked for): the setting to coast on a lost script and
     * the parking switch come back as set, and a script flying at the save is gone after it, so that Helm comes back holding its
     * vessel as one whose script was lost. Saved, then crashed on the same tick: no tick of the Helm runs between.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmsScriptSettingsOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inLoadedArea(helper, HELM_SPOT, 1, () -> {
            var helm = com.voidreclaimer.registry.ModBlocks.HELM.get().defaultBlockState();
            for (BlockPos pos : new BlockPos[] {COASTING_HELM, FLOWN_HELM, PLAIN_HELM}) {
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos, helm, 3);
            }
            var coasting = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(COASTING_HELM);
            coasting.setCoastOnScriptLoss(true);
            coasting.setParked(true);
            var flown = (com.voidreclaimer.ship.HelmBlockEntity) space.getBlockEntity(FLOWN_HELM);
            new com.voidreclaimer.compat.cc.HelmPeripheral().setDampener(flown, new CCPeripheralGameTests.TestComputer("top"), true);
            helper.assertTrue(flown.script() != null && !flown.holdsAfterScriptLoss(), "the test computer did not take the Helm");
            space.getChunkSource().save(true);
            RestartTests.crash();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aHelmsScriptSettingsOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var coasting = space.getChunk(COASTING_HELM).getBlockEntity(COASTING_HELM);
        var flown = space.getChunk(FLOWN_HELM).getBlockEntity(FLOWN_HELM);
        var plain = space.getChunk(PLAIN_HELM).getBlockEntity(PLAIN_HELM);
        if (!(coasting instanceof com.voidreclaimer.ship.HelmBlockEntity a) || !(flown instanceof com.voidreclaimer.ship.HelmBlockEntity b)
                || !(plain instanceof com.voidreclaimer.ship.HelmBlockEntity c)) {
            helper.fail("a Helm did not come back: " + coasting + ", " + flown + ", " + plain);
            return;
        }
        helper.assertTrue(a.coastsOnScriptLoss() && a.parked() && !a.holdsAfterScriptLoss(),
                "the Helm set to coast came back coasting " + a.coastsOnScriptLoss() + ", parked " + a.parked() + ", holding " + a.holdsAfterScriptLoss());
        helper.assertTrue(b.script() == null && b.holdsAfterScriptLoss() && !b.coastsOnScriptLoss() && !b.parked(),
                "the Helm a script flew at the save came back with script " + b.script() + ", holding " + b.holdsAfterScriptLoss()
                        + ", coasting " + b.coastsOnScriptLoss() + ", parked " + b.parked());
        helper.assertTrue(!c.coastsOnScriptLoss() && !c.parked() && !c.holdsAfterScriptLoss(),
                "the untouched Helm came back coasting " + c.coastsOnScriptLoss() + ", parked " + c.parked() + ", holding " + c.holdsAfterScriptLoss());
        helper.succeed();
    }

    /** The anchored station's deck: far from the other pairs, as the restart world is new each run. */
    private static final BlockPos ANCHOR_SPOT = new BlockPos(82_400, 80, 0);
    private static final UUID ANCHOR_OWNER = UUID.fromString("0b5e6a1c-2f4d-4c1a-9e3b-7d8f00a1c0de");

    /**
     * An anchored station outlives a crash (Station Anchor A2, the audit of 2026-11-13): a charged Anchor holding its own station, with a
     * name, an owner and a stack in its chest, is saved with its station and the JVM halts. After the restart it holds the same station
     * again without telling addons it took hold anew, with its name, owner, chest and a reserve no larger than it had.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_crash")
    public static void anAnchoredStationOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var server = space.getServer();
        AnchorHoldGameTests.withAnchoredDeck(helper, ANCHOR_SPOT, (deck, anchor) -> {
            AeronauticsGameTests.nameShip(server, space, ANCHOR_SPOT);
            anchor.setStationName("AnchorCrash");
            anchor.setOwner(ANCHOR_OWNER);
            anchor.chest().insertItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 5), false);
            anchor.energy().receiveEnergy(anchor.energyCapacity() / 2, false);
            // It takes hold at its own block entity's tick, which in a new ship's plot can come later than a fixed few ticks on a slow
            // machine (GitHub run 50865833024: holding false 5 ticks on): wait for the hold itself, the test's timeout ending the wait.
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(anchor.holding(), "the Anchor did not take hold before the save: holds "
                    + anchor.holds() + ", holding " + anchor.holding() + "; " + anchor.setDownFacts(space))).thenExecute(() -> {
                String id = deck.ship().getUniqueId().toString();
                var told = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
                helper.assertTrue(anchor.holds() && told.equals(java.util.List.of("anchored " + id)),
                        "the Anchor took hold but not as it should before the save: holds " + anchor.holds() + ", told " + told);
                VoidReclaimer.LOGGER.info("Anchor crash: saved with {} FE of {}", anchor.storedEnergy(), anchor.energyCapacity());
                server.saveEverything(true, true, true);
            }).thenExecuteAfter(20, RestartTests::crash);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_crash")
    public static void anAnchoredStationOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var server = space.getServer();
        String name = "vr_test_" + ANCHOR_SPOT.getX();
        StationGameTests.whenShip(helper, space, name, true, 40, () -> helper.runAfterDelay(3, () -> {
            var ship = StationGameTests.shipNamed(space, name);
            com.voidreclaimer.station.StationAnchorBlockEntity anchor = null;
            for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, ship)) {
                if (space.getBlockEntity(at) instanceof com.voidreclaimer.station.StationAnchorBlockEntity found) {
                    anchor = found;
                }
            }
            String id = ship.getUniqueId().toString();
            var told = TestEventListeners.ANCHOR_EVENTS.stream().filter(event -> event.endsWith(id)).toList();
            boolean station = com.voidreclaimer.station.StationAssembly.isStation(ship);
            String facts = anchor == null ? "no Anchor aboard" : "station " + station + ", holds " + anchor.holds() + ", holding " + anchor.holding()
                    + ", told " + told + ", name '" + anchor.stationName() + "', owner " + anchor.owner() + ", chest " + anchor.chest().getStackInSlot(0)
                    + ", " + anchor.storedEnergy() + " FE of " + anchor.energyCapacity();
            VoidReclaimer.LOGGER.info("Anchor crash: woke with {}", facts);
            // Read everything before the station goes: setting it down lets go and empties the chest.
            boolean aboard = anchor != null;
            boolean holds = aboard && station && anchor.holds() && anchor.holding();
            boolean named = aboard && "AnchorCrash".equals(anchor.stationName()) && ANCHOR_OWNER.equals(anchor.owner());
            var kept = aboard ? anchor.chest().getStackInSlot(0).copy() : net.minecraft.world.item.ItemStack.EMPTY;
            boolean charged = aboard && anchor.storedEnergy() > 0 && anchor.storedEnergy() <= anchor.energyCapacity() / 2;
            StationGameTests.remove(server, space, ANCHOR_SPOT, name);
            helper.assertTrue(aboard, "the station came back with " + facts);
            helper.assertTrue(holds, "the Anchor does not hold its station after the crash: " + facts);
            helper.assertTrue(told.isEmpty(), "the Anchor told addons again after the crash: " + facts);
            helper.assertTrue(named, "the Anchor lost its name or owner: " + facts);
            helper.assertTrue(kept.is(net.minecraft.world.item.Items.IRON_INGOT) && kept.getCount() == 5, "the Anchor's chest came back with " + facts);
            helper.assertTrue(charged, "the Anchor's reserve came back as " + facts);
            helper.succeed();
        }));
    }

    private static final BlockPos MISSED_SPOT = new BlockPos(82_700, 80, 0);
    private static final UUID MISSED_OWNER = UUID.fromString("0b5e6a1c-2f4d-4c1a-9e3b-7d8f00a1c0df");

    /**
     * What a Station Anchor wrote for its absent owner outlives a crash (the reviewer's check of {@code anchor-offline}, 2026-11-19): an
     * Anchor holding its station with the owner away, its reserve under the low share, writes its line in {@link com.voidreclaimer.station.AnchorMissed}
     * (the overworld's saved ledger); the world is saved and the JVM halts. After the restart the line is still there, and the Anchor, whose
     * block entity ticks again with nothing saved of whether it ever had charge, has not taken it back; the owner who logs in is shown it
     * and the ledger is empty after.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "anchor_missed_crash")
    public static void anAnchorsMissedLineOutlivesACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var server = space.getServer();
        AnchorHoldGameTests.withAnchoredDeck(helper, MISSED_SPOT, (deck, anchor) -> {
            AeronauticsGameTests.nameShip(server, space, MISSED_SPOT);
            anchor.setStationName("AnchorMissedCrash");
            anchor.setOwner(MISSED_OWNER);
            anchor.energy().receiveEnergy(anchor.energyCapacity() / 10, false);
            // Waited for, not a fixed 10 ticks: on GitHub's runner the line was missing 10 ticks in, at game tick 57 of a server just
            // started (run 48859292917); the Anchor writes it on its first tick with the reserve low, whenever the deck's block ticks.
            java.util.function.Supplier<List<com.voidreclaimer.station.AnchorMissed.Line>> read = () -> com.voidreclaimer.station.AnchorMissed.of(server, MISSED_OWNER);
            com.voidreclaimer.gametest.earth.SpireGameTests.until(helper, 100, () -> !read.get().isEmpty(), () -> {
                var lines = read.get();
                helper.assertTrue(lines.size() == 1 && !lines.get(0).ranOut() && "AnchorMissedCrash".equals(lines.get(0).station()),
                        "the Anchor wrote other than one low line for its absent owner before the save: " + lines);
                VoidReclaimer.LOGGER.info("Anchor missed: saved with {}", lines);
                server.saveEverything(true, true, true);
                helper.runAfterDelay(20, RestartTests::crash);
            }, () -> helper.fail("the Anchor wrote no low line for its absent owner in 100 ticks: its state " + anchor.state() + ", reserve "
                    + anchor.energy().getEnergyStored() + " of " + anchor.energyCapacity() + "; " + anchor.setDownFacts(space)));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400, batch = "anchor_missed_crash")
    public static void anAnchorsMissedLineOutlivesACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        var server = space.getServer();
        String name = "vr_test_" + MISSED_SPOT.getX();
        StationGameTests.whenShip(helper, space, name, true, 40, () -> helper.runAfterDelay(40, () -> {
            // The Anchor has ticked for 40 ticks since its ship came back: read what it left, then let the owner in.
            var waiting = com.voidreclaimer.station.AnchorMissed.of(server, MISSED_OWNER);
            VoidReclaimer.LOGGER.info("Anchor missed: woke with {}", waiting);
            var toasts = TestPlayers.record(MISSED_OWNER, com.voidreclaimer.network.NoticePayload.TYPE);
            var back = TestPlayers.joinAs(helper, MISSED_OWNER);
            var left = com.voidreclaimer.station.AnchorMissed.of(server, MISSED_OWNER);
            TestPlayers.stopRecording(MISSED_OWNER);
            TestPlayers.remove(back);
            var told = toasts.all(com.voidreclaimer.network.NoticePayload.class).stream().map(payload -> payload.title().getString() + ": "
                    + ((net.minecraft.network.chat.contents.TranslatableContents) payload.body().getContents()).getKey()).toList();
            StationGameTests.remove(server, space, MISSED_SPOT, name);
            helper.assertTrue(waiting.size() == 1 && !waiting.get(0).ranOut() && "AnchorMissedCrash".equals(waiting.get(0).station())
                    && waiting.get(0).percent() > 0 && waiting.get(0).percent() <= 25, "the absent owner's line did not come back as saved: " + waiting);
            helper.assertTrue(told.equals(java.util.List.of("AnchorMissedCrash: toast.void_reclaimer.station_anchor.low_away")),
                    "the owner who came back was shown " + told + " (line " + waiting + ")");
            helper.assertTrue(left.isEmpty(), "the ledger still held " + left + " after the owner was told");
            helper.succeed();
        }));
    }

    /** Two Fabricators, one for the standing orders and one for the saved patterns, each in a chunk of its own. */
    private static final BlockPos ORDERS_SPOT = new BlockPos(216_200, 300, 8);
    private static final BlockPos PATTERNS_SPOT = ORDERS_SPOT.east(16);
    private static final ResourceLocation STICK = ResourceLocation.withDefaultNamespace("stick");
    private static final ResourceLocation BOWL = ResourceLocation.withDefaultNamespace("bowl");
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("chest");
    private static final ResourceLocation OAK_PLANKS = ResourceLocation.withDefaultNamespace("oak_planks");

    /**
     * A Fabricator's standing orders and saved patterns outlive a crash (the T14's hand-over, 2026-11-15). Neither is an item: both are
     * saved with the block only. Each list is given to its own Fabricator, in a chunk of its own. Each chunk is saved once with its
     * Fabricator new, and again once its list is given, as an autosave would find it, so a change that did not mark its block changed
     * would leave that second save nothing to write. Then the JVM halts. After the restart both lists come back whole, in the order given.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorsOrdersAndPatternsOutliveACrashBeforeRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ChunkPos patternsChunk = new ChunkPos(PATTERNS_SPOT);
        space.setChunkForced(patternsChunk.x, patternsChunk.z, true);
        TestAreas.inLoadedArea(helper, ORDERS_SPOT, 1, () -> {
            space.setBlock(ORDERS_SPOT, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            space.setBlock(PATTERNS_SPOT, ModBlocks.FABRICATOR.get().defaultBlockState(), 3);
            var orders = (FabricatorBlockEntity) space.getBlockEntity(ORDERS_SPOT);
            var patterns = (FabricatorBlockEntity) space.getBlockEntity(PATTERNS_SPOT);
            space.getChunkSource().save(true);
            helper.assertTrue(orders.setOrder(new StockOrder(STICK, 16), 8) && orders.setOrder(new StockOrder(BOWL, 4), 8), "the orders were refused");
            helper.assertTrue(patterns.savePattern(CHEST, 8) && patterns.savePattern(OAK_PLANKS, 8), "the patterns were refused");
            space.getChunkSource().save(true);
            RestartTests.crash();
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aFabricatorsOrdersAndPatternsOutliveACrashAfterRestart(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        List<ChunkPos> chunks = List.of(new ChunkPos(ORDERS_SPOT), new ChunkPos(PATTERNS_SPOT));
        chunks.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, true));
        helper.runAfterDelay(5, () -> {
            var orders = space.getBlockEntity(ORDERS_SPOT) instanceof FabricatorBlockEntity found ? found.orders() : null;
            var patterns = space.getBlockEntity(PATTERNS_SPOT) instanceof FabricatorBlockEntity found
                    ? found.savedPatterns().stream().map(SavedPattern::recipe).toList() : null;
            chunks.forEach(chunk -> space.setChunkForced(chunk.x, chunk.z, false));
            helper.assertTrue(orders != null && patterns != null, "a Fabricator did not come back: orders " + orders + ", patterns " + patterns);
            helper.assertTrue(orders.equals(List.of(new StockOrder(STICK, 16), new StockOrder(BOWL, 4))), "the standing orders came back as " + orders);
            helper.assertTrue(patterns.equals(List.of(CHEST, OAK_PLANKS)), "the saved patterns came back as " + patterns);
            helper.succeed();
        });
    }
}
