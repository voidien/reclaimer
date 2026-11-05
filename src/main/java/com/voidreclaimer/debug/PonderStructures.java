package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * The Ponder structures, {@code assets/void_reclaimer/ponder/<name>.nbt}, written by {@code tools/ponder_structures.py}: machine setups
 * that a Ponder scene shows, a GameTest rig runs, and the showcase builds. Read from the mod jar, so they work in any world.
 */
public final class PonderStructures {
    private PonderStructures() {}

    /** One block of a structure, at its place from the structure's lowest corner. */
    public record Part(BlockPos at, BlockState state) {}

    /** The structure's file, as read from the jar. */
    public static CompoundTag read(String name) {
        String path = "/assets/" + VoidReclaimer.MOD_ID + "/ponder/" + name + ".nbt";
        try (InputStream in = VoidReclaimer.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("no Ponder structure at " + path);
            }
            return NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + path, e);
        }
    }

    /** Places a structure with its lowest corner at {@code corner}, all at once, as a structure block would. */
    public static void place(ServerLevel level, BlockPos corner, String name) {
        StructureTemplate template = new StructureTemplate();
        template.load(level.holderLookup(Registries.BLOCK), read(name));
        template.placeInWorld(level, corner, corner, new StructurePlaceSettings(), level.random, Block.UPDATE_ALL);
    }

    /**
     * A structure's blocks, air left out, each at its place from the lowest corner: for a builder that places them a few at a time, or
     * changes some on the way.
     */
    public static List<Part> load(ServerLevel level, String name) {
        CompoundTag tag = read(name);
        var blocks = level.holderLookup(Registries.BLOCK);
        ListTag palette = tag.getList("palette", Tag.TAG_COMPOUND);
        List<BlockState> states = new ArrayList<>(palette.size());
        for (int i = 0; i < palette.size(); i++) {
            states.add(NbtUtils.readBlockState(blocks, palette.getCompound(i)));
        }
        List<Part> parts = new ArrayList<>();
        ListTag entries = tag.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            BlockState state = states.get(entry.getInt("state"));
            if (state.isAir()) {
                continue;
            }
            ListTag pos = entry.getList("pos", Tag.TAG_INT);
            parts.add(new Part(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), state));
        }
        return parts;
    }

    /** A structure's size, x by y by z. */
    public static BlockPos size(String name) {
        ListTag size = read(name).getList("size", Tag.TAG_INT);
        return new BlockPos(size.getInt(0), size.getInt(1), size.getInt(2));
    }
}
