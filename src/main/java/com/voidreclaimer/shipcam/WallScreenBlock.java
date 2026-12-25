package com.voidreclaimer.shipcam;

import com.mojang.serialization.MapCodec;
import com.voidreclaimer.flight.FlightSneakUse;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Wall Screen: a Video Screen two sixteenths thick, on the wall behind it. It joins its own kind and does all a Video Screen does, a
 * camera's picture and a program's drawing alike; with no camera it shows a calm picture ({@link WallPicture}) that an empty hand changes.
 */
public class WallScreenBlock extends VideoScreenBlock {
    public static final MapCodec<WallScreenBlock> CODEC = simpleCodec(WallScreenBlock::new);
    /** How thick it is, in sixteenths. */
    public static final int THICK = 2;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.UP, Block.box(0, 0, 0, 16, THICK, 16), Direction.DOWN, Block.box(0, 16 - THICK, 0, 16, 16, 16),
            Direction.SOUTH, Block.box(0, 0, 0, 16, 16, THICK), Direction.NORTH, Block.box(0, 0, 16 - THICK, 16, 16, 16),
            Direction.EAST, Block.box(0, 0, 0, THICK, 16, 16), Direction.WEST, Block.box(16 - THICK, 0, 0, 16, 16, 16)));

    public WallScreenBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends WallScreenBlock> codec() {
        return CODEC;
    }

    @Override
    protected float faceDepth() {
        return THICK / 16f - 0.5f;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(out(state));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WallScreenBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.WALL_SCREEN.get(), VideoScreenBlockEntity::serverTick);
    }

    /** Joined to others, it shows what they show. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WallScreenBlockEntity screen) {
            screen.joinPicture();
        }
    }

    /** An empty hand shows the next picture where no camera is on; sneaking it turns the camera off, back to a picture. Else the readout. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof WallScreenBlockEntity screen)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        boolean camera = screen.feed() != CameraRules.NO_ID;
        if (camera && !FlightSneakUse.sneaking(player)) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide()) {
            if (camera) {
                ScreenJoin.setFeed(screen, CameraRules.NO_ID);
            } else {
                screen.showPicture(screen.picture().next().id());
            }
            player.displayClientMessage(screen.readout(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
