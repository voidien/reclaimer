package com.voidreclaimer.api.monolith;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * What a Data Monolith is raised from: square layers of one block, from the ground up, with the Monolith's own block at the middle of the first.
 * Synced, since the client draws the ghost of what is still to be filled.
 *
 * @param block  the block every cell takes
 * @param layers the layers, from the bottom
 * @param open   cells to leave empty, relative to the block, such as a tunnel for a shaft
 */
public record MonolithShape(ResourceLocation block, List<Layer> layers, List<BlockPos> open) {
    /**
     * A run of equal layers.
     *
     * @param height how many layers high
     * @param half   how far each reaches out from the middle, so 2 is five wide
     */
    public record Layer(int height, int half) {
        public static final Codec<Layer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("height").forGetter(Layer::height),
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("half").forGetter(Layer::half)
        ).apply(instance, Layer::new));
    }

    public static final Codec<MonolithShape> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("block").forGetter(MonolithShape::block),
            Layer.CODEC.listOf().fieldOf("layers").forGetter(MonolithShape::layers),
            BlockPos.CODEC.listOf().optionalFieldOf("open", List.of()).forGetter(MonolithShape::open)
    ).apply(instance, MonolithShape::new));

    public MonolithShape {
        layers = List.copyOf(layers);
        open = List.copyOf(open);
    }

    public MonolithShape(ResourceLocation block, List<Layer> layers) {
        this(block, layers, List.of());
    }

    /** Every cell to fill, relative to the Monolith's block, from the bottom up. The Monolith's own block isn't one. */
    public List<BlockPos> cells() {
        List<BlockPos> cells = new ArrayList<>();
        int y = 0;
        for (Layer layer : layers) {
            for (int top = y + layer.height(); y < top; y++) {
                for (int x = -layer.half(); x <= layer.half(); x++) {
                    for (int z = -layer.half(); z <= layer.half(); z++) {
                        BlockPos cell = new BlockPos(x, y, z);
                        if (!cell.equals(BlockPos.ZERO) && !open.contains(cell)) {
                            cells.add(cell);
                        }
                    }
                }
            }
        }
        return cells;
    }

    /** Whether {@code cell}, relative to the Monolith's block, is one to fill. */
    public boolean holds(BlockPos cell) {
        int bottom = 0;
        for (Layer layer : layers) {
            if (cell.getY() >= bottom && cell.getY() < bottom + layer.height()) {
                return Math.abs(cell.getX()) <= layer.half() && Math.abs(cell.getZ()) <= layer.half() && !cell.equals(BlockPos.ZERO) && !open.contains(cell);
            }
            bottom += layer.height();
        }
        return false;
    }

    /** Whether {@code cell} is on the outside of its layer. */
    public boolean surface(BlockPos cell) {
        int bottom = 0;
        for (Layer layer : layers) {
            if (cell.getY() >= bottom && cell.getY() < bottom + layer.height()) {
                return Math.max(Math.abs(cell.getX()), Math.abs(cell.getZ())) == layer.half();
            }
            bottom += layer.height();
        }
        return false;
    }

    public int height() {
        return layers.stream().mapToInt(Layer::height).sum();
    }

    /** How far the widest layer reaches from the middle. */
    public int half() {
        return layers.stream().mapToInt(Layer::half).max().orElse(0);
    }
}
