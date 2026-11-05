package com.voidreclaimer.debug.showcase;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;

/** What goes in supply chests: items by id (empty if a mod is missing), fluids by the bucket, and the creative power sources. */
public final class Supplies {
    private Supplies() {}

    public static ItemStack of(ItemLike item, int count) {
        return new ItemStack(item, count);
    }

    /** An item by its id, or nothing if no mod gives it. */
    public static ItemStack of(String id, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    /** {@code count} buckets of {@code fluid}, one stack each, since buckets don't stack. */
    public static List<ItemStack> buckets(Fluid fluid, int count) {
        Item bucket = fluid.getBucket();
        return java.util.stream.IntStream.range(0, count).mapToObj(i -> new ItemStack(bucket)).toList();
    }

    /** Create's creative motor: rotation for anything, scrolled to the speed it needs. */
    public static ItemStack creativeMotor(int count) {
        return of("create:creative_motor", count);
    }

    /** Crafts and Additions' creative energy block: Forge Energy for anything it touches. */
    public static ItemStack creativeEnergy(int count) {
        return of("createaddition:creative_energy", count);
    }
}
