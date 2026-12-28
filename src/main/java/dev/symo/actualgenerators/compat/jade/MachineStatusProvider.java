package dev.symo.actualgenerators.compat.jade;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.machine.MachineBlockEntity;
import dev.symo.actualgenerators.machine.MachineSummary;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;
import snownee.jade.api.ui.ProgressStyle;

/**
 * What a machine is up to, as the same two bars its own window draws and a few lines: all of it is
 * {@link MachineSummary}'s, this only draws it.
 *
 * <p>A generator warming up towards its rating reads exactly like a crusher overclocking past its
 * speed ceiling, which is the point: one mechanic, one readout, whether or not the thing in front
 * of you makes power or spends it. A machine with nothing to ramp has no such bar.
 *
 * <p>Everything here is fetched from the server on the tick Jade asks for it: a ramp is not part of
 * what a machine syncs to clients on its own, and a tooltip lagging seconds behind the bar in the
 * window would be worse than no tooltip at all.
 *
 * <p>Energy is deliberately absent here. Jade draws its own bar, fed with our numbers by
 * {@link MachineEnergyView} (registered in {@link ActualGeneratorsJadePlugin}), because a
 * structure's buffer can pass what the int Forge Energy capability can say.
 */
public class MachineStatusProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    public static final MachineStatusProvider INSTANCE = new MachineStatusProvider();

    private static final ResourceLocation UID =
            ResourceLocation.fromNamespaceAndPath(ActualGenerators.MODID, "machine");

    // Read off the GUI sheet rather than picked: the arrow's copper and the ramp bar's violet, with
    // the next shade down the same palette ramp as the gradient. A tooltip that recoloured what the
    // window draws would be a second thing to learn.
    private static final int PROGRESS_COLOUR = 0xFFB8693D;
    private static final int PROGRESS_COLOUR_DARK = 0xFF8A4729;
    private static final int RAMP_COLOUR = 0xFF8458AC;
    private static final int RAMP_COLOUR_DARK = 0xFF603884;
    private static final int SPEED_COLOUR = 0xFF5468C8;
    private static final int SPEED_COLOUR_DARK = 0xFF3A4A9A;

    /** White with the rest of the tooltip; Jade's automatic pick comes out black on these. */
    private static final int TEXT_COLOUR = 0xFFFFFFFF;

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof MachineBlockEntity machine) {
            MachineSummary.tell(data, machine);
        }
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        IElementHelper elements = IElementHelper.get();
        for (MachineSummary.Line line : MachineSummary.lines(accessor.getServerData())) {
            ProgressStyle bar = elements.progressStyle().textColor(TEXT_COLOUR);
            ProgressStyle coloured = switch (line.bar()) {
                case NONE -> null;
                case PROGRESS -> bar.color(PROGRESS_COLOUR, PROGRESS_COLOUR_DARK);
                case RAMP -> bar.color(RAMP_COLOUR, RAMP_COLOUR_DARK);
                case SPEED -> bar.color(SPEED_COLOUR, SPEED_COLOUR_DARK);
            };
            if (coloured == null) {
                tooltip.add(line.text());
            } else {
                tooltip.add(elements.progress(line.percent() / 100.0F, line.text(), coloured, BoxStyle.getNestedBox(), true));
            }
        }
    }
}
