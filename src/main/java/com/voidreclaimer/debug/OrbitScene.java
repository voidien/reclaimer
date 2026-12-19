package com.voidreclaimer.debug;

import com.voidreclaimer.blackhole.BlackHoleField;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.blackhole.BuiltinBlackHoles;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code orbit} (the owner's ask of 2026-11-08): a test black hole ({@link DebugAttractor}, edge radius 8) at the
 * scene's centre, and three 5 x 5 iron decks with a Helm each, on circular orbits 30, 60 and 120 blocks out, a third of the way round
 * from each other. Laps of about 12, 35 and 99 seconds. Fly far enough away that they unload, come back, and they go on where they
 * were (`ship/motion/ShipResume`); sit at a Helm to ride one. Building again takes away the loaded decks and starts over.
 *
 * <p>{@code scene orbit aboard [30|60|120]} and {@code scene orbit shell [30|60|120]} (the owner's ask of 2026-12-01, the 30-block deck
 * when no radius is given) build the same scene with a Gravity Generator on the chosen deck, an endless FE source under it, its field
 * reaching the whole deck. Once the field is up (the generator lights in its first tick), {@code aboard} puts the player standing on that
 * deck, held by the field as any body is on a ship's, facing the black hole, and {@code shell} sets a Mech shell of the player's down
 * there, held the same way and on the player's list, while the player stays at the view above.
 *
 * <p>{@code scene orbit hole [aboard|shell [radius]]} (the owner's ask of 2026-12-10, after the black-hole audit) builds the same three decks
 * round the nearest small real black hole instead ({@link #goToHole}): {@link #HOLE_EDGES} edge radii out (the owner's answer: 3.5, 8 and 16;
 * 28, 64 and 128 blocks round a small hole of its kind's mass), at the circle's speed for that hole's real pull, named {@link #HOLE_PREFIX}
 * and the radius. The hole is real: it pulls bodies too, and a deck pushed inside its edge is gone with all aboard. So the view is past
 * its reach, straight over its middle, where every deck is still within 128 blocks across and stays loaded. Its {@code aboard} seats the
 * player at the deck's Helm ({@link #seatAtHelm}, the owner's Build it on n1212c-idea-orbit-scene-helm), ready to fly round the real
 * hole; the test hole's {@code aboard} still stands the player held on its deck.
 *
 * <p>{@code scene orbit launch} (the owner's ask of 2026-12-10) sets one deck at rest {@link #LAUNCH_EDGES} edge radii from that hole, with
 * a burn armed ({@link OrbitBurn}): it pushes itself, no harder than a Drone's thrust, to the circle's speed there and coasts on in orbit.
 */
public final class OrbitScene {
    public static final double EDGE = 8;
    public static final int[] RADII = {30, 60, 120};
    public static final String PREFIX = "Orbit Test ";
    /** The decks round a real black hole ({@code scene orbit hole}), in its edge radii: outside the point of no return (3) and the inner band (2), inside the reach (20). */
    public static final double[] HOLE_EDGES = {3.5, 8, 16};
    /** The names of the decks round a real black hole, before the radius in blocks. */
    public static final String HOLE_PREFIX = "Hole Orbit Test ";
    /** The name of {@code scene orbit launch}'s deck, before its radius in blocks. */
    public static final String LAUNCH_PREFIX = "Launch Test ";
    /** {@code scene orbit rock aboard}'s deck ({@link OrbitRockScene}), named this and its distance from the rock's middle. */
    public static final String ROCK_PREFIX = "Rock Orbit Test ";
    /** Edge radii out {@code scene orbit launch} sets its deck at rest: where the pull (about 1.7 blocks a second squared round a small hole) leaves the Drone's thrust the most room. */
    public static final double LAUNCH_EDGES = 8;
    /** Ticks from the rider standing held on the launch deck to its burn ({@code scene orbit launch aboard}): a second to stand at rest first. */
    public static final int ARM_AFTER_TICKS = 20;
    /** How many regions each way {@link #nearestSmall} looks for a small black hole. */
    public static final int HOLE_SEARCH_REGIONS = 4;
    /** What a shell {@code scene orbit shell} sets down carries: building again ends every one, wherever it drifted to. */
    public static final String SHELL_TAG = "void_reclaimer.orbit_shell";
    /** The field's radius on the chosen deck: from its edge, the whole deck and a body standing anywhere on it, and no other deck. */
    public static final int FIELD = 8;
    private static final int DECK_HALF = 2;
    /** Clear of the decks, the Helms and a rider, above and below the orbits' plane. */
    private static final int CLEAR_HALF_HEIGHT = 4;
    private static final int DECK_BLOCKS = 64;
    /** How far above the deck's top a body is put: a hair, so it is never set in the deck by the pose's rounding, and lands at once. */
    private static final double DROP = 0.05;

    private OrbitScene() {}

    /** A deck's start: {@code radius} out at {@code angle} round the centre, and the circular orbit's speed there, turning anticlockwise from above. */
    public record Start(String name, BlockPos at, Vec3 velocity) {}

    /**
     * What {@code scene orbit aboard|shell [radius]} adds to the plain scene: a field on the deck of {@code radius}, and the player held
     * on it, or with {@code shell} a shell of the player's. Round a real hole the player is seated at the deck's Helm, or with
     * {@code stand} held standing on the deck as round the test hole ({@code scene orbit hole aboard stand}, the owner's Build it on
     * n1212c-idea-scene-aboard-stand: a rejoin check of a guest on the deck in one command). With {@code take} the shell, once set down, is
     * taken over at once by the real link ({@code scene orbit shell [radius] take}, backlog n1201s-scene-orbit-shell-take: {@link Links#requestLink},
     * as {@code link force} asks it), so a takeover on a fast deck is one command. With {@code wake} ({@code scene orbit aboard [radius] wake},
     * backlog n1201f-orbit-aboard-wake) the player, stood on the deck before the decks are sent round, leaves the body there through its own
     * Uplink for a shell at the view, the decks go round, and the player wakes back on the fast deck ({@link OrbitWake}).
     */
    public record Ride(boolean shell, int radius, boolean stand, boolean take, boolean wake) {
        public Ride(boolean shell, int radius) {
            this(shell, radius, false, false);
        }

        public Ride(boolean shell, int radius, boolean stand, boolean take) {
            this(shell, radius, stand, take, false);
        }

        public Ride(boolean shell, int radius, boolean stand) {
            this(shell, radius, stand, false);
        }
    }

    /**
     * Where a body stands on a deck: the deck's top, a block in from its middle toward the black hole, looking at it ({@code yaw}); and
     * where the generator stands, at the deck's far edge from there, off the Helm and the body's spot.
     */
    public record Spot(BlockPos stand, BlockPos generator, float yaw) {}

    /** Whether a deck of the scene goes round at {@code radius}. */
    public static boolean hasDeck(int radius) {
        for (int r : RADII) {
            if (r == radius) {
                return true;
            }
        }
        return false;
    }

    /** The name of the deck at {@code radius}. */
    public static String deckName(int radius) {
        return deckName(PREFIX, radius);
    }

    /** The name of the deck at {@code radius} of the layout whose names start with {@code prefix}. */
    public static String deckName(String prefix, int radius) {
        return prefix + radius;
    }

    /** The three decks' starts round {@code centre}. */
    public static List<Start> starts(BlockPos centre) {
        return starts(Vec3.atCenterOf(centre), OrbitMath.strength(EDGE), RADII, PREFIX);
    }

    /**
     * The decks' starts round {@code centre}, pulled with {@code gm}: one at each of {@code radii}, a turn's share apart, at the block
     * nearest that point (as the test black hole's scene always placed them), named {@code prefix} and the radius.
     */
    public static List<Start> starts(Vec3 centre, double gm, int[] radii, String prefix) {
        List<Start> starts = new ArrayList<>();
        for (int i = 0; i < radii.length; i++) {
            double angle = i * 2 * Math.PI / radii.length;
            int radius = radii[i];
            BlockPos at = BlockPos.containing(centre.add(radius * Math.cos(angle), 0, radius * Math.sin(angle)));
            // From the block it actually starts at, so the speed fits that distance.
            Vec3 out = Vec3.atCenterOf(at).subtract(centre);
            double speed = OrbitMath.circularSpeed(gm, out.length());
            Vec3 along = new Vec3(-out.z, 0, out.x).normalize().scale(speed);
            starts.add(new Start(deckName(prefix, radius), at, along));
        }
        return starts;
    }

    /** The decks' radii round {@code hole}, in blocks: {@link #HOLE_EDGES} of its edge, as it is now. */
    public static int[] holeRadii(BlackHoles.Hole hole) {
        int[] radii = new int[HOLE_EDGES.length];
        for (int i = 0; i < radii.length; i++) {
            radii[i] = (int) Math.round(HOLE_EDGES[i] * hole.edge());
        }
        return radii;
    }

    /**
     * The small black hole nearest {@code from} across the plane, within {@link #HOLE_SEARCH_REGIONS} regions each way, by the kind the
     * level knows it as; null where there is none (not deep space, black holes off, or none of that kind so near).
     */
    @Nullable
    public static BlackHoles.Hole nearestSmall(ServerLevel level, Vec3 from) {
        BlackHoleField field = BlackHoles.fieldOf(level);
        if (field == null) {
            return null;
        }
        for (BlackHoleField.Spot spot : field.near(from.x, from.z, (double) HOLE_SEARCH_REGIONS * field.region())) {
            BlackHoles.Hole hole = BlackHoles.of(level, spot);
            if (hole != null && hole.kindId().equals(BuiltinBlackHoles.SMALL.location())) {
                return hole;
            }
        }
        return null;
    }

    /**
     * Where to look at the decks round {@code hole} from: 5 blocks past its reach, so its pull leaves a body there alone, above its middle
     * (below, where the level's ceiling is nearer than that) and a little back, looking down at it: every deck is within 128 blocks across,
     * inside a simulation distance of 12 chunks.
     */
    public static TestScenes.View holeView(ServerLevel level, BlackHoles.Hole hole) {
        double out = hole.reach() + 5;
        Vec3 centre = hole.centre();
        boolean above = centre.y + out < level.getMaxBuildHeight() - 2;
        double back = out * 0.12;
        return new TestScenes.View(centre.add(0, above ? out : -out, -back), 0f, (float) Math.toDegrees(Math.atan2(above ? out : -out, back)));
    }

    /** The body's spot and the generator's on the deck whose middle starts at {@code middle}, round {@code centre}. */
    public static Spot spot(BlockPos centre, BlockPos middle) {
        double dx = centre.getX() - middle.getX();
        double dz = centre.getZ() - middle.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        int a = (int) Math.round(dx / length);
        int b = (int) Math.round(dz / length);
        BlockPos stand = middle.offset(a, 1, b);
        // Minecraft's yaw 0 looks south (+z) and 90 west (-x): the look is (-sin yaw, cos yaw).
        float yaw = (float) Math.toDegrees(Math.atan2(-(centre.getX() - stand.getX()), centre.getZ() - stand.getZ()));
        return new Spot(stand, middle.offset(-DECK_HALF * Integer.signum(a), 1, -DECK_HALF * Integer.signum(b)), yaw);
    }

    /** Builds the scene round {@code centre}; returns where to look from: above, so every deck stays near enough to stay loaded. */
    public static TestScenes.View build(ServerLevel level, BlockPos centre) {
        return build(level, centre, null, null);
    }

    /**
     * Builds the scene round {@code centre}, with {@code ride} on its deck for {@code player} (both null for the plain scene); returns
     * where to look from, as the plain scene does. The player is put aboard, or the shell set down, once the deck's field is up: a tick or
     * two later ({@link SceneArrival}), so the caller moves the player to the view first.
     */
    public static TestScenes.View build(ServerLevel level, BlockPos centre, @Nullable Ride ride, @Nullable ServerPlayer player) {
        removeAll(level);
        clear(level, centre, RADII);
        // The wake's decks stay at rest, with no pull, until the body is left aboard through its Uplink, which a moving deck refuses (i046).
        DebugAttractor.set(level, ride != null && ride.wake() ? null : new DebugAttractor.Attractor(Vec3.atCenterOf(centre), EDGE));
        // 90 up and 40 back: no deck is more than 160 blocks from here across the ground, inside a simulation distance of 12 chunks.
        TestScenes.View view = new TestScenes.View(Vec3.atCenterOf(centre).add(0, 90, -40), 0f, 66f);
        StaleSceneDecks.built(PREFIX, decks(level, Vec3.atCenterOf(centre), OrbitMath.strength(EDGE), RADII, PREFIX, ride, player, view));
        return view;
    }

    /**
     * Builds the decks round the real black hole {@code hole} ({@code scene orbit hole}), with {@code ride} as {@link #build} takes it (its
     * radius one of {@link #holeRadii}); returns where to look from ({@link #holeView}). It sets no test black hole: the real one pulls.
     */
    public static TestScenes.View buildAtHole(ServerLevel level, BlackHoles.Hole hole, @Nullable Ride ride, @Nullable ServerPlayer player) {
        int[] radii = holeRadii(hole);
        removeAtHole(level);
        clear(level, BlockPos.containing(hole.centre()), radii);
        TestScenes.View view = holeView(level, hole);
        StaleSceneDecks.built(LAUNCH_PREFIX, List.of());
        StaleSceneDecks.built(HOLE_PREFIX, decks(level, hole.centre(), hole.strength(), radii, HOLE_PREFIX, ride, player, view));
        return view;
    }

    /**
     * Sets one deck at rest {@code edges} edge radii east of {@code hole} ({@code scene orbit launch}), named {@link #LAUNCH_PREFIX} and its
     * radius, with a burn armed that takes it into orbit ({@link OrbitBurn}, at most {@link OrbitBurn#CAP}); returns where to look from
     * ({@link #holeView}). Takes the old launch deck away first, and its burn, and {@code scene orbit hole}'s decks ({@link #removeAtHole}).
     */
    public static TestScenes.View buildLaunch(ServerLevel level, BlackHoles.Hole hole, double edges) {
        return buildLaunch(level, hole, edges, null);
    }

    /**
     * {@link #buildLaunch(ServerLevel, BlackHoles.Hole, double)}, or with a {@code rider} ({@code scene orbit launch aboard}, the owner's
     * Build it on n1210u-idea-launch-aboard): the deck gets a Gravity Generator, the rider is stood on it held, as {@code scene orbit
     * aboard} does, and the burn is armed {@link #ARM_AFTER_TICKS} ticks after that, so the rider stands through the whole burn.
     */
    public static TestScenes.View buildLaunch(ServerLevel level, BlackHoles.Hole hole, double edges, @Nullable ServerPlayer rider) {
        int radius = (int) Math.round(edges * hole.edge());
        removeAtHole(level);
        BlockPos centre = BlockPos.containing(hole.centre());
        clear(level, centre, new int[] {radius});
        BlockPos middle = BlockPos.containing(hole.centre().add(radius, 0, 0));
        Spot spot = rider == null ? null : spot(centre, middle);
        ServerSubLevel deck = deck(level, middle, spot(centre, middle));
        TestScenes.View view = holeView(level, hole);
        StaleSceneDecks.built(HOLE_PREFIX, List.of());
        StaleSceneDecks.built(LAUNCH_PREFIX, deck == null ? List.of() : List.of(deck.getUniqueId()));
        if (deck != null) {
            deck.setName(LAUNCH_PREFIX + radius);
            if (spot == null) {
                OrbitBurn.arm(deck, hole.centre(), hole.strength(), OrbitBurn.CAP);
            } else {
                Vec3 feet = deck.logicalPose().transformPositionInverse(Vec3.atBottomCenterOf(spot.stand()).add(0, DROP, 0));
                ride(level, deck, feet, spot.yaw(), new Ride(false, radius), rider, view, () -> {
                    long heldAt = level.getGameTime();
                    rider.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "The burn starts in %d s: up to %.0f b/s², about a third of a g",
                            ARM_AFTER_TICKS / 20, OrbitBurn.CAP)).withStyle(ChatFormatting.GOLD));
                    SceneArrival.whenLoaded(OrbitBurn.class, () -> deck.isRemoved() || level.getGameTime() - heldAt >= ARM_AFTER_TICKS, () -> {
                        if (!deck.isRemoved()) {
                            OrbitBurn.arm(deck, hole.centre(), hole.strength(), OrbitBurn.CAP);
                        }
                    }, () -> {});
                }, false);
            }
        }
        return view;
    }

    /**
     * {@code scene orbit hole [aboard|shell [radius]]}: finds the small black hole nearest {@code player}, moves the player to its view if
     * the chunks round it are not loaded, takes the old decks of this scene and of {@code scene orbit launch} away ({@link #removeAtHole}), and builds it there once they are gone, as {@code scene}
     * does a fixed scene. A {@code ride} radius of 0 means the innermost deck. Returns 1 when it started, 0 when it could not.
     */
    public static int goToHole(CommandSourceStack source, ServerPlayer player, ServerLevel space, @Nullable Ride ride) {
        return goToHole(source, player, space, ride, false);
    }

    /**
     * {@link #goToHole(CommandSourceStack, ServerPlayer, ServerLevel, Ride)}, or with {@code launch} {@code scene orbit launch}: the one deck
     * at rest with its burn armed ({@link #buildLaunch}) in place of the three decks, with any {@code ride} the player stood on it
     * ({@code scene orbit launch aboard}).
     */
    public static int goToHole(CommandSourceStack source, ServerPlayer player, ServerLevel space, @Nullable Ride ride, boolean launch) {
        BlackHoles.Hole hole = nearestSmall(space, player.level() == space ? player.position() : Vec3.ZERO);
        if (hole == null) {
            source.sendFailure(Component.literal("No small black hole within " + HOLE_SEARCH_REGIONS + " regions: black holes may be off, or none of that kind is so near"));
            return 0;
        }
        int[] radii = holeRadii(hole);
        Ride chosen = ride == null || ride.radius() != 0 ? ride : new Ride(ride.shell(), radii[0], ride.stand());
        if (chosen != null && java.util.Arrays.stream(radii).noneMatch(r -> r == chosen.radius())) {
            source.sendFailure(Component.literal("This black hole's scene has no deck " + chosen.radius() + " blocks out: " + java.util.Arrays.toString(radii)));
            return 0;
        }
        BlockPos centre = BlockPos.containing(hole.centre());
        TestScenes.View view = holeView(space, hole);
        // Chunks within 9 of the middle: the outer deck and its margin.
        java.util.function.BooleanSupplier chunks = () -> SceneArrival.chunksLoaded(space, centre, 9);
        boolean alreadyThere = chunks.getAsBoolean();
        java.util.function.BooleanSupplier loaded = SceneArrival.afterGrace(chunks, alreadyThere);
        if (!alreadyThere) {
            // To the view, never the middle: inside the edge a body is gone.
            player.teleportTo(space, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
            source.sendSuccess(() -> Component.literal("Moved over the small black hole nearest you: the scene is built when the chunks round it are loaded, and its old decks with them ("
                    + SceneArrival.GRACE_TICKS / 20 + " seconds more)"), false);
        }
        Runnable build = () -> {
            if (player.hasDisconnected()) {
                return;
            }
            TestScenes.View built = launch ? buildLaunch(space, hole, LAUNCH_EDGES, chosen == null ? null : player) : buildAtHole(space, hole, chosen, player);
            player.teleportTo(space, built.at().x, built.at().y, built.at().z, built.yaw(), built.pitch());
            Vec3 c = hole.centre();
            if (launch) {
                double r = Math.round(LAUNCH_EDGES * hole.edge());
                double circular = OrbitMath.circularSpeed(hole.strength(), r);
                source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Set %s%.0f at rest %.0f blocks (%.0f R) from a %s black hole at %.0f %.0f %.0f: it burns into orbit, "
                        + "no harder than %.0f blocks a second squared, to the circle's %.2f b/s (about %.1f s), then coasts, a lap of about %.0f s. debug orbit reads it; "
                        + "the server counts it in orbit after %d s of looks", LAUNCH_PREFIX, r, r, LAUNCH_EDGES, hole.kindId().getPath(), c.x, c.y, c.z, OrbitBurn.CAP, circular,
                        circular / Math.sqrt(OrbitBurn.CAP * OrbitBurn.CAP - Math.pow(hole.strength() / (r * r), 2)), 2 * Math.PI * r / circular,
                        com.voidreclaimer.Config.BLACK_HOLE_ORBIT_ENTER_SECONDS.get())), true);
                if (chosen != null) {
                    source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Aboard: you are stood on it, held by its Gravity Generator, once its field is up, "
                            + "and the burn starts %d s after; until then it falls toward the hole at rest", ARM_AFTER_TICKS / 20)), false);
                }
                return;
            }
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Built the orbit scene round a %s black hole at %.0f %.0f %.0f, edge %.1f blocks: decks %s",
                    hole.kindId().getPath(), c.x, c.y, c.z, hole.edge(), holeDecks(hole))), true);
            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "It is real: it pulls you too within %.0f blocks, hull blocks break within %.0f, "
                    + "and a deck or a body inside %.1f blocks is gone for good. You look on from past its pull", hole.reach(), hole.innerBand(), hole.edge()))
                    .withStyle(ChatFormatting.GOLD), false);
        };
        Runnable start = () -> {
            int removed = removeAtHole(space);
            if (removed == 0) {
                build.run();
                return;
            }
            source.sendSuccess(() -> Component.literal("Took " + removed + " old decks of the scene away: building it " + TestScenes.SETTLE_TICKS + " ticks later"), false);
            long removedAt = space.getGameTime();
            SceneArrival.whenLoaded(player.getUUID(), () -> space.getGameTime() - removedAt >= TestScenes.SETTLE_TICKS, build, () -> {});
        };
        SceneArrival.whenLoaded(player.getUUID(), loaded, start, () -> {
            if (!chunks.getAsBoolean()) {
                source.sendFailure(Component.literal("The chunks round the black hole were not loaded after " + SceneArrival.MOST_TICKS / 20 + " seconds: building it anyway"));
            }
        });
        return 1;
    }

    /** The decks round {@code hole}, each in blocks, edge radii and seconds a lap: "28 (3.5 R, 23 s), ...". */
    public static String holeDecks(BlackHoles.Hole hole) {
        int[] radii = holeRadii(hole);
        List<String> parts = new ArrayList<>();
        for (int r : radii) {
            parts.add(String.format(Locale.ROOT, "%d (%.1f R, lap %.0f s)", r, r / hole.edge(), 2 * Math.PI * r / OrbitMath.circularSpeed(hole.strength(), r)));
        }
        return String.join(", ", parts);
    }

    /** Clears every block within the outermost of {@code radii} (and a deck's half and a margin) round {@code centre}, near the orbits' plane. */
    private static void clear(ServerLevel level, BlockPos centre, int[] radii) {
        int reach = radii[radii.length - 1] + DECK_HALF + 4;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-reach, -CLEAR_HALF_HEIGHT, -reach), centre.offset(reach, CLEAR_HALF_HEIGHT, reach))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Builds and launches the decks of {@link #starts(Vec3, double, int[], String)}, with {@code ride} on the deck of its radius; returns their ids. */
    private static List<java.util.UUID> decks(ServerLevel level, Vec3 centre, double gm, int[] radii, String prefix, @Nullable Ride ride, @Nullable ServerPlayer player,
                              TestScenes.View view) {
        BlockPos centreBlock = BlockPos.containing(centre);
        List<java.util.UUID> built = new ArrayList<>();
        // The wake's launches, held back until its body is left aboard (OrbitWake): then the pull is set and every deck sent round at once.
        boolean wake = ride != null && ride.wake() && player != null && PREFIX.equals(prefix);
        List<Runnable> launches = new ArrayList<>();
        Runnable go = () -> {
            DebugAttractor.set(level, new DebugAttractor.Attractor(centre, EDGE));
            launches.forEach(Runnable::run);
        };
        for (Start start : starts(centre, gm, radii, prefix)) {
            Spot spot = spot(centreBlock, start.at());
            boolean riding = ride != null && start.name().equals(deckName(prefix, ride.radius()));
            ServerSubLevel deck = deck(level, start.at(), spot, riding && wake);
            if (deck != null) {
                built.add(deck.getUniqueId());
                deck.setName(start.name());
                // Taken before the launch: the pose still lays the deck's own blocks where they were built.
                Vec3 feet = !riding ? null : deck.logicalPose().transformPositionInverse(Vec3.atBottomCenterOf(spot.stand()).add(0, DROP, 0));
                if (wake) {
                    launches.add(() -> {
                        if (!deck.isRemoved()) {
                            DebugAttractor.launch(deck, start.velocity());
                        }
                    });
                } else {
                    DebugAttractor.launch(deck, start.velocity());
                }
                if (feet != null && player != null && wake) {
                    ride(level, deck, feet, spot.yaw(), ride, player, view, () -> OrbitWake.start(level, deck, player, view, go), false);
                } else if (feet != null && player != null) {
                    // Round a real hole the rider sits at the Helm, ready to fly (the owner's Build it on n1212c-idea-orbit-scene-helm),
                    // unless told to stand on the deck (n1212c-idea-scene-aboard-stand).
                    ride(level, deck, feet, spot.yaw(), ride, player, view, null, HOLE_PREFIX.equals(prefix) && !ride.stand());
                }
            }
        }
        return built;
    }

    /**
     * One deck: 5 x 5 iron with a Helm, a Gravity Generator on its endless source at {@code spot}'s far edge, so a body can stand on any
     * deck, and a Reaction Wheel Gyroscope on its own endless source under the middle, so the Helm can turn it (the owner's ask of
     * 2026-12-12: "make sure all have gravity generators so I can stand on the decks", "and maybe RCS, or gyro").
     */
    private static ServerSubLevel deck(ServerLevel level, BlockPos middle, Spot spot) {
        return deck(level, middle, spot, false);
    }

    /**
     * {@link #deck(ServerLevel, BlockPos, Spot)}, or with {@code flat} the wake's deck ({@link OrbitWake}): its top left clear for a
     * Ship-size body, the only size an Uplink fits, which parks only where no box of it is in a block and every corner is in the field
     * ({@code Holds.parkLift}): no Helm, the generator set in the deck itself, and a field of {@link OrbitWake#FIELD}.
     */
    private static ServerSubLevel deck(ServerLevel level, BlockPos middle, Spot spot, boolean flat) {
        for (int a = -DECK_HALF; a <= DECK_HALF; a++) {
            for (int b = -DECK_HALF; b <= DECK_HALF; b++) {
                level.setBlock(middle.offset(a, 0, b), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        if (!flat) {
            level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        }
        // Its endless source takes the deck block under it: one block of the deck, so the deck stays whole. The flat deck's generator
        // takes a deck block, its source under the deck.
        FrameScenes.generator(level, flat ? spot.generator().below() : spot.generator(), Direction.UP, flat ? OrbitWake.FIELD : FIELD);
        FrameScenes.gyroscope(level, middle.below());
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, DECK_BLOCKS, null);
        return SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
    }

    /**
     * Once the deck's field reaches {@code feet} (in the deck's own blocks), puts the player there held, or sets a shell of theirs down
     * there. Waits up to {@link SceneArrival#MOST_TICKS} ticks; a build again in the meantime takes its place.
     */
    private static void ride(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, Ride ride, ServerPlayer player, TestScenes.View view) {
        ride(level, deck, feet, yaw, ride, player, view, null, false);
    }

    /**
     * {@link #ride(ServerLevel, ServerSubLevel, Vec3, float, Ride, ServerPlayer, TestScenes.View)}, then {@code then}, if any, once it is done;
     * with {@code helm} the player is seated at the deck's Helm ({@link #seatAtHelm}) in place of standing on it (a shell is set down as ever).
     */
    private static void ride(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, Ride ride, ServerPlayer player, TestScenes.View view,
                             @Nullable Runnable then, boolean helm) {
        long builtAt = level.getGameTime();
        // Its middle, as the hold rule asks the fields: a body's middle, here a block above its feet.
        java.util.function.BooleanSupplier ready = () -> deck.isRemoved() || player.hasDisconnected()
                || level.getGameTime() > builtAt && !GravityFields.at(level, deck.logicalPose().transformPosition(feet.add(0, 1, 0))).isEmpty();
        SceneArrival.whenLoaded(OrbitScene.class, ready, () -> {
            if (deck.isRemoved() || player.hasDisconnected()) {
                return;
            }
            List<Component> said = ride.shell() && ride.take() ? parkAndTake(level, deck, feet, yaw, player)
                    : ride.shell() ? parkShell(level, deck, feet, yaw, player)
                    : helm ? seatAtHelm(level, deck, feet, yaw, player, view)
                    : standAboard(level, deck, feet, yaw, player, view, ride != null && ride.wake() ? OrbitWake.FIELD : FIELD);
            said.forEach(player::sendSystemMessage);
            if (then != null) {
                then.run();
            }
        }, () -> player.sendSystemMessage(Component.literal("The field on " + deck.getName() + " was not up after "
                + SceneArrival.MOST_TICKS / 20 + " seconds: trying anyway").withStyle(ChatFormatting.GOLD)));
    }

    /**
     * Seats {@code player} at the Helm of {@code deck} ({@code scene orbit hole aboard}, the owner's Build it on n1212c-idea-orbit-scene-helm),
     * as {@code scene orbit rock aboard} does ({@link OrbitRockScene}), so the deck can be flown round the real hole at once. A body held on
     * a ship is let go first. Where it cannot be seated (no Helm aboard, or someone in its chair) it stands on the deck held instead
     * ({@link #standAboard}), and is told. Returns what to say.
     */
    public static List<Component> seatAtHelm(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player, TestScenes.View view) {
        HelmBlockEntity helm = OrbitRockScene.helm(level, deck);
        if (helm != null) {
            if (Holds.isHeld(player)) {
                Holds.release(player);
            }
            Vec3 chair = deck.logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
            player.teleportTo(level, chair.x, chair.y + 1, chair.z, yaw, 10f);
            if (helm.seat(player)) {
                List<Component> said = new ArrayList<>();
                said.add(Component.literal(String.format(Locale.ROOT, "Seated at the Helm of %s: the deck goes on round the black hole with you, a lap of about %.0f s, "
                        + "and flies from here", deck.getName(), lap(level, deck))));
                said.add(Component.literal("Read the deck with debug orbit, our ticks' cost with debug tickcost; scene orbit aboard (round the test hole) still stands you on its deck")
                        .withStyle(ChatFormatting.GRAY));
                return said;
            }
        }
        List<Component> said = new ArrayList<>();
        said.add(Component.literal("Could not seat you at the Helm of " + deck.getName() + (helm == null ? " (no Helm aboard)" : " (its chair is taken)")
                + ", so you stand on it instead").withStyle(ChatFormatting.GOLD));
        said.addAll(standAboard(level, deck, feet, yaw, player, view));
        return said;
    }

    /**
     * Puts {@code player} on the deck at {@code feet}, held by its field, as a body woken on a ship stands on it ({@code BodyUplink}): at
     * the ship's speed there first, so it stands at rest in the frame. A body that would fly there (thrusters on, or creative flight) has
     * its thrusters switched off, or its flight stopped, and is told. Where nothing holds it, it goes back to the view. Returns what to say.
     */
    public static List<Component> standAboard(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player, TestScenes.View view) {
        return standAboard(level, deck, feet, yaw, player, view, FIELD);
    }

    /** {@link #standAboard(ServerLevel, ServerSubLevel, Vec3, float, ServerPlayer, TestScenes.View)} on a deck whose field reaches {@code field} blocks (the wake's flat deck: {@link OrbitWake#FIELD}). */
    static List<Component> standAboard(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player, TestScenes.View view, int field) {
        List<Component> said = new ArrayList<>();
        // The body it stands, as body get says it, first: a hold that fails for the body worn (the test world's scale-1.2 body) is
        // explained by this line, not a second run (n1201d-scene-body-check).
        said.add(Component.literal("Standing aboard: ").append(com.voidreclaimer.command.ModCommands.bodyLine(player)).withStyle(ChatFormatting.GRAY));
        if (player.getAbilities().flying) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            said.add(Component.literal("Stopped your creative flight: a body that flies is not held").withStyle(ChatFormatting.GRAY));
        }
        if (!Holds.walksInFrame(player)) {
            player.setData(ModAttachments.FLIGHT_SETTINGS, player.getData(ModAttachments.FLIGHT_SETTINGS).withThrustersOff(true));
            said.add(Component.literal("Switched your thrusters off, as X on foot does, so the field holds you: X (or debug thrusters on) switches them on again, and lets the deck go")
                    .withStyle(ChatFormatting.GRAY));
        }
        if (Holds.isHeld(player)) {
            // Held on another ship: a body held already is left as it is (Holds.standOn).
            Holds.release(player);
        }
        Vec3 at = deck.logicalPose().transformPosition(feet);
        player.teleportTo(level, at.x, at.y, at.z, yaw, 10f);
        // The speed a hold takes as the ship's there, told to the client before the hold, as the wake does it (BodyUplink.standAboard).
        player.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(level, deck, at));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        if (!Holds.standOn(player, deck, Direction.UP)) {
            // Read on the deck, where the rule asked: back above, no field reaches the body and the readout would say only that.
            List<String> why = com.voidreclaimer.space.hold.HoldReadout.lines(player);
            player.teleportTo(level, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
            player.setDeltaMovement(Vec3.ZERO);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            said.add(Component.literal("The field on " + deck.getName() + " did not hold you, so you are back above"
                    + (com.voidreclaimer.Config.HOLD_BODIES.get() ? ", as debug held read it there:" : ": holding bodies is off, debug holdbodies on"))
                    .withStyle(ChatFormatting.RED));
            why.forEach(line -> said.add(Component.literal(line).withStyle(ChatFormatting.GRAY)));
            return said;
        }
        said.add(Component.literal(String.format(Locale.ROOT, "You stand on %s, held by its Gravity Generator's field (%d blocks, endless FE), facing the black hole: "
                + "the deck goes on round it with you, a lap of about %.0f s", deck.getName(), field, lap(level, deck))));
        said.addAll(checks(level, deck));
        return said;
    }

    /**
     * Sets a Mech shell of {@code player}'s down on the deck at {@code feet}, held by its field and facing the black hole: put in the world
     * from no one's hand, as a probe lands one ({@code BodyHost.shellAt}, which puts it on the player's list, then {@code Links.landed},
     * which keeps its copy), at the ship's speed there first so it stands at rest in the frame. Returns what to say, with how to take it over.
     */
    public static List<Component> parkShell(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player) {
        return park(level, deck, feet, yaw, player, false).said();
    }

    /**
     * {@link #parkShell}, then the shell taken over at once through the real link ({@link Links#requestLink(ServerPlayer, BodyHost,
     * java.util.function.Consumer)}, run at the end of this tick with every check a link makes), which says how it went.
     */
    private static List<Component> parkAndTake(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player) {
        Parked parked = park(level, deck, feet, yaw, player, true);
        Links.requestLink(player, parked.shell(), result -> player.sendSystemMessage(Component.literal("Took the shell on " + deck.getName()
                + " over: " + result.name()).withStyle(result == Links.Result.LINKED ? ChatFormatting.RESET : ChatFormatting.RED)));
        return parked.said();
    }

    /** A shell {@link #park} set down, and what to say. */
    private record Parked(BodyHost shell, List<Component> said) {}

    /** {@link #parkShell}; with {@code taking} it says the takeover follows, in place of how to take it over. */
    private static Parked park(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player, boolean taking) {
        List<Component> said = new ArrayList<>();
        Vec3 at = deck.logicalPose().transformPosition(feet);
        BodyHost shell = BodyHost.shellAt(level, at, Bodies.preset(BuiltinBodies.MECH), player.getUUID(), UUID.randomUUID());
        shell.addTag(SHELL_TAG);
        shell.setYRot(yaw);
        shell.setYHeadRot(yaw);
        shell.setYBodyRot(yaw);
        shell.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(level, deck, shell.position()));
        boolean held = Holds.standOn(shell, deck, Direction.UP);
        Links.landed(shell);
        String id = shell.getUUID().toString();
        String take = "/void_reclaimer link reach " + player.getScoreboardName() + " " + id;
        said.add(Component.literal("Parked a Mech shell of yours on " + deck.getName()
                + (held ? ", held by its Gravity Generator's field" : ", but the field did not hold it (debug held reads why)")
                + (taking ? ", facing the black hole; it is on your list, and you take it over now"
                        : ", facing the black hole; it is on your list, and you stay up here")).withStyle(held ? ChatFormatting.RESET : ChatFormatting.RED));
        if (taking) {
            said.addAll(checks(level, deck));
            return new Parked(shell, said);
        }
        said.add(Component.literal("Take it over: U opens the picker of an Uplink your body carries, or ")
                .append(Component.literal(take).withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, take))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to put it in the chat box")))))
                .append(" (any reach, as the picker links)"));
        said.addAll(checks(level, deck));
        return new Parked(shell, said);
    }

    /** What to look at aboard, said after the scene puts something on a deck. */
    private static List<Component> checks(ServerLevel level, ServerSubLevel deck) {
        Pull pull = pullOf(level, deck);
        return List.of(Component.literal(String.format(Locale.ROOT, "To check: switch your thrusters on (X; the field lets go of a body that flies), "
                + "float over the deck with the dampener on (Z) and see that you keep up with it, %.2f edges out (known issue L154's owed client look, "
                + "at three to four edges: the innermost deck). Read a hold with debug held, the decks with debug orbit, our ticks' cost with debug tickcost",
                radiusOf(deck) / pull.edge())).withStyle(ChatFormatting.GRAY));
    }

    /** What a deck goes round: its GM and its edge's radius. */
    private record Pull(double gm, double edge) {}

    /** The pull of the deck's scene: the nearest real black hole's for a deck round one ({@link #HOLE_PREFIX}), else the test black hole's. */
    private static Pull pullOf(ServerLevel level, ServerSubLevel deck) {
        if (deck.getName() != null && (deck.getName().startsWith(HOLE_PREFIX) || deck.getName().startsWith(LAUNCH_PREFIX))) {
            var at = deck.logicalPose().position();
            BlackHoles.Hole hole = BlackHoles.nearest(level, new Vec3(at.x(), at.y(), at.z()), 1);
            if (hole != null) {
                return new Pull(hole.strength(), hole.edge());
            }
        }
        return new Pull(OrbitMath.strength(EDGE), EDGE);
    }

    /** The deck's radius, read from its name. */
    private static int radiusOf(ServerSubLevel deck) {
        String name = deck.getName();
        try {
            String prefix = name.startsWith(HOLE_PREFIX) ? HOLE_PREFIX : name.startsWith(LAUNCH_PREFIX) ? LAUNCH_PREFIX : PREFIX;
            return Integer.parseInt(name.substring(prefix.length()));
        } catch (RuntimeException e) {
            return RADII[0];
        }
    }

    /** A lap of the deck's circle at its circular speed, in seconds. */
    private static double lap(ServerLevel level, ServerSubLevel deck) {
        int radius = radiusOf(deck);
        return 2 * Math.PI * radius / OrbitMath.circularSpeed(pullOf(level, deck).gm(), radius);
    }

    /**
     * Takes away every loaded deck of the scene, and every shell it set down that is loaded (as a shell is destroyed, so the owner's list
     * marks it gone); one unloaded stays where it was.
     */
    public static void removeAll(ServerLevel level) {
        removeAll(level, PREFIX);
    }

    /**
     * Takes away every loaded deck named {@code prefix} and a radius, and every loaded shell either orbit scene set down; returns how many
     * decks went.
     */
    /**
     * Takes away both scenes' decks round a real black hole, {@code scene orbit hole}'s and {@code scene orbit launch}'s, before either is
     * built: they share the hole and its radii (the launch deck's 8 edge radii is the middle hole deck's circle), so a hole deck left going
     * round met the launch deck at rest on its circle (the owner's run on the T14, 2026-12-11: the launch deck tumbled during its burn and
     * the tick rose to 89 ms). Returns how many went.
     */
    public static int removeAtHole(ServerLevel level) {
        return removeAll(level, HOLE_PREFIX) + removeAll(level, LAUNCH_PREFIX);
    }

    public static int removeAll(ServerLevel level, String prefix) {
        List<Entity> shells = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof BodyHost && entity.getTags().contains(SHELL_TAG)) {
                shells.add(entity);
            }
        }
        for (Entity shell : shells) {
            Holds.shipGone(shell);
            shell.remove(Entity.RemovalReason.KILLED);
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        int removed = 0;
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(prefix)) {
                OrbitBurn.forget(ship.getUniqueId());
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
                removed++;
            }
        }
        return removed;
    }
}
