package com.voidreclaimer.debug.showcase.bodies;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.debug.TestScenes;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A full preset body of one chassis ({@link Bodies#preset}), parked as a Remote Shell for whoever built the showcase: walk round it, or
 * link to it from the Uplink Seat. Each wears its own paint, so the casings, accents and tints are seen.
 */
final class ShellExhibit extends BodiesExhibit {
    /** Facing east, along the row: the side shows from the visitors' place. */
    static final float EAST = -90f;
    /** Facing north, towards the visitors. */
    static final float NORTH = 180f;

    private final int span;
    private final Supplier<ResourceKey<Chassis>> chassis;
    private final Supplier<Item> item;
    private final Supplier<Cosmetics> paint;
    private final Footprint bounds;
    private final Vec3 place;
    private final float yaw;
    private final int floorX;
    private final int floorZ;
    private final boolean plinth;
    private final TestScenes.View view;
    private final List<String> label;

    private ShellExhibit(String id, int slot, int span, Supplier<ResourceKey<Chassis>> chassis, Supplier<Item> item, Supplier<Cosmetics> paint,
                         Footprint bounds, Vec3 at, float yaw, boolean plinth, TestScenes.View view, List<String> label) {
        super(id, slot);
        this.span = span;
        this.chassis = chassis;
        this.item = item;
        this.paint = paint;
        this.bounds = bounds;
        this.place = at;
        this.yaw = yaw;
        this.floorX = Math.min(-bounds.minX(), bounds.maxX()) - 1;
        this.floorZ = Math.min(-bounds.minZ(), bounds.maxZ()) - 1;
        this.plinth = plinth;
        this.view = view;
        this.label = label;
    }

    static ShellExhibit drone() {
        return new ShellExhibit("shell_drone", 0, 1, () -> BuiltinBodies.DRONE, () -> ModItems.DRONE_SHELL.get(),
                () -> Cosmetics.DEFAULT.withTint(0xFFD9A0).withTrail(Cosmetics.EMBER),
                new Footprint(-10, -2, -10, 9, 8, 9), new Vec3(0.5, 1.2, 0.5), NORTH, true,
                view(0, 2.5, -6, 10f),
                List.of("Drone shell: size class Drone, scale 0.4.",
                        "Where every AI starts: tiny, light, cheap.",
                        "It fits through any gap: good for scouting",
                        "and for mining small rock with its tools.",
                        "A whole model: paint it with a tint.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit drone"));
    }

    static ShellExhibit mech() {
        return new ShellExhibit("shell_mech", 1, 1, () -> BuiltinBodies.MECH, () -> ModItems.MECH_SHELL.get(),
                () -> new Cosmetics(Cosmetics.COPPER, 0xFF8040, Cosmetics.PLASMA).withTint(0xB8FFD0),
                new Footprint(-10, -2, -10, 9, 8, 9), new Vec3(0.5, 0.0, 0.5), NORTH, false,
                view(0, 3, -8, 10f),
                List.of("Mech shell: size class Mech, scale 1.2.",
                        "A walking frame: legs where there is gravity,",
                        "and 1.4 times a Drone's speed in space.",
                        "Hands for tools, more mounts, Mk II parts.",
                        "Unlocks at Expansion (200 of one dust).",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit mech"));
    }

    static ShellExhibit ship() {
        return new ShellExhibit("shell_ship", 2, 1, () -> BuiltinBodies.SHIP, () -> ModItems.SHIP_SHELL.get(), ShellExhibit::shipPaint,
                new Footprint(-16, -2, -14, 15, 14, 13), new Vec3(0.5, 4.0, 0.5), EAST, false,
                view(0, 8, -24, 12f),
                List.of("Frigate shell: size class Frigate, scale 3.",
                        "Built from parts, so it shows every casing,",
                        "accent and section paint (Body tab). Fast:",
                        "3 times a Drone, with room for big modules",
                        "and the Uplink module. Too big for a portal:",
                        "it stays in orbit and sends a Shuttle down.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit ship"));
    }

    static ShellExhibit shuttle() {
        return new ShellExhibit("shell_shuttle", 3, 1, () -> BuiltinBodies.SHUTTLE, () -> ModItems.SHUTTLE_SHELL.get(),
                () -> new Cosmetics(Cosmetics.BRASS, 0x40FFB0, Cosmetics.ACCENT).withTint(0xC0D8FF),
                new Footprint(-14, -2, -12, 13, 10, 11), new Vec3(0.5, 1.0, 0.5), EAST, false,
                view(0, 6, -22, 12f),
                List.of("Shuttle shell: size class Shuttle, scale 2.",
                        "The fastest body, 4 times a Drone, at the",
                        "Frigate's rank: it takes the same parts.",
                        "Small enough for the Atmospheric Portal,",
                        "so it is the body that goes down to Earth.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit shuttle"));
    }

    /** The Titan is about 61 blocks long, 67 with its flames, 32 across and 22 high: two slots, side on along the row. */
    static ShellExhibit titan() {
        return new ShellExhibit("shell_titan", 4, 2, () -> BuiltinBodies.TITAN, () -> ModItems.TITAN_SHELL.get(),
                () -> new Cosmetics(Cosmetics.ANDESITE, 0xFFE070, Cosmetics.PLASMA),
                new Footprint(-44, -2, -26, 43, 26, 25), new Vec3(0.5, 1.0, 0.5), EAST, false,
                view(0, 22, -78, 12f),
                List.of("Titan shell: size class Titan, scale 8.",
                        "About 61 blocks long. It holds the most by",
                        "far (4 times the dust per pod) and comes",
                        "apart: J flies the drive off the saucer.",
                        "It stays in orbit; send a Shuttle to Earth.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit titan"));
    }

    /** The Ship's paint: brass with a warm accent, and other casings and accents on a few sections, so each pass shows. */
    private static Cosmetics shipPaint() {
        Cosmetics paint = new Cosmetics(Cosmetics.BRASS, 0xFF6A3D, Cosmetics.EMBER);
        paint = paint.withPaint("bow", new Cosmetics.SectionPaint(Optional.of(Cosmetics.COPPER), Optional.empty()));
        paint = paint.withPaint("bridge", new Cosmetics.SectionPaint(Optional.of(casing("mind_black")), Optional.of(0x7FD4FF)));
        paint = paint.withPaint("wing_port", new Cosmetics.SectionPaint(Optional.of(casing("ark_white")), Optional.empty()));
        paint = paint.withPaint("wing_starboard", new Cosmetics.SectionPaint(Optional.of(casing("ark_white")), Optional.empty()));
        for (int i = 1; i <= 4; i++) {
            paint = paint.withPaint("nacelle_" + i, new Cosmetics.SectionPaint(Optional.of(casing("hazard_stripes")), Optional.of(0xFFD040)));
        }
        paint = paint.withPaint("dorsal_spine", new Cosmetics.SectionPaint(Optional.of(casing("fugitive_rust")), Optional.empty()));
        return paint;
    }

    private static ResourceKey<Casing> casing(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.CASING, VoidReclaimer.id(name));
    }

    private static TestScenes.View view(double x, double y, double z, float pitch) {
        return new TestScenes.View(new Vec3(x + 0.5, y, z + 0.5), 0f, pitch);
    }

    /** The body this exhibit's shell wears. */
    BodyData body() {
        return Bodies.preset(chassis.get(), true).withCosmetics(paint.get());
    }

    @Override
    public int span() {
        return span;
    }

    @Override
    public Footprint bounds() {
        return bounds;
    }

    @Override
    public boolean needsEntities() {
        return true;
    }

    @Override
    public List<String> label() {
        return label;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(item.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(floorX, floorZ);
        if (plinth) {
            plan.block(0, 0, 0, pale());
        }
        plan.spawn(id() + "'s shell", at -> Shells.stand(at, 0, body(), place, yaw));
    }

    @Override
    public TestScenes.View view(Site site) {
        return new TestScenes.View(Vec3.atLowerCornerOf(site.anchor()).add(view.at()), view.yaw(), view.pitch());
    }

    @Override
    public List<String> check(Site site) {
        return Shells.check(site, 0, HostRole.SHELL, body());
    }
}
