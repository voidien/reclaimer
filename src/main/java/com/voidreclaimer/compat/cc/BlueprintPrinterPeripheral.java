package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blueprint.BlueprintPrinterBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;

/** Lua functions of the Blueprint Printer (CC: Tweaked generic peripheral): what it is doing, its power, and a pause. */
public final class BlueprintPrinterPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("blueprint_printer").toString();
    }

    /** What it is doing: {@code printing}, {@code done}, {@code missing}, {@code no_power}, {@code paused}... */
    @LuaFunction(mainThread = true)
    public final String getStatus(BlueprintPrinterBlockEntity printer) {
        return printer.status().id();
    }

    /** Forge Energy in the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergy(BlueprintPrinterBlockEntity printer) {
        return printer.storedEnergy();
    }

    /** The size of the buffer. */
    @LuaFunction(mainThread = true)
    public final int getEnergyCapacity(BlueprintPrinterBlockEntity printer) {
        return printer.energyCapacity();
    }

    /** Forge Energy each block it prints costs. */
    @LuaFunction(mainThread = true)
    public final int getEnergyUse(BlueprintPrinterBlockEntity printer) {
        return printer.energyPerBlock();
    }

    /** How far from it a cell may be, in blocks. */
    @LuaFunction(mainThread = true)
    public final double getRange(BlueprintPrinterBlockEntity printer) {
        return printer.range();
    }

    /** The id of the first item its last pass could not find in the storage beside it, or nil. */
    @LuaFunction(mainThread = true)
    @Nullable
    public final String getMissing(BlueprintPrinterBlockEntity printer) {
        return printer.missing().isEmpty() ? null : BuiltInRegistries.ITEM.getKey(printer.missing().getItem()).toString();
    }

    /** Cells of the schematic left to fill, in reach or not, as of its last pass. */
    @LuaFunction(mainThread = true)
    public final int getLeft(BlueprintPrinterBlockEntity printer) {
        return printer.left();
    }

    /** Blocks it has printed. */
    @LuaFunction(mainThread = true)
    public final int getPrinted(BlueprintPrinterBlockEntity printer) {
        return printer.printed();
    }

    /** Whether a computer has paused it (a redstone signal pauses it too, without this). */
    @LuaFunction(mainThread = true)
    public final boolean isPaused(BlueprintPrinterBlockEntity printer) {
        return printer.paused();
    }

    /** Pauses it, or lets it go on. */
    @LuaFunction(mainThread = true)
    public final void setPaused(BlueprintPrinterBlockEntity printer, boolean paused) {
        printer.setPaused(paused);
    }
}
