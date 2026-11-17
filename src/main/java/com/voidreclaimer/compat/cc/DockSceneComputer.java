package com.voidreclaimer.compat.cc;

import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * The computer of {@code scene dock} (n1116z-ap, "a {@code scene dock} debug scene"): a CC Computer on the scene's ship, switched on, whose
 * {@code startup.lua} runs the ROM's {@code dock}, so the ship flies in to the scene's Docking Clamp by the Helm's own {@code approachDock}
 * the way a player's script would, and says how it went. Only {@code debug/TestScenes} names this class, and only when CC is loaded
 * ({@link CCCompat#isLoaded}).
 */
public final class DockSceneComputer {
    /** The computer's id, so its folder in the save is {@code computer/5230000}: far above the ones CC hands out, and not one a test uses. */
    public static final int ID = 5_230_000;
    /** What the computer runs when it starts, each time it starts: after a dock the move into the station restarts it and it says where. */
    public static final String STARTUP = "shell.run(\"dock\")\n";

    private DockSceneComputer() {}

    /**
     * Sets a switched-on Computer at {@code at}, with {@link #STARTUP} in its folder. False, with nothing set, when CC's Computer block is
     * not registered or its folder cannot be written.
     */
    public static boolean place(ServerLevel level, BlockPos at) {
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CCCompat.MOD_ID, "computer_normal"));
        if (computer == Blocks.AIR) {
            return false;
        }
        try {
            WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + ID, 1_000_000L);
            try (SeekableByteChannel out = folder.openFile("startup.lua", Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
                out.write(ByteBuffer.wrap(STARTUP.getBytes(StandardCharsets.UTF_8)));
            }
        } catch (IOException e) {
            return false;
        }
        level.setBlock(at, computer.defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null) {
            return false;
        }
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", ID);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setChanged();
        return true;
    }
}
