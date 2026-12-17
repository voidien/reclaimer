package com.voidreclaimer.compat.cc;

import com.voidreclaimer.registry.ModAttachments;
import dan200.computercraft.api.ComputerCraftAPI;
import dan200.computercraft.api.filesystem.WritableMount;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The computer of {@code scene mk2} ({@code debug/Mk2Scene}): a CC Computer on the scene's deck, switched on and counted as the player's
 * (as if placed by hand), whose {@code startup.lua} runs {@value #PROGRAM_NAME}, a sample of the {@code display} API: two waypoints on
 * the HUD with a pin and a label each in the world's frame, a box round the deck in the vessel's frame with a label, and a panel on the
 * HUD with lines and a gauge it refreshes every second. Only {@code debug/Mk2Scene} names this class, and only when CC is loaded
 * ({@link CCCompat#isLoaded}).
 */
public final class Mk2SceneComputer {
    /** The computer's id, the same at every build, so the waypoints it made are its own to move again: {@code computer/5230017}. */
    public static final int ID = 5_230_017;
    public static final String PROGRAM_NAME = "mk2demo";
    public static final String LABEL = "Mk II demo";
    public static final String STARTUP = "shell.run(\"" + PROGRAM_NAME + "\")\n";

    /**
     * The program, with {@code %s} for the deck's middle in the vessel's blocks and the two waypoints (name, place, colour), filled in by
     * {@link #program}. The places are written into it at build time: a program has no way to read where its vessel or the scene is.
     */
    static final String PROGRAM = """
            -- mk2demo: a sample of the display API, put here by /void_reclaimer scene mk2.
            -- It draws for the player this computer counts as, whose core carries a HUD Link Mk II.
            os.setComputerLabel("%s")
            local DECK = { x = %s, y = %s, z = %s } -- the deck's middle, in the vessel's blocks
            local SPOTS = {
              { name = "%s", x = %s, y = %s, z = %s, colour = "%s" },
              { name = "%s", x = %s, y = %s, z = %s, colour = "%s" },
            }

            local world, no, why = display.get("world")
            if not world then print("No world display: " .. tostring(why or no)) end
            local hud, hno, hwhy = display.get("hud")
            if not hud then print("No HUD display: " .. tostring(hwhy or hno)) end

            local function say(what, ok, err)
              if not ok then print(what .. ": " .. tostring(err)) end
            end

            if world then
              -- A box round this computer's deck, in the vessel's frame: it moves and turns with the deck.
              say("deck layer", world.setLayer("deck", { frame = "vessel", x = DECK.x, y = DECK.y, z = DECK.z }))
              say("deck", world.putAll("deck", {
                hull = { kind = "box", y = 0.5, w = 5.2, h = 2.2, d = 5.2, colour = "lime", alpha = 0.25, through = true },
                name = { kind = "text", y = 2.4, text = "This deck (vessel frame)", colour = "lime", through = true },
              }))
              -- A pin and a label at each waypoint, in the world's frame.
              say("spots layer", world.setLayer("spots"))
              local marks = {}
              for i, s in ipairs(SPOTS) do
                marks["pin" .. i] = { kind = "sphere", x = s.x, y = s.y, z = s.z, r = 0.4, colour = s.colour, through = true }
                marks["label" .. i] = { kind = "text", x = s.x, y = s.y + 1, z = s.z, text = s.name, colour = s.colour, through = true }
              end
              say("spots", world.putAll("spots", marks))
            end

            if hud then
              for _, s in ipairs(SPOTS) do say("waypoint " .. s.name, hud.addWaypoint(s.name, s.x, s.y, s.z, s.colour)) end
              say("panel layer", hud.setLayer("demo"))
            end

            print("Drawing: the deck's box, two waypoints and the panel. Ctrl+T stops it.")
            local t = 0
            while true do
              if hud then
                say("panel", hud.putAll("demo", {
                  title = { kind = "text", row = 1, text = "Display API sample", colour = "cyan" },
                  clock = { kind = "text", row = 2, text = "Running for " .. t .. " s" },
                  pulse = { kind = "gauge", slot = 1, label = "Pulse", value = (t %% 10) / 10, colour = "lime" },
                }))
              end
              t = t + 1
              sleep(1)
            end
            """;

    /** A waypoint the program makes: its name, its place (a block's middle) and its colour, a dye name. */
    public record Spot(String name, Vec3 at, String colour) {}

    private Mk2SceneComputer() {}

    /** The program with the deck's middle {@code deck} (in the vessel's blocks) and the two {@code spots} written in. */
    public static String program(Vec3 deck, Spot first, Spot second) {
        return String.format(Locale.ROOT, PROGRAM, LABEL, num(deck.x), num(deck.y), num(deck.z),
                first.name(), num(first.at().x), num(first.at().y), num(first.at().z), first.colour(),
                second.name(), num(second.at().x), num(second.at().y), num(second.at().z), second.colour());
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /**
     * Sets a switched-on Computer at {@code at} with {@code program} as {@value #PROGRAM_NAME}{@code .lua} and a startup that runs it,
     * counted as {@code placer}'s. False, with nothing set, when CC's Computer block is not registered or its folder cannot be written.
     */
    public static boolean place(ServerLevel level, BlockPos at, UUID placer, String program) {
        Block computer = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CCCompat.MOD_ID, "computer_normal"));
        if (computer == Blocks.AIR) {
            return false;
        }
        try {
            WritableMount folder = ComputerCraftAPI.createSaveDirMount(level.getServer(), "computer/" + ID, 1_000_000L);
            write(folder, PROGRAM_NAME + ".lua", program);
            write(folder, "startup.lua", STARTUP);
        } catch (IOException e) {
            return false;
        }
        level.setBlock(at, computer.defaultBlockState(), Block.UPDATE_ALL);
        BlockEntity entity = level.getBlockEntity(at);
        if (entity == null) {
            return false;
        }
        CompoundTag saved = new CompoundTag();
        saved.putInt("ComputerId", ID);
        saved.putBoolean("On", true);
        entity.loadWithComponents(saved, level.registryAccess());
        entity.setData(ModAttachments.COMPUTER_PLACER, placer);
        entity.setChanged();
        return true;
    }

    private static void write(WritableMount folder, String name, String text) throws IOException {
        try (SeekableByteChannel out = folder.openFile(name, Set.of(StandardOpenOption.WRITE, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING))) {
            out.write(ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
        }
    }
}
