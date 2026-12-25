package com.voidreclaimer.hull;

import com.mojang.serialization.MapCodec;

/**
 * A railing for a deck's edge or across it, on any face: put up, added to and taken down line by line as {@link TrimBlock trim} is, but a block
 * high and in the way. A look and a fence, no more.
 */
public class RailingBlock extends TrimBlock {
    public static final MapCodec<RailingBlock> CODEC = simpleCodec(RailingBlock::new);

    public RailingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends RailingBlock> codec() {
        return CODEC;
    }

    @Override
    protected int height() {
        return 16;
    }
}
