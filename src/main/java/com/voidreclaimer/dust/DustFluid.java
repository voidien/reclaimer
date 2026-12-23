package com.voidreclaimer.dust;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModFluids;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Dust as a fluid (the owner's answers of 2026-12-21, rows {@code n1221c-*}): one fluid, {@code void_reclaimer:dust}, that carries its kind
 * as the {@code void_reclaimer:dust_kind} component, so Create's pipes, pumps and tanks move any kind, an addon's too, without a fluid each.
 * {@link #MB_PER_DUST} millibuckets are one dust ("a bucket is 10 dust"). It has no bucket. In the world it stands as a {@link DustPoolBlock}
 * (the owner's answer of 2026-12-21, n1221h-fluid-blocks-which), poured by an open Create pipe end or a hose pulley a bucket at a time and
 * drained back by one, its kind kept by the pool's block entity ({@link DustPour}, {@link DustHose}). It is a plain {@link Fluid}, not a flowing one: a pool never spreads or
 * falls, and Create's own pour, which takes only a flowing fluid, never sees it. A stack with no kind is no dust and is refused everywhere.
 */
public final class DustFluid {
    /** Millibuckets in one dust: the owner's answer, a bucket is 10 dust. */
    public static final int MB_PER_DUST = DustMeasure.MB_PER_DUST;

    public static final DeferredHolder<FluidType, FluidType> TYPE = ModFluids.FLUID_TYPES.register("dust", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid_type." + VoidReclaimer.MOD_ID + ".dust").density(-200).viscosity(300).canSwim(false).canDrown(false).canPushEntity(false)) {
        @Override
        public Component getDescription(FluidStack stack) {
            return kindOf(stack).<Component>map(kind -> Component.translatable("fluid_type." + VoidReclaimer.MOD_ID + ".dust.of",
                    Component.translatable("dust." + kind.getNamespace() + "." + kind.getPath()))).orElseGet(() -> super.getDescription(stack));
        }
    });
    public static final DeferredHolder<Fluid, Fluid> SOURCE = ModFluids.FLUIDS.register("dust", Still::new);

    private DustFluid() {}

    /** Loads this class, so its registrations are made before the registries close: from {@link VoidReclaimer}. */
    public static void init() {}

    /** The fluid itself: always a source, still where it stands, no bucket. */
    private static final class Still extends Fluid {
        @Override
        public FluidType getFluidType() {
            return TYPE.get();
        }

        @Override
        public Item getBucket() {
            return Items.AIR;
        }

        @Override
        protected boolean canBeReplacedWith(FluidState state, BlockGetter level, BlockPos pos, Fluid fluid, Direction direction) {
            return true;
        }

        @Override
        protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
            return Vec3.ZERO;
        }

        @Override
        public int getTickDelay(LevelReader level) {
            return 0;
        }

        @Override
        protected float getExplosionResistance() {
            return 0f;
        }

        @Override
        public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
            return getOwnHeight(state);
        }

        // A source's height, as water's: the fluid renderer draws a pool's top there.
        @Override
        public float getOwnHeight(FluidState state) {
            return 8f / 9f;
        }

        // No block of its own, though a pool stands in the world: whatever builds a block from the fluid alone would set down a pool with no
        // kind, its dust lost, so it must find none and refuse. DustPour and DustHose set the pool, which knows the kind.
        @Override
        protected BlockState createLegacyBlock(FluidState state) {
            return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        }

        @Override
        public boolean isSource(FluidState state) {
            return true;
        }

        @Override
        public int getAmount(FluidState state) {
            return 8;
        }

        @Override
        public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
            return Shapes.empty();
        }
    }

    /** {@code dust} of {@code kind} as a fluid stack, rounded down to whole millibuckets; empty for none. */
    public static FluidStack stack(ResourceLocation kind, float dust) {
        int mb = millibuckets(dust);
        if (mb <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack stack = new FluidStack(SOURCE.get(), mb);
        stack.set(ModDataComponents.DUST_KIND.get(), kind);
        return stack;
    }

    /** The kind a stack of dust carries; empty for another fluid or dust with no kind. */
    public static Optional<ResourceLocation> kindOf(FluidStack stack) {
        if (stack.isEmpty() || !stack.is(TYPE.get())) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.get(ModDataComponents.DUST_KIND.get()));
    }

    /** Dust in {@code mb} millibuckets. */
    public static float dust(int mb) {
        return DustMeasure.dust(mb);
    }

    /** Whole millibuckets in {@code dust}, rounded down. */
    public static int millibuckets(float dust) {
        return DustMeasure.millibuckets(dust);
    }
}
