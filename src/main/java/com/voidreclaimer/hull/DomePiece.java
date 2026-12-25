package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Which block of which dome a {@link DomeBlock} is: enough to draw it and to bump into it with none of the others there.
 *
 * @param up which way the dome rises
 * @param at where the block is from the middle one of the dome's foot
 */
public record DomePiece(int width, Direction up, Vec3i at) {
    public static final Codec<DomePiece> CODEC = RecordCodecBuilder.<DomePiece>create(instance -> instance.group(
            Codec.INT.fieldOf("width").forGetter(DomePiece::width),
            Direction.CODEC.fieldOf("up").forGetter(DomePiece::up),
            Vec3i.CODEC.fieldOf("at").forGetter(DomePiece::at)).apply(instance, DomePiece::new))
            .validate(piece -> piece.known() ? DataResult.success(piece) : DataResult.error(() -> "no dome has the block " + piece));

    /** Made once for each set of quarter cubes, whichever dome has it. */
    private static final Map<Long, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private boolean known() {
        return DomeShape.fits(width) && DomeShape.of(width).cells().containsKey(DomeShape.back(at, up));
    }

    public DomeShape.Cell cell() {
        return DomeShape.of(width).cells().get(DomeShape.back(at, up));
    }

    /** The half cubes it fills, as {@link Carving#halves} counts them. */
    int halves() {
        return (int) DomeShape.turn(cell().halves(), 2, up);
    }

    /** What a body bumps into: the quarter cubes its glass passes through. */
    VoxelShape shape() {
        return SHAPES.computeIfAbsent(DomeShape.turn(cell().quarters(), 4, up), DomePiece::shape);
    }

    private static VoxelShape shape(long quarters) {
        VoxelShape made = Shapes.empty();
        for (int i = 0; i < 64; i++) {
            if ((quarters & 1L << i) != 0) {
                double x = (i & 3) / 4.0;
                double z = (i >> 2 & 3) / 4.0;
                double y = (i >> 4) / 4.0;
                made = Shapes.joinUnoptimized(made, Shapes.box(x, y, z, x + 0.25, y + 0.25, z + 0.25), BooleanOp.OR);
            }
        }
        return made.optimize();
    }

    /** The middle block of its dome's foot, when it stands at {@code pos}. */
    public BlockPos origin(BlockPos pos) {
        return pos.subtract(at);
    }

    /** It, on a dome turned with the block it is: a dome is the same from every side, so a turned one is another whole dome. */
    public DomePiece turned(Direction facing) {
        if (facing == Direction.NORTH) {
            return this;
        }
        var by = Turns.to(facing);
        return new DomePiece(width, by.rotate(up), new BlockPos(at).rotate(by));
    }
}
