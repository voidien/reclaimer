package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archive;
import com.voidreclaimer.relic.FoundScripts;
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

                // Two ship logs decoded: a core of that kind lists a README and those two logs, in order, then the programs those two logs came with.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.SHIP).with(Relics.SHIP));
                Mount core = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(core != null, "the drive gave the computer no mount for a data core: " + computer.mounted);
                List<String> files = names(core);
                helper.assertTrue(files.size() == 7 && files.get(0).equals("README.txt") && files.get(1).equals("log-01.txt")
                        && files.get(2).equals("log-02.txt") && files.get(3).equals("short.lua") && files.get(4).equals("the-count.lua") && files.get(5).equals("furnaces.lua")
                        && files.get(6).equals("stoke.lua"), "the core's files are " + files);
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
                helper.assertTrue(names(core).size() == 7, "the disk changed under the computer: " + names(core));
                Mount again = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(again != null && names(again).size() == 10 && names(again).contains("short.lua") && names(again).contains("ledger.lua") && names(again).contains("worth.lua"), "put back, the disk lists " + (again == null ? "nothing" : names(again)));

                // Another kind holds its own logs, and a shard is a disk like a core.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.MIND));
                Mount shard = insert((Container) entity, drive, computer, carrying(ModItems.DATA_SHARD.get(), Relics.MIND));
                helper.assertTrue(shard != null && names(shard).equals(List.of("README.txt", "log-01.txt", "advisory.lua")),
                        "a shard of the mind kind lists " + (shard == null ? "nothing" : names(shard)));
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

    /** A kind only the GameTest pack knows: it has one program, saved with its second log, and no logs of its own. */
    private static final ResourceLocation PROBE_KIND = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "probe");

    /**
     * CC track, item 11: an old program is saved on the disks of its kind with one of its logs and shows with that log, from the mod's own data
     * ({@code shelter}, with The Rain) and from a datapack's (the GameTest pack's {@code probe}).
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "cc_found_scripts")
    public static void anOldProgramShowsOnTheDiskWithItsLog(GameTestHelper helper) {
        BlockPos pos = new BlockPos(522_400, 80, 0);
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

                // Three ship logs: The Count, The Furnaces and The Forest Trade, the first three, are decoded, so their programs are on the disk;
                // The Rain, the fourth, is not decoded yet, so its program is not, but the README counts it (and the ship kind's other programs,
                // whatever their number: the README's total is what the data folder holds for the kind).
                int shipPrograms = FoundScripts.of(FoundScripts.all(level.getServer().getResourceManager()), Relics.SHIP).size();
                helper.assertTrue(shipPrograms >= 4, "the ship kind has fewer than four programs in the data folder");
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.SHIP).with(Relics.SHIP).with(Relics.SHIP));
                Mount early = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(early != null && !early.exists("shelter.lua"), "the program is on the disk before its log: " + (early == null ? "no mount" : names(early)));
                helper.assertTrue(early.exists("short.lua") && early.exists("the-count.lua") && early.exists("furnaces.lua") && early.exists("stoke.lua") && early.exists("ledger.lua") && early.exists("worth.lua"), "the first three logs' programs are not on the disk: " + names(early));
                helper.assertTrue(read(early, "README.txt").contains("Programs saved: 6 of " + shipPrograms + "."), "the README reads: " + read(early, "README.txt"));

                // The Rain decoded: its programs come with it (shelter, then weather-note, which is broken on purpose), after the logs and the earlier programs, and are the files the mod ships.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.SHIP).with(Relics.SHIP).with(Relics.SHIP).with(Relics.SHIP));
                Mount late = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), Relics.SHIP));
                helper.assertTrue(late != null, "the drive gave no mount for the core");
                List<String> files = names(late);
                helper.assertTrue(files.equals(List.of("README.txt", "log-01.txt", "log-02.txt", "log-03.txt", "log-04.txt", "short.lua", "the-count.lua", "furnaces.lua", "stoke.lua", "ledger.lua", "worth.lua", "shelter.lua", "weather-note.lua")), "the core's files are " + files);
                String program = read(late, "shelter.lua");
                helper.assertTrue(program.startsWith("-- shelter") && program.contains("peripheral.find(\"void_reclaimer:sky_sensor\")"), "shelter.lua reads: " + program);
                helper.assertTrue(read(late, "the-count.lua").startsWith("-- the-count") && read(late, "the-count.lua").contains("peripheral.find(\"void_reclaimer:cloud_siphon\")"), "the-count.lua reads: " + read(late, "the-count.lua"));
                helper.assertTrue(read(late, "furnaces.lua").startsWith("-- furnaces") && read(late, "furnaces.lua").contains("peripheral.find(\"void_reclaimer:holo_projector\")"), "furnaces.lua reads: " + read(late, "furnaces.lua"));
                helper.assertTrue(read(late, "ledger.lua").startsWith("-- ledger") && read(late, "ledger.lua").contains("peripheral.find(\"inventory\")"), "ledger.lua reads: " + read(late, "ledger.lua"));
                helper.assertTrue(read(late, "weather-note.lua").startsWith("-- weather-note") && read(late, "weather-note.lua").contains("peripheral.find(\"void_reclaimer:sky-sensor\")"), "weather-note.lua is the file as found, broken on purpose: " + read(late, "weather-note.lua"));
                helper.assertTrue(read(late, "worth.lua").startsWith("-- worth") && read(late, "worth.lua").contains("peripheral.find(\"inventory\")"), "worth.lua reads: " + read(late, "worth.lua"));
                helper.assertTrue(read(late, "short.lua").startsWith("-- short") && read(late, "short.lua").contains("peripheral.find(\"inventory\")"), "short.lua reads: " + read(late, "short.lua"));
                helper.assertTrue(read(late, "README.txt").contains("Programs saved: 8 of " + shipPrograms + "."), "the README reads: " + read(late, "README.txt"));

                // Another kind's disk has none of the ship's programs; a datapack's program shows on its own kind from its own log.
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(Relics.MIND).with(Relics.MIND));
                Mount mind = insert((Container) entity, drive, computer, carrying(ModItems.DATA_SHARD.get(), Relics.MIND));
                helper.assertTrue(mind != null && !mind.exists("shelter.lua"), "a mind disk holds the ship's program: " + (mind == null ? "no mount" : names(mind)));
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(PROBE_KIND));
                Mount one = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), PROBE_KIND));
                helper.assertTrue(one != null && !one.exists("probe.lua"), "the pack's program shows with log 1 of its kind: " + (one == null ? "no mount" : names(one)));
                earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(PROBE_KIND).with(PROBE_KIND));
                Mount two = insert((Container) entity, drive, computer, carrying(ModItems.DATA_CORE.get(), PROBE_KIND));
                helper.assertTrue(two != null && two.exists("probe.lua") && read(two, "probe.lua").contains("print(\"probe\")"),
                        "the pack's program is missing with log 2 of its kind: " + (two == null ? "no mount" : names(two)));
                helper.assertTrue(read(two, "README.txt").contains("Programs saved: 1 of 1."), "the README reads: " + read(two, "README.txt"));
            } catch (IOException e) {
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

    private static final int DISK_COMPUTER = 5_226_150;

    /**
     * CC track, the real-computer tests' last line (the owner's answer of 2026-11-14: "one through a real disk drive and data core"): a real
     * Computer beside a real Disk Drive holding a data core runs the old program the core carries. The computer finds the drive by its type,
     * asks it for its mount path as {@code disk.getMountPath} does (the drive mounts the disk when a computer asks), and runs
     * {@code <path>/probe}, the GameTest pack's program on its own kind's disks, which prints "probe": so what the player sees is the file the
     * data core shows, made from the archive, run by the shell.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_found_scripts")
    public static void aRealComputerRunsAnOldProgramFromADataCoreInARealDiskDrive(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(523_200, 80, 0);
        NaniteGameTests.inLoadedArea(helper, computerAt, 4, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerLevel earth = level.getServer().getLevel(RuinedEarth.DIMENSION);
            helper.assertTrue(earth != null, "no Ruined Earth to keep the archive on");
            Archive before = earth.getData(ModAttachments.ARCHIVE);
            BlockPos driveAt = computerAt.east();
            Block driveBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "disk_drive"));
            Block computerBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal"));
            helper.assertTrue(driveBlock != Blocks.AIR && computerBlock != Blocks.AIR, "CC's blocks are not registered");

            // Two logs of the pack's kind decoded: its program comes with the second. The core goes into the drive before the computer starts.
            earth.setData(ModAttachments.ARCHIVE, Archive.EMPTY.with(PROBE_KIND).with(PROBE_KIND));
            level.setBlock(driveAt, driveBlock.defaultBlockState(), 3);
            BlockEntity drive = level.getBlockEntity(driveAt);
            helper.assertTrue(drive instanceof Container, "CC's disk drive is no container: " + drive);
            ((Container) drive).setItem(0, carrying(ModItems.DATA_CORE.get(), PROBE_KIND));
            drive.setChanged();

            WritableMount folder;
            try {
                folder = dan200.computercraft.api.ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + DISK_COMPUTER, 1_000_000L);
                if (folder.exists("out.txt")) {
                    folder.delete("out.txt");
                }
                String startup = """
                        local window = window.create(term.current(), 1, 1, 100, 40, false)
                        local previous = term.redirect(window)
                        local ok, result = pcall(function()
                          local side
                          for _ = 1, 100 do
                            for _, name in ipairs(peripheral.getNames()) do
                              if peripheral.getType(name) == "drive" then side = name end
                            end
                            if side then break end
                            sleep(0.1)
                          end
                          assert(side, "no disk drive on the network")
                          local path
                          for _ = 1, 50 do
                            path = disk.getMountPath(side)
                            if path then break end
                            sleep(0.1)
                          end
                          assert(path, "the drive mounted nothing")
                          shell.run(path .. "/probe")
                        end)
                        term.redirect(previous)
                        local file = fs.open("out.txt", "w")
                        file.writeLine(tostring(ok) .. " " .. tostring(result))
                        for y = 1, 40 do
                          file.writeLine((window.getLine(y):gsub("%s+$", "")))
                        end
                        file.writeLine("END")
                        file.close()
                        """;
                try (SeekableByteChannel out = folder.openFile("startup.lua", java.util.Set.of(java.nio.file.StandardOpenOption.WRITE,
                        java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.TRUNCATE_EXISTING))) {
                    out.write(ByteBuffer.wrap(startup.getBytes(StandardCharsets.UTF_8)));
                }
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            level.setBlock(computerAt, computerBlock.defaultBlockState(), 3);
            BlockEntity computer = level.getBlockEntity(computerAt);
            helper.assertTrue(computer != null, "the Computer block has no block entity");
            net.minecraft.nbt.CompoundTag saved = new net.minecraft.nbt.CompoundTag();
            saved.putInt("ComputerId", DISK_COMPUTER);
            saved.putBoolean("On", true);
            computer.loadWithComponents(saved, level.registryAccess());
            computer.setChanged();

            helper.succeedWhen(() -> {
                String text;
                try {
                    helper.assertTrue(folder.exists("out.txt"), "the computer has not written out.txt yet: it is not on, or the program is still running");
                } catch (IOException e) {
                    helper.fail("looking in the computer's folder: " + e);
                    return;
                }
                try (SeekableByteChannel channel = folder.openForRead("out.txt")) {
                    ByteBuffer into = ByteBuffer.allocate((int) channel.size());
                    while (into.hasRemaining() && channel.read(into) >= 0) {
                        // until the file is read
                    }
                    text = new String(into.array(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    helper.fail("reading the computer's folder: " + e);
                    return;
                }
                helper.assertTrue(text.endsWith("END\n"), "out.txt is not finished: " + text);
                List<String> lines = text.lines().toList();
                helper.assertTrue(lines.get(0).startsWith("true"), "the shell did not run the program from the disk: " + lines.get(0));
                List<String> printed = lines.subList(1, lines.size() - 1).stream().filter(line -> !line.isEmpty()).toList();
                helper.assertTrue(printed.equals(List.of("probe")), "the program from the data core printed " + printed);
                earth.setData(ModAttachments.ARCHIVE, before);
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(driveAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }
}
