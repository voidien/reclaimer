package com.voidreclaimer.debug;

import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.blackhole.OrbitalComputer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlock;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.OrbitPlot;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.MassPull;
import com.voidreclaimer.station.MassRules;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/**
 * {@code scene orbit rock aboard} (the owner's Build it on n1211w-idea-scene-orbit-rock-aboard): a 5 x 5 deck with a lit Artificial Mass
 * in its middle (an endless FE source under it) and a Helm on it, set {@link #IN_FROM_EDGE} blocks inside the field edge of the big rock
 * nearest the player, out of every black hole's reach, the player seated at the Helm. Once the mass is lit the deck is launched at the
 * circle's speed for the pull it feels there (the rock's, times the mass's share of the deck's weight, as {@code OrbitalComputer.vessel}
 * reads it), anticlockwise seen from above, so the Orbital Computer's VESSEL panel shows an orbit round the rock.
 */
public final class OrbitRockScene {
    /** Blocks inside the rock's field edge the deck's middle starts, as the vessel-by-rock GameTest sets its deck. */
    public static final int IN_FROM_EDGE = 6;
    /** Cells searched each way across from the player's, one up and down. */
    public static final int SEARCH_CELLS = 6;
    /** Ticks after the build before the player is seated and the deck launched, at the least: the mass block lights in its first ticks. */
    public static final int SEAT_AFTER_TICKS = 10;
    /** The command that fits a Gravimeter carrying the Orbital Computer, to read the VESSEL panel. */
    public static final String FIT = "/void_reclaimer body fit @s void_reclaimer:gravimeter[void_reclaimer:orbital_computer={}]";
    private static final int DECK_HALF = 2;
    private static final int DECK_BLOCKS = 64;
    private static final net.minecraft.resources.ResourceLocation ENDLESS_ENERGY =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("createaddition", "creative_energy");

    private OrbitRockScene() {}

    /** A big rock and the deck's middle by it: east of the rock, {@link #IN_FROM_EDGE} inside its field edge, {@code radius} from its middle. */
    public record Site(AsteroidBody rock, BlockPos middle, double radius) {}

    /**
     * The site by the big rock nearest {@code from} whose field is its own at the deck's spot (one field there, none just past the edge,
     * as the vessel-by-rock GameTest asks), that spot outside the farthest its surface reaches, within build height and out of every black
     * hole's reach. Null when none lies within {@link #SEARCH_CELLS} cells.
     */
    @Nullable
    public static Site nearest(ServerLevel level, Vec3 from) {
        AsteroidField field = new AsteroidField(level.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        int cx0 = Mth.floor(from.x / AsteroidField.CELL);
        int cy0 = Mth.floor(from.y / AsteroidField.CELL);
        int cz0 = Mth.floor(from.z / AsteroidField.CELL);
        Site best = null;
        for (int dx = -SEARCH_CELLS; dx <= SEARCH_CELLS; dx++) {
            for (int dz = -SEARCH_CELLS; dz <= SEARCH_CELLS; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (AsteroidBody body : field.bodiesIn(cx0 + dx, cy0 + dy, cz0 + dz)) {
                        if (body.size() == AsteroidBody.Size.SMALL) {
                            continue;
                        }
                        Vec3 edge = body.center().add(body.maxExtent() * rules.reach(), 0.0, 0.0);
                        BlockPos middle = BlockPos.containing(edge.add(-IN_FROM_EDGE, 0.0, 0.0));
                        Vec3 at = Vec3.atCenterOf(middle);
                        double radius = at.distanceTo(body.center());
                        if (radius < body.maxExtent() * AsteroidBody.OUTER + DECK_HALF + 4
                                || level.isOutsideBuildHeight(middle.getY() - 4) || level.isOutsideBuildHeight(middle.getY() + 4)
                                || NaturalGravity.at(at, cells).size() != 1 || !NaturalGravity.at(edge.add(1.0, 0.0, 0.0), cells).isEmpty()
                                || OrbitalComputer.inReach(level, at)) {
                            continue;
                        }
                        if (best == null || at.distanceToSqr(from) < Vec3.atCenterOf(best.middle()).distanceToSqr(from)) {
                            best = new Site(body, middle, radius);
                        }
                    }
                }
            }
        }
        return best;
    }

    /** The deck's name: {@link OrbitScene#ROCK_PREFIX} and its distance from the rock's middle, in whole blocks. */
    public static String deckName(Site site) {
        return OrbitScene.ROCK_PREFIX + Math.round(site.radius());
    }

