package com.voidreclaimer.compat.cc;

import com.mojang.authlib.GameProfile;
import com.voidreclaimer.hull.Marking;
import com.voidreclaimer.hull.MarkingBlock;
import com.voidreclaimer.hull.MarkingItem;
import dan200.computercraft.api.component.ComputerComponents;
import dan200.computercraft.api.lua.ILuaAPI;
import dan200.computercraft.api.lua.ILuaAPIFactory;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.turtle.ITurtleAccess;
import dan200.computercraft.api.turtle.TurtleCommandResult;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/**
 * The global {@code marking} on a turtle (docs/CC_PERIPHERALS.md, "The marking API"), and on no other computer: only a turtle can put a Marking on or
 * change one, and it pays one Marking from its own slots each time (the owner's answers n1225h-marks-script and n1225m-marks-turtle, 2026-12-25). The
 * program names the marking and its colour. Each function takes the turtle's turn, as {@code turtle.place} does, and gives {@code true}, or
 * {@code false} and why.
 */
public final class MarkingApi implements ILuaAPI {
    private final ITurtleAccess turtle;

    private MarkingApi(ITurtleAccess turtle) {
        this.turtle = turtle;
    }

    /** The factory {@code CCCompat} registers with CC: null, so no API, for a computer that is no turtle. */
    static ILuaAPIFactory factory() {
        return system -> {
            ITurtleAccess turtle = system.getComponent(ComputerComponents.TURTLE);
            return turtle == null ? null : new MarkingApi(turtle);
        };
    }

    @Override
    public String[] getNames() {
        return new String[] {"marking"};
    }

    /** Every name the others take. */
    @LuaFunction
    public final List<String> list() {
        return Marking.names(turtle.getLevel().registryAccess());
    }

    /** In front: on the block behind the empty space there, or over the marking that is there. */
    @LuaFunction
    public final MethodResult place(String name, Optional<String> colour) throws LuaException {
        return paint(name, colour, ITurtleAccess::getDirection);
    }

    /** The same above the turtle. */
    @LuaFunction
    public final MethodResult placeUp(String name, Optional<String> colour) throws LuaException {
        return paint(name, colour, turtle -> Direction.UP);
    }

    /** The same below the turtle. */
    @LuaFunction
    public final MethodResult placeDown(String name, Optional<String> colour) throws LuaException {
        return paint(name, colour, turtle -> Direction.DOWN);
    }

    private MethodResult paint(String name, Optional<String> colour, Function<ITurtleAccess, Direction> way) throws LuaException {
        Marking marking = MarkingPeripheral.named(turtle.getLevel().registryAccess(), name);
        DyeColor dye = colour.isEmpty() ? null : MarkingPeripheral.dye(colour.get());
        return turtle.executeCommand(turtle -> paint(turtle, way.apply(turtle), marking, dye));
    }

    /** Looks for the Marking first, so a turtle with none changes nothing, and takes it only once the marking is on. */
    private static TurtleCommandResult paint(ITurtleAccess turtle, Direction way, Marking marking, DyeColor dye) {
        if (!(turtle.getLevel() instanceof ServerLevel level)) {
            return TurtleCommandResult.failure();
        }
        Container slots = turtle.getInventory();
        int from = 0;
        while (from < slots.getContainerSize() && !(slots.getItem(from).getItem() instanceof MarkingItem)) {
            from++;
        }
        if (from == slots.getContainerSize()) {
            return TurtleCommandResult.failure("No Marking to use");
        }
        GameProfile owner = turtle.getOwningPlayer();
        ServerPlayer by = owner == null ? FakePlayerFactory.getMinecraft(level) : FakePlayerFactory.get(level, owner);
        String refused = MarkingBlock.paint(by, level, turtle.getPosition().relative(way), way, turtle.getDirection(), marking, dye);
        if (refused != null) {
            return TurtleCommandResult.failure(refused);
        }
        slots.removeItem(from, 1);
        slots.setChanged();
        return TurtleCommandResult.success();
    }
}
