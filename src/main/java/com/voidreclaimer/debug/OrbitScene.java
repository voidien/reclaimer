package com.voidreclaimer.debug;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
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
 */
public final class OrbitScene {
    public static final double EDGE = 8;
    public static final int[] RADII = {30, 60, 120};
    public static final String PREFIX = "Orbit Test ";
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
     * on it, or with {@code shell} a shell of the player's.
     */
    public record Ride(boolean shell, int radius) {}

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
        return PREFIX + radius;
    }

    /** The three decks' starts round {@code centre}. */
    public static List<Start> starts(BlockPos centre) {
        double gm = OrbitMath.strength(EDGE);
        List<Start> starts = new ArrayList<>();
        for (int i = 0; i < RADII.length; i++) {
            double angle = i * 2 * Math.PI / RADII.length;
            int radius = RADII[i];
            BlockPos at = centre.offset((int) Math.round(radius * Math.cos(angle)), 0, (int) Math.round(radius * Math.sin(angle)));
            // From the block it actually starts at, so the speed fits that distance.
            Vec3 out = Vec3.atCenterOf(at).subtract(Vec3.atCenterOf(centre));
            double speed = OrbitMath.circularSpeed(gm, out.length());
            Vec3 along = new Vec3(-out.z, 0, out.x).normalize().scale(speed);
            starts.add(new Start(deckName(radius), at, along));
        }
        return starts;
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
        int reach = RADII[RADII.length - 1] + DECK_HALF + 4;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-reach, -CLEAR_HALF_HEIGHT, -reach), centre.offset(reach, CLEAR_HALF_HEIGHT, reach))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        DebugAttractor.set(level, new DebugAttractor.Attractor(Vec3.atCenterOf(centre), EDGE));
        // 90 up and 40 back: no deck is more than 160 blocks from here across the ground, inside a simulation distance of 12 chunks.
        TestScenes.View view = new TestScenes.View(Vec3.atCenterOf(centre).add(0, 90, -40), 0f, 66f);
        for (Start start : starts(centre)) {
            Spot spot = ride != null && start.name().equals(deckName(ride.radius())) ? spot(centre, start.at()) : null;
            ServerSubLevel deck = deck(level, start.at(), spot);
            if (deck != null) {
                deck.setName(start.name());
                // Taken before the launch: the pose still lays the deck's own blocks where they were built.
                Vec3 feet = spot == null ? null : deck.logicalPose().transformPositionInverse(Vec3.atBottomCenterOf(spot.stand()).add(0, DROP, 0));
                DebugAttractor.launch(deck, start.velocity());
                if (feet != null && player != null) {
                    ride(level, deck, feet, spot.yaw(), ride, player, view);
                }
            }
        }
        return view;
    }

    private static ServerSubLevel deck(ServerLevel level, BlockPos middle, @Nullable Spot spot) {
        for (int a = -DECK_HALF; a <= DECK_HALF; a++) {
            for (int b = -DECK_HALF; b <= DECK_HALF; b++) {
                level.setBlock(middle.offset(a, 0, b), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        if (spot != null) {
            // Its endless source takes the deck block under it: one block of the deck, so the deck stays whole.
            FrameScenes.generator(level, spot.generator(), Direction.UP, FIELD);
        }
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, DECK_BLOCKS, null);
        return SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
    }

    /**
     * Once the deck's field reaches {@code feet} (in the deck's own blocks), puts the player there held, or sets a shell of theirs down
     * there. Waits up to {@link SceneArrival#MOST_TICKS} ticks; a build again in the meantime takes its place.
     */
    private static void ride(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, Ride ride, ServerPlayer player, TestScenes.View view) {
        long builtAt = level.getGameTime();
        // Its middle, as the hold rule asks the fields: a body's middle, here a block above its feet.
        java.util.function.BooleanSupplier ready = () -> deck.isRemoved() || player.hasDisconnected()
                || level.getGameTime() > builtAt && !GravityFields.at(level, deck.logicalPose().transformPosition(feet.add(0, 1, 0))).isEmpty();
        SceneArrival.whenLoaded(OrbitScene.class, ready, () -> {
            if (deck.isRemoved() || player.hasDisconnected()) {
                return;
            }
            List<Component> said = ride.shell() ? parkShell(level, deck, feet, yaw, player) : standAboard(level, deck, feet, yaw, player, view);
            said.forEach(player::sendSystemMessage);
        }, () -> player.sendSystemMessage(Component.literal("The field on " + deck.getName() + " was not up after "
                + SceneArrival.MOST_TICKS / 20 + " seconds: trying anyway").withStyle(ChatFormatting.GOLD)));
    }

    /**
     * Puts {@code player} on the deck at {@code feet}, held by its field, as a body woken on a ship stands on it ({@code BodyUplink}): at
     * the ship's speed there first, so it stands at rest in the frame. A body that would fly there (thrusters on, or creative flight) has
     * its thrusters switched off, or its flight stopped, and is told. Where nothing holds it, it goes back to the view. Returns what to say.
     */
    public static List<Component> standAboard(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player, TestScenes.View view) {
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
                + "the deck goes on round it with you, a lap of about %.0f s", deck.getName(), FIELD, lap(deck))));
        said.addAll(checks(deck));
        return said;
    }

    /**
     * Sets a Mech shell of {@code player}'s down on the deck at {@code feet}, held by its field and facing the black hole: put in the world
     * from no one's hand, as a probe lands one ({@code BodyHost.shellAt}, which puts it on the player's list, then {@code Links.landed},
     * which keeps its copy), at the ship's speed there first so it stands at rest in the frame. Returns what to say, with how to take it over.
     */
    public static List<Component> parkShell(ServerLevel level, ServerSubLevel deck, Vec3 feet, float yaw, ServerPlayer player) {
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
                + ", facing the black hole; it is on your list, and you stay up here").withStyle(held ? ChatFormatting.RESET : ChatFormatting.RED));
        said.add(Component.literal("Take it over: U opens the picker of an Uplink your body carries, or ")
                .append(Component.literal(take).withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, take))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Click to put it in the chat box")))))
                .append(" (any reach, as the picker links)"));
        said.addAll(checks(deck));
        return said;
    }

    /** What to look at aboard, said after the scene puts something on a deck. */
    private static List<Component> checks(ServerSubLevel deck) {
        return List.of(Component.literal(String.format(Locale.ROOT, "To check: switch your thrusters on (X; the field lets go of a body that flies), "
                + "float over the deck with the dampener on (Z) and see that you keep up with it, %.2f edges out (known issue L154's owed client look, "
                + "at three to four edges: the 30 deck). Read a hold with debug held, the decks with debug orbit, our ticks' cost with debug tickcost",
                radiusOf(deck) / EDGE)).withStyle(ChatFormatting.GRAY));
    }

    /** The deck's radius, read from its name. */
    private static int radiusOf(ServerSubLevel deck) {
        try {
            return Integer.parseInt(deck.getName().substring(PREFIX.length()));
        } catch (RuntimeException e) {
            return RADII[0];
        }
    }

    /** A lap of the deck's circle at its circular speed, in seconds. */
    private static double lap(ServerSubLevel deck) {
        int radius = radiusOf(deck);
        return 2 * Math.PI * radius / OrbitMath.circularSpeed(OrbitMath.strength(EDGE), radius);
    }

    /**
     * Takes away every loaded deck of the scene, and every shell it set down that is loaded (as a shell is destroyed, so the owner's list
     * marks it gone); one unloaded stays where it was.
     */
    public static void removeAll(ServerLevel level) {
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
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX)) {
                container.removeSubLevel(ship, dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason.REMOVED);
            }
        }
    }
}