    /**
     * Builds the deck at {@code site} and, once its mass is lit, launches it on the circle and seats {@code player} at its Helm (a build
     * again in the meantime takes its place). Takes the old rock decks away first. Returns the deck, or null when it could not assemble.
     */
    @Nullable
    public static ServerSubLevel build(ServerLevel level, Site site, @Nullable ServerPlayer player) {
        OrbitScene.removeAll(level, OrbitScene.ROCK_PREFIX);
        BlockPos middle = site.middle();
        for (BlockPos p : BlockPos.betweenClosed(middle.offset(-DECK_HALF - 1, -3, -DECK_HALF - 1), middle.offset(DECK_HALF + 1, 3, DECK_HALF + 1))) {
            if (!level.getBlockState(p).isAir()) {
                level.setBlock(p.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int a = -DECK_HALF; a <= DECK_HALF; a++) {
            for (int b = -DECK_HALF; b <= DECK_HALF; b++) {
                level.setBlock(middle.offset(a, 0, b), Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        // The mass in the deck's middle, so the rock's pull on it turns the deck as little as can be; its endless source under it.
        level.setBlock(middle, ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), Block.UPDATE_ALL);
        Block endless = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ENDLESS_ENERGY);
        if (endless != Blocks.AIR) {
            level.setBlock(middle.below(), endless.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (level.getBlockEntity(middle) instanceof ArtificialMassBlockEntity mass) {
            mass.energy().receiveEnergy(mass.energyCapacity(), false);
        }
        level.setBlock(middle.above(), ModBlocks.HELM.get().defaultBlockState().setValue(HelmBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        // A gyroscope under the deck beside the mass's source, so the Helm can turn the deck (the owner's ask of 2026-12-12).
        FrameScenes.gyroscope(level, middle.offset(1, -1, 0));
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(middle, level, DECK_BLOCKS, null);
        ServerSubLevel deck = SubLevelAssemblyHelper.assembleBlocks(level, middle, gathered.blocks(), gathered.boundingBox());
        StaleSceneDecks.built(OrbitScene.ROCK_PREFIX, deck == null ? List.of() : List.of(deck.getUniqueId()));
        if (deck == null) {
            return null;
        }
        deck.setName(deckName(site));
        long builtAt = level.getGameTime();
        SceneArrival.whenLoaded(OrbitRockScene.class, () -> deck.isRemoved() || player != null && player.hasDisconnected()
                || level.getGameTime() - builtAt >= SEAT_AFTER_TICKS && lit(level, deck), () -> {
            if (!deck.isRemoved()) {
                start(level, site, deck, player);
            }
        }, () -> {
            if (player != null) {
                player.sendSystemMessage(Component.literal("The Artificial Mass on " + deck.getName() + " did not light: launching anyway").withStyle(ChatFormatting.GOLD));
            }
        });
        return deck;
    }

    /** Whether an Artificial Mass aboard {@code deck} is lit. */
    public static boolean lit(ServerLevel level, ServerSubLevel deck) {
        for (BlockPos at : Ships.blocksOf(level, deck)) {
            if (level.getBlockEntity(at) instanceof ArtificialMassBlockEntity mass && mass.isLit()) {
                return true;
            }
        }
        return false;
    }

    /** The Helm aboard {@code deck}, or null. */
    @Nullable
    public static HelmBlockEntity helm(ServerLevel level, ServerSubLevel deck) {
        for (BlockPos at : Ships.blocksOf(level, deck)) {
            if (level.getBlockEntity(at) instanceof HelmBlockEntity helm) {
                return helm;
            }
        }
        return null;
    }

    /**
     * The speed of a circle round the rock where {@code deck}'s middle is now, for the pull it feels there ({@link OrbitalComputer#rockOf}
     * at its running masses' share), anticlockwise seen from above; zero when nothing pulls it.
     */
    public static Vec3 circle(ServerLevel level, ServerSubLevel deck) {
        Vector3d m = deck.logicalPose().position();
        Vec3 at = new Vec3(m.x, m.y, m.z);
        double kilograms = deck.getMassTracker() == null ? 0.0 : deck.getMassTracker().getMass();
        OrbitPlot.Rock rock = OrbitalComputer.rockOf(NaturalFields.at(level, at), at, NaturalFields.rules().reach(),
                MassRules.share(MassPull.pulledKilograms(level, deck), kilograms));
        if (rock == null) {
            return Vec3.ZERO;
        }
        Vec3 out = new Vec3(at.x - rock.centre().x, 0.0, at.z - rock.centre().z);
        double speed = Math.sqrt(rock.acceleration() * out.length());
        return new Vec3(-out.z, 0.0, out.x).normalize().scale(speed);
    }

    private static void start(ServerLevel level, Site site, ServerSubLevel deck, @Nullable ServerPlayer player) {
        Vec3 velocity = circle(level, deck);
        DebugAttractor.launch(deck, velocity);
        if (player == null || player.hasDisconnected()) {
            return;
        }
        HelmBlockEntity helm = helm(level, deck);
        boolean seated = false;
        if (helm != null) {
            Vec3 chair = deck.logicalPose().transformPosition(Vec3.atBottomCenterOf(helm.getBlockPos()));
            player.teleportTo(level, chair.x, chair.y + 1, chair.z, player.getYRot(), player.getXRot());
            seated = helm.seat(player);
        }
        Vec3 c = site.rock().center();
        double speed = velocity.length();
        player.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "%s %s, %.0f blocks round a %s rock at %.0f %.0f %.0f, %d blocks inside its field's edge; "
                        + "its Artificial Mass is lit, and the deck was launched at the circle's %.2f b/s for the pull it feels%s",
                seated ? "Seated at the Helm of" : "Could not seat you at the Helm of", deck.getName(), site.radius(),
                site.rock().size().name().toLowerCase(Locale.ROOT), c.x, c.y, c.z, IN_FROM_EDGE, speed,
                speed > 0 ? String.format(Locale.ROOT, ", a lap of about %.0f s", 2 * Math.PI * site.radius() / speed) : " (none: nothing pulls it)")));
        player.sendSystemMessage(Component.literal("To read it on the Orbital Computer's VESSEL panel, fit one (click): " + FIT)
                .withStyle(s -> s.withColor(ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, FIT))));
    }

    /**
     * {@code scene orbit rock aboard}: finds the site nearest {@code player} ({@link #nearest}), moves the player just past the rock's
     * field edge if the chunks there are not loaded, takes the old rock deck away and builds {@link TestScenes#SETTLE_TICKS} ticks later,
     * as the other orbit scenes do. Returns 1 when it started, 0 when no rock was found.
     */
    public static int goTo(CommandSourceStack source, ServerPlayer player, ServerLevel space) {
        Site site = nearest(space, player.level() == space ? player.position() : SpawnHandler.spawnPosition());
        if (site == null) {
            source.sendFailure(Component.literal("No big rock with a field of its own, out of every black hole's reach, within " + SEARCH_CELLS + " cells of you"));
            return 0;
        }
        BlockPos middle = site.middle();
        java.util.function.BooleanSupplier chunks = () -> SceneArrival.chunksLoaded(space, middle, 2);
        boolean alreadyThere = chunks.getAsBoolean();
        java.util.function.BooleanSupplier loaded = SceneArrival.afterGrace(chunks, alreadyThere);
        if (!alreadyThere) {
            // Past the field's edge, so the rock does not pull the player in while the chunks load.
            player.teleportTo(space, middle.getX() + IN_FROM_EDGE + 8.5, middle.getY() + 2, middle.getZ() + 0.5, 90f, 0f);
            source.sendSuccess(() -> Component.literal("Moved by the big rock nearest you: the scene is built when the chunks there are loaded ("
                    + SceneArrival.GRACE_TICKS / 20 + " seconds more)"), false);
        }
        Runnable build = () -> {
            if (!player.hasDisconnected()) {
                ServerSubLevel deck = build(space, site, player);
                if (deck == null) {
                    source.sendFailure(Component.literal("The rock deck did not assemble"));
                }
            }
        };
        Runnable begin = () -> {
            int removed = OrbitScene.removeAll(space, OrbitScene.ROCK_PREFIX);
            if (removed == 0) {
                build.run();
                return;
            }
            source.sendSuccess(() -> Component.literal("Took " + removed + " old rock decks away: building it " + TestScenes.SETTLE_TICKS + " ticks later"), false);
            long removedAt = space.getGameTime();
            SceneArrival.whenLoaded(player.getUUID(), () -> space.getGameTime() - removedAt >= TestScenes.SETTLE_TICKS, build, () -> {});
        };
        SceneArrival.whenLoaded(player.getUUID(), loaded, begin, () -> {
            if (!chunks.getAsBoolean()) {
                source.sendFailure(Component.literal("The chunks by the rock were not loaded after " + SceneArrival.MOST_TICKS / 20 + " seconds: building it anyway"));
            }
        });
        return 1;
    }
}
