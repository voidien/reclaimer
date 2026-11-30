package com.voidreclaimer.compat.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.ExtractorReading;
import com.voidreclaimer.blackhole.MatterExtractorBlockEntity;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.GenericPeripheral;

/**
 * Lua functions of the Matter Extractor (CC: Tweaked generic peripheral; black holes Phase 6 PR 5): whether its casing is formed and the
 * Forge Energy it holds. What it is working, its rate and why not come with the server pass (PR 6).
 */
public final class MatterExtractorPeripheral implements GenericPeripheral {
    @Override
    public String id() {
        return VoidReclaimer.id("matter_extractor").toString();
    }

    /** Whether its 3 x 3 x 3 casing is formed. */
    @LuaFunction(mainThread = true)
    public final boolean isFormed(MatterExtractorBlockEntity extractor) {
        return extractor.formed();
    }

    /** Forge Energy it holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergy(MatterExtractorBlockEntity extractor) {
        return extractor.stored();
    }

    /** The most it holds. */
    @LuaFunction(mainThread = true)
    public final long getEnergyCapacity(MatterExtractorBlockEntity extractor) {
        return extractor.capacity();
    }

    /**
     * Where its vessel stood at the last pass, once a second: {@code "orbit"}, {@code "held"} or {@code "none"}; nil when it is aboard no
     * vessel, no black hole's pull reaches it, it is not formed, or no pass has read it yet.
     */
    @LuaFunction(mainThread = true)
    @Nullable
    public final String getStanding(MatterExtractorBlockEntity extractor) {
        ExtractorReading reading = extractor.reading();
        return Double.isNaN(reading.depth()) ? null : reading.standing().name().toLowerCase(Locale.ROOT);
    }

    /**
     * The share of its black hole kind's full yield it earned at the last pass: 1 for a held station alone at the inner band's edge, twice
     * that in orbit by default; 0 when something stops it.
     */
    @LuaFunction(mainThread = true)
    public final double getShare(MatterExtractorBlockEntity extractor) {
        return extractor.reading().share();
    }

    /** The loot rolls a minute it earned at the last pass: its share of its kind's yield. */
    @LuaFunction(mainThread = true)
    public final double getRate(MatterExtractorBlockEntity extractor) {
        return extractor.reading().rollsPerMinute();
    }

    /** How many extractors worked the same black hole at the last pass, this one among them; 0 when something stops it. */
    @LuaFunction(mainThread = true)
    public final int getSharing(MatterExtractorBlockEntity extractor) {
        return extractor.reading().sharing();
    }

    /**
     * What stopped it at the last pass, as a name ({@code "not_formed"}, {@code "no_vessel"}, {@code "no_black_hole"},
     * {@code "not_in_orbit_or_held"}, {@code "yields_nothing"}, {@code "out_of_band"}, {@code "full"}, {@code "unpowered"}); nil while it
     * works.
     */
    @LuaFunction(mainThread = true)
    @Nullable
    public final String getWhyNot(MatterExtractorBlockEntity extractor) {
        ExtractorReading reading = extractor.reading();
        return reading.working() ? null : reading.why().name().toLowerCase(Locale.ROOT);
    }

    /**
     * The dust in its store: dust kind id to amount, kinds it holds none of left out. Its items are read and moved by CC's own inventory
     * methods ({@code list}, {@code pushItems}), on the same peripheral.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Double> getDust(MatterExtractorBlockEntity extractor) {
        Map<String, Double> out = new LinkedHashMap<>();
        extractor.dust().amounts().forEach((kind, amount) -> out.put(kind.toString(), (double) amount));
        return out;
    }

    /** The most of each dust kind its store holds (a Dust Tank's, {@code dust.tankCapacity}). */
    @LuaFunction(mainThread = true)
    public final double getDustCapacity(MatterExtractorBlockEntity extractor) {
        return MatterExtractorBlockEntity.dustCapacity();
    }

    /** How many items wait for room in its output: while any wait, it is full. */
    @LuaFunction(mainThread = true)
    public final int getWaiting(MatterExtractorBlockEntity extractor) {
        return extractor.waiting().stream().mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
    }
}
