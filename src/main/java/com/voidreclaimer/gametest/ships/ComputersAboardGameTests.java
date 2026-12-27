package com.voidreclaimer.gametest.ships;

import com.mrh0.createaddition.energy.IWireNode;
import com.mrh0.createaddition.energy.WireType;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.VesselReloads;
import com.voidreclaimer.hull.HullGrade;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.ComputerBlockEntity;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.RouterBlockEntity;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.ServerRackBlockEntity;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.blockentity.WireNodeBlockEntity;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.CableLan;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.Hardware;
import de.nightstudio.light_bulb_addon_create_crafts_and__addions.computer.WifiNetwork;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create: Advanced Electricity's computers aboard a vessel (the owner, 2026-12-26: they become the mod's main computers). The trial this
 * came from: {@code docs/progress/act-addons.md}. A failure here after an update of the addon says what the update broke for ships.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ComputersAboardGameTests {
    private ComputersAboardGameTests() {}

    private static final BlockPos AT = new BlockPos(2_004_000, 80, 0);
    private static final String NAME = "vr_test_" + AT.getX();
    private static final String ADDON = "light_bulb_addon_create_crafts_and__addions";
    /** The most ticks a stage may take. The programs run on threads of their own, in real time, so each waiting tick sleeps 10 ms. */
    private static final int MOST = 400;
    private static final String BLINK = "while true {\n  redstone.setOutput(\"top\", true)\n  sleep(0.1)\n  redstone.setOutput(\"top\", false)\n  sleep(0.1)\n}\n";

    /** What stands on the deck: two computers and a rack on data cables, and a WiFi router. */
    private record Aboard(ComputerBlockEntity one, ComputerBlockEntity two, ServerRackBlockEntity rack, RouterBlockEntity router) {}

    /**
     * Two computers, a server rack and a router, each on a power source, the first three joined by data cables, run where they were built,
     * as a vessel, in flight, and after the vessel was unloaded and loaded again. Each time all four have power, both programs run (the
     * start-up program by itself: the first computer's redstone goes on and off), the cables still join the three, and the router's WiFi
     * reaches the computer.
     */
    @GameTest(template = "empty", timeoutTicks = 2400, batch = "computers_aboard")
    public static void computersARackAndTheirCablesWorkAboardAVesselAndAfterAReload(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, AT, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            build(helper, space);
            ServerSubLevel[] ship = new ServerSubLevel[1];
            int[] ids = new int[2];
            Supplier<Aboard> standing = () -> find(space, BlockPos.betweenClosed(AT.offset(-6, 0, -1), AT.offset(6, 3, 1)));
            Supplier<Aboard> aboard = () -> find(space, Ships.blocksOf(space, ship[0]));
            GameTestSequence steps = helper.startSequence();
            works(helper, steps, "where it was built", standing);
            steps.thenExecute(() -> {
                ids[0] = standing.get().one().getComputerId();
                ids[1] = standing.get().two().getComputerId();
                var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(AT, space, 200, null);
                ship[0] = SubLevelAssemblyHelper.assembleBlocks(space, AT, gathered.blocks(), gathered.boundingBox());
                helper.assertTrue(ship[0] != null, "the vessel was not made");
                ship[0].setName(NAME);
            });
            works(helper, steps, "aboard a vessel", aboard);
            steps.thenExecute(() -> ShipSpeed.set(ship[0], new Vec3(0, 0, 2)));
            works(helper, steps, "in flight", aboard);
            steps.thenExecute(() -> ShipSpeed.set(ship[0], Vec3.ZERO));
            VesselReloads.Reload reload = VesselReloads.reload(helper, steps, space, () -> ship[0]);
            steps.thenExecute(() -> ship[0] = reload.after());
            works(helper, steps, "after the vessel was loaded again", aboard);
            steps.thenExecute(() -> {
                Aboard now = aboard.get();
                helper.assertTrue(now.one().getComputerId() == ids[0] && now.two().getComputerId() == ids[1],
                        "the computers were " + ids[0] + " and " + ids[1] + ", and are " + now.one().getComputerId() + " and " + now.two().getComputerId());
            }).thenSucceed();
        });
    }

    private static void build(GameTestHelper helper, ServerLevel space) {
        BlockState plate = ModBlocks.HULL.get(HullGrade.LIGHT_ALLOY.name()).block().get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(AT.offset(-7, -2, -7), AT.offset(7, 5, 7))) {
            space.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
        }
        for (BlockPos p : BlockPos.betweenClosed(AT.offset(-6, 0, -1), AT.offset(6, 0, 1))) {
            space.setBlock(p, plate, 2);
        }
        BlockPos one = AT.offset(-5, 1, 0);
        BlockPos two = AT.offset(-2, 1, 0);
        BlockPos rack = AT.offset(2, 1, 0);
        BlockPos router = AT.offset(5, 1, 0);
        for (BlockPos p : List.of(one, two, rack, router)) {
            space.setBlock(p.below(), block("createaddition", "creative_energy").defaultBlockState(), 3);
        }
        space.setBlock(one, block(ADDON, "computer").defaultBlockState(), 3);
        space.setBlock(two, block(ADDON, "computer").defaultBlockState(), 3);
        BlockState half = block(ADDON, "server_rack").defaultBlockState();
        space.setBlock(rack, half.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), 3);
        space.setBlock(rack.above(), half.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), 3);
        space.setBlock(router, block(ADDON, "router").defaultBlockState(), 3);
        program((ComputerBlockEntity) space.getBlockEntity(one));
        program((ComputerBlockEntity) space.getBlockEntity(two));
        cable(helper, space, one, two);
        cable(helper, space, two, rack);
    }

    /** Waits until everything aboard works at once, for {@link #MOST} ticks at most; then fails with what did not. */
    private static void works(GameTestHelper helper, GameTestSequence steps, String when, Supplier<Aboard> source) {
        int[] ticks = new int[1];
        boolean[] lit = new boolean[2];
        steps.thenWaitUntil(() -> {
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            Aboard now = source.get();
            if (now.one() != null) {
                lit[now.one().getRedstoneOutput(Direction.UP) > 0 ? 1 : 0] = true;
            }
            List<String> wrong = wrong(now);
            if (!(lit[0] && lit[1])) {
                wrong.add("the first computer's start-up program does not switch its redstone on and off");
            }
            if (!wrong.isEmpty() && ++ticks[0] > MOST) {
                throw new IllegalStateException(when + ": " + String.join("; ", wrong));
            }
            helper.assertTrue(wrong.isEmpty(), when + ": " + String.join("; ", wrong));
        });
    }

    private static List<String> wrong(Aboard now) {
        List<String> wrong = new ArrayList<>();
        if (now.one() == null || now.two() == null || now.rack() == null || now.router() == null) {
            wrong.add("a device is gone: " + now);
            return wrong;
        }
        if (!now.one().isPowered() || !now.two().isPowered() || !now.rack().isPowered() || !now.router().isPowered()) {
            wrong.add("a device has no power");
        }
        if (!now.one().isRunning() || !now.two().isRunning()) {
            wrong.add("a computer is not running");
        }
        if (!now.rack().isOnline()) {
            wrong.add("the rack is offline");
        }
        if (!now.one().hasConnectionTo(now.two().getBlockPos()) || !now.two().hasConnectionTo(now.rack().getBlockPos())) {
            wrong.add("a data cable is gone");
        }
        CableLan.Members lan = CableLan.of(now.one());
        if (lan.computers().size() != 1 || lan.racks().size() != 1) {
            wrong.add("the first computer's cables lead to " + lan.computers().size() + " other computers and " + lan.racks().size() + " racks, not 1 and 1");
        }
        if (WifiNetwork.signal(now.router(), now.one().getBlockPos()) <= 0) {
            wrong.add("the router's WiFi does not reach the first computer");
        }
        return wrong;
    }

    private static Aboard find(ServerLevel level, Iterable<BlockPos> blocks) {
        ComputerBlockEntity one = null;
        ComputerBlockEntity two = null;
        ServerRackBlockEntity rack = null;
        RouterBlockEntity router = null;
        for (BlockPos pos : blocks) {
            BlockEntity found = level.getBlockEntity(pos);
            if (found instanceof ComputerBlockEntity computer) {
                if (one == null || computer.getBlockPos().getX() < one.getBlockPos().getX()) {
                    two = one;
                    one = computer;
                } else {
                    two = computer;
                }
            } else if (found instanceof ServerRackBlockEntity half && (rack == null || half.getBlockPos().getY() < rack.getBlockPos().getY())) {
                rack = half;
            } else if (found instanceof RouterBlockEntity found1) {
                router = found1;
            }
        }
        return new Aboard(one, two, rack, router);
    }

    /** Gives the computer its parts and a program that starts by itself. The addon has no way for another mod to write a file. */
    @SuppressWarnings("unchecked")
    private static void program(ComputerBlockEntity computer) {
        try {
            Hardware.fillDefaults(computer.getHardware(), true);
            Field files = ComputerBlockEntity.class.getDeclaredField("files");
            files.setAccessible(true);
            Map<String, String> names = (Map<String, String>) files.get(computer);
            names.put("blink", BLINK);
            names.put(".boot", "blink");
            computer.markFilesChanged();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the addon's computer no longer keeps its files as it did", e);
        }
    }

    private static void cable(GameTestHelper helper, ServerLevel space, BlockPos from, BlockPos to) {
        IWireNode.connect(space, from, dataNode(space, from), to, dataNode(space, to), WireType.COPPER);
        helper.assertTrue(((WireNodeBlockEntity) space.getBlockEntity(from)).hasConnectionTo(to), "no data cable from " + from + " to " + to);
    }

    private static int dataNode(ServerLevel space, BlockPos pos) {
        WireNodeBlockEntity node = (WireNodeBlockEntity) space.getBlockEntity(pos);
        for (int i = 0; i < node.getNodeCount(); i++) {
            if (node.isDataNode(i) && !node.hasConnection(i)) {
                return i;
            }
        }
        throw new IllegalStateException("no free data socket at " + pos);
    }

    private static Block block(String mod, String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(mod, id))
                .orElseThrow(() -> new IllegalStateException("no block " + mod + ":" + id));
    }

    @AfterBatch(batch = "computers_aboard")
    public static void afterComputersAboard(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space == null) {
            return;
        }
        for (var ship : List.copyOf(SubLevelContainer.getContainer(space).getAllSubLevels())) {
            if (ship instanceof ServerSubLevel one && !one.isRemoved() && NAME.equals(one.getName())) {
                SubLevelContainer.getContainer(space).removeSubLevel(one, SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
