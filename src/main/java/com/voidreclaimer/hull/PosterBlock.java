package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.voidreclaimer.shipcam.ScreenPlane;
import com.voidreclaimer.shipcam.VideoScreenBlock;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A printed poster flat on the face it was set on, a wall, a floor or a ceiling, its top edge as the one who hung it saw it. An empty hand or
 * Create's wrench changes the picture. It hangs as a Video Screen does ({@link ScreenPlane}), and nothing bumps into it.
 */
public class PosterBlock extends Block implements IWrenchable {
    public static final MapCodec<PosterBlock> CODEC = simpleCodec(PosterBlock::new);
    public static final DirectionProperty FACING = VideoScreenBlock.FACING;
    public static final EnumProperty<AttachFace> FACE = VideoScreenBlock.FACE;
    public static final EnumProperty<Picture> PICTURE = EnumProperty.create("picture", Picture.class);
    private static final double HALF_WIDE = 6 / 16.0;
    private static final double THICK = 0.5 / 16;
    private static final Map<AttachFace, Map<Direction, VoxelShape>> SHAPES = shapes();

    /** What is printed on it: each a texture, {@code block/poster_<name>} ({@code tools/art/pictures/make_pictures.py}). */
    public enum Picture implements StringRepresentable {
        GAP, PLANET, HOLD, GREENS, SEALS, COMET, QUIET, UP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public PosterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(FACE, AttachFace.WALL).setValue(PICTURE, Picture.GAP));
    }

    @Override
    protected MapCodec<? extends PosterBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE, PICTURE);
    }

    private static Map<AttachFace, Map<Direction, VoxelShape>> shapes() {
        Map<AttachFace, Map<Direction, VoxelShape>> all = new EnumMap<>(AttachFace.class);
        for (AttachFace face : AttachFace.values()) {
            Map<Direction, VoxelShape> each = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Direction out = ScreenPlane.out(face, facing), right = ScreenPlane.right(face, facing);
                AABB sheet = new AABB(0, 0, 0, 1, 1, 1).contract(out.getStepX() * (1 - THICK), out.getStepY() * (1 - THICK), out.getStepZ() * (1 - THICK))
                        .inflate(-Math.abs(right.getStepX()) * (0.5 - HALF_WIDE), 0, -Math.abs(right.getStepZ()) * (0.5 - HALF_WIDE));
                each.put(facing, Shapes.create(sheet));
            }
            all.put(face, each);
        }
        return all;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }
        ScreenPlane.Hanging hanging = VideoScreenBlock.hanging(context, player, true);
        return defaultBlockState().setValue(FACE, hanging.face()).setValue(FACING, hanging.facing());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACE)).get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return NextLook.use(state, level, pos, player, PICTURE);
    }

    /** The wrench changes the picture, where it would turn another block. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state.cycle(PICTURE);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
