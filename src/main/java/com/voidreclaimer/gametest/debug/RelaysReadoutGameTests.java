package com.voidreclaimer.gametest.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.railgun.CargoRelay;
import com.voidreclaimer.railgun.CargoRelays;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Cargo Relays in orbit in {@code debug railguns} (relays-readout). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelaysReadoutGameTests {
    private RelaysReadoutGameTests() {}

    /**
     * A relay launched for a railgun and a catcher no other test uses shows in {@code debug railguns} with its id, both ends and its life
     * left, and is gone from it once taken out of orbit.
     */
    @GameTest(template = "empty")
    public static void debugRailgunsListsTheRelaysInOrbit(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        GlobalPos railgun = GlobalPos.of(Level.OVERWORLD, new BlockPos(-98_765, 70, 43_210));
        GlobalPos catcher = GlobalPos.of(Level.NETHER, new BlockPos(-12_345, 64, 6_789));
        CargoRelay relay = CargoRelays.launch(server, railgun, catcher).orElse(null);
        helper.assertTrue(relay != null, "no relay was launched: no deep space?");
        try {
            List<String> lines = run(server, "void_reclaimer debug railguns");
            String row = lines.stream().filter(line -> line.contains(relay.id().toString())).findFirst().orElse(null);
            helper.assertTrue(row != null, "debug railguns did not list relay " + relay.id() + ": " + lines);
            helper.assertTrue(row.contains("-98765, 70, 43210") && row.contains("minecraft:the_nether -12345, 64, 6789"), "the relay's ends: " + row);
            String life = relay.lifeLeft() < 0 ? "never wears" : relay.lifeLeft() + " ticks of life left";
            helper.assertTrue(row.contains(life), "the relay's life, " + life + ", not in: " + row);
            helper.assertTrue(lines.stream().anyMatch(line -> line.endsWith(" in orbit") || line.contains(" in orbit, and ")), "no count of relays: " + lines);
            CargoRelays.forget(server, relay.id());
            helper.assertTrue(run(server, "void_reclaimer debug railguns").stream().noneMatch(line -> line.contains(relay.id().toString())),
                    "a relay taken out of orbit is still listed");
        } finally {
            CargoRelays.forget(server, relay.id());
        }
        helper.succeed();
    }

    /** Runs a command in the overworld as a game master and gives back what it said, line by line. */
    private static List<String> run(MinecraftServer server, String command) {
        List<String> lines = new ArrayList<>();
        CommandSource heard = new CommandSource() {
            @Override
            public void sendSystemMessage(Component line) {
                lines.add(line.getString());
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
        CommandSourceStack source = server.createCommandSourceStack().withPermission(Commands.LEVEL_GAMEMASTERS).withSource(heard);
        server.getCommands().performPrefixedCommand(source, command);
        return lines;
    }
}
