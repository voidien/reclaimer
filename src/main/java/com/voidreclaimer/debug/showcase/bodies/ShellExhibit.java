package com.voidreclaimer.debug.showcase.bodies;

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
import java.util.function.Supplier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A full preset body of one chassis ({@link Bodies#preset}), parked as a Remote Shell for whoever built the showcase: walk round it, or
 * link to it from the Uplink Seat. Each wears its own paint, so the accents and tints are seen.
 */
final class ShellExhibit extends BodiesExhibit {
    /** Facing north, towards the visitors. */
    static final float NORTH = 180f;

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

    private ShellExhibit(String id, int slot, Supplier<ResourceKey<Chassis>> chassis, Supplier<Item> item, Supplier<Cosmetics> paint,
                         Footprint bounds, Vec3 at, float yaw, boolean plinth, TestScenes.View view, List<String> label) {
        super(id, slot);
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
        return new ShellExhibit("shell_drone", 0, () -> BuiltinBodies.DRONE, () -> ModItems.DRONE_SHELL.get(),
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

    static ShellExhibit diver() {
        return new ShellExhibit("shell_diver", 3, () -> BuiltinBodies.DIVER, () -> ModItems.DIVER_SHELL.get(),
                () -> Cosmetics.DEFAULT.withTint(0x9FE8FF).withTrail(Cosmetics.EMBER),
                new Footprint(-10, -2, -10, 9, 8, 9), new Vec3(0.5, 0.0, 0.5), NORTH, false,
                view(0, 2.5, -6, 10f),
                List.of("Diver shell: size class Diver, scale 0.68.",
                        "A diving suit about 1.2 blocks tall: it walks,",
                        "holds two tools and flies 1.2 times as fast",
                        "as a Drone. A Core Mk I runs its parts; from",
                        "a Core Mk II on the suit is a clean one.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit diver"));
    }

    static ShellExhibit mech() {
        return new ShellExhibit("shell_mech", 1, () -> BuiltinBodies.MECH, () -> ModItems.MECH_SHELL.get(),
                () -> new Cosmetics(Cosmetics.COPPER, 0xFF8040, Cosmetics.PLASMA).withTint(0xB8FFD0),
                new Footprint(-10, -2, -10, 9, 8, 9), new Vec3(0.5, 0.0, 0.5), NORTH, false,
                view(0, 3, -8, 10f),
                List.of("Mech shell: size class Mech, scale 1.0.",
                        "A walking frame: legs where there is gravity,",
                        "and 1.4 times a Drone's speed in space.",
                        "Hands for tools, more mounts, Mk II parts.",
                        "Unlocks at Expansion (200 of one dust).",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Become one: /void_reclaimer showcase kit mech"));
    }

    /** About 9 blocks tall and 5 across the arms, facing the visitors. */
    static ShellExhibit colossus() {
        return new ShellExhibit("shell_colossus", 2, () -> BuiltinBodies.COLOSSUS, () -> ModItems.COLOSSUS_SHELL.get(),
                () -> new Cosmetics(Cosmetics.BRASS, 0x40FFB0, Cosmetics.ACCENT).withTint(0xC0D8FF),
                new Footprint(-12, -2, -12, 11, 14, 11), new Vec3(0.5, 0.0, 0.5), NORTH, false,
                view(0, 6, -20, 6f),
                List.of("Colossus shell: size class Colossus, scale 5.",
                        "The Mech's shape about 9 blocks tall, with",
                        "heavy pieces of its own. Holds twice the dust",
                        "per pod and flies at 2 times a Drone's speed.",
                        "Too big for a portal: it stays in orbit and",
                        "sends a Mech down. Unlocks at Starship.",
                        "Link to it from the Uplink Seat (slot 6).",
                        "Kit: /void_reclaimer showcase kit colossus"));
    }

    private static TestScenes.View view(double x, double y, double z, float pitch) {
        return new TestScenes.View(new Vec3(x + 0.5, y, z + 0.5), 0f, pitch);
    }

    /** The body this exhibit's shell wears. */
    BodyData body() {
        return Bodies.preset(chassis.get(), true).withCosmetics(paint.get());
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
