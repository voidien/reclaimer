package com.voidreclaimer.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Runs a command in a GameTest and hears what it says back: the readout tests read a debug command's chat lines through these.
 * Each line the command sends, success and failure alike, reaches the test; nothing is sent to the admins.
 */
public final class TestCommands {
    private TestCommands() {}

    /** A command source that hands every line it is sent to {@code heard}, success and failure, and tells no admins. */
    public static CommandSource hearing(Consumer<Component> heard) {
        return new CommandSource() {
            @Override
            public void sendSystemMessage(Component line) {
                heard.accept(line);
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
    }

    /** Runs a command in the overworld as a game master and gives back what it said, line by line. */
    public static List<String> run(MinecraftServer server, String command) {
        return run(server.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS), command);
    }

    /** Runs a command from {@code from} (its level, place and permission as given) and gives back what it said, line by line. */
    public static List<String> run(CommandSourceStack from, String command) {
        List<String> lines = new ArrayList<>();
        heard(from, command).forEach(line -> lines.add(line.getString()));
        return lines;
    }

    /** Runs a command from {@code from} (its level, place and permission as given) and gives back every line it sent, as sent. */
    public static List<Component> heard(CommandSourceStack from, String command) {
        List<Component> lines = new ArrayList<>();
        from.getServer().getCommands().performPrefixedCommand(from.withSource(hearing(lines::add)), command);
        return lines;
    }
}
