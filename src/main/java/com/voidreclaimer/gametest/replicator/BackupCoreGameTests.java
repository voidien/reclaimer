package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustFieldSeed;
import com.voidreclaimer.dust.StarterNebula;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.nanite.Nanites;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.SpawnHandler;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 4b: Backup Cores (ownership, limit, charging, respawn), the death marker, and the starter nebula lock. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BackupCoreGameTests {
    private BackupCoreGameTests() {}

    /** Places a core with the Nanite Swarm (offhand core) at {@code pos}; returns the placement result. */
    private static Nanites.Result place(ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.BACKUP_CORE.get()));
        return Nanites.buildAt(player, pos, Direction.UP);
    }

    private static BackupCoreBlockEntity core(ServerLevel level, BlockPos pos) {
        return (BackupCoreBlockEntity) level.getBlockEntity(pos);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void placingRegistersCoresUpToTheLimitAndSunlightCharges(GameTestHelper helper) {
        BlockPos origin = new BlockPos(57_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 6, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                for (int i = 0; i < BackupCoreList.MAX_CORES; i++) {
                    helper.assertTrue(place(player, origin.offset(2 + i * 2, 0, 0)) == Nanites.Result.BUILT, "core " + i + " not placed");
                }
                BackupCoreList list = BackupCores.list(player);
                helper.assertTrue(list.cores().size() == BackupCoreList.MAX_CORES, "cores not registered: " + list);
                BackupCoreBlockEntity first = core(space, origin.offset(2, 0, 0));
                helper.assertTrue(first.isOwnedBy(player.getUUID()), "owner not set");
                helper.assertTrue(first.name().equals("Core 1"), "default name: " + first.name());
                // The goggles' name line and Jade's say the given name themselves, so the core's own lines leave it out.
                List<net.minecraft.network.chat.Component> jade = new java.util.ArrayList<>();
                first.addMachineLines(jade);
                helper.assertTrue(first.goggleLines().get(0).getString().equals("Backup Core")
                        && java.util.stream.Stream.concat(first.goggleLines().stream(), jade.stream()).noneMatch(line -> line.getString().contains("Core 1")),
                        "a named core's lines say its name again: " + first.goggleLines() + ", in Jade " + jade);
                helper.assertTrue(place(player, origin.offset(0, 0, 3)) == Nanites.Result.BLOCKED, "placed past the limit");
                helper.assertTrue(space.getBlockState(origin.offset(0, 0, 3)).isAir(), "fourth core exists");

                // Salvaging (breaking) one frees a slot.
                space.destroyBlock(origin.offset(6, 0, 0), false);
                helper.assertTrue(BackupCores.list(player).cores().size() == BackupCoreList.MAX_CORES - 1, "removed core still listed");

                // The core charges when its update tick finds sky light, which a fresh chunk only has once the light engine has caught
                // up: wait for the charge instead of a fixed delay.
                helper.succeedWhen(() -> {
                    helper.assertTrue(first.sunFraction() > 0f, "sunlight did not charge");
                    TestPlayers.remove(player);
                });
            } catch (RuntimeException | AssertionError e) {
                TestPlayers.remove(player);
                throw e;
            }
        });
    }

    /**
     * A core keeps its id through a save, as a chunk saves it (with its type under "id"): the id was once saved under "id" too, so the type
     * overwrote it and every load made a new one.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCoreKeepsItsIdThroughASave(GameTestHelper helper) {
        BlockPos origin = new BlockPos(59_000, 80, 300);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                BlockPos pos = origin.offset(2, 0, 0);
                space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                place(player, pos);
                BackupCoreBlockEntity core = core(space, pos);
                net.minecraft.nbt.CompoundTag saved = core.saveWithFullMetadata(space.registryAccess());
                var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, core.getBlockState(), saved, space.registryAccess());
                helper.assertTrue(loaded instanceof BackupCoreBlockEntity again && again.id().equals(core.id()),
                        "the core's id did not come back from its save: " + saved);
                space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void chargingSpendsDustAndRenameNeedsOwnerNearby(GameTestHelper helper) {
        BlockPos origin = new BlockPos(58_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                BlockPos pos = origin.offset(2, 0, 0);
                place(player, pos);
                player.setData(ModAttachments.DUST, DustData.of(25, 25, 0, 0));
                helper.assertTrue(BackupCores.charge(player, pos), "first charge failed");
                helper.assertTrue(BackupCores.charge(player, pos), "second charge failed");
                helper.assertFalse(BackupCores.charge(player, pos), "charged without enough dust");
                helper.assertTrue(core(space, pos).charges() == 2, "charges: " + core(space, pos).charges());
                DustData left = player.getData(ModAttachments.DUST);
                helper.assertTrue(Math.abs(left.get(DustKinds.METALLIC) - 5) < 1e-3 && Math.abs(left.get(DustKinds.SILICATE) - 5) < 1e-3, "dust left: " + left);
                helper.assertTrue(BackupCores.list(player).cores().get(0).charges() == 2, "core list not updated");

                helper.assertTrue(BackupCores.rename(player, pos, "  Home  "), "rename failed");
                helper.assertTrue(core(space, pos).name().equals("Home"), "name: " + core(space, pos).name());
                player.teleportTo(space, origin.getX() + 30.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
                helper.assertFalse(BackupCores.rename(player, pos, "Far"), "renamed from far away");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void respawnAtChosenCoreSpendsACharge(GameTestHelper helper) {
        BlockPos origin = new BlockPos(59_000, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            ServerPlayer respawned = null;
            // This test ends with a body dying on the core's spot, and a body that dies leaves a wreck, which is in the way of the next run.
            space.getEntitiesOfClass(com.voidreclaimer.link.BodyHost.class, new net.minecraft.world.phys.AABB(origin).inflate(128.0)).forEach(com.voidreclaimer.link.BodyHost::discard);
            try {
                BlockPos pos = origin.offset(2, 0, 0);
                Nanites.Result placed = place(player, pos);
                helper.assertTrue(placed == Nanites.Result.BUILT, "the core was not placed: " + placed + ", at " + space.getBlockState(pos) + ", chunk ticking " + space.isPositionEntityTicking(pos));
                core(space, pos).setCharges(1);
                player.teleportTo(space, origin.getX() + 100.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
                player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                helper.assertTrue(player.isDeadOrDying(), "player did not die");
                helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isPresent(), "no death marker");

                BackupCores.select(player, Optional.of(GlobalPos.of(space.dimension(), pos)));
                respawned = player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
                double distance = respawned.position().distanceTo(Vec3.atCenterOf(pos));
                helper.assertTrue(respawned.level() == space && distance < 2, "not restored at the core, " + distance + " away");
                helper.assertTrue(core(space, pos).charges() == 0, "charge not spent");
                helper.assertTrue(BackupCores.list(respawned).selected().isEmpty(), "choice not cleared");
                helper.assertTrue(respawned.getData(ModAttachments.DEATH_MARKER).pos().isPresent(), "death marker lost on respawn");

                // No charge left: the free spawn, even if chosen.
                respawned.hasChangedDimension();
                respawned.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                BackupCores.select(respawned, Optional.of(GlobalPos.of(space.dimension(), pos)));
                ServerPlayer again = respawned.server.getPlayerList().respawn(respawned, false, Entity.RemovalReason.KILLED);
                respawned = again;
                helper.assertTrue(again.position().distanceTo(SpawnHandler.spawnPosition()) < 2, "empty core used for respawn");
                helper.succeed();
            } finally {
                TestPlayers.remove(respawned != null ? respawned : player);
            }
        });
    }

    /**
     * A core that charges while its owner lies dead reaches the death screen (n1118g-death-charges): the client has let a dead player's
     * entity go, where the list's own sync looks for it, so the server sends a dead owner the list itself. Alive, the sync alone does.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDeadOwnerIsSentTheirCoresAsOneCharges(GameTestHelper helper) {
        BlockPos origin = new BlockPos(58_000, 80, 600);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            // A body that dies leaves a wreck, which is in the way of the next run.
            space.getEntitiesOfClass(com.voidreclaimer.link.BodyHost.class, new net.minecraft.world.phys.AABB(origin).inflate(128.0)).forEach(com.voidreclaimer.link.BodyHost::discard);
            try {
                BlockPos pos = origin.offset(2, 0, 0);
                Nanites.Result placed = place(player, pos);
                helper.assertTrue(placed == Nanites.Result.BUILT, "the core was not placed: " + placed + ", at " + space.getBlockState(pos));
                var told = TestPlayers.record(player, com.voidreclaimer.network.DeathCoresPayload.TYPE);
                core(space, pos).setCharges(1);
                helper.assertTrue(told.count(com.voidreclaimer.network.DeathCoresPayload.class) == 0, "alive, the owner was sent the list besides the sync: " + told);
                player.hurt(space.damageSources().genericKill(), Float.MAX_VALUE);
                helper.assertTrue(player.isDeadOrDying(), "player did not die");
                core(space, pos).setCharges(CoreCharging.MAX_CHARGES);
                helper.assertTrue(told.count(com.voidreclaimer.network.DeathCoresPayload.class) == 1, "dead, the owner was sent " + told.count(com.voidreclaimer.network.DeathCoresPayload.class) + " lists for one core's change: " + told);
                var sent = told.all(com.voidreclaimer.network.DeathCoresPayload.class).get(0).list();
                helper.assertTrue(sent.cores().equals(BackupCores.list(player).cores()) && sent.cores().get(0).charges() == CoreCharging.MAX_CHARGES,
                        "dead, the owner was sent " + sent + " for a core charged to " + CoreCharging.MAX_CHARGES);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
                space.getEntitiesOfClass(com.voidreclaimer.link.BodyHost.class, new net.minecraft.world.phys.AABB(origin).inflate(128.0)).forEach(com.voidreclaimer.link.BodyHost::discard);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void deathMarkerClearsOnArrival(GameTestHelper helper) {
        BlockPos origin = new BlockPos(60_064, 80, 0);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 50.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            try {
                player.setData(ModAttachments.DEATH_MARKER,
                        new com.voidreclaimer.core.DeathMarker(Optional.of(GlobalPos.of(space.dimension(), origin)), Optional.empty()));
                for (int i = 0; i < 20; i++) {
                    player.doTick();
                }
                helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isPresent(), "cleared while far away");
                player.teleportTo(space, origin.getX() + 3.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
                for (int i = 0; i < 20; i++) {
                    player.doTick();
                }
                helper.assertTrue(player.getData(ModAttachments.DEATH_MARKER).pos().isEmpty(), "not cleared on arrival");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty")
    public static void starterNebulaIsLockedAtWorldCreation(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        helper.assertTrue(space.hasData(ModAttachments.STARTER_NEBULA), "nebula choice not locked in");
        boolean enabled = space.getData(ModAttachments.STARTER_NEBULA).enabled();
        DustFieldSeed seed = space.getData(ModAttachments.DUST_FIELD_SEED);
        helper.assertTrue(seed.nebula().isPresent() == enabled, "seed nebula doesn't match the locked choice");
        boolean rule = space.getServer().getGameRules().getBoolean(StarterNebula.RULE);
        space.getServer().getGameRules().getRule(StarterNebula.RULE).set(!rule, space.getServer());
        try {
            helper.assertTrue(space.getData(ModAttachments.STARTER_NEBULA).enabled() == enabled, "rule change altered an existing world");
        } finally {
            space.getServer().getGameRules().getRule(StarterNebula.RULE).set(rule, space.getServer());
        }
        helper.succeed();
    }

    /** Runs {@code core list} for the player and returns each line it sends. */
    private static List<net.minecraft.network.chat.contents.TranslatableContents> coreList(ServerPlayer player) {
        List<net.minecraft.network.chat.contents.TranslatableContents> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                if (message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents line) {
                    lines.add(line);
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
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer core list " + player.getScoreboardName());
        return lines;
    }

    /** Runs {@code core list} for the player and returns the plain lines under its rows: what is really at each row's place. */
    private static List<String> coreListReally(ServerPlayer player) {
        List<String> lines = new java.util.ArrayList<>();
        net.minecraft.commands.CommandSource capture = new net.minecraft.commands.CommandSource() {
            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component message) {
                if (message.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents line) {
                    lines.add(line.text().strip());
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
        player.getServer().getCommands().performPrefixedCommand(source, "void_reclaimer core list " + player.getScoreboardName());
        return lines;
    }

    /**
     * {@code core list} says under a row what is really at its place (idea i111): a match, then a core that changed without the list
     * hearing, then a row whose core is gone. Loading a core from a tag tells no list, as a save edited by hand would not.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void coreListSaysWhatIsReallyAtARowsPlace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(57_000, 80, 900);
        BlockPos at = origin.offset(2, 0, 0);
        TestAreas.inLoadedArea(helper, origin, 6, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            helper.assertTrue(place(player, at) == Nanites.Result.BUILT, "core not placed");
            List<String> lines = coreListReally(player);
            // Under it, the spot a respawn would take (n1130y-core-list-spot): above the core, with nothing about it.
            helper.assertTrue(lines.equals(List.of("really: matches the core there", "respawn spot: " + at.above().toShortString() + " (above); refused: none")),
                    "a fresh core's row: " + lines);

            BackupCoreBlockEntity core = core(space, at);
            CompoundTag tag = core.saveWithoutMetadata(space.registryAccess());
            tag.putString("name", "Renamed Behind");
            core.loadWithComponents(tag, space.registryAccess());
            lines = coreListReally(player);
            helper.assertTrue(!lines.isEmpty() && lines.get(0).equals("really: DIFFERS: the core is named \"Renamed Behind\""), "a changed core's row: " + lines);

            // A core that is another player's by the time it goes tells that player's list, so this one's row outlives it.
            tag.putUUID("owner", java.util.UUID.randomUUID());
            core.loadWithComponents(tag, space.registryAccess());
            space.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(BackupCores.list(player).cores().size() == 1, "the row went with the core: " + BackupCores.list(player));
            lines = coreListReally(player);
            helper.assertTrue(lines.equals(List.of("really: NO Backup Core at that place")), "a gone core's row: " + lines);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A fourth core of the player's (as an old save can hold) waits off the full list. A listed core that only moves keeps its slot;
     * once a listed core is broken, the fourth joins without loading again.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aFourthCoreWaitsAndJoinsWhenASlotFrees(GameTestHelper helper) {
        BlockPos origin = new BlockPos(57_000, 80, 300);
        BlockPos fourth = origin.offset(0, 0, 3);
        TestAreas.inLoadedArea(helper, origin, 6, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            for (int i = 0; i < BackupCoreList.MAX_CORES; i++) {
                helper.assertTrue(place(player, origin.offset(2 + i * 2, 0, 0)) == Nanites.Result.BUILT, "core " + i + " not placed");
            }
            space.setBlock(fourth, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            BackupCoreBlockEntity extra = core(space, fourth);
            CompoundTag tag = extra.saveWithoutMetadata(space.registryAccess());
            tag.putUUID("owner", player.getUUID());
            tag.putString("name", "Spare");
            extra.loadWithComponents(tag, space.registryAccess());
            GlobalPos extraAt = GlobalPos.of(space.dimension(), fourth);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.waiting().stream().anyMatch(entry -> entry.pos().equals(extraAt)), "the fourth core is not waiting: " + list);
                        helper.assertTrue(list.get(extraAt).isEmpty() && list.cores().size() == BackupCoreList.MAX_CORES, "the fourth core is listed: " + list);
                    })
                    .thenWaitUntil(() -> {
                        // Once a second the core works out where it stands in the line, for its goggles.
                        helper.assertTrue(extra.waitingPlace() == 1, "the waiting core's place: " + extra.waitingPlace());
                    })
                    .thenExecute(() -> {
                        String goggles = extra.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                        helper.assertTrue(goggles.contains("Not on your list: place 1 in line for a slot"), "the waiting core's goggle lines: " + goggles);
                        helper.assertTrue(extra.getUpdateTag(space.registryAccess()).getInt("place") == 1, "the place does not reach a client: " + extra.getUpdateTag(space.registryAccess()));
                        var lua = new com.voidreclaimer.compat.cc.SpawnTravelPeripherals.BackupCore();
                        helper.assertTrue(lua.isWaiting(extra) && !lua.isListed(extra) && lua.getWaitingPlace(extra) == 1, "the waiting core's peripheral");
                        BackupCoreBlockEntity listed = core(space, origin.offset(4, 0, 0));
                        helper.assertTrue(!lua.isWaiting(listed) && lua.isListed(listed) && lua.getWaitingPlace(listed) == 0 && listed.waitingPlace() == 0
                                && listed.goggleLines().size() == 3, "a listed core's peripheral and goggles: " + listed.goggleLines());
                    })
                    .thenExecute(() -> {
                        // The debug readout shows the line, which nothing else does.
                        List<net.minecraft.network.chat.contents.TranslatableContents> lines = coreList(player);
                        helper.assertTrue(lines.stream().filter(line -> line.getKey().endsWith(".core.list.entry")
                                || line.getKey().endsWith(".core.list.selected")).count() == BackupCoreList.MAX_CORES, "core list lines: " + lines);
                        helper.assertTrue(lines.stream().anyMatch(line -> line.getKey().endsWith(".core.list.waiting")
                                && line.getArgs()[0].equals(1) && line.getArgs()[1] instanceof net.minecraft.network.chat.Component core
                                && core.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents inner
                                && "Spare".equals(inner.getArgs()[0])), "core list shows no waiting Spare: " + lines);
                    })
                    .thenExecute(() -> {
                        // A listed core that only moves (its block goes, a new one with its id comes) keeps its slot.
                        BackupCoreBlockEntity moving = core(space, origin.offset(2, 0, 0));
                        CompoundTag moved = moving.saveWithoutMetadata(space.registryAccess());
                        space.setBlock(origin.offset(2, 0, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                        space.setBlock(origin.offset(2, 0, 2), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
                        core(space, origin.offset(2, 0, 2)).loadWithComponents(moved, space.registryAccess());
                    })
                    .thenExecuteAfter(BackupCores.ADMIT_DELAY_TICKS + 5, () -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.get(GlobalPos.of(space.dimension(), origin.offset(2, 0, 2))).isPresent(), "the moved core lost its slot: " + list);
                        helper.assertTrue(list.get(extraAt).isEmpty() && list.isWaiting(new BackupCoreList.Entry(extraAt, "", 0)), "the fourth core took a moving core's slot: " + list);
                        space.destroyBlock(origin.offset(4, 0, 0), false);
                    })
                    .thenWaitUntil(() -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.get(extraAt).filter(entry -> entry.name().equals("Spare")).isPresent(), "the fourth core did not join: " + list);
                    })
                    .thenWaitUntil(() -> {
                        helper.assertTrue(extra.waitingPlace() == 0 && extra.goggleLines().size() == 3, "the core that joined still says it waits: " + extra.waitingPlace());
                        helper.assertTrue(new com.voidreclaimer.compat.cc.SpawnTravelPeripherals.BackupCore().isListed(extra), "the core that joined is not listed for its peripheral");
                    })
                    .thenExecute(() -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.cores().size() == BackupCoreList.MAX_CORES && list.waiting().isEmpty(), "the list after it joined: " + list);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /**
     * The waiting line is taken in order when a slot frees: a waiting core that is gone leaves the line, the next one joins, and the
     * one after it keeps waiting.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theLineJoinsInOrderAndAGoneCoreLeavesIt(GameTestHelper helper) {
        BlockPos origin = new BlockPos(57_000, 80, 600);
        TestAreas.inLoadedArea(helper, origin, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ServerLevel space = player.serverLevel();
            for (int i = 0; i < BackupCoreList.MAX_CORES; i++) {
                helper.assertTrue(place(player, origin.offset(2 + i * 2, 0, 0)) == Nanites.Result.BUILT, "core " + i + " not placed");
            }
            GlobalPos gone = GlobalPos.of(space.dimension(), origin.offset(0, 0, 7));
            GlobalPos first = GlobalPos.of(space.dimension(), origin.offset(0, 0, 3));
            GlobalPos second = GlobalPos.of(space.dimension(), origin.offset(0, 0, 5));
            // The line as an old save can leave it, set before either core's first tick: a core that is gone, then two that are there.
            player.setData(ModAttachments.BACKUP_CORES, BackupCores.list(player)
                    .waiting(new BackupCoreList.Entry(gone, "Gone", 0))
                    .waiting(new BackupCoreList.Entry(first, "First", 0))
                    .waiting(new BackupCoreList.Entry(second, "Second", 0)));
            ownedCore(space, player, first.pos(), "First");
            ownedCore(space, player, second.pos(), "Second");
            helper.startSequence()
                    .thenExecuteAfter(5, () -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.waiting().size() == 3 && list.cores().size() == BackupCoreList.MAX_CORES, "the line before a slot frees: " + list);
                        space.destroyBlock(origin.offset(2, 0, 0), false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(BackupCores.list(player).get(first).isPresent(),
                            "the first in line did not join: " + BackupCores.list(player)))
                    .thenExecute(() -> {
                        BackupCoreList list = BackupCores.list(player);
                        helper.assertTrue(list.get(second).isEmpty() && list.isWaiting(new BackupCoreList.Entry(second, "", 0)), "the second in line: " + list);
                        helper.assertTrue(list.waiting().size() == 1, "the gone core is still in line: " + list);
                        TestPlayers.remove(player);
                    })
                    .thenSucceed();
        });
    }

    /** A Backup Core of the player's placed without the player, as an old save holds one. */
    private static void ownedCore(ServerLevel space, ServerPlayer player, BlockPos pos, String name) {
        space.setBlock(pos, ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
        BackupCoreBlockEntity core = core(space, pos);
        CompoundTag tag = core.saveWithoutMetadata(space.registryAccess());
        tag.putUUID("owner", player.getUUID());
        tag.putString("name", name);
        core.loadWithComponents(tag, space.registryAccess());
    }
}
