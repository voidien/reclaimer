package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.hull.HatchMesh;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.junit.jupiter.api.Test;

/**
 * A Sliding Hatch's model as the chunk mesh sees it: the panel only when its block entity says the door is shut and still, nothing when
 * asked without that word, and each mesh build that reads it is told to the hand-off ({@link HatchMesh}).
 */
class SlidingHatchModelTest {
    private static final BakedQuad PANEL = new BakedQuad(new int[32], -1, Direction.NORTH, null, false);

    /** The block's own model: one quad on every side. */
    private static final BakedModel BLOCK = new BakedModel() {
        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
            return List.of(PANEL);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return null;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    };

    private static ModelData asked(HatchMesh.Snapshot snapshot) {
        return ModelData.of(HatchMesh.PROPERTY, snapshot);
    }

    @Test
    void itDrawsTheBlocksOwnQuadsOnlyWhenTheHatchSaysSo() {
        // Asked with no layer (as the block-breaking overlay asks), so no render type is loaded here: the rule itself is HatchMesh's.
        SlidingHatchModel model = new SlidingHatchModel(BLOCK);
        HatchMesh mesh = new HatchMesh();
        assertEquals(List.of(), model.getQuads(null, Direction.NORTH, RandomSource.create(), asked(mesh.snapshot()), null), "moving or open: nothing");
        mesh.enter();
        assertEquals(List.of(PANEL), model.getQuads(null, Direction.NORTH, RandomSource.create(), asked(mesh.snapshot()), null), "shut and still: the panel");
        assertFalse(mesh.hidden(FrameClock.frame() + 100), "no layer, no mesh build: the renderer still draws it");
    }

    @Test
    void askedWithoutTheHatchsWordItDrawsNothing() {
        SlidingHatchModel model = new SlidingHatchModel(BLOCK);
        assertEquals(List.of(), model.getQuads(null, null, RandomSource.create(), ModelData.EMPTY, null));
        assertEquals(List.of(), model.getQuads(null, null, RandomSource.create()), "the plain ask has no model data");
    }

    @Test
    void theRendererDrawsTheBlocksOwnModel() {
        assertSame(BLOCK, SlidingHatchModel.unwrap(new SlidingHatchModel(BLOCK)));
        assertSame(BLOCK, SlidingHatchModel.unwrap(BLOCK));
    }
}
