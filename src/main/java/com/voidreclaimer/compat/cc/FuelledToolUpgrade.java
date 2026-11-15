package com.voidreclaimer.compat.cc;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.voidreclaimer.VoidReclaimer;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.ITurtleUpgrade;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import dan200.computercraft.api.turtle.TurtleSide;
import dan200.computercraft.api.turtle.TurtleUpgradeType;
import dan200.computercraft.api.turtle.TurtleVerb;
import dan200.computercraft.api.upgrades.UpgradeType;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * A turtle tool that burns fuel to dig (CC track, the owner's answer "A fuel cost" for the Drilling Turtle): the upgrade type
 * {@code void_reclaimer:fuelled_tool}. Its datapack entry ({@code computercraft/turtle_upgrade/*.json}) is CC's own {@code computercraft:tool}
 * entry, every field read by CC's own tool codec, plus {@code fuel}: what one block dug costs (default 1, 0 for none). The tool itself is CC's: this
 * wraps it and hands every call on, so it digs, drops and wears as CC's tool does. A dig needs the fuel before it starts (a turtle short of it
 * gets "Out of fuel" and digs nothing), and is charged only when a block came out. An attack is free, and so is everything when CC's
 * {@code need_fuel} is off or the turtle is creative ({@link ITurtleAccess#isFuelNeeded()}). An addon or datapack gives any tool a fuel cost by
 * writing its entry with this type.
 */
public final class FuelledToolUpgrade implements ITurtleUpgrade {
    /** CC's own tool type, whose codec reads every field but {@code fuel}. */
    static final ResourceLocation CC_TOOL = ResourceLocation.fromNamespaceAndPath("computercraft", "tool");
    private static final Codec<Integer> FUEL = Codec.intRange(0, 100_000);
    private static final String FUEL_KEY = "fuel";

    public static final MapCodec<FuelledToolUpgrade> CODEC = new MapCodec<>() {
        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) {
            return Stream.concat(tool().keys(ops), Stream.of(ops.createString(FUEL_KEY)));
        }

        @Override
        public <T> DataResult<FuelledToolUpgrade> decode(DynamicOps<T> ops, MapLike<T> input) {
            T fuel = input.get(FUEL_KEY);
            DataResult<Integer> cost = fuel == null ? DataResult.success(1) : FUEL.parse(ops, fuel);
            return tool().decode(ops, input).flatMap(tool -> cost.map(perBlock -> new FuelledToolUpgrade(tool, perBlock)));
        }

        @Override
        public <T> RecordBuilder<T> encode(FuelledToolUpgrade input, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            return tool().encode(input.tool, ops, prefix).add(FUEL_KEY, FUEL.encodeStart(ops, input.fuel));
        }

        @Override
        public String toString() {
            return "FuelledToolUpgrade";
        }
    };

    public static final UpgradeType<FuelledToolUpgrade> TYPE = UpgradeType.create(CODEC);

    private final ITurtleUpgrade tool;
    private final int fuel;

    FuelledToolUpgrade(ITurtleUpgrade tool, int fuel) {
        this.tool = tool;
        this.fuel = fuel;
    }

    /** CC's tool codec, looked up when first needed: CC registers its upgrade types before any datapack is read. */
    @SuppressWarnings("unchecked")
    static MapCodec<ITurtleUpgrade> tool() {
        Registry<UpgradeType<? extends ITurtleUpgrade>> types =
                (Registry<UpgradeType<? extends ITurtleUpgrade>>) BuiltInRegistries.REGISTRY.get(ITurtleUpgrade.typeRegistry().location());
        UpgradeType<? extends ITurtleUpgrade> type = types == null ? null : types.get(CC_TOOL);
        if (type == null) {
            throw new IllegalStateException(VoidReclaimer.MOD_ID + ": CC: Tweaked has no turtle upgrade type " + CC_TOOL);
        }
        return (MapCodec<ITurtleUpgrade>) type.codec();
    }

    /** What one block dug costs. */
    public int fuel() {
        return fuel;
    }

    @Override
    public UpgradeType<FuelledToolUpgrade> getType() {
        return TYPE;
    }

    @Override
    public TurtleCommandResult useTool(ITurtleAccess turtle, TurtleSide side, TurtleVerb verb, Direction direction) {
        if (verb != TurtleVerb.DIG || fuel <= 0 || !turtle.isFuelNeeded()) {
            return tool.useTool(turtle, side, verb, direction);
        }
        if (turtle.getFuelLevel() < fuel) {
            return TurtleCommandResult.failure("Out of fuel");
        }
        TurtleCommandResult result = tool.useTool(turtle, side, verb, direction);
        if (result.isSuccess()) {
            turtle.consumeFuel(fuel);
        }
        return result;
    }

    @Override
    public TurtleUpgradeType getUpgradeType() {
        return tool.getUpgradeType();
    }

    @Nullable
    @Override
    public IPeripheral createPeripheral(ITurtleAccess turtle, TurtleSide side) {
        return tool.createPeripheral(turtle, side);
    }

    @Override
    public void update(ITurtleAccess turtle, TurtleSide side) {
        tool.update(turtle, side);
    }

    @Override
    public DataComponentPatch getPersistedData(DataComponentPatch upgradeData) {
        return tool.getPersistedData(upgradeData);
    }

    @Override
    public Component getAdjective() {
        return tool.getAdjective();
    }

    @Override
    public ItemStack getCraftingItem() {
        return tool.getCraftingItem();
    }

    @Override
    public ItemStack getUpgradeItem(DataComponentPatch upgradeData) {
        return tool.getUpgradeItem(upgradeData);
    }

    @Override
    public DataComponentPatch getUpgradeData(ItemStack stack) {
        return tool.getUpgradeData(stack);
    }

    @Override
    public boolean isItemSuitable(ItemStack stack) {
        return tool.isItemSuitable(stack);
    }
}
