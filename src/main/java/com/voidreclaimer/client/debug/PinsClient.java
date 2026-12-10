package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.client.hud.PinnedBlockSource;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.network.PinBlockPayload;
import com.voidreclaimer.registry.ModAttachments;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code /vrclient pins} (pinned-blocks-layer, the Control Panel plan's PR 52): the player's HUD pins, each with where the HUD draws it
 * and what from (a ship the client sees, the world, the server's last point, the saved point). {@code /vrclient pins add <radius>} pins
 * the nearest block entities the client has loaded within that many blocks, in the world and aboard ships, up to the 16 that show, each
 * through the same {@link PinBlockPayload} the Control tab's switch sends, so every gate of the server's applies and a refusal shows on
 * the action bar; {@code /vrclient pins clear} unpins every pin. A test aid with no screen to click through.
 */
public final class PinsClient {
    private PinsClient() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("pins").executes(c -> {
            List<String> lines = PinnedBlockSource.readout();
            for (int i = 0; i < lines.size(); i++) {
                String line = (i == 0 ? "" : "  ") + lines.get(i);
                c.getSource().sendSuccess(() -> Component.literal(line), false);
            }
            return lines.size() - 1;
        }).then(Commands.literal("add").then(Commands.argument("radius", IntegerArgumentType.integer(1, 256)).executes(c -> {
            int sent = add(IntegerArgumentType.getInteger(c, "radius"));
            c.getSource().sendSuccess(() -> Component.literal("Asked to pin " + sent + " block(s); any refusal shows on the action bar."), false);
            return sent;
        }))).then(Commands.literal("clear").executes(c -> {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return 0;
            }
            List<HudMarks.Pin> pins = player.getData(ModAttachments.HUD_MARKS).pins();
            for (HudMarks.Pin pin : pins) {
                PacketDistributor.sendToServer(new PinBlockPayload(pin.place(), pin.kind().orElse(BuiltInRegistries.BLOCK.getDefaultKey()), false));
            }
            c.getSource().sendSuccess(() -> Component.literal("Asked to unpin " + pins.size() + " block(s)."), false);
            return pins.size();
        }));
    }

    private record Found(BlockEntity entity, double distance) {}

    private static int add(int radius) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null) {
            return 0;
        }
        Vec3 eyes = player.getEyePosition();
        List<Found> found = new ArrayList<>();
        int chunks = (radius >> 4) + 1;
        ChunkPos middle = player.chunkPosition();
        for (int x = -chunks; x <= chunks; x++) {
            for (int z = -chunks; z <= chunks; z++) {
                if (level.getChunkSource().getChunkNow(middle.x + x, middle.z + z) instanceof LevelChunk chunk) {
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        double distance = Vec3.atCenterOf(entity.getBlockPos()).distanceTo(eyes);
                        if (distance <= radius) {
                            found.add(new Found(entity, distance));
                        }
                    }
                }
            }
        }
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (SubLevel ship : container.getAllSubLevels()) {
                for (var holder : ship.getPlot().getLoadedChunks()) {
                    LevelChunk chunk = holder.getChunk();
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity entity : chunk.getBlockEntities().values()) {
                        double distance = ship.logicalPose().transformPosition(Vec3.atCenterOf(entity.getBlockPos())).distanceTo(eyes);
                        if (distance <= radius) {
                            found.add(new Found(entity, distance));
                        }
                    }
                }
            }
        }
        found.sort(Comparator.comparingDouble(Found::distance));
        int sent = 0;
        for (Found one : found) {
            if (sent >= HudMarks.MOST_PINS) {
                break;
            }
            BlockPos pos = one.entity().getBlockPos();
            PacketDistributor.sendToServer(new PinBlockPayload(GlobalPos.of(level.dimension(), pos),
                    BuiltInRegistries.BLOCK.getKey(one.entity().getBlockState().getBlock()), true));
            sent++;
        }
        return sent;
    }
}
