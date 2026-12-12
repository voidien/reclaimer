package com.voidreclaimer.relic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A wreck's failing electrics: now and then it throws a few sparks. Only its look: no state, nothing to read or set. */
public class WreckSparksBlock extends Block {
    /** About one tick in this many throws sparks. */
    private static final int ONE_IN = 6;
    /**
     * How far past its face a spark starts, from the block's middle, as vanilla's {@code ParticleUtils.spawnParticleOnFace}. A spark
     * lives 2 or 3 ticks at a quarter of its speed (vanilla's {@code GlowParticle.ElectricSparkProvider}), so one started inside the
     * panel never left it and was never seen (wreck-sparks-faces, the 12-12 look).
     */
    static final double OUT = 0.55;

    public WreckSparksBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(ONE_IN) != 0) {
            return;
        }
        int sparks = 1 + random.nextInt(3);
        for (int i = 0; i < sparks; i++) {
            Direction face = Direction.values()[random.nextInt(Direction.values().length)];
            BlockPos beside = pos.relative(face);
            // A face against a solid block would hide its sparks too.
            if (level.getBlockState(beside).isSolidRender(level, beside)) {
                continue;
            }
            Vec3 at = sparkAt(pos, face, random.nextDouble(), random.nextDouble());
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                    (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2, (random.nextDouble() - 0.5) * 0.2);
        }
    }

    /**
     * Where a spark starts on {@code face} of the panel at {@code pos}: just outside that face, {@code u} and {@code v} (each 0 to 1)
     * across it. Pure.
     */
    static Vec3 sparkAt(BlockPos pos, Direction face, double u, double v) {
        double[] across = {u - 0.5, v - 0.5};
        int next = 0;
        double[] offset = new double[3];
        int[] steps = {face.getStepX(), face.getStepY(), face.getStepZ()};
        for (int axis = 0; axis < 3; axis++) {
            offset[axis] = steps[axis] != 0 ? steps[axis] * OUT : across[next++];
        }
        return Vec3.atCenterOf(pos).add(offset[0], offset[1], offset[2]);
    }
}
