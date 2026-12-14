package com.voidreclaimer.compat.cc;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.pocket.IPocketAccess;
import dan200.computercraft.api.turtle.ITurtleAccess;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Who placed the computer that calls a peripheral (the owner's answers {@code n1214e-q-cc-share-who} and
 * {@code n1214e-q-cc-placer-kinds}): a plain, advanced or command computer counts as the real player who placed its block (our
 * {@code void_reclaimer:computer_placer} attachment, set here), a turtle as whoever CC itself recorded as placing it, a pocket computer as
 * the player holding it; a computer placed before this was recorded, or one a fake player placed, counts as nobody.
 *
 * <p>{@link IComputerAccess} gives only the computer's id, so the computer is found in CC's own registry of the server's running
 * computers, by that id. That registry, the computer block entities and the pocket computer's brain are CC's internal classes, outside
 * the API we compile against: every use of them is here, by name ({@link Internals}), so a CC update that changes them breaks this class
 * alone, counts every computer as placed by nobody (so a station's list changes only at its screen), logs it once, and fails
 * {@code CCComputerPlacerGameTests}.
 */
public final class ComputerPlacers {
    private ComputerPlacers() {}

    /**
     * Who placed the computer {@code computer}, or empty for nobody known. Several running computers can share an id (a copy); then it is
     * someone only when all of them agree.
     */
    public static Optional<UUID> of(MinecraftServer server, IComputerAccess computer) {
        return of(server, computer.getID());
    }

    /** {@link #of(MinecraftServer, IComputerAccess)} by the computer's id. */
    public static Optional<UUID> of(MinecraftServer server, int id) {
        Internals cc = Internals.get();
        if (cc == null) {
            return Optional.empty();
        }
        try {
            List<Optional<UUID>> found = new ArrayList<>();
            for (Object running : cc.computers(server)) {
                if (cc.id(running) == id) {
                    found.add(of(cc, running));
                }
            }
            if (found.isEmpty() || found.stream().distinct().count() > 1) {
                return Optional.empty();
            }
            return found.get(0);
        } catch (Throwable e) {
            Internals.broken(e);
            return Optional.empty();
        }
    }

    /** Who placed one running computer: a pocket computer's holder, a turtle's CC owner, or a computer block's recorded placer. */
    private static Optional<UUID> of(Internals cc, Object computer) throws Throwable {
        if (cc.pocket.isInstance(computer)) {
            IPocketAccess brain = cc.brain(computer);
            Entity holder = brain == null ? null : brain.getEntity();
            return holder instanceof ServerPlayer player && !(player instanceof FakePlayer) ? Optional.of(player.getUUID()) : Optional.empty();
        }
        ServerLevel level = cc.level(computer);
        BlockPos pos = cc.position(computer);
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return Optional.empty();
        }
        BlockEntity block = level.getBlockEntity(pos);
        if (cc.turtle.isInstance(block)) {
            ITurtleAccess turtle = cc.turtle(block);
            GameProfile owner = turtle == null ? null : turtle.getOwningPlayer();
            return owner == null ? Optional.empty() : Optional.ofNullable(owner.getId());
        }
        return cc.computerBlock.isInstance(block) ? placer(block) : Optional.empty();
    }

    /** The recorded placer of a computer block, empty when none was recorded. */
    public static Optional<UUID> placer(BlockEntity computer) {
        return computer.hasData(ModAttachments.COMPUTER_PLACER) ? Optional.of(computer.getData(ModAttachments.COMPUTER_PLACER)) : Optional.empty();
    }

    /**
     * Records a real player as the placer of each computer block they place (a turtle keeps CC's own record), over any placer its item
     * carried in (a creative copy). A placing of several blocks is read block by block, and there only a computer with no placer yet is
     * marked: NeoForge tells a stale block change in front of a placing that way ({@code link/FarScreenPlaces}), which must never mark a
     * computer someone else placed.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event instanceof BlockEvent.EntityMultiPlaceEvent many) {
            for (BlockSnapshot placed : many.getReplacedBlockSnapshots()) {
                if (placed.getLevel() == level) {
                    mark(level, placed.getPos(), player, false);
                }
            }
            return;
        }
        mark(level, event.getPos(), player, true);
    }

    private static void mark(ServerLevel level, BlockPos pos, ServerPlayer player, boolean over) {
        Internals cc = Internals.get();
        if (cc == null || !level.isLoaded(pos)) {
            return;
        }
        BlockEntity block = level.getBlockEntity(pos);
        if (cc.computerBlock.isInstance(block) && !cc.turtle.isInstance(block) && (over || !block.hasData(ModAttachments.COMPUTER_PLACER))) {
            block.setData(ModAttachments.COMPUTER_PLACER, player.getUUID());
            block.setChanged();
        }
    }

    /** CC's internal classes and methods this needs, found by name once; null when one is missing (a CC update changed them). */
    private record Internals(Class<?> computerBlock, Class<?> turtle, Class<?> pocket, MethodHandle context, MethodHandle registry,
            MethodHandle computers, MethodHandle id, MethodHandle level, MethodHandle position, MethodHandle brain, MethodHandle access) {
        private static final String SHARED = "dan200.computercraft.shared.";
        private static volatile Optional<Internals> found;
        private static volatile boolean logged;

        static @Nullable Internals get() {
            Optional<Internals> known = found;
            if (known == null) {
                known = find();
                found = known;
            }
            return known.orElse(null);
        }

        private static Optional<Internals> find() {
            try {
                ClassLoader loader = IComputerAccess.class.getClassLoader();
                Class<?> context = Class.forName(SHARED + "computer.core.ServerContext", false, loader);
                Class<?> registry = Class.forName(SHARED + "computer.core.ServerComputerRegistry", false, loader);
                Class<?> computer = Class.forName(SHARED + "computer.core.ServerComputer", false, loader);
                Class<?> pocket = Class.forName(SHARED + "pocket.core.PocketServerComputer", false, loader);
                Class<?> brain = Class.forName(SHARED + "pocket.core.PocketBrain", false, loader);
                Class<?> block = Class.forName(SHARED + "computer.blocks.AbstractComputerBlockEntity", false, loader);
                Class<?> turtle = Class.forName(SHARED + "turtle.blocks.TurtleBlockEntity", false, loader);
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                return Optional.of(new Internals(block, turtle, pocket,
                        lookup.findStatic(context, "get", MethodType.methodType(context, MinecraftServer.class)),
                        lookup.findVirtual(context, "registry", MethodType.methodType(registry)),
                        lookup.findVirtual(registry, "getComputers", MethodType.methodType(Collection.class)),
                        lookup.findVirtual(computer, "getID", MethodType.methodType(int.class)),
                        lookup.findVirtual(computer, "getLevel", MethodType.methodType(ServerLevel.class)),
                        lookup.findVirtual(computer, "getPosition", MethodType.methodType(BlockPos.class)),
                        lookup.findVirtual(pocket, "getBrain", MethodType.methodType(brain)),
                        lookup.findVirtual(turtle, "getAccess", MethodType.methodType(ITurtleAccess.class))));
            } catch (ReflectiveOperationException | LinkageError e) {
                broken(e);
                return Optional.empty();
            }
        }

        /** Says once that CC's internals changed, so every computer counts as placed by nobody. */
        static void broken(Throwable e) {
            if (!logged) {
                logged = true;
                VoidReclaimer.LOGGER.error("CC: Tweaked's computer classes changed: every computer now counts as placed by nobody", e);
            }
        }

        Collection<?> computers(MinecraftServer server) throws Throwable {
            return (Collection<?>) computers.invoke(registry.invoke(context.invoke(server)));
        }

        int id(Object computer) throws Throwable {
            return (int) id.invoke(computer);
        }

        ServerLevel level(Object computer) throws Throwable {
            return (ServerLevel) level.invoke(computer);
        }

        BlockPos position(Object computer) throws Throwable {
            return (BlockPos) position.invoke(computer);
        }

        @Nullable IPocketAccess brain(Object pocketComputer) throws Throwable {
            return (IPocketAccess) brain.invoke(pocketComputer);
        }

        @Nullable ITurtleAccess turtle(Object turtleBlock) throws Throwable {
            return (ITurtleAccess) access.invoke(turtleBlock);
        }
    }
}
