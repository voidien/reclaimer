package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.BlackHoleNearPayload;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Instrument interference near a black hole (IDEA-007, the owner's answer n1207a-black-hole-sound: "HUD static and crackle"): specks of
 * static over the whole HUD, and a crackle ({@code client/sound/AmbienceSounds}), both growing with the hole's pull on the body. Nothing
 * outside its reach; full at its edge. From what the server told of the black hole near ({@link ClientBlackHole}). A player who would
 * rather not see it hides the layer {@code black_hole_static} with {@code hud.hiddenLayers}.
 */
public final class BlackHoleInterference {
    public static final ResourceLocation ID = VoidReclaimer.id("black_hole_static");
    /** The most specks on the screen at once, at full strength on a large screen: few enough to keep the HUD readable. */
    static final int MOST_SPECKS = 400;
    /** One speck per this many GUI pixels of screen at full strength, before {@link #MOST_SPECKS} caps it. */
    private static final int PIXELS_PER_SPECK = 60;

    private BlackHoleInterference() {}

    /**
     * How strong the interference is, 0 to 1, for a body {@code distance} blocks from a black hole's middle with its edge {@code edge}
     * blocks round and its pull reaching {@code reach} blocks: the pull (GM over the distance squared) as a share of the way from its
     * strength at the reach (0) to its strength at the edge (1). 0 with no hole near (an edge of 0) or out of reach; 1 at or inside the
     * edge. So it stays faint through most of the reach and climbs steeply near the edge, as the pull does.
     */
    public static double strength(double distance, double edge, double reach) {
        if (edge <= 0.0 || reach <= edge || distance >= reach) {
            return 0.0;
        }
        if (distance <= edge) {
            return 1.0;
        }
        double atReach = (edge / reach) * (edge / reach);
        double here = (edge / distance) * (edge / distance);
        return (here - atReach) / (1.0 - atReach);
    }

    /** How many specks of static a {@code width} by {@code height} GUI screen shows at {@code strength}: none at 0. */
    static int specks(double strength, int width, int height) {
        if (strength <= 0.0) {
            return 0;
        }
        return (int) Math.min(MOST_SPECKS, Math.ceil(strength * width * height / PIXELS_PER_SPECK));
    }

    /** The interference the local camera's body feels now: 0 out of deep space or with no hole near. */
    public static double now() {
        Minecraft mc = Minecraft.getInstance();
        Entity body = mc.getCameraEntity();
        if (body == null || !ModDimensions.isDeepSpace(body.level())) {
            return 0.0;
        }
        BlackHoleNearPayload hole = ClientBlackHole.get();
        // From the middle of the body's box, as the black hole row measures it (BlackHoleHudLine).
        double distance = body.getBoundingBox().getCenter().distanceTo(new Vec3(hole.x(), hole.y(), hole.z()));
        return strength(distance, hole.edge(), hole.reach());
    }

    /** The GUI layer: specks over the whole screen, a new scatter each game tick, and a torn line or two past half strength. */
    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.level == null) {
            return;
        }
        double strength = now();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int count = specks(strength, width, height);
        if (count == 0) {
            return;
        }
        RandomSource random = RandomSource.create(mc.level.getGameTime() * 31L + 7L);
        int alpha = (int) (40 + 120 * strength);
        for (int i = 0; i < count; i++) {
            int x = random.nextInt(width);
            int y = random.nextInt(height);
            int grey = 160 + random.nextInt(96);
            int colour = alpha << 24 | grey << 16 | grey << 8 | grey;
            graphics.fill(x, y, x + 1 + random.nextInt(2), y + 1, colour);
        }
        if (strength > 0.5) {
            int lines = strength > 0.85 ? 2 : 1;
            for (int i = 0; i < lines; i++) {
                int y = random.nextInt(height);
                graphics.fill(0, y, width, y + 1, (alpha / 3) << 24 | 0xD0D0D0);
            }
        }
    }
}
