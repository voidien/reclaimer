package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.CargoRelay;
import com.voidreclaimer.railgun.CargoRelays;
import com.voidreclaimer.railgun.RailgunCatcherBlockEntity;
import com.voidreclaimer.railgun.RailgunFlight;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.railgun.RailgunMath;
import com.voidreclaimer.railgun.SensorCardItem;
import com.voidreclaimer.railgun.SensorLink;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A Cargo Railgun fires through its Cargo Relay to a Catcher in the other world, both ways (railgun-cross-dimension): with no relay for the
 * pair the card won't link and the gun won't fire; with one, the card links, the shot goes, and the flight lives with the Catcher's level
 * from the start, carrying the relay's id, where a storm can't knock it and the Catcher catches it.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RailgunRelayGameTests {
    private RailgunRelayGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayCarriesACrateFromSpaceToEarth(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        crossOnce(helper, space, new BlockPos(226_400, 80, 0), helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION), new BlockPos(226_400, 120, 0));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRelayCarriesACrateFromEarthToSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        crossOnce(helper, helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION), new BlockPos(226_600, 120, 0), space, new BlockPos(226_600, 80, 0));
    }

    private static void crossOnce(GameTestHelper helper, ServerLevel gunLevel, BlockPos gunAt, ServerLevel catcherLevel, BlockPos catcherAt) {
        SpireGameTests.forceChunks(gunLevel, gunAt, 1, true);
        SpireGameTests.forceChunks(catcherLevel, catcherAt, 1, true);
        GlobalPos gunPos = GlobalPos.of(gunLevel.dimension(), gunAt);
        GlobalPos catcherPos = GlobalPos.of(catcherLevel.dimension(), catcherAt);
        UUID[] relay = new UUID[1];
        Runnable tidy = () -> {
            CargoRelays.of(gunLevel.getServer()).stream().filter(row -> row.links(gunPos, catcherPos)).forEach(row -> CargoRelays.forget(gunLevel.getServer(), row.id()));
            RailgunFlights.of(catcherLevel).stream().filter(flight -> flight.link().catcher().equals(catcherPos)).forEach(flight -> RailgunFlights.forget(catcherLevel, flight.id()));
            if (catcherLevel.getBlockEntity(catcherAt) instanceof RailgunCatcherBlockEntity catcher) {
                catcher.crate().clearContent();
            }
            if (gunLevel.getBlockEntity(gunAt) instanceof CargoRailgunBlockEntity gun) {
                gun.crate().clearContent();
            }
            gunLevel.setBlock(gunAt, Blocks.AIR.defaultBlockState(), 3);
            catcherLevel.setBlock(catcherAt, Blocks.AIR.defaultBlockState(), 3);
        };
        helper.runAfterDelay(5, () -> {
            tidy.run();
            gunLevel.setBlock(gunAt, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            catcherLevel.setBlock(catcherAt, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            var gun = (CargoRailgunBlockEntity) gunLevel.getBlockEntity(gunAt);
            var catcher = (RailgunCatcherBlockEntity) catcherLevel.getBlockEntity(catcherAt);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            catcher.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT, 40));
            ItemStack card = new ItemStack(ModItems.SENSOR_CARD.get());
            SensorCardItem.use(catcherLevel, card, catcher);
            helper.assertTrue(card.get(ModDataComponents.SENSOR_LINK.get()) != null, "the card didn't read the Catcher");

            // No relay for the pair: the card won't link, and a gun given the Catcher anyway won't fire.
            String refused = key(SensorCardItem.use(gunLevel, card, gun, null));
            helper.assertTrue(refused.equals("message.void_reclaimer.sensor_card.other_world") && gun.target() == null, "with no relay the card said " + refused);
            gun.setTarget(card.get(ModDataComponents.SENSOR_LINK.get()));
            helper.assertTrue("out_of_range".equals(gun.fire()) && gun.load() == 1, "it fired to another world with no relay");
            gun.setTarget(null);

            // A relay for another Catcher is no use.
            UUID other = CargoRelays.launch(gunLevel.getServer(), gunPos, GlobalPos.of(catcherLevel.dimension(), catcherAt.east())).orElseThrow().id();
            helper.assertTrue(key(SensorCardItem.use(gunLevel, card, gun, null)).equals("message.void_reclaimer.sensor_card.other_world"), "a relay for another Catcher linked it");
            CargoRelays.forget(gunLevel.getServer(), other);

            // Nor is a worn-out one for this very pair.
            ServerLevel holder = CargoRelays.holder(gunLevel.getServer());
            var saved = holder.getData(ModAttachments.CARGO_RELAYS);
            UUID dead = new UUID(9L, 9L);
            var rows = new java.util.ArrayList<>(saved.read());
            rows.add(new CargoRelay(dead, gunPos, catcherPos, 0L, 0L));
            holder.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(rows, saved.unread()));
            helper.assertTrue(key(SensorCardItem.use(gunLevel, card, gun, null)).equals("message.void_reclaimer.sensor_card.other_world"), "a worn-out relay linked it");
            CargoRelays.forget(gunLevel.getServer(), dead);

            CargoRelay launched = CargoRelays.launch(gunLevel.getServer(), gunPos, catcherPos).orElseThrow();
            relay[0] = launched.id();
            String linked = key(SensorCardItem.use(gunLevel, card, gun, null));
            helper.assertTrue(linked.equals("message.void_reclaimer.sensor_card.relayed") && gun.target() != null, "with a relay the card said " + linked);
            helper.assertTrue(gun.relay().map(CargoRelay::id).filter(relay[0]::equals).isPresent(), "the gun goes through " + gun.relay());
            String answer = gun.fire();
            helper.assertTrue(answer == null && gun.load() == 0, "through the relay it answered " + answer);
            helper.assertTrue(RailgunFlights.of(gunLevel).stream().noneMatch(flight -> flight.link().catcher().equals(catcherPos)), "the flight was kept in the gun's world");
            RailgunFlight flight = RailgunFlights.of(catcherLevel).stream().filter(each -> each.link().catcher().equals(catcherPos)).findFirst().orElse(null);
            helper.assertTrue(flight != null && flight.relay().equals(Optional.of(relay[0])), "the Catcher's world holds " + flight);
            long ticks = flight.landsAt() - flight.leftAt();
            helper.assertTrue(ticks == RailgunMath.flightTicks(gun.range(), Config.RAILGUN_SPEED.get()), "it flies for " + ticks);
            RailgunFlights.knock(catcherLevel, flight.id());
            helper.assertTrue(RailgunFlights.of(catcherLevel).stream().filter(each -> each.id().equals(flight.id())).allMatch(each -> each.knocked().isEmpty()),
                    "a relay's flight was knocked off a line in a world it isn't in");
            RailgunFlights.hurry(catcherLevel);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(catcherLevel.getBlockEntity(catcherAt) instanceof RailgunCatcherBlockEntity catcher
                        && catcher.crate().countItem(Items.IRON_INGOT) == 40, "the Catcher hasn't caught it"))
                .thenExecute(() -> {
                    tidy.run();
                    SpireGameTests.forceChunks(gunLevel, gunAt, 1, false);
                    SpireGameTests.forceChunks(catcherLevel, catcherAt, 1, false);
                })
                .thenSucceed();
    }

    /** Gives the relay {@code id} {@code life} ticks of life, as wear would. */
    private static void setLife(net.minecraft.server.MinecraftServer server, UUID id, long life) {
        ServerLevel holder = CargoRelays.holder(server);
        var saved = holder.getData(ModAttachments.CARGO_RELAYS);
        holder.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(saved.read().stream()
                .map(row -> row.id().equals(id) ? new CargoRelay(row.id(), row.railgun(), row.catcher(), row.launchedAt(), life) : row).toList(), saved.unread()));
    }

    /** A relay wears a minute at a time down to nothing, and then it has failed: the railgun won't fire through it. One that never wears doesn't. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aRelayWearsOutAndThenRefusesAShot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = space.getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos gunAt = new BlockPos(227_100, 80, 0);
        GlobalPos gunPos = GlobalPos.of(space.dimension(), gunAt);
        GlobalPos catcherPos = GlobalPos.of(earth.dimension(), new BlockPos(227_100, 120, 0));
        com.voidreclaimer.gametest.TestAreas.inLoadedArea(helper, gunAt, 1, () -> {
            var server = space.getServer();
            CargoRelays.of(server).stream().filter(row -> row.links(gunPos, catcherPos)).forEach(row -> CargoRelays.forget(server, row.id()));
            UUID relay = CargoRelays.launch(server, gunPos, catcherPos).orElseThrow().id();
            UUID never = CargoRelays.launch(server, gunPos, GlobalPos.of(earth.dimension(), new BlockPos(227_100, 121, 0))).orElseThrow().id();
            setLife(server, relay, CargoRelays.WEAR_CHECK_TICKS + 100L);
            setLife(server, never, CargoRelay.NEVER_WEARS);
            space.setBlock(gunAt, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            var gun = (CargoRailgunBlockEntity) space.getBlockEntity(gunAt);
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT, 4));
            gun.setTarget(new SensorLink(catcherPos, Vec3.atCenterOf(catcherPos.pos())));
            CargoRelays.wear(server, CargoRelays.WEAR_CHECK_TICKS);
            long left = CargoRelays.find(server, relay).orElseThrow().lifeLeft();
            helper.assertTrue(left == 100L && gun.blocked() == null, "after a minute it has " + left + " and the gun says " + gun.blocked());
            CargoRelays.wear(server, CargoRelays.WEAR_CHECK_TICKS);
            CargoRelay worn = CargoRelays.find(server, relay).orElseThrow();
            helper.assertTrue(worn.lifeLeft() == 0L && !worn.live(), "it wore to " + worn);
            helper.assertTrue("out_of_range".equals(gun.fire()) && gun.load() == 1, "it fired through a failed relay");
            helper.assertTrue(CargoRelays.find(server, never).orElseThrow().lifeLeft() == CargoRelay.NEVER_WEARS, "one that never wears wore");
            CargoRelays.forget(server, relay);
            CargoRelays.forget(server, never);
            gun.crate().clearContent();
            space.setBlock(gunAt, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateGoingDownToEarthWhenItsRelayFailsDriftsInDeepSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        lostOnce(helper, space, new BlockPos(227_200, 80, 0), helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION), new BlockPos(227_200, 120, 0), space);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrateComingUpFromEarthWhenItsRelayFailsDriftsInDeepSpace(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        lostOnce(helper, helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION), new BlockPos(227_400, 120, 0), space, new BlockPos(227_400, 80, 0), space);
    }

    /**
     * A crate on its way through a relay that fails comes out adrift in deep space by the link's end there, a little above it, with all it
     * held and whose it is; the Catcher gets nothing, the flight ends in its own list, and the next tick makes no second crate.
     */
    private static void lostOnce(GameTestHelper helper, ServerLevel gunLevel, BlockPos gunAt, ServerLevel catcherLevel, BlockPos catcherAt, ServerLevel space) {
        BlockPos spaceEnd = gunLevel == space ? gunAt : catcherAt;
        SpireGameTests.forceChunks(gunLevel, gunAt, 1, true);
        SpireGameTests.forceChunks(catcherLevel, catcherAt, 1, true);
        GlobalPos gunPos = GlobalPos.of(gunLevel.dimension(), gunAt);
        GlobalPos catcherPos = GlobalPos.of(catcherLevel.dimension(), catcherAt);
        var server = space.getServer();
        UUID owner = new UUID(5L, 6L);
        RailgunFlight[] flight = new RailgunFlight[1];
        Runnable tidy = () -> {
            CargoRelays.of(server).stream().filter(row -> row.links(gunPos, catcherPos)).forEach(row -> CargoRelays.forget(server, row.id()));
            RailgunFlights.of(catcherLevel).stream().filter(each -> each.link().catcher().equals(catcherPos)).forEach(each -> RailgunFlights.forget(catcherLevel, each.id()));
            space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(spaceEnd).inflate(40.0)).forEach(net.minecraft.world.entity.Entity::discard);
            if (catcherLevel.getBlockEntity(catcherAt) instanceof RailgunCatcherBlockEntity catcher) {
                catcher.crate().clearContent();
            }
            catcherLevel.setBlock(catcherAt, Blocks.AIR.defaultBlockState(), 3);
        };
        helper.runAfterDelay(5, () -> {
            tidy.run();
            catcherLevel.setBlock(catcherAt, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            ((RailgunCatcherBlockEntity) catcherLevel.getBlockEntity(catcherAt)).energy().receiveEnergy(Integer.MAX_VALUE, false);
            UUID relay = CargoRelays.launch(server, gunPos, catcherPos).orElseThrow().id();
            var stacks = java.util.List.of((net.minecraft.nbt.CompoundTag) new ItemStack(Items.GOLD_INGOT, 12).save(space.registryAccess()));
            RailgunFlights.launch(catcherLevel, stacks, new SensorLink(catcherPos, Vec3.atCenterOf(catcherAt)), owner, Vec3.atCenterOf(gunAt), 600, relay);
            flight[0] = RailgunFlights.of(catcherLevel).stream().filter(each -> each.link().catcher().equals(catcherPos)).findFirst().orElseThrow();
            setLife(server, relay, 0L);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(flight[0] != null && RailgunFlights.of(catcherLevel).stream()
                        .anyMatch(each -> each.id().equals(flight[0].id()) && each.done()), "the lost flight hasn't ended"))
                .thenIdle(3)
                .thenExecute(() -> {
                    var crates = space.getEntitiesOfClass(com.voidreclaimer.railgun.CargoCrate.class, new net.minecraft.world.phys.AABB(spaceEnd).inflate(40.0));
                    helper.assertTrue(crates.size() == 1 && crates.get(0).getUUID().equals(flight[0].id()), "deep space holds " + crates + " by the end there");
                    var crate = crates.get(0);
                    helper.assertTrue(crate.getY() > spaceEnd.getY() && crate.position().distanceTo(Vec3.atCenterOf(spaceEnd)) < 8.0, "it came out at " + crate.position());
                    helper.assertTrue(catcherLevel.getBlockEntity(catcherAt) instanceof RailgunCatcherBlockEntity catcher && catcher.load() == 0, "the Catcher caught a crate whose relay failed");
                    tidy.run();
                    SpireGameTests.forceChunks(gunLevel, gunAt, 1, false);
                    SpireGameTests.forceChunks(catcherLevel, catcherAt, 1, false);
                })
                .thenSucceed();
    }

    private static String key(net.minecraft.network.chat.Component said) {
        return said.getContents() instanceof TranslatableContents words ? words.getKey() : said.getString();
    }

    /** A flight through a relay is saved with the relay's id, and one with none reads back as none, as a flight saved before this did. */
    @GameTest(template = "empty")
    public static void aFlightKeepsItsRelayInASave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var ops = level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        SensorLink link = new SensorLink(GlobalPos.of(level.dimension(), BlockPos.ZERO), Vec3.ZERO);
        UUID relay = new UUID(7L, 8L);
        var through = new RailgunFlight(new UUID(1L, 2L), java.util.List.of(), link, Optional.empty(), Vec3.ZERO, 10L, 20L, Optional.empty(), Optional.of(relay), 0L);
        var read = RailgunFlight.CODEC.parse(ops, RailgunFlight.CODEC.encodeStart(ops, through).getOrThrow()).getOrThrow();
        helper.assertTrue(read.relay().equals(Optional.of(relay)), "its relay came back as " + read.relay());
        var plain = new RailgunFlight(new UUID(1L, 2L), java.util.List.of(), link, Optional.empty(), Vec3.ZERO, 10L, 20L, Optional.empty(), 0L);
        var tag = (net.minecraft.nbt.CompoundTag) RailgunFlight.CODEC.encodeStart(ops, plain).getOrThrow();
        helper.assertTrue(!tag.contains("relay") && RailgunFlight.CODEC.parse(ops, tag).getOrThrow().relay().isEmpty(), "a flight through no relay saved as " + tag);
        helper.succeed();
    }

    /**
     * A settled flight dropped at a save leaves the disk with that save, not at the next one (relay-fail-saved-now): NeoForge fires the
     * save event after the level's data is written, so the list on the disk still held it, and a crash after the crate was emptied made a
     * full crate again. A batch of its own, since the save event it fires drops every settled flight in the level.
     */
    @GameTest(template = "empty", timeoutTicks = 700, batch = "railgun_settled_save")
    public static void aSettledFlightLeavesTheDiskWithTheSaveThatDropsIt(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        UUID id = UUID.randomUUID();
        RailgunFlight settled = new RailgunFlight(id, java.util.List.of(), new SensorLink(GlobalPos.of(space.dimension(), new BlockPos(0, 80, 0)), Vec3.ZERO),
                Optional.empty(), Vec3.ZERO, 0L, 0L, Optional.empty(), 1L);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(space.getGameTime() > 1L + 400L, "the game time has not passed a flight's settling yet"))
                .thenExecute(() -> {
                    java.util.List<RailgunFlight> flights = new java.util.ArrayList<>(RailgunFlights.of(space));
                    flights.add(settled);
                    space.setData(ModAttachments.RAILGUN_FLIGHTS, java.util.List.copyOf(flights));
                    com.voidreclaimer.gametest.RestartTests.saveLevelData(space);
                    helper.assertTrue(onDisk(space).contains(id), "the settled flight never reached the disk to be dropped from it");
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.LevelEvent.Save(space));
                    helper.assertFalse(RailgunFlights.of(space).stream().anyMatch(flight -> flight.id().equals(id)), "the save did not drop the settled flight");
                    helper.assertFalse(onDisk(space).contains(id), "the save dropped the settled flight, but the disk still holds it");
                })
                .thenSucceed();
    }

    /** The ids of the flights in {@code level}'s list on the disk. */
    private static java.util.Set<UUID> onDisk(ServerLevel level) {
        java.nio.file.Path file = net.minecraft.world.level.dimension.DimensionType.getStorageFolder(level.dimension(),
                level.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data/neoforge_data_attachments.dat");
        try {
            net.minecraft.nbt.CompoundTag root = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            net.minecraft.nbt.Tag list = root.getCompound("data").get("void_reclaimer:railgun_flights");
            if (list == null) {
                return java.util.Set.of();
            }
            return RailgunFlight.CODEC.listOf().parse(net.minecraft.nbt.NbtOps.INSTANCE, list).getOrThrow().stream().map(RailgunFlight::id)
                    .collect(java.util.stream.Collectors.toSet());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("could not read " + file, e);
        }
    }
}
