package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.HelmAutopilotEndedEvent;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Autopilot;
import com.voidreclaimer.ship.ElectricThrusterBlockEntity;
import com.voidreclaimer.ship.GyroscopeBlockEntity;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.IonThrusterBlock;
import com.voidreclaimer.ship.PilotAxes;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.ship.ThrusterLike;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The Helm's one walk through its ship's block entities ({@code helm-ship-walk-once}, the 2026-12-01 perf sweep): it used to walk the ship
 * by place three times a tick, once each for its thrusters, Create Propulsion's and its gyroscopes. Its flight is the same only if the one
 * walk finds the same block entities in the same order, so that is what is checked, on every tick of a scripted flight.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HelmWalkGameTests {
    /** Ticks the script flies for; the blocks aboard change at the steps below. */
    private static final int STEPS = 70;
    private static final int BREAK_THRUSTER = 10;
    private static final int PLACE_MORE = 20;
    private static final int SWAP = 30;
    private static final int STALE = 40;
    private static final int COMMAND = 50;
    /** The script sets its input again this often, inside the Helm's dead man's switch. */
    private static final int RENEW = 20;

    private HelmWalkGameTests() {}

    /** What the test keeps from step to step. */
    private static final class Flight {
        final ServerLevel space;
        final HeldDecks.Deck deck;
        final HelmBlockEntity helm;
        final HelmBlockEntity.Computer computer = () -> true;
        final List<String> failures = new ArrayList<>();
        /** The thrusters the Helm should fly this tick, ours and Propulsion's, as the walk by place found them last step; -1 when not known. */
        int thrusters = -1;
        int propulsion = -1;
        /** Whether the last step changed the blocks aboard: the Helm's readout then shows the old ones or the new, by which ticks first. */
        boolean changed = true;
        int checked;
        /** The command's end: armed when given, the game tick it was told on, the gyroscope taken away then and the one put in its place. */
        boolean armed;
        long endedAt = Long.MIN_VALUE;
        GyroscopeBlockEntity gone;
        GyroscopeBlockEntity added;
        boolean endChecked;
        Consumer<HelmAutopilotEndedEvent> listener;

        Flight(ServerLevel space, HeldDecks.Deck deck, HelmBlockEntity helm) {
            this.space = space;
            this.deck = deck;
            this.helm = helm;
        }

        BlockPos at(int x, int y, int z) {
            return helm.getBlockPos().offset(x, y, z);
        }
    }

    /**
     * A deck with a Helm, six RCS Thrusters, two Gyroscopes, two Create Propulsion creative thrusters and Wired Hull Plates on every other
     * spot, flown by a script yawing at 0.3 with its holds on. On every tick the Helm's one walk ({@link Ships#partsOf}, and
     * {@link Ships#entitiesOf} under it) finds the block entities the walk by place finds, the same ones in the same order, and the Helm's
     * readout and the Propulsion thrusters it took count what that walk found. Meanwhile a thruster is broken, a thruster and a gyroscope
     * are put aboard, a gyroscope is broken and a plate becomes a Propulsion thruster; a gyroscope whose block entity was removed but is
     * still listed by its chunk is met as the walk by place meets it (the lookup makes the block a new one, which the walk lists); and when
     * the script's command ends, an addon listening to the game bus that takes a gyroscope away and puts another aboard is seen by the
     * Helm in that same tick, as before: the new one is commanded and the gone one is not.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theHelmsOneWalkFindsWhatItsWalksByPlaceFound(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(706_000, 200, 13_000);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 5, new Quaterniond(), (level, top) -> {
                level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3);
                Direction[] ways = Direction.values();
                for (int i = 0; i < ways.length; i++) {
                    level.setBlock(top.offset(i - 3, 0, 3), rcs(ways[i]), 3);
                }
                level.setBlock(top.offset(-3, 0, -3), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
                level.setBlock(top.offset(3, 0, -3), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
                level.setBlock(top.offset(4, 0, 0), propulsion(), 3);
                level.setBlock(top.offset(-4, 0, 0), propulsion(), 3);
                for (int x = -5; x <= 5; x++) {
                    for (int z = -5; z <= 5; z++) {
                        if (level.getBlockState(top.offset(x, 0, z)).isAir()) {
                            level.setBlock(top.offset(x, 0, z), ModBlocks.WIRED_HULL_PLATE.get().defaultBlockState(), 3);
                        }
                    }
                }
            });
            helper.runAfterDelay(5, () -> {
                HelmBlockEntity helm = null;
                for (BlockEntity entity : byPlace(space, deck.ship())) {
                    if (entity instanceof HelmBlockEntity found) {
                        helm = found;
                    } else if (entity instanceof ElectricThrusterBlockEntity thruster) {
                        thruster.energy().receiveEnergy(1_000_000, false);
                    } else if (entity instanceof GyroscopeBlockEntity gyroscope) {
                        gyroscope.energy().receiveEnergy(1_000_000, false);
                    }
                }
                if (helm == null) {
                    deck.remove(space);
                    helper.fail("no Helm aboard the deck");
                    return;
                }
                Flight flight = new Flight(space, deck, helm);
                flight.listener = event -> addon(flight, event);
                NeoForge.EVENT_BUS.addListener(flight.listener);
                step(helper, flight, 0);
            });
        });
    }

    /** One tick of the flight: the script's input, any change aboard, then the checks. */
    private static void step(GameTestHelper helper, Flight flight, int step) {
        ServerLevel space = flight.space;
        ServerSubLevel ship = flight.deck.ship();
        if (step % RENEW == 0) {
            flight.helm.scriptInput(flight.computer, new PilotAxes(0, 0, 0, 0, 0, 0.3));
        }
        // What the Helm flew with this tick: the blocks aboard as the last step left them.
        if (!flight.changed && flight.thrusters >= 0) {
            HelmBlockEntity.Readout readout = flight.helm.readout();
            if (readout.thrusters() != flight.thrusters || flight.helm.propulsionTaken() != flight.propulsion) {
                flight.failures.add("step " + step + ": the Helm flew " + readout.thrusters() + " thrusters and took " + flight.helm.propulsionTaken()
                        + " of Propulsion's, where the walk by place found " + flight.thrusters + " and " + flight.propulsion);
            }
            flight.checked++;
        }
        boolean changed = true;
        boolean ordered = true;
        if (step == BREAK_THRUSTER) {
            space.setBlock(first(byPlace(space, ship), ThrusterLike.class).getBlockPos(), Blocks.AIR.defaultBlockState(), 3);
        } else if (step == PLACE_MORE) {
            space.setBlock(flight.at(-4, 1, -4), rcs(Direction.WEST), 3);
            space.setBlock(flight.at(4, 1, -4), ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
        } else if (step == SWAP) {
            space.setBlock(flight.at(-3, 0, -3), Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(flight.at(2, 0, -2), propulsion(), 3);
        } else if (step == STALE) {
            stale(flight);
            // The lookup put the new one back in its chunk's map, which may move others in it: the order is checked again from the next step.
            ordered = false;
        } else if (step == COMMAND) {
            flight.armed = true;
            if (!flight.helm.scriptAutopilot(flight.computer, new Autopilot.MatchVelocity(UUID.randomUUID()))) {
                flight.failures.add("the Helm would not take the script's matchVelocity command");
            }
        } else {
            // The script took the Helm on the first step: from the next tick it flies.
            changed = step == 0;
        }
        if (flight.endedAt != Long.MIN_VALUE && !flight.endChecked) {
            flight.endChecked = true;
            ended(flight);
        }
        // The one walk against the walk by place, made after it: neither changes a chunk's map when nothing on it was removed.
        List<BlockEntity> all = Ships.entitiesOf(space, ship);
        Ships.Parts parts = Ships.partsOf(space, ship);
        List<BlockEntity> placed = byPlace(space, ship);
        List<ThrusterLike> thrusters = of(placed, ThrusterLike.class);
        List<AbstractThrusterBlockEntity> propulsion = new ArrayList<>(of(placed, AbstractThrusterBlockEntity.class));
        propulsion.removeIf(thruster -> !thruster.isController());
        List<GyroscopeBlockEntity> gyroscopes = of(placed, GyroscopeBlockEntity.class);
        compare(flight, step, "block entities", all, placed, ordered);
        compare(flight, step, "thrusters", parts.thrusters(), thrusters, ordered);
        compare(flight, step, "Propulsion thrusters", parts.propulsion(), propulsion, ordered);
        compare(flight, step, "gyroscopes", parts.gyroscopes(), gyroscopes, ordered);
        flight.thrusters = thrusters.size() + propulsion.size();
        flight.propulsion = propulsion.size();
        flight.changed = changed;
        if (step < STEPS && flight.failures.isEmpty()) {
            helper.runAfterDelay(1, () -> step(helper, flight, step + 1));
            return;
        }
        finish(helper, flight);
    }

    /**
     * A gyroscope's block entity removed while its chunk still lists it, as a mod that drops one without telling the chunk leaves it. The
     * walk by place looks it up, which takes it off the chunk's map and makes the block a new one, and lists that: the one walk must too.
     */
    private static void stale(Flight flight) {
        BlockPos at = flight.at(3, 0, -3);
        if (!(flight.space.getBlockEntity(at) instanceof GyroscopeBlockEntity old)) {
            flight.failures.add("no gyroscope at " + at + " to remove");
            return;
        }
        old.setRemoved();
        List<GyroscopeBlockEntity> found = Ships.partsOf(flight.space, flight.deck.ship()).gyroscopes();
        BlockEntity now = flight.space.getBlockEntity(at);
        boolean listed = found.stream().anyMatch(gyroscope -> gyroscope == now);
        if (found.contains(old) || !(now instanceof GyroscopeBlockEntity) || now == old || !listed) {
            flight.failures.add("a removed gyroscope still listed by its chunk: the walk listed the old one " + found.contains(old)
                    + ", the block's new one " + listed + " (" + now + ")");
        }
    }

    /**
     * A listener told of the command's end, before the Helm commands its gyroscopes in the same tick: it takes the gyroscope put aboard at
     * {@link #PLACE_MORE} away and puts another aboard.
     */
    private static void addon(Flight flight, HelmAutopilotEndedEvent event) {
        if (!flight.armed || event.getLevel() != flight.space || !event.getHelm().equals(flight.helm.getBlockPos())) {
            return;
        }
        flight.armed = false;
        flight.endedAt = flight.space.getGameTime();
        BlockPos from = flight.at(4, 1, -4);
        BlockPos to = flight.at(0, 1, -4);
        flight.gone = flight.space.getBlockEntity(from) instanceof GyroscopeBlockEntity gyroscope ? gyroscope : null;
        flight.space.setBlock(from, Blocks.AIR.defaultBlockState(), 3);
        flight.space.setBlock(to, ModBlocks.GYROSCOPE.get().defaultBlockState(), 3);
        flight.added = flight.space.getBlockEntity(to) instanceof GyroscopeBlockEntity gyroscope ? gyroscope : null;
    }

    /** After the tick the command ended on: the gyroscope the listener put aboard was commanded then, and the one it took away was not. */
    private static void ended(Flight flight) {
        if (flight.gone == null || flight.added == null) {
            flight.failures.add("the listener found no gyroscope to take away (" + flight.gone + ") or put none aboard (" + flight.added + ")");
            return;
        }
        long gone = commandedAt(flight.gone);
        long added = commandedAt(flight.added);
        if (added != flight.endedAt || gone == flight.endedAt) {
            flight.failures.add("in the tick the command ended (" + flight.endedAt + "), the gyroscope an addon put aboard was last commanded on "
                    + added + " and the one it took away on " + gone);
        }
    }

    private static void finish(GameTestHelper helper, Flight flight) {
        NeoForge.EVENT_BUS.unregister(flight.listener);
        flight.deck.remove(flight.space);
        if (!flight.endChecked && flight.failures.isEmpty()) {
            flight.failures.add("the script's command never ended");
        }
        if (flight.checked < STEPS / 2 && flight.failures.isEmpty()) {
            flight.failures.add("the Helm's readout was checked on only " + flight.checked + " steps");
        }
        if (!flight.failures.isEmpty()) {
            helper.fail(String.join("; ", flight.failures));
            return;
        }
        helper.succeed();
    }

    /** The two walks found the same block entities: the same ones in the same order, or with {@code ordered} false, the same ones. */
    private static void compare(Flight flight, int step, String what, List<?> one, List<?> byPlace, boolean ordered) {
        boolean same = one.size() == byPlace.size();
        if (same && ordered) {
            for (int i = 0; i < one.size() && same; i++) {
                same = one.get(i) == byPlace.get(i);
            }
        } else if (same) {
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            seen.addAll(byPlace);
            same = one.stream().allMatch(seen::contains);
        }
        if (!same) {
            flight.failures.add("step " + step + ": the one walk found " + one.size() + " " + what + ", the walk by place " + byPlace.size()
                    + (one.size() == byPlace.size() ? ", " + (ordered ? "not in the same order or not the same ones" : "not the same ones") : ""));
        }
    }

    /** The ship's block entities as the Helm found them before: each place's looked up. */
    private static List<BlockEntity> byPlace(ServerLevel space, ServerSubLevel ship) {
        List<BlockEntity> out = new ArrayList<>();
        for (BlockPos at : Ships.blocksOf(space, ship)) {
            BlockEntity entity = space.getBlockEntity(at);
            if (entity != null) {
                out.add(entity);
            }
        }
        return out;
    }

    private static <T> List<T> of(List<BlockEntity> all, Class<T> kind) {
        List<T> out = new ArrayList<>();
        for (BlockEntity entity : all) {
            if (kind.isInstance(entity)) {
                out.add(kind.cast(entity));
            }
        }
        return out;
    }

    private static <T> BlockEntity first(List<BlockEntity> all, Class<T> kind) {
        return (BlockEntity) of(all, kind).get(0);
    }

    private static BlockState rcs(Direction facing) {
        return ModBlocks.RCS_THRUSTER.get().defaultBlockState().setValue(IonThrusterBlock.FACING, facing);
    }

    private static BlockState propulsion() {
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("createpropulsion", "creative_thruster"));
        return block.defaultBlockState();
    }

    /** The game tick a gyroscope was last told what to do by a Helm. */
    private static long commandedAt(GyroscopeBlockEntity gyroscope) {
        try {
            Field field = GyroscopeBlockEntity.class.getDeclaredField("commandedAt");
            field.setAccessible(true);
            return field.getLong(gyroscope);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("no commandedAt on the gyroscope", e);
        }
    }
}
