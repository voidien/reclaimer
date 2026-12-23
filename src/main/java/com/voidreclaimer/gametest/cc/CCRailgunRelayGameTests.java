package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.compat.cc.ListeningComputers;
import com.voidreclaimer.compat.cc.RailgunPeripheral;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.earth.SpireGameTests;
import com.voidreclaimer.railgun.CargoRailgunBlockEntity;
import com.voidreclaimer.railgun.CargoRelay;
import com.voidreclaimer.railgun.CargoRelays;
import com.voidreclaimer.railgun.RailgunCatcherBlockEntity;
import com.voidreclaimer.railgun.RailgunFlights;
import com.voidreclaimer.railgun.SensorLink;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModCodecs;
import dan200.computercraft.api.lua.LuaException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A computer and the Cargo Relays (relay-cc): a Cargo Railgun lists the Catchers it can reach, its own one in this world and one for each
 * live relay launched for it, each through a relay naming the relay; and a crate that comes down through a relay tells the Catcher's
 * computers the relay's id in {@code vr_railgun_arrived}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRailgunRelayGameTests {
    private CCRailgunRelayGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRailgunListsWhatItReachesAndAnArrivalNamesItsRelay(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        ServerLevel earth = helper.getLevel().getServer().getLevel(RuinedEarth.DIMENSION);
        BlockPos gunAt = new BlockPos(1_748_000, 80, 0);
        BlockPos nearAt = gunAt.south(20);
        BlockPos farAt = new BlockPos(1_748_000, 120, 0);
        SpireGameTests.forceChunks(space, gunAt, 24, true);
        SpireGameTests.forceChunks(earth, farAt, 1, true);
        GlobalPos gunPos = GlobalPos.of(space.dimension(), gunAt);
        GlobalPos nearPos = GlobalPos.of(space.dimension(), nearAt);
        GlobalPos farPos = GlobalPos.of(earth.dimension(), farAt);
        GlobalPos otherFar = GlobalPos.of(earth.dimension(), farAt.east(3));
        GlobalPos otherGun = GlobalPos.of(space.dimension(), gunAt.east(3));
        CCPeripheralGameTests.TestComputer byCatcher = new CCPeripheralGameTests.TestComputer("void_reclaimer:railgun_7");
        Runnable tidy = () -> {
            CargoRelays.of(space.getServer()).stream().filter(row -> row.railgun().equals(gunPos) || row.railgun().equals(otherGun))
                    .forEach(row -> CargoRelays.forget(space.getServer(), row.id()));
            RailgunFlights.of(earth).stream().filter(flight -> flight.link().catcher().equals(farPos)).forEach(flight -> RailgunFlights.forget(earth, flight.id()));
            ListeningComputers.stop(earth, farAt, byCatcher);
            if (space.getBlockEntity(gunAt) instanceof CargoRailgunBlockEntity gun) {
                gun.crate().clearContent();
            }
            if (earth.getBlockEntity(farAt) instanceof RailgunCatcherBlockEntity catcher) {
                catcher.crate().clearContent();
            }
            for (BlockPos at : List.of(gunAt, nearAt)) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            earth.setBlock(farAt, Blocks.AIR.defaultBlockState(), 3);
        };
        RailgunPeripheral lua = new RailgunPeripheral();
        String[] relay = new String[1];
        helper.runAfterDelay(5, () -> {
            tidy.run();
            space.setBlock(gunAt, ModBlocks.CARGO_RAILGUN.get().defaultBlockState(), 3);
            space.setBlock(nearAt, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            earth.setBlock(farAt, ModBlocks.RAILGUN_CATCHER.get().defaultBlockState(), 3);
            var gun = (CargoRailgunBlockEntity) space.getBlockEntity(gunAt);
            var far = (RailgunCatcherBlockEntity) earth.getBlockEntity(farAt);
            var gunLookup = CCPeripheralGameTests.Lookup.whole(space, gunAt);
            var catcherLookup = CCPeripheralGameTests.Lookup.whole(earth, farAt);
            helper.assertTrue(gunLookup.methods.contains("getReachable"), "the Cargo Railgun's peripheral lacks getReachable: " + gunLookup.methods);
            helper.assertTrue(!catcherLookup.methods.contains("getReachable"), "a Catcher was offered getReachable");

            helper.assertTrue(lua.getReachable(gun).isEmpty(), "an unlinked gun with no relay reaches " + lua.getReachable(gun));
            gun.setTarget(new SensorLink(nearPos, Vec3.atCenterOf(nearAt)), null);
            CargoRelay launched = CargoRelays.launch(space.getServer(), gunPos, farPos).orElseThrow();
            relay[0] = launched.id().toString();
            // Not listed: a relay for another gun, and a worn-out one for this gun.
            CargoRelays.launch(space.getServer(), otherGun, farPos).orElseThrow();
            ServerLevel holder = CargoRelays.holder(space.getServer());
            var saved = holder.getData(ModAttachments.CARGO_RELAYS);
            var rows = new ArrayList<>(saved.read());
            rows.add(new CargoRelay(new UUID(5L, 6L), gunPos, otherFar, 0L, 0L));
            holder.setData(ModAttachments.CARGO_RELAYS, new ModCodecs.Kept<>(rows, saved.unread()));

            List<Map<String, Object>> reach = lua.getReachable(gun);
            helper.assertTrue(reach.size() == 2, "it reaches " + reach);
            helper.assertTrue(reads(reach.get(0), "void_reclaimer:deep_space", nearAt, true, null), "its own Catcher reads " + reach.get(0));
            helper.assertTrue(reads(reach.get(1), RuinedEarth.DIMENSION.location().toString(), farAt, false, relay[0]), "the relay's Catcher reads " + reach.get(1));

            // Linked to the Catcher on Earth: the relay's row is the linked one, and the Catcher left behind is no longer its target.
            gun.setTarget(new SensorLink(farPos, Vec3.atCenterOf(farAt)), null);
            reach = lua.getReachable(gun);
            helper.assertTrue(reach.size() == 1 && reads(reach.get(0), RuinedEarth.DIMENSION.location().toString(), farAt, true, relay[0]), "linked through the relay it reaches " + reach);

            try {
                helper.assertTrue(Boolean.TRUE.equals(catcherLookup.call(byCatcher, "listen")[0]), "the Catcher's listen() did not answer true");
            } catch (LuaException e) {
                helper.fail("Lua error: " + e.getMessage());
            }
            gun.energy().receiveEnergy(Integer.MAX_VALUE, false);
            far.energy().receiveEnergy(Integer.MAX_VALUE, false);
            gun.crate().setItem(0, new ItemStack(Items.IRON_INGOT, 12));
            String answer = gun.fire();
            helper.assertTrue(answer == null, "through the relay it answered " + answer);
            RailgunFlights.hurry(earth);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(!byCatcher.events.isEmpty(), "the Catcher's computer has heard nothing"))
                .thenExecute(() -> {
                    String heard = CCPeripheralGameTests.describe(byCatcher);
                    Object[] arrived = byCatcher.events.get(0);
                    tidy.run();
                    SpireGameTests.forceChunks(space, gunAt, 24, false);
                    SpireGameTests.forceChunks(earth, farAt, 1, false);
                    helper.assertTrue(byCatcher.events.size() == 1 && arrived.length == 4 && CCEventBridge.RAILGUN_ARRIVED.equals(arrived[0])
                            && "void_reclaimer:railgun_7".equals(arrived[1]) && Boolean.TRUE.equals(arrived[2]) && relay[0].equals(arrived[3]),
                            "the arrival through relay " + relay[0] + " was told as " + heard);
                })
                .thenSucceed();
    }

    private static boolean reads(Map<String, Object> row, String dimension, BlockPos at, boolean linked, String relay) {
        return dimension.equals(row.get("dimension")) && Integer.valueOf(at.getX()).equals(row.get("x")) && Integer.valueOf(at.getY()).equals(row.get("y"))
                && Integer.valueOf(at.getZ()).equals(row.get("z")) && Boolean.valueOf(linked).equals(row.get("linked"))
                && (relay == null ? !row.containsKey("relay") : relay.equals(row.get("relay")));
    }
}
