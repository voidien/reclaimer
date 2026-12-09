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
}
