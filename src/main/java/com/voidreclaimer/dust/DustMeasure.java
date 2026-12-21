package com.voidreclaimer.dust;

/** Dust and millibuckets of the dust fluid ({@link DustFluid}), pure: the owner's answer of 2026-12-21, a bucket is 10 dust. */
public final class DustMeasure {
    /** Millibuckets in one dust. */
    public static final int MB_PER_DUST = 100;

    private DustMeasure() {}

    /** Dust in {@code mb} millibuckets. */
    public static float dust(int mb) {
        return mb / (float) MB_PER_DUST;
    }

    /** Whole millibuckets in {@code dust}, rounded down, with a hair of slack for a float that is one short; 0 for none or a bad number. */
    public static int millibuckets(float dust) {
        if (!(dust > 0f) || Float.isInfinite(dust)) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(dust * MB_PER_DUST + 1.0e-3));
    }
}
