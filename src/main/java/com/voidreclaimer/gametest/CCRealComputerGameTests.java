package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The programs we ship in CC: Tweaked's ROM, run by a real computer (the owner's answer of 2026-11-11: shipped Lua is tested in a GameTest
 * with a real computer, and in a unit test on CC's Lua VM with stand-in peripherals, {@code LuaProgramsTest}). CC has no public call that
 * makes a computer run, so the test does what a player's world does: it places CC's own Computer block, writes a {@code startup.lua} into
 * the computer's folder in the save (CC's public {@link ComputerCraftAPI#createSaveDirMount}), and loads the block entity with the same
 * NBT a saved computer has ({@code ComputerId}, and {@code On}, so it turns itself on). The startup file runs the program in the real shell
 * with the terminal redirected into a window, and writes what the window shows to {@code out.txt}, which the test reads back through the
 * same mount. The peripheral is the real block beside the computer, found by the real {@code peripheral.find}, and every table it returns
 * is converted to Lua by CC's own code.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCRealComputerGameTests {
    /** The computers' ids: a computer's folder in the save is {@code computercraft/computer/<id>}. High, so they are no computers a player made. */
    private static final int SURVEY_COMPUTER = 5_226_000;
    private static final int VESSELS_COMPUTER = 5_226_001;

    /** Runs a program with the terminal redirected into a window, then writes the window's lines to {@code out.txt}, ending with {@code END}. */
    private static String startup(String command) {
        return """
                local window = window.create(term.current(), 1, 1, 100, 40, false)
                local previous = term.redirect(window)
                local ok, result = pcall(shell.run, "%s")
                term.redirect(previous)
                local file = fs.open("out.txt", "w")
                file.writeLine(tostring(ok) .. " " .. tostring(result))
                for y = 1, 40 do
                  file.writeLine((window.getLine(y):gsub("%%s+$", "")))
                end
                file.writeLine("END")
                file.close()
                """.formatted(command);
    }

    private CCRealComputerGameTests() {}

    private static String read(WritableMount mount, String name) throws IOException {
        try (SeekableByteChannel channel = mount.openForRead(name)) {
            ByteBuffer into = ByteBuffer.allocate((int) channel.size());
            while (into.hasRemaining() && channel.read(into) >= 0) {
                // until the file is read
            }
            return new String(into.array(), StandardCharsets.UTF_8);
        }
    }

    /** Puts the computer, with its program and its peripheral blocks around it, in place and turns it on. */
    private static WritableMount startComputer(GameTestHelper helper, ServerLevel level, BlockPos computerAt, int id, String command) throws IOException {
        WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + id, 1_000_000L);
        if (folder.exists("out.txt")) {
            folder.delete("out.txt");
        }
        try (SeekableByteChannel out = folder.openFile("startup.lua", Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            out.write(ByteBuffer.wrap(startup(command).getBytes(StandardCharsets.UTF_8)));
        }
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "computer_normal"));
        helper.assertTrue(computer != Blocks.AIR, "CC's Computer block is not registered");
        level.setBlock(computerAt, computer.defaultBlockState(), 3);
        BlockEntity entity = level.getBlockEntity(computerAt);
        helper.assertTrue(entity != null, "the Computer block has no block entity");
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", id);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setChanged();
        return folder;
    }

    /** The lines the program printed, once the computer has finished; an assertion failure (and so a retry) until then. */
    private static List<String> printed(GameTestHelper helper, WritableMount folder) {
        try {
            helper.assertTrue(folder.exists("out.txt"), "the computer has not written out.txt yet: it is not on, or the program is still running");
            String text = read(folder, "out.txt");
            helper.assertTrue(text.endsWith("END\n"), "out.txt is not finished: " + text);
            List<String> lines = text.lines().toList();
            helper.assertTrue(lines.get(0).startsWith("true"), "the shell did not run the program: " + lines.get(0));
            return lines.subList(1, lines.size() - 1).stream().filter(line -> !line.isEmpty()).toList();
        } catch (IOException e) {
            helper.fail("reading the computer's folder: " + e);
            return List.of();
        }
    }

    /**
     * A computer with a Survey Scanner beside it runs {@code survey}: CC's shell finds the program in our ROM, {@code peripheral.find} the real
     * scanner, and the two rocks in reach come out as the table the program prints, nearest first.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsSurveyBesideARealScanner(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(522_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos scannerAt = computerAt.east();
            level.setBlock(scannerAt, ModBlocks.SURVEY_SCANNER.get().defaultBlockState(), 3);
            level.setBlock(scannerAt.above(3), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            level.setBlock(scannerAt.north(5), ModBlocks.RICH_ASTEROID_ICE.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = startComputer(helper, level, computerAt, SURVEY_COMPUTER, "survey");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 4, "survey printed " + lines.size() + " lines, not the count, the heads and two rocks: " + lines);
                helper.assertTrue(lines.get(0).startsWith("2 of 2 blocks in reach (") && lines.get(0).endsWith(" blocks), nearest first"), "the count line: " + lines.get(0));
                helper.assertTrue(lines.get(1).startsWith("block") && lines.get(1).endsWith("away"), "the column heads: " + lines.get(1));
                helper.assertTrue(lines.get(2).equals(String.format("%-26s %+5d %+5d %+5d %7.1f", "asteroid_iron_ore", 0, 3, 0, 3.0).stripTrailing()), "the near rock: " + lines.get(2));
                helper.assertTrue(lines.get(3).equals(String.format("%-26s %+5d %+5d %+5d %7.1f", "rich_asteroid_ice", 0, 0, -5, 5.0).stripTrailing()), "the far rock: " + lines.get(3));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt.above(3), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(scannerAt.north(5), Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }

    /**
     * A computer with a Vessel Sensor beside it runs {@code vessels}: with no vessel within reach it says so, with the range the sensor reports,
     * which only a real {@code peripheral.find} and a real {@code getRange()} can have given it.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "cc_real_computer")
    public static void aRealComputerRunsVesselsBesideARealSensor(GameTestHelper helper) {
        BlockPos computerAt = new BlockPos(522_800, 80, 0);
        NaniteGameTests.inLoadedArea(helper, computerAt, 8, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            BlockPos sensorAt = computerAt.west();
            level.setBlock(sensorAt, ModBlocks.VESSEL_SENSOR.get().defaultBlockState(), 3);
            WritableMount folder;
            try {
                folder = startComputer(helper, level, computerAt, VESSELS_COMPUTER, "vessels");
            } catch (IOException e) {
                helper.fail("setting up the computer: " + e);
                return;
            }
            helper.succeedWhen(() -> {
                List<String> lines = printed(helper, folder);
                helper.assertTrue(lines.size() == 1, "vessels printed " + lines.size() + " lines, not the count alone: " + lines);
                helper.assertTrue(lines.get(0).startsWith("0 vessels in reach (") && lines.get(0).endsWith(" blocks), nearest first"), "the count line: " + lines.get(0));
                level.setBlock(computerAt, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(sensorAt, Blocks.AIR.defaultBlockState(), 3);
            });
        });
    }
}
