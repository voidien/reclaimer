package com.voidreclaimer.api.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Fired on the game bus (server side) just before a Terraforming Spire pays for a Genesis Pulse: its charge is full, and it is about to
 * take the cost from its stock and fire. Change what it takes ({@link #setCatalysts}, {@link #setWater}, {@link #setSlurry}, {@link #setOxygen};
 * none below 0),
 * or cancel it: then nothing is taken, no pulse leaves and the charge ends, so the tower can be started again. The cost is taken whole or
 * not at all, so one larger than the stock takes nothing and fires no pulse. Starting a charge still needs the config's cost on hand; this
 * changes only what is taken when the pulse fires. Sectors are numbered {@code row * 4 + column} from the north-west.
 */
public class SpirePulseCostEvent extends Event implements ICancellableEvent {
    private final ServerLevel level;
    private final BlockPos spire;
    private final int sector;
    private int catalysts;
    private int water;
    private int slurry;
    private int oxygen;

    /** As before oxygen (2026-11-19): no oxygen taken. */
    public SpirePulseCostEvent(ServerLevel level, BlockPos spire, int sector, int catalysts, int water, int slurry) {
        this(level, spire, sector, catalysts, water, slurry, 0);
    }

    public SpirePulseCostEvent(ServerLevel level, BlockPos spire, int sector, int catalysts, int water, int slurry, int oxygen) {
        this.level = level;
        this.spire = spire;
        this.sector = sector;
        this.catalysts = catalysts;
        this.water = water;
        this.slurry = slurry;
        this.oxygen = oxygen;
    }

    public ServerLevel getLevel() {
        return level;
    }

    /** The Spire block, the tower's controller. */
    public BlockPos getSpire() {
        return spire;
    }

    /** The sector the pulse will restore. */
    public int getSector() {
        return sector;
    }

    /** Catalysts (items of {@code #void_reclaimer:spire/catalysts}) to take: the config's {@code terraform.catalysts} until changed. */
    public int getCatalysts() {
        return catalysts;
    }

    public void setCatalysts(int catalysts) {
        this.catalysts = Math.max(0, catalysts);
    }

    /** Millibuckets of Purified Water to take: the config's {@code terraform.water} until changed. */
    public int getWater() {
        return water;
    }

    public void setWater(int water) {
        this.water = Math.max(0, water);
    }

    /** Millibuckets of Bio-Nutrient Slurry to take: the config's {@code terraform.slurry} until changed. */
    public int getSlurry() {
        return slurry;
    }

    public void setSlurry(int slurry) {
        this.slurry = Math.max(0, slurry);
    }

    /** Millibuckets of oxygen ({@code #void_reclaimer:spire/oxygen}) to take: the config's {@code terraform.oxygen} until changed. */
    public int getOxygen() {
        return oxygen;
    }

    public void setOxygen(int oxygen) {
        this.oxygen = Math.max(0, oxygen);
    }
}
