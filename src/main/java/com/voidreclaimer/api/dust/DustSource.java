package com.voidreclaimer.api.dust;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * A block that holds dust outside any body and pays it to a Fabricator's job, and gives a Powered Press touching it its Metallic dust (the owner's answer of 2026-11-14: "dust stored in a
 * block, as a tank the Fabricator draws from"). The Dust Tank block (a PR of its own) is the first; an addon's block offers one the same
 * way, through the block capability {@link DustSources#BLOCK}.
 *
 * <p>Both ways are all or nothing, and {@code simulate} changes nothing, so a caller can ask first: a Fabricator pays a job from
 * several sources by asking each what it can give, and only then taking.
 *
 * <p>For whoever implements it: it is called on the logical server's thread only, so a lookup on a client level is no authority. A real
 * take or give must mark its holder changed ({@code BlockEntity#setChanged}), or the dust is lost with the next save. The {@code amounts}
 * map belongs to the caller: do not keep it or change it. An amount that is negative, NaN or infinite is refused like one the source
 * cannot cover (false, nothing changed), and so is a null map or key. {@link #held} is a snapshot: a later take does not change it.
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
