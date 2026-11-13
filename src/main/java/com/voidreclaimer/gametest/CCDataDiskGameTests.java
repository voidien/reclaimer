package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archive;
import com.voidreclaimer.relic.Relics;
import dan200.computercraft.api.filesystem.Mount;
import dan200.computercraft.api.filesystem.WritableMount;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import dan200.computercraft.api.peripheral.WorkMonitor;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * CC track, item 5: a data core or a log shard in a real CC disk drive is a read-only disk of the logs the world has decoded of its kind, as text
 * files. The drive is CC's own block and the computer a recording stand-in that is handed the mount the drive makes, so what is read is what a
 * computer would read.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCDataDiskGameTests {
    private CCDataDiskGameTests() {}

    /** A computer that keeps the mounts a drive gives it. */
    private static final class Mounts implements IComputerAccess {
        final Map<String, Mount> mounted = new LinkedHashMap<>();

        @Override
        public String mount(String desiredLocation, Mount mount, String driveName) {
            mounted.put(desiredLocation, mount);
            return desiredLocation;
        }

        @Override
        public String mountWritable(String desiredLocation, WritableMount mount, String driveName) {
            return null;
        }

        @Override
        public void unmount(String location) {
            mounted.remove(location);
        }

        @Override
        public int getID() {
            return 0;
        }

        @Override
        public void queueEvent(String event, Object... arguments) {}

        @Override
        public String getAttachmentName() {
            return "drive_test";
        }

        @Override
        public Map<String, IPeripheral> getAvailablePeripherals() {
            return Map.of();
        }

        @Override
        public IPeripheral getAvailablePeripheral(String name) {
            return null;
        }

        @Override
        public WorkMonitor getMainThreadMonitor() {
            throw new UnsupportedOperationException("a stand-in computer has no main thread monitor");
        }
    }

    private static ItemStack carrying(Item item, ResourceLocation kind) {
        ItemStack stack = new ItemStack(item);
        if (kind != null) {
            stack.set(ModDataComponents.RELIC_KIND.get(), kind);
        }
        return stack;
    }

    private static List<String> names(Mount mount) throws IOException {
        List<String> names = new ArrayList<>();
        mount.list("", names);
        return names;
    }

    private static String read(Mount mount, String name) throws IOException {
        try (SeekableByteChannel channel = mount.openForRead(name)) {
            ByteBuffer into = ByteBuffer.allocate((int) channel.size());
            while (into.hasRemaining() && channel.read(into) >= 0) {
                // until the file is read
            }
            return new String(into.array(), StandardCharsets.UTF_8);
        }
    }

    /** Puts {@code stack} into the drive as a player would, and returns the one mount the drive then gives the computer, or null if it gave none. */
    private static Mount insert(Container drive, IPeripheral peripheral, Mounts computer, ItemStack stack) {
        drive.setItem(0, ItemStack.EMPTY);
        drive.setItem(0, stack);
        // the drive mounts the disk when a computer asks about it, as `disk.hasData` or `disk.getMountPath` does
        try {
            peripheral.getClass().getMethod("hasData", IComputerAccess.class).invoke(peripheral, computer);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("CC's disk drive has no hasData: " + e, e);
        }
        return computer.mounted.size() == 1 ? computer.mounted.values().iterator().next() : null;
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_data_disk")
    public static void aDataCoreInADiskDriveIsADiskOfTheLogsTheWorldHasDecoded(GameTestHelper helper) {
        BlockPos pos = new BlockPos(520_400, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerLevel earth = level.getServer().getLevel(RuinedEarth.DIMENSION);
            helper.assertTrue(earth != null, "no Ruined Earth to keep the archive on");
            Archive before = earth.getData(ModAttachments.ARCHIVE);
            Mounts computer = new Mounts();
            IPeripheral drive = null;
            try {
                Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "disk_drive"));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(pos, block.defaultBlockState(), 3);
                BlockEntity entity = level.getBlockEntity(pos);
                helper.assertTrue(entity instanceof Container, "CC's disk drive is no container: " + entity);
                drive = level.getCapability(PeripheralCapability.get(), pos, Direction.UP);
                helper.assertTrue(drive != null, "the disk drive offers no peripheral");
                drive.attach(computer);

                // Two ship logs decoded: a core of that kind lists a README and those two logs, in order.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.SHIP).with(Relics.SHIP));
                Mount core = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(core != null, "the drive gave the computer no mount for a data core: " + computer.mounted);
                List<String> files = names(core);
                helper.assertTrue(files.size() == 3 && files.get(0).equals("README.txt") && files.get(1).equals("log-01.txt")
                        && files.get(2).equals("log-02.txt"), "the core's files are " + files);
                String first = read(core, "log-01.txt");
                helper.assertTrue(first.contains("The Count") && !first.startsWith("log."), "the first log reads: " + first);
                helper.assertTrue(read(core, "log-02.txt").contains("The Furnaces"), "the second log reads: " + read(core, "log-02.txt"));
                String readme = read(core, "README.txt");
                helper.assertTrue(readme.contains("Logs decoded: 2 of "), "the README reads: " + readme);
                helper.assertTrue(!core.exists("log-03.txt"), "a log that is not decoded is on the disk");

                // The disk is read-only: CC's own drive offers no way to write it, and a write is refused by the channel.
                try (SeekableByteChannel channel = core.openForRead("README.txt")) {
                    try {
                        channel.write(ByteBuffer.wrap(new byte[] {1}));
                        helper.fail("a file on the disk took a write");
                    } catch (java.nio.channels.NonWritableChannelException expected) {
                        // as it should
                    }
                }

                // A log decoded since is on the disk after it is put back in; before that the drive keeps what it had.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.SHIP).with(Relics.SHIP).with(Relics.SHIP));
                helper.assertTrue(names(core).size() == 3, "the disk changed under the computer: " + names(core));
                Mount again = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(again != null && names(again).size() == 4, "put back, the disk lists " + (again == null ? "nothing" : names(again)));

                // Another kind holds its own logs, and a shard is a disk like a core.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.MIND));
                Mount shard = insert((Container) entity, drive, computer, carrying(ModItems.DATA_SHARD.get(), Relics.MIND));
                helper.assertTrue(shard != null && names(shard).size() == 2, "a shard of the mind kind lists " + (shard == null ? "nothing" : names(shard)));
                helper.assertTrue(!read(shard, "log-01.txt").contains("The Count"), "a mind log is the ship's log: " + read(shard, "log-01.txt"));

                // Nothing decoded yet: the README alone. A carrier with no kind says it carries no logs.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY);
                Mount none = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(none != null && names(none).equals(List.of("README.txt")), "an empty archive lists " + (none == null ? "nothing" : names(none)));
                Mount bare = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), null));
                helper.assertTrue(bare != null && read(bare, "README.txt").contains("no logs"), "a bare core reads " + (bare == null ? "nothing" : read(bare, "README.txt")));

                // The drive reads a label for it as for any disk.
                Object[] label = (Object[]) drive.getClass().getMethod("getDiskLabel").invoke(drive);
                helper.assertTrue(label != null && label.length == 1 && String.valueOf(label[0]).equals("Data Core"), "the label is " + java.util.Arrays.toString(label));
            } catch (ReflectiveOperationException | IOException e) {
                helper.fail("the disk drive test broke: " + e);
            } finally {
                earth.setData(ModAttachments.ARCHIVE, before);
                if (drive != null) {
                    drive.detach(computer);
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }
}
