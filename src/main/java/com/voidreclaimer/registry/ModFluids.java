package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.FluidTouch;
import com.voidreclaimer.machine.PouredFluid;
import com.voidreclaimer.machine.PouredFluidBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The fluids of the nebula chains and of terraforming. They live in Create tanks, pipes, basins and spouts, and each has a bucket and a block
 * (id the fluid's own) that a bucket or Create's open pipe end pours into the world and takes back up, as water's. In deep space a pour stays
 * one still block where it was poured; inside any gravity field, and outside deep space, it flows as water does ({@link PouredFluid}, the
 * owner's answers of 2026-12-21, n1221h-fluid-*, and 2026-12-22). All use vanilla water's textures, tinted, and render see-through as water does.
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, VoidReclaimer.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, VoidReclaimer.MOD_ID);

    /** One fluid: names, tint (ARGB) and its registrations: the source and flowing fluids, the bucket and the block poured into the world. */
    public record Entry(String id, String name, int tint, DeferredHolder<FluidType, FluidType> type, Supplier<Fluid> source,
                        Supplier<Fluid> flowing, DeferredItem<BucketItem> bucket, DeferredBlock<LiquidBlock> block) {}

    public static final List<Entry> ALL = new ArrayList<>();

    public static final Entry PURIFIED_WATER = fluid("purified_water", "Purified Water", 0xFFA8DCFF, 1000, 1000, 0, FluidTouch.NONE, false);
    public static final Entry OXYGEN_GAS = fluid("oxygen_gas", "Oxygen Gas", 0xFFB4C8FF, -1000, 200, 0, FluidTouch.NONE, false);
    public static final Entry HYDROGEN_GAS = fluid("hydrogen_gas", "Hydrogen Gas", 0xFFFFC8C8, -1000, 200, 0, FluidTouch.NONE, false);
    public static final Entry NEBULITE_PROPELLANT = fluid("nebulite_propellant", "Nebulite Propellant", 0xFFFF9638, 900, 1500, 8, FluidTouch.NONE, true);
    public static final Entry COOLANT_FLUID = fluid("coolant_fluid", "Coolant Fluid", 0xFF78DCE6, 1100, 1200, 0, FluidTouch.CHILLS, false);
    public static final Entry LIQUID_SILICON = fluid("liquid_silicon", "Liquid Silicon", 0xFFD0D8EE, 2600, 4000, 10, FluidTouch.BURNS, false);
    public static final Entry BIO_NUTRIENT_SLURRY = fluid("bio_nutrient_slurry", "Bio-Nutrient Slurry", 0xFF6FA83A, 1300, 2500, 0, FluidTouch.SLOWS, false);

    private ModFluids() {}

    private static Entry fluid(String id, String name, int tint, int density, int viscosity, int light, FluidTouch touch, boolean ignites) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type." + VoidReclaimer.MOD_ID + "." + id)
                .density(density).viscosity(viscosity).lightLevel(light)
                .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
        Supplier<Fluid> source = DeferredHolder.create(ResourceKey.create(Registries.FLUID, VoidReclaimer.id(id)));
        Supplier<Fluid> flowing = DeferredHolder.create(ResourceKey.create(Registries.FLUID, VoidReclaimer.id(id + "_flowing")));
        Supplier<Item> bucketSupplier = () -> BucketHolder.get(id);
        // Water's block, with the fluid's own light: no loot, no item, replaceable, no collision (Blocks.WATER).
        DeferredBlock<LiquidBlock> block = ModBlocks.BLOCKS.register(id, () -> new PouredFluidBlock((FlowingFluid) source.get(),
                BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().strength(100.0F)
                        .pushReaction(PushReaction.DESTROY).noLootTable().liquid().sound(SoundType.EMPTY).lightLevel(state -> light), touch, ignites));
        FLUIDS.register(id, () -> new PouredFluid.Source(properties(type, source, flowing, bucketSupplier, block)));
        FLUIDS.register(id + "_flowing", () -> new PouredFluid.Flowing(properties(type, source, flowing, bucketSupplier, block)));
        DeferredItem<BucketItem> bucket = ModItems.ITEMS.register(id + "_bucket",
                () -> new BucketItem(source.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        Entry entry = new Entry(id, name, tint, type, source, flowing, bucket, block);
        ALL.add(entry);
        return entry;
    }

    private static BaseFlowingFluid.Properties properties(Supplier<? extends FluidType> type, Supplier<? extends Fluid> source,
                                                          Supplier<? extends Fluid> flowing, Supplier<? extends Item> bucket,
                                                          Supplier<? extends LiquidBlock> block) {
        return new BaseFlowingFluid.Properties(type, source, flowing).bucket(bucket).block(block);
    }

    /** Buckets by fluid id, for the fluid properties (which are built before the bucket items exist). */
    private static final class BucketHolder {
        static Item get(String id) {
            for (Entry entry : ALL) {
                if (entry.id().equals(id)) {
                    return entry.bucket().get();
                }
            }
            return Items.BUCKET;
        }
    }
}
