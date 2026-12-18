package com.voidreclaimer.space.hold;

import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * What {@code debug held} says of a body's hold, as the side that asks has it (the owner's yes of 2026-11-09): the ship and face that
 * hold it, its exact up and how far that leans off the face, its pull, feet and speed in the ship's coordinates, whether it stands and
 * on what face, the up its box was last moved with while that is still turning, and its look. A body that isn't held says so, or that its
 * saved hold is waiting for its ship and how long it has; one another mod carries says what carries it ({@code CarriedEntities}).
 * {@link #waiting} lists every body waiting for a ship. Read without a trace in the code, which the landing-slide hunt needed twice.
 */
public final class HoldReadout {
    private HoldReadout() {}

    public static List<String> lines(Entity entity) {
        List<String> out = new ArrayList<>();
        String name = entity.getName().getString();
        Hold hold = Holds.of(entity);
        String carrier = com.voidreclaimer.api.CarriedEntities.carriedBy(entity);
        // A carried body is one no field takes: said first, so a body that won't stand on a deck is explained at once.
        String carried = carrier == null ? "" : "; carried by " + carrier + ", so no field holds it";
        if (hold == null) {
            SavedHold saved = entity.getExistingDataOrNull(ModAttachments.SAVED_HOLD);
            Integer waited = entity.level().isClientSide() ? null : Holds.waiting(entity.level()).get(entity);
            out.add(saved == null ? name + ": not held" + carried
                    : name + ": not held; its saved hold waits for ship " + saved.ship() + ", face " + saved.up().getName() + ", feet " + vec(saved.feet())
                            + (waited == null ? "" : waited(waited)) + carried);
            if (saved == null && !entity.level().isClientSide()) {
                // Why the hold rule doesn't take it, as its next pass would see it (debug-held-why-not).
                out.add("  not taken: " + Holds.whyNot(entity));
            }
            return out;
        }
        String shipName = frame(entity, hold.ship);
        out.add(String.format(Locale.ROOT, "%s: held by %s, face %s, %s; pull %.4f b/t² (%.0f%% of normal)", name, shipName, hold.up.getName(),
                hold.boots ? "by its Mag Boots" : hold.spin ? "by the ship's spin" : hold.byRule ? "by the hold rule" : "by a command or test", hold.pull, 100.0 * hold.pull / com.voidreclaimer.space.GravityField.NORMAL) + carried);
        out.add(String.format(Locale.ROOT, "  exact up %s, %.2f° off the face", vec(hold.exactUp), degrees(hold.exactUp, hold.upVector())));
        out.add(String.format(Locale.ROOT, "  feet %s in its frame, speed %s (%.4f b/t), fall %.2f%s", vec(hold.feet), vec(hold.velocity), hold.velocity.length(),
                hold.localFall, hold.airSince < 0L ? "" : String.format(Locale.ROOT, " over %d ticks in the air", entity.level().getGameTime() - hold.airSince + 1L)));
        out.add(brought(hold.brought, hold.enteredDown, hold.broughtFromTwin(), hold.earlier == null ? null : frame(entity, hold.earlier.frame()),
                hold.earlier == null ? 0L : hold.startedTime() - hold.earlier.tick()));
        if (!entity.level().isClientSide() && hold.startedTick() != ServerPlaced.NEVER) {
            // Only a player's own client reads the mark, and only a player's moves are noted (Holds.serverMoved): a mob's says so.
            out.add(entity instanceof net.minecraft.world.entity.player.Player
                    ? placed(hold.startedPlaced(), hold.resumed(), hold.startedTick(), ((HeldEntity) entity).void_reclaimer$serverMoved())
                    : NOT_MARKED);
        }
        out.add("  standing " + (hold.grounded ? "yes" : "no") + (hold.ground == null ? "" : String.format(Locale.ROOT, ", pressed onto a face %s (%.2f° off its up)",
                vec(hold.ground), degrees(hold.ground, hold.exactUp))));
        if (Holds.isWorld(hold.ship)) {
            out.add(deck(entity, hold));
            // The ships' blocks its hold meets, as its sweep gathers them round its box (n1128f-debug-held-ships-near).
            int[] met = Holds.shipsMet(entity.level(), entity.getBoundingBox().inflate(com.voidreclaimer.body.BodyBoxes.MOST_PUSH));
            out.add(shipsNear(met[0], met[1]));
        }
        out.add(knocks(hold.knocks, hold.lastKnock, entity.level().getGameTime() - hold.lastKnockAt, hold.largestKnock,
                entity.level().getGameTime() - hold.largestKnockAt));
        String ladder = ladder(entity, hold);
        if (ladder != null) {
            out.add(ladder);
        }
        if (hold.sweptUp != null && hold.sweptUp.distanceToSqr(hold.exactUp) > 1.0E-18) {
            out.add(String.format(Locale.ROOT, "  its box stands along %s, %.2f° from its exact up (still turning, or at the up its client turned to)", vec(hold.sweptUp), degrees(hold.sweptUp, hold.exactUp)));
        }
        if (hold.upsWithin + hold.upsOver > 0) {
            out.add(String.format(Locale.ROOT, "  ups its client claimed: %d within %.0f° of its exact up, %d over (refused where its box turns), the widest %.1f°",
                    hold.upsWithin, HoldRule.MOST_SWEPT_OFF, hold.upsOver, hold.widestUp));
        }
        if (hold.look != null) {
            out.add(String.format(Locale.ROOT, "  look in the frame: yaw %.1f, pitch %.1f", hold.look.yaw(), hold.look.pitch()));
        }
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
            out.add(wish(mob));
        }
        // A big body aboard is parked and rides, its boxes standing by the yaw fixed when it was taken; a body of one box walks.
        out.add(hold.big() ? String.format(Locale.ROOT, "  parked: a big body, yaw %.1f in its frame, fixed when taken", hold.yaw)
                : "  walks: a body of one box, not parked");
        if (hold.big()) {
            out.add(rest(entity, hold));
            out.add(otherRest(PROBE, hold.restProbe == null ? -1 : hold.restProbe.answers()));
            out.add(otherRest(PUSH, hold.restPush == null ? -1 : hold.restPush.answers()));
            out.addAll(sections(hold.rest == null ? null : hold.rest.sections(entity.level()), hold.restWoke));
        }
        return out;
    }

    /** A frame's name as the readout gives it: the world's own, a ship's name, or its id where it has none or is not loaded here. */
    private static String frame(Entity entity, java.util.UUID frame) {
        if (Holds.isWorld(frame)) {
            return "the world's own frame";
        }
        SubLevel ship = Holds.ship(entity.level(), frame);
        return ship == null ? frame + " (not loaded)" : ship.getName() != null ? ship.getName() : frame.toString();
    }

    /** The placed line of a body that is not a player: only a player's client takes the mark, and the server notes only a player's moves. */
    public static final String NOT_MARKED = "  placed by the server: not marked (only a player's client takes the mark)";

    /**
     * What the hold brought in (n1201d-debug-held-brought): {@code brought}, the velocity in its frame it came in with ({@code Hold.brought};
     * null for a player's hold until its client's first claim tells), and {@code down}, its part along down ({@code Hold.enteredDown}), all
     * a landing pushes the deck by; then whose it is: a parked twin's whose place it took ({@code twin}, {@code Hold.broughtAs}), or the
     * hold it went on from ({@link BroughtIn}): its frame {@code from}, null for none, which ended {@code after} ticks before this one
     * began. Zero is a hold from rest, or one that has stood since, which spends it.
     */
    static String brought(@javax.annotation.Nullable Vec3 brought, double down, boolean twin, @javax.annotation.Nullable String from, long after) {
        String line = brought == null ? "  brought in: not yet told (its client tells it in its first claim)"
                : brought.lengthSqr() == 0.0 ? "  brought in: nothing (from rest, or spent: it has stood since)"
                : String.format(Locale.ROOT, "  brought in %s (%.4f b/t), %.4f b/t of it down its frame", vec(brought), brought.length(), Math.max(0.0, down));
        if (twin) {
            return line + "; what the parked body whose place it took had brought in";
        }
        return line + (from == null ? String.format(Locale.ROOT, "; a hold of its own (none on this frame ended in the %d ticks before)", BroughtIn.KEPT_TICKS)
                : String.format(Locale.ROOT, "; went on from its hold on %s, %d %s after that one ended", from, after, after == 1L ? "tick" : "ticks"));
    }

    /**
     * Whether the server placed the hold (n1201g-held-placed-readout): {@code placed}, whether its word to the body's own client went out
     * marked so ({@link ServerPlaced}), {@code resumed} from a save, at server tick {@code started}; and {@code movedAt}, the server's last
     * own move of the body ({@link Holds#serverMoved}, {@link ServerPlaced#NEVER} for none), which may be later than the start. A player's
     * line alone: any other body's is {@link #NOT_MARKED}. "No" says what was checked, not why: its own flight, a fall, a command's hold.
     */
    static String placed(boolean placed, boolean resumed, long started, long movedAt) {
        String line = resumed ? String.format(Locale.ROOT, "  placed by the server: yes, resumed from its save at server tick %d (its word went out marked placed)", started)
                : placed ? String.format(Locale.ROOT, "  placed by the server: yes, its word went out marked placed: it began at server tick %d, within %d %s of a move of the server's",
                        started, ServerPlaced.TICKS, ServerPlaced.TICKS == 1 ? "tick" : "ticks")
                : String.format(Locale.ROOT, "  placed by the server: no, it began at server tick %d with no move of it by the server noted at its start or in the %d %s before",
                        started, ServerPlaced.TICKS, ServerPlaced.TICKS == 1 ? "tick" : "ticks");
        if (movedAt == ServerPlaced.NEVER) {
            return line + "; no move of it by the server noted";
        }
        long before = started - movedAt;
        String when = before == 0L ? "the tick it began" : before > 0L ? before + (before == 1L ? " tick" : " ticks") + " before it began"
                : -before + (before == -1L ? " tick" : " ticks") + " after it began";
        return String.format(Locale.ROOT, "%s; the server's last own move of it at tick %d, %s", line, movedAt, when);
    }

    /**
     * Whether a parked big body's sweep is answered at rest ({@code RestSweep}, the idea row n1201d-held-readout-rest): how many answers
     * in a row since its rest began and when its next safety sweep falls, or why it has no rest; then why its last rest ended and how
     * long ago, where one has. Read only: the hold notes these as its sweeps run and no sweep reads them.
     */
    static String rest(Entity entity, Hold hold) {
        String none = hold.neverRests ? "a test's twin that never rests"
                : Holds.isWorld(hold.ship) ? "held to the world's own frame, whose other blocks are ships that move on their own"
                : Holds.ship(entity.level(), hold.ship) == null ? "its ship is not loaded here" : hold.noRest;
        return rest(hold.rest == null ? -1 : hold.rest.answers(), hold.rest == null ? RestSweep.RECHECK : hold.rest.limit(), none, hold.restEnded,
                entity.level().getGameTime() - hold.restEndedAt);
    }

    /** The parked body's look for the ground under it, for {@link #otherRest}. */
    static final String PROBE = "its look for the ground";
    /** The parked body's push out of the world's blocks, for {@link #otherRest}. */
    static final String PUSH = "its push out of the world's blocks";

    /**
     * Whether a parked big body's other sweeps ({@code what}: {@link #PROBE}, {@code Hold.restProbe}, or {@link #PUSH}, {@code Hold.restPush})
     * are answered at rest as its move's is (idea n1201g-held-rest-probe-push): {@code answers} in a row, or {@code -1} for none kept, so
     * one that sweeps every tick while the move rests shows. Both run only on a move its client sends ({@code Holds.acceptMove}), so a body
     * that sends none (a test's player) keeps no rest of either. Read only.
     */
    static String otherRest(String what, int answers) {
        return answers < 0 ? "  " + what + ": no rest kept (swept anew at each move its client sends)"
                : answers == 0 ? "  " + what + ": at rest, the next answered from it"
                : String.format(Locale.ROOT, "  %s: answered from its rest %d %s in a row", what, answers, answers == 1 ? "time" : "times");
    }

    /**
     * The rest line: {@code answers} in a row from a rest ({@code -1} where it has none, then {@code none} says why: a moving body or its
     * frame) whose safety sweep comes after {@code limit} answers, and the reason its last rest ended {@code endedAgo} ticks ago, where
     * {@code ended} is not null.
     */
    static String rest(int answers, int limit, String none, @javax.annotation.Nullable String ended, long endedAgo) {
        int left = limit - answers;
        String line = answers < 0 ? "  not at rest, swept anew each move: " + (none == null ? "no rest kept" : none)
                : answers == 0 ? String.format(Locale.ROOT, "  at rest: its last sweep, made anew, moved it nowhere, so the next is answered from it; a safety sweep after %d answers",
                        limit)
                : String.format(Locale.ROOT, "  at rest: its sweep answered from its rest %d %s in a row, %s (one in %d)", answers, answers == 1 ? "time" : "times",
                        left <= 0 ? "its next sweep is a safety sweep" : String.format(Locale.ROOT, "a safety sweep after %d more", left), limit);
        return ended == null ? line : String.format(Locale.ROOT, "%s; its last rest ended %d %s ago: %s", line, endedAgo, endedAgo == 1L ? "tick" : "ticks", ended);
    }

    /**
     * How many blocks of ships a body held to the world's blocks meets ({@code parts}, of {@code ships} ships): a ship's blocks are not
     * the world's, so a body passing through a hull is told from one with no ship near.
     */
    static String shipsNear(int parts, int ships) {
        return parts == 0 ? String.format(Locale.ROOT, "  ships near: none (no ship's block within %.2f of its box)", com.voidreclaimer.body.BodyBoxes.MOST_PUSH)
                : String.format(Locale.ROOT, "  ships near: %d %s of %d %s", parts, parts == 1 ? "part" : "parts", ships, ships == 1 ? "ship" : "ships");
    }

    /**
     * What pushed a held body from outside its own walk (n1127d-debug-held-outside-push), as {@code debug flight}'s outside-push line does
     * for a flying body: {@code count} knocks folded into its frame since it was taken, the last {@code lastAgo} ticks ago and the largest
     * {@code largestAgo} ago, each in its frame's coordinates.
     */
    static String knocks(int count, Vec3 last, long lastAgo, Vec3 largest, long largestAgo) {
        if (count == 0) {
            return "  pushed from outside its walk: never since it was taken";
        }
        return String.format(Locale.ROOT, "  pushed from outside its walk: %d %s since it was taken; the last %s (%.4f b/t) in its frame %d %s ago%s", count,
                count == 1 ? "time" : "times", vec(last), last.length(), lastAgo, lastAgo == 1L ? "tick" : "ticks",
                count == 1 ? "" : String.format(Locale.ROOT, ", the largest %s (%.4f b/t) %d %s ago", vec(largest), largest.length(), largestAgo,
                        largestAgo == 1L ? "tick" : "ticks"));
    }

    /**
     * The sections a parked big body's rest reads (n1201g-held-rest-sections), {@code read}, null where it has no rest: each of its ship's
     * blocks or the world's, at section coordinates, with its count of sets as the rest kept it and now, the one at the place of the
     * section that ended its last rest marked; then that section, {@code woke}, as it was when it did, where one did.
     */
    static List<String> sections(@javax.annotation.Nullable List<RestSweep.Woke> read, @javax.annotation.Nullable RestSweep.Woke woke) {
        List<String> out = new ArrayList<>();
        if (read != null) {
            long ship = read.stream().filter(RestSweep.Woke::ship).count();
            out.add(String.format(Locale.ROOT, "  sections its rest reads: %d of its ship's blocks, %d of the world's", ship, read.size() - ship));
            for (RestSweep.Woke section : read) {
                boolean marked = woke != null && woke.at(section.ship(), section.x(), section.y(), section.z());
                out.add(String.format(Locale.ROOT, "    %s %s: kept %d sets, now %s%s", section.ship() ? "ship's" : "world's", place(section), section.kept(),
                        now(section), marked ? " <- woke its last rest" : ""));
            }
        }
        if (woke != null) {
            out.add(String.format(Locale.ROOT, "  its last rest woken by the %s section %s: kept %d sets, %s when it woke", woke.ship() ? "ship's" : "world's",
                    place(woke), woke.kept(), now(woke)));
        }
        return out;
    }

    private static String place(RestSweep.Woke section) {
        return section.x() + " " + section.y() + " " + section.z();
    }

    private static String now(RestSweep.Woke section) {
        return section.now() == RestSweep.NOT_LOADED ? "not loaded" : section.now() == RestSweep.REPLACED ? "loaded anew" : String.valueOf(section.now());
    }

    /**
     * {@code debug held rests} (n1201g-held-rest-all): one line for each parked big body held in {@code level}, at rest or not and why
     * (its {@link #rest} line), after a count. The side that asks.
     */
    public static List<String> rests(net.minecraft.world.level.Level level) {
        List<String> bodies = new ArrayList<>();
        int resting = 0;
        List<Entity> held = new ArrayList<>(Holds.held(level));
        held.sort(java.util.Comparator.comparing(entity -> entity.getName().getString()));
        for (Entity entity : held) {
            Hold hold = Holds.of(entity);
            if (hold == null || !hold.big()) {
                continue;
            }
            resting += hold.rest == null ? 0 : 1;
            bodies.add(restsLine(entity.getName().getString(), entity.position(), frame(entity, hold.ship), rest(entity, hold)));
        }
        List<String> out = new ArrayList<>();
        out.add(restsHead(level.dimension().location().toString(), bodies.size(), resting));
        out.addAll(bodies);
        return out;
    }

    /** The count {@code debug held rests} starts with: {@code bodies} parked big bodies in {@code dimension}, {@code resting} of them at rest. */
    static String restsHead(String dimension, int bodies, int resting) {
        return bodies == 0 ? "No parked big body is held in " + dimension
                : String.format(Locale.ROOT, "%d parked big %s held in %s: %d at rest, %d not", bodies, bodies == 1 ? "body" : "bodies", dimension, resting, bodies - resting);
    }

    /** One body's line of {@code debug held rests}: its name, place, frame, and its {@link #rest} line. */
    static String restsLine(String name, Vec3 at, String frame, String rest) {
        return String.format(Locale.ROOT, "%s at %.1f %.1f %.1f in %s: %s", name, at.x, at.y, at.z, frame, rest.strip());
    }

    /**
     * The ship's deck a body held to the world's blocks stood on after its last move, which it rides ({@code held-rides-deck}), and how
     * far that deck carried it last tick: the carry the world's blocks let through. Off a deck in the air, the deck's speed it kept
     * ({@code Hold.inherited}), carried apart from its own until it lands. On a client the deck is the client's own copy of the ship; a
     * player's server notes no deck while its client moves it (that client rides its own copy), so the server's line says so.
     */
    static String deck(Entity entity, Hold hold) {
        if (hold.deck == null) {
            if (hold.inherited.lengthSqr() > 0.0) {
                return String.format(Locale.ROOT, "  off a deck, keeping its speed %s (%.4f b/t)", vec(hold.inherited), hold.inherited.length());
            }
            return entity instanceof net.minecraft.world.entity.player.Player && !entity.level().isClientSide()
                    ? "  on no ship's deck the server notes (a player's client rides its own)" : "  on no ship's deck";
        }
        SubLevel ship = Holds.ship(entity.level(), hold.deck);
        String name = ship == null ? hold.deck + " (not loaded)" : ship.getName() != null ? ship.getName() : hold.deck.toString();
        return String.format(Locale.ROOT, "  rides the deck of %s: carried %s last tick (%.4f b/t)", name, vec(hold.deckCarry), hold.deckCarry.length());
    }

    /**
     * The ladder a held body's feet are in, in its frame's coordinates, and whether it climbs it ({@link Holds#climbing}: one standing
     * square to its frame's up; a spectator and a parked big body climb none), or null off any ladder, so the readout stays as it was there. Vanilla's own
     * check looks at the world block where the body is drawn, so its "on a ladder" says nothing of a ship's (known issue L38).
     */
    static String ladder(Entity entity, Hold hold) {
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) {
            return null;
        }
        // The block Holds.climbing reads: the one the feet are in, a hair up along the frame's up.
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(hold.feet.add(Holds.fieldUp(hold).scale(1.0E-3)));
        net.minecraft.world.level.block.state.BlockState state = entity.level().getBlockState(at);
        if (!state.isLadder(entity.level(), at, living)) {
            return null;
        }
        net.minecraft.core.Direction facing = state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) : null;
        String verdict = Holds.climbing(living, hold) ? "it climbs it"
                : entity.isSpectator() ? "no climb: a spectator climbs nothing"
                : hold.big() ? "no climb: a parked big body climbs nothing"
                : "no climb: it lies flat on a floor or ceiling of its frame (up is " + hold.up.getName() + ")";
        return String.format(Locale.ROOT, "  on a ladder in its frame: %s at %d %d %d, %s: %s",
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()), at.getX(), at.getY(), at.getZ(),
                facing == null ? "no facing" : "facing " + facing.getName(), verdict);
    }

    /**
     * What a held mob means to do (n1119c-debug-held-wish): the speed its move control set, its forward and sideways push, whether it
     * is jumping, and where it is headed while its move control has a target. A held mob goes where the hold moves it, so this shows
     * it tried to walk or hop where its place alone shows it stood still.
     */
    static String wish(net.minecraft.world.entity.Mob mob) {
        var move = mob.getMoveControl();
        boolean jumping = ((com.voidreclaimer.mixin.LivingEntityJumpingAccessor) mob).void_reclaimer$jumping();
        return String.format(Locale.ROOT, "  wants: speed %.3f, forward %.2f, sideways %.2f, jumping %s%s", mob.getSpeed(), mob.zza, mob.xxa,
                jumping ? "yes" : "no", move.hasWanted() ? ", moving to " + vec(new Vec3(move.getWantedX(), move.getWantedY(), move.getWantedZ())) : "");
    }

    /**
     * What {@code debug held waiting} says: each body of {@code level} waiting for its ship, the ship, how long it has waited and how
     * long it still will, or that none waits. The server's own.
     */
    public static List<String> waiting(net.minecraft.world.level.Level level) {
        List<String> out = new ArrayList<>();
        Holds.waiting(level).forEach((entity, waited) -> {
            SavedHold saved = entity.getExistingDataOrNull(ModAttachments.SAVED_HOLD);
            if (saved != null) {
                net.minecraft.world.level.ChunkPos loading = Holds.loading(entity);
                out.add(String.format(Locale.ROOT, "%s at %s waits for ship %s, face %s%s%s", entity.getName().getString(), vec(entity.position()), saved.ship(),
                        saved.up().getName(), waited(waited), loading == null ? "" : "; its login loads the ship's last place, chunk " + loading.x + ", " + loading.z));
            }
        });
        if (out.isEmpty()) {
            out.add("No body here waits for a ship");
        }
        return out;
    }

    private static String waited(int ticks) {
        return String.format(Locale.ROOT, "; waited %d ticks, gives up in %d unless its ship loads", ticks, Math.max(0, SavedHold.WAIT_UNLOADED - ticks));
    }

    private static double degrees(Vec3 a, Vec3 b) {
        return Math.toDegrees(Math.acos(Mth.clamp(a.normalize().dot(b.normalize()), -1.0, 1.0)));
    }

    private static String vec(Vec3 v) {
        return String.format(Locale.ROOT, "(%.3f, %.3f, %.3f)", v.x, v.y, v.z);
    }
}
