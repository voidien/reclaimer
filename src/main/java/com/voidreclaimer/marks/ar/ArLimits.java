package com.voidreclaimer.marks.ar;

import com.voidreclaimer.Config;

/**
 * What one computer may draw in the world for its player through the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II and AR"), as
 * {@code ar.getLimits()} reads it: the config's section {@code cc}. Shapes, triangles and groups are each computer's own ({@link ArScene}),
 * not shared over the player's computers as the HUD's lines are.
 *
 * @param shapes    {@code cc.arShapes}: shapes over all of one computer's groups
 * @param triangles {@code cc.arTriangles}: triangles over all of them, each kind counted as {@link ArShape.Kind#triangles}
 * @param groups    {@code cc.arGroups}: groups
 * @param rate      {@code cc.arRate}: changes a second, refused past it ({@code marks/ProgramRate})
 * @param distance  {@code cc.arDistance}: blocks from the player past which a shape is not drawn
 */
public record ArLimits(int shapes, int triangles, int groups, int rate, int distance) {
    /*
     * The three ceilings below keep the costliest scene they allow inside one packet (a custom payload to the client holds 1 MiB):
     * every group with the widest name and the longest vessel id, 511 ghost blocks with the longest ids and names and the most
     * properties, and one mesh of every triangle left, about 1,000 kB in all (ArSceneTest.theCostliestSceneAtTheHighestLimitsFitsOnePacket).
     */
    /** The highest {@code cc.arShapes} allows: what a scene's codec reads at most. */
    public static final int MOST_SHAPES = 512;
    /** The highest {@code cc.arTriangles} allows: what a mesh's codec reads at most. */
    public static final int MOST_TRIANGLES = 12_288;
    /** The highest {@code cc.arGroups} allows. */
    public static final int MOST_GROUPS = 128;

    /** The limits as the config sets them now; on the server. */
    public static ArLimits current() {
        return new ArLimits(Config.CC_AR_SHAPES.get(), Config.CC_AR_TRIANGLES.get(), Config.CC_AR_GROUPS.get(), Config.CC_AR_RATE.get(),
                Config.CC_AR_DISTANCE.get());
    }
}
