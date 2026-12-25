package com.voidreclaimer.compat.jade;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.ParkedBodyLines;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import com.voidreclaimer.relic.WreckDoorBlock;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

/**
 * Jade, when a player has it (an optional dependency, never bundled): our machines' state under the block's name, in the same lines
 * Create's goggles show ({@link MachineGoggles.Readout}), a worn block's condition (any block with {@link BlockWearStage#STAGE}, an
 * addon's too), a block's given name when Jade's title lacks it, what a click does at the viewer's own parked body, whether a wreck's door is sealed, and nothing of
 * what a wreck's locker holds, so finds stay finds. Jade loads
 * this class itself, by its annotation, and only when Jade is there. Jade doesn't see blocks on a Sable ship without the separate
 * Jade Sable Compat add-on.
 */
@WailaPlugin
public class VoidReclaimerJadePlugin implements IWailaPlugin {
    static final ResourceLocation MACHINE = VoidReclaimer.id("machine");
    static final ResourceLocation HIDDEN_FINDS = VoidReclaimer.id("hidden_finds");
    static final ResourceLocation WEAR = VoidReclaimer.id("wear");
    static final ResourceLocation BLOCK_NAME = VoidReclaimer.id("block_name");
    static final ResourceLocation WRECK_DOOR = VoidReclaimer.id("wreck_door");
    static final ResourceLocation PARKED_BODY = VoidReclaimer.id("parked_body");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerItemStorage(HiddenFinds.INSTANCE, RelicLockerBlockEntity.class);
        registration.registerBlockDataProvider(BlockNameData.INSTANCE, BlockEntity.class);
        registration.registerEntityDataProvider(ParkedBody.INSTANCE, BodyHost.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        com.voidreclaimer.client.hud.JadeClearance.register(registration);
        registration.registerBlockComponent(MachineLines.INSTANCE, Block.class);
        registration.registerBlockComponent(WearLine.INSTANCE, Block.class);
        registration.registerBlockComponent(BlockNameData.INSTANCE, Block.class);
        registration.registerBlockComponent(WreckDoorLine.INSTANCE, WreckDoorBlock.class);
        registration.registerEntityComponent(ParkedBody.INSTANCE, BodyHost.class);
    }

    /** What a click and a key do at the viewer's own parked body, and the dust that waits in one ({@link ParkedBodyLines}). */
    enum ParkedBody implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (accessor.getEntity() instanceof BodyHost body) {
                ParkedBodyLines.write(data, accessor.getPlayer(), body);
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            ParkedBodyLines.lines(accessor.getServerData()).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return PARKED_BODY;
        }
    }

    /** A machine's lines, less those Jade draws itself from the block's energy, fluids and items. The client has them already, for the goggles. */
    enum MachineLines implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            BlockEntity entity = accessor.getBlockEntity();
            // A part of a machine of several blocks shows what the one with the state does, as with Create's goggles.
            if (entity == null && accessor.getBlock() instanceof IProxyHoveringInformation part) {
                entity = accessor.getLevel().getBlockEntity(part.getInformationSource(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState()));
            }
            if (entity instanceof MachineGoggles.Readout readout) {
                MachineGoggles.forJade(readout).forEach(tooltip::add);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return MACHINE;
        }
    }

    /** A worn block's condition, "Condition: worn", "damaged" or "failing" (n1117k-wear-jade); nothing on a whole block. From its state. */
    enum WearLine implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            int stage = BlockWearStage.of(accessor.getBlockState());
            String key = WearCondition.key(stage);
            if (key != null) {
                tooltip.add(Component.translatable(key).withStyle(WearCondition.colour(stage)));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return WEAR;
        }
    }

    /** A wreck's door: "Sealed" or "Open" (wreck-locked-room). From its state. */
    enum WreckDoorLine implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            tooltip.add(Component.translatable(accessor.getBlockState().getValue(WreckDoorBlock.OPEN)
                    ? "jade.void_reclaimer.wreck_door.open" : "jade.void_reclaimer.wreck_door.sealed").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public ResourceLocation getUid() {
            return WRECK_DOOR;
        }
    }

    /**
     * A block's given name ({@link BlockNames}, any block entity's, other mods' too) on a line under Jade's title, only when the title
     * does not already say it ({@link BlockNameLine}): a named chest's title does, a named bell's or Gravity Generator's does not. The
     * server sends the name, since a bell's or one of ours is not on the client. In the head, after Jade's title, so the line can read it.
     */
    enum BlockNameData implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final String KEY = "VoidReclaimerBlockName";

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            String name = accessor.getBlockEntity() == null ? null : BlockNames.name(accessor.getBlockEntity());
            if (name != null && !name.isBlank()) {
                data.putString(KEY, name);
            }
        }

        @Override
        public boolean shouldRequestData(BlockAccessor accessor) {
            return accessor.getBlockEntity() != null;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            String name = accessor.getServerData().getString(KEY);
            if (BlockNameLine.shows(name, tooltip.getMessage(JadeIds.CORE_OBJECT_NAME))) {
                tooltip.add(Component.literal(name).withStyle(ChatFormatting.ITALIC));
            }
        }

        @Override
        public int getDefaultPriority() {
            return TooltipPosition.HEAD + 1000;
        }

        @Override
        public ResourceLocation getUid() {
            return BLOCK_NAME;
        }
    }

    /** A wreck's locker shows nothing in Jade: what it holds is found by opening it. Jade takes the first provider with an answer. */
    enum HiddenFinds implements IServerExtensionProvider<ItemStack> {
        INSTANCE;

        @Override
        public List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
            return List.of();
        }

        @Override
        public ResourceLocation getUid() {
            return HIDDEN_FINDS;
        }
    }
}
