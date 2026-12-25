package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ZeroGravity;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A piece on a wall that a body with weight climbs as a ladder (the owner's answers of 2026-12-24, n1224k-rungs and n1224k-hold: "In a gravity
 * they can, in zero g they shouldn't"): rungs where they cross the way up, a rail on any wall. Never one that floats or flies on its thrusters:
 * a climbable block would hold it back as it passes a hull. Its up is the world's, or the frame's for a body held in one.
 */
public class ClimbPieceBlock extends FacePieceBlock {
    public static final MapCodec<ClimbPieceBlock> CODEC = RecordCodecBuilder.mapCodec(of -> of.group(ExtraCodecs.intRange(1, 16).fieldOf("height").forGetter(piece -> piece.height()),
            Codec.BOOL.fieldOf("any_way").forGetter(piece -> piece.anyWay), propertiesCodec()).apply(of, ClimbPieceBlock::new));

    private final boolean anyWay;

    /** @param anyWay whether it holds a body lying across its wall too, as a rail does and rungs turned a quarter don't */
    public ClimbPieceBlock(int height, boolean anyWay, Properties properties) {
        super(height, properties);
        this.anyWay = anyWay;
    }

    @Override
    protected MapCodec<? extends ClimbPieceBlock> codec() {
        return CODEC;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return entity != null && !floats(entity) && climbs(state.getValue(FACING), runs(state), up(entity.level(), pos, entity), anyWay);
    }

    /** Whether a piece facing {@code facing} whose upright lines run along {@code runs} is climbed where up is {@code up}: pure. */
    static boolean climbs(Direction facing, Direction.Axis runs, Direction up, boolean anyWay) {
        return anyWay ? facing.getAxis() != up.getAxis() : runs == up.getAxis();
    }

    /** Whether {@code entity} has no weight to climb with: no gravity where it is, or on its thrusters or flying. One held in a frame has its pull. */
    private static boolean floats(LivingEntity entity) {
        if (Holds.of(entity) != null) {
            return false;
        }
        return ZeroGravity.isZeroG(entity) || entity instanceof Player player && (player.getAbilities().flying || ThrusterFlight.isActive(player));
    }

    /** Up for {@code entity} in the coordinates of the block at {@code pos}: its hold's, else the world's as the vessel the block is part of lies. */
    private static Direction up(Level level, BlockPos pos, LivingEntity entity) {
        Hold hold = Holds.of(entity);
        if (hold != null) {
            return hold.up;
        }
        var ship = Ships.shipAt(level, pos);
        if (ship == null) {
            return Direction.UP;
        }
        Vec3 up = ship.logicalPose().transformNormalInverse(new Vec3(0, 1, 0));
        return Direction.getNearest(up.x, up.y, up.z);
    }
}
