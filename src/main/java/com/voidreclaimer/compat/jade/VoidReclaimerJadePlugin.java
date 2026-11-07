package com.voidreclaimer.compat.jade;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.relic.RelicLockerBlockEntity;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

/**
 * Jade, when a player has it (an optional dependency, never bundled): our machines' state under the block's name, in the same lines
 * Create's goggles show ({@link MachineGoggles.Readout}), and nothing of what a wreck's locker holds, so finds stay finds. Jade loads
 * this class itself, by its annotation, and only when Jade is there. Jade doesn't see blocks on a Sable ship without the separate
 * Jade Sable Compat add-on.
 */
@WailaPlugin
public class VoidReclaimerJadePlugin implements IWailaPlugin {
    static final ResourceLocation MACHINE = VoidReclaimer.id("machine");
    static final ResourceLocation HIDDEN_FINDS = VoidReclaimer.id("hidden_finds");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerItemStorage(HiddenFinds.INSTANCE, RelicLockerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        com.voidreclaimer.client.hud.JadeClearance.register(registration);
        registration.registerBlockComponent(MachineLines.INSTANCE, Block.class);
    }

    /** A machine's lines, less those Jade draws itself from the block's energy, fluids and items. The client has them already, for the goggles. */
    enum MachineLines implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlockEntity() instanceof MachineGoggles.Readout readout) {
                MachineGoggles.forJade(readout).forEach(tooltip::add);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return MACHINE;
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
