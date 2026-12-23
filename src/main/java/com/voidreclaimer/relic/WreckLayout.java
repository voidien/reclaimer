package com.voidreclaimer.relic;

import com.voidreclaimer.api.relic.RelicShape;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;

/**
 * A built wreck's parts, before it is turned and set in the world: its shape, the damage done to it, its crawlspace and where its heavy
 * parts stand. Pure, so a unit test counts over many seeds what {@link Relics#build} makes.
 *
 * @param cells what is left of the shape, without its crawlspace's blocks
 * @param crawl its crawlspace, or null
 * @param heavy where its heavy parts stand, in the design's order; fewer than asked when it has fewer such spots
 */
public record WreckLayout(List<RelicShape.Cell> cells, @Nullable Crawlspace.Cut crawl, List<BlockPos> heavy) {
    /**
     * @param seed       the wreck's seed and its design's name together
     * @param crawlspace whether its design has one
     * @param heavyParts how many heavy parts its design has
     */
    public static WreckLayout of(RelicShape shape, int minLength, int maxLength, float damage, boolean crawlspace, int heavyParts, long seed) {
        RandomSource random = RandomSource.create(seed);
        int length = Math.min(minLength, maxLength) + random.nextInt(Math.abs(maxLength - minLength) + 1);
        List<RelicShape.Cell> damaged = RelicDamage.apply(shape.build(random, length), damage, length, random,
                part -> RelicShape.LOCKER.equals(part) || RelicShape.CORE.equals(part));
        // A crawlspace after the damage, so time has not filled it in; null when the design has none or the wreck has no room for one. It
        // draws from a random of its own, so the rest of the wreck is built as it was before crawlspaces.
        Crawlspace.Cut crawl = crawlspace ? Crawlspace.cut(damaged, RandomSource.create(seed + Crawlspace.SEED)) : null;
        List<RelicShape.Cell> cells = crawl == null ? damaged : crawl.cells();
        // Heavy parts last, from the same random after everything else drew from it, so a design without them is built as before.
        return new WreckLayout(cells, crawl, HeavyParts.spots(cells, heavyParts, random, crawl == null ? Set.of() : Set.copyOf(crawl.path()),
                crawl == null ? null : crawl.cache()));
    }
}
