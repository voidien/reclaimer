package com.voidreclaimer.api.dust;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * A block that holds dust outside any body and pays it to a Fabricator's job (the owner's answer of 2026-11-14: "dust stored in a
 * block, as a tank the Fabricator draws from"). The Dust Tank is the first; an addon's block offers one the same way, through the block
 * capability {@link DustSources#BLOCK}.
 *
 * <p>Both ways are all or nothing, and {@code simulate} changes nothing, so a caller can ask first: a Fabricator pays a job from
 * several sources by asking each what it can give, and only then taking.
 */
public interface DustSource {
    /** What it holds now, per dust kind. */
    DustView held();

    /**
     * Takes exactly {@code amounts} (dust kind to amount, none negative): false, and nothing taken, when it holds less of any kind.
     * With {@code simulate} it only says whether it could.
     */
    boolean take(Map<ResourceLocation, Float> amounts, boolean simulate);

    /**
     * Puts {@code amounts} back (a cancelled job's dust, say): false, and nothing put, when it has no room for all of it. With
     * {@code simulate} it only says whether it could.
     */
    boolean give(Map<ResourceLocation, Float> amounts, boolean simulate);
}
