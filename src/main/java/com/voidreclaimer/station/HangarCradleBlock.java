package com.voidreclaimer.station;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Hangar Cradle: a low floor block for the inside of a big ship or a station. Cradles side by side that face the same way are one pad,
 * which draws in a small ship that comes to rest over it and holds it docked ({@link HangarCradleBlockEntity}). Each knows which of its four
 * neighbours it joins, so the rail runs only round the pad's outside, and shows with its lamps, and to a comparator, what the pad does.
 */
public class HangarCradleBlock extends BaseEntityBlock {
    public static final MapCodec<HangarCradleBlock> CODEC = simpleCodec(HangarCradleBlock::new);
    /** The way the ships on it lie off: up, for a floor. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether another cradle of the pad is on this side, as the model lies with its top up: turned with it ({@link #side}). */
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final EnumProperty<Light> LIGHT = EnumProperty.create("light", Light.class);
    /** How high its deck is, in pixels; the pads on it reach the block's top, where the ship lies. */
    public static final int DECK = 12;

    /** What the pad's lamps show. */
    public enum Light implements StringRepresentable {
        /** Off, or no pad. */
        OFF(0, 0),
        EMPTY(5, 0),
        /** A ship on its way in or out. */
        MOVING(8, 7),
        PARKED(5, 15);

        private final int glow;
        private final int signal;

        Light(int glow, int signal) {
            this.glow = glow;
            this.signal = signal;
        }

        public int glow() {
            return glow;
        }

        /** What a comparator reads. */
        public int signal() {
            return signal;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public HangarCradleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false)
                .setValue(WEST, false).setValue(LIGHT, Light.OFF));
    }

    @Override
    protected MapCodec<HangarCradleBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NORTH, EAST, SOUTH, WEST, LIGHT);
    }

    /** The property for a side of the model. */
    public static BooleanProperty joint(Direction model) {
        return switch (model) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> throw new IllegalArgumentException("a cradle joins none " + model + " of it");
        };
    }

    /**
     * Where a cradle that faces {@code facing} has the side of its model that is {@code model} with its top up: the block state's turn, over
     * by half for one that faces down, and a quarter over and then round for a wall's.
     */
    public static Direction side(Direction facing, Direction model) {
        if (facing == Direction.UP) {
            return model;
        }
        if (facing == Direction.DOWN) {
            return model.getAxis() == Direction.Axis.Z ? model.getOpposite() : model;
        }
        return switch (model) {
            case NORTH -> Direction.DOWN;
            case SOUTH -> Direction.UP;
            case EAST -> facing.getCounterClockWise();
            default -> facing.getClockWise();
        };
    }

    /** Whether {@code other} is a cradle of the same pad as one that faces {@code facing}, beside it. */
    static boolean joins(Direction facing, BlockState other) {
        return other.getBlock() instanceof HangarCradleBlock && other.getValue(FACING) == facing;
    }

    private static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction model : Direction.Plane.HORIZONTAL) {
            Direction side = side(state.getValue(FACING), model);
            state = state.setValue(joint(model), joins(state.getValue(FACING), level.getBlockState(pos.relative(side))));
        }
        return state;
    }

    /** It lies on the face it is put on; put against the side of a cradle, it goes on with that one's pad. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(clicked.getOpposite()));
        boolean goesOn = beside.getBlock() instanceof HangarCradleBlock && beside.getValue(FACING).getAxis() != clicked.getAxis();
        return joined(defaultBlockState().setValue(FACING, goesOn ? beside.getValue(FACING) : clicked), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        for (Direction model : Direction.Plane.HORIZONTAL) {
            if (side(state.getValue(FACING), model) == direction) {
                return state.setValue(joint(model), joins(state.getValue(FACING), neighborState));
            }
        }
        return state;
    }

    /** Turns the joins with the block, by where each side of the model lies before and after. */
    private static BlockState turned(BlockState state, Direction facing, java.util.function.UnaryOperator<Direction> turn) {
        BlockState out = state.setValue(FACING, facing);
        for (Direction before : Direction.Plane.HORIZONTAL) {
            Direction lies = turn.apply(side(state.getValue(FACING), before));
            for (Direction after : Direction.Plane.HORIZONTAL) {
                if (side(facing, after) == lies) {
                    out = out.setValue(joint(after), state.getValue(joint(before)));
                }
            }
        }
        return out;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turned(state, rotation.rotate(state.getValue(FACING)), rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turned(state, mirror.mirror(state.getValue(FACING)), mirror::mirror);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case UP -> box(0, 0, 0, 16, DECK, 16);
            case DOWN -> box(0, 16 - DECK, 0, 16, 16, 16);
            case NORTH -> box(0, 0, 16 - DECK, 16, 16, 16);
            case SOUTH -> box(0, 0, 0, 16, 16, DECK);
            case WEST -> box(16 - DECK, 0, 0, 16, 16, 16);
            case EAST -> box(0, 0, 0, DECK, 16, 16);
        };
    }

    /** The sides between two cradles of a pad are never seen. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return side.getAxis() != state.getValue(FACING).getAxis() && joins(state.getValue(FACING), adjacent);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** Nothing, a ship on its way in or out, a ship parked: to work a bay's doors by. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(LIGHT).signal();
    }

    /** A pad that loses a cradle lets its ship go, whichever cradle it was: it would else hang on by one no player can tell from the rest. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !movedByPiston && level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof HangarCradleBlockEntity cradle) {
            cradle.goes(server, state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HangarCradleBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.HANGAR_CRADLE.get(), HangarCradleBlockEntity::serverTick);
    }

    /** A wrench turns round which way fluid and power go between the vessel it holds and its pipes and cables; sneaking, it does nothing here. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof DockHolder holder && DockFill.wrenched(held, holder, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide())
                : super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    /** With both hands empty: lets the parked ship go, or says what the pad does. Sneaking switches the pad off and on. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HangarCradleBlockEntity cradle)
                || !player.isShiftKeyDown() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        String said;
        boolean good = true;
        if (player.isShiftKeyDown()) {
            boolean on = cradle.isOff();
            cradle.setOn(on);
            said = on ? "switched_on" : "switched_off";
        } else {
            HangarRules.Status status = cradle.isParked() ? cradle.release() : cradle.padStatus();
            said = status.name().toLowerCase(Locale.ROOT);
            good = List.of(HangarRules.Status.LEAVING, HangarRules.Status.EMPTY, HangarRules.Status.DRAWING, HangarRules.Status.OFF).contains(status);
        }
        player.displayClientMessage(Component.translatable("message.void_reclaimer.hangar." + said).withStyle(good ? ChatFormatting.AQUA : ChatFormatting.RED), true);
        return InteractionResult.CONSUME;
    }
}
