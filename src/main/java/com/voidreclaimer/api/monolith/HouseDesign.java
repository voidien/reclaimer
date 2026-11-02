package com.voidreclaimer.api.monolith;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A small house villagers can build, drawn in text, a layer at a time from the floor up. In a layer each string is a row running south, and each
 * character a block going east: a palette letter, {@value #CLEAR} for air, or {@value #LEAVE} to leave what is there. Server only.
 *
 * @param palette what each letter stands for
 * @param layers  the rows of each layer, from the bottom
 * @param door    where a villager arrives, as a cell of the design
 */
public record HouseDesign(Map<String, BlockState> palette, List<List<String>> layers, BlockPos door) {
    public static final char CLEAR = '.';
    public static final char LEAVE = ' ';

    public static final Codec<HouseDesign> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, BlockState.CODEC).fieldOf("palette").forGetter(HouseDesign::palette),
            Codec.STRING.listOf().listOf().fieldOf("layers").forGetter(HouseDesign::layers),
            BlockPos.CODEC.fieldOf("door").forGetter(HouseDesign::door)
    ).apply(instance, HouseDesign::new));

    /** One block of a design, relative to its corner. */
    public record Cell(BlockPos at, BlockState state) {}

    public HouseDesign {
        palette = Map.copyOf(palette);
        layers = layers.stream().map(List::copyOf).toList();
    }

    /** Every block to set, from the floor up. A letter the palette doesn't have counts as {@value #LEAVE}, so a typo costs that block alone. */
    public List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z);
                for (int x = 0; x < row.length(); x++) {
                    char letter = row.charAt(x);
                    BlockState state = letter == CLEAR ? Blocks.AIR.defaultBlockState() : palette.get(String.valueOf(letter));
                    if (letter != LEAVE && state != null) {
                        cells.add(new Cell(new BlockPos(x, y, z), state));
                    }
                }
            }
        }
        return cells;
    }

    /** How far the floor runs east. */
    public int width() {
        return layers.isEmpty() ? 0 : layers.get(0).stream().mapToInt(String::length).max().orElse(0);
    }

    /** How far the floor runs south. */
    public int depth() {
        return layers.isEmpty() ? 0 : layers.get(0).size();
    }
}
