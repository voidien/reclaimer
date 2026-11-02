package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** An earlier AI: a hollow shell round its core, with long arms ending in dishes of dead sensors. Pure. */
public final class MindArray implements RelicShape {
    private static final double SHELL_SHARE = 0.22;
    private static final int LEAST_SHELL = 2;
    private static final int MOST_SHELL = 16;

    @Override
    public List<Cell> build(RandomSource random, int length) {
        int half = length / 2;
        int shell = Mth.clamp(Mth.floor(length * SHELL_SHARE), LEAST_SHELL, MOST_SHELL);
        Map<BlockPos, String> cells = new LinkedHashMap<>();
        for (int x = -shell; x <= shell; x++) {
            for (int y = -shell; y <= shell; y++) {
                for (int z = -shell; z <= shell; z++) {
                    int out = Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z)));
                    int rim = (out == shell ? 1 : 0) + (Math.abs(x) == shell ? 1 : 0) + (Math.abs(y) == shell ? 1 : 0) + (Math.abs(z) == shell ? 1 : 0);
                    if (out == shell) {
                        cells.put(new BlockPos(x, y, z), rim >= 3 || (x + y + z) % 5 == 0 ? TRIM : HULL);
                    }
                }
            }
        }
        for (Direction arm : Direction.values()) {
            if (arm.getAxis() != Direction.Axis.Y || random.nextBoolean()) {
                arm(cells, random, arm, shell, half);
            }
        }
        int lockers = Math.max(1, length / 10);
        for (int locker = 0; locker < lockers; locker++) {
            int reach = Math.max(1, shell - 1);
            cells.put(new BlockPos(random.nextBoolean() ? reach : -reach, random.nextInt(2 * reach + 1) - reach, random.nextInt(2 * reach + 1) - reach), LOCKER);
        }
        cells.put(BlockPos.ZERO, CORE);
        if (shell > 2) {
            for (Direction side : Direction.values()) {
                cells.put(BlockPos.ZERO.relative(side), TRIM);
            }
        }
        List<Cell> out = new ArrayList<>(cells.size());
        cells.forEach((at, part) -> out.add(new Cell(at, part)));
        return out;
    }

    private static void arm(Map<BlockPos, String> cells, RandomSource random, Direction arm, int shell, int half) {
        int end = Math.max(shell + 2, half - random.nextInt(Math.max(1, half / 4)));
        for (int out = shell + 1; out <= end; out++) {
            cells.put(BlockPos.ZERO.relative(arm, out), out % 4 == 0 ? TRIM : HULL);
        }
        int dish = Math.max(1, Mth.floor(shell * 0.7));
        Direction.Axis[] across = java.util.Arrays.stream(Direction.Axis.values()).filter(axis -> axis != arm.getAxis()).toArray(Direction.Axis[]::new);
        for (int a = -dish; a <= dish; a++) {
            for (int b = -dish; b <= dish; b++) {
                if (a * a + b * b <= dish * dish + 1) {
                    BlockPos at = BlockPos.ZERO.relative(arm, end + (a * a + b * b) / Math.max(1, dish)).relative(across[0], a).relative(across[1], b);
                    cells.put(at, ARRAY);
                }
            }
        }
    }
}
