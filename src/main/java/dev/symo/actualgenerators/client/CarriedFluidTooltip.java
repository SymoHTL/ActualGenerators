package dev.symo.actualgenerators.client;

import dev.symo.actualgenerators.ActualGenerators;
import dev.symo.actualgenerators.Numbers;
import dev.symo.actualgenerators.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/**
 * A block that came off holding fluid says so on its item ({@code ModDataComponents.FLUIDS}): a
 * fluid hatch's tank, a plant's lot that had nowhere to go. One line a fluid, under the name.
 */
@EventBusSubscriber(modid = ActualGenerators.MODID, value = Dist.CLIENT)
public final class CarriedFluidTooltip {
    private CarriedFluidTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        List<SimpleFluidContent> fluids = event.getItemStack().get(ModDataComponents.FLUIDS.get());
        if (fluids == null) {
            return;
        }
        int at = Math.min(1, event.getToolTip().size());
        for (SimpleFluidContent fluid : fluids) {
            if (fluid.isEmpty()) {
                continue;
            }
            event.getToolTip().add(at++, Component.translatable("item.actualgenerators.holds_fluid",
                    Numbers.grouped(fluid.getAmount()), fluid.copy().getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }
}
