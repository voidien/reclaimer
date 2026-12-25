package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** A tray of something green under a grow light. Nothing in it grows or is picked: an empty hand changes what is planted, and the lamp gives a little light. */
public class PlantTrayBlock extends FloorPieceBlock {
    public static final MapCodec<PlantTrayBlock> CODEC = simpleCodec(PlantTrayBlock::new);
    public static final EnumProperty<Plants> PLANTS = EnumProperty.create("plants", Plants.class);
    /** The light its lamp gives. */
    public static final int LIGHT = 10;

    /** What is planted: each a model of its own, {@code block/plant_tray_<name>}. */
    public enum Plants implements StringRepresentable {
        GREENS, TOMATOES, HERBS, SPROUTS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public PlantTrayBlock(Properties properties) {
        super(12, 16, properties);
        registerDefaultState(defaultBlockState().setValue(PLANTS, Plants.GREENS));
    }

    @Override
    protected MapCodec<? extends PlantTrayBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PLANTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return NextLook.use(state, level, pos, player, PLANTS);
    }
}
