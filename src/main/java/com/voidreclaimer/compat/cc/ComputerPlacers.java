package com.voidreclaimer.compat.cc;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.LoadedNow;
import com.voidreclaimer.registry.ModAttachments;
import dan200.computercraft.api.ComputerCraftAPI;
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
 * {@code void_reclaimer:computer_placer} attachment, set here), a turtle as whoever CC itself recorded as placing it when that was a real
 * player placing it by hand ({@link TurtlePlacers}), a pocket computer as the player holding it; a computer placed before this was
 * recorded, or one a machine placed, counts as nobody.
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
        BlockEntity block = level == null || pos == null ? null : LoadedNow.blockEntity(level, pos);
        if (cc.turtle.isInstance(block)) {
            // CC records any Player that places a turtle as its owner, a fake one included (a Deployer's carries its own placer's id), so
            // the owner counts only when our record says a real player placed this turtle by hand and it is that player.
            ITurtleAccess turtle = cc.turtle(block);
            GameProfile owner = turtle == null ? null : turtle.getOwningPlayer();
            Optional<UUID> byHand = placers(level.getServer()).of(cc.id(computer));
            return owner != null && byHand.isPresent() && byHand.get().equals(owner.getId()) ? byHand : Optional.empty();
        }
        return cc.computerBlock.isInstance(block) ? placer(block) : Optional.empty();
    }

    /** The recorded placer of a computer block, empty when none was recorded. */
    public static Optional<UUID> placer(BlockEntity computer) {
        return computer.hasData(ModAttachments.COMPUTER_PLACER) ? Optional.of(computer.getData(ModAttachments.COMPUTER_PLACER)) : Optional.empty();
    }

    /** The real players who placed turtles by hand, kept on the overworld ({@link TurtlePlacers}). */
    private static TurtlePlacers placers(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.TURTLE_PLACERS);
    }

    /**
     * Records who placed each computer block placed. A real player (never a fake one) becomes a computer's placer, over any placer its
     * item carried in (a creative copy). A turtle gets a computer id at once if it had none, and that id's row in {@link TurtlePlacers}
     * is the real player's, or is taken away when anything else placed it (a fake player, another entity, or none), so a turtle a
     * machine placed is nobody's until a real player places it by hand again. A placing of several blocks is read block by block, and
     * there only a computer or turtle with no placer yet is marked: NeoForge tells a stale block change in front of a placing that way
     * ({@code link/FarScreenPlaces}), which must never mark one someone else placed.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = event.getEntity() instanceof ServerPlayer real && !(real instanceof FakePlayer) ? real : null;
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

    private static void mark(ServerLevel level, BlockPos pos, @Nullable ServerPlayer player, boolean over) {
        Internals cc = Internals.get();
        BlockEntity block = cc == null ? null : LoadedNow.blockEntity(level, pos);
        if (block == null) {
            return;
        }
        try {
            if (cc.turtle.isInstance(block)) {
                int id = cc.computerId(block);
                if (id < 0) {
                    id = ComputerCraftAPI.createUniqueNumberedSaveDir(level.getServer(), "computer");
                    cc.setComputerId(block, id);
                }
                TurtlePlacers known = placers(level.getServer());
                if (player == null || over || known.of(id).isEmpty()) {
                    level.getServer().overworld().setData(ModAttachments.TURTLE_PLACERS, known.with(id, player == null ? null : player.getUUID()));
                }
            } else if (player != null && cc.computerBlock.isInstance(block) && (over || !block.hasData(ModAttachments.COMPUTER_PLACER))) {
                block.setData(ModAttachments.COMPUTER_PLACER, player.getUUID());
                block.setChanged();
            }
        } catch (Throwable e) {
            Internals.broken(e);
        }
    }

    /** CC's internal classes and methods this needs, found by name once; null when one is missing (a CC update changed them). */
    private record Internals(Class<?> computerBlock, Class<?> turtle, Class<?> pocket, MethodHandle context, MethodHandle registry,
            MethodHandle computers, MethodHandle id, MethodHandle level, MethodHandle position, MethodHandle brain, MethodHandle access, MethodHandle getComputerId, MethodHandle setComputerId) {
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
                        lookup.findVirtual(turtle, "getAccess", MethodType.methodType(ITurtleAccess.class)),
                        lookup.findVirtual(block, "getComputerID", MethodType.methodType(int.class)),
                        lookup.findVirtual(block, "setComputerID", MethodType.methodType(void.class, int.class))));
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

        /** A computer block's id, -1 until it has one. */
        int computerId(Object computerBlock) throws Throwable {
            return (int) getComputerId.invoke(computerBlock);
        }

        void setComputerId(Object computerBlock, int id) throws Throwable {
            setComputerId.invoke(computerBlock, id);
        }
    }
}
